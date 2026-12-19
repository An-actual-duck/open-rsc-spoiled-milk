# Kappa · standing directions

Classic art candidate, December 18, 2026. Each layered Aseprite file
contains one standing pose. Each pose has a separate garment layer. Walking,
attacks, timing and runtime registration are still open.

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
