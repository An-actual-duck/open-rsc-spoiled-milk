# Mountain plants

Original Model Studio recipes at a2bff9e7985ceca2520f4f252a6af20e3e10ba2f. Approved one-tile models, variant 02. Flat OBJ conversion through scripts/import-native-scenery.py. The Winter Ivy source is the flat mesh.

| Model | Source OBJ SHA256 | Native OB3 SHA256 |
|---|---|---|
| sm_snowcap_mushroom | 90424c2763aec2c4f3aa2512f6d1ffc61870d6d3be82702461b9254b99141536 | afa82b3a9459b0d7a900a49844b86d56febc1a0de978e0cecbc49e7deaf1f62d |
| drape_winter_ivy | 38c256e77363089a957c5bcf84f5ed00d466be2e2effc1faa4f626dc1aeb290d | e58f0acc8692ac90c0d6da59b99cce87ea89c062586102deaa0594c1c3eafaae |
| sm_crystalline_rose | db3f3ee8e55def24a412697c3c25030eaf0c368d79f1936ef10d4d5a314f05db | e0a31f877d61dde668b119c11a039480f67103cf9c76a0c78a1be6d35ca0c9a3 |

One-tile models prefixed with `drape_` follow the ground after rotation in
the client and Toolkit. Author in a flat 128-unit tile, leaving a small positive
clearance above the surface. Keep vertices within 64 units of the center for
all rotations. Only placement copies change. Scenery IDs and saves stay stable.

## Snowy Winter Ivy, three runners

Model Studio recipe f15a1800975ab4cd55d0c378edbf6a6142305f48, winter-ivy.obj
SHA256 da2cdb25c71d8f6b2ed4f4c09897aaaf2f4b4be73352254bde244e7b82f183b5.
Native drape_repeat_ivy.ob3 SHA256
7295c57f3721203f57ee65286d565a8e93394e70cf55d0fc0fc98baf38b9ebf8.
This replaces the selector for scenery 1371. The prior archive entry remains intact.

Use the drape_repeat_ prefix for one-tile, flat-color repeating ground cover.
Opposite edges of the 128-unit square must have matching runner positions and
heights. The two terrain triangles unfold along their common diagonal, receive
the same pattern at native scale, then clip to the tile after rotation.
Repetition stays within one placement. Neighboring placements with different
slopes or rotations have independent pattern origins. No extra harvest nodes.
