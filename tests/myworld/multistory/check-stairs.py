"""Summarize the same timed stair or ladder route in control and pilot captures."""
import argparse
import json
import re
from math import ceil
from pathlib import Path


ROUTES = {
    'varrock': ((145, 528, 1), (145, 532, 0)),
    'shop': ((327, 537, 1), (327, 537, 0)),
}


def check_walk_up(log):
    """Require the last movement tick immediately before each Varrock climb."""
    positions = {}
    actions = []
    for line in log.read_text().splitlines():
        if 'MISMATCH' in line:
            raise ValueError(f'{log}: lower actor entered gameplay roster')
        watch = re.fullmatch(
            r'(\d+) WATCH WorldCoordinate\{x=(\d+), y=(\d+), level=(\d+)\} '
            r'writable=true subscription=(true|false)', line)
        if watch:
            tick, x, y, level = map(int, watch.groups()[:4])
            if tick in positions:
                raise ValueError(f'{log}: duplicate tick {tick}, isolate the test session')
            positions[tick] = (x, y, level, watch[5] == 'true')
        if ' ACTION ' in line:
            action = re.fullmatch(r'(\d+) ACTION \(145, 529\) (41|42) busy=false reachable=true', line)
            if not action:
                raise ValueError(f'{log}: unexpected action {line}')
            actions.append(tuple(map(int, action.groups())))
    if [obj for tick, obj in actions] != [41, 42] * 3:
        raise ValueError(f'{log}: expected three Varrock round trips')
    street = (145, 532, 0, False)
    upstairs = (145, 528, 1, True)
    for tick, obj in actions:
        if obj == 41:
            if positions.get(tick-2) != (147, 532, 0, False) or positions.get(tick-1) != street:
                raise ValueError(f'{log}: no immediate approach at tick {tick}')
            before, after = street, upstairs
        else:
            before, after = upstairs, street
        if positions.get(tick) != before or positions.get(tick+1) != after:
            raise ValueError(f'{log}: unexpected floor or subscription at tick {tick}')


def summarize(folder, route='varrock'):
    events = (folder / 'changes').read_text().splitlines()
    frames = json.loads((folder / 'gpu-frames.json').read_text())
    if len(events) != 12 or len(frames) < 2:
        raise ValueError(f'{folder}: incomplete route')
    results = {1: [], 0: []}
    uploads = {1: [], 0: []}
    followup = None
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
        # Identify the cold landing by the first large upload. A later stall
        # may actually be larger, so the maximum alone cannot identify it.
        if i == 0 and all(isinstance(row[k], (int, float))
                          for pair in samples for row in pair for k in (7, 8)):
            for index, (before, after) in enumerate(samples):
                if after[7] - before[7] < 8 * 1048576:
                    continue
                later = samples[index+1:]
                if later:
                    x, y = max(later, key=lambda pair: pair[1][1] - pair[0][1])
                    followup = (round(y[1]-x[1]), round((y[7]-x[7])/1048576, 2),
                                y[8]-x[8], samples[-1][1][6])
                break
    print(folder, 'up', results[1], 'down', results[0], 'ms, peak tracked GPU',
          round(peak/1048576,1), 'MiB')
    if len(uploads[1]) == len(uploads[0]) == 3:
        print('  uploads across largest gap (MiB, chunks) up', uploads[1], 'down', uploads[0])
    if followup:
        print('  after first large climb upload (max gap ms, MiB, chunks, final triangles)', followup)
    durations.sort()
    print('  submission intervals', len(durations), 'p50/p95/p99 ms',
          [round(durations[ceil(len(durations)*q)-1], 1) for q in (.5, .95, .99)],
          'over 16.7/33.3/100 ms', [sum(d > t for d in durations) for t in (16.7, 33.3, 100)])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--route', choices=ROUTES, default='varrock')
    parser.add_argument('captures', nargs='+', type=Path)
    parser.add_argument('--walk-up', action='store_true', help='verify sibling observer.log for each Varrock capture')
    args = parser.parse_args()
    if args.walk_up and args.route != 'varrock':
        parser.error('--walk-up requires the Varrock route')
    for path in args.captures:
        if args.walk_up:
            check_walk_up(path.parent / 'observer.log')
        summarize(path, args.route)
