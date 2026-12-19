# Kappa · Classic poses and front walk

December 18, 2026. Five layered standing masters and one front walk.
Each pose has a separate garment layer. Other walks, attacks and runtime
registration are still open.

## Registration

The reference is the Classic goblin in `Custom_Sprites.osar`, group
`npc/goblin`. Its standing frames are 1, 4, 7, 10 and 13. The front
goblin is 51 × 89 at archive offset (41, 32). Keep all Kappa poses on
the unshifted 137 × 129 canvas centered at x 68. The front Kappa spans
x 32–104 and y 32–120 inclusive to accommodate the shell and spread feet.
The feet shift slightly in depth as the stance turns.

| Master | Landmark |
| --- | --- |
| `front.aseprite` | Right claw hangs by the thigh on screen left. Left claw crosses the pale belly. |
| `front-right.aseprite` | Shell rim follows the back from shoulder to hip, tilting about 11 pixels over 31 rows. Both eyes and the hooked bill remain visible. |
| `right.aseprite` | Raised far claw curls inward toward the belly below the bill. Near claw overlaps the far knee. |
| `rear-right.aseprite` | Shell hides the far arm. Far heel and webbed toes stay planted. |
| `back.aseprite` | Carapace covers the shoulders. The right thigh hides the low claw, leaving the forearm visible at the rim. |

The `Loincloth and waist tie` layer wraps across the hips below the belly.
Keep the narrow gold band, vertical folds and squared hems visible on the
front and rear panels. In profile the near thigh separates the panels. The
arm crosses the belt and the shell overlaps its back edge.

The client mirrors rear-right, right and front-right for the three left
views. Preserve the visible water inside the crown, dark fringe, bent
knees, shell rim and ridges. Use the front's 13 flat colors or a subset,
hard edges and binary transparency.

Justin supplied the December 18 17-42-20 screenshot as a design reference.
The skull prop is omitted for the empty-handed stance. The image and the
Classic reference are separate from these original layered masters.

## Export

Run from this directory with Aseprite and an existing art output directory
in `DEST`. Keep the native dimensions and transparent margins.

```sh
for name in front front-right right rear-right back; do
    aseprite -b "$name.aseprite" --save-as "$DEST/$name.png"
done
```

## Front walk

`front-walk.aseprite` has three drawings on the same 137 × 129 canvas.
The ping-pong tag matches the client’s 0 → 1 → 2 → 1 order. Frame 1 is
pixel-identical to the approved `front.aseprite`. The 160 ms preview beat
is adjustable. The client advances from step count and walk model.

| Frame | Foot contact and counter-swing |
| --- | --- |
| 0 | Right foot lands on screen left. The left claw swings high across the chest. |
| 1 | Both feet spread in the passing pose. |
| 2 | Left foot lands on screen right. The right claw crosses the waist. |

The lead toes reach y 126 while the opposite knee flexes and the heel lifts.
The torso and shell turn with the shoulders. Keep the water level, the gold
hem on the hip wrap and the distinct heights of the two swinging hands.

The Classic goblin front frames at archive offsets (41, 29), (41, 32) and
(43, 30) and neighboring diagonal frames 3–5 supplied the gait reference.
Export only the three source frames. The client repeats the middle one.

```sh
aseprite -b front-walk.aseprite --save-as "$DEST/frame-{frame}.png"
```
