import json
from pathlib import Path
from zipfile import ZipFile

import pytest

from aeroscapes_pack.client_test import (
    CLIENT_MAIN,
    FREIGHT_OFFER,
    clone_template,
    java_environment,
    load_args,
    log_errors,
    refresh_freight_offer,
    verify_mods,
)
from aeroscapes_pack.data import PackError
from aeroscapes_pack.files import digest


def write_launcher(instance: Path, token: str = "0") -> Path:
    args = [
        CLIENT_MAIN,
        "--launchTarget",
        "forgeclient",
        "--gameDir",
        str(instance),
        "--accessToken",
        token,
        "--username",
        "AeroscapesProbe",
    ]
    path = instance / "launcher.args"
    path.write_text("".join(f"{json.dumps(arg)}\n" for arg in args), encoding="utf-8")
    return path


def test_clone_relocates_offline_profile_and_keeps_world(tmp_path: Path) -> None:
    template = tmp_path / "template"
    world = template / "saves" / "prepared"
    world.mkdir(parents=True)
    (world / "level.dat").write_bytes(b"world")
    (world / "session.lock").touch()
    argfile = write_launcher(template)
    instance = tmp_path / "disposable"

    clone_template(template, instance)

    assert str(instance) in load_args(instance / "launcher.args", instance)
    assert str(template) in load_args(argfile, template)
    assert (instance / "saves/prepared/level.dat").read_bytes() == b"world"
    assert not (instance / "saves/prepared/session.lock").exists()
    assert (world / "session.lock").is_file()


def test_launcher_rejects_auth_arguments_before_copying(tmp_path: Path) -> None:
    template = tmp_path / "template"
    template.mkdir()
    write_launcher(template, token="live-account-token")  # nosec B106
    instance = tmp_path / "disposable"
    with pytest.raises(PackError, match="--accessToken"):
        clone_template(template, instance)
    assert not instance.exists()


def test_launcher_refuses_to_connect_to_an_outside_world(tmp_path: Path) -> None:
    launcher = write_launcher(tmp_path)
    with launcher.open("a", encoding="utf-8") as stream:
        stream.write('"--quickPlayMultiplayer"\n"192.0.2.1"\n')
    with pytest.raises(PackError, match="Unexpected game arguments"):
        load_args(launcher, tmp_path)


def test_freight_fixture_refresh_keeps_native_offer_and_rejects_used_world(tmp_path: Path) -> None:
    world = tmp_path / "saves/freight"
    world.mkdir(parents=True)
    fixtures = tmp_path / "fixtures.properties"
    fixtures.write_text("freight.world=freight\n", encoding="utf-8")
    entry = {
        "questId": FREIGHT_OFFER,
        "creationTime": 0,
        "acceptedBy": None,
        "cargoPickedUp": False,
        "completed": False,
        "description": "native route",
    }
    offers = world / "adq_quests.json"
    offers.write_text(json.dumps([entry]), encoding="utf-8")
    refresh_freight_offer(tmp_path, fixtures)
    refreshed = json.loads(offers.read_text(encoding="utf-8"))[0]
    assert refreshed.pop("creationTime") > 0
    assert refreshed == {key: value for key, value in entry.items() if key != "creationTime"}
    offers.write_text(json.dumps([entry | {"acceptedBy": "fixture-player"}]), encoding="utf-8")
    with pytest.raises(PackError, match="already used"):
        refresh_freight_offer(tmp_path, fixtures)


def test_client_mod_verification_rejects_extra_and_changed_jar(tmp_path: Path) -> None:
    mods = tmp_path / "mods"
    mods.mkdir()
    pinned = mods / "pinned.jar"
    pinned.write_bytes(b"native")
    (mods / "companion.jar").write_bytes(b"owned")
    archive = tmp_path / "pack.mrpack"
    with ZipFile(archive, "w") as pack:
        pack.writestr(
            "modrinth.index.json",
            json.dumps(
                {
                    "files": [
                        {"path": "mods/pinned.jar", "hashes": {"sha512": digest(pinned, "sha512")}}
                    ]
                }
            ),
        )
        pack.writestr("overrides/mods/companion.jar", b"owned")
    assert verify_mods(tmp_path, archive) == digest(archive)

    extra = mods / "unselected.jar"
    extra.touch()
    with pytest.raises(PackError, match="Unexpected installed mod"):
        verify_mods(tmp_path, archive)
    extra.unlink()
    pinned.write_bytes(b"changed")
    with pytest.raises(PackError, match="Mod does not match"):
        verify_mods(tmp_path, archive)


def test_client_environment_ignores_desktop_routes(monkeypatch: pytest.MonkeyPatch) -> None:
    desktop = (
        "DISPLAY",
        "WAYLAND_DISPLAY",
        "WAYLAND_SOCKET",
        "XAUTHORITY",
        "PULSE_SERVER",
        "PIPEWIRE_REMOTE",
        "XDG_RUNTIME_DIR",
    )
    for variable in desktop:
        monkeypatch.setenv(variable, "desktop")
    monkeypatch.setenv("ALSOFT_DRIVERS", "pipewire")

    environment = java_environment()

    assert all(variable not in environment for variable in desktop)
    assert environment["ALSOFT_DRIVERS"] == "null"
    assert environment["XDG_SESSION_TYPE"] == "x11"
    assert environment["LIBGL_ALWAYS_SOFTWARE"] == "1"


def test_log_error_summary_groups_recurrences_without_merging_sides(tmp_path: Path) -> None:
    log = tmp_path / "client.log"
    log.write_text(
        "[12:00:00] [Render thread/WARN] [mod/]: Wrong resource Invalid@1234\n"
        "[12:00:00] [Render thread/ERROR] [mod/]: Wrong resource Invalid@cafe\n"
        "[12:00:01] [Render thread/ERROR] [mod/]: Wrong resource Invalid@dead\n"
        "[12:00:01] [Server thread/ERROR] [mod/]: Wrong resource Invalid@dead\n",
        encoding="utf-8",
    )

    assert log_errors(log) == {
        "records": 3,
        "repeated": [
            {
                "thread": "Render thread",
                "logger": "mod/",
                "message": "Wrong resource Invalid@<id>",
                "count": 2,
            },
        ],
    }
