# Recoil and Thorns

Use **Recoil** with a percentage of Hits lost after mitigation and overkill.
Use **Thorns** with a flat amount per eligible direct hit. List the chance to
activate separately from either value.

| Hits lost | Recoil 20% (example) | Thorns 1 |
| ---: | ---: | ---: |
| 0 | 0 | 1 |
| 10 | 2 | 1 |
| 20 | 4 | 1 |

## Current effects

- Chaos rings have Recoil 25%. The base activation chances by gem tier are
  10%, 20%, 30%, 50% and 90%. Round damage down, with a minimum of 1 on a
  successful activation against a damaging hit.
- Divine Retribution has Recoil 200%. Bigger hits increase the activation chance.
  The prayer still requires the Zamorak mace.
- Guthix's Vengeance grants Thorns 1 at all six power levels. Ordinary misses
  and fully absorbed direct hits that resolve as 0 count. Cancelled, blocked
  and suppressed attacks do not. The existing Cleric eligibility rules apply
  to primary melee and projectile attacks. Offhand hits, damage over time,
  summons and returned damage cannot trigger another Thorns hit.

These amounts are base returns. The attacker's existing damage mitigation and
weakness to retaliation can modify the result. Returned damage cannot start
another retaliation loop.

## Why start at 1

The old maximum 10% return averaged 1 damage per swing at 10 Hits lost
per swing and 2 at 20. With ordinary zeroes included, every eligible attack
now costs the attacker at least 1 base damage.

Across 251 canonical melee definitions in NpcCombatMyWorld.json, the standard
melee roll against zero defense averaged at least 10 damage for just seven
definitions. None averaged 20. This estimate uses each definition once,
excludes special attacks and does not weight encounters by popularity.
Check fast attackers and groups in play before raising the flat value.
