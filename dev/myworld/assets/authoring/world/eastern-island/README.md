# Eastern island terrain study

This is a movable surface design for the [regional plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md).
The mountain shrine, capital and Ninja settlement occupy three of the
six original plots. The Mystic Arts Institute stands on the western
lakeshore. The middle river crossing carries the west road. Three
plots and two crossings remain reserved.

## Geography

The 203 × 250 bounding box contains 32,108 land tiles. The reference is the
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

Before scenery, the study has 20,849 connected walkable tiles. Six plots occupy 6,648.
Excluding the cobbled path and a five-tile buffer around each plot leaves
10,773 walkable tiles for paths, gathering and encounters. That count
includes narrow passes.

The capital occupies 5,100 level tiles between X 1192–1276 and Y 255–314.
The expansion extends the original plain 25 tiles east and 10 south,
adding coastal foothills around the bay. All previously walkable ground
remains connected. For scale, the regional bounds in `Point.inFalador()`
cover 5,141 tiles including streets and open ground.

## Coordinate convention

East decreases X. Only 48 blank columns remain at the eastern edge of the
Wilderness. Project the island east of that channel on the planning map.
The projected land would occupy X −230 to −28. The current editor requires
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
| Castle town | 1234, 285 | 85 × 60 | 64 |
| Mountain village | 1333, 194 | 23 × 21 | 222 |
| Temple terrace | 1212, 176 | 10 × 13 | 235 |
| Fishing village | 1325, 321 | 25 × 19 | 56 |
| Paddy fields | 1319, 279 | 20 × 14 | 40 |
| Shrine terrace | 1251, 178 | 12 × 15 | 648 |

## Mountain shrine approach

The east-facing building site occupies X 1246–1257, Y 171–185 on layer 0.
Keep its east entrance clear at X 1246, Y 175–176. The slope uses part
of the former temple reservation. The smaller level terrace to the east
is a separate building site.

Start at **1257, 202** on the west lakeside or **1217, 208** on the east.
The two cobbled paths meet at **1217, 190**. Three flights cross the
hillside with flat turns. Both lanes share the same grade, with at most
7 elevation units of rise per tile on the switchbacks and 13 on the
eastern approach. The path uses 312 cobblestone tiles (floor 29) plus
180 on the terrace. Steep banks and the strips between flights block
shortcuts. The old high pass remains open to the north.

## Mountain shrine hall

The lower torii at **1216, 187** marks the first turn. The upper torii at
**1246, 174** frames the central aisle. Step through either paper panel
at X 1251, Y 175–176 to enter the 6 × 8 hall. The south panel at
**1253, 180** leads to the cherry garden and a bamboo rail above the lake.
The hall uses paper screens, a red tile roof and a continuous Smart Edge bamboo floor.
In the editor, turn off **View → Show roofs** to see inside. Check the
paired door artwork before release. The current editor projects the two
handles at different heights. Verify the texture axes in the game before
changing either the shared art or its mapping.

The **Kami altar** (scenery 1419) at **1255, 175, 0** faces east
(direction 2). Its single-tile base is solid. Keep X 1254, Y 175–176
open for visitors. The altar supports Examine. Blessing and scroll
creation remain future work.

Generate the base terrain under **Recreate the review** first, then run the layout check.

```bash
python3 -B dev/myworld/assets/authoring/world/eastern-island/shrine_hall.py "$out"
```

The script verifies footprints, both approaches, both torii openings
and access to the altar through each door independently. It writes
`shrine.tsv` as a separate layer-0 patch for the bare terrain study.
Each row starts with a family, X and Y. Tile rows carry elevation,
colour, overlay, roof, north wall, east wall and diagonal in stored
map units. Scenery and boundary rows carry a definition ID and direction.
Apply all rows together in one editor command. Keep the door edges free
of static walls so that opening a panel clears the passage.

## Crossings

The [curved bridge](../castle-town/README.md#curved-bridge) fits across
X in direction 2 or 6. The minimum X, Y corners of the water footprints
are **1256, 230**, **1286, 278** and **1292, 321** from north to south.
Each footprint has two adjacent five-tile spans with three level tiles
on both banks. Leave the water underneath the deck.

## Capital layout

This proposal overlays the terrain study without changing an editor save.
From the Core root, generate the standalone interactive map and open
`index.html` in the resulting directory.

```bash
out=$(python3 scripts/workspace-layout.py path reviews capital-layout --mkdir)
python3 -B dev/myworld/assets/authoring/world/eastern-island/capital.py "$out"
```

Optionally append `--check-save "/path/to/project-directory"` to the
second command to compare the planning area with a saved island before
building the town. The check expects the pre-city terrain and no placements
in the proposed area. Changes inside the existing shrine are outside it.

Select **Shrine** to see the eastern approach from the lake, **City**
to compare plots, **Market** to inspect covered counters, or **Harbor** to inspect the port. Toggle the
seven optional businesses and the tile grid. Select a roof for the editor
coordinates of its northwest tile, dimensions and entrance direction.

The full layout reserves 1,589 of 5,100 tiles for building plots, with
1,467 enclosed and 122 in open corners. The core version reserves 1,227.
Striped edges mark covered display counters. The fish seller faces the
port steps, the produce baskets face the square, and the tea house opens
onto a deeper veranda. Recessed doors sit beside the displays. Three
homes have small gardens and the forge has a work yard. The
33 × 22 palace compound occupies the northwest corner. A four-tile avenue
runs between the northern entrance and the two fishing businesses.

The check treats enclosed rooms, displays and trees as solid. It verifies
four-direction access to each counter position, exterior door, the west
bridge and both piers
even with the palace compound closed. It assumes a walkable bridge and
dock decking. Grade or step the approach east of the bridge (up to 18
elevation units per tile) and the harbor descent (up to 16). Recheck
collision, approach grades, interiors and counter access in the editor and
game after construction. Shop policies are in the [market plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#capital-market).

## Capital perimeter

The furnished editor study uses 284 Classic stone Highwall segments
(boundary 7, stored value 8). The north and west sections turn inward
one tile behind the crimson banners and Samurai Sentries. The port wall
runs straight across the southern edge, one full tile clear of the fish
market awning. A wall sharing its corner would raise the roof. The two
port sentries moved from Y 314 to 315 with their fixed roam bounds.
The [sentry roster](capital-samurai.tsv) contains their current positions.

| Opening | Unobstructed tiles | Width |
|---|---|---|
| North | North edges at X 1231–1234, Y 256 | 4 |
| West | East edges at X 1276, Y 280–282 | 3 |
| Port | North edges at X 1232–1234, Y 315 | 3 |

All three openings are gaps in the wall with no door objects. The east
wall follows the east edges at X 1192, Y 255–314 without a break.
The [proposed tunnel](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#dirt-paths-and-landmarks)
is separate, below the surface.

To reconstruct the wall tiles only, run the following from Core against
the **furnished, pre-wall** project. Use the latest editor save for
ongoing work. This command only prints the patch.

```bash
python3 -B dev/myworld/assets/authoring/world/eastern-island/capital_walls.py "$checkpoint"
```

Check the seven expected original values in each row before applying
the replacement values. The 281 tile rows include three corners that
carry both wall directions. Move the two port sentries in the same
undoable edit. Verify that closing the three openings for a path test
isolates the city, then check the open approaches and roof geometry.

## Capital shells

The first construction pass uses the full layout on layer 0. It keeps
the previous shrine save, including the adjusted sake barrel, as its
starting point. This independent study has no live-world placements.

| Landmark | Editor X, Y |
|---|---|
| North road | 1233, 255 |
| Western bridge anchor | 1286, 278 |
| Palace gate | 1258, 279 |
| Market crossroads | 1233, 294 |
| Fish stall porch | 1239, 312 |
| Port approach | 1233, 315 |

The 28 single-story shells use paper walls and sliding panels. Keep red
clay over the palace and most shops. Homes, the forge and workshop use
charcoal ceramic tiles. Cedar shingles distinguish the fish market, rod
seller and storehouse. The five open display corners have woven bamboo
awnings over cobblestone. Run a brick path the full depth of each recess
at the door end. Keep the opposite edge free for a display that turns
the corner. Smart Edge bamboo mats with a continuous weave cover the
palace, homes and tea house. Shops use plain grey stone with brick accents
at the bank, armorer, fish market and sword shop. Use brick in workrooms,
the storehouse and public kitchen. See the [material IDs](../castle-town/README.md#capital-materials). Leave the counters, furnishings, merchants, trees, wall art and
lighting for later passes. The west bridge spans unmodified water. The
two piers use raised wooden bridge flooring above water. Only the short
approaches and pier heights need grading.

To reproduce the editor patch from the **pre-city** study, run from Core
with the same dependencies as the layout review.

```bash
out=$(python3 scripts/workspace-layout.py path reviews capital-shells --mkdir)
python3 -B dev/myworld/assets/authoring/world/eastern-island/capital_shells.py "$out" --check-save "$checkpoint"
```

Set `checkpoint` to the saved project directory first. The generator
checks the base terrain, each door panel separately, exterior access with
all doors closed and access with the palace gate blocked. It writes
`capital.tsv` for the editor. Tile rows contain X, Y, seven new stored
values and seven expected original values in the shrine patch order.
Verify those originals before applying. Scenery and boundary rows carry
X, Y, definition ID and direction. Apply the patch as one undoable edit
and save to a new checkpoint. Do not reapply it on a developed city.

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
X, Y, vertex elevation, base colour and floor overlay. It includes up to
23 tiles of surrounding water within the study grid. The file is an authoring interchange, with no direct
runtime consumer.

Run `python3 -B dev/myworld/assets/authoring/world/eastern-island/terrain.py`
to check all plot corners, water edges, crossing widths, relative area,
latitude and four-neighbour connectivity. This measures terrain before
scenery collision. Recheck paths after placing the town and other props.

## Mystic Arts Institute

The editor checkpoint ending `c15fde6d` opens at the library court at
**1276, 233, 0**. The Institute sits on two
terraces southwest of the original proposal. The former temple plot
east of the shrine switchbacks stays open. The [regional plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#mystic-arts-institute--magic)
covers the ranks, placements and future cave.

| Building | Inclusive X | Inclusive Y | Original corner heights | Floor height |
|---|---|---|---|---|
| Library, 8 × 5 | 1273–1280 | 228–232 | 51–94 | 76 |
| West residence, 4 × 4 | 1279–1282 | 236–239 | 31–60 | 52 |
| East residence, 4 × 4 | 1271–1274 | 236–239 | 40–61 | 52 |

Four scroll shelves face south over two reading tables. The double doors
lead to the stone walk between the jade banners. Both residences open
north toward the library. Keep the 30-tile perimeter and the two clear
columns at X 1271–1272 beside the uphill path open. The path climbs to
the existing cobbles at (1257, 202). A spur leaves the main path at
(1259, 210) and stops on the future return tile at (1261, 210).
The rock face at (1262, 210) remains intact.

To reproduce the layout from the December 31 **pre-build** save ending
`66a4edf6`, set `PROJECT` to that directory. The first command below the
variable assignments draws the plan over the original terrain. The second
generates a patch with the same expected tile values and placement format
as the Ninja settlement. Both read the save without modifying it.

```
out=$(python3 scripts/workspace-layout.py path reviews institute-build --mkdir)
a=dev/myworld/assets/authoring/world/eastern-island
python3 -B "$a/institute.py" "$PROJECT" "$out/plan"
python3 -B "$a/institute_build.py" "$PROJECT" "$out/patch.tsv"
```

Apply the patch once as a single level-zero edit. Verify 72 roof tiles,
24 scenery objects and four sliding door panels. The checks cover the
free interior tiles with doors open and the entire perimeter, path,
thresholds and spur with the doors closed. The court descends eight
height units per tile. The dirt path spans at most 12 units across
the four corners of any one tile.

### Lakeside dining hall

The checkpoint ending `243a75a3` opens on the cross path at **1272, 235, 0**. The
four-tile extension leads to the west sliding door at (1269, 235).
Two tables seat eight on jade cushions. The open aisle runs into
a brick kitchen with a north-facing sunken hearth (1401). Keep both
approach tiles in front of the hearth clear. The cooking interaction
is planned separately.

| Section | Inclusive X | Inclusive Y | Height |
|---|---|---|---|
| Bamboo dining room | 1264–1268 | 232–235 | 52 |
| Brick hearth wing | 1267–1268 | 236–238 | 52 |

Run `python3 -B "$a/institute_dining.py" "$PROJECT" "$out/dining.tsv"`
with the furnished **library** checkpoint ending `c15fde6d` as
`PROJECT`. Apply once as a separate undoable edit. The combined site
has 98 roof tiles, 39 objects and five door panels. Check the full
editor startup view as well as the building footprints.

The [Institute roster](institute-mystics.tsv) adds seven NPCs to this
checkpoint. Each row is a placement label, NPC ID, start X/Y, minimum
X/Y and maximum X/Y, all on level zero. Use the refreshed catalog with
Headmistress Chiyo (939). Leave the library loop, door thresholds and
uphill trail outside all roaming areas.

## Ninja settlement

Continue from the latest hand-edited island save. The original build below
predates the dirt floors, partial mat floors at the four homes and the
southwest fishing access. Replaying it would restore bridge decking in
the lookout and storehouse. Preserve the edited shoreline and use stone,
brick or dirt for future island construction. Keep the woven mats where
placed and avoid both plank variants for land flooring.

The plan and build share a layout on the western mountain shelf. To reproduce
them, set `checkpoint` to the furnished and walled island study **before**
the village edit. Both tools read the original without modifying it.

```bash
out=$(python3 scripts/workspace-layout.py path reviews ninja-village --mkdir)
a=dev/myworld/assets/authoring/world/eastern-island
python3 -B "$a/ninja.py" "$checkpoint" "$out"
python3 -B "$a/ninja_build.py" "$checkpoint" "$out/village.tsv"
```

Open `index.html` for the interactive study or `settlement.svg` for the sheet.
The dotted trail starts at the west end of the capital bridge. It enters
from the southeast and bends behind a bamboo screen. The inset uses the
saved terrain. The enlarged plan shows proposed roofs, fences, trees and
posts with illustrative colors. The hall uses indigo banners.

The sheet covers X 1322–1344, Y 184–204 on level 0 plus adjacent slopes.
`plan.json` records the map coordinates. Footprints extend east (decreasing
X) and south (increasing Y) from the northwest tile. Approaches are the
tiles outside the doors. Fence endpoints follow grid corners.

The check treats roofed footprints, vegetation, suggested sentry posts
and props as obstacles. It checks access to the homes, store, hearth
and ridge with the inner court and yard blocked, then checks the hall
and practice ground with both open. The build checks the painted route with cardinal
steps, then the door thresholds, reachability of every free room tile,
firing lanes and access around the hearth. The crate beside the hearth
moves one tile east to leave the corner accessible.

Apply the TSV as one level-zero edit. Each tile row gives X, Y, the seven
new values and the seven expected old values. Reject mismatches. Placement
rows give family, X, Y, definition ID and direction. Add them by family
with unique IDs. Paper screens replace the wall on a doorway edge. A
bamboo rail occupies an edge and may anchor on either side of it. Do not
duplicate the rail where a wall already meets the fence line.

Keep the original save. Checkpoint to a new project and centre the editor
at (1333, 194, 0). Verify 141 roof tiles, seven door leaves, 207 scenery
placements and no elevation changes. Confirm a reload and one undo/redo
cycle before continuing. The village is editor study content only.

The [village posts](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#village-posts)
list Ren and the twelve hooded clan members in the furnished editor
study. The two [Masters](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#clan-leadership)
occupy the clan hall in a separate undoable edit. Continue from that
save to retain the hand-painted floors and fishing approach.
