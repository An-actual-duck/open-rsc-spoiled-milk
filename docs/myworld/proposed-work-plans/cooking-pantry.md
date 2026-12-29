# Cooking overhaul and personal pantries

**Proposed · December 27, 2026.** This applies to Cooking across the game.
The [regional ingredients](japanese-inspired-region.md#regional-ingredients)
provide new meals to try alongside existing cakes, pizzas and fish.

## Player experience

A player who has gathered enough supplies for 20 pizzas should be able to
make all 20 in one visit to a range. Today, carrying bases, tomatoes,
cheese and toppings can mean returning to the bank every few pizzas.
The effort worth rewarding is gathering ingredients and making a more
involved meal. Repeated trips between a bank and a range get in the way.

| Where | Ingredients available | Where the food goes |
|---|---|---|
| Range, cooking from the pantry | The player's full personal pantry | Straight back to that pantry |
| Range, cooking from inventory | Carried ingredients | Inventory, as today |
| Campfire | Carried ingredients only | Inventory, as today |

The pantry is a separate, persistent food bank for each player. At a range
players can use stored ingredients directly, without withdrawing or carrying
them. Pantry cooking must work with a full inventory. It also needs to
support mixing, assembly and finishing so intermediate items never force
a trip back to the bank. Campfires have no pantry access, including for
preparation or sending finished food away.

## Suggested bulk cooking flow

1. Store ingredients in the pantry. At a range choose the pantry as the
   source and select the finished dish.
2. Show required ingredients, available quantities and how many complete
   dishes the player can make. Identify any missing ingredient or tool.
3. Choose a quantity or **All**. For example, 20 bases, 14 tomatoes and
   18 cheese portions allow 14 plain pizza attempts. With 10 anchovy
   portions, the same supplies allow 10 anchovy pizza attempts.
4. Prepare, cook and finish each dish using pantry storage throughout.
   Store each result immediately. Show a summary of successful and burnt
   results, with remaining supplies available for the next batch.

Use the existing Cooking level checks, preparation rules, timings and burn
rolls as the baseline. If the player walks away or stops cooking, retain
completed dishes and unspent supplies. Check storage for each result before
consuming anything. Handle disconnects, simultaneous withdrawals and full
storage without dropping items, losing food or awarding duplicate XP.

## Meal benefits

Complex dishes should heal and grant a small extra benefit when eaten.
Keep potions the stronger choice for deliberate boosts. Compare meal
effects against the equivalent potion both alone and together, including
what happens when a player eats several portions in succession.

**Agreed.** A player can have only one active food buff at a time.
Eating another serving or a different meal cannot stack food buffs or
increase their strength. This limit applies only to food buffs.

**Open for balancing.** Choose eligible dishes, effects, strength and
duration. Try refreshing the timer on another serving of the same meal.
Decide whether a different meal replaces the active buff or leaves it
in place. Test both repeated bites of one pizza and switching from pizza
to cake while a buff is active.

## Cooking experience

**Trial idea.** Test about **10% more Cooking XP per ingredient** on
successful complex recipes. The rate and counting method are open.

| Example with 100 base XP | All ingredients in a complex dish | Only ingredients after the first |
|---|---:|---:|
| One fish cooked alone | 100 | 100 |
| Three ingredients | 130 | 120 |
| Four ingredients | 140 | 130 |

For the first trial, count distinct food ingredients in the finished
recipe. A cake uses egg, milk and flour. Its tin and the empty flour pot
do not count. A pizza base should contribute the same amount whether the
player prepared it earlier or as part of the batch. Avoid counting both a
prepared component and its ingredients. Apply the complexity bonus once per
successful dish, consistently across pantry and manual cooking. Account
for existing preparation XP before setting final rates.

Compare XP per hour and ingredient cost for a single fish, a plain pizza,
a topped pizza and a cake. Bulk cooking already saves travel time, so
measure that improvement before deciding how large an XP bonus to keep.

## Decisions before implementation

- Where can players deposit and withdraw items? Distinguish using ingredients
  at a range from taking supplies or meals out of storage.
- Which foods, components, utensils and byproducts can be stored? Decide
  on capacity, handling of burnt food, and where returned containers and
  fish oil go without taking inventory slots.
- Should a range ever combine pantry and carried supplies? A simple first
  version could use one clearly selected source per batch.
- Which special ranges qualify? Review quest and tutorial exceptions.
  The eastern island public kitchen will use the sunken hearth (1401) as
  its cooking pit. Add range cooking and pantry access there. Decide whether
  other hearth placements qualify. Keep ordinary campfires inventory-only.

## Existing recipes to test

- [Cake and pizza assembly](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/cooking/InvCooking.java)
  includes cake tins, returned pots and pizza toppings. Start with loose
  ingredients as well as already prepared components.
- [Range and fire cooking](../../../server/plugins/com/openrsc/server/plugins/authentic/skills/cooking/ObjectCooking.java)
  handles batch size, oven restrictions, burn rolls, cooked food, XP and
  fish oil. Verify these paths with empty and full inventories. Attempting
  a pantry action at a fire must leave stored supplies untouched.
- [Seaweed soup](../../../server/plugins/com/openrsc/server/plugins/custom/skills/cooking/NewCookingRecipes.java)
  exercises a separate preparation path. Follow it with a meal made from
  familiar fish and a meal using a new regional catch.
