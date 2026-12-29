#!/usr/bin/env bash
# Run from the Core root. All definitions and appearance IDs are process-local.
set -euo pipefail
src=dev/myworld/assets/authoring/equipment/shopkeeper
out="$(python3 scripts/workspace-layout.py path art shopkeeper-outfit --mkdir)"
classes="$(mktemp -d "$out/classes.XXXXXX")"
donor=dev/myworld/assets/authoring/equipment/citizen
# The citizen masters can be reviewed independently before the two art branches meet.
if [[ ! -f "$donor/CitizenWalk.java" ]]; then
    donor="$classes/citizen"
    mkdir -p "$donor"
    git archive 764b408cedff9a5daa4d23f9097eb5186b4d0875:dev/myworld/assets/authoring/equipment/citizen CitizenArt.java CitizenWalk.java | tar -x -C "$donor"
fi
cp="$classes:PC_Client/lib/*:PC_Client/lib/lwjgl/*:Client_Base/src"
find Client_Base/src PC_Client/src -name '*.java' > "$classes/sources"
javac -proc:none -encoding UTF-8 -cp "$cp" -d "$classes" @"$classes/sources" \
    "$donor"/Citizen{Art,Walk}.java "$src"/*.java
ln -s "$PWD/runtime-contract" "$classes/map-runtime"
java -Djava.awt.headless=true -Xmx1400m -cp "$cp" orsc.ShopkeeperFitting "$out"
cp "$src/index.html" "$out/"
if command -v ffmpeg >/dev/null; then
    (
        cd "$out"
        for n in 0 1 2; do
            ffmpeg -v error -y -i steps.png -vf "crop=960:306:0:$((306*n))" "stride-$n.png"
        done
        printf 'file stride-%s.png\n' 0 1 2 1 > cycle.txt
        ffmpeg -v error -y -r 6.25 -f concat -i cycle.txt \
          -filter_complex 'split[a][b];[a]palettegen[p];[b][p]paletteuse=dither=none' -loop 0 shopkeeper-walk.gif
    )
fi
printf '%s\n' "$out/index.html"
