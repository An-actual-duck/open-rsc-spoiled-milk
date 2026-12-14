"""Summarize the same timed stair or ladder route in control and pilot captures."""
import argparse
import json
from math import ceil
from pathlib import Path


ROUTES = {
    'varrock': ((145, 528, 1), (145, 532, 0)),
    'shop': ((327, 537, 1), (327, 537, 0)),
}


def summarize(folder, route='varrock'):
    events = (folder / 'changes').read_text().splitlines()
    frames = json.loads((folder / 'gpu-frames.json').read_text())
    if len(events) != 12 or len(frames) < 2:
        raise ValueError(f'{folder}: incomplete route')
    results = {1: [], 0: []}
    uploads = {1: [], 0: []}
    durations = []
    peak = 0
    previous_end = -1
    for i in range(0, len(events), 2):
        start, command, level = events[i].split()
        stamp, state = events[i+1].split(' ', 1)
        level, start, stamp = int(level), int(start), int(stamp)
        state = json.loads(state)
        expected = ROUTES[route][(i // 2) % 2]
        if (command != 'to' or level != expected[2] or not state.get('online')
                or (state['x'], state['y'], state['level']) != expected):
            raise ValueError(f'{folder}: wrong arrival at action {i//2+1}')
        end = start + 5700
        if start <= previous_end or stamp < start or stamp > end or frames[0][0] > start or frames[-1][0] < end:
            raise ValueError(f'{folder}: incomplete capture at action {i//2+1}')
        samples = [(a,b) for a,b in zip(frames, frames[1:]) if start <= b[0] <= end]
        if not samples or samples[0][0][0] < start-150:
            raise ValueError(f'{folder}: already stalled before action {i//2+1}')
        previous_end = end
        intervals = [b[1]-a[1] for a,b in samples]
        if min(intervals) < 0 or samples[-1][1][0] < end-150:
            raise ValueError(f'{folder}: invalid clock or unfinished stall at action {i//2+1}')
        durations.extend(intervals)
        peak = max(peak, max(b[9] for a,b in samples))
        a, b = max(samples, key=lambda pair: pair[1][1] - pair[0][1])
        results[level].append(round(b[1]-a[1]))
        if len(a) > 8 and len(b) > 8 and all(isinstance(f[k], (float, int)) for f in (a,b) for k in (7,8)):
            if b[7] >= a[7] and b[8] >= a[8]:
                uploads[level].append((round((b[7]-a[7])/1048576, 2), b[8]-a[8]))
    print(folder, 'up', results[1], 'down', results[0], 'ms, peak tracked GPU',
          round(peak/1048576,1), 'MiB')
    if len(uploads[1]) == len(uploads[0]) == 3:
        print('  uploads across largest gap (MiB, chunks) up', uploads[1], 'down', uploads[0])
    durations.sort()
    print('  submission intervals', len(durations), 'p50/p95/p99 ms',
          [round(durations[ceil(len(durations)*q)-1], 1) for q in (.5, .95, .99)],
          'over 16.7/33.3/100 ms', [sum(d > t for d in durations) for t in (16.7, 33.3, 100)])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--route', choices=ROUTES, default='varrock')
    parser.add_argument('captures', nargs='+', type=Path)
    args = parser.parse_args()
    for path in args.captures:
        summarize(path, args.route)
