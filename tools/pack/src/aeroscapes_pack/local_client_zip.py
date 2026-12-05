"""Create a local install from exact pack inputs, independent of launcher caches."""

import hashlib
import json
import shutil
import stat
import tempfile
import zipfile
from dataclasses import replace
from pathlib import Path

from aeroscapes_pack.artifacts import fetch_artifacts
from aeroscapes_pack.curseforge_pack import profile_manifest
from aeroscapes_pack.data import PackError, field, read_toml
from aeroscapes_pack.files import safe_path
from aeroscapes_pack.models import PinnedFile, Project
from aeroscapes_pack.pack import SourcePack


def client_dependencies(source: SourcePack) -> dict[str, PinnedFile]:
    return {name: entry for name, entry in source.dependencies.items() if entry.side != "server"}


def verify_client_zip(path: Path, source: SourcePack, manifest: bytes | None = None) -> None:
    prefix = "overrides/" if manifest is not None else ""
    dependencies = {prefix + name: entry for name, entry in client_dependencies(source).items()}
    overrides = {prefix + name: content for name, content in source.overrides.items()}
    if manifest is not None:
        overrides["manifest.json"] = manifest
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        if (
            len(names) != len(set(names))
            or set(names) != overrides.keys() | dependencies.keys()
            or any(not stat.S_ISREG(entry.external_attr >> 16) for entry in archive.infolist())
        ):
            raise PackError("Client ZIP contains missing, extra, duplicate or non-regular entries")
        for name, content in overrides.items():
            if archive.read(name) != content:
                raise PackError(f"Client ZIP override differs: {name}")
        for name, dependency in dependencies.items():
            checksum = hashlib.sha512()
            with archive.open(name) as material:
                while chunk := material.read(1024 * 1024):
                    checksum.update(chunk)
            if checksum.hexdigest() != dependency.sha512:
                raise PackError(f"Client ZIP hash mismatch: {name}")


def build_local_client_zip(
    project: Project, source: SourcePack, output: Path, *, curseforge: bool
) -> None:
    output = output.expanduser().absolute()
    if output.exists() or output.is_symlink():
        raise PackError(f"Client ZIP already exists: {output}")

    dependencies = client_dependencies(source)
    prefix = "overrides/" if curseforge else ""
    overrides = {prefix + name: content for name, content in source.overrides.items()}
    profile_bytes = None
    if curseforge:
        author = field(read_toml(project.pack / "pack.toml"), "author", "pack")
        manifest = profile_manifest(source, author, f"neoforge-{source.manifest.neoforge}")
        profile_bytes = (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode()
        overrides["manifest.json"] = profile_bytes
    pinned = {prefix + name: entry for name, entry in dependencies.items()}
    if overrides.keys() & pinned.keys():
        raise PackError("Client ZIP has overlapping override and dependency destinations")

    cache = fetch_artifacts(project, replace(source, dependencies=dependencies))
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent, prefix=".client-zip-") as directory:
        candidate = Path(directory) / output.name
        with zipfile.ZipFile(candidate, "w") as archive:
            for name in sorted(overrides.keys() | pinned.keys()):
                entry = zipfile.ZipInfo(name)
                entry.external_attr = 0o100644 << 16
                if name in overrides:
                    archive.writestr(entry, overrides[name], compress_type=zipfile.ZIP_DEFLATED)
                else:
                    dependency = pinned[name]
                    path = safe_path(cache, f"{dependency.sha512}/{dependency.filename}")
                    entry.file_size = path.stat().st_size
                    with path.open("rb") as material, archive.open(entry, "w") as destination:
                        shutil.copyfileobj(material, destination)
        verify_client_zip(candidate, source, profile_bytes)
        output.hardlink_to(candidate)
