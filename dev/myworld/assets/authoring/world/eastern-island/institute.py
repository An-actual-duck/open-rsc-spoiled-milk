"""Survey the Mystic Arts Institute proposal against a saved editor project, read-only."""

import argparse
from collections import deque
import json
from pathlib import Path
from ninja import png_url

# Inclusive bounds, west to east (decreasing editor X), north to south.
lots = {
    "Library": (1280, 1273, 228, 232),
    "West quarters": (1282, 1279, 236, 239),
    "East quarters": (1274, 1271, 236, 239),
}
gate, landing, shrine = (1233, 256), (1217, 190), (1246, 175)
court, foot, cave = (1276, 233), (1257, 202), (1262, 210)


def trace(*pts):
    moves = [pts[0]]
    for x, y in pts[1:]:
        i, j = moves[-1]
        assert i == x or j == y
        while (i, j) != (x, y):
            i += (x > i) - (x < i)
            j += (y > j) - (y < j)
            moves.append((i, j))
    return moves


walk = trace(
    court,
    (1270, 233),
    (1270, 227),
    (1269, 227),
    (1269, 222),
    (1265, 222),
    (1265, 220),
    (1262, 220),
    (1262, 217),
    (1260, 217),
    (1260, 214),
    (1259, 214),
    (1259, 210),
    (1258, 210),
    (1258, 206),
    (1257, 206),
    foot,
)
spur = trace((1259, 210), (1261, 210))
lanes = [
    trace(court, (1276, 241)),
    trace((1280, 235), (1276, 235)),
    trace((1276, 235), (1273, 235)),
]


def cells(box):
    w, e, n, s = box
    return {(x, y) for x in range(e, w + 1) for y in range(n, s + 1)}


def paved(t, a, b):
    paths = {a: [a]}
    todo = deque([a])
    while todo:
        x, y = p = todo.popleft()
        if p == b:
            return paths[p]
        for q in ((x, y - 1), (x + 1, y), (x - 1, y), (x, y + 1)):
            if q not in paths and t[q][2] == 29:
                todo.append(q)
                paths[q] = paths[p] + [q]
    raise ValueError(f"No continuous cobbles from {a} to {b}")


def survey(project):
    state = json.loads((project / "project.json").read_bytes())["state"]
    t = {(r["x"], r["y"]): r["values"] for r in state["tiles"] if r["level"] == 0}
    occupied = set()
    for r in state["placements"]:
        if r["level"] == 0:
            pos = r["row"].get("position") or r["row"]["start"]
            occupied.add((pos["x"], pos["y"]))
    grounds = set().union(*(cells(b) for b in lots.values()))
    path = set(walk + spur).union(*lanes)
    assert len(grounds) == 72 and not path & grounds
    flags = {(1279, 234), (1274, 234)}
    assert not flags & (grounds | path)
    # Keep two rows clear along each face. Only the outer diagonal
    # corner of the northwest buffer touches the mountain.
    w, e, n, s = lots["Library"]
    buffer = (
        cells((w + 2, e - 2, n, s))
        | cells((w, e, n - 2, s + 2))
        | cells((w + 1, e - 1, n - 1, s + 1))
    ) - cells(lots["Library"])
    assert not buffer & grounds
    assert not (cells((e - 1, e - 2, n, s)) & path)
    assert not ((path | grounds | {cave} | flags | buffer) & occupied)
    for p in grounds | path | flags | buffer:
        assert t[p][2] == (29 if p == foot else 0) and not any(t[p][3:]), (p, t[p])
    assert t[cave][2] in (60, 255)
    for name, (w, e, n, s) in lots.items():
        z = [t[p][0] for p in cells((w + 1, e, n, s + 1))]
        print(name, "corner heights", min(z), max(z))
    rise = max(abs(t[p][0] - t[q][0]) for p, q in zip(walk, walk[1:]))
    print("Largest adjacent height sample on proposed route", rise)
    for label, route in [
        ("City", paved(t, gate, landing)),
        ("Lake", paved(t, foot, landing)),
        ("Upper", paved(t, landing, shrine)),
        ("Proposed", walk),
    ]:
        print(label, len(route) - 1, "cardinal steps", route[0], route[-1])
    return t


def relief(t, x, y):
    z, c, f, r, *walls = t[x, y]
    if f == 2:
        return (
            (57, 114, 124)
            if any(
                t[x + i, y + j][2] != 2 for i, j in ((0, 1), (0, -1), (1, 0), (-1, 0))
            )
            else (37, 79, 92)
        )
    if r:
        return (167, 95, 69)
    if any(walls):
        return (72, 65, 57)
    if f == 29:
        return (223, 188, 132)
    if f in (55, 59):
        base = (212, 221, 208)
    elif f in (60, 255):
        base = (123, 119, 105)
    else:
        base = (
            (146, 161, 103) if z < 100 else (115, 146, 95) if z < 230 else (82, 119, 83)
        )
    light = (t[x - 1, y][0] - t[x + 1, y][0] + t[x, y + 1][0] - t[x, y - 1][0]) * 0.4
    shade = min(33, max(-38, light)) + (c % 9 - 4) * 1.2
    return tuple(min(255, max(0, int(v + shade))) for v in base)


def chart(t):
    ink, white, gold, jade, amber = (
        "#102725",
        "#f8f2db",
        "#ffda90",
        "#80efd0",
        "#ff9972",
    )
    svg = [
        '<svg width="1500" height="1020" viewBox="0 0 1500 1020" xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" font-family="DejaVu Sans">'
    ]
    add = svg.append

    def rect(x, y, w, h, color, stroke="none", radius=0, width=1):
        add(
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{color}" stroke="{stroke}" stroke-width="{width}" rx="{radius}"/>'
        )

    def txt(x, y, label, size=17, color=white, align="start", font="DejaVu Sans"):
        add(
            f'<text x="{x}" y="{y}" font-family="{font}" fill="{color}" font-size="{size}" text-anchor="{align}">{label}</text>'
        )

    def label(x, y, s, color=white, size=16):
        w = len(s) * size * 0.61 + 19
        rect(x - w / 2, y - 15, w, 27, ink, radius=5)
        txt(x, y + 4, s, size, color, "middle")

    def line(points, color, width=5, dash="none"):
        data = " ".join(f"{x},{y}" for x, y in points)
        add(
            f'<polyline points="{data}" stroke="{color}" stroke-width="{width}" stroke-dasharray="{dash}" stroke-linecap="round" stroke-linejoin="round" fill="none"/>'
        )

    def node(p, num, color):
        x, y = p
        add(
            f'<circle cx="{x}" cy="{y}" r="13" fill="{color}" stroke="{ink}" stroke-width="3"/>'
        )
        txt(x, y + 5, str(num), 15, ink, "middle")

    def terrain(left, top, w, n, cols, rows, scale):
        # Pixel grid is sampled from the save. The detail panel keeps individual tile edges visible.
        pixels = [
            [relief(t, x, y) for x in range(w, w - cols, -1)]
            for y in range(n, n + rows)
        ]
        if scale < 12:
            data = png_url(pixels)
            add(
                f'<image x="{left}" y="{top}" width="{cols*scale}" height="{rows*scale}" xlink:href="{data}"/>'
            )
        else:
            for v, row in enumerate(pixels):
                for u, rgb in enumerate(row):
                    rect(
                        left + u * scale,
                        top + v * scale,
                        scale,
                        scale,
                        "#%02x%02x%02x" % rgb,
                        "#617859",
                    )
        rect(left, top, cols * scale, rows * scale, "none", "#739687")
        return lambda x, y: (left + (w - x + 0.5) * scale, top + (y - n + 0.5) * scale)

    rect(0, 0, 1500, 1020, ink)
    txt(
        36,
        36,
        "EASTERN ISLAND     /     SITE PROPOSAL     /     SURFACE     ·     NORTH UP     ·     EAST IS DECREASING X",
        15,
        gold,
    )
    txt(34, 94, "Mystic Arts Institute", 46, white, font="DejaVu Serif")
    for x, c, s in [
        (635, gold, "Existing cobbles"),
        (903, jade, "Proposed path"),
        (1151, amber, "Cave spur"),
    ]:
        line([(x, 79), (x + 42, 79)], c, 6, "9 7" if c == jade else "none")
        txt(x + 56, 85, s, 18)
    a = terrain(35, 125, 1285, 164, 90, 96, 9)

    def route(p, points, c, width=5):
        coords = [p(*pt) for pt in points]
        line(coords, "#223431", width + 4)
        line(coords, c, width, "10 8" if c == jade else "none")

    for start, end in [(gate, landing), (foot, landing), (landing, shrine)]:
        route(a, paved(t, start, end), gold, 4)
    route(a, walk, jade)
    route(a, spur + [cave], amber)
    for box in lots.values():
        w, e, n, s = box
        x, y = a(w, n)
        rect(x - 4.5, y - 4.5, (w - e + 1) * 9, (s - n + 1) * 9, "#21665d", white, 1, 2)
    x, y = a(1284, 223)
    rect(x - 4.5, y - 4.5, 180, 171, "none", jade, 2, 2)
    for pos, num, color in [
        (court, 1, jade),
        (cave, 2, amber),
        (foot, 3, gold),
        (landing, 4, gold),
    ]:
        node(a(*pos), num, color)
    label(297, 186, "Kami shrine", gold)
    label(522, 298, "Shared climb", gold)
    label(753, 366, "Lower landing", gold)
    label(177, 447, "Shore trail", gold)
    label(163, 544, "Cave mouth", amber)
    label(161, 858, "Mystic Arts Institute", jade)
    label(607, 919, "Capital north gate", gold)
    txt(460, 538, "L A K E", 16, "#a4c8cb", "middle")
    txt(139, 313, "Mountain", 21, white, "middle", "DejaVu Serif")
    line([(746, 170), (746, 215)], white, 2)
    line([(739, 181), (746, 168), (753, 181)], white, 2)
    txt(746, 156, "N", 16, white, "middle")
    line([(718, 960), (808, 960)], white, 3)
    txt(763, 947, "10 tiles", 14, white, "middle")
    txt(882, 151, "A library on the western shelf", 29, white, font="DejaVu Serif")
    txt(
        883,
        179,
        "One square per tile    ·    South-facing hall    ·    Jade banners",
        16,
        gold,
    )
    b = terrain(885, 202, 1284, 223, 20, 19, 28)
    route(b, [p for p in walk if p[1] >= 223], jade, 8)
    for lane in lanes:
        line([b(*pt) for pt in lane], "#e5c28b", 11)
    for idx, (name, box) in enumerate(lots.items()):
        w, e, n, s = box
        x, y = b(w, n)
        width, height = (w - e + 1) * 28, (s - n + 1) * 28
        rect(x - 14, y - 14, width, height, "#d4b989", "#3e322a", 0, 5)
        for i in range(1, s - n + 1):
            line(
                [(x - 10, y - 14 + i * 28), (x + width - 18, y - 14 + i * 28)],
                "#bea174",
                1,
            )
        for i in range(1, w - e + 1):
            line(
                [(x - 14 + i * 28, y - 10), (x - 14 + i * 28, y + height - 18)],
                "#bea174",
                1,
            )
        if idx == 0:
            for col in (0, 2, 4, 6):
                cx = x + col * 28
                rect(cx - 12, y - 9, 52, 18, "#794d35", "#51392e")
                for k in range(-8, 38, 5):
                    line([(cx + k, y - 4), (cx + k, y + 5)], white, 3)
            for col in (1, 5):
                cx = x + 28 * col
                rect(cx - 9, y + 46, 46, 21, "#815439", "#573b2e", 3)
                for dx in (0, 28):
                    rect(cx + dx - 7, y + 75, 14, 14, "#2c7564", radius=3)
            for col in (1, 6):
                cx = x + 28 * col
                line([(cx, y + 165), (cx, y + 179)], ink, 3)
                rect(cx - 9, y + 154, 18, 24, "#137264", gold, 1, 2)
            label(x + 98, y - 39, "Scroll library  ·  8 × 5")
            line([(x + 76, y + 126), (x + 120, y + 126)], "#e5c28b", 7)
        else:
            for col in (0, 3):
                cx = x + 28 * col
                rect(cx - 9, y + 36, 18, 56, "#a0564c", white, 4)
                rect(cx - 7, y + 39, 14, 10, white, radius=2)
            line(
                [
                    (x + (46 if idx == 1 else 18), y - 14),
                    (x + (66 if idx == 1 else 38), y - 14),
                ],
                "#e5c28b",
                7,
            )
            label(x + 42, y + 118, "Quarters", white, 14)
    node(b(*court), 1, jade)
    label(1015, 235, "To cave and shrine  ↗", jade)
    txt(885, 770, f"1    Library court    ·    {court[0]}, {court[1]}", 19, jade)
    txt(885, 797, "Two clear tiles separate the library from the uphill trail.", 16)
    txt(885, 836, "2    Cave mouth    ·    1262, 210", 19, amber)
    txt(885, 863, "Turn into the cliff. Leave the lake trail open to pilgrims.", 16)
    txt(885, 902, "3    West trailhead    ·    1257, 202", 19, gold)
    txt(885, 929, f"The proposed trail reaches the cobbles in {len(walk)-1} steps.", 16)
    txt(885, 968, "4    Lower landing    ·    1217, 190", 19, gold)
    txt(885, 995, "Both roads join below the first ascent to the shrine.", 16)
    return "".join(svg) + "</svg>"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    if args.out.resolve().is_relative_to(args.project.resolve()):
        parser.error("Use a separate review directory.")
    t = survey(args.project)
    sheet = chart(t)
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "institute.svg").write_text(sheet)
    (args.out / "index.html").write_text(
        '<!DOCTYPE html><html lang="en"><meta charset="utf-8"><title>Mystic Arts Institute · Site proposal</title><style>body{margin:0;background:#102725}svg{width:100%;height:auto;display:block;margin:auto;max-width:1750px}text{user-select:none}</style>'
        + sheet
        + "</html>"
    )
