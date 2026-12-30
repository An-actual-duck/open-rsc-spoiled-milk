# City formal clothing

Two original sets of modular Classic equipment for players and NPCs. Use the
native head, hands and body under the clothes. This is an offline art fixture.
It allocates no permanent item, appearance or NPC IDs.

## Construction and motion

Both sets have four independently removable pieces. Upper-class dress has a
low hair ornament with a pin, ivory crossover collar, wide tied obi, a long
wrap and sandals. The blossom spray sits on the front of the wearer’s
right leg. Only a few petals show in right profile. The left profile
and shared combat sheet show just the tips along the leading fold.
Both rear angles have a plain wrap. The upper back has a separate flower.

Royal dress has an upright gilt crest,
layered red and gold edging, a sun emblem, a split outer robe over a dark
underlayer and lacquered sandals. The shoulders slope into fitted sleeves
that end near the wrists, leaving the oversized suspended sleeves and tall
black cap to the Sokutai caster. Keep seams soft through the hips. Each foot
retains its own ankle and sandal where visible below the cloth.

Use zero offsets and the complete 64 × 102 player canvas, centered at x=32.
The hair ornament can reach the upper margin. The foot contacts follow the
native legs1 layer near rows 96–100. Never rescale or auto-center frames.
Slots 0–14 contain front, front right, right, rear right and back in that
order. Rightward headings show the camera-side arm overlapping the belt
and the far cuff disappearing around the torso. The knot turns out of
sight at the front and sits over the spine from behind. Slots 15–17 are
the 84 × 102 standard equipment combat poses. Slots 18–26 restore the wrap
direction before reflection for the three left-facing angles. Native
mudclient.animFrameToSprite_Walk plays contact 0, passing 1, opposite 2,
passing 1. Frame 0 doubles as idle. The review cadence is 160 ms per beat.
The long hem rises with the knee and opens over the planted foot. Feet and
hands follow the actual player rather than an independently animated body.

## Sources

The fitting harness and controls build on the shopkeeper fixture at
3c0b52617. The approved citizen equipment at 764b408ce supplies the sandal
outline and movement reference. The two new outfits share no exported
body or head pixels. All alternate colorways use the Classic grey dye
channel independently per piece. Other inks are fixed.

## Fitting and export

Run `bash dev/myworld/assets/authoring/equipment/city-formal/build.sh`
from the Core root with the desktop dependencies installed. The output
folder is `output/art/city-formal`. Open index.html to select attire,
body, skin, direction, dye and individual equipment. With FFmpeg available
the build also produces city-walk.gif showing both sets at the same cadence.
Each set has separate transparent PNGs under formal/ or royal/.

| Equipment | Slot | Frames | hasA | hasF |
| --- | --- | --- | --- | --- |
| ornament | 5 | 18 | yes | no |
| top | 6 | 27 | yes | yes |
| wrap | 7 | 27 | yes | yes |
| sandals | 9 | 18 | yes | no |

The art fixture renders each set in a different process. For eventual game
registration use unique animation names per set and retain the matching
palette rows from CityArt.DYES. The outfit colors are plum, jade, iris and
persimmon for upper-class clothing, gold, crimson, violet and lapis for
royal clothing. The fixture reloads each exported frame using the actual
equipment loader. It compares the native player and NPC compositor for
all 16 piece combinations, two bodies, five skin tones, four colorways
and 30 poses. These checks do not register actual equippable items.
