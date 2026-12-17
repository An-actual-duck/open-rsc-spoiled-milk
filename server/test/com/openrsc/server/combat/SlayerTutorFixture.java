package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.IslandSlayerTask;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.content.minigame.monsterslayer.*;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.plugins.custom.myworld.tutorial.IslandLessons;
import com.openrsc.server.util.rsc.CollisionFlag;
import java.nio.file.Paths;

public final class SlayerTutorFixture {
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static WorldLocation at(int x, int y, int level) {
        return WorldLocation.global(new WorldCoordinate(x, y, level));
    }

    private static void kill(CurrentCombatHarness h, Player p, int id, Player helper) {
        Npc rat = new Npc(h.world(), id, at(76, 966, -1), 0);
        h.world().registerNpc(rat);
        rat.setShouldRespawn(false);
        if (helper != null) rat.addCombatDamage(helper, 1);
        rat.addCombatDamage(p, helper == null ? 5 : 4);
        rat.getSkills().setLevel(Skill.HITS.id(), 0);
        rat.killedBy(p);
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            h.installDefaultPlugin(new com.openrsc.server.plugins.authentic.defaults.Default());
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            SemiTutorialIsland.populateLessons(h.world());
            SemiTutorialIsland.populateLessons(h.world());
            MonsterSlayerData data = MonsterSlayerData.loadForWorld(h.world());
            h.installMonsterSlayerData(data);
            h.installMonsterSlayerTaskService(new MonsterSlayerTaskService(data));
            CombatOdysseyMigration.LegacyData legacy = CombatOdysseyMigration.LegacyData.load(
                Paths.get("conf/server/defs/extras/CombatOdyssey.json"));
            Npc tutor = h.world().getNpc(NpcId.SLAYER_TUTOR.id(), 83, 85, 977, 979);
            int count = 0;
            for (Npc n : h.world().getNpcs()) if (n.getID() == NpcId.SLAYER_TUTOR.id()) count++;
            check(count == 1 && tutor != null && !tutor.getDef().isAttackable(), "one noncombat tutor");
            check(h.world().getRegionManager().findNativeLayeredScenery(at(82,978,0)).getID() == 6, "ladder");
            for (int x = 83; x <= 84; x++) {
                int mask = h.world().getRegionManager().getTile(at(x,978,0)).traversalMask;
                check((mask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT)) == 0, "clear tile at " + x);
            }
            Player p = h.player("slayertest",83,978, a -> a.setInitialLayeredLocation(at(83,978,0)));
            p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
            check(!IslandSlayerTask.accept(p), "no assignment before starting island");
            p.getCache().store("semi_tutorial_started", true);
            MonsterSlayerState.initialize(p.getCache(), data, legacy);
            check(new IslandLessons().blockTalkNpc(p,tutor), "dialogue");
            int rat = NpcId.SICKLY_HALF_DEAD_RAT.id();
            p.setWorldLocation(at(75,966,-1),true);
            kill(h,p,rat,null);
            check(IslandSlayerTask.progress(p) == IslandSlayerTask.NONE, "no retroactive credit");
            p.setWorldLocation(at(83,978,0),true);
            check(IslandSlayerTask.accept(p) && !IslandSlayerTask.accept(p), "one assignment at a time");
            p.setWorldLocation(at(75,966,-1),true);
            Player other = h.player("slayerother",84,978, a -> a.setInitialLayeredLocation(at(75,966,-1)));
            other.getCache().store("semi_tutorial_started", true);
            check(IslandSlayerTask.accept(other), "second assignment");
            kill(h,p,62,null);
            check(IslandSlayerTask.progress(p) == 0, "other monsters ignored");
            kill(h,p,rat,other);
            check(IslandSlayerTask.progress(p) == 1 && IslandSlayerTask.progress(other) == 0, "one winner");
            for (int i = 1; i < 9; i++) kill(h,p,rat,null);
            check(IslandSlayerTask.progress(p) == 9 && !IslandSlayerTask.claim(p), "no early reward");
            kill(h,p,rat,null);
            kill(h,p,rat,null);
            check(IslandSlayerTask.progress(p) == 10, "stop at ten");
            p.setWorldLocation(at(83,978,0),true);
            int tail = ItemId.TUTORIAL_RATS_TAIL.id();
            check(p.getCarriedItems().getInventory().add(new Item(tail, 1),false), "carry a tail");
            int tails = p.getCarriedItems().getInventory().countId(tail);
            String balanceKey = "monster_slayer_balance_fledgling";
            p.getCache().store(balanceKey, "invalid");
            check(!IslandSlayerTask.claim(p) && IslandSlayerTask.progress(p) == 10,
                "a damaged Slayer record preserves the completed task");
            p.getCache().store(balanceKey, 0L);
            check(IslandSlayerTask.claim(p) && !IslandSlayerTask.claim(p), "one claim");
            check(p.getCarriedItems().getInventory().countId(tail) == tails && tails > 0, "keep tails");
            check(IslandSlayerTask.accept(p) && IslandSlayerTask.progress(p) == 0, "repeat starts fresh");
            p.setWorldLocation(at(75,966,-1),true);
            for (int i = 0; i < 10; i++) kill(h,p,rat,null);
            p.setWorldLocation(at(83,978,0),true);
            check(IslandSlayerTask.claim(p), "second coin");
            MonsterSlayerState.initialize(p.getCache(), data, legacy);
            MonsterSlayerState.Snapshot state = MonsterSlayerState.read(p.getCache(), data);
            check(state.getBalances().get(MonsterSlayerChallenge.FLEDGLING) == 2
                && state.getRank() == MonsterSlayerRank.UNSTAMPED && state.getTasksCompleted() == 0,
                "two coins, no promotion or mainland tasks");
            check(IslandSlayerTask.accept(p), "take another assignment");
            SemiTutorialIsland.leave(p);
            check(IslandSlayerTask.progress(p) == IslandSlayerTask.NONE && !IslandSlayerTask.accept(p), "left");
            state = MonsterSlayerState.completeIntroduction(MonsterSlayerState.beginIntroduction(state,data),data);
            check(state.getRank() == MonsterSlayerRank.FLEDGLING
                && state.getBalances().get(MonsterSlayerChallenge.FLEDGLING) == 2, "Hobart preserves coins");
            System.out.println("PASS Slayer Tutor placement, rat kills, repeat and mainland balance");
        }
    }
}
