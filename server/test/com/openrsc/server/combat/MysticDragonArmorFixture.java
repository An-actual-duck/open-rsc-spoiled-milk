package com.openrsc.server.combat;

import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.Slow;
import com.openrsc.server.content.monsterslayer.*;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.combat.*;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import java.lang.reflect.Method;

public final class MysticDragonArmorFixture {
	private static void check(boolean test, String message) {
		if (!test) throw new AssertionError(message);
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.openCombatProjectileRectangle(445, 455, 445, 455);
			Player p = h.player("mystic armor", 450, 450);
			Player other = h.player("bystander", 450, 451);
			Npc n = h.npc(3, 451, 450), edge = h.npc(3, 452, 452), far = h.npc(3, 453, 450);
			n.getSkills().setTemporaryLevelAndMaxStat(3, 500, 500, false);
			Npc frog = h.npc(863, 449, 450), bird = h.npc(864, 449, 449), demon = h.npc(870, 448, 450);
			for (int i = 0; i < 4; i++) h.equip(p, MyWorldItemId.MYSTIC_BLUE_DRAGON_COIF + i, 1);
			Slow.chill(p);
			CockatriceCombat.onMeleeSwing(bird, p, false);
			MysticDragonArmor.tick(p);
			check(Slow.tier(p) == 5 && CockatriceCombat.movementBlocked(p) && Slow.tier(n) == 0, "partial set");
			h.equip(p, MyWorldItemId.MYSTIC_BLUE_DRAGON_CUIRASS, 1);
			MysticDragonArmor.tick(p);
			check(!CockatriceCombat.movementBlocked(p) && Slow.tier(p) == 0, "equipping clears existing slow and freeze");
			Slow.chill(p);
			Slow.frostBreath(p);
			Slow.apply(p, 22, Slow.CAP_TWO);
			GiantFrogCombat.onSpitImpact(frog, p, 1);
			CockatriceCombat.onMeleeSwing(bird, p, false);
			AbyssalDemonCombat.onDamage(demon, p, 1);
			check(!GiantFrogCombat.attacksBlocked(p) && !CockatriceCombat.attacksBlocked(p)
				&& !AbyssalDemonCombat.actionsBlocked(p) && Slow.tier(p) == 0 && Slow.power(p) == 0, "locks and slows");
			check(p.getCurrentPoisonPower() == GiantFrogCombat.POISON_POWER, "poison still applied");
			check(Slow.tier(n) == 1 && Slow.tier(edge) == 1 && Slow.tier(far) == 0 && Slow.tier(other) == 0, "aura boundary");
			Slow.apply(edge, 22, Slow.CAP_TWO);
			MysticDragonArmor.tick(p);
			check(Slow.tier(edge) == 2 && Slow.tier(n) == 1 && Slow.power(n) == 0, "stronger slow and nonstacking");
			n.advanceCombatLifecycle();
			check(Slow.tier(n) == 0, "no aura carried over on respawn");
			MysticDragonArmor.tick(p);
			check(Slow.tier(n) == 1, "aura refresh");
			h.random().reset(17);
			h.random().scriptInts(0, 0, 0, 15);
			check(MysticDragonArmor.strike(p, n, 0) == 0 && MysticDragonArmor.strike(p, n, 1) == 5
				&& MysticDragonArmor.strike(p, n, 1) == 20, "miss and inclusive damage bounds");
			for (int i = 1; i < 10; i++) {
				h.random().scriptInts(i);
				check(MysticDragonArmor.strike(p, n, 1) == 0, "only one winning face");
			}
			Method melee = PvmMeleeEvent.class.getDeclaredMethod("inflictDamage", Mob.class, Mob.class, int.class);
			melee.setAccessible(true);
			for (int style = 0; style <= 2; style++) {
				int hp = n.getLevel(3);
				int count = n.getUpdateFlags().getProjectiles().size();
				h.random().reset(17);
				h.random().scriptInts(0, 0, 0, 0);
				if (style == 0) melee.invoke(new PvmMeleeEvent(h.world(), p, n), p, n, 5);
				else {
					ProjectileLaunchSpecification spec = ProjectileLaunchSpecification.builder(style == 1
						? ProjectileLaunchSpecification.Producer.PLAYER_MAGIC : ProjectileLaunchSpecification.Producer.PLAYER_BOW,
						5, style).presentation(2, 0, false).build();
					ProjectileEvent shot = new ProjectileEvent(h.world(), p, n, spec);
					shot.action();
					shot.action();
				}
				check(hp - n.getLevel(3) == 10, "primary and one nonmagic strike " + style + " damage " + (hp - n.getLevel(3)));
				check(n.getUpdateFlags().getProjectiles().size() > count
					&& n.getUpdateFlags().getProjectile().get().getType() == Projectile.MYSTIC_BLUE_ICE, "ice visual " + style);
			}
			h.equip(p, MyWorldItemId.ICE_FIEND_COIF, 1);
			MysticDragonArmor.tick(p);
			h.advanceOneCombatTick();
			h.advanceOneCombatTick();
			check(Slow.tier(n) == 0 && Slow.tier(edge) == 2 && Slow.tier(p) == 0, "aura expires independently");
			Slow.chill(p);
			check(Slow.tier(p) == 5 && MysticDragonArmor.strike(p, n, 1) == 0, "unequip");
			h.openCombatProjectileRectangle(440, 449, 440, 443);
			Npc bloodveld = h.npc(868, 440, 440);
			Player victim = h.player("protected", 445, 440);
			check(BloodveldCombat.tryPull(bloodveld, victim), "unarmored pull started");
			for (int i = 0; i < 5; i++) h.equip(victim, MyWorldItemId.MYSTIC_BLUE_DRAGON_COIF + i, 1);
			h.advanceOneCombatTick();
			check(victim.getX() == 445 && BloodveldCombat.pullDestination(bloodveld, victim) == null,
				"armor resists pending and future pulls");
			System.out.println("PASS Mystic armor immunity, aura, proc range and three attack styles");
		}
	}
}
