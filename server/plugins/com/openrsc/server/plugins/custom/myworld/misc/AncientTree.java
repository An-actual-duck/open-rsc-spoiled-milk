package com.openrsc.server.plugins.custom.myworld.misc;

import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.plugins.triggers.OpLocTrigger;

import static com.openrsc.server.plugins.Functions.*;

/** The first encounter is independent of the future village entry reward. */
public final class AncientTree implements OpLocTrigger {
    private static final String INTRO = "tanuki_tree_introduction";
    private static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    @Override
    public boolean blockOpLoc(Player player, GameObject tree, String command) {
        return tree.getID() == SceneryId.ANCIENT_TREE.id() && "chop".equalsIgnoreCase(command);
    }

    @Override
    public void onOpLoc(Player player, GameObject tree, String command) {
        if (player.getCache().hasKey(INTRO)) {
            player.message("I shouldn't chop this down");
            return;
        }

        Npc tanuki = emerge(player, tree);
        try {
            delay();
            npcsay(player, tanuki, "Stop! What are you thinking?", "Please don't cut down our home!");
            say(player, tanuki, "Your home? How do you get inside?");
            npcsay(player, tanuki, "There's a signal we use to let visitors in.");
            say(player, tanuki, "What signal?");
            npcsay(player, tanuki, "Well, put that axe away first!");
            player.getCache().store(INTRO, true);
        } finally {
            delnpc(tanuki, false);
        }
    }

    // Prefer the walkable tile beside the visitor closest to the roots.
    private static Npc emerge(Player player, GameObject tree) {
        int x = player.getX(), y = player.getY();
        Point[] bounds = tree.getObjectBoundary();
        int bestX = x, bestY = y, best = Integer.MAX_VALUE;
        for (int[] side : SIDES) {
            int nx = x + side[0], ny = y + side[1];
            int distance = Math.max(0, Math.max(bounds[0].getX() - nx, nx - bounds[1].getX()))
                + Math.max(0, Math.max(bounds[0].getY() - ny, ny - bounds[1].getY()));
            if (distance == 0) continue;
            if (distance < best && PathValidation.checkAdjacent(player, x, y, nx, ny)) {
                bestX = nx;
                bestY = ny;
                best = distance;
            }
        }
        return addnpc(player, NpcId.TANUKI.id(), bestX, bestY);
    }
}
