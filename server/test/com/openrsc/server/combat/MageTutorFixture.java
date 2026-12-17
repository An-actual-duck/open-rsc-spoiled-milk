package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.ElementalImpact.Element;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.event.rsc.PluginTask;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.plugins.authentic.skills.fletching.Fletching;
import com.openrsc.server.plugins.authentic.skills.woodcutting.Woodcutting;
import com.openrsc.server.plugins.custom.myworld.tutorial.IslandLessons;
import com.openrsc.server.util.rsc.CollisionFlag;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Run against the installed island. Skip dialogue waits by invoking its actual transactions. */
public final class MageTutorFixture {
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
    }

    private static WorldLocation mine(int x,int y) {
        return WorldLocation.global(new WorldCoordinate(x,y,-1));
    }

    @SuppressWarnings("unchecked")
    private static void makeStaff(CurrentCombatHarness h, Player player) throws Exception {
        WorldLocation tree = WorldLocation.global(new WorldCoordinate(116, 974, 0));
        int id = h.world().getRegionManager().findNativeLayeredScenery(tree).getID();
        check(h.server().getEntityHandler().getObjectWoodcuttingDef(id).getReqLevel() == 1
            && h.server().getEntityHandler().getObjectWoodcuttingDef(id).getLogId() == ItemId.LOGS.id(),
            "ordinary tree near the tools produces basic logs at level one");
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.WOODCUTTING.id(), 1, 1, false);
        h.equip(player, ItemId.TIN_AXE.id(), 1);
        check(Woodcutting.getAxe(player) == ItemId.TIN_AXE.id(), "level one can chop with the tin hatchet");
        player.getSkills().setTemporaryLevelAndMaxStat(Skill.CRAFTING.id(), 1, 1, false);
        Inventory bag = player.getCarriedItems().getInventory();
        Item knife = new Item(ItemId.KNIFE.id()), logs = new Item(ItemId.LOGS.id());
        check(bag.add(knife, false) && bag.add(logs, false), "supplies");
        Field field = PluginTask.class.getDeclaredField("tasksMap");
        field.setAccessible(true);
        Map<String, PluginTask> tasks = (Map<String, PluginTask>) field.get(null);
        String key = Thread.currentThread().getName();
        tasks.put(key, new PluginTask(h.world(), player, "UseInv", new Object[0]) {
            public int action() { return 0; }
            public synchronized void pause(int ticks) { }
        });
        try {
            new Fletching().onUseInv(player, 0, knife, logs);
            ProductionSession menu = player.getAttribute("production_session", null);
            check(menu != null && menu.getRecipeByItemId(ItemId.STAFF.id()) != null, "staff in menu");
            check(Fletching.beginProductionFromInterface(player, menu, ItemId.STAFF.id(), 1), "make staff");
        } finally {
            tasks.remove(key);
        }
        check(bag.countId(ItemId.STAFF.id()) == 1 && bag.countId(ItemId.LOGS.id()) == 0, "staff from log");
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            SemiTutorialIsland.populateLessons(h.world());
            SemiTutorialIsland.populateLessons(h.world());
            int count = 0;
            for (Npc n : h.world().getNpcs()) if (n.getID()==896) count++;
            Npc npc = h.world().getNpc(NpcId.MAGE_TUTOR.id(),114,116,963,965);
            check(count == 1 && npc != null && !npc.getDef().isAttackable(),"one noncombat mage in workshop");
            int mask = h.world().getRegionManager().getTile(npc.getWorldLocation()).traversalMask;
            check((mask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT)) == 0, "clear workshop tile");
            Player crafter = h.player("magecheck",115,965, player -> {
                player.getClientLimitations().maxItemId = Integer.MAX_VALUE;
                player.setInitialLayeredLocation(WorldLocation.global(new WorldCoordinate(115,965,0)));
            });
            crafter.getCache().store("semi_tutorial_started",true);
            IslandLessons lesson = new IslandLessons();
            check(lesson.blockTalkNpc(crafter,npc),"dialogue registered " + crafter.getWorldLocation() + " " + npc.getID() + " "+ SemiTutorialIsland.active(crafter));
            String pkg = IslandLessons.class.getPackage().getName()+".";
            Method grant = Class.forName(pkg+"WorkshopLessons").getDeclaredMethod("giveWaterRunes",Player.class);
            grant.setAccessible(true);
            Inventory craftedBag = crafter.getCarriedItems().getInventory();
            check(!(boolean)grant.invoke(null,crafter) && craftedBag.countId(32)==0, "staff required");
            makeStaff(h, crafter);
            check((boolean)grant.invoke(null,crafter) && craftedBag.countId(ItemId.STAFF.id())==1,"show and keep staff");
            check(craftedBag.remove(craftedBag.get(1),false)!=-1 && craftedBag.countId(ItemId.STAFF.id())==0,"put staff away");
            check(!(boolean)grant.invoke(null,crafter) && craftedBag.countId(35)==20,"lesson persists after staff leaves bag");
            Player p = h.player("staffwearer",115,965, player -> {
                player.getClientLimitations().maxItemId = Integer.MAX_VALUE;
                player.setInitialLayeredLocation(WorldLocation.global(new WorldCoordinate(115,965,0)));
            });
            p.getCache().store("semi_tutorial_started",true);
            h.equip(p,ItemId.STAFF.id(),1);
            Inventory bag = p.getCarriedItems().getInventory();
            int bones = ItemId.BONES.id();
            for (int i=0;i<bag.getCapacity()-1;i++) check(bag.add(new Item(bones,1),false),"fill");
            check(!(boolean)grant.invoke(null,p) && bag.countId(32)==0 && bag.countId(35)==0,"no partial practice");
            check(bag.remove(bag.get(0),false)!=-1,"remove bone");
            check((boolean)grant.invoke(null,p) && !(boolean)grant.invoke(null,p),"practice once");
            check(bag.countId(32)==20 && bag.countId(35)==20,"20 casts");
            Class<?> rewards = Class.forName(pkg+"IslandRewards");
            java.lang.reflect.Field field = rewards.getDeclaredField("MAGIC");
            field.setAccessible(true);
            Object magic = field.get(null);
            Method redeem = rewards.getDeclaredMethod("redeem",Player.class,List.class);
            redeem.setAccessible(true);
            List<String> rows = new ArrayList<>();
            check("NOT_ENOUGH_ITEMS".equals(redeem.invoke(magic,p,rows).toString()),"missing tails");
            int tail = ItemId.TUTORIAL_RATS_TAIL.id();
            for(int i=0;i<10;i++) {
                check(bag.remove(bag.get(0),false)!=-1,"remove bone");
                check(bag.add(new Item(tail,1),false),"give tail");
            }
            check(bag.getItems().size()==bag.getCapacity(),"inventory full before redeeming ten separate tails");
            check("AWARDED".equals(redeem.invoke(magic,p,rows).toString()) && rows.size()==5,"tail slot freed");
            check(bag.countId(tail)==0 && bag.countId(35)==100 && bag.countId(32)==100
                && bag.countId(33)==100 && bag.countId(34)==100 && bag.countId(31)==100,"rune quantities");
            check("SKIPPED".equals(redeem.invoke(magic,p,rows).toString()),"one reward");
            // Move a second authored rat into splash range, as it can roam up to five tiles.
            Npc primary = null, neighbor = null;
            for (Npc n : h.world().getNpcs()) {
                if (n.getID()!=NpcId.SICKLY_HALF_DEAD_RAT.id()) continue;
                if (n.getWorldLocation().equals(mine(76,966))) primary=n;
                if (n.getWorldLocation().equals(mine(77,963))) neighbor=n;
            }
            check(primary!=null && neighbor!=null,"mine rats");
            neighbor.setWorldLocation(mine(77,966),true);
            Player mage=h.player("splashcheck",115,965,player -> player.setInitialLayeredLocation(mine(75,966)));
            ElementalImpactFixture.cast(h,mage,primary,Element.WATER,1,2);
            check(primary.getLevel(3)==3 && neighbor.getLevel(3)==4,"Water Ball splashes the adjacent mine rat");
            System.out.println("PASS Water Ball on clustered island rats");
            System.out.println("PASS Mage Tutor placement, practice, inventory safety, reward and replay");
        }
    }
}
