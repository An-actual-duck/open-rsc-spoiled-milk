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

    static void hideTrader(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (!player.getCache().hasKey(HIDE_INTRO)) {
            npcsay(player, npc, "Animals and monsters drop unique hides",
                "Tan those hides into leather at tanning racks",
                "Then sew leather armor with it",
                "A matching set will give unique effects",
                "I'll trade you 10 rat tails for enough cow hide to sew a full set",
                "And I'll throw in some thread, too");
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
                npcsay(player, npc, lesson.metalAnswer);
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
            new String[]{"Tin is where things start now",
                "There are 12 metal tiers",
                "Tin to exalted rune",
                "Check out the skill guide to see them all"},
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
            new String[]{"Ranged combat has changed too",
                "Shuriken are thrown weapons. A throw can hit several enemies near you",
                "They're a good way to practice fighting at range",
                "There is a pickaxe and tin rocks in the cave to the southeast",
                "Use the workshop to cast some tin shuriken and show me when you're done"},
            new String[]{"Tin is the first tier here, and copper comes next",
                "There are 12 tiers of metal you can work with",
                "There are more tiers of just about everything",
                "Different kinds of wood are used for crossbows, staves, bows, ammo, and much more",
                "Your favorites are all here, so have fun!"},
            new String[]{"First interact with the furnace to bring up the crafting window",
                "Select Bars across the top, then choose the tin bar",
                "Enter a quantity or choose All to smelt all your tin ore",
                "Grab the shuriken mould off the table",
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
        final String[] metalAnswer;
        final String[] instructions;
        final String combatQuestion;
        final String[] combatAnswer;

        WeaponLesson(String key, ItemId item, String weapon, String shortName, String pronoun,
            IslandRewards reward, String[] intro, String[] metalAnswer, String[] instructions,
            String combatQuestion, String[] combatAnswer) {
            introKey = "semi_tut_" + key + "_intro";
            finishedKey = "semi_tut_" + key + "_done";
            this.item = item;
            this.weapon = weapon;
            this.shortName = shortName;
            this.pronoun = pronoun;
            this.reward = reward;
            this.intro = intro;
            this.metalAnswer = metalAnswer;
            this.instructions = instructions;
            this.combatQuestion = combatQuestion;
            this.combatAnswer = combatAnswer;
        }
    }
}
