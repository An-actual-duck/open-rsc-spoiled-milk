# Ninja outfit · standing, walking and shuriken combat

The approved front fit is preserved at `5fbe9a53e`. Use the same five pieces on
the Classic player and on humanoid NPCs. Keep the base head, shirt and pants in
slots 0–2. Never assign the composed preview as an NPC skin.

| Player appearance slot | Piece | Registration |
|---|---|---|
| 5 | Hood and veil | Eye slit exposes the base face. Ties originate at the back. |
| 6 | Tunic | Wrap front with a knotted sash on the wearer's left hip. |
| 7 | Trousers | Gather above the shin wraps. Classic draws this over slot 9. |
| 8 | Forearm wraps | Open fingers expose the player’s hands. |
| 9 | Tabi boots | Split toes and upper bindings for use with other trousers. |

[front.mjs](front.mjs) supplies the palette, original front and equipment
exporter. [idle.mjs](idle.mjs) draws the remaining standing views.
[walk.mjs](walk.mjs) fits the two strides to the original player limbs and
animates the headband ties and sash. For movement, each piece is
transparent on a native 64 × 102 canvas, centered at x 32 with no offsets.
The front soles end at y 100 and 96. Preserve the native foot positions
as the view turns. The headband and sash share the secondary dye. Jacket
and trousers use the primary dye. Dark bindings bypass both. Hands, eyes
and skin come from the player. Weapons remain independent of clothing.

## Direction and frame contract

| Screen view | Base frame | Tunic frame before client flip |
|---|---:|---:|
| Front | 00 | 00 |
| Front right | 03 | 03 |
| Right | 06 | 06 |
| Back right | 09 | 09 |
| Back | 12 | 12 |
| Back left | 09 mirrored | 24 mirrored |
| Left | 06 mirrored | 21 mirrored |
| Front left | 03 mirrored | 18 mirrored |

Each base frame is the approved standing pose. Add 1 and 2 for the two walk
frames, including on reverse tunics. The player cycles through offsets
0 → 1 → 2 → 1. The combat frames occupy 15–17.

Use the extra reverse slots (`hasF`) for the tunic so the crossed lapels and
sash stay on the proper side. The other four pieces share mirrored frames.
The original client already changes the apparent weapon hand on the mirrored
diagonals and hides most of the weapon facing left. Compare the same held item
with the outfit removed. Do not move clothing to compensate for that behavior.

## Shuriken combat

[combat.mjs](combat.mjs) fits the same five clothing layers to the standard
Classic humanoid melee poses. Keep the silver `heldshuriken` animation in the
main hand at slot 4. Use the family lookup for the player and its zero-based
animation index on the NPC. The weapon is never painted into a sleeve.

Register frames 15–17 at **84 × 102** with zero offsets and enable `hasA`.
Set both the frame and sprite bound width to 84, as in the client's
`loadDirectionalThrownSprite`. The client centers this wider canvas on the
64-pixel walk frame and mirrors the right profile for leftward combat.
The right forearm crosses the body in guard, the hand extends through the
strike, and the forward foot holds its ground as the rear heel rises. The
headband trails the lunge. The left hip knot stays on the far side.

Use the normal five folders for player equipment. For the single-tint NPC
renderer substitute `npc/hood` and `npc/tunic`, exported from the same
masters with neutral trim. This avoids exposing the player's blue dye key.
The offline renderer compares NPC and player pixels on all 24 movement
and six combat poses with the silver shuriken equipped.

## Build the offline fitting room

From the repository root with JDK 21, Node.js, FFmpeg and PC_Client
dependencies available, run the following in a shell.

```sh
set -e
dest="$(python3 scripts/workspace-layout.py path art ninja-outfit/combat --mkdir)"
src=dev/myworld/assets/authoring/equipment/ninja
classes="$(mktemp -d "$dest/classes.XXXXXX")"
cp="PC_Client/lib/*:PC_Client/lib/lwjgl/*"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources.list"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources.list" "$src/NinjaFitting.java"
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Dbases=true -cp "$classes:$cp:Client_Base/src" orsc.NinjaFitting "$dest"
node "$src/front.mjs" "$dest"
java -Djava.awt.headless=true -cp "$classes:$cp:Client_Base/src" orsc.NinjaFitting "$dest"
firefox "$dest/index.html"
```

[NinjaFitting.java](NinjaFitting.java) first measures coverage on the stock
player layers. The second run registers the five independent PNG families under
temporary appearance IDs, then calls the client’s `drawPlayer` for each
direction, both stock bodies, all five standard skin tones, three weapon
choices and all 32 gear combinations. The page switches between those renders.
A second pass tags visible cloth pixels for interactive dye trials.

The page opens in guard with the shuriken equipped. The attack preview
uses the standard 60 ms windup, 160 ms strike and 140 ms recovery from
`ORSCharacter.attackFrame`. The 640 ms guard hold is a preview pause.
Walking plays at 200 ms per beat. Space toggles playback, the arrow keys
change views, and the frame buttons pause and step through the cycle.

All definitions are temporary and local to the fitting room. No live items
or NPCs are assigned. Check alternate hairstyles, facial hair and inventory
equip actions before making this player equipment available in game.
