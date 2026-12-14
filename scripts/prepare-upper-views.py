#!/usr/bin/env python3
"""Derive supported upper floors from one installed world. Never edit its pages."""
from collections import Counter
from hashlib import sha256
from pathlib import Path
import argparse
import gzip
import json
import struct
import xml.etree.ElementTree as xml


def prepare(package, destination):
    package = package.resolve()
    if package == destination.resolve() or package in destination.resolve().parents:
        raise ValueError("Keep derived resources outside the map")
    manifest = (package / 'manifest.json').read_bytes()
    pages = {}
    for row in json.loads(manifest)['terrainSectors']:
        level = row['level']
        if row['worldSpace'] != 'global' or level not in (0, 1, 2):
            continue
        key = level, row['sectorX'], row['sectorY']
        path = (package / row['path']).resolve()
        if package not in path.parents or key in pages:
            raise ValueError(key)
        raw = path.read_bytes()
        stride = {'raw-layered-sector-v1': 10, 'raw-layered-sector-v2-u16': 11}[row['encoding']]
        if len(raw) != 2304 * stride or sha256(raw).hexdigest() != row['sha256']:
            raise ValueError(path)
        pages[key] = (raw, stride)

    def tile(level, x, y):
        page = pages.get((level, x // 48, y // 48))
        if not page:
            return (0,) * 7
        raw, stride = page
        return struct.unpack_from('>HBBBBBI' if stride == 11 else '>BBBBBBI',
                                  raw, (x % 48 * 48 + y % 48) * stride)

    walls = xml.parse(Path(__file__).resolve().parents[1] / 'server/conf/server/defs/DoorDef.xml')
    heights = {i: int(w.findtext('modelVar1')) for i, w in enumerate(walls.getroot(), 1)}
    heights = {i: h for i, h in heights.items() if 128 <= h <= 384}
    records, centers = {}, set()
    for level in (1, 2):
        remaining = set()
        for (l, sx, sy), (raw, stride) in pages.items():
            if l != level or (sx, sy) == (0, 9):  # dedicated six-story asset
                continue
            for i, overlay in enumerate(raw[stride - 8::stride]):
                if overlay not in (0, 8, 250):
                    remaining.add((sx * 48 + i // 48, sy * 48 + i % 48))
        accepted = rejected = split = 0
        while remaining:
            stack = [remaining.pop()]
            group = []
            while stack:
                x, y = stack.pop()
                group.append((x, y))
                for n in ((x+1,y), (x-1,y), (x,y+1), (x,y-1)):
                    if n in remaining:
                        stack.append(n)
                        remaining.remove(n)
            # The most frequent wall span establishes the floor. Short fences,
            # tall trim and a single interior divider must not raise the story.
            rises, bases = Counter(), Counter()
            for x, y in sorted(group):
                under = tile(level - 1, x, y)
                base = under[0] * 3 if level == 1 else records.get((1, x, y), 0)
                if level == 1 or base > 0:
                    bases[base] += 1
                for wall in (under[4], under[5], tile(level-1,x+1,y)[5], tile(level-1,x,y+1)[4]):
                    if wall in heights:
                        rises[heights[wall]] += 1
            # Keep ambiguous areas opaque to lower observers. Never infer a
            # landing solely from an upstairs tile at a matching coordinate.
            supported = (bases and sum(rises.values()) >= 2
                         and all((0,x//48,y//48) in pages and tile(level,x,y)[0] == 0 for x,y in group))
            height = bases.most_common(1)[0][0] + rises.most_common(1)[0][0] if supported else 0
            for x, y in group:
                records[level, x, y] = height
                if height:
                    centers.add((x//48, y//48))
            if height:
                accepted += 1
                split += len({(x//48,y//48) for x,y in group}) > 1
            else:
                rejected += 1
        print(f'Level {level}: {accepted} supported footprints, {split} across sectors, {rejected} left unchanged')

    destination.mkdir(parents=True, exist_ok=True)
    index = bytearray(b'UPV1' + sha256(manifest).hexdigest().encode() + struct.pack('>I', len(records)))
    for (l,x,y), h in sorted(records.items()):
        index += struct.pack('>BHHH', l, x, y, h)
    (destination / 'upper-views.bin').write_bytes(index)
    selected = {(l, sx+u, sy+v) for sx,sy in centers for u in (-1,0,1) for v in (-1,0,1) for l in (0,1)}
    data = bytearray()
    for key in sorted(selected & pages.keys()):
        raw, stride = pages[key]
        packed = gzip.compress(raw, compresslevel=5, mtime=0)
        data += struct.pack('>BHHBH', *key, stride, len(packed)) + packed
    (destination / 'upper-terrain.bin').write_bytes(sha256(index).digest() + data)
    print(f'{len(centers)} sectors, {len(records)} floor tiles, {len(data)+len(index)+32} bytes')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('package', type=Path)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    prepare(args.package, args.destination)
