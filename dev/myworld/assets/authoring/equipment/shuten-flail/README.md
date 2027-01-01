# Shuten's flail

Native equipment layer 4, matching the greatsword grip on the five 64×102
views and the three 84×102 combat frames. Keep the base actor, stance,
foot line, hand and opposite-step mirroring unchanged. Frame 0 of each
walking triplet is the standing pose. The camera sees his right hand on the left
from the front, in front of his body in profile and behind the body in
the back views. The player renderer owns occlusion.

The long lacquered haft ends in a brass eye above the fist. A short
chain suspends the oversized dark spiked iron ball from Shuten's flail.
Carry its weight outside the legs. It trails the hand in motion, rises
behind the grip during the windup, then swings out on the final strike.
Use the Shuten-doji combat sheet for the brass, iron and spikes, and the
mace reference 02150 for icon scale on the 48×32 inventory canvas.

Run from Core with a JDK, passing the directory for the native exports.
The numbered children go to runtime/sprites/equipment/shuten-flail/numbered.
The icon goes to runtime/sprites/items/inventory-ground/weapons.

```
python3 scripts/workspace-layout.py path art shuten-flail --mkdir
javac -d output/art/shuten-flail dev/myworld/assets/authoring/equipment/shuten-flail/Flail.java
java -Djava.awt.headless=true -cp output/art/shuten-flail Flail output/art/shuten-flail
```
