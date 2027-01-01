package com.openrsc.server.content.npccombat;

import com.openrsc.server.constants.NpcId;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.combat.AttackCommitment;
import com.openrsc.server.model.combat.AttackRoll;
import com.openrsc.server.model.combat.AttackState;
import com.openrsc.server.model.combat.CombatParticipantSnapshot;
import com.openrsc.server.model.combat.CriticalHitResolver;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcMagicElement;
import com.openrsc.server.model.entity.player.Player;
import java.util.List;
import java.util.function.IntSupplier;

/** One drink and breath schedule per life, independent of the number of players in the arc. */
public final class ShutenDoji {
	private static final String KEY = "shuten_sake";
	private static final int SOBER_ATTACKS = 3, DRUNK_ATTACKS = 3, FIRE_INTERVAL = 18;
	private static final double CRIT_CHANCE = 0.125;

	private ShutenDoji() {}

	private static final class State {
		final CombatParticipantSnapshot life;
		long nextFire;
		int sober, charges;

		State(Mob mob) {
			life = CombatParticipantSnapshot.capture(mob);
		}
	}

	public static boolean matches(Mob mob) {
		return mob instanceof Npc && mob.getID() == NpcId.SHUTEN_DOJI.id() && mob.getConfig().WANT_MYWORLD;
	}

	private static State state(Mob mob) {
		State state = mob.getAttribute(KEY, null);
		if (state == null || !state.life.matches(mob)) {
			state = new State(mob);
			mob.setAttribute(KEY, state);
		}
		return state;
	}

	static boolean canBreathe(Npc npc) {
		State state = state(npc);
		return state.sober < SOBER_ATTACKS && npc.getWorld().getServer().getCurrentTick() >= state.nextFire;
	}

	/** A pending stagger suppresses the next damaging swing. It cannot be spent on a drink. */
	public static boolean tryDrink(Mob source, Mob target) {
		if (!matches(source)) return false;
		State state = state(source);
		if (state.sober < SOBER_ATTACKS || AttackState.pendingStaggers(source) > 0) return false;
		if (!AttackState.commitShutenPose(source, target, false).isSuppressed()) {
			state.sober = 0;
			state.charges = DRUNK_ATTACKS;
		}
		return true;
	}

	/** Snapshot the modifier once per unsuppressed action, before rolling any of its victims. */
	public static boolean beginAttack(Mob source, boolean fire) {
		if (!matches(source)) return false;
		State state = state(source);
		if (fire) state.nextFire = source.getWorld().getServer().getCurrentTick() + FIRE_INTERVAL;
		if (state.charges > 0) {
			state.charges--;
			return true;
		}
		state.sober++;
		return false;
	}

	public static AttackRoll roll(Mob source, int maximum, IntSupplier ordinary) {
		return CriticalHitResolver.resolve(maximum, CRIT_CHANCE, AttackRoll.Critical.AUTHORED,
			source.getWorld().getServer().getCombatRandom()::nextDouble,
			() -> Math.min(ordinary.getAsInt(), ordinary.getAsInt()));
	}

	public static void cast(Npc npc, Mob primary, double power, AttackCommitment attack) {
		if (attack.isSuppressed()) return;
		boolean sake = beginAttack(npc, true);
		List<Player> nearby = FrostSpecter.secondaries(npc, primary, false);
		launch(npc, primary, power, attack, sake);
		for (Player player : nearby) launch(npc, player, power, attack, sake);
	}

	private static void launch(Npc npc, Mob target, double power, AttackCommitment attack, boolean sake) {
		AttackRoll roll = CombatFormula.rollShutenFire(npc, target, power, sake);
		// The actor supplies the entire flame visual. Resolve the hit at the expanding flame.
		ProjectileLaunchSpecification spec = ProjectileLaunchSpecification.builder(
			ProjectileLaunchSpecification.Producer.NPC_MAGIC, roll.getDamage(), 1)
			.presentation(0, 0, false).magicElement(NpcMagicElement.FIRE)
			.duplicationStrategy(DuplicationStrategy.ALLOW_MULTIPLE)
			.attackCommitment(attack).attackRoll(roll).build();
		npc.getWorld().getServer().getGameEventHandler().add(new ProjectileEvent(npc.getWorld(), npc, target, spec));
	}
}
