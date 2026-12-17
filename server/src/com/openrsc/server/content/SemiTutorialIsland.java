package com.openrsc.server.content;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.PrayerCatalog;
import com.openrsc.server.model.world.World;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.model.world.coordinate.WorldRegionWindow;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.external.GameObjectLoc;
import com.openrsc.server.io.NativeLayeredGroundItemPlacement;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.world.region.RegionManager;
import java.util.List;

public final class SemiTutorialIsland {
    public static final int DEVOTION_BONES = 1;
    public static final int DEMONSTRATION_BONE = 2;
    public static final int DEMONSTRATION_DONE = 3;
    public static final int DEVOTION_REWARDED = 4;
    public static final int MINING = 5;
    public static final int CARVING = 6;
    public static final int BLESSING = 7;
    public static final int SIGILS_BLESSED = 8;
    public static final int PRAYER_PRACTICE = 9;
    public static final int DONE = 10;

    private static final String STARTED = "semi_tutorial_started";
    private static final String LEFT = "semi_tutorial_left";
    private static final String INTRODUCED = "semi_tutorial_introduced";
    private static final String LESSON = "semi_tutorial_worship";
    private static final String BOOST_UNTIL = "semi_tutorial_prayer_until";
    private static final String SUMMONED_SPIDER = "semi_tut_summoned_spider";
    private static final int PRACTICE_POINTS = 100;
    private static final long PRACTICE_MILLIS = 5 * 60 * 1000L;
    private static final WorldLocation GATE = location(106, 937, 0);
    private static final WorldLocation DOCK = location(108, 923, 0);

    private SemiTutorialIsland() { }

    private static WorldLocation location(int x, int y, int level) {
        return WorldLocation.global(new WorldCoordinate(x, y, level));
    }

    public static boolean contains(WorldLocation location) {
        WorldCoordinate point = location.getCoordinate();
        if (!location.getWorldSpace().equals(DOCK.getWorldSpace())) return false;
        if (point.getLevel() == -1) {
            return point.getX() >= 61 && point.getX() <= 95 && point.getY() >= 958 && point.getY() <= 992;
        }
        return point.getLevel() == 0 && point.getX() >= 0 && point.getX() <= 195
            && point.getY() >= 921 && point.getY() <= 1007;
    }

    public static boolean isOnIsland(Player player) {
        return player != null && player.getConfig().WANT_MYWORLD && contains(player.getWorldLocation())
            && (hasStarted(player) || mapReady(player.getWorld()));
    }

    public static boolean isGate(GameObject boundary) {
        return boundary.getID() == 115 && boundary.getDirection() == 0 && GATE.equals(boundary.getWorldLocation());
    }

    public static boolean hasStarted(Player player) {
        return player.getCache().hasKey(STARTED);
    }

    public static boolean active(Player player) {
        return hasStarted(player) && !player.getCache().hasKey(LEFT) && isOnIsland(player);
    }

    private static boolean mapReady(World world) {
        return world.getRegionManager().hasNativeLayeredTerrain(DOCK)
            && world.getNpc(NpcId.ISLAND_CURATOR.id(), 107, 109, 935, 937) != null
            && world.getNpc(NpcId.WORSHIP_TUTOR.id(), 91, 93, 947, 949) != null;
    }

    public static final WorldLocation FISHING_SPOT = location(109, 925, 0);

    /** Additional lessons for the existing island, without rewriting the authored map. */
    public static void populateLessons(World world) {
        if (!world.getServer().getConfig().WANT_MYWORLD || !mapReady(world)) return;
        populateMageTutor(world);
        if (world.getNpc(NpcId.FISHING_TUTOR.id(), 0, 195, 921, 1007) == null)
            world.registerNpc(new Npc(world, NpcId.FISHING_TUTOR.id(), location(106, 941, 0), 1));
        if (world.getNpc(NpcId.HARVESTING_TUTOR.id(), 0, 195, 921, 1007) == null)
            world.registerNpc(new Npc(world, NpcId.HARVESTING_TUTOR.id(), location(116, 971, 0), 1));
        if (world.getNpc(NpcId.SLAYER_TUTOR.id(), 0, 195, 921, 1007) == null)
            world.registerNpc(new Npc(world, NpcId.SLAYER_TUTOR.id(), location(84, 978, 0), 1));
        tool(world, ItemId.FISHING_ROD, 108, 925);
        tool(world, ItemId.SHEARS, 116, 972);
        tool(world, ItemId.TIN_AXE, 113, 971);
        tool(world, ItemId.KNIFE, 114, 971);
        RegionManager regions = world.getRegionManager();
        if (regions.findNativeLayeredScenery(FISHING_SPOT) == null) {
            WorldCoordinate pos = FISHING_SPOT.getCoordinate();
            GameObject spot = new GameObject(world, new GameObjectLoc(192, pos.getX(), pos.getY(), 0, 0));
            spot.setInitialWorldLocation(FISHING_SPOT);
            regions.markNativeLayeredPlacement(spot, "island.dock.fishing", RegionManager.NATIVE_LAYERED_SCENERY_KIND);
            world.registerGameObject(spot);
        }
    }

    private static void tool(World world, ItemId item, int x, int y) {
        WorldLocation tile = location(x,y,0);
        for (GroundItem nearby : world.getRegionManager().snapshotGroundItems(WorldRegionWindow.around(tile,0))) {
            if (tile.equals(nearby.getWorldLocation())) return;
        }
        world.registerNativeLayeredGroundItem(NativeLayeredGroundItemPlacement.authored(
            "island.tool." + item.id(), item.id(), tile, 1, 10));
    }

    /** Supplement the shipped workshop until a map author places the tutor explicitly. */
    private static void populateMageTutor(World world) {
        if (!world.getServer().getConfig().WANT_MYWORLD || !mapReady(world)
            || world.getNpc(NpcId.MELEE_TUTOR.id(), 111, 113, 964, 966) == null
            || world.getNpc(NpcId.RANGED_TUTOR.id(), 115, 117, 966, 968) == null
            || world.getNpc(NpcId.MAGE_TUTOR.id(), 0, 195, 921, 1007) != null) return;
        world.registerNpc(new Npc(
            world, NpcId.MAGE_TUTOR.id(), location(115, 964, 0), 1));
    }

    public static void placeFirstLogin(Player player, Point fallback) {
        if (player.getConfig().WANT_MYWORLD && player.isUsingCustomClient() && mapReady(player.getWorld())) {
            player.getCache().store(STARTED, true);
            player.setInitialLayeredLocation(DOCK);
            player.face(player.getX(), player.getY() - 1);
        } else {
            player.setInitialLocation(fallback);
        }
    }

    public static boolean isFirstDockArrival(Player player) {
        return player.getLastLogin() == 0L && DOCK.equals(player.getWorldLocation()) && active(player);
    }

    public static boolean awaitingAlignment(Player player) {
        return hasStarted(player) && !player.getCache().hasKey("myworld_prayer_book");
    }

    public static boolean introduced(Player player) {
        return player.getCache().hasKey(INTRODUCED);
    }

    public static void introduce(Player player) {
        player.getCache().store(INTRODUCED, true);
    }

    public static int stage(Player player) {
        return player.getCache().hasKey(LESSON) ? player.getCache().getInt(LESSON) : 0;
    }

    public static void setStage(Player player, int stage) {
        player.getCache().store(LESSON, stage);
    }

    public static void leave(Player player) {
        if (hasStarted(player)) player.getCache().store(LEFT, true);
        IslandSlayerTask.abandon(player);
        updatePrayerPractice(player);
        player.teleport(120, 648, 0, false);
    }

    public static boolean hasDroppedBones(Player player) {
        for (int level = -1; level <= 0; level++) {
            WorldRegionWindow window = WorldRegionWindow.around(location(98, 965, level), 98);
            for (GroundItem item : player.getWorld().getRegionManager().snapshotGroundItems(window)) {
                if (item.getID() == ItemId.BONES.id() && !item.getNoted() && !item.isRemoved()
                    && item.getOwnerUsernameHash() == player.getUsernameHash() && contains(item.getWorldLocation())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String offeringHighWaterKey(PrayerCatalog.GodLine god) {
        return "semi_tutorial_offerings_" + god.name();
    }

    public static int bonesUntilDevotion(Player player) {
        PrayerCatalog.GodLine god = player.getPrayerBook();
        int units = Devotion.getHalfOfferingUnits(player, god);
        String key = offeringHighWaterKey(god);
        int highWater = player.getCache().hasKey(key) ? player.getCache().getInt(key) : 0;
        return (Math.max(0, 20 - Math.max(units, highWater)) + 1) / 2;
    }

    public static void onBurial(Player player, int itemId, int devotionBonusXp) {
        if (itemId != ItemId.BONES.id() || !active(player)) return;
        int stage = stage(player);
        if (stage != DEVOTION_BONES && stage != DEMONSTRATION_BONE) return;
        PrayerCatalog.GodLine god = player.getPrayerBook();
        int units = Devotion.getHalfOfferingUnits(player, god);
        String key = offeringHighWaterKey(god);
        int highWater = player.getCache().hasKey(key) ? player.getCache().getInt(key) : 0;
        if (units > highWater) player.getCache().store(key, Math.min(20, units));
        if (stage == DEMONSTRATION_BONE && devotionBonusXp > 0) setStage(player, DEMONSTRATION_DONE);
    }

    public static void onBlessing(Player player, boolean stoneSigil) {
        int stage = stage(player);
        if (stoneSigil && active(player) && stage >= CARVING && stage <= BLESSING) {
            setStage(player, SIGILS_BLESSED);
        }
    }

    public static void onBroodlingSpiderSummoned(Player player) {
        if (active(player) && !summonedSpider(player)) player.getCache().store(SUMMONED_SPIDER, true);
    }

    public static boolean summonedSpider(Player player) {
        return player.getCache().hasKey(SUMMONED_SPIDER);
    }

    public static void startPrayerPractice(Player player) {
        if (!active(player) || stage(player) != PRAYER_PRACTICE) return;
        setStage(player, DONE);
        player.getCache().store(BOOST_UNTIL, System.currentTimeMillis() + PRACTICE_MILLIS);
        ActionSender.sendDerivedEquipmentStats(player);
        ActionSender.sendActivePotionEffects(player);
    }

    public static int prayerBonus(Player player) {
        return remainingPracticeMillis(player) > 0 ? PRACTICE_POINTS : 0;
    }

    private static long remainingPracticeMillis(Player player) {
        if (!player.getCache().hasKey(BOOST_UNTIL) || !active(player)) return 0;
        return Math.max(0, player.getCache().getLong(BOOST_UNTIL) - System.currentTimeMillis());
    }

    public static void appendPrayerPracticeStatus(Player player, List<ActiveStatusEntry> statuses) {
        long remaining = remainingPracticeMillis(player);
        if (remaining > 0) {
            // The item icon is the fallback for clients without the Prayer toolbar artwork.
            statuses.add(ActiveStatusEntry.item("tutorial:prayer_practice",
                ItemId.HOLY_SYMBOL_OF_SARADOMIN.id(), (int) ((remaining + 999) / 1000)));
        }
    }

    public static void updatePrayerPractice(Player player) {
        if (!player.getCache().hasKey(BOOST_UNTIL) || prayerBonus(player) > 0) return;
        player.getCache().remove(BOOST_UNTIL);
        player.getPrayers().deactivateOverflowingPrayers();
        ActionSender.sendDerivedEquipmentStats(player);
        ActionSender.sendActivePotionEffects(player);
    }

    public static boolean respawn(Player player, boolean bubble) {
        if (!active(player)) return false;
        player.teleportLayered(DOCK, bubble);
        return true;
    }
}
