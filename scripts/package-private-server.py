#!/usr/bin/env python3
"""Build a private world from an official universal player ZIP and its tagged server source."""
import argparse
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import sqlite3
import subprocess
import tarfile
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
TEMPLATES = ROOT / "release/private-server"
LAUNCHERS = ("Play Spoiled Milk.cmd", "play-spoiled-milk.sh", "Play Spoiled Milk.command")
PAYLOAD_FILES = {"Spoiled_Milk_Client.jar", "LICENSE", "ASSET-SOURCES.txt", "VERSION.txt",
                 "SOURCE-COMMIT.txt", "world-builder-configs/installed-client.json",
                 "Cache/ip.txt", "Cache/port.txt", "Cache/config.txt"}
PAYLOAD_TREES = ("Cache/audio/", "Cache/video/", "runtime/", "world-builder/packages/")


def git(*args):
    return subprocess.check_output(["git", "-C", ROOT, *args], text=True).strip()


def stage_player(archive, build, client):
    # Keep the stock game, JVM options and OS launchers. Public updaters would
    # replace private endpoints and could upgrade a client ahead of its server.
    payload = build / "Client_Base"
    for entry in archive.infolist():
        if not entry.filename.startswith("Spoiled Milk/"):
            raise ValueError("Unexpected top-level path in the universal player ZIP")
        name = entry.filename.removeprefix("Spoiled Milk/")
        if entry.is_dir():
            continue
        if name in LAUNCHERS:
            target = client / name
        elif name.startswith("game-files/"):
            relative = name.removeprefix("game-files/")
            if relative not in PAYLOAD_FILES and not relative.startswith(PAYLOAD_TREES):
                continue
            if ".." in PurePosixPath(relative).parts or re.search(r"[:\\]", relative):
                raise ValueError(f"Invalid player ZIP path: {name}")
            target = payload / relative
        else:
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        with archive.open(entry) as src, target.open("xb") as dst:
            shutil.copyfileobj(src, dst)
    for name in LAUNCHERS:
        path = client / name
        if name.endswith(".cmd"):
            path.write_bytes(path.read_text().replace("\n", "\r\n").encode())
        else:
            path.chmod(0o755)
    for name in PAYLOAD_FILES | {"runtime/bin/java.exe", "runtime/release"}:
        if not (payload / name).is_file():
            raise ValueError(f"Missing player payload: {name}")
    (payload / "Cache/ip.txt").write_text("127.0.0.1\n")
    (payload / "Cache/port.txt").write_text("43615\n")


def stage_server(commit, build, server):
    primary = "server/world-builder-configs/primary.json"
    selected = json.loads(git("show", f"{commit}:{primary}"))["serverMapRelativePath"]
    if not re.fullmatch(r"server/world-builder/packages/[0-9a-f]{64}/package", selected):
        raise ValueError("Unexpected server map selection")
    # Export only committed inputs. A maintainer's database, keys, overrides
    # and previous compilation output never enter this build directory.
    paths = [primary, selected, "runtime-contract", "tools/vendor/apache-ant-1.10.5",
             "server/src", "server/plugins", "server/build.xml", "server/lib",
             "server/conf/server", "server/database/sqlite", "server/database/mysql/queries",
             "server/database/sql_queries.xsd",
             "server/inc/sqlite/myworld_seed.db", "server/myworld.conf", "server/badwords.txt",
             "server/goodwords.txt", "server/globalrules.txt", "server/alertwords.txt"]
    with tempfile.TemporaryFile() as tar:
        subprocess.run(["git", "-C", ROOT, "archive", commit, "--", *paths], stdout=tar, check=True)
        tar.seek(0)
        with tarfile.open(fileobj=tar) as snapshot:
            snapshot.extractall(build, filter="data")
    selection = json.loads(subprocess.check_output(
        ["python3", ROOT / "scripts/installed-map-selection.py", build]))
    source = build / "server"
    ant = build / "tools/vendor/apache-ant-1.10.5"
    subprocess.run(["sh", ant / "bin/ant", "compile_core", "compile_plugins"], cwd=source,
                   env={**os.environ, "ANT_HOME": str(ant)}, check=True)

    for name in ("core.jar", "core-gameplay-overlay.jar", "plugins.jar", "lib", "conf", "database",
                 "badwords.txt", "goodwords.txt", "globalrules.txt", "alertwords.txt"):
        (source / name).rename(server / name)
    Path(selection["serverPackage"]).rename(server / "map")
    seed = source / "inc/sqlite/myworld_seed.db"
    with sqlite3.connect(seed.as_uri() + "?mode=ro", uri=True) as db:
        if db.execute("select count(*) from players").fetchone()[0] or db.execute(
                "pragma integrity_check").fetchone()[0] != "ok":
            raise ValueError("Expected a healthy, empty-account seed database")
    saves = server / "inc/sqlite"
    saves.mkdir(parents=True)
    seed.rename(saves / seed.name)
    world = (source / "myworld.conf").read_text()
    # connections.conf is loaded first and owns the few host-facing settings.
    host_settings = ("server_bind_address", "server_port", "server_name", "server_name_welcome", "welcome_text")
    world = re.sub(r"(?m)^[ \t]*(?:" + "|".join(host_settings) + r"):[^\n]*\n", "", world)
    for key, value in {"db_name": "private_world", "want_feature_websockets": "false",
                       "layered_native_terrain_package_path": "map",
                       "layered_native_terrain_manifest_sha256": selection["manifestSha256"]}.items():
        world, count = re.subn(r"(?m)^([ \t]*)" + key + r":.*$", r"\g<1>" + key + ": " + value, world)
        if count != 1:
            raise ValueError(f"Expected one {key} setting in the release world profile")
    (server / "myworld.conf").write_text(world)
    for name in ("connections.conf", "server.args", "start-server.sh", "SETUP.txt"):
        shutil.copy2(TEMPLATES / name, server / name)
    shutil.copy2(server / "start-server.sh", server / "Start Server.command")
    (server / "Start Server.cmd").write_bytes(
        (TEMPLATES / "Start Server.cmd").read_text().replace("\n", "\r\n").encode())
    payload = build / "Client_Base"
    shutil.copytree(payload / "runtime", server / "runtime")
    for name in ("LICENSE", "ASSET-SOURCES.txt", "VERSION.txt", "SOURCE-COMMIT.txt"):
        shutil.copy2(payload / name, server / name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("player_zip", type=Path, help="official spoiled-milk-client.zip")
    parser.add_argument("--output", type=Path, help="destination ZIP (must be new)")
    args = parser.parse_args()
    with zipfile.ZipFile(args.player_zip) as archive:
        prefix = "Spoiled Milk/game-files/"
        version = archive.read(prefix + "VERSION.txt").decode().strip()
        if not re.fullmatch(r"v\d+\.\d+\.\d+(?:-alpha\.\d+)?", version):
            raise ValueError("Invalid player version")
        commit = git("rev-parse", "--verify", f"refs/tags/{version}^{{commit}}")
        if archive.read(prefix + "SOURCE-COMMIT.txt").decode().strip() != commit:
            raise ValueError("Player source commit must match the local release tag")
        if args.output:
            output = args.output.resolve()
        else:
            directory = subprocess.check_output(
                ["python3", ROOT / "scripts/workspace-layout.py", "path", "releases", version],
                cwd=ROOT, text=True).strip()
            output = Path(directory) / "spoiled-milk-private-server.zip"
        if output.exists():
            raise FileExistsError(output)
        output.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=output.parent) as scratch:
            build = Path(scratch)
            bundle = build / "Spoiled Milk Private"
            client, server = bundle / "client", bundle / "server"
            client.mkdir(parents=True)
            server.mkdir()
            stage_player(archive, build, client)
            stage_server(commit, build, server)
            (build / "Client_Base").rename(client / "game-files")
            shutil.copy2(TEMPLATES / "START-HERE.txt", bundle / "START-HERE.txt")
            shutil.copy2(TEMPLATES / "CONNECT.txt", client / "CONNECT.txt")
            packed = shutil.make_archive(str(build / "complete"), "zip", build, bundle.name)
            os.link(packed, output)  # Publish a complete archive without replacing an existing build.
    print(output)


if __name__ == "__main__":
    main()
