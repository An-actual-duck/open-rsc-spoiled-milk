package com.openrsc.server.io;

import com.openrsc.server.Server;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Quests;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.event.rsc.PluginTask;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Equipment;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassObstaclesMap2;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassObstaclesMap3;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.mechanism.UndergroundPassMechanismMap2;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.net.rsc.ClientLimitations;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.handlers.GameObjectAction;
import com.openrsc.server.net.rsc.struct.incoming.TargetObjectStruct;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.mechanism.UndergroundPassMechanismMap1;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassObstaclesMap1;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassPuzzle;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassOrbs;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassDungeonFloor;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.obstacles.UndergroundPassAgilityObstacles;
import com.openrsc.server.plugins.authentic.quests.members.undergroundpass.npcs.UndergroundPassKoftik;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.CollisionFlag;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/** Real exits, ropes, cage levers, planks and quest-route callbacks without network/accounts. */
public final class UndergroundPassLayerIntegrationTest {
    private static int checks;
    private static Runnable pauseCheck;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static WorldLocation at(int x, int y, int level) {
        return WorldLocation.global(new WorldCoordinate(x, y, level));
    }

    private static GameObject find(Server server, int x, int y, int level) {
        return server.getWorld().getRegionManager().findNativeLayeredScenery(at(x, y, level));
    }

    private static void stand(Player player, int x, int y) {
        player.teleport(x, y, -1, false);
        player.setBusy(false);
    }

    private static List<GameTickEvent> restorations(Server server) {
        List<GameTickEvent> result = new ArrayList<GameTickEvent>();
        for (GameTickEvent event : server.getGameEventHandler().getEvents()) {
            if (event.getDescriptor().equals("Delayed Spawn Object") && !event.shouldRemove()) result.add(event);
        }
        return result;
    }

    private static void restore(Server server, int millis) {
        List<GameTickEvent> pending = restorations(server);
        check(pending.size() == 1, "exactly one scenery restoration");
        long ticks = pending.get(0).getDelayTicks();
        check(ticks * server.getConfig().GAME_TICK >= millis
            && ticks * server.getConfig().GAME_TICK < millis + server.getConfig().GAME_TICK,
            "authentic restoration delay rounded to the next game tick");
        for (long i = 0; i < ticks; i++) {
            server.getGameEventHandler().processNonPlayerEvents();
            server.getGameEventHandler().cleanupEvents();
        }
        check(restorations(server).isEmpty(), "restoration event completes");
    }

    private static void ropes(Server server, Player player) {
        UndergroundPassMechanismMap1 ropes = new UndergroundPassMechanismMap1();
        UndergroundPassObstaclesMap1 ordinary = new UndergroundPassObstaclesMap1();
        Item rope = new Item(ItemId.ROPE.id());
        player.getCarriedItems().getInventory().add(rope);
        int[][] routes = {{681,603,677,603}, {679,603,682,604}, {697,603,695,603}};
        for (int[] route : routes) {
            stand(player, route[0], route[1] + 1);
            GameObject stalactite = find(server, route[0], route[1], -1);
            check(!ordinary.blockOpLoc(player, stalactite, "WalkTo"), "stalactite is not a normal climb-rock action");
            check(ropes.blockUseLoc(player, stalactite, rope), "rope owns the stalactite crossing");
            ropes.onUseLoc(player, stalactite, rope);
            check(player.getWorldLocation().equals(at(route[2], route[3], -1)),
                "rope crosses at native signed level for stalactite " + stalactite.getID());
        }
        check(player.getCarriedItems().hasCatalogID(ItemId.ROPE.id()), "rope remains reusable as before");
        System.out.println("PASS Underground Pass rope crossings, including reported stalactite (681,603,-1)");
    }

    private static void puzzle(Server server, Player player) {
        UndergroundPassPuzzle plugin = new UndergroundPassPuzzle();
        GameObject surface = find(server, 690, 617, 0);
        GameObject north = find(server, 689, 612, -1);
        GameObject south = find(server, 689, 621, -1);
        stand(player, 689, 613);
        check(plugin.blockOpLoc(player, north, "pull"), "north cage lever owns action");
        check(plugin.blockOpLoc(player, south, "pull"), "south cage lever owns action");
        plugin.onOpLoc(player, north, "pull");
        GameObject raised = find(server, 690, 617, -1);
        check(raised.getID() == 803, "native underground cage raises");
        check(raised.getWorldLocation().equals(at(690, 617, -1)), "raised cage keeps signed level");
        check(raised.getLoc().getNativeLayeredGameObjectIdentity() != null, "cage keeps authored native ownership");
        check(player.getWorldLocation().equals(at(690, 619, -1)), "lever crossing preserves original destination");
        check(player.getViewArea().getGameObjectsInView().contains(raised), "raised cage is visible underground");
        check(!player.getViewArea().getGameObjectsInView().contains(surface), "surface cage is excluded from view");
        check(find(server, 690, 617, 0) == surface, "same-XY surface cage stays untouched");
        stand(player, 689, 620);
        plugin.onOpLoc(player, south, "pull");
        check(find(server, 690, 617, -1) == raised, "second lever reuses raised cage");
        check(restorations(server).size() == 1, "repeated pull does not duplicate reset timers");
        restore(server, 5000);
        check(find(server, 690, 617, -1).getID() == 802, "five-second reset lowers native cage");
        check(find(server, 690, 617, 0) == surface, "reset cannot affect surface cage");
        stand(player, 689, 620);
        plugin.onOpLoc(player, south, "pull");
        check(find(server, 690, 617, -1).getID() == 803, "south lever raises a closed cage too");
        check(player.getWorldLocation().equals(at(690, 619, -1)), "south lever crossing remains underground");
        restore(server, 5000);

        GameObject closed = find(server, 690, 617, -1);
        server.getWorld().replaceGameObject(closed,
            new GameObject(server.getWorld(), closed.getLocation(), 97, closed.getDirection(), closed.getType()));
        stand(player, 689, 613);
        plugin.onOpLoc(player, north, "pull");
        check(find(server, 690, 617, -1).getID() == 97, "unrelated scenery is not overwritten");
        check(player.getWorldLocation().equals(at(689, 613, -1)), "unrelated scenery refuses crossing");
        check(restorations(server).isEmpty(), "unrelated scenery schedules no reset");

        server.getWorld().unregisterGameObject(find(server, 690, 617, -1));
        stand(player, 689, 613);
        plugin.onOpLoc(player, north, "pull");
        check(player.getWorldLocation().equals(at(689, 613, -1)), "missing cage refuses crossing");
        check(find(server, 690, 617, -1) == null, "missing cage is not manufactured");
        check(restorations(server).isEmpty(), "missing cage schedules no reset");
        check(find(server, 690, 617, 0) == surface, "missing underground cage cannot select surface cage");
    }

    private static void planks(Server server, Player player) {
        UndergroundPassOrbs plugin = new UndergroundPassOrbs();
        Item plank = new Item(ItemId.PLANK.id());
        player.getCarriedItems().getInventory().add(new Item(ItemId.PLANK.id(), 2));
        stand(player, 728, 609);
        GameObject passage = find(server, 728, 608, -1);
        check(plugin.blockUseLoc(player, passage, plank), "plank owns north-passage pressure triggers");
        plugin.onUseLoc(player, passage, plank);
        check(player.getWorldLocation().equals(at(728, 603, -1)), "plank crosses north at signed level -1");
        GameObject visual = find(server, 728, 603, -1);
        check(visual != null && visual.getID() == 827, "temporary planks are native underground scenery");
        check(player.getViewArea().getGameObjectsInView().contains(visual), "temporary planks are visible underground");
        check(find(server, 728, 603, 0) == null, "planks do not appear on the surface");
        stand(player, 728, 603);
        plugin.onUseLoc(player, find(server, 728, 604, -1), plank);
        check(player.getWorldLocation().equals(at(728, 609, -1)), "plank crosses south at signed level -1");
        check(find(server, 728, 603, -1) == visual, "second crossing reuses active temporary planks");
        List<GameTickEvent> removals = new ArrayList<GameTickEvent>();
        for (GameTickEvent event : server.getGameEventHandler().getEvents()) {
            if (event.getDescriptor().equals("Delayed Remove Object") && !event.shouldRemove()) removals.add(event);
        }
        check(removals.size() == 1, "temporary planks schedule one removal");
        for (long tick = 0; tick < removals.get(0).getDelayTicks(); tick++) {
            server.getGameEventHandler().processNonPlayerEvents();
            server.getGameEventHandler().cleanupEvents();
        }
        check(find(server, 728, 603, -1) == null, "temporary planks disappear on schedule");
    }

    private static void tomb(final Server server, final Player player) {
        player.teleport(724, 653, 0, false);
        player.setBusy(false);
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 99, 99, false);
        UndergroundPassDungeonFloor plugin = new UndergroundPassDungeonFloor();
        GameObject tomb = find(server, 724, 654, 0);
        check(plugin.blockOpLoc(player, tomb, "open"), "actual surface Iban tomb owns action");
        pauseCheck = new Runnable() {
            public void run() {
                GameObject claws = player.getViewArea().getGameObject(879, 724, 653);
                check(claws != null && claws.getWorldLocation().equals(at(724, 653, 0)),
                    "tomb claws stay on the actual surface floor");
                check(player.getViewArea().getGameObjectsInView().contains(claws), "tomb claws are visible during attack");
                check(find(server, 724, 653, -1) == null, "tomb claws cannot leak underground");
            }
        };
        try {
            plugin.onOpLoc(player, tomb, "open");
        } finally {
            pauseCheck = null;
        }
        check(player.getSkills().getLevel(Skill.HITS.id()) == 75, "tomb keeps its original damage");
        check(player.getViewArea().getGameObject(879, 724, 653) == null, "tomb claws are removed after attack");
        check(find(server, 724, 654, 0) == tomb, "tomb itself is unchanged");
    }

    private static void exit(Server server, Player player) {
        UndergroundPassObstaclesMap1 plugin = new UndergroundPassObstaclesMap1();
        GameObject entrance = find(server, 715, 580, 0);
        GameObject rock = find(server, 672, 588, -1);
        player.teleport(713, 581, 0, false);
        player.setQuestStage(Quests.UNDERGROUND_PASS, 0);
        player.setQuestStage(Quests.BIOHAZARD, 0);
        plugin.onOpLoc(player, entrance, "enter");
        check(player.getWorldLocation().equals(at(713, 581, 0)), "entrance refuses unfinished Biohazard");
        player.setQuestStage(Quests.BIOHAZARD, -1);
        plugin.onOpLoc(player, entrance, "enter");
        check(player.getWorldLocation().equals(at(713, 581, 0)), "entrance still requires starting Underground Pass");
        for (int stage : new int[]{2, -1}) {
            player.setQuestStage(Quests.UNDERGROUND_PASS, stage);
            player.setBusy(false);
            plugin.onOpLoc(player, entrance, "enter");
            check(player.getWorldLocation().equals(at(673, 588, -1)), "allowed entry reaches underground at quest stage " + stage);
            player.setBusy(false);
            plugin.onOpLoc(player, rock, "climb");
            check(player.getWorldLocation().equals(at(713, 581, 0)), "crumbled rock exits to the intended surface landing");
        }
        check(server.getWorld().getRegionManager().hasNativeLayeredTerrain(at(713, 581, 0)), "surface landing has authored terrain");
        int mask = server.getWorld().getTile(at(713, 581, 0)).traversalMask;
        check((mask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT)) == 0, "surface landing is walkable after scenery collision");
        int exits = 0;
        for (int[] offset : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            if (PathValidation.checkAdjacent(player, 713, 581, 713 + offset[0], 581 + offset[1])) exits++;
        }
        check(exits > 0, "surface landing has a legal adjacent walking exit");
        System.out.println("PASS crumbled-rock exit and quest entry; landing (713,581,0), traversal mask " + mask + ", walking exits " + exits);
    }

    private static void escort(Server server, Player player) {
        Npc koftik = null;
        for (Npc npc : server.getWorld().getNpcs()) {
            if (npc.getID() == NpcId.KOFTIK_RECOVERED.id()) { koftik = npc; break; }
        }
        check(koftik != null, "actual installed recovered Koftik exists");
        player.teleportLayered(koftik.getWorldLocation(), false);
        player.setBusy(false);
        player.setQuestStage(Quests.UNDERGROUND_PASS, 8);
        UndergroundPassKoftik plugin = new UndergroundPassKoftik();
        check(plugin.blockTalkNpc(player, koftik), "recovered Koftik owns dialogue");
        plugin.onTalkNpc(player, koftik);
        check(player.getWorldLocation().equals(at(714, 581, 0)), "Koftik escorts the player to the surface entrance");
        check(player.getQuestStage(Quests.UNDERGROUND_PASS) == 8, "escort does not change quest progression");
    }

    private static void stepsAndFalls(Server server, Player player) {
        UndergroundPassAgilityObstacles plugin = new UndergroundPassAgilityObstacles();
        player.setQuestStage(Quests.UNDERGROUND_PASS, 0);
        stand(player, 772, 586);
        plugin.onOpLoc(player, find(server, 773, 586, -1), "walk down");
        check(player.getWorldLocation().equals(at(766, 585, 0)), "north stone steps descend to original plane-zero cave floor");
        stand(player, 782, 717);
        plugin.onOpLoc(player, find(server, 783, 717, -1), "walk down");
        check(player.getWorldLocation().equals(at(739, 667, 0)), "south stone steps descend to original plane-zero cave floor");
        UndergroundPassDungeonFloor floor = new UndergroundPassDungeonFloor();
        floor.onOpLoc(player, find(server, 739, 668, 0), "climb");
        check(at(782, 717, -1).equals(player.getWorldLocation()), "southern ladder returns to catwalk");
        player.teleport(766, 586, 0, false);
        floor.onOpLoc(player, find(server, 766, 585, 0), "climb");
        check(at(773, 585, -1).equals(player.getWorldLocation()), "northern mud pile returns to catwalk");
        // Below the level-one requirement, every actual agility callback takes its failure branch.
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.AGILITY.id(), 0, 1, false);
        int[][] routes = {
            {774,585,738,584}, {804,594,756,591}, {801,606,753,608},
            {782,593,734,596}, {782,607,734,610}, {782,708,734,662},
            {777,695,733,646}, {780,687,731,639}, {787,678,742,630},
            {777,673,742,630}, {808,680,760,638}, {795,700,745,656},
            {804,664,759,664}, {809,658,761,613}, {778,665,727,617},
            {777,615,727,618}, {777,628,734,619}, {777,646,734,666},
            {808,613,763,613}, {808,585,753,585}
        };
        for (int[] route : routes) {
            stand(player, route[0] - 1, route[1]);
            player.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 99, 99, false);
            GameObject obstacle = find(server, route[0], route[1], -1);
            check(obstacle != null, "installed catwalk obstacle exists at " + route[0] + "," + route[1]);
            plugin.onOpLoc(player, obstacle, "cross");
            check(player.getWorldLocation().equals(at(route[2], route[3], 0)),
                "fall reaches original plane-zero cave floor for obstacle " + obstacle.getID());
            check(player.getSkills().getLevel(Skill.HITS.id()) == 75, "fall retains its original damage");
        }
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.AGILITY.id(), 99, 99, false);
        for (int[] route : routes) {
            GameObject bridge = find(server, route[0], route[1], -1);
            Point[] bounds = bridge.getObjectBoundary();
            boolean eastWest = bounds[0].getX() != bounds[1].getX();
            int dx = eastWest ? 1 : 0;
            int dy = eastWest ? 0 : 1;
            int x1 = bounds[0].getX()-dx, y1 = bounds[0].getY()-dy;
            int x2 = bounds[1].getX()+dx, y2 = bounds[1].getY()+dy;
            stand(player, x1, y1);
            for (int[] end : new int[][]{{x2, y2},{x1, y1}}) {
                check(player.atObject(bridge), "endpoint can interact with bridge " + bridge);
                DataConversions.getRandom().setSeed(1);
                plugin.onOpLoc(player, bridge, "cross");
                check(at(end[0], end[1], -1).equals(player.getWorldLocation()), "bridge lands beyond its footprint " + bridge);
                check((player.getTileAtCurrentLevel(end[0], end[1]).traversalMask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT)) == 0,
                    "walkable bridge endpoint " + player.getWorldLocation());
            }
        }
        int[][] ledges = {{733, 664, 730, 730, 662},{750, 664, 730, 730, 662},{732, 662, 734, 751, 664},
            {749, 665, 763, 763, 610},{766, 665, 763, 763, 610},{765, 607, 748, 765, 665},
            {739, 670, 728, 728, 667},{756, 670, 728, 728, 667},{728, 666, 738, 755, 669}};
        for (int[] ledge : ledges) {
            GameObject object = find(server, ledge[0], ledge[1], -1);
            for (int stage : new int[]{3, 4, -1}) {
                stand(player, ledge[0]+1, ledge[1]);
                player.setQuestStage(Quests.UNDERGROUND_PASS, stage);
                DataConversions.getRandom().setSeed(1);
                plugin.onOpLoc(player, object, "climb");
                int x = stage == 3 ? ledge[2] : ledge[3];
                check(at(x, ledge[4], -1).equals(player.getWorldLocation()), "ledge routes by quest stage " + object);
                check((player.getTileAtCurrentLevel(x, ledge[4]).traversalMask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT)) == 0,
                    "walkable ledge landing " + player.getWorldLocation());
            }
        }
        // The quest's forced first failure remains a stage-four to stage-five transition.
        stand(player, 772, 586);
        player.setQuestStage(Quests.UNDERGROUND_PASS, 4);
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 99, 99, false);
        plugin.onOpLoc(player, find(server, 773, 586, -1), "walk down");
        check(player.getWorldLocation().equals(at(738, 584, 0)), "forced first failure lands on the correct cave floor");
        check(player.getQuestStage(Quests.UNDERGROUND_PASS) == 5, "forced first failure preserves quest progression");
    }

    private static void climb(Player player, GameObject rock, int x, int y) {
        UndergroundPassObstaclesMap1 plugin = new UndergroundPassObstaclesMap1();
        check(rock != null && player.atObject(rock) && plugin.blockOpLoc(player, rock, "climb over"),
            "rock reachable from " + player.getWorldLocation());
        DataConversions.getRandom().setSeed(1);
        plugin.onOpLoc(player, rock, "climb over");
        check(at(x, y, -1).equals(player.getWorldLocation()), "climb over " + rock + " landed at " + player.getWorldLocation());
    }

    private static void swampEscape(Server server, Player player) throws Exception {
        UndergroundPassObstaclesMap1 plugin = new UndergroundPassObstaclesMap1();
        stand(player, 689, 590);
        plugin.onOpLoc(player, find(server, 689, 591, -1), "step over");
        check(at(690, 629, -1).equals(player.getWorldLocation()), "reported swamp lands in the recovery maze");
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.AGILITY.id(), 99, 99, false);
        TargetObjectStruct click = new TargetObjectStruct();
        click.setOpcode(OpcodeIn.OBJECT_COMMAND);
        click.coordObject = Point.location(689, 628);
        new GameObjectAction().process(click, player);
        check(player.getWalkToAction() != null && player.getWalkToAction().shouldExecute(),
            "normal scenery click accepts the first rock from the diagonal landing");
        player.setWalkToAction(null);
        climb(player, find(server, 689, 628, -1), 688, 628); // diagonal click directly from the swamp landing

        stand(player, 688, 638);
        // Start at the rescue tile. Each pair is an ordinary step; four numbers are a clicked rock and its landing.
        int[][] escape = {{687, 637},{686, 636},{685, 635},{684, 634},{683, 635},{682, 634},{682, 633},{682, 632},
            {682, 631, 682, 630},{682, 629},{682, 628},{681, 628, 680, 628},{680, 629},{680, 630, 680, 631},{680, 632},
            {679, 632, 678, 632},{678, 633},{677, 634},{676, 635},{675, 635, 674, 635},{674, 634},{673, 633},{674, 632},{673, 631}};
        for (int[] step : escape) {
            if (step.length == 4) {
                climb(player, find(server, step[0], step[1], -1), step[2], step[3]);
            } else {
                check(PathValidation.checkAdjacent(player, player.getX(), player.getY(), step[0], step[1]), "walk to " + at(step[0], step[1], -1));
                player.setLayeredLocation(at(step[0], step[1], -1), false);
            }
        }
        GameObject mud = find(server, 672, 630, -1);
        check(player.atObject(mud) && plugin.blockOpLoc(player, mud, "climb"), "mud pile reachable after rock maze");
        plugin.onOpLoc(player, mud, "climb");
        check(at(685, 588, -1).equals(player.getWorldLocation()), "mud pile returns player to main pass");

        stand(player, 695, 604);
        int beforeTrap = player.getSkills().getLevel(Skill.HITS.id());
        plugin.onOpLoc(player, find(server, 696, 603, -1), "clear");
        check(at(695, 603, -1).equals(player.getWorldLocation()) && player.getSkills().getLevel(Skill.HITS.id()) == beforeTrap,
            "clear-rock side passage keeps its original safe tile");

        UndergroundPassMechanismMap2 grill = new UndergroundPassMechanismMap2();
        GameObject grate = find(server, 762, 631, -1);
        Item rope = new Item(ItemId.ROPE.id());
        stand(player, 763, 631);
        grill.onUseLoc(player, grate, rope);
        check(!player.getCache().hasKey("rope_wall_grill"), "grill rejects rope from wrong side underground");
        stand(player, 761, 631);
        grill.onUseLoc(player, grate, rope);
        check(player.getCache().hasKey("rope_wall_grill"), "grill accepts rope from other side");

        stand(player, 750, 614);
        UndergroundPassOrbs traps = new UndergroundPassOrbs();
        traps.onOpLoc(player, find(server, 751, 614, -1), "clear");
        check(at(735, 614, -1).equals(player.getWorldLocation()), "six-trap cascade returns to start");
        for (int n = 0; n < 5; n++) {
            GameObject rock = find(server, 736 + 3 * n, 614, -1);
            check(rock.getID() == 819 + n && rock.getLoc().getNativeLayeredGameObjectIdentity() != null, "cascade keeps authored underground trap " + n);
        }
        restore(server, 3000);
        check(find(server, 751, 614, -1).getID() == 824, "last trap resets after cascade");
        check(Point.inIbansChamberLogOutZone(at(795, 637, -1)) && !Point.inIbansChamberLogOutZone(at(795, 637, 0)),
            "chamber logout distinguishes overlapping floors");
    }

    private static void chamber(Server server, Player player) throws ReflectiveOperationException {
        UndergroundPassObstaclesMap3 temple = new UndergroundPassObstaclesMap3();
        UndergroundPassObstaclesMap2 gates = new UndergroundPassObstaclesMap2();
        stand(player, 763, 585);
        GameObject gate = find(server, 764, 585, -1);
        gates.onOpLoc(player, gate, "open");
        check(at(763, 585, -1).equals(player.getWorldLocation()), "quest gate refuses unfinished offerings");
        player.setQuestStage(Quests.UNDERGROUND_PASS, 7);
        gates.onOpLoc(player, gate, "open");
        check(at(770, 585, -1).equals(player.getWorldLocation()), "qualified player walks through Iban gate");
        gates.onOpLoc(player, find(server, 768, 584, -1), "open");
        check(at(763, 585, -1).equals(player.getWorldLocation()), "Zamorak gate returns on original walking row");
        stand(player, 792, 637);
        GameObject door = find(server, 793, 637, -1);
        player.setQuestStage(Quests.UNDERGROUND_PASS, 7);
        temple.onOpLoc(player, door, "open");
        check(at(792, 637, -1).equals(player.getWorldLocation()), "temple refuses entry without robes");
        // Seed the already-worn quest outfit in this account-free fixture.
        Field slots = Equipment.class.getDeclaredField("list");
        slots.setAccessible(true);
        Item[] equipped = (Item[]) slots.get(player.getCarriedItems().getEquipment());
        for (ItemId robe : new ItemId[]{ItemId.ZAMORAK_WOOL_ROBE_TOP, ItemId.ZAMORAK_WOOL_ROBE_BOTTOM}) {
            Item item = new Item(robe.id());
            item.setWielded(true);
            equipped[item.getDef(server.getWorld()).getWieldPosition()] = item;
        }
        temple.onOpLoc(player, door, "open");
        check(at(795, 637, -1).equals(player.getWorldLocation()), "temple doorway enters underground encounter");
        GameTickEvent encounter = null;
        for (GameTickEvent event : server.getGameEventHandler().getEvents()) {
            if (event.getDescriptor().equals("Iban's chamber event")) encounter = event;
        }
        check(encounter != null, "encounter scheduled");
        // With this seed the blast is inside the authored room. Stand on the targeted tile.
        java.util.Random oracle = new java.util.Random(1);
        int x = 796 + oracle.nextInt(4), y = 635 + oracle.nextInt(5);
        stand(player, x, y);
        int hp = player.getSkills().getLevel(Skill.HITS.id());
        DataConversions.getRandom().setSeed(1);
        encounter.run();
        check(player.getSkills().getLevel(Skill.HITS.id()) < hp && at(795, 637, -1).equals(player.getWorldLocation()),
            "blast reaches the underground tile and knocks player back");
        player.teleport(x, y, 0, false);
        hp = player.getSkills().getLevel(Skill.HITS.id());
        encounter.run();
        check(encounter.shouldRemove() && player.getSkills().getLevel(Skill.HITS.id()) == hp, "event ends on another floor");
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Server server = new Server("myworld.conf");
        Field contextField = PluginTask.class.getDeclaredField("tasksMap");
        contextField.setAccessible(true);
        Map<String, PluginTask> contexts = (Map<String, PluginTask>) contextField.get(null);
        try {
            server.getConfig().WANT_THREADING__BREAK_PID_PRIORITY = false;
            server.getEntityHandler().load();
            server.getWorld().getRegionManager().preflightNativeLayeredPlacements();
            server.getWorld().getRegionManager().populateNativeLayeredPlacements();
            final Player player = new Player(server.getWorld(), DataConversions.usernameToHash("layercheck"));
            player.setClientVersion(server.getConfig().CLIENT_VERSION);
            player.setClientLimitations(ClientLimitations.forVersion(server.getConfig().CLIENT_VERSION));
            player.getClientLimitations().maxSceneryId = Integer.MAX_VALUE;
            player.getClientLimitations().maxItemId = Integer.MAX_VALUE;
            player.setInitialLayeredLocation(at(681, 604, -1));
            server.getWorld().getPlayers().add(player);
            player.updateRegion();
            player.setLoggedIn(true);
            player.setBusy(false);
            player.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 99, 99, false);
            contexts.put(Thread.currentThread().getName(), new PluginTask(server.getWorld(), player, "OpLoc", new Object[0]) {
                public int action() { return 0; }
                public synchronized void pause(int ticks) {
                    if (ticks == 2 && pauseCheck != null) pauseCheck.run();
                }
            });
            String scenario = args.length == 0 ? "all" : args[0];
            if ("swamp".equals(scenario)) {
                swampEscape(server, player);
            } else if ("chamber".equals(scenario)) {
                chamber(server, player);
            } else if ("planks".equals(scenario)) {
                planks(server, player);
            } else if ("tomb".equals(scenario)) {
                tomb(server, player);
            } else if ("exit".equals(scenario)) {
                exit(server, player);
            } else if ("escort".equals(scenario)) {
                escort(server, player);
            } else if ("transitions".equals(scenario)) {
                stepsAndFalls(server, player);
                escort(server, player);
            } else {
                ropes(server, player);
                puzzle(server, player);
                planks(server, player);
                tomb(server, player);
                exit(server, player);
            }
            System.out.println("PASS Underground Pass layer audit [" + scenario + "]: " + checks
                + " assertions; actual selected quest callbacks and signed-layer locations/scenery; no listeners or player database");
        } finally {
            contexts.remove(Thread.currentThread().getName());
            for (GameTickEvent event : new ArrayList<GameTickEvent>(server.getGameEventHandler().getEvents())) event.stop();
            server.getGameEventHandler().cleanupEvents();
            server.getWorld().getPlayers().clear();
            server.getEntityHandler().unload();
            for (String name : new String[]{"sqlLoggingThreadPool", "sqlThreadPool", "onlineMonitorThreadPool"}) {
                Field field = Server.class.getDeclaredField(name); field.setAccessible(true);
                ((ExecutorService) field.get(server)).shutdownNow();
            }
            Server.serversList.remove(server.getName(), server);
        }
    }
}
