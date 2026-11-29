# Cobblestone, wide planks and wooden windows

`author-tiles.py` generates the two periodic floor surfaces and builds the
centered inset on top of stock plank texture 3. The base comes from the Core
game archive at `Client_Base/Cache/video/Authentic_Sprites.orsc`, sprite 3228.
Export that native 64 × 64 RGB frame without resizing or recoloring and pass
its PNG to the authoring script. The inset is painted over the exact stock
plank surface outside its centered border.

The reviewed PNGs live in `dev/myworld/assets/runtime/world/textures/`.
`scripts/install-floor-and-window-textures.py` packs their exact pixels into
custom texture records 73–75 and authentic sprite records 4118–4120.
Verify existing cache records against the pre-installation commit with:

```sh
python3 scripts/install-floor-and-window-textures.py --check --baseline 200470400
```

Floor overlay values 29 and 30 use the existing walkable floor behavior.
Boundary 126 retains its 192-unit height with the centered inset applied to
both faces. Boundary 228 uses the centered inset over the lower 192 units and
the stock plank material above it to reach 275 units.
