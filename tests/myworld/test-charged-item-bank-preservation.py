"""Exercise actual inventory and bank methods inside an isolated game fixture."""
from pathlib import Path
import os
import subprocess
import tempfile
import sys

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "output/tests/persistent-charges"
JAVA = Path(os.environ.get("JAVA_HOME", "/home/justin/jdk8u482-b08")) / "bin"


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        runtime = Path(tmp) / "runtime"
        subprocess.run([sys.executable, "tests/myworld/prepare-cleric-well-fixture.py", str(runtime)],
                       cwd=ROOT, check=True, stdout=subprocess.DEVNULL)
        classpath = os.pathsep.join([tmp, str(ROOT/"server/core-gameplay-overlay.jar"),
                                    str(ROOT/"server/core.jar"), str(ROOT/"server/plugins.jar"), str(ROOT/"server/lib/*")])
        tests = ["BankOrganizationFixture", "ItemChargeTransferFixture"]
        subprocess.run([str(JAVA/"javac"), "-proc:none", "-sourcepath", "server/test", "-cp", classpath, "-d", tmp,
                        *["server/test/com/openrsc/server/combat/" + name + ".java"
                          for name in ["CurrentCombatHarness", "MarketAtomicityFixture", *tests]]], cwd=ROOT, check=True)
        for name in tests:
            subprocess.run([str(JAVA/"java"), "-Xmx512m", "-Dspoiledmilk.test.itemCharges=true",
                            "-cp", classpath, "com.openrsc.server.combat." + name],
                           cwd=runtime, check=True, timeout=100)
        for name, enabled, modes in [
            ("charges", True, ["charges"]),
            ("bank-tabs", False, ["bank-tabs"]),
            ("charged-bank-tabs", True, ["bank-tabs"]),
            ("trade-before", True, ["crash-trade-before", "recover-trade-before"]),
            ("trade-after", True, ["crash-trade", "recover-trade"]),
            ("ordinary", False, ["test", "crash-before", "recover-before", "crash", "recover"]),
        ]:
            env = dict(os.environ, MARKET_TEST_JDBC="jdbc:sqlite:" + str(Path(tmp)/(name+".sqlite")),
                       MARKET_TEST_USER="", MARKET_TEST_PASSWORD="")
            for mode in modes:
                status = subprocess.run([str(JAVA/"java"), "-Xmx512m",
                                         "-Dspoiledmilk.test.itemCharges=" + str(enabled).lower(),
                                         "-cp", classpath, "com.openrsc.server.combat.MarketAtomicityFixture", mode],
                                        cwd=runtime, env=env, timeout=100)
                if status.returncode != (77 if mode.startswith("crash") else 0):
                    raise RuntimeError(f"{mode} exited with {status.returncode}")



if __name__ == "__main__":
    main()
