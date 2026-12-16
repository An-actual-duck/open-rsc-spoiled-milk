package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.event.rsc.PluginTask;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.struct.EquipRequest;
import com.openrsc.server.model.world.coordinate.*;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.authentic.skills.fishing.Fishing;
import com.openrsc.server.plugins.custom.skills.harvesting.Harvesting;
import com.openrsc.server.plugins.custom.myworld.tutorial.IslandLessons;
import com.openrsc.server.util.rsc.CollisionFlag;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class IslandGatheringFixture {
    private static void check(boolean ok,String what) { if (!ok) throw new AssertionError(what); }
    private static WorldLocation tile(int x,int y) { return WorldLocation.global(new WorldCoordinate(x,y,0)); }

    private static void pickup(CurrentCombatHarness h,ItemId tool,int x,int y) {
        WorldLocation at=tile(x,y);
        List<GroundItem> items=new ArrayList<>(h.world().getRegionManager().snapshotGroundItems(WorldRegionWindow.around(at,0)));
        items.removeIf(i -> !at.equals(i.getWorldLocation()));
        check(items.size()==1 && items.get(0).getID()==tool.id() && items.get(0).getNativeLayeredPlacement().getRespawnSeconds()==10,"pickup "+tool);
        check((h.world().getRegionManager().getTile(at).traversalMask & (CollisionFlag.FULL_BLOCK | CollisionFlag.OBJECT))==0,"clear pickup "+tool);
    }

    @SuppressWarnings("unchecked")
    private static void lesson(CurrentCombatHarness h,boolean fishing) throws Exception {
        Skill skill=fishing?Skill.FISHING:Skill.HARVESTING;
        int tool=(fishing?ItemId.FISHING_ROD:ItemId.SHEARS).id();
        int produce=(fishing?ItemId.RAW_SHRIMP:ItemId.FERN_LEAF).id();
        WorldLocation at=fishing?tile(108,925):tile(117,972);
        Player p=h.player(fishing?"fishcheck":"ferncheck",108,923,player->{
            player.getClientLimitations().maxItemId=Integer.MAX_VALUE;
            player.getClientLimitations().maxSceneryId=Integer.MAX_VALUE;
            player.setInitialLayeredLocation(at);
        });
            p.setBank(new com.openrsc.server.model.container.Bank(p));
        p.getCache().store("semi_tutorial_started",true);
        Npc teacher=h.world().getNpc(fishing?897:898,0,195,921,1007);
        check(teacher!=null && !teacher.getDef().isAttackable() && new IslandLessons().blockTalkNpc(p,teacher),"tutor");
        check((h.world().getRegionManager().getTile(teacher.getWorldLocation()).traversalMask & 240)==0,"clear tutor");
        // Keep the active level at one, with a high max to avoid level-up database writes in the offline harness.
        p.getSkills().setTemporaryLevelAndMaxStat(skill.id(),1,99,false);
        Inventory bag=p.getCarriedItems().getInventory();
        check(bag.add(new Item(tool,1),false),"add tool");
        EquipRequest equip=new EquipRequest(p,bag.get(0),EquipRequest.RequestType.FROM_INVENTORY,false);
        equip.inventorySlot=0;
        check(p.getCarriedItems().getEquipment().equipItem(equip),"equip "+tool);
        GameObject node=h.world().getRegionManager().findNativeLayeredScenery(fishing?tile(109,925):tile(118,972));
        check(node!=null && p.withinRange(node,1),"reachable node");
        Field f=PluginTask.class.getDeclaredField("tasksMap");
        f.setAccessible(true);
        Map<String,PluginTask> tasks=(Map<String,PluginTask>)f.get(null);
        String key=Thread.currentThread().getName();
        tasks.put(key,new PluginTask(h.world(),p,"OpLoc",new Object[0]){
            public int action(){return 0;}
            public synchronized void pause(int ticks){}
        });
        try {
            if (fishing) new Fishing().onOpLoc(p,node,"fish");
            else new Harvesting().onOpLoc(p,node,"harvest");
        } finally {tasks.remove(key);}
        int gathered=bag.countId(produce);
        check(gathered>0,"actual gathering "+produce);
        Class<?> rewards=Class.forName(IslandLessons.class.getPackage().getName()+".IslandRewards");
        Field field=rewards.getDeclaredField(fishing?"FISHING":"HARVESTING");
        field.setAccessible(true);
        Object reward=field.get(null);
        Method redeem=rewards.getDeclaredMethod("redeem",Player.class,List.class);
        redeem.setAccessible(true);
        List<String> rows=new ArrayList<>();
        if (gathered<5) {
            check("NOT_ENOUGH_ITEMS".equals(redeem.invoke(reward,p,rows).toString()),"no early reward");
            check(bag.add(new Item(produce,5-gathered),false),"fill resource");
        }
        int before=p.getSkills().getExperience(skill.id());
        int stock=bag.countId(produce);
        check("AWARDED".equals(redeem.invoke(reward,p,rows).toString()),"award");
        check("SKIPPED".equals(redeem.invoke(reward,p,rows).toString()),"no repeats");
        check(p.getSkills().getExperience(skill.id())==before+400 && bag.countId(produce)==stock-5,"XP and resource quantity");
        System.out.println("PASS "+rows+" after gathering "+gathered);
    }

    public static void main(String[] args) throws Exception {
        try(CurrentCombatHarness h=new CurrentCombatHarness()){
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            SemiTutorialIsland.populateLessons(h.world());
            SemiTutorialIsland.populateLessons(h.world());
            pickup(h,ItemId.FISHING_ROD,108,925);
            pickup(h,ItemId.SHEARS,116,972);
            pickup(h,ItemId.TIN_AXE,113,971);
            pickup(h,ItemId.KNIFE,114,971);
            Player p=h.player("banktest",108,923,player ->player.setInitialLayeredLocation(tile(108,923)));
            p.setBank(new com.openrsc.server.model.container.Bank(p));
            p.getCache().store("semi_tutorial_started",true);
            Method starter=ActionSender.class.getDeclaredMethod("giveMyWorldStarterCoins",Player.class);
            starter.setAccessible(true);
            starter.invoke(null,p);
            starter.invoke(null,p);
            check(p.getBank().countId(ItemId.COINS.id())==500 && p.getBank().getItems().size()==1,"coins only");
            Player old=h.player("previous",110,950);
            old.setBank(new com.openrsc.server.model.container.Bank(old));
            old.setLastLogin(1000L);
            starter.invoke(null,old);
            check(old.getBank().countId(ItemId.COINS.id())==0,"no retroactive grant");
            System.out.println("PASS bank and island pickups");
            h.server().getConfig().WANT_EQUIPMENT_TAB=true;
            h.server().getConfig().WANT_FATIGUE=false;
            lesson(h,true);
            lesson(h,false);
        }
    }
}
