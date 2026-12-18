# Kappa · front stance

Initial Classic art candidate, December 18, 2026. The single frame in
`front.aseprite` is editable by body part. No runtime registration,
other directions, animation timings or combat behavior are assigned.

## Registration

The reference is the Classic goblin in `Custom_Sprites.osar`, group
`npc/goblin`. Frames 0–2 face forward and 3–5 show the neighboring
diagonal. The comparison uses standing frame 1 at its archive offset
(41, 32) on the shared 137 × 129 canvas. Its visible size is 51 × 89.
Keep the Kappa on the full unshifted canvas with the center at x 68
and the lowest toes at y 120. Visible bounds are x 32–104, y 32–120
inclusive. The wider stance accommodates the shell and spread feet.

## Construction

The head, chest and hips face the viewer. Keep the water level visible
inside the crown above the dark fringe. The hooked bill projects between
the red eyes. The ridged carapace sits behind both shoulders. The Kappa's
left claw crosses the pale belly on screen right. Its right claw hangs in
front of the thigh on screen left. Both knees bend out and both webbed
feet are planted. Use 13 flat colors, hard edges and binary transparency.

Justin supplied the December 18 17-42-20 screenshot as a design reference.
The skull prop is omitted for the empty-handed stance. The image and the
Classic reference are separate from this original layered master.

## Export

Run from this directory with Aseprite and an existing art output directory
in `DEST`. Keep the native dimensions and transparent margins.

```sh
aseprite -b front.aseprite --save-as "$DEST/kappa-front.png"
```
