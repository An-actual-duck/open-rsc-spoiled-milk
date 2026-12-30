# Eastern capital clothing fits

Build with `bash dev/myworld/assets/authoring/equipment/cloth-fits/build.sh`
from the Core root. Use the normal client dependencies, Java, FFmpeg and
Node.js. The script reads the five pinned art revisions from local Git
history. A shallow checkout may need to fetch the corresponding art branches.

Open `output/art/cloth-fits/index.html` to compare both tops on the
same female character against the Classic base and the unchanged male
outfit. All eight walking directions and both melee sides are available.
The lower panels compare the original and fitted tops in that order.
The static sheet `comparison.png` follows the outfit order below.

## Equipment

Select by underlying body, independently of the head, skin and dye.
The fitting exports only a replacement for torso slot 6. Use the original
folder on body1 and insert `female/` after the outfit directory on fbody1.
Use native offsets and bounds with the original dyes. Keep the other
equipment shared. No skin or bases are baked into the cloth.

| Outfit | Female torso under the output directory | Frames |
|---|---|---|
| Commoner | `commoner/female/kosode-{Indigo,Madder,Willow,Walnut}` | 27 per sash |
| Shopkeeper | `merchant/female/jacket` | 27 |
| Formal | `formal/female/top` | 27 |
| Royal | `royal/female/top` | 27 |
| Ninja | `ninja/female/tunic` for two dyes or `ninja/female/npc/tunic` with the NPC trim | 27 each |
| Sokutai | `temple/female/robe` | 18 |

Frames 00–14 are the five native headings, 15–17 the 84 × 102 melee
canvases and 18–26 the opposite-side details where applicable. The two
rear headings keep the original artwork. The native sleeve and collar
shapes determine where the fabric turns into shadow. Preserve the wide
Sokutai sleeves as separate pieces.

The four merchant jackets use appearances 1393–1396 in the same dye
order as the original jackets. The client and server both select these
on the four female merchants. The [capital population](../capital-population/README.md) uses the fitted
kosode for Commoners and fitted royal and formal tops for court NPCs.
Ninja and Sokutai fittings remain available for future registration.
