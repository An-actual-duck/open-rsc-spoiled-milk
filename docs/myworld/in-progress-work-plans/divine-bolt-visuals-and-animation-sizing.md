# Divine bolt visuals and animation sizing

November 15, 2026. Candidate worker branch: art/divine-bolt-prayer-visuals.
No public deployment, private-client replacement or server/stat changes.

## Owner decisions

Approved: dedicated white prayer icons (heart-piercing bolt, bramble bolt,
blood-dripping bolt), new enveloping holy-bolt trails, the corrected bolt
orientation, bleed at twice its original size, and Revelation at four times its
original size. Poison remains unchanged pending review of the shared sizing.
The bat summon's attack visual was fixed earlier and is not an outstanding fix.

## Implementation

Basic and god bolts use a stable native 96x96 canvas with a horizontal bolt and
fixed center pivot. God trails surround the bolt and taper backward. Source
Aseprite masters/recipe and the original basic bolt are retained in shots-v4/;
older approved shots-v3 and its manifest remain preserved. shot-selection.json
selects the owner-approved v4. Inventory and held-crossbow art is unchanged.

A bounded existing projectile queue now also renders these moving bolts,
projecting their actual world position and aiming toward the target's projected
position. Camera projection works without GPU geometry capture, supporting the
software path too. Caller-supplied NPC/player projectile heights are retained;
flight direction, speed, server mechanics and projectile IDs are unchanged.
Native loading avoids re-fitting each trail phase, and the existing rotated
sprite renderer handles aiming/perspective scaling. Fog culling remains applied.

Revelation and bleed change both world and overlay size paths by the same approved
factors. Poison and other effect sizes are unchanged. New generated prayer icons
have source/provenance and separate credits, retaining existing third-party credits.

## Shared sizing audit

scripts/audit-animation-sizing.py reads the actual packaged loader and all 86
catalog effects. All 86 load successfully. Loading caps are 64 for 40 entries,
48 for 26, 32 for three, and 24 for 17. These are not all globally reduced.

Compounded sizing explains the unusually small new status effects: artwork is
fitted within a small portion of a padded 64x64 canvas, retaining its source
padding, then that canvas is scaled down again by certain drawing paths. At the
64-pixel-overlay reference used by the preview:

| Effect | Loaded peak artwork | Original rendered peak | Selected rendered peak |
| --- | --- | --- | --- |
| Revelation | 18x17 | 7.6x7.2 | 30.4x28.7 (4x) |
| Bleed | 37x19 | 23.7x12.2 | 47.4x24.3 (2x) |
| Poison | 11x10 | 7.0x6.4 | unchanged |

These are preview/overlay-reference dimensions, not fixed pixel sizes at every
in-game camera distance; world effects also scale with projection. Many mage
effects use the full loading cap and do not suffer the same small extra cap.
Cleric buff/debuff playback deliberately uses a separate 64-pixel overlay path,
so compact artwork there is not multiplied by the generic status-effect reduction.

Recommended follow-up: make intended visible size explicit in one shared effect
sizing contract. Measure a stable union of content bounds over the whole sequence
so source padding cannot silently reduce it. Preserve anchors, relative frame
movement and currently approved visible sizes. Avoid independently cropping or
fitting each frame, and do not blanket-enlarge every animation. Poison is the next
specific effect requiring an owner size choice.

## Verification / preview

- Client build passed.
- Dedicated visual suite: 208 checks in each sprite mode, including actual native
  packaged loading, directed queue routing, renderer aiming in eight octants,
  software projection, perspective scale, approved sizes and unchanged poison.
- Existing crossbow visual checks: 427 custom, 430 classic, approved held/archive
  preservation; archived v3 geometry is also retained.
- Existing gameplay suite: 216 runtime and 19 real-client checks passed.
- New prayer icon and source/runtime parity checks passed.
- git diff --check passed. Layout checking reports retained pre-existing legacy
  output-root folders; no evidence was deleted.

Preview: scripts/preview-divine-bolt-visuals.py (requires passing current-JAR
fixture exports). Firefox page is under output/art/god-crossbow-prayer-shots/study-v4.
It includes current poison beside approved bleed and the final Revelation size.
The owner deferred poison resizing to a separate shared animation-sizing pass.
The approved crossbow/bleed/Revelation work is ready for integration.

## Next pass: zoom-aware animation sizing

After completing this batch, standardize intended visible effect sizes and scale
them with camera projection. Effects must retain their size relative to actors
and terrain when zooming, rather than remaining fixed screen-pixel overlays.
Cover on-entity effects, Cleric buff/curse sequences, detached effects and moving/
static projectiles; preserve approved appearances at a documented reference zoom.
Use stable sequence-wide bounds and anchors, avoid per-frame auto-fitting, and
verify software, OpenGL and browser paths across zoom levels. Poison sizing is
part of this follow-up. The previously fixed bat summon is not reopened.

## Release scope and later catalog overhaul — owner direction

For the coming update, establish proper visible animation sizes and make those
sizes follow camera zoom, preserving the accepted reference appearances. Review
poison and other undersized effects without blanket enlargement. Keep the current
asset layout, catalog organization, effect assignments and positioning behavior
except where a focused sizing correction requires otherwise. The larger animation
catalog and positioning overhaul follows this release; it must not delay it.

### Long-term catalog intent (documented, not implemented in this release)

Animation assets will have short descriptive titles such as **Acid Drop** and
**Acid Burst**. Their identity must be independent of folder categorization and
independent of whether they are currently used as a projectile or an on-entity
effect. Names are examples, not a decision to rename existing files now.

Usage keywords/metadata determine how an animation is played: projectile,
on-entity, attachment/recipient, target zone, size percentage, and later anchor/
facing adjustments. An animation is not permanently classified as one use type.
For example, a spell could request:

- Acid Burst; on-entity; 100% size; target middle.
- Acid Drop; projectile; 50% size; target middle.

Reversing the usage keywords should allow Acid Burst to be the projectile and
Acid Drop the on-entity impact, without relocating or duplicating the assets.
The eventual browsing/search interface should center descriptive titles and
keyword assignment rather than the current folder tree. Define what 100%,
on-entity and each target zone mean consistently, and allow explicit exceptions
for unusual artwork. Percentages are not yet a finalized catalog schema.

The later positioning work should support top/middle/bottom zones and artwork
anchors: teleport at the feet, summon arrival beneath the summon, lightning
ending at the ground, fireball at middle/front, and rising effects anchored at
the bottom. Preserve stable anchors and sequence-wide scaling. Do not implement
this larger abstraction or move asset directories as part of the release-sizing
fixes.

## Release correction implementation

A focused sizing fix now applies camera scale to attached spell/status overlays,
Cleric buff/curse sequences, and the world-projected effect queue. Previously
these paths replaced projected sizes with fixed screen pixels. Reference sizing
uses a 128-pixel-tall actor, retaining the owner-approved Revelation (108-pixel
canvas) and bleed (82-pixel canvas) at that reference. NPC overlays follow the
actual projected entity height. All sprite proportions/sequence framing remain
unchanged; no per-frame crop or new animation catalog is introduced.

Poison now uses a 164-pixel reference canvas (4x its prior 41), bringing its
visible peak from roughly 7x6 to 28x26 at reference size, comparable in height to
approved bleed. Other compact Cleric/mage sizes remain as audited; there is no
blanket enlargement. The bat summon remains untouched.

Detached effects use their existing world-position continuation when a world/
scene is available, so they follow camera movement/zoom after the target leaves,
rather than freezing a screen rectangle. The legacy screen-only fallback remains
for contexts with no scene. Projectiles already project through world/camera
space; their sizes and approved visuals are retained.

The dedicated visual fixture exercises the real attached effect draw, Cleric
playback and queued world-effect paths across zoom sizes, including reference
size preservation. Firefox preview adds a zoom selector that scales the figure
and effect together. In-game owner verification is still required before release.

The final sizing sweep also covers projectile impact overlays and static beam
thickness, which otherwise retained fixed pixel sizes even though moving shots
and beam lengths were already projected. Both now use the same reference-actor
scaling. An actual impact-queue regression verifies half/reference/double zoom.

### Rotated bolt transparency correction

Native grid PNG frames retained transparent pixels but were tagged as opaque for
the legacy rotated-sprite renderer, producing black flight rectangles. Native
grid frames now enable its transparent-pixel path while retaining zero offsets
and full canvas dimensions. The visual fixture asserts background preservation
for basic and all holy bolts in eight orientations and every animation phase.
The requested poisoned mithril dagger is catalog ID 562; private scenario edits
must occur only after the test client logs out and its private server stops.

### Owner-selected reverse orientation

At the owner's request, the complete basic/holy bolt artwork (bolt and attached
trail together) is rotated 180 degrees relative to the previous flight facing.
Trajectory, animation timing, colors and transparent canvases are unchanged.
The offline preview uses the same reversal, and all eight octants are checked.
Private test Melee is raised to 40 to equip the poisoned mithril dagger (38
required); no production balance or account is changed.

### Correct poison artwork selection

The owner clarified that poison application should borrow Corrosive Aura, not
Guthix's Agrizoophobia animation. Effect 119 now reads the existing
assets/runtime/legacy-animations/On Enemy/corrosive-aura/corrosive-aura.png
directly, using its full 16-frame sequence, with the current zoom-aware sizing.
No asset is moved or duplicated. Agrizoophobia (105) remains poison-snake; the
Corrosive Aura prayer's own assignment and poison gameplay rules are unchanged.
The catalog definition exposes a runtime-relative path for this existing legacy
source; loaders, sizing audit and packaged-only fixtures honor it. Both sprite
modes and the poison gameplay/application fixtures pass.

## Keyword assignment migration checkpoint

The shared browser/desktop client can now play an ordered sequence from a projectile
packet or an ordinary recipient combat-effect packet. Start new conversions in
`Client_Base/src/orsc/SpellAnimationCatalog.java`. The preview binding for Acid
Drop is an executable example. With normal settings the spell uses its existing
visual. Launch a test JVM with `-Dorsc.previewAcidSequence=true` to use the example.

1. Select artwork in `dev/myworld/assets/authoring/animations/pimen/`. This is the
   full local Pimen delivery, preserved in its supplied directory structure.
   Other development checkouts can populate it from the original library.
2. Declare the sheet once using its `animation/pimen/…png` path and its columns,
   rows, first cell (zero-based), and frame count. Cells play left to right then
   top to bottom. Transparent frames retain their timing and canvas.
3. Bind a projectile ID or recipient effect ID to a sequence. Add one step per
   line in playback order. The same sheet may appear in any role. For example:

   ```java
   projectiles.put(ACID_DROP.id(), new SpellAnimation(
       new Step(ACID_DROP_SHEET, Type.PROJECTILE, CASTER_MIDDLE, TARGET_TOP, 35, 0),
       Step.attached(ACID_ENDING, TARGET_TOP, 75, 12)));
   ```

   The shot travels to the head over the existing flight interval. On arrival the
   burst plays once over 12 client ticks and follows the target. A beam spans
   both anchors simultaneously. Retain the type even when both anchors are known.
   Each actor has top, middle and bottom anchors. Size is a percentage of projected
   actor height (beam thickness for beams). Traveling shots interpolate size between
   actors. The PNG canvas stays centered on the anchor and keeps its aspect ratio
   for attached effects and projectiles. Use horizontal artwork for beams.
4. Run `./scripts/build-client.sh`. Development builds promote newly assigned PNGs
   into `dev/myworld/assets/runtime/animation/pimen/` with their original paths.
   Commit those runtime PNGs with the binding. Packaged builds read the runtime
   copies and include only registered sheets, including the two preview sheets.
   The raw library stays local. If existing PNG bytes need revision, update the
   runtime copy deliberately.
5. Check the spell in the target clients before replacing the previous assignment.
   For the first conversion, compare Acid Drop at several zooms on players and
   different-height NPCs. Check the burst when the recipient moves.

Packet timing and gameplay remain server-owned. Ordinary effect packets name only
the recipient, so use target anchors for those. The existing dedicated Cleric
buff/curse queues and boss pose cues retain their own dispatch. Check whether a
spell already receives a separate server effect before authoring an impact, to
avoid displaying it twice. An incoming shot replaces the preceding shot on that
recipient, consistent with the current packet channel.

### Existing spell assignments matched to source artwork

The first migration covers the 110 recipient effects, 30 projectile/beam bindings,
and 23 impact bindings with active spell visuals in the reference client. Their
source assignments are in `Client_Base/src/orsc/MatchedSpellArt.java`. Each binds
a role and packet ID to an ordered list of source paths and frame ranges. Size in
these declarations is the established decoder canvas cap. The existing renderer
still owns spell-specific timing, return flight, camera mirroring, attachment,
Cleric queues and recipient visibility. For deliberately new choreography use
`SpellAnimationCatalog` and its explicit start/end anchors.

The migration compared decoded pixels and frame order. A shared name alone was
insufficient. For example, Acid Drop uses cells 0–9 and 10–15 of the same atlas.
Earth Impale uses 17 individual exports because the supplied atlas is empty.
Wind Arrow, the shared enemy air shot and the returning bat drain use three
preserved Core PNGs for which an identical Pimen source was not established.
Physical weapon projectiles retain their item-specific visuals. Effect 62
(Elder Dragon Fireshot) already loaded zero frames through the old lookup and
has no baseline image to identify. Choosing its intended visual is a separate
content correction.

To verify a conversion, compile `tests/myworld/java/SpellArtSnapshot.java`
against the client JAR. Run it from an empty working directory with the classes
and one JAR on the classpath, passing the absolute client cache directory.
Compare the `DIGEST` lines across client versions. The December 11 comparison
matched all 2,620 decoded frames, including canvas, offsets and transparency
flags. A second run removed the old animation resource folders from a test JAR
and verified all 2,567 migrated frames still matched. These are packaged-renderer
input checks. In-game visual acceptance is separate.

### Optional animation size

Omitting size uses 100%. For migrated spells, 100% is the existing rendered
size of that binding. Set `sizePercent(role, id, percent)` on the binding
to scale both dimensions about its existing anchor. Beam size controls thickness.
Icicle Shot uses 75% for its flight and impact. The tier-two ice lead-in shares
the source art and keeps its existing size. For new choreography, the Step and
attached constructors also accept a duration alone after the anchors and default
to 100% of projected actor height.
