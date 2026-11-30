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
    private static final String ALTAR_EXPLAINED = "semi_tut_altar_explained";
    private static final String SPIDER_EXPLAINED = "semi_tut_spider_explained";
    private static final String BODY_PRACTICE_RUNES = "semi_tut_spider_runes";
    private static final int INITIAL_BODY_RUNES = 2;
    private static final int MAX_PRACTICE_BODY_RUNES = 3;

    private WorkshopLessons() {}

    static void hideTrader(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (!player.getCache().hasKey(HIDE_INTRO)) {
            npcsay(player, npc, "Did you know lots of different animals drop hides?",
                "You can tan them into leather at tanning racks",
                "You can find one right over there at the workshop",
                "If you bring me 10 rat tails, I'll give you enough cow hides and thread for a full set",
                "Cow leather armor is a good starter set",
                "Use a needle on the leather to see what you can stitch",
                "Leather armor borrows the defensive traits of the animal it comes from",
                "Wear a full leather set for a bonus effect as well");
            player.getCache().store(HIDE_INTRO, true);
            IslandRewards.HIDES.offerChoice(player, npc);
            return;
        }
        IslandRewards.HIDES.offer(player, npc);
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
                npcsay(player, npc, "Tin is the first tier here, and copper comes next",
                    "There are 12 tiers of metal you can work with",
                    "There are more tiers of just about everything",
                    "Different kinds of wood are used for crossbows, staves, bows, ammo, and much more",
                    "Your favorites are all here, so have fun!");
            } else if (choice == 1) {
                npcsay(player, npc, "First interact with the furnace to bring up the crafting window",
                    "Select Bars across the top, then choose the tin bar",
                    "Enter a quantity or choose All to smelt all your tin ore");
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
                npcsay(player, npc, "Good, that spider will help fight enemies with you",
                    "It will also take some damage for you",
                    "Once it dies, if you have the runes, you can summon another",
                    "Summons come in three types. Combat, support, and utility",
                    "Check the skill guide to learn more about each type");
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
                if (player.getCache().hasKey(ALTAR_EXPLAINED)) {
                    npcsay(player, npc, "Good, you've made your first life runes.");
                } else {
                    npcsay(player, npc, "Looks like you got ahead of me and made life runes already",
                        "Good, I'm glad you know what you're doing.");
                }
                npcsay(player, npc, "Here are some body runes. Try summoning a Broodling Spider",
                    "Open Summoning and select Broodling Spider, then talk to me again");
                givePracticeRunes(player, npc, INITIAL_BODY_RUNES);
            } else {
                npcsay(player, npc, "Try summoning a Broodling Spider with one life rune and one body rune.");
            }
            summoningQuestions(player, npc, false);
            return;
        }

        if (!player.getCache().hasKey(ENCHANT_INTRO)) {
            npcsay(player, npc, "Allow me to guide you through the basics of enchanting",
                "If you're familiar with Runecrafting, you'll understand a lot of it already",
                "Creating all the runes of Runescape is done through the enchanting skill",
                "Rune altars are spread throughout the world, and here we have a Life Altar",
                "Life runes are used for summoning magic, so we'll go over that too",
                "First you'll need some stone. Head to the southeast side of the island",
                "Go down into the mine, grab a pickaxe, and mine some stone",
                "Return here and speak with me when you have some");
            player.getCache().store(ENCHANT_INTRO, true);
            if (!inventory.hasCatalogID(ItemId.RUNE_STONE.id(), false)) return;
        }
        if (!inventory.hasCatalogID(ItemId.RUNE_STONE.id(), false)) {
            npcsay(player, npc, "Mine some stone in the cave to the southeast and bring it back here.");
            return;
        }
        npcsay(player, npc, "Simply interact with the Life Altar now",
            "It'll use all the stone in your inventory to make life runes",
            "Once you've done that, talk to me again");
        player.getCache().store(ALTAR_EXPLAINED, true);
    }

    private static void summoningQuestions(Player player, Npc npc, boolean cast) {
        while (true) {
            if (cast) {
                int choice = multi(player, npc, "What do the three types of summons do?",
                    "What happens if my summon dies?", "Can I enchant anything else?",
                    "Tell me about the rat-tail trade", "That's all for now");
                if (choice == 0) {
                    npcsay(player, npc, "Combat summons fight alongside you",
                        "Support summons help you or your party",
                        "Utility summons do jobs outside combat. Check the skill guide for examples");
                } else if (choice == 1) {
                    npcsay(player, npc, "You can summon another if you have the runes",
                        "Mine more stone and use the Life Altar whenever you're short on life runes");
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
                    npcsay(player, npc, "Open Summoning from the toolbar and select Broodling Spider",
                        "You need one life rune and one body rune",
                        "Give the summon a moment to appear, then come back to me");
                } else if (choice == 1) {
                    npcsay(player, npc, "Mine more stone in the cave",
                        "Then interact with the Life Altar to turn it into life runes");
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
        npcsay(player, npc, "Yes. You can enchant jewelry, robes, and staves at rune altars",
            "Rings, bangles, and necklaces get different effects from each altar",
            "Enchanted robes can gain new effects as you upgrade them",
            "Enchant a staff to attune it to a type of magic",
            "Check the Enchanting skill guide for the effects and rune costs");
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
            new String[]{"The rules of combat have changed in the world",
                "You can attack multiple enemies, and multiple enemies can attack you",
                "A scythe is the perfect weapon for handling several enemies at once",
                "It swings in the entire area around you",
                "The more enemies it hits, the longer it'll take before your next attack",
                "There is a pickaxe and tin rocks in the cave to the southeast",
                "You can turn that ore into a tin scythe at this workshop. Show me when it's done"},
            new String[]{"You'll need three tin bars for the scythe",
                "Grab the hammer off the table near the anvil",
                "Interact with the anvil and select Weapons across the top",
                "Select Tin bar on the left, choose the scythe, and start"},
            "How do I perform a sweeping attack?",
            new String[]{"Equip your scythe and stand next to a group of rats",
                "Attack one rat and your swing can catch the others beside you",
                "Each extra target makes you wait a bit longer for the next swing"}),
        RANGED("ranged", ItemId.TIN_SHURIKEN, "some tin shuriken", "the shuriken", "them", IslandRewards.RANGED,
            new String[]{"Ranged combat has changed too",
                "Shuriken are thrown weapons. A throw can hit several enemies near you",
                "They're a good way to practice fighting at range",
                "There is a pickaxe and tin rocks in the cave to the southeast",
                "Use the workshop to cast some tin shuriken and show me when you're done"},
            new String[]{"Grab the shuriken mould off the table",
                "Interact with the furnace again and select Shuriken across the top",
                "Select Tin bar on the left, choose the shuriken, and start",
                "One tin bar makes nine shuriken. Equip them to try a throw"},
            "How do I target multiple enemies with shuriken?",
            new String[]{"Equip your shuriken, then click an enemy to start attacking",
                "The enemy you click is your primary target",
                "Up to two more enemies within range are picked automatically",
                "If three or more enemies are already after you",
                "Your throws focus on that group",
                "You throw one shuriken per target, up to three at a time"});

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
            IslandRewards reward, String[] intro, String[] instructions, String combatQuestion, String[] combatAnswer) {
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
