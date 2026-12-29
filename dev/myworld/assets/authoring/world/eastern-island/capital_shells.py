"""Layer-zero city patch for the blank capital in the eastern island study."""

import argparse
from pathlib import Path

import capital as c
import terrain as t

# Stored floor and roof values are one higher than their editor definition IDs.
DECK, COBBLE, SMART_MAT = 4, 29, 101
PAPER, CLAY, CHARCOAL, BAMBOO, CEDAR = 230, 7, 8, 9, 10
GREY, BRICK = 5, 30
SINGLE, LEFT, RIGHT = 230, 231, 232
BRIDGE, COURTYARD = 1376, 1379


def cells(box):
    x, y, w, h = box
    return {(i, j) for i in range(x, x + w) for j in range(y, y + h)}


def world(x, y):
    return 1276 - x, 255 + y


def base(x, y):
    return [int(a[c.V + y, c.U + x]) for a in (t.z, t.color, t.overlay)] + [0] * 4


def near(p):
    x, y = p
    return ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))


def edge(a, b):
    # Each tile owns its north and east edges. Study X increases westward.
    return (min(a[0], b[0]), max(a[1], b[1]), int(a[0] != b[0]))


def build(save):
    streets = c.streets + c.approach()
    c.verify(save, streets)
    patch = {}
    objects = {}
    panels = {}
    rooms = {}
    entrances = {}
    public = set()

    def tile(x, y):
        return patch.setdefault((x, y), base(x, y))

    # Short paths join the garden entrances and the recessed shop thresholds.
    walks = [
        (65, 11, 1, 1),
        (76, 8, 1, 4),
        (65, 14, 1, 4),
        (78, 14, 1, 1),
        (78, 34, 1, 4),
        (19, 28, 1, 1),
        (63, 36, 1, 2),
        (53, 42, 1, 1),
        (66, 42, 1, 1),
        (10, 52, 1, 4),
    ]
    road = set().union(*(cells(r) for r in streets + walks))
    for at in road:
        tile(*at)[2] = COBBLE

    # Three level approach tiles stay clear on each end of the curved span.
    # Smooth only the two short descents, with a one-vertex shoulder.
    for y in range(22, 29):
        for x in range(-6, 0):
            p = tile(x, y)
            height = round(64 * (x + 7) / 6)
            p[0] = round((height + p[0]) / 2) if y in (22, 28) else height
    for y in range(61, 68):
        for x in range(40, 46):
            p = tile(x, y)
            height = (68 - y) * 8
            p[0] = round((height + p[0]) / 2) if x in (40, 45) else height

    bridge = cells(c.docks[0])
    objects[max(bridge, key=lambda a: (a[0], -a[1]))] = (BRIDGE, 2)
    assert all(t.water[c.V + y, c.U + x] for x, y in bridge)
    piers = set().union(*(cells(r) for r in c.docks[1:]))
    # Classic wooden bridge floor keeps water below the raised planks.
    for x, y in piers:
        tile(x, y)[2] = DECK
        for u in (x - 1, x):
            for v in (y, y + 1):
                tile(u, v)[0] = 4
    for x, y in road:
        q = [tile(u, v)[0] for u in (x - 1, x) for v in (y, y + 1)]
        assert max(q) - min(q) <= 13, (x, y, q)

    # Use the edge models on the inside of the compound. Return the sides
    # on adjacent exterior tiles at the corners to avoid duplicate anchors.
    for x in range(2, 35):
        objects[x, 2] = COURTYARD, 6
        if x not in (17, 18, 19):
            objects[x, 23] = COURTYARD, 2
    for y in range(2, 24):
        for x, d in [(2, 4), (34, 0)]:
            if y in (2, 23):
                x, d = (1, 0) if x == 2 else (35, 4)
            assert (x, y) not in objects
            objects[x, y] = COURTYARD, d

    for lot in c.lots:
        name, x, y, w, h, side, kind, _ = lot
        inside = cells(lot[1:5])
        outside = c.door(lot)
        if name in c.fronts:
            bay = c.frontage(lot)
            recess = cells(bay["recess"])
            inside -= recess
            public.update(recess)
            side = "N" if bay["north"] else "S"
            if bay["display"]:
                # The counter can fill the outer edge without blocking the
                # brick aisle between the street side and the recessed door.
                for at in recess:
                    tile(*at)[2] = BRICK if at[0] == outside[0] else COBBLE
                # One row of open eaves over the future counter, supported
                # by the wall behind it. Keep the rest of the corner open.
                for at in cells(bay["display"]):
                    tile(*at)[3] = BAMBOO
            elif name == "Forge":
                for at in recess:
                    tile(*at)[2] = COBBLE
        rooms[name] = inside
        roof = CLAY
        if kind == "home" or name in ("Forge", "Workshop"):
            roof = CHARCOAL
        elif name in ("Fish", "Rods", "Storehouse"):
            roof = CEDAR

        for at in inside:
            border = any(p not in inside for p in near(at))
            if kind in ("court", "home") or name == "Tea house":
                # Local X increases eastward here. Mask bits follow N, E, S, W.
                a, b = at
                sides = ((a, b-1), (a+1, b), (a, b+1), (a-1, b))
                floor = SMART_MAT + sum(1 << i for i, n in enumerate(sides) if n not in inside)
            elif name in ("Forge", "Kitchen", "Workshop", "Storehouse"):
                floor = BRICK
            elif border and name in ("Bank", "Swords", "Shells", "Fish"):
                floor = BRICK
            else:
                floor = GREY
            tile(*at)[2:4] = [floor, roof]

        dx, dy = {"N": (0, 1), "S": (0, -1), "E": (-1, 0), "W": (1, 0)}[side]
        pair = name in ("Palace", "Bank", "Storehouse", "Workshop", "Swords")
        doorways = set()
        for i in ([-1, 0] if pair else [0]):
            a, b = outside
            a += i * abs(dy)
            b += i * abs(dx)
            adj = (a + dx, b + dy)
            assert adj in inside and (a, b) not in inside
            key = edge((a, b), adj)
            assert key not in panels
            # Pulls meet when 231 is at the lower world coordinate.
            # Local east reverses world X, while south follows world Y.
            first = 0 if key[2] == 0 else -1
            panels[key] = (LEFT if i == first else RIGHT) if pair else SINGLE
            doorways.add(key)
            public.add((a, b))
            if not (name in c.fronts and c.frontage(lot)["display"]):
                tile(a, b)[2] = COBBLE
        entrances[name] = doorways
        for at in inside:
            for other in near(at):
                if other in inside:
                    continue
                a, b, axis = edge(at, other)
                if (a, b, axis) not in doorways:
                    assert tile(a, b)[4 + axis] == 0
                    tile(a, b)[4 + axis] = PAPER
    assert all(tile(x, y)[4 + d] == 0 for x, y, d in panels)

    # Flood the actual patch, using stored wall channels and bridge rails.
    limits = cells((0, 0, 85, 60)) | road | piers | bridge
    barriers = set()
    for (x, y), (obj, d) in objects.items():
        if obj == COURTYARD:
            a, b = {0: (1, 0), 2: (0, 1), 4: (-1, 0), 6: (0, -1)}[d]
            barriers.add(edge((x, y), (x + a, y + b)))
    for (x, y), row in patch.items():
        for axis in (0, 1):
            if row[4 + axis]:
                barriers.add((x, y, axis))
    for x, y in bridge:
        for b in (y - 1, y + 1):
            if (x, b) not in bridge:
                barriers.add(edge((x, y), (x, b)))

    def flood(closed):
        seen = {(59, -47)}
        todo = list(seen)
        while todo:
            at = todo.pop()
            for other in near(at):
                if other in seen or other not in limits:
                    continue
                key = edge(at, other)
                if key in barriers or key in closed:
                    continue
                seen.add(other)
                todo.append(other)
        return seen

    outer = flood(set(panels))
    all_rooms = set().union(*rooms.values())
    assert not outer & all_rooms
    assert public | road | piers | bridge <= outer
    assert limits <= flood(set())
    for name, doors in entrances.items():
        for key in doors:
            assert flood(set(panels) - {key}) - outer == rooms[name], (name, key)
    locked = flood({(x, 24, 0) for x in (17, 18, 19)})
    assert limits - locked == cells((2, 2, 33, 22))
    assert not (bridge & {p for p, row in patch.items() if row != base(*p)})
    return {p: row for p, row in patch.items() if row != base(*p)}, objects, panels


def write(out, save):
    patch, objects, panels = build(save)
    out.mkdir(parents=True, exist_ok=True)
    with (out / "capital.tsv").open("w") as f:
        for at, row in sorted(patch.items()):
            print("tile", *world(*at), *row, *base(*at), file=f, sep="\t")
        for at, (obj, direction) in sorted(objects.items()):
            print("scenery", *world(*at), obj, direction, file=f, sep="\t")
        for (x, y, direction), obj in sorted(panels.items()):
            print("boundaries", *world(x, y), obj, direction, file=f, sep="\t")
    print(
        len(patch),
        "tiles,",
        len(objects),
        "structural models,",
        len(panels),
        "door leaves,",
        sum(bool(r[3]) for r in patch.values()),
        "roof tiles",
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("out", type=Path)
    parser.add_argument("--check-save", type=Path)
    args = parser.parse_args()
    write(args.out, args.check_save)
