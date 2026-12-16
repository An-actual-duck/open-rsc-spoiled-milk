package com.openrsc.server.combat;

import com.openrsc.server.content.*;
import com.openrsc.server.content.ElementalImpact.Element;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

public final class ElementalImpactFixture {
    static void check(boolean test,String message) { if(!test) throw new AssertionError(message); }
    static void cast(CurrentCombatHarness h,Player p,Mob target,Element element,int tier,int damage) {
        ProjectileLaunchSpecification spec=ProjectileLaunchSpecification.builder(
            ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,damage,1)
            .elementalImpact(new ElementalImpact(element,tier)).build();
        new ProjectileEvent(h.world(),p,target,spec).action();
    }
    static Npc enemy(CurrentCombatHarness h,int x) {
        Npc n=h.npc(3,x,450);
        n.getSkills().setTemporaryLevelAndMaxStat(3,500,500,false);
        return n;
    }
    public static void main(String[] args)throws Exception {
        try(CurrentCombatHarness h=new CurrentCombatHarness()) {
            h.openCombatProjectileRectangle(440,460,440,460);
            Player p=h.player("magic",448,450);
            p.getSkills().setTemporaryLevelAndMaxStat(3,300,300,false);
            Npc a=enemy(h,450), b=enemy(h,451);
            h.random().scriptDoubles(0.0);
            cast(h,p,a,Element.THUNDER,3,20);
            check(a.getLevel(3)==470 && b.getLevel(3)==480,"A-B-A-B "+a.getLevel(3)+" "+b.getLevel(3));
            Npc c=enemy(h,452), d=enemy(h,453);
            for(int tier=1;tier<=4;tier++) {
                int before=b.getLevel(3);
                cast(h,p,a,Element.WATER,tier,5);
                check(before-b.getLevel(3)==(tier*5+3)/4,"rounded water");
                check(c.getLevel(3)==(tier==4?495:500)&&d.getLevel(3)==500,"water radius");
            }
            ProjectileLaunchSpecification suppressed=ProjectileLaunchSpecification.builder(
                ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,0,1)
                .elementalImpact(new ElementalImpact(Element.FIRE,4))
                .attackCommitment(AttackCommitment.staggered()).build();
            new ProjectileEvent(h.world(),p,a,suppressed).action();
            check(Burn.level(a)==0 && Burn.level(b)==0,"suppressed cast cannot burn");
            cast(h,p,a,Element.FIRE,1,0);check(Burn.level(a)==0,"Fireball zero");
            cast(h,p,a,Element.FIRE,2,0);check(Burn.level(a)==1 && Burn.level(b)==0,"Claw zero");
            cast(h,p,a,Element.FIRE,3,0);check(Burn.level(b)==1 && Burn.level(c)==0,"Explosion");
            cast(h,p,a,Element.FIRE,4,0);check(Burn.level(a)==2 && Burn.level(c)==1 && Burn.level(d)==0,"Pillar");
            cast(h,p,a,Element.EARTH,1,1);check(a.getCurrentPoisonPower()==10 && Slow.tier(a)==0,"weak poison");
            cast(h,p,a,Element.EARTH,2,1);check(a.getCurrentPoisonPower()==10 && Slow.tier(a)==1,"Slow");
            cast(h,p,a,Element.EARTH,3,1);check(a.getCurrentPoisonPower()==20,"Earth III");
            cast(h,p,a,Element.EARTH,4,1);check(a.getCurrentPoisonPower()==30,"Earth IV");
            for(int tier=1;tier<=3;tier++) {
                Npc acid=enemy(h,453+tier);
                cast(h,p,acid,Element.ACID,tier,1);
                check(acid.getCurrentPoisonPower()==5+5*tier && acid.getPoisonMaxPower()==5+15*tier,"acid "+tier);
            }
            h.random().reset(2);h.random().scriptDoubles(0.0);
            cast(h,p,d,Element.AIR,1,1);
            check(AttackState.commitAttack(d).isSuppressed(),"lost attack");
            for(int i=0;i<5;i++)check(!d.applyStagger(1)&&!AttackState.commitAttack(d).isSuppressed(),"recovery");
            check(d.applyStagger(1),"rearmed");
            System.out.println("PASS real elemental projectile impacts");
            ice(h);
            wood(h);
            pvp(h);
        }
    }
    static void ice(CurrentCombatHarness h) throws Exception {
        Player p=h.player("shards",444,450);
        Npc a=enemy(h,445), b=enemy(h,446), c=enemy(h,447), d=enemy(h,448);
        cast(h,p,a,Element.ICE,1,0);
        check(Slow.tier(a)==0,"zero damage ice");
        cast(h,p,a,Element.ICE,1,2);
        check(Slow.tier(a)==1 && Slow.tier(b)==0,"single ice");
        cast(h,p,a,Element.ICE,2,2);
        check(Slow.tier(a)==1 && Slow.tier(b)==1 && Slow.tier(c)==0,"area ice");
        cast(h,p,a,Element.ICE,3,2);
        check(Slow.tier(a)==1 && Slow.tier(b)==1 && Slow.tier(c)==0,"crystal");
        h.random().scriptDoubles(0.0);
        a.getSkills().setLevel(3,1);
        cast(h,p,a,Element.ICE,1,2);
        check(Bleed.severity(p,b)==3 && Bleed.severity(p,c)==3 && Bleed.severity(p,d)==0,"shards radius");
        check(c.getLevel(3)==500 && c.getUpdateFlags().hasFiredProjectile(),"visual without extra damage");
        h.random().scriptDoubles(0.25);
        b.getSkills().setLevel(3,1);
        cast(h,p,b,Element.ICE,1,2);
        check(Bleed.severity(p,d)==0,"failed shatter roll");
        for(int i=0;i<3;i++)h.advanceOneCombatTick();
        check(c.getLevel(3)<500,"Bleed pulse");
        Npc edge=enemy(h,442), outer=enemy(h,441);
        cast(h,p,edge,Element.ICE,3,1);
        for(int i=0;i<8;i++)h.advanceOneCombatTick();
        check(Slow.tier(edge)==0,"Ice Slow expired");
        cast(h,p,edge,Element.EARTH,2,1);
        h.random().scriptDoubles(0.0);
        edge.getSkills().setLevel(3,1);
        cast(h,p,edge,Element.ICE,1,2);
        check(Bleed.severity(p,outer)==0,"Earth never restores an expired mark");
        System.out.println("PASS Ice Slow, death shatter, radius, projectiles and Bleed III");
    }

    static void wood(CurrentCombatHarness h) throws Exception {
        Player p=h.player("sap",448,450);
        p.getSkills().setTemporaryLevelAndMaxStat(3,100,200,false);
        Npc n=enemy(h,450);
        h.random().scriptDoubles(0.0);
        cast(h,p,n,Element.WOOD,3,1);
        check(Entangle.rooted(n),"root");
        com.openrsc.server.model.Path path=new com.openrsc.server.model.Path(n,
            com.openrsc.server.model.Path.PathType.WALK_TO_POINT);
        path.addDirect(451,450);
        n.getWalkingQueue().setPath(path);
        check(!n.getWalkingQueue().processNextMovementAndReport() && n.getX()==450,"root blocks actual walk");
        n.resetPath();
        int hp=p.getLevel(3);
        for(int i=0;i<7;i++)h.advanceOneCombatTick();
        check(!Entangle.rooted(n) && n.getLevel(3)==485 && p.getLevel(3)==hp+14,"sap "+p.getLevel(3)+" "+hp+" "+n.getLevel(3));
        h.random().scriptDoubles(0.0);
        cast(h,p,n,Element.WOOD,3,1);
        check(!Entangle.rooted(n),"root immunity");
        for(int i=0;i<5;i++)h.advanceOneCombatTick();
        h.random().scriptDoubles(0.0);
        cast(h,p,n,Element.WOOD,1,1);
        check(Entangle.rooted(n),"root rearmed");
        for(int i=0;i<3;i++)h.advanceOneCombatTick();
        check(!Entangle.rooted(n),"Spore duration");
        Npc middle=enemy(h,451);
        h.random().scriptDoubles(0.0);
        cast(h,p,middle,Element.WOOD,2,1);
        for(int i=0;i<5;i++) h.advanceOneCombatTick();
        check(middle.getLevel(3)==494 && !Entangle.rooted(middle),"Wood Drill five drains");
        Npc weak=enemy(h,449);
        weak.getSkills().setLevel(3,2);
        h.random().scriptDoubles(0.0);
        cast(h,p,weak,Element.WOOD,3,1);
        int health=p.getLevel(3);
        h.advanceOneCombatTick();
        check(p.getLevel(3)==health+1,"overkill grants only remaining HP");
        System.out.println("PASS Wood root and Sap");
    }

    static void pvp(CurrentCombatHarness h) throws Exception {
        try(PvpSqliteLog logs=new PvpSqliteLog(h.server())) {
            h.server().getConfig().WANT_PVP=true;
            h.server().getConfig().USES_PK_MODE=false;
            Player[] party=CurrentPvpFoundationCharacterization.areaPlayers(h,"element");
            Player p=party[0], a=party[1], b=party[2];
            cast(h,p,a,Element.WATER,4,10);
            check(a.getLevel(3)==240 && b.getLevel(3)==240 && party[3].getLevel(3)==250
                && party[4].getLevel(3)==250 && p.getLevel(3)==250,"PvP splash excludes allies");
            cast(h,p,a,Element.FIRE,4,0);
            check(Burn.level(a)==2 && Burn.level(b)==1 && Burn.level(party[3])==0 && Burn.level(party[4])==0,
                "PvP area Burn");
            cast(h,p,a,Element.ICE,3,1);
            check(Slow.tier(a)==1 && Slow.tier(b)==1 && Slow.tier(party[3])==0 && Slow.tier(party[4])==0,
                "allies spared by Ice");
            a.setAntidoteProtection();
            cast(h,p,a,Element.ACID,3,1);
            check(a.getCurrentPoisonPower()==0,"antidote");
            h.random().scriptDoubles(0.0);
            cast(h,p,a,Element.WOOD,2,1);
            check(Entangle.rooted(a),"player rooted");
            check(!AttackState.commitAttack(a).isSuppressed(),"root alone allows attacks");
            check(a.getActivePotionEffectStatuses().stream().anyMatch(r -> r.getStableIdentity()==10 && r.getRank()==1),
                "root HUD");
            a.setLocation(com.openrsc.server.model.Point.location(180,427),false);
            int health=a.getLevel(3);
            Burn.clear(a);
            h.advanceOneCombatTick();
            check(a.getLevel(3)==health && !Entangle.rooted(a),"safe area ends Sap");
            System.out.println("PASS PvP wards, allies and safe boundary");
        }
    }
}
