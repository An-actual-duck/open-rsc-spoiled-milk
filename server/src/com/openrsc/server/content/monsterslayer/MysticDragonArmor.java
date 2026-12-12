package com.openrsc.server.content.monsterslayer;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.Slow;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.runtime.GameRandom;

/** Five-piece Mystic Blue Dragon hide. Aura pulses never initiate combat. */
public final class MysticDragonArmor {
	private static final String ACTIVE = "mystic_armor_active";

	private MysticDragonArmor() { }

	public static boolean worn(Mob mob) {
		return mob instanceof Player && SlayerLeatherEffects.hasSet((Player) mob, MyWorldItemId.MYSTIC_BLUE_DRAGON_COIF);
	}

	public static void tick(Player player) {
		if (!worn(player) || !player.loggedIn() || player.isRemoved() || player.killed
			|| player.getLevel(Skill.HITS.id()) <= 0) {
			if (player.getAttribute(ACTIVE, false)) player.removeAttribute(ACTIVE);
			return;
		}
		if (!player.getAttribute(ACTIVE, false)) {
			player.setAttribute(ACTIVE, true);
			AbyssalDemonCombat.clearTrap(player);
			CockatriceCombat.clearGlare(player);
			GiantFrogCombat.clearSpit(player);
			SlayerRewardCombat.clearWhip(player);
			Slow.clear(player);
			ActionSender.sendActivePotionEffects(player);
		}
		if (Summoning.isPlayerAreaEffectSuppressed(player)) return;
		for (Npc npc : player.getViewArea().getNpcsInView()) {
			pulse(player, npc);
		}
		if (player.getConfig().WANT_PVP)
			for (Player other : player.getViewArea().getPlayersInView())
				if (other != player && !worn(other)) pulse(player, other);
	}

	private static void pulse(Player source, Mob target) {
		if (!source.withinRange(target, 2) || !source.sharesSpatialDomain(target)
			|| !SlayerRewardCombat.legalSecondary(source, target)
			|| !PathValidation.checkEnemyCombatProjectilePath(source.getWorld(),
				source.getWorldLocation(), target.getWorldLocation())) return;
		Slow.auraPulse(target);
	}

	/** Only direct hit handlers call this. They retain their own damage credit and death order. */
	public static int strike(Mob source, Mob target, int dealt) {
		if (dealt <= 0 || !worn(source) || source == target || source.killed || source.isRemoved()
			|| !((Player) source).loggedIn() || source.getLevel(Skill.HITS.id()) <= 0
			|| target.killed || target.isRemoved() || target.getLevel(Skill.HITS.id()) <= 0
			|| !source.sharesSpatialDomain(target)) return 0;
		GameRandom random = source.getWorld().getServer().getCombatRandom();
		if (random.nextInt(10) != 0) return 0;
		target.getUpdateFlags().setProjectile(new Projectile(source, target, Projectile.MYSTIC_BLUE_ICE));
		return 5 + random.nextInt(16);
	}
}
