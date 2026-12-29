"""Compile one continuous 64px weave with 16 independent edge masks in both native formats."""
from pathlib import Path
import argparse
import runpy
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
codec = runpy.run_path(str(ROOT / "scripts/install-floor-and-window-textures.py"))
SIZE = 64
# World X increases west, world Y increases south. Match the editor's floor UV axes.
N, E, S, W = 1, 2, 4, 8


def weave(x, y):
    # Four-pixel reeds, knotted at staggered intervals. Wrap grain on the tile period.
    row = y // 4
    u = (x + 8 * (row % 2)) % SIZE
    tone = (177, 219, 207, 212)[y % 4]
    tone += ((row * 13 + (x // 4) * 7 + row * (x // 4)) % 5 - 2) * 2
    if u % 16 == 7:
        tone -= 10 if y % 4 in (1, 2) else 4
    return tone, tone - 41, tone - 112


def compile_mats(check):
    center = [weave(x, y) for y in range(SIZE) for x in range(SIZE)]
    trim = [(66, 62, 59), (89, 89, 55), (135, 128, 64), (81, 75, 47)]
    defs = ET.parse(ROOT / "server/conf/server/defs/TileDef.xml").getroot()
    custom, classic = {}, {}
    for mask in range(16):
        pixels = center.copy()
        for i in range(len(pixels)):
            y, x = divmod(i, SIZE)
            depths = (y, x, SIZE-1-y, SIZE-1-x)
            # Miter the binding where two edges meet. Never rotate the reeds.
            depth = min((d for bit, d in zip((N, E, S, W), depths) if mask & bit), default=SIZE)
            if depth < len(trim):
                pixels[i] = trim[depth]
            else:
                assert pixels[i] == center[i]
        assert sum(a != b for a, b in zip(pixels, center)) == SIZE**2 - (
            SIZE - 4 * (mask & (E | W)).bit_count()) * (SIZE - 4 * (mask & (N | S)).bit_count())
        for base in (84, 100):
            assert [int(c.text) for c in defs[base + mask]] == [95 + mask, 2, 0]
        custom[str(95 + mask)] = codec["custom_record"](str(95 + mask), pixels, sorted(set(pixels)), SIZE)
        classic[str(4140 + mask)] = codec["classic_record"](pixels, SIZE)
    outputs = {}
    for key, records in (("OSAR", custom), ("CLASSIC", classic)):
        path = ROOT / codec[key]
        before = path.read_bytes()
        after = codec["merge_" + key.lower()](before, records)
        expected = {("textures", k): v for k, v in records.items()} if key == "OSAR" else records
        codec["verify_" + key.lower()](before, after, expected)
        if before != after:
            outputs[path] = after
    if outputs and check:
        raise SystemExit("Missing bamboo floor records")
    for path, data in outputs.items():
        path.write_bytes(data)
    print("PASS 16 fixed-weave masks, 32 walkable floors, both archives and previous records")


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("--check", action="store_true")
    compile_mats(cli.parse_args().check)
