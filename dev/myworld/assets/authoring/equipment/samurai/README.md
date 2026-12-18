# Samurai armor fitting

This is original Classic-scale outfit artwork for the proposed city guard.
The five transparent layers work with the existing humanoid. The base head,
body and legs occupy slots 0–2. Slot 4 holds the existing two-handed sword.
The first preview uses steel. No game IDs, rank colors or spawns are assigned.

| Slot | Folder | Coverage |
| --- | --- | --- |
| 5 | kabuto | Ribbed helmet, gold crest, neck guard and mask with open eyes |
| 6 | cuirass | Lamellar shoulders, chest plate, back ties and waist belt |
| 7 | tassets | Split skirt and trousers |
| 8 | bracers | Plated sleeves and wrist guards with exposed grip |
| 9 | greaves | Lower leg plates and boots |

[armor.mjs](armor.mjs) draws the layers at native size. Gray pixels accept the
primary armor tint on both renderer paths. The initial lacquer uses #94ACBE.
The brass, lacing, edging and undercloth keep fixed colors. Use the same PNGs
for NPCs and players. This design needs no secondary dye or reverse-only art.

## Registration

Use zero offsets and enable combat on all pieces. Set the frame and sprite
bounds to match each canvas. The five 64 × 102 walk groups begin at 00, 03,
06, 09 and 12 in screen order from front through right to back. The client
mirrors the diagonals and profile for the other three views. Preserve the
center at x 32 and the native foot positions. The eye slit follows the
original face, and the skirt panels move with the thighs.

The 84 × 102 attack poses occupy 15–17. Their origin is the stock attack
canvas before the world anchor shift. The near hand swings the greatsword
forward, the leading foot stays down and the rear heel moves in. Mirror
through the regular combat renderer. Preview padding shows the entire blade.
It has no effect on exported dimensions.

[SamuraiFitting.java](SamuraiFitting.java) and [preview.html](preview.html)
adapt the ninja fitting room at `dcf914499`. They use the current client's
player and NPC draw routines with temporary definitions. The NPC guard and
two player bodies have independent previews. Classic applies extra hand
offsets to mirrored player swords. Use the NPC guard view to judge the city
guard. Removing armor allows direct comparison with the underlying actor.

## Rebuild

Run from the repository root with JDK 21, Node.js, FFmpeg and the desktop
client dependencies available.

```sh
set -e
dest="$(python3 scripts/workspace-layout.py path art samurai-outfit --mkdir)"
src=dev/myworld/assets/authoring/equipment/samurai
classes="$(mktemp -d "$dest/classes.XXXXXX")"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$src/SamuraiFitting.java"
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Dbases=true -cp "$cp" orsc.SamuraiFitting "$dest"
node "$src/armor.mjs" "$dest"
java -Djava.awt.headless=true -Xmx1g -cp "$cp" orsc.SamuraiFitting "$dest"
firefox "$dest/index.html"
```

The first pass measures the native body layers. The final pass verifies
30 poses across three models, five skin tones, three weapon choices and
32 equipment combinations. The page plays walk offsets 0 → 1 → 2 → 1 at
200 ms per beat. Combat uses a 640 ms review pause in guard followed by the
client's 60 ms windup, 160 ms strike and 140 ms return. Space pauses playback.
The triangle buttons step through poses and arrow keys turn the actor.
