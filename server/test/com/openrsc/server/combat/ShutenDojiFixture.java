package com.openrsc.server.combat;

import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Bleed;
import com.openrsc.server.content.Burn;
import com.openrsc.server.content.npccombat.CanonicalNpcCombat;
import com.openrsc.server.content.npccombat.FrostSpecter;
import com.openrsc.server.content.npccombat.ShutenDoji;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.model.combat.AttackRoll;
import com.openrsc.server.model.combat.AttackState;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcCombatProfile;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.CombatEffect;
import java.util.List;

final class ShutenDojiFixture {
	private static void check(boolean result, String reason) {
		if (!result) throw new AssertionError(reason);
	}

	private static Player player(CurrentCombatHarness h, String name, int x, int y) throws Exception {
		Player player = h.player(name, x, y);
		player.getCache().store("setting_auto_retaliate", false);
		h.recordOutgoingPackets(player);
		return player;
	}

	private static boolean pose(Npc npc, int base) {
		return npc.getUpdateFlags().getCombatEffects().stream()
			.anyMatch(e -> e.getEffectType() >= base && e.getEffectType() < base + 8);
	}

	static void run(CurrentCombatHarness h) throws Exception {
		h.openCombatProjectileRectangle(447, 453, 447, 453);
		Npc boss = h.npc(NpcId.SHUTEN_DOJI.id(), 450, 450);
		check(boss.isBoss() && boss.getDef().combatLevel == 210 && boss.getLevel(Skill.HITS.id()) == 205,
			"Shuten boss stats");
		Player east = player(h, "east", 452, 450), north = player(h, "north", 450, 448);
		Player corner = player(h, "corner", 452, 452), rear = player(h, "rear", 449, 450);
		Player far = player(h, "far", 453, 450);
		Player[] arena = {east, north, corner, rear, far};
		List<Player> side = FrostSpecter.secondaries(boss, corner, false);
		check(side.size() == 1 && side.contains(east), "diagonal crescent");
		check(!boss.getBehavior().tryCanonicalProjectileAttack(far), "no distant breath");
		check(!Bleed.primaryHit(boss, east, 0, AttackRoll.normal(20).withWoundBasis(20,29), 20), "low roll");
		check(!Bleed.primaryHit(boss, east, 0, AttackRoll.normal(29).withWoundBasis(29,29), 0), "absorbed");
		check(Bleed.primaryHit(boss, east, 0, AttackRoll.normal(21).withWoundBasis(21,29), 1), "qualified wound");
		Bleed.clear(east);
		h.random().reset(23);
		h.random().scriptDoubles(0.0, 0.0, 0.5, 0.9, 0.0);
		AttackRoll crit = CombatFormula.rollMeleeDamage(boss, east, true);
		check(crit.getDamage() == 29 && crit.isCritical() && Bleed.qualifies(crit,29), "flail crit "+crit.getDamage());
		double power = NpcCombatProfile.resolve(boss).getMagicSpellPower();
		AttackRoll fire = CombatFormula.rollShutenFire(boss, east, power, true);
		check(fire.getDamage() == 10 && fire.isCritical(), "breath crit "+fire.getDamage());
		check(CombatFormula.rollMeleeDamage(boss, east, true).getDamage() == 0, "low of two ordinary rolls");
		for (int i = 0; i < 3; i++) check(!ShutenDoji.beginAttack(boss, false), "sober");
		PvmMeleeEvent melee = new PvmMeleeEvent(h.world(), boss, east);
		boss.setPvmMeleeEvent(melee);
		melee.run();
		check(pose(boss, CombatEffect.SHUTEN_DRINK_BASE) && boss.getHitsMade() == 0, "drink action");
		for (Player p : arena) check(p.getUpdateFlags().getDamage().get() == null, "drink deals no damage");
		for (int i=0; i<2; i++) h.advanceOneCombatTick();
		h.random().reset(42);
		h.random().scriptInts(0);
		h.random().scriptDoubles(0.0, 0.0, 0.0);
		melee.run();
		check(boss.getHitsMade() == 1 && pose(boss, CombatEffect.ATTACK_POSE_BASE), "one sweep");
		for (Player p : arena) {
			boolean hit = p == east || p == north || p == corner;
			check(Bleed.severity(boss, p) == (hit ? 2 : 0), "flail arc " + p.getUsername());
			check(p.getLevel(Skill.HITS.id()) == (hit ? 11 : 40), "flail damage "+p.getUsername());
			Bleed.clear(p);
		}
		for (int i=0; i<2; i++) h.advanceOneCombatTick();
		h.random().reset(37);
		h.random().scriptInts(99);
		h.random().scriptDoubles(0.5,0.0,0.0, 0.5,0.0,0.0, 0.5,0.0,0.0);
		check(boss.getBehavior().tryCanonicalProjectileAttack(east) && pose(boss, CombatEffect.SHUTEN_FIRE_BASE), "fire pose");
		h.advanceOneCombatTick();
		for (Player p : arena) {
			boolean hit = p == east || p == north || p == corner;
			check(Burn.level(p) == (hit ? 3 : 0), "breath arc "+p.getUsername()+" burn "+Burn.level(p));
			check(p.getLevel(Skill.HITS.id()) == (hit ? 11 : 40), "zero direct fire "+p.getUsername());
		}
		check(ShutenDoji.beginAttack(boss, false) && !ShutenDoji.beginAttack(boss, false), "three charges per action");
		h.advanceOneCombatTick();
		check(east.getLevel(Skill.HITS.id()) == 8, "first Burn III pulse after zero impact");
		for (Player p : arena) Burn.clear(p);
		for (int i=2; i<17; i++) h.advanceOneCombatTick();
		h.random().reset(32);
		h.random().scriptInts(99);
		check(CanonicalNpcCombat.select(boss, east, true, true) == CombatStyle.MELEE, "breath still cooling");
		CanonicalNpcCombat.committed(boss, 1);
		h.advanceOneCombatTick();
		h.random().scriptInts(99);
		check(CanonicalNpcCombat.select(boss, east, true, true) == CombatStyle.MAGIC, "breath ready at 18");
		check(AttackState.stagger(boss, 1), "stagger accepted");
		check(boss.getBehavior().tryCanonicalProjectileAttack(east), "suppressed cast attempted");
		h.advanceOneCombatTick();
		check(Burn.level(east) == 0 && Burn.level(north) == 0, "stagger prevents burn");
		ShutenDoji.beginAttack(boss, false);
		ShutenDoji.beginAttack(boss, false);
		check(ShutenDoji.tryDrink(boss, east), "drink available again");
		boss.advanceCombatLifecycle();
		check(!ShutenDoji.tryDrink(boss, east) && !ShutenDoji.beginAttack(boss, false), "new life resets state");
		for (Player p : arena) h.logout(p);
		boss.remove();
		h.random().reset(1);
		System.out.println("PASS Shuten-doji, crescent, wounds, sake and fire");
	}
}
