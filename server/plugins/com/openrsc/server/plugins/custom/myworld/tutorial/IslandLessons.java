package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.constants.BoundaryId;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.Devotion;
import com.openrsc.server.content.IslandSlayerTask;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.content.cleric.ClericSigilProductionCatalog;
import com.openrsc.server.content.cleric.ClericSigilMaterial;
import com.openrsc.server.content.cleric.ClericWellSigil;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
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
            && ((id >= NpcId.ISLAND_CURATOR.id() && id <= NpcId.ENCHANTING_TUTOR.id())
                || id == NpcId.MAGE_TUTOR.id() || id == NpcId.FISHING_TUTOR.id()
                || id == NpcId.HARVESTING_TUTOR.id() || id == NpcId.SLAYER_TUTOR.id());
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
            case HIDE_TRADER:
                WorkshopLessons.leatherArmorTutor(player, npc);
                break;
            case MELEE_TUTOR:
                WorkshopLessons.meleeTutor(player, npc);
                break;
            case RANGED_TUTOR:
                WorkshopLessons.rangedTutor(player, npc);
                break;
            case FISHING_TUTOR:
                GatheringLessons.FISHING.teach(player,npc);
                break;
            case HARVESTING_TUTOR:
                GatheringLessons.HARVESTING.teach(player,npc);
                break;
            case SLAYER_TUTOR:
                SlayerLesson.teach(player, npc);
                break;
            case MAGE_TUTOR:
                WorkshopLessons.mageTutor(player, npc);
                break;
            case ENCHANTING_TUTOR:
                WorkshopLessons.enchantingTutor(player, npc);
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

        if (IslandSlayerTask.progress(player) == IslandSlayerTask.REQUIRED) {
            npcsay(player, npc, "The Slayer Tutor still owes you a Fledgling coin.",
                "If you leave now, you won't be able to collect it.");
        }
        if (IslandRewards.allClaimed(player)) {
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
                npcsay(player, npc, "Cleric spells use sigils, a bit like runes.",
                    "Debuffs weaken enemies. Buffs and heals help nearby party members.",
                    "Your own buffs and heals won't target you.");
                if (inventory.hasCatalogID(ItemId.RUNE_STONE.id(), false)) {
                    teachCarving(player, npc);
                } else {
                    npcsay(player, npc, "There's a pickaxe in the cave to the south.",
                        "Mine a piece of stone and bring it back.");
                    setStage(player, MINING);
                }
                break;
            case MINING:
                if (!inventory.hasCatalogID(ItemId.RUNE_STONE.id(), false)) {
                    npcsay(player, npc, "Bring me a piece of stone from the rocks in the cave.");
                    return;
                }
                teachCarving(player, npc);
                break;
            case CARVING:
                boolean carved = ClericSigilProductionCatalog.getUnblessedIdentities(ClericSigilMaterial.STONE)
                    .stream().anyMatch(sigil -> inventory.countId(sigil.getItemId()) > 0);
                if (!carved) {
                    npcsay(player, npc, "Use a chisel on stone and choose a god sigil to carve.");
                    return;
                }
                npcsay(player, npc, "Use a carved sigil on its god's altar.",
                    "It'll imbue every matching sigil you're carrying.",
                    "Come back when you're done.");
                setStage(player, BLESSING);
                break;
            case BLESSING:
                npcsay(player, npc, "Use your carved god sigil on its matching altar to imbue it.");
                break;
            case SIGILS_BLESSED:
                finishBlessing(player, npc);
                break;
            case PRAYER_PRACTICE:
            case DONE:
                worshipQuestions(player, npc);
                break;
            default:
                break;
        }
    }

    private void teachCarving(Player player, Npc npc) {
        npcsay(player, npc, "Grab the chisel from the table behind me.",
            "Use it on your stone and carve a sigil for any god.",
            "Show me when you've carved one.");
        setStage(player, CARVING);
    }

    private void startDevotion(Player player, Npc npc) {
        if (SemiTutorialIsland.awaitingAlignment(player)) {
            if (!player.getCache().hasKey(WORSHIP_EXPLAINED)) {
                npcsay(player, npc, "Prayer has expanded into Worship.",
                    "Each god now has their own set of prayers.",
                    "Talk to each knight here to learn more.",
                    "Then pray at the altar of the god that sounds best to you.",
                    "You can always switch later.",
                    "Once you're satisfied, come back to me.");
                player.getCache().store(WORSHIP_EXPLAINED, true);
            } else {
                npcsay(player, npc, "Pray at an altar to choose a god, then come back.");
            }
            return;
        }
        if (grant(player, BONES, 10, DEVOTION_BONES)) {
            npcsay(player, npc, "Good choice. Here are ten bones.",
                "Bury them and watch for a green message. Then come see me.");
        }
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
            if (grant(player, BONES, missing, DEVOTION_BONES)) {
                npcsay(player, npc, "Switched gods? That's fine. Bury these to build devotion with this one.");
            }
            return;
        }
        if (grant(player, BONES, 1, DEMONSTRATION_BONE)) {
            npcsay(player, npc, "See that green message? Ten bones earn a devotion point.",
                "Here's one more. See how much XP it gives you.",
                "Come back after you bury it.");
        }
    }

    private void finishDevotion(Player player, Npc npc) {
        npcsay(player, npc, "See the difference? Devotion gives you more Worship XP from offerings.",
            "Each god tracks your devotion separately. The Worship guide has more.",
            "Come back if you'd like to learn Cleric spells.");
        setStage(player, DEVOTION_REWARDED);
    }

    private void finishBlessing(Player player, Npc npc) {
        if (!grant(player, GRACE, 50, PRAYER_PRACTICE)) return;
        npcsay(player, npc, "That's the basics of Blessing.",
            "Blessing costs devotion, so be careful.",
            "There are consequences for negative devotion.",
            "Cleric spells also require Grace or Blight sigils to cast.",
            "I have some Grace sigils for you.",
            "Try forming a party and using what you've learned.",
            "Any questions?");
        worshipQuestions(player, npc);
    }

    private void worshipQuestions(Player player, Npc npc) {
        while (SemiTutorialIsland.active(player)) {
            switch (multi(player, npc, "Any reward for these rat tails?",
                    "My prayer points aren't draining, how come?",
                    "Are there other ways to earn devotion?",
                    "Will switching gods erase my devotion?",
                    "Why didn't my Cleric buff affect me?",
                    "Are there any other uses for devotion?",
                    "That's all for now")) {
                case 0:
                    IslandRewards.BONES.offer(player, npc);
                    break;
                case 1:
                    npcsay(player, npc, "Prayers reserve points while they're on.",
                        "Turn one off and you get those points back right away.",
                        "You can keep several prayers on if you have enough points.",
                        "There's no level requirement, though some prayers still need the right gear.");
                    if (stage(player) == PRAYER_PRACTICE) {
                        int ready = multi(player, npc, "I'm ready to try prayers", "Maybe later");
                        if (ready < 0) return;
                        if (ready == 0) {
                            npcsay(player, npc, "Here, have 100 extra prayer points for five minutes.",
                                "Try keeping a few prayers on at once.");
                            SemiTutorialIsland.startPrayerPractice(player);
                            return;
                        }
                    }
                    break;
                case 2:
                    npcsay(player, npc, "Yes, each god has their own equipment.",
                        "Offer another god's equipment at your god's altar and it'll be destroyed.",
                        "It's a much faster way to raise devotion with your god.",
                        "But you'll lose a lot of devotion with the other god.");
                    break;
                case 3:
                    npcsay(player, npc, "Each god remembers your devotion separately.",
                        "Pray at another altar whenever you want to switch.");
                    break;
                case 4:
                    npcsay(player, npc, "Your buffs and heals reach nearby party members.",
                        "Try it with a teammate standing close.");
                    break;
                case 5:
                    npcsay(player, npc, "There are plenty of items you can bless.",
                        "Higher devotion also makes most blessed equipment stronger.",
                        "I've heard tales that the truly devoted may be granted an artifact from the god's own armory.");
                    break;
                default:
                    return;
            }
        }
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
