"""Draw the proposed Ninja settlement from a saved study, without editing it."""

from pathlib import Path
from collections import deque
import argparse, json, math, base64, struct, zlib
import random
from xml.sax.saxutils import escape


# East and south from the northwest tile. X in the map editor increases west.
def world(p):
    return 1344 - p[0], 184 + p[1]


def box(x, y, w, h):
    return {(i, j) for i in range(x, x + w) for j in range(y, y + h)}


# Tile footprints, outside approach, role. Leave the yard open to the sky.
lots = [
    (
        "Lookout",
        18,
        15,
        3,
        3,
        (17, 16),
        "Simple shelter beside the bend. A Ninja Scout can watch arrivals from here.",
    ),
    (
        "Shared store",
        8,
        10,
        5,
        4,
        (10, 14),
        "A small storehouse facing the homes. Sacks and a common cooking fire suggest where supplies go.",
    ),
    ("West home", 1, 2, 5, 4, (4, 6), "Family home looking onto the winding lane."),
    (
        "Middle home",
        2,
        9,
        4,
        4,
        (6, 10),
        "Small dwelling with a recessed side approach.",
    ),
    (
        "South home",
        0,
        15,
        5,
        4,
        (5, 16),
        "Coastal home with a barrel and a short fence.",
    ),
    (
        "Lower home",
        8,
        16,
        4,
        4,
        (10, 15),
        "A smaller house sharing the storehouse lane.",
    ),
    (
        "Clan hall",
        8,
        1,
        8,
        5,
        (11, 6),
        "Guarded inner court with indigo banners. Room for a leader and clan assignments.",
    ),
    (
        "Training yard",
        17,
        3,
        6,
        8,
        (16, 8),
        "Open practice ground against the mountain. Keep the throwing lanes clear of village traffic.",
    ),
]
flags = {(9, 6), (14, 6)}
posts = {(17, 18), (9, 7), (14, 7)}
hearth = box(13, 11, 2, 2)
props = (
    flags
    | hearth
    | {(18, 3), (21, 3), (21, 8), (19, 8), (12, 14), (13, 10), (2, 14), (1, 14), (5, 8)}
)
fences = [
    (7, 0, 7, 9),
    (7, 9, 10, 9),
    (13, 9, 16, 9),
    (16, 9, 16, 0),
    (7, 0, 16, 0),
    (17, 3, 23, 3),
    (17, 3, 17, 7),
    (17, 9, 17, 11),
    (17, 11, 23, 11),
    (23, 11, 23, 3),
    (0, 13, 0, 19),
    (0, 19, 4, 19),
    (2, 1, 6, 1),
    (6, 1, 6, 4),
    (21, 14, 21, 18),
]
# Proposed trail, from the west bank of the existing bridge. Keep the farm clear.
trail = [
    (53, 94),
    (50, 94),
    (48, 92),
    (47, 90),
    (43, 89),
    (40, 87),
    (39, 84),
    (40, 81),
    (43, 79),
    (44, 76),
    (46, 74),
    (47, 71),
    (50, 70),
    (50, 69),
    (51, 69),
    (53, 65),
    (53, 61),
    (53, 57),
    (53, 53),
    (51, 50),
    (48, 48),
    (43, 48),
    (39, 47),
    (35, 48),
    (32, 46),
    (32, 42),
    (33, 39),
    (32, 35),
    (30, 32),
    (26, 32),
    (24, 30),
    (23, 27),
    (19, 27),
    (16, 26),
    (15, 24),
    (15, 22),
    (16, 20),
]
lanes = [
    [(16, 20), (16, 18), (15, 16), (15, 15), (13, 15), (10, 14), (6, 14), (5, 16)],
    [(15, 15), (16, 13), (16, 10), (16, 8), (16, 9), (11, 9), (11, 6)],
    [(6, 14), (6, 10), (6, 7), (4, 6)],
    [(6, 9), (8, 9), (11, 9)],
    [(10, 14), (10, 15)],
    [(16, 17), (17, 16)],
    [(16, 8), (18, 8)],
]
# Tree trunks and stalks are the blocked tiles. Allow space between crowns.
cherry = {(2, 7), (13, 18)}
grove = {
    (-1, 10),
    (-1, 6),
    (2, 0),
    (7, -2),
    (13, -2),
    (19, 0),
    (23, 1),
    (23, 14),
    (5, 20),
    (1, 21),
    (7, 22),
    (11, 22),
    (14, 21),
    (20, 21),
    (17, 23),
    (21, 24),
    (12, 26),
    (23, 21),
    (9, 24),
    (-3, 18),
    (-4, 13),
    (25, 9),
    (24, 17),
}
bamboo = {
    (x, y)
    for x, y in [
        (0, 1),
        (0, 2),
        (-1, 3),
        (0, 8),
        (0, 9),
        (1, 8),
        (0, 11),
        (1, 12),
        (-2, 15),
        (-1, 19),
        (5, 18),
        (6, 19),
        (6, 20),
        (7, 19),
        (8, 21),
        (11, 20),
        (12, 20),
        (13, 20),
        (13, 21),
        (13, 22),
        (13, 24),
        (12, 24),
        (10, 23),
        (11, 25),
        (9, 21),
        (9, 22),
        (8, 23),
        (15, 0),
        (16, 1),
        (18, 1),
        (19, 1),
        (20, 2),
        (22, 1),
        (22, 2),
        (23, 5),
        (23, 7),
        (24, 8),
        (24, 10),
        (24, 11),
        (17, 12),
        (18, 12),
        (18, 13),
        (19, 13),
        (21, 12),
        (22, 12),
        (22, 13),
        (22, 15),
        (23, 16),
        (22, 18),
        (21, 19),
        (19, 19),
        (18, 20),
        (19, 20),
        (19, 21),
        (18, 22),
        (18, 24),
        (19, 24),
        (20, 25),
        (21, 22),
        (22, 23),
        (22, 21),
        (23, 23),
        (17, 21),
        (17, 22),
        (4, 21),
        (3, 22),
    ]
}


def tiles(points):
    yield points[0]
    for (x, y), (a, b) in zip(points, points[1:]):
        n = max(abs(a - x), abs(b - y))
        for i in range(1, n + 1):
            yield round(x + (a - x) * i / n), round(y + (b - y) * i / n)


def prepare(project):
    state = json.loads((project / "project.json").read_bytes())["state"]
    t = {
        (1344 - r["x"], r["y"] - 184): r["values"]
        for r in state["tiles"]
        if r["level"] == 0
    }
    occupied = set()
    for p in state["placements"]:
        if p["level"] != 0:
            continue
        pos = p["row"].get("position") or p["row"]["start"]
        occupied.add((1344 - pos["x"], pos["y"] - 184))
    return t, occupied


def walk(t, p):
    if p not in t:
        return False
    v = t[p][2]
    return v in (0, 29) or (61 <= v <= 81 and v % 2 == 1)


def validate(t, occupied):
    plot = box(0, 0, 23, 21)
    assert all(t[x, y][0] == 222 for x in range(-1, 23) for y in range(22))
    assert all(walk(t, p) and not any(t[p][3:]) for p in plot)
    solid = grove | bamboo | cherry | props | posts
    assert len(solid) == sum(map(len, [grove, bamboo, cherry, props, posts]))
    for name, x, y, w, h, door, _ in lots:
        pads = box(x, y, w, h)
        assert (
            pads <= plot
            and door not in pads
            and min(abs(door[0] - u) + abs(door[1] - v) for u, v in pads) == 1
        ), name
        if name != "Training yard":
            assert not pads & solid, (name, pads & solid)
            solid |= pads
    path = list(tiles(trail))
    tracks = set(path).union(*(set(tiles(q)) for q in lanes))
    assert not tracks & solid, tracks & solid
    assert not (solid | plot | tracks) & occupied, (solid | plot | tracks) & occupied
    assert not tracks & box(15, 88, 20, 14)
    assert all(walk(t, p) for p in tracks | solid)
    assert all(not any(t[p][3:]) for p in tracks | solid)
    assert all(t[p][2] == 0 for p in plot)
    barriers = set()
    for x, y, u, v in fences:
        for i in range(min(x, u), max(x, u)):
            barriers.add(frozenset([(i, y), (i, y - 1)]))
        for j in range(min(y, v), max(y, v)):
            barriers.add(frozenset([(x, j), (x - 1, j)]))

    def clear(p):
        return walk(t, p) and p not in solid

    for (x, y), (a, b) in zip(path, path[1:]):
        assert clear((x, b)) and clear((a, y)), ((x, y), (a, b))

    def flood(closed):
        src = trail[0]
        queue = deque([src])
        seen = {src}
        while queue:
            x, y = p = queue.popleft()
            for q in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                if q in seen or not clear(q) or q in closed:
                    continue
                if q[0] > 54 or q[1] > 100 or frozenset((p, q)) in barriers:
                    continue
                seen.add(q)
                queue.append(q)
        return seen

    public = flood(box(7, 0, 9, 9) | box(17, 3, 6, 8))
    all_open = flood(set())
    assert tracks <= all_open, tracks - all_open
    assert (10, -4) in public and (-4, 16) in public
    assert all(p in public for p in path)
    for name, x, y, w, h, door, _ in lots:
        assert door in (all_open if name == "Clan hall" else public), name
    assert (20, 6) in all_open and (15, 12) in public
    print("All plot, entrance, training, hearth and approach checks passed.")
    print("Approach length", len(path) - 1, "steps with diagonal movement.")


def png_url(rows):
    """Encode a small relief grid for the map inset."""

    def chunk(tag, data):
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data))
        )

    size = struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 2, 0, 0, 0)
    scan = b"".join(b"\0" + b"".join(bytes(px) for px in row) for row in rows)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", size)
        + chunk(b"IDAT", zlib.compress(scan, 9))
        + chunk(b"IEND", b"")
    )
    return "data:image/png;base64," + base64.b64encode(png).decode()


def relief(t, x, y):
    z, c, f, r, *_ = t.get((x, y), (0, 0, 2, 0))
    if f == 2:
        return (
            (54, 112, 124)
            if any(
                t.get((x + i, y + j), (0, 0, 2))[2] != 2
                for i, j in ((0, 1), (0, -1), (1, 0), (-1, 0))
            )
            else (36, 77, 89)
        )
    if f in (29, 4):
        return (216, 183, 128)
    if r:
        return (152, 89, 60)
    if 61 <= f <= 82:
        return (218, 196, 144)
    color = (140, 160, 100) if z < 90 else (103, 137, 91) if z < 240 else (82, 113, 80)
    if f in (60, 255):
        color = (122, 119, 95)
    if f in (55, 59):
        color = (223, 228, 213)
    slope = (
        t.get((x + 1, y), (z,))[0]
        - t.get((x - 1, y), (z,))[0]
        + t.get((x, y + 1), (z,))[0]
        - t.get((x, y - 1), (z,))[0]
    )
    amount = min(35, max(-35, slope * 0.58)) + (c % 9 - 4) * 0.8
    return tuple(int(min(255, max(0, k + amount))) for k in color)


def draw(t):
    rng = random.Random(194)
    w, h = 1450, 1030
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="{w}" height="{h}" viewBox="0 0 {w} {h}" font-family="DejaVu Sans,sans-serif">'
    ]
    out = parts.append

    def box_(x, y, w, h, c, rx=0):
        out(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{c}"/>')

    def text(
        x, y, s, size=16, c="#eee6cf", anchor="start", font="DejaVu Sans", bold=400
    ):
        out(
            f'<text x="{x}" y="{y}" text-anchor="{anchor}" fill="{c}" font-family="{font}" font-size="{size}" font-weight="{bold}">{escape(s)}</text>'
        )

    def dot(x, y, r, c):
        out(f'<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"/>')

    def line(q, c, width, dash=""):
        points = " ".join(f"{x},{y}" for x, y in q)
        out(
            f'<polyline points="{points}" fill="none" stroke="{c}" stroke-width="{width}" stroke-linecap="round" stroke-linejoin="round" stroke-dasharray="{dash or "none"}"/>'
        )

    def number(x, y, n):
        dot(x, y, 14, "#edd397")
        dot(x, y, 12, "#273658")
        text(x, y + 5, str(n), 14, "#fff6d7", "middle", bold=700)

    box_(0, 0, w, h, "#162928")
    text(34, 37, "EASTERN ISLAND     /     SETTLEMENT STUDY", 14, "#deb977", bold=700)
    text(32, 87, "Ninja clan village", 43, "#fff2ce", font="DejaVu Serif")
    text(
        980,
        83,
        "Western mountains     ·     23 × 21 tiles     ·     Level 0",
        17,
        "#c2d1bd",
        "end",
    )
    out(
        '<defs><clipPath id="frame"><rect x="32" y="109" width="950" height="875"/></clipPath></defs><g clip-path="url(#frame)">'
    )

    def pos(x, y):
        return (257 + 25 * x, 234 + 25 * y)

    def mid(x, y):
        return pos(x + 0.5, y + 0.5)

    box_(32, 109, 950, 875, "#275464")
    for x in range(-9, 29):
        for y in range(-5, 30):
            p, q = pos(x, y)
            v = t.get((x, y), (0, 0, 2))
            if v[2] == 2:
                if rng.random() < 0.45:
                    line([(p + 6, q + 11), (p + 15, q + 11)], "#3e7481", 1.4)
                continue
            c = relief(t, x, y)
            box_(p, q, 25.15, 25.15, "#%02x%02x%02x" % c)
            if not walk(t, (x, y)):
                line([(p + 3, q + 19), (p + 10, q + 9), (p + 17, q + 15)], "#555d4c", 2)
                line([(p + 10, q + 7), (p + 19, q + 15)], "#bbb594", 2)
            else:
                for _ in range(4):
                    i, j = rng.uniform(2, 23), rng.uniform(2, 23)
                    dot(
                        p + i,
                        q + j,
                        rng.uniform(0.6, 1.7),
                        rng.choice(["#5d7e51", "#859e65", "#597552"]),
                    )
    out('<g id="tracks">')
    for path in [trail, *lanes]:
        line([mid(*p) for p in path], "#958357", 32 if path is not trail else 27)
    for path in [trail, *lanes]:
        q = [mid(*p) for p in path]
        main = path is trail
        line(q, "#c5a575", 27 if not main else 21)
        for a, b in tiles(path):
            if a > 29 or b > 30:
                continue
            x, y = mid(a, b)
            for _ in range(8):
                dot(
                    x + rng.uniform(-11, 11),
                    y + rng.uniform(-10, 10),
                    rng.uniform(0.6, 1.85),
                    rng.choice(["#ae8e5b", "#d3b682"]),
                )
    out("</g>")

    def fence(x, y, a, b):
        line([pos(x, y), pos(a, b)], "#483e32", 6)
        line([pos(x, y), pos(a, b)], "#cda86a", 3)
        for u, v in tiles([(x, y), (a, b)]):
            dot(*pos(u, v), 4, "#493a26")
            dot(*pos(u, v), 2.45, "#dec089")

    out('<g id="features">')
    for x, y in sorted(grove | bamboo | cherry):
        a, b = mid(x, y)
        if (x, y) in bamboo:
            dot(a + 2, b + 2, 13, "#425f3c")
            for j in range(7):
                c = a + rng.uniform(-8, 8)
                d = b + rng.uniform(-7, 7)
                line([(c - 3, d + 4), (c + 1, d - 4)], "#314e32", 5)
                line(
                    [(c - 4, d + 3), (c, d - 6)],
                    rng.choice(["#94aa4c", "#b2b863", "#758e42"]),
                    3,
                )
        else:
            pink = (x, y) in cherry
            shades = (
                ["#ad6e66", "#d79486", "#edb5a2", "#f1ccbb"]
                if pink
                else ["#314e37", "#3c6241", "#547a46", "#6d8d4c"]
            )
            dot(a + 3, b + 5, 21, "#365239")
            for j in range(10):
                dx = math.cos(j * 2.4) * 12
                dy = math.sin(j * 2.4) * 12
                dot(a + dx, b + dy, 11, shades[0])
                dot(a + dx - 1, b + dy - 2, 9, shades[1 if dy > 0 else 2])
            dot(a, b, 13, shades[2])
            dot(a - 4, b - 5, 8, shades[3])
    for u in fences:
        fence(*u)

    def roof(x, y, dx, dy, style):
        a, b = pos(x, y)
        w = dx * 25
        h = dy * 25
        shadow, lower, upper, crest = {
            "hall": ("#202d34", "#384852", "#566873", "#96a4a4"),
            "cedar": ("#4a3125", "#815033", "#a67147", "#dda66d"),
            "straw": ("#5d412b", "#a47240", "#c28d51", "#ecc080"),
        }[style]
        box_(a + 3, b + 5, w, h, "#3a4b34")
        box_(a, b, w, h, shadow)
        box_(a + 3, b + 3, w - 6, h / 2 - 3, upper)
        box_(a + 3, b + h / 2, w - 6, h / 2 - 3, lower)
        for i in range(7, w - 3, 8):
            line([(a + i, b + 4), (a + i, b + h - 5)], shadow, 1)
        for i in range(11, h - 5, 10):
            line(
                [(a + 4, b + i), (a + w - 5, b + i)], lower if i < h / 2 else shadow, 1
            )
        line([(a, b + h / 2), (a + w, b + h / 2)], shadow, 7)
        line([(a + 1, b + h / 2 - 1), (a + w - 1, b + h / 2 - 1)], crest, 3)
        if style == "hall":
            for d in (0, h):
                line(
                    [
                        (a - 4, b + d - 5),
                        (a + 12, b + d),
                        (a + w - 12, b + d),
                        (a + w + 4, b + d - 5),
                    ],
                    shadow,
                    6,
                )

    box_(*pos(17.16, 3.16), 142, 192, "#b59362")
    for x in (18, 21):
        for r, c in [(11, "#463323"), (9, "#f7e2b2"), (6, "#943e29"), (3, "#f7e2b2")]:
            dot(*mid(x, 3), r, c)
        line([mid(x, 4), mid(x, 7)], "#e6c998", 2, "4 7")
    for x in (19, 21):
        a, b = mid(x, 8)
        line([(a, b - 9), (a, b + 8)], "#5e3c28", 6)
        line([(a - 7, b - 3), (a + 7, b - 3)], "#5e3c28", 5)
    for i, (name, x, y, dx, dy, (tx, ty), _) in enumerate(lots[:-1]):
        roof(x, y, dx, dy, "hall" if i == 6 else "cedar" if i in (1, 3, 5) else "straw")
        px, py = pos(tx, ty)
        if tx < x:
            box_(px + 17, py + 3, 12, 19, "#f2d394")
        elif tx >= x + dx:
            box_(px - 4, py + 3, 12, 19, "#f2d394")
        else:
            box_(px + 3, py - 4 if ty >= y + dy else py + 17, 19, 12, "#f2d394")
    for x, y in flags:
        a, b = mid(x, y)
        box_(a - 9, b - 13, 18, 26, "#243054")
        box_(a - 7, b - 11, 14, 21, "#464f93")
        line(
            [(a, b - 6), (a + 4, b - 1), (a, b + 4), (a - 4, b - 1), (a, b - 6)],
            "#f6e3b2",
            1.6,
        )
    for x, y in posts:
        a, b = mid(x, y)
        dot(a, b, 8, "#272339")
        dot(a, b - 2, 6, "#505077")
        box_(a - 4, b - 2, 8, 2, "#edcd93")
    for x, y in [(1, 14), (2, 14), (13, 10), (12, 14), (5, 8)]:
        a, b = mid(x, y)
        box_(a - 9, b - 9, 18, 18, "#65482f")
        box_(a - 7, b - 7, 14, 14, "#b78d50")
        line([(a - 6, b - 6), (a + 6, b + 6)], "#64472e", 2)
    a, b = pos(13, 11)
    box_(a + 1, b + 1, 48, 48, "#493727")
    box_(a + 5, b + 5, 40, 40, "#917761")
    dot(a + 25, b + 25, 16, "#372826")
    dot(a + 25, b + 25, 11, "#c25732")
    dot(a + 22, b + 25, 6, "#ffcf72")
    out("</g>")
    out('<g id="numbers">')
    for n, (x, y) in enumerate(
        [(19.5, 16.5), (10.5, 12), (3.5, 4), (12, 3.5), (20, 5.7)], 1
    ):
        number(*pos(x, y), n)
    out("</g>")
    out('<g id="grid" visibility="hidden" opacity="0.45">')
    for i in range(-9, 30):
        line([pos(i, -5), pos(i, 30)], "#fff9da", 1)
    for i in range(-5, 31):
        line([pos(-9, i), pos(29, i)], "#fff9da", 1)
    out("</g>")
    out(
        '<rect x="257" y="234" width="575" height="525" stroke="#f8e5a2" stroke-width="2" stroke-dasharray="7 6" fill="none"/>'
    )

    def tag(x, y, title):
        w = len(title) * 8.6 + 20
        box_(x - w / 2, y - 18, w, 28, "#1b302a", 4)
        text(x, y + 1, title, 14, "#fff1c9", "middle")

    tag(552, 183, "North ridge")
    tag(131, 517, "West coast")
    tag(899, 398, "Rock face")
    tag(825, 949, "To the west bridge →")
    out(
        '<rect id="pointer" visibility="hidden" width="25" height="25" fill="#fff" fill-opacity=".24" stroke="#fff2a1" stroke-width="2" pointer-events="none"/></g>'
    )
    text(
        32,
        1012,
        "Dashed line   /   Level shelf      •      Cream marks   /   Entrances      •      Indigo   /   Clan posts",
        15,
        "#d2d6bd",
    )
    text(977, 1012, "N  ↑", 17, "#f1d290", "end", bold=700)
    text(1015, 38, "ISLAND LOCATION", 14, "#deb977", bold=700)
    url = png_url([[relief(t, x, y) for x in range(-39, 181)] for y in range(-70, 190)])
    out(
        f'<image x="1015" y="57" width="407" height="481" xlink:href="{url}" image-rendering="pixelated"/>'
    )

    def inset(x, y):
        return (1015 + (x + 39 + 0.5) * 1.85, 57 + (y + 70 + 0.5) * 1.85)

    coords = [inset(*p) for p in trail]
    line(coords, "#52432e", 5)
    line(coords, "#ffd791", 2.9, "4 4")
    for x, y in [(53, 94), (16, 20)]:
        dot(*inset(x, y), 5, "#1b2928")
        dot(*inset(x, y), 3.3, "#ffcf76")
    px, py = inset(0, 0)
    out(
        f'<rect x="{px-2}" y="{py-2}" width="45" height="41" fill="#333865" fill-opacity=".75" stroke="#fff2aa" stroke-width="2"/>'
    )
    tag(1111, 166, "Ninja village")
    tag(1300, 379, "Capital")
    tag(1260, 230, "Lake")
    text(1015, 566, "Dotted line   /   Proposed woodland trail", 15, "#ced9c4")
    for i, (title, s) in enumerate(
        [
            ("Lookout", "An open shelter above the last bend."),
            ("Communal stores", "Food and a shared fire at the centre."),
            ("Four homes", "Small houses along the coastal lane."),
            ("Clan hall", "Two indigo banners frame the court."),
            ("Training yard", "Practice lanes face the mountain."),
        ],
        1,
    ):
        y = 617 + (i - 1) * 73
        number(1031, y, i)
        text(1058, y + 6, title, 20, "#fff0cd", font="DejaVu Serif")
        text(1058, y + 30, s, 15, "#c5d1bd")
    line([(1015, 971), (1422, 971)], "#475e50", 1)
    text(1015, 1005, "Centre   /   1333, 194, 0", 17, "#efd092")
    out("</svg>")
    return "".join(parts)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    if args.out.resolve().is_relative_to(args.project.resolve()):
        parser.error("Choose a separate review directory.")
    terrain, occupied = prepare(args.project)
    validate(terrain, occupied)
    sheet = draw(terrain)
    template = Path(__file__).with_name("ninja.html").read_text()
    html = template.replace("<!--drawing-->", sheet).replace(
        "/*lots*/", json.dumps(lots)
    )
    dest = args.out
    dest.mkdir(exist_ok=True, parents=True)
    (dest / "settlement.svg").write_text(sheet)
    (dest / "index.html").write_text(html)
    data = dict(
        source=args.project.name,
        level=0,
        origin=world((0, 0)),
        footprints=[
            dict(
                name=name, northwest=world((x, y)), width=w, depth=h, approach=world(p)
            )
            for name, x, y, w, h, p, _ in lots
        ],
        trail=[world(p) for p in tiles(trail)],
        lanes=[[world(p) for p in tiles(q)] for q in lanes],
        fences=[[world((x, y)), world((u, v))] for x, y, u, v in fences],
        **{
            label: [world(p) for p in sorted(points)]
            for label, points in [
                ("indigo", flags),
                ("posts", posts),
                ("hearth", hearth),
                ("bamboo", bamboo),
                ("cherry", cherry),
                ("trees", grove),
                ("other_props", props - flags - hearth),
            ]
        },
    )
    (dest / "plan.json").write_text(json.dumps(data, indent=2) + "\n")


if __name__ == "__main__":
    main()
