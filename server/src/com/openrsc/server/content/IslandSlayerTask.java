package com.openrsc.server.content;

import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerData;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerState;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldLocation;

/** One repeatable local assignment. Mainland tasks and Curator rewards are independent. */
public final class IslandSlayerTask {
    private static final String KILLS = "semi_tut_slayer_kills";
    public static final int NONE = -1;
    public static final int REQUIRED = 10;

    private IslandSlayerTask() { }

    public static boolean isMine(WorldLocation tile) {
        return tile.getCoordinate().getLevel() == -1 && SemiTutorialIsland.contains(tile);
    }

    public static int progress(Player player) {
        Object saved = player.getCache().getCacheMap().get(KILLS);
        // A damaged local counter must never interrupt the NPC's death or grant a coin.
        if (!(saved instanceof Integer)) return NONE;
        int kills = (Integer) saved;
        return kills >= 0 && kills <= REQUIRED ? kills : NONE;
    }

    public static boolean accept(Player player) {
        synchronized (player) {
            if (!SemiTutorialIsland.active(player) || progress(player) != NONE) return false;
            player.getCache().store(KILLS, 0);
            return true;
        }
    }

    public static boolean needsKills(Player player) {
        int kills = progress(player);
        return kills >= 0 && kills < REQUIRED && SemiTutorialIsland.active(player)
            && isMine(player.getWorldLocation());
    }

    /** Called once for the winner selected by the normal Slayer contribution rules. */
    public static void creditKill(Player player) {
        int count;
        synchronized (player) {
            if (!needsKills(player)) return;
            count = progress(player) + 1;
            player.getCache().store(KILLS, count);
        }
        player.message(count == REQUIRED
            ? "All 10 rats slain! Return to the Slayer Tutor by the ladder."
            : "Slayer task (" + count + "/" + REQUIRED + ") Sickly Half Dead Rats.");
    }

    public static boolean claim(Player player) {
        // A save must see the coin and the cleared assignment together.
        synchronized (player.getEconomicStateLock()) {
            synchronized (player) {
                if (!SemiTutorialIsland.active(player) || progress(player) != REQUIRED) return false;
                MonsterSlayerData data = player.getWorld().getMonsterSlayerData();
                try {
                    if (data == null || !MonsterSlayerState.awardIslandCoin(player.getCache(), data)) return false;
                } catch (IllegalArgumentException invalidRecord) {
                    // Keep the completed task claimable if the player's Slayer record needs repair.
                    return false;
                }
                player.getCache().remove(KILLS);
                return true;
            }
        }
    }

    static void abandon(Player player) {
        synchronized (player) {
            player.getCache().remove(KILLS);
        }
    }
}
