# Held shuriken

The approved 18×18 Spoiled Milk icon at `assets/runtime/sprites/items/inventory-ground/shuriken-basic.png` supplies the silhouette and grayscale values. The copy here preserves the exact input used for the approved held sprite. The native Ranged Tutor renders in `references/bare/` supply the original hand placement and finger occlusion.

Run `python3 build_layers.py DESTINATION` with NumPy and Pillow to regenerate the 64×102 frames. The standing and walking views use slots 00–14 and 18–26. The latter are preflipped for the game renderer. Slots 15–17 follow the guard, draw-back and extension of the Classic combat profile on 84×102 canvases.

The game loads the frames from `assets/runtime/sprites/equipment/held-shuriken/numbered/`. The tutor uses the approved grayscale artwork. Equipped players reuse the artwork and apply the existing corresponding inventory metal palette at draw time.
