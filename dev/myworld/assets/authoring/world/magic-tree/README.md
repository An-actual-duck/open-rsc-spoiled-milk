# Magic tree

Scenery 310 uses the client model `sm_magictree.ob3`. Its canopy, root sockets and leaf pattern come from Core's ordinary `tree.ob3` and material 8. The owner's reference informed the trunk curve and star glints. The new geometry, bark colour and foliage palette are specified in `scripts/install-magic-tree.py`. The installer appends both models and material 84 (native sprite 4129) to the existing client archives. It preserves the historical magic tree, fountain animation and ordinary tree. The standing tree retains its original server definition, footprint and placements. Depleting tree 310 now produces stump 1374 (`sm_magic_stump.ob3`) using the same root mesh and first trunk section, capped at 65 native units. The existing log yield and respawn timer are unchanged. The server's `IceCrystalTreeFixture` covers harvest and regrowth for both trees.

The editor reads the static model and material after content discovery. The game renders brief stars on the canopy and drifting motes below it during scenery animation. Each tree has its own phase based on absolute tile coordinates. The sprites have no pick targets and use a shared frame budget.

Run from the Core checkout to verify the assets and native scene projection.

```sh
python3 -B scripts/install-magic-tree.py --check
python3 -B tests/myworld/test-native-scenery-import.py
./scripts/build-client.sh
out=$(python3 scripts/workspace-layout.py path tests magic-tree --mkdir)
javac -cp Client_Base/Open_RSC_Client.jar -d "$out" tests/myworld/MagicTreeFixture.java
java -Djava.awt.headless=true -cp "$out:Client_Base/Open_RSC_Client.jar" orsc.graphics.three.MagicTreeFixture
```
