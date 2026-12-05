"""Run an opt-in integration suite in a verified disposable Minecraft client."""

import argparse
import json
import os
import re
import shutil
import signal
import subprocess  # nosec B404
import sys
import tempfile
import time
from collections import Counter
from collections.abc import Sequence
from pathlib import Path
from types import FrameType
from zipfile import ZipFile

from aeroscapes_pack.data import PackError, field, table
from aeroscapes_pack.errors import EXPECTED_ERRORS, error_message
from aeroscapes_pack.files import digest, new_target, safe_path
from aeroscapes_pack.models import Project, Toolchain
from aeroscapes_pack.runtime import executable, java_binary, terminate_group

FIXTURE_JAR = "mods/aeroscapes-client-regression-0.1.0.jar"
PREFIX = "-Daeroscapes.clientRegression."
CLIENT_ERRORS = (*EXPECTED_ERRORS, json.JSONDecodeError, KeyError)
FREIGHT_OFFER = "8d0c0d26-0b57-4658-816f-5a835091b661"
CLIENT_MAIN = "cpw.mods.bootstraplauncher.BootstrapLauncher"
ERROR_LINE = re.compile(r"^\[\d\d:\d\d:\d\d\] \[(.+?)/(?:ERROR|FATAL)\] \[([^\]]+)\]: (.+)")
JAVA_IDENTITY = re.compile(r"(?<=[\w$])@[0-9a-f]{4,}\b")
JVM_OPTIONS = {"-cp", "-p", "--add-modules", "--add-opens", "--add-exports"}
JVM_PROPERTIES = {
    "libraryDirectory",
    "ignoreList",
    "mergeModules",
    "legacyClassPath",
    "log4j.configurationFile",
    "java.library.path",
    "jna.tmpdir",
    "org.lwjgl.system.SharedLibraryExtractPath",
    "io.netty.native.workdir",
    "minecraft.launcher.brand",
    "minecraft.launcher.version",
    "java.net.preferIPv6Addresses",
}
GAME_OPTIONS = {
    "--username",
    "--version",
    "--gameDir",
    "--assetsDir",
    "--assetIndex",
    "--uuid",
    "--accessToken",
    "--clientId",
    "--xuid",
    "--userType",
    "--versionType",
    "--width",
    "--height",
    "--launchTarget",
    "--fml.neoForgeVersion",
    "--fml.fmlVersion",
    "--fml.mcVersion",
    "--fml.neoFormVersion",
}


def load_args(source: Path, instance: Path, *, username: str = "AeroscapesProbe") -> list[str]:
    args: list[str] = []
    for line in source.read_text(encoding="utf-8").splitlines():
        item: object = json.loads(line)
        if not isinstance(item, str) or "\n" in item or "\r" in item:
            raise PackError("Expected one JSON-quoted JVM or game argument per line")
        args.append(item)
    if any(item.startswith(("@", PREFIX)) for item in args):
        raise PackError("Nested argument files and duplicate test properties are unsupported")
    if args.count(CLIENT_MAIN) != 1:
        raise PackError("The argument file must launch the NeoForge client bootstrap")
    main_at = args.index(CLIENT_MAIN)
    jvm = iter(args[:main_at])
    for arg in jvm:
        key, separator, value = arg.partition("=")
        if key in JVM_OPTIONS and (value if separator else next(jvm, "")):
            continue
        if arg.startswith("-D") and "=" in arg and arg[2:].split("=", 1)[0] in JVM_PROPERTIES:
            continue
        if arg == "--enable-native-access=ALL-UNNAMED" or re.fullmatch(r"-Xm[sx][0-9]+[mMgG]", arg):
            continue
        raise PackError("Unexpected JVM argument in the test launcher")
    flags = args[main_at + 1 :: 2]
    values = args[main_at + 2 :: 2]
    if len(flags) != len(set(flags)) or set(flags) - GAME_OPTIONS or len(flags) != len(values):
        raise PackError("Unexpected game arguments in the test launcher")
    launch = dict(zip(flags, values, strict=True))
    expected = {
        "--gameDir": str(instance),
        "--accessToken": "0",
        "--username": username,
        "--launchTarget": "forgeclient",
    }
    for flag, value in expected.items():
        if launch.get(flag) != value:
            raise PackError(f"The launch arguments do not select the disposable client: {flag}")
    if any(launch.get(flag, "0") != "0" for flag in ("--clientId", "--xuid")):
        raise PackError("Use an offline test account in the disposable client")
    return args


def disposable_path(path: Path, project: Project) -> Path:
    resolved = path.resolve()
    runtime = project.runtime.resolve()
    if resolved == runtime or not resolved.is_relative_to(runtime):
        raise PackError("Choose a disposable client directory below the project's .runtime")
    return resolved


def require_local_files(directory: Path) -> None:
    if any(path.is_symlink() for path in directory.rglob("*")):
        raise PackError("Disposable clients and templates must contain local files only")


def clone_template(
    source: Path,
    destination: Path,
    *,
    clean_map: bool = False,
    username: str = "AeroscapesProbe",
) -> None:
    if destination.is_relative_to(source):
        raise PackError("The test instance cannot be inside its template")
    require_local_files(source)
    args = load_args(source / "launcher.args", source, username=username)
    new_target(destination)
    excluded = [
        "session.lock",
        "logs",
        "screenshots",
        "crash-reports",
        "client-report*.json",
        "client-test*.log",
        "suite-report.json",
        Path(FIXTURE_JAR).name,
    ]
    if clean_map:
        excluded.extend(("xaero", "xaeroworldmap", "XaeroWaypoints", "XaeroWorldMap"))
    shutil.copytree(
        source,
        destination,
        dirs_exist_ok=True,
        ignore=shutil.ignore_patterns(*excluded),
    )
    args[args.index("--gameDir") + 1] = str(destination)
    (destination / "launcher.args").write_text(
        "".join(f"{json.dumps(arg)}\n" for arg in args), encoding="utf-8"
    )


def verify_mods(instance: Path, pack: Path) -> str:
    expected: set[Path] = set()
    with ZipFile(pack) as archive:
        index = table(json.loads(archive.read("modrinth.index.json")), "modpack index")
        files = index.get("files")
        if not isinstance(files, list):
            raise PackError("Modpack index must list resolved files")
        for raw_entry in files:
            entry = table(raw_entry, "modpack file")
            name = field(entry, "path", "modpack file")
            side = table(entry.get("env", {}), name)
            if not name.startswith("mods/") or side.get("client") == "unsupported":
                continue
            installed = safe_path(instance, name)
            expected.add(installed)
            hashes = table(entry.get("hashes"), name)
            if not installed.is_file() or digest(installed, "sha512") != field(
                hashes, "sha512", name
            ):
                raise PackError(f"Mod does not match the candidate: {name}")
        for prefix in ("overrides/", "client-overrides/"):
            for name in archive.namelist():
                if not name.startswith(prefix + "mods/") or not name.endswith(".jar"):
                    continue
                installed = safe_path(instance, name.removeprefix(prefix))
                expected.add(installed)
                if not installed.is_file() or installed.read_bytes() != archive.read(name):
                    raise PackError(f"Bundled mod does not match the candidate: {name}")
    unexpected = set((instance / "mods").glob("*.jar")) - expected
    if unexpected:
        raise PackError(
            "Unexpected installed mod(s): " + ", ".join(sorted(path.name for path in unexpected))
        )
    return digest(pack, "sha256")


def refresh_freight_offer(instance: Path, fixtures: Path) -> None:
    match = re.search(
        r"^freight\.world=([A-Za-z0-9][A-Za-z0-9_.-]{0,99})$",
        fixtures.read_text(),
        re.M,
    )
    if match is None:
        return
    world = safe_path(instance, f"saves/{match[1]}")
    path = safe_path(world, "adq_quests.json")
    offers = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(offers, list) or len(offers) != 1:
        raise PackError("The 0.15.0 freight fixture needs one unaccepted native offer")
    offer = table(offers[0], "freight fixture offer")
    if (
        offer.get("questId") != FREIGHT_OFFER
        or offer.get("acceptedBy") is not None
        or offer.get("cargoPickedUp") is not False
        or offer.get("completed") is not False
    ):
        raise PackError(
            "The 0.15.0 freight fixture was already used or belongs to a different offer"
        )
    offer["creationTime"] = time.time_ns() // 1_000_000
    path.write_text(json.dumps([offer]) + "\n", encoding="utf-8")
    safe_path(world, "adq_cooldowns.json").write_text("{}\n", encoding="utf-8")


def interrupt(_signum: int, _frame: FrameType | None) -> None:
    raise KeyboardInterrupt


def java_environment() -> dict[str, str]:
    excluded = {
        "JAVA_TOOL_OPTIONS",
        "JDK_JAVA_OPTIONS",
        "_JAVA_OPTIONS",
        "CLASSPATH",
        "DISPLAY",
        "WAYLAND_DISPLAY",
        "WAYLAND_SOCKET",
        "XAUTHORITY",
        "PULSE_SERVER",
        "PIPEWIRE_REMOTE",
        "XDG_RUNTIME_DIR",
    }
    return {name: value for name, value in os.environ.items() if name not in excluded} | {
        "ALSOFT_DRIVERS": "null",
        "XDG_SESSION_TYPE": "x11",
        "LIBGL_ALWAYS_SOFTWARE": "1",
    }


def launch(
    argv: Sequence[str], instance: Path, timeout: int, log_path: Path, *, wrapper: str
) -> int:
    environment = java_environment()
    environment["PATH"] = f"{Path(wrapper).parent}{os.pathsep}{environment.get('PATH', os.defpath)}"
    xvfb_log = log_path.with_suffix(".xvfb.log")
    argv = [
        wrapper,
        "-a",
        "-n",
        "121",
        "-e",
        str(xvfb_log),
        "-s",
        "-screen 0 1280x800x24 -nolisten tcp",
        *argv,
    ]
    argv = [executable("timeout"), "--kill-after=10s", str(timeout), *argv]
    with (
        tempfile.TemporaryDirectory(prefix="client-runtime-", dir=instance) as runtime_directory,
        log_path.open("xb") as log,
    ):
        environment["XDG_RUNTIME_DIR"] = runtime_directory
        original_handler = signal.signal(signal.SIGTERM, interrupt)
        try:
            process = subprocess.Popen(  # nosec B603
                argv,
                cwd=instance,
                env=environment,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
                start_new_session=True,
            )
            try:
                return process.wait(timeout=timeout + 15)
            finally:
                terminate_group(process)
        finally:
            signal.signal(signal.SIGTERM, original_handler)


def run_client(
    binary: str,
    instance: Path,
    suite: str,
    cases: Sequence[str],
    deadline: float,
    suffix: str = "",
    *,
    wrapper: str,
) -> dict[str, object]:
    report = safe_path(instance, f"client-report{suffix}.json")
    log = safe_path(instance, f"client-test{suffix}.log")
    remaining = int(deadline - time.monotonic())
    if remaining <= 0:
        raise PackError("The automatic client suite reached its wall-clock limit")
    started = time.monotonic()
    try:
        properties = {
            "suite": suite,
            "cases": ",".join(cases),
            "report": report,
            "fixtures": safe_path(instance, "fixtures.properties"),
        }
        argv = [
            binary,
            *(f"{PREFIX}{name}={value}" for name, value in properties.items()),
        ]
        launch_args = safe_path(instance, "launcher.args")
        exit_code = launch([*argv, f"@{launch_args}"], instance, remaining, log, wrapper=wrapper)
    finally:
        print(f"Client process elapsed: {time.monotonic() - started:.2f} s")
        print(f"Report: {report}\nLog: {log}")
    if exit_code != 0 or not report.is_file():
        raise PackError(f"Client exited with status {exit_code} before producing a complete report")
    result = table(json.loads(report.read_text(encoding="utf-8")), "client test report")
    if result.get("suite") != suite or result.get("complete") is not True:
        raise PackError("The client suite did not finish. See its report and log.")
    return result


def case_passed(report: dict[str, object], name: str) -> bool:
    cases = report.get("cases")
    if not isinstance(cases, list):
        return False
    return any(
        isinstance(case, dict) and case.get("name") == name and case.get("failure") is None
        for case in cases
    )


def log_errors(log: Path) -> dict[str, object]:
    errors: Counter[tuple[str, str, str]] = Counter()
    with log.open(encoding="utf-8", errors="replace") as lines:
        for line in lines:
            match = ERROR_LINE.match(line)
            if match:
                thread, logger, message = match.groups()
                errors[thread, logger, JAVA_IDENTITY.sub("@<id>", message)[:240]] += 1
    return {
        "records": sum(errors.values()),
        "repeated": [
            {"thread": thread, "logger": logger, "message": message, "count": count}
            for (thread, logger, message), count in errors.most_common(12)
            if count > 1
        ],
    }


def main(arguments: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instance", required=True, type=Path)
    parser.add_argument("--template", type=Path, help="Copy a prepared disposable fixture first")
    parser.add_argument("--archive", required=True, type=Path)
    parser.add_argument("--suite", required=True, help="Release version or all")
    parser.add_argument("--case", action="append", default=[], help="Optional individual scenario")
    parser.add_argument("--smoke-peer", choices=("archer", "retreat"))
    parser.add_argument("--language", choices=("en_us", "ru_ru"), help="Test client language")
    parser.add_argument("--java")
    parser.add_argument("--xvfb-run", default="xvfb-run", help="Private X11 launcher executable")
    parser.add_argument("--timeout", type=int, default=1800, help="Wall-clock limit in seconds")
    options = parser.parse_args(arguments)
    try:
        project = Project.discover(Path.cwd())
        wrapper = executable(options.xvfb_run)
        instance = disposable_path(options.instance, project)
        if (
            not re.fullmatch(r"(?:[0-9]+\.[0-9]+\.[0-9]+|all)", options.suite)
            or options.timeout <= 0
        ):
            raise PackError("Use a pack version or all and a positive timeout")
        if any(not re.fullmatch(r"[a-z0-9-]+", case) for case in options.case):
            raise PackError("Invalid scenario name")
        if options.smoke_peer and (
            options.suite != "1.0.0" or options.case != ["smoke-pursuit-network"]
        ):
            raise PackError("A smoke peer requires the dedicated smoke-pursuit-network case")
        if options.case and "smoke-pursuit-network" in options.case and not options.smoke_peer:
            raise PackError("Select the smoke fixture role with --smoke-peer")
        username = "AeroRetreat" if options.smoke_peer == "retreat" else "AeroscapesProbe"
        if options.template is not None:
            clone_template(disposable_path(options.template, project), instance, username=username)
        require_local_files(instance)
        report = safe_path(instance, "client-report.json")
        suite_report = safe_path(instance, "suite-report.json")
        log = safe_path(instance, "client-test.log")
        installed_jar = safe_path(instance, FIXTURE_JAR)
        if report.exists() or suite_report.exists() or log.exists() or installed_jar.exists():
            raise PackError("Use a fresh disposable instance for each measured run")
        launch_args = safe_path(instance, "launcher.args")
        fixtures = safe_path(instance, "fixtures.properties")
        if not fixtures.is_file():
            raise PackError("Missing fixtures.properties in the disposable instance")
        load_args(launch_args, instance, username=username)
        archive_hash = verify_mods(instance, options.archive)
        if options.language:
            settings = safe_path(instance, "options.txt")
            lines = settings.read_text(encoding="utf-8").splitlines() if settings.is_file() else []
            unchanged = [line for line in lines if not line.startswith("lang:")]
            settings.write_text(
                "\n".join([*unchanged, f"lang:{options.language}", ""]),
                encoding="utf-8",
            )
        if options.suite in {"0.15.0", "all"} and (
            not options.case or "freight-journal" in options.case
        ):
            refresh_freight_offer(instance, fixtures)
        binary = java_binary(
            options.java,
            Toolchain.load(project).java_major,
            environment=java_environment(),
        )
        fixture_jar = project.root / "mods/aeroscapes-reimagine/build/libs" / Path(FIXTURE_JAR).name
        shutil.copyfile(fixture_jar, installed_jar)
        print(f"Candidate SHA-256: {archive_hash}", flush=True)
        started = time.monotonic()
        deadline = started + options.timeout
        reports = []
        logs = {"release-scenarios": log}
        phase: str | None = "release-scenarios"
        passed = False
        failure = None
        try:
            result = run_client(
                binary, instance, options.suite, options.case, deadline, wrapper=wrapper
            )
            reports.append(result)
            if (
                options.suite == "all"
                and not options.case
                and case_passed(result, "keeper-waypoint")
            ):
                phase = "waypoint-persistence"
                logs[phase] = safe_path(instance, "client-test-persistence.log")
                reports.append(
                    run_client(
                        binary,
                        instance,
                        options.suite,
                        ["keeper-waypoint-persistence"],
                        deadline,
                        "-persistence",
                        wrapper=wrapper,
                    )
                )
                phase = "waypoint-observer"
                observer = instance.with_name(instance.name + "-observer")
                clone_template(instance, observer, clean_map=True)
                logs[phase] = safe_path(observer, "client-test.log")
                shutil.copyfile(fixture_jar, safe_path(observer, FIXTURE_JAR))
                reports.append(
                    run_client(
                        binary,
                        observer,
                        options.suite,
                        ["keeper-waypoint-observer"],
                        deadline,
                        wrapper=wrapper,
                    )
                )
            passed = all(report.get("passed") is True for report in reports)
            phase = None
        except CLIENT_ERRORS as error:
            failure = error_message(error)
            raise
        finally:
            duration = time.monotonic() - started
            summary = {
                "archiveSha256": archive_hash,
                "suite": options.suite,
                "elapsedMillis": round(duration * 1000),
                "passed": passed,
                "interruptedPhase": phase,
                "failure": failure,
                "runs": reports,
                "logErrors": {
                    name: log_errors(path) for name, path in logs.items() if path.is_file()
                },
            }
            suite_report.write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
            print(f"Client suite elapsed: {duration:.2f} s\nSuite report: {suite_report}")
        if not passed:
            raise PackError("Client suite failed. See the recorded step and screenshot.")
    except CLIENT_ERRORS as error:
        print(error_message(error), file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        return 130
    return 0
