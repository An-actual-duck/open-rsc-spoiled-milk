package com.openrsc.server.content;

import com.openrsc.server.content.npccombat.ShutenDoji;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.combat.dot.PeriodicEffectProvenance;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.net.rsc.ActionSender;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Separate three-pulse wound per player/target lifetime. No secondary-hit callbacks. */
public final class Bleed {
    public static final int THRESHOLD_PERCENT=70, PULSE_TICKS=3, PULSES=3;
    private static final String KEY="combat_bleed_wounds";
    private static final class Wounds { final Map<UUID,Wound> bySource=new HashMap<>(); }
    private Bleed() { }

    public static boolean qualifies(AttackRoll roll,int actualDamage) {
        return roll!=null && actualDamage>0 && roll.getWoundMaximum()>0
            && roll.getWoundRoll()>0 && (roll.isCritical()
                || (long)roll.getWoundRoll()*100 >= (long)roll.getWoundMaximum()*THRESHOLD_PERCENT);
    }

    private static boolean alive(Mob m) {
        return m!=null && !m.isRemoved() && !m.killed && m.getLevel(Skill.HITS.id())>0
            && (!(m instanceof Npc)||!((Npc)m).isRespawning())
            && (!(m instanceof Player)||((Player)m).loggedIn());
    }

    /** Call only for a committed, unsuppressed primary attack from a bleed-capable source. */
    public static boolean primaryHit(Mob source,Mob target,int severity,AttackRoll roll,int actualDamage) {
        return primaryHit(source,target,severity,roll,actualDamage,CombatStyle.MELEE);
    }
    public static boolean primaryHit(Mob source,Mob target,int severity,AttackRoll roll,int actualDamage,CombatStyle style) {
        if (ShutenDoji.matches(source) && target instanceof Player && style == CombatStyle.MELEE) {
            return qualifies(roll,actualDamage) && alive(source) && alive(target) && source.sharesSpatialDomain(target)
                && !NonCorporealState.blocks(source,target,CombatHarmNature.NONMAGICAL)
                && applyWound(source,target,2,false,style);
        }
        if(!(source instanceof Player)||severity<1||severity>3||!source.getConfig().WANT_MYWORLD
            ||!qualifies(roll,actualDamage)||!alive(source)||!alive(target)||source==target
            ||!source.sharesSpatialDomain(target)
            ||NonCorporealState.blocks(source,target,CombatHarmNature.NONMAGICAL)
            ||target instanceof Player&&!PlayerPvpCombat.eligible((Player)source,(Player)target,style))return false;
        return applyWound(source,target,severity,false,style);
    }

    /** Shatter rolls once on death. Each shard directly opens a severity III wound. */
    static boolean iceShard(Mob source, Mob target) {
        if (!alive(source) || !alive(target) || source==target || !source.sharesSpatialDomain(target)
                || NonCorporealState.blocks(source,target,CombatHarmNature.NONMAGICAL)
                || source instanceof Npc && !(target instanceof Player)
                || source instanceof Player && target instanceof Player
                    && !PlayerPvpCombat.eligible((Player)source,(Player)target,CombatStyle.MAGIC))
            return false;
        return applyWound(source,target,3,false,CombatStyle.MAGIC);
    }

    /** Stirge gimmick: every positive primary hit escalates its own wound; no player roll threshold. */
    public static boolean stirgeHit(Npc source,Player target) {
        if(!com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(source)
            ||com.openrsc.server.content.monsterslayer.StirgeCombat.protectedByBugOff(target)
            ||!alive(source)||!alive(target)||!source.sharesSpatialDomain(target)
            ||NonCorporealState.blocks(source,target,CombatHarmNature.NONMAGICAL))return false;
        boolean applied=applyWound(source,target,1,true,CombatStyle.MELEE);
        if(applied) ActionSender.sendActivePotionEffects(target);
        return applied;
    }

    /** One HUD timer for all Stirge wounds. Reopening restores pulses without resetting the next tick. */
    public static int stirgeSeconds(Player target) {
        synchronized(target) {
            Wounds wounds=target.getAttribute(KEY,null);
            if(wounds==null)return 0;
            long ticks=0;
            for(Wound wound:wounds.bySource.values()) {
                if(!com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(wound.sourceSession)
                    || !wound.isRunning() || !wound.valid(wound.sourceSession))continue;
                long next=Math.max(1,wound.getTicksBeforeRun());
                ticks=Math.max(ticks,next+(wound.remaining-1)*PULSE_TICKS);
            }
            return (int)((ticks*target.getConfig().GAME_TICK+999)/1000);
        }
    }
    private static boolean applyWound(Mob source,Mob target,int severity,boolean escalating,CombatStyle style) {
        synchronized(target) {
            Wounds wounds=target.getAttribute(KEY,null);
            if(wounds==null){wounds=new Wounds();target.setAttribute(KEY,wounds);}
            Wound existing=wounds.bySource.get(source.getUUID());
            if(existing!=null&&existing.isRunning()&&existing.valid(source)) {
                existing.remaining=PULSES;existing.style=style;
                existing.severity=escalating?Math.min(3,existing.severity+1):Math.max(existing.severity,severity);
                if(source instanceof Player)((Player)source).message("You reopen the wound");
                else if(!escalating) ((Player)target).message(ShutenDoji.matches(source)
                    ? "The flail reopens your wound!" : "Ice shards reopen your wound!");
                else ((Player)target).message("Your Stirge Bite worsens (severity "+existing.severity+").");
                showWound(target);
                return true;
            }
            if(existing!=null)existing.stop();
            Wound wound=new Wound(source,target,severity,style);
            if(!target.getWorld().getServer().getGameEventHandler().add(wound))return false;
            wounds.bySource.put(source.getUUID(),wound);
            if(source instanceof Player)((Player)source).message(severity==1?"You open up a minor wound":severity==2?"You open up a wound":"You open up a sizable wound");
            else if(!escalating) ((Player)target).message(ShutenDoji.matches(source)
                    ? "The flail leaves you bleeding!" : "Ice shards leave you bleeding!");
            else ((Player)target).message("A Stirge Bite leaves you bleeding!");
            showWound(target);
            return true;
        }
    }
    private static void showWound(Mob target) {
        target.getUpdateFlags().setCombatEffect(new com.openrsc.server.model.entity.update.CombatEffect(
            target,com.openrsc.server.model.entity.update.CombatEffect.BLEED_WOUND));
    }
    public static void clearStirgeWounds(Player target) {
        synchronized(target) {
            Wounds wounds=target.getAttribute(KEY,null);
            if(wounds!=null)for(Wound wound:new java.util.ArrayList<Wound>(wounds.bySource.values()))
                if(com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(wound.sourceSession))wound.finish();
        }
    }
    public static int severity(Mob source,Mob target) {
        synchronized(target){Wounds wounds=target.getAttribute(KEY,null);Wound wound=wounds==null?null:wounds.bySource.get(source.getUUID());return wound==null?0:wound.severity;}
    }

    public static int activeWounds(Mob target) {
        synchronized(target) {
            Wounds wounds=target.getAttribute(KEY,null);
            return wounds==null?0:wounds.bySource.size();
        }
    }

    public static void clear(Mob target) {
        synchronized(target) {
            Wounds wounds=target.getAttribute(KEY,null);
            target.removeAttribute(KEY);
            if(wounds==null)return;
            boolean hadBite=false;
            for(Wound wound:wounds.bySource.values()) {
                hadBite |= com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(wound.sourceSession);
                wound.stop();
            }
            if(hadBite && target instanceof Player && ((Player)target).loggedIn())
                ActionSender.sendActivePotionEffects((Player)target);
        }
    }

    private static final class Wound extends GameTickEvent {
        private final Mob target;
        private final UUID sourceId;
        private final Mob sourceSession;
        private final long sourceLife,targetLife;
        private int severity,remaining=PULSES;
        private CombatStyle style;
        Wound(Mob source,Mob target,int severity,CombatStyle style) {
            super(target.getWorld(),target,PULSE_TICKS,"Bleed wound",DuplicationStrategy.ALLOW_MULTIPLE);
            this.target=target;sourceSession=source;sourceId=source.getUUID();sourceLife=source.getCombatLifecycle();
            targetLife=target.getCombatLifecycle();this.severity=severity;this.style=style;
        }
        boolean valid(Mob source) {
            return source==sourceSession&&alive(source)&&alive(target)&&source.getCombatLifecycle()==sourceLife
                &&target.getCombatLifecycle()==targetLife&&source.sharesSpatialDomain(target)
                &&(!(source instanceof Player)||!(target instanceof Player)||PlayerPvpCombat.eligible((Player)source,(Player)target,style))
                &&(!com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(source)||!(target instanceof Player)||!com.openrsc.server.content.monsterslayer.StirgeCombat.protectedByBugOff((Player)target));
        }
        private void finish() {
            stop();
            Wounds wounds=target.getAttribute(KEY,null);
            if(wounds!=null&&wounds.bySource.get(sourceId)==this) {
                wounds.bySource.remove(sourceId);
                if(target instanceof Player && ((Player)target).loggedIn()
                    && com.openrsc.server.content.monsterslayer.StirgeCombat.isStirge(sourceSession)
                    && !com.openrsc.server.content.monsterslayer.StirgeCombat.protectedByBugOff((Player)target))
                    ActionSender.sendActivePotionEffects((Player)target);
                if(wounds.bySource.isEmpty())target.removeAttribute(KEY);
            }
        }
        public void run() {
            synchronized(target) {
                Mob source=sourceSession instanceof Player?getWorld().getPlayerByUUID(sourceId):sourceSession;
                Wounds wounds=target.getAttribute(KEY,null);
                if(wounds==null||wounds.bySource.get(sourceId)!=this||!valid(source)) {finish();return;}
                int low=2*severity-1;
                int damage=source instanceof Player?CombatLuck.higher((Player)source,getWorld().getServer().getCombatRandom(),
                    () -> getWorld().getServer().getCombatRandom().nextIntInclusive(low,low+2))
                    :getWorld().getServer().getCombatRandom().nextIntInclusive(low,low+2);
                DamageResult result=getWorld().getServer().getResolvedDamageTransaction().apply(
                    DamageRequest.resolvedLegacy(source,target,DamageRequest.SourceCategory.DOT,"bleed-wound",
                        com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target,damage))
                        .periodicProvenance(source instanceof Player?PeriodicEffectProvenance.player(sourceId):PeriodicEffectProvenance.npc(sourceId,sourceLife))
                        .eventId(getUUID()).style(style).harmNature(CombatHarmNature.NONMAGICAL)
                        .hitSplatType(HitSplat.TYPE_BLEED).build());
                if(target instanceof Npc&&source instanceof Player)((Npc)target).addCombatDamage((Player)source,result.getActualDamage());
                else {ActionSender.sendStat((Player)target,Skill.HITS.id());if(source instanceof Player)PlayerPvpCombat.recordPrimaryDamage(source,(Player)target,result.getActualDamage());}
                com.openrsc.server.content.monsterslayer.StirgeCombat.drink(source,result.getActualDamage());
                if(result.isTargetTerminal()) {
                    finish();source.setKillType(style==CombatStyle.MAGIC?KillType.MAGIC:style==CombatStyle.RANGED?KillType.RANGED:KillType.COMBAT);target.killedBy(source);return;
                }
                if(--remaining<=0)finish();
            }
        }
    }
}
