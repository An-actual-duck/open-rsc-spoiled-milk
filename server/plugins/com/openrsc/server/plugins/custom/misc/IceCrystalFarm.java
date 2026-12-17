package com.openrsc.server.plugins.custom.misc;

import com.openrsc.server.constants.BoundaryId;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.plugins.triggers.OpBoundTrigger;
import com.openrsc.server.plugins.triggers.OpLocTrigger;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;

import static com.openrsc.server.plugins.Functions.doDoor;
import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

/** Private farm admission is independent of the forester's toll and bank chest. */
public final class IceCrystalFarm implements TalkNpcTrigger, OpBoundTrigger, OpLocTrigger {
    private static final int WOODCUTTING = 90;
    private static final int PRICE = 1_000_000;
    private static final String PASS = "ice_crystal_farm_paid";
    private static final WorldLocation DOOR = at(446, 0);
    private static final WorldLocation DOWN = at(443, 0);
    private static final WorldLocation UP_TO_FARM = at(427, -1);

    private static WorldLocation at(int y, int level) {
        return WorldLocation.global(new WorldCoordinate(571, y, level));
    }

    private static boolean qualified(Player player) {
        return player.getSkills().getMaxStat(Skill.WOODCUTTING.id()) >= WOODCUTTING;
    }

    private static boolean admitted(Player player) {
        return qualified(player) && player.getCache().hasKey(PASS);
    }

    @Override
    public boolean blockTalkNpc(Player player, Npc npc) {
        return npc.getID() == NpcId.WOODCUTTER_ELITIST.id();
    }

    @Override
    public void onTalkNpc(Player player, Npc npc) {
        if (admitted(player)) {
            npcsay(player, npc, "I remember you. You've paid your million.", "Go right in.");
        } else {
            offer(player, npc);
        }
    }

    private static boolean offer(Player player, Npc npc) {
        npcsay(player, npc, "This is Mr. McGrubor's private Ice Crystal Tree farm.",
            "He doesn't share it with just anyone.",
            "You have to be a particularly skilled woodcutter.",
            "Level " + WOODCUTTING + " Woodcutting, at least.");
        if (!qualified(player)) return false;
        if (admitted(player)) return true;
        npcsay(player, npc, "Oh, and, uh... just one more thing.",
            "A one-time fee of a million coins.");
        if (multi(player, npc, "Pay 1,000,000 coins for permanent farm access", "Maybe another time") != 0)
            return false;

        // Keep the charge and its permanent receipt in the same player save.
        synchronized (player.getEconomicStateLock()) {
            if (!qualified(player)) return false;
            if (admitted(player)) return true;
            if (player.getCarriedItems().remove(new Item(ItemId.COINS.id(), PRICE)) != -1) {
                player.getCache().store(PASS, true);
            }
        }
        if (!admitted(player)) {
            npcsay(player, npc, "You're a bit short. Bring me a million coins.");
            return false;
        }
        npcsay(player, npc, "Pleasure doing business with you.", "You can come and go as you please.");
        return true;
    }

    @Override
    public boolean blockOpBound(Player player, GameObject door, Integer click) {
        return player.getConfig().WANT_MYWORLD && door.getID() == BoundaryId.DOOR.id()
            && door.getDirection() == 0 && DOOR.equals(door.getWorldLocation());
    }

    @Override
    public void onOpBound(Player player, GameObject door, Integer click) {
        if (player.getY() >= 446 && !admitted(player)) {
            Npc npc = player.getWorld().getNpc(NpcId.WOODCUTTER_ELITIST.id(), 569, 573, 446, 448);
            if (npc == null) {
                player.message("Speak to the Woodcutter Elitist to arrange entry.");
                return;
            }
            if (!offer(player, npc) || !admitted(player)) return;
        }
        doDoor(door, player, BoundaryId.DOORFRAME_UNUSED.id());
    }

    @Override
    public boolean blockOpLoc(Player player, GameObject ladder, String command) {
        // Only intercept unauthorized inbound travel. Both return ladders stay usable.
        if (!player.getConfig().WANT_MYWORLD) return false;
        boolean inbound = (ladder.getID() == SceneryId.LADDER_GENERIC_DOWN.id() && DOWN.equals(ladder.getWorldLocation()))
            || (ladder.getID() == SceneryId.LADDER_GENERIC_UP.id() && UP_TO_FARM.equals(ladder.getWorldLocation()));
        return inbound && !admitted(player);
    }

    @Override
    public void onOpLoc(Player player, GameObject ladder, String command) {
        player.message("You need level " + WOODCUTTING + " Woodcutting and permission from the Woodcutter Elitist.");
    }
}
