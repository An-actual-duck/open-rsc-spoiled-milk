package com.openrsc.server.content.npccombat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Slow;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.event.rsc.impl.combat.scripts.all.DragonFireBreath;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.combat.AttackCommitment;
import com.openrsc.server.model.combat.AttackRoll;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcMagicElement;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import java.util.ArrayList;
import java.util.List;

/** The close attack slot is frost breath. It shares cadence, but never rolls physical damage. */
public final class MysticBlueDragon {
	public static final int ID = 895;
	private MysticBlueDragon() {}

	public static boolean matches(Npc npc) {
		return npc != null && npc.getID() == ID && npc.getConfig().WANT_MYWORLD;
	}

	private static boolean inRange(Mob center, Mob target, int radius) {
		return center.sharesSpatialDomain(target) && Math.abs(center.getX() - target.getX()) <= radius
			&& Math.abs(center.getY() - target.getY()) <= radius;
	}

	public static boolean canBreathe(Npc dragon, Mob target) {
		return matches(dragon) && target instanceof Player && inRange(dragon, target, 2)
			&& PathValidation.checkNpcDragonFireBreathPath(dragon.getWorld(),
				dragon.getWorldLocation(), target.getWorldLocation());
	}

	private static boolean valid(Npc dragon, Player player) {
		return player.loggedIn() && !player.isRemoved() && !player.killed && player.getLevel(Skill.HITS.id()) > 0
			&& dragon.sharesSpatialDomain(player) && !player.isInvisibleTo(dragon) && !player.isInvulnerableTo(dragon)
			&& PathValidation.checkEnemyCombatProjectilePath(dragon.getWorld(),
				dragon.getWorldLocation(), player.getWorldLocation());
	}

	public static void attack(Npc dragon, Mob primary, boolean breath, double power, AttackCommitment attack) {
		if (attack.isSuppressed() || !matches(dragon) || !inRange(dragon, primary, 4)
			|| (breath && !canBreathe(dragon, primary))) return;
		if (primary instanceof Player && !valid(dragon, (Player) primary)) return;
		Mob center = breath ? primary : dragon;
		// Capture the group before the first damage result can move a player.
		List<Mob> victims = new ArrayList<>();
		victims.add(primary);
		for (Player other : dragon.getViewArea().getPlayersInView()) {
			if (other != primary && inRange(center, other, breath ? 1 : 4) && valid(dragon, other))
				victims.add(other);
		}
		for (Mob victim : victims) {
			if (breath) breathe(dragon, (Player) victim);
			else cast(dragon, victim, power, attack);
		}
	}

	private static void breathe(Npc dragon, Player player) {
		player.message("The dragon breathes frost at you!");
		double multiplier = DragonFireBreath.damageMultiplier(player, "frost");
		int max = (int) Math.ceil(65 * Math.max(0, multiplier));
		int damage = dragon.getWorld().getServer().getCombatRandom().nextInt(max + 1);
		player.damageFromCombat(damage, dragon);
		Slow.frostBreath(player);
	}

	private static void cast(Npc dragon, Mob victim, double power, AttackCommitment attack) {
		AttackRoll roll = CombatFormula.rollMagicDamage(dragon, victim, power);
		ProjectileLaunchSpecification spec = ProjectileLaunchSpecification.builder(
			ProjectileLaunchSpecification.Producer.NPC_MAGIC, roll.getDamage(), 1)
			.presentation(Projectile.MYSTIC_BLUE_ICE, 0, true)
			.magicElement(NpcMagicElement.ICE)
			.duplicationStrategy(DuplicationStrategy.ALLOW_MULTIPLE)
			.attackCommitment(attack).attackRoll(roll).build();
		dragon.getWorld().getServer().getGameEventHandler().add(new ProjectileEvent(dragon.getWorld(), dragon, victim, spec));
	}
}
