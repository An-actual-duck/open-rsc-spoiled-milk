#!/usr/bin/env python3
"""Additive definition guard plus offline actual maintained Java geometry checks."""
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
PATH = "server/conf/server/defs/DoorDef.xml"
BASE = "eb89c714ec1d8570b13783cd5b09ea1f5ddfa47a"
before = list(ET.fromstring(subprocess.check_output(["git", "show", BASE+":"+PATH], cwd=ROOT)))
after = list(ET.parse(ROOT/PATH).getroot())
assert len(before)==216 and len(after)>=220
for wall_id, (a, b) in enumerate(zip(before, after)):
    original = [(x.tag, x.text) for x in a]
    if wall_id == 6:
        assert a.findtext("name") == "Stained glass window"
        assert [a.findtext(key) for key in ("modelVar2", "modelVar3")] == ["18", "18"]
        original = [(tag, "76" if tag in ("modelVar2", "modelVar3") else value)
                    for tag, value in original]
    if wall_id == 126:
        assert a.findtext("name") == "plankswindow"
        assert [a.findtext(key) for key in ("modelVar2", "modelVar3")] == ["45", "45"]
        original = [(tag, "75" if tag in ("modelVar2", "modelVar3") else value)
                    for tag, value in original]
    assert original == [(x.tag, x.text) for x in b], f"Existing boundary definition changed: {wall_id}"
for offset, texture in enumerate(range(77, 81)):
    d = after[216 + offset]
    assert [d.findtext(k) for k in ("modelVar1", "doorType", "unknown")] == ["275", "1", "0"]
    assert [d.findtext(k) for k in ("modelVar2", "modelVar3")] == [str(texture), str(texture)]
    for field in ("wallLowerHeight", "wallUpperFront", "wallUpperBack"):
        assert d.findtext(field) is None, f"Tall stone window has an extra material band: {216 + offset}"
build = ROOT/"Client_Base/build"
assert (build/"orsc/graphics/three/World.class").is_file(), "Build the maintained client first: ./scripts/build-client.sh"
with tempfile.TemporaryDirectory(prefix="tall-window-tests-") as directory:
    cp = str(build)+":"+str(ROOT/"server/core.jar")+":"+str(ROOT/"server/lib/*")
    subprocess.run(["javac","-cp",cp,"-d",directory,str(ROOT/"server/src/com/openrsc/server/external/DoorDef.java"),str(ROOT/"server/test/com/openrsc/server/io/TallStoneWindowTest.java"),str(ROOT/"server/test/com/openrsc/server/io/StoneDoorSurroundTest.java")],check=True,cwd=ROOT)
    for test in ("TallStoneWindowTest","StoneDoorSurroundTest"):
        subprocess.run(["java","-Xmx384m","-Djava.awt.headless=true","-cp",directory+":"+cp,"com.openrsc.server.io."+test,str(ROOT/PATH)],check=True,cwd=ROOT)
print("PASS four seamless tall windows, historical boundary definitions, and doorway headers")
