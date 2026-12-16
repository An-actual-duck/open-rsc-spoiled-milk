"""Prepare a new SQLite database for offline cutover. Never replace the source."""
import argparse
import os
from pathlib import Path
import sqlite3
import subprocess
from contextlib import closing

ROOT = Path(__file__).resolve().parents[1]


def check(db):
    if db.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
        raise RuntimeError("SQLite integrity check failed")
    if not db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='itemstatuses'").fetchone():
        raise RuntimeError("Expected an unprefixed Spoiled Milk SQLite database")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    source = args.source.resolve(strict=True)
    dest = args.destination.absolute()
    os.umask(0o077)
    with closing(sqlite3.connect(source.as_uri() + "?mode=ro", uri=True)) as db:
        check(db)
        dest.touch(mode=0o600, exist_ok=False)
        with closing(sqlite3.connect(dest)) as copy:
            db.backup(copy)
            copy.execute("PRAGMA journal_mode=DELETE")
    cp = os.pathsep.join(["core-gameplay-overlay.jar", "core.jar", "plugins.jar", "lib/*"])
    subprocess.run(["java", "-cp", cp, "com.openrsc.server.database.ItemChargeOffline",
                    "--convert-copy", str(dest)], cwd=ROOT / "server", check=True)
    with closing(sqlite3.connect(dest)) as db:
        check(db)
        if db.execute("SELECT version_id FROM item_charge_version").fetchall() != [(1,)]:
            raise RuntimeError("Missing conversion marker")
    print("PASS offline copy verified. Original remains in place.")


if __name__ == "__main__":
    main()
