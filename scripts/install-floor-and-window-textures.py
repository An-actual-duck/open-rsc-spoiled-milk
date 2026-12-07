#!/usr/bin/env python3
"""Pack the authored floor and window textures into both native caches."""

import argparse
import gzip
import importlib.util
import io
from pathlib import Path
import struct
import subprocess
import zipfile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OSAR = "Client_Base/Cache/video/Custom_Sprites.osar"
CLASSIC = "Client_Base/Cache/video/Authentic_Sprites.orsc"
TEXTURE_DIR = ROOT / "dev/myworld/assets/runtime/world/textures"
TEXTURES = (
    ("73", "4118", "floor-cobblestone.png", 64),
    ("74", "4119", "floor-brick.png", 64),
    ("75", "4120", "planks-window-centered.png", 64),
    ("76", "4121", "cathedral-window-centered.png", 128),
    ("77", "4122", "high-stone-window.png", 128),
    ("78", "4123", "high-cathedral-window.png", 128),
    ("79", "4124", "high-stone-arrowslit.png", 128),
    ("80", "4125", "high-barred-stone-window.png", 128),
    ("81", "4126", "rocky-snow.png", 64),
    ("82", "4127", "snow.png", 64),
    ("83", "4128", "powdery-rocky-snow.png", 64),
)


def read_osar(data):
    specification = importlib.util.spec_from_file_location(
        "sprite_archive", ROOT / "scripts/generate-battleaxe-coatings.py"
    )
    parser = importlib.util.module_from_spec(specification)
    specification.loader.exec_module(parser)
    return parser.archive(gzip.decompress(data))


def write_osar(groups):
    records = (name.encode("latin1") + b"\0" + struct.pack(">H", len(entries))
               + b"".join(record for _, record in entries) for name, entries in groups)
    return gzip.compress(bytes([len(groups)]) + b"".join(records), mtime=0)


def texture_pixels(name, size):
    with Image.open(TEXTURE_DIR / name) as image:
        if image.size != (size, size) or image.convert("RGBA").getchannel("A").getextrema() != (255, 255):
            raise ValueError(f"Expected a fully opaque {size}×{size} texture: {name}")
        rgb = image.convert("RGB").tobytes()
    pixels = list(struct.iter_unpack("BBB", rgb))
    palette = sorted(set(pixels))
    if len(palette) > 256 or (0, 0, 0) in palette or (255, 0, 255) in palette:
        raise ValueError(f"Native texture palette must fit 256 colors and avoid transparency keys: {name}")
    return pixels, palette


def custom_record(texture, pixels, palette, size):
    indices = {color: i for i, color in enumerate(palette)}
    return (texture.encode("ascii") + b"\0" + bytes([0, 1, len(palette) - 1])
            + b"".join(bytes(color) for color in palette)
            + struct.pack(">HHBhhHH", size, size, 0, 0, 0, size, size)
            + bytes(indices[color] for color in pixels))


def classic_record(pixels, size):
    return (struct.pack(">iiBiiii", size, size, 0, 0, 0, size, size)
            + b"".join(bytes((0, *color)) for color in pixels))


def merge_osar(data, desired):
    groups = read_osar(data)
    textures = [entries for name, entries in groups if name == "textures"]
    if len(textures) != 1:
        raise ValueError("Expected one custom texture group")
    entries = textures[0]
    present = dict(entries)
    if len(present) != len(entries):
        raise ValueError("Duplicate custom texture records")
    for texture, record in desired.items():
        if texture in present and present[texture] != record:
            raise ValueError(f"Occupied custom texture slot {texture}")
        if texture not in present:
            entries.append((texture, record))
    if set(map(str, range(len(entries)))) != set(dict(entries)):
        raise ValueError("Custom texture IDs must remain contiguous")
    return data if len(entries) == len(present) else write_osar(groups)


def merge_classic(data, desired):
    buffer = io.BytesIO(data)
    with zipfile.ZipFile(buffer, "a") as cache:
        present = cache.namelist()
        if len(present) != len(set(present)):
            raise ValueError("Duplicate classic sprite records")
        for sprite, record in desired.items():
            if sprite in present and cache.read(sprite) != record:
                raise ValueError(f"Occupied classic sprite slot {sprite}")
            if sprite not in present:
                entry = zipfile.ZipInfo(sprite, (1980, 1, 1, 0, 0, 0))
                entry.compress_type = zipfile.ZIP_DEFLATED
                cache.writestr(entry, record)
    return buffer.getvalue()


def osar_entries(data):
    return {(group, key): record for group, entries in read_osar(data) for key, record in entries}


def classic_local_record(data, entry):
    start = entry.header_offset
    name_size, extra_size = struct.unpack_from("<HH", data, start + 26)
    end = start + 30 + name_size + extra_size + entry.compress_size
    if entry.flag_bits & 8:
        end += 16 if data[end:end + 4] == b"PK\x07\x08" else 12
    return data[start:end]


def verify_osar(before, after, desired):
    old, new = osar_entries(before), osar_entries(after)
    additions = set(desired) - set(old)
    if set(new) - set(old) != additions or any(new.get(key) != record for key, record in old.items()):
        raise ValueError("A prior custom sprite record changed, or an unapproved slot was appended")
    if any(new.get(key) != record for key, record in desired.items()):
        raise ValueError("An authored custom texture does not match its source")


def verify_classic(before, after, desired):
    with zipfile.ZipFile(io.BytesIO(before)) as old, zipfile.ZipFile(io.BytesIO(after)) as new:
        if set(new.namelist()) - set(old.namelist()) != set(desired) - set(old.namelist()):
            raise ValueError("An unapproved classic sprite slot was appended")
        for prior in old.infolist():
            current = new.getinfo(prior.filename)
            if (old.read(prior) != new.read(current)
                    or classic_local_record(before, prior) != classic_local_record(after, current)
                    or any(getattr(prior, field) != getattr(current, field)
                           for field in ("date_time", "header_offset", "compress_type", "flag_bits", "external_attr"))):
                raise ValueError(f"A prior classic sprite record changed: {prior.filename}")
        if any(new.read(sprite) != record for sprite, record in desired.items()):
            raise ValueError("An authored classic texture does not match its source")


def git_blob(revision, path):
    return subprocess.check_output(["git", "show", f"{revision}:{path}"], cwd=ROOT)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Verify the installed records without writing the caches")
    parser.add_argument("--baseline", help="Also prove exact preservation against this pre-installation Git revision")
    args = parser.parse_args()
    custom, classic = {}, {}
    for texture, sprite, name, size in TEXTURES:
        pixels, palette = texture_pixels(name, size)
        custom[texture] = custom_record(texture, pixels, palette, size)
        classic[sprite] = classic_record(pixels, size)

    custom_path, classic_path = ROOT / OSAR, ROOT / CLASSIC
    old_custom, old_classic = custom_path.read_bytes(), classic_path.read_bytes()
    new_custom = merge_osar(old_custom, custom)
    new_classic = merge_classic(old_classic, classic)
    verify_osar(git_blob(args.baseline, OSAR) if args.baseline else old_custom, new_custom,
                {("textures", texture): record for texture, record in custom.items()})
    verify_classic(git_blob(args.baseline, CLASSIC) if args.baseline else old_classic, new_classic, classic)
    if args.check:
        if old_custom != new_custom or old_classic != new_classic:
            raise ValueError("One or more authored textures have not been installed")
    else:
        if old_custom != new_custom:
            custom_path.write_bytes(new_custom)
        if old_classic != new_classic:
            classic_path.write_bytes(new_classic)
    print("PASS matching native textures and exact preservation of prior cache records")


if __name__ == "__main__":
    main()
