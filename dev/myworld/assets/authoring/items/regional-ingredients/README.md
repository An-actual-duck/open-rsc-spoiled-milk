# Castle town item art

Review candidates for the [regional plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md).
The 31 layered Aseprite masters and 55 transparent PNGs are authoring assets.
Rice (3648), soybeans (3649), wasabi (3650) and persimmon (3651) have
[matching scenery](../../world/castle-town/README.md#regional-crops).
The four inventory PNGs are copied unchanged to the runtime resources
folder. Other artwork remains for review. Recipes and yields are pending.

| Group | PNGs | What to review |
|---|---:|---|
| Food | 13 | Paddy rice, soybeans, wasabi, persimmon and three states each of ayu, catfish and squid |
| Harvests | 14 | Iris, camellia, white bells, sakaki, lotus and petals, spider lily, foxfire, heavenly light mushroom, Horai fruit, ordinary and moon bamboo stalks and shoots |
| Scrolls | 24 | Neutral paper and blank scroll, plus both shapes in each of the 11 wood colors |
| Concepts | 4 | Tied scroll master, round potion bomb master and two sample fills |

The whole lotus and loose petals are alternate yields. Likewise, bamboo can
supply cut stalks or shoots. The fruit follows the white hanging jewel on the
Horai model. The choice of whether a fruit or a gem drops remains open.
Cooked and burnt art leaves the meal system and processing requirements open.

## Recoloring

Open `masters/blank-scroll-base.aseprite`. The paper uses six pure grays
on a separate layer. The roller and axle layers keep their warm wood colors.
The paper stack uses the same ramp. The tied version adds a cord and seal.
Use the `paperTones` table in `draw.lua` for exact previews. The hues follow
the log and fishing rod families with deliberately lighter paper highlights.
Only the neutral forms require editable masters. The 22 alternate wood PNGs
and two sample potion fills are regenerated from the recipe.

## Reproduce

Use Aseprite 1.3 and Node from the Core root. Use a new output folder per run.

```bash
src=dev/myworld/assets/authoring/items/regional-ingredients
out=$(python3 scripts/workspace-layout.py path art regional-ingredients/verify-01 --mkdir)
aseprite -b --script-param out="$out" --script "$src/draw.lua"
for png in "$src"/png/*.png; do cmp "$png" "$out/${png##*/}" || exit 1; done
node "$src/review.mjs" "$out/index.html"
```

To include the Models tab, pass the trusted local Model Studio crop gallery
as a second path argument to the Node command. This embeds the interactive
page for local review. Keep the resulting file in the ignored art output.
Model Studio recipe revision `791f7b4` has the two briefs and build steps
under `recipes/castle_town`. The separate model projects are
`projects/local/region-crops-03` and `projects/local/kami-altar-02`.
Keep those editable meshes in Model Studio until approval and native review.

## Visual references

Original art drawn on a 48 × 32 grid with binary alpha. Full-canvas scale,
orientation and shading anchors from the [item library](../../../references/items/README.md)
were fish 2315, 2316 and 2319, produce 2177, 2259, 2301 and 2442, plants
2272, 2359 and 2520, logs 2164, gems 2223 and 2224, paper 2179, 2394 and
2432, and flask 2621. These are reference indices. No pixels from the
library are imported. Flowers, fruit and bamboo use the existing
[castle town scenery](../../world/castle-town/README.md) as color and shape guides.
