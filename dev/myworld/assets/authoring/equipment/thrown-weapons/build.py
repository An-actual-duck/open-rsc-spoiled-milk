"""Construct native knife and dart frames on the registered Classic main hand."""
from pathlib import Path
import json
from math import hypot
from PIL import Image, ImageDraw, ImageOps

SOURCE = Path(__file__).resolve().parent
OUT = SOURCE.parents[2] / 'runtime/sprites/equipment'
SHURIKEN = SOURCE.parent / 'held-shuriken'
# Hand centers and blade directions from existing 84x102 Classic attack frames.
COMBAT = [((19, 36), (-15, -31)), ((35, 39), (16, -34)), ((43, 43), (35, -16))]


def paint(family, grip, direction, size, edge_width):
    im = Image.new('RGBA', size)
    draw = ImageDraw.Draw(im)
    gx, gy = grip
    dx, dy = direction
    distance = hypot(dx, dy)
    dx, dy = dx / distance, dy / distance

    def p(n, w=0):
        return (round(gx + dx*n - dy*w*edge_width), round(gy + dy*n + dx*w*edge_width))

    def face(colour, *points):
        draw.polygon([p(n, w) for n, w in points], fill=colour)

    if family == 'knife':
        # The fist occludes the middle of the short hide-wrapped grip.
        face('#775039', (-6,-1), (-2,-1), (-2,1), (-5,1))
        face('#888888', (2,-1), (6,-2.6), (17,0), (8,2), (3,1))
        face('#eeeeee', (6,-2), (17,0), (5,0))
        face('#bcbcbc', (5,0), (17,0), (8,1.6))
        draw.line([p(2,-2),p(2,2)], fill='#aaa6a0')
    else:
        # A slim shaft, steel tip and two feather vanes distinguish it from a knife.
        draw.line([p(-9),p(-2)],fill='#ac7f52')
        draw.line([p(2),p(10)],fill='#c59457')
        face('#dddddd', (8,-1.2), (14,0), (8,1.1))
        face('#a47a56', (-10,-2.5), (-6,-2), (-3,0), (-8,0))
        face('#e5c39b', (-10,2.5), (-6,2), (-3,0), (-8,0))
    return im


def main():
    poses = json.loads((SHURIKEN / 'grips.json').read_text())
    for family in ('knife','dart'):
        dest = OUT / ('held-throwing-' + family) / 'numbered'
        dest.mkdir(parents=True, exist_ok=True)
        for row in poses:
            d, phase = row['direction'], row['phase']
            grip = row['grip']
            axis = tuple(a-b for a,b in zip(row['guard'],grip))
            # Front/back see the narrow blade edge; profiles show the broad bevel.
            width = (0.65,0.85,1,0.85,0.65,0.85,1,0.85)[d]
            image = paint(family,grip,axis,(64,102),width)
            slot = (d*3 if d <= 4 else 15+(8-d)*3) + phase
            if d > 4:
                image = ImageOps.mirror(image)
            image.save(dest / f'{slot:02}.png')
        for phase,(grip,axis) in enumerate(COMBAT):
            paint(family,grip,axis,(84,102),1).save(dest / f'{15+phase:02}.png')


if __name__ == '__main__':
    main()
