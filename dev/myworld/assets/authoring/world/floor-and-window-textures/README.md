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

Rocky Snow uses `rocky-snow-source.png`, created with built-in ImageGen for this
project. The original 64 × 64 export uses Box resampling and a 96-color palette
without dithering. The blue Rocky Snow uses texture 81 and sprite 4126. It is
available on overlays 56 and 57.

Snow uses the approved `snow-source.png` preview and the exact 64 × 64 RGB
review export on the original walkable and blocked overlays, 17 and 55.
Its new texture is 82 and its sprite is 4127. Powdery Rocky Snow uses
`powdery-rocky-snow-source.png`, reduced to opaque 64 × 64 RGB with area
resampling, as texture 83 and sprite 4128. It uses overlays 58 and 59.

Both rocky materials fade into colored ground and the edge color of Snow,
`#EEF2FC`. Snow also fades into adjacent ground colors. The fades span half a
tile and round corners and path bends. All three snow materials repeat on
steep slopes using world-space triplanar projection.

ImageGen prompt

> Create one original top-down terrain texture for an old-school low-resolution 3D fantasy map editor: rocky snow for a mountain footpath. Output a seamless, tileable square albedo texture, viewed exactly orthographic from directly above, edge to edge. This is one tile of surface material, not a scene or an icon. The tile must be predominantly near-white and cool pale blue-gray snow, with 5 to 8 small scattered, distinct, partly snow-buried slate-gray stones (just the size of small stepping gravel when seen in a game, not large boulders). Their gray silhouettes and gentle blue-gray shadows make the rocky snow distinguishable while keeping the snow almost white. Evenly distribute rocks, quiet snow at the edges, no borders, no framed margins, no big dark patches, no directional footprints, no road outline, no vegetation, no text. Flat diffuse lighting, subdued palette, crisp chunky clusters of pixels that will read clearly after shrinking to 64 × 64. It must repeat cleanly in both directions without a bright or dark square edge.

Snow was generated with built-in ImageGen.

> Use case: stylized-concept. Generate one original seamless repeating albedo tile of plain, softly packed snow for a classic low-resolution fantasy game mountain. Perfectly orthographic top-down, square, with the material extending evenly to all four image edges. Quiet diffuse daylight. Very light cool off-white snow (around RGB 246,247,251) with faint cloudy pale blue-gray mottling and small, soft, irregular powder grains. Low contrast throughout. The subtle variations should be broadly and evenly distributed with little structure at the scale of the entire tile. Opposite borders must match, with no inset, no softened frame, no edge darkening, and no center focal point. Avoid hard outlines, cracks, veins, strata, zigzags, grooves, directional streaks, large patches, footsteps, stones, objects, highlights, shadows, visible repeated motifs, and lettering. A calm neutral ground material that still reads as snow when reduced to 64 by 64. Provide the single square tile only.

Powdery Rocky Snow was generated with built-in ImageGen using the original
Rocky Snow source and the approved Snow export as references.

> Use case: precise-object-edit for a 64×64 floor material. Input 1 is the existing blue Rocky Snow tile and defines the composition. Input 2 is the approved plain powder Snow tile and defines the snow background color and grain. Create a separate Powdery Rocky Snow variant. Preserve the six stone positions, approximate silhouettes, scale, granular pixel-art style, top-down orthographic view and edge-to-edge square. Replace the blue rippled snow around the stones with the faint cloudy off-white powder from input 2, close to RGB 238, 242, 252, with quiet nearly neutral blue-gray variation. Keep the rocks legible in muted medium gray, with small gentle neutral contact shadows. The entire background including its corners must resemble the plain powder Snow. No directional blue streaks, white rims around the tile, new rocks, visible tile outline, big drifts, perspective, text, or objects. Match opposite borders for repeated tiling and keep the stone placement away from tile edges. Output only one square texture, meant to read clearly after area downsampling to 64 by 64.
