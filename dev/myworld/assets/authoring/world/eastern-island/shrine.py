"""Mountain shrine grading on the east face above the lake. Coordinates are local U,V."""

import numpy as np
from scipy.ndimage import gaussian_filter, distance_transform_edt, minimum_filter

COBBLE = 29
ROCK = 60
BLOCK = 255
SITE = ("Shrine terrace", 134, 75, 12, 15, 648)


def build(z, color, overlay, water, corners, grain):
    y, x = np.indices(z.shape)
    original = z.copy()
    path = np.zeros_like(water)
    terrace = np.zeros_like(water)
    controls = np.full_like(z, -1)

    # Inclusive tile ranges. In the eastward grid the west corner is u-1.
    def run(w, e, n, s, low, high=None, axis="east", mask=path):
        if high is None:
            high = low
        slab = controls[n : s + 2, w - 1 : e + 1]
        steps = slab.shape[1] if axis == "east" else slab.shape[0]
        heights = np.rint(np.linspace(low, high, steps)).astype(int)
        if axis == "south":
            heights = heights[:, None]
        assert not np.any((slab >= 0) & (slab != heights)), (w, e, n, s)
        slab[:] = heights
        mask[n : s + 1, w : e + 1] = True

    # Lake trails meet at the lower landing. Keep both lanes level across
    # the direction of travel, with a flat pad at every change of heading.
    run(134, 135, 101, 106, 312, 300, "south")
    run(134, 137, 98, 100, 312)
    run(136, 137, 97, 97, 314, 312, "south")
    run(136, 141, 94, 96, 314)
    run(142, 171, 94, 95, 314, 342)
    run(172, 175, 94, 95, 342)
    run(174, 175, 96, 112, 342, 122, "south")

    # Three flights up the rock face. Each turn has room to stop.
    run(173, 174, 92, 93, 356, 342, "south")
    run(172, 175, 89, 91, 356)
    run(152, 171, 89, 90, 454, 356)
    run(149, 151, 89, 90, 454)
    run(149, 150, 87, 88, 468, 454, "south")
    run(149, 151, 84, 86, 468)
    run(152, 166, 84, 85, 468, 562)
    run(167, 169, 84, 85, 562)
    run(168, 169, 82, 83, 576, 562, "south")
    run(167, 169, 79, 81, 576)
    run(148, 166, 79, 80, 648, 576)
    run(146, 147, 79, 80, 648)
    _, west, north, width, depth, level = SITE
    run(west, west + width - 1, north, north + depth - 1, level, mask=terrace)

    # Fit the neighbouring earth to the surveyed heights. Keep a northern
    # route round the mountain, the shore at z=0, and the original snowline.
    fixed = controls >= 0
    assert not np.any(water & (path | terrace))
    coast = corners(water[::-1, ::-1]).any(axis=0)[::-1, ::-1]
    assert not np.any(fixed & coast)
    distance = distance_transform_edt(~fixed)
    anchor = fixed | coast | (distance > 7)
    anchor |= (x >= 173) & (y <= 87)
    anchor |= (y <= 71) | ((x >= 180) & (y <= 92))
    anchor |= (
        (y <= 74) & (x >= 148) & (x <= 172) | (y <= 72) & (x >= 140) & (x < 148)
    ) & ~fixed
    anchor |= (
        (x < 138) & (y >= 103)
        | (y >= 108) & (x > 155)
        | (y > 99) & (x <= 170) & (x >= 150)
    ) & ~fixed
    weights = 1 - np.clip(distance / 7, 0, 1) ** 2
    # Relax the slopes between runs, holding landings and paths fixed.
    z[fixed] = controls[fixed]
    low = np.where(anchor, z, -10000)
    high = np.where(anchor, z, 10000)
    for _ in range(14):
        low = -minimum_filter(-low, 3) - 128
        low[anchor] = z[anchor]
        high = minimum_filter(high, 3) + 128
        high[anchor] = z[anchor]
    surface = z.astype(float)
    for _ in range(90):
        surface = np.clip(
            gaussian_filter(surface, 0.78) * weights + (1 - weights) * original,
            low,
            high,
        )
    z[:] = np.rint(surface).astype(int)
    for _ in range(12):
        z[:] = np.minimum(z, minimum_filter(z, 3) + 128)
    assert (z[fixed] == controls[fixed]).all()
    # Blend a two-tile strip from the shallow lake margin to the footpath.
    z[106:109, 169:173] = [
        [97, 112, 130, 150],
        [88, 108, 127, 146],
        [81, 100, 120, 140],
    ]
    z[109:112, 171:173] = [[112, 130], [104, 120], [97, 115]]
    q = corners(z)
    slope = q.max(0) - q.min(0)
    changed = (q != corners(original)).any(0)
    assert not np.any(q[:, water])
    cliffs = changed & ~water & ~path & ~terrace & ~np.isin(overlay, [55, 59])
    overlay[cliffs & (slope > 28)] = ROCK
    overlay[cliffs & (slope <= 28) & (overlay == ROCK)] = BLOCK
    # Stone supports the platform and steepest cuts. Leave the rest of
    # the hillside green between flights, including the gentler banks
    # where a straight scramble would cut across the turns.
    banks = cliffs & (x >= 149) & (x <= 175) & (y >= 76) & (y <= 96)
    separators = banks & (x <= 171) & (y >= 81) & (y <= 93)
    overlay[separators] = BLOCK
    turf = banks & (slope < 64 + grain * 2)
    color[turf] = np.clip(86 + grain[turf] * 2 + slope[turf] * 0.36, 72, 118).astype(
        int
    )
    overlay[turf & (overlay == ROCK)] = BLOCK
    overlay[106:108, 170:173] = 0
    overlay[path | terrace] = COBBLE
    return path, terrace, changed | path | terrace
