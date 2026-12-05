"""Build the complete client download for selected releases."""

from pathlib import Path

from aeroscapes_pack.data import PackError, read_toml, strings
from aeroscapes_pack.github_release import file_checksum
from aeroscapes_pack.local_client_zip import build_local_client_zip
from aeroscapes_pack.models import Project
from aeroscapes_pack.pack import SourcePack
from aeroscapes_pack.release import version_key

MAX_RELEASE_ASSET_BYTES = 2 * 1024**3


def release_zip_name(project: Project, version: str) -> str | None:
    config = project.root / "metadata/release-client-zip.toml"
    if not config.is_file():
        return None
    versions = strings(read_toml(config).get("versions"), f"{config.name}.versions")
    if version not in versions:
        return None
    version_key(version)
    return f"aeroscapes-reimagine-{version}-client-full.zip"


def check_release_zip_size(archive: Path) -> None:
    if archive.stat().st_size >= MAX_RELEASE_ASSET_BYTES:
        raise PackError(f"{archive.name} must be smaller than GitHub's 2 GiB release asset limit")


def build_release_zip(project: Project, source: SourcePack) -> Path | None:
    name = release_zip_name(project, source.manifest.version)
    if name is None:
        return None
    archive = project.root / "dist" / name
    build_local_client_zip(project, source, archive, curseforge=False)
    check_release_zip_size(archive)
    archive.with_suffix(".zip.sha256").write_bytes(file_checksum(archive))
    return archive
