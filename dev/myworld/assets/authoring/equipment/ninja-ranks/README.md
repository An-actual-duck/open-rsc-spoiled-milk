# Ninja ranks

The three [village ranks](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#mountain-village--ranged)
use the five approved Classic equipment layers from outfit revision
`dcf9144990018206c978631cda0187af2ea7a876`. Use the neutral NPC hood.
For the tunic, preserve the cloth shading and convert only the original
player sash dye to the NPC tint channel. All three ranks reuse the same
27 tunic frames, including the reverse walk poses. The other four layers
use 18 frames each. The standard combat frames occupy 15–17.

Slot 4 uses the existing held dart (1240), knife (1229) or shuriken (1214).
The hood, trousers, wraps and boots share IDs 1457–1460. Slot 6 selects
tunic 1461, 1462 or 1463 for white, indigo or green. All IDs here are
zero-based NPC animation indices. Player equipment remains independent.

Run `bash dev/myworld/assets/authoring/equipment/ninja-ranks/build.sh`
from the repository root with Java, Node.js, FFmpeg and client dependencies
available. It checks the 99 runtime frames and renders the registered NPCs
through the client. Pass `--install` only to regenerate the numbered PNGs.
The front lineup, all 90 poses and a browser review are written under
`output/art/ninja-ranks/`. Run `python3 tests/myworld/test-canonical-npc-combat.py`
after building the server for the projectile and combat checks.

Ren (933) uses the Raider’s indigo tunic and the same boots, wraps and
trousers. His hair is visible and both hands are empty. The render check
also writes his eight directions and three poses per direction to
`ren.png` in the same output directory.

Master Daichi (934) and Master Kaori (935) share tunic 1464 with a
deep crimson sash. Both use uncovered Classic heads, empty hands and
the existing Ninja trousers, wraps and boots. The client check renders
all 48 standing and walking poses to `masters.png`. Select Clan Masters
in the browser review to compare the two leaders.
