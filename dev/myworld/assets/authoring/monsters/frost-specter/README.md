# Frost Specter

The approved Frozen Specter art uses five directions. Export each direction from
Aseprite as native RGBA PNGs named after its file stem with suffixes -0 through -2.
Frame 0 is idle. Alternate 1 and 2 while gliding. Export the scythe as swing-1.png
through swing-3.png and the ice cast as cast-1.png through cast-5.png.

Run `java PackSpecter.java EXPORT_DIRECTORY frost-specter.png` here with the output
path pointing into runtime/sprites/npcs/slayer-monsters. Each row is 130 pixels tall.
The glide and cast offsets preserve the hover height beside the wider scythe pose.
The final cell repeats the last cast frame for rectangular packing only.
