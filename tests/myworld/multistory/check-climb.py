"""Check private tower observer and street guest samples without modifying a save."""
import json
import re
import sys
from pathlib import Path


def visits(path):
    # One sample every 400 ms. Allow the guest to stand briefly at a turn.
    levels = []
    guest = set()
    start = None
    for line in path.read_text().splitlines():
        stamp, raw, street = line.split(" ", 2)
        p = json.loads(raw)
        if not p.get("online"):
            if len(levels) > 1:
                raise ValueError("observer disconnected during traversal")
            levels.clear()
            start = None
            continue
        point = p["x"], p["y"], p["level"]
        if start is None:
            if point != (22, 478, 0):
                continue
            start = stamp
        match = re.search(r'x=(\d+), y=478, level=0', street)
        if match and p["level"] > 0:
            guest.add(int(match[1]))
        if not levels or levels[-1][0] != point[2]:
            levels.append((point[2], float(stamp) * 1000))
        if len(levels) > 1 and point == (22, 478, 0):
            break
    else:
        raise ValueError("missing return to the entrance")
    expected = '012345' + '45' * 10 + '43210'
    actual = ''.join(str(level) for level, _ in levels)
    if actual != expected or not set(range(19, 26)).issubset(guest):
        raise ValueError((actual, sorted(guest)))
    print("Tower route", actual, "guest street tiles", len(guest))
    return levels


def timings(levels, path):
    # Private WebGL worker submission data. Exclude retained loading frames,
    # preserving the resulting gap between actual world frames.
    frames = [r for r in json.loads(path.read_text()) if not r[2]]
    for name, first, last in [('climb', 0, 5), ('warm', 5, 25), ('descent', 25, 30)]:
        part = [r for r in frames if levels[first][1] <= r[0] <= levels[last][1]]
        if len(part) < 2 or any(r[3:5] != [1920, 1080] for r in part):
            raise ValueError("missing or inconsistent 1080p submissions for " + name)
        gaps = sorted(b[1] - a[1] for a, b in zip(part, part[1:]))
        print(name, len(gaps), "p50/p95/p99/max ms",
              [round(gaps[int((len(gaps)-1)*p)], 2) for p in (.5, .95, .99, 1)],
              "over 16.7/33.3", [sum(g > t for g in gaps) for t in (16.7, 33.3)],
              "peak resident bytes", max(r[9] for r in part))


if __name__ == "__main__":
    route = visits(Path(sys.argv[1]))
    if len(sys.argv) > 2:
        timings(route, Path(sys.argv[2]))
