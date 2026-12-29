# Market shopkeeper

These are four wearable Classic equipment layers for both player bodies
and humanoid NPCs. The artwork is ready for review. The offline fixture
uses temporary IDs. It does not register a live item, assign an NPC or
change the city map.

| Slot | Folder | Appearance | Frames |
| --- | --- | --- | --- |
| 5 | headband | Optional tied linen band with a small red stitch | 18 |
| 6 | jacket | Short crossover work coat, rolled cuffs and a waist cord | 27 |
| 7 | apron | Dark work trousers and a knee-length shop apron | 18 |
| 9 | sandals | Woven sandals with tabi | 18 |

The two light lines and diamond are a common trade mark on the apron.
The four looks use indigo, rust, willow and ochre palettes. Set one grey
dye per animation with the corresponding row in ShopkeeperArt.DYES. A dye
change reuses the same frame files. All other ink is fixed. Keep original
player hair, skin, hands and weapon slots visible. The headband can be
omitted separately on any shopkeeper.

Set hasA on every piece. Use zero offsets and full bounds. Slots 00–14
are 64 × 102 in five groups of three. Play 0 → 1 → 2 → 1 within the
group. Slots 15–17 are 84 × 102 for the standard combat poses. Set hasF
only on the jacket to select slots 18–26 before mirroring the opposite
three headings. This keeps the crossover and knot on the correct side.
No combat ability or hostility is implied by fitting these frames.

Run `bash dev/myworld/assets/authoring/equipment/shopkeeper/build.sh` from
the repository root with the desktop client build dependencies available.
The script reuses the citizen walking sandal master from revision 764b408ce
if the citizen directory is absent. The combat sandals are newly drawn.
The fitting code builds on CitizenFitting at the same revision. It measures
body coverage with the Classic renderer, exports transparent pieces, reloads
them as equipment and checks NPC and player output against each other.
The full run covers 30 poses including both combat directions, 16 equipment
combinations, two builds, five skin tones and four palettes.

Output is under output/art/shopkeeper-outfit. Keep index.html beside the
16 fits-*.png sheets. Use Walk or Combat to switch modes, and click a
numbered button to pause on that frame. The component folders contain the
equipment frames. Review sheets, enlarged images and the optional GIF
are not runtime assets.
