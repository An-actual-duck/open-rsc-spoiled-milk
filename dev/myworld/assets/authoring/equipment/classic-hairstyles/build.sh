#!/usr/bin/env bash
# Run from Core root. Use the same native client fitting harness as the citizens.
set -euo pipefail
src=dev/myworld/assets/authoring/equipment
out="$(python3 scripts/workspace-layout.py path art classic-hairstyles --mkdir)"
mkdir -p "$out"/{classes,source,atlas,heads}
git archive 764b408cedff9a5daa4d23f9097eb5186b4d0875:"$src/citizen" CitizenArt.java CitizenWalk.java | tar -x -C "$out/source"
git archive 3c0b5261796e741059ebe59e99a25c6fc121640b:"$src/shopkeeper" ShopkeeperArt.java ShopkeeperFitting.java | tar -x -C "$out/source"
classes="$out/classes"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$out/source"/*.java "$src/classic-hairstyles"/*.java
ln -sfn "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Xmx1500m -cp "$cp" orsc.Look "$out"
cp "$src/classic-hairstyles/index.html" "$out/"
