"""Run the charge-state fixture with a freshly compiled server and disposable SQLite."""
import os
from pathlib import Path
import subprocess
import tempfile
import sqlite3

ROOT = Path(__file__).resolve().parents[2]


def run(*args):
    return subprocess.run(args, cwd=ROOT, check=True)


def main():
    output = subprocess.check_output(
        ["python3", "scripts/workspace-layout.py", "path", "tests", "persistent-charges", "--mkdir"],
        cwd=ROOT, text=True).strip()
    with tempfile.TemporaryDirectory(dir=ROOT / output) as classes:
        classpath = os.pathsep.join([classes, "server/core-gameplay-overlay.jar", "server/core.jar",
                                    "server/plugins.jar", "server/lib/*"])
        run("javac", "-proc:none", "-cp", classpath, "-d", classes,
            "server/test/com/openrsc/server/model/container/ItemChargesTest.java")
        database = Path(classes) / "charges.sqlite"
        db = sqlite3.connect(database)
        try:
            for script in ("core.sqlite", "addons/add_equipment_tab.sqlite", "addons/add_auctionhouse.sqlite"):
                db.executescript((ROOT / "server/database/sqlite" / script).read_text())
        finally:
            db.close()
        run("java", "-cp", classpath, "com.openrsc.server.model.container.ItemChargesTest", str(database))


if __name__ == "__main__":
    main()
