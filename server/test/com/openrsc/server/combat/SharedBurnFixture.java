package com.openrsc.server.combat;

import com.openrsc.server.content.Burn;
import com.openrsc.server.content.Burn.Effect;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

public final class SharedBurnFixture {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static GameTickEvent timer(Npc n) {
        return n.getAttribute("shared_burn_event", null);
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            Player a=h.player("fireone",450,450), b=h.player("firetwo",451,450);
            Npc n=h.npc(3,450,451);
            n.getSkills().setTemporaryLevelAndMaxStat(3,500,500,false);
            Burn.apply(a,n,Effect.SPELL,3);
            GameTickEvent first=timer(n);
            int flashes=0;
            check(n.getUpdateFlags().getCombatEffects().isEmpty(),"no flame on application");
            for(int tier=3; tier>0; tier--) {
                for(int hit=1; hit<=3; hit++) {
                    int hp=n.getLevel(3);
                    first.doRun();
                    check(Burn.level(n)==tier && n.getLevel(3)==hp,"no early hit");
                    first.doRun();
                    check(n.getLevel(3)==hp-tier,"damage per tier");
                    check(n.getUpdateFlags().getCombatEffects().size()==++flashes
                        && n.getUpdateFlags().getCombatEffect().get().getEffectType()
                        ==com.openrsc.server.model.entity.update.CombatEffect.BURN_PULSE,"one flame per pulse");
                }
                check(Burn.level(n)==tier-1,"three pulses per tier");
            }
            check(timer(n)==null && n.getLevel(3)==482,"18 damage, extinguished");
            Burn.apply(a,n,Effect.SPELL,3);
            GameTickEvent fire=timer(n);
            for(int i=0;i<7;i++) fire.doRun();
            check(Burn.level(n)==2 && fire.getTicksBeforeRun()==1,"decayed");
            Burn.apply(a,n,Effect.SPELL,3);
            check(timer(n)==fire && Burn.level(n)==3 && fire.getTicksBeforeRun()==1,"refresh without delay");
            fire.doRun();
            check(n.getLevel(3)==470,"refresh hits on time");
            Burn.apply(a,n,Effect.SPELL,1);
            check(Burn.level(n)==3,"weaker recast keeps peak");
            Burn.apply(a,n,Effect.WEAPON,1);
            Burn.apply(a,n,Effect.WEAPON,1);
            check(Burn.level(n)==4,"second effect counts only once");
            Burn.apply(b,n,Effect.SPELL,3);
            check(Burn.level(n)==5,"another player, same spell");
            for(int i=0;i<6;i++) fire.doRun();
            check(Burn.level(n)==4,"shared decay");
            Burn.apply(a,n,Effect.WEAPON,1);
            check(Burn.level(n)==5,"weak contributor restores peak");
            Burn.apply(b,n,Effect.WEAPON,1);
            Burn.apply(a,n,Effect.AMMUNITION,1);
            check(Burn.level(n)==6 && timer(n)==fire,"one fire capped at six");
            b.advanceCombatLifecycle();
            int hp=n.getLevel(3);
            fire.doRun();fire.doRun();
            check(n.getLevel(3)==hp-5,"invalid contributor removed, valid fire survives");
            for(int i=0;i<28;i++) fire.doRun();
            check(timer(n)==null,"shared fire expires");
            Burn.apply(a,n,Effect.WEAPON,1);
            check(Burn.level(n)==1,"new fire has no memory");
            n.extinguish();
            check(Burn.level(n)==0 && timer(n)==null,"explicit cleanup");
            h.server().getConfig().WANT_PVP=true;
            h.server().getConfig().USES_PK_MODE=false;
            Player caster=CurrentPvpFoundationCharacterization.player(h,"burncast",180,425,false);
            Player victim=CurrentPvpFoundationCharacterization.player(h,"burnvictim",181,425,false);
            Burn.apply(caster,victim,Effect.SPELL,3);
            check(Burn.level(victim)==3,"valid PvP fire");
            com.openrsc.server.content.status.ActiveStatusEntry status=victim.getActivePotionEffectStatuses()
                .stream().filter(row -> row.getStableKey().equals("combat:burn")).findFirst().get();
            check(status.getRank()==3 && status.getRemainingSeconds()==4
                && status.getRemainingCounter()==12,"stage and total seconds");
            GameTickEvent pvp=victim.getAttribute("shared_burn_event",null);
            victim.setLocation(com.openrsc.server.model.Point.location(181,427),false);
            pvp.run();
            check(Burn.level(victim)==0 && victim.getLevel(3)==250,"no damage beyond PvP boundary");
            System.out.println("PASS shared Burn cadence, damage, refresh, ownership, cap and reset");
        }
    }
}
