# Captain Katsuro’s helmet

The [imperial court plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#imperial-court)
reserves this helmet for the commander. A gold folding fan bears a red sun
above his eyes. The fan turns edge-on in profile. Its plain reverse appears
behind the crown from the rear. Tied red horsehair sweeps back and moves
slightly with his stride. The face guard is red lacquer.

## Equipment fit

Use the **kabuto** layer in slot 5, with the original humanoid head below it.
Keep the regular sword in slot 4 and the approved samurai cuirass, tassets,
bracers and greaves in slots 6–9. The gray plate pixels use the same primary
tint as the guard. The gold, plume and red mask keep their own colors.
The court registration uses appearance 1456 for Captain Katsuro (NPC 929).

The output folder is `output/art/palace-captain/captain/kabuto/`.
Keep transparent padding and zero offsets. Frames 00–14 are five groups
of three 64 × 102 frames from front through back. Mirror the three rightward
headings for the leftward views. Frames 15–17 are 84 × 102 combat canvases
before the normal combat anchor shift. Only the helmet requires a new layer.
The wider sword views and side-by-side sheet are review images.

## Rebuild and review

Run `bash dev/myworld/assets/authoring/equipment/palace-captain/build.sh`
from the Core root with the client dependencies, Java, Node.js and FFmpeg.
The build reads the approved samurai fitting and armor recipe directly from
Git revision `1b8182e44be9b61e6f3d8094ea4c6b9a7e093105` on
`art/samurai-outfit`. A shallow clone must fetch that revision first.
The new helmet draws from measured Classic head coverage.

Open `output/art/palace-captain/index.html` for synchronized NPC views.
The build checks the equipped and unequipped layers on both player bodies
and an NPC with the client renderer, including both mirrored attacks.
