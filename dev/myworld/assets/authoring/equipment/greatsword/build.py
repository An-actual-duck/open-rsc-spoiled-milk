"""Draw the greatsword in the existing 2hander hand registrations at native resolution."""
from argparse import ArgumentParser
from math import hypot
from pathlib import Path

from PIL import Image, ImageDraw

# Native 2hander guard centers, projected tips and blade half-widths in pixels.
# The last three slots are attack poses on the wider 84px animation canvas.
# In the back view the game draws the body in front of the carried weapon.
POSES = (
    ((19.5, 55), (20, 13), 2.0), ((19, 55), (31, 15), 2.2), ((18, 53), (36, 15), 2.5),
    ((23, 57), (41, 19), 3.0), ((25, 57), (36, 16), 3.0), ((27.5, 56), (28, 14), 2.8),
    ((34, 56), (52, 18), 3.0), ((37, 55), (48, 14), 2.9), ((38.5, 55), (39, 13), 2.7),
    ((46, 55), (58, 15), 2.4), ((51, 52), (51, 10), 2.2), ((51, 50), (39, 10), 2.4),
    ((46, 56), (29, 18), 2.3), ((46, 55), (35, 14), 2.0), ((44.5, 51), (45, 9), 2.0),
    ((17, 32), (2, 1), 3.1), ((37, 35), (53, 1), 3.1), ((47, 41), (82, 25), 3.2),
)

# Equal RGB channels carry the material mask used for all metal tiers.
SHADOW, STEEL, EDGE = '#868686', '#bdbdbd', '#eeeeee'
BRASS, GLINT, LEATHER = '#b27a2d', '#ffd063', '#67432c'


def draw_frame(index):
    (cx, cy), (tx, ty), width = POSES[index]
    length = hypot(tx - cx, ty - cy)
    dx, dy = (tx - cx) / length, (ty - cy) / length
    image = Image.new('RGBA', (64 if index < 15 else 84, 102))
    draw = ImageDraw.Draw(image)

    def point(along, across):
        return round(cx + dx * along - dy * across), round(cy + dy * along + dx * across)

    def face(color, *vertices):
        draw.polygon([point(*p) for p in vertices], fill=color)

    # The fist occupies the first five pixels behind the guard. Below it the
    # extended leather grip and weighted pommel distinguish the long hilt.
    face(LEATHER, (-5, -1), (-11, -1), (-11, 1), (-5, 1))
    face(BRASS, (-10, -1), (-12, -2), (-14, 0), (-12, 2), (-10, 1))
    draw.point(point(-12, -1), fill=GLINT)

    # Two bevels taper into one point. The wider heel steps into the guard.
    tip_base = length - 7
    face(SHADOW, (0, -width), (4, -width), (tip_base, -width / 2),
         (length, 0), (tip_base, width / 2), (4, width), (0, width))
    face(STEEL, (1, 0), (4, 0), (length, 0), (tip_base, width / 2),
         (4, width), (1, width))
    draw.line([point(4, -width), point(tip_base, -width / 2), point(length, 0)], fill=EDGE)
    draw.line([point(3, 0), point(tip_base, 0)], fill=STEEL)

    # Curved quillons are foreshortened along with the visible blade face.
    span = width + 2.4
    face(BRASS, (3, -span), (0, -span), (-1, -1), (-2, 0),
         (-1, 1), (0, span), (3, span), (1, 1), (1, -1))
    draw.line([point(2, -span), point(0, -1), point(0, 1), point(2, span)], fill=GLINT)
    return image


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    args.destination.mkdir(parents=True, exist_ok=True)
    for index in range(len(POSES)):
        image = draw_frame(index)
        image.save(args.destination / f'{index:02}.png')


if __name__ == '__main__':
    main()
