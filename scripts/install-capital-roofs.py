#!/usr/bin/env python3
"""Compile three periodic 64 x 64 capital roof materials into both native caches."""

import argparse
from pathlib import Path
import runpy

ROOT = Path(__file__).resolve().parents[1]
codec = runpy.run_path(str(ROOT / "scripts/install-floor-and-window-textures.py"))
SIZE = 64


def grain(x, y):
    # Integer noise makes the native palettes independent of library versions.
    n = (x % SIZE) + SIZE * (y % SIZE)
    n = ((n ^ 313) * 2654435761) & 0xFFFFFFFF
    return ((n ^ (n >> 17)) * 1013904223 >> 19) % 7 - 3


def ramp(dark, light, level):
    level = min(31, max(0, level))
    return tuple(a + ((b - a) * level + 15) // 31 for a, b in zip(dark, light))


def charcoal(x, y):
    # Four courses of rolled ceramic. A rounded lower lip casts its own shadow.
    u, v = x % 16, y % 16
    tone = (4, 12, 20, 23, 24, 23, 22, 21, 19, 17, 16, 15, 14, 13, 11, 9)[u]
    edge = (u * 2 - 15) ** 2 // 66
    if v == 0:
        tone -= 7
    if v == 1:
        tone -= 3
    if v + edge in (12, 13):
        tone += 4
    if v + edge == 14:
        tone -= 6
    if v + edge >= 15:
        tone = tone // 3
    tone += grain(x // 16, y // 16) + grain(x, y) // 2
    return ramp((28, 30, 37), (135, 151, 163), tone)


def bamboo(x, y):
    # Bound split bamboo. Alternating passes of dark cord over and under the slats.
    rib = y // 4
    tone = (5, 21, 24, 16)[y % 4] + grain(11, rib) + grain(x, y) // 2
    if (x + rib * 11) % 32 == 0:
        tone -= 4
    if x % 16 in (1, 2, 3) and (rib + x // 16) % 2 == 0:
        return ramp((48, 32, 21), (163, 117, 60), (7, 22, 4)[x % 16 - 1] + grain(x, y))
    if x % 16 == 2:
        tone -= 6
    return ramp((111, 75, 37), (244, 212, 142), tone)


def shingles(x, y):
    # Staggered split cedar with weathered grain and a narrow exposed butt.
    course = y // 16
    shift = x + (course % 2) * 8
    board = (shift // 16) % 4
    u, v = shift % 16, y % 16
    tone = (
        17 + grain(board, course) + grain(shift, course * 4 + y // 8) + grain(x, y) // 2
    )
    if u == 0:
        tone = 2
    elif u == 1:
        tone += 4
    if v == 0:
        tone = 0
    elif v < 3:
        tone -= 6
    elif v == 15:
        tone += 5
    if u == 7 + grain(course, board) and v > 12 + grain(board, course):
        tone -= 7
    return ramp((48, 37, 33), (174, 149, 120), tone)


def compile_roofs(check):
    custom, classic = {}, {}
    for idx, fn in enumerate((charcoal, bamboo, shingles), 92):
        pixels = [fn(x, y) for y in range(SIZE) for x in range(SIZE)]
        palette = sorted(set(pixels))
        if len(palette) > 256 or {(0, 0, 0), (255, 0, 255)}.intersection(palette):
            raise ValueError(fn.__name__)
        custom[str(idx)] = codec["custom_record"](str(idx), pixels, palette, SIZE)
        classic[str(4137 + idx - 92)] = codec["classic_record"](pixels, SIZE)
    outputs = {}
    for key, records in (("OSAR", custom), ("CLASSIC", classic)):
        path = ROOT / codec[key]
        before = path.read_bytes()
        after = codec["merge_" + key.lower()](before, records)
        desired = (
            {("textures", k): v for k, v in records.items()}
            if key == "OSAR"
            else records
        )
        codec["verify_" + key.lower()](before, after, desired)
        if before != after:
            outputs[path] = after
    if outputs and check:
        raise SystemExit("Missing capital roof records")
    for path, data in outputs.items():
        path.write_bytes(data)
    print("PASS capital roofs 92–94 and native sprites 4137–4139")


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("--check", action="store_true")
    compile_roofs(cli.parse_args().check)
