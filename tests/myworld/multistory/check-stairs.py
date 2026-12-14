"""Summarize the same timed Varrock stair route in control and pilot captures."""
import json
import sys
from pathlib import Path


def summarize(folder):
    events = (folder / 'changes').read_text().splitlines()
    frames = json.loads((folder / 'gpu-frames.json').read_text())
    if len(events) != 12 or len(frames) < 2:
        raise ValueError(f'{folder}: incomplete route')
    results = {1: [], 0: []}
    for i in range(0, len(events), 2):
        start, command, level = events[i].split()
        stamp, state = events[i+1].split(' ', 1)
        level, start, stamp = int(level), int(start), int(stamp)
        state = json.loads(state)
        expected = (145, 528, 1) if i % 4 == 0 else (145, 532, 0)
        if (command != 'to' or level != expected[2] or not state.get('online')
                or (state['x'], state['y'], state['level']) != expected):
            raise ValueError(f'{folder}: wrong arrival at action {i//2+1}')
        end = start + 5700
        if stamp < start or stamp > end or frames[0][0] > start or frames[-1][0] < end:
            raise ValueError(f'{folder}: incomplete capture at action {i//2+1}')
        samples = [(a,b) for a,b in zip(frames, frames[1:]) if start <= b[0] <= end]
        if not samples or samples[0][0][0] < start-150:
            raise ValueError(f'{folder}: already stalled before action {i//2+1}')
        results[level].append(round(max(b[1]-a[1] for a,b in samples)))
    print(folder.name, 'up', results[1], 'down', results[0], 'ms, peak tracked GPU',
          round(max(f[9] for f in frames)/1048576,1), 'MiB')


if __name__ == '__main__':
    for path in sys.argv[1:]:
        summarize(Path(path))
