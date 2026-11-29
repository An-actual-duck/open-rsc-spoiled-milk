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

`compose-high-stone-windows.py` builds the tall stone window materials from the
trusted stock Highwall texture (sprite 3227), the short stone window, arrowslit,
and barred window (3230, 3232, and 3252), and the centered cathedral window
(4121). It reads native sprites directly and transfers the aperture and trim at
the original world height across a full 275-unit Highwall texture. The masonry
above and beside each insert comes from that one continuous stone surface.

```sh
python3 dev/myworld/assets/authoring/world/floor-and-window-textures/compose-high-stone-windows.py \
  Client_Base/Cache/video/Authentic_Sprites.orsc dev/myworld/assets/runtime/world/textures
```

The reviewed PNGs live in `dev/myworld/assets/runtime/world/textures/`.
`scripts/install-floor-and-window-textures.py` packs their exact pixels into
custom texture records 73–80 and authentic sprite records 4118–4125.
Verify existing cache records against the pre-installation commits with:

```sh
python3 scripts/install-floor-and-window-textures.py --check --baseline 200470400
python3 scripts/install-floor-and-window-textures.py --check --baseline c1e67b4d1
python3 scripts/install-floor-and-window-textures.py --check --baseline bfeb19d60
```

Floor overlay values 29 (Cobblestone) and 30 (Brick Floor) use the existing
walkable floor behavior. The Brick Floor uses the original overlay 30 artwork.
Boundary 126 uses the centered wooden inset on both faces at 192 units tall.
Boundary 228 uses the same inset for its lower 192 units, with the stock plank
material above it to reach 275 units. Boundary 6 uses the centered cathedral
inset at 192 units. Tall stone boundaries 216–219 retain the original 275-unit
height and use one continuous material on each side.
