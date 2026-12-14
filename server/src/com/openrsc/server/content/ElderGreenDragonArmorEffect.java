package com.openrsc.server.content;

import java.util.Collections;
import java.util.List;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.combat.DamageResult;
import com.openrsc.server.model.combat.SecondaryEffectPolicy;
import com.openrsc.server.model.combat.dot.ElderArmorBurnState;
import com.openrsc.server.model.combat.dot.PeriodicEffectProvenance;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.util.rsc.CombatEffectUtil;

/** Player-owned damage and refreshable burn for the Elder Green Dragon armor set. */
public final class ElderGreenDragonArmorEffect {
	public static final int BURN_DAMAGE = 1;
	public static final int BURN_PULSES = 5;

	private static final String BURN_EVENT_KEY =
		"elder_green_dragon_armor_burn_event";
	private static final String BURN_STATE_KEY =
		"elder_green_dragon_armor_burn_state";

	private ElderGreenDragonArmorEffect() {
	}

	private static boolean directAttack(DamageRequest hit) {
		return hit.getSourceCategory() == DamageRequest.SourceCategory.ACTOR
			&& hit.getStyle() != null && hit.getSource() != null && hit.getSource() != hit.getTarget();
	}

	public static DamageRequest weaken(DamageRequest hit) {
		int damage = hit.getResolvedDamage();
		if (damage <= 0 || !directAttack(hit) || hit.getSource().getAttribute(BURN_STATE_KEY, null) == null)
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

	public static void applyBurn(final Player source, final Mob target) {
		if (!isValidSource(source) || !isValidTarget(target)) {
			return;
		}
		synchronized (target) {
			final PeriodicEffectProvenance provenance =
				PeriodicEffectProvenance.player(source.getUUID());
			final Object eventAttribute = target.getAttribute(BURN_EVENT_KEY, null);
			ElderArmorBurnEvent existing = eventAttribute instanceof ElderArmorBurnEvent
				? (ElderArmorBurnEvent) eventAttribute : null;
			if (eventAttribute != null && existing == null) {
				target.removeAttribute(BURN_EVENT_KEY);
				existing = findRunningBurnEvent(target);
				if (existing != null) {
					target.setAttribute(BURN_EVENT_KEY, existing);
				}
			}
			if (existing != null && existing.isRunning()) {
				target.setAttribute(BURN_STATE_KEY, ElderArmorBurnState.of(
					provenance, BURN_PULSES));
			} else {
				target.removeAttribute(BURN_EVENT_KEY);
				final ElderArmorBurnEvent burn = new ElderArmorBurnEvent(target);
				if (!target.getWorld().getServer().getGameEventHandler().add(burn)) {
					return;
				}
				target.setAttribute(BURN_STATE_KEY, ElderArmorBurnState.of(
					provenance, BURN_PULSES));
				target.setAttribute(BURN_EVENT_KEY, burn);
			}
		}
		target.getUpdateFlags().setCombatEffect(
			new CombatEffect(target, CombatEffect.ELDER_DRAGON_BURN));
	}

	private static ElderArmorBurnEvent findRunningBurnEvent(final Mob target) {
		for (GameTickEvent event : target.getWorld().getServer()
				.getGameEventHandler().getEvents()) {
			if (event instanceof ElderArmorBurnEvent && event.isRunning()
					&& event.getOwner() == target) {
				return (ElderArmorBurnEvent) event;
			}
		}
		return null;
	}

	/** Clears only this armor-owned burn; generic burn remains retired. */
	public static void clearBurn(final Mob target) {
		if (target == null) return;
		synchronized (target) {
			final Object attribute = target.getAttribute(BURN_EVENT_KEY, null);
			if (attribute instanceof ElderArmorBurnEvent) {
				((ElderArmorBurnEvent) attribute).stop();
			}
			target.removeAttribute(BURN_EVENT_KEY);
			target.removeAttribute(BURN_STATE_KEY);
		}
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

	private static final class ElderArmorBurnEvent extends GameTickEvent {
		private final Mob target;

		private ElderArmorBurnEvent(final Mob target) {
			super(target.getWorld(), target, 2, "Elder Green Dragon Armor Burn",
				DuplicationStrategy.ONE_PER_MOB);
			this.target = target;
		}

		@Override
		public void run() {
			final ElderArmorBurnState state = target.getAttribute(BURN_STATE_KEY, null);
			final Player currentSource = state == null ? null
				: target.getWorld().getPlayerByUUID(state.getProvenance().getSourceId());
			if (!isValidSource(currentSource) || !isValidTarget(target)) {
				clear();
				return;
			}
			// Snapshot around the burning enemy before a lethal pulse can remove it.
			int blast = 0;
			List<? extends Mob> neighbors = Collections.emptyList();
			if (nearby(currentSource, target) && currentSource.hasFullElderGreenDragonSet()) {
				com.openrsc.server.runtime.GameRandom random = target.getWorld().getServer().getCombatRandom();
				if (random.nextInt(100) < 5) blast = random.nextInt(6);
				if (blast > 0) {
					neighbors = target.isNpc()
						? CombatEffectUtil.findPlayerOwnedNpcSplashTargets(currentSource, (Npc) target, 1)
						: CombatEffectUtil.findPlayerOwnedPvpSplashTargets(currentSource, (Player) target, 1);
				}
			}
			inflictOwnedDamage(currentSource, target, BURN_DAMAGE,
				SecondaryEffectPolicy.ELDER_GREEN_DRAGON_ARMOR_BURN);
			if (blast > 0) {
				inflictTrueDamage(currentSource, target, blast);
				for (Mob enemy : neighbors) inflictTrueDamage(currentSource, enemy, blast);
			}
			if (target.getAttribute(BURN_STATE_KEY, null) != state) return;
			final ElderArmorBurnState next = state.afterPulse();
			if (next == null || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
				clear();
			} else {
				target.setAttribute(BURN_STATE_KEY, next);
			}
		}

		private void clear() {
			if (target.getAttribute(BURN_EVENT_KEY, null) == this) {
				target.removeAttribute(BURN_EVENT_KEY);
			}
			target.removeAttribute(BURN_STATE_KEY);
			stop();
		}
	}
}
