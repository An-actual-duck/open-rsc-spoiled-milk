package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.plugins.authentic.defaults.Default;
import com.openrsc.server.plugins.custom.misc.IceCrystalFarm;
import com.openrsc.server.plugins.triggers.OpBoundTrigger;
import com.openrsc.server.plugins.triggers.OpLocTrigger;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;
import com.openrsc.server.util.rsc.CollisionFlag;
import java.util.HashMap;
import java.util.Map;

/** Run against the guild map export, with the normal dialogue and doorway plugin tasks. */
public final class IceCrystalFarmFixture {
    private static final int GOLD = ItemId.COINS.id();
    private static final Point DOOR = Point.location(571,446);
    private static void check(boolean value,String label) {
        if (!value) throw new AssertionError(label);
    }
    private static WorldLocation at(int y,int level) {
        return WorldLocation.global(new WorldCoordinate(571,y,level));
    }
    private static Player player(CurrentCombatHarness h,int level,int coins) throws Exception {
        Player p = h.player("farm test",571,446);
        h.recordOutgoingPackets(p);
        p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
        p.getSkills().setExperienceAndLevel(Skill.WOODCUTTING.id(),0,level,false);
        if (coins>0) check(p.getCarriedItems().getInventory().add(new Item(GOLD,coins)),"coins");
        return p;
    }
    private static long coins(Player p) {
        return p.getCarriedItems().getInventory().countId(GOLD);
    }
    private static void interact(CurrentCombatHarness h,Player p,Npc npc,int choice,int expectedY) throws Exception {
        if (npc!=null) {
            h.server().getPluginHandler().handlePlugin(TalkNpcTrigger.class,p,new Object[]{p,npc});
        } else {
            GameObject door = p.getViewArea().getWallObjectWithDir(DOOR,0);
            check(door!=null && door.getID()==2,"farm door present");
            h.server().getPluginHandler().handlePlugin(OpBoundTrigger.class,p,new Object[]{p,door,0});
        }
        boolean answered = false;
        boolean opened = false;
        int startY = p.getY();
        for(int tick=0;tick<100;tick++) {
            if(p.getMenuHandler()!=null && p.getOption()==-1) {
                check(!answered && choice>=0,"unexpected payment prompt");
                check(p.getMenuHandler().getOption(0).contains("1,000,000"),"exact price disclosed");
                p.getMenuHandler().handleReply(choice,p.getMenuHandler().getOption(choice));
                answered=true;
            }
            p.setHasMoved(false);
            h.advanceOneCombatTick();
            if (npc==null && p.getY()!=expectedY && tick==99) throw new AssertionError("wrong side "+p.getY());
            GameObject wall=p.getViewArea().getWallObjectWithDir(DOOR,0);
            if (wall!=null && wall.getID()==11) {
                opened=true;
                int mask=h.world().getRegionManager().getTile(at(446,0)).traversalMask;
                check((mask & CollisionFlag.WALL_NORTH)!=0,"doorframe still blocks followers");
            }
        }
        check(opened==(startY!=expectedY),"door only opens for a crossing");
        check(!p.isBusy() && answered==(choice>=0) && p.getY()==expectedY,"conversation and landing");
    }
    public static void main(String[] args)throws Exception {
        try(CurrentCombatHarness h=new CurrentCombatHarness(); PvpSqliteLog logs=new PvpSqliteLog(h.server())) {
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            Npc npc=h.world().getNpc(NpcId.WOODCUTTER_ELITIST.id(),570,570,446,446);
            check(npc!=null && !npc.getDef().isAttackable() && npc.getDef().getName().equals("Woodcutter Elitist"),"groundskeeper");
            IceCrystalFarm farm=new IceCrystalFarm();
            h.installDefaultPlugin(new Default());
            h.installPlugin(TalkNpcTrigger.class,farm);
            h.installPlugin(OpBoundTrigger.class,farm);
            h.installPlugin(OpLocTrigger.class,farm);
            GameObject entry=h.world().getRegionManager().findNativeLayeredScenery(at(443,0));
            GameObject farmUp=h.world().getRegionManager().findNativeLayeredScenery(at(427,-1));
            GameObject exit=h.world().getRegionManager().findNativeLayeredScenery(at(427,0));
            GameObject guildUp=h.world().getRegionManager().findNativeLayeredScenery(at(443,-1));
            Player p=player(h,89,1000000);
            p.getSkills().setLevel(Skill.WOODCUTTING.id(),90);
            interact(h,p,null,-1,446);
            check(coins(p)==1000000,"boost cannot buy entry");
            check(farm.blockOpLoc(p,entry,"climb-down") && farm.blockOpLoc(p,farmUp,"climb-up"),"both inbound checks");
            check(!farm.blockOpLoc(p,exit,"climb-down") && !farm.blockOpLoc(p,guildUp,"climb-up"),"free return");
            h.logout(p);
            p=player(h,90,0);
            interact(h,p,npc,0,446);
            check(coins(p)==0 && farm.blockOpLoc(p,entry,"climb-down"),"no coin stack");
            h.logout(p);
            p=player(h,90,999999);
            interact(h,p,null,0,446);
            check(coins(p)==999999 && farm.blockOpLoc(p,entry,"climb-down"),"insufficient payment");
            h.logout(p);
            p=player(h,90,2000123);
            interact(h,p,npc,1,446);
            check(coins(p)==2000123 && farm.blockOpLoc(p,entry,"climb-down"),"declined");
            interact(h,p,null,0,445);
            check(coins(p)==1000123 && !farm.blockOpLoc(p,entry,"climb-down") && !farm.blockOpLoc(p,farmUp,"climb-up"),"paid");
            interact(h,p,null,-1,446);
            interact(h,p,null,-1,445);
            check(coins(p)==1000123,"repeat free");
            Map<String,Object> saved=new HashMap<>(p.getCache().getCacheMap());
            h.logout(p);
            p=player(h,90,0);
            p.getCache().getCacheMap().putAll(saved);
            interact(h,p,null,-1,445);
            p.getSkills().setExperienceAndLevel(Skill.WOODCUTTING.id(),0,89,false);
            interact(h,p,null,-1,446);
            interact(h,p,null,-1,446);
            h.logout(p);
            p=player(h,90,1000000);
            interact(h,p,npc,0,446);
            check(coins(p)==0,"exact fee paid directly");
            interact(h,p,null,-1,445);
            System.out.println("PASS Elitist, level, price, decline, funds, return visits, restored cache, exits and ladders");
        }
    }
}
