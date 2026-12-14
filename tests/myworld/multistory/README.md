# Upper-world rendering

## Release verification

Build the server and the release client, then run `bash tests/myworld/multistory/verify-release.sh` from the repository root. It uses the packaged assets without experimental flags, rebuilds the geometry separately and compares all four files byte for byte. Run this again on the scoped release source. A changed map requires review and a matching bake. Never reuse the previous manifest hash.

The shared floor index lives in runtime-contract. The three client files live in dev/myworld/assets/runtime/world/multistory. Both clients request lower views by default. Older servers can reject the new support probe, so clients reconnect once with the original streaming action before sending credentials. Older clients keep receiving the original stream. Set -Dspoiledmilk.lowerViewPilot=false on both ends to disable lower views for comparison.

## Geometry development (UPV1, UPT2, packet 169 version 8)

Use a matched server and client. Browser and desktop request staged actions 12 and 13. Standard clients use 6 and 7. The tower keeps its BSK8 geometry. The map-wide index uses the same manifest as the server and client. The compressed terrain companion belongs only on the client. No additional terrain or gameplay interactions are registered on the active plane.

Run these steps after the normal server and client builds. Use a separate private directory. The commands below test the general geometry independently of the tower resource.

```sh
set -e
out=$(python3 scripts/workspace-layout.py path tests multistory-tower --mkdir)
general="$out/general"
python3 scripts/prepare-upper-views.py "$package" "$general/map-runtime"
mkdir -p "$general/test"
jar=Client_Base/Open_RSC_Client.jar
javac -proc:none -cp "$jar" -d "$general/test" tests/myworld/multistory/UpperWorldFixture.java tests/myworld/multistory/ExteriorBake.java
pilot() {
    java -Xmx1g -Djava.awt.headless=true -Dspoiledmilk.lowerViewPilot=true -cp "$general:$general/test:$jar" "orsc.graphics.three.$@"
}
pilot ExteriorBake "$general/map-runtime/upper-exteriors.bin"
pilot ExteriorBake
java -Xmx1g -Djava.awt.headless=true -Dspoiledmilk.lowerViewPilot=true -cp "$general:$general/test:$jar" orsc.graphics.three.UpperWorldFixture
```

UPX1 is the client-only street view. Bake it from the matched level 1 and 2 terrain pages, using the exact client definitions intended for play. A second invocation in a new JVM reads the result, sweeps sectors and checks building cutaway, camera occlusion, restoration and origin changes. The doorway map yields 122 connected groups and 18,639 faces. Open decks and the dedicated tower are separate. A missing exterior file leaves the lower-world pilot available.

The street cutaway uses the occupied footprint and the segment from the player to the camera. Hide Roofs suppresses the caps while retaining upper walls. Check (131,668,0) outside Lumbridge Castle, (139,665,0) inside and the foreground at (143,532,0) in Varrock. Turn the camera away and back. Headless checks cover both roof settings, reuse after a second visit, and rebuilding after crossing sectors.

For private play include the general directory on the client classpath and its map-runtime/upper-views.bin under the same path on the server classpath. Include the tower resource below for the dedicated six-story case. Build again when the map changes.

On the doorway revision 144 first-floor and 36 second-floor components are supported. Five cross sector boundaries. The mesh fixture exercises all 94 level/sector pairs in 69 sectors. Run the visibility and density fixture from the same shell after building the server.

```sh
cp="$general:$general/test:server/core.jar:server/lib/*"
javac -proc:none -cp "$cp" -d "$general/test" tests/myworld/multistory/LowerSceneryFixture.java
java -cp "$cp" com.openrsc.server.model.world.region.LowerSceneryFixture
```

### Special locations

- Zanaris uses its own signed level 10. See `ZanarisLocation` and the exit in `Ladders`. Never project the swamp into it.
- The staff room uses packed Y 1639–1643, corresponding to (64–80, 695–699, 1) above Al Kharid. It has effective support walls but belongs to a separate space per `Point.inModRoom()`. Suppress lower subscriptions and presentation there.
- The two disconnected patches near (1,6) and (23,41) have authored elevation 110 above blank terrain and no linked placements. Their purpose is unconfirmed. The isolated battlement at (594,547,1) has no entrance. Keep these three footprints opaque pending evidence.
- For the remaining cases, match up/down ladders even when the ladder occupies a cut-out, and check diagonal or slightly offset support walls. Examples include Flynn’s shop, Thormac’s tower, the Guthix altar room, the village at (458,755) and the paired castle towers at (583,664) and (595,664).
- Gnome platforms use repeated models across stories. Use native model vertex differences for the deck height. The agility swing joins (693,506,2) to (685,508,2) per `GnomeAgilityCourse`. The UPT2 companion contains a terrain-only mask for open decks, including the wooden section of that course. Actors and scenery remain subject to strict coverage. Ship the matching reader and regenerated companion together.
- When the 72×72 region exceeds its 639 scenery entries plus origin word, keep the nearest objects to its snapped centre, breaking ties by packed entry. The density fixture checks both traversal orders, both levels and a subsequent small sample.

The private visual sample covers Lumbridge (135,661,1 and 137,665,2) and Varrock (143–144,528,1). Direct placements test the destination renderer independently of stair routing. Check live stair interactions separately. The regular lower world uses a retained 3×3 sector surface, bounded scene objects and local actor samples. A one-tile terrain edge closes diagonal cuts. Covered actors stay excluded.

## Earlier tower build (BSK8, packet 169 version 7)


The owner approved the entrance pilot. Rebuild the observer and server together for wider coverage. That build used staged actions 10 and 11. Normal clients continue using 6 and 7. Earlier numbered checkpoints below describe their original builds.

The detached writer verifies all five neighbors on the mapped sides. It handles the version 1 sector at (1,8), resolves water overlays using the ground renderer and checks three sub-tile positions per face against ground elevations. The six pages supply 96 × 144 vertices, or 95 × 143 tile intervals before coverage masking. X below zero is outside this map. The private package contains 21,308 faces and is 2,327,404 bytes. The terrain remains a bounded tower resource. It does not load arbitrary buildings.

The observer requests no lower gameplay roster. A 72 × 72 scenery window advances every eight tiles. Sixteen-tile client cells retain unchanged object meshes. The 16-bit object count reserves 65535 for unchanged. Each sorted four-byte word contains a linear tile address in the high half and direction plus object ID in the low half. Ground begins at (0,384), stride 96. Four 48 × 48 upper pages starting at (0,432) follow the 13,824 ground addresses. At the 640-object cap a full roster with 32 players, 32 NPCs and 32 drops uses at most 4,785 payload bytes. Live actors retain the tighter 16 by 22 tile radii and existing visibility rules.

A private desktop observer at (22,472,5) received 401 scenery entries with a walking guest at Y 478. Four cardinal camera views were captured in output/reviews/tower-wide/play/client/angle0.png through angle3.png. Use output/reviews/tower-wide/start.py for a local replay. The paired Chrome observer and desktop guest also passed login. At X 37, Y 472 a controlled loop of ten 5–4–5 round trips held reported GPU geometry at 58,638,904 bytes on 5 and 58,734,952 on 4. Four chunk uploads still occurred per switch. This is a residency check, not a timing or smoothness claim. See wide/browser/loop-times.txt and gpu-frames.json in the multistory-tower test directory. The wide review index includes all four standalone views and one Chrome capture.

Run from the Core worker with an exported package containing the generation 9054 tower layout. Pass the package directory containing manifest.json. The script checks page hashes and writes six detached sectors to the test directory. The detached copy moves roof bytes and matches the four doorway headers installed on level 4. These files are test inputs and cannot be installed as a map.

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

## Private in-game preview

The normal build has no tower resource. To opt in, continue from the commands above with an isolated JAR and its own client directory.

```sh
java -Djava.awt.headless=true -cp "$out:$jar" orsc.graphics.three.TowerFixture "$fixture" "$out/private/map-runtime/building-pilot.bin"
cp "$jar" "$out/private-preview.jar"
jar uf "$out/private-preview.jar" -C "$out/private" map-runtime/building-pilot.bin
java -Djava.awt.headless=true -cp "$out:$out/private-preview.jar" orsc.graphics.three.TowerFixture "$fixture" --installed
```

The writer pins six reviewed input hashes. The preview applies only to the installed 0.5.0 package with manifest digest
`7e2729e5a56b51519279267a9219a9e44fc09d3c3abcb953389ea274e3814674`.
Its ground and first four upper sectors match the test inputs byte for byte. The top floor differs only in the roof bytes. Use the same private artifact for browser preparation and standalone testing. Never replace a released JAR or server package.

The shared ground mesh supplies the original ground walls. The additional surfaces use roof visibility and retain their wall, floor or roof material. The browser baker skips redundant stacked walls in this sector on planes 1 and 2. The exterior alone requires no server changes. See below for the two-player test.

Test on a disposable private account with roofs shown. Approach from (22,479,0). An unranked player must remain outside. Fledgling standing after completing the introduction permits entry. Check that (22,474,0) shows the exterior, (22,473,0) reveals the interior and walking back restores the exterior. Confirm the original character's roof preference is unchanged when the pilot is absent.

## Evidence and limits

Standalone OpenGL and Firefox World Streaming both showed the six-story exterior and ground-floor interior. Firefox passed the rank refusal, enter and exit sequence. A single-sector BrowserWholeZoneBaker run produced 34,428 ground indices and no redundant plane 1 or 2 world indices. The baseline produced 15,870, 1,650 and 1,896 respectively. The bake checks geometry only. Full delivery and timing tests are outstanding.

This first building is a flat, isolated single-sector structure with one support type. The merged upper surfaces follow global roof visibility. Floor openings preserve the authored void tiles. Upper-floor scenery, independently visible neighboring buildings, stair retention and camera height are still pending. The previous cutaway test proves mesh reuse in isolation. The native client still clears static presentation on a signed scope change in PacketHandler.

## Two-player street pilot checkpoint

Rebuild both sides and regenerate the private preview JAR above. Format BSK7 carries per-face coverage and shaded terrain from three hash-checked neighboring sectors of the installed map. Regenerate the binary after upgrading. Use a disposable local streaming server with the matching map and set `-Dspoiledmilk.lowerViewPilot=true` on the server and observing JVM. Leave the flag off for unrelated builds. Staged actions 8 and 9 request browser and desktop lower views respectively. The observer receives bounded visual samples on 169. Regular gameplay rosters stay on the active level.

The desktop test used a zoomed-out observer at (22,472,5) and a second signed-in player walking between (19,478,0) and (25,478,0). The observer drew the moving player while the normal client roster remained at one. Closing the second client cleared the visual sample. Level 1 also showed movement after accounting for the split sector. The test used controlled level changes and a direct upstairs login. The private fixture and capture are under output/tests/multistory-tower/live01 on the worker.

## Street and visibility checks

The private fixture bakes a 72 by 80 tile area. The lower scene includes the terrain, tower structure and live entrance scenery. The blue sky or dark margin beyond that extent is the end of the fixture. No live map or editor save changes. Standalone uses a separate lower-surface depth bound to put the black backdrop below the landscape without modifying the playable height grid.

The offline writer checks the entrance, covered room, street-facing wall and stair opening. The installed test also copies the detached windows for levels 1 and 5 and verifies active floor targeting, including the 16-tile offset on level 1. Lower geometry under continuous floors is removed from the upstairs draw, with a one-tile ground margin at exposed edges to support diagonal walls. Diagonal walls themselves are retained conservatively.

The private run under output/tests/multistory-tower/live02 used controlled level changes and login upstairs. Check landscape.log for separate movement and regular roster counts, and landscape1.png through landscape5.png for the views. For Firefox, stage the same private JAR, set the Java pilot property in that stage only and connect World Streaming to the private test server. Check the entrance from level 5 with the camera zoomed out. Right-click the walker, empty air and a solid upstairs floor separately.

Browser and desktop smoothness, more camera angles, continuous traversal between stairs, effects and wider scenery coverage remain open. Do not ship this fixture as a general building system.

Firefox World Streaming verified the view from level 5 against the second desktop client. In output/tests/browser-gameplay-spike/tower-live-02 compare actor-before.png (walk action over the street) with blocked.png (no action over the walker at 25,478,0), active.png (normal menu on the occupied floor) and resumed.png (movement resumed). These are controlled private tests with the camera zoomed out. The active terrain grid still owns all movement.

## Upper staircase and retention

Use a disposable Hero-ranked character at (6,471,4). Select Go up on object 43 at (6,472,4), check arrival at (6,475,5), then select Go down on object 44 at (6,472,5). Verify return to (6,471,4). Test the actual object command because a forced floor change bypasses both quest interception and Slayer access checks.

The installed fixture exercises all five upper cutaways across nine window placements and a return down the tower. In the standalone trace count lower mesh construction and non-object GL uploads separately. After visiting both levels, repeat ten up/down pairs. Expect no more lower builds or terrain and structure uploads for this pair. This does not measure total frame time, scenery or actor uploads.

Private evidence is in output/tests/multistory-tower/stairs01 (baseline.log and roundtrips.txt) and output/tests/browser-gameplay-spike/tower-live-02 (stairs-4.png, stairs-5.png and stairs-return.png). Desktop used an instrumented menu action. Firefox used pointer clicks with the uninstrumented private JAR.

## Camera and approach scenery

The private desktop camera trace used separate round trips on each staircase. For levels 0 through 4, set up at Y 471 and X 6 for even levels or 37 for odd levels. Use the real Go up and Go down commands. The upper landing is Y 475. The lower landing is Y 471. Verify the camera targets 180 units above the local ground and the entrance appears 275 units lower per story. The trace is in output/tests/multistory-tower/stairs01/camera.log, alongside cam-*-43.png and cam-*-44.png. Setup between staircases used the fixture teleport.

The preview includes 68 placements from the reviewed ground package in X 0–47 and Y 477–494. The offline fixture checks the placement digest and verifies the ground height grid. Only the private client with the lower view enabled draws these clones. The installed fixture checks their rebase and reuse with triangle models. See scenery-l1.png for the actual desktop models.

Firefox evidence in output/tests/browser-gameplay-spike/tower-live-02 includes scenery-before.png (walk action over the lower tree), scenery-blocked.png (same tree after excluding blank upper pages) and scenery-stairs.png (active stairs still offer Go down and Examine).

## Live entrance activity

Rebuild both sides. BSK7 includes the ground height samples needed for the approach. The private visual packet on 169 now uses version 6. It contains up to 32 appearances per kind, with transient actor keys, NPC types and item pictures. No local gameplay indices are allocated. The observer area remains restricted to the tower pilot. The street window is X 1–46, Y 475–494, narrowed to X 11–33 in rows 475 and 476 to exclude covered columns. The server also limits distance from the observer. Recheck upper coverage before changing the manifest gate.

```sh
javac -cp "$jar" -d "$out" tests/myworld/multistory/LowerViewFixture.java
java -Dspoiledmilk.lowerViewPilot=true -Djava.awt.headless=true -cp "$out:$jar" orsc.LowerViewFixture
python3 tests/myworld/test-layered-protocol-client-authority.py
```

On a disposable server stand at (22,472,1). Walk a second client along Y 478. Check NPC 871 at (23,475,0), public item 10 at (20,478,0) and item 21 at (24,482,0). Place a personal drop invisible to this observer at (24,477,0), a covered drop at (6,475,0) and an out-of-window drop at (22,496,0). Only the two public, exposed items should appear. Remove the items and switch levels. On ground level the ordinary roster takes over. Check entities.log in the stairs01 test directory and mixed-view.png, visible-npc.png, visible-coins.png and removed-coins.png in the tower-live-02 browser directory. The test covers the approach only. Other stories still require work.

## Scenery replacement and regrowth

BSK7 contains heights including the east edge and no baked scenery list. The server sends a sorted snapshot of visible ground scenery on context changes, on changes to the object list and periodically after 16 ticks. The private payload allows up to 192 placements. The count 255 means unchanged and zero clears the approach. The live layout is scoped to the active context. Each level retains independent eight-tile sections. The fixture replaces the pine at (24,487,0) with its stump and checks that exactly one mesh changes.

For a disposable test stand at (22,472,1), zoom out and observe the tree south of the path. On the private server use World.replaceGameObject with stump 4 and the original direction, then World.delayedSpawnObject with the original location. This exercises the same world mutations as woodcutting without rolling a chop. Verify the stump offers no action upstairs. Repeat with the stump in place before login.

In output/tests/multistory-tower/stairs01 see tree-history, tree-roles.log and tree-before.png, tree-cut.png and tree-after.png. The earlier desktop trace shows section 9 rebuilding twice, one new static upload for the stump and no terrain uploads after warmup. Animated object uploads continued separately. Browser images in output/tests/browser-gameplay-spike/tower-live-02 include the same three filenames plus tree-login.png and tree-login-regrown.png from a fresh login with BSK7.

### Intermediate stories and stair openings

Packet 169 version 6 carries a logical story per visual entry. Scenery packs X, row relative to 432, story, direction and object ID into 6/6/3/3/13 bits. The eight-tile cells now start at Y 432. Rebuild both endpoints together. The server indexes the nearest floor below an opening on the reviewed map. Ground stairs use overlay 8 even though the ground has no roof marker. The existing exterior pass still handles the south approach. The active down staircase supplies the flight model.

Use two private clients. For levels 1 through 5 place the observer at (X,471,level) with X 6 on odd floors or 37 on even floors. Place the guest at (X+1,473,level-1). Confirm the guest is visible through the stairwell. On the top flight walk to X+2 on the same row. Reposition the guest with the fixture to return, since stair collision blocks ordinary walking onto the stair model. The observer must lose and regain the guest without a gameplay target. Desktop evidence is in output/tests/multistory-tower/stairs01/flight-1.png through flight-5.png.

Also compare levels 4 and 5 above (30,446,3). From 4 the visual feed should include the public drop and the guest on 3, excluding personal items hidden from the viewer, items on 2 and items under adjacent floors. From 5 the level 4 opening is covered. Surrounding masonry can block the camera even when the column is open.

Firefox at (6,471,5) showed the guest on level 4. Right-click gave only the stairs actions. Walking to (8,473,4) cleared the guest and fixture placement restored it. See flight-visible.png, flight-menu.png, flight-covered.png and flight-return.png under output/tests/browser-gameplay-spike/tower-live-02. This checks projection and removal, not continuous stair traversal.

### Oblique stairwell checks

In Firefox with BSK7 and the version 4 feed, place the observer at the bottom of each flight separately. Use Go up and Go down through ordinary pointer input. All five pairs went from Y 471 to 475 and back to 471 on the correct levels. With the default camera, the upper landing looks through the far edge of the opening. Compare route-up1.png before and route-rise1.png after adding the interior shading. The guest on the lower stairs is still partially visible behind the steps. On the top landing turn the camera through both diagonals and descend again. See route-oblique5.png, route-reverse5.png, route-cross5.png and route-cross-down.png under output/tests/browser-gameplay-spike/tower-live-02.

The private mesh adds two triangles per exposed edge once per retained story. The fill uses the flat color fallback. No object, pathing wall or new interaction is created. The flood test excludes exterior air. The current tower only has single-story enclosed openings. A taller shaft needs per-edge depth before generalizing this to arbitrary maps. The lower entrance from level one can still show sky through the doorway, separate from the stairwell. Continuous walking between staircases and the outer edge of the landscape remain separate checks.

### Entrance and continuous tower walk

The door at (22,474,0) is just outside the street pass. Include closed 1337 or open 1338 with direction 6 once, respecting observer visibility and any existing projection from the tower sector. The installed fixture now includes that door alongside the 68 approach props and checks a door swap on level one and a stump swap on level five. Desktop evidence in stairs01 includes gate-level1.png and gate-level3.png. Firefox route-passage1.png shows the first landing with the door.

The original run reached the level 4 dragon room but could not reach the last staircase. The revised package adds closed double doors (1337, direction 6) anchored at (37,453,4) and (6,453,4). Four stone headers (215) replace high walls at X 37–38 and 6–7. The door objects own passage. Keep these placements and headers together on future editor exports.

    python3 -B tests/myworld/multistory/check-route.py server/world-builder/packages/c89888*/package

In Firefox start on the level 4 landing (37,475,4). Pass the tower room door, go north through the first double door, cross the northern rooms, pass south through the other double door and use the stairs at (6,472,4). Verified arrival at (6,475,5) without repositioning from the level 4 landing. Separate checks crossed each of the four lanes in both directions. See route-from4.png, route-north4.png, route-through-north.png, route-exit6.png and route-completed5.png in output/tests/browser-gameplay-spike/tower-live-02.

### Lower-floor combat and pickup check

Rebuild the private server and observer together for packet 169 v6. Each actor retains the v5 four bytes for the held layer, one-based projectile source slot (players then NPCs, zero for none) and projectile type. Attack facing plus one occupies the high nibble of direction. Only link actors on the same visible floor. LowerViewFixture checks pose continuity, duplicate samples, source reordering and disappearance.

Observe from (22,472,1) with a second, ordinary client at (21,478,0). Start a real NPC fight and check both actors animate. Separately inject an arrow update during the fight to isolate projectile rendering. This does not test bow firing or multi-stage spell effects. Place three public coins at the guest's feet, step aside, return and pick them up. Check both the upstairs view and the guest inventory.

Local evidence under output/tests includes multistory-tower/stairs01/combat-client.log for desktop poses and flight, pickup-proof.log in the same directory for the inventory change from 3 to 6 at tick 151, and browser-gameplay-spike/tower-live-02/route-coins-*.png and combat-00.png through combat-23.png for Firefox. Private loot visibility and a continuous climb to level 5 during combat still need testing.

### Ranged and magic follow-up

Use an attackable giant (61) for normal attacks. Bob (1) rejects regular player spell targeting. Observe from (22,472,1) with the caster at (22,478,0). Give the guest a shortbow and tin arrows, run RangeEvent and check all three bow poses, arrow flight, ammunition and target health. Separately use MagicCombatEvent with Acid Drop and verify travel followed by impact. Check an injected Frost Specter projectile (48) continues through both sheets after flight time reaches zero. Move the caster to (22,472,0) during playback and check the upstairs client drops the caster and sequence while retaining the visible giant.

Local desktop evidence in output/tests/multistory-tower/stairs01 includes giant-client.log and giant-state.log. Samples record attack frame, bow frame, remaining flight ticks, screen anchor, impact ticks and assigned sheet/frame. Server records include giant health and remaining ammunition. The injected effect isolates rendering and does not exercise the Specter's AI.

Check timed and permanent privacy together. Drop three guest-owned coins at (22,478,0) and a guest-owned personal NPC drop at (20,478,0). Move the guest aside. The level 1 observer should see only coins after the 64-second timeout. Return and collect the coins. Verify the inventory count and disappearance on the same server tick.

Firefox evidence under output/tests/browser-gameplay-spike/tower-live-02 includes route-loot-private.png, route-loot-public.png, route-loot-taken.png, acid-*.png and frost-*.png. In stairs01/lootcheck-state.log the visibility change occurred between 63,359 and 64,001 ms. Personal loot stayed private. In lootcheck-receipt.log tick 138 records inventory 0 to 3 and removal together.

### Lower-floor walking cadence

Rebuild both endpoints for private packet 169 v6. Full rosters include the actor's walking interval after the projectile byte. When the header tick duration is zero the packet instead has the last full sample's context, tick and level, a two-byte movement sequence, one byte of step count and up to 64 records of 12 bytes (transient key, X, Y, story, direction, walk milliseconds). A zero interval withdraws an actor without sending its hidden destination. Only full samples introduce actors. A delta cannot extend the full roster timeout. A full update for the same destination must preserve the in-progress stride.

Use an ordinary guest at (22,478,0) and observe at (22,472,1). Walk to X 30, then 14, then 22, waiting for arrival each time. Sample the guest local player and the upstairs visual at 5 ms intervals. In stairs01, walkbase-{client,guest}.log and walkfast-{client,guest}.log record time, roster tick, X and Z in 128-unit tiles, step frame, facing and anchor. Exclude the deliberate rests between legs. These are sampled character states, not displayed frames or a latency benchmark.

Across 32 tiles the old upstairs view had 11 changes of at least 128 units (largest 265). The new run had none (largest 6). The guest had none in either run (largest 9). The new observer advanced the walk counter by 799 against 800 on the guest. LowerViewFixture checks two steps within one roster, mid-step refresh, stale deltas, a turn, a speed change and visibility loss.

Firefox follow-up in output/tests/browser-gameplay-spike/tower-live-02 tracks the guest's blue shirt in walk-level1.txt and walk-level5.txt. The guest walked X 22 to 30 and back while the observer was staged separately on each level at (22,472). Zoom out on level 5 to see the street. The topcast images show Acid Drop fired at the giant. The walk-stair-close, walk-stair-hidden and walk-stair-restored captures show the guest in the level 4 opening, walking under cover and restored by fixture positioning. These checks do not prove a continuous climb.

Keep the test player's HITS level within normal bounds. An artificial 500 HP on the combat guest triggered an out-of-range experience lookup in its classic HUD after gaining XP. Repeat with 70 HP (walkconfirm logs) for normal combat and stairwell tests.

## Full tower traversal and GPU residency

Use the reviewed double-door fixture. Record a line every 400 ms containing epoch seconds, compact observer status JSON (online, x, y, level), then the street guest's WorldCoordinate. Start at (22,478,0), keep the guest walking between (13,478,0) and (31,478,0), and use the normal client actions below.

1. Enter at (22,474), open the wall at (6,469), and climb (6,472).
2. Open (38,469) and climb (37,472). Return through the upper door and cross to (6,472). Split the long walk on level 2 if it reaches the existing path length limit.
3. Climb to 3, open (38,469), take (37,472) to 4 and go through (38,469). Cross both double doors at (37,453) and (6,453). Climb (6,472) to 5.
4. Descend and immediately climb back ten times. Reverse the complete route to the starting tile.

Run `python3 tests/myworld/multistory/check-climb.py samples.log [frames.json]`. The optional browser diagnostic is an array of WebGL submission rows containing epoch ms, performance.now(), retained flag, width, height, calls, triangles, cumulative bytes, upload count and resident bytes. This checks traversal and guest positions independently of rendering. Inspect the pictures separately for visibility and clipping.

In the private desktop renderer, record terrain and object storage signatures on allocation, buffer deletions and lowerPresentation builds. The six-floor test reached 275 requested buffers against 256 slots. Ordinary LRU discarded 19 street buffers totaling 42,075,360 bytes. With inactive animation buffers reclaimed first, the controlled rerun at (22,472) retained all 224 immutable signatures through ten complete additional 0–5–0 cycles. Five lower meshes were constructed. Animated geometry still updates. Do not equate the controlled positioning test with walking the route. Local logs are under multistory-tower/stairs02 (baseline-client.log and retained2-client.log).

For the CPU check, count only static calls in buildResidentObjectChunkMeshMeasured. In stairs02/cpu-client.log a warm switch between 4 and 5 rebuilt four static cells each way. In cpu3-client.log repeated switches reused the landing cells. The retained budget is 32 MiB estimated across at most five inactive landings. Take the incoming landing out before charging the departing floor. These two alone total 38,458,368 estimated bytes, so charging both at once would evict the one needed immediately. This budget does not guarantee every landing stays cached after a full climb.

For stale scenery, open the double door from (37,454,4), allow the scene to update, move to 5 and wait for closure, then return. In stairs02/doorcpu-client.log the door changed one input key and, on returning, only that cell was rebuilt with its original closed signature. Verify the other three are reused. Clear on package changes, horizontal exits, editor patches and logout.

## Lower feed congestion, departure and privacy

On a loopback test channel force Netty user-defined writability false for six ticks while the observer is at (22,472,5). Restore writability, move to (43,472,5) inside the same scene sequence, return, then go to ground. Keep the active-floor connection intact. The observer should receive no lower samples while blocked, then one full snapshot. Leaving without a scene change requires one empty replacement and no continuing subscription. The client fixture also checks expiry and stale deltas.

The private stairs02/renew-server.log captured no lower packets on ticks 21–26, all 83 visible scenery records on tick 27, a single empty 16-byte withdrawal on tick 33 and a fresh set on tick 37. The control at ground level had no subscription. In the separate two-client measure-server.log, ticks 102–176 took 0.50 ms median and 0.71 ms p95 for the upstairs update with tracing, with 7,645 total payload bytes including steps. This measures a single observer, one guest and one street NPC. It excludes transport overhead.

Drop ordinary owned coins next to an owner-only NPC drop at the entrance. Check the observer packet counts against isInvisibleTo and the guest inventory. In measure-state.log the owner saw the coins immediately. The outside viewer gained one drop after the private period (tick 188), then returned to zero on pickup. The personal drop stayed private.

## Static beams and controlled browser comparison

With the observer at (22,472,1), place the guest at (22,478,0) and a giant three tiles away. Set the street projectile flag once per static spell (31, 32 and 40). Check draw calls after projection, then move the guest under cover at (22,472,0) and repeat. In stairs02/beam-client.log all three effects produced 39 draw submissions each in the open and zero further submissions under cover. These are render submissions, not unique animation frames. LowerViewFixture also checks a diagonal span that would cross cover between visible endpoints.

The Chrome control and pilot used the same loopback server, saved character, 1920×1080 and Radeon RX 6700 XT. Compare control and pilot times and frames in browser-gameplay-spike/tower-live-02. Use direct placement every 1.92 s between levels 4 and 5 and discard the cold pair. For each of the next 20 changes take the largest gap between world submissions from 100 ms before to 1450 ms after observing the server change. With the pilot off the p50, p95 and maximum were 313, 394 and 402 ms. With it on they were 169, 199 and 231 ms. Settled p95 was 51 ms for both. This is a controlled local comparison with a moving day cycle, not a hosted benchmark. The floor handoff still interrupts rendering.

## Three observers and delayed playback

In a private copy, connect three viewers at (22,472,5) while a fourth client walks from (19,478,0) to (25,478,0) and back every 3.35 s. Record each lower update as LOOK tick level elapsedNanos and each lower send as SENT tick level context moveSequence playerCount npcCount dropCount sceneryCount bytes. Use -1 when scenery was unchanged. Only enable these diagnostics in a test copy.

Separately put the observer behind a loopback forwarding delay, independently sampling 38–62 ms per direction, serializing at 1,000,000 bytes per second per direction and preserving byte order. Start with a clear view of the walker at zoom 2100. After drawQueuedStaticProjectiles record MOTION nanoTime currentX currentZ stepFrame hasSceneScreenAnchor sceneScreenCenterX for the first lower actor. Do not sample the anchor before projection. Make four full crossings between 19 and 25.

Run from the worker with run pointing to the stairs02 evidence directory.

    python3 tests/myworld/multistory/check-observers.py "$run/multi-server.log" 41 "$run/lag4-client.log"

In ticks 41–115 the three lower updates together took median 0.459 ms, p95 0.872 ms and maximum 0.975 ms. This includes tracing and excludes the rest of the game tick. Total payload was 29,334 bytes including 252 movement packets. In the delayed standalone run the player traveled 24 tiles over 622 moving frames with every anchor projected and maximum displacement 6/128 of a tile per frame. An independent 66-tile run measured the same peak before projection. These are isolated small-group and simulated latency checks, not a busy town or a hosted test.


## Browser stairs comparison

Use two fresh sessions in the same browser (Chrome or Firefox) on the same private server with the same map, account, camera and 1920×1080 display. Set Hide Roofs off in both. Start at (145,532,0). Disable the private pilot for the control. After login settles, interact with the stairs at (145,529) up and down three times. Wait six seconds after each confirmed arrival.

In each capture folder record changes as pairs of lines. The first has the request timestamp in Unix milliseconds, the word to and destination level. The second has the arrival timestamp followed by server status JSON with online, x, y and level. Capture gpu-frames.json as world submissions with epoch milliseconds at index 0, browser monotonic milliseconds at index 1 cumulative uploaded bytes and chunks at indices 7 and 8 (or null if unavailable), and tracked WebGL buffer bytes at index 9. Run the following from the worker.

    python3 tests/myworld/multistory/check-stairs.py "$control" "$pilot"

For a second building, place the same character at (327,537,0) after finishing Varrock. Wait ten seconds. Use the ladder at (328,538) in both directions three times, recording another changes file. The arrival stays at (327,537) on both levels. Run the checker separately so the transfer between towns is excluded.

    python3 tests/myworld/multistory/check-stairs.py --route shop "$control/shop" "$pilot/shop"

Use the same JAR in both sessions and change only the pilot flag. Run each route in the same order. The shop's first visit has warm shared code. The checker reports nearest-rank percentiles and counts of long intervals across the six observation windows. Peak tracked GPU bytes are limited to those windows as well. Reject mismatched arrival coordinates, overlapping actions and incomplete captures.

Compare maximum submission gaps during the first 5.7 seconds after each request. These include scheduling and scene changes. They do not measure the time spent by the renderer alone. Compare cold and repeat visits separately. Verify the expected lower observer subscription and check for entries from other floors in the gameplay view during the same trip.

## Returning to street level

Compile StreetModelsFixture.java with the built client alongside the other fixtures. Run it as a separate JVM since the test client starts a timer.

    javac -proc:none -cp Client_Base/Open_RSC_Client.jar -d "$classes" tests/myworld/multistory/StreetModelsFixture.java
    java -Djava.awt.headless=true -Dspoiledmilk.lowerViewPilot=true -cp "$classes:Client_Base/Open_RSC_Client.jar" orsc.StreetModelsFixture
    python3 tests/myworld/test-browser-region-build.py

Check that the same static placement can be reclaimed once. Changed source, transform, position, order or terrain scope must miss. Rebuild collision and object membership from the server on every trip. Keep recording frames through the wider scenery publication after arrival. A short first gap can hide a second rebuild. Run UpperWorldFixture with the pilot both alone and with -Dspoiledmilk.browserWorldStreaming=true to cover both geometry builders.

## Lower landscape geometry equality

Use the paired atlas and client classpath from the sector sweep. Compile UpperWorldFixture with the current client. Compare the desktop path with the streamed browser path in separate JVMs.

    for mode in false true; do
        java -Xmx1g -Djava.awt.headless=true -Dspoiledmilk.lowerViewPilot=true \
            -Dspoiledmilk.browserWorldStreaming="$mode" -Dtest.meshSignatures=true \
            -cp "$cp" orsc.graphics.three.UpperWorldFixture > "$ex/$mode.signatures"
    done
    cmp "$ex/false.signatures" "$ex/true.signatures"

Compare triangle counts, storage signatures and presentation signatures for each independent landing. A single differing row should identify the sector and level to investigate.

## First ascent from the street

Compile AscentFixture with the same paired atlas and client as UpperWorldFixture.

    javac -proc:none -cp "$cp" -d "$ex/test" tests/myworld/multistory/AscentFixture.java
    java -Xmx1g -Djava.awt.headless=true -Dspoiledmilk.lowerViewPilot=true \
        -Dspoiledmilk.browserWorldStreaming=true -cp "$ex/test:$cp" orsc.graphics.three.AscentFixture

The test holds the sector preload queue while the player moves or climbs. The normal path must build the correct landing immediately. Releasing the queue must leave both cancelled candidates unpublished. It also tests a wrong-sector candidate, a matching arrival, the destination coverage mask and equality with a cold mesh.

For timing, leave the character still on the ground near each upward object after the world becomes playable. Wait at least five seconds before the first climb. Record a separate immediate climb if testing the fallback. Record the ground frames too. Look for hitches during the rest period, including clicks or camera turns before climbing. A town transfer may still upload a wider street view several seconds after arrival. Compare upload counters before attributing such a gap to background preparation.

The candidate only contains the filtered static landscape. Never use it as the active street draw, as collision, or as an observer subscription. Check that the observer starts only on actual ascent and ends on descent.

### Immediate Varrock approach

Run a separate browser session for the walk-up case. Start outside the
Varrock sector to clear any prepared landing, then enter at (147,532,0).
While the view settles, walk between X 147 and 145 along Y 532. As soon as
the server reports X 145, request the stairs at (145,529) on the next tick.
Wait six seconds upstairs, descend, and wait six seconds before repeating.
Record three pairs. Keep the server's WATCH and ACTION lines for this run
alone in observer.log alongside the stairs directory. Run
`python3 tests/myworld/multistory/check-stairs.py --walk-up RUN/stairs`.
The check requires the last two-tile approach, the reachable action, and
the correct arrival and lower-view subscription on the following tick.
Server ticks establish movement timing. Only client instrumentation can
show whether speculative work completed. Keep these measurements separate
from climbs after an extended pause.

### Returning to street level

The browser can prepare a single return from level one after visible
uploads finish. The worker reads the cached terrain inputs from the street
that the player just left. It builds fresh local tiles, wall and roof
models, static collision flags and minimap data. Current object placement
and movement still come from the arriving scene. The first subsequent
scope change consumes or discards the preparation.

AscentFixture also checks the immediate return, a completed return, a
changed roof setting and a different coordinate origin. It compares the
static collision grid at Varrock tile by tile with the foreground build.
Trace the active plane in loadSections separately from object uploads
when comparing cold and repeat descents.

### Secondary scenery uploads

Keep recording through the full 5.7-second window. The Varrock staircase
can trigger a second pause after the first playable upstairs frame, when
the wider terrain supplies elevations for more scenery. The checker
reports the largest subsequent gap after the first upload of at least
8 MiB, the bytes and new chunks across that gap, and the final triangle
count. The 8 MiB threshold identifies this cold route in recorded tests.
It has no effect on the renderer. A warm route can have no such sample.

For a matched camera and position, compare the final geometry with the
original build and inspect the intervening frames. New distant scenery
can arrive gradually. A cell with live objects, an existing visible mesh,
or any placement within 40 tiles must keep the normal upstairs path.
Confirm that changing floors during preparation cannot publish a stale
cell. Also check the street frames before triggering the first ascent
to catch work moved earlier by prediction.
