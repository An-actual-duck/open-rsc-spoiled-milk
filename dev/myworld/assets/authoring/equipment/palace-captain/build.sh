#!/usr/bin/env bash
# Run from the Core root. Render into the art workspace without touching live definitions.
set -euo pipefail
src=dev/myworld/assets/authoring/equipment/palace-captain
out="$(python3 scripts/workspace-layout.py path art palace-captain --mkdir)"
mkdir -p "$out"/{standard,captain,source,classes}
samurai=dev/myworld/assets/authoring/equipment/samurai
git archive 1b8182e44be9b61e6f3d8094ea4c6b9a7e093105:"$samurai" SamuraiFitting.java armor.mjs | tar -x -C "$out/source"
classes="$out/classes"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$out/source/SamuraiFitting.java" "$src"/*.java
ln -sfn "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Xmx1400m -Dbases=true -cp "$cp" orsc.SamuraiFitting "$out/standard"
node "$out/source/armor.mjs" "$out/standard"
for piece in cuirass tassets bracers greaves; do
    cp -R "$out/standard/$piece" "$out/captain/"
done
node "$src/kabuto.mjs" "$out"
java -Djava.awt.headless=true -Xmx1400m -cp "$cp" orsc.CaptainReview "$out"
cp "$src/index.html" "$out/"
printf '%s\n' "$out/index.html"
