# Castle town scenery

Owner-approved original Model Studio set, recipe commit a0d03c1. The editable local
masters are retained in Model Studio. Run `python3 scripts/install-castle-town.py
/path/to/candidates.zip --check` to compare the signed-off package (SHA-256
pinned in the script) against native OB3 geometry and both sprite archives.

| Scenery | Name | Tiles at direction 0 | Mesh |
| --- | --- | --- | --- |
| 1376 | Curved bridge | 2 × 5 | sm_jp_bridge |
| 1377 | Torii gate | 4 × 1 | sm_jp_torii |
| 1378 | Bamboo fence | 1 × 1 | sm_jp_fence |
| 1379 | Courtyard wall | 1 × 1 | sm_jp_courtyard |
| 1380 | Short bamboo | 1 × 1 | sm_jp_bamboo_1 |
| 1381 | Bamboo | 1 × 1 | sm_jp_bamboo_2 |
| 1382 | Tall bamboo | 1 × 1 | sm_jp_bamboo_3 |
| 1383 | Flowering cherry | 1 × 1 | sm_jp_cherry_small |
| 1384 | Cherry blossom tree | 1 × 1 | sm_jp_cherry_large |
| 1385 | Iris | 1 × 1 | sm_jp_iris |
| 1386 | Camellia | 1 × 1 | sm_jp_camellia |
| 1387 | White bell flowers | 1 × 1 | sm_jp_white_bell |
| 1388 | Red oni mask | 1 × 1 | sm_jp_oni |
| 1389 | Blue oni mask | 1 × 1 | sm_jp_blue_oni |
| 1390 | Tengu mask | 1 × 1 | sm_jp_tengu |
| 1391 | Indigo clan banner | 1 × 1 | sm_jp_banner_indigo |
| 1392 | Crimson clan banner | 1 × 1 | sm_jp_banner_burgundy |
| 1393 | Jade clan banner | 1 × 1 | sm_jp_banner_petrol |
| 1394 | Stone lantern | 1 × 1 | sm_jp_stone_lamp |
| 1395 | Paper lantern | 1 × 1 | sm_jp_paper_lamp |
| 1396 | Hanging scroll | 1 × 1 | sm_jp_scroll |
| 1397 | Low table | 2 × 1 | sm_jp_table |
| 1398 | Indigo floor cushion | 1 × 1 | sm_jp_cushion_indigo |
| 1399 | Crimson floor cushion | 1 × 1 | sm_jp_cushion_burgundy |
| 1400 | Jade floor cushion | 1 × 1 | sm_jp_cushion_petrol |
| 1401 | Sunken hearth | 2 × 2 | sm_jp_hearth |
| 1402 | Sake barrel | 1 × 1 | sm_jp_sake |
| 1403 | Waterwheel | 3 × 2 | sm_jp_wheel |

## Placement

Use **Discover New Content** in the Map Editor for existing projects. Search
Scenery by name or ID. The two mat weaves and the roof may appear by number.

| Editor category | Definition ID | Appearance |
| --- | --- | --- |
| Floor | 82, 83 | Woven bamboo mat, lengthwise and crosswise |
| Roof | 6 | Red clay tiles |
| Boundary | 229 | Paper screen wall |
| Boundary | 230 | Single sliding paper door |
| Boundary | 231, 232 | Left and right halves of a double paper door |

The floor and roof columns use editor IDs. Their stored map values are 83, 84
and 7 respectively. Place doors on straight wall edges. Place the two halves on
adjacent edges with matching orientation. Each leaf opens individually and
returns after three seconds. There is no sliding animation.

### Curved bridge

1. Prepare level approaches at both ends with two clear tiles across. Keep
   the banks at the same height as the base of the model. Use ordinary water
   under the span and leave the existing water tiles in place.
2. Place scenery **1376** once. Directions 0 and 4 span five tiles along Y
   with two lanes across X. Directions 2 and 6 span five along X with two
   lanes across Y. Only these four directions support traversal.
3. Keep both ends open. The railings block the long edges. The game treats
   clicks on the deck as **Walk here** and follows the arch. Removing the
   model leaves the original terrain and its water collision intact.

This is a fixed span. It does not paint water, require bridge floor tiles,
or provide a crossing over lava or other impassable ground.

### Other scenery

- The torii gate has solid end posts and two open tiles between them.
  Use the same four cardinal rotations as the bridge.
- Rotate the bamboo fence or courtyard wall to line up its blocking edge
  with the desired tile boundary. Direction 0 uses the negative X edge.
- Place masks, scrolls and paper lanterns on the tile beside a wall and
  rotate their backs towards it. They leave the tile walkable.
- Flowers and cushions are walkable. Trees, bamboo, furniture, freestanding
  lanterns and banners occupy their footprints. The waterwheel is one static
  model. Trees and bamboo have no harvesting action yet.

After building the Core client and server, run
`tests/myworld/test-castle-town.sh` to verify model registration, deck
height, click targets, pathing, collision and removal.
