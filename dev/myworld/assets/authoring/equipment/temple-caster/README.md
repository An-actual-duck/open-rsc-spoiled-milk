# Temple caster fitting

Original Classic-scale outfit for the proposed magic faction. The design
takes its round collar, flowing sleeves, belted robe, pale trousers and
trailing court cap from the [Costume Museum's winter courtier](https://www.iz2.or.jp/english/fukusyoku/kosode/11.htm).
The short train, indigo dye, jade and gold emblems and cuff lining are
fantasy adaptations for a moving character. No reference imagery is bundled.

The editable master is [robes.mjs](robes.mjs). The drawing helpers, Classic
layer measurements and offline fitting page build on the samurai fitting
tools at `1b8182e44`. No other branch is needed to generate the outfit.
The five transparent layers fit over the unmodified Classic head, torso
and legs. The weapon slots are free. Justin approved the outfit on December 18, 2026.
The fitting adds no live definitions, rank names, spell effects or equipment stats.

This NPC is a magic user. The attack preview shows the standard combat fit.
Once the spells are chosen, revisit the hand gestures and sleeve movement
for any dedicated casting animations. See the [region plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md).

| Output | Classic slot | Contents |
|---|---|---|
| cap | 5 head | Black court cap, pin and trailing ribbon |
| robe | 6 body | Outer robe, belt, pendant and short train |
| hakama | 7 legs | Pleated trousers |
| sleeves | 8 gloves | Full drape, wrist openings and raised hands |
| shoes | 9 boots | Dark court shoes |

The sleeve construction follows Justin's marked December 18 reference.
Both arms bend forward, with the openings beside the belt and a continuous
fold to each low corner. The hem swings with the stride while the shoulders
stay anchored. The sleeve layer covers the default hands and uses the
Classic secondary skin mask for the new hands. From the front, both hands
show. In profile only the nearer hand shows, and both disappear behind the
cloth in rear views. The combat sleeve follows the outstretched wrist.
The striking fist keeps an 8 × 8 extent and 52 skin pixels in all three
combat frames. Open `index.html#attack` to start on the attack loop.

Equip the draped sleeves along with the robe to get this stance. Removing
them restores the base arms. A weapon positioned for the stock hands would
need a separate fitting for the raised grip.

Each layer has 18 full-canvas PNGs with zero offsets. Slots 00–14 use
64 × 102 pixels in five groups of three from front through right profile
to back. The client mirrors the opposite facings. Slots 15–17 use 84 × 102
for guard, windup and strike in the standard combat stance. Keep the
grayscale cloth ramp intact for Classic's dye pass. The fitting page
starts at `#8865ce`. All other colors stay fixed. The 96-pixel preview
stage leaves room for the client's combat pivot shift.

## Rebuild

Run from the repository root with JDK 21, Node.js, FFmpeg and the desktop
client dependencies available.

```sh
set -e
dest="$(python3 scripts/workspace-layout.py path art temple-caster --mkdir)"
src=dev/myworld/assets/authoring/equipment/temple-caster
classes="$(mktemp -d "$dest/classes.XXXXXX")"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$src/TempleFitting.java"
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Dbases=true -cp "$cp" orsc.TempleFitting "$dest"
node "$src/robes.mjs" "$dest"
java -Djava.awt.headless=true -Xmx1g -cp "$cp" orsc.TempleFitting "$dest"
firefox "$dest/index.html"
```

The first pass measures both base bodies. The last renders 30 poses
through the client draw routines for two player bodies and an NPC,
five skin tones and 32 combinations of gear. It checks slot visibility,
exposed eyes, base clothing coverage, skin variations and unequip restores.

The self-contained preview plays 0 → 1 → 2 → 1 at 200 ms per frame.
Combat holds guard for 640 ms for inspection, then uses 60 ms for windup,
160 ms for strike and 140 ms for return. Space pauses playback. Use the
arrows to change views and the triangle buttons to step through frames.
