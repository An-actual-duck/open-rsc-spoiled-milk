"""Render an offline field map directly from the study and a local world package."""

import sys, json, base64, struct
from pathlib import Path
import numpy as np
from scipy.ndimage import label, gaussian_filter, distance_transform_edt
import terrain as t


def world(package):
    mf = json.loads((package / "manifest.json").read_bytes())
    a = np.full((1008, 1008), 250, np.uint8)
    for s in mf["terrainSectors"]:
        x, y = s["sectorX"] * 48, s["sectorY"] * 48
        if (
            s["level"] != 0
            or s["worldSpace"] != "global"
            or not (0 <= x < 1008 and 0 <= y < 1008)
        ):
            continue
        fmt = ">HBBBBBI" if "v2" in s["encoding"] else ">6BI"
        tiles = struct.iter_unpack(fmt, (package / s["path"]).read_bytes())
        a[x : x + 48, y : y + 48] = np.array([tile[2] for tile in tiles]).reshape(
            48, 48
        )
    land = ~np.isin(a, [2, 250, 8, 11])
    labels, _ = label(land)
    island = labels == labels[370, 680]
    i, j = np.where(island)
    assert not land[:48, :427].any()
    return (
        land[0:400, :465][::-1].T,
        island[i.min() : i.max() + 1, j.min() : j.max() + 1][::-1].T,
    )


def relief():
    # Cartographic colours. The actual floor numbers are stored separately.
    h = t.height

    def ramp(f, values):
        return np.stack(
            [
                np.interp(f, [x for x, c in values], [c[k] for x, c in values])
                for k in range(3)
            ],
            -1,
        )

    c = ramp(
        h,
        [
            (0, (106, 154, 94)),
            (80, (136, 166, 93)),
            (180, (85, 137, 91)),
            (315, (57, 107, 81)),
            (485, (107, 124, 101)),
            (755, (145, 142, 126)),
            (1700, (135, 127, 115)),
        ],
    )
    rock = (t.rock | (t.overlay == 60)) & ~t.snow
    c[rock] = 0.42 * c[rock] + 0.58 * np.array([153, 143, 118])
    c += (2 * t.grain + 5 * t.n1 + 3 * t.n2)[:, :, None]
    c[t.snow] = [217, 231, 232]
    c[t.ash] = [105, 102, 98]
    c[t.sand] = [248, 221, 162] - (t.cd[t.sand] * 5)[:, None]
    c[t.path | t.terrace] = [201, 187, 162]
    dy, dx = np.gradient(gaussian_filter(h, 0.7) * 0.024)
    light = (0.74 + dx * 0.48 + dy * 0.47) / np.sqrt(1 + dx * dx + dy * dy)
    c *= np.clip(0.54 + 0.66 * light, 0.44, 1.33)[:, :, None]
    depth = distance_transform_edt(t.water)
    sea = ramp(
        depth,
        [
            (1, (129, 195, 187)),
            (3, (74, 158, 159)),
            (9, (45, 125, 139)),
            (18, (32, 101, 119)),
            (24, (23, 81, 102)),
        ],
    )
    sea += (
        (depth % 6 < 0.85) * np.clip(15 - depth * 0.32, 0, 15)
        + 1.2 * t.n2 * np.clip((22 - depth) / 14, 0, 1)
    )[:, :, None]
    inland = (
        np.clip((256 - t.V) / 24, 0, 1)[:, :, None] * (t.river | t.lake)[:, :, None]
    )
    sea = sea * (1 - inland) + inland * [48, 142, 162]
    sea[depth <= 1] = [96, 181, 184]
    c[t.water] = sea[t.water]
    return c.clip(0, 255).astype("u1")


def pack(array):
    return base64.b64encode(np.ascontiguousarray(array).tobytes()).decode()


def build(package, dest):
    t.check()
    mainland, reference = world(package)
    data = dict(
        land=int(t.land.sum()),
        other=int(reference.sum()),
        main=pack(mainland),
        ref=pack(reference),
        rw=reference.shape[1],
        rh=reference.shape[0],
        tiles=pack(relief()),
        plots=t.plots,
        spans=t.bridge,
        overlay=pack(t.overlay.astype("u1")),
        colors=pack(t.color.astype("u1")),
        height=pack(t.z.astype("<u2")),
    )
    html = (
        Path(__file__)
        .with_name("map.html")
        .read_text()
        .replace("__STUDY_TERRAIN__", json.dumps(data))
    )
    dest.mkdir(exist_ok=True, parents=True)
    (dest / "index.html").write_text(html)
    t.save(dest)


if __name__ == "__main__":
    build(Path(sys.argv[1]), Path(sys.argv[2]))
