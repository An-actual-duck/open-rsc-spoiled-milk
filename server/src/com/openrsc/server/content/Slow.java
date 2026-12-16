package com.openrsc.server.content;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.monsterslayer.MysticDragonArmor;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.CombatParticipantSnapshot;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import java.util.List;

/** Transient shared combat Slow. Only committed combat cadence consumes the tier. */
public final class Slow {
  public static final int POWER_PER_TIER = 10, CAP_BUFFER = 2;
  public static final int CAP_ONE = POWER_PER_TIER + CAP_BUFFER;
  public static final int CAP_TWO = 2 * POWER_PER_TIER + CAP_BUFFER;
  public static final int CAP_THREE = 3 * POWER_PER_TIER + CAP_BUFFER;
  public static final int DECAY_POWER = 2, DECAY_TICKS = 4;
  private static final String KEY = "combat_slow_power";

  private Slow() {}

  private static long tick(Mob mob) {
    return mob.getWorld().getServer().getCurrentTick();
  }

  private static final class State {
    final CombatParticipantSnapshot lifetime;
    int power, cap;
    java.util.UUID iceCaster;
    CombatParticipantSnapshot iceLife;
    long nextDecay;
    GameTickEvent decay;

    State(Mob mob) {
      lifetime = CombatParticipantSnapshot.capture(mob);
      nextDecay = tick(mob) + DECAY_TICKS;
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

  private static void discard(Mob mob, State state) {
    mob.removeAttribute(KEY);
    if (state.decay != null) state.decay.stop();
  }

  /** Settle due decay before any read/application, independent of scheduler callback order. */
  private static State state(Mob mob) {
    if (mob == null) return null;
    State state = mob.getAttribute(KEY, null);
    if (state == null) return null;
    if (!state.lifetime.matches(mob) || !live(mob)) {
      discard(mob, state);
      return null;
    }
    long now = tick(mob);
    if (now >= state.nextDecay) {
      int previous = state.power / POWER_PER_TIER;
      long pulses = (now - state.nextDecay) / DECAY_TICKS + 1;
      // At most sixteen pulses can matter; bound multiplication even after a large clock jump.
      state.power -= (int) Math.min(state.power, Math.min(pulses, CAP_THREE) * DECAY_POWER);
      if (state.power < POWER_PER_TIER) {
        state.iceCaster = null;
        state.iceLife = null;
      }
      if (state.power == 0) discard(mob, state);
      else state.nextDecay += pulses * DECAY_TICKS;
      int current = state.power / POWER_PER_TIER;
      if (previous != current) notifyPlayer(mob);
      if (state.power == 0) return null;
    }
    return state;
  }

  public static int power(Mob mob) {
    State s = state(mob);
    return s == null ? 0 : s.power;
  }

  public static int cap(Mob mob) {
    State s = state(mob);
    return s == null ? 0 : s.cap;
  }

  // Fixed encounter Slow overlays ordinary decaying Slow without adding tiers or consuming its power.
  private static final String AURA = "mystic_armor_aura_tick";
  private static final String CHILL = "ice_fiend_chill_until";

  private static final String FROST_BREATH = "mystic_frost_breath_until";

  private static long remaining(Mob mob, String key) {
    if (!(mob instanceof Player)) return 0;
    Long until = mob.getAttribute(key, null);
    if (until == null) return 0;
    return Math.max(0, until - mob.getWorld().getServer().getGameClock().currentTimeMillis());
  }

  public static boolean chilled(Player player) {
    return remaining(player, CHILL) > 0;
  }

  public static void chill(Player player) {
    timedSlow(player, CHILL);
  }

  public static void frostBreath(Player player) {
    timedSlow(player, FROST_BREATH);
  }

  private static void timedSlow(Player player, String key) {
    if (!live(player) || MysticDragonArmor.worn(player)) return;
    long now = player.getWorld().getServer().getGameClock().currentTimeMillis();
    if (key.equals(CHILL)) ThawingPotion.dissipate(player);
    long until = now + 30_000L;
    if (player.<Long>getAttribute(key, 0L) == until) return;
    boolean first = remaining(player, key) == 0;
    player.setAttribute(key, until);
    if (first && key.equals(CHILL)) player.message("Fiend's Chill delays your attacks by five ticks. Drink hot cocoa to clear it.");
    notifyPlayer(player);
    if (!first) return;
    // A refresh extends the existing timer. Reveal any underlying Slow when the chill ends.
    player.getWorld().getServer().getGameEventHandler().add(new GameTickEvent(
        player.getWorld(), player, 1, "Timed Slow: " + key, DuplicationStrategy.ALLOW_MULTIPLE) {
      @Override public void run() {
        if (player.getAttribute(key, null) == null) { stop(); return; }
        if (!live(player) || remaining(player, key) == 0) {
          player.removeAttribute(key);
          stop();
          notifyPlayer(player);
        }
      }
    });
  }

  public static void clearChill(Player player) {
    player.removeAttribute(CHILL);
  }

  public static void auraPulse(Mob mob) {
    mob.setAttribute(AURA, tick(mob));
  }

  // NPC actions can precede the wearer update. Only the current or preceding pulse counts.
  private static int auraTier(Mob mob) {
    if (mob == null) return 0;
    Long last = mob.getAttribute(AURA, null);
    if (last == null) return 0;
    if (last >= tick(mob) - 1) return 1;
    mob.removeAttribute(AURA);
    return 0;
  }

  public static int tier(Mob mob) {
    if (MysticDragonArmor.worn(mob)) return 0;
    if (remaining(mob, CHILL) > 0) return 5;
    int floor = remaining(mob, FROST_BREATH) > 0 ? 1 : auraTier(mob);
    int protection = mob instanceof Player ? ThawingPotion.tier(ThawingPotion.item((Player) mob)) : 0;
    return Math.max(0, Math.max(power(mob) / POWER_PER_TIER, floor) - protection);
  }

  /** Call once at commitment, never to move a deadline during readiness polling. */
  public static int delay(Mob mob, int baseTicks) {
    return plan(mob, baseTicks).ticks;
  }

  public enum Cadence {
    MELEE,
    RANGED,
    MAGIC,
    RECIPROCAL
  }

  /** Exact immutable tier/tick pair captured by the cadence owner. */
  public static final class Interval {
    public final int ticks, tier;

    private Interval(int ticks, int tier) {
      this.ticks = ticks;
      this.tier = tier;
    }

    public Interval plusTicks(int extra) {
      return new Interval(
          (int) Math.min(Integer.MAX_VALUE, (long) ticks + Math.max(0, extra)), tier);
    }
  }

  public static Interval plan(Mob mob, int baseTicks) {
    int capturedTier = tier(mob);
    return new Interval(
        (int) Math.min(Integer.MAX_VALUE, Math.max(1L, baseTicks) + capturedTier), capturedTier);
  }

  private static final class Deadline {
    final CombatParticipantSnapshot lifetime;
    final long due;

    Deadline(Mob mob, int ticks) {
      lifetime = CombatParticipantSnapshot.capture(mob);
      due = tick(mob) + ticks;
    }
  }

  private static final class IntervalCredit {
    final CombatParticipantSnapshot lifetime;
    final int tier;

    IntervalCredit(Mob mob, int tier) {
      lifetime = CombatParticipantSnapshot.capture(mob);
      this.tier = tier;
    }
  }

  /** Exact Slow credit already included by a cadence owner; it survives pool decay/clear. */
  public static void capture(Mob mob, Cadence cadence, int capturedTier) {
    if (capturedTier < 0) throw new IllegalArgumentException("Negative captured Slow tier");
    synchronized (mob) {
      mob.setAttribute("combat_slow_credit_" + cadence, new IntervalCredit(mob, capturedTier));
    }
  }

  public static int captured(Mob mob, Cadence cadence) {
    synchronized (mob) {
      IntervalCredit credit = mob.getAttribute("combat_slow_credit_" + cadence, null);
      return credit == null || !credit.lifetime.matches(mob) ? 0 : credit.tier;
    }
  }

  /**
   * Preserve committed melee cadence (including unslowed attacks) across retargeting,
   * and slowed commitments independently of the pool.
   */
  public static void commit(Mob mob, Cadence cadence, int adjustedTicks) {
    commit(mob, cadence, adjustedTicks, tier(mob));
  }

  public static void commit(Mob mob, Cadence cadence, int adjustedTicks, int includedTier) {
    synchronized (mob) {
      capture(mob, cadence, includedTier);
      String key = "combat_slow_deadline_" + cadence;
      if (includedTier > 0 || cadence == Cadence.MELEE) mob.setAttribute(key, new Deadline(mob, adjustedTicks));
      else mob.removeAttribute(key);
    }
  }

  public static boolean ready(Mob mob, Cadence cadence) {
    Deadline deadline = mob.getAttribute("combat_slow_deadline_" + cadence, null);
    return deadline == null || !deadline.lifetime.matches(mob) || tick(mob) >= deadline.due;
  }

  static void ice(Player source, Mob target, int rank) {
    apply(target, CAP_ONE - power(target), CAP_ONE);
    if (rank != 3 || tier(target) == 0) return;
    State state = state(target);
    if (state == null || state.power < POWER_PER_TIER) return;
    // One roll per victim, credited to the last Ice Crystal caster.
    state.iceCaster = source.getUUID();
    state.iceLife = CombatParticipantSnapshot.capture(source);
  }

  /** A dying actor has zero HP, so normal live-state queries would discard the mark. */
  public static void onDeath(Mob target) {
    State state = target.getAttribute(KEY, null);
    if (state == null || state.iceCaster == null || !state.lifetime.matches(target)) return;
    Player caster = target.getWorld().getPlayerByUUID(state.iceCaster);
    state.iceCaster = null;
    long elapsed = tick(target) - state.nextDecay;
    long power = state.power - (elapsed < 0 ? 0 : (1 + elapsed / DECAY_TICKS) * DECAY_POWER);
    int protection = target instanceof Player ? ThawingPotion.tier(ThawingPotion.item((Player)target)) : 0;
    if (power / POWER_PER_TIER > protection && !MysticDragonArmor.worn(target)
        && state.iceLife.matches(caster)) ElementalImpact.shatter(caster,target);
  }

  public static void apply(final Mob mob, int amount, int sourceCap) {
    if (!live(mob) || MysticDragonArmor.worn(mob) || amount <= 0 || (sourceCap != CAP_ONE && sourceCap != CAP_TWO && sourceCap != CAP_THREE)) return;
    State existing = state(mob);
    final int oldPower = existing == null ? 0 : existing.power;
    if (existing == null) {
      existing = new State(mob);
      mob.setAttribute(KEY, existing);
      final State created = existing;
      created.decay =
          new GameTickEvent(
              mob.getWorld(), null, 1, "Slow power decay", DuplicationStrategy.ALLOW_MULTIPLE) {
            @Override
            public void run() {
              if (mob.getAttribute(KEY, null) != created) {
                stop();
                return;
              }
              if (state(mob) != created) stop();
            }
          };
      mob.getWorld().getServer().getGameEventHandler().add(created.decay);
    }
    existing.cap = Math.max(existing.cap, sourceCap);
    existing.power = (int) Math.min(existing.cap, (long) existing.power + amount);
    // Tier transitions and visible same-tier top-ups are silent. Capped applications are no-ops.
    if (oldPower != existing.power && existing.power >= POWER_PER_TIER) notifyPlayer(mob);
  }

  private static void notifyPlayer(Mob mob) {
    if (mob instanceof Player) ActionSender.sendActivePotionEffects((Player) mob);
  }

  public static void clear(Mob mob) {
    if (mob == null) return;
    mob.removeAttribute(AURA);
    boolean chilled = mob instanceof Player && mob.getAttribute(CHILL, null) != null;
    if (chilled) clearChill((Player) mob);
    boolean frosted = mob instanceof Player && mob.getAttribute(FROST_BREATH, null) != null;
    if (frosted) mob.removeAttribute(FROST_BREATH);
    State previous = mob.getAttribute(KEY, null);
    if (previous != null) discard(mob, previous);
    // Death can already have marked the actor killed; read raw state to clear its visible HUD.
    if (chilled || frosted || (previous != null && previous.power >= POWER_PER_TIER)) notifyPlayer(mob);
  }

  /** The published projectile envelope transports elemental rank * 3, not Slow power. */
  public static void earthSpell(Mob mob, int legacyStrength) {
    if (legacyStrength <= 0) return;
    int rank = Math.max(1, Math.min(4, legacyStrength / 3));
    apply(mob, 2 + rank * 2, rank <= 2 ? CAP_ONE : CAP_TWO);
  }

  public static void appendStatus(Player player, List<ActiveStatusEntry> statuses) {
    if (MysticDragonArmor.worn(player)) return;
    long chill = remaining(player, CHILL);
    if (chill > 0) {
      statuses.add(ActiveStatusEntry.slow(5, (int) ((chill + 999) / 1000)));
      return;
    }
    State s = state(player);
    int tier = s == null ? 0 : s.power / POWER_PER_TIER;
    long frostSeconds = (remaining(player, FROST_BREATH) + 999) / 1000;
    int effective = tier(player);
    if (effective == 0) return;
    if (tier == 0) {
      if (frostSeconds > 0) statuses.add(ActiveStatusEntry.slow(1, (int) frostSeconds));
      return;
    }
    long pulses = (s.power - tier * POWER_PER_TIER) / DECAY_POWER + 1;
    long ticks = Math.max(1, s.nextDecay - tick(player) + (pulses - 1) * DECAY_TICKS);
    long seconds = (ticks * player.getConfig().GAME_TICK + 999) / 1000;
    if (tier == 1) seconds = Math.max(seconds, frostSeconds);
    statuses.add(
        ActiveStatusEntry.slow(effective, (int) Math.max(1, Math.min(Integer.MAX_VALUE, seconds))));
  }
}
