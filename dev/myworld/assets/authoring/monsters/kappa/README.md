# Kappa

The standard Kappa has a smooth brown turtle shell. Its five views
inherit the Spiked Kappa's approved poses, body layers, timing and
registration. The rounded dome and plate seams replace the raised spines.
The plate lines follow the shoulder turn through both contacts.

The editable standing poses match the middle keys in the walk masters.
Use the original 137 × 129 transparent canvas with horizontal pivot x 68.
Keep the 13 Classic colors, hard edges and the water level in the crown.

| Facing | PNG frames | Standing frame |
| --- | --- | --- |
| Front | 00–02 | 01 |
| Front-right | 03–05 | 04 |
| Right | 06–08 | 07 |
| Rear-right | 09–11 | 10 |
| Back | 12–14 | 13 |

The game mirrors the three right-facing views for the left. Each walk
plays 0 → 1 → 2 → 1 relative to its first frame. The 160 ms beat is
for review. The client normally advances the walk from the step count.

In the ZIP, editable files are in `masters/` and numbered PNGs are in
`frames/`. The 1017 × 387 packed sheet begins with five movement columns in the order
above. Each movement column contains idle, first contact and opposite contact
from top to bottom. Play rows 1 → 0 → 2 → 0 to match the loose frames.

## Melee attacks

The last two columns are 166 × 129 per frame, using the Classic goblin
combat canvas and the same body pivot as the walks. Play each column once
from top to bottom at 120 ms per frame, then return to locomotion. The
preview holds the side stance for 720 ms between swings for comparison.

- **Claw** starts at x 685 (frames 15–17). It uses the Spiked Kappa's
  rake with a smooth shell, a smaller extended hand and continuous
  shading across the joints.
- **Sumo Strike** starts at x 851 (frames 18–20). This is a single-target
  melee special. The Kappa crouches, drives the heel of its right palm
  into the target and recoils. Keep the same palm silhouette throughout
  the motion. Align contact with the middle frame.
  The Impact and Drive layers add the flash, fading sparks and foot dust.
  The sparks suggest a stunning blow. They do not indicate a confirmed
  status effect. Stun rules remain open for gameplay integration.

Open `attacks.html` in the package to compare both attacks.
No runtime or game logic changes are included.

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

`claw-classic.aseprite` and `sumo-strike-classic.aseprite` use the
Classic movement palette for the body. Their effect layers retain the
original colors and artwork. Each 166 × 129 attack uses the x 68 pivot
and three 120 ms frames played once in order. Return to the middle
frame of `right-walk-classic.aseprite` for the preview guard.

The combined Classic bundle places the claw at x 685 and the special
at x 851 on each 1017 × 387 sheet. The numbered exports use frames
15–17 and 18–20 respectively. Open `index.html` for the combat comparison
or `walks.html` for the five movement directions.
