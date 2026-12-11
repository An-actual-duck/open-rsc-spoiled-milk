#!/usr/bin/env python3
import hashlib
import os
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import unittest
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

    @unittest.skipUnless(os.name == "nt", "requires Windows PowerShell")
    def test_windows_lwjgl_replaces_damaged_cache_and_reuses_verified_files(self):
        temporary = tempfile.TemporaryDirectory(prefix="private lwjgl ")
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        scripts = root / "scripts"
        scripts.mkdir()
        shutil.copy2(ROOT / "scripts/download-lwjgl.ps1", scripts)
        (root / "release").write_text('OS_ARCH="amd64"\n')
        files = [f"{module}-3.3.4{suffix}.jar" for module in ("lwjgl", "lwjgl-glfw", "lwjgl-opengl")
                 for suffix in ("", "-natives-windows")]
        cache = root / "PC_Client/lib/lwjgl"
        cache.mkdir(parents=True)
        contents = b"mock dependency response"
        checksum = hashlib.sha256(contents).hexdigest()
        (scripts / "download-lwjgl.sha256").write_text("".join(f"{checksum}  {name}\n" for name in files))
        for name in files:
            (cache / name).write_bytes(contents)
        damaged = cache / files[0]
        damaged.write_bytes(b"")
        (root / "installer-test.ps1").write_text(
            'function Invoke-WebRequest($Uri, $OutFile, $TimeoutSec, [switch] $UseBasicParsing) {\n'
            '    Add-Content -LiteralPath downloads.log -Value $Uri\n'
            '    [IO.File]::WriteAllBytes($OutFile, [Text.Encoding]::ASCII.GetBytes("mock dependency response"))\n'
            '}\n'
            '& ./scripts/download-lwjgl.ps1 -JavaHome $PWD.Path\n'
        )
        command = ["powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                   "-File", "installer-test.ps1"]
        for _ in range(2):
            result = subprocess.run(command, cwd=root, text=True, capture_output=True, timeout=20)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertEqual(contents, damaged.read_bytes())
        downloads = (root / "downloads.log").read_text().splitlines()
        self.assertEqual(1, len(downloads))
        self.assertTrue(downloads[0].endswith("lwjgl-3.3.4.jar"))

    def test_unix_client_delegates_to_guarded_dev_target(self):
        client = (PRIVATE / "client.sh").read_text(encoding="utf-8")
        self.assertIn(
            'exec "$ROOT_DIR/scripts/run-client.sh" --dev',
            client,
        )
        self.assertIn('MYWORLD_DEV_PORT="$SERVER_PORT"', client)
        self.assertIn('[ "$SERVER_PORT" -eq 43605 ]', client)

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

    def test_windows_server_enables_world_streaming(self):
        self.assertIn("-DbenchmarkJvmArgs=-Dspoiledmilk.desktopWorldStreaming=true",
                      (PRIVATE / "server.bat").read_text(encoding="utf-8"))

    def windows_launcher_fixture(self, port):
        temporary = tempfile.TemporaryDirectory(prefix="private launcher ")
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        scripts = root / "scripts/private-server"
        scripts.mkdir(parents=True)
        for name in ("server-launcher.ps1", "private-server-port.ps1", "server.bat", "client.bat"):
            shutil.copy2(PRIVATE / name, scripts)
        (scripts / "find-jdk.bat").write_text("@exit /b 0\n")
        server = root / "server"
        server.mkdir()
        (server / "myworld.conf").write_text(f"world:\n\tserver_port: {port} # private fixture\n")
        sqlite = server / "inc/sqlite"
        sqlite.mkdir(parents=True)
        (sqlite / "myworld_seed.db").write_bytes(b"fixture seed")
        (root / "Client_Base/Cache").mkdir(parents=True)
        ant = root / "tools/vendor/apache-ant-1.10.5/bin/ant.bat"
        ant.parent.mkdir(parents=True)
        return root, server, ant

    @unittest.skipUnless(os.name == "nt", "requires the Windows batch launcher")
    def test_windows_launchers_use_configured_port_and_allow_software_fallback(self):
        with socket.socket() as old_cache_listener:
            old_cache_listener.bind(("127.0.0.1", 0))
            old_cache_listener.listen()
            old_cache_port = old_cache_listener.getsockname()[1]
            with socket.socket() as probe:
                probe.bind(("127.0.0.1", 0))
                private_port = probe.getsockname()[1]
            root, server, ant = self.windows_launcher_fixture(private_port)
            ant.write_text('@echo off\n>ant-called echo %*\n')
            # Simulate a corrupt cache that the downloader could not repair offline.
            cache = root / "PC_Client/lib/lwjgl"
            cache.mkdir(parents=True)
            (cache / "lwjgl-3.3.4.jar").touch()
            (root / "scripts/download-lwjgl.ps1").write_text("exit 1\n")
            env = {**os.environ, "SPOILED_MILK_OPENGL_PRESENTER": "true"}
            options = dict(cwd=root, env=env, stdin=subprocess.DEVNULL,
                           text=True, capture_output=True, timeout=25)
            result = subprocess.run(["cmd.exe", "/d", "/c", r"scripts\private-server\server.bat"],
                                    **options)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
            self.assertIn("-Dspoiledmilk.desktopWorldStreaming=true", (server / "ant-called").read_text())
            port = root / "Client_Base/Cache/port.txt"
            self.assertEqual(f"{private_port}\n", port.read_text())
            port.write_text(f"{old_cache_port}\n")
            client = subprocess.run(["cmd.exe", "/d", "/c", r"scripts\private-server\client.bat"],
                                    **options)
            self.assertEqual(0, client.returncode, client.stdout + client.stderr)
            self.assertIn(f"localhost:{private_port}", client.stdout)
            self.assertIn("Starting with software graphics.", client.stdout)
            self.assertIn("-Dclient.lib.excludes=lwjgl/**", (port.parents[1] / "ant-called").read_text())
            self.assertEqual(f"{private_port}\n", port.read_text())

    @unittest.skipUnless(os.name == "nt", "requires the Windows batch launcher")
    def test_windows_guard_refuses_busy_port_and_serializes_builds(self):
        occupied = socket.socket()
        self.addCleanup(occupied.close)
        occupied.bind(("127.0.0.1", 0))
        occupied.listen()
        port = occupied.getsockname()[1]
        root, server, ant = self.windows_launcher_fixture(port)
        ant.write_text(
            '@echo off\n'
            '>> ant-called echo %*\n'
            'echo Build output\n'
            'echo Build warning 1>&2\n'
            'powershell.exe -NoProfile -Command "$deadline = (Get-Date).AddSeconds(25); '
            'while ((Get-Date) -lt $deadline -and -not (Test-Path -LiteralPath release-ant)) '
            '{ Start-Sleep -Milliseconds 50 }"\n'
        )
        command = ["cmd.exe", "/d", "/c", r"scripts\private-server\server.bat"]
        options = {"cwd": root, "stdin": subprocess.DEVNULL, "text": True}
        with occupied:
            result = subprocess.run(command, capture_output=True, timeout=15, **options)
            self.assertEqual(1, result.returncode, result.stdout + result.stderr)
            self.assertIn(f"Port {port} is already in use", result.stdout)
            self.assertFalse((server / "inc/sqlite/myworld_dev.db").exists())

        calls = server / "ant-called"
        log = root / "startup.log"
        with log.open("wb") as output:
            first = subprocess.Popen(command, stdout=output, stderr=subprocess.STDOUT, **options)
        try:
            deadline = time.monotonic() + 15
            while first.poll() is None and time.monotonic() < deadline:
                startup = log.read_text(errors="replace")
                if "Build output" in startup and "Build warning" in startup:
                    break
                time.sleep(0.05)
            startup = log.read_text(errors="replace")
            self.assertTrue(calls.exists(), "The first launcher did not reach Ant")
            self.assertIsNone(first.poll(), startup)
            self.assertIn("Build output", startup)
            self.assertIn("Build warning", startup)
            duplicate = subprocess.run(command, capture_output=True, timeout=15, **options)
            self.assertEqual(1, duplicate.returncode, duplicate.stdout + duplicate.stderr)
            self.assertIn("already starting or running", duplicate.stdout)
            self.assertEqual(1, len(calls.read_text().splitlines()))
        finally:
            (server / "release-ant").touch()
            first.wait(timeout=35)
        self.assertEqual(0, first.returncode, log.read_text(errors="replace"))

        retry = subprocess.run(command, capture_output=True, timeout=15, **options)
        self.assertEqual(0, retry.returncode, retry.stdout + retry.stderr)
        self.assertEqual(2, len(calls.read_text().splitlines()))

    @unittest.skipUnless(os.name == "nt", "requires Windows process lifetime management")
    def test_windows_guard_exits_with_inherited_output_pipe(self):
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        root, server, ant = self.windows_launcher_fixture(port)
        ant.write_text(f'@"{sys.executable}" leave_pipe_open.py\n')
        (server / "leave_pipe_open.py").write_text(
            'import subprocess, sys\n'
            'subprocess.Popen([sys.executable, "-c", "import time; time.sleep(45)"],\n'
            '                 stdin=subprocess.DEVNULL, stdout=sys.stdout, stderr=subprocess.DEVNULL)\n'
            'print("Batch finished")\n'
        )
        command = ["powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                   "-File", r"scripts\private-server\server-launcher.ps1"]
        options = dict(cwd=root, stdin=subprocess.DEVNULL, capture_output=True, text=True, timeout=20)
        first = subprocess.run(command, **options)
        self.assertEqual(0, first.returncode, first.stdout + first.stderr)
        self.assertIn("Batch finished", first.stdout)
        self.assertIn("output pipe still open", first.stdout + first.stderr)

        ant.write_text('@echo Restarted on the same port\n')
        retry = subprocess.run(command, **options)
        self.assertEqual(0, retry.returncode, retry.stdout + retry.stderr)
        self.assertIn("Restarted on the same port", retry.stdout)

    @unittest.skipUnless(os.name == "nt", "requires Windows process lifetime management")
    def test_windows_guard_requests_save_after_console_process_exits(self):
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        root, server, ant = self.windows_launcher_fixture(port)
        ant.write_text(f'@"{sys.executable}" listener.py {port}\n')
        (server / "listener.py").write_text(
            'import os, socket, sys, time\n'
            'from pathlib import Path\n'
            'stop = Path(os.environ["SPOILED_MILK_PRIVATE_SHUTDOWN_FILE"])\n'
            'with socket.socket() as listener:\n'
            '    listener.bind(("127.0.0.1", int(sys.argv[1])))\n'
            '    listener.listen()\n'
            '    Path("listener-ready").touch()\n'
            '    until = time.monotonic() + 35\n'
            '    while not stop.exists() and time.monotonic() < until:\n'
            '        time.sleep(0.05)\n'
            '    if stop.exists():\n'
            '        for stream in (sys.stdout, sys.stderr):\n'
            '            stream.write("saving\\n" * 16384)\n'
            '            stream.flush()\n'
            '        time.sleep(0.4)\n'
            '        Path("saved").write_text("latest progress")\n'
        )
        log = root / "launcher.log"
        with log.open("wb") as output:
            launcher = subprocess.Popen(
                ["powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                 "-File", r"scripts\private-server\server-launcher.ps1"], cwd=root,
                stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT,
                creationflags=subprocess.CREATE_NO_WINDOW,
            )
            try:
                deadline = time.monotonic() + 20
                while launcher.poll() is None and not (server / "listener-ready").exists() and time.monotonic() < deadline:
                    time.sleep(0.05)
                self.assertTrue((server / "listener-ready").exists(), log.read_text(errors="replace"))
                launcher.terminate()
                launcher.wait(timeout=10)
                deadline = time.monotonic() + 15
                saved = server / "saved"
                while not saved.exists() and time.monotonic() < deadline:
                    time.sleep(0.05)
                self.assertEqual("latest progress", saved.read_text())
                deadline = time.monotonic() + 5
                while time.monotonic() < deadline:
                    with socket.socket() as listener:
                        listener.settimeout(0.2)
                        if listener.connect_ex(("127.0.0.1", port)) != 0:
                            break
                    time.sleep(0.05)
                else:
                    self.fail("The listener remained open after saving")
                wait = (
                    f'try {{ $mutex = [Threading.Mutex]::OpenExisting("Local\\SpoiledMilk.PrivateServer.{port}") }} '
                    'catch [Threading.WaitHandleCannotBeOpenedException] { exit 0 }; '
                    'if (-not $mutex.WaitOne(5000)) { exit 1 }; $mutex.ReleaseMutex(); $mutex.Dispose()'
                )
                subprocess.run(["powershell.exe", "-NoProfile", "-NonInteractive", "-Command", wait],
                               check=True, timeout=10, cwd=root, stdin=subprocess.DEVNULL)
            finally:
                if launcher.poll() is None:
                    launcher.terminate()
                    launcher.wait(timeout=10)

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
        self.assertEqual("compile-and-run -DconfFile=myworld -DbenchmarkJvmArgs=-Dspoiledmilk.desktopWorldStreaming=true\n", (root / "ant-called").read_text())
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
