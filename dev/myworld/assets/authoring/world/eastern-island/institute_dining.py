"""Add the lakeside dining hall to the furnished Institute editor study."""

import argparse
import json
from pathlib import Path

from institute import cells, walk, spur, lots
from institute_build import (
    around,
    corners,
    edge,
    slope,
    NORTH,
    SOUTH,
    WEST,
    MAT,
    PAPER,
    CEDAR,
    COBBLE,
)

DINING = cells((1268, 1264, 232, 235))
KITCHEN = cells((1268, 1267, 236, 238))
HALL = DINING | KITCHEN
DOOR = (1269, 235, 1)
BRICK = 30
LANE = cells((1272, 1269, 235, 235))


def grade(t):
    pad = {v for p in HALL for v in corners(p)}
    # Preserve the lake bed, cliff edges, existing foundations and uphill trail.
    patch = cells((1270, 1261, 230, 241))
    fixed = {
        v
        for p in cells((1271, 1260, 229, 242))
        if t[p][2] or p in walk
        for v in corners(p)
    }
    assert pad <= patch - fixed

    # Follow the existing bank where it is higher. Taper toward water over
    # two to three vertices without lifting even one corner of a water tile.
    def distance(p, q):
        return max(abs(p[0] - q[0]), abs(p[1] - q[1]))

    for p in patch - fixed:
        if p in pad:
            t[p][0] = 52
        else:
            nearby = min(distance(p, v) for v in pad)
            if nearby <= 2:
                rise = 32 if nearby == 1 else 12
                cap = min(t[v][0] + 26 * distance(p, v) for v in fixed)
                t[p][0] = max(t[p][0], min(rise, cap))
    assert all(t[v][0] == 52 for v in pad)


def build(project):
    state = json.loads((project / "project.json").read_bytes())["state"]
    base = {(r["x"], r["y"]): r["values"] for r in state["tiles"] if r["level"] == 0}
    t = {p: row.copy() for p, row in base.items()}
    for entry in state["placements"]:
        if entry["level"] == 0:
            position = entry["row"].get("position") or entry["row"]["start"]
            assert (position["x"], position["y"]) not in HALL | LANE | {
                (1269, 234),
                (1269, 236),
            }
    grade(t)
    changed = {p for p in t if t[p] != base[p]}
    touched = {(x - i, y - j) for x, y in changed for i in (0, 1) for j in (0, 1)}
    assert not touched.intersection(walk)
    assert all(
        not base[p][2] and slope(t, p) <= max(29, slope(base, p)) for p in touched
    )
    for p in HALL:
        mask = sum(1 << i for i, q in enumerate(around(p)) if q not in DINING)
        t[p][2:4] = [MAT + mask if p in DINING else BRICK, CEDAR]
        for q in around(p):
            if q not in HALL and edge(p, q) != DOOR:
                x, y, side = edge(p, q)
                t[x, y][4 + side] = PAPER
    for p in LANE:
        t[p][2] = COBBLE
        assert slope(t, p) <= 10
    assert all(not any(base[p][2:]) for p in t if t[p] != base[p])
    assert all(t[p] == base[p] for p in walk + spur)
    assert all(t[p] == base[p] for lot in lots.values() for p in cells(lot))

    scenery = {
        (1266, 232): (1396, SOUTH),  # Hanging scroll at the head of the aisle
        (1269, 234): (1395, WEST),
        (1269, 236): (1395, WEST),
        (1267, 237): (1401, NORTH),  # Two-by-two sunken hearth
        (1264, 235): (1426, WEST),  # Prep counter
    }
    solid = cells((1268, 1267, 237, 238)) | {(1264, 235)}
    for x in (1264, 1267):
        scenery[x, 233] = 1397, SOUTH
        for seat in (x, x + 1):
            solid.add((seat, 233))
            scenery[seat, 232] = 1400, SOUTH
            scenery[seat, 234] = 1400, NORTH
    # Walk from the existing east residence path to every seat and work tile.
    area = HALL | LANE
    for opened in (False, True):
        seen = {(1273, 235)}
        todo = list(seen)
        while todo:
            p = todo.pop()
            for q in around(p):
                if q not in area or q in seen or q in solid:
                    continue
                x, y, d = k = edge(p, q)
                if t[x, y][4 + d] or (k == DOOR and not opened):
                    continue
                seen.add(q)
                todo.append(q)
        assert seen == {(1273, 235)} | LANE | (HALL - solid if opened else set())
    print(
        len(changed),
        "graded vertices,",
        len(HALL),
        "roof tiles,",
        len(scenery),
        "objects. Closed door, open door, seats, hearth and approach verified.",
    )
    return base, t, scenery


def write(project, out):
    if not __debug__ or out.resolve().is_relative_to(project.resolve()):
        raise ValueError("Use assertions and an output file outside the save")
    base, t, scenery = build(project)
    with out.open("w") as f:
        for p in sorted(t):
            if t[p] != base[p]:
                print("tile", *p, *t[p], *base[p], sep="\t", file=f)
        for p, (kind, d) in sorted(scenery.items()):
            print("scenery", *p, kind, d, sep="\t", file=f)
        print("boundaries", *DOOR[:2], 230, DOOR[2], sep="\t", file=f)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    write(args.project, args.out)
