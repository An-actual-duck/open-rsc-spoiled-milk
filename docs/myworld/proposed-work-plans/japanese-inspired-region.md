# Japanese-inspired region expansion plan

**Updated December 31, 2026.** The walled capital, mountain shrine and
Ninja village and Mystic Arts Institute are in the editor study. Plan
the outer entrance to the city tunnel before filling the
woods, placing encounters and writing quests.
Names, exact locations, ranks and levels remain adjustable.

| Area | Current state | Next decision |
|---|---|---|
| [Factions and story](#factions-and-story) | Samurai–Ninja conflict drives the main story. The Mystics introduce the Kirin summon. | Show infiltration through the city layout and fixed NPC placements |
| [Island layout](#island-layout) | [32,108 land tiles](../../../dev/myworld/assets/authoring/world/eastern-island/README.md) in a separate editor project, with the capital and mountain shrine in place | Place the Mystics and reserve habitats and entrances |
| [Capital and scenery](#scenery-and-the-capital) | Current layout and population complete in the editor | Keep the three approaches open and reserve an alley for the tunnel |
| [Dungeons](#underground-areas) | Three mountain floors and a planned city passage under the wall | Check both ends of each entrance and leave room for high-tier resources |
| [Tanuki village](#tanuki) | Hidden community on its own plane, reached by playing a drum at the Ancient Tree | Reserve a woodland entrance and a safe return point |
| [Regional equipment](#regional-equipment) | Fans, turtle shell armor, Mystic robes and clan garb planned | Choose crafting methods, tiers and clan rewards |
| [Regional plants](#regional-plants) | 13 growing forms paired with depleted scenery | Choose uses, including whether the Horai tree yields a gem |
| [Fishing](#fishing-locations) | Existing rod and location system available | Place multiple spots and assign catches to rod tiers |
| [Cooking](#cooking-and-meals) | [Seven ingredients](#regional-ingredients) selected and [pantry design](cooking-pantry.md) proposed | Decide storage access, meal benefits and XP |
| [Herblaw bombs](#herblaw-bombs) | Proposed throwable potions with area effects | Choose a damage bomb and a status bomb to test |
| [Ninja scrolls](#ninja-scrolls) | Stackable Magic attacks cast with a fan and made from [log papers and monster offerings](#paper-and-offerings) | Choose the first technique, recipe and batch size |
| [Kami shrines](#kami-shrines-and-blessing) | One altar placed at the mountain shrine | Choose the shrine interaction and recipe access |
| [NPCs](#npc-index) | Base outfits and selected creature animation sets approved in the art branches | Choose encounters and implement gameplay |

The folklore art notes cover reviews through revision `2f55d9e0c`. The
capital has NPC definitions and editor placements. Creature animation
packages alone do not establish live spawns or combat behavior. Keep the
study separate from the game until eastern coordinates, routing and
Wilderness PvP checks are resolved.

## Factions and story

### The capital and the Ninjas

Control of the major ports made the ruling faction wealthy and powerful.
As the capital grew, the Ninja clan lost influence. Most members left
to live in the new capital. Those who stayed behind rely on stealth to
take supplies from wealthy merchants and feed people in need. The city
considers them outlaws. Show the cost to the merchants and the hardship
in the village so players can understand both sides.

**Main quest line under consideration.** The conflict between the samurai
and the Ninjas drives the region's story.

1. Merchants report nighttime raids. The player is tasked with taking
   down the raiders.
2. The player discovers where the stolen goods go and learns why the
   remaining clan members depend on them.
3. The player's goal shifts to brokering peace between the two sides.

**Show the raids through the map.** The nighttime raids belong to the
story. There are no scheduled attacks, moving caravans, merchants walking
trade routes or time-of-day requirements. The player can discover how
the Ninjas get past the sentries by following physical clues.

Reserve a few back alleys for generic low-level Ninjas at fixed locations.
Consider a tunnel from outside the city to one of these alleys, with a
worn dirt path leading to its outer entrance. Together these give the
raids a plausible explanation. Leave NPC counts, hostility, tunnel
endpoints, quest steps and peace terms for later.

### The Mystics and the Kirin

The Mystics are friendly toward the capital and neutral in the conflict.
Both sides respect their command of the arcane. The Mystics pursue
knowledge through study and enlightenment. Membership reflects a shared
discipline and carries no political allegiance.

Important NPCs around the island can offer side quests alongside the
main story. One of the Mystics sends the player to seek the Kirin for
its bounty. This side quest introduces and unlocks the
[Kirin support summon](#kirin-support-summon). Leave the giver, the
nature of the bounty and the steps to earn it open.

## Island layout

### Capital walls

The [editor perimeter](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#capital-perimeter)
uses tall stone walls with openings for the north road (four tiles),
west road (three tiles) and port road (three tiles). Each opening is a walkable
gap with no door, gate object or interaction. Keep the paired crimson
banners and Samurai Sentries on the outside of all three openings.
Close the eastern side completely, including the end of the market road.
Any concealed passage should run below the wall.

Preserve the buildings, streets, port, court and both public approaches
to the Kami shrine. Give the Ninja village and Mystic Arts Institute separate
approaches. Reserve the dungeon entrances and the Tanuki tree before
filling the woods.

### Landmarks and banners

The capital flies crimson and the Ninja village flies indigo. Reserve
the jade banner for the Institute grounds. The coordinates refer to the
[terrain study](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#coordinate-convention)
on level 0, where X decreases to the east. Verify against the latest save
before changing terrain.

| Site | Banner and scenery ID | Starting site | Layout |
|---|---|---|---|
| Samurai capital | Crimson 1392 | 85 × 60 around (1234, 285) | Keep existing city placements and red samurai ranks. |
| [Ninja town](#mountain-village--ranged) | Indigo 1391 | Western mountain village, 23 × 21 around (1333, 194) | Keep the most distant available town site. A lookout watches the path to homes, a storehouse and a training yard. |
| [Mystic Arts Institute](#mystic-arts-institute--magic) | Jade 1393 | Library court at (1276, 233) on the western shelf | Scroll library, two residences, lakeside dining hall and western shrine path. |

Keep the Ninja settlement in the west, away from the capital. The
original temple terrace at (1212, 176) sits above the city approach to
the shrine. Leave it free for now. The western lakeshore has an unused
shrine trail and a rock face suitable for the mountain cave. Keep the
cliffs between the switchbacks intact and the Kami altar at the shrine.

Keep the paddy fields near (1319, 279) and the fishing site near
(1325, 321) available for food gathering. They need no additional clan.
The west road uses the middle bridge. Test routes around the lake before
deciding whether either reserved river crossing needs a bridge.

### Dirt paths and landmarks

Use dirt paths to guide the player between landmarks. Vary their width
and let them break up in the woods. Sketch these together before placing
dense vegetation.

- **City passage.** Branch a faint track off an existing road and let it
  disappear behind cover near the outer entrance. Keep the exit in a back
  alley away from the three sentry posts. Reserve space on both sides
  when planning the city underground.
- **Ninja village.** The editor trail leaves the west bridge at (1291, 278)
  and winds uphill to the lookout at the southeast bend. Retain the
  bamboo screen and keep defenders away from the communal supplies.
- **Mystic Arts Institute.** The dirt path from the library court follows
  the western lakeshore to the cobbles at (1257, 202). A short spur
  marks the future cave entrance. Keep the Institute forecourt public, with
  the dormitories off the route. Leave room for a peaceful Kirin encounter
  away from the dungeon entrance, patrols and the Tanuki tree.

### Forests and encounter areas

Mix familiar trees and harvestables with [regional plants](#regional-plants),
bamboo stands and flowering cherry trees. Keep low- and mid-tier gathering
on the surface. Leave gaps between stands for paths and enough reachable
tiles beside each resource. Use the lower-level members of the new roster
in the wider landscape. Give harder groups recognizable territory with
room to fight and retreat. Adjust slopes and clearings where needed for
patrols, sightlines and access.

These habitat suggestions guide the map pass. Spawn counts, aggression,
exact levels and resource requirements remain open.

| Ground | Encounters to try | Space to preserve |
|---|---|---|
| River bends and shallows | Kappa in shallows, Spiked and River Kappa in separate pockets | Keep fishing banks open and River Kappa pulls clear of bridges. |
| Bamboo woods and cherry clearings | Ninja patrols near their concealed trail, optional Mystic training off the public path | Ordinary trees, common flowers and harvestables reachable from public paths. |
| Sheltered grove off a trail | Nine-tailed Kitsune | Room for foxfire and copies, separate from the peaceful Tanuki entrance. |
| Ridge and high passes | Karasu Tengu, Daitengu and Raijū in separate areas | Allow room for wind knockback and lightning chains without blocking the shrine hike. |
| Rough foothills and cave depths | Red Oni outside, stronger Blue Oni deeper in | Mark the change in difficulty before the first group can engage. |

Reserve repeatable hunting areas for the **81–100** range in the harder
parts of the island. Keep the Kirin's support summon role separate from
hostile spawns. The shelved creatures need no territory yet.

### Underground areas

Plan two distinct dungeons for stronger enemies and higher-tier gathering.

- **Mountain ascent.** Three interior floors lead back to the existing
  seven Hōrai jewel trees on the surface. Each entrance can be used in
  both directions. Keep dangerous encounters in side chambers and leave
  the approaches free. Use level 1 Agility handholds with guaranteed
  success for both ascents and both return climbs. The northern trail
  skips M1. Reserve -14 through -12 for these floors in the global map.
  M1–M3 are design names. The map format still stores integer levels.
  Use entrance 1435 and exit 1436. Generic handholds 1437 remain available
  for ordinary floor patches. The four surveyed climbs use the dedicated
  models below. Moving a pair requires updating MountainAgilityRoute.

  | Climb | Up anchor (1438) | Down anchor, direction 0 | Safe tile on each end |
  |---|---|---|---|
  | M1 ↔ M2 | (1299, 185, -14), direction 0 | 1439 at (1299, 185, -13) | (1299, 186, -14) ↔ (1299, 184, -13) |
  | M2 ↔ M3 | (1268, 173, -13), direction 4 | 1440 at (1268, 172, -12) | (1268, 172, -13) ↔ (1268, 171, -12) |

  Both descent anchors sit on the first blocked tile below the lip.
  The [rock fitting recipe](../../../dev/myworld/assets/authoring/world/eastern-caverns/descents.py)
  uses the saved slope heights. The player steps onto dry ground or
  walkable ice at the rim. Both ends must still exist for a climb.

  The Watchtower quest owns 998 and must keep its original destination.

  | Floor | Outside mouth on 0 | Inside mouth | Population and resources |
  |---|---|---|---|
  | M1 · Lower caverns (-14) | Institute trail (1261, 210) | (1264, 210) | 3 Red Oni, silver and Heavenly light mushrooms |
  | M2 · High pass (-13) | North trail (1288, 146) | (1288, 149) | 6 Red Oni and 2 Raiju, mithril, red spider lilies and Foxfire blossoms |
  | M3 · Summit (-12) | Jewel grove (1285, 177) | (1288, 177) | 5 Raiju and 5 Blue Oni, adamantite, crystalline roses and Moon bamboo |

  The [cavern roster](../../../dev/myworld/assets/authoring/world/eastern-island/cavern-population.tsv)
  lists level, X, Y and NPC ID. It records the 21 spawns at the time of the climb revision. Keep each within one tile of its post, away from
  handhold landings and entrances. The grove remains on level 0.

  Shuten-doji (943) is ready for boss placement. The [walking sheets](../../../dev/myworld/assets/authoring/monsters/eastern-caverns/pack-island.py)
  cover Kappa (944), Spiked Kappa (945), River Kappa (946), Karasu Tengu
  (947), Daitengu (948), Nine-tailed Kitsune (949), Kirin (950) and Tanuki
  (951). These eight are placeable without combat or drops. Preserve
  Kirin and Tanuki as non-hostile. The fox has a separate resting fan
  and a three-pose walk. Special attacks remain in the approved packages.

  The first pass uses non-aggressive melee encounters at provisional
  levels 72 (Red Oni, 940), 84 (Raiju, 941) and 94 (Blue Oni, 942).
  Each sheet includes the primary attack and the planned special. Wire
  the ground slams and Thunder Claw separately before balancing drops.
  The new regional plants still need their gathering rules.
- **Beneath the capital.** Plan the [Ninja passage](#dirt-paths-and-landmarks)
  from outside the walls to a back lane. Decide whether it connects to
  the harder dungeon. Keep the route independent of palace access. Leave
  the market counters, item spawns, guard posts and doorways intact.

Mark both surface entrances, their underground arrivals and the return
tiles together. Keep arrivals out of immediate combat and check a player
can leave without a quest item. Decide later whether the dungeons connect.
The hidden village has its own plane, independent of both dungeons.

## NPC index

| Design | Intended role | What remains to decide |
|---|---|---|
| [Ninja](#mountain-village--ranged) | Outlaw clan, ranged patrols with darts through shuriken | Patrol bounds, loot and any special throws |
| [Commoner](#samurai-city--melee) | Male and female citizens in dyed robes, using Man stats | Pickpocketing and drops |
| [Samurai](#samurai-city--melee) | Three ranks wielding steel two-handed swords | Loot and Thieving |
| [Imperial court](#imperial-court) | Eight named palace characters, including the ruler and guard commander | Quest assignments and dialogue |
| [Mystic](#mystic-arts-institute--magic) | Neutral scholars friendly to the city | Headmistress Chiyo, two Institute ranks and eventual fans |
| [Kappa](#kappa-family) | Claw and single-target Sumo Strike | Stun behavior |
| [Spiked Kappa](#kappa-family) | Claw and nearby shell slam | Bleed values |
| [River Kappa](#kappa-family) | Claw and magic pull | Water hand travel and pull limits |
| [Red and Blue Oni](#red-and-blue-oni) | Club swing and target-centered ground slam | Stagger and stun durations, damage rounding |
| [Shuten-dōji](#shuten-dōji) | Level 210 mountain boss with a flail, fire breath and sake | Arena, drops and playtesting |
| [Karasu Tengu](#karasu-tengu) | Rising draw cut and three-hit cross slash | Range and strike allocation |
| [Daitengu](#daitengu) | Hidden kunai and wind cone | Cone width and knockback trial |
| [Nine-tailed Kitsune](#nine-tailed-kitsune-foxfire) | Primary Foxfire and special [illusions](#nine-tailed-kitsune-illusions) | Target priority, copy lifetime and durability |
| [Kirin](#kirin-support-summon) | Support summon unlocked through a Mystic side quest | Bounty, eligible nodes and rates |
| [Raijū](#raijū) | Melee bite and Thunder Claw with up to four lightning jumps | Trigger chance, jump range and damage |
| [Tanuki](#tanuki) | Non-hostile NPC with completed idle and walk animations | Place the Ancient Tree and choose the drum parts and tasks |
| [Other concepts](#front-poses-awaiting-gameplay-design) | Front poses only, shelved for now | Individual roles and abilities |

## Combat goal

Give players several places to train melee, ranged and magic combat against
distinct opponents in the **81–100** bracket. Lower ranks make the settlements
useful earlier and introduce the weapons and spells that tougher enemies use.

At the planning baseline (`fe133df58`), only Bloodvelds, Greater Demons and
Sapphire Dragons had more than two permanent placements apiece in this band.
Levels 88–95 had none. A single ranged-capable Ogre Guard accounted for the
entire bracket's ranged coverage. Prioritize groups players can return to,
especially around level 93. Count roaming enemies and accessible groups
separately from one-off quest fights and bosses when reviewing coverage.

## Player experience and proposed roster

Samurai, Ninjas and Mystics match in combat level, health and primary
power at each rank. They specialize in melee, ranged and magic respectively.

The Palace Samurai is level 87. Keep the earlier melee targets of 89 and
95 and ranged targets of 82 and 93 in mind when filling remaining gaps.
Consider Slayer tasks where enough spawns are accessible.

### Samurai city · melee

The island study has [ten merchants](#capital-market), 14 Commoners
and 18 samurai in three ranks, plus eight members of the [imperial court](#imperial-court).

Use **Commoner** for both male and female citizens. Match Man (ID 11)
at level 9 with 7 HP, 11 melee Power and 8/0/0 melee, ranged and magic
Defense. Use the unarmed attack. Vary the basic robe, sash, hair and skin.
The four base palettes are Indigo, Madder, Willow and Walnut.
Choose the kosode by body type as described under [humanoid fittings](#humanoid-fittings).

The [Commoner roster](../../../dev/myworld/assets/authoring/world/eastern-island/capital-commoners.tsv)
has one resident in each of the six homes. Each can move along three tiles
indoors. Eight more walk short stretches around the market, workshops and
tea house. Their routes avoid shop counters, doorways and samurai patrols.
NPC IDs 914–921 pair the male and female outfits in palette order.

All three ranks wear red lacquer to match the crimson banners. The red
darkens with rank. Each wears a forked helmet and carries a steel two-handed
sword. They defend themselves
in melee when attacked. The sentries do not inherit the Paladin’s spells.
Katsuro retains his own helmet.

| Rank | NPC ID | Count | Reference | Level | HP | Melee Power | Defense (melee/ranged/magic) | Lacquer |
|---|---:|---:|---|---:|---:|---:|---|---|
| Samurai Patrolman | 911 | 8 | Knight (322) | 60 | 56 | 62 | 63/38/13 | Light red |
| Samurai Sentry | 912 | 6 | Paladin (323) | 75 | 61 | 91 | 60/47/20 | Scarlet |
| Palace Samurai | 913 | 4 | Hero (324) | 87 | 83 | 92 | 84/67/29 | Dark crimson |

Three patrolmen cover the central market crossing. Five more roam the
west market, palace road, north market, east market and workshop street.
Sentries stand between the crimson banners, outside the [city walls](#capital-walls)
at the port, west road and north road. Two Palace Samurai flank the steps
and two flank the inside of the courtyard entrance. Keep the middle lanes open.

The [level 0 placement list](../../../dev/myworld/assets/authoring/world/eastern-island/capital-samurai.tsv)
records starting tiles and inclusive roaming bounds for the authoring
project. Placements go into the game with the island map export.
The [population fitting](../../../dev/myworld/assets/authoring/equipment/capital-population/README.md)
covers the Commoner and samurai equipment, including melee.
Commoner loot and Thieving decisions remain pending.

### Imperial court

Emperor Harunobu rules the capital. Keep the Shogun available as a possible
boss. Captain Katsuro commands the palace guard and is a named individual,
separate from any repeatable samurai rank. Like the rest of the court, he has no combat level and cannot be attacked.

| Character | NPC ID | Location (level 0) | Role and personality | Clothing |
|---|---:|---|---|---|
| Emperor Harunobu | 922 | Throne (1258, 262) | Dignified but approachable. Occasionally drops the formalities when talking to an adventurer. | Crimson and gold royal robes |
| Empress Kaede | 923 | Beside the throne (1256, 262) | The emperor’s consort. Politically astute and quick to notice what a visitor leaves unsaid. | Ivory and gold royal robes |
| Prince Akihiko | 924 | Courtyard near the west wing (1265, 269) | Restless heir who wants to hear about adventures and have a few of his own. | Navy and gold royal robes |
| Lord Masanori | 925 | Audience hall (1261, 264) | Chancellor and chief adviser. Distrusts outsiders and insists on court protocol. | Dark purple formal wear |
| Lady Ayame | 926 | Reception table (1264, 262) | Diplomat. Friendly and better informed than she lets on. | Pale pink formal wear |
| Fumiko | 927 | East archive (1246, 271) | Imperial scribe and historian. Can turn a simple question into a long history lesson. | Muted green formal wear |
| Natsume | 928 | East side of the hall (1253, 263) | Calm, mysterious spiritual adviser and liaison to the Kami shrine. Knows the region’s supernatural creatures. | White and red formal wear |
| Captain Katsuro | 929 | Outside the guard quarters (1264, 272) | Stern, honorable commander of the palace guard. Unimpressed by boasts. | Samurai armor and two-handed sword with a unique captain’s helmet |

Reuse the [formal and royal outfits](https://github.com/An-actual-duck/open-rsc-spoiled-milk/tree/51d8d155f7d748425b64913d1f0ad690a4b9b177/dev/myworld/assets/authoring/equipment/city-formal)
with the clothing colors above. Keep Natsume in formal wear so the Sokutai
silhouette stays distinctive for magic users. Give only Katsuro the
[captain’s helmet](../../../dev/myworld/assets/authoring/equipment/palace-captain/README.md)
in slot 5. Ordinary guards retain their forked crests. The [eight fixed placements](../../../dev/myworld/assets/authoring/world/eastern-island/imperial-court.tsv)
are in the island study. Keep quest logic and dialogue for the quest pass.
The NPC definitions and equipment are ready for the island map export.

### Mountain village · ranged

The [Ninja settlement](#the-capital-and-the-ninjas) in the editor study
centres on (1333, 194, 0). Four homes share a storehouse and an outdoor
cooking fire. The lookout and storehouse have packed dirt floors. Each
home has a dirt entry that gives way to woven mats farther inside. Keep
these thresholds uneven to reflect the clan’s limited means. The hall
retains a full mat floor. Two indigo banners flank its fenced court.
Keep the two target lanes clear of through traffic. The lookout has an
open front facing the bend. The trail leaves the paddy fields untouched.

Keep the new southwest shore approach open for fishing. The bank near
(1364, 212, 0) needs space to stand beside the water. Leave the way down
clear when adding trees, harvestables and patrols.

Everyone in the village belongs to the clan and wears its dark uniform.
Use hooded Scouts, Raiders and Shadows for ordinary residents, including
those at home. Leave Commoners and civilian shopkeepers in the capital.
Named characters leave their heads uncovered and keep their rank belt.

| Rank | NPC ID | Level | HP | Ranged Power | Defense (melee/ranged/magic) | Weapon | Belt |
|---|---:|---:|---:|---:|---|---|---|
| Ninja Scout | 930 | 60 | 56 | 62 | 13/63/38 | Darts | White |
| Ninja Raider | 931 | 75 | 61 | 91 | 20/60/47 | Throwing knives | Indigo |
| Ninja Shadow | 932 | 87 | 83 | 92 | 29/84/67 | Shuriken | Green |

All three defend themselves with single-target throws up to five tiles
away, including at point-blank range. They share the same dark hood,
tunic, trousers, wraps and boots. Only the sash and its knot take the
rank dye. Reserve deep crimson for the two named Masters. Patrol
aggression, special throws and loot can be decided with the encounters.

#### Shared storehouse

Ren (933) runs the village’s only shop. He is a hoodless, noncombatant
Raider with an indigo belt. Talk to him or use Trade for plain darts,
throwing knives and shuriken. Each weapon starts with 100 each in tin,
copper and bronze, 75 iron, 50 steel and 25 mithril. The shop carries
no poisoned weapons or clan clothing. Reserve the hall for clan leadership
and future assignments.

#### Village supplies

Each level 0 pickup respawns one item every 60 seconds. The two rice
bundles respawn independently. Leave the display shelf beside Ren clear
because he occupies its only approach.

| Item | ID | Location | X | Y |
|---|---:|---|---:|---:|
| Tin shears | 144 | Storehouse, west crate | 1336 | 195 |
| Rice | 3648 | Storehouse, open crate by the sacks | 1333 | 194 |
| Rice | 3648 | Storehouse, east crate | 1332 | 196 |
| Bowl | 341 | Lower home, low table | 1335 | 203 |
| Thread | 43 | West home, open crate | 1343 | 189 |

#### Village posts

The level 0 editor study has six Scouts, four Raiders, two Shadows,
Ren and the two Masters. Each starts with a fixed post. The two lookout Scouts flank
the path into the village, with a clear tile between them. One Scout
and two Raiders train beside the dummies, leaving both throwing lanes
open. The Shadows stand inside the compound, one below each banner.
Ren stands beside the display shelf with a clear aisle from the door.

| Post | NPC | X | Y | Location |
|---:|---|---:|---:|---|
| 1 | Ren | 1333 | 195 | Storehouse shelf |
| 2 | Scout | 1327 | 202 | Bend by the lookout |
| 3 | Scout | 1341 | 188 | West home |
| 4 | Scout | 1343 | 202 | South home, clear of the narrow passage |
| 5 | Scout | 1335 | 201 | Lower home |
| 6 | Scout | 1326 | 192 | Practice line |
| 7 | Raider | 1341 | 194 | Middle home |
| 8 | Raider | 1324 | 193 | Training dummies |
| 9 | Raider | 1329 | 196 | East of the hearth |
| 10 | Shadow | 1335 | 191 | West banner |
| 11 | Shadow | 1330 | 191 | East banner |
| 12 | Raider | 1322 | 192 | East side of the training yard |
| 13 | Scout | 1329 | 202 | Across the path from post 2 |

Check these positions again if the furnishings change. With all posts
occupied, leave a clear route to each entrance, both targets, Ren’s
customer tile (1334, 195) and the southwest fishing bank.

#### Clan leadership

Both Masters wear black Ninja garb with a deep crimson sash. They are
hoodless, unarmed and noncombatant. The title identifies their shared
rank. Daichi leads the clan and Kaori is his second in command. Reserve
their dialogue and quest roles for the story pass.

| Name | NPC ID | Clan hall post (level 0) | Appearance |
|---|---:|---|---|
| Master Daichi | 934 | Behind the west end of the table (1334, 186) | Silver hair and a long beard |
| Master Kaori | 935 | East of the table (1330, 187) | Dark shoulder-length hair |

### Mystic Arts Institute · magic

**[Editor layout, December 31](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#mystic-arts-institute).**
The Institute serves the role of the Wizards’ Tower. Its heart is a
south-facing library above a small court. Four two-tile scroll shelves
line the north wall. Two low tables and floor cushions flank
a clear middle aisle. Jade banners flank the court. Two small
residences with floor futons face uphill toward the library. The court
slopes down from height 76 to 52. Stone paths link the entrances and
woven bamboo covers the interiors.

The cross path continues east to a shared dining hall. Two low tables
seat eight on jade cushions. A brick kitchen wing opens off the dining
room with a sunken hearth at (1267, 237). Include this hearth in the
future cooking interaction alongside the capital’s public cooking pit.

Two open tiles separate the library’s east wall from the uphill path.
The court is 50 cardinal steps from the existing western trailhead.
The path passes the planned mountain cave on its way uphill. The capital already
connects to the eastern approach. The two trails meet at (1217, 190),
below the shared climb. This lets the Mystics visit the shrine without
creating a shortcut past the switchbacks.

The [Institute roster](../../../dev/myworld/assets/authoring/world/eastern-island/institute-mystics.tsv)
has four Apprentice Mystics and two Learned Mystics. Reserve Enlightened
Mystics for other locations later. Headmistress Chiyo (939) leads the
Institute. She wears gold Sokutai robes and leaves her silver hair
uncovered. She has no combat level, attack option or quest script.

| Post | Occupant | Start X, Y |
|---|---|---|
| Library, head of the central aisle | Headmistress Chiyo | 1277, 229 |
| Library, east shelves | Apprentice | 1274, 229 |
| Library, west table | Learned | 1280, 231 |
| West lawn, teacher and pupil | Learned and Apprentice | 1283, 231 and 1283, 234 |
| Between the residences | Apprentice | 1278, 237 |
| Outside the kitchen | Apprentice | 1270, 237 |

Later, place a few Mystics in the capital and two at the Kami shrine.
Keep a peaceful route to the [Kirin quest giver](#the-mystics-and-the-kirin).
The giver is still undecided.

All three ranks wear wide-sleeved Sokutai robes. Rank reflects progress
in magical study. Mystics of any rank can appear away from the hall.

| Tier | Rank | What the rank conveys |
|---|---|---|
| 1 | Apprentice Mystic | A student learning to sense magic. |
| 2 | Learned Mystic | A scholar skilled in applying magical theory. |
| 3 | Enlightened Mystic | A teacher who understands the deeper principles of magic. |

The three generic ranks retaliate when attacked.
At distances of one to five tiles they cast one spell at a time, with equal
odds among their own spells. Magic is their strongest defense and ranged
their weakest. The defense column lists melee, ranged and magic in order.

| Mystic | NPC ID | Level | HP | Magic power | Defense | Spellbook |
|---|---|---|---|---|---|---|
| Apprentice | 936 | 60 | 56 | 62 | 38 / 13 / 63 | Wind Slash (Air II), Thunder Ball (Thunder I) |
| Learned | 937 | 75 | 61 | 91 | 47 / 20 / 60 | Earth Burst (Earth III), Water Burst (Water II), Acid Splash (Acid II) |
| Enlightened | 938 | 87 | 83 | 92 | 67 / 29 / 84 | Fire Pillar (Fire IV), Ice Crystal (Ice III), Thunder Strike (Thunder III) |

[Mystic spell selection](../../../server/src/com/openrsc/server/content/npccombat/MysticSpells.java)
uses the player spellbook's damage caps, projectiles, hit effects and
elemental rules. Nearby players can be caught in splash damage, lightning
jumps, Burn, Slow and shattering ice. Nearby villagers are safe. Keep
practice bouts voluntary and away from the quarters.

## Scenery and the capital

The furnished capital is the regional hub on the scale of Varrock or
Falador. Keep Classic’s medieval fantasy feel and draw on different periods
of Japanese architecture. Use the city as a visual reference for the village and Institute.
Reuse its timber framing, woven fibers, plaster, clay, stone and hand-forged
fittings. Give each smaller site a distinctive approach.

The [placement guide](../../../dev/myworld/assets/authoring/world/castle-town/README.md)
lists editor IDs, collision and direction rules. The building kit includes
two bamboo mat orientations, red clay roof 6 and paper boundaries 229–232.
[Capital materials](../../../dev/myworld/assets/authoring/world/castle-town/README.md#capital-materials)
add charcoal ceramic roof 7 for homes and workshops, woven bamboo awning
8 for the five display corners and cedar shingle roof 9 for the port.
Use stone, brick and packed dirt for new floors across the island. Keep
cobblestone outdoors and use grey stone or brick in shops. Retain woven
bamboo mats in living spaces, palace rooms and the tea house. Avoid wood
planks for building floors, including the ordinary and bridge variants.
The existing port piers use raised decks over water intentionally.

Scenery 1376–1403 covers the first 28 models, 1404–1410 the seven regional
plants and 1411–1418 the eight custom depleted forms. The Kami altar is
1419. The [crop models](#regional-ingredients) occupy 1420–1425. Placement
and gameplay are separate from availability in the editor.

### Capital market

Use the [Eastern island scenery list](eastern-island-scenery.md) for
district suggestions, editor IDs, footprints and approval status. The
fish market is the reference for the covered corners. Use approved market props
1426–1431, scroll shelf 1432, floor futon 1433 and royal futon 1434. Leave bookcases and raised beds
out of this region. Reserve the royal quilt for the castle.

Preserve the city route toward the eastern lakeside approach at
**1217, 208** and the shared climb. The **85 × 60** plain at X 1192–1276,
Y 255–314 contains the palace, market, homes and port. Keep shops and
docks reachable without palace access.

The Eastern island editor project has ten fixed, noncombat merchants on
level 0. Each uses the approved shopkeeper outfit with a headband, jacket,
apron and sandals. Sayo, Kinu, Hana and Ume wear the fitted jacket in
their existing colors. Talk for a greeting or use Trade to open the shop.
The island placements remain in the authoring project pending world integration.

| Merchant | ID | X, Y | Shop and initial stock |
|---|---:|---|---|
| Genji | 901 | 1238, 309 | Fish market. Buys 16 kinds of raw fish and sells none. |
| Taro | 902 | 1224, 310 | Six fishing rods through maple. No bait. |
| Isamu | 903 | 1267, 288 | Two-handed swords from tin through mithril. |
| Akira | 904 | 1242, 286 | Normal, oak and willow longbows plus tin through mithril arrows. |
| Sayo | 905 | 1223, 262 | Fighting fans. Empty until the weapons are ready. |
| Goro | 906 | 1253, 286 | Kappa shell armor. Empty until the armor is ready. |
| Kinu | 907 | 1224, 288 | Mystic robes. Empty until the Sokutai gear is ready. |
| Hana | 908 | 1226, 299 | Cabbages, onions and potatoes. Buys additional fruit and vegetables. |
| Ume | 909 | 1211, 301 | Tea, bread and cooked meat. Buys prepared meals and cooked fish. |
| Jiro | 910 | 1268, 302 | General store with containers, rope and basic tools. |

**Market frontages.** Mix rectangular buildings with L-shaped shops.
Give the fish buyer a covered 5 × 3 corner facing the port steps. Show
fresh catches on the counter as scenery even when trade stock is empty.
Face the produce baskets toward the square. Recess the armorer's and
textile merchant's displays and give the tea house a deeper veranda.
Keep awnings over the display and leave a clear aisle to each door.
Use the fish market as the reference for a deeper canopy with two posts.
Plan low timber stalls and racks that can turn a corner between the posts,
with room for the merchant behind them. Start with a fresh fish rack.
Reuse barrels near the port, archery targets by the bow shop and training
dummies where shoppers can try weapons.
Check the stalls with roofs shown and hidden. Three garden homes and
the forge yard break up the rows beyond the market.

**Food merchants.** Only low-tier produce and simple low-tier meals may
appear for sale. Let players sell better crops and dishes for coins. Keep
those purchases out of the shop inventory, including after a restock or
world restart. Check this with a second player. The fish buyer retains the
separate zero-stock rule.

**[Layout study](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#capital-layout).**
Place the fish buyer and rod merchant opposite one another above the port
steps. Compare the seven core shops with a fuller market that adds a
produce stall, tea house, paper seller, apothecary, textile merchant,
general store and jeweler. The full proposal fits six homes, a bank,
forge, workshop, public kitchen, cargo shed and palace compound alongside
the businesses. If the streets feel crowded, defer the jeweler until gems
have a regional use and fold textile supplies into the clothier.

Genji, Hana, Ume and Jiro only resell goods they normally stock.
The [shop definitions](../../../server/plugins/com/openrsc/server/plugins/custom/myworld/npcs/CapitalMerchants.java)
list the accepted goods, prices as percentages of base value, quantities
and restock intervals. Future regional fish and recipes need entries in
the appropriate buyer lists. Paper, herbs, textiles and gems still have
space in the market for later use.

### Regional equipment

- **Fans.** Equip a fan as the weapon and [ninja scrolls](#ninja-scrolls)
  as ammunition. The scroll determines the technique. Fan materials and
  crafting steps remain open.
- **Turtle shell armor.** Combine turtle shells dropped by [Kappa](#kappa-family)
  with metals. Choose eligible variants, metal tiers and piece costs. If
  River Strike also uses a River Kappa shell, compare the cost of a lasting
  armor piece with the cost of repeat scroll batches before setting drops.
- **Mystic robes.** Use the [Sokutai outfit](#humanoid-fittings) for the
  player robes. The proposed crafting route spins metal into thread and
  combines it with wool. Different metals would determine robe tiers.
  Decide spinning tools, quantities and levels during recipe design.
- **Ninja garb.** Reserve the outfit for the clans. Keep it out of city
  shops. Consider a regional assignment system inspired by Slayer and
  belt progression. Players would complete clan assignments, advance in
  rank and earn new gear. Player ranks, rewards and the relationship to
  [NPC ranks](#mountain-village--ranged) remain open.

### Building kit and garden scenery

| Piece | Design | Placement and follow-up |
|---|---|---|
| Bamboo mat floor | Warm straw-colored weave with thin dark edging | Keep the repeating seams quiet. Alternate the two orientations where appropriate. |
| Red clay roof | Rows of rounded overlapping tiles with a dark lip | Check the ridge and corners on both a small house and a broad shrine roof. |
| Paper screen wall | Warm ivory paper behind a dark wooden lattice, with a solid timber sill | Match adjoining posts and door heights. Keep the grid large enough to read at normal zoom. |
| Single sliding door | One framed paper panel, recessed pull and visible track | Opens individually and returns after three seconds. Sliding animation is still open. |
| Double sliding doors | Paired paper panels with matching pulls at the center | Place adjacent halves facing the same direction. Each opens independently. |
| Bamboo | Short, medium and tall clumps with jointed stalks, leafy tops and varied lean | Each clump has a matching cut state. Chopping and yields are open. |
| Flowering cherry tree | Spreading branches, dark forked trunk, broken clusters of pale pink blossom | Use the smaller tree for gardens and the larger one for avenues. Sparse fallen petals can mark the canopy edge. |
| Wall masks | Horned oni and a Japanese goblin mask | Choose a red oni, blue oni or tengu mask to suit the building. |

### Selected additions

These 14 additions round out the original list above. Favor pieces that
work in several locations. Use existing scenery and textures for the
remaining details. The designs and placements below are suggestions.

| Piece | Suggested design | Places to reuse it |
|---|---|---|
| Bamboo fencing | Short runs of split stalks tied to thicker posts | Gardens, village lanes and training grounds |
| Curved bridge | A shallow wooden arch with low rails and clear approaches | Canal crossings, gardens and the castle approach |
| Clan banners | Vertical cloth with a large, simple crest and a distinct color per clan | Patrol routes, settlements and courtyards |
| Courtyard walls | Pale earthen panels with a dark tiled cap | Residences, compounds and castle grounds |
| Torii gates | Vermilion uprights and a broad projecting lintel | Shrine entrances and hillside shrine paths |
| Stone lanterns | A squat pedestal, open light chamber and broad stone cap | Shrine paths, bridges and gardens |
| Paper lanterns | A ribbed paper shade with dark end caps | Shopfronts, inns and covered entries |
| Low tables | A broad wooden top on short legs | Homes, inns and meeting rooms |
| Floor cushions | A separate square cushion with a contrasting edge | Table seating and quiet rooms |
| Hanging scrolls | A narrow wall hanging with bold brushwork | Homes, halls and temples |
| Scroll shelf | Cedar shelves with tied rolls | Studies, paper and fan shops |
| Floor futon | Indigo quilt and pillow | Homes and guest rooms |
| Royal futon | Crimson quilt with gold crest and underlay | Castle sleeping quarters only |
| Cooking pit | Sunken hearth with a suspended pot | Public kitchen, tea house and homes |
| Sake barrels | Straw wrapping, rope bands and a bold painted mark | Storerooms, market stalls and inns |
| Waterwheels | Exposed wooden paddles aligned with the waterline | Canal workshops and mountain streams |
| New flowers | Small, readable clusters that mix with existing ground cover | Garden borders, roadsides and woodland clearings |

The curved bridge is a fixed two-by-five walkable surface. Place it once
over existing water with level, clear approaches and a cardinal orientation.
Clicking the deck walks across the arch. Keep both approaches clear of
fishing spots and decorations.

Use iris, camellia and white bell flowers in garden borders.
Try the same clan crest on banners at the
city entrance and inside the grounds. Check that players can still tell
districts apart with roofs and upper floors hidden.

### Building kit checks

1. Furnish one small inn. Use the bamboo mat floor, clay roof, paper walls,
   paired entrance and single interior door. Hang a paper lantern outside
   and put a low table and cushions inside to check the scale against a player.
2. Enclose a garden with bamboo fencing and a courtyard wall. Use a torii
   and stone lanterns to lead from the garden to a shrine. Check visibility
   through the bamboo, cherry blossoms and flowers.
3. Try the curved bridge at a canal crossing. Place a waterwheel on the
   bank and use clan banners to mark the route to the castle.

Check tile repeats and corners, door openings from both sides, player
footing across the bridge, and wall decorations under camera rotation.
Compare the editor and game at normal zoom. Bamboo harvesting, hearth cooking
and moving scenery still need implementation.

### Visual references

- [Web Japan on sliding paper screens and wood lattice](https://web-japan.org/kidsweb/virtual/house/house03.html)
  and [rush-mat rooms](https://web-japan.org/kidsweb/explore/housing/q7.html).
  Use the rectangular mat layout as inspiration for the bamboo floor.
- [Nagamachi samurai district](https://www.japan.travel/en/spot/668/)
  for earthen walls enclosing homes and gardens.
- [Kurashiki's historic canal quarter](https://www.japan.travel/en/us/blog/preserving-the-past-in-kurashiki/)
  for the relationship between buildings, water and paths.
- [Shrine and temple traditions](https://www.japan.travel/en/guide/shrine-and-temple-traditions/)
  for the difference between a shrine approach and a roofed temple gate.

## Regional plants

**Available for placement.** Use the growing ID when mapping a resource.
The [depleted models](../../../dev/myworld/assets/authoring/world/castle-town/README.md#depleted-plants)
are paired with their plants. Collection, item definitions, shears or axe
requirements, XP, yields, respawn times and uses remain open.

| Growing ID and plant | Depleted state | Possible use to investigate |
|---|---|---|
| 1385 Iris, 1386 Camellia, 1387 White bell flowers | 1270 disturbed soil | Common ingredients for frequently made potions. Give each a reason to be gathered. |
| 1404 Sacred lotus | 1411 floating pads | Petals as a Herblaw ingredient. Place within reach from a bank. |
| 1405 Red spider lily | 1270 disturbed soil | Herblaw secondary for a harmful effect or its remedy |
| 1406 Sakaki | 1412 cut stems | A shrine plant supplying branches for Herblaw or a quest |
| 1407 Heavenly light mushroom | 1413 fallen log | Caps for a restorative potion |
| 1408 Foxfire blossom | 1270 disturbed soil | Herblaw secondary associated with fire |
| 1409 Moon bamboo | 1414 cut silver stalks | Distinctive shoot for Herblaw |
| 1410 Horai jewel tree | 1415 intact tree without fruit | A new gemstone obtained through Harvesting |
| 1380–1382 Short, ordinary and tall bamboo | 1416–1418 matching cut stalks | Decide whether these provide building material, edible shoots or both |

**Herblaw.** Start by looking for gaps in the
[existing ingredient families](../in-progress-work-plans/herblaw-side-ingredient-expansion-plan.md).
Match supply to expected use. Check whether a proposed ingredient would
replace an existing gathering spot or duplicate a secondary. Keep the
three common flowers easy to reach. Leave the Tengu fan out of the flora
list to avoid confusion with equipment.

**Horai jewel tree.** Explore a gem that grows on the tree and can be
picked without cutting it down. Decide whether players harvest an uncut
gem directly or extract one from a jewel fruit. Before adding an extra
processing step, choose a use for the cut gem, check where it belongs in
Crafting and consider jewelry and Enchanting. Leave rarity and the
relationship to mined gems open. Test the intact canopy through respawn.

## Fishing locations

Plan several fishable stretches of water across the region. Give each
location multiple usable spots, with a mix of familiar and regional catches.
The three new catches are selected. Their locations and rod tiers remain open.

| Location | Existing catches to consider | Planned new catch | Placement goal |
|---|---|---|---|
| Mountain streams | Trout, salmon | Ayu | Several clear banks along the village route |
| Lowland river and sheltered canals | Pike, trout | Catfish | A town fishing area close to a kitchen, clear of bridge traffic |
| Coastal shallows and piers | Shrimp, sardines, herring, mackerel | Squid | Easily reached spots for ordinary meals |
| Outer coast or harbor mouth | Cod, tuna, bass | Existing catches only | More demanding catches with room for several players |

Follow the [Fishing rework](../completed-work-plans/fishing-rework-plan.md)
and [current pool definitions](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/fishing/Fishing.java).
Spots in a location share a catch pool. The equipped rod selects its own
tier and up to three tiers below. Check each proposed pool with appropriate
rods, including lower rods for players returning for common fish. Check
boundary coordinates, Examine lists and casting access from shore. Keep a
quiet fishing option outside River Kappa pull range. Decide whether each
new catch can yield [fish oil](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/cooking/ObjectCooking.java)
and how that would affect Herblaw.

## Cooking and meals

The [Cooking and pantry plan](cooking-pantry.md) covers the wider overhaul.
Players can cook directly from a personal pantry at ranges and store the
results there. Campfires use carried supplies only. Complex meals should
grant a modest benefit alongside healing while preserving the value of
potions. An XP bonus of roughly 10% per ingredient is under consideration.

Give familiar fish a place in regional recipes alongside the new catches.
Test a meal made with existing fish and one with a regional catch after
checking bulk preparation with pizzas and cakes. Use the sunken hearth (1401)
as the public cooking pit in place of a range. It is currently decorative.
Add range recipes and test access before opening the kitchen. Include it
in the future pantry system and keep campfires inventory-only.

## Regional ingredients

**Artwork ready for review, December 28.** The [regional item art](../../../dev/myworld/assets/authoring/items/regional-ingredients/README.md)
includes the four crops, raw, cooked and burnt catches, gathered plants,
recolorable paper and blank scrolls, and optional tied scroll and bomb
designs. The extra forms let us compare possible yields before choosing
recipes. All 11 wood palettes have previews.

The [crop ID table](../../../dev/myworld/assets/authoring/world/castle-town/README.md#regional-crops)
pairs growing scenery 1420–1423 with items 3648–3651. Rice stubble
and the picked persimmon tree have IDs 1424 and 1425. Soybeans and
wasabi reuse Damaged Ground. All six models are available for placement.
Harvesting requirements, yields, timers and recipes are pending. Check
orchard spacing, the waterline at rice and wasabi, and harvest reach
from walkable ground in the game and editor.

**Selected for planning, December 27, 2026.** Four crops and three catches
are approved for the first selection. Recipes and placements are examples.
No collection levels, rewards or recipe values have been assigned.

Checked against the server item
definitions, item constants and normal catch pools at `ac1cfdc90`. Reuse
existing ingredients where they cover the same role. For instance, use
cabbage instead of adding napa cabbage. Keep edible seaweed distinct from
ordinary seaweed. Giant carp already exists and needs a separate check
of quest access before considering it for regular meals.

| Harvestable | Where it could grow | What it adds |
|---|---|---|
| Rice | Flooded fields below the village | A shared base for rice balls, bowls and stuffed fish dishes |
| Soybeans | Dry plots beside paddies | Beans for meals, with tofu or miso as optional future products |
| Wasabi | Shaded stream edges | A fresh seasoning for several fish dishes |
| Persimmon | Small orchard near the town | A fruit for drying or sweet dishes away from the fishing route |

| Catch | Role in a meal |
|---|---|
| Ayu (sweetfish) | A stream specialty for [grilled fish mixed with rice](https://www.maff.go.jp/e/policies/market/k_ryouri/search_menu/5828/index.html) |
| Catfish | A lowland catch for a pot with existing onion and cabbage |
| Squid | A seafood catch with a different preparation, such as [stuffing it with rice](https://www.maff.go.jp/e/policies/market/k_ryouri/search_menu/829/index.html) |

**Reuse** salmon, tuna, trout, shrimp, sardines, mackerel, cod and bass
alongside eggs, flour, cabbage, onion, potatoes, mushrooms, edible seaweed,
chicken, beef and spices.

**Optional eighth ingredient.** Consider edible bamboo shoots from the
existing ordinary clumps. Keep this separate from the proposed moon bamboo
ingredient for Herblaw. Leave sea bream in reserve unless it fills a
distinct role that ayu and existing fish cannot cover.

## Herblaw bombs

**Design intent.** Give players a way to turn potions into throwable weapons
through Herblaw. A bomb damages the chosen target. When it bursts, nearby
enemies take splash damage or receive a status effect, depending on the
recipe. Players aim at one enemy and can use its position to catch a group.

**First two recipes to try.** These are examples for testing. Names,
ingredients and numbers are open.

| Working name | Possible regional ingredient | What the player sees |
|---|---|---|
| Foxfire bomb | Foxfire blossom | A direct hit and a burst that deals a portion of the hit to nearby enemies |
| Spider lily bomb | Red spider lily | A direct hit and a cloud that poisons nearby enemies |

Start with a one-tile radius around the target. Compare the damage bomb
with Water spells and shuriken against the same group. Give the status
bomb a reason to be used even when its immediate damage is modest.

**Suggested handling.** Throw one bomb at one target. Spend one bomb at
release regardless of the number of enemies caught. Resolve the burst once
at impact, exclude the primary from the splash and check each nearby enemy
for combat eligibility. A secondary hit should never start another burst.
[ThrowingEvent](../../../server/src/com/openrsc/server/event/rsc/impl/projectile/ThrowingEvent.java)
already handles throws and shuriken target selection. A bomb needs one
projectile and a single impact location.

**Open.** Choose the base potions, doses per batch, yields, equipment slot,
combat skill and XP, range, speed, damage scaling and target limit. Decide
whether a zero-damage hit still spreads a status and whether the primary
also receives it. Keep PvP rules, friendly targets and walls in the tests.

## Ninja scrolls

**Design intent.** Equip a [fan](#regional-equipment) as the weapon and a
stack of ninja scrolls in the ammo slot. Both are required. When the
player chooses Attack with this pairing, the scroll takes priority and
casts its special Magic attack. The scroll type determines the technique. Blessing
provides a way to create the scrolls at [Kami shrines](#kami-shrines-and-blessing).

### Paper and offerings

1. **Gather logs and make paper.** Each wood produces its own paper.
   Turn it into blank scrolls that stack by wood. Players can prepare
   blanks in bulk before heading to a shrine.
2. **Hunt for offerings.** Each batch also consumes an unstackable
   ingredient. Regional enemies are the primary source of offerings.
   Any enemy anywhere in the world with a special attack is a candidate,
   including existing bosses. The part determines the technique and the
   paper determines which recipes the player can make.
3. **Bless the scrolls.** Bring the blanks and offerings to a Kami altar.
   Spend the matching materials from the player's inventory and award
   Blessing XP. Finished scrolls stack by technique and equip in the ammo
   slot. Carrying capacity limits the number of offerings per trip.

Follow the existing [Woodcutting guide](../../../Client_Base/src/com/openrsc/interfaces/misc/SkillGuideInterface.java)
for paper progression. The 11 current log types in order are ordinary,
pine, oak, willow, palm, maple, yew, ebony, magic, blood and Ice Crystal.
Start with a few useful papers. Multiple techniques can use the same
paper so a new monster can give an existing wood another use.

**Illustrative recipe only.** One River Kappa shell and five blank willow
scrolls yield five River Strike scrolls. With two shells and twelve blanks,
Make All produces ten scrolls and leaves two blanks. The recipe, name,
drop and yield are all provisional.

**Trip size.** With a [30-slot starting inventory](../../../server/src/com/openrsc/server/model/container/Inventory.java)
and no other items, one stack of 145 blanks leaves room for 29 shells at
that yield. The first shell frees a slot for the finished stack. Check
space after consuming inputs and complete each exchange together so a
full pack works. Show the batch count, total output and leftovers before
confirmation. Use the player's actual satchel capacity. Count only carried,
unnoted offerings. Drawing from a bank or pantry would bypass the trips.

**Open.** Choose the papermaking skill, tools and log yield. Try Crafting
for paper and Blessing for the technique. Decide whether making paper and
rolling blanks share one action. Balance casts per trip alongside the
time to gather logs, hunt for the parts and reach the shrine.

### Monster techniques

**Proposed direction.** Let players recognize a move in combat, obtain an
offering from that creature and use a version of the move themselves.
Keep the recognizable motion and targeting pattern. Tune player damage,
cooldowns, target limits and control effects separately.

| Source | Possible offering | Scroll technique to try |
|---|---|---|
| [River Kappa](#kappa-family) | Shell | **River Strike.** A water palm deals Magic damage and pulls one eligible enemy toward the caster. |
| [Daitengu](#daitengu) | Fan feather | **Mountain Gale.** Sweep a cone of wind through enemies ahead. Test knockback separately. |
| [Raijū](#raijū) | Charged claw | **Thunder Claw.** A lightning strike can jump between enemies. It needs a second target to chain. |

Start with River Strike. Preview the technique in the shell's examine text
and show the matching paper at the shrine. Test pulling beside walls and
occupied tiles. For an immovable boss, try keeping the hit while skipping
the pull. Decide PvP movement rules separately. The earlier piercing wind
blade remains an optional idea for a future enemy.

**Candidates beyond the region.** The [Frost Specter](../../../server/src/com/openrsc/server/content/npccombat/FrostSpecter.java)
could inspire a magical scythe sweep in a forward crescent two tiles deep.
The [Mystic Blue Dragon](../../../server/src/com/openrsc/server/content/npccombat/MysticBlueDragon.java)
could lend its Frost Breath to a scroll that slows enemies around the
target. Both are examples for review. Choose an unstackable offering for
each approved technique and bring it to the same Kami shrines.

### Using a scroll

**Suggested controls.** The current
[Attack handler](../../../server/src/com/openrsc/server/net/rsc/handlers/AttackHandler.java)
tries autocast before weapon attacks. Give scrolls priority over both on a
normal Attack click only while a fan and scrolls are equipped. Keep a
deliberately selected spell available for a single cast. Preserve the
saved autocast choice while scrolls are equipped.

- Check range, equipment, Magic requirements and target eligibility before
  spending anything. Consume one scroll per cast at release. Use one attack
  timer and show which technique is active.
- On the final scroll, finish the cast, stop attacking and tell the player
  the stack ran out. A fresh Attack click can use the usual combat rules.
  This avoids unexpectedly running into melee or spending runes.
- Verify that scrolls cannot fire unarmed or with a bow or another weapon.
  Recheck the fan and scroll at release. Removing the fan or changing
  ammo before release must not spend a scroll. Test automatic retaliation,
  cancellation and the last scroll.
  A single attack must never fire a weapon and a scroll together.

**Open.** Choose techniques, Magic and Blessing levels, fan tiers,
rune costs if any, attack speed, tradeability and the rules for automatic
retaliation. Test scroll costs against comparable spells before setting
production quantities.

## Kami shrines and Blessing

**Design intent.** Kami is the working name for a regional deity. Start
with shrine-based item creation, particularly ninja scrolls. Full worship
is a possible later expansion if there is a compelling prayer set and
devotion mechanic to build around it.

**Access.** The only shrine available at first is on the east face of the
volcano above the lake. Either lakeside approach reaches the same winding
cobblestone climb. Leave the first visit open on foot. Further shrines
or shortcuts may unlock later. The [terrain study](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#mountain-shrine-approach)
includes an east-facing [shrine hall and garden](../../../dev/myworld/assets/authoring/world/eastern-island/README.md#mountain-shrine-hall).
Both trails pass through two torii gates. The one-tile Kami altar
(scenery 1419) faces the entrance at **1255, 175, 0**. It can be
examined. Keep this model unique to this one shrine, even if more shrines
open later. Implement the Blessing interaction separately.

**Suggested first interaction.** Use a monster offering or stack of blank
scrolls on the shrine altar to see matching [recipes](#paper-and-offerings).
Show any missing materials and the Blessing level needed. The mountain
shrine could teach the first technique.

Keep the shrine action separate from choosing a god. A follower of any
god or a player who has never worshipped should be able to use it with
the required Blessing level and materials. Preserve existing alignment,
devotion, prayers and Cleric spells. The current
[altar rules](../../../server/plugins/com/openrsc/server/plugins/custom/myworld/skills/blessing/SigilProduction.java)
use the three alignments in
[PrayerCatalog](../../../server/src/com/openrsc/server/model/entity/player/PrayerCatalog.java).
A dedicated shrine interaction can award Blessing XP without extending
those rules.

**Open.** Decide whether recipes depend on shrine location. Sakaki branches
could serve as offerings for other blessed items. Leave the monster recipes
simple while testing the first scroll.

## Artwork and affected systems

**Approved outfit artwork, December 18, 2026.** Justin approved the ninja,
samurai and temple caster base outfits. All three use the Classic humanoid
body and modular equipment layers. Keep the approved silhouettes when
adding rank details or recolors.

**[Mystic robes](../../../dev/myworld/assets/authoring/equipment/mystic-ranks/README.md).**
The approved Sokutai layers progress from mint to jade to deep jade.
All ranks cast empty-handed using the ordinary humanoid strike poses.
When fans are ready, fit them to those poses and check the hand position
and projectile timing.

Existing [shuriken](../../../dev/myworld/assets/authoring/equipment/held-shuriken/README.md),
[darts and knives](../../../dev/myworld/assets/authoring/equipment/thrown-weapons/README.md)
and [two-handed swords](../../../dev/myworld/assets/authoring/equipment/greatsword/README.md)
provide grip and attack references. Check each weapon on the NPC body. The
Ranged Tutor demonstrates a held shuriken. The [Ninja outfit check](../../../dev/myworld/assets/authoring/equipment/ninja-ranks/README.md)
covers all three held weapons. The server combat fixture checks matching
projectiles, range and cooldowns.

### Humanoid fittings

Use the [cloth fits](../../../dev/myworld/assets/authoring/equipment/cloth-fits/README.md)
for Commoners, shopkeepers, formal and royal dress, ninja and Sokutai.
Choose the slot 6 pattern to match the underlying body. The hair, dye,
other outfit pieces and held items stay independent. Keep one shared
samurai armor fit.

The [regional equipment plan](#regional-equipment) uses the ninja and
Sokutai fittings for player gear. Samurai gear availability and all
equipment stats remain open. Each fitting has its own README under
`dev/myworld/assets/authoring/equipment/`. These are the art revisions
reviewed here, including work still on separate branches.

| Directory | Revision | Integration notes |
|---|---|---|
| `ninja/` | `dcf914499` | Use the standard humanoid melee poses for the throw. Slot 4 holds the rank’s throwing weapon. Slots 5–9 carry the outfit. |
| `samurai/` | `1b8182e44` | Fit the two-handed sword in slot 4. Keep the armor in slots 5–9. Preserve the red lacing through both step poses. |
| `temple-caster/` | `d5520677e` | Keep the weapon slots free for the base Sokutai outfit. The wide sleeves hang from the raised arms. |

## Folklore encounters

The [art notes](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md)
record the Classic masters, pivots and preview timing. Use the attack poses
below to synchronize gameplay. The pauses between preview loops are for
comparison only. Each special still needs a frequency and a combat test.
Use one-based pose numbers below. Numbered export files keep their original
zero-based indices.

### Kappa family

Start the family in the 40s, with the Spiked Kappa as the original level 40
reference. Riverbanks are a possible habitat. Exact levels remain open.
All three use a raised claw for their ordinary melee attack. Each has five
Classic walk directions, a claw sequence and one distinct special. The
special occupies loose frames 18–20, after the claw at 15–17.

| Variant | Special | Open |
|---|---|---|
| Kappa · green, smooth shell | **Sumo Strike.** Crouch, drive the palm into one target on the middle frame, then recoil. Aim for a stunning blow. | Whether stun is guaranteed, chance-based or only suggested by the impact, and its duration if applied. |
| Spiked Kappa | **Shell slam.** Crouch and spin to expose the spikes. Deal melee damage to targets within one tile of the Kappa, with a chance to cause bleed. | Bleed chance, strength, duration and whether rolls are independent. |
| River Kappa · blue, smooth shell | **Water palm.** Strike a Water Rune and send a palm-shaped spell to grab one player, deal magic damage and pull them toward the caster. | Cast range, pull distance, collision rules and timing of damage. |

The River Kappa's final pose shows the palm breaking through the glyph.
Start the separate traveling water hand there. The glyph breaking is the
launch cue. Test that the player takes only one hit and that the pull
cannot carry them through walls or onto occupied or blocked tiles.

The three READMEs under `dev/myworld/assets/authoring/monsters/` at
`art/kappa-front` revision `258ff3320` cover `kappa/`, `spiked-kappa/` and
`river-kappa/`. Use their Classic combat sections. The special masters are
`sumo-strike-classic.aseprite`, `shell-slam-classic.aseprite` and
`water-cast-classic.aseprite`, respectively.

### Red and Blue Oni

Strongholds are a possible home for the pair. Both use a [basic club swing](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#oni-basic-club-swing)
against one target. The special is a [ground slam](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#oni-ground-slam).
Resolve it when the club hits the ground.

- Deal the primary hit once. Each other eligible target within **one tile
  of the primary** takes **25% of the damage dealt to the primary**.
- Roll separately for every affected target, including the primary.
  Red Oni has a **10% chance to stagger** each. The higher-level Blue Oni
  uses the electrically charged slam with a **20% chance to stun** instead.

Check a 20-damage primary hit with two neighbors. Each neighbor takes 5,
and there are three independent status rolls. Include a player adjacent
only to the Oni to catch an incorrectly centered slam.

**Open** — Exact levels, rounding, status durations and behavior on zero damage.

### Shuten-dōji

The mountain boss is registered as **Shuten-doji (943)**. His
[combat rules](../../../server/src/com/openrsc/server/content/npccombat/ShutenDoji.java)
and [sprite sheet](../../../dev/myworld/assets/runtime/sprites/npcs/slayer-monsters/shuten-doji.png)
are ready for private testing. The [approved masters](https://github.com/An-actual-duck/open-rsc-spoiled-milk/tree/81e124783bfa4ae70875db1f720084b2ce8811a5/dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study)
contain five three-frame walks and three combat actions.
[Pack the sheet](../../../dev/myworld/assets/authoring/monsters/eastern-caverns/pack-shuten.lua)
with the idle frame first in each walk column. Shuten uses 813 × 651
display bounds (150% of his original size) for movement and combat.
His attacks still reach two tiles.

| Enemy | Level | HP | Melee power | Magic power | Melee def. | Ranged def. | Magic def. |
|---|---:|---:|---:|---:|---:|---:|---:|
| Black Dragon | 200 | 190 | 182 | 163 | 180 | 171 | 190 |
| Shuten-dōji | 210 | 205 | 196 | 48 | 200 | 190 | 200 |
| King Black Dragon | 245 | 240 | 224 | 201 | 240 | 240 | 240 |

Both attacks target a player within two tiles. Aim the half-moon from
Shuten toward that player, including both side edges. When he targets
someone two tiles east, a player three tiles east is safe. Each player
in the arc rolls separately. The boss uses the same diagonal geometry
and line of sight checks as the Frost Specter’s scythe.

- **Flail sweep** hits once for up to 29 melee damage before modifiers.
  Bleed II requires positive damage and either a crit or a wound roll of
  at least 70% of maximum (21 at a maximum of 29). It deals 3–5 damage
  every three ticks for three pulses. Reopening a wound refreshes the
  pulses and preserves the next pulse time.
- **Fire breath** hits once for up to 10 direct fire magic damage before
  modifiers. Every eligible player hit receives Burn III, including on
  a zero roll. A lone burn deals 18 damage over 18 ticks as it falls
  through III, II and I. Reapplication refreshes the same source.
  The 1 → 2 → 3 → 2 animation includes a gulp and a receding flame.
  Neither grants the drink buff or causes another hit.
- **Drink** takes its own turn and deals no damage. For the next three
  attacks, a critical hit deals maximum damage and an ordinary hit uses
  the lower of two rolls. A sweep or cast spends one charge even on zero
  or against a crowd. Staggered attacks and damage over time spend none.

**Initial tuning.** When both attacks are available, use a 75% sweep
and 25% breath split. Leave at least 18 ticks between breaths. Alternate
three sober attacks with a drink and three affected attacks. Roll the
12.5% sake crit chance separately for each player. The aggressive boss
has a provisional 75-second respawn. Test solo and in groups before
finalizing these values.

**Shuten’s flail (3652).** Shuten alone drops this tradeable two-handed
weapon. The initial independent drop rate is 1 in 512 for full contribution.
It matches the dragon two-handed sword at 80 Melee and 163 melee offense.
The baseline swing takes four ticks instead of three. Extra targets do
not slow it further.

The [player sweep](../../../server/src/com/openrsc/server/content/ShutenFlail.java)
uses the same radius-two half moon centered on the wielder. Each enemy
gets a separate melee roll and can suffer Bleed II under normal wound
rules. Walls block the sweep. Attacking an NPC cannot sweep players.
In Wilderness PvP, the usual ally and safety restrictions apply.
The equipped sprite uses the existing greatsword poses.

**Open decisions.** Choose the arena and remaining loot, then playtest
the flail's drop rate and swing delay. Knockback remains an idea for later testing.

### Karasu Tengu

Mountain paths are a possible home for both Tengu.
Keep the katana sheathed at the left hip until the attack. The
[approved set](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#karasu-tengu-approved-animation-set)
uses a quick rising draw cut for the ordinary single-target melee attack.
The second pose is contact.

**Cross slash** uses four poses played once. Grip without damage, strike
diagonally, cut back across the first trail to form an X, then sweep through.
Poses 2, 3 and 4 each resolve one strike. Distribute **three strikes total**
among up to three nearby players around the Tengu. One player can take all
three. Use `cross-slash-classic.aseprite`. The earlier vertical sequence is
retained for comparison.

**Open** — Radius, damage per strike, allocation with two players, selection
above three and handling a target that leaves or dies mid-combination.

### Daitengu

The [fan wielder](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#daitengu-approved-animation-set)
keeps the fan in hand for both attacks.

- **Primary ranged attack.** A fan swipe hides the launch of one kunai
  at one player. The blade glints in pose 2 and launches in pose 3.
  Hand off to the flying kunai at launch, drawing it only once. Resolve
  one projectile hit.
- **Mountain Gale.** A stronger, less frequent magic attack sweeps the
  fan through an Air Rune. Launch a separate wind effect on release.
  Aim a widening cone from the Daitengu through its primary target,
  extending **four tiles** from the caster. Include diagonal facings.

**Trial** — Test knockback as a way to regain throwing distance. Compare
fights with and without it, especially near walls and in repeated casts.
Keep it only if players can still approach and fight comfortably.

**Open** — Exact tile masks, damage, cast frequency, knockback chance and
distance. Preview the footprint in all eight directions. Check the fourth
tile along the axis, the fifth tile outside it, both edges, and tiles
behind the caster. Check blocked destinations before moving players.

### Nine-tailed Kitsune foxfire

**Character animation set complete.** The white, red-tipped Kyūbi no
Kitsune uses Foxfire as its primary attack in both solo and group combat.
Illusion is its special ability. Keep
its [standing pose separate from the walk](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-movement).
The nine tails flutter independently while moving.

The Kitsune leans forward, raises its tails and forms a fireball over
each tip. The nine flames streak forward together on release.

**Original.** Select up to nine distinct eligible targets
within a three-tile radius. The working assumption centers the radius on
the Kitsune. Each target receives one fireball per cast. Leave unused
shots unassigned. With one player in range there is only one hit, even
though all nine flames appear during the cast.

**Illusion copies.** A copy's only attack is a weaker, single-target
version of the same fire magic. Reuse the Foxfire cast and launch at most
one damaging projectile, regardless of how many players are nearby.
Copies cannot cast Illusion or create further copies. The exact damage
reduction remains open.

At release, use the selected targets to launch individual projectiles.
The [three-frame cast](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-foxfire-cast)
shows the initial streaks. It deals no separate damage. Test zero, one,
nine and more than nine eligible targets, including the radius boundary.
With three players in range, verify that the original fires once at each
and a copy fires at just one. Check that a copy never enters the summoning
animation. Selection priority above nine, damage and projectile travel
remain open.

### Nine-tailed Kitsune illusions

The Kitsune draws the Life Rune in a circle beneath its paws. On release,
each eligible player within one or two tiles of the caster can cause one
illusion to appear. Choose the radius during playtesting. Each copy has
very low health and defense, with enough offense to merit attention but
less than the original. Test whether one damaging hit should always
destroy it. Only real Kitsune can cast this ability.

**One active copy per player.** The player who caused a copy to appear
does not count again until that copy dies or despawns. Share this limit
across Kitsune. Walking out of range and back in must not reset it.

For implementation, reserve each player's slot at release before placing
the illusion, so simultaneous casts cannot claim the same player. Store
the matching illusion's identity and release only that reservation on
removal. Roll back failed placements. Despawn associated copies on player
logout, death or world change, and when their caster is removed. Give
copies a finite lifetime. Keep these associations temporary.

Test two overlapping casters, repeated activations, partially full groups,
a blocked spawn tile and removal followed by a fresh cast. A delayed
cleanup from an old illusion must leave a newer association intact.
Consider a separate encounter cap if crowded fights still produce too
many copies. Lifetime, cap, targeting and damage values remain open.

The [illusion cast](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-illusion-cast)
is approved. The spawning and combat rules are planned work.

### Kirin support summon

The Kirin should help its summoner both while gathering and in combat.
Unlock it through the [Mystics' side quest](#the-mystics-and-the-kirin)
to seek the Kirin's bounty.

- **Gathering.** When the player gathers a resource successfully, the Kirin
  can preserve the node. The player keeps the normal yield and the node
  remains available. This reflects the Kirin's gentle tread through nature.
- **Purifying Flame.** Help the summoner recover from ongoing harmful effects.
  Poison clears sooner, bleeding wounds seal faster and burns go out sooner.

When designing the mechanics, decide which resources qualify, whether node
preservation is guaranteed or chance-based, and how much faster each effect
clears. Keep individual quest steps and balance values open until then.

The [Kirin artwork](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#kirin-standing-directions)
includes five standing poses and walk cycles. No offensive attack is planned.

Check that a preserved node awards the usual yield and experience only once.
A failed gather should grant nothing. Test each condition independently and
together. Faster recovery should reduce time afflicted without accelerating
damage ticks or increasing total damage.

### Raijū

This thunder wolf is safer to challenge alone. Both attacks start in
melee range. The five idle views, five walks and [both attacks](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#raijū-attacks)
are approved. The Raijū package records each impact as a zero-based
`hitFrame`. The pose numbers below start at 1.

- **Bite** is the standard single-target melee attack. Resolve the hit
  when the jaws snap shut on pose 2.
- **Thunder Claw** is a melee swipe. Resolve the hit on the downward rake
  in pose 3. The electrical streaks belong to the claw itself. The hit has
  a chance to start a chain with up to four additional lightning jumps.

Use the Thunder spell's targeting rule between eligible players. Each jump
starts from the last player struck and must go to a different player.
Earlier targets become eligible again after an intervening jump.
With only one player, the swipe still deals melee damage and no chain
can start. With two in range, the full sequence can be A → B → A → B → A.
Stop as soon as no valid next player exists. Display the traveling lightning
only for jumps that occur.

Decide the activation chance, handling of zero-damage rolls, jump range
and per-jump damage during balancing. Test solo, two players, a larger
group and a player moving out of range mid-chain. Gameplay is pending.

### Tanuki

**Approved December 27, 2026.** The Tanuki is a non-hostile NPC. Its
[animation package](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#tanuki-package)
is complete with standing and walking poses in all directions. It needs
no attacks. Keep its upright stance, round belly, tucked paws, leaf cap
and curled, ringed tail.

**Hidden village.** Give the Tanuki a home on a separate plane like the
fairies. Reserve a quiet clearing off a woodland route and a corresponding
arrival and return point inside the village. Leave room for homes and a
common clearing. Keep the community non-hostile. An additional summon or
gift encounter can wait.

**Ancient Tree (1441).** The entrance is a solitary 2×2 golden ginkgo,
more than twice the height of an ordinary tree. Keep the gnarled roots
and trunk intact with no visible door. Leave space around the roots for
a visitor and a Tanuki. The [native model recipe](../../../scripts/install-ancient-tree.py)
uses two autumn versions of the classic leaf texture.

**First Chop.** A non-hostile Tanuki (951) appears before the axe lands,
pleads with the player to spare its home, and explains that visitors use
a signal. The encounter gives no logs or Woodcutting XP. The per-character
flag `tanuki_tree_introduction` records the conversation. Subsequent Chop
attempts say “I shouldn't chop this down”. Treat that flag as the opening
of the village quest when adding the quest log. Players who have already
met the Tanuki will need a way to resume the conversation.

#### Village quest — the belly drum

**Planned opening.** Keep the interruption and plea to spare the tree.
Replace the provisional exchange about a signal with this scene. The
Tanuki takes it for granted that everyone has a perfectly good belly
drum.

> **Tanuki** “If you want to come in, all you gotta do is beat your belly drum.”
>
> **Player** “Um… like this?”
>
> *The player pats their belly. Pause for a beat.*
>
> **Tanuki** “Oh, no, no, no! Make it stop!”
>
> **Tanuki** “That's horrible. It sounds like a fish flopping around on land.”
>
> **Tanuki** “What's wrong with your belly drum?”
>
> **Player** “This is just how a human belly sounds, I guess.”
>
> **Tanuki** “Well then, we'll have to make you a drum that sounds like a proper Tanuki belly.”
>
> **Tanuki** “You bring me the stuff and I'll put it together.”

**Gathering the parts.** The Tanuki gives the player a list. Mix ordinary
materials from gathering or monster drops with unique parts earned through
short tasks. Record the list in the quest log so the player can check what
they still need. Leave the specific parts, quantities and tasks open.

**Knock during the quest.** After the first Chop encounter, unlock
**Knock** on the Ancient Tree. Knocking calls the same Tanuki back so
the player can hear the list again or hand over the parts. Players who
saw the provisional introduction can knock to hear the belly-drum
exchange. Keep the repeat **Chop** warning throughout.

**Knock after the quest.** The Tanuki assembles a reusable drum whose
beat mimics a Tanuki belly. With the drum in the player's inventory, a
single **Knock** automatically plays it and takes the player into the
hidden village. Using the drum directly on the tree also works. Both
methods require the drum, and neither consumes it.

Keep a safe way out even if the player loses it. Decide how to replace a lost
drum and where to place the tree, arrival tile and return point.

## Front poses awaiting gameplay design

These 13 concepts are shelved for now. Keep their
roles open, including whether each is hostile, passive or a summon.

| Current artwork | Creatures | Possible direction |
|---|---|---|
| [Classic front studies](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#raijū-and-nue-style-comparison) | Nue | Open |
| [Small Classic front studies](https://github.com/An-actual-duck/open-rsc-spoiled-milk/blob/2f55d9e0c33e99da77d6e0745452fff8b916b287/dev/myworld/assets/authoring/monsters/folklore/README.md#five-small-animals-at-classic-scale) | Baku, Kamaitachi, Maneki-neko, Nekomata | Open |
| Original fronts | Yuki-onna, Jorōgumo | Snowy ground and spider territory, respectively |
| Original fronts | Gashadokuro, Yamata no Orochi | Possible bosses |
| Original fronts | Kasa-obake, Kodama, Ōmukade, Umibōzu | Open |

The single-tailed Kitsune is an earlier exploration of the nine-tailed
character. It does not add another planned encounter.

### Recording the next NPC

As each concept develops, move it into the index and record its role, approved
art, movement loop and any special equipment. For each ability, note what
triggers it, where its area starts, who can be hit and how often, which
pose starts travel or makes contact, and what effect follows. For a summon,
include who benefits and when its effects stop. Keep tentative ideas and
balance values under **Open**. Include a test that distinguishes the intended
behavior from an easy mistake.

## Suggested implementation order

- [x] Add the building kit, scenery, regional plants and depleted forms to Core.
- [x] Select seven regional ingredients and record the broader Cooking proposal.
- [ ] Agree on pantry access, meal benefits and the XP trial. Test bulk
      cooking with existing cakes and pizzas before adding regional recipes.
- [x] Prepare item artwork, paper and scroll palettes, crop models and the
      optional altar concept for visual review.
- [ ] Review [the art candidates](#regional-ingredients), choose yields and
      verify approved assets in the game and editor.
- [x] Register the Kami altar and place it in the mountain shrine study.
- [x] Build roads and shells for the [capital market](#capital-market),
      palace, homes and port in the editor study. Include all 14 shop sites.
- [x] Furnish and populate the capital with merchants, Commoners,
      samurai and the imperial court. Preserve the latest editor placements.
- [x] Enclose the [capital](#capital-walls) with three open roads, sentries
      outside and a fully closed eastern wall in the editor study.
- [ ] Draw a single [island layout](#island-layout) with the village, study,
      public routes, forest clearings, two dungeon entrances and the village tree.
- [x] Build the Ninja settlement and western trail in the editor study.
- [x] Survey the Mystic Arts Institute, western shrine path and cave spur.
- [x] Grade the library and residences, then test the [dirt path](#dirt-paths-and-landmarks).
- [x] Add Headmistress Chiyo, four Apprentices and two Learned Mystics to the Institute.
- [ ] Sketch the outer entrance of the proposed city passage. Reserve the
      inside exit and a few alley locations for low-level Ninjas.
- [ ] Test the Institute and the Kirin approach. Check both walks from
      the capital, the lake circuit and both shrine approaches before decorating.
- [ ] Mark resource access and patrol limits, then lay out both dungeons
      and the separate Tanuki plane. Check exits before writing quests.
- [ ] Check the fish buyer at zero stock and after a player sale. Review
      fan access, armor and robe recipes, and clan rewards before setting
      shop inventories.
- [x] Record the Herblaw bomb, ninja scroll and Kami shrine proposals.
- [ ] Test one damage bomb and one status bomb against single targets and
      groups. Check ingredient cost, attack timing and who can be affected.
- [ ] Test a complete scroll run from logs and a monster drop to a blessed
      stack. Check one short of a batch, leftover blanks, a full pack and an
      upgraded satchel. Compare casts per trip with gathering and travel time.
- [ ] Test a fan and one scroll technique from equipping through the last cast.
      Verify autocast and worship settings survive the trial. Update the
      relevant gathering, production and combat guides.
- [ ] Assign resource uses, tools and levels. Map fishing pools and gathering
      routes alongside settlements and encounter areas.
- [ ] Test the first meals, plant depletion and regrowth, rod access and any
      chosen Herblaw or gem uses. Update the affected skill guides.
- [x] Complete the base outfit artwork for the shuriken ninja, two-handed
      samurai and temple caster, including directional movement and combat fits.
- [ ] Test one single-target NPC throw from wind-up through impact. Reuse the
      outfit with a simpler rank marker and darts to check how much work a
      second rank needs.
- [x] Build three Mystic ranks using the player spellbook and standard strike.
- [ ] Place the Mystics and check release timing in game. Revisit fans later.
- [ ] Compare all three silhouettes together before producing further ranks.
- [ ] Plan routes, group sizes, attacks, drops and Slayer eligibility around
      actual training spots. Expand the approved ranks and place them.
- [ ] Select the encounters for the first playable area. Wire the River Kappa
      water hand, Daitengu kunai and gust, and Kitsune fireballs separately
      from the character sprites as those enemies enter development.
- [ ] Test the Kirin's gathering and recovery effects independently of combat
      encounters when the summon is added.

## Open decisions and review

Justin will settle names, map location and access, final ranks, rank variations,
combat effects, rewards and which monsters belong in each phase. The approved
outfits leave the map and roster open.

Before shipping an agreed phase, check directional sprites, grip and clipping,
projectile timing and spell effects in game. Verify paths, patrol boundaries,
respawns and repeatable combat access. Recount the 81–100 groups by combat
style, test any Slayer assignments and update relevant guides and release
notes. Judge completion against the roster chosen for that phase.[^unused-drops]

[^unused-drops]: Before the expansion is complete, find uses for bat wings, other wings and any remaining unused drops from existing enemies. Those uses can fit anywhere in the game.
