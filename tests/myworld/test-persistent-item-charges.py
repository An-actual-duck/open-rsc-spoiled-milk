"""Run the charge-state fixture with a freshly compiled server and disposable SQLite."""
import os
from pathlib import Path
import subprocess
import tempfile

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
        run("java", "-cp", classpath, "com.openrsc.server.model.container.ItemChargesTest")


if __name__ == "__main__":
    main()
