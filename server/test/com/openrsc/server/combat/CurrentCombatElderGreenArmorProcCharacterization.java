package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.entity.player.Player;


/** Contact, cadence and shared area damage for the Elder armor set. */
final class CurrentCombatElderGreenArmorProcCharacterization {
	private CurrentCombatElderGreenArmorProcCharacterization() {
	}

	static void elderGreenArmorTriggerPolicies(
			final CurrentCombatHarness harness) throws Exception {
		harness.openCombatProjectileRectangle(445, 455, 445, 455);
		Player wearer = elderPlayer(harness, "Elder wearer", 450, 450);
		wearer.getSkills().setTemporaryLevelAndMaxStat(3, 500, 500, false);
		Npc enemy = harness.npc(3, 451, 450), neighbor = harness.npc(3, 452, 450), far = harness.npc(3, 453, 450);
		for (Npc n : new Npc[]{enemy, neighbor, far}) n.getSkills().setTemporaryLevelAndMaxStat(3, 100, 100, false);
		String key = "elder_green_dragon_armor_burn_event";
		strike(neighbor, wearer, 1, CombatStyle.MAGIC);
		assertTrue(neighbor.getAttribute(key, null) == null, "outside retaliation range");
		harness.server().getResolvedDamageTransaction().apply(
			DamageRequest.resolvedLegacy(enemy, wearer, DamageRequest.SourceCategory.ACTOR,
				"pvm-melee-primary", 0).style(CombatStyle.MELEE)
				.attackCommitment(AttackCommitment.staggered()).build());
		assertTrue(enemy.getAttribute(key, null) == null, "suppressed attack is not contact");
		harness.server().getResolvedDamageTransaction().apply(
			DamageRequest.resolvedLegacy(enemy, wearer, DamageRequest.SourceCategory.OWNED_EFFECT,
				"secondary", 1).style(CombatStyle.MAGIC).build());
		assertTrue(enemy.getAttribute(key, null) == null, "secondary damage cannot trigger retaliation");
		strike(enemy, wearer, 0, CombatStyle.MELEE);
		GameTickEvent burn = enemy.getAttribute(key, null);
		assertTrue(burn != null && burn.getDelayTicks() == 2, "zero hit applies Burn I");
		burn.doRun();
		assertTrue(enemy.getLevel(3) == 100, "no pulse after one tick");
		for (CombatStyle style : CombatStyle.values())
			assertTrue(strike(enemy, wearer, 10, style) == 8, "weaken " + style);
		assertTrue(burn.getTicksBeforeRun() == 1, "refresh keeps cadence");
		harness.random().reset(17);
		harness.random().scriptInts(4, 5, 5, 0, 0, 99, 99);
		burn.doRun();
		assertTrue(enemy.getLevel(3) == 94 && neighbor.getLevel(3) == 95, "single roll plus pulse");
		assertTrue(far.getLevel(3) == 100 && neighbor.getAttribute(key, null) == null, "bounded, no spread");
		for (int i = 0; i < 8; i++) burn.doRun();
		assertTrue(enemy.getLevel(3) == 90 && neighbor.getLevel(3) == 95, "5% boundary and zero blast");
		assertTrue(enemy.getAttribute(key, null) == null, "expires after ten ticks");
		assertTrue(strike(enemy, wearer, 10, CombatStyle.MELEE) == 10, "first hit unweakened");
		// Simulate an already-burning enemy that has left the wearer's radius.
		com.openrsc.server.content.ElderGreenDragonArmorEffect.applyBurn(wearer, far);
		harness.random().reset(17);
		harness.random().scriptInts(0, 5);
		GameTickEvent remote = far.getAttribute(key, null);
		remote.run();
		assertTrue(far.getLevel(3) == 99 && neighbor.getLevel(3) == 95, "distant pulse cannot combust");
	}

	private static int strike(Npc attacker, Player wearer, int damage, CombatStyle style) {
		return wearer.getWorld().getServer().getResolvedDamageTransaction().apply(
			DamageRequest.resolvedLegacy(attacker, wearer, DamageRequest.SourceCategory.ACTOR,
				"pvm-melee-primary", damage).style(style).build()).getRequest().getResolvedDamage();
	}

	private static Player elderPlayer(final CurrentCombatHarness harness,
			final String name, final int x, final int y) throws Exception {
		final Player player = harness.player(name, x, y);
		final int[] ids = {ItemId.ELDER_GREEN_DRAGON_COIF.id(),
			ItemId.ELDER_GREEN_DRAGON_GLOVES.id(),
			ItemId.ELDER_GREEN_DRAGON_BOOTS.id(),
			ItemId.ELDER_GREEN_DRAGON_CHAPS.id(),
			ItemId.ELDER_GREEN_DRAGON_CUIRASS.id()};
		for (final int id : ids) { harness.equip(player, id, 1); }
		return player;
	}

	private static void assertTrue(final boolean value, final String label) {
		if (!value) { throw new AssertionError(label); }
	}

}
