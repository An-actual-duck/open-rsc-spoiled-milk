"""Create two periodic floor materials and lay a centered inset onto the stock plank wall."""
import argparse
import math
from pathlib import Path
import random

from PIL import Image

SIZE = 64
TAU = math.tau

def wrap(delta):
    return (delta + SIZE // 2) % SIZE - SIZE // 2

def rgb(base, light):
    # Use the cache palette bins the game will select, with opaque, nonzero pixels.
    return tuple(max(4, min(252, 8 * int((channel + light) // 8) + 4)) for channel in base)

def noise(x, y, seed):
    word = ((x % SIZE) * 0x9E3779B1) ^ ((y % SIZE) * 0x85EBCA6B) ^ (seed * 0x45D9F3B)
    word = ((word ^ (word >> 16)) * 0x27D4EB2D) & 0xffffffff
    return ((word ^ (word >> 13)) & 255) / 255 - 0.5

JOINTS = ((6, 43), (22, 49), (14, 51), (32, 58))
BOARDS = (
    ((148, 99, 56), (155, 104, 60)),
    ((149, 94, 53), (131, 86, 51)),
    ((151, 98, 56), (158, 108, 66)),
    ((152, 100, 56), (137, 91, 55)),
)
KNOTS = ((49, 11, 5, 2.2), (10, 27, 4.6, 2.7), (32, 39, 5.4, 2.4), (57, 55, 6.0, 2.3))

def plank(x, y):
    x, y = x % SIZE, y % SIZE
    row, course = divmod(y, 16)
    start, end = JOINTS[row]
    grain = (
        5.0 * math.sin(TAU * (y / 4 + 0.17 * math.sin(TAU * (x - y * 0.41) / SIZE)))
        + 3.5 * math.sin(TAU * (y / 7 + 0.27 * math.sin(TAU * (x * 2 + y) / SIZE)))
        + 3.2 * math.sin(TAU * (x + row * 14) / SIZE)
        + 9 * noise(x, y, 22)
    )
    if course == 0 or x in (start, end):
        return rgb((66, 42, 25), grain * 0.45)
    if course == 1 or x in ((start + 1) % SIZE, (end + 1) % SIZE):
        grain += 12
    elif course == 15 or x in ((start - 1) % SIZE, (end - 1) % SIZE):
        grain -= 15
    for cx, cy, width, height in KNOTS:
        dx, dy = wrap(x-cx), y-cy
        ellipse = math.hypot(dx/width, dy/height)
        if ellipse < 1.35:
            grain -= 6.5 * (1.35-ellipse)
            grain -= 11 * max(0, 1 - abs(ellipse - 0.63)*4)
    return rgb(BOARDS[row][int(not start <= x < end)], grain)

def stones():
    randomizer = random.Random(4481)
    result = []
    for row in range(4):
        for col in range(4):
            x = col * 16 + 7.5 + 8 * (row % 2) + randomizer.uniform(-2.3, 2.3)
            y = row * 16 + 8 + randomizer.uniform(-2.8, 2.8)
            value = randomizer.randint(-13, 13)
            tint = randomizer.choice((-4, 0, 3))
            result.append((x % SIZE, y, (113+value+tint, 114+value, 113+value-tint), randomizer.random()))
    return tuple(result)

STONES = stones()

def cobble(x, y):
    x, y = x % SIZE, y % SIZE
    u = x + 1.2 * math.sin(TAU * (x + 2*y) / SIZE) + 0.55 * math.sin(TAU * (3*y-x)/SIZE)
    v = y + 1.1 * math.sin(TAU * (2*x + y + 9) / SIZE)
    planes = []
    for cx, cy, base, variant in STONES:
        dx, dy = wrap(cx-u), wrap(cy-v)
        planes.append((dx*dx+dy*dy, dx, dy, base, variant))
    planes.sort(key=lambda cell: cell[0])
    distance, dx, dy, base, variant = planes[0]
    borders = []
    for other, ox, oy, _, _ in planes[1:7]:
        ex, ey = ox-dx, oy-dy
        borders.append(((other-distance)/(2*math.hypot(ex,ey)), ex, ey))
    borders.sort(key=lambda edge: edge[0])
    bevel, ex, ey = borders[0]
    next_bevel = borders[1][0]
    bevel -= max(0, 1.8 - (next_bevel-bevel)) * .52
    texture = 10 * noise(x, y, 17) + 6 * noise(x//2, y//2, 4)
    if bevel < 0.80:
        return rgb((56, 54, 48), texture * 0.65)
    light_side = (-0.60 * ex - 0.80 * ey) / math.hypot(ex, ey)
    if bevel < 2.15:
        light = light_side * (21 if light_side > 0 else 25) - 5
    else:
        light = 3 + 0.75 * dx + 0.6 * dy + 3 * math.sin((dx - dy)*0.36 + variant*TAU)
    return rgb(base, light + texture)

# Texture x points upward in the wall renderer, and texture y spans the wall.
LOW, HIGH = 16, 47
LEFT, RIGHT = 14, 49
FRAME = ((64, 36, 20), (92, 44, 20), (132, 68, 28), (156, 84, 36))
def centered_window(base):
    material = base.copy()
    for x in range(LOW, HIGH + 1):
        for y in range(LEFT, RIGHT + 1):
            edge = min(x - LOW, HIGH - x, y - LEFT, RIGHT - y)
            if edge == 0:
                shade = 1 if x == HIGH or y == LEFT else 0
                color = FRAME[shade]
            elif edge == 1:
                shade = 3 if x >= HIGH - 1 or y <= LEFT + 1 else 1
                color = FRAME[shade]
            elif edge == 2:
                color = FRAME[2 if x >= HIGH - 2 or y <= LEFT + 2 else 1]
            elif edge == 3:
                color = (44, 48, 44)
            else:
                reflection = (x + 2*y) // 3
                level = 10 if 25 <= reflection <= 27 else 9 if 36 <= reflection <= 39 else 0
                daylight = (x - LOW) * .49
                color = rgb((58, 98, 104), daylight + level + 6 * noise(x, y, 41))
            material.putpixel((x, y), color)
    return material

def tile(sample):
    image = Image.new("RGB", (SIZE, SIZE))
    image.putdata([sample(x,y) for y in range(SIZE) for x in range(SIZE)])
    # The same material is sampled across each wrap. Derivatives use a torus
    # so half-stones and lengthwise wood grain continue over the file bounds.
    for y in range(SIZE):
        assert sample(-1,y) == sample(SIZE-1,y)
        assert sample(SIZE,y) == sample(0,y)
    for x in range(SIZE):
        assert sample(x,-1) == sample(x,SIZE-1)
        assert sample(x,SIZE) == sample(x,0)
    return image

def main():
    arguments = argparse.ArgumentParser()
    arguments.add_argument("stock_plank", type=Path)
    arguments.add_argument("out", type=Path)
    args = arguments.parse_args()
    source = Image.open(args.stock_plank).convert("RGB")
    assert source.size == (SIZE,SIZE)
    args.out.mkdir(parents=True, exist_ok=True)
    outputs = {
        "floor-cobblestone": tile(cobble),
        "floor-wide-planks": tile(plank),
        "planks-window-centered": centered_window(source),
    }
    for name,image in outputs.items():
        unique = image.getcolors(256)
        assert unique and all(color not in ((0,0,0),(255,0,255)) for _,color in unique)
        image.save(args.out / f"{name}.png")
        print(f"{name}: {image.width} × {image.height}; {len(unique)} colors, opaque")

if __name__ == "__main__":
    main()
