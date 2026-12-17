# Snow machine

Scenery 1375 occupies one solid tile, with WalkTo and Examine. The editor uses the static mesh. The client adds a powder jet and drifting snow at the model's mouth using the scenery orientation and terrain height. This effect has no collision, picking, map painting or gameplay behavior.

The owner approved the original Model Studio project `snow-machine-003` for Core on December 17, 2026. The editable source and reference renders are retained in that project's local folder. Model Studio recipe commit dd3d5a6e9ffdb6a135959f42200138e6a5d000a7 uses Z up with 128 native units per tile and a ground-centred pivot. The Core converter `scripts/import-native-scenery.py` maps (x,y,z) to (x,-z,y). The muzzle centre is (0,-140,-32) in native coordinates with a 3:4 rise toward negative Z.

| Record | SHA-256 |
| --- | --- |
| snow-machine.obj | 8d021ef28bd37a04cb57c7d0ce4a46363d48122118ecd068560f2aa9e10ca8da |
| snow-machine.mtl | ba538fa884706e3b864ac0d7d12c7270600d9591098dcdaddc9307bac13ce614 |
| sm_snow_machine.ob3 | 0a8e6170845f046af3909e645118d0e7ddcbefdec479db7840a9bcba350ce3ca |
