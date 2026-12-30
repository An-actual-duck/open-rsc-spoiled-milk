#!/usr/bin/env bash
# Run offline from the Core root. Retain the reviewed art revisions.
set -euo pipefail
src=dev/myworld/assets/authoring/equipment
out="$(python3 scripts/workspace-layout.py path art cloth-fits --mkdir)"
mkdir -p "$out"/{classes,source,commoner,ninja,temple}
git archive 764b408cedff9a5daa4d23f9097eb5186b4d0875:"$src/citizen" CitizenArt.java CitizenWalk.java | tar -x -C "$out/source"
git archive 3c0b5261796e741059ebe59e99a25c6fc121640b:"$src/shopkeeper" ShopkeeperArt.java ShopkeeperFitting.java | tar -x -C "$out/source"
git archive 51d8d155f7d748425b64913d1f0ad690a4b9b177:"$src/city-formal" CityArt.java CityFitting.java | tar -x -C "$out/source"
git archive dcf9144990018206c978631cda0187af2ea7a876:"$src/ninja" NinjaFitting.java front.mjs idle.mjs walk.mjs combat.mjs | tar -x -C "$out/source"
git archive d5520677e29a29fc086ff49007698194b6c06369:"$src/temple-caster" TempleFitting.java robes.mjs | tar -x -C "$out/source"
classes="$out/classes"
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" "$out/source"/*.java "$src/capital-population/CommonerCombat.java" "$src/cloth-fits"/*.java
ln -sfn "$PWD/runtime-contract" "$classes/map-runtime"
jvm=(java -Djava.awt.headless=true -Xmx1400m -cp "$cp")
"${jvm[@]}" -Dbases=true orsc.NinjaFitting "$out/ninja"
node "$out/source/front.mjs" "$out/ninja"
"${jvm[@]}" -Dbases=true orsc.TempleFitting "$out/temple"
node "$out/source/robes.mjs" "$out/temple"
"${jvm[@]}" -Droyal=true orsc.ClothReview "$out" royal
"${jvm[@]}" orsc.ClothReview "$out" formal
"${jvm[@]}" orsc.ClothReview "$out" common
"${jvm[@]}" orsc.ClothReview "$out" review
cp "$src/cloth-fits/index.html" "$out/"
# Catch stale runtime art or a server definition with a mismatched outfit.
diff -qr "$out/merchant/female/jacket" dev/myworld/assets/runtime/sprites/equipment/merchant-jacket-female/numbered
python3 - <<'PY'
import json
with open("server/conf/server/defs/CapitalMerchantNpcDefs.json") as data:
    merchants = json.load(data)["npcs"]
for npc in merchants:
    start = npc["sprites6"]
    expected = 1393 + (start - 1380) // 3 if npc["sprites2"] == 4 else start + 1
    if npc["sprites7"] != expected:
        raise ValueError("Mismatched jacket on " + npc["name"])
PY
