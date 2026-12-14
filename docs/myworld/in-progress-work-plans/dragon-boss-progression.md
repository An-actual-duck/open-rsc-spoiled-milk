# Dragon bosses, scale arrows and matching bows

Active design, December 12, 2026. This plan covers the four color-themed boss lines. It leaves the [dragon metal and Lava Forge route](dragon-gear-crafting-plan.md) intact. The tables distinguish existing drops in development from planned recipes and combat effects.

## What players will be able to make

Collect a dragon's scales, use a chisel to cut matching arrowheads, then fletch high-tier arrows. Keep the color identifiable through each step so players can tell which ammunition they are making. Ice Scale Arrows apply Slow I on damaging hits. Other planned arrow families may also deal an additional elemental magic hit.

| Source | Guaranteed scales per kill | Arrow status before the red boss | Additional magic hit | Proposed matching bow |
| --- | --- | --- | --- | --- |
| Black Dragon | 1 Black dragon scale | Poison | Acid | Toxic Bow |
| King Black Dragon | 2 of the same Black dragon scale | Poison | Acid | Toxic Bow |
| Mystic Blue Dragon | 1–3 Frozen scales | Slow I | None | Ice Crystal Bow |
| Elder Green Dragon | 1–3 green scales, new drop | Player Burn, temporary | Fire, temporary | Ember Bow during the fire phase |

The two black drops are existing base amounts. Preserve both and their current bonus rules. The Black Dragon is the highest-level standard dragon and remains an alternate source for the same ammunition. Keep the existing Black dragon scale (item 1347) and its use in repairing the Lava Forge for 100 scales and 1,000,000 coins. Its untradeable status matters when deciding whether its products can be traded.

Frozen scale (item 3487) already drops in development. Use its guaranteed 1–3 roll as the model for the Elder's new stackable scale. Give the green material its own identity so the later element change can happen without repurposing black scales. “Green scale” is a working name. The ordinary Blue dragon scale used in Herblaw is a different item.

## Boss and equipment progression

1. **Finish Mystic Blue first.** Preserve its ice magic around the boss and shield-mitigated frost breath with Slow. Place the tier-12 Ice Crystal Tree on the mountain summit under its guard. Use the tree's wood for the Ice Crystal Bow and Frozen scales for its matching arrows. Test the encounter and harvest route together with the mountain.
2. **Rework King Black next, provisionally.** Build the attack update around this version's two heads. Give the boss a poison identity and redesign its armor around a poison build. Pair poison arrows with acid magic and the proposed Toxic Bow. The ordinary Black Dragon supplies the same scales without requiring a boss encounter. The boss attacks still need design. The armor bonus is implemented below.
3. **Keep Elder Green as the fire source during the transition.** Add the scale drop and green arrowheads. When arrow combat ships, green arrows apply player Burn and can proc fire magic. Keep the Elder's existing boss breath behavior during this stage. The Ember Bow is the proposed fire partner. Its crafting source remains open.
4. **Introduce the red boss and move the fire role.** Give red the burn theme, fire magic arrow proc and Ember Bow pairing. Plan a red scale and arrowhead route before retiring green as the fire source. Red's name, attacks, drop quantities, armor and bow materials are undecided.
5. **Move Elder Green to earth at the same handoff.** Align its attacks and gear with green dragons. Pair green arrows with earth magic and the proposed Terra Bow. Decide the earth status, set bonus and bow materials separately. Poison stays with black and Slow stays with blue.

### King Black and Elder Green hide armor

- King Black keeps its 40% base proc, 20 poison power and 40 cap. It rolls 0–10 magic damage with Acid VFX 8 at the target’s middle. Corrosion advances poison from eight to seven ticks for the current poison event, shown as “10% faster”. Repeat procs do not stack. Random water, earth and fire debuffs are retired.
- Elder Green replaces its offensive breath with Burn I on adjacent attackers, including settled zero hits. Burn reduces direct attack damage by 20%. Provisionally it deals one damage every two ticks for five pulses. Refreshes preserve the next pulse. Each pulse within one tile of the equipped owner has a 5% chance to deal one shared 0–5 roll to the burning enemy and eligible enemies within one tile of it.
- Move this fire set bonus to red gear at the earth transition. General player Burn duration, removal and arrow rules remain open. Neither boss’s own attacks change with the armor.

### Mystic Blue Dragon hide armor

The five-piece set uses 12 Mystic Blue Dragon hides. Tan at Crafting 70 and sew the coif, gloves, boots, chaps and cuirass at levels 80–83. It follows the Elder set's progression and splits defense according to the Mystic dragon's stats.

- The full set resists combat Slow, including Ice Fiend chill and frost breath. It also protects against immobilization, including Slayer traps, glare, sticky spit and Bloodveld pulls. Damage and poison still apply.
- Enemies within two tiles and in line of sight suffer Slow I. Standard area-effect restrictions apply. Multiple auras do not stack or consume stronger Slow effects.
- Each damaging direct melee, ranged or magic hit against a surviving target has a 10% chance to trigger the dragon's ice visual on that target. Roll 5–20 non-magical bonus damage before mitigation. The visual does not cast the boss's area spell.

### Final roles after the handoff

| Boss | Theme | Arrow status | Magic hit | Bow |
| --- | --- | --- | --- | --- |
| King Black | Poison | Poison | Acid | Toxic |
| Mystic Blue | Frost | Slow I | None | Ice Crystal |
| Elder Green | Earth | Open | Earth | Terra |
| Future red boss | Fire | Player Burn | Fire | Ember |

Ice Crystal Logs (3494) make an Unstrung Ice Crystal Bow (3495) with a knife. Add a bowstring for the tier-12 Ice Crystal Bow (3496). Both steps require 90 Crafting. The bow requires 90 Ranged and fires the Dragon Longbow ammunition list plus Ice Scale Arrows (3497). Only the Ice Crystal Bow accepts those arrows. Keep existing Ice Arrows (723) separate. At 90 Crafting a chisel converts one Frozen scale (3487) into ten Ice Scale Arrowheads (3498). Attach one tip per headless arrow. The finished arrows add 28 ranged offense, compared with 26 for Dragon arrows. Damaging hits top up the shared Slow pool to the Slow I cap and respect its ordinary decay and immunities. They do not add a separate magic hit.

Other bow names are proposals. Matching bows for other scales may eventually be required. Decide whether they are mandatory, grant a bonus or simply complement the arrows before enforcing any restriction. In particular, avoid locking green ammunition behind a bow that players cannot yet make.

## Damage rules to settle before combat implementation

- Resolve the ranged hit, status application and bonus magic hit as distinct outcomes. Decide whether the status is guaranteed, whether the magic roll depends on the status, and which rolls require a successful damaging hit. Give the bonus hit its own element, resistance handling and damage credit. Prevent bonus damage and periodic ticks from triggering another arrow proc.
- **Player Burn** should deal rapid periodic damage and have a mechanic that distinguishes it from faster poison. One option to test is a short burn that intensifies on repeat hits and then expires, with a cap so sustained fire cannot stack indefinitely. This is a proposal. Decide mitigation, duration, refresh, stacking, cleansing and interaction with poison before tuning damage.
- **Elder boss burn** is a separate breath-style true damage source. Never copy its defense bypass into player Burn. The fire magic hit is also separate from the periodic damage.
- Set poison strength and duration independently of the acid hit. Test both against existing effects, immunity and refresh rules.

## Implementation checkpoints

- [ ] Add and verify the Elder drop. Check both ends of the roll, loot bonuses and group recipients. Confirm the two black amounts, Frozen scale range and forge repair still work.
- [ ] Define scale-to-tip yields, skill and level gates, XP, shaft and feather requirements, quantities and trade rules. Implement chisel recipes, arrow assembly, item visuals and guide entries. Keep scale, tip and arrow IDs distinct.
- [ ] Set bow requirements, recipes and proc rates. Test hit, miss, zero damage, resistance, multi-target behavior, PvP and damage attribution. Verify one shot consumes ammunition only once.
- [ ] Before red launches, decide how owned green scales, tips, arrows, bows and armor will behave. Preferred approach for review: preserve IDs and quantities of green items, change their effects to earth, keep Ember fire-themed and introduce separate red ammunition. Communicate changed effects before launch.
- [ ] Release the red source and green reassignment together. Verify old bank and inventory stacks, equipped gear, recipes, tooltips, guides, Slayer hints and drop tables. Confirm players can still obtain fire gear and no green effect accidentally retains fire damage.

## Code references

- [Guaranteed black drops and Elder loot](../../../server/src/com/openrsc/server/constants/NpcDrops.java) and [Frozen scale delivery](../../../server/src/com/openrsc/server/model/entity/npc/Npc.java)
- [Mystic Blue combat](../../../server/src/com/openrsc/server/content/npccombat/MysticBlueDragon.java)
- [Elder special attacks](../../../server/src/com/openrsc/server/event/rsc/impl/combat/ElderGreenDragonSpecialAttacks.java) and [armor effect](../../../server/src/com/openrsc/server/content/ElderGreenDragonArmorEffect.java)
