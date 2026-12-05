"""Check the installs represented by the two local client archives."""

import hashlib
import json
import zipfile
from pathlib import Path

import pytest

from aeroscapes_pack.data import PackError
from aeroscapes_pack.github_release import file_checksum
from aeroscapes_pack.local_client_zip import build_local_client_zip, verify_client_zip
from aeroscapes_pack.models import Manifest, PinnedFile, Project
from aeroscapes_pack.pack import SourcePack
from aeroscapes_pack.release_client_zip import build_release_zip, release_zip_name


@pytest.fixture
def client_pack(tmp_path: Path) -> tuple[Project, SourcePack]:
    project = Project(tmp_path)
    dependencies: dict[str, PinnedFile] = {}
    for side in ("client", "server", "both"):
        artifact = side.encode()
        checksum = hashlib.sha512(artifact).hexdigest()
        name = f"{side}.jar"
        dependencies[f"mods/{name}"] = PinnedFile(
            name=side,
            filename=name,
            side=side,
            url=f"https://example.com/{name}",
            sha512=checksum,
            project_id=side,
            version_id="one",
        )
        cached = project.cache / "artifacts" / checksum / name
        cached.parent.mkdir(parents=True)
        cached.write_bytes(artifact)
    project.pack.mkdir()
    (project.pack / "pack.toml").write_text('author = "Fixture"\n', encoding="utf-8")
    return project, SourcePack(
        manifest=Manifest(
            name="Pack",
            version="1.0.0",
            index_file="index.toml",
            index_algorithm="sha256",
            index_hash="a" * 64,
            minecraft="1.21.1",
            neoforge="21.1.248",
        ),
        dependencies=dependencies,
        overrides={"config/example.toml": b"config", "mods/owned.jar": b"owned"},
    )


def test_full_archives_install_the_same_pinned_client_files(
    client_pack: tuple[Project, SourcePack], tmp_path: Path
) -> None:
    project, source = client_pack
    expected = {
        "mods/client.jar": b"client",
        "mods/both.jar": b"both",
        "mods/owned.jar": b"owned",
        "config/example.toml": b"config",
    }
    game_directory = tmp_path / "game.zip"
    curseforge = tmp_path / "curseforge.zip"
    build_local_client_zip(project, source, game_directory, curseforge=False)
    build_local_client_zip(project, source, curseforge, curseforge=True)

    with zipfile.ZipFile(game_directory) as archive:
        assert {name: archive.read(name) for name in archive.namelist()} == expected
    with zipfile.ZipFile(curseforge) as archive:
        manifest = json.loads(archive.read("manifest.json"))
        assert manifest["minecraft"] == {
            "version": "1.21.1",
            "modLoaders": [{"id": "neoforge-21.1.248", "primary": True}],
        }
        assert manifest["version"] == "1.0.0"
        assert manifest["files"] == []
        assert {
            name: archive.read(name) for name in archive.namelist() if name != "manifest.json"
        } == {f"{manifest['overrides']}/{name}": content for name, content in expected.items()}


def test_corrupt_pin_does_not_leave_an_archive(
    client_pack: tuple[Project, SourcePack], tmp_path: Path
) -> None:
    project, source = client_pack
    dependency = source.dependencies["mods/client.jar"]
    (project.cache / "artifacts" / dependency.sha512 / dependency.filename).write_bytes(b"other")
    output = tmp_path / "invalid.zip"

    with pytest.raises(PackError, match="Hash mismatch"):
        build_local_client_zip(project, source, output, curseforge=False)

    assert not output.exists()


def test_selected_release_builds_full_client_zip_and_checksum(
    client_pack: tuple[Project, SourcePack],
) -> None:
    project, source = client_pack
    assert release_zip_name(project, "1.0.0") is None
    policy = project.root / "metadata/release-client-zip.toml"
    policy.parent.mkdir()
    policy.write_text('versions = ["1.0.0"]\n', encoding="utf-8")
    assert release_zip_name(project, "1.0.1") is None
    archive = build_release_zip(project, source)
    assert archive == project.root / "dist/aeroscapes-reimagine-1.0.0-client-full.zip"
    verify_client_zip(archive, source)
    assert archive.with_suffix(".zip.sha256").read_bytes() == file_checksum(archive)
