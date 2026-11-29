"""Place the original window inserts into a full-height Highwall texture."""

import argparse
from pathlib import Path
import struct
import zipfile

from PIL import Image, ImageChops, ImageDraw

SIZE = 128
LOWER_HEIGHT = 192
HIGHWALL_HEIGHT = 275
STONE_SPRITE = 3227
WINDOWS = (
    ("high-stone-window", 3230),
    ("high-cathedral-window", 4121),
    ("high-stone-arrowslit", 3232),
    ("high-barred-stone-window", 3252),
)


def load_texture(cache, sprite):
    data = cache.read(str(sprite))
    header = struct.Struct(">iiBiiii")
    if (header.unpack_from(data) != (SIZE, SIZE, 0, 0, 0, SIZE, SIZE)
            or len(data) != header.size + 4 * SIZE * SIZE):
        raise ValueError(f"Sprite {sprite} is not a full 128×128 native texture")
    return Image.frombytes("RGB", (SIZE, SIZE), data[header.size:], "raw", "XRGB")


def window_mask(stone, source):
    red, green, blue = ImageChops.difference(stone, source).split()
    pixels = ImageChops.lighter(red, ImageChops.lighter(green, blue))
    padded = Image.new("L", (SIZE + 2, SIZE + 2))
    padded.paste(pixels.point(lambda value: 255 if value else 0), (1, 1))
    # Keep stock-colored pixels that are enclosed within the painted inset.
    ImageDraw.floodfill(padded, (0, 0), 1)
    return padded.crop((1, 1, SIZE + 1, SIZE + 1))


def compose(stone, source):
    mask = window_mask(stone, source).load()
    source_pixels = source.load()
    full_wall = stone.copy()
    result = full_wall.load()
    # U runs upward in the client. Each destination texel samples the same
    # world height on the old 192-unit face, leaving the side-to-side V intact.
    for x in range(SIZE):
        old_x = (2 * x + 1) * HIGHWALL_HEIGHT // (2 * LOWER_HEIGHT)
        if old_x >= SIZE:
            break
        for y in range(SIZE):
            if mask[old_x, y] != 1:
                result[x, y] = source_pixels[old_x, y]
    return full_wall


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path, help="Client_Base/Cache/video/Authentic_Sprites.orsc")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(args.archive) as cache:
        stone = load_texture(cache, STONE_SPRITE)
        for name, sprite in WINDOWS:
            source = load_texture(cache, sprite)
            window = compose(stone, source)
            window.save(args.output / f"{name}.png")


if __name__ == "__main__":
    main()
