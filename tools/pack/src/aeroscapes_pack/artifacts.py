"""Inspect published JAR metadata, including bundled NeoForge libraries."""

import io
import re
import zipfile
from collections.abc import Iterable, Mapping
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from dataclasses import field as dataclass_field
from pathlib import Path

from aeroscapes_pack.data import PackError, array, field, json_value, strings, table, toml_table
from aeroscapes_pack.files import digest, download, safe_path
from aeroscapes_pack.models import Artifact, Manifest, PinnedFile, Project
from aeroscapes_pack.pack import BRIDGED_FABRIC_MODS, SourcePack

MAX_NESTED_DEPTH = 8
MAX_JAR_ENTRY_BYTES = 256 * 1024 * 1024
PLATFORM_IDS = frozenset({"minecraft", "neoforge", "java"})
ENCHANTMENT_PATH = re.compile(r"data/([^/]+)/enchantment/(.+)\.json")
COST_PATH = re.compile(r"data/immersiveenchanting/enchantment_costs/([^/]+)/(.+)\.json")
REQUIRED_DATA = "global_packs/required_data/"


@dataclass(slots=True)
class EnchantingResources:
    enchantments: set[str] = dataclass_field(default_factory=set)
    costs: set[str] = dataclass_field(default_factory=set)

    def collect(self, names: Iterable[str]) -> None:
        for name in names:
            if match := ENCHANTMENT_PATH.fullmatch(name):
                self.enchantments.add(f"{match[1]}:{match[2]}")
            elif match := COST_PATH.fullmatch(name):
                self.costs.add(f"{match[1]}:{match[2]}")

    def merge(self, other: EnchantingResources) -> None:
        self.enchantments.update(other.enchantments)
        self.costs.update(other.costs)


@dataclass(frozen=True, slots=True)
class JarRequirement:
    owner: str
    dependency: str
    side: str
    version_range: str | None = None


def neoforge_version_key(value: str) -> tuple[tuple[int, ...], bool]:
    match = re.fullmatch(r"([0-9]+(?:\.[0-9]+)*)(-beta)?", value)
    if match is None:
        raise PackError(f"Unsupported NeoForge version endpoint: {value!r}")
    components = [int(component) for component in match[1].split(".")]
    while len(components) > 1 and components[-1] == 0:
        components.pop()
    return tuple(components), match[2] is None


def neoforge_range_matches(expression: str | None, versions: tuple[str, ...]) -> bool:
    """Check numeric/beta Maven intervals used by the pinned NeoForge descriptors."""
    if not versions:
        raise PackError("NeoForge range check needs the installed version")
    candidates = tuple(neoforge_version_key(version) for version in versions)
    if expression is None:
        return True
    if not expression:
        return False
    remaining = expression.strip()
    if remaining == "[*,)":
        # DH 3.3.3 uses this literal Maven bound. In the pinned loader it excludes
        # only numeric zero among our supported numeric/beta candidate versions.
        return any(any(components) or not released for components, released in candidates)
    if not remaining or remaining[0] not in "[(":
        # Maven treats a bare recommended version, including '*', as unrestricted.
        return True
    accepted = False
    seen_range = False
    previous_upper = None
    previous_upper_inclusive = False
    while remaining:
        match = re.match(r"([\[(])([^\[\]()]*)([\])])", remaining)
        if match is None:
            raise PackError(f"Unsupported NeoForge range: {expression!r}")
        bounds = match[2].split(",")
        lower_inclusive = match[1] == "["
        upper_inclusive = match[3] == "]"
        if len(bounds) == 1 and match[1] == "[" and match[3] == "]":
            lower = upper = neoforge_version_key(bounds[0].strip())
        elif len(bounds) == 2:
            lower_text, upper_text = (bound.strip() for bound in bounds)
            lower = neoforge_version_key(lower_text) if lower_text else None
            upper = neoforge_version_key(upper_text) if upper_text else None
        else:
            raise PackError(f"Unsupported NeoForge range: {expression!r}")
        if (
            lower is not None
            and upper is not None
            and (lower > upper or lower == upper and not (lower_inclusive and upper_inclusive))
        ):
            raise PackError(f"Invalid NeoForge range: {expression!r}")
        if seen_range and (
            previous_upper is None
            or lower is None
            or previous_upper > lower
            or previous_upper == lower
            and previous_upper_inclusive
            and lower_inclusive
        ):
            raise PackError(f"Invalid overlapping NeoForge ranges: {expression!r}")
        accepted |= any(
            (lower is None or candidate > lower or candidate == lower and lower_inclusive)
            and (upper is None or candidate < upper or candidate == upper and upper_inclusive)
            for candidate in candidates
        )
        previous_upper = upper
        previous_upper_inclusive = upper_inclusive
        seen_range = True
        remaining = remaining[match.end() :].strip()
        if remaining.startswith(","):
            remaining = remaining[1:].strip()
    return accepted


def read_entry(archive: zipfile.ZipFile, name: str) -> bytes:
    try:
        entry = archive.getinfo(name)
        if entry.file_size > MAX_JAR_ENTRY_BYTES:
            raise PackError(f"JAR entry exceeds {MAX_JAR_ENTRY_BYTES} bytes: {name}")
        with archive.open(entry) as stream:
            content = stream.read(MAX_JAR_ENTRY_BYTES + 1)
        if len(content) > MAX_JAR_ENTRY_BYTES:
            raise PackError(f"Decompressed JAR entry too large: {name}")
        return content
    except (KeyError, NotImplementedError, zipfile.BadZipFile) as error:
        raise PackError(f"Invalid or missing JAR entry {name}: {error}") from error


def jar_mods(
    content: bytes,
    depth: int = 0,
    *,
    fabric: bool = False,
    fabric_environment: str = "client",
    enchanting: EnchantingResources | None = None,
) -> tuple[set[str], list[JarRequirement]]:
    if depth > MAX_NESTED_DEPTH:
        raise PackError("Excessive nested JAR depth")
    identifiers: set[str] = set()
    requirements: list[JarRequirement] = []
    with zipfile.ZipFile(io.BytesIO(content)) as archive:
        names = archive.namelist()
        if enchanting is not None:
            enchanting.collect(names)
        manifest = "META-INF/neoforge.mods.toml"
        if manifest in names:
            data = toml_table(read_entry(archive, manifest).decode("utf-8"), manifest)
            identifiers, requirements = declared_mods(data)
        fabric_manifest = "fabric.mod.json"
        if fabric:
            data = table(
                json_value(read_entry(archive, fabric_manifest), fabric_manifest), fabric_manifest
            )
            identifier = field(data, "id", fabric_manifest)
            environment = (
                field(data, "environment", fabric_manifest) if "environment" in data else "*"
            )
            if environment != fabric_environment:
                raise PackError(
                    f"Fabric mod {identifier} has environment {environment!r}; "
                    f"expected {fabric_environment!r}"
                )
            identifiers.add(identifier)
            dependencies = table(data.get("depends", {}), f"{identifier}.depends")
            for dependency, expression in dependencies.items():
                if isinstance(expression, str):
                    if not expression:
                        raise PackError(
                            f"Empty Fabric dependency constraint: {identifier}/{dependency}"
                        )
                elif not strings(expression, f"{identifier}.depends.{dependency}"):
                    raise PackError(
                        f"Empty Fabric dependency constraint: {identifier}/{dependency}"
                    )
                if dependency not in {"minecraft", "java"}:
                    requirements.append(
                        JarRequirement(
                            owner=identifier,
                            dependency=dependency,
                            side="BOTH" if fabric_environment == "*" else "CLIENT",
                        )
                    )
        nested_metadata = "META-INF/jarjar/metadata.json"
        if nested_metadata in names:
            nested = table(
                json_value(read_entry(archive, nested_metadata), nested_metadata), nested_metadata
            )
            for item in array(nested.get("jars"), nested_metadata):
                name = field(table(item, nested_metadata), "path", nested_metadata)
                nested_ids, nested_requirements = jar_mods(
                    read_entry(archive, name), depth + 1, enchanting=enchanting
                )
                identifiers.update(nested_ids)
                requirements.extend(nested_requirements)
    return identifiers, requirements


def declared_mods(data: dict[str, object]) -> tuple[set[str], list[JarRequirement]]:
    identifiers = {
        field(table(item, "mods[]"), "modId", "mods[]")
        for item in array(data.get("mods", []), "mods")
    }
    for item in array(data.get("mods", []), "mods"):
        mod = table(item, "mods[]")
        identifiers.update(strings(mod.get("provides", []), "mods[].provides"))
    dependencies = table(data.get("dependencies", {}), "dependencies")
    requirements: list[JarRequirement] = []
    for owner in identifiers:
        entries = dependencies.get(owner, [])
        for item in array(entries, f"dependencies.{owner}"):
            entry = table(item, f"dependencies.{owner}[]")
            # FML 4 defaults an omitted type to required; legacy mandatory is ignored.
            dependency_type = field(entry, "type", owner) if "type" in entry else "required"
            if dependency_type.lower() != "required":
                continue
            side = field(entry, "side", owner).upper() if "side" in entry else "BOTH"
            if side not in {"BOTH", "CLIENT", "SERVER"}:
                raise PackError(f"Invalid dependency side for {owner}: {side}")
            requirements.append(
                JarRequirement(
                    owner=owner,
                    dependency=field(entry, "modId", owner),
                    side=side,
                    version_range=field(entry, "versionRange", owner)
                    if "versionRange" in entry
                    else None,
                )
            )
    return identifiers, requirements


@dataclass(slots=True)
class InstallationSide:
    identifiers: set[str] = dataclass_field(default_factory=lambda: set(PLATFORM_IDS))
    requirements: list[JarRequirement] = dataclass_field(default_factory=list)
    enchanting: EnchantingResources = dataclass_field(default_factory=EnchantingResources)


def add_jar(
    content: bytes,
    name: str,
    side: str,
    installations: Mapping[str, InstallationSide],
    *,
    fabric: bool = False,
) -> None:
    enchanting = EnchantingResources()
    try:
        identifiers, requirements = jar_mods(
            content,
            fabric=fabric,
            fabric_environment="*" if side == "both" else "client",
            enchanting=enchanting,
        )
    except (PackError, zipfile.BadZipFile, UnicodeError) as error:
        raise PackError(f"Invalid JAR {name}: {error}") from error
    for installed_side, installed in installations.items():
        if side in {installed_side, "both"}:
            installed.identifiers.update(identifiers)
            installed.requirements.extend(requirements)
            installed.enchanting.merge(enchanting)


def collect_datapack_enchanting(path: str, content: bytes) -> EnchantingResources:
    enchanting = EnchantingResources()
    try:
        with zipfile.ZipFile(io.BytesIO(content)) as archive:
            enchanting.collect(archive.namelist())
    except zipfile.BadZipFile as error:
        raise PackError(f"Invalid required datapack {path}: {error}") from error
    return enchanting


def audit_jars(
    directory: Path,
    artifacts: tuple[Artifact, ...],
    overrides: Mapping[str, bytes],
    *,
    manifest: Manifest,
    required_datapacks: frozenset[str] = frozenset(),
) -> dict[str, int]:
    installations = {side: InstallationSide() for side in ("client", "server")}
    for artifact in artifacts:
        path = safe_path(directory, artifact.filename)
        if not path.exists():
            path = safe_path(directory, artifact.sha512 + "/" + artifact.filename)
        if digest(path, "sha512") != artifact.sha512:
            raise PackError(f"Artifact SHA-512 mismatch: {path}")
        if artifact.kind == "datapack" and artifact.filename in required_datapacks:
            enchanting = collect_datapack_enchanting(str(path), path.read_bytes())
            for side, installed in installations.items():
                if artifact.side in {side, "both"}:
                    installed.enchanting.merge(enchanting)
        if artifact.kind != "mod":
            continue
        fabric = "neoforge" not in artifact.loaders and "fabric" in artifact.loaders
        if fabric and artifact.side != BRIDGED_FABRIC_MODS.get(
            (artifact.project_id, artifact.version_id), "client"
        ):
            raise PackError(
                f"Fabric mod {artifact.filename} does not match its reviewed install side"
            )
        add_jar(
            path.read_bytes(),
            str(path),
            artifact.side,
            installations,
            fabric=fabric,
        )
    # Owned mods ship as packwiz overrides; their bytes are pinned by the pack index.
    required_enchanting = EnchantingResources()
    for name, content in overrides.items():
        if name.startswith("mods/") and name.endswith(".jar"):
            add_jar(content, name, "both", installations)
        if name.startswith(REQUIRED_DATA):
            pack, _, resource = name.removeprefix(REQUIRED_DATA).partition("/")
            if resource:
                required_enchanting.collect((resource,))
            elif pack.endswith(".zip"):
                required_enchanting.merge(collect_datapack_enchanting(name, content))
    for side, installed in installations.items():
        if "immersiveenchanting" in installed.identifiers:
            installed.enchanting.merge(required_enchanting)
            unregistered = installed.enchanting.enchantments - installed.enchanting.costs
            if unregistered:
                raise PackError(
                    f"Missing Immersive Enchanting costs on {side}: {sorted(unregistered)}"
                )
        if "connector" in installed.identifiers:
            installed.identifiers.add("fabricloader")
        missing = [
            (requirement.owner, requirement.dependency)
            for requirement in installed.requirements
            if requirement.side in {"BOTH", side.upper()}
            and requirement.dependency not in installed.identifiers
        ]
        if missing:
            raise PackError(f"Missing declared JAR dependencies on {side}: {missing}")
        versions = (manifest.neoforge,)
        if (manifest.minecraft, manifest.neoforge) == ("1.21.1", "21.1.244"):
            # This exact platform's FML 4.0.43 also accepts the 1.21 compatibility version.
            versions += ("21.0.166",)
        for requirement in installed.requirements:
            if requirement.dependency != "neoforge" or requirement.side not in {
                "BOTH",
                side.upper(),
            }:
                continue
            try:
                compatible = neoforge_range_matches(requirement.version_range, versions)
            except PackError as error:
                raise PackError(f"{requirement.owner} on {side}: {error}") from error
            if not compatible:
                raise PackError(
                    f"{requirement.owner} requires NeoForge {requirement.version_range} "
                    f"on {side}; installed {manifest.neoforge}"
                )
    return {
        side: len(installed.identifiers - PLATFORM_IDS) for side, installed in installations.items()
    }


def fetch_artifacts(project: Project, source: SourcePack) -> Path:
    directory = project.cache / "artifacts"

    def fetch(dependency: PinnedFile) -> Path:
        target = safe_path(directory, dependency.sha512 + "/" + dependency.filename)
        return download(dependency.url, target, dependency.sha512, "sha512")

    with ThreadPoolExecutor(max_workers=6) as executor:
        list(executor.map(fetch, source.dependencies.values()))
    return directory
