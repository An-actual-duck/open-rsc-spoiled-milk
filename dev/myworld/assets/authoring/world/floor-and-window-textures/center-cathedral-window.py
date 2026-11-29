"""Recompose the cathedral glazing over the stock stone texture at its center."""

import argparse
from pathlib import Path

from PIL import Image


def centered_window(stone, original):
    if stone.size != (128, 128) or original.size != stone.size:
        raise ValueError("Expected the 128×128 stone and stained glass wall materials")
    size = stone.width
    # The classic material is the stock stone image with an inset. Subtract the
    # stock material to recover the complete insert, including its stone frame.
    inset = [
        (x, y, original.getpixel((x, y)))
        for y in range(size)
        for x in range(size)
        if original.getpixel((x, y)) != stone.getpixel((x, y))
    ]
    left, right = min(x for x, _, _ in inset), max(x for x, _, _ in inset)
    top, bottom = min(y for _, y, _ in inset), max(y for _, y, _ in inset)
    if (left, top, right, bottom) != (22, 34, 127, 93):
        raise ValueError("The input is not the reviewed cathedral window insert")
    dx, dy = (size-1-left-right)//2, (size-1-top-bottom)//2
    result = stone.copy()
    for x, y, rgb in inset:
        result.putpixel((x+dx, y+dy), rgb)
    for x in range(size):
        for y in range(size):
            if (x in (0, size-1) or y in (0, size-1)) and result.getpixel((x,y)) != stone.getpixel((x,y)):
                raise ValueError("The shifted insert crosses an edge")
    print(f"{len(inset)} inset pixels repositioned ({dx}, {dy}) with exact pixel colors.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("stone", type=Path)
    parser.add_argument("stained_glass", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    with Image.open(args.stone) as stone, Image.open(args.stained_glass) as original:
        output = centered_window(stone.convert("RGB"), original.convert("RGB"))
        output.save(args.output)


if __name__ == "__main__":
    main()
