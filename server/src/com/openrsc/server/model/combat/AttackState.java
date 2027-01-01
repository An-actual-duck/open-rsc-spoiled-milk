package com.openrsc.server.model.combat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.util.rsc.Formulae;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

/** Lifetime-scoped actor authority shared by attack styles, events, and effect sources. */
public final class AttackState {
  private static final String KEY = "shared_attack_state";
  private final CombatParticipantSnapshot lifetime;
  private final StaggerState stagger = new StaggerState();
  private final AttackCadenceState cadence = new AttackCadenceState();

  private AttackState(Mob mob) {
    lifetime = CombatParticipantSnapshot.capture(mob);
  }

  private static AttackState state(Mob mob) {
    synchronized (mob) {
      AttackState state = mob.getAttribute(KEY, null);
      if (state == null || !state.lifetime.matches(mob)) {
        state = new AttackState(mob);
        mob.setAttribute(KEY, state);
      }
      return state;
    }
  }

  private static boolean live(Mob mob) {
    return mob != null
        && !mob.isRemoved()
        && !mob.killed
        && mob.getLevel(Skill.HITS.id()) > 0
        && (!(mob instanceof Npc) || !((Npc) mob).isRespawning())
        && (!(mob instanceof Player) || ((Player) mob).loggedIn());
  }

  public static void appendStatus(Player player, java.util.List<com.openrsc.server.content.status.ActiveStatusEntry> rows) {
    AttackState active = player.getAttribute(KEY, null);
    if (active == null || !active.lifetime.matches(player)) return;
    int pending = active.stagger.pendingAttacks(), recovery = active.stagger.recoveryAttacks();
    if (pending > 0 || recovery > 0)
      rows.add(com.openrsc.server.content.status.ActiveStatusEntry.stagger(pending > 0 ? pending : recovery, pending == 0));
  }

  private static void refresh(Mob mob) {
    if (mob instanceof Player && ((Player)mob).loggedIn())
      com.openrsc.server.net.rsc.ActionSender.sendActivePotionEffects((Player)mob);
  }

  public static boolean stagger(Mob mob, int attacks) {
    synchronized (mob) {
      if (!live(mob) || !state(mob).stagger.apply(attacks)) return false;
      refresh(mob);
      return true;
    }
  }

  public static AttackCommitment commitAttack(Mob mob) {
    return commitAttack(mob, null);
  }

  public static AttackCommitment commitAttack(Mob mob, Mob target) {
    return commitAttack(mob, target, 0);
  }

  public static AttackCommitment commitAttack(Mob mob, Mob target, int heldLayer) {
    return commitAttack(mob, target, heldLayer, CombatEffect.ATTACK_POSE_BASE);
  }

  public static AttackCommitment commitShutenPose(Mob mob, Mob target, boolean fire) {
    return commitAttack(mob, target, 0, fire ? CombatEffect.SHUTEN_FIRE_BASE : CombatEffect.SHUTEN_DRINK_BASE);
  }

  private static AttackCommitment commitAttack(Mob mob, Mob target, int heldLayer, int poseBase) {
    if (!live(mob)) return AttackCommitment.normal();
    synchronized (mob) {
      if (target != null) {
        com.openrsc.server.content.monsterslayer.IceFiendCombat.attacked(mob, target);
        int facing = Formulae.getDirection(mob, target.getX(), target.getY());
        if (facing < 0) facing = mob.getSprite() & 7;
        mob.getUpdateFlags().queueAttackPose(new CombatEffect(mob, poseBase + facing, heldLayer));
      }
      AttackState state = state(mob);
      state.cadence.committed();
      NonCorporealState.attackCommitted(mob);
      boolean changed = state.stagger.pendingAttacks() > 0 || state.stagger.recoveryAttacks() > 0;
      AttackCommitment result = state.stagger.commit();
      if (changed) refresh(mob);
      return result;
    }
  }

  public static int pendingStaggers(Mob mob) {
    synchronized (mob) {
      return state(mob).stagger.pendingAttacks();
    }
  }

  public static int recoveryAttacks(Mob mob) {
    synchronized (mob) {
      return state(mob).stagger.recoveryAttacks();
    }
  }

  public static void clearStagger(Mob mob) {
    synchronized (mob) {
      state(mob).stagger.clear();
      refresh(mob);
    }
  }

  public static void clear(Mob mob) {
    if (mob == null) return;
    synchronized (mob) {
      AttackState old = mob.getAttribute(KEY, null);
      mob.removeAttribute(KEY);
      if (old != null && (old.stagger.pendingAttacks()>0 || old.stagger.recoveryAttacks()>0)) refresh(mob);
    }
  }

  public static boolean ready(Mob mob) {
    return ready(mob, com.openrsc.server.content.Slow.Cadence.MELEE);
  }

  public static boolean ready(Mob mob, com.openrsc.server.content.Slow.Cadence cadence) {
    synchronized (mob) {
      return state(mob)
          .cadence
          .ready(
              mob.getWorld().getServer().getCurrentTick(),
              cadence == com.openrsc.server.content.Slow.Cadence.RECIPROCAL
                  ? 0
                  : com.openrsc.server.content.Slow.tier(mob),
              com.openrsc.server.content.Slow.captured(mob, cadence));
    }
  }

  public static boolean delay(Mob mob, AttackCadenceState.Source source) {
    synchronized (mob) {
      return live(mob) && !com.openrsc.server.content.monsterslayer.MysticDragonArmor.worn(mob)
          && state(mob).cadence.addDelay(mob.getWorld().getServer().getCurrentTick(), source);
    }
  }

  public static boolean hasDelay(Mob mob, AttackCadenceState.Source source) {
    synchronized (mob) {
      return state(mob).cadence.has(source);
    }
  }

  public static long due(Mob mob) {
    synchronized (mob) {
      return state(mob).cadence.due();
    }
  }
}
