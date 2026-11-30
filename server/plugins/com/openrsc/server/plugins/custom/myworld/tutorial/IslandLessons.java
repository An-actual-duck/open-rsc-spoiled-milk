package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.constants.BoundaryId;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.Devotion;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.content.cleric.ClericSigilProductionCatalog;
import com.openrsc.server.content.cleric.ClericSigilMaterial;
import com.openrsc.server.content.cleric.ClericWellSigil;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.QuestCompletionPresentation;
import com.openrsc.server.plugins.triggers.OpBoundTrigger;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;

import static com.openrsc.server.content.SemiTutorialIsland.*;
import static com.openrsc.server.plugins.Functions.*;

public final class IslandLessons implements TalkNpcTrigger, OpBoundTrigger {
    private static final int BONES = ItemId.BONES.id();
    private static final int GRACE = ClericWellSigil.STONE_GRACE.getInfusedItemId();
    private static final String WORSHIP_EXPLAINED = "semi_tutorial_worship_explained";
    private static final String DEPART = "Yes, I'm ready for the real adventure!";
    private static final String STAY = "I have a few more things to do";

    @Override
    public boolean blockTalkNpc(Player player, Npc npc) {
        int id = npc.getID();
        return SemiTutorialIsland.isOnIsland(player)
            && id >= NpcId.ISLAND_CURATOR.id() && id <= NpcId.KNIGHT_OF_ZAMORAK.id();
    }

    @Override
    public void onTalkNpc(Player player, Npc npc) {
        switch (NpcId.getById(npc.getID())) {
            case ISLAND_CURATOR:
                curator(player, npc);
                break;
            case WORSHIP_TUTOR:
                worshipTutor(player, npc);
                break;
            case KNIGHT_OF_SARADOMIN:
                npcsay(player, npc, "As a knight of Saradomin I would be remiss in my duty",
                    "If I did not herald mine god's name with tales of his strength and wisdom",
                    "Should you wish to use magic or protect yourself from melee",
                    "You will find Saradomin most fitting");
                break;
            case KNIGHT_OF_GUTHIX:
                npcsay(player, npc, "As a knight of Guthix I am in touch most deeply with my god",
                    "My god is one of the natural order, finding magic to be of the obscene",
                    "As such you'll find great protections to magic should you take refuge here",
                    "Likewise Guthix favors the hunter and your ranged proficiencies will be bolstered");
                break;
            case KNIGHT_OF_ZAMORAK:
                npcsay(player, npc, "As a knight of Zamorak I am confident my god values one thing above all else",
                    "If you're going to kill something, get up close and personal with it",
                    "If you aren't getting your hands dirty, then you're a coward",
                    "Zamorak makes your melee hits harder and protects you from cowardly ranged attacks");
                break;
            default:
                break;
        }
    }

    @Override
    public boolean blockOpBound(Player player, GameObject boundary, Integer click) {
        return SemiTutorialIsland.isOnIsland(player) && SemiTutorialIsland.isGate(boundary);
    }

    @Override
    public void onOpBound(Player player, GameObject boundary, Integer click) {
        if (SemiTutorialIsland.introduced(player)) {
            doDoor(boundary, player, BoundaryId.DOORFRAME_UNUSED.id());
            return;
        }
        Npc curator = player.getWorld().getNpc(NpcId.ISLAND_CURATOR.id(), 107, 109, 935, 937);
        if (curator != null) curator(player, curator);
    }

    private void curator(Player player, Npc npc) {
        int reply;
        if (!SemiTutorialIsland.introduced(player)) {
            npcsay(player, npc, "Welcome to Semi-Tutorial Island",
                "Here you will learn about several mechanics unique to Runescape SMED",
                "The tutorial is open for you to tackle any way you'd like",
                "Just talk to the NPCs around the island, complete quests, and earn rewards",
                "Once you're satisfied you've learned all you can",
                "Or you just want to skip the tutorial",
                "Just return to me and I'll send you on your way to Lumbridge",
                "On that note, you're free to head through the door and get started");
            SemiTutorialIsland.introduce(player);
            reply = multi(player, npc, "Got it, tutorials, free stuff, I'm on it",
                "I'm not a fan of tutorials, send me to Lumbridge");
        } else {
            npcsay(player, npc, "You're back! Does that mean you're ready to go?");
            reply = multi(player, npc, "No, not yet", "I'm ready to head to Lumbridge");
        }
        if (reply != 1) return;

        if (stage(player) >= PRAYER_PRACTICE) {
            npcsay(player, npc, "Ready to head to Lumbridge?");
            reply = multi(player, npc, DEPART, STAY);
            if (reply == 1) npcsay(player, npc, "Come back when you're ready");
        } else {
            npcsay(player, npc, "If you haven't finished everything there is to do here",
                "You will forfeit all the rewards you haven't received yet",
                "Are you absolutely sure you're ready?");
            while ((reply = multi(player, npc, DEPART, "Are those rewards super important?", STAY)) == 1) {
                npcsay(player, npc, "Not at all, but they'll help you get started", "So what do you say?");
            }
            if (reply == 2) npcsay(player, npc, "Come back when you're ready");
        }
        if (reply == 0) {
            npcsay(player, npc, "Good luck adventurer");
            SemiTutorialIsland.leave(player);
        }
    }

    private void worshipTutor(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) {
            npcsay(player, npc, "I teach Worship and Blessing to new adventurers on the island.");
            return;
        }

        Inventory inventory = player.getCarriedItems().getInventory();
        switch (stage(player)) {
            case 0:
                startDevotion(player, npc);
                break;
            case DEVOTION_BONES:
            case DEMONSTRATION_BONE:
                continueDevotion(player, npc, inventory);
                break;
            case DEMONSTRATION_DONE:
                finishDevotion(player, npc);
                break;
            case DEVOTION_REWARDED:
                npcsay(player, npc, "So you're interested in cleric spells",
                    "Cleric spells help nearby allies or weaken nearby enemies",
                    "Buffs and healing affect party members around you",
                    "They never target you",
                    "Cleric spells use sigils to cast",
                    "They're like runes, but you make them differently",
                    "Let's learn how to make a god sigil",
                    "North of here is a cave with some rocks and a pickaxe",
                    "Mine a piece of stone, then come back and see me");
                setStage(player, MINING);
                break;
            case MINING:
                if (inventory.countId(ItemId.RUNE_STONE.id()) == 0) {
                    npcsay(player, npc, "Bring me a piece of stone from the rocks in the cave.");
                    return;
                }
                npcsay(player, npc, "Now that you have some stone, grab the chisel from the table behind me",
                    "Use the chisel on the stone to see the designs you can carve",
                    "Carve a sigil for any one of the three gods",
                    "Let me know when you're done");
                setStage(player, CARVING);
                break;
            case CARVING:
                boolean carved = ClericSigilProductionCatalog.getUnblessedIdentities(ClericSigilMaterial.STONE)
                    .stream().anyMatch(sigil -> inventory.countId(sigil.getItemId()) > 0);
                if (!carved) {
                    npcsay(player, npc, "Use a chisel on stone and choose a god sigil to carve.");
                    return;
                }
                npcsay(player, npc, "Good, now use one of the carved sigils on its matching god altar",
                    "All matching carved sigils in your inventory will be imbued",
                    "Return to me when you're done");
                setStage(player, BLESSING);
                break;
            case BLESSING:
                npcsay(player, npc, "Use your carved god sigil on its matching altar to imbue it.");
                break;
            case SIGILS_BLESSED:
                finishBlessing(player, npc);
                break;
            case PRAYER_PRACTICE:
                prayerPractice(player, npc);
                break;
            case DONE:
                tradeRatTails(player, npc, inventory);
                break;
            default:
                break;
        }
    }

    private void startDevotion(Player player, Npc npc) {
        if (!player.getCache().hasKey(WORSHIP_EXPLAINED)) {
            npcsay(player, npc, "Where has prayer gone and what is worship?",
                "That's what I'll be helping you learn today",
                "Prayer isn't gone, it simply got too big and complex, and became worship",
                "Worship is now three different prayer sets, one for each god",
                "An entire set of cleric spells",
                "And an all new devotion mechanic, that governs how each god feels towards you",
                "We'll get into how all that works, but first, you need to select a god to worship",
                "Speak with each of the godly knights over next to the altars to learn about each god",
                "Choose a god that fits best with your play style",
                "Don't worry about making the wrong choice",
                "You can switch at any point by worshipping at another god's altar");
            player.getCache().store(WORSHIP_EXPLAINED, true);
            if (SemiTutorialIsland.awaitingAlignment(player)) return;
        }
        if (SemiTutorialIsland.awaitingAlignment(player)) {
            npcsay(player, npc, "Worship at an altar to choose a god, then come back and see me.");
            return;
        }
        npcsay(player, npc, "Now that you are worshipping a god, I've got a present for you",
            "10 piles of bones!", "Bury them all and then talk to me again after");
        grant(player, BONES, 10, DEVOTION_BONES);
    }

    private void continueDevotion(Player player, Npc npc, Inventory inventory) {
        if (inventory.countId(BONES) > 0) {
            npcsay(player, npc, "Finish burying the bones in your inventory, then come back.");
            return;
        }
        if (SemiTutorialIsland.hasDroppedBones(player)) {
            npcsay(player, npc, "You still have bones on the ground. Pick them up and bury them first.");
            return;
        }
        if (player.getBank().countId(BONES) > 0) {
            npcsay(player, npc, "You still have bones in your bank. Bury those before asking for more.");
            return;
        }
        if (Devotion.getCurrentDevotionLevel(player) < 1) {
            int missing = SemiTutorialIsland.bonesUntilDevotion(player);
            if (missing == 0) {
                npcsay(player, npc, "You've already received bones for this god.",
                    "Raise your devotion or worship a different god to carry on.");
                return;
            }
            npcsay(player, npc, "Looks like you switched gods again mid tutorial, that's fine, you just might need a few more bones.");
            grant(player, BONES, missing, DEVOTION_BONES);
            return;
        }
        npcsay(player, npc, "Did you see the green message? You gained a devotion point",
            "You'll gain a devotion point every 10 bones you bury",
            "But what does that do? Well, here is another pile of bones",
            "Bury them and pay attention to your XP, then talk to me again");
        grant(player, BONES, 1, DEMONSTRATION_BONE);
    }

    private void finishDevotion(Player player, Npc npc) {
        npcsay(player, npc, "Did you notice? You gained additional XP",
            "Each point of devotion gives you 10% more Worship XP from offerings",
            "Devotion ranges from -1000 to 1000, so it can add up quite substantially",
            "Devotion is remembered for each god individually",
            "There are other ways to gain and lose devotion",
            "Check the skill guide for more info on devotion",
            "Talk to me again if you want to learn about cleric spells");
        if (grant(player, BONES, 9, DEVOTION_REWARDED)) {
            QuestCompletionPresentation.showTutorialReward(player, "Learning Devotion", BONES, 9);
        }
    }

    private void finishBlessing(Player player, Npc npc) {
        npcsay(player, npc, "Congrats, what you just performed is a blessing",
            "Blessing is a secondary skill to worship",
            "You can make sigils but also god aligned equipment with it",
            "Here are some imbued stone Grace sigils",
            "Pair one with a god sigil you just made to cast that god's first buff",
            "Buffs only affect nearby party members. They never target you");
        if (!grant(player, GRACE, 50, PRAYER_PRACTICE)) return;
        if (QuestCompletionPresentation.showTutorialReward(player, "Cleric and Blessing", GRACE, 50)) {
            int remaining = Math.max(1, 120000 / player.getConfig().GAME_TICK);
            while (remaining-- > 0 && !SemiTutorialIsland.takeRewardAcknowledgement(player)) {
                delay();
            }
            if (remaining < 0) return;
        }
        prayerPractice(player, npc);
    }

    private void prayerPractice(Player player, Npc npc) {
        npcsay(player, npc, "The last thing I can teach you is about the new way prayer points work.",
            "Prayers don't drain points anymore.",
            "There's no level requirement to turn them on.",
            "Turning a prayer on reserves points for as long as it's active.",
            "Turn it off and you get those points back right away.",
            "You can keep several prayers on as long as you have enough free points.",
            "Some special prayers still need the right equipment.",
            "Here, I'll give you 100 extra prayer points for five minutes.",
            "Try stacking prayers to see how their benefits work together.");
        SemiTutorialIsland.startPrayerPractice(player);
    }

    private void tradeRatTails(Player player, Npc npc, Inventory inventory) {
        npcsay(player, npc, "I don't have any more to teach you", "But I'll trade you rat tails for bones");
        if (multi(player, npc, "Take em all", "Not my precious rat tails!") != 0) return;
        int id = ItemId.TUTORIAL_RATS_TAIL.id();
        int count = inventory.countId(id);
        if (count == 0) {
            npcsay(player, npc, "You don't have any rat tails to trade.");
            return;
        }
        Inventory staged = inventory.copyForTransaction();
        if (staged.remove(new Item(id, count), false) == -1 || !staged.canHold(BONES, count)
            || !staged.add(new Item(BONES, count), false)) {
            player.message("Make room in your inventory for " + count + " bones.");
            return;
        }
        inventory.publishTransaction(staged);
        ActionSender.sendInventory(player);
    }

    private boolean grant(Player player, int itemId, int amount, int nextStage) {
        if (!SemiTutorialIsland.active(player)) return false;
        Inventory inventory = player.getCarriedItems().getInventory();
        if (!inventory.canHold(itemId, amount)) {
            player.message("Make some room in your inventory, then talk to the Worship Tutor again.");
            return false;
        }
        if (!inventory.add(new Item(itemId, amount), true)) return false;
        setStage(player, nextStage);
        return true;
    }
}
