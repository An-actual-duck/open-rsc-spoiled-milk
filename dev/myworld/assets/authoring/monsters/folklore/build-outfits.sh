#!/usr/bin/env bash
# Build the approved body-part layers with the original offline fitting tools.
set -euo pipefail
work=${1:?Expected build directory}
mkdir -p "$work"/{classes,source,fits}
cp="$work/classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' | sort > "$work/sources"
for pair in dcf9144990018206c978631cda0187af2ea7a876:ninja 1b8182e44be9b61e6f3d8094ea4c6b9a7e093105:samurai d5520677e29a29fc086ff49007698194b6c06369:temple-caster; do
    id=${pair#*:}
    rev=${pair%:*}
    git archive "$rev:dev/myworld/assets/authoring/equipment/$id" |
        (mkdir -p "$work/source/$id" && tar -x -C "$work/source/$id")
    echo "$rev" > "$work/source/$id/revision.txt"
done
# Save the NPC frames already captured by the ninja's player/NPC equality test.
# Instrument the isolated copy only. Keep the archived source unmodified.
grep -q 'BufferedImage npc=capture(W,true);' "$work/source/ninja/NinjaFitting.java"
sed '/BufferedImage npc=capture(W,true);/a\            ImageIO.write(npc,"png",out.resolve("npc-"+d+"-"+phase+".png").toFile());' \
    "$work/source/ninja/NinjaFitting.java" > "$work/NinjaFitting.java"
# Fitting tools normally read their preview templates from the source tree.
for java in "$work/source/samurai/SamuraiFitting.java" "$work/source/temple-caster/TempleFitting.java"; do
    cp "$java" "$work/"
done
sed -i 's|Paths.get("dev/myworld/assets/authoring/equipment/|Paths.get(System.getProperty("fitting.source"), "|g' "$work/"*Fitting.java
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$work/classes" @"$work/sources" \
    "$work/"*Fitting.java
ln -sfn "$PWD/runtime-contract" "$work/classes/map-runtime"
fit() {
    local id=$1 class=$2 script=$3 dest="$work/fits/$1"
    mkdir -p "$dest"
    java -Dfitting.source="$work/source" -Djava.awt.headless=true -Xmx1g -Dbases=true -cp "$cp" "orsc.$class" "$dest"
    node "$work/source/$id/$script" "$dest"
    java -Dfitting.source="$work/source" -Djava.awt.headless=true -Xmx1g -cp "$cp" "orsc.$class" "$dest"
}
fit ninja NinjaFitting front.mjs
fit samurai SamuraiFitting armor.mjs
fit temple-caster TempleFitting robes.mjs
