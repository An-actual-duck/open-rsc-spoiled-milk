"""Run after compiling Client_Base with the compile-classes Ant target."""
from pathlib import Path
import runpy
import subprocess
import tempfile
import os

root = Path(__file__).resolve().parents[2]
archive = runpy.run_path(str(root / 'scripts/import-native-scenery.py'))
entries = archive['archive_entries']((root / 'Client_Base/Cache/video/models.orsc').read_bytes())
model = next(b for h,b in entries if int.from_bytes(h[:4], 'big') == archive['name_hash']('drape_winter_ivy.ob3'))
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp) / 'ivy.ob3'
    path.write_bytes(model)
    cp = os.pathsep.join([tmp, str(root / 'Client_Base/build'), str(root / 'PC_Client/lib/*')])
    subprocess.run(['javac', '-proc:none', '-cp', cp, '-d', tmp,
                    str(Path(__file__).with_name('TerrainDrapeFixture.java'))], check=True)
    subprocess.run(['java', '-cp', cp, 'orsc.graphics.three.TerrainDrapeFixture', str(path)], check=True)
