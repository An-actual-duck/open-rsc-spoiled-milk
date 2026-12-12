# Mystic Blue Dragon

Approved December 9 movement and attacks. The rear diagonal uses the revised
three-quarter stride. The attacks are frost breath and the standing overhead cast.
Export each direction from its Aseprite master with the file stem and suffixes
-0.png through -2.png. Use attack-0.png through attack-2.png for breath and
cast-1.png through cast-3.png for the spell.

Run `javac -d "$out" PackDragon.java` followed by
`java -cp "$out" PackDragon "$exports" "$sheet"` with the destination pointing
to runtime/sprites/npcs/slayer-monsters/mystic-blue-dragon.png. Movement key 1
is idle. Both attack columns extend 109 pixels forward from the native profile.
The separate ground effect uses the Pimen Ice VFX 6 strip in the animation catalog.
