# Held throwing knives and darts

Each family has 24 walking frames registered to the Ranged Tutor's measured grip and three Classic profile attack frames registered to the original player fist. Walking uses a 64×102 canvas. Combat uses 84×102. Slots 0–14 cover five headings. Slots 15–17 are guard, draw-back and extended arm. Slots 18–26 carry the three preflipped headings with their own grip positions. The renderer applies each metal's inventory mask to the gray steel. The dart shaft and feather colors and the knife grip retain their own hues. Poisoned weapons share their base metal appearance.

Run `python3 build.py` from this directory to regenerate both numbered sets. The editable coordinates for walking are shared with `../held-shuriken/grips.json`. The existing held-shuriken recipe supplies that family's own combat frames.
