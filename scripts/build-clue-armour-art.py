#!/usr/bin/env python3
"""Pack the approved clue armour canvases into the standard client sprite cache."""
import argparse
import gzip
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MASTERS = ROOT / "dev/myworld/assets/authoring/equipment/clue-armour-trim"
ARCHIVE = ROOT / "Client_Base/Cache/video/Custom_Sprites.osar"
FIRST_ITEM = 3517
PIECES = ("full-helmet", "plate-body", "plate-legs", "paladin-shield", "square-shield")
SETS = {
    "bronze": ("108", "117", "206", "128", "124"),
    "iron": ("006", "008", "009", "002", "003"),
    "steel": ("109", "118", "121", "129", "125"),
    "black": ("230", "196", "248", "433", "432"),
    "mithril": ("110", "119", "122", "130", "126"),
    "adamant": ("111", "120", "123", "131", "127"),
    "rune": ("112", "401", "402", "404", "403"),
    "dragon": ("1425", "1427", "1429", "1426", "1278"),
}
EQUIPMENT = ("fullhelm", "platemailtop", "platemaillegs", "kiteshield", "squareshield")
DRAGON_EQUIPMENT = ("dragonfullhelm", "dragonbody", "dragonlegs", "dragonkiteshield", "dragonshield")
TILE = (84, 102)
ATLAS = (5 * TILE[0], 4 * TILE[1])
TRANSPARENT = (0, 0, 0, 0)
FRAME = struct.Struct(">HHBhhHH")

def paeth(left, above, diagonal):
    guess = left + above - diagonal
    dl, da, dd = abs(guess-left), abs(guess-above), abs(guess-diagonal)
    if dl <= da and dl <= dd:
        return left
    return above if da <= dd else diagonal

def read_png(path):
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", path
    offset = 8
    payload = bytearray()
    while offset < len(data):
        size, name = struct.unpack_from(">I4s", data, offset)
        section = data[offset + 8:offset + 8 + size]
        if name == b"IHDR":
            w, h, depth, mode, compression, filt, interlace = struct.unpack(">IIBBBBB", section)
            assert depth == 8 and mode in (2, 6) and (compression, filt, interlace) == (0, 0, 0), (path, depth, mode)
        elif name == b"IDAT":
            payload.extend(section)
        offset += 12 + size
    bpp = 4 if mode == 6 else 3
    stride = w * bpp
    source = zlib.decompress(payload)
    assert len(source) == (stride + 1) * h, path
    result = bytearray()
    above = bytes(stride)
    for y in range(h):
        start = y * (stride + 1)
        transform = source[start]
        scan = bytearray(source[start + 1:start + 1 + stride])
        if transform == 1:
            for i in range(bpp, stride):
                scan[i] = (scan[i] + scan[i-bpp]) & 255
        elif transform == 2:
            for i in range(stride):
                scan[i] = (scan[i] + above[i]) & 255
        elif transform == 3:
            for i in range(stride):
                left = scan[i-bpp] if i >= bpp else 0
                scan[i] = (scan[i] + (left + above[i]) // 2) & 255
        elif transform == 4:
            for i in range(stride):
                left, corner = (scan[i-bpp], above[i-bpp]) if i >= bpp else (0, 0)
                scan[i] = (scan[i] + paeth(left, above[i], corner)) & 255
        else:
            assert transform == 0, (path, transform)
        result.extend(scan)
        above = scan
    if bpp == 3:
        return (w, h), [(*rgb, 255) for rgb in struct.iter_unpack("BBB", result)]
    return (w, h), list(struct.iter_unpack("BBBB", result))


def write_png(path, size, pixels):
    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))

    w, h = size
    rows = b"".join(b"\0" + bytes(channel for pixel in pixels[y*w:(y+1)*w] for channel in pixel)
                    for y in range(h))
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(rows, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)
    assert read_png(path) == (size, pixels), path


def dimensions(index):
    if index == 0:
        return 48, 32
    return (64 if index <= 15 else 84), 102


def tile_position(index):
    return (index % 5) * TILE[0], (index // 5) * TILE[1]


def import_atlas(review, metal, base_id, piece, finish, master):
    root = review / ("pilot-base-export-complete" if metal == "rune" else f"{metal}-trim-export")
    folder = root / "base-sprites" / metal / f"{base_id}-{piece}"
    ground = "inventory-ground.png" if (metal, piece, finish) == ("rune", "plate-body", "G") else f"inventory-ground-{finish}.png"
    sources = [folder / ground, *(folder / f"equipped-{finish}" / f"{n:02}.png" for n in range(18))]
    atlas = [TRANSPARENT] * (ATLAS[0] * ATLAS[1])
    for cell, path in enumerate(sources):
        size, pixels = read_png(path)
        if size != dimensions(cell):
            raise ValueError(f"Unexpected canvas at {path}: {size}")
        width, height = size
        x, y = tile_position(cell)
        for row in range(height):
            start = (y + row) * ATLAS[0] + x
            atlas[start:start + width] = pixels[row * width:(row + 1) * width]
    write_png(master, ATLAS, atlas)


def frame_pixels(size, atlas, index):
    width, height = dimensions(index)
    x, y = tile_position(index)
    return (width, height), [
        atlas[(y + row) * size[0] + x + col]
        for row in range(height) for col in range(width)
    ]


def read_archive(data):
    """Keep serialized records intact so unrelated cache entries are byte-identical."""
    offset = 1
    groups = {}

    def string():
        nonlocal offset
        end = data.index(0, offset)
        name = data[offset:end].decode("latin1")
        offset = end + 1
        return name

    for _ in range(data[0]):
        group = string()
        count = struct.unpack_from(">H", data, offset)[0]
        offset += 2
        entries = groups[group] = {}
        for _ in range(count):
            start = offset
            name = string()
            kind = data[offset]
            offset += 2 if kind in (1, 2, 3) else 1
            frames, colours = data[offset], data[offset + 1] + 1
            offset += 2 + colours * 3
            for _ in range(frames):
                width, height = struct.unpack_from(">HH", data, offset)
                offset += FRAME.size + width * height
            if name in entries:
                raise ValueError(f"Duplicate cache sprite {group}:{name}")
            entries[name] = data[start:offset]
    if offset != len(data):
        raise ValueError("Incomplete custom sprite archive")
    return groups


def write_archive(groups):
    return bytes([len(groups)]) + b"".join(
        name.encode("latin1") + b"\0" + struct.pack(">H", len(entries)) + b"".join(entries.values())
        for name, entries in groups.items()
    )


def native_pixel(pixel):
    rgb, alpha = pixel[:3], pixel[3]
    if alpha == 0:
        return (0, 0, 0)
    if alpha != 255 or rgb == (255, 0, 255):
        raise ValueError(f"Unsupported alpha or reserved colour in {pixel}")
    # Zero is the native transparent key; RGB 000001 marks an opaque black texel.
    return (0, 0, 1) if rgb == (0, 0, 0) else rgb


def pack_record(name, kind_and_layer, frames):
    palette = [(0, 0, 0)]
    indices = {palette[0]: 0}
    packed = []
    for (bw, bh), pixels in frames:
        visible = [(p % bw, p // bw) for p, pixel in enumerate(pixels) if pixel[3]]
        if not visible:
            raise ValueError(f"Empty frame for {name}")
        left, right = min(x for x, y in visible), max(x for x, y in visible)
        top, bottom = min(y for x, y in visible), max(y for x, y in visible)
        width, height = right - left + 1, bottom - top + 1
        data = bytearray()
        for y in range(top, bottom + 1):
            for x in range(left, right + 1):
                rgb = native_pixel(pixels[y * bw + x])
                if rgb not in indices:
                    if len(palette) == 256:
                        raise ValueError(f"Palette too large for {name}")
                    indices[rgb] = len(palette)
                    palette.append(rgb)
                data.append(indices[rgb])
        packed.append(FRAME.pack(width, height, 1, left, top, bw, bh) + data)
    return (name.encode("ascii") + b"\0" + kind_and_layer + bytes([len(frames), len(palette) - 1])
            + b"".join(bytes(rgb) for rgb in palette) + b"".join(packed))


def equipment_header(record):
    start = record.index(0) + 1
    if record[start] not in (1, 2, 3):
        raise ValueError("Source equipment record has no layer")
    return record[start:start + 2]


def verify_rosters():
    expected = [int(id) for ids in SETS.values() for id in ids]
    files = (
        ROOT / "server/src/com/openrsc/server/content/ClueArmour.java",
        ROOT / "Client_Base/src/com/openrsc/client/entityhandling/ClueArmourDefinitions.java",
    )
    for path in files:
        source = path.read_text(encoding="utf-8")
        array = source.split("BASE_ITEMS = {", 1)[1].split("};", 1)[0]
        ids = [int(value.strip()) for line in array.splitlines()
               for value in line.split("//", 1)[0].split(",") if value.strip()]
        if expected != ids or f"FIRST_ITEM_ID = {FIRST_ITEM};" not in source:
            raise ValueError(f"Clue armour asset roster differs from {path.name}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--import-review", type=Path, help="Import the approved eight art export folders and pack them")
    mode.add_argument("--rebuild", action="store_true", help="Pack the maintained sprite atlases")
    mode.add_argument("--check", action="store_true", help="Check all packed sprite records against the atlases")
    args = parser.parse_args()
    verify_rosters()
    groups = read_archive(gzip.decompress(ARCHIVE.read_bytes()))
    item_id = FIRST_ITEM
    expected_names = set()
    changed = False
    for metal, ids in SETS.items():
        family = DRAGON_EQUIPMENT if metal == "dragon" else EQUIPMENT
        for index, (base_id, piece) in enumerate(zip(ids, PIECES, strict=True)):
            header = equipment_header(groups["equipment"][family[index]])
            for finish in "GTB":
                name = f"cluetrim{item_id}"
                expected_names.add(name)
                master = MASTERS / f"{metal}-{piece}-{finish.lower()}.png"
                if args.import_review:
                    import_atlas(args.import_review, metal, base_id, piece, finish, master)
                size, atlas = read_png(master)
                if size != ATLAS:
                    raise ValueError(f"Invalid atlas canvas for {name}: {size}")
                records = {
                    "items": pack_record(name, b"\0", [frame_pixels(size, atlas, 0)]),
                    "equipment": pack_record(name, header, [frame_pixels(size, atlas, n) for n in range(1, 19)]),
                }
                for group, record in records.items():
                    if groups[group].get(name) != record:
                        if args.check:
                            raise ValueError(f"Stale cache sprite {group}:{name}")
                        groups[group][name] = record
                        changed = True
                item_id += 1
    for group in ("items", "equipment"):
        actual = {name for name in groups[group] if name.startswith("cluetrim")}
        if actual != expected_names:
            raise ValueError(f"Unexpected clue entries in {group}: {sorted(actual - expected_names)}")
    if changed:
        data = write_archive(groups)
        if read_archive(data) != groups:
            raise ValueError("Sprite archive round trip differed")
        ARCHIVE.write_bytes(gzip.compress(data, mtime=0))
    print("PASS 120 clue armour variants, each with ground art and 18 equipped frames")


if __name__ == "__main__":
    main()