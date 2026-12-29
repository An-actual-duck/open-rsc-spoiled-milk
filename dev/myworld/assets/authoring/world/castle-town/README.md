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
| 1404 | Sacred lotus | 1 × 1 | sm_jp_lotus |
| 1405 | Red spider lily | 1 × 1 | sm_jp_spider_lily |
| 1406 | Sakaki | 1 × 1 | sm_jp_sakaki |
| 1407 | Heavenly light mushroom | 1 × 1 | sm_jp_heavenly_light |
| 1408 | Foxfire blossom | 1 × 1 | sm_jp_foxfire |
| 1409 | Moon bamboo | 1 × 1 | sm_jp_moon_bamboo |
| 1410 | Horai jewel tree | 1 × 1 | sm_jp_horai |
| 1411 | Lotus pads | 1 × 1 | sm_jp_lotus_pads |
| 1412 | Sakaki stump | 1 × 1 | sm_jp_sakaki_stump |
| 1413 | Fallen log | 1 × 1 | sm_jp_bare_log |
| 1414 | Cut moon bamboo | 1 × 1 | sm_jp_moon_bamboo_cut |
| 1415 | Depleted Horai jewel tree | 1 × 1 | sm_jp_horai_picked |
| 1416 | Cut short bamboo | 1 × 1 | sm_jp_bamboo_1_cut |
| 1417 | Cut bamboo | 1 × 1 | sm_jp_bamboo_2_cut |
| 1418 | Cut tall bamboo | 1 × 1 | sm_jp_bamboo_3_cut |
| 1419 | Kami altar | 1 × 1 | sm_jp_kami_altar |
| 1420 | Rice plants | 1 × 1 | sm_jp_rice |
| 1421 | Soybean plant | 1 × 1 | sm_jp_soybean |
| 1422 | Wasabi plant | 1 × 1 | sm_jp_wasabi |
| 1423 | Persimmon tree | 1 × 1 | sm_jp_persimmon |
| 1424 | Rice stubble | 1 × 1 | sm_jp_rice_cut |
| 1425 | Picked persimmon tree | 1 × 1 | sm_jp_persimmon_picked |
| 1426 | Display shelf | 1 × 1 | sm_jp_shelf |
| 1427 | Long display shelf | 2 × 1 | sm_jp_long_shelf |
| 1428 | Fresh fish display | 2 × 1 | sm_jp_fish_display |
| 1429 | Fish drying rack | 1 × 1 | sm_jp_drying_rack |
| 1430 | Open crate | 1 × 1 | sm_jp_open_crate |
| 1431 | Small crate | 1 × 1 | sm_jp_small_crate |
| 1432 | Scroll shelf | 2 × 1 | sm_jp_scroll_shelf |
| 1433 | Floor futon | 1 × 2 | sm_jp_floor_futon |
| 1434 | Royal futon | 2 × 2 | sm_jp_royal_futon |

### Market and room furnishings

The six market props come from Model Studio `castle-market` at `e6bc06c`
and the three interior pieces from `castle-rooms` at `e3981ac`. Convert each
approved OBJ with its matching MTL using `scripts/import-native-scenery.py`.
The source key is the mesh name without `sm_jp_`, with hyphens for underscores.

These pieces have solid footprints and an Examine action. Align shelves
with the wall and leave a clear path to the door. Use the indigo futon in
homes and reserve the royal futon for castle bedrooms. Neither grants Rest.
The [scenery list](../../../../../docs/myworld/proposed-work-plans/eastern-island-scenery.md)
covers placement at the fish market and the cooking pit.

### Kami altar

The approved Model Studio model comes from `kami-altar-02/kami-altar`.
Use `scripts/import-native-scenery.py` with the original OBJ and MTL
and the basename `sm_jp_kami_altar`. The native model has 484 vertices
and 422 faces. Its SHA-256 is
`a757d69bd43265b045a021f4d6d632f1363aade71111635372732dda3356251d`.
Keep its only placement at **1255, 175, 0**, facing east (direction 2). The [mountain shrine](../eastern-island/README.md#mountain-shrine-hall)
uses it as solid, examinable scenery. It does not change a player's alignment.

## Placement

Use **Discover New Content** in the Map Editor for existing projects. Search
Scenery by name or ID. The two mat weaves and the roof may appear by number.

| Editor category | Definition ID | Appearance |
| --- | --- | --- |
| Floor | 82, 83 | Original woven bamboo mat, lengthwise and crosswise |
| Floor | 84–99 | Bamboo mat, manual borders |
| Floor | 100–115 | Bamboo mat, Smart Edge |
| Roof | 6 | Red clay tiles |
| Roof | 7 | Charcoal ceramic tiles |
| Roof | 8 | Woven bamboo awning |
| Roof | 9 | Weathered cedar shingles |
| Boundary | 229 | Paper screen wall |
| Boundary | 230 | Single sliding paper door |
| Boundary | 231, 232 | Left and right halves of a double paper door |

The floor and roof columns use editor IDs. Stored map values are one higher. Place doors on straight wall edges. Place the two halves on
adjacent edges with matching orientation. Each leaf opens individually and
returns after three seconds. There is no sliding animation.

The wall and sliding panels (229–232) use textures 88–91. Author the
artwork upright. The castle town importer turns it clockwise for both
native caches because wall U increases upward. Place 231 at the lower
coordinate along the wall and 232 at the next coordinate so both pulls
meet in the middle.

### Capital materials

The procedural recipes in `scripts/install-capital-roofs.py` compile 64 × 64
materials directly into custom textures 92–94 and classic sprites 4137–4139.
Use `--check` to compare every entry without writing. The three new roofs
append to the shared roof catalog. The original red roof stays at 6.
Use bamboo on the projecting row above a counter. Its rise is 32, half the
main roof rise. The town uses grey floor 4 and brick 29 indoors, cobblestone
28 on streets, and Smart Edge bamboo for the shrine, palace and homes.
These numbers are zero-based editor IDs.

### Bamboo flooring

Choose **Floors → Walkable → Bamboo mat → Smart Edge**. Paint adjoining
squares to join them. Erasing, repainting or switching a square to manual
closes the binding on each newly exposed Smart edge. Only other Smart
mats of the same material join. Diagonals have no effect. Manual borders
and the two original mats stay exactly as placed.

Stored values 85–100 and 101–116 encode the same masks in manual and
Smart mode. Add 1 for north, 2 for east (decreasing world X), 4 for south
and 8 for west. The editor discovers each family from TileDef.getEdgeVariant.
Both modes share textures 95–110 and classic sprites 4140–4155. Verify
the reed pattern and bindings with `python3 scripts/install-bamboo-floors.py --check`.
The archives retain the original mats so existing projects need no migration.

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

### Regional plants

These seven entries use **Examine** only. They are reserved as future
ingredient sources. No recipes, tool requirements or collection rates are
assigned. Keep the plants separate from any eventual Tengu fan equipment.

| ID | Placement | Possible future ingredient |
| --- | --- | --- |
| 1404 | Sacred lotus on level pond water near temples | Lotus petals |
| 1405 | Red spider lilies beside graves and old paths | Spider lily |
| 1406 | Sakaki along shrine boundaries | Sakaki branch |
| 1407 | Heavenly light mushrooms in damp woods | Mushroom cap |
| 1408 | Foxfire blossoms near kitsune | Foxfire blossom |
| 1409 | Moon bamboo in small groves | Moon bamboo shoot |
| 1410 | Horai jewel tree in a secluded garden | Jewel fruit |

Sakaki, moon bamboo and the jewel tree block their centre tile. Allow about a
tile of clearance around the jewel tree for its canopy. The other entries
preserve the underlying terrain collision, so the lotus never opens a path
across water. The mushrooms include their own fallen wood. Both the mushrooms
and the foxfire use bright materials without a particle or lighting effect.

The local Model Studio recipe at 27aafd7 in recipes/castle_town/flora.py
uses templates/castle-flora.json. Build using the regional flora instructions
there. Convert each reviewed OBJ with scripts/import-native-scenery.py and
the corresponding mesh name above. These entries follow the original 28
castle town models. Keep the earlier candidate package intact.

| Source folder | Native OB3 SHA-256 |
| --- | --- |
| lotus | `cee344a1ea6af536ddef1d6e8fcbab46e7154c7ca27b281130e6387ac3d0b8ba` |
| spider-lily | `4c025903af7b910eec8e0056049094b46491462db6aab692f53c4ada568bfa26` |
| sakaki | `419ba49a5f39a20221e0e3762b3994acef2fe07c694713d312a91c8cde15adca` |
| heavenly-light | `78887e1a70a1460f9a026ba613b3e52ae158fae787b214f71951d3a048184d52` |
| foxfire | `be2338749d980a739331bebb07c889c0a9eba87462e5cb62359d0b599e228579` |
| moon-bamboo | `1457f90f2e441cdbee5f4c962277751b2ec504514fbb0b0380e300b0933101f1` |
| horai | `34efc6da5227c0da4a4d779faea3a493b6546b99dfa5237a51e48932c5703def` |


### Depleted plants

Use the growing ID when planting a resource. Both states are available as
scenery for map building. Harvesting.depletedSceneryId selects the matching
model before the usual produce rules. The swap keeps the same direction,
footprint and collision. These mappings do not enable gathering. Items,
tools, rates, XP and ingredient uses are still undecided.

| Growing scenery | Depleted ID | What remains |
| --- | --- | --- |
| 1404 Sacred lotus | 1411 | All four floating pads |
| 1405 Red spider lily, 1408 Foxfire blossom | 1270 | Damaged Ground |
| 1406 Sakaki | 1412 | Six clipped shoots at the original root |
| 1407 Heavenly light mushroom | 1413 | The original fallen log |
| 1409 Moon bamboo | 1414 | Hollow silver stalks |
| 1410 Horai jewel tree | 1415 | The whole tree without the fruit and stems |
| 1380 Short bamboo, 1381 Bamboo, 1382 Tall bamboo | 1416, 1417, 1418 respectively | Cut stalks matching each clump |
| 1385 Iris, 1386 Camellia, 1387 White bell flowers | 1270 | Damaged Ground |

Iris, camellia and white bell flowers are planned as common ingredients.
Ordinary bamboo can use the matching cut forms if chopping is enabled later.

The eight additional models come from Model Studio recipe commit 482949f,
`recipes/castle_town/depleted.py` and `templates/castle-flora-depleted.json`.
Use the same native conversion process as the growing plants.

| Source folder | Native OB3 SHA-256 |
| --- | --- |
| lotus-pads | `2938a41a9d8abc665e14afef057aa01bd7fa14f99a4c0e7c790d3f13c3fffc9c` |
| sakaki-stump | `ebdd7bf4acb13a0f54f6f3b3d4040febd5780e9038c8fa87476a0472486e94e3` |
| bare-log | `9dc8490cda73666bc6a8b9269b37f1c0787c825074afd731cd812126c20e1a34` |
| moon-bamboo-cut | `b9574587d404d49fe223b90d01936c596cbc268e26b48c587f42b2568cb5e782` |
| horai-picked | `14e4f834df4cb8c10c36ad588f4a5128eb65089694ee54f350e64453f587bfb1` |
| bamboo-1-cut | `44901e3d116b5c9406a1a43b36da1fd2370f00b476991afd3dabfca599d0c8de` |
| bamboo-2-cut | `2e284e950a62b5f138acf5a4178eaa8985d0eb758d145624ad6812f5dff4b932` |
| bamboo-3-cut | `f1bcb4d16f2f3bd18e6c0d2a9cd3a131dd055fd3513857c82757c037da759748` |


### Regional crops

| Growing scenery | Item | Depleted scenery |
| --- | --- | --- |
| 1420 Rice plants | 3648 Rice | 1424 Rice stubble |
| 1421 Soybean plant | 3649 Soybeans | 1270 Damaged Ground |
| 1422 Wasabi plant | 3650 Wasabi | 1270 Damaged Ground |
| 1423 Persimmon tree | 3651 Persimmon | 1425 Picked persimmon tree |

Use the growing scenery IDs in the editor. All four plants have matching
depleted collision. Only the tree blocks its tile. Place rice and wasabi
on walkable banks until harvesting reach from shore has been tested.
The four ingredients are nonstackable, tradable and noteable. Their base
price is zero pending balance. Gathering and cooking are still pending.

The six original models are from Model Studio project `region-crops-03`.
Use `scripts/import-native-scenery.py` with the matching OBJ and MTL.

| Mesh | Native SHA-256 |
| --- | --- |
| sm_jp_rice | `35e735ac8ddc28bff3fc4bc3507897c1c4bae34bee8afc66c11db54f259fb48a` |
| sm_jp_soybean | `f1714a73a42e2db873b08b26e42403cc0e230a085a9f8ff90c075395793d0abc` |
| sm_jp_wasabi | `6534ad278e31be77b5eecd2cf638d7e26f20119fef0a7368f2f4e2f94002b7e5` |
| sm_jp_persimmon | `36ef7cbe97d35756767626b70c1e858f08317adfd3559a3d61c694e782e13c49` |
| sm_jp_rice_cut | `2554732e3d4548d05ae74d291fe8ca5cf8835b63238b85129a5cdc9e19399fbf` |
| sm_jp_persimmon_picked | `bb1a7d42cc76c986381ccc109fb7c2ec29319af96a288ce96e469aac7aed894c` |
