# Japanese-inspired region

**Status** — Proposed, December 18, 2026. Justin approved the direction as a
flexible outline. He can rename any place, faction, rank or creature and expand
or trim the roster as the region takes shape. Levels and locations are working
targets. No final region name has been chosen.

**NPC design review · December 24, 2026.** The [NPC index](#npc-index)
links to the intended gameplay for each approved design. Artwork approval
covers the character poses. NPC definitions, combat logic, traveling spell
effects, rewards and placement still need implementation and testing.
Items marked **Open** remain design or balance decisions.

See the [scenery list](#scenery-and-the-capital) for the capital, village,
shrine and temple grounds.

## NPC index

| Design | Intended role | What remains to decide |
|---|---|---|
| [Ninja](#mountain-village--ranged) | Ranged patrols, darts through shuriken | Rank colors, projectile timing and any special throws |
| [Samurai](#samurai-city--melee) | City defenders, including two-handed guards | Final ranks, weapons and attack speed |
| [Temple caster](#rival-temple-clan--magic) | Rival magical faction | Spells and casting gestures |
| [Kappa](#kappa-family) | Claw and single-target Sumo Strike | Stun behavior |
| [Spiked Kappa](#kappa-family) | Claw and nearby shell slam | Bleed values |
| [River Kappa](#kappa-family) | Claw and magic pull | Water hand travel and pull limits |
| [Red and Blue Oni](#red-and-blue-oni) | Club swing and target-centered ground slam | Stagger and stun durations, damage rounding |
| [Shuten-dōji](#shuten-dōji) | Boss-centered half-moon attacks, Bleed II and a three-attack sake buff | Boss stats, breath variant and crit balance |
| [Karasu Tengu](#karasu-tengu) | Rising draw cut and three-hit cross slash | Range and strike allocation |
| [Daitengu](#daitengu) | Hidden kunai and wind cone | Cone width and knockback trial |
| [Nine-tailed Kitsune](#nine-tailed-kitsune-foxfire) | Primary Foxfire and special [illusions](#nine-tailed-kitsune-illusions) | Target priority, copy lifetime and durability |
| [Kirin](#kirin-support-summon) | Gathering support and faster recovery | Eligible nodes, rates and unlock |
| [Raijū](#raijū) | Melee bite and Thunder Claw with up to four lightning jumps | Trigger chance, jump range and damage |
| [Tanuki](#tanuki) | Non-hostile NPC with completed idle and walk animations | Hidden community, summon or rare encounter |
| [Other concepts](#front-poses-awaiting-gameplay-design) | Front poses only, shelved for now | Individual roles and abilities |

## Goal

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

Plan around five regular tiers per faction. Optional bosses sit outside
those five. The ranged ninja ranks are the most developed. Names for
the other two groups can change as their roles take shape.

### Samurai city · melee

A fortified city grows more heavily defended toward the castle. Two-handed
swords give the city guards a recognizable silhouette. Senior samurai could
pair strong melee defenses with slow, heavy swings.

| Level | Working name | Weapon or role |
|---:|---|---|
| 34 | Ashigaru | Spear |
| 57 | Samurai | Katana |
| 74 | Samurai Guard | Two-handed sword at city entrances |
| 89 | Samurai Captain | Two-handed sword |
| 95 | Elite Samurai | Ornate two-handed sword in the inner grounds |
| 115+ | Shogun | Possible boss with a unique weapon |

### Mountain village · ranged

A smaller clan settlement has training grounds, roaming woodland patrols and
a guarded inner compound. Players first encounter darts and eventually face
throwing stars. Consider poison, smoke or multi-target throws for selected
high ranks once the basic attack works.

| Level | Working name | Weapon or role |
|---:|---|---|
| 24 | Ninja Genin | Darts |
| 46 | Ninja Genin Senior | Darts |
| 68 | Ninja Chunin | Throwing knives |
| 82 | Ninja Chunin Senior | Roaming shuriken patrol |
| 93 | Ninja Jonin | Shuriken specialist |
| 110+ | Ninja Master | Possible boss with a unique weapon |

The two Senior variants acknowledge the idea of a more experienced peer
(senpai) within a rank. Ninja Jonin is the working fifth name. Keep the hood,
tunic with sash, trousers, forearm wraps and boots independently wearable.
Use the neutral charcoal outfit to test rank colors on the headband and sash.

### Rival temple clan · magic

A secluded temple gives the second ninja clan its own territory and fighting
style. Distinguish the casters by their outfits as well as their spells, so
players can recognize the threat before the first cast.

| Level | Working name | Element |
|---:|---|---|
| 38 | Mystic Apprentice | Air |
| 61 | Mystic Ninja | Fire |
| 78 | Mystic Adept | Thunder |
| 91 | Mystic Warrior | Ice |
| 99 | Mystic Master | Multiple elements |

The draft adds two regular opponents per style in the target band. Ranged
gets 82 and 93, melee gets 89 and 95, and magic gets 91 and 99. Preserve
that variety as the roster changes. Consider repeatable Slayer tasks for
groups with enough accessible spawns to support them.

## Scenery and the capital

**Planning only · December 27, 2026.** Give the region a central castle town
on the scale of Varrock or Falador. The existing samurai city is the natural
candidate. Keep the name, layout and district sizes open. Aim for Classic's
medieval fantasy feel with timber framing, woven fibers, plaster, clay,
stone and hand-forged fittings. The setting can borrow from different
periods of Japanese architecture.

### Requested scenery

| Piece | First version | Variants and decisions |
|---|---|---|
| Bamboo mat floor | Warm straw-colored weave with thin dark edging | Keep the repeating seams quiet. Try a second orientation for alternating runs. |
| Red clay roof | Rows of rounded overlapping tiles with a dark lip | Check the ridge and corners on both a small house and a broad shrine roof. |
| Paper screen wall | Warm ivory paper behind a dark wooden lattice, with a solid timber sill | Match adjoining posts and door heights. Keep the grid large enough to read at normal zoom. |
| Single sliding door | One framed paper panel, recessed pull and visible track | Show the open panel tucked against the wall. Allow left and right opening where space permits. |
| Double sliding doors | Paired paper panels with matching pulls at the center | Both panels slide apart. Keep the full opening usable. |
| Bamboo | Short, medium and tall clumps with jointed stalks, leafy tops and varied lean | Start as scenery. If players can chop bamboo later, distinguish mature stalks and add a cut cluster for depletion. |
| Flowering cherry tree | Spreading branches, dark forked trunk, broken clusters of pale pink blossom | Try a low garden tree and a broad avenue tree. Sparse fallen petals can mark the canopy edge. |
| Wall masks | Horned oni and a Japanese goblin mask | Try red and blue oni, then a long-nosed tengu or a beaked crow tengu. Use existing regional creatures as visual references. |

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
| Sunken hearth with cooking pot | One floor piece with a recessed fire and suspended pot | Farmhouses, inns and village kitchens |
| Sake barrels | Straw wrapping, rope bands and a bold painted mark | Storerooms, market stalls and inns |
| Waterwheels | Exposed wooden paddles aligned with the waterline | Canal workshops and mountain streams |
| New flowers | Small, readable clusters that mix with existing ground cover | Garden borders, roadsides and woodland clearings |

Keep the flower species open. Try the same clan crest on banners at the
city entrance and inside the grounds. Check that players can still tell
districts apart with roofs and upper floors hidden.

### Suggested first build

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
Compare the editor and game at normal zoom. Bamboo harvesting, cooking
at the hearth and moving scenery remain open.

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

## Artwork and affected systems

**Approved outfit artwork, December 18, 2026.** Justin approved the ninja,
samurai and temple caster base outfits. All three use the Classic humanoid
body and modular equipment layers. Keep the approved silhouettes when
adding rank details or recolors.

**Temple caster follow-up.** This NPC fights with magic. The listed elements
are suggestions. Once the spells are chosen, review which casts need their
own animations. The current attack loop demonstrates how the sleeves and
hands fit the standard combat poses. Preserve the deep drape and consistent
hand size when animating the cast.

Existing [shuriken](../../../dev/myworld/assets/authoring/equipment/held-shuriken/README.md),
[darts and knives](../../../dev/myworld/assets/authoring/equipment/thrown-weapons/README.md)
and [two-handed swords](../../../dev/myworld/assets/authoring/equipment/greatsword/README.md)
provide grip and attack references. Check each weapon on the NPC body. The
Ranged Tutor demonstrates a held shuriken. At the planning baseline the generic
NPC projectile choices include darts and throwing knives but lack shuriken.
Verify the thrown projectile, damage and timing separately from the held art.

### Humanoid fittings

The outfit parts can also fit a player. Player availability and equipment
stats remain open. Each fitting has its own README under
`dev/myworld/assets/authoring/equipment/`. These are the art revisions
reviewed here, including work still on separate branches.

| Directory | Revision | Integration notes |
|---|---|---|
| `ninja/` | `dcf914499` | Use the standard humanoid melee poses for the throw. Keep the held shuriken in slot 4 and sync its projectile separately. |
| `samurai/` | `1b8182e44` | Fit the two-handed sword in slot 4. Keep the armor in slots 5–9. Preserve the red lacing through both step poses. |
| `temple-caster/` | `d5520677e` | Keep the weapon slots free for the base Sokutai outfit. The wide sleeves hang from the raised arms. |

## Folklore encounters

The [art notes](../../../dev/myworld/assets/authoring/monsters/folklore/README.md)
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

Strongholds are a possible home for the pair. Both use a [basic club swing](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#oni-basic-club-swing)
against one target. The special is a [ground slam](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#oni-ground-slam).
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

The [five walks](../../../dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study/walk/README.md)
and [three combat animations](../../../dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study/combat/README.md)
are approved. The following mechanics are planned for the mountain boss.

**Shared half-moon.** Both offensive actions can target any player within
two tiles of Shuten-dōji. Center the half-moon on **Shuten-dōji** and
face it toward the chosen player. Its radius stays at two tiles regardless
of the target’s distance. For example, if he aims at a player two tiles
east, another player one tile farther east is beyond the attack.
Use the [Frost Specter crescent](../../../server/src/com/openrsc/server/content/npccombat/FrostSpecter.java)
as the reference for diagonal headings and the two side edges.

- **[Flail sweep](../../../dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study/combat/flail-sweep.aseprite)**
  deals melee damage and applies **Bleed II** under the normal wound rules.
  Require positive damage and either a critical hit or a wound roll of at
  least 70% of its maximum. A qualifying hit deals another 3–5 damage every
  three ticks for three pulses. Reopening the wound refreshes its pulses
  without delaying the next one. Resolve the sweep once, provisionally on
  the follow-through.
- **[Fire breath](../../../dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study/combat/fire-breath.aseprite)**
  deals fire magic damage. The baseline can cause **Burn II**. The alternative
  below makes the burn the main source of damage. Play **1 → 2 → 3 → 2**
  as one cast. The shrinking flame completes the cast without a second hit.
- **[Drink](../../../dev/myworld/assets/authoring/monsters/folklore/shuten-doji/chain-study/combat/sake-buff.aseprite)**
  trades accuracy for luck on his **next three attacks**, in any mix of
  melee and fire magic. Weight ordinary damage rolls heavily toward low
  values so weak hits and misses are more likely. Each attack also gains
  a chance to crit. **A critical hit always deals maximum damage** for
  that attack, overriding the low-roll weighting. The gulp at the beginning
  of fire breath is visual only. Only the separate Drink action grants the buff.

Count each sweep or cast once, even if it hits several players or rolls zero.
Bleed and Burn ticks do not consume attacks. Test Drink followed by a sweep
against several players, a fire breath and another sweep. The fourth attack
should use normal rolls. Check both attacks against the same straight and
diagonal formations, including players behind the boss and beyond his reach.

#### Proposed first balance test

Aim slightly above a regular Black Dragon, below the dragon bosses. Flag
Shuten-dōji as a boss and give him high defense in all three styles.
These are test values. The reference rows use the current MyWorld combat
catalog and NPC definitions.

| Enemy | Level | HP | Melee power | Magic power | Melee def. | Ranged def. | Magic def. |
|---|---:|---:|---:|---:|---:|---:|---:|
| Black Dragon | 200 | 190 | 182 | 163 | 180 | 171 | 190 |
| Shuten-dōji (proposal) | 210 | 205 | 196 | 48 | 200 | 190 | 200 |
| King Black Dragon | 245 | 240 | 224 | 201 | 240 | 240 | 240 |

**Alternative breath to test first.** Pair weak direct magic with guaranteed
**Burn III** on each eligible player caught in the half-moon, including a
normal zero-damage roll. This replaces the Burn II application. Existing
NPC formulas give the proposed powers a maximum of 29 melee and 10 direct
magic damage before mitigation and other modifiers. A full single-source
Burn III deals 18 damage over 18 ticks, compared with 9 over 12 ticks for
Burn II. Try at least 18 ticks between breaths so the burn can taper off.
Repeated applications from Shuten refresh the same fire.

**Implementation check.** The current [normal wound entry point](../../../server/src/com/openrsc/server/content/Bleed.java)
accepts player attackers only. Add an NPC path that reuses the normal
qualification and refresh logic and gives an appropriate wound message.
At an unmodified maximum of 29, check wound rolls of 20 and 21, a damaging
crit and a fully absorbed hit. Only 21 and the damaging crit should qualify.

**Open** — Choose the breath variant and tune the stats, breath interval,
Drink frequency, low-roll weighting and crit chance. Decide whether to roll
crits per attack or per player. Knockback remains an earlier idea.
A possible rare drop is a very slow, hard-hitting flail that can strike
several enemies.

### Karasu Tengu

Mountain paths are a possible home for both Tengu.
Keep the katana sheathed at the left hip until the attack. The
[approved set](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#karasu-tengu-approved-animation-set)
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

The [fan wielder](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#daitengu-approved-animation-set)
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
its [standing pose separate from the walk](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-movement).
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
The [three-frame cast](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-foxfire-cast)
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

The [illusion cast](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-illusion-cast)
is approved. The spawning and combat rules are planned work.

### Kirin support summon

The Kirin should help its summoner both while gathering and in combat.
A quest is a possible way to earn its trust and unlock the summon.

- **Gathering.** When the player gathers a resource successfully, the Kirin
  can preserve the node. The player keeps the normal yield and the node
  remains available. This reflects the Kirin's gentle tread through nature.
- **Purifying Flame.** Help the summoner recover from ongoing harmful effects.
  Poison clears sooner, bleeding wounds seal faster and burns go out sooner.

When designing the mechanics, decide which resources qualify, whether node
preservation is guaranteed or chance-based, and how much faster each effect
clears. Keep the quest and balance values open until then.

The [Kirin artwork](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#kirin-standing-directions)
includes five standing poses and walk cycles. No offensive attack is planned.

Check that a preserved node awards the usual yield and experience only once.
A failed gather should grant nothing. Test each condition independently and
together. Faster recovery should reduce time afflicted without accelerating
damage ticks or increasing total damage.

### Raijū

This thunder wolf is safer to challenge alone. Both attacks start in
melee range. The five idle views, five walks and [both attacks](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#raijū-attacks)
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
[animation package](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#tanuki-package)
is complete with standing and walking poses in all directions. It needs
no attacks. Keep its upright stance, round belly, tucked paws, leaf cap
and curled, ringed tail.

**Open.** Choose its role as the region develops. Possibilities include

- A hidden Tanuki community that players discover through a quest, much
  like the fairies.
- A summon with abilities chosen as the region develops.
- A rare encounter in the region where a Tanuki appears and gives the
  player a gift.

The encounter trigger, gift, summon abilities and locations remain undecided.

## Front poses awaiting gameplay design

These 13 concepts are shelved for now. Keep their
roles open, including whether each is hostile, passive or a summon.

| Current artwork | Creatures | Possible direction |
|---|---|---|
| [Classic front studies](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#raijū-and-nue-style-comparison) | Nue | Open |
| [Small Classic front studies](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#five-small-animals-at-classic-scale) | Baku, Kamaitachi, Maneki-neko, Nekomata | Open |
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

- [x] Complete the base outfit artwork for the shuriken ninja, two-handed
      samurai and temple caster, including directional movement and combat fits.
- [ ] Test one single-target NPC throw from wind-up through impact. Reuse the
      outfit with a simpler rank marker and darts to check how much work a
      second rank needs.
- [ ] Choose the temple caster's spells, then add any needed casting animations
      and check the release timing against the spell effects.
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
notes. Judge completion against the roster chosen for that phase.
