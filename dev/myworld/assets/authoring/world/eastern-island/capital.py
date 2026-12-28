"""Proposed capital footprints on the Eastern island study. Never writes map data."""

from pathlib import Path
import argparse
import json

import numpy as np
from scipy.ndimage import label

import review
import terrain as t

# Local east and south from the northwest tile at 1276, 255.
U, V = 115, 159

# Label, east, south, width, depth, public side, use, planning note.
lots = [
    (
        "Palace",
        10,
        5,
        17,
        8,
        "S",
        "court",
        "Main hall. The compound includes two wings, a courtyard and a south gate.",
    ),
    ("Guard", 5, 15, 7, 6, "E", "court", "Guard quarters overlooking the courtyard."),
    (
        "Hall",
        25,
        15,
        7,
        6,
        "W",
        "court",
        "A second hall for palace services or quests.",
    ),
    (
        "Fans",
        48,
        4,
        8,
        6,
        "W",
        "shop",
        "Required weapon for ninja scrolls. First shop on the road down from the shrine.",
    ),
    (
        "Paper",
        48,
        11,
        8,
        5,
        "W",
        "extra",
        "Basic papermaking tools and entry-level blanks. Keep high-tier paper player-made.",
    ),
    (
        "Herbs",
        48,
        18,
        8,
        6,
        "W",
        "extra",
        "Apothecary for vials and common supplies. Rare plants and monster parts stay valuable.",
    ),
    (
        "Swords",
        4,
        29,
        9,
        7,
        "N",
        "shop",
        "Two-handed sword shop facing the palace road.",
    ),
    (
        "Shells",
        16,
        29,
        9,
        7,
        "N",
        "shop",
        "Turtle shell armor. Combine Kappa shells and metal.",
    ),
    (
        "Bows",
        28,
        29,
        9,
        7,
        "N",
        "shop",
        "Longbows and arrows near the western entrance.",
    ),
    (
        "Robes",
        48,
        29,
        8,
        7,
        "N",
        "shop",
        "Sokutai-style Mystic robes. Keep ninja garb with the clans.",
    ),
    (
        "Textiles",
        59,
        29,
        9,
        7,
        "N",
        "extra",
        "Wool and sewing supplies. Could share the clothier if space gets tight.",
    ),
    (
        "General",
        4,
        43,
        9,
        6,
        "N",
        "extra",
        "Tools and everyday supplies beside the workshop.",
    ),
    (
        "Gems",
        16,
        43,
        7,
        6,
        "N",
        "extra",
        "Jeweler. First space to reclaim until Horai jewels have a use.",
    ),
    (
        "Bank",
        30,
        43,
        10,
        7,
        "E",
        "service",
        "Open to the main street. Close to both the docks and the workshop.",
    ),
    (
        "Fish",
        32,
        53,
        8,
        6,
        "E",
        "shop",
        "Buys catches. Zero starting stock and no automatic restock.",
    ),
    (
        "Rods",
        48,
        53,
        7,
        6,
        "W",
        "shop",
        "Fishing rods opposite the fish buyer, above the landing.",
    ),
    (
        "Produce",
        48,
        43,
        9,
        5,
        "W",
        "extra",
        "Low-tier produce only. Buy higher-tier crops from players without reselling them.",
    ),
    (
        "Tea house",
        61,
        43,
        10,
        7,
        "N",
        "extra",
        "Serve simple low-tier meals. Accept better dishes from players without reselling them.",
    ),
    (
        "Kitchen",
        74,
        43,
        8,
        7,
        "W",
        "service",
        "Public cooking range. Reserve direct street access independent of the tea house.",
    ),
    (
        "Forge",
        4,
        53,
        10,
        6,
        "N",
        "service",
        "Furnace and anvil beside the trading street.",
    ),
    (
        "Workshop",
        17,
        53,
        11,
        6,
        "N",
        "service",
        "Spinning and crafting space. Exact metal-thread process pending.",
    ),
    (
        "Storehouse",
        61,
        53,
        12,
        6,
        "N",
        "service",
        "Cargo sheds on the upper quay. Space for future port services.",
    ),
]
for i, (x, y, w, h, side) in enumerate(
    [
        (61, 4, 8, 6, "S"),
        (74, 3, 7, 7, "S"),
        (61, 16, 7, 7, "N"),
        (74, 16, 8, 6, "N"),
        (72, 29, 10, 7, "N"),
        (76, 53, 6, 6, "N"),
    ]
):
    lots.append(
        (
            f"Home {i+1}",
            x,
            y,
            w,
            h,
            side,
            "home",
            "Residential plot with space outside for a small garden.",
        )
    )

# Corner, width, depth, treatment. Each recess belongs to its existing plot.
# The inner row of a covered recess holds a display or bench, with space
# for customers and a clear end tile to reach the shop door.
fronts = {
    "Fish": ("SE", 5, 3, "Fresh catch counter"),
    "Produce": ("NW", 6, 3, "Produce baskets"),
    "Tea house": ("NE", 5, 4, "Tea veranda"),
    "Shells": ("NW", 4, 3, "Armor display"),
    "Textiles": ("SE", 5, 3, "Fabric display"),
    "Forge": ("NE", 4, 3, "Work yard"),
    "Home 2": ("SW", 3, 3, "Garden"),
    "Home 3": ("NE", 3, 3, "Garden"),
    "Home 5": ("SE", 4, 3, "Garden"),
}


def frontage(lot):
    name, x, y, w, h, *_ = lot
    corner, width, depth, kind = fronts[name]
    assert 2 <= width <= w - 3 and 2 <= depth <= h - 2
    north, west = corner[0] == "N", corner[1] == "W"
    left = x if west else x + w - width
    top = y if north else y + h - depth
    recess = (left, top, width, depth)
    display = None
    if kind not in ("Garden", "Work yard"):
        # Leave the inner corner open as the doorway.
        display = (
            left + int(not west),
            top + (depth - 1 if north else 0),
            width - 1,
            1,
        )
    return dict(recess=recess, display=display, kind=kind, north=north, west=west)


# Rectangles of road and paving. The southern landing and docks are below the city.
streets = [
    (42, 0, 4, 60),
    (0, 25, 85, 3),
    (0, 38, 85, 4),
    (38, 25, 10, 18),
    (46, 3, 2, 21),
    (37, 34, 11, 4),
    (35, 0, 2, 25),
    (57, 0, 2, 26),
    (58, 12, 25, 2),
    (70, 0, 2, 25),
    (12, 16, 13, 4),
    (17, 13, 3, 12),
    (14, 28, 2, 10),
    (26, 28, 2, 10),
    (69, 28, 2, 10),
    (24, 42, 5, 9),
    (40, 43, 8, 17),
    (3, 50, 79, 2),
    (58, 42, 2, 18),
    (72, 42, 2, 8),
    (-19, 23, 5, 2),
    (-9, 23, 6, 2),
    (-5, 25, 5, 2),
    (42, 60, 3, 8),
    (36, 67, 12, 1),
    (36, 68, 9, 1),
]
trees = [
    [6, 6],
    [6, 11],
    [30, 6],
    [30, 11],
    [39, 4],
    [39, 9],
    [39, 14],
    [39, 19],
    [39, 23],
    [63, 2],
    [79, 1.9],
    [65, 24],
    [76, 24],
    [32, 62],
    [61, 60],
    [20, 61],
    [10, 61],
    [84, 6],
    [84, 11],
    [84, 17],
    [84, 22],
    [2, 47],
    [14, 15],
    [22, 15],
    [54, 61],
    [27, 60],
    [46, 64],
    [9, 24],
    [28, 24],
    [2, 33],
]
walls = [(2, 2, 33, 1), (2, 3, 1, 21), (34, 3, 1, 21), (3, 23, 14, 1), (20, 23, 14, 1)]
docks = [(-14, 23, 5, 2), (36, 69, 3, 10), (42, 69, 3, 8), (39, 70, 3, 2)]


# Preserve a two-tile approach through the existing hillside.
def approach():
    # Find a two-tile path with a gentle bias toward level ground and fewer bends.
    costs = {59: (0, [59])}
    for y in range(-46, 0):
        step = {}
        for x in range(40, 66):
            if t.blocked[V + y, U + x : U + x + 2].any():
                continue
            slope = int(t.slope[V + y, U + x : U + x + 2].max())
            options = [
                (cost + abs(x - prev) * 2 + slope, route + [x])
                for prev, (cost, route) in costs.items()
                if abs(x - prev) <= 1
            ]
            if options:
                step[x] = min(options)
        costs = step
    return [(x, y, 2, 1) for y, x in enumerate(costs[43][1], -47)]


def rect(r):
    x, y, w, h = r
    return np.s_[V + y : V + y + h, U + x : U + x + w]


def door(lot):
    name, x, y, w, h, side, *_ = lot
    if name in fronts:
        bay = frontage(lot)
        left, top, width, depth = bay["recess"]
        # All recessed entrances open onto the inner edge of the long wing.
        return (
            left + (width - 1 if bay["west"] else 0),
            top + (depth - 1 if bay["north"] else 0),
        )
    return {
        "N": (x + w // 2, y - 1),
        "S": (x + w // 2, y + h),
        "E": (x + w, y + h // 2),
        "W": (x - 1, y + h // 2),
    }[side]


def verify(save, road):
    if save:
        state = json.loads((save / "project.json").read_bytes())["state"]
        seen = set()
        for tile in state["tiles"]:
            x, y = 1276 - tile["x"], tile["y"] - 255
            if tile["level"] == 0 and -19 <= x < 94 and -47 <= y < 81:
                u, v = U + x, V + y
                assert tile["values"] == [
                    t.z[v, u],
                    t.color[v, u],
                    t.overlay[v, u],
                    0,
                    0,
                    0,
                    0,
                ], tile
                seen.add((x, y))
        assert len(seen) == 113 * 128
        for entry in state["placements"]:
            pos = entry["row"]["position"]
            assert entry["level"] != 0 or not (
                1183 <= pos["x"] <= 1295 and 208 <= pos["y"] <= 335
            ), entry
        print("Saved terrain and clear building area verified", save.name)
    used = np.zeros_like(t.blocked)
    for r in road:
        assert not t.blocked[rect(r)].any(), r
        used[rect(r)] = True
    for r in docks:
        assert t.water[rect(r)].all(), r
        used[rect(r)] = True
    # Routing restricted to the planned public strip and the city, with no
    # shortcuts across the surrounding terrain, roofs or garden walls.
    inside = np.zeros_like(used)
    inside[rect((0, 0, 85, 60))] = True
    clear = (inside | used) & ~t.blocked
    for r in docks:
        clear[rect(r)] = True
    for r in walls + [lot[1:5] for lot in lots]:
        region = rect(r)
        assert (
            inside[region].all()
            and not used[region].any()
            and (t.q[:, region[0], region[1]] == 64).all()
        ), r
        used[region] = True
        clear[region] = False
    assert fronts.keys() <= {lot[0] for lot in lots}
    for lot in lots:
        if lot[0] in fronts:
            bay = frontage(lot)
            clear[rect(bay["recess"])] = True
            if bay["display"]:
                clear[rect(bay["display"])] = False
            elif bay["kind"] == "Garden":
                x, y, width, depth = bay["recess"]
                clear[V + y + depth // 2, U + x + width // 2] = False
    for x, y in trees:
        u, v = U + int(x), V + int(y)
        assert not used[v, u], (x, y)
        clear[v, u] = False
    for restricted in (False, True):
        mask = clear.copy()
        if restricted:
            mask[rect((2, 2, 33, 22))] = False
        areas = label(mask)[0]
        root = areas[V - 47, U + 59]
        assert root
        for lot in lots:
            if restricted and lot[6] == "court":
                continue
            x, y = door(lot)
            assert areas[V + y, U + x] == root, lot
            if lot[0] in fronts:
                bay = frontage(lot)
                opening = rect(bay["recess"])
                assert (areas[opening][mask[opening]] == root).all(), lot
                if bay["display"]:
                    left, top, width, _ = bay["display"]
                    aisle = top + (-1 if bay["north"] else 1)
                    assert (areas[rect((left, aisle, width, 1))] == root).all(), lot
        for x, y in [(-19, 23), (36, 78), (44, 76), (0, 26), (84, 39)]:
            assert areas[V + y, U + x] == root
    print(
        "Verified",
        len(lots),
        "footprints, the bridge, both piers and approaches with palace access open and closed.",
    )
    print("Road max slope", max(t.slope[rect(r)].max() for r in road))
    print(
        "Plots",
        sum(l[3] * l[4] for l in lots),
        "of 5100 tiles. Optional shops",
        sum(l[3] * l[4] for l in lots if l[6] == "extra"),
    )


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("out", type=Path)
    cli.add_argument("--check-save", type=Path)
    args = cli.parse_args()
    road = streets + approach()
    verify(args.check_save, road)
    data = dict(
        trees=trees,
        lots=lots,
        fronts={
            lot[0]: dict(frontage(lot), door=door(lot))
            for lot in lots
            if lot[0] in fronts
        },
        streets=road,
        walls=walls,
        docks=docks,
        terrain=review.pack(review.relief()),
        width=t.z.shape[1],
        height=t.z.shape[0],
    )
    template = Path(__file__).with_suffix(".html")
    args.out.mkdir(exist_ok=True, parents=True)
    (args.out / "index.html").write_text(
        template.read_text().replace("__CITY__", json.dumps(data))
    )
