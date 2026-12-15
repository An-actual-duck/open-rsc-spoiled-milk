#!/usr/bin/env python3
"""Check the built client against the selected world, including the Varrock report."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
client = root / "Client_Base"
profile = json.loads((client / "world-builder-configs/installed-client.json").read_text())
manifest = (client / profile["packageRelativePath"] / "manifest.json").read_bytes()
digest = hashlib.sha256(manifest).hexdigest()
if digest != profile["manifestSha256"]:
    raise SystemExit("Installed client map does not match its profile")
classes = subprocess.check_output(
    [sys.executable, "scripts/workspace-layout.py", "path", "tests", "minimap-manifest", "--mkdir"],
    cwd=root, text=True).strip()
jar = str(client / "Open_RSC_Client.jar")
fixture = Path(__file__).with_name("MinimapManifestFixture.java")
subprocess.run(["javac", "-cp", jar, "-d", classes, str(fixture)], check=True)
subprocess.run(["java", "-cp", os.pathsep.join([classes, jar]), "orsc.MinimapManifestFixture", digest], check=True)
print("PASS packaged minimap world identity, Varrock and Lumbridge terrain and landmarks")
