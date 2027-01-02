#!/usr/bin/env python3
"""Author and verify the Ancient Tree in the native scenery and texture archives."""
import argparse
import io
from math import cos, sin, tau
from pathlib import Path
from random import Random
import runpy
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
models = runpy.run_path(str(ROOT / "scripts/import-native-scenery.py"))
textures = runpy.run_path(str(ROOT / "scripts/install-floor-and-window-textures.py"))
NAME = "sm_ancient_ginkgo.ob3"
# Classic material 8 cutouts and twigs, in two autumn palettes.
LEAVES = {
    0: (0, 0),
    0x345404: (0xE99812, 0xBF6510),
    0x242C04: (0xBE6A0C, 0x994411),
    0x647424: (0xFFD32B, 0xF8A719),
    0x843C2C: (0xAA6126, 0x874620),
    0x047404: (0xFFBA0A, 0xE9820A),
    0x149C14: (0xFFE955, 0xFFC22C),
    0x5C240C: (0x73401E, 0x5B3019),
    0x7C843C: (0xFFF396, 0xFFDB5B),
    0x544C0C: (0xD5800C, 0xAD5106),
    0x045404: (0xFDA608, 0xCE710C),
}


def build():
    rng = Random(471)
    vertices, faces = [], []

    def point(x, h, z):
        vertices.append((round(x), -round(h), round(z)))
        return len(vertices) - 1

    def face(indices, material, smooth=False):
        faces.append((indices, material, smooth))

    def ring(x, h, z, radius, n, angle, taper, sag=0):
        return [
            point(
                x + radius * r * cos(angle + i * tau / n),
                h + rng.uniform(-sag, sag),
                z + radius * r * sin(angle + i * tau / n),
            )
            for i, r in enumerate(taper)
        ]

    def connect(a, b, material, smooth=False):
        for i in range(len(a)):
            color = material[i] if isinstance(material, list) else material
            face((a[i - 1], a[i], b[i], b[i - 1]), color, smooth)

    # Each tier has separate upward sprays. Keep windows onto the secondary
    # limbs between the skirts, especially from the usual elevated camera.
    def spray(x, h, z, angle, radius, rise, lean, light):
        n = 6
        rotation = rng.random() * tau
        taper = [rng.uniform(0.83, 1.14) for _ in range(n)]

        def layer(t, width, sag):
            return ring(
                x + lean * t * cos(angle),
                h + rise * t,
                z + lean * t * sin(angle),
                width * radius,
                n,
                rotation,
                taper,
                sag,
            )

        hem = layer(0, 0.65, 16)
        waist = layer(0.46, 0.99, 11)
        shoulder = layer(0.79, 0.57, 12)
        tip = point(x + lean * cos(angle), h + rise, z + lean * sin(angle))
        connect(hem, waist, 111 if light else 112)
        for i in range(n):
            face((waist[i - 1], waist[i], shoulder[i], shoulder[i - 1]), 111)
            face((shoulder[i - 1], shoulder[i], tip), 111)

    bark = -1 - ((14 << 10) | (10 << 5) | 7)
    dark = -1 - ((11 << 10) | (7 << 5) | 5)
    ridges = -1 - ((16 << 10) | (11 << 5) | 7)

    def limb(points, n, rotation, colors):
        taper = [rng.uniform(0.86, 1.1) for _ in range(n)]
        prev = None
        for x, h, z, width in points:
            row = ring(x, h, z, width, n, rotation, taper)
            if prev:
                connect(prev, row, colors, True)
            prev = row
        face(row, bark)

    # Flaring trunk, raised buttresses and crooked surface roots. The outer
    # roots stay inside the 256 by 256 occupied square.
    limb(
        [
            (0, 0, 0, 69),
            (3, 44, -3, 52),
            (-6, 112, 4, 42),
            (1, 191, 7, 37),
            (15, 254, 3, 31),
            (9, 332, -6, 23),
            (-9, 420, 0, 15),
            (4, 528, 4, 6),
        ],
        12,
        0.1,
        [bark, bark, dark, bark, ridges, bark, dark, bark, bark, ridges, bark, dark],
    )
    for k in range(9):
        a = tau * k / 9 + rng.uniform(-0.16, 0.16)

        def root(r, h, w, turn):
            return (r * cos(a + turn), h, r * sin(a + turn), w)

        limb(
            [
                root(rng.randint(94, 112), 0, 10, 0.10),
                root(75, 15, 18, -0.04),
                root(47, 48, 17, 0),
                root(29, rng.randint(72, 116), 9, 0.06),
            ],
            5,
            a,
            bark,
        )
    for layer, (count, start, spread, base, radius, rise) in enumerate(
        [
            (6, 145, 161, 223, 61, 132),
            (7, 226, 146, 299, 68, 151),
            (6, 308, 112, 385, 69, 141),
            (4, 394, 61, 461, 58, 122),
        ]
    ):
        for i in range(count):
            a = 0.29 + layer * 2.37 + tau * i / count + rng.uniform(-0.12, 0.12)
            r = spread * rng.uniform(0.84, 1.10)
            h = base + rng.randint(-21, 20)

            def branch(d, y, w, turn=0):
                return (d * cos(a + turn), y, d * sin(a + turn), w)

            limb(
                [
                    branch(7, start + rng.randint(-14, 14), 17 - layer * 2),
                    branch(r * 0.50, h - 29, 12 - layer * 2, 0.12),
                    branch(r * 0.83, h + 17, 8 - layer),
                    branch(r, h + 68, 3),
                ],
                5,
                a,
                bark,
            )
            spray(
                r * cos(a),
                h,
                r * sin(a),
                a,
                radius,
                rise + rng.randint(-14, 13),
                40 - layer * 7,
                layer > 1 or i % 3 == 0,
            )
            if layer < 3 and i % 2 == 0:
                spray(
                    r * 0.55 * cos(a + 0.25),
                    h + 17,
                    r * 0.55 * sin(a + 0.25),
                    a + 0.25,
                    radius * 0.93,
                    rise * 0.91,
                    20,
                    False,
                )
            # Split a few long boughs into smaller, upswept leafy fingers.
            if layer < 3:
                turn = a + (0.24 if i % 2 else -0.24)
                spray(
                    r * 1.05 * cos(turn),
                    h + 22,
                    r * 1.05 * sin(turn),
                    turn,
                    radius * 0.53,
                    rise * 0.79,
                    41,
                    True,
                )
    spray(4, 478, 4, 1.2, 64, 145, 16, True)

    n, f = len(vertices), len(faces)
    assert 256 <= n < 2048 and f < 2048
    assert max(abs(y) for _, y, _ in vertices) >= 566
    assert all(len(set(vertices[i] for i in ids)) == len(ids) for ids, _, _ in faces)
    colors = [color for _, color, _ in faces]
    return (
        struct.pack(">HH", n, f)
        + b"".join(struct.pack(f">{n}h", *axis) for axis in zip(*vertices))
        + bytes(len(ids) for ids, _, _ in faces)
        + struct.pack(f">{f*2}h", *colors, *[32767 if c > 0 else c for c in colors])
        + bytes(smooth for _, _, smooth in faces)
        + b"".join(struct.pack(f">{len(ids)}H", *ids) for ids, _, _ in faces)
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    paths = [
        ROOT / p for p in ("Client_Base/Cache/video/models.orsc", textures["OSAR"], textures["CLASSIC"])
    ]
    old = [p.read_bytes() for p in paths]
    mesh = build()
    entries = models["archive_entries"](old[0])
    current = [data for h, data in entries if int.from_bytes(h[:4], "big") == models["name_hash"](NAME)]
    if current and current != [mesh]:
        raise ValueError("Ancient tree model slot already occupied")
    archive = old[0] if current else models["append_model"](old[0], NAME, mesh)
    if models["archive_entries"](archive)[: len(entries)] != entries:
        raise ValueError("An existing model changed")
    with zipfile.ZipFile(io.BytesIO(old[2])) as cache:
        leaf = cache.read("3233")
    custom, classic = {}, {}
    for i in range(2):
        pixels = []
        rng = Random(73)
        for j, (c,) in enumerate(struct.iter_unpack(">I", leaf[25:])):
            x, y = j % 128, j // 128
            edge = min(x, 127 - x, y, 127 - y)
            if rng.random() < 0.16 + 0.38 * max(0, 1 - edge / 6):
                c = 0
            pixels.append(LEAVES[c][i].to_bytes(3, "big"))
        assert len(pixels) == 128 * 128
        key = str(111 + i)
        custom[key] = textures["custom_record"](key, pixels, sorted(set(pixels)), 128)
        classic[str(4156 + i)] = textures["classic_record"](pixels, 128)
    new = [archive, textures["merge_osar"](old[1], custom), textures["merge_classic"](old[2], classic)]
    textures["verify_osar"](old[1], new[1], {("textures", k): v for k, v in custom.items()})
    textures["verify_classic"](old[2], new[2], classic)
    for path, before, after in zip(paths, old, new):
        if before != after:
            if args.check:
                raise ValueError(f"Missing Ancient Tree record in {path}")
            path.write_bytes(after)
    print("PASS Ancient Tree OB3 and both leaf archives", struct.unpack_from(">HH", mesh))


if __name__ == "__main__":
    main()
