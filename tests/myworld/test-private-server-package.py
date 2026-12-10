#!/usr/bin/env python3
"""Check an assembled private server ZIP against its released player ZIP on Linux."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile


def check_package(bundle, player):
    root = "Spoiled Milk Private/"
    game = root + "client/game-files/"
    server = root + "server/"
    for name in ("Spoiled_Milk_Client.jar", "SOURCE-COMMIT.txt", "VERSION.txt"):
        assert bundle.read(game + name) == player.read("Spoiled Milk/game-files/" + name), name
    assert bundle.read(game + "Cache/ip.txt").strip() == b"127.0.0.1"
    assert bundle.read(game + "Cache/port.txt").strip() == b"43615"
    conf = bundle.read(server + "connections.conf").decode().splitlines()
    assert "server_bind_address: 127.0.0.1" in conf and "server_port: 43615" in conf
    for backend in ("mysql", "sqlite"):  # SQLite also loads inherited MySQL query definitions.
        for query in ("bank_presets", "item", "patches", "player"):
            assert bundle.read(server + f"database/{backend}/queries/{query}.xml")
    assert server + "inc/sqlite/private_world.db" not in bundle.namelist()

    # Exercise first launch and relaunch through the shell entry point without starting a JVM.
    with tempfile.TemporaryDirectory() as temp:
        folder = Path(temp)
        for name in ("start-server.sh", "inc/sqlite/myworld_seed.db"):
            bundle.extract(server + name, folder)
        stub = folder / "java"
        stub.write_text("#!/bin/sh\nexit 0\n")
        stub.chmod(0o755)
        launcher = ["sh", folder / server / "start-server.sh"]
        env = {**os.environ, "PATH": str(folder) + os.pathsep + os.environ["PATH"]}
        subprocess.run(launcher, cwd=temp, env=env, check=True)
        saves = folder / server / "inc/sqlite"
        database = saves / "private_world.db"
        assert database.read_bytes() == (saves / "myworld_seed.db").read_bytes()
        database.write_bytes(b"existing world")
        subprocess.run(launcher, cwd=temp, env=env, check=True)
        assert database.read_bytes() == b"existing world"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("private_zip")
    parser.add_argument("player_zip")
    args = parser.parse_args()
    with ZipFile(args.private_zip) as bundle, ZipFile(args.player_zip) as player:
        check_package(bundle, player)
    print("Private server package checks passed.")
