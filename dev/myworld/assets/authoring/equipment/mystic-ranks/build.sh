#!/usr/bin/env bash
# Rebuild the approved layered temple caster and verify the registered NPCs headlessly.
set -euo pipefail
unset DISPLAY WAYLAND_DISPLAY
src=dev/myworld/assets/authoring/equipment
out=$(python3 scripts/workspace-layout.py path art mystic-ranks --mkdir)
mkdir -p "$out"/{src,classes}
git archive d5520677e29a29fc086ff49007698194b6c06369:"$src/temple-caster" TempleFitting.java robes.mjs | tar -x -C "$out/src"
git archive dcf9144990018206c978631cda0187af2ea7a876:"$src/ninja" NinjaFitting.java | tar -x -C "$out/src"
cp="$out/classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$out/classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$out/classes" @"$out/classes/sources" "$out/src/"*.java "$src/ninja-ranks/NinjaRanks.java" "$src/mystic-ranks/"*.java
ln -sfn "$PWD/runtime-contract" "$out/classes/map-runtime"
jvm=(java -Djava.awt.headless=true -cp "$cp")
"${jvm[@]}" -Dbases=true orsc.TempleFitting "$out"
node "$out/src/robes.mjs" "$out"
for part in cap robe hakama sleeves shoes; do
  dest="dev/myworld/assets/runtime/sprites/equipment/temple-$part/numbered"
  if [[ ${1:-} == --install ]]; then
    mkdir -p "$dest"
    cp "$out/$part/"*.png "$dest/"
  fi
  diff -qr "$out/$part" "$dest"
done
"${jvm[@]}" orsc.MysticRanks "$out"
cp "$src/mystic-ranks/index.html" "$out/"
