#!/usr/bin/env python3
import unittest
import os
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import time
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
PRIVATE = ROOT / "scripts/private-server"
PLAN = ROOT / (
    "docs/myworld/in-progress-work-plans/"
    "world-layer-capacity-exploration-plan.md"
)


class PrivateServerLaunchersTest(unittest.TestCase):
    def test_private_clients_enable_hd_interface(self):
        for name in ("client.bat", "client.sh"):
            with self.subTest(launcher=name):
                self.assertIn("-Dspoiledmilk.nativeHdInterface=true",
                              (PRIVATE / name).read_text(encoding="utf-8"))

    def test_windows_client_prepares_opengl_before_building(self):
        client = (PRIVATE / "client.bat").read_text(encoding="utf-8")
        self.assertLess(client.index('download-lwjgl.ps1" -JavaHome "%JAVA_HOME%"'),
                        client.index('call "%ANT_BIN%" compile-and-run'))

    def test_unix_client_delegates_to_guarded_dev_target(self):
        client = (PRIVATE / "client.sh").read_text(encoding="utf-8")
        self.assertIn(
            'exec "$ROOT_DIR/scripts/run-client.sh" --dev',
            client,
        )
        self.assertNotIn("43605", client)

    def test_unix_server_uses_configured_non_public_endpoint(self):
        server = (PRIVATE / "server.sh").read_text(encoding="utf-8")
        self.assertIn("server_port:", server)
        self.assertIn(
            'printf \'%s\\n\' "$SERVER_PORT" > '
            '"$ROOT_DIR/Client_Base/Cache/port.txt"',
            server,
        )
        self.assertIn(
            "Refusing to launch a private server/client pair on public port",
            server,
        )

    def test_windows_launchers_write_private_port(self):
        client = (PRIVATE / "client.bat").read_text(encoding="utf-8")
        server = (PRIVATE / "server.bat").read_text(encoding="utf-8")
        self.assertIn("localhost:43615", client)
        self.assertNotIn("43605", client)
        self.assertIn("echo 43615", server)
        self.assertNotIn("43605", server)
        for script in (client, server):
            self.assertIn('> "%ROOT_DIR%\\Client_Base\\Cache\\port.txt" echo 43615', script)

    @unittest.skipUnless(os.name == "nt", "requires the Windows batch launcher")
    def test_windows_guard_refuses_busy_port_and_serializes_builds(self):
        temporary = tempfile.TemporaryDirectory(prefix="private launcher ")
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        scripts = root / "scripts/private-server"
        scripts.mkdir(parents=True)
        shutil.copy2(PRIVATE / "server-launcher.ps1", scripts)
        (scripts / "find-jdk.bat").write_text("@exit /b 0\n")
        server = root / "server"
        sqlite = server / "inc/sqlite"
        sqlite.mkdir(parents=True)
        (sqlite / "myworld_seed.db").write_bytes(b"fixture seed")
        (root / "Client_Base/Cache").mkdir(parents=True)
        ant = root / "tools/vendor/apache-ant-1.10.5/bin/ant.bat"
        ant.parent.mkdir(parents=True)
        ant.write_text(
            '@echo off\n'
            '>> ant-called echo %*\n'
            'powershell.exe -NoProfile -Command "$deadline = (Get-Date).AddSeconds(25); '
            'while ((Get-Date) -lt $deadline -and -not (Test-Path -LiteralPath release-ant)) '
            '{ Start-Sleep -Milliseconds 50 }"\n'
        )
        command = ["cmd.exe", "/d", "/c", r"scripts\private-server\server.bat"]
        options = {"cwd": root, "stdin": subprocess.DEVNULL, "text": True}
        with socket.socket() as occupied:
            occupied.bind(("127.0.0.1", 0))
            occupied.listen()
            port = occupied.getsockname()[1]
            launcher = (PRIVATE / "server.bat").read_text(encoding="utf-8")
            (scripts / "server.bat").write_text(launcher.replace("43615", str(port)), encoding="utf-8")
            result = subprocess.run(command, capture_output=True, timeout=15, **options)
            self.assertEqual(1, result.returncode, result.stdout + result.stderr)
            self.assertIn(f"Port {port} is already in use", result.stdout)
            self.assertFalse((sqlite / "myworld_dev.db").exists())

        calls = server / "ant-called"
        first = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, **options)
        try:
            deadline = time.monotonic() + 15
            while not calls.exists() and first.poll() is None and time.monotonic() < deadline:
                time.sleep(0.05)
            self.assertTrue(calls.exists(), "The first launcher did not reach Ant")
            duplicate = subprocess.run(command, capture_output=True, timeout=15, **options)
            self.assertEqual(1, duplicate.returncode, duplicate.stdout + duplicate.stderr)
            self.assertIn("already starting or running", duplicate.stdout)
            self.assertEqual(1, len(calls.read_text().splitlines()))
        finally:
            (server / "release-ant").touch()
            output, _ = first.communicate(timeout=35)
        self.assertEqual(0, first.returncode, output)

        retry = subprocess.run(command, capture_output=True, timeout=15, **options)
        self.assertEqual(0, retry.returncode, retry.stdout + retry.stderr)
        self.assertEqual(2, len(calls.read_text().splitlines()))

    @unittest.skipUnless(os.name == "nt", "requires Windows process lifetime management")
    def test_windows_guard_stops_detached_child_when_launcher_exits(self):
        temporary = tempfile.TemporaryDirectory(prefix="private server lifetime ")
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        shutil.copy2(PRIVATE / "server-launcher.ps1", root)
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        (root / "server.bat").write_text(f'@"{sys.executable}" listener.py {port}\n')
        (root / "listener.py").write_text(
            'import os, socket, subprocess, sys, time\n'
            'from pathlib import Path\n'
            'if len(sys.argv) == 2:\n'
            '    child = subprocess.Popen([sys.executable, __file__, sys.argv[1], "child"],\n'
            '                             creationflags=subprocess.DETACHED_PROCESS)\n'
            '    sys.exit(child.wait())\n'
            'with socket.socket() as server:\n'
            '    server.bind(("127.0.0.1", int(sys.argv[1])))\n'
            '    server.listen()\n'
            '    Path("listener.pid").write_text(str(os.getpid()))\n'
            '    time.sleep(60)\n'
        )

        def listening():
            try:
                with socket.create_connection(("127.0.0.1", port), timeout=0.2):
                    return True
            except OSError:
                return False

        marker = root / "listener.pid"
        log = root / "launcher.log"
        with log.open("wb") as output:
            launcher = subprocess.Popen(
                ["powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                 "-File", "server-launcher.ps1", "-Port", str(port)], cwd=root,
                stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT,
                creationflags=subprocess.CREATE_NO_WINDOW,
            )
        try:
            deadline = time.monotonic() + 15
            while launcher.poll() is None and not marker.exists() and time.monotonic() < deadline:
                time.sleep(0.05)
            self.assertTrue(marker.exists() and listening(), log.read_text(errors="replace"))

            launcher.terminate()
            launcher.wait(timeout=10)
            deadline = time.monotonic() + 10
            while listening() and time.monotonic() < deadline:
                time.sleep(0.05)
            self.assertFalse(listening(), "Detached server is still listening after the launcher exited")
        finally:
            if launcher.poll() is None:
                launcher.terminate()
                launcher.wait(timeout=10)
            if marker.exists() and listening():
                os.kill(int(marker.read_text()), signal.SIGTERM)

    def run_unix_server_fixture(self, port):
        temp = tempfile.TemporaryDirectory(prefix="private-launcher-")
        self.addCleanup(temp.cleanup)
        root = Path(temp.name)
        script = root / "scripts/private-server/server.sh"
        script.parent.mkdir(parents=True)
        shutil.copy2(PRIVATE / "server.sh", script)
        ant = root / "tools/vendor/apache-ant-1.10.5/bin/ant"
        ant.parent.mkdir(parents=True)
        ant.write_text('#!/bin/sh\nprintf "%s\\n" "$*" > "$LAUNCHER_FIXTURE/ant-called"\n')
        (root / "server/inc/sqlite").mkdir(parents=True)
        (root / "server/inc/sqlite/myworld_seed.db").write_bytes(b"fixture seed, never opened")
        (root / "server/myworld.conf").write_text(f"world:\n\tserver_port: {port}\n")
        cache = root / "Client_Base/Cache"
        cache.mkdir(parents=True)
        (cache / "ip.txt").write_text("public.example.invalid\n")
        (cache / "port.txt").write_text("43605\n")
        fake_bin = root / "bin"
        fake_bin.mkdir()
        java = fake_bin / "java"
        java.write_text("#!/bin/sh\nexit 0\n")
        java.chmod(0o755)
        result = subprocess.run(["sh", str(script)], text=True, capture_output=True,
                                env={**os.environ, "PATH": str(fake_bin) + os.pathsep + os.environ["PATH"],
                                     "LAUNCHER_FIXTURE": str(root)}, timeout=15)
        return root, result

    def test_unix_launch_overwrites_old_cache_with_configured_private_port(self):
        root, result = self.run_unix_server_fixture(43617)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertEqual("43617\n", (root / "Client_Base/Cache/port.txt").read_text())
        self.assertEqual("localhost\n", (root / "Client_Base/Cache/ip.txt").read_text())
        self.assertEqual("compile-and-run -DconfFile=myworld\n", (root / "ant-called").read_text())
        self.assertEqual(b"fixture seed, never opened", (root / "server/inc/sqlite/myworld_dev.db").read_bytes())

    def test_unix_launch_refuses_public_port_before_mutating_local_state(self):
        root, result = self.run_unix_server_fixture(43605)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("Refusing to launch", result.stdout)
        self.assertEqual("43605\n", (root / "Client_Base/Cache/port.txt").read_text())
        self.assertEqual("public.example.invalid\n", (root / "Client_Base/Cache/ip.txt").read_text())
        self.assertFalse((root / "ant-called").exists())
        self.assertFalse((root / "server/inc/sqlite/myworld_dev.db").exists())

    def test_plan_records_discarded_live_target_and_correction(self):
        plan = PLAN.read_text(encoding="utf-8")
        self.assertIn(
            "the first attempted schema-v58 route was discarded",
            plan,
        )
        self.assertIn("Private-route correction:", plan)


if __name__ == "__main__":
    unittest.main()
