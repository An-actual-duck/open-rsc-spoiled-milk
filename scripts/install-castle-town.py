"""Import the approved local Castle town candidate ZIP. Does not touch map saves."""

import argparse, hashlib, runpy, struct, tempfile, zipfile
from pathlib import Path
from io import BytesIO
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
native = runpy.run_path(str(ROOT / "scripts/import-native-scenery.py"))
texture = runpy.run_path(str(ROOT / "scripts/install-floor-and-window-textures.py"))
PACKAGE = "73ab00475ffa52e07ef1a13c92634559ec9c3705ea5dd88667d7f2dcf5e8756d"
SURFACES = ["mat", "mat-cross", "kawara", "shoji", "slider", "pair-left", "pair-right"]
EDGE = {"fence", "courtyard"}
MOUNT = {"oni", "blue-oni", "tengu", "paper-lamp", "scroll"}


def mesh(directory, name):
    # Join bearings and rotor before OB3 conversion. Preserve material assignments.
    lines = []
    count = 0
    parts = ["wheel-frame", "wheel-rotor"] if name == "wheel" else [name]
    for key in parts:
        base = count
        for line in (directory / key / (key + ".obj")).read_text().splitlines():
            if line.startswith("v "):
                x, y, z = map(float, line.split()[1:])
                if name in EDGE:
                    x, y = -0.5 - y, x
                if name in MOUNT:
                    y += 63 / 128
                line = f"v {x} {y} {z}"
                count += 1
            elif line.startswith("f "):
                line = "f " + " ".join(str(int(v) + base) for v in line.split()[1:])
            elif line.startswith("mtllib "):
                # Converter reads files in the same directory only.
                (directory / (key + ".mtl")).write_bytes(
                    (directory / key / (key + ".mtl")).read_bytes()
                )
                line = "mtllib " + key + ".mtl"
            lines.append(line)
    obj = directory / (name + ".obj")
    obj.write_text("\n".join(lines))
    return native["convert"](obj)


def build(source):
    if hashlib.sha256(source.read_bytes()).hexdigest() != PACKAGE:
        raise ValueError("Unexpected candidate package")
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(source) as z:
        for f in z.namelist():
            if f.endswith((".mtl", ".obj")):
                z.extract(f, tmp)
        base = Path(tmp) / "models"
        names = {p.name for p in base.iterdir()} - {"wheel-frame", "wheel-rotor"} | {
            "wheel"
        }
        assert len(names) == 28
        models = {
            "sm_jp_" + k.replace("-", "_") + ".ob3": mesh(base, k)
            for k in sorted(names)
        }
        custom, classic = {}, {}
        for i, k in enumerate(SURFACES, 85):
            with Image.open(BytesIO(z.read("textures/" + k + ".png"))) as im:
                size = 64 if i <= 87 else 128
                assert im.size == (size, size) and im.convert("RGBA").getchannel(
                    "A"
                ).getextrema() == (255, 255)
                pixels = list(struct.iter_unpack("BBB", im.convert("RGB").tobytes()))
            if k in ("shoji", "slider", "pair-left", "pair-right"):
                # A wall samples U upward and V along its edge. Pack the sill at
                # U=0 and retain left-to-right order along V for paired pulls.
                pixels = [pixels[(size - 1 - u) * size + v]
                          for v in range(size) for u in range(size)]
            palette = sorted(set(pixels))
            assert (
                len(palette) <= 256
                and (0, 0, 0) not in palette
                and (255, 0, 255) not in palette
            )
            custom[str(i)] = texture["custom_record"](str(i), pixels, palette, size)
            classic[str(4130 + i - 85)] = texture["classic_record"](pixels, size)
    return models, custom, classic


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    models, custom, classic = build(args.source)
    paths = [
        ROOT / p
        for p in (
            "Client_Base/Cache/video/models.orsc",
            texture["OSAR"],
            texture["CLASSIC"],
        )
    ]
    before = [p.read_bytes() for p in paths]
    data = before[0]
    entries = native["archive_entries"](data)
    index = {int.from_bytes(h[:4], "big"): d for h, d in entries}
    for name, blob in models.items():
        key = native["name_hash"](name)
        if key in index:
            if index[key] != blob:
                raise ValueError("Occupied model " + name)
        else:
            data = native["append_model"](data, name, blob)
    assert native["archive_entries"](data)[: len(entries)] == entries
    after = [
        data,
        texture["merge_osar"](before[1], custom),
        texture["merge_classic"](before[2], classic),
    ]
    texture["verify_osar"](
        before[1], after[1], {("textures", k): v for k, v in custom.items()}
    )
    texture["verify_classic"](before[2], after[2], classic)
    for p, a, b in zip(paths, before, after):
        if a != b:
            if args.check:
                raise ValueError("Missing candidate entries in " + str(p))
            p.write_bytes(b)
    print("PASS 28 scenery meshes, 7 textures, existing entries preserved")


if __name__ == "__main__":
    main()
