#!/usr/bin/env python3
"""Build the magic tree from Core's ordinary OB3 and its native leaf material."""
import argparse
import hashlib
import io
from pathlib import Path
import runpy
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
models = runpy.run_path(str(ROOT / 'scripts/import-native-scenery.py'))
textures = runpy.run_path(str(ROOT / 'scripts/install-floor-and-window-textures.py'))
MODEL_CACHE = 'Client_Base/Cache/video/models.orsc'
LEAVES = 84
# Preserve the classic cutouts, twig marks and dapple pattern. Only this new
# material gets the cool greens, light mint tips and amber branches.
PALETTE = {
    0: 0, 0x345404: 0x286448, 0x242c04: 0x143c34, 0x647424: 0x4c9460,
    0x843c2c: 0x946438, 0x047404: 0x148c58, 0x149c14: 0x38bc78,
    0x5c240c: 0x603820, 0x7c843c: 0x94cc80, 0x544c0c: 0x345c38,
    0x045404: 0x106048,
}


def build_model(source, stump):
    if hashlib.sha256(source).hexdigest() != '6f07ce9a0a8c044c585fc29c12715ec5d9d5adfdf958ef66beccaab96a3b98fa':
        raise ValueError('Unexpected ordinary tree geometry')
    nv, nf = struct.unpack_from('>HH', source)
    coords = list(zip(*(struct.unpack_from(f'>{nv}h', source, 4+2*nv*i) for i in range(3))))
    pos = 4 + nv*6
    sizes = source[pos:pos+nf]
    front, back = [struct.unpack_from(f'>{nf}h', source, pos+nf*(1+2*i)) for i in range(2)]
    smooth = source[pos+5*nf:pos+6*nf]
    pos += 6*nf
    faces = []
    sides = []
    bark = -1 - ((17 << 10) | (12 << 5) | 7)
    for i, size in enumerate(sizes):
        face = tuple(source[pos:pos+size])
        pos += size
        if i < 8:  # Replace the straight, tapering cone above the roots.
            sides.append(face[:2])
        elif not stump or back[i] != 8:
            faces.append((face, front[i], LEAVES if back[i] == 8 else bark, smooth[i]))

    # Cross sections of the trunk in native units. Keep the root sockets
    # intact. Return to centre where the trunk disappears into the crown.
    previous = {a: a for a, _ in sides}
    sections = [(65, -5, 3, 21), (108, 9, 7, 18), (144, 13, 1, 16), (194, 0, -4, 12)]
    if stump:
        sections = sections[:1]
    for height, dx, dz, radius in sections:
        ring = {}
        for a, _ in sides:
            x, _, z = coords[a]
            ring[a] = len(coords)
            coords.append((dx + round(x*radius/25), -height, dz + round(z*radius/25)))
        for a, b in sides:
            faces.append(((previous[a], previous[b], ring[b], ring[a]), 32767, bark, 1))
        previous = ring
    if stump:
        # Cap the same first section with bark, sapwood and a fine growth ring.
        for radius, colour in [(18, bark), (12, -1-0x7710), (10, -1-0x59e9)]:
            ring = {}
            for a, _ in sides:
                x, _, z = coords[a]
                ring[a] = len(coords)
                coords.append((dx + round(x*radius/25), -height, dz + round(z*radius/25)))
            for a, b in sides:
                faces.append(((previous[a], previous[b], ring[b], ring[a]), 32767, colour, 0))
            previous = ring
        faces.append((tuple(previous[a] for a in (0, 1, 3, 4, 5, 6, 8, 7)), 32767, -1-0x6a8c, 0))
        # Drop the unused crown vertices so they cannot inflate the stump bounds.
        used = sorted({v for poly, *_ in faces for v in poly})
        remap = {v: i for i, v in enumerate(used)}
        coords = [coords[v] for v in used]
        faces = [(tuple(remap[v] for v in poly), *data) for poly, *data in faces]
    else:
        for a, b in sides:
            faces.append(((previous[a], previous[b], 2), 32767, bark, 1))

    if len(coords) >= 256:
        raise ValueError('Expected byte-indexed OB3')
    polygons, outside, inside, shades = zip(*faces)
    return (struct.pack('>HH', len(coords), len(faces))
            + b''.join(struct.pack(f'>{len(axis)}h', *axis) for axis in zip(*coords))
            + bytes(map(len, polygons))
            + struct.pack(f'>{len(faces)*2}h', *outside, *inside)
            + bytes(shades) + b''.join(map(bytes, polygons)))


def append_model(data, model_name, stump):
    entries = models['archive_entries'](data)
    def index(name):
        key = models['name_hash'](name + '.ob3')
        i, = [i for i, (h, _) in enumerate(entries) if int.from_bytes(h[:4], 'big') == key]
        return i
    tree = build_model(entries[index('tree')][1], stump)
    name = model_name + '.ob3'
    if any(int.from_bytes(h[:4], 'big') == models['name_hash'](name) for h, _ in entries):
        if entries[index(model_name)][1] != tree:
            raise ValueError('Refusing to overwrite a different magic tree')
        return data
    result = models['append_model'](data, name, tree)
    if models['archive_entries'](result)[:-1] != entries:
        raise ValueError('A prior model entry changed')
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    paths = [ROOT / p for p in (MODEL_CACHE, textures['OSAR'], textures['CLASSIC'])]
    old = [p.read_bytes() for p in paths]
    with zipfile.ZipFile(io.BytesIO(old[2])) as cache:
        leaf = cache.read('3233')
    pixels = [PALETTE[c].to_bytes(3, 'big') for c, in struct.iter_unpack('>I', leaf[25:])]
    if len(pixels) != 128*128:
        raise ValueError('Unexpected leaf size')
    palette = sorted(set(pixels))
    custom = {str(LEAVES): textures['custom_record'](str(LEAVES), pixels, palette, 128)}
    classic = {'4129': textures['classic_record'](pixels, 128)}
    archive = append_model(old[0], 'sm_magictree', False)
    archive = append_model(archive, 'sm_magic_stump', True)
    new = [archive, textures['merge_osar'](old[1], custom), textures['merge_classic'](old[2], classic)]
    textures['verify_osar'](old[1], new[1], {('textures', k): v for k, v in custom.items()})
    textures['verify_classic'](old[2], new[2], classic)
    for path, before, after in zip(paths, old, new):
        if before != after:
            if args.check:
                raise ValueError(f'Missing magic tree record in {path}')
            path.write_bytes(after)
    print('PASS magic tree OB3 and both native material archives')


if __name__ == '__main__':
    main()
