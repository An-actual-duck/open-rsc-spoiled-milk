# Two-handed sword

The existing `equipment:2hander` sprites in `Client_Base/Cache/video/Custom_Sprites.osar` supply the hand registrations and the swing directions. The new blade, quillons, grip and pommel are drawn by the local recipe. The grayscale bevels take each item's existing metal mask. The brass and leather keep their colors.

The five walk headings have three poses each on the native 64×102 player canvas. The remaining headings reuse those poses with the player renderer’s opposite-step and hand offsets. Slots 15–17 use the original 84×102 combat canvas. The hand interrupts the hilt immediately behind the guard and the longer grip emerges past the fist. The two overhead combat angles foreshorten the blade to keep the tip inside the native canvas.

From the repository root, regenerate the packaged frames with Pillow:

```sh
python3 dev/myworld/assets/authoring/equipment/greatsword/build.py dev/myworld/assets/runtime/sprites/equipment/greatsword/numbered
```
