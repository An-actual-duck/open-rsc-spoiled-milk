# Spiked Kappa

All five movement directions, the claw and the shell slam are approved.
The standalone poses match the middle keys of the three-frame walks.
The smooth-backed Kappa is a separate movement set. Neither character
has been registered in the client or server by this art pass.

## Spiked Kappa art package

The packed sheet is 1017 × 387. The first five columns are 137 pixels
wide each in the order below. Each 129-pixel row represents idle, first
contact or opposite contact respectively. Play rows 1 → 0 → 2 → 0.
Claw starts at x 685 and shell slam at x 851, each 166 pixels wide.
Attack rows play once from top to bottom. The loose frames use Classic
indices 00–14 for walks, 15–17 for claw and 18–20 for shell slam.
The ZIP contains native masters in `masters/` and PNGs in `frames/`.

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

## Front-right walk

`front-right-walk.aseprite` faces the viewer and screen right. The same
ping-pong tag plays 3 → 4 → 5 → 4 using the Classic source indices.
Frame 4 is the unmodified `front-right.aseprite` pose.

| Frame | Foot contact and counter-swing |
| --- | --- |
| 3 | Right foot plants toward the viewer. The far knee folds and the left claw swings up, curling inward. |
| 4 | The low right hand passes the near thigh. |
| 5 | Left foot lands toward screen right. The near toes trail left and the right hand swings across the waist. |

The pose timing follows the approved front walk. The Classic goblin
diagonal references were frames 3–5 at (24, 32), (39, 36) and (38, 34).
Keep the 137 × 129 canvas and the original pivot on export.

```sh
aseprite -b front-right-walk.aseprite --save-as "$DEST/frame-{frame3}.png"
```

## Right profile walk

`right-walk.aseprite` plays 6 → 7 → 8 → 7 using the same 160 ms preview
beat. The near leg is the Kappa’s right. Frame 6 plants that foot with the
far claw raised. Frame 7 reuses the approved `right.aseprite` pose. In
frame 8 the far foot plants as the near arm swings ahead of the knee.
The torso hides the far arm. Keep the trailing heel lifted and the bend
between thigh and shin visible beneath the shell.

The Classic goblin profile frames 6–8 use archive offsets (30, 35),
(44, 34) and (38, 31). Keep all Kappa frames on the full 137 × 129 canvas.

```sh
aseprite -b right-walk.aseprite --save-as "$DEST/frame-{frame6}.png"
```

## Rear-right walk

`rear-right-walk.aseprite` faces away toward screen right. Play frames
9 → 10 → 11 → 10 at the same 160 ms preview beat. Keep frame 10 identical
to the approved `rear-right.aseprite` pose.

The right foot lands in frame 9 as the right claw pulls back over the
thigh. In frame 11 the left foot lands under the far hip and the right
heel lifts toward the viewer. Leave clearance between the far toes,
the hem and the near shin. The shell conceals the left arm.

The Classic goblin references were frames 9–11 with archive offsets
(40, 33), (32, 34) and (26, 33).

```sh
aseprite -b rear-right-walk.aseprite --save-as "$DEST/frame-{frame9}.png"
```

## Back walk

`back-walk.aseprite` faces straight away. Play 12 → 13 → 14 → 13 at
160 ms per beat for review. In game the step counter drives the cycle.
Frame 13 matches `back.aseprite` exactly.

Frame 12 plants the right foot as the left heel rises toward the viewer.
Frame 14 reverses the stride. The trailing foot shows its webbed sole.
The shell rocks with the shoulders, the water stays level and the bent
left claw swings higher than the right.

The Classic goblin references were frames 12–14 with archive offsets
(37, 28), (37, 30) and (31, 30).

```sh
aseprite -b back-walk.aseprite --save-as "$DEST/frame-{frame12}.png"
```

## Spiked Kappa attacks

Use the Classic goblin combat canvas of 166 × 129. Reference group
`npc/goblin` frames 15, 16 and 17 have offsets (34, 34), (27, 36)
and (19, 33). The Kappa retains its walk origin at x 68, with the extra
space on the target side. Export the full canvas. Both attacks use the
original 13-color palette. The intended first tier is around level 40.

- **Shell slam** is the special. Crouch and tuck the arms, rotate through
  a full back view, then drive the spikes toward the target. Apply melee
  damage in a one-tile radius around the Kappa with a chance to inflict
  bleed. The bleed chance, strength and duration are undecided. The two
  sweep layers carry the spin trails and impact flash.
- **Claw** is the standard melee strike. The raised left claw opens,
  reaches out, then rakes down as the other arm swings back. The
  `Rake` layer contains the claw trails.

Each attack plays three drawings once at 120 ms each. Follow the Frost
Specter swing timing in `ORSCharacter` and `mudclient` when integrating,
with a distinct selection for the special. The generic melee path skips
the first drawing and repeats the second. The preview holds the right
stance for 720 ms between swings solely for review.

```sh
aseprite -b claw.aseprite --save-as "$DEST/claw-{frame1}.png"
aseprite -b shell-slam.aseprite --save-as "$DEST/shell-slam-{frame1}.png"
```

The previous `studies/wind-slash.aseprite` is a shelved concept. Exclude it
from the Kappa's game assets.

## Classic movement study

The five `*-walk-classic.aseprite` files use the ten-color palette of
`front-classic.aseprite`. The front walk reuses that exact image on the
middle beat. Each other view also uses its middle beat for standing.
Keep the 137 × 129 canvas, x 68 pivot and original 0 → 1 → 2 → 1 walk.
The preview uses 160 ms per beat. The client advances by movement.

The separate movement bundle contains numbered frames 00–14 and a
685 × 387 sheet. Its columns run from front to back via the right side.
Rows contain standing, first contact and opposite contact in that order.
The River Kappa shares the smooth Kappa's drawing with three blue skin
tones. Only the shell layers differ between the two green variants.

The earlier standing, walking and combat masters remain available.
The Classic set is an authoring candidate with no runtime registration.

## Classic combat

`claw-classic.aseprite` and `shell-slam-classic.aseprite` use the
Classic movement palette for the body. Their effect layers retain the
original colors and artwork. Each 166 × 129 attack uses the x 68 pivot
and three 120 ms frames played once in order. Return to the middle
frame of `right-walk-classic.aseprite` for the preview guard.

The combined Classic bundle places the claw at x 685 and the special
at x 851 on each 1017 × 387 sheet. The numbered exports use frames
15–17 and 18–20 respectively. Open `index.html` for the combat comparison
or `walks.html` for the five movement directions.
