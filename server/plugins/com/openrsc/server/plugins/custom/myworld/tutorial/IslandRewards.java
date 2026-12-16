package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.QuestCompletionPresentation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

enum IslandRewards {
    MELEE("melee", "Melee training", "250 Melee XP and 100 Smithing XP",
        new XpAward(Skill.MELEE, "Melee", 250), new XpAward(Skill.SMITHING, "Smithing", 100)),
    RANGED("ranged", "Ranged training", "250 Ranged XP and 50 tin shuriken",
        ItemId.TIN_SHURIKEN, 50, new XpAward(Skill.RANGED, "Ranged", 250)),
    HIDES("hides", "Cow leather supplies", "enough cow hides and thread to make a full cow leather set",
        ItemId.COW_HIDE, 12),
    BONES("bones", "Worship supplies", "10 bones", ItemId.BONES, 10),
    FISHING("fishing", "Fishing", ItemId.RAW_SHRIMP, Skill.FISHING, "raw shrimp"),
    HARVESTING("harvesting", "Harvesting", ItemId.FERN_LEAF, Skill.HARVESTING, "fern leaves"),
    MAGIC("magic", "Magic supplies", "100 air, earth and fire runes each, plus 80 water and 80 mind runes", ItemId.MIND_RUNE, 80),
    RUNES("runes", "Summoning supplies", "20 body runes", ItemId.BODY_RUNE, 20);

    private static final ItemId[] ELEMENTS = {ItemId.AIR_RUNE, ItemId.WATER_RUNE, ItemId.EARTH_RUNE, ItemId.FIRE_RUNE};
    private static final int TAILS = 10;
    private final ItemId payment;
    private final int price;
    private final String resource;

    private final String claimedKey;
    private final String title;
    private final String offer;
    private final ItemId item;
    private final int amount;
    private final XpAward[] experience;

    IslandRewards(String key, String title, String offer, XpAward... experience) {
        this(key, title, offer, ItemId.NOTHING, 0, experience);
    }

    IslandRewards(String key, String title, String offer, ItemId item, int amount, XpAward... experience) {
        this(key, title, offer, item, amount, ItemId.TUTORIAL_RATS_TAIL, TAILS, "rat tails", experience);
    }

    IslandRewards(String key, String name, ItemId payment, Skill skill, String resource) {
        this(key, name + " training", "100 " + name + " XP", ItemId.NOTHING, 0, payment, 5, resource,
            new XpAward(skill, name, 100));
    }

    IslandRewards(String key, String title, String offer, ItemId item, int amount,
                  ItemId payment, int price, String resource, XpAward... experience) {
        this.payment = payment;
        this.price = price;
        this.resource = resource;
        this.claimedKey = "semi_tut_reward_" + key;
        this.title = title;
        this.offer = offer;
        this.item = item;
        this.amount = amount;
        this.experience = experience;
    }

    private boolean claimed(Player player) {
        return player.getCache().hasKey(claimedKey);
    }

    static boolean allClaimed(Player player) {
        for (IslandRewards reward : values()) {
            if (!reward.claimed(player)) return false;
        }
        return true;
    }

    void offer(Player player, Npc npc) {
        if (claimed(player)) {
            npcsay(player, npc, "You've already received my reward. Enjoy the rest of the island!");
            return;
        }
        String offerLine = this == BONES ? "I can give you 10 more bones for 10 rat tails."
            : "If you bring me " + price + " " + resource + ", I'll give you " + offer + ".";
        npcsay(player, npc, offerLine,
            "I can make that trade once.");
        offerChoice(player, npc);
    }

    void offerChoice(Player player, Npc npc) {
        if (multi(player, npc, "I have " + resource + " for you", "I don't have any for you") != 0) return;
        List<String> rows = new ArrayList<>();
        Redemption result = redeem(player, rows);
        if (result == Redemption.NOT_ENOUGH_ITEMS) {
            npcsay(player, npc, "You don't seem to have enough");
        } else if (result == Redemption.NO_INVENTORY_SPACE) {
            if (this == HIDES) {
                npcsay(player, npc, "Looks like you don't quite have enough room in your inventory to make this trade");
            } else {
                player.message("Make room in your inventory for the reward, then try again.");
            }
        } else if (result == Redemption.AWARDED) {
            QuestCompletionPresentation.showTutorialReward(player, title, rows);
        }
    }

    private Redemption redeem(Player player, List<String> rows) {
        Inventory inventory = player.getCarriedItems().getInventory();
        synchronized (player.getEconomicStateLock()) {
            synchronized (inventory.getItems()) {
                if (!SemiTutorialIsland.active(player) || claimed(player)) return Redemption.SKIPPED;
                if (inventory.countId(payment.id(), Optional.of(false)) < price) {
                    return Redemption.NOT_ENOUGH_ITEMS;
                }
                if (experience.length > 0 && player.isExperienceFrozen()) {
                    player.message("Enable experience gain before claiming this training reward.");
                    return Redemption.SKIPPED;
                }
                Inventory staged = inventory.copyForTransaction();
                Item lastItem = staged.get(staged.getLastIndexById(payment.id(), Optional.of(false)));
                if (lastItem == null
                    || staged.remove(new Item(payment.id(), price, false, lastItem.getItemId()), false) == -1) {
                    return Redemption.SKIPPED;
                }
                int thread = this == HIDES ? threadReels(player) : 0;
                if ((amount > 0 && !stageReward(staged, item, amount))
                    || (thread > 0 && !stageReward(staged, ItemId.THREAD, thread))) {
                    return Redemption.NO_INVENTORY_SPACE;
                }

                if (this == MAGIC) {
                    for (ItemId rune : ELEMENTS) {
                        if (!stageReward(staged, rune, elementalAmount(rune))) return Redemption.NO_INVENTORY_SPACE;
                    }
                }
                inventory.publishTransaction(staged);
                player.getCache().store(claimedKey, true);
                for (XpAward award : experience) {
                    player.getSkills().addExperience(award.skill.id(), award.displayed * 4);
                    rows.add(award.displayed + " " + award.name + " XP");
                }
                if (amount > 0) rows.add(itemRow(player, item, amount));
                if (this == MAGIC) {
                    for (ItemId rune : ELEMENTS) rows.add(itemRow(player, rune, elementalAmount(rune)));
                }
                if (thread > 0) rows.add(itemRow(player, ItemId.THREAD, thread));
                ActionSender.sendInventory(player);
            }
        }
        return Redemption.AWARDED;
    }

    private enum Redemption {
        NOT_ENOUGH_ITEMS, NO_INVENTORY_SPACE, SKIPPED, AWARDED
    }

    // Water Ball practice already supplied twenty Water and twenty Mind runes.
    private static int elementalAmount(ItemId rune) {
        return rune == ItemId.WATER_RUNE ? 80 : 100;
    }

    private static int threadReels(Player player) {
        // Five reels contain 25 uses. The 12 hides need 24 uses in total.
        int used = player.getCache().hasKey("part_reel_thread") ? player.getCache().getInt("part_reel_thread") : 0;
        return used > 1 ? 6 : 5;
    }

    static boolean stageReward(Inventory staged, ItemId item, int amount) {
        return staged.canHold(item.id(), amount) && staged.add(new Item(item.id(), amount), false);
    }

    private static String itemRow(Player player, ItemId item, int amount) {
        return amount + " x " + player.getWorld().getServer().getEntityHandler().getItemDef(item.id()).getName();
    }

    private static final class XpAward {
        final Skill skill;
        final String name;
        final int displayed;

        XpAward(Skill skill, String name, int displayed) {
            this.skill = skill;
            this.name = name;
            this.displayed = displayed;
        }
    }
}
