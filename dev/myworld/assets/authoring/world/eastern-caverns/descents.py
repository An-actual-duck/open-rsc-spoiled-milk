"""Rebuild fitted downhill holds using the five native climbing_rocks stones.

Run at Core root. Each row describes a triangle on the side of the hollow
facing the climber. Heights are map samples in X, Y order, not model units.
A model is located at the first blocked tile, direction zero. Its local
origin is the midpoint of the NE-SW diagonal in both the client and editor.
"""
from pathlib import Path
import runpy
import struct

# NW, NE, SW heights. The next segment begins at the previous SW vertex.
SLOPES = {
    'sm_cavern_descent': [(470, 470, 0)],
    'sm_cavern_deep_descent': [(820, 740, 400), (400, 757, 0)],
}
native = runpy.run_path("scripts/import-native-scenery.py")
archive = Path("Client_Base/Cache/video/models.orsc")
key = native["name_hash"]


def stones(mesh):
    n, f = struct.unpack_from(">HH", mesh)
    assert (n, f) == (40, 32)
    verts = list(zip(*(struct.unpack_from(">40h", mesh, 4 + axis * 2*n) for axis in range(3))))
    offset = 4 + n*6
    sizes = mesh[offset:offset+f]
    front = struct.unpack_from(">32h", mesh, offset+f)
    offset += 6*f
    faces = [[] for _ in range(5)]
    for size, material in zip(sizes, front):
        indices = mesh[offset:offset+size]
        offset += size
        assert min(indices)//8 == max(indices)//8
        faces[indices[0]//8].append(([i % 8 for i in indices], material))
    return [(verts[i*8:i*8+8], group) for i, group in enumerate(faces)]


def build(seed, slopes):
    vertices, faces = [], []
    pivot = (slopes[0][1] + slopes[0][2]) * 3 // 2
    for step, (nw, ne, sw) in enumerate(slopes):
        drop = 3 * (nw - sw)
        # Space individual rocks by vertical travel, including the second
        # pitch. Narrow the alternating placements as the face pinches in.
        count = round(drop / 48)
        # The deeper opening bends toward the second pitch. Start its
        # first grips on the sloping side above the shared low corner.
        for k in range(-2 if step else 0, count):
            v, polys = seed[(4, 3, 2, 0, 1)[k % 5]]
            cx, cy = [(min(a)+max(a))/2 for a in list(zip(*v))[:2]]
            half = max(abs(x-cx) for x, _, _ in v)
            offset = (k+.5)*drop/count
            # Solve for model Z at each back contact, never extrapolating across
            # the diagonal. Leave space for half the rock on either side.
            available = 128 * (drop-offset-11) / (3 * (ne-sw))
            if nw > ne:
                available = min(available, 128 * (offset-11) / (3 * (nw-ne)))
            if available < 2*half+2:
                v, polys = seed[2]
                cx, cy = -19.5, -132.5
                half = 5.5
                if available < 2*half+2:
                    continue
            lane = min((18, 52, 24, 57, 16)[k % 5], int(available-half)-1)
            if k < 0:
                lane = (-k)*12 + 3
            start = len(vertices)
            for x, y, z in v:
                u, fall = round(lane+cx-x), round(offset+y-cy)
                run = (128*fall + (ne-nw)*3*u) / drop
                assert u >= 0 and run >= 0 and u+run <= 128, (u, run)
                # Back faces bite four units into the rock. Tips stick out 12.
                vertices.append((u-64, pivot-3*nw+fall, round(128*step+run)-64+60-z))
            faces.extend(([start+i for i in ids], colour) for ids, colour in polys)
    n, f = len(vertices), len(faces)
    result = bytearray(struct.pack(">HH", n, f))
    for axis in zip(*vertices):
        result.extend(struct.pack(">%dh" % n, *axis))
    result.extend(len(ids) for ids, _ in faces)
    result.extend(struct.pack(">%dh" % f, *(c for _, c in faces)) * 2)
    result.extend(bytes(f))
    for ids, _ in faces:
        result.extend(bytes(ids) if n < 256 else struct.pack(">%dH" % len(ids), *ids))
    return bytes(result)


if __name__ == '__main__':
    data = archive.read_bytes()
    old = {int.from_bytes(h[:4], "big"): p for h, p in native["archive_entries"](data)}
    seed = stones(old[key("climbing_rocks.ob3")])
    for model, slopes in SLOPES.items():
        name = model + ".ob3"
        mesh = build(seed, slopes)
        print(name, int.from_bytes(mesh[:2], "big")//8, "handholds")
        if key(name) in old:
            assert old[key(name)] == mesh
        else:
            data = native["append_model"](data, name, mesh)
    if data != archive.read_bytes():
        archive.write_bytes(data)
