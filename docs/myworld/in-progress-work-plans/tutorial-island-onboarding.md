# Spoiled Milk Tutorial Island

Active design record, November 29, 2026. The island layout is built and saved
in the Map Editor. The next implementation pass is the island NPCs, their
dialogue and their lesson progression. This plan supersedes the
[archived late-game island idea](../completed-work-plans/archive/goals.md#g-016-repurpose-tutorial-island-as-late-game-content).

## Arrival, layout, and flow

- New characters arrive on the dock at **`108, 923, 0`**, using logical
  `(x, y, level)` coordinates. The Island Curator is in the small building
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
- The [Island Curator](#island-curator) introduces the island and opens the
  way into town. From there, players can roam, start a lesson, leave it in
  progress, and return later.
- Each tutor runs a short, optional lesson with quest-style progression.
  Tutorial lessons award small completion rewards. They do not appear in the
  quest list and grant no quest points. Introduce each mechanic through an
  action and use the skill guides for deeper explanations.
- Players can return to the Island Curator at any time to leave for Lumbridge.
  The [departure confirmation](#departure-confirmation) warns players with
  outstanding rewards that leaving forfeits those rewards.

## NPC roles

The table uses role names for NPCs whose player-facing names are open.
The Island Curator and Worship Tutor have set names and buildings. The
Worship knights reuse the appearances of the corresponding placeholders,
and the training rat's appearance is approved.

| Role | Location and responsibilities |
| --- | --- |
| [Island Curator](#island-curator) | Small building ahead of the dock. Introduces the island, makes the door passable, and handles departure to Lumbridge. |
| [Worship Tutor](#worship-and-blessing) | Building with the three god altars. Teaches choosing a god, gaining devotion, and carving and blessing sigils. Offers bones in exchange for tutorial rat tails after the lessons. |
| Knight of Saradomin, Knight of Guthix, and Knight of Zamorak | Non-combat replacements for the white, grey, and black knight placeholders, respectively. Each keeps the placeholder's appearance and explains their god's prayer set by the matching altar. |
| Enchanting tutor | Introduces mining stone and making Life runes with the island altar. |
| Summoning tutor | Uses Life runes to introduce summoning. Can supply runes when appropriate. |
| Melee tutor | Requests a tin scythe and sends the player into the shared dungeon to try area-of-effect melee. |
| Ranged tutor | Requests tin shuriken and uses the same dungeon to introduce the ranged weapon and combat. |
| Mage Tutor | NPC 896, in Water robes at (115, 964, 0). Asks to see a basic staff before giving 20 Water and 20 Mind runes once for Water Ball practice. Offers repeatable questions on all eight elements. |
| Fishing Tutor | NPC 897 at (106, 941, 0). Explains equipped rods, fishing spots and catch tiers. |
| Harvesting Tutor | NPC 898 at (116, 971, 0). Explains equipping shears, material requirements and other harvestables. |
| Slayer Tutor | NPC 899 at (84, 978, 0), by the mine ladder. Offers a repeatable ten-rat task. |
| Sickly Half Dead Rat | Training enemy already placed on level `-1` in the saved map. |

The server places the Mage Tutor beside the two combat tutors unless the map
already supplies one. Equip the Tin hatchet, chop an ordinary tree such as
the one at (116, 974), and use the knife on the logs to make a Staff at
level 1 Crafting. A staff made ahead of time counts. The player can carry
or wear it and keeps it. Once practice runes have been issued, returning
to the tutor no longer requires the staff.

Ten rat tails buy 100 Air, 80 Water, 100 Earth, 100 Fire
and 80 Mind runes once. Including practice, the total issued is 100 of each. Casting is optional. This is a separate reward from
the Enchanting Tutor's Body runes and counts toward the Curator's exit check.
Insufficient inventory space leaves the supplies or trade available for retry.

The cave south of the Worship building contains stone rocks and a pickaxe.
The chisel for the sigil lesson is on the table behind the Worship Tutor.

## Island Curator

### First conversation and the door

The door becomes passable for that character when the first conversation
reaches its choice menu. Talking to the curator or trying the locked door
starts the same introduction. Closing the dialogue before the menu lets the
player restart it. After reaching the menu, the character can use the door
even if they close the dialogue without choosing an option.

The curator speaks one line per dialogue page.

> Welcome to Semi-Tutorial Island
>
> Here you will learn about several mechanics unique to Runescape SMED
>
> The tutorial is open for you to tackle any way you'd like
>
> Just talk to the NPCs around the island, complete quests, and earn rewards
>
> Once you're satisfied you've learned all you can
>
> Or you just want to skip the tutorial
>
> Just return to me and I'll send you on your way to Lumbridge
>
> On that note, you're free to head through the door and get started

| Option | Player dialogue | Result |
| --- | --- | --- |
| 1 | “Got it, tutorials, free stuff, I'm on it” | End the conversation. |
| 2 | “I've had enough of this, send me to Lumbridge” | Open the [departure confirmation](#departure-confirmation). |

### Return visits

> You're back! Does that mean you're ready to go?

| Option | Player dialogue | Result |
| --- | --- | --- |
| 1 | “No, not yet” | End the conversation. |
| 2 | “I'm ready to head to Lumbridge” | Open the same [departure confirmation](#departure-confirmation). |

### Departure confirmation

Track whether each character has received every tutorial reward. Set the
all-rewards flag after the final reward is delivered. Use the shorter prompt
when that flag is set. Use the forfeiture warning when rewards are outstanding
or when their delivery status cannot be established.

The departure lands at **`120, 648, 0`**, the landing tile of the
[Lumbridge Teleport spell](../../../server/src/com/openrsc/server/net/rsc/handlers/SpellHandler.java#L2734).

#### Outstanding rewards

> If you haven't finished everything there is to do here
>
> You will forfeit all the rewards you haven't received yet
>
> Are you absolutely sure you're ready?

| Option | Player dialogue | Result |
| --- | --- | --- |
| 1 | “Yes, I'm ready for the real adventure!” | The curator says “Good luck adventurer”, then teleports the player to Lumbridge. |
| 2 | “Are those rewards super important?” | Play the reward explanation below, then show these same three options again. |
| 3 | “I have a few more things to do” | The curator says “Come back when you're ready” and ends the conversation. |

**Reward explanation**

> Not at all, but they'll help you get started
>
> So what do you say?

#### All rewards received

> Ready to head to Lumbridge?

Offer “Yes, I'm ready for the real adventure!” and “I have a few more things
to do” with the same replies and actions as above.

## Lessons

### Worship and Blessing

Before a character first worships a god, leave the Prayer page empty except
for a centered **?** icon. Worshipping at any god's altar fills in the page
and lets the player return to the Worship Tutor for the bone exercise. The
player can switch gods as often as they like at the matching altars. The
Worship Tutor accepts any of the three choices.

Use the character's first explicit altar worship for this reveal. The current
prayer-book lookup can return Saradomin before the player has made that choice.
[Prayer-book lookup](../../../server/src/com/openrsc/server/model/entity/player/Player.java#L3080)

The quoted dialogue below uses one line per dialogue page.

#### Worship Tutor introduction

> Where has prayer gone and what is worship
>
> That's what I'll be helping you learn today
>
> Prayer isn't gone, it simply got too big and complex, and became worship
>
> Worship is now three different prayer sets, one for each god
>
> An entire set of cleric spells
>
> And an all new devotion mechanic, that governs how each god feels towards you
>
> We'll get into how all that works, but first, you need to select a god to worship
>
> Speak with each of the godly knights over next to the altars to learn about each god
>
> Choose a god that fits best with your play style
>
> Don't worry about making the wrong choice
>
> You can switch at any point during your journey by worshipping at the altar of the god you want to worship

#### Knight of Saradomin

> As a knight of Saradomin I would be remiss in my duty
>
> If I did not herald mine god's name with tales of his strength and wisdom
>
> Should you wish to use magic or protect yourself from melee
>
> you will find Saradomin most fitting

#### Knight of Guthix

> As a knight of Guthix I am in touch most deeply with my god
>
> My god is one of the natural order, finding magic to be of the obscene
>
> As such you'll find great protections to magic should you take refuge here
>
> Likewise Guthix favors the hunter and your ranged proficiencies will be bolstered

#### Knight of Zamorak

> As a knight of Zamorak I am confident my god values one thing above all else
>
> If you're going to kill something, get up close and personal with it
>
> If you aren't getting your hands dirty, then you're a coward
>
> Zamorak will make sure your melee hits harder and your defense is stronger against cowardly ranged attacks

The strengths and defenses described here follow the existing
[prayer catalog](../../../server/src/com/openrsc/server/model/entity/player/PrayerCatalog.java#L171).

#### Devotion tutorial

When the player returns after choosing a god, the Worship Tutor gives them
**10 bones** for the exercise.

> Now that you are worshipping a god, i've got a present for you
>
> 10 piles of bones!
>
> Bury them all and then talk to me again after

When the player returns after burying the ten bones, the tutor gives them
**one more bone**.

> Did you see that? You gained a devotion point
>
> You'll gain a devotion point every 10 bones you bury
>
> But what does that do, well here is another pile of bones
>
> Bury them and pay attention to your xp gained then talk to me again

When the player returns after burying the extra bone, the tutor explains the
XP increase.

> Did you notice? You gained additional xp. Every 1 devotion grants 10% more worship xp
>
> Devotion ranges from -1000 to 1000, so it can add up quite substantially
>
> Devotion is remembered for each god individually
>
> There are other ways to gain and lose devotion
>
> Check the skill guide for more info on devotion
>
> Talk to me again if you want to learn about cleric spells

The extra bones are now a one-time trade after Blessing. The next talk with the
tutor starts the Cleric and Blessing lesson.

With ordinary bones, a player starting at zero devotion with their chosen
god gains one displayed devotion after ten offerings. The next bone awards
11 displayed Worship XP instead of the base 10. The offering bonus uses the
devotion state from before that offering.
[Devotion calculation](../../../server/src/com/openrsc/server/content/Devotion.java#L66)
· [Offering XP](../../../server/src/com/openrsc/server/content/OfferingExperience.java#L13)

#### Cleric and Blessing tutorial

The Worship Tutor introduces Cleric spells and sends the player to mine stone
in the cave south of the building. The player can pick up a pickaxe there.

> So you're interested in cleric spells
>
> Cleric is a support based spell system
>
> They are buffs and heal spells that do not target the caster
>
> There are also debuff spells as well
>
> All cleric spells hit an a radius around the caster instead of a target
>
> Cleric spells use sigils to cast, they are like runes, made slightly differently
>
> Let's learn how to make a god sigil
>
> South of here is a cave with some rocks and a pickaxe
>
> Mine the rocks that produce stone, when you have some, return to me

When the player returns with stone, they take the chisel from the table
behind the tutor and carve stone sigils for any one god.

> Now that you have some stone, grab the chisel from the table behind me
>
> Use the chisel on the stone and you'll get various designs you can carve
>
> Carve any one of the god sigils into your stones, this means not blight or grace
>
> Let me know when you're done

When the player returns after carving, the tutor explains how to imbue the
carved sigils at the matching altar.

> Good, now use one of the carved stones on it's matching god altar
>
> Your entire inventory of carved stones will convert into imbued sigils
>
> Return to me when you're done

The existing altar action blesses all matching carved sigils of the type
used on the altar. Using a single design for the exercise keeps the batch
together. [Sigil production](../../../server/plugins/com/openrsc/server/plugins/custom/myworld/skills/blessing/SigilProduction.java#L205)

When the player returns after blessing the sigils, the tutor names the skill
and explains what else it can make.

> Congrats, what you just performed is a blessing
>
> Blessing is a secondary skill to worship
>
> You can make sigils but also god aligned equipment with it
>
> Here are some grace sigils for you to use
>
> But don't waste them, buffs only work on party members

Give **50 Grace sigils** and open the questions menu. Include a one-time
trade of 10 rat tails for 10 bones and a lesson on prayer reservations
with a temporary island-only practice boost.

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

New characters receive **500 coins only** in the bank on first login,
including the mainland fallback. Skipping the island keeps the coins and
earned supplies. Returning characters receive no top-up. The temporary
prayer boost ends on departure. See [ActionSender](../../../server/src/com/openrsc/server/net/rsc/ActionSender.java).

### Gathering lessons

The Fishing Tutor sends players back through the Curator's office to the
dock. Equip the rod at (108, 925) and fish the adjacent shrimp spot at
(109, 925). This practice spot only gives raw shrimp. The Harvesting Tutor
stands south of the workshop beside Tin shears at (116, 972). The existing
ferns, including (118, 972), accept those shears. A Tin hatchet at (113, 971)
and a knife at (114, 971) are free pickups. All four tools respawn after
ten seconds. Coordinates are on level 0. These are runtime additions to
the shipped island, outside the saved editor project.

### Repeatable Slayer practice

The Slayer Tutor stands two tiles west of the mine ladder at (82, 978, 0)
unless the editor map already places the tutor. Accept a task before
hunting. Each Sickly Half Dead Rat in the mine credits one eligible
contributor under the usual Slayer rules. Progress survives logout and
stops at ten. Return to the tutor to collect one Fledgling coin in the
Slayer balance. The player keeps the tails and can take another task.

Questions cover assignments, promotions, satchel upgrades from Slayer
shop associates, and finding Hobart at the Rising Sun in Falador. Coins
carry over through Hobart's introduction. Practice grants no guild rank
or mainland task progress. It stays separate from the one-time trades.
The Curator warns about an unclaimed coin before departure. Leaving
clears the island assignment and preserves collected coins.

### One-time trades

| Tutor | Payment | Reward |
| --- | --- | --- |
| Fishing | 5 raw shrimp | 100 Fishing XP |
| Harvesting | 5 fern leaves | 100 Harvesting XP |
| Mage | 10 rat tails | 100 Air, Earth and Fire runes each, 80 Water and 80 Mind |
| Melee | 10 rat tails | 250 Melee XP and 100 Smithing XP |
| Ranged | 10 rat tails | 250 Ranged XP and 50 Tin shuriken |
| Leather Armor | 10 rat tails | 12 cow hides and thread for one set |
| Worship | 10 rat tails | 10 bones |
| Enchanting | 10 rat tails | 20 Body runes |

All eight trades count toward the Curator's departure check. Questions
remain available after redemption. No trade gives quest points.

## Existing game content and wiring to check

- **Training rat and tail.** NPC **883**, the Sickly Half Dead Rat, has 5 HP,
  deals zero damage, gives 1 XP per kill, and always drops one tutorial
  **Rat's tail**, item **3475**, as its only drop. The smaller grey sprite and
  coiled tail icon are approved and merged into Core. After both lessons, the
  Worship Tutor exchanges these tails for bones.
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

- Pick appearances and spawn tiles for the Island Curator, Worship Tutor and
  other tutors. Bind the three non-combat Worship knights to the corresponding
  placeholder placements. Choose names for the remaining roles.
- Write the remaining tutors' dialogue and choose progress checks for the
  lessons. Confirm how the bone exercise tracks offerings if the player
  switches gods between burials. Confirm the Worship lesson's stone
  quantity, Grace sigil variant and rat-tail exchange rate.
- Identify the Island Curator's door on the saved map and confirm the dungeon
  entrance and workstation interactions.
- Check the bank and gatherer placements during the next visual island playthrough.
