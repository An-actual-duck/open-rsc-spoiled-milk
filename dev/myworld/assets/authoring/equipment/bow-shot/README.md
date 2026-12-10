# Bow shot

The Classic combat profile uses an 84 × 102 native canvas. The feet stay in their original frame-17 stance. Both profiles use the player renderer’s combat mirroring. The wooden bow and the Leaching bow share their construction and use their equipped appearance colors. The Leaching bow keeps its red string.

The lift brings the grip to chest height with an arrow nocked. The draw extends the bow hand and brings the string hand toward the cheek. The release keeps the bow hand planted while the string straightens and the other hand follows through. The moving projectile takes over the arrow on release.

The arm map samples the current torso, sleeves, armour and gloves from their own combat sprite. Each column represents one phase. The three rows contain the torso, bow arm and drawing arm, in paint order. Red and green encode one-based source coordinates, with alpha zero for empty samples.

Regenerate the packaged files with `python3 dev/myworld/assets/authoring/equipment/bow-shot/build.py`.

The shortbow retains the full-length arrow and uses a shorter stave. Its held appearance is shared with the longbow, so the shot identifies its weapon family. Crossbows raise from the hip, brace against the shoulder and recoil on firing. They use a second arm map to keep one hand at the trigger and the other under the stock. The four crossbow profiles sample the existing native side artwork to preserve the stock, limb shapes and material masks, including the three god variants.
