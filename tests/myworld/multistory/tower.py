"""Verify an owner's exported tower, then build private test inputs outside the package."""
import argparse
import hashlib
import json
from pathlib import Path
import struct

tile = struct.Struct(">HBBBBBI")
sha = lambda data: hashlib.sha256(data).hexdigest()


def prepare(source, destination):
    source = source.resolve(strict=True)
    if source in destination.resolve().parents or source == destination.resolve():
        raise ValueError("Keep fixture output outside the source package")
    manifest = (source / "manifest.json").read_bytes()
    levels = {}
    hashes = {}
    for entry in json.loads(manifest)["terrainSectors"]:
        level = entry["level"]
        if (entry["worldSpace"], entry["sectorX"], entry["sectorY"]) != ("global", 0, 9) or level not in range(6):
            continue
        path = (source / entry["path"]).resolve(strict=True)
        if source not in path.parents or level in levels:
            raise ValueError("Invalid or duplicate sector")
        data = path.read_bytes()
        if (entry["encoding"] != "raw-layered-sector-v2-u16" or len(data) != 2304 * tile.size
                or sha(data) != entry["sha256"]):
            raise ValueError(f"Unexpected source data for level {level}")
        levels[level] = bytearray(data)
        hashes[level] = sha(data)
    if len(levels) != 6:
        raise ValueError("Missing tower levels")
    records = [list(tile.iter_unpack(levels[n])) for n in range(6)]
    installed = sha(manifest) == "7e2729e5a56b51519279267a9219a9e44fc09d3c3abcb953389ea274e3814674"
    # The release map has no roof on the ground plane. Project the first
    # floor footprint (including stair openings) onto the visual cap only.
    if installed:
        if any(row[3] for row in records[0]):
            raise ValueError("Unexpected ground roof")
        footprint = {i for i, row in enumerate(records[1]) if row[2] in (1, 8)}
    else:
        footprint = {i for i, row in enumerate(records[0]) if row[3] == 3}
    if len(footprint) != 1381 or any(row[3] for rows in records[1:] for row in rows):
        raise ValueError("Roof layout changed. Review the new save before using this pilot.")
    holes = []
    for level, rows in enumerate(records):
        if any(row[0] != (128 if level == 0 else 0) for row in rows):
            raise ValueError("Pilot requires flat local floors")
        if level and {i for i, row in enumerate(rows) if row[2] in (1, 26)} - footprint:
            raise ValueError("Unexpected structure sharing the sector")
        holes.append(sorted((i // 48, i % 48 + 432) for i in footprint if rows[i][2] == 8))
    if holes[5] != [(x, y) for x in (6, 7) for y in range(472, 475)]:
        raise ValueError("Unexpected top-floor opening")
    for i in footprint:
        offset = i * tile.size + 4
        levels[5][offset] = 3
        levels[0][offset] = 0
    if not installed:
        # The saved editor generation predates the two approved passages.
        # Mirror their nonblocking stone headers in the detached render input.
        if hashes[4] != "fbcd5e03febfedf92e5d18db8d05e821dce65ec66f36492383c6acb2eb69d9d2":
            raise ValueError("Review level 4 before baking the double doors")
        for x in (6, 7, 37, 38):
            index = (x * 48 + 453 - 432) * tile.size + 5
            levels[4][index] = 215
    receipt = dict(manifestSha256=sha(manifest), source=hashes, openings=holes,
                   fixture={n: sha(page) for n, page in levels.items()})
    folder = destination / (sha(manifest) + "-doors")
    folder.mkdir(parents=True, exist_ok=True)
    for n, page in levels.items():
        (folder / f"{n}.raw").write_bytes(page)
    (folder / "receipt.json").write_text(json.dumps(receipt, indent=2) + "\n")
    return folder


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("package", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    print(prepare(args.package, args.out))
