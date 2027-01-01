package com.openrsc.server.content.npccombat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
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

/** One attack commitment per swing or cast. Resolve each player against their own defenses. */
public final class FrostSpecter {
	public static final int ID = 894;

	private FrostSpecter() {}

	public static boolean isSpecter(Mob mob) {
		return mob instanceof Npc && mob.getID() == ID && mob.getConfig().WANT_MYWORLD;
	}

	/** Square tile radius, clipped to the forward half including the two side rays. */
	public static boolean inCrescent(int facingX, int facingY, int dx, int dy) {
		int radius = Math.max(Math.abs(dx), Math.abs(dy));
		return radius > 0 && radius <= 2 && (facingX != 0 || facingY != 0)
			&& Integer.signum(facingX) * dx + Integer.signum(facingY) * dy >= 0;
	}

	public static boolean usesCrescent(Mob mob) {
		return isSpecter(mob) || ShutenDoji.matches(mob);
	}

	public static boolean outerReach(Mob source, Mob primary) {
		return usesCrescent(source) && primary != null && source.sharesSpatialDomain(primary)
			&& Math.max(Math.abs(source.getX()-primary.getX()), Math.abs(source.getY()-primary.getY())) == 2
			&& clear(source, primary);
	}

	private static boolean clear(Mob source, Mob target) {
		return PathValidation.checkEnemyCombatProjectilePath(source.getWorld(),
			source.getWorldLocation(), target.getWorldLocation());
	}

	private static boolean eligible(Npc npc, Mob primary, Player player) {
		return player != primary && player.loggedIn() && !player.isRemoved() && !player.killed
			&& player.getLevel(Skill.HITS.id()) > 0 && npc.sharesSpatialDomain(player)
			&& !player.isInvisibleTo(npc) && !player.isInvulnerableTo(npc);
	}

	/** Snapshot before recoil, death or a ring of life can move the aim point. */
	public static List<Player> secondaries(Npc npc, Mob primary, boolean magic) {
		List<Player> result = new ArrayList<>();
		int x = primary.getX(), y = primary.getY();
		for (Player player : npc.getViewArea().getPlayersInView()) {
			if (!eligible(npc, primary, player)) continue;
			if (magic) {
				if (Math.max(Math.abs(player.getX()-x), Math.abs(player.getY()-y)) > 3
					|| !clear(npc, player) || npc.getWorld().getServer().getCombatRandom().nextInt(2) != 0) continue;
			} else if (!inCrescent(x-npc.getX(), y-npc.getY(), player.getX()-npc.getX(), player.getY()-npc.getY())
				|| !clear(npc, player)) continue;
			result.add(player);
		}
		return result;
	}

	public static void cast(Npc npc, Mob primary, double power, AttackCommitment attack) {
		if (attack.isSuppressed()) return;
		List<Player> nearby = secondaries(npc, primary, true);
		launch(npc, primary, power, attack);
		for (Player player : nearby) launch(npc, player, power, attack);
	}

	private static void launch(Npc npc, Mob target, double power, AttackCommitment attack) {
		AttackRoll roll = CombatFormula.rollMagicDamage(npc, target, power);
		// A selected strike connects. Normal impact protections and cancellation still apply.
		if (roll.getDamage() == 0) roll = roll.withDamage(1);
		ProjectileLaunchSpecification spec = ProjectileLaunchSpecification.builder(
			ProjectileLaunchSpecification.Producer.NPC_MAGIC, roll.getDamage(), 1)
			.presentation(Projectile.FROST_SPECTER, 0, true)
			.magicElement(NpcMagicElement.ICE)
			.duplicationStrategy(DuplicationStrategy.ALLOW_MULTIPLE)
			.attackCommitment(attack).attackRoll(roll).build();
		npc.getWorld().getServer().getGameEventHandler().add(new ProjectileEvent(npc.getWorld(), npc, target, spec));
	}
}
