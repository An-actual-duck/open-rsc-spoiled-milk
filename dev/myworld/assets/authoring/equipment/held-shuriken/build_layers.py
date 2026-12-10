"""Build full-canvas held equipment layers from the approved shuriken face."""
from argparse import ArgumentParser
from dataclasses import dataclass
import json
from math import cos, radians, sin, sqrt
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent
CANVAS = (64, 102)
SAMPLES = 5
SCALE = 0.72
THICKNESS = 0.85
FRAMES_PER_DIRECTION = 3


@dataclass(frozen=True)
class Face:
    vertices: tuple
    normal: tuple
    colour: tuple
    trim: bool = False


def shape(icon):
    source = np.asarray(icon)
    half_width, half_height = icon.width / 2, icon.height / 2
    front, back = THICKNESS / 2, -THICKNESS / 2
    for y, x in np.argwhere(source[:, :, 3] > 127):
        colour = tuple(int(v) for v in source[y, x, :3])
        left, top = x - half_width, y - half_height
        top_left, top_right = (left, top), (left + 1, top)
        bottom_left, bottom_right = (left, top + 1), (left + 1, top + 1)
        tile = (top_left, top_right, bottom_right, bottom_left)
        yield Face(tuple((*point, front) for point in tile), (0, 0, 1), colour)
        yield Face(tuple((*point, back) for point in tile), (0, 0, -1), colour)
        for dx, dy, edge in [(-1, 0, (top_left, bottom_left)), (1, 0, (top_right, bottom_right)),
                             (0, -1, (top_left, top_right)), (0, 1, (bottom_left, bottom_right))]:
            nx, ny = x + dx, y + dy
            if 0 <= nx < icon.width and 0 <= ny < icon.height and source[ny, nx, 3] > 127:
                continue
            a, b = edge
            yield Face(((*a, front), (*b, front), (*b, back), (*a, back)), (dx, dy, 0), colour, True)


def orientation(direction, phase):
    # Treat the icon as the face of one steel plate. Rotate its solid before projection.
    # The tilt follows the same grip in each view. Light stays fixed to the camera.
    pitch, yaw, roll = map(radians, (30 + (0, -3, 3)[phase], 23 - 45 * direction, -12))
    rx = np.array(((1, 0, 0), (0, cos(pitch), -sin(pitch)), (0, sin(pitch), cos(pitch))))
    ry = np.array(((cos(yaw), 0, sin(yaw)), (0, 1, 0), (-sin(yaw), 0, cos(yaw))))
    rz = np.array(((cos(roll), -sin(roll), 0), (sin(roll), cos(roll), 0), (0, 0, 1)))
    return ry @ rz @ rx


def raster_triangle(vertices, colour, depth, pixels):
    (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = vertices
    denominator = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
    if abs(denominator) < 1e-8:
        return
    ys = np.arange(max(0, int(min(y0, y1, y2))), min(pixels.shape[0], int(max(y0, y1, y2)) + 1))
    xs = np.arange(max(0, int(min(x0, x1, x2))), min(pixels.shape[1], int(max(x0, x1, x2)) + 1))
    grid_y, grid_x = np.meshgrid(ys, xs, indexing="ij")
    x, y = grid_x + 0.5, grid_y + 0.5
    a = ((y1 - y2) * (x - x2) + (x2 - x1) * (y - y2)) / denominator
    b = ((y2 - y0) * (x - x2) + (x0 - x2) * (y - y2)) / denominator
    c = 1 - a - b
    z = a * z0 + b * z1 + c * z2
    mask = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6) & (z > depth[grid_y, grid_x])
    ty, tx = grid_y[mask], grid_x[mask]
    depth[ty, tx] = z[mask]
    pixels[ty, tx] = (*colour, 255)


def project(faces, direction, phase, grip):
    width, height = CANVAS
    pixels = np.zeros((height * SAMPLES, width * SAMPLES, 4), dtype=np.uint8)
    depth = np.full(pixels.shape[:2], -np.inf)
    turn = orientation(direction, phase)
    light = np.array((-0.4, -0.53, 0.75))
    light /= np.linalg.norm(light)
    # Thumb and fingertips cross the upper rim. The metal hangs immediately below.
    offset_x = 1.25 if grip[0] >= width / 2 else -1.25
    center = (grip[0] + offset_x, grip[1] + 2.7)
    for face in faces:
        normal = turn @ face.normal
        if normal[2] <= 0:
            continue
        vertices = np.array(face.vertices) @ turn.T
        vertices[:, :2] = (vertices[:, :2] * SCALE + center) * SAMPLES
        factor = (0.75 if face.trim else 0.84) + max(0, light @ normal) * 0.24
        rgb = tuple(min(255, round(c * factor)) for c in face.colour)
        raster_triangle(vertices[[0, 1, 2]], rgb, depth, pixels)
        raster_triangle(vertices[[0, 2, 3]], rgb, depth, pixels)
    # Preserve a hard pixel edge and average only the visible supersamples.
    blocks = pixels.reshape(height, SAMPLES, width, SAMPLES, 4)
    coverage = (blocks[:, :, :, :, 3] > 0).sum(axis=(1, 3))
    visible = coverage >= 8
    result = np.zeros((height, width, 4), dtype=np.uint8)
    rgb_sum = blocks[:, :, :, :, :3].sum(axis=(1, 3))
    result[visible, :3] = np.round(rgb_sum[visible] / coverage[visible, None]).astype(np.uint8)
    result[visible, 3] = 255
    return result


def mask_fingers(layer, bare, grip):
    """The main-hand layer can draw in front of the body. Keep the pinch skin visible."""
    y, x = np.indices(layer.shape[:2])
    r, g, b, alpha = np.moveaxis(np.asarray(bare), -1, 0)
    skin = ((alpha > 0) & (r >= 141) & (r > g) & (g > b)
            & (g > 0.50 * r) & (g < 0.87 * r) & (b > 0.34 * r) & (b < 0.68 * r))
    near_pinch = ((x - grip[0]) / 2.65) ** 2 + ((y - grip[1] + 1.25) / 3.2) ** 2 <= 1
    layer[skin & near_pinch] = 0


def remove_sampling_specks(layer):
    # A blade tip that falls between pixel centers may leave a disconnected fleck.
    # Keep the continuous metal and any substantial piece visible around a finger.
    remaining = {tuple(point) for point in np.argwhere(layer[:, :, 3] > 0)}
    components = []
    while remaining:
        current = [remaining.pop()]
        for y, x in current:
            neighbors = {(y+dy, x+dx) for dy in (-1, 0, 1) for dx in (-1, 0, 1)}
            found = neighbors & remaining
            remaining.difference_update(found)
            current.extend(found)
        components.append(current)
    primary = max(components, key=len)
    for component in components:
        if component is not primary and len(component) <= 2:
            for y, x in component:
                layer[y, x] = 0


def slot(direction, pose):
    if direction <= 4:
        return direction * FRAMES_PER_DIRECTION + pose
    # RSC uses source columns 3, 2, 1 for camera views 5, 6, 7. F variants
    # reserve slots 18..26 and are preflipped for the renderer's automatic mirror.
    return 15 + (8 - direction) * FRAMES_PER_DIRECTION + pose


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--static", action="store_true", help="Use just the standing frame while reviewing placement")
    args = parser.parse_args()
    args.destination.mkdir(parents=True, exist_ok=True)
    faces = list(shape(Image.open(ROOT / "approved-icon.png").convert("RGBA")))
    grips = {(row["direction"], row["phase"]): tuple(row["grip"])
             for row in json.loads((ROOT / "grips.json").read_text())}
    for direction in range(8):
        for pose in range(3):
            source_pose = 0 if args.static else pose
            grip = grips[direction, source_pose]
            pixels = project(faces, direction, source_pose, grip)
            bare = Image.open(ROOT / "references" / "bare" / f"{direction}-{source_pose}.png")
            mask_fingers(pixels, bare, grip)
            remove_sampling_specks(pixels)
            image = Image.fromarray(pixels)
            if direction >= 5:
                image = image.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
            if image.getbbox() is None:
                raise ValueError(f"rendered no blade for view {direction} pose {pose}")
            image.save(args.destination / f"{slot(direction, pose):02}.png")

    # Translate the already shaded and finger-masked face to the grip of each
    # native 84x102 profile attack. The hand changes from a guard to extension.
    front = Image.open(args.destination / "00.png")
    face = front.crop(front.getbbox())
    for phase, (cx, cy, angle) in enumerate(((17, 33, 30), (37, 36, -20), (47, 42, -65))):
        image = Image.new("RGBA", (84, 102))
        turn = face.rotate(angle, resample=Image.Resampling.NEAREST, expand=True)
        image.alpha_composite(turn, (cx - turn.width // 2, cy - turn.height // 2))
        image.save(args.destination / f"{15+phase:02}.png")


if __name__ == "__main__":
    main()
