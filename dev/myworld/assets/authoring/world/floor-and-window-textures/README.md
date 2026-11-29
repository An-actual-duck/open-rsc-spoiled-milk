# Cobblestone, brick floors and centered windows

`author-tiles.py` generates the two periodic floor surfaces and builds the
wooden inset over stock plank texture 3. Export sprite 3228 from
`Client_Base/Cache/video/Authentic_Sprites.orsc` as a 64 × 64 RGB PNG without
resizing or recoloring and pass it to the script. The inset is painted over the
exact stock plank surface outside its centered border.

`center-cathedral-window.py` uses original authentic sprites 3227 (stock stone)
and 3243 (classic stained glass). Export both as 128 × 128 RGB PNGs. The script
recovers the painted frame and glass from their differences and moves the exact
inset pixels 11 pixels away from the top of the wall. The stock stone fills the
area around it.

The reviewed PNGs live in `dev/myworld/assets/runtime/world/textures/`.
`scripts/install-floor-and-window-textures.py` packs their exact pixels into
custom texture records 73–76 and authentic sprite records 4118–4121.
Verify existing cache records against the pre-installation commits with:

```sh
python3 scripts/install-floor-and-window-textures.py --check --baseline 200470400
python3 scripts/install-floor-and-window-textures.py --check --baseline c1e67b4d1
```

Floor overlay values 29 (Cobblestone) and 30 (Brick Floor) use the existing
walkable floor behavior. The Brick Floor uses the original overlay 30 artwork.
Boundary 126 uses the centered wooden inset on both faces at 192 units tall.
Boundary 228 uses the same inset for its lower 192 units, with the stock plank
material above it to reach 275 units. The cathedral inset is used on both
faces of boundaries 6 and 217, with the latter retaining its upper stone band.
