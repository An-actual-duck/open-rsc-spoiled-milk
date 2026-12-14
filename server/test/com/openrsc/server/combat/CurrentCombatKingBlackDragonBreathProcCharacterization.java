package com.openrsc.server.combat;

import java.lang.reflect.Method;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.event.rsc.impl.PoisonEvent;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.model.combat.KingBlackDragonBreathFollowup;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.runtime.GameRandom;

/** Executable contract evidence for the bounded A07.5G KBD follow-up. */
final class CurrentCombatKingBlackDragonBreathProcCharacterization {
	private static final String KBD_MARKER = "king_black";

	private CurrentCombatKingBlackDragonBreathProcCharacterization() {
	}

	static void kingBlackDragonBreathPolicies(
			final CurrentCombatHarness harness) throws Exception {
		assertIneligibleCallsConsumeNoDraw(harness);
		Player source = kbdPlayer(harness, "KBD acid", 410, 450);
		Npc enemy = harness.npc(3, 411, 450);
		enemy.getSkills().setTemporaryLevelAndMaxStat(3, 100, 100, false);
		enemy.applyPoison(20, 40, source);
		PoisonEvent poison = enemy.getAttribute("poisonEvent", null);
		poison.doRun();
		poison.doRun();
		assertEquals(6, (int) poison.getTicksBeforeRun(), "ordinary cadence");
		int[] damage = {0};
		ScriptedRandom random = new ScriptedRandom(7, 0);
		assertTrue(KingBlackDragonBreathFollowup.tryApply(source, enemy, KBD_MARKER,
			random, n -> damage[0] = n), "acid proc");
		assertEquals(7, damage[0], "acid hit");
		assertEquals(Projectile.KING_BLACK_ACID, enemy.getUpdateFlags().getProjectile().get().getType(), "acid visual");
		assertEquals(5, (int) poison.getTicksBeforeRun(), "advance next pulse");
		enemy.applyPoison(20, 40, source);
		KingBlackDragonBreathFollowup.tryApply(source, enemy, KBD_MARKER,
			random, n -> { throw new AssertionError("zero acid damage"); });
		assertEquals(2, random.draws, "no random element");
		assertEquals(0, enemy.getWaterMaxHitDebuffPercent() + enemy.getFireDefenseDebuffPercent()
			+ com.openrsc.server.content.Slow.power(enemy), "no old debuffs");
		assertEquals(5, (int) poison.getTicksBeforeRun(), "no stacking or reset");
		for (int i = 0; i < 5; i++) poison.doRun();
		assertTrue(enemy.getLevel(3) < 100, "accelerated poison tick");
		assertEquals(7, (int) poison.getTicksBeforeRun(), "accelerated cadence");
		enemy.curePoison();
		harness.advanceOneCombatTick();
		enemy.applyPoison(20, 40, source);
		PoisonEvent ordinary = enemy.getAttribute("poisonEvent", null);
		assertEquals(8, (int) ordinary.getDelayTicks(), "cure clears corrosion");

		// Exercise the real armor roll and follow-up together, including marker consumption.
		PvmMeleeEvent event = new PvmMeleeEvent(harness.world(), source, enemy);
		Method roll = PvmMeleeEvent.class.getDeclaredMethod("applyWeaponPoison", Mob.class, Mob.class, int.class);
		Method effects = PvmMeleeEvent.class.getDeclaredMethod("applyLeatherSetOnHitEffects", Mob.class, Mob.class, int.class);
		roll.setAccessible(true);
		effects.setAccessible(true);
		int hp = enemy.getLevel(3);
		harness.random().reset(17);
		harness.random().scriptDoubles(0.0D).scriptInts(10);
		roll.invoke(event, source, enemy, 1);
		effects.invoke(event, source, enemy, 1);
		effects.invoke(event, source, enemy, 1);
		assertEquals(hp - 10, enemy.getLevel(3), "one acid hit per successful armor roll");
		assertEquals(7, (int) ordinary.getDelayTicks(), "armor roll corrodes active poison");
	}

	private static void assertIneligibleCallsConsumeNoDraw(
			final CurrentCombatHarness harness) throws Exception {
		final Player partial = harness.player("KBD partial", 420, 450);
		equipKbdSet(harness, partial, 4);
		final Npc target = target(harness, 421, 450);
		ScriptedRandom random = new ScriptedRandom(7, 1);
		assertFalse(KingBlackDragonBreathFollowup.tryApply(partial, target,
			KBD_MARKER, random, damage -> { }), "partial KBD set rejected");
		assertEquals(0, random.draws, "partial KBD set consumes no draw");

		final Player full = kbdPlayer(harness, "KBD marker", 430, 450);
		random = new ScriptedRandom(7, 1);
		assertFalse(KingBlackDragonBreathFollowup.tryApply(full, target,
			"black", random, damage -> { }), "Black marker rejected by KBD");
		assertEquals(0, random.draws, "wrong KBD marker consumes no draw");
	}

	private static Player kbdPlayer(final CurrentCombatHarness harness,
			final String name, final int x, final int y) throws Exception {
		final Player player = harness.player(name, x, y);
		equipKbdSet(harness, player, 5);
		assertTrue(player.hasFullKingBlackDragonSet(), "full KBD fixture");
		return player;
	}

	private static void equipKbdSet(final CurrentCombatHarness harness,
			final Player player, final int pieces) throws Exception {
		final int[] ids = {MyWorldItemId.KING_BLACK_DRAGON_COIF,
			MyWorldItemId.KING_BLACK_DRAGON_GLOVES,
			MyWorldItemId.KING_BLACK_DRAGON_BOOTS,
			MyWorldItemId.KING_BLACK_DRAGON_CHAPS,
			MyWorldItemId.KING_BLACK_DRAGON_CUIRASS};
		for (int index = 0; index < pieces; index++) {
			harness.equip(player, ids[index], 1);
		}
	}

	private static Npc target(final CurrentCombatHarness harness,
			final int x, final int y) {
		final Npc target = harness.npc(NpcId.GREATER_DEMON.id(), x, y);
		target.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 20, 20,
			false);
		return target;
	}

	private static void assertTrue(final boolean value, final String label) {
		if (!value) {
			throw new AssertionError(label);
		}
	}

	private static void assertFalse(final boolean value, final String label) {
		assertTrue(!value, label);
	}

	private static void assertEquals(final int expected, final int actual,
			final String label) {
		if (expected != actual) {
			throw new AssertionError(label + ": expected " + expected
				+ ", got " + actual);
		}
	}

	private static final class ScriptedRandom implements GameRandom {
		private final int[] values;
		private int position;
		private int draws;

		private ScriptedRandom(final int... values) {
			this.values = values;
		}

		@Override
		public int nextInt(final int bound) {
			if (position >= values.length || values[position] < 0
					|| values[position] >= bound) {
				throw new AssertionError("unexpected KBD random bound " + bound);
			}
			draws++;
			return values[position++];
		}

		@Override
		public double nextDouble() {
			throw new AssertionError("KBD follow-up must not draw chance");
		}

		@Override
		public String describeState() {
			return "draws=" + draws;
		}
	}
}
