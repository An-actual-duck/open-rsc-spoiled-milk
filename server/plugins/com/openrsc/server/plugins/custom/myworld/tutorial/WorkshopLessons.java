package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

final class WorkshopLessons {
    private static final String HIDE_INTRO = "semi_tut_hide_intro";
    private static final String ENCHANT_INTRO = "semi_tut_enchant_intro";
    private static final String SPIDER_EXPLAINED = "semi_tut_spider_explained";
    private static final String BODY_PRACTICE_RUNES = "semi_tut_spider_runes";
    private static final int INITIAL_BODY_RUNES = 2;
    private static final int MAX_PRACTICE_BODY_RUNES = 3;

    private WorkshopLessons() {}

    private static final String WATER_PRACTICE = "semi_tut_water_practice";
    private static final int PRACTICE_CASTS = 20;

    static void mageTutor(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (!player.getCache().hasKey(WATER_PRACTICE)) {
            if (!player.getCarriedItems().hasCatalogID(ItemId.STAFF.id())) {
                npcsay(player, npc, "First, let's make you a staff.",
                    "Grab the tin hatchet and knife just south of the workshop.",
                    "Equip the hatchet and chop an ordinary tree.",
                    "Use your knife on the logs and choose Staff.",
                    "Show me your staff and we'll try some magic.");
                return;
            }
            npcsay(player, npc, "That's a fine staff! Keep it.",
                "See those rats down in the mine?",
                "Wait until a few bunch up, then cast Water Ball on the middle one.",
                "The splash will catch the rats beside it, too.");
            if (!giveWaterRunes(player)) {
                npcsay(player, npc, "Make room for water and mind runes, then come back.");
                return;
            }
            npcsay(player, npc, "Here are enough runes for " + PRACTICE_CASTS + " casts.",
                "Bring me 10 rat tails and I'll give you runes to try the other elements.");
        }
        npcsay(player, npc, "Anything you'd like to know?");
        while (SemiTutorialIsland.active(player)) {
            int choice = multi(player, npc, "What's special about the four basic elements?",
                "What about spells that combine two elements?",
                "Any reward for these rat tails?", "That's all for now");
            if (choice == 2) {
                IslandRewards.MAGIC.offer(player, npc);
                return;
            }
            if (choice != 0 && choice != 1) return;
            if (!elementQuestions(player, npc, choice == 1)) return;
        }
    }

    private static boolean elementQuestions(Player player, Npc npc, boolean combined) {
        while (SemiTutorialIsland.active(player)) {
            int answer = combined
                ? multi(player, npc, "What's special about thunder spells?", "What's special about ice spells?",
                    "What's special about acid spells?", "What's special about wood spells?", "Back")
                : multi(player, npc, "What's special about water spells?", "What's special about fire spells?",
                    "What's special about earth spells?", "What's special about air spells?", "Back");
            if (answer < 0 || answer > 4) return false;
            if (answer == 4) return true;
            switch (answer + (combined ? 4 : 0)) {
                case 0:
                    npcsay(player, npc, "Water splashes onto nearby enemies.",
                        "Water Ball splashes a quarter of the damage.",
                        "Water Vortex splashes the whole hit up to two tiles away.");
                    break;
                case 1:
                    npcsay(player, npc, "Fire keeps burning after the hit.",
                        "The flames die down in stages. Hit them again to stoke the fire.");
                    break;
                case 2:
                    npcsay(player, npc, "Earth spells poison your target.",
                        "From Earth Hammer onwards, they slow its attacks too.");
                    break;
                case 3:
                    npcsay(player, npc, "Air can stagger an enemy, costing it its next attack.",
                        "It'll find its footing for a few attacks after that.");
                    break;
                case 4:
                    npcsay(player, npc, "Lightning can jump from one enemy to another.",
                        "With stronger spells it can even jump back to the first one.");
                    break;
                case 5:
                    npcsay(player, npc, "Ice slows attacks. Stronger spells slow whole groups.",
                        "Kill a foe slowed by Ice Crystal and it might shatter.",
                        "The shards make nearby enemies bleed.");
                    break;
                case 6:
                    npcsay(player, npc, "Acid builds up a stronger poison than earth.",
                        "Keep hitting the same enemy to make the venom more potent.");
                    break;
                case 7:
                    npcsay(player, npc, "Wood can root a foe and drain its health to heal you.",
                        "Mind your distance. A rooted enemy can still attack!");
                    break;
                default: return false;
            }
        }
        return false;
    }

    static boolean giveWaterRunes(Player player) {
        Inventory inventory = player.getCarriedItems().getInventory();
        synchronized (player.getEconomicStateLock()) {
            synchronized (inventory.getItems()) {
                if (!SemiTutorialIsland.active(player) || player.getCache().hasKey(WATER_PRACTICE)
                    || !player.getCarriedItems().hasCatalogID(ItemId.STAFF.id())) return false;
                Inventory staged = inventory.copyForTransaction();
                if (!IslandRewards.stageReward(staged, ItemId.WATER_RUNE, PRACTICE_CASTS)
                    || !IslandRewards.stageReward(staged, ItemId.MIND_RUNE, PRACTICE_CASTS)) return false;
                inventory.publishTransaction(staged);
                player.getCache().store(WATER_PRACTICE, true);
                com.openrsc.server.net.rsc.ActionSender.sendInventory(player);
                return true;
            }
        }
    }

    static void leatherArmorTutor(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (!player.getCache().hasKey(HIDE_INTRO)) {
            npcsay(player, npc, "Leather armor has taken on a broader role",
                "Nearly every animal and monster drops a hide",
                "I'll trade you 10 rat tails",
                "For enough cow hide to make a set",
                "Care to learn more?");
            player.getCache().store(HIDE_INTRO, true);
        } else {
            npcsay(player, npc, "Any questions about leather armor?");
        }

        while (true) {
            int choice = multi(player, npc,
                "What unique bonuses are there for equipping full sets?",
                "What sorts of defenses does leather armor have?",
                "What happened to the ranged offense bonus?",
                "I'd like to trade my rat tails",
                "That's all for now");
            switch (choice) {
                case 0:
                    npcsay(player, npc, "Far too many to tell you them all",
                        "The cow set you can make here increases your maximum health",
                        "You can learn them all in your skill guide");
                    break;
                case 1:
                    npcsay(player, npc, "The stats are derived from the creatures the armor is made from",
                        "If the creature had high magic defense, the armor will too",
                        "High melee defense? Same thing",
                        "A little of everything? You'll get a little of everything",
                        "You get the idea");
                    break;
                case 2:
                    npcsay(player, npc, "Armor stats are defensive",
                        "Weapons are strong enough by themselves",
                        "And do not need armor to assist them",
                        "However, one small caveat",
                        "For each armor type, one combat style suffers",
                        "Leather armor weakens your magic power",
                        "Wool armor weakens your melee power",
                        "And metal armor weakens your ranged power");
                    break;
                case 3:
                    IslandRewards.HIDES.offer(player, npc);
                    break;
                default:
                    return;
            }
            npcsay(player, npc, "Anything else?");
        }
    }

    static void meleeTutor(Player player, Npc npc) {
        teachWeapon(player, npc, WeaponLesson.MELEE);
    }

    static void rangedTutor(Player player, Npc npc) {
        teachWeapon(player, npc, WeaponLesson.RANGED);
    }

    private static void teachWeapon(Player player, Npc npc, WeaponLesson lesson) {
        if (!SemiTutorialIsland.active(player)) return;
        if (player.getCache().hasKey(lesson.finishedKey)) {
            weaponFollowUp(player, npc, lesson);
            return;
        }
        if (player.getCarriedItems().hasCatalogID(lesson.item.id())) {
            npcsay(player, npc, "Well done! I hope you practiced a bit with " + lesson.pronoun + " on the rats.",
                "Bring me some rat tails and I'll put you through a bit more training.");
            player.getCache().store(lesson.finishedKey, true);
            lesson.reward.offer(player, npc);
            return;
        }
        if (!player.getCache().hasKey(lesson.introKey)) {
            npcsay(player, npc, lesson.intro);
            player.getCache().store(lesson.introKey, true);
            npcsay(player, npc, "Any questions?");
        } else {
            npcsay(player, npc, "Show me " + lesson.weapon + " when you've made " + lesson.pronoun + ".");
        }

        while (true) {
            int choice = multi(player, npc, "Tin? I thought copper was the starting metal",
                "What do I need to do to make " + lesson.shortName + "?", lesson.combatQuestion, "Nope, I'll be back");
            if (choice == 0) {
                npcsay(player, npc, "Tin is where things start now",
                    "There are 12 metal tiers",
                    "Tin to exalted rune",
                    "Check out the skill guide to see them all");
            } else if (choice == 1) {
                npcsay(player, npc, lesson.instructions);
            } else if (choice == 2) {
                npcsay(player, npc, lesson.combatAnswer);
            } else {
                return;
            }
            npcsay(player, npc, "Anything else?");
        }
    }

    private static void weaponFollowUp(Player player, Npc npc, WeaponLesson lesson) {
        npcsay(player, npc, "What would you like to know?");
        int choice;
        while ((choice = multi(player, npc, lesson.combatQuestion, "Tell me about the rat-tail trade",
            "That's all for now")) == 0) {
            npcsay(player, npc, lesson.combatAnswer);
            npcsay(player, npc, "Anything else?");
        }
        if (choice == 1) lesson.reward.offer(player, npc);
    }

    static void enchantingTutor(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (SemiTutorialIsland.summonedSpider(player)) {
            if (!player.getCache().hasKey(SPIDER_EXPLAINED)) {
                npcsay(player, npc, "Your spider fights beside you and can take some hits for you.",
                    "The Summoning guide covers combat, support, and utility summons.");
                player.getCache().store(SPIDER_EXPLAINED, true);
                IslandRewards.RUNES.offer(player, npc);
                return;
            }
            summoningQuestions(player, npc, true);
            return;
        }

        Inventory inventory = player.getCarriedItems().getInventory();
        if (inventory.hasCatalogID(ItemId.LIFE_RUNE.id(), false)) {
            if (!player.getCache().hasKey(BODY_PRACTICE_RUNES)) {
                givePracticeRunes(player, npc, INITIAL_BODY_RUNES);
                if (player.getCache().hasKey(BODY_PRACTICE_RUNES)) {
                    npcsay(player, npc, "Life runes are used for summoning",
                        "With a body rune you can summon a Broodling spider",
                        "Here's a couple, try summoning one then talk to me again");
                }
                return;
            }
            summoningQuestions(player, npc, false);
            return;
        }

        if (inventory.hasCatalogID(ItemId.RUNE_STONE.id(), false)) {
            npcsay(player, npc, "Next simply interact with the life altar",
                "All your stones will become life runes",
                "Come back to me once you have some");
            player.getCache().store(ENCHANT_INTRO, true);
            return;
        }

        if (!player.getCache().hasKey(ENCHANT_INTRO)) {
            npcsay(player, npc, "Enchanting is like runecrafting, it turns stone into runes",
                "To get stone, head to the mine to the southeast",
                "Grab the pickaxe there and mine the rocks and bring me some stone");
            player.getCache().store(ENCHANT_INTRO, true);
        } else {
            npcsay(player, npc, "The pickaxe and stone rocks are in the southeast mine.");
        }
    }

    private static void summoningQuestions(Player player, Npc npc, boolean cast) {
        while (true) {
            if (cast) {
                int choice = multi(player, npc, "What do the three types of summons do?",
                    "What happens if my summon dies?", "Can I enchant anything else?",
                    "Tell me about the rat-tail trade", "That's all for now");
                if (choice == 0) {
                    npcsay(player, npc, "Combat summons fight. Support summons help you or your party.",
                        "Utility summons do jobs outside combat.");
                } else if (choice == 1) {
                    npcsay(player, npc, "You can summon another if you have the runes.");
                } else if (choice == 2) {
                    enchantingEquipment(player, npc);
                } else if (choice == 3) {
                    IslandRewards.RUNES.offer(player, npc);
                    return;
                } else {
                    return;
                }
            } else {
                int choice = multi(player, npc, "Where do I summon the spider?",
                    "How do I make more life runes?", "I ran out of body runes",
                    "Can I enchant anything else?", "I'll give it a try");
                if (choice == 0) {
                    npcsay(player, npc, "Pick Broodling Spider in the Summoning toolbar.",
                        "It costs one life rune and one body rune.");
                } else if (choice == 1) {
                    npcsay(player, npc, "Take more stone from the mine to the Life Altar.");
                } else if (choice == 2) {
                    givePracticeRunes(player, npc, 1);
                } else if (choice == 3) {
                    enchantingEquipment(player, npc);
                } else {
                    return;
                }
            }
        }
    }

    private static void enchantingEquipment(Player player, Npc npc) {
        npcsay(player, npc, "Rune altars can enchant jewelry, robes, and staves.",
            "The Enchanting guide lists the effects and rune costs.");
    }

    private static void givePracticeRunes(Player player, Npc npc, int amount) {
        int issued = player.getCache().hasKey(BODY_PRACTICE_RUNES) ? player.getCache().getInt(BODY_PRACTICE_RUNES) : 0;
        if (issued >= MAX_PRACTICE_BODY_RUNES) {
            npcsay(player, npc, "I've already given you all my practice runes",
                "Check your inventory and any runes you left on the island.");
            return;
        }
        Inventory inventory = player.getCarriedItems().getInventory();
        if (issued > 0 && (inventory.countId(ItemId.BODY_RUNE.id()) > 0
            || player.getBank().countId(ItemId.BODY_RUNE.id()) > 0)) {
            npcsay(player, npc, "You already have body runes. You only need one for the spider.");
            return;
        }
        if (!inventory.canHold(ItemId.BODY_RUNE.id(), amount)
            || !inventory.add(new Item(ItemId.BODY_RUNE.id(), amount), true)) {
            npcsay(player, npc, "Make room for the body runes, then talk to me again.");
            return;
        }
        player.getCache().store(BODY_PRACTICE_RUNES, issued + amount);
    }

    private enum WeaponLesson {
        MELEE("melee", ItemId.TIN_SCYTHE, "a tin scythe", "the scythe", "it", IslandRewards.MELEE,
            new String[]{"The rules of combat have changed",
                "No more 1v1, it's a free for all",
                "Try a scythe, it can hit multiple targets",
                "Go to the mine to the southeast",
                "Bring back some tin ore and make one",
                "Show it to me when you're done"},
            new String[]{"Interact with the furnace",
                "Choose the Bars tab to smelt",
                "Choose tin and a quantity",
                "You'll need at least 3 bars",
                "Once smelted grab the hammer",
                "Interact with the anvil",
                "Choose tin and weapons from the menus",
                "Then select scythe and start",
                "A little patience and you'll be done"},
            "How do I perform a sweeping attack?",
            new String[]{"Equip your scythe and stand next to a group of rats",
                "Attack one rat and your swing can catch the others beside you",
                "Each extra target makes you wait a bit longer for the next swing"}),
        RANGED("ranged", ItemId.TIN_SHURIKEN, "some tin shuriken", "the shuriken", "them", IslandRewards.RANGED,
            new String[]{"Ranged has a few new tricks, too",
                "Shuriken can hit up to three enemies in one throw",
                "Grab a pickaxe in the mine to the southeast",
                "Bring back some tin and cast shuriken at the furnace",
                "Show me when you're done"},
            new String[]{"Open the furnace and choose Bars",
                "Smelt a tin bar",
                "Grab the shuriken mould off the table",
                "Open the furnace again and choose Shuriken",
                "Select Tin bar on the left, then choose the shuriken and start",
                "One bar makes nine. Give them a try"},
            "How do I target multiple enemies with shuriken?",
            new String[]{"Equip your shuriken and click an enemy",
                "You can hit that enemy and up to two others in range",
                "If three or more are already after you, your throws focus on them",
                "Each target costs one shuriken"});

        final String introKey;
        final String finishedKey;
        final ItemId item;
        final String weapon;
        final String shortName;
        final String pronoun;
        final IslandRewards reward;
        final String[] intro;
        final String[] instructions;
        final String combatQuestion;
        final String[] combatAnswer;

        WeaponLesson(String key, ItemId item, String weapon, String shortName, String pronoun,
            IslandRewards reward, String[] intro, String[] instructions,
            String combatQuestion, String[] combatAnswer) {
            introKey = "semi_tut_" + key + "_intro";
            finishedKey = "semi_tut_" + key + "_done";
            this.item = item;
            this.weapon = weapon;
            this.shortName = shortName;
            this.pronoun = pronoun;
            this.reward = reward;
            this.intro = intro;
            this.instructions = instructions;
            this.combatQuestion = combatQuestion;
            this.combatAnswer = combatAnswer;
        }
    }
}
