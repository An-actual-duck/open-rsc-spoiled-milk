package com.openrsc.server.content.cleric.runtime;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.cleric.ClericDirectCombatEffects;
import com.openrsc.server.content.cleric.UndeadClassification;
import com.openrsc.server.content.cleric.effect.*;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;

/** Primary direct combat hits only. Terminal reflection never returns through these hooks. */
public final class ClericDirectCombatRuntime {
  private ClericDirectCombatRuntime() {}

  /** Retired accuracy effect contributes nothing; existing unrelated bias remains intact. */
  public static double combineFervorRollChance(Mob attacker, double existing) {
    return Math.max(0, Math.min(1, existing));
  }

  public static int maximum(Mob attacker, Mob defender, int maximum) {
    return maximum(attacker, defender, maximum, CombatStyle.MELEE);
  }

  public static int maximum(Mob attacker, Mob defender, int maximum, CombatStyle style) {
    if (style != CombatStyle.MELEE) return maximum;
    if (attacker instanceof com.openrsc.server.model.entity.npc.Npc)
      maximum =
          ClericHostileRuntime.reduceMaximumMelee(
              (com.openrsc.server.model.entity.npc.Npc) attacker, maximum);
    if (!eligible(attacker, defender) || !(attacker instanceof Player)) return maximum;
    ClericBlessingMagnitude m =
        ClericTimedEffectRuntime.blessing((Player) attacker, ClericEffectFamily.ZAMORAK_BLESSING);
    return ClericHostileRuntime.reduceMaximumMelee(attacker,
        addMaximumPercent(maximum, m == null ? 0 : m.maxDamagePercent()));
  }

  /** Native maxima are already integer-quantized; a positive low-level buff must raise the cap. */
  public static int addMaximumPercent(int maximum, int percent) {
    if (maximum <= 0 || percent <= 0) return maximum;
    return (int)
        Math.min(Integer.MAX_VALUE, (long) maximum + ((long) maximum * percent + 99L) / 100L);
  }

  public static BeforeDamage beforeDirectDamage(Mob attacker, Mob defender, int damage) {
    return beforeDirectDamage(attacker, defender, damage, CombatStyle.MELEE);
  }

  public static BeforeDamage beforeDirectDamage(
      Mob attacker, Mob defender, int damage, CombatStyle style) {
    if (damage < 0) throw new IllegalArgumentException("Negative damage");
    int bonus =
        eligible(attacker, defender) && attacker instanceof Player && style == CombatStyle.MELEE
            ? carry((Player) attacker, ClericEffectFamily.ZAMORAK_BLESSING, 7, damage)
            : 0;
    int modified = ClericDirectCombatEffects.addBounded(damage, bonus);
    if (eligible(attacker, defender)
        && attacker instanceof Player
        && UndeadClassification.isUndead(defender)) {
      modified =
          ClericDirectCombatEffects.addBounded(
              modified,
              carry((Player) attacker, ClericEffectFamily.SARADOMIN_BLESSING, 10, modified));
    }
    return new BeforeDamage(modified, 0);
  }

  public static AfterDamage afterExistingLifesteal(Mob attacker, Mob defender, int actual) {
    return afterExistingLifesteal(attacker, defender, actual, true);
  }

  public static AfterDamage afterExistingLifesteal(
      Mob attacker, Mob defender, int actual, boolean lifesteal) {
    // Callers exclude cancelled and blocked attacks. A normal zero still hits Thorns.
    if (actual < 0 || !eligible(attacker, defender)) return new AfterDamage(0, 0);
    int heal = lifesteal && actual > 0 ? applyDeferredRally(attacker, defender, actual) : 0;
    ClericBlessingMagnitude blessing = defender instanceof Player
        ? ClericTimedEffectRuntime.blessing((Player) defender, ClericEffectFamily.GUTHIX_BLESSING)
        : null;
    return new AfterDamage(heal, blessing == null ? 0 : blessing.thornsDamage());
  }

  public static int applyDeferredRally(Mob attacker, Mob defender, int actual) {
    if (actual <= 0 || !eligible(attacker, defender) || !(attacker instanceof Player)) return 0;
    Player player = (Player) attacker;
    if (!ClericDirectCombatEffects.isBelowPercent(
        player.getSkills().getLevel(Skill.HITS.id()), player.getHealingMaximumHits(), 50)) return 0;
    return ClericTimedEffectRuntime.heal(
        player, carry(player, ClericEffectFamily.ZAMORAK_BLESSING, 8, actual));
  }

  private static int carry(Player p, ClericEffectFamily family, int component, int amount) {
    if (ClericTimedEffectRuntime.blessing(p, family) == null) return 0;
    return ((ClericEffectRegistry) p.getTransientEffectState())
        .accumulateComponentPercent(family, component, amount, ClericEffectOrigins.validatorFor(p));
  }

  private static boolean usable(Player p) {
    return p.isLoggedIn()
        && !p.isRemoved()
        && !p.isUnregistering()
        && p.getSkills().getLevel(Skill.HITS.id()) > 0
        && ClericSupportCasting.canUseInCombatContext(p);
  }

  private static boolean eligible(Mob a, Mob d) {
    return a != null
        && d != null
        && !Summoning.isSummon(a)
        && !Summoning.isSummon(d)
        && (!(a instanceof Player && d instanceof Player)
            || com.openrsc.server.model.combat.PlayerPvpCombat.eligible((Player) a, (Player) d, CombatStyle.MELEE))
        && (!(a instanceof Player) || usable((Player) a))
        && (!(d instanceof Player) || usable((Player) d));
  }

  public static final class BeforeDamage {
    private final int damage, prevented;

    private BeforeDamage(int d, int p) {
      damage = d;
      prevented = p;
    }

    public int getDamage() {
      return damage;
    }

    public int getPreventedDamage() {
      return prevented;
    }
  }

  public static final class AfterDamage {
    private final int heal, reflect;

    private AfterDamage(int h, int r) {
      heal = h;
      reflect = r;
    }

    public int getRallyHealing() {
      return heal;
    }

    public int getThornsDamage() {
      return reflect;
    }
  }
}
