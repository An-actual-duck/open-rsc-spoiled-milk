#!/usr/bin/env bash
# Rebuild the approved cloth layers in isolation and check the live NPC renderer.
set -euo pipefail
unset DISPLAY WAYLAND_DISPLAY
dir=dev/myworld/assets/authoring/equipment/ninja-ranks
out=$(python3 scripts/workspace-layout.py path art ninja-ranks --mkdir)
mkdir -p "$out"/{src,classes}
git archive dcf9144990018206c978631cda0187af2ea7a876:dev/myworld/assets/authoring/equipment/ninja | tar -x -C "$out/src"
cp="$out/classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$out/classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$out/classes" @"$out/classes/sources" "$out/src/NinjaFitting.java" "$dir"/*.java
ln -sfn "$PWD/runtime-contract" "$out/classes/map-runtime"
java -Djava.awt.headless=true -Dbases=true -cp "$cp" orsc.NinjaFitting "$out"
node "$out/src/front.mjs" "$out"
java -Djava.awt.headless=true -cp "$cp" orsc.NinjaRanks "$out" "$@"
cp "$dir/index.html" "$out/"
