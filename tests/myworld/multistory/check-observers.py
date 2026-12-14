"""Validate the private tower's multi-observer traffic and projected street walk."""
import argparse
import statistics
from collections import defaultdict
from pathlib import Path


def server(path, start, ticks, observers):
    timings = defaultdict(list)
    payloads = defaultdict(int)
    steps = 0
    for line in path.open():
        fields = line.split()
        if not fields or fields[0] not in ('LOOK', 'SENT'):
            continue
        tick, level = map(int, fields[1:3])
        if not start <= tick < start + ticks:
            continue
        if fields[0] == 'LOOK':
            if level == 5:
                timings[tick].append(int(fields[3]) / 1e6)
        else:
            if level != 5:
                raise ValueError(f'Unexpected subscriber at tick {tick}')
            steps += int(fields[4]) > 0
            payloads[tick] += int(fields[-1])
    for tick in range(start, start + ticks):
        if len(timings[tick]) != observers or not payloads[tick]:
            raise ValueError(f'Incomplete observer group at tick {tick}')
    if steps < observers:
        raise ValueError('No sustained walker traffic')
    costs = sorted(sum(group) for group in timings.values())
    print(f'{observers} viewers over {ticks} ticks, {steps} step packets, '
          f'{sum(payloads.values())} bytes. Combined sampling ms '
          f'median {statistics.median(costs):.3f}, p95 {costs[int(.95*(ticks-1))]:.3f}, '
          f'max {max(costs):.3f}')


def motion(path):
    previous = None
    distance = maximum = frames = 0
    for line in path.open():
        if not line.startswith('MOTION '):
            continue
        _, stamp, x, z, phase, visible, screen = line.split()
        stamp, x = int(stamp), int(x)
        if int(z) != 478 * 128 + 64:
            raise ValueError('Observer lost the street route')
        if previous is not None:
            then, old = previous
            if stamp <= then:
                raise ValueError('Non-monotonic frame timestamps')
            if x != old:
                if visible != 'true':
                    raise ValueError('Missing projected anchor while moving')
                distance += abs(x - old)
                maximum = max(maximum, abs(x - old))
                frames += 1
        previous = stamp, x
    if distance < 24 * 128 or maximum >= 128:
        raise ValueError(f'Insufficient walking distance or full-tile jump ({distance}, {maximum})')
    print(f'{distance / 128:g} tiles, {frames} moving frames, peak {maximum}/128 tile')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('server', type=Path)
    parser.add_argument('first_tick', type=int)
    parser.add_argument('projected', type=Path)
    args = parser.parse_args()
    server(args.server, args.first_tick, 75, 3)
    motion(args.projected)
