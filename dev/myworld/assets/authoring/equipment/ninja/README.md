# Ninja outfit · player fitting room

The original front concept is preserved at `a0f9688d2`. The current study uses
five original wearable layers on the actual Classic player. The Ninja NPC and
a player should use the same equipment artwork. Keep the base human head,
shirt and pants in slots 0–2. Never assign the composed preview as an NPC skin.

| Player appearance slot | Piece | Registration |
|---|---|---|
| 5 | Hood and veil | Eye slit exposes the base head. The ties hang to screen left. |
| 6 | Tunic | Wrap front with a knotted sash on the wearer's left hip. |
| 7 | Trousers | Gather above the shin wraps. Classic draws this over slot 9. |
| 8 | Forearm wraps | Open fingers expose the player's hands. |
| 9 | Tabi boots | Split toes and upper bindings for use with other trousers. |

The headband and sash share a secondary dye. The tunic and trousers use the
primary dye. Dark fabric bypasses both. Each independent indexed drawing in
[front.mjs](front.mjs) exports a transparent 64 × 102 frame with no offsets.
The player faces the viewer, centered at x 32. The nearer foot ends at y 100,
the farther at y 96. The [original grip reference](../held-shuriken/grips.json)
places the main hand at screen left near (17,61). No weapon or skin is painted
into a clothing layer.

## Build the offline preview

Run from the repository root with JDK 21, Node.js, FFmpeg and PC_Client
dependencies available. Use a new output directory for a clean compilation.

```sh
set -e
dest="$(python3 scripts/workspace-layout.py path art ninja-outfit --mkdir)"
src=dev/myworld/assets/authoring/equipment/ninja
node "$src/front.mjs" "$dest"
classes="$(mktemp -d "$dest/classes.XXXXXX")"
cp="PC_Client/lib/*:PC_Client/lib/lwjgl/*"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources.list"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources.list" "$src/NinjaFitting.java"
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -cp "$classes:$cp:Client_Base/src" orsc.NinjaFitting "$dest"
firefox "$dest/index.html"
```

[NinjaFitting.java](NinjaFitting.java) registers temporary appearance IDs in an
isolated desktop client process, loads each equipment PNG through the client
loader and calls `mudclient.drawPlayer`. It checks all 32 outfit combinations
on two stock bodies, five skin tones and three weapon choices. The standalone
page selects the resulting renders and uses a second color-coded pass for the
interactive dye preview. Color choices are illustrative.

Only the front standing frame is ready for inspection. No live item IDs or
inventory actions are assigned. Before enabling game use, fit the remaining
headings, walk and combat poses, check alternate hairstyles and facial hair,
and test the five items using actual equip and unequip actions.
