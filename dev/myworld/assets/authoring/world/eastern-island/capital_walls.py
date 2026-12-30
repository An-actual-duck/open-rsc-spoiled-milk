"""Print a checked level-zero wall patch for the furnished Eastern island study.

Run against the project directory before wall placement. Each TSV row holds
world X, Y, seven replacement tile values, then seven original values.
Local coordinates increase east and south from the capital's northwest tile.
"""

import json
import sys
from pathlib import Path

HIGHWALL = 7 + 1  # Stored boundary channel is one-based.
NORTH, EAST = 4, 5
GAPS = (
    {(x, 1, NORTH) for x in range(42, 46)}
    | {(0, y, EAST) for y in range(25, 28)}
    | {(x, 60, NORTH) for x in range(42, 45)}
)


def outline():
    # Recess the north and west approaches by one tile. Port sentries
    # move to the banner row to keep the wall clear of the market eaves.
    for x in range(85):
        yield x, 1 if 40 <= x <= 47 else 0, NORTH
        yield x, 60, NORTH
    for y in range(60):
        yield 0 if 22 <= y <= 30 else -1, y, EAST
        yield 84, y, EAST
    for x in (39, 47):
        yield x, 0, EAST
    for y in (22, 31):
        yield 0, y, NORTH


def patch(project):
    state = json.loads((project / "project.json").read_bytes())["state"]
    original = {
        (t["x"], t["y"]): t["values"] for t in state["tiles"] if t["level"] == 0
    }
    changed = {}
    for x, y, channel in outline():
        pos = (1276 - x, 255 + y)
        tile = original[pos]
        if tile[channel] or tile[6]:
            raise ValueError(f"Existing wall at {pos}, channel {channel}")
        if (x, y, channel) in GAPS:
            if tile[2] != 29:
                raise ValueError(f"Expected a cobbled approach at {pos}")
            continue
        # Roof support propagates from either end of a wall. In particular,
        # the fish stall would rise if the port entrance were recessed.
        wx, wy = pos
        end = (wx + 1, wy) if channel == NORTH else (wx, wy + 1)
        for vx, vy in (pos, end):
            for rx in (vx - 1, vx):
                for ry in (vy - 1, vy):
                    if original[rx, ry][3]:
                        raise ValueError(f"Wall at {pos} would touch roof at {(rx, ry)}")
        changed.setdefault(pos, tile.copy())[channel] = HIGHWALL
    for pos, values in sorted(changed.items()):
        yield (*pos, *values, *original[pos])


if __name__ == "__main__":
    for row in patch(Path(sys.argv[1])):
        print(*row, sep="\t")
