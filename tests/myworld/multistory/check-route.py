"""Check the reviewed level-four wall layout without modifying the map."""
from pathlib import Path
import sys
from tower import tile, sha

data = Path(sys.argv[1]).read_bytes()
if sha(data) != "fbcd5e03febfedf92e5d18db8d05e821dce65ec66f36492383c6acb2eb69d9d2":
    raise SystemExit("Review the new sector before using the pilot's floor and wall rules.")

tiles = {(i // 48, 432 + i % 48): row for i, row in enumerate(tile.iter_unpack(data))}


def can_cross(openings):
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
            if tiles[edge][axis] == 8 and (*edge, axis) not in openings:
                continue
            reached.add(dest)
            pending.append(dest)
    return (6, 471) in reached


print("Current wall layout:", can_cross(set()))
print("Direct opening at X 20, Y 468:", can_cross({(20, 468, 5)}))
print("Northern openings at X 31 and 14, Y 453:", can_cross({(31, 453, 4), (14, 453, 4)}))
