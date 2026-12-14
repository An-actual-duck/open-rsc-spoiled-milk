# Slayer Tower geometry pilot

Run from the Core worker with an exported package containing the generation 9054 tower layout. Pass the package directory containing manifest.json. The script checks page hashes and writes six detached sectors to the test directory. Only the roof bytes move in the detached copy. These files are test inputs and cannot be installed as a map.

```sh
set -e
out=$(python3 scripts/workspace-layout.py path tests multistory-tower --mkdir)
fixture=$(python3 tests/myworld/multistory/tower.py "$package" "$out")
./scripts/build-client.sh
jar=Client_Base/Open_RSC_Client.jar
javac -cp "$jar" -d "$out" tests/myworld/multistory/TowerFixture.java
java -Djava.awt.headless=true -cp "$out:$jar" orsc.graphics.three.TowerFixture "$fixture"
```

Expected manifest digest for the first run is
`9641306c3b33cc29ab71028a68dda5162951d7db8a2fec8634d6c5c1f0e412fb`.
Highwall record 8 defines a 275-unit rise above the 384-unit ground base.
The resulting six wall meshes span 384 through 2034. The separate cap begins at 2034.
The fixture checks the native mesh, prepared query vertex round trip, selection of retained meshes across ten climbs and descents, and rejection of an intermediate roof.

## Limits and next integration

This is an isolated geometry test. It does not submit GPU draws, run stair packets, attach floor surfaces or render actors. Prepared query storage excludes render effects and cannot establish GPU cost. The detached builder requires one isolated flat sector, one support type and a single roof. Run it during preparation, never in the frame loop.

The native client clears the static presentation on a signed scope change in PacketHandler. BrowserWholeZoneBaker and BrowserWholeRamBaker loop over presentation planes 0 through 2. BrowserWholeOverworldZone.filter suppresses ordinary world meshes on those planes. Keep the building's story indices independent of those keys. Before enabling presentation, assign one owner of the original walls and roof per view to prevent duplicates. Preserve indoor coverage when moving the roof. Test visibility and camera transforms in both clients with the same package revision before considering this playable.
