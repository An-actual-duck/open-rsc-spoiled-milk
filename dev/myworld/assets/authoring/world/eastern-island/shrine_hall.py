"""Surface placements and structural patches for the eastern island study.
Run beside terrain.py. All positions below are in editor coordinates on layer 0.
"""

from pathlib import Path
import sys

import terrain as t


def layout():
    tiles, objects = {}, {}
    occupied = set()
    blocked = set()
    walls = set()
    gates = set()
    doors = set()

    def cell(x, y):
        return tiles.setdefault(
            (x, y),
            [int(a[y - 96, 1391 - x]) for a in (t.z, t.color, t.overlay)]
            + [0, 0, 0, 0],
        )

    def object_at(x, y, kind, direction=0):
        # The first tile owns the placement even on rotated multi-tile props.
        span = 4 if kind == 1377 else 1
        footprint = [
            (x + i, y) if direction in (0, 4) else (x, y + i) for i in range(span)
        ]
        for at in footprint:
            assert at not in occupied, at
            occupied.add(at)
            u, v = 1391 - at[0], at[1] - 96
            assert t.terrace[v, u] or t.path[v, u], at
            assert t.slope[v, u] == 0, at
        objects[x, y] = kind, direction
        if kind == 1377:
            blocked.update((footprint[0], footprint[-1]))
            gates.update(footprint[1:-1])
        elif kind in (1378, 1379):
            # Fence and courtyard wall occupy edges of the terrace.
            other = (x, y + {2: 1, 6: -1}[direction])
            walls.add(frozenset(((x, y), other)))
        elif kind not in (1385, 1386, 1387, 1395, 1396):
            # Treat even the sitting cushions as occupied during route checks.
            blocked.update(footprint)

    def edge(x, y, along_x, door=None):
        a = (x, y)
        b = (x, y - 1) if along_x else (x - 1, y)
        link = frozenset((a, b))
        if door:
            # Doors are dynamic boundary placements on an empty wall edge.
            doors.add((x, y, door, 0 if along_x else 1))
        else:
            walls.add(link)
            cell(x, y)[4 if along_x else 5] = 230

    # The shrine hall. Screen walls use stored wall 230 (definition 229).
    # Smart mat binding on exposed edges only. World X decreases eastward.
    for x in range(1251, 1257):
        for y in range(172, 180):
            mask = (y == 172) + 2*(x == 1251) + 4*(y == 179) + 8*(x == 1256)
            cell(x, y)[2:4] = [101 + mask, 7]
        edge(x, 172, True)
        edge(x, 180, True, 230 if x == 1253 else None)
    for y in range(172, 180):
        edge(1251, y, False, {175: 231, 176: 232}.get(y))
        edge(1257, y, False)

    # A working two-lane entrance and an unobstructed porch. Wall mounts
    # rotate their +Z backing onto the neighbouring paper screen.
    for y in (174, 177):
        object_at(1250, y, 1395, 2)
        object_at(1248, y, 1394)
        object_at(1256, y, 1395, 2)
    for y in (173, 178):
        object_at(1249, y, 1392, 2)
        for x in (1252, 1254):
            object_at(x, y, 1399, 2)
    # The raised altar faces east down the aisle. Hang the scroll beside it.
    object_at(1255, 175, 1419, 2)
    object_at(1256, 176, 1396, 2)
    for y in (172, 179):
        object_at(1255, y, 1402)
    object_at(1251, 172, 1395, 4)
    object_at(1251, 179, 1395, 0)

    # The lower gate straddles the flat pad where both trails turn uphill.
    # The upper pair of posts frames the two lanes coming onto the terrace.
    object_at(1216, 187, 1377)
    object_at(1246, 174, 1377, 2)

    # A garden around the south door. Keep the stone path from the forecourt
    # to the lake overlook and the cobbled strip around the building.
    beds = {
        171: [(1246, 1250)],
        172: [(1246, 1249)],
        173: [(1246, 1248)],
        178: [(1246, 1247)],
        179: [(1246, 1247)],
        180: [(1246, 1247)],
        181: [(1246, 1246), (1250, 1252), (1255, 1257)],
        182: [(1251, 1252), (1256, 1257)],
        183: [(1256, 1257)],
        184: [(1246, 1249), (1255, 1257)],
        185: [(1246, 1250), (1255, 1257)],
    }
    for y, segments in beds.items():
        for start, end in segments:
            for x in range(start, end + 1):
                cell(x, y)[1:3] = [84 + (3 * x + 5 * y) % 13, 0]
    for x, y, kind in [
        (1248, 172, 1384),
        (1246, 172, 1406),
        (1247, 173, 1387),
        (1249, 172, 1386),
        (1247, 179, 1383),
        (1246, 180, 1386),
        (1247, 180, 1387),
        (1250, 181, 1385),
        (1251, 181, 1406),
        (1252, 182, 1387),
        (1256, 181, 1382),
        (1257, 182, 1381),
        (1256, 182, 1380),
        (1247, 184, 1381),
        (1248, 184, 1380),
        (1249, 184, 1385),
        (1256, 184, 1384),
        (1255, 184, 1387),
        (1257, 184, 1386),
        (1250, 184, 1394),
        (1254, 184, 1394),
    ]:
        object_at(x, y, kind)
    # Low bamboo rail on the lake edge. Taller plaster only on the uphill side.
    for x in range(1246, 1258):
        object_at(x, 185, 1378, 2)
    for x in range(1250, 1258):
        object_at(x, 171, 1379, 6)

    def flood(start, closed):
        cut = walls | closed
        seen = {start}
        pending = [start]
        while pending:
            x, y = pending.pop()
            for a, b in [(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)]:
                if (a, b) in seen or (a, b) in blocked:
                    continue
                u, v = 1391 - a, b - 96
                if not (t.terrace[v, u] or t.path[v, u]):
                    continue
                if frozenset(((x, y), (a, b))) in cut:
                    continue
                seen.add((a, b))
                pending.append((a, b))
        return seen

    assert (1255, 175) in blocked and (1255, 176) not in blocked
    links = {frozenset(((x, y), (x - rot, y - 1 + rot))) for x, y, _, rot in doors}
    for start in ((1257, 202), (1217, 208)):
        outer = flood(start, links)
        assert (
            gates <= outer
            and {(1250, 175), (1250, 176), (1253, 180), (1252, 184)} <= outer
        )
        assert (1254, 175) not in outer
        for doorway in links:
            assert {(1254, 175), (1254, 176), (1255, 176)} <= flood(
                start, links - {doorway}
            )
    return tiles, objects, doors


def write(dest):
    tiles, objects, doors = layout()
    dest.mkdir(exist_ok=True, parents=True)
    with (dest / "shrine.tsv").open("w") as f:
        for (x, y), data in sorted(tiles.items()):
            print("tile", x, y, *data, sep="\t", file=f)
        for (x, y), (kind, direction) in sorted(objects.items()):
            print("scenery", x, y, kind, direction, sep="\t", file=f)
        for row in sorted(doors):
            print("boundaries", *row, sep="\t", file=f)
    print(f"{len(tiles)} tiles, {len(objects)} scenery, {len(doors)} sliding panels")


if __name__ == "__main__":
    write(Path(sys.argv[1]))
