# Spoiled Milk Tutorial Island

Active design record, November 29, 2026. The island layout is built and saved
in the Map Editor. The next implementation pass is the island NPCs, their
dialogue and their lesson progression. This plan supersedes the
[archived late-game island idea](../completed-work-plans/archive/goals.md#g-016-repurpose-tutorial-island-as-late-game-content).

## Arrival, layout, and flow

- New characters arrive on the dock at **`108, 923, 0`**, using logical
  `(x, y, level)` coordinates. The introductory NPC is in the small building
  directly ahead.
- The town and its training buildings are on level **`0`**. The training
  dungeon is on level **`-1`** and contains the easy enemies and stone and tin
  rocks needed by the lessons.
- The latest inspected Map Editor save is
  `project-2026-11-30T00-43-48.973318538Z-ebe82f4b` in the owner's
  Core-Framework project. It contains edits on both levels, Tutorial Island
  rats on level `-1`, and a Life Altar at `129, 934, 0`. The four Life
  obelisks are at `127, 932, 0`, `132, 932, 0`, `127, 937, 0`, and
  `132, 937, 0`.
- The intro explains that the tutorial teaches mechanics added or changed by
  Spoiled Milk. The door behind the NPC opens the way into the town after the
  introduction. From there, players can roam, start a lesson, leave it in
  progress, and return later.
- Each tutor runs a short quest-style lesson. Introduce the mechanic by having
  the player try it. Keep dialogue short enough for the game's dialogue pages
  and use the skill guides for deeper explanations.
- Players can return to the introductory NPC at any time to opt out. Before
  confirming, tell them that skipping forfeits the tutorial rewards they have
  yet to earn.

## NPC roles

These are role names for scripting and placement. Player-facing names,
appearances and exact NPC tiles are open, apart from the approved rat art
and the introductory NPC's building.

| Role | Location and responsibilities |
| --- | --- |
| Introductory NPC | Small building ahead of the dock. Explains the purpose of the island, opens the way into town, and handles the opt-out conversation. |
| Worship curator | Worship room with all three altars. Introduces alignment, leads the bone exercise, and explains prayer point reserves. Owns or introduces the Blessing portion. |
| Saradomin, Guthix, and Zamorak followers | One near each god's altar. Explain what their prayer set is good at, so players can choose the set they want to try. |
| Enchanting tutor | Introduces mining stone and making Life runes with the island altar. |
| Summoning tutor | Uses Life runes to introduce summoning. Can supply runes when appropriate. |
| Melee tutor | Requests a tin scythe and sends the player into the shared dungeon to try area-of-effect melee. |
| Ranged tutor | Requests tin shuriken and uses the same dungeon to introduce the ranged weapon and combat. |
| Sickly Half Dead Rat | Training enemy already placed on level `-1` in the saved map. |

One appropriate tutor supplies the pickaxe for the dungeon. Which tutor
hands it out and when is still open.

## Lessons

### Worship and Blessing

1. The curator explains that Prayer has expanded into Worship. Players pray
   at a god's altar to align with them. They may speak to the three followers
   before choosing, and can switch gods later. The Zamorak example discussed
   was melee power and magic defense. Each follower should explain their own
   set's strengths and tradeoffs in a few lines.
2. After the player aligns, the curator gives them **10 bones**. The player
   buries all ten and returns.
3. The curator gives the player **one more bone** and asks them to bury it
   and return. The player sees the higher Worship XP award.
4. The curator explains that every ten offerings to an aligned god, through
   burying bones or spreading ashes, increase devotion. Devotion improves
   Worship XP from offerings and affects other parts of worshipping that god.
   Point players to the skill guide for those details.
5. The curator explains that prayers reserve the points they require. The
   prayer can stay active while its points are reserved, and deactivation
   refunds those points immediately.

Blessing belongs in the same area. Stone from the dungeon can supply its
sigil lesson. The exact exercise, the required items and whether the curator
or a separate NPC teaches it are open.

### Enchanting and Summoning

The Enchanting tutor introduces rune creation by asking the player to mine
stone from a dungeon rock and use the island's Life Altar to make Life runes.
Those runes can carry into the Summoning lesson. Tutors may also give players
runes where appropriate. The exact rune quantities, summon and completion
checks are open.

### Melee and ranged combat

The two tutors share the mining area, crafting facilities and training
enemies. The melee tutor requests a **tin scythe** so the player uses the
Smithing interface for an actual scythe recipe. The player then uses the
scythe against easy enemies to learn area attacks. The ranged tutor requests
**tin shuriken** so the player uses the Crafting interface for that specific
weapon, then tries it against the training enemies.

The current tin scythe recipe uses three tin bars at level 1 Smithing. Tin
shuriken already uses level 1 Crafting. The tutors' requested quantities,
combat objectives and other supplied tools are open.
[Scythe recipe](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/smithing/Smithing.java#L1441)
· [Shuriken recipe](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/crafting/Crafting.java#L2476)

## Starter rewards and exit

The proposed delivery method is to move the automatic starter-bank supplies
into official tutorial lesson completion rewards. Players who finish lessons
would earn those rewards through play. Skipping requires the warning about
the rewards they are giving up.

The reward bundle for each lesson, how already-earned rewards are handled on
exit, and the mainland arrival point after completing or skipping the tutorial
still need decisions. The current welcome and starter-bank logic is tracked
in [ActionSender](../../../server/src/com/openrsc/server/net/rsc/ActionSender.java)
and described in the [server R2 plan](server-r2-plan.md#L198).

## Existing game content and wiring to check

- **Training rat and tail.** NPC **883**, the Sickly Half Dead Rat, has 5 HP,
  deals zero damage, gives 1 XP per kill, and always drops one tutorial
  **Rat's tail**, item **3475**, as its only drop. The smaller grey sprite and
  coiled tail icon are approved and merged into Core. The tail's eventual use
  belongs on the island. Its exact use in a lesson is open.
  [Rat definition](../../../server/conf/server/defs/TutorialIslandNpcDefs.json)
  · [Tail artwork](../../../dev/myworld/assets/authoring/items/tutorial-rats-tail/README.md)
- **First login.** The current MyWorld profile sends new characters to the
  mainland. The onboarding implementation needs a first-login route to the
  dock and a departure route for the completed and skipped states.
  [Current MyWorld setting](../../../server/myworld.conf#L158)
- **Life rune crafting and visuals.** The existing Life Altar object is
  **1321** and Life obelisks are **1322**. Validate the tutorial altar's rune
  crafting when wiring the lesson. The Map Editor already draws the glyph
  and orbs on the saved placements. The game client currently anchors those
  effects to the original map coordinates, so the island placement needs a
  gameplay visual check.
  [Runecraft handler](../../../server/plugins/com/openrsc/server/plugins/custom/myworld/skills/runecraft/Runecraft.java)
  · [Client altar anchors](../../../Client_Base/src/orsc/mudclient.java#L438)

## Decisions for the NPC pass

- Pick names, appearances and spawn tiles for the intro NPC, curator,
  followers and tutors, including how Blessing is assigned.
- Write the short dialogue pages and choose the progress checks and rewards
  for each mini-quest. Decide how to detect actions such as burying the bones,
  making the requested gear and trying the combat mechanic.
- Confirm the door, dungeon entrance and workstation interactions on the
  saved map. Choose how completion and voluntary exit work for the player.
- Confirm what replaces the starter-bank grant, when rewards are delivered,
  and which items players can take with them on exit.
