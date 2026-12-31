package com.openrsc.server.content;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.monsterslayer.DarkBeastCombat;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.runtime.GameRandom;
import com.openrsc.server.util.rsc.CombatEffectUtil;
import java.util.List;
import java.util.UUID;

/** Immutable launch data. Shared by players and NPCs casting a spellbook spell. */
public final class ElementalImpact {
    public enum Element { FIRE, WATER, AIR, EARTH, THUNDER, ACID, WOOD, ICE }
    public final Element element;
    public final int tier;

    public ElementalImpact(Element element, int tier) {
        boolean dual = element == Element.THUNDER || element == Element.ACID || element == Element.WOOD || element == Element.ICE;
        if (element == null || tier < 1 || tier > (dual ? 3 : 4))
            throw new IllegalArgumentException("Invalid elemental spell");
        this.element = element;
        this.tier = tier;
    }

    /** Returns true only when a returning chain already settled the primary's death. */
    public boolean resolve(Mob caster, Mob primary, DamageResult hit, UUID event) {
        if (hit == null || hit.isAttackSuppressed() || hit.getRequest().getSource() != caster
                || hit.getRequest().getTarget() != primary || hit.getRequest().getStyle() != CombatStyle.MAGIC
                || hit.getRequest().getSourceCategory() != DamageRequest.SourceCategory.ACTOR
                || !live(caster) || !caster.sharesSpatialDomain(primary)) return false;
        int actual = hit.getActualDamage();
        if (actual <= 0 && (element != Element.FIRE || tier == 1)) return false;
        int full = hit.getRequest().getResolvedDamage();
        GameRandom random = caster.getWorld().getServer().getCombatRandom();
        switch (element) {
            case FIRE:
                if (live(primary)) Burn.apply(caster,primary,Burn.Effect.SPELL,tier == 4 ? 2 : 1);
                if (tier >= 3) for (Mob enemy : nearby(caster,primary,tier-2)) {
                    if (caster instanceof Player && enemy instanceof Player) {
                        ((Player)caster).setSkulledOn((Player)enemy);
                        enemy.setCombatTimer();
                    }
                    Burn.apply(caster,enemy,Burn.Effect.SPELL,1);
                }
                break;
            case WATER:
                for (Mob enemy : nearby(caster,primary,tier == 4 ? 2 : 1))
                    damage(caster,primary,enemy,quarter(full,tier),"water-splash",event);
                break;
            case THUNDER:
                if (CombatLuck.roll(caster,0.5,random)) return chain(caster,primary,full,event,random);
                break;
            case ICE:
                if (live(primary)) Slow.ice(caster,primary,tier);
                if (tier >= 2) for (Mob enemy : nearby(caster,primary,1)) {
                    if (caster instanceof Player && enemy instanceof Player) {
                        ((Player)caster).setSkulledOn((Player)enemy);
                        enemy.setCombatTimer();
                    }
                    Slow.ice(caster,enemy,tier);
                }
                break;
            case EARTH:
                if (live(primary)) {
                    poison(caster,primary,tier == 4 ? 15 : 10,Math.max(1,tier-1)*10);
                    if (tier >= 2) Slow.apply(primary,Slow.CAP_ONE-Slow.power(primary),Slow.CAP_ONE);
                }
                break;
            case ACID:
                if (live(primary)) poison(caster,primary,5+tier*5,5+tier*15);
                break;
            case AIR:
                if (live(primary) && CombatLuck.roll(caster,tier/10.0,random)) primary.applyStagger(1);
                break;
            case WOOD:
                if (caster instanceof Player && live(primary) && CombatLuck.roll(caster,(tier+1)/10.0,random))
                    Entangle.apply((Player)caster,primary,tier);
                break;
        }
        return false;
    }

    private static void poison(Mob caster, Mob target, int amount, int cap) {
        if (target instanceof Player && ((Player)target).isAntidoteProtected()) return;
        target.applyPoison(amount,cap,caster);
    }

    private static int quarter(int amount,int quarters) {
        return (int)((amount*(long)quarters+3)/4);
    }

    private static List<? extends Mob> nearby(Mob caster,Mob center,int radius) {
        if (caster instanceof Npc) {
            // Each jump originates at its last victim, including when it jumps back to the primary.
            List<Player> targets = new java.util.ArrayList<>();
            for (Player player : center.getViewArea().getPlayersInView()) {
                if (player != center && live(player) && caster.sharesSpatialDomain(player)
                        && center.withinRange(player,radius) && !player.isInvisibleTo(caster)
                        && !player.isInvulnerableTo(caster)
                        && PathValidation.checkEnemyCombatProjectilePath(center.getWorld(),
                            center.getWorldLocation(),player.getWorldLocation())) targets.add(player);
            }
            return targets;
        }
        if (center instanceof Player)
            return CombatEffectUtil.findPlayerOwnedPvpSplashTargets((Player)caster,(Player)center,radius);
        List<Npc> enemies = new java.util.ArrayList<>(
            CombatEffectUtil.findPlayerOwnedNpcSplashTargets((Player)caster,(Npc)center,radius));
        enemies.removeIf(n -> !live(n) || !caster.sharesSpatialDomain(n));
        return enemies;
    }

    static void shatter(Mob caster, Mob center) {
        if (!live(caster) || !caster.sharesSpatialDomain(center)
                || !CombatLuck.roll(caster,0.25,caster.getWorld().getServer().getCombatRandom())) return;
        for (Mob enemy : nearby(caster,center,2)) {
            if (!Bleed.iceShard(caster,enemy)) continue;
            if (caster instanceof Player && enemy instanceof Player) {
                ((Player)caster).setSkulledOn((Player)enemy);
                enemy.setCombatTimer();
            }
            enemy.getUpdateFlags().setProjectile(new Projectile(center,enemy,Projectile.ICICLE_SHOT));
            // The source may already be gone from the viewer's roster by the next update.
            enemy.getUpdateFlags().setCombatEffect(new com.openrsc.server.model.entity.update.CombatEffect(
                enemy, com.openrsc.server.model.entity.update.CombatEffect.ICE_CRYSTAL));
        }
    }

    private boolean chain(Mob caster,Mob primary,int full,UUID event,GameRandom random) {
        Mob anchor = primary;
        boolean settled = false;
        for (int hop=0; hop<tier && live(caster); hop++) {
            List<? extends Mob> candidates = nearby(caster,anchor,tier == 3 ? 3 : 2);
            if (candidates.isEmpty()) break;
            Mob next = candidates.get(random.nextInt(candidates.size()));
            next.getUpdateFlags().setProjectile(new Projectile(anchor,next,ChaosChainLightningProc.projectileForHop(hop)));
            damage(caster,anchor,next,quarter(full,tier-hop),"thunder-chain",event);
            if (next == primary && !live(primary)) settled = true;
            anchor = next;
        }
        return settled;
    }

    static boolean live(Mob mob) {
        return !mob.killed && !mob.isRemoved() && mob.getLevel(Skill.HITS.id()) > 0
            && (mob instanceof Player ? ((Player)mob).loggedIn() : !((Npc)mob).isRespawning());
    }

    /** Direct settlement only. No projectile hit hooks, item rolls, or recursive spells. */
    static int damage(Mob caster,Mob anchor,Mob target,int amount,String key,UUID event) {
        if (amount <= 0 || !live(caster) || !live(target) || !caster.sharesSpatialDomain(target)) return 0;
        if (caster instanceof Player && target instanceof Player && anchor != null)
            return PlayerPvpCombat.secondaryDamage((Player)caster,anchor,(Player)target,amount,
                CombatStyle.MAGIC,key,event,AttackRoll.normal(amount));
        DamageRequest request = DamageRequest.resolvedLegacy(caster,target,DamageRequest.SourceCategory.OWNED_EFFECT,
            key,DarkBeastCombat.mitigate(target,amount)).style(CombatStyle.MAGIC).eventId(event)
            .harmNature(CombatHarmNature.MAGICAL).hitSplatType(HitSplat.TYPE_STANDARD).build();
        DamageResult result = target.getWorld().getServer().getResolvedDamageTransaction().apply(request);
        int dealt = result.getActualDamage();
        if (target instanceof Npc) {
            if (caster instanceof Player) ((Npc)target).addMageDamage((Player)caster,dealt);
        }
        else if (!result.isPvpSafetyBlocked()) {
            if (caster instanceof Player) PlayerPvpCombat.recordPrimaryDamage(caster,(Player)target,dealt);
            ActionSender.sendStat((Player)target,Skill.HITS.id());
        }
        if (result.isTargetTerminal()) {
            target.setLastCombatState(CombatState.LOST);
            caster.setKillType(KillType.MAGIC);
            target.killedBy(caster);
        }
        return dealt;
    }
}
