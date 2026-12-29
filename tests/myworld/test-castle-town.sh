#!/usr/bin/env bash
# Run after scripts/build-server.sh and scripts/build-client.sh.
set -euo pipefail
cd "$(dirname "$0")/../.."
python3 scripts/install-capital-roofs.py --check
dest=$(python3 scripts/workspace-layout.py path builds castle-town --mkdir)
cp="$dest:Client_Base/Open_RSC_Client.jar:server/core.jar:server/lib/*:PC_Client/lib/*"
javac -proc:none -d "$dest" -cp "$cp" tests/myworld/{DockSupportNativeTest,CastleTownNativeTest}.java
java -cp "$cp" orsc.graphics.three.CastleTownNativeTest "$PWD"
