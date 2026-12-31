"""Prepare one reversible layer-zero Mystic Arts Institute edit for the island study."""

import argparse
from pathlib import Path
from random import Random

from institute import cells, lots, survey, walk, lanes, spur, cave, foot

# X decreases to the east. The higher coordinate owns a shared wall edge.
NORTH, EAST, SOUTH, WEST = 0, 2, 4, 6
PAPER, MAT, COBBLE, SLATE, CEDAR = 230, 101, 29, 8, 10
DOORS = {
    (1276, 233, 0): 231,
    (1277, 233, 0): 232,
    (1280, 236, 0): 230,
    (1273, 236, 0): 230,
}


def around(p):
    x, y = p
    return ((x, y - 1), (x - 1, y), (x, y + 1), (x + 1, y))


def edge(p, q):
    return max(p[0], q[0]), max(p[1], q[1]), int(p[0] != q[0])


def corners(p):
    x, y = p
    return ((x, y), (x + 1, y), (x, y + 1), (x + 1, y + 1))


def slope(t, p):
    z = [t[q][0] for q in corners(p)]
    return max(z) - min(z)


def grade(t):
    # Control the height of every shared vertex under the roofs and doorways.
    # The cross lane sits on the lower bench. The climb starts beyond the east wall.
    anchors = {}

    def pin(x1, x2, y, z):
        for x in range(x1, x2 + 1):
            assert (x, y) not in anchors or anchors[x, y] == z
            anchors[x, y] = z

    for y in range(228, 234):
        pin(1273, 1281, y, 76)
    for y, z in enumerate((76, 68, 60, 52), 233):
        if y < 235:
            pin(1270, 1281, y, z)
        else:
            pin(1272, 1282, y, z)
    for y in range(236, 241):
        pin(1271, 1275, y, 52)
        pin(1279, 1283, y, 52)
    # Both corners on each side of the bend share the same elevation.
    for y, z in enumerate((142, 136, 129, 122, 116, 105), 222):
        pin(1269 if y < 227 else 1270, 1270, y, z)
    pin(1271, 1271, 227, 105)
    pin(1272, 1273, 227, 90)
    pin(1272, 1272, 228, 86)
    pin(1271, 1271, 241, 40)
    for y, z in enumerate((96, 88, 84, 81, 78), 228):
        pin(1270, 1271, y, z)

    # Fade each pad into existing ground over three vertices. No water edges,
    # cliff access flags, existing roads or building foundations may move.
    domain = cells((1286, 1266, 219, 243))
    fixed = {
        p
        for p in domain
        if any(
            t[x, y][2] != 0 or any(t[x, y][3:])
            for x in (p[0], p[0] - 1)
            for y in (p[1], p[1] - 1)
        )
    }
    assert not anchors.keys() & fixed, anchors.keys() & fixed
    delta = {p: z - t[p][0] for p, z in anchors.items()}
    for _ in range(3):
        for p in sorted(
            {q for v in delta for q in around(v)} & domain - fixed - delta.keys()
        ):
            delta[p] = 0
    free = delta.keys() - anchors.keys()
    # Weight the unmodified terrain by 0.6 alongside the four neighbours.
    for _ in range(24):
        delta.update({p: sum(delta.get(q, 0) for q in around(p)) / 4.6 for p in free})
    return {p: t[p][0] + round(d) for p, d in delta.items() if round(d)}


def build(project):
    base = survey(project)
    t = dict(base)

    def edit(p):
        if t[p] is base[p]:
            assert base[p][2] == 0 and not any(base[p][3:]), p
            t[p] = base[p].copy()
        return t[p]

    heights = grade(base)
    for p, h in heights.items():
        edit(p)[0] = h
    affected = {(x - i, y - j) for x, y in heights for i in (0, 1) for j in (0, 1)}
    assert all(t[p][2] == 0 and slope(t, p) <= 28 for p in affected), [
        (p, slope(t, p)) for p in affected if slope(t, p) > 28
    ]

    inside = set()
    walls = set()
    for name, box in lots.items():
        room = cells(box)
        inside.update(room)
        assert len({t[q][0] for p in room for q in corners(p)}) == 1
        for p in room:
            mask = 0
            for i, q in enumerate(around(p)):
                if q in room:
                    continue
                mask |= 1 << i
                x, y, d = k = edge(p, q)
                if k not in DOORS:
                    walls.add(k)
                    edit((x, y))[4 + d] = PAPER
            edit(p)[2:4] = [MAT + mask, SLATE if name == "Library" else CEDAR]

    scenery = {}
    solid = set()
    used = set()

    def put(kind, x, y, d=SOUTH):
        # Anchor at the lowest X,Y of each footprint.
        width, height = {1432: (2, 1), 1397: (2, 1), 1433: (1, 2)}.get(kind, (1, 1))
        footprint = cells((x + width - 1, x, y, y + height - 1))
        assert not footprint & used and all(base[p][2] == 0 for p in footprint)
        assert footprint <= inside or not footprint & inside
        if kind in (1395, 1396, 1432):
            for p in footprint:
                assert edge(p, around(p)[(d // 2 + 2) % 4]) in walls
        if kind not in (1395, 1396, 1398):
            solid.update(footprint)
        used.update(footprint)
        scenery[x, y] = kind, d

    for x in range(1273, 1281, 2):
        put(1432, x, 228)
    for x in (1274, 1278):
        put(1397, x, 230)
        put(1398, x, 231, NORTH)
        put(1398, x + 1, 231, NORTH)
    for x, d in ((1273, WEST), (1280, EAST)):
        put(1396, x, 230, d)
    for x in (1275, 1278):
        put(1395, x, 233)
    for x in (1274, 1279):
        put(1393, x, 234)
    for e in (1271, 1279):
        for x in (e, e + 3):
            put(1433, x, 238, NORTH)
        put(1396, e + 1, 239, NORTH)
        put(1395, e if e == 1271 else e + 3, 236, SOUTH)

    # Stone at the thresholds, worn dirt leading into the original cobbles.
    paving = set().union(*lanes) | cells((1277, 1276, 233, 235))
    for p in paving:
        edit(p)[2] = COBBLE
    rng = Random(1276233)
    route = set(walk + spur)
    for p in sorted(route - {foot} - paving):
        edit(p)[1] = rng.randint(146, 154)
        for q in around(p):
            if (
                q not in route | paving | inside | used
                and base[q][2] == 0
                and rng.random() < 0.55
            ):
                edit(q)[1] = rng.randint(130, 137)
    assert t[foot] == base[foot] and t[cave] == base[cave]
    assert max(slope(t, p) for p in route | paving) <= 13, [
        (p, slope(t, p)) for p in route | paving if slope(t, p) > 13
    ]
    check_access(t, inside, solid, walls, paving | route)
    print(
        len(heights),
        "graded vertices,",
        len(inside),
        "roof tiles,",
        len(scenery),
        "objects,",
        len(DOORS),
        "door leaves",
    )
    return base, t, scenery


def check_access(t, inside, solid, walls, path):
    # Check circulation with every door closed, then with all four open.
    def flood(limit, closed):
        seen = {foot}
        todo = list(seen)
        while todo:
            p = todo.pop()
            for q in around(p):
                if q not in limit or q in seen or q in solid:
                    continue
                if (
                    edge(p, q) in closed
                    or t[q][2] not in (0, COBBLE)
                    and q not in inside
                ):
                    continue
                seen.add(q)
                todo.append(q)
        return seen

    exterior = walls | DOORS.keys()
    assert flood(path, exterior) == path
    limit = cells((1284, 1268, 226, 241)) | path
    outside = flood(limit, exterior)
    assert not outside & inside
    ring = cells((1281, 1272, 227, 233)) - inside
    assert len(ring) == 30 and ring <= outside
    # Every perimeter tile must lead directly to its two neighbours on
    # the ring. A detour outside the ring would mask a blocked side.
    for p in ring:
        assert sum(q in ring and edge(p, q) not in exterior for q in around(p)) == 2
    assert cells((1272, 1271, 228, 232)) <= outside
    assert max(slope(t, p) for p in ring) <= 18
    for x, y, d in DOORS:
        assert not t[x, y][4 + d]
        assert (x, y if y == 233 else y - 1) in outside
    assert inside - solid <= flood(limit, walls)
    print(
        "Closed-door perimeter, shrine route, cave spur, thresholds and interior access verified."
    )


def write(project, out):
    if not __debug__:
        raise ValueError("Run with assertions enabled")
    if out.resolve().is_relative_to(project.resolve()):
        raise ValueError("Use a separate output directory")
    base, t, scenery = build(project)
    with out.open("w") as f:
        for p in sorted(t):
            if base[p] != t[p]:
                print("tile", *p, *t[p], *base[p], sep="\t", file=f)
        for p, (kind, d) in sorted(scenery.items()):
            print("scenery", *p, kind, d, sep="\t", file=f)
        for (x, y, d), kind in DOORS.items():
            print("boundaries", x, y, kind, d, sep="\t", file=f)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    write(args.project, args.out)
