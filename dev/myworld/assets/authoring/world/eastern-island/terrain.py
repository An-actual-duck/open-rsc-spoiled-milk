"""Eastern island planning grid. u east, v south. Independent of the loaded game."""

from pathlib import Path
import numpy as np
import shrine
from scipy.ndimage import (
    binary_dilation,
    minimum_filter,
    gaussian_filter as blur,
    distance_transform_edt as dist,
    label,
    map_coordinates,
)
from scipy.spatial import cKDTree
from scipy.interpolate import PchipInterpolator

rng = np.random.default_rng(121280)
V, U = np.indices((336, 240))


def noise(size):
    a = rng.normal(size=(336 // size + 5, 240 // size + 5))
    b = map_coordinates(a, [V / size + 1, U / size + 1], order=3)
    return (b - b.mean()) / b.std()


def smooth(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def ellipse(x, y, w, h):
    return np.hypot((U - x) / w, (V - y) / h)


def hill(x, y, w, h):
    return np.exp(-ellipse(x, y, w, h) ** 2)


def biggest(area):
    labels, n = label(area)
    return labels == 1 + np.argmax(np.bincount(labels.ravel())[1:])


def polygon(vertices):
    mask = np.zeros(V.shape, bool)
    for (x, y), (a, b) in zip(vertices, vertices[1:] + vertices[:1]):
        if y != b:
            mask ^= ((V < y) != (V < b)) & (U < (a - x) * (V - y) / (b - y) + x)
    return mask


def signed(mask):
    return dist(mask) - dist(~mask)


def profile(knots):
    return PchipInterpolator(*zip(*knots))(np.clip(V, knots[0][0], knots[-1][0]))


# Broken northern headlands, sheltered southeastern harbour, longer west coast.
outline = [
    (19, 148),
    (28, 126),
    (21, 109),
    (33, 97),
    (43, 92),
    (41, 79),
    (31, 67),
    (37, 54),
    (45, 49),
    (51, 61),
    (63, 64),
    (67, 51),
    (76, 41),
    (72, 32),
    (87, 25),
    (101, 30),
    (115, 22),
    (129, 18),
    (137, 26),
    (155, 25),
    (160, 39),
    (149, 55),
    (156, 65),
    (168, 60),
    (180, 40),
    (190, 34),
    (200, 43),
    (199, 57),
    (190, 63),
    (205, 77),
    (211, 93),
    (198, 97),
    (192, 113),
    (203, 122),
    (217, 120),
    (216, 129),
    (202, 144),
    (189, 153),
    (193, 164),
    (203, 168),
    (210, 185),
    (198, 207),
    (191, 228),
    (196, 241),
    (211, 250),
    (207, 264),
    (189, 257),
    (175, 240),
    (167, 226),
    (157, 219),
    (142, 223),
    (134, 238),
    (117, 245),
    (118, 260),
    (109, 271),
    (91, 288),
    (80, 279),
    (81, 260),
    (66, 256),
    (53, 262),
    (42, 273),
    (28, 266),
    (36, 252),
    (36, 237),
    (26, 218),
    (30, 205),
    (20, 196),
    (28, 184),
    (44, 184),
    (47, 168),
    (38, 159),
    (23, 161),
]
rough = 2.35 * noise(10) + 1.17 * noise(4) + 0.51 * noise(2) + 0.15 * noise(1)
protect = 1 - np.maximum(hill(48, 97, 20, 21), hill(175, 205, 30, 32))
coast = biggest(blur(signed(polygon(outline)), 1.7) + rough > 6 * protect)
coast = ~biggest(~coast)

# Eastern headlands, sheltered capital bay and southern sand spit.
promontory = [
    (155, 174),
    (165, 146),
    (181, 135),
    (190, 139),
    (197, 144),
    (211, 141),
    (207, 146),
    (217, 150),
    (218, 158),
    (224, 167),
    (223, 175),
    (228, 180),
    (232, 188),
    (228, 196),
    (219, 191),
    (211, 195),
    (209, 204),
    (216, 215),
    (215, 220),
    (211, 226),
    (216, 230),
    (203, 233),
    (194, 245),
    (191, 252),
    (196, 264),
    (186, 256),
    (180, 240),
    (168, 231),
    (159, 229),
    (147, 229),
    (138, 235),
    (137, 248),
    (145, 258),
    (136, 256),
    (123, 245),
    (114, 239),
    (109, 225),
    (113, 211),
    (135, 194),
]
extra = blur(signed(polygon(promontory)), 2.2) + rough * 0.68
coast = ~biggest(~biggest(coast | (extra > 0)))


# Lake and river flow into the southern inlet. Three straight five-tile spans.
riverU = profile(
    [
        (110, 151),
        (125, 145),
        (135, 133),
        (141, 133),
        (150, 121),
        (158, 101),
        (169, 93),
        (179, 103),
        (187, 103),
        (199, 98),
        (210, 104),
        (222, 97),
        (229, 97),
        (239, 89),
        (250, 96),
        (263, 109),
        (275, 116),
    ]
)
radius = profile(
    [
        (112, 3),
        (132, 2),
        (147, 3.25),
        (155, 2),
        (168, 3),
        (181, 2),
        (205, 2.8),
        (219, 2),
        (232, 3),
        (245, 5),
        (260, 10),
        (272, 13),
    ]
)
bridge = [(133, 134), (103, 182), (97, 225)]
riverU += noise(4)[:, 0:1] * 0.8
radius += noise(6)[:, 0:1] * 0.53
for x, y in bridge:
    flat = smooth((abs(V - y - 0.5) - 3.5) / 5)
    riverU = x + (riverU - x) * flat
    radius = 2 + (radius - 2) * flat
river = (
    (V >= 110)
    & (V < 269)
    & (abs(U - np.rint(riverU)) <= np.maximum(1, np.rint(radius)))
)
lake = (
    np.minimum(ellipse(152, 113, 12, 13), ellipse(159, 117, 12, 8)) + 0.082 * noise(4)
) < 1
water = biggest(~coast | lake | river)
land = biggest(~water)
water = ~land
cd = blur(dist(coast), 1)
bank = dist(~(river | lake))
# Sinuous ridges and saddles. Heights are native elevation units.
n1, n2, n3, n4 = noise(17), noise(6), noise(2), noise(33)
base = 73 + 29 * n1 + 9 * n2 + 3 * n3 + 17 * n4
fold = 0.74 + 0.26 * (1 - abs(noise(9)) * 0.52) + 0.08 * n2 + 0.09 * n1
for cx, cy, w, h, z in [
    (49, 70, 18, 25, 415),
    (78, 37, 28, 11, 420),
    (135, 32, 23, 13, 370),
    (181, 63, 15, 18, 576),
    (192, 87, 11, 24, 270),
    (180, 132, 23, 14, 421),
    (59, 125, 24, 19, 300),
    (38, 150, 15, 25, 405),
    (55, 161, 26, 16, 363),
    (39, 212, 15, 17, 310),
    (68, 199, 18, 10, 195),
    (55, 247, 31, 9, 125),
    (85, 266, 18, 20, 357),
    (188, 237, 12, 30, 237),
    (199, 185, 12, 19, 119),
]:
    base += hill(cx, cy, w, h) * z * fold

# Carry the low eastern ridges out to the tips. The central bay stays low.
slope_hills = (
    210 * hill(199, 142, 14, 8)
    + 170 * hill(212, 154, 7, 14)
    + 70 * hill(211, 163, 8, 12)
    + 128 * hill(224, 186, 9, 7)
    + 65 * hill(211, 216, 6, 11)
    + 187 * hill(210, 226, 9, 9)
    + 130 * hill(189, 243, 9, 16)
    + 115 * hill(129, 241, 8, 10)
)
base += slope_hills * fold

# Snow cone and central bowl. Alternate long lava ribs with narrow erosion channels.
dx = U - 108
dy = V - 81
r = np.hypot(dx, dy)
a = np.arctan2(dy, dx)
ribs = (
    0.42 * np.sin(9 * a)
    + 0.27 * np.sin(17 * a + 0.09 * r)
    + 0.22 * np.sin(23 * a + 0.08 * r)
    + 0.12 * np.sin(33 * a)
)
cone = np.maximum(0, 1 - r / (59 + 4 * n1 + 5 * ribs)) ** 1.52 * 1990
cone *= 1 + 0.09 * ribs * smooth((r - 4) / 13)
cone -= np.maximum(0, 1 - r / 6.6) ** 1.2 * 778
base += cone
# Gradual shelves at the foot of the volcano and on the southern plain.
base = blur(np.maximum(base, 17), 1.3)
plots = [
    ("Castle town", 115, 159, 85, 60, 64),
    ("Mountain village", 47, 88, 23, 21, 222),
    ("Temple terrace", 163, 74, 21, 19, 235),
    ("Fishing village", 54, 216, 25, 19, 56),
    ("Paddy fields", 62, 176, 20, 14, 40),
]


def plateau(x, y, w, h, z, fade):
    # Flatten the whole vertex rim as well as the usable tiles.
    d = np.hypot(
        np.maximum(0, abs(U - x - (w - 1) / 2) - (w + 1) / 2),
        np.maximum(0, abs(V - y - h / 2) - h / 2),
    )
    t = smooth(d / fade)
    return base * t + (1 - t) * z


for name, x, y, w, h, z in plots:
    base = plateau(x, y, w, h, z, 13 if z < 100 else 15)
cliffs = smooth((137 - V) / 59 + 0.58 * n1 + 0.32 * n2 + 0.45 * n4)
cliffs = np.maximum(cliffs, 0.95 * hill(192, 249, 29, 38))

shelter = np.maximum.reduce(
    [hill(151, 231, 28, 15), hill(214, 200, 14, 18), hill(124, 232, 14, 13)]
)
cliffs = np.maximum(
    cliffs * (1 - shelter),
    np.maximum.reduce(
        [
            hill(206, 142, 26, 12),
            hill(229, 188, 10, 9),
            hill(190, 249, 10, 16),
            hill(210, 226, 10, 11),
        ]
    ),
)

# Sandy shallows and alternating bluff faces, terraces fall back to sea level.
beach = smooth((V - 95) / 65 + 0.45 * n4 + 0.33 * n1 - 0.24 * n2) * (1 - cliffs)
beach = np.maximum(beach, 0.97 * shelter * (1 - cliffs))
base *= smooth(cd / (3.3 + 9.2 * beach + 3 * (1 - cliffs)))
base *= smooth(bank / 7)


# A saddle through the western ridge, a coastal pass in the east and
# a high traverse between the crater and the lake. No painted roads.
def pass_height(nodes):
    x, y, elev = np.array(nodes).T
    lengths = np.r_[0, np.cumsum(np.hypot(np.diff(x), np.diff(y)))]
    n = np.arange(0, lengths[-1], 0.2)
    sx, sy, sz = PchipInterpolator(lengths, [x, y, elev], axis=1)(n)

    d, i = cKDTree(np.c_[sx, sy]).query(np.stack([U, V], axis=-1))
    weight = smooth((d - 2.6) / 6)
    return base * weight + (1 - weight) * sz[i]


# The trail widens into rough grazing land on the far side of the cone.
# Leave the headlands and narrow northern rim as cliffs.
basin = hill(122, 43, 13, 10) + hill(134, 49, 8, 12) + hill(91, 48, 11, 8)
mix = smooth((basin - 0.15) / 0.6) * smooth((cd - 2) / 5)
base = base * (1 - mix) + (423 + 32 * n1 + 7 * n2 - 1.8 * (U - 120)) * mix
base = pass_height(
    [
        (59, 89, 222),
        (61, 79, 277),
        (68, 74, 333),
        (71, 68, 379),
        (79, 60, 432),
        (86, 52, 485),
        (94, 45, 482),
        (100, 44, 475),
        (109, 47, 474),
        (117, 44, 450),
        (124, 40, 422),
        (132, 44, 398),
        (135, 51, 382),
        (139, 59, 352),
        (142, 67, 330),
        (148, 72, 281),
        (151, 81, 257),
        (156, 86, 241),
        (163, 86, 235),
    ]
)
base = pass_height(
    [
        (62, 106, 222),
        (62, 111, 229),
        (66, 116, 267),
        (72, 119, 281),
        (78, 126, 249),
        (79, 132, 199),
        (85, 139, 133),
        (92, 146, 88),
    ]
)
base = pass_height(
    [
        (173, 91, 235),
        (177, 102, 155),
        (176, 111, 122),
        (176, 117, 141),
        (173, 123, 182),
        (166, 130, 199),
        (161, 137, 164),
        (158, 149, 92),
        (155, 158, 64),
    ]
)
base = pass_height(
    [
        (111, 137, 60),
        (117, 130, 97),
        (126, 124, 176),
        (131, 118, 229),
        (133, 108, 298),
        (138, 98, 328),
        (145, 93, 305),
        (154, 91, 244),
        (164, 88, 235),
    ]
)
for x, y in bridge:
    platform = np.maximum(abs(U - x - 0.5) - 6.5, abs(V - y - 1) - 3)
    base *= smooth(platform / 5)
for name, x, y, w, h, z in plots:
    base = plateau(x, y, w, h, z, 6)
# Each tile uses its vertex and its neighbours at X+1 and Y+1.
# Lock every corner shared with water at sea level.
touch = (
    water
    | np.roll(water, -1, 1)
    | np.roll(water, 1, 0)
    | np.roll(np.roll(water, -1, 1), 1, 0)
)
# Round off very sharp coastal spikes while keeping the exposed cliff faces.

base[touch] = 0
for _ in range(8):
    base = np.minimum(base, minimum_filter(base, 3) + 128)
z = np.rint(np.where(touch, 0, base)).astype(int)


# Local elevation profiles retained from the approved survey. Each row
# gives the starting (u, v) and consecutive heights going east. These
# preserve riverbank grading and keep the old coastal trails passable.
profiles = [
    # Foothills north of the city
    (164, 142, [161]),
    (164, 143, [158]),
    (164, 144, [155]),
    (164, 145, [152]),
    (164, 146, [149]),
    (164, 147, [146]),
    (175, 147, [173, 173]),
    (164, 148, [141, 156, 170]),
    (175, 148, [150, 153, 156, 157]),
    (178, 149, [134, 134]),
    # Approach to the southern river crossing
    (109, 210, [11, 28, 42, 55, 62]),
    (109, 211, [19, 32, 47, 57]),
    (108, 212, [20, 28, 42, 53]),
    (107, 213, [18, 32, 44]),
    (106, 214, [11, 24, 41, 54]),
    (106, 215, [22, 39, 53, 60]),
    (105, 216, [7, 23, 45, 62]),
    (105, 217, [13, 30, 52, 66]),
    (103, 218, [13, 24, 30, 45, 63, 70]),
    (104, 219, [39, 47, 57, 64]),
    (103, 220, [26, 39, 46, 49]),
    (103, 221, [20]),
    # Southern headland
    (182, 228, [154, 177]),
    (181, 229, [131, 154, 177]),
    (180, 230, [108, 111]),
    (183, 230, [177]),
    (179, 231, [85, 88, 95, 106]),
    (179, 232, [65, 72, 83, 102]),
    (182, 233, [102]),
]
for x, y, heights in profiles:
    z[y, x : x + len(heights)] = heights


def corners(b):
    return np.stack(
        [b, np.roll(b, 1, 1), np.roll(b, -1, 0), np.roll(np.roll(b, 1, 1), -1, 0)]
    )


q = corners(z)
slope = q.max(0) - q.min(0)
height = q.mean(0)
# Grass, alpine scree, subtropical grasslands and sand use Classic floor data.
grain = 2 * noise(3) + 0.65 * noise(1)
color = np.clip(
    np.rint(86 + 9 * n1 + 6 * n4 + 3 * n2 + grain + 9 * beach), 66, 121
).astype(int)
color = np.where(
    (height > 170 + 32 * n1) & (n2 > -0.7),
    np.clip(243 + 4 * n1 + grain, 218, 255).astype(int),
    color,
)
rock = (
    (slope > 27 + 5 * n2 + 3 * n1)
    | (height > 470 + n1 * 130 + 13 * grain)
    | ((cd < 6 + grain) & (cliffs > 0.69))
)
sand = (cd < 2 + beach * 6 + grain * 0.42) & (beach > 0.29) & ~rock
rock = rock | ((cd < 2.4) & ~sand & (cliffs > 0.35))
bankedge = (bank <= 1.9 + 0.32 * grain) & (bank < cd)
color[bankedge] = np.clip(np.rint(111 + grain[bankedge] * 2), 100, 127).astype(int)
color[rock] = np.clip(179 + grain[rock] * 2 + 5 * n1[rock], 164, 191).astype(int)
snowline = 878 + 130 * ribs + 35 * n2 + 12 * grain
snow = height > snowline
ash = r < 5.1 + 0.32 * n2
stone = rock & (slope > 24) & ((n1 + grain * 0.14 < 0.55) | (height > 500))
blocked = (slope > 28) | ash | snow | (r < 28)
# Keep unreachable fragments on the blocked counterpart of their material.
blocked |= stone | water
blocked = ~biggest(~blocked)
overlay = blocked.astype(int) * 255
overlay[stone] = 60
blocked[stone] = True
overlay[snow] = np.where((height - snowline < 133) | (n2 > 0.95), 59, 55)[snow]
overlay[ash] = 60
overlay[sand] = (
    np.clip(np.rint(2.4 + cd * 0.44 + grain * 0.29 + n2 * 0.25), 1, 7) * 2
    + 61
    + blocked
)[sand].astype(int)
overlay[water] = 2
color[water] = 0
blocked[water] = True


# At a diagonal corner the Classic renderer compares the two land neighbours
# with water. Blocked base colours have an overlay and suppress that cut.
# Give only the stream (lake outlet to sand flats) a connected grass lip.

channel = water & river & (V >= 126) & (V <= 243)
rim = land & binary_dilation(channel)
# A one-tile diagonal step needs a dry corner to connect its two sides.
inside_turn = (
    (np.roll(rim, 1, 0) | np.roll(rim, -1, 0))
    & (np.roll(rim, 1, 1) | np.roll(rim, -1, 1))
    & binary_dilation(channel, structure=np.ones((3, 3)))
)
shelf = land & blocked & (rim | inside_turn)
shelf &= (overlay == 255) | (overlay == 60)
before = ~blocked
for y, x in zip(*np.where(shelf & ~rim)):
    shelf[y, x] = False
    if label(before | shelf)[1] != 1:
        shelf[y, x] = True


# Cap the rise on the new lip, propagating only as far as required
# to keep adjoining paths within the same walkable slope limit.
def grade_bank():
    walk = before | shelf
    for _ in range(12):
        floor = corners(z).min(0)
        steep = walk & (corners(z).max(0) - floor > 28)
        if not steep.any():
            return
        for y, x in zip(*np.where(steep)):
            v = z[y : y + 2, x - 1 : x + 1]
            np.minimum(v, floor[y, x] + 28, out=v)
    raise AssertionError("Riverbank grading did not converge")


grade_bank()
q = corners(z)
slope = q.max(0) - q.min(0)
height = q.mean(0)
blocked[shelf] = False
overlay[shelf] = 0
stone[shelf] = False
# Keep the newly exposed soil on the same olive/brown ramps.
rock[shelf] = False
color[shelf & (color >= 128)] = 122


def water_cuts(water_mask, plain):
    # Classic cut priority in world X, Y. U increases toward negative X.
    for y, x in zip(*np.where(water_mask)):
        east, west, north, south = (y, x + 1), (y, x - 1), (y - 1, x), (y + 1, x)
        for a, b in ((east, north), (west, south), (west, north), (east, south)):
            if plain[a] and plain[b]:
                yield (y, x), a, b
                break


# Match each exposed half to the two actual neighbours. Don't average
# colour IDs across ramp boundaries, which would introduce a third colour.
for cell, a, b in water_cuts(water & binary_dilation(land), overlay == 0):
    ca, cb = color[a], color[b]
    color[cell] = (ca + cb + 1) // 2 if ca // 64 == cb // 64 else ca


# Build against the original natural shelf before reserving the smaller
# eastern plot beside the ascent. The other plots stay where they were.
path, terrace, graded = shrine.build(z, color, overlay, water, corners, grain)
plots[2] = ("Temple terrace", 174, 74, 10, 13, 235)
plots.append(shrine.SITE)
q = corners(z)
height = q.mean(0)
slope = q.max(0) - q.min(0)
blocked[graded] = (overlay[graded] != 0) & (overlay[graded] != shrine.COBBLE)
stone[graded] = overlay[graded] == 60
rock[graded] = stone[graded] | ((color[graded] >= 128) & (color[graded] < 192))


def check():
    # Both sides of every stream bend must expose a coloured half.
    expected = {tile for tile, _, _ in water_cuts(channel, land)}
    actual = {tile for tile, _, _ in water_cuts(channel, overlay == 0)}
    assert expected == actual
    assert all(color[tile] != 0 for tile in actual)
    assert (slope[~blocked] <= 28).all()
    assert (bank[shelf] <= 1.5).all()
    print(f"{len(actual)} diagonal stream corners with matched backing")

    # Compare the encoded collision layers with the design mask, including sand pairs.
    walk = (
        (overlay == 0)
        | (overlay == shrine.COBBLE)
        | ((overlay >= 61) & (overlay <= 82) & (overlay % 2 == 1))
    )
    assert np.array_equal(walk, ~blocked)
    assert label(walk)[1] == 1 and label(water)[1] == 1
    assert land.sum() == 32108 and V[land].max() + 96 < 427
    assert label(land)[1] == 1
    assert (overlay[path | terrace] == shrine.COBBLE).all()
    assert slope[path].max() <= 13
    assert slope[path & (V <= 95)].max() <= 7
    assert label(path | terrace)[1] == 1
    for x, y in [(134, 106), (174, 112)]:
        assert path[y, x] and walk[y + 1, x]
    # No route bypasses either bend, even with diagonal movement.
    for v, u in [(87, 149), (82, 168)]:
        test = walk.copy()
        test[v, u : u + 2] = False
        areas = label(test, np.ones((3, 3)))[0]
        assert areas[80, 140] != areas[106, 134]
    assert plots[0][3:5] == (85, 60)
    assert not np.any(q[:, water])
    assert slope.max() <= 128
    print(f"{land.sum()} land, {walk.sum()} connected walkable tiles, peak {z.max()}")
    for name, x, y, w, h, alt in plots:
        assert (
            walk[y : y + h, x : x + w].all()
            and (q[:, y : y + h, x : x + w] == alt).all()
        )
        print(name, 1391 - x - w // 2, y + 96 + h // 2, w, h, alt)
    for x, y in bridge:
        assert water[y : y + 2, x - 2 : x + 3].all()
        assert (
            walk[y : y + 2, x - 5 : x - 2].all()
            and walk[y : y + 2, x + 3 : x + 6].all()
        )
        assert q[:, y : y + 2, x - 5 : x + 6].max() == 0
        print("Bridge anchor", 1391 - x - 2, y + 96)


def save(directory):
    mapped = dist(water) <= 23
    rows = np.column_stack([b[mapped] for b in (1391 - U, V + 96, z, color, overlay)])
    assert len(rows) <= 65536
    directory.mkdir(exist_ok=True, parents=True)
    np.savetxt(directory / "terrain.tsv", rows, fmt="%d", delimiter="\t")


if __name__ == "__main__":
    import sys

    check()
    if len(sys.argv) == 2:
        save(Path(sys.argv[1]))
