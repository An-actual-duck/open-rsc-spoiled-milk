# Ninja outfit · front study

Original hand-authored Classic pixel art for the ranged clan. This is a
single neutral design for review. No outfit, NPC or rank colors are installed.

## Registration

The [Ranged Tutor's front frame](../held-shuriken/references/bare/0-0.png)
and [grip coordinates](../held-shuriken/grips.json) guide the proportions.
Use the full 64 × 102 canvas with center x 32, no cropping or extra offsets.
The hood starts at y 7, the nearer boot ends at y 100 and the other at y 96.
The character faces the viewer. The right hand at screen left has a grip
near (17,61). Keep it free of the sash ends on the opposite hip. Headband
ties trail to screen left behind the hood. Keep both eyes visible above the
veil. This front pose has no weapon, animation or timing. Check the remaining
headings and the Classic 0,1,2,1 walk separately if the design is adopted.

## Master and preview

Edit the indexed rows in [front.mjs](front.mjs). Dots leave the previous
layer visible. Lowercase letters a–f define the jacket and trousers, uppercase
A–F define the headband and sash, and digits preserve the dark gear. The skin
uses s, t and u. The neutral PNG is a flattened review export. The editable
indices retain the separate recolor regions for future equipment layers.

From the repository root with Node.js and FFmpeg available, run

```sh
dest="$(python3 scripts/workspace-layout.py path art ninja-outfit --mkdir)"
node dev/myworld/assets/authoring/equipment/ninja/front.mjs "$dest"
firefox "$dest/index.html"
```

The page renders at native and integer zoom sizes. Its color controls
affect only the preview. The adjacent `ninja-front.png` stays neutral.
