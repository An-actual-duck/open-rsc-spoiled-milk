"""Build a checked, additive editor patch from the Ninja village study."""

import argparse
import random
from pathlib import Path

import ninja as n

# Local X runs east, opposite world X. Wall channels hold one-based IDs.
N, E, S, W = 0, 2, 4, 6
PAPER, TIMBER = 230, 15
MAT, WOOD = 101, 4
SLATE, REED, CEDAR = 8, 9, 10
FENCE = 1378
# Fence model rotations use east, south, west, north starting at zero.
DELTAS = ((0, -1), (1, 0), (0, 1), (-1, 0))


def neighbours(p):
    return [(p[0] + dx, p[1] + dy) for dx, dy in DELTAS]


def edge(p, q):
    return min(p[0], q[0]), max(p[1], q[1]), int(p[0] != q[0])


def build(source):
    t, occupied = n.prepare(source)
    n.validate(t, occupied)
    edits, doors, scenery = {}, {}, {}
    rooms, thresholds, walls = {}, set(), set()
    soft, solid = set(), set()

    def tile(p):
        assert p not in occupied and n.walk(t, p) and not any(t[p][3:]), p
        return edits.setdefault(p, t[p].copy())

    for name, x, y, w, h, approach, _ in n.lots:
        inside = n.box(x, y, w, h)
        if name == "Training yard":
            yard = inside
            continue
        shelter = name == "Lookout"
        hall = name == "Clan hall"
        store = name == "Shared store"
        rooms[name] = inside
        roof = (
            SLATE
            if hall
            else REED if shelter or name in ("West home", "South home") else CEDAR
        )
        if not shelter:
            entries = [approach, (12, 6)] if hall else [approach]
            for outside in entries:
                (landing,) = inside.intersection(neighbours(outside))
                thresholds.update((outside, landing))
                # Paired panels meet at the pull. ID 231 goes at lower world X.
                doors[edge(landing, outside)] = (
                    (231 if outside[0] == 12 else 232) if hall else 230
                )
        for p in inside:
            mask = sum(1 << i for i, q in enumerate(neighbours(p)) if q not in inside)
            tile(p)[2:4] = [WOOD if shelter or store else MAT + mask, roof]
            for q in neighbours(p):
                k = edge(p, q)
                if q in inside or k in doors or (shelter and q[1] >= y):
                    continue
                a, b, d = k
                assert k not in walls
                tile((a, b))[4 + d] = TIMBER if store or shelter else PAPER
                walls.add(k)

    def put(kind, x, y, d=N):
        # Furniture coordinates describe its northwest corner, but the game
        # places multi-tile models by their lowest world X and Y.
        w, h = {1401: (2, 2), 1432: (2, 1), 1397: (2, 1), 1433: (1, 2)}.get(
            kind, (1, 1)
        )
        if d in (E, W):
            w, h = h, w
        cells = n.box(x, y, w, h)
        assert not cells & (soft | solid | occupied | thresholds | n.posts), (
            kind,
            cells,
        )
        for p in cells:
            assert n.walk(t, p), p
            assert all(
                edge(p, q) not in walls for q in cells.intersection(neighbours(p))
            )
            if kind in (1395, 1396):
                assert edge(p, neighbours(p)[(d // 2 + 2) % 4]) in walls
        (soft if kind in (1395, 1396, 1398) else solid).update(cells)
        scenery[x + w - 1, y] = kind, d

    # Open lookout, two posts to the south. The back wall carries its roof.
    for x in (18, 20):
        put(1357, x, 17)
    for x, y in sorted(n.flags):
        put(1391, x, y, S)
    # Targets face opposite their model rotation. Leave two clear firing lanes.
    for x in (18, 21):
        put(31, x, 3, N)
    for x in (19, 21):
        put(49, x, 8, S)
    put(1401, 13, 11, S)
    # Shift the open crate one tile east to leave the corner by the pot free.
    for k, x, y in [
        (1431, 12, 14),
        (1430, 14, 10),
        (22, 2, 14),
        (1431, 1, 14),
        (55, 5, 8),
    ]:
        put(k, x, y)

    # Shared stores and hall. Keep a straight walk through both hall panels.
    for row in [
        (55, 8, 10),
        (55, 9, 10),
        (1431, 8, 11),
        (1430, 11, 10),
        (22, 12, 10),
        (1426, 12, 11, W),
        (1431, 12, 12),
        (1395, 8, 13, N),
        (1432, 8, 1, E),
        (1396, 11, 1, S),
        (1396, 12, 1, S),
        (1395, 15, 1, W),
        (1397, 11, 3, S),
        (1398, 11, 2),
        (1398, 12, 2),
        (1398, 10, 3),
        (1398, 13, 3),
        (1431, 15, 4),
        (1395, 8, 5, N),
    ]:
        put(*row)
    for row in [
        (1433, 1, 2, S),
        (1396, 3, 2, S),
        (1397, 4, 2),
        (1398, 4, 3),
        (1430, 1, 5),
        (1433, 2, 9, S),
        (1395, 5, 9, W),
        (1397, 3, 12),
        (1398, 4, 11),
        (1433, 0, 15, S),
        (1433, 1, 15, S),
        (1396, 3, 15, S),
        (1397, 2, 18),
        (1398, 3, 17),
        (1433, 11, 18, N),
        (1397, 8, 19),
        (1398, 8, 18),
        (1395, 8, 16, S),
    ]:
        put(*row)
    assert (n.props - {(13, 10)}) | {(14, 10)} <= solid
    rng = random.Random(1333194)
    for p in sorted(n.grove):
        put(rng.choice((0, 1, 1)), *p)
    for p in sorted(n.bamboo):
        put(rng.choice((1380, 1381, 1381, 1382)), *p)
    for x, y in sorted(n.cherry):
        put(1383 if x == 2 else 1384, x, y)

    # Choose the free side of each rail, moving an earlier anchor if needed.
    # Omit redundant rails wherever a building wall already seals that edge.
    rails = {}
    for x, y, u, v in n.fences:
        for p in list(n.tiles([(min(x, u), min(y, v)), (max(x, u), max(y, v))]))[:-1]:
            q = neighbours(p)[3 if x == u else 0]
            k = edge(p, q)
            if k not in walls:
                rails[k] = [(p, 4 if x == u else 6), (q, 0 if x == u else 2)]
    assigned = {}

    def assign(k, visited):
        for p, d in rails[k]:
            if (
                p in visited
                or p in scenery
                or p in solid
                or p in occupied
                or p in n.posts
                or p in thresholds
                or not n.walk(t, p)
            ):
                continue
            visited.add(p)
            if p not in assigned or assign(assigned[p][0], visited):
                assigned[p] = k, d
                return True
        return False

    for k in rails:
        assert assign(k, set()), (k, rails[k])
    for p, (k, d) in assigned.items():
        assert edge(p, neighbours(p)[(d // 2 + 1) % 4]) == k
        scenery[p] = FENCE, d
    assert len(assigned) == len(rails) and not (walls | rails.keys()) & doors.keys()

    # Use earth colours under the grass, leaving cobbles and cut banks alone.
    # Join diagonals with a worn shoulder so that the painted route itself
    # stays connected without needing diagonal movement.
    levels = {}

    def wear(p, amount):
        if (
            p in solid
            or p in occupied
            or p in rooms_all
            or not n.walk(t, p)
            or t[p][2]
            or any(t[p][3:])
        ):
            return
        levels[p] = max(amount, levels.get(p, 0))

    rooms_all = set().union(*rooms.values())
    for p in sorted(yard):
        wear(p, 2 if p[0] in (18, 21) or p[1] in (7, 8) else 1)
    centres = set()
    for line in [n.trail, *n.lanes]:
        path = list(n.tiles(line))
        centres.update(path)
        for p, q in zip(path, path[1:]):
            if p[0] != q[0] and p[1] != q[1]:
                options = [(p[0], q[1]), (q[0], p[1])]
                rng.shuffle(options)
                for a in options:
                    if (
                        edge(p, a) not in rails
                        and edge(a, q) not in rails
                        and a not in solid
                        and a not in rooms_all
                    ):
                        wear(a, 2)
                        break
        for p in path:
            wear(p, 3)
            if rng.random() < 0.25 and p[1] > 21 and t[p][2] == 0:
                wear(rng.choice(neighbours(p)), 1)
    for p in [
        (12, 6),
        (11, 7),
        (12, 7),
        (11, 8),
        (12, 8),
        (15, 12),
        (15, 13),
        (14, 14),
        (10, 15),
    ]:
        wear(p, 2)
    for p, amount in sorted(levels.items()):
        tile(p)[1] = {1: 133, 2: 143, 3: 151}[amount] + rng.randint(-4, 4)
    assert centres <= levels.keys() | {p for p in centres if t[p][2] == 29}
    assert not levels.keys() & n.box(15, 88, 20, 14)
    assert not (occupied & (edits.keys() | scenery.keys()))
    assert all(not edits.get((x, y), t[x, y])[4 + d] for x, y, d in doors)
    assert all(v[0] == t[p][0] for p, v in edits.items())

    def flood(closed, limit):
        seen = {n.trail[0]}
        pending = list(seen)
        while pending:
            p = pending.pop()
            for q in neighbours(p):
                if (
                    q in seen
                    or q not in limit
                    or q in solid
                    or q in occupied
                    or not n.walk(t, q)
                ):
                    continue
                k = edge(p, q)
                if k in walls or k in rails or k in closed:
                    continue
                seen.add(q)
                pending.append(q)
        return seen

    outer = flood(doors, levels.keys() | centres)
    assert centres <= outer, centres - outer
    limit = n.box(-6, -6, 36, 36) | outer
    outside = flood(doors, limit)
    assert not outside & (rooms_all - rooms["Lookout"])
    assert n.posts | {(20, 6), (15, 12), (-4, 16), (10, -4), (19, 16)} <= outside
    assert all(
        any(q in outside and edge(p, q) not in walls for q in neighbours(p))
        for p in n.hearth
    )
    assert all(approach in outside for _, _, _, _, _, approach, _ in n.lots)
    inside = flood(set(), limit)
    assert rooms_all - solid <= inside, rooms_all - solid - inside
    assert thresholds <= inside and not thresholds & solid
    print(
        len(rooms_all),
        "roof tiles,",
        len(rails),
        "rails,",
        len(doors),
        "door panels,",
        len(scenery),
        "scenery placements",
    )
    print(
        "Bridge, court, lookout, hearth, yard, sentries and all room approaches reachable."
    )
    return t, edits, scenery, doors


def write(source, dest):
    if not __debug__:
        raise ValueError("Run with assertions enabled")
    t, edits, scenery, doors = build(source)
    with dest.open("w") as f:
        for p, row in sorted(edits.items()):
            if row != t[p]:
                print("tile", *n.world(p), *row, *t[p], sep="\t", file=f)
        for p, (obj, d) in sorted(scenery.items()):
            print("scenery", *n.world(p), obj, d, sep="\t", file=f)
        for (x, y, d), obj in sorted(doors.items()):
            print("boundaries", *n.world((x, y)), obj, d, sep="\t", file=f)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    write(args.project, args.out)
