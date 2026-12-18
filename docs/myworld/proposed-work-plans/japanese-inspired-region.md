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

**Folklore monsters** each need original spritework from the ground up in
Classic style and resolution. Design the creature's silhouette, approve standing
poses across directions, then animate movement and attacks. Select creatures
as habitats and combat roles emerge. Possible encounters include Kappa along
rivers, Tengu on mountain paths, Oni in strongholds, Kitsune using illusions,
Yuki-onna in snowy areas and Jorogumo in spider territory. Gashadokuro and
Yamata no Orochi are possible future bosses. These are options for expansion.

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
- [ ] Choose original monsters and boss encounters as the region grows.

## Open decisions and review

Justin will settle names, map location and access, final ranks, rank variations,
combat effects, rewards and which monsters belong in each phase. The approved
outfits leave the map and roster open.

Before shipping an agreed phase, check directional sprites, grip and clipping,
projectile timing and spell effects in game. Verify paths, patrol boundaries,
respawns and repeatable combat access. Recount the 81–100 groups by combat
style, test any Slayer assignments and update relevant guides and release
notes. Judge completion against the roster chosen for that phase.
