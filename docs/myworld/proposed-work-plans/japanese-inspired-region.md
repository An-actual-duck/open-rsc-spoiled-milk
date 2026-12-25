# Japanese-inspired region

**Status** — Proposed, December 18, 2026. Justin approved the direction as a
flexible outline. He can rename any place, faction, rank or creature and expand
or trim the roster as the region takes shape. Levels, abilities and encounter
ideas below are working targets. No final region name has been chosen.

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
| 24 | Ninja Apprentice | Darts |
| 46 | Genin | Darts |
| 68 | Chunin | Throwing knives |
| 82 | Ninja Warrior | Roaming shuriken patrol |
| 93 | Jonin | Shuriken specialist |
| 110+ | Ninja Master | Possible boss with a unique weapon |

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

## Artwork and affected systems

**Humanoids** use the existing Classic body, movement and equipment layers.
Draw new modular outfits for the three factions, including headgear, clothing
and armor. Establish each faction's silhouette first, then use details such as
a crest, sash or shoulder plates to distinguish rank at native size. Keep the
pieces reusable if wearable player versions are approved later.

Existing [shuriken](../../../dev/myworld/assets/authoring/equipment/held-shuriken/README.md),
[darts and knives](../../../dev/myworld/assets/authoring/equipment/thrown-weapons/README.md)
and [two-handed swords](../../../dev/myworld/assets/authoring/equipment/greatsword/README.md)
provide grip and attack references. Check each weapon on the NPC body. The
Ranged Tutor demonstrates a held shuriken. At the planning baseline the generic
NPC projectile choices include darts and throwing knives but lack shuriken.
Verify the thrown projectile, damage and timing separately from the held art.

**Folklore monsters** each need original spritework from the ground up in
Classic style and resolution. Design the creature's silhouette, approve standing
poses across directions, then animate movement and attacks. Select creatures
as habitats and combat roles emerge. Possible encounters include Kappa along
rivers, Tengu on mountain paths, Oni in strongholds, Kitsune using illusions,
Yuki-onna in snowy areas and Jorogumo in spider territory. Gashadokuro and
Yamata no Orochi are possible future bosses. These are options for expansion.

### Nine-tailed Kitsune foxfire

The Kitsune leans forward, raises its tails and forms a fireball over
each tip. The nine flames streak forward together on release.

For the planned magic attack, select up to nine distinct eligible targets
within a three-tile radius. The working assumption centers the radius on
the Kitsune. Each target receives one fireball per cast. Leave unused
shots unassigned. With one player in range there is only one hit, even
though all nine flames appear during the cast.

At release, use the selected targets to launch individual projectiles.
The [three-frame cast](../../../dev/myworld/assets/authoring/monsters/folklore/README.md#kitsune-foxfire-cast)
shows the initial streaks. It deals no separate damage. Test zero, one,
nine and more than nine eligible targets, including the radius boundary.
Selection priority above nine, damage and projectile travel remain open.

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
is an animation study. The spawning and combat rules are planned work.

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
includes five standing poses and walk cycles. Gameplay implementation is pending.

## Suggested implementation order

- [ ] Start with the level 93 shuriken ninja. Fit one original outfit to the
      existing humanoid and preview it holding, walking and throwing.
- [ ] Test one single-target NPC throw from wind-up through impact. Reuse the
      outfit with a simpler rank marker and darts to check how much work a
      second rank needs.
- [ ] Make one two-handed city guard and one temple caster. Compare all three
      silhouettes together before producing further ranks.
- [ ] Plan routes, group sizes, attacks, drops and Slayer eligibility around
      actual training spots. Expand the approved ranks and place them.
- [ ] Choose original monsters and boss encounters as the region grows.

## Open decisions and review

Justin will settle names, map location and access, final ranks, outfit designs,
combat effects, rewards and which monsters belong in each phase. The first
three prototypes can be reviewed without committing to a full map or roster.

Before shipping an agreed phase, check directional sprites, grip and clipping,
projectile timing and spell effects in game. Verify paths, patrol boundaries,
respawns and repeatable combat access. Recount the 81–100 groups by combat
style, test any Slayer assignments and update relevant guides and release
notes. Judge completion against the roster chosen for that phase.
