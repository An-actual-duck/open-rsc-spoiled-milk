# Capital population fitting

[Population plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#samurai-city--melee)

Run `bash dev/myworld/assets/authoring/equipment/capital-population/build.sh`
from the Core root with the normal client dependencies, Java, Node.js and
FFmpeg. The build reads the pinned citizen, shopkeeper and samurai art
revisions from local Git objects. Fetch their branches first in a shallow
clone. Open `output/art/capital-population/index.html` to compare the
male and female Commoners in four dyes and guards in three reds.

## Commoner

Use three removable pieces on both body types. Slot 6 takes the standard
kosode on body1 and the matching [fitted kosode](../cloth-fits/README.md)
from `commoner/female/` on fbody1. Both have four fixed obi colors. Slot 7 takes the wrap in
the same cloth dye. Slot 9 takes the sandals. Keep both hands free for
the ordinary unarmed attack. Use native frame bounds and zero offsets.

| Robe | Primary tint | Obi |
|---|---|---|
| Indigo | #5988AE | #C18B47 |
| Madder | #B25B49 | #547778 |
| Willow | #6E9877 | #A45940 |
| Walnut | #A47E5E | #506687 |

The `commoner/` export has four kosode folders, one wrap and one sandal
set. Preserve frames 00–14 and the kosode and wrap reverse frames 18–26
from the approved citizen art. The new melee poses occupy 15–17 on the
84 × 102 attack canvas. They follow the Classic shoulder, forearm and
foot positions. Enable combat on all three pieces. The fitting checks
30 poses, four palettes, two bodies, five skin tones and eight equipment
combinations against both the player and NPC renderers.

The eight Commoner definitions (914–921) follow the dye order above, with
the male and female versions paired. Appearances 1412–1427 repeat the
same four slots per dye in order of kosode, fitted kosode, wrap and
sandals. The review compares each registered outfit against the matching
authoring layers in all 30 poses.

## Samurai

The `guard/` export reproduces the approved samurai layers. Use slots 5–9
and the existing two-handed sword in slot 4. Lacquer darkens with rank, from
#FF7766 for market patrols, #DB3024 for gate guards to #880F22 for the
palace. All three ranks use the steel two-handed sword (281).
Katsuro's fan helmet stays exclusive to the captain.

The five armor layers use appearances 1397–1401, 1402–1406 and 1407–1411
in order of rank. The review compares the runtime pieces against the
pinned master on all 30 poses per rank. Never ship the combined sheet as an NPC sprite.

## Imperial court

The client renders the registered court in `output/art/capital-population/court.png`.
The top row shows Harunobu, Kaede, Akihiko and Masanori. The bottom row
shows Ayame, Fumiko, Natsume and Katsuro. The test covers eight headings
and four walk steps for each NPC, including the repeated passing pose.

Appearances 1428–1455 use one group of four for each of NPCs 922–928.
The ornament, top, wrap and sandals occupy slots 5, 6, 7 and 9. The
[cloth fitting build](../cloth-fits/README.md) supplies the formal and
royal layers from the approved city formal revision. Use the fitted top
for Kaede, Ayame, Fumiko and Natsume. Keep native transparent padding.
Katsuro (929) uses [helmet 1456](../palace-captain/README.md), the Palace
Samurai armor from slot 6 down and the existing two-handed sword. The
weapon is decorative. All eight are noncombat NPCs.
