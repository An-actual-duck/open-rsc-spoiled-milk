#!/usr/bin/env bash
# Run offline from the Core root. Retain the reviewed art revisions.
set -euo pipefail
src=dev/myworld/assets/authoring/equipment
out="$(python3 scripts/workspace-layout.py path art capital-population --mkdir)"
mkdir -p "$out"/{classes,source,commoner,guard}
git archive 764b408cedff9a5daa4d23f9097eb5186b4d0875:"$src/citizen" CitizenArt.java CitizenWalk.java | tar -x -C "$out/source"
git archive 3c0b5261796e741059ebe59e99a25c6fc121640b:"$src/shopkeeper" ShopkeeperArt.java ShopkeeperFitting.java | tar -x -C "$out/source"
git archive 1b8182e44be9b61e6f3d8094ea4c6b9a7e093105:"$src/samurai" SamuraiFitting.java armor.mjs | tar -x -C "$out/source"
classes="$out/classes"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$out/source"/*.java "$src/capital-population"/*.java "$src/cloth-fits/ClothFit.java"
ln -sfn "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Xmx1400m -Dbases=true -cp "$cp" orsc.SamuraiFitting "$out/guard"
node "$out/source/armor.mjs" "$out/guard"
java -Djava.awt.headless=true -Xmx1400m -cp "$cp" orsc.PopulationReview "$out"
cp "$src/capital-population/index.html" "$out/"
