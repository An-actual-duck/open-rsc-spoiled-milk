# Shuten-dōji • Eastern mountain boss study

Use the [approved walks](walk/README.md) and [approved combat animations](combat/README.md)
for the boss. The notes below preserve the earlier design experiments.

Front, facing viewer, upright with both feet planted. The new design is a separate native Aseprite drawing. Preserve the first concept front.aseprite. 226 × 163, root x113, sole y135. Dark swept mane and beard, paired horns, gold crown with central jewel, tusks, red skin, indigo shoulder armor, violet prayer beads, tiger waist wrap, broad bracers. Left of screen is his right fist holding the first link, linked iron weight clear of the ground. Opposite hand holds the cord of the double gourd. Aim for the island Oni's three broad skin tones and Classic demon 0–2 / 3–5 silhouette density. No all-over ink keyline or continuous contours dividing joints. Adjacent walk and mirror mapping 0–4 then 3,2,1 is a reference only. No walk or direction expansion here.
Explore a horizontal cast from the same right hand. Use a separate wide attack study with the same scale, moving weight around a constant shoulder/hand chain, an anticipation, extension, crossing the viewer, sweep and recovery. Test hand paths and body turn before production. The full game will need side combat. No gameplay changes.

Design notes
The sake gourd suggests drinking to buff himself, or drinking and spitting fire. The suspended spiked weight suggests a long melee sweep, area damage and knockback. Consider a rare player version with very slow attacks and heavy area damage. All are ideas only.
The front study uses a 226 × 163 canvas and the motion experiment uses 308 × 163 with x154 as pivot, preserving the same scale. There are 18 keys including a held first pose, with the fastest keys through the contact arc. Exact Aseprite timings are in sweep.lua. Only the GIF delivery rounds down to 10 ms precision. This is an exploration of the weapon, not a final gameplay sequence.
Original drawings in Aseprite via hand-authored Lua. Run from a work directory with Aseprite 1.3 by concatenating draw.lua then sweep.lua into animate.lua and using aseprite -b --script-param out="$PWD" --script animate.lua. The .aseprite files are layered editable masters. Keep the source front.aseprite alongside this study for comparison.

## Lowered grip front study
Use front-lowered.aseprite for the revised standalone stance (226 × 163, centre X 113, soles Y 135). The weapon arm hangs down to screen left. The right fist grips the returning length behind the knuckles. The upper link folds over the fist and the exposed chain falls across the fingers to the ball. The owner's markup was a construction guide only. The original raised stance, scripts and exploratory sweep retain the old grip.

## Short flail handle
The latest standalone front pose is front-flail.aseprite. The right fist closes around a short upright haft with a gold cap above the index finger and a pommel below the little finger. The top eye carries the iron links across the knuckles. Hide the top layer to inspect the grip. The 226 × 163 registration, lowered arm, existing spiked weight, gourd and stance are unchanged. The earlier sweep still uses its original grip.
