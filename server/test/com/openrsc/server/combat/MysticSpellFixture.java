package com.openrsc.server.combat;

import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.content.*;
import com.openrsc.server.content.npccombat.*;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.entity.npc.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.net.rsc.handlers.SpellClassification;

/** Run in the canonical combat harness on a disposable, flat map. */
final class MysticSpellFixture {
    private static void check(boolean value, String detail) {
        if (!value) throw new AssertionError(detail);
    }

    private static Player player(CurrentCombatHarness h, String name, int x) {
        Player p = h.player(name, x, 455);
        p.getCache().store("setting_auto_retaliate", false);
        p.getSkills().setTemporaryLevelAndMaxStat(3, 500, 500, false);
        return p;
    }

    // Fix the roll to isolate the spell's secondary effect from the target's defense.
    private static void hit(Npc n, Player p, NpcMagicElement element, int damage) {
        ProjectileLaunchSpecification spec = ProjectileLaunchSpecification.builder(
            ProjectileLaunchSpecification.Producer.NPC_MAGIC, damage, 1)
            .magicElement(element).elementalImpact(SpellClassification.impact(MysticSpells.select(n, element))).build();
        new ProjectileEvent(n.getWorld(), n, p, spec).action();
    }

    static void verify(CurrentCombatHarness h, NpcId[] samurai) throws Exception {
        h.openCombatProjectileRectangle(454,466,452,460);
        Npc head = new Npc(h.world(), NpcId.HEADMISTRESS_CHIYO.id(), 440, 440, 0);
        check(head.getDef().getName().equals("Headmistress Chiyo") && head.getDef().combatLevel == 0
            && !head.getDef().attackable && !head.getDef().aggressive, "Institute head must remain noncombat");
        for (NpcMagicElement element : NpcMagicElement.values()) {
            check(MysticSpells.select(head, element) == null, "Headmistress has no combat spellbook");
        }
        NpcId[] ids = {NpcId.APPRENTICE_MYSTIC, NpcId.LEARNED_MYSTIC, NpcId.ENLIGHTENED_MYSTIC};
        Spells[][] books = {{Spells.WIND_BOLT, Spells.THUNDER_BALL},
            {Spells.EARTH_BLAST, Spells.WATER_BOLT, Spells.ACID_FROG},
            {Spells.FIRE_WAVE, Spells.ICE_CRYSTAL, Spells.THUNDER_STRIKE}};
        int[][] tiers = {{2,1}, {3,2,2}, {4,3,3}};
        Npc[] ranks = new Npc[3];
        Player a = player(h,"mystic test",461);
        for (int i=0; i<3; i++) {
            Npc n = ranks[i] = h.npc(ids[i].id(),455,455);
            Npc guard = new Npc(h.world(), samurai[i].id(),455,455,5);
            NpcCombatProfile profile = NpcCombatProfile.resolve(n);
            check(n.getDef().combatLevel == guard.getDef().combatLevel && n.getDef().hits == guard.getDef().hits
                && n.getDef().attackable && !n.getDef().aggressive, "Mystic rank " + i);
            check(profile.getStyle() == NpcAttackStyleProfile.PURE_MAGIC && n.getMeleeOffense() == 0
                && n.getRangedOffense() == 0 && n.getMagicOffense() == guard.getMeleeOffense(), "Mage power " + i);
            java.util.List<NpcMagicElement> elements = CanonicalNpcCombat.definition(n).elements();
            check(elements.size() == books[i].length, "Spell count");
            for (int j=0; j<elements.size(); j++) {
                NpcMagicElement element = elements.get(j);
                Spells spell = books[i][j];
                ProjectileLaunchSpecification spec = MysticSpells.launch(n,a,element,AttackCommitment.normal());
                int effect = SpellClassification.getSpellImpactEffect(spell);
                check(MysticSpells.select(n,element) == spell && spec.getElementalImpact().tier == tiers[i][j]
                    && spec.getElementalImpact().element.name().equals(element.name()), "Spell selection " + spell);
                check(spec.getProjectileType() == SpellClassification.getSpellProjectileVisual(spell)
                    && spec.getImpactEffectType() == effect
                    && spec.shouldShowProjectile() == SpellClassification.shouldShowSpellProjectile(spell,effect),
                    "Player presentation " + spell);
            }
            check(!n.getBehavior().tryCanonicalProjectileAttack(a), "Out of range");
            for (int distance : new int[]{5,1}) {
                a.setLocation(Point.location(455+distance,455));
                int before = n.getUpdateFlags().getCombatEffects().size();
                check(n.getBehavior().tryCanonicalProjectileAttack(a) && !CanonicalNpcCombat.ready(n)
                    && n.getBehavior().tryCanonicalProjectileAttack(a), "Cast then hold " + i);
                java.util.List<CombatEffect> effects = n.getUpdateFlags().getCombatEffects();
                check(effects.size()==before+1, "One casting pose " + i);
                CombatEffect pose = effects.get(before);
                check(pose.getHeldLayer()==0 && pose.getEffectType()>=CombatEffect.ATTACK_POSE_BASE
                    && pose.getEffectType()<CombatEffect.ATTACK_POSE_BASE+8, "Empty-handed strike " + i);
                for (int tick=0; tick<5; tick++) h.advanceOneCombatTick();
            }
            a.setLocation(Point.location(461,455));
        }
        h.logout(a);
        a = player(h,"spell target",459);
        Player b = player(h,"spell splash",460);
        Npc villager = h.npc(11,460,455);
        int hp = villager.getLevel(3);
        h.random().reset(2);
        h.random().scriptDoubles(0.0);
        hit(ranks[0],a,NpcMagicElement.THUNDER,20);
        check(b.getLevel(3)==495,"Thunder I " + b.getLevel(3));
        h.random().reset(2);
        h.random().scriptDoubles(0.0);
        hit(ranks[2],a,NpcMagicElement.THUNDER,20);
        check(a.getLevel(3)==450 && b.getLevel(3)==475,"Thunder III A-B-A-B");
        hit(ranks[1],a,NpcMagicElement.WATER,5);
        check(b.getLevel(3)==472 && villager.getLevel(3)==hp,"Water II rounded splash");
        h.random().reset(2);
        h.random().scriptDoubles(0.0);
        hit(ranks[0],a,NpcMagicElement.AIR,1);
        check(AttackState.commitAttack(a).isSuppressed(),"Wind Bolt stagger");
        hit(ranks[1],a,NpcMagicElement.EARTH,2);
        check(a.getCurrentPoisonPower()==10 && a.getPoisonMaxPower()==20 && Slow.tier(a)==1,"Earth III");
        hit(ranks[1],b,NpcMagicElement.ACID,2);
        check(b.getCurrentPoisonPower()==15 && b.getPoisonMaxPower()==35,"Acid II");
        Player c = player(h,"outer",461);
        new ProjectileEvent(h.world(),ranks[2],a,MysticSpells.launch(ranks[2],a,NpcMagicElement.FIRE,
            AttackCommitment.staggered())).action();
        check(Burn.level(a)==0 && Burn.level(b)==0,"Suppressed fire cannot burn");
        hit(ranks[2],a,NpcMagicElement.FIRE,0);
        check(Burn.level(a)==2 && Burn.level(b)==1 && Burn.level(c)==1 && Burn.level(villager)==0,"Fire IV on zero");
        int before = a.getLevel(3);
        for (int tick=0; tick<2; tick++) h.advanceOneCombatTick();
        check(a.getLevel(3)==before-2,"Fire tick");
        hit(ranks[2],a,NpcMagicElement.ICE,1);
        check(Slow.tier(b)==1 && Slow.tier(c)==0,"Ice III radius");
        h.random().reset(2);
        h.random().scriptDoubles(0.0);
        a.getSkills().setLevel(3,0);
        check(a.tryBeginDeathLifecycle(ranks[2]).isStarted(),"Death transition");
        check(Bleed.severity(ranks[2],c)==3 && Bleed.severity(ranks[2],villager)==0,"Ice III shatter");
        for (Npc n : ranks) n.remove();
        for (int tick=0; tick<3; tick++) h.advanceOneCombatTick();
        check(Burn.level(c)==0 && Bleed.severity(ranks[2],c)==0,"Removed caster");
        System.out.println("PASS Mystic ranks, eight spellbook attacks, visuals, collateral and delayed effects");
    }
}
