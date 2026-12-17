package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Bank;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.plugins.authentic.defaults.Default;
import com.openrsc.server.plugins.authentic.quests.members.TreeGnomeVillage;
import com.openrsc.server.plugins.custom.misc.WoodcuttingGuild;
import com.openrsc.server.plugins.triggers.OpBoundTrigger;
import com.openrsc.server.plugins.triggers.OpLocTrigger;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;

/** Run the actual entrance and guard conversations on the installed map. */
public final class WoodcuttingGuildFixture {
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void visit(CurrentCombatHarness h, int level, int coins, boolean direct,
                              int choice, boolean admitted) throws Exception {
        Player p = h.player("wood test", 560, 473);
        p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
        h.recordOutgoingPackets(p);
        p.getSkills().setLevel(Skill.WOODCUTTING.id(), level);
        int gold = ItemId.COINS.id();
        check(p.getCarriedItems().getInventory().add(new Item(gold, coins)), "starting gold");
        if (direct) {
            Npc guard = h.world().getNpc(NpcId.FORESTER_WOODCUTTING_GUILD.id(),559,562,473,474);
            check(guard != null, "forester at gate");
            h.server().getPluginHandler().handlePlugin(TalkNpcTrigger.class,p,new Object[]{p,guard});
        } else {
            GameObject gate = h.world().getRegionManager().findInteractionScenery(Point.location(560,472),p);
            check(gate != null && gate.getID()==356,"main gate present");
            h.server().getPluginHandler().handlePlugin(OpLocTrigger.class,p,new Object[]{p,gate,"open"});
        }
        boolean answered = false;
        for (int i=0; i<80; i++) {
            if (!answered && p.getMenuHandler()!=null && p.getOption()==-1) {
                String reply = p.getMenuHandler().getOption(choice);
                if (choice==2) check(reply.contains("stop having to pay"),"fee question");
                p.getMenuHandler().handleReply(choice,reply);
                answered = true;
            }
            p.setHasMoved(false);
            h.advanceOneCombatTick();
        }
        check(answered && !p.isBusy(),"completed conversation");
        check(p.getY()==(admitted ? 472 : 473),"gate crossing at level "+level);
        check(p.getCarriedItems().getInventory().countId(gold)==coins-(admitted ? 1000 : 0),"correct toll");
        h.logout(p);
    }

    private static Player shopper(CurrentCombatHarness h, int level, int coins) throws Exception {
        Player p=h.player("pass test",557,456);
        p.setBank(new Bank(p));
        h.recordOutgoingPackets(p);
        p.getClientLimitations().maxItemId=Integer.MAX_VALUE;
        p.getSkills().setLevel(Skill.WOODCUTTING.id(),level);
        if (coins>0) check(p.getCarriedItems().getInventory().add(new Item(ItemId.COINS.id(),coins)),"pass funds");
        return p;
    }

    private static void interact(CurrentCombatHarness h, Player p, Npc npc, int... choices) throws Exception {
        if (npc!=null) {
            h.server().getPluginHandler().handlePlugin(TalkNpcTrigger.class,p,new Object[]{p,npc});
        } else {
            GameObject gate=h.world().getRegionManager().findInteractionScenery(Point.location(560,472),p);
            h.server().getPluginHandler().handlePlugin(OpLocTrigger.class,p,new Object[]{p,gate,"open"});
        }
        int answered=0;
        for(int tick=0; tick<110; tick++) {
            if(p.getMenuHandler()!=null && p.getOption()==-1) {
                check(answered<choices.length,"unexpected menu");
                int choice=choices[answered++];
                String reply=p.getMenuHandler().getOption(choice);
                check(reply!=null,"missing dialogue option "+choice);
                if(answered==1 && choice==2) check(reply.contains("stop having to pay"),"buyout question");
                if(answered==2 && choices[0]==2)
                    check(p.getMenuHandler().getOption(0).contains("100,000"),"confirm full price");
                if(answered==1 && choice==0) check(p.getMenuHandler().getOptions().length==2,"no repeat offer");
                p.getMenuHandler().handleReply(choice,reply);
            }
            p.setHasMoved(false);
            h.advanceOneCombatTick();
        }
        check(answered==choices.length && !p.isBusy(),"complete pass interaction");
    }

    private static void pass(CurrentCombatHarness h) throws Exception {
        Npc owner=h.world().getNpc(NpcId.MCGRUBOR.id(),550,565,449,461);
        check(owner!=null,"guild owner");
        int gold=ItemId.COINS.id(), wood=Skill.WOODCUTTING.id();
        Player p=shopper(h,54,100000);
        interact(h,p,owner,2);
        check(p.getCarriedItems().getInventory().countId(gold)==100000,"low level keeps coins");
        h.logout(p);
        p=shopper(h,55,99999);
        interact(h,p,owner,2,0);
        check(p.getCarriedItems().getInventory().countId(gold)==99999,"short by one");
        interact(h,p,owner,2,1);
        h.logout(p);
        p=shopper(h,55,101000);
        interact(h,p,owner,2,1);
        check(p.getCarriedItems().getInventory().countId(gold)==101000,"declined");
        interact(h,p,owner,2,0);
        check(p.getCarriedItems().getInventory().countId(gold)==1000,"charged once");
        check(!p.getCache().hasKey("ice_crystal_farm_paid"),"private farm excluded");
        java.util.Map<String,Object> saved=new java.util.HashMap<>(p.getCache().getCacheMap());
        interact(h,p,owner,0,0);
        check(p.accessingBank(),"chest opened");
        check(p.getCarriedItems().getInventory().countId(gold)==0,"chest still charges");
        h.logout(p);
        for(boolean direct:new boolean[]{false,true}) {
            p=h.player("pass test",560,473);
            h.recordOutgoingPackets(p);
            p.getCache().getCacheMap().putAll(saved);
            p.getSkills().setLevel(wood,54);
            interact(h,p,null);
            check(p.getY()==473,"pass preserves level check");
            p.getSkills().setLevel(wood,55);
            if(direct) {
                Npc guard=h.world().getNpc(NpcId.FORESTER_WOODCUTTING_GUILD.id(),559,562,473,474);
                check(guard!=null,"forester present");
                interact(h,p,guard,0);
            } else interact(h,p,null);
            check(p.getY()==472,"restored pass admits without money");
            h.logout(p);
        }
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness(); PvpSqliteLog logs = new PvpSqliteLog(h.server())) {
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            h.server().getConfig().WANT_WOODCUTTING_GUILD = true;
            h.installDefaultPlugin(new Default());
            h.installPlugin(TalkNpcTrigger.class,new WoodcuttingGuild());
            visit(h,54,1000,false,1,false);
            visit(h,55,999,false,1,false);
            visit(h,55,1000,false,3,false);
            visit(h,55,1000,false,2,false);
            visit(h,55,1000,true,2,false);
            visit(h,55,1234,false,1,true);
            pass(h);
            Player p = h.player("fence test",539,445);
            h.recordOutgoingPackets(p);
            h.installPlugin(OpBoundTrigger.class, new TreeGnomeVillage());
            p.getSkills().setLevel(Skill.WOODCUTTING.id(), 1);
            Point opening = Point.location(540,445);
            for (int landing : new int[]{540,539}) {
                GameObject panel = p.getViewArea().getWallObjectWithDir(opening,1);
                check(panel != null && panel.getID()==101,"loose panel present and closed");
                h.server().getPluginHandler().handlePlugin(OpBoundTrigger.class,p,new Object[]{p,panel,0});
                for (int tick=0; tick<20; tick++) {
                    p.setHasMoved(false);
                    h.advanceOneCombatTick();
                }
                check(p.getX()==landing && p.getY()==445 && !p.isBusy(),"free fence crossing to "+landing);
            }
            System.out.println("PASS Woodcutting Guild admission, toll, permanent pass, chest and fence");
        }
    }
}
