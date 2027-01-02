package com.openrsc.server.io;

import com.openrsc.server.Server;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.event.rsc.PluginTask;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.net.rsc.ClientLimitations;
import com.openrsc.server.plugins.custom.myworld.misc.AncientTree;
import com.openrsc.server.util.rsc.DataConversions;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/** Offline only. Run in a fresh tests/myworld/prepare-cleric-well-fixture.py directory. */
public final class AncientTreeIntegrationTest {
    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
    }

    private static WorldLocation at(int x, int y) {
        return WorldLocation.global(new WorldCoordinate(x, y, 0));
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Server server = new Server("myworld.conf");
        Field tasks = PluginTask.class.getDeclaredField("tasksMap");
        tasks.setAccessible(true);
        Map<String, PluginTask> contexts = (Map<String, PluginTask>) tasks.get(null);
        String thread = Thread.currentThread().getName();
        try {
            server.getConfig().WANT_THREADING__BREAK_PID_PRIORITY = false;
            server.getEntityHandler().load();
            server.getWorld().getRegionManager().preflightNativeLayeredPlacements();
            server.getWorld().getRegionManager().populateNativeLayeredPlacements();
            Player player = new Player(server.getWorld(), DataConversions.usernameToHash("treevisitor"));
            player.setClientVersion(server.getConfig().CLIENT_VERSION);
            player.setClientLimitations(ClientLimitations.forVersion(server.getConfig().CLIENT_VERSION));
            player.setInitialLayeredLocation(at(451, 453));
            server.getWorld().getPlayers().add(player);
            player.updateRegion();
            player.setBusy(false);
            player.setLoggedIn(true);
            contexts.put(thread, new PluginTask(server.getWorld(), player, "OpLoc", new Object[0]) {
                public int action() { return 0; }
                public synchronized void pause(int ticks) {
                    Npc n = server.getWorld().getNpcById(NpcId.TANUKI.id());
                    check(n != null && !n.getDef().isAttackable(), "Missing peaceful Tanuki");
                    check(n.getX() < 451 || n.getX() > 452 || n.getY() < 451 || n.getY() > 452,
                        "Tanuki inside the trunk");
                    check(Math.abs(player.getX() - n.getX()) + Math.abs(player.getY() - n.getY()) == 1,
                        "Tanuki must stand beside visitor");
                }
            });
            int id = SceneryId.ANCIENT_TREE.id();
            GameObject tree = new GameObject(server.getWorld(), Point.location(451, 451), id, 0, 0);
            server.getWorld().registerGameObject(tree);
            check(id == 1441 && tree.getGameObjectDef().getWidth() == 2
                && tree.getGameObjectDef().getHeight() == 2
                && tree.getGameObjectDef().getName().equals("Ancient Tree"), "Invalid tree");
            check(server.getEntityHandler().getObjectWoodcuttingDef(id) == null, "Fellable tree");
            AncientTree handler = new AncientTree();
            check(!handler.blockOpLoc(player, tree, "examine") && handler.blockOpLoc(player, tree, "chop"),
                "Incorrect action");
            String key = "tanuki_tree_introduction";
            for (int[] pos : new int[][]{{451,453}, {452,453}, {451,450}, {452,450},
                    {450,451}, {450,452}, {453,451}, {453,452}}) {
                player.teleportLayered(at(pos[0], pos[1]), false);
                player.getCache().remove(key);
                handler.onOpLoc(player, tree, "chop");
                check(player.getCache().hasKey(key), "Missing intro");
                Npc visitor = server.getWorld().getNpcById(NpcId.TANUKI.id());
                check(visitor != null && visitor.isUnregistering(), "Tanuki did not leave");
                server.getWorld().unregisterNpc(visitor);
                handler.onOpLoc(player, tree, "chop");
                check(server.getWorld().getNpcs().size() == 0, "Second Tanuki");
            }
            System.out.println("PASS Ancient Tree encounter on eight approaches");
        } finally {
            contexts.remove(thread);
            for (GameTickEvent event : new ArrayList<>(server.getGameEventHandler().getEvents())) event.stop();
            server.getGameEventHandler().cleanupEvents();
            server.getWorld().getPlayers().clear();
            server.getEntityHandler().unload();
            for (String name : new String[]{"sqlLoggingThreadPool", "sqlThreadPool", "onlineMonitorThreadPool"}) {
                Field field = Server.class.getDeclaredField(name);
                field.setAccessible(true);
                ((ExecutorService) field.get(server)).shutdownNow();
            }
            Server.serversList.remove(server.getName(), server);
        }
    }
}
