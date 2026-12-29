# Eastern island citizen fitting

Idle and walking poses for all eight views. Use the same clothing on a Classic humanoid NPC
and a player. Each piece has a transparent native 64 × 102 frame at offset
(0, 0). The fitting uses temporary appearance IDs only. Combat and
game item registration remain open.

| Appearance slot | Frame | Coverage |
| --- | --- | --- |
| 6 | kosode-*/NN.png | Crossed lapels, short sleeves, tied obi |
| 7 | wrap/NN.png | Lower wrap and dark gaiters |
| 9 | sandals/NN.png | Tabi and woven sandals |

The hair, head, neck equipment, gloves and weapon slots stay free. The
wrap closes left over right. Keep that overlap and the side knot on the
wearer's left hip consistent when preparing the reverse angles. Use short
sleeves with ordinary lowered hands. Reserve the raised arms, hanging
sleeves and court cap for the sorcerer's Sokutai.

CitizenArt draws the three components. Grey is the primary cloth dye.
The NPC renderer supplies no blue mask, so the obi uses fixed inks baked
from a second palette at export. Each variant shares the same cut. The
wrap and sandals are shared across all dyes. The fitting harness adapts the existing
samurai fitting at 1b8182e44 and compares the two actual client draw paths
for all eight directions, eight combinations, both bodies, four dyes and
five skin tones for each of the three poses. Do not register these
partial sets for gameplay.

Use frames 00, 03, 06, 09 and 12 for front through back. Set hasF on the
top and wrap to use 18, 21 and 24 before mirroring the left views. The
reversed lapels, wrap fold and tied end keep their anatomical placement.
Sandals mirror the standard five views.

CitizenWalk supplies the two extra poses per heading. Add 1 to the base
for the passing pose and 2 for the opposite contact. The Classic renderer
plays 0 → 1 → 2 → 1 while walking and uses 0 while stationary. Retain
the original offsets even in the side view where the two feet overlap.
The top has openings for both player builds wherever the wrist crosses
the sash. The wrap ends above the sandal straps because slot 7 draws over
slot 9. The fitting checks all 7,680 combinations plus the fourth beat.

Use index.html for side-by-side playback and frame inspection.
The three directions-3x sheets show clockwise lineups in all four colors. The left views in the
viewer come directly from the client, including the reverse slots.

From the worker root with the usual desktop client dependencies installed,
run the following headless build. The resulting index.html switches between
actual player renders of each combination. Only the three equipment layers
belong on the actor. The fitting sheet is for review only.

```bash
src=dev/myworld/assets/authoring/equipment/citizen
out="$(python3 scripts/workspace-layout.py path art citizen-outfit --mkdir)"
classes="$(mktemp -d "$out/classes.XXXXXX")"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$src"/*.java
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Xmx1200m -cp "$cp" orsc.CitizenFitting "$out"
cp "$src/index.html" "$out/"
```
