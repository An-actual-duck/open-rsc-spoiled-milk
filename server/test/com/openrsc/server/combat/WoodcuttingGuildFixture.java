package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.plugins.authentic.defaults.Default;
import com.openrsc.server.plugins.authentic.quests.members.TreeGnomeVillage;
import com.openrsc.server.plugins.custom.misc.WoodcuttingGuild;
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
            Player p = h.player("fence test",539,445);
            // Exercise old saves too, even after the map replaces the panel with ordinary fencing.
            GameObject panel = new GameObject(h.world(),Point.location(540,445),101,1,1);
            panel.setInitialLocation(Point.location(540,445));
            TreeGnomeVillage plugin = new TreeGnomeVillage();
            check(plugin.blockOpBound(p,panel,0),"old map fence handled");
            plugin.onOpBound(p,panel,0);
            check(p.getX()==539 && !p.isBusy(),"no loose fence bypass");
            System.out.println("PASS Woodcutting Guild admission, toll, fee question and fence");
        }
    }
}
