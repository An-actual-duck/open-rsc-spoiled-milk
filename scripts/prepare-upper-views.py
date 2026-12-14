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
    world = json.loads(manifest)
    # Opt in only to the two ordinary upper levels. Zanaris (+10), underground
    # spaces and the separately baked Slayer Tower have independent ownership.
    objects = {}
    for row in world['placementSets']:
        level = row['level']
        if row['worldSpace'] != 'global' or level not in (0, 1, 2):
            continue
        path = (package / row['path']).resolve()
        if package not in path.parents:
            raise ValueError(path)
        raw = path.read_bytes()
        if sha256(raw).hexdigest() != row['sha256']:
            raise ValueError(path)
        for prop in json.loads(raw)['scenery']:
            x, y = prop['position']['x'], prop['position']['y']
            objects.setdefault((level, x, y), set()).add(prop['sceneryId'])

    def nearby(level, x, y):
        return set().union(*(objects.get((level, x+i, y+j), ())
                             for i in (-1,0,1) for j in (-1,0,1)))

    pages = {}
    for row in world['terrainSectors']:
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
    records, centers, decks = {}, set(), set()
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
            # A ladder usually stands in a cut-out. Accept matching up/down
            # objects in the footprint or immediately alongside it. This allows
            # diagonal buildings and rooms whose walls sit one tile outside.
            height = 0
            # Point.inModRoom() uses packed Y 1639..1643. This room shares
            # coordinates with the palace but has no view into Al Kharid.
            isolated = level == 1 and any(64 <= x <= 80 and 695 <= y <= 699 for x,y in group)
            eligible = not isolated and all((0,x//48,y//48) in pages and tile(level,x,y)[0] == 0
                                            for x,y in group)
            if eligible and bases and sum(rises.values()) >= 2:
                height = bases.most_common(1)[0][0] + rises.most_common(1)[0][0]
            elif eligible:
                edge = {(x+i,y+j) for x,y in group for i,j in
                        ((0,0),(-1,0),(1,0),(0,-1),(0,1))}
                ladder = any(6 in objects.get((level,x,y), ()) and
                             5 in objects.get((level-1,x,y), ()) for x,y in edge)
                if bases and ladder:
                    spans = Counter()
                    for x,y in sorted(edge):
                        a,b,d = tile(level-1,x,y)[4:]
                        for wall in (a,b,d-12000 if 12000 < d < 24000 else d):
                            if wall in heights:
                                spans[heights[wall]] += 1
                    if sum(spans.values()) >= 2:
                        height = bases.most_common(1)[0][0] + spans.most_common(1)[0][0]

            # Walkable gnome decks are scenery, often bounded by invisible
            # collision walls. Prefer the measured offsets of matching models
            # to the height of those walls. Anchors can differ by one tile.
            deck = False
            if eligible:
                offsets = Counter()
                for x,y in sorted(group):
                    here = objects.get((level,x,y))
                    if not here:
                        continue
                    base = 3*tile(0,x,y)[0]
                    if level == 1:
                        below = objects.get((0,x,y),set())
                        for high,low,rise in ((420,421,276),(424,423,270),(428,427,282)):
                            if high in below and low in here:
                                offsets[base + rise] += 1
                        if here & {580,635,648} and 525 in nearby(0,x,y):
                            offsets[base + 280] += 1
                    elif (here & {581,634,649} and {580,635,648} & nearby(1,x,y)
                          and 525 in nearby(0,x,y)):
                        # Includes suspended towers with no +1 floor tiles.
                        offsets[base + 532] += 1
                if offsets:
                    height = offsets.most_common(1)[0][0]
                    deck = True
            for x, y in group:
                records[level, x, y] = height
                if height:
                    centers.add((x//48, y//48))
                    # The agility decks mix bridge and wooden tiles over air.
                    # Keep the ground under the entire elevated structure.
                    if deck or tile(level,x,y)[2] == 18:
                        decks.add((level,x,y))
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
    selected = {(l, sx+u, sy+v) for sx,sy in centers for u in (-1,0,1) for v in (-1,0,1) for l in (0,1,2)}
    # Client-only terrain apertures never alter server visibility.
    data = bytearray(b'UPT2' + struct.pack('>I',len(decks)))
    for l,x,y in sorted(decks):
        data += struct.pack('>BHH',l,x,y)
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
