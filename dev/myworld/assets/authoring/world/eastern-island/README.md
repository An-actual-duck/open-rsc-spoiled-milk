# Eastern island terrain study

This is a movable surface design for the [regional plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md).
The five level plots and three crossings are reservations. No building,
road, bridge, spawn, travel link or gameplay rule is part of the terrain.

## Geography

The 187 × 250 bounding box contains 28,890 land tiles. The reference is the
28,287-tile connected Karamja and Brimhaven landmass in the December 28
source world, counting docks and excluding water and empty space. Both
silhouettes use the same scale. The island ends at Y 369, leaving Y 370–426
clear before the southern edge of the Wilderness at Y 427.

The river flows from a lake below a snowcapped cone to a tidal inlet.
The city plain faces a sheltered southern bay. Rough headlands protect
the eastern terrace, with longer beaches on the southwest coast.
Keep the high trail around the north face and the western ridge pass
open for exploration. The lake route connects both banks before any
bridges are built. The summit remains unwalkable.

## Riverbanks and space for settlements

The Classic diagonal comes from the water tile. Its exposed triangle uses
the ground colour stored underneath the water overlay. At each cut, sample
the two adjoining land colours, keeping the sample on one palette ramp.
On a bend, keep the immediate bank in plain ground where slope permits.
The blocked base colour overlay suppresses the diagonal in both the editor
and client. The generator grades a narrow connected strip at those bends
and leaves the lake cliffs and open sea cliffs blocked.

The study has 18,830 connected walkable tiles. Five plots occupy 4,637.
Reserving five tiles around each plot still leaves 11,258 walkable tiles
for paths, gathering and encounters. That count includes narrow passes.

The limiting site is the 3,000-tile capital. For scale, the server's
inclusive regional bounds in `Point.inFalador()` cover 5,141 tiles and the
union in `Point.inVarrock()` covers 7,418. These include streets and open
ground. Consider an 85 × 60 capital plain extending mostly east if the
castle, market and residential streets need that scale. This would require
some extra coastal land. No enlargement is included in the current draft.

## Coordinate convention

East decreases X. Only 48 blank columns remain at the eastern edge of the
Wilderness. Project the island east of that channel on the planning map.
The projected land would occupy X −214 to −28. The current editor requires
nonnegative horizontal coordinates, so the study uses a separate project
with 35 new sectors at X 1152–1391 and Y 96–431 on level 0.

For local tile (u, v), the study uses (1391 − u, 96 + v). Subtract 1392
from the study X for the geographic projection. **Keep the study out of
the game package.** Decide how to represent the eastern extension before
integration. A separate map space with a world-map offset is one option.
Review coordinate bounds, routing and map display as well as both
Wilderness checks in server Point.java. The current surface calculation
would treat the projected coordinates as PvP territory.

| Reservation | Editor centre X, Y | Level tiles | Height |
|---|---|---|---|
| Castle town | 1246, 280 | 60 × 50 | 64 |
| Mountain village | 1333, 194 | 23 × 21 | 222 |
| Temple terrace | 1218, 179 | 21 × 19 | 235 |
| Fishing village | 1325, 321 | 25 × 19 | 56 |
| Paddy fields | 1319, 279 | 20 × 14 | 40 |

The [curved bridge](../castle-town/README.md#curved-bridge) fits across
X in direction 2 or 6. The minimum X, Y corners of the water footprints
are **1256, 230**, **1286, 278** and **1292, 321** from north to south.
Each footprint has two adjacent five-tile spans with three level tiles
on both banks. Leave the water underneath the deck.

## Recreate the review

Run from the Core root with Python 3, NumPy and SciPy. The original used
NumPy 2.3.3 and SciPy 1.16.3.

```bash
out=$(python3 scripts/workspace-layout.py path reviews eastern-island --mkdir)
package=$(python3 -c 'import json; print(json.load(open("server/world-builder-configs/primary.json"))["serverMapRelativePath"])')
python3 -B dev/myworld/assets/authoring/world/eastern-island/review.py "$package" "$out"
```

Open `index.html` in the output folder. Relief colours are illustrative.
Hover to see source floor or colour IDs. The generator also writes
`terrain.tsv` with five tab-separated integers per row, ordered as editor
X, Y, vertex elevation, base colour and floor overlay. It includes a
23-tile water margin. The file is an authoring interchange, with no direct
runtime consumer.

Run `python3 -B dev/myworld/assets/authoring/world/eastern-island/terrain.py`
to check all plot corners, water edges, crossing widths, relative area,
latitude and four-neighbour connectivity. This measures terrain before
scenery collision. Recheck paths after placing the town and other props.
