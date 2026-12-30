# Classic hairstyle fitting

First visual pass for the existing player head slot. Use the local Classic
head4 as the bare skull, preserving its native skin mask, facial features,
position and pivot. Compare with head1 and fhead1. This is offline art
authoring. No player choices, NPCs or network IDs are changed.

The game supplies 64 × 102 frames, centered at 32, with a head approximately
16 × 18 and eyes around row 17. Front, front right, right, rear right and
back are the five native headings. The other three are mirrored. Combat
uses a side head on an 84 × 102 canvas anchored to each original frame.
Use the Classic three-key walk, 0–1–2–1 at 160 ms for review, with the
head fixed to its native anchor. Keep the original figure and gait.
Hair uses one grey dye mask with a few clustered tones. Ties can keep a
fixed gold or red accent. No smoothing or outlines around individual locks.

Keep crowns under helmets. Hair below the rim can remain visible. Check
open cheeks, temples and rear rim against medium and full helmets and the
samurai kabuto. Compare the blunt fringe and chin-length bob, two low
braids, loose waves, a gathered tail, short tapered crop, tight curls,
swept part and short boxed beard. Preserve distinct front hairlines and
the same attachments when viewed from behind.

## Build and inspect

Run `bash dev/myworld/assets/authoring/equipment/classic-hairstyles/build.sh`
from the repository root. This uses the client player compositor headlessly.
The review files go to `output/art/classic-hairstyles/`.

- Open `index.html` locally with the adjacent `atlas/` directory in place.
  Switch bodies, all ten hair dyes, five original skin tones and the three
  helmets. Select a card for a simultaneous comparison with the stock head.
  The mixed view uses the female body for the first four and the male body
  for the last four. All eight are available on both bodies in the preview.
- Choose Detail, Full figure or Native. Step pauses and advances one frame.
  Walk or Combat resumes playback. Combat uses right and left facings only.
  Its four-key loop isolates the swing for fitting and omits the recovery hold.
- `lineup.png` shows front, profile and rear views. The `sequence*.png` rows
  show the ordered keys with and without a medium helmet and an original
  head on the bottom row. `heads/<style>/numbered/00.png` through `17.png`
  are transparent, dyeable head layers only. The full player and equipment
  renders are review material. Hair.java is the editable pixel master.

## Integration boundary

The preview registers temporary head animations in memory. Keep saved head
IDs 1, 4, 6, 7 and 8 stable. The client currently sends a byte for the head
selection and the server checks a fixed list. Allocate compatible selection
codes or explicitly translate them before enabling additional head choices.
The fitting preview makes no changes to the player data or equipment layers.
