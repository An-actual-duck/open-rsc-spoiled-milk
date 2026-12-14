#!/usr/bin/env bash
# From repo root after building both jars. No pilot flags or external map classpath.
set -eo pipefail
dir=$(python3 scripts/workspace-layout.py path tests multistory-release --mkdir)
cl="$dir/classes";mkdir -p "$cl"
jar=Client_Base/Open_RSC_Client.jar
package=server/$(python3 -c 'import json;print(json.load(open("Client_Base/world-builder-configs/installed-client.json"))["packageRelativePath"])')
fixture=$(python3 tests/myworld/multistory/tower.py "$package" "$dir")
javac -proc:none -cp "$jar" -d "$cl" tests/myworld/multistory/{TowerFixture,UpperWorldFixture,ExteriorBake,StreetModelsFixture,AscentFixture,LowerViewFixture,FloorShadingFixture}.java
for mode in false true;do
  opts=(-Xmx1g -Djava.awt.headless=true -Dspoiledmilk.browserWorldStreaming="$mode" -cp "$cl:$jar")
  java "${opts[@]}" -Dtest.meshSignatures=true orsc.graphics.three.UpperWorldFixture > "$dir/$mode.signatures"
  tail -1 "$dir/$mode.signatures"
  java "${opts[@]}" orsc.graphics.three.ExteriorBake
done
cmp "$dir/false.signatures" "$dir/true.signatures"
java "${opts[@]}" orsc.graphics.three.TowerFixture "$fixture" --installed
java "${opts[@]}" orsc.graphics.three.AscentFixture
java "${opts[@]}" orsc.LowerViewFixture
java "${opts[@]}" orsc.FloorShadingFixture
timeout 30 java "${opts[@]}" orsc.StreetModelsFixture
cp="$cl:server/core.jar:server/lib/*"
javac -proc:none -cp "$cp" -d "$cl" tests/myworld/multistory/LowerSceneryFixture.java
java -cp "$cp" com.openrsc.server.model.world.region.LowerSceneryFixture
python3 tests/myworld/test-browser-region-build.py|tail -1
python3 tests/myworld/test-browser-animated-chunks.py --client-jar "$jar"|tail -2

mkdir -p "$dir/rebake/map-runtime"
rt="$dir/rebake/map-runtime"
python3 scripts/prepare-upper-views.py "$package" "$rt"
java -Xmx1g -Djava.awt.headless=true -cp "$dir/rebake:$cl:$jar" orsc.graphics.three.ExteriorBake "$rt/upper-exteriors.bin"
java -Xmx1g -Djava.awt.headless=true -cp "$cl:$jar" orsc.graphics.three.TowerFixture "$fixture" "$rt/building-pilot.bin"|tail -2
for file in "$rt"/*.bin; do name=$(basename "$file"); echo "$name";unzip -p "$jar" "map-runtime/$name" |cmp "$file" -;done
unzip -p server/core.jar map-runtime/upper-views.bin|cmp "$rt/upper-views.bin" -
echo MATCH
