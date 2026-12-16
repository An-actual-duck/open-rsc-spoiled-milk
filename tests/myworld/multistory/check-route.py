"""Check the reviewed level-four wall layout without modifying the map."""
from pathlib import Path
import json
import sys
from tower import tile, sha

package = Path(sys.argv[1])
data = (package / "toolkit-terrain/4_0_9.raw").read_bytes()
if sha(data) != "85edd7283679832c2847e847e3dc496384ac5847547873e188a8a5aa83f6a9d9":
    raise SystemExit("Review the new sector before using the pilot's floor and wall rules.")

tiles = {(i // 48, 432 + i % 48): row for i, row in enumerate(tile.iter_unpack(data))}


def can_cross(blocked):
    # Optimistic connectivity only. Ignore NPCs, scenery, diagonal walls,
    # windows and doors. Permit walking across the stair model itself.
    pending = [(37, 475)]
    reached = set(pending)
    while pending:
        x, y = pending.pop()
        for a, b in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)):
            dest = a, b
            if dest in reached or dest not in tiles or tiles[dest][2] in (0, 8):
                continue
            edge = max(a, x), max(b, y)
            axis = 5 if a != x else 4
            if tiles[edge][axis] == 8 or (*edge, axis) in blocked:
                continue
            reached.add(dest)
            pending.append(dest)
    return (6, 471) in reached


scenery = json.loads((package / "toolkit-placements/toolkit-level-4.json").read_bytes())["scenery"]
for x in (6, 37):
    doors = [r for r in scenery if r["position"] == {"x": x, "y": 453}
             and r["sceneryId"] == 1337 and r["direction"] == 6]
    if len(doors) != 1:
        raise SystemExit(f"Expected one double door at {x},453")
    for lane in (x, x+1):
        if tiles[lane, 453][4] != 215 or any(tiles[lane, y][2] != 1 for y in (452, 453)):
            raise SystemExit(f"Missing header or floor in lane {lane}")
    if can_cross({(x, 453, 4), (x+1, 453, 4)}):
        raise SystemExit(f"Route bypasses passage at {x},453")
if not can_cross(set()):
    raise SystemExit("Staircases remain disconnected")
print("Both double doors required, all four lanes supported and route connected")
