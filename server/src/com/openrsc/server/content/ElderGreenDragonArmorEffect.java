package com.openrsc.server.content;

import java.util.Collections;
import java.util.List;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.combat.DamageResult;
import com.openrsc.server.model.combat.SecondaryEffectPolicy;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.util.rsc.CombatEffectUtil;

/** Player-owned damage and refreshable burn for the Elder Green Dragon armor set. */
public final class ElderGreenDragonArmorEffect {
	public static final int BURN_DAMAGE = 1;
	public static final int BURN_PULSES = Burn.STAGE_TICKS / Burn.INTERVAL;

	private ElderGreenDragonArmorEffect() {
	}

	private static boolean directAttack(DamageRequest hit) {
		return hit.getSourceCategory() == DamageRequest.SourceCategory.ACTOR
			&& hit.getStyle() != null && hit.getSource() != null && hit.getSource() != hit.getTarget();
	}

	public static DamageRequest weaken(DamageRequest hit) {
		int damage = hit.getResolvedDamage();
		if (damage <= 0 || !directAttack(hit) || !Burn.weakened(hit.getSource()))
			return hit;
		return hit.withResolvedDamage((int) ((4L * damage + 2) / 5));
	}

	/** A settled zero is contact. Target selection, suppressed attacks and secondary damage are not. */
	public static void afterHit(DamageResult result) {
		DamageRequest hit = result.getRequest();
		if (result.isAttackSuppressed() || !(hit.getTarget() instanceof Player) || !directAttack(hit)) return;
		Player wearer = (Player) hit.getTarget();
		if (wearer.hasFullElderGreenDragonSet() && nearby(wearer, hit.getSource()))
			applyBurn(wearer, hit.getSource());
	}

	private static boolean nearby(Player wearer, Mob enemy) {
		return wearer.sharesSpatialDomain(enemy) && wearer.withinRange(enemy, 1);
	}

	public static int inflictTrueDamage(final Player source, final Mob target,
			final int damage) {
		return inflictOwnedDamage(source, target, damage,
			SecondaryEffectPolicy.ELDER_GREEN_DRAGON_ARMOR_TRUE_DAMAGE);
	}

	public static void applyBurn(Player source, Mob target) {
		Burn.apply(source, target, Burn.Effect.ELDER_ARMOR, BURN_DAMAGE);
	}

	public static void clearBurn(Mob target) {
		Burn.clear(target);
	}

	private static int inflictOwnedDamage(final Player source, final Mob target,
			final int damage, final SecondaryEffectPolicy effectPolicy) {
		if (damage <= 0 || !isValidSource(source) || !isValidTarget(target)) {
			return 0;
		}
		final DamageRequest request = DamageRequest.resolvedLegacy(
			source, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			effectPolicy.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
            .harmNature(com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL)
			.hitSplatType(effectPolicy == SecondaryEffectPolicy.ELDER_GREEN_DRAGON_ARMOR_BURN
				? HitSplat.TYPE_BURN : HitSplat.TYPE_ARMOR_PROC)
			.build();
		final DamageResult result = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(request);
		final int damageDealt = result.getLegacyDamageDealt();
		if (target.isNpc()) {
			((Npc) target).addCombatDamage(source, damageDealt);
		} else if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			target.setLastCombatState(CombatState.LOST);
			source.setLastCombatState(CombatState.WON);
			source.setKillType(KillType.COMBAT);
			target.killedBy(source);
		}
		return damageDealt;
	}

	private static boolean isValidSource(final Player source) {
		return source != null && source.loggedIn() && !source.isRemoved()
			&& source.getSkills().getLevel(Skill.HITS.id()) > 0;
	}

	private static boolean isValidTarget(final Mob target) {
		return target != null && !target.isRemoved()
			&& target.getSkills().getLevel(Skill.HITS.id()) > 0;
	}

	static void pulse(Mob owner, Player wearer, Mob target, int damage) {
		// Snapshot around the burning enemy before a lethal pulse can remove it.
		int blast = 0;
		List<? extends Mob> neighbors = Collections.emptyList();
		if (wearer != null) {
			com.openrsc.server.runtime.GameRandom random = target.getWorld().getServer().getCombatRandom();
			if (random.nextInt(100) < 5) blast = random.nextInt(6);
			if (blast > 0) {
				neighbors = target.isNpc()
					? CombatEffectUtil.findPlayerOwnedNpcSplashTargets(wearer, (Npc) target, 1)
					: CombatEffectUtil.findPlayerOwnedPvpSplashTargets(wearer, (Player) target, 1);
			}
		}
		if (owner instanceof Npc) Burn.npcPulse((Npc)owner, (Player)target, damage);
		else inflictOwnedDamage((Player)owner, target, damage,
			SecondaryEffectPolicy.ELDER_GREEN_DRAGON_ARMOR_BURN);
		if (blast > 0) {
			inflictTrueDamage(wearer, target, blast);
			for (Mob enemy : neighbors) inflictTrueDamage(wearer, enemy, blast);
		}
	}
}
