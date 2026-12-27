# Japanese region folklore sprites

See the [NPC index](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#npc-index)
for gameplay decisions, proposed encounters and outstanding work. This file
covers the editable artwork. Use each creature's latest approved Classic set
for integration. NPC registration and combat behavior remain separate work.

## Approved character packages

[package.py](package.py) builds the 14 finished character sets, with links
between each character, its approved poses and the [NPC design notes](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#npc-index).
The collection includes all three modular humanoid fittings. The creature
list deliberately excludes early studies, superseded attacks and incomplete
front-only concepts.

Run from the repository root with JDK 21, Python 3.10+, Node, FFmpeg,
Aseprite, the desktop client dependencies and the four art revisions listed
in the plan available locally. Choose a fresh run name for each export.

~~~sh
python3 dev/myworld/assets/authoring/monsters/folklore/package.py --run approved-01
~~~

Under `output/art/japanese-region/approved-01/`, open
`Japanese Region NPCs/index.html` to inspect all sets. The combined ZIP
is alongside it. Each ZIP in `individual/` opens independently after
extraction. Keep the generated build folder separate from the downloads.
The [package notes](package-notes.txt) describe frame order and slot mapping.
The optional `--fits` flag reuses a verified build directory for another
export of the same outfits. Rebuild after changing the pinned revisions.

To add an approved character, update the explicit list in the packager,
its design section and its movement and attack mappings. The exporter
checks frame counts and compares walk centers against separate idle masters
where applicable. All runtime IDs, effects and registration remain separate.

## Japanese region front poses

This table records the original front-facing proposals. Later sections
supersede these measurements and designs where a Classic set exists.
The 23 layered Aseprite files cover 22 creatures, including two color options for the Oni.
Each subdirectory contains one front.aseprite. Keep the native canvas, hard
pixel edges, binary alpha and horizontal center when building later views.
The table records the visible bounds as inclusive pixel coordinates from the
top left. The last three gallery entries are approved Kappa references from
the separate art/kappa-front branch at f0f4e9de2. For the [three Kappa](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#kappa-family)
use the later Classic movement and combat sets at 258ff3320.

These concepts were drawn in Aseprite using original pixel shapes and
color ramps. The Classic Custom_Sprites.osar NPC front and front-right
frames 0–5 supplied scale and pose references. Frame 1 reference canvases
and top-left offsets include bear 105×99 (28,29), wolf 130×99 (36,25),
goblin 137×129 (41,32) and dragon 226×163 (56,42). The demon, spider,
unicorn, ghost and skeleton boss also informed the silhouettes. The
front views use the larger canvases where horns, wings, tails or hands
need more room.

| Creature | Directory | Canvas | Visible bounds | Design landmarks |
|---|---|---|---|---|
| Red Oni | `oni-red` | 137×129 | (9,3)–(114,119) | Studded iron club and tiger pelt |
| Blue Oni | `oni-blue` | 137×129 | (9,3)–(114,119) | Blue skin variant |
| Karasu Tengu | `karasu-tengu` | 226×163 | (14,10)–(212,140) | Crow beak and drawn blade |
| Kirin | `kirin` | 137×129 | (40,5)–(119,122) | Golden horn and jade scales |
| Kitsune | `kitsune` | 130×99 | (43,20)–(117,94) | Single white-tipped brush |
| Kamaitachi | `kamaitachi` | 137×129 | (19,38)–(131,118) | Paired sickle claws |
| Jorōgumo | `jorogumo` | 226×163 | (7,8)–(219,147) | Silk threads and eight striped legs |
| Nekomata | `nekomata` | 130×99 | (22,32)–(108,94) | Two curled tails |
| Yuki-onna | `yuki-onna` | 137×129 | (22,10)–(114,120) | Snowdrift hem and ice crystal |
| Raijū | `raiju` | 137×129 | (30,36)–(126,120) | Storm coat and lightning tail |
| Nue | `nue` | 137×129 | (30,34)–(125,120) | Tiger stripes and a serpent tail |
| Daitengu | `daitengu` | 226×163 | (14,17)–(212,140) | Red face and feather fan |
| Tanuki | `tanuki` | 105×99 | (3,28)–(79,91) | Leaf cap and ringed tail |
| Kodama | `kodama` | 105×99 | (35,35)–(74,90) | Sprout and root feet |
| Baku | `baku` | 137×129 | (12,39)–(107,119) | Curled trunk and ivory tusks |
| Kasa-obake | `kasa-obake` | 137×129 | (28,24)–(108,118) | One eye and a single sandal |
| Maneki-neko | `maneki-neko` | 130×99 | (42,50)–(91,94) | Beckoning paw and gold coin |
| Yamata no Orochi | `yamata-no-orochi` | 226×163 | (8,9)–(218,152) | Eight heads above a bed of coils |
| Gashadokuro | `gashadokuro` | 226×163 | (26,7)–(176,156) | Cracked skull and grasping hand |
| Kyūbi no Kitsune | `kyubi-no-kitsune` | 226×163 | (13,13)–(213,144) | Nine flame-tipped tails |
| Shuten-dōji | `shuten-doji` | 226×163 | (54,8)–(169,137) | Crowned lord with a sake gourd |
| Ōmukade | `omukade` | 226×163 | (25,7)–(222,160) | Coiled plates and hooked mandibles |
| Umibōzu | `umibozu` | 226×163 | (5,15)–(221,152) | Eyes above breaking waves |

## Oni style comparison

The red and blue Oni each have a second candidate in `front-classic.aseprite`.
The original `front.aseprite` files and table above describe the first pass.
The new poses use the Classic demon's 106 × 101 canvas with the feet on
row 96. The reference is Custom_Sprites.osar npc/demon frame 1, 55 × 95
at (22, 2). Both Oni stand 95 pixels tall, including the horns. Their
nine colors include three skin tones. The arm and leg shapes are drawn
row by row to keep shading continuous through the joints. The club sits
in the character's right hand, on the viewer's left.

### Oni standing directions

Both Oni now use the approved Classic front with four additional layered
masters named front-right, right, rear-right and back, each with the
`-classic.aseprite` suffix. Keep the full 106 × 101 canvas, body pivot at
x = 53 and ground line at y = 96. Only the three skin tones change between
red and blue. The rear angles hide the ivory tusks.

| View | Inclusive horizontal bounds | Visible colors |
| --- | --- | --- |
| Front | 4–87 | 9 |
| Front right | 27–83 | 9 |
| Right | 32–98 | 9 |
| Rear right | 29–101 | 8 |
| Back | 18–101 | 8 |

The club stays in the right hand throughout the turn. This is the near
arm in each right-facing view. Mirroring these frames for left-facing
directions will reverse the apparent grip. The five standing
masters remain separate from the walk cycles.

### Oni front walk

Each color has a layered `front-classic-walk.aseprite` master with three
source frames on the same 106 × 101 canvas. Frame 0 plants the Oni's left
foot and moves the right-hand club forward. Frame 1 reproduces the approved
front pose. Frame 2 plants the right foot and brings the empty hand forward.
Play 0 → 1 → 2 → 1 in a loop. The 170 ms preview beat is for comparison
with Classic demon frames 0–2. The client advances its walk by steps.

### Oni front-right walk

The layered `front-right-classic-walk.aseprite` in each color uses the same
registration, stride order and timing as the front. Frame 0 plants the far
left foot while the near right heel lifts and the club comes forward.
Frame 1 matches the standing front-right master. Frame 2 plants the near
right foot and swings the empty hand forward. The comparison uses Classic
demon frames 3–5.

### Oni right profile walk

The layered `right-classic-walk.aseprite` in each color uses the same
three poses and four-beat sequence. In frame 0 the near heel rises as
the far left foot lands. The near arm carries the club forward. Frame 1
matches the right standing master. In frame 2 the near right foot lands,
the elbow pulls back and the club passes in front of the shoulder.
The comparison uses Classic demon frames 6–8.

### Oni rear-right walk

The near horn sits above the visible ear. The mane hides the base of the
far horn throughout the turn. Keep both horns registered to the mane.

Each color has a layered rear-right-classic-walk.aseprite master. Frame 0
plants the far left foot ahead of the trailing right heel while the club
swings forward. Frame 1 matches the approved rear-right standing pose.
Frame 2 plants the near right foot as the elbow draws back and the far
arm disappears behind the torso. The profile and rear-right walks share
the same four-beat cycle. The comparison uses Classic demon frames 9–11.

### Oni back walk

Keep the mane above the horns in every back pose. The hair hides the
bases of both forehead horns while leaving the gold tips visible.
The forehead sits entirely beyond the hairline from this angle. Only
show horn tips against open background. Keep the crown continuous.

Each color has a layered back-classic-walk.aseprite master. Frame 0
plants the left foot, lifts the right heel and swings the club forward.
Frame 1 reproduces the approved standing pose. Frame 2 reverses the
stride, drawing the club back with its handle behind the forearm.
The comparison uses Classic demon frames 12–14. All five directions
use the same 106 × 101 canvas and 0 → 1 → 2 → 1 sequence.

### Oni basic club swing

Each color has a layered `club-swing-classic.aseprite` master. The three
right-facing poses use the standing sprite's pixel scale. Place the
106 × 101 movement canvas at (20,36) on the padded 164 × 140 attack
canvas to keep the same pivot and leave room for the overhand swing.
The Classic demon reference is Custom_Sprites.osar npc/demon 15–17.

Play the wind-up, strike and low follow-through once in order at 120 ms
each. The swing trail is on separate layers. The preview holds the
profile stance for 720 ms between swings. That pause is for review only.
When registering the Oni, use a one-way sequence in ORSCharacter.attackFrame
to avoid returning through the strike pose. Game registration is pending.

### Oni ground slam

Each color has a layered `ground-slam-classic.aseprite` master. Both
use the basic attack's 164 × 140 canvas, pivot, and body scale. Play
the raise, drive and ground impact once in order. Preview durations
are 150, 90 and 180 ms with a separate 720 ms guard between demos.
The impact starts at 240 ms. Keep the FX layers separate. Blue's
electrical discharge follows the iron head and spreads at impact.

Use the ground impact for the [Oni slam](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#red-and-blue-oni).
The region plan covers splash damage and independent status rolls for each color.

## Kirin style comparison

The second front idle in `kirin/front-classic.aseprite` uses the 84 × 96
canvas of the Classic unicorn. Its reference is Custom_Sprites.osar
npc/unicorn frame 1, 29 × 91 at (29, 4). The Kirin is centered on x 42
and spans (20, 4)–(78, 94), including its swept tail. Nine colors separate
the golden mane, light whiskers, jade shoulders and darker hind legs.
The original `front.aseprite` remains available for comparison.

### Kirin standing directions

The approved front and four new idle poses share the 84 × 96 Classic
unicorn canvas, x 42 pivot and original nine-color palette. The rear
view uses eight of those colors. Use `kirin/*-classic.aseprite` in order
from front through front-right, right, rear-right and back. The Classic
unicorn frames 1, 4, 7, 10 and 13 provided stance and scale references.

Keep the native offsets. The closest hooves end on row 94 except in
profile, where they end on row 93. The tail sweeps to the animal's left,
appearing on screen right from the front and screen left from behind.
The nearer legs in each turned view are the Kirin's right pair.

### Kirin walking directions

The five layered `kirin/*-classic-walk.aseprite` files keep the standing
directions' 84 × 96 canvas, x 42 pivot and palette. The approved idle is
the middle frame in each file. In zero-based order, frame 0 leads with
the right foreleg and left hind leg. Frame 2 reverses that pair. The
Walk tag plays 0, 1, 2, 1 at 170 ms per beat for preview. In game the
walking cycle follows movement. Keep the original offsets when exporting.

The Classic unicorn frames 0–14 provided scale and stride references.
These are editable Kirin artwork for review, with no runtime registration.

The [Kirin support summon plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#kirin-support-summon)
covers resource preservation and Purifying Flame for future implementation.

## Tengu style comparison

The Karasu Tengu and Daitengu each have a separate `front-classic.aseprite`
study. Both use a 150 × 130 canvas with pivot x 75, cap on row 23 and
talons on row 114. The wings span 145 pixels. The canvas follows the
Classic bat (Custom_Sprites.osar npc/bat frame 1, 149 × 42 at 0,13).
The Classic demon and revised Oni provide the standing height references.

| Front idle | Pixel bounds inclusive | Colors | Equipment |
| --- | --- | --- | --- |
| Karasu Tengu | (3,18)–(147,114) | 10 | Sheathed katana, left hip |
| Daitengu | (3,18)–(147,114) | 10 | Feather fan |

The Karasu front has 13 layers and the Daitengu front has ten. Both original `front.aseprite` files
remain available for comparison.

### Tengu standing directions

Both Classic sets now include `front-right-classic.aseprite`,
`right-classic.aseprite`, `rear-right-classic.aseprite` and
`back-classic.aseprite` alongside the corresponding front pose.
These are original layered Aseprite drawings on the same 150 × 130
canvas and x 75 pivot. Allow a row of variation at the near talons
as the feet turn. Karasu uses ten of the original twelve colors.
The two blade highlights are absent while the sword is sheathed.

Karasu wears a sheathed katana at the left hip. The left glove rests
below the guard and the right hand hangs free for the draw. The sheath
angles outward and back, disappearing behind the body in front-right
and emerging on screen left in the rear views. The earlier drawn-sword
poses are preserved at 19f1a4d9d.

Daitengu carries the fan in the right hand. From behind, the near wing
conceals the grip and the feather tips remain visible. Toggle the wing
layers to inspect the wrists.

### Daitengu approved animation set

The Daitengu’s character animation set is complete. Use the five Classic
standing and walking directions, `kunai-classic.aseprite` for the primary
ranged attack and `mountain-gale-classic.aseprite` for the magic special.
The flying kunai and traveling gust are separate effects for later work.
See the [Daitengu plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#daitengu)
for the wind cone and knockback trial.

### Daitengu walk

The five Daitengu `*-classic-walk.aseprite` masters use the layer order
and palette of their respective standing poses. Key 1 preserves each
standing pose exactly. Play 0 → 1 → 2 → 1, with 170 ms per beat for
comparison against Karasu and Classic demon frames 0–14.

The wing beats, robe movement, leg positions and rear toe push-off follow
Karasu's approved walks. The Daitengu carries the feather fan upright
in the right hand. On key 0 the left foot plants and the fan advances.
On key 2 the free left hand swings forward. In profile it passes below
the fan grip. From behind the near wing covers the gripping hand while
the feathers remain visible above it.

### Daitengu approved ranged attack

`daitengu/kunai-classic.aseprite` faces right. Register the approved
right profile at (3, 6) in the 206 × 138 canvas, pivot x 78 and toe row
120. It uses the Daitengu profile, palette and cap from 26c8a8d60 and
the Karasu draw cut's stance, wings and robe with a new throwing arm,
counterbalancing arm and feather fan poses.

Play conceal, flick and follow-through once (150, 70 and 140 ms in
the study). Return to standing between attacks. The near right hand
keeps the fan. The glint reveals the blade on the second key. The
third key shows the release. Keep the swipe, glint and kunai launch
separate. When connecting the flying projectile, omit the third key's
launch cel if the projectile already appears at that moment.

### Daitengu approved magic attack — Mountain Gale

`daitengu/mountain-gale-classic.aseprite` uses the same right-facing
canvas, pivot and guard registration as the kunai throw. The open stance
uses the diagonal wings and beads with the profile head. The lower body
uses the Karasu combat stance. Keep the fan in the near right hand
through the backswing, overhead sweep and low follow-through.
Preserve the release frame’s layer order when exporting. The near wing
overlaps the hair and back of the cap. The far wing tucks behind it,
leaving a gap above the extended arm.

The air rune echoes the four marks in
`runtime/sprites/world/rune-altars/glyphs/air-glyph.png`. The glyph and
wind occupy three separate layers and add three colors to the ten used
for the character. Play the cast once at 240, 120 and 200 ms. Return
to the standing pose after release. The preview's 720 ms idle hold is
outside the master. Start the separate gust on release.

### Karasu Tengu approved animation set

Karasu's artwork is complete. Use the five Classic standing and walking
directions, `draw-cut-classic.aseprite` for the basic attack and
`cross-slash-classic.aseprite` for the three-hit special. Runtime
registration remains pending for both Tengu.
See the [Karasu plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#karasu-tengu)
for the three strikes and target selection.

### Karasu front walk

`front-classic-walk.aseprite` has three keys with the same thirteen layers
as the standing master. Play 0 → 1 → 2 → 1. The preview uses 170 ms
per beat alongside the Classic demon front walk (npc/demon 0–2).
Key 1 matches the approved front idle at 921b7cb95 exactly.

On key 0 the left foot on screen right plants, the free right arm swings
forward and the scabbard swings out. On key 2 the right foot plants
and the sheath tucks in. Keep the gripping glove and its gold guard
at the left hip as the projection of the sheathed blade changes.

### Karasu front-right walk

`front-right-classic-walk.aseprite` uses the sixteen layers from the
approved diagonal idle, which remains key 1. The right leg and free
arm are nearest the viewer. The left foot leads on key 0 and the right
foot leads on key 2. The left glove, guard and hilt stay fixed against
the far hip. Keep the sheath behind the robe and the legs as it pivots.
Review at 170 ms per beat with the front walk and Classic demon 3–5.

### Karasu right-profile walk

`right-classic-walk.aseprite` keeps the sixteen layers and exact passing
pose from the right idle. The near right arm swings below the hilt on
key 0 and above the scabbard on key 2. The far glove and edge-on guard
follow the belt through both contacts. Review at 170 ms per beat with
the front-right walk and Classic demon 6–8.

### Karasu rear-right walk

`rear-right-classic-walk.aseprite` keeps the fifteen layers from the
approved rear-right idle, which remains key 1. On key 0 the near
right leg crosses in front of the planted left leg. On key 2 the right
foot leads and the free arm swings back across the robe. The left
glove stays at the far hip under the wing. Review 0 → 1 → 2 → 1 at
170 ms per beat alongside the right profile and Classic demon 9–11.

### Karasu back walk

`back-classic-walk.aseprite` keeps the fifteen layers of the back
idle and uses its exact pixels for key 1. On key 0 the left foot plants flat ahead
and the right heel rises behind it. The three rear toe tips stay down
as the underside turns into view. Short brown lines mark the toe pads.
Key 2 reverses the legs. The left glove
holds the scabbard at the hip as the tip swings out and back in.
Review 0 → 1 → 2 → 1 at 170 ms per beat with the revised rear-right
walk, front walk and Classic demon 12–14.

### Karasu primary draw cut

`draw-cut-classic.aseprite` has three right-facing poses on 19 layers.
Place the 150 × 130 profile at (3, 6) within the padded 206 × 138
attack canvas to keep the x 78 pivot and toe baseline at y 120.
The blade uses the two steel highlights from the original palette.

The right hand crosses to the grip as the body drops low. The left
hand pulls the sheath back as the right foot plants and the cut lands.
The blade follows through high. Hide Silver sweep and Draw flash to
inspect the grip and blade. Compare with Classic demon frames 15–17.

For integration, play once in order at 150, 70 and 140 ms. The second
pose is the hit. The 720 ms idle pause between preview swings is
separate from the attack. Return to the profile without rewinding
through the cut. No game registration or damage timing is included.

### Karasu special attack — cross slash

`cross-slash-classic.aseprite` uses the draw cut's 206 × 138 canvas,
pivot, nineteen layers and opening grip. The Tengu springs into the
first diagonal, lunges down through its fading trail to form an X,
then turns toward the viewer and sweeps the blade to screen left.
The X marks the second hit.

For integration, play the four frames once in order outside the standard
three-frame combat column. Frame 1 is the grip. Frames 2, 3 and 4 each
end a separate strike. Preview durations are 140, 90, 90 and 130 ms.
The 720 ms idle pause only separates preview cycles. The three hits
can be distributed among up to three nearby players or land on one
player. Target selection, range and damage remain gameplay work.

Keep the earlier `triple-slash-classic.aseprite` for comparison only.
Exclude it from the runtime set.

## Kitsune style comparison

Both foxes have a separate `front-classic.aseprite` study. They share
a 130 × 99 canvas, x 65 pivot and 70-pixel standing pose from ear tips
on row 25 to front paws on row 94. The reference is Custom_Sprites.osar
npc/wolf frame 1, 33 × 70 at (36, 25). Both original `front.aseprite`
files remain available for comparison.

| Front idle | Inclusive pixel bounds | Colors | Layers |
| --- | --- | --- | --- |
| Kitsune | (47,25)–(115,94) | 9 | 6 |
| Kyūbi no Kitsune | (3,3)–(127,94) | 8 | 15 |

The lifted white-tipped brush sits behind the Kitsune's right flank as
seen by the viewer. Kyūbi's nine tails each have their own layer behind
the body. The forehead mark and pendant share a separate layer.

### Kitsune standing directions

Use the single-tailed fox's layered `kitsune/*-classic.aseprite` files
in front, front-right, right, rear-right and back order. The approved
front is unchanged. All five use the original 130 × 99 canvas, x 65
pivot and nine-color palette. The back uses seven colors because the
eyes and brows are hidden. The closest paws end on row 94 throughout.
Classic wolf frames 1, 4, 7, 10 and 13 provided the stance references.

The fox's right legs are nearer in the three turned views. Its tail
curls toward its left flank, behind the far hip in front-right and
across the rump in the rear views. Keep the brush on its own layer
and preserve the canvas offsets when drawing the walking frames.

### White nine-tailed Kitsune standing directions

The current Kitsune design uses the five layered
`kyubi-no-kitsune/*-white-classic.aseprite` files in front, front-right,
right, rear-right and back order. Keep the 130 × 99 canvas, x 65 pivot
and closest paws on row 94. The earlier single-tailed studies and the
first Kyūbi front remain for comparison.

The poses follow the single-tailed fox's stance. The owner's color
reference informed the white coat, rose shadows, crimson ears, facial
markings, socks and tail tips. Each of the nine tails has its own
layer. The brushes overlap in profile and turn across the rump in
the rear views. Hide the nine tail layers and any `Root tufts` layer
to inspect the body alone.

### Kitsune movement

Use the same playback rule in all five directions. Each
`*-white-classic-walk.aseprite` has three moving keys. Loop 0 → 1 → 2 → 1
while traveling. Keep the staggered motion of the nine tails. Switching
to the separate `*-white-classic.aseprite` idle between steps would make
the fan snap rigid. Use that pose only when stationary.

The Kitsune's animation set is complete. The original uses Foxfire as its
primary attack and Illusion as its special. Copies reuse the Foxfire cast
for a weaker attack against a single target. Only the original can use the
Life Rune cast. The Kitsune's `animations.json` lists the allowed actions
for each under `combatProfiles`. The traveling fireballs and copy spawning
still need gameplay implementation.

### White nine-tailed Kitsune profile walk

Keep `kyubi-no-kitsune/right-white-classic.aseprite` for standing still.
The three keys in `right-white-classic-walk.aseprite` are all movement
poses. Play them in zero-based order 0 → 1 → 2 → 1, returning to the
separate idle only when stationary. The 160 ms preview timing is for
review. Gameplay will need to select the idle independently.

The right foreleg reaches on key 0, folds at the wrist on the passing
key and trails on key 2. Keep the 130 × 99 canvas and pivot at x 65.
Each tail has its own layer. The upper and lower brushes bend at
different points through the stride, with their roots following the hips.
Classic wolf frames 6–8 provided the profile gait reference.

### White nine-tailed Kitsune front-right walk

The three keys in `kyubi-no-kitsune/front-right-white-classic-walk.aseprite`
match the profile's 0 → 1 → 2 → 1 loop. Only use the separate
`front-right-white-classic.aseprite` when stationary. All nine tails
bend behind the hips, with the low brush dipping as the upper tips
spread. The right forepaw reaches toward the viewer on key 0 and
folds under the chest on key 1. The left forepaw reaches on key 2.
Use the original 130 × 99 canvas and x 65 pivot. Classic wolf frames
3–5 provided the diagonal reference.

### Kitsune foxfire cast

The right-facing `kyubi-no-kitsune/foxfire-white-classic.aseprite` master
uses the 130 × 99 Classic profile with its pivot at x 65. Play Lean,
Ignite and Release once at 210, 280 and 150 ms. The review loop adds a
720 ms hold on the separate profile idle.

Each of the nine brushes has a matching Foxfire layer. The layers are
empty during Lean, show a flame above each tip during Ignite, then draw
the outgoing streaks above the lowered head. The [planned attack](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#nine-tailed-kitsune-foxfire)
uses separate projectiles for travel to individual targets.

### Kitsune illusion cast

The editable right-facing cast is in
`kyubi-no-kitsune/illusion-white-classic.aseprite`. It shares the 130 × 99
profile canvas and x 65 pivot. Play Trace, Rise and Release once at
240, 190 and 270 ms. The 720 ms pause in the comparison uses the
separate right-facing idle. Keep that pause out of the attack.

The Kitsune bows as two gold arcs trace the ground. It lifts clear and
howls as the central disc and ten rays of the Life Rune appear. The
symbol follows `runtime/sprites/world/rune-altars/glyphs/life-glyph.png`.
The circle and glyph sit behind the fox on their own layers. Sparks sit
in front. When implementing the [illusion mechanic](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#nine-tailed-kitsune-illusions),
spawn separate copies at Release. The master contains only the caster.

## Raijū and Nue style comparison

Each creature has a separate `front-classic.aseprite` front idle. The
original `front.aseprite` files remain available for comparison.

| Front idle | Canvas | Pivot x | Ground row | Inclusive pixel bounds | Colors |
| --- | --- | --- | --- | --- | --- |
| Raijū | 130 × 99 | 65 | 94 | (43,21)–(114,94) | 8 |
| Nue | 105 × 99 | 52 | 91 | (26,29)–(98,91) | 11 |

Raijū stands 70 pixels tall at the ears. The bolt tail reaches four
pixels higher. The reference is Custom_Sprites.osar npc/wolf frame 1,
33 × 70 at (36,25). Nue uses the stance of npc/bear frame 1, 47 × 63
at (28,29). Its serpent head and tail occupy separate layers behind the
body. Both tails rise on the viewer's right.

### Raijū wolf study

The [rebuilt front](raiju/front-wolf-classic.aseprite) uses the front-right
and profile poses as guides for the coat, muzzle and leg shape. Its eleven
layers retain the eight-color palette and 130 × 99 canvas with pivot x 65.
The ears reach row 24 and the planted forepaws reach row 94. Both rear
paws sit higher and partly behind the forelegs. Use broad blue shapes
for the muzzle bridge and legs. Reserve the brightest cyan for the
lightning markings. The previous front and walk are preserved in 6c6e58a12.

Keep the long closed muzzle, slight head turn, pale tapering ruff and
eight-color coat. Center the white bib between the forelegs even when
the head turns. Keep the outer shoulders blue. The cyan bolt on the
forehead and the lightning streak through the bushy tail identify the
thunder theme. In the front view the tail rises behind the viewer's right
haunch.

The lightning-streaked fur is a swept mane rooted at the back of the
skull, just behind the ears. The near ear overlaps the root. Carry the
root with the head through each stride, letting only the tips flick
slightly. Follow the neck into the shoulder. Foreshorten the tips in
the front-right view so they lie against the coat without flaring sideways.
Use the front-right walk and its matching still as the attachment guide.
In front, keep both locks inside the shoulder silhouette. Each has a short
white-cyan highlight edged in blue. The head turn partly hides one lock.

The five layered `raiju/*-wolf-classic.aseprite` standing masters use the
same palette and registration. The four new poses use the other Classic
wolf headings from `Custom_Sprites.osar` group `npc/wolf` as proportions
and stance references. The client's three leftward headings mirror the
corresponding rightward views. These are stills for review.

| Direction | Reference key | Visible bounds, inclusive | Landmark |
|---|---|---|---|
| Front | 1 | (44,24)–(108,94) | The head turns slightly above the centered bib. |
| Front right | 4 | (9,19)–(105,94) | Both eyes show. The near shoulder overlaps the bib. |
| Right | 7 | (3,16)–(123,94) | The muzzle projects past the chest. The far legs are in shadow. |
| Rear right | 10 | (9,8)–(115,94) | The near ear overlaps the cheek. The brush crosses the rump. |
| Back | 13 | (12,8)–(86,94) | The paired shoulder markings frame the spine. Only the forepaw tips show. |

### Raijū front and right walks

The layered [front](raiju/front-wolf-classic-walk.aseprite),
[front-right](raiju/front-right-wolf-classic-walk.aseprite) and
[right](raiju/right-wolf-classic-walk.aseprite) walks use the Classic
wolf keys 0–8 as stride references. Each 130 × 99 master preserves
the approved standing pose at key 1. Key 0 reaches with the wolf's
right forepaw and left hind paw. Key 2 reverses the lead. The shoulders
dip and the brush swings through the center on each change of lead.
Preview 0 → 1 → 2 → 1 at 160 ms per beat. Timing is for art review.

The [rear-right walk](raiju/rear-right-wolf-classic-walk.aseprite) uses
the same sequence and the Classic wolf keys 9–11 for reference. The
near forepaw reaches up and right on key 0 as the near hind leg pushes
back. Key 2 brings the near hind paw under the flank. Keep the darker
far paws behind the near pair and the tail rooted across the rump.
Continue the blue fur from behind the ear into the shoulder. Keep the
shadow under the lower tips short so it never circles the neck.
The tips and cyan streak lift back on key 0 and settle toward the
shoulder on key 2. Keep the root registered to the near ear.
The front-right and right walks follow the same rhythm. Shorten the
sweep in the front-right view so the tips follow the curve of the shoulder.

The [back walk](raiju/back-wolf-classic-walk.aseprite) uses Classic wolf
keys 12–14 as references. The right hind paw pushes off on key 0 and
the left on key 2. Show pads on the trailing hind paw, with the darker
forepaws mostly hidden by the flanks. The brush swings over the left hip
and the tips of the mane follow the shoulder sway.

### Raijū attacks

The [Bite](raiju/bite-wolf-classic.aseprite) and
[Thunder Claw](raiju/thunder-claw-wolf-classic.aseprite) attacks face right.
Use the Classic wolf combat canvas of 138 × 99 with pivot x69. Offset the
standing profile by (+4, 0) for comparison. Classic npc/wolf frames 15–17
in Custom_Sprites.osar provided the bite motion reference.

| Attack | Pose 1 | Pose 2 | Pose 3 |
| --- | --- | --- | --- |
| Bite | Open jaws, 200 ms | Snap forward, 110 ms | Brace low, 190 ms |
| Thunder Claw | Load paw, 240 ms | Reach high, 110 ms | Rake down, 180 ms |

The preview holds the standing pose for 720 ms between attacks. Keep the
electrical strokes on their own layer. The [encounter plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#raijū)
covers the separate chain effect. The approved Raijū package uses the
twelve `-wolf-classic` masters from `2c2c21d06`. Its zero-based `hitFrame`
is 1 for Bite and 2 for Thunder Claw. The old front studies are excluded.

## Five small animals at Classic scale

Each folder keeps the earlier `front.aseprite` alongside a layered
`front-classic.aseprite`. The table measures the front idle.

| Front idle | Canvas | Pivot x | Ground row | Inclusive pixel bounds | Colors |
| --- | --- | --- | --- | --- | --- |
| Nekomata | 85 × 62 | 42 | 59 | (8,14)–(76,59) | 10 |
| Maneki-neko | 85 × 62 | 42 | 59 | (24,16)–(64,59) | 9 |
| Tanuki | 105 × 99 | 52 | 91 | (14,36)–(73,91) | 9 |
| Kamaitachi | 105 × 99 | 52 | 91 | (13,32)–(98,91) | 10 |
| Baku | 105 × 99 | 52 | 91 | (9,29)–(80,91) | 11 |

Frame 1 of the Classic bunny, wolf and bear in Custom_Sprites.osar
provided scale and shading references. Anchor each body at its pivot
when comparing poses. The tails shift the center of the visible bounds.
Maneki-neko raises its right paw on the viewer's left, opposite the coin.

### Tanuki package

The approved Tanuki set is complete for a non-hostile NPC. Its ten layered
masters cover idle and walk in five directions. Mirror the three rightward
directions for the left views. No attacks are needed. The standalone archive
is `individual/tanuki.zip` in each new export. See the [Tanuki plan](../../../../../../docs/myworld/proposed-work-plans/japanese-inspired-region.md#tanuki)
for possible roles.

### Tanuki standing poses

Use the [approved front](tanuki/front-classic.aseprite) as the model for
[front right](tanuki/front-right-classic.aseprite), [right](tanuki/right-classic.aseprite),
[rear right](tanuki/rear-right-classic.aseprite) and [back](tanuki/back-classic.aseprite).
All five use the same 105 × 99 canvas, pivot x52, ground row 91 and leaf
height at row 36. The Tanuki stands on two feet with the forepaws against
its belly. The bear provided scale only. The ringed tail curls to the
Tanuki's right, partly hiding the far foot in the rear-right pose.
Keep the leaf centered between the ears. In the right and rear-right
views, draw the near ear over the leaf wherever they overlap.

### Tanuki walks

The [front](tanuki/front-classic-walk.aseprite),
[front-right](tanuki/front-right-classic-walk.aseprite) and
[right](tanuki/right-classic-walk.aseprite) walks keep the standing
pose at key 1. On key 0 the Tanuki leads with its right foot, raises
its left paw and lifts the tail. Key 2 reverses the lead and lets the
tail settle. Keep the strides short and the near ear over the leaf.
The Classic goblin keys 0–8 provided a reference for opposing arm swing.
Preview 0 → 1 → 2 → 1 at 160 ms per beat.

The [rear-right walk](tanuki/rear-right-classic-walk.aseprite) keeps the same
timing. The far side of the curled tail follows the rump. The near side rises
three pixels on key 0 and drops two on key 2 relative to the rump. The near
ear stays in front of the leaf.

The [back walk](tanuki/back-classic-walk.aseprite) shows the left sole on
key 0 and the right sole on key 2 as the trailing heel rises. The tail
curls to screen right from the lower back. Its tip lifts on key 0 and
settles on key 2. Key 1 keeps the approved standing pose.
