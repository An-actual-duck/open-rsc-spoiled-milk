package com.openrsc.server.model.combat;

import com.openrsc.server.event.rsc.impl.PoisonEvent;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.runtime.GameRandom;

/** KBD acid rides the existing armor poison roll. Ordinary black dragon breath stays separate. */
public final class KingBlackDragonBreathFollowup {
	private KingBlackDragonBreathFollowup() { }

	public static boolean tryApply(Player source, Mob target, String marker, GameRandom random,
			java.util.function.IntConsumer magicDamage) {
		if (!"king_black".equals(marker) || !source.hasFullKingBlackDragonSet()) return false;
		target.getUpdateFlags().setProjectile(new Projectile(source, target, Projectile.KING_BLACK_ACID));
		PoisonEvent poison = target.getAttribute("poisonEvent", null);
		if (poison != null) poison.corrode();
		int damage = CombatLuck.higher(source, random, () -> random.nextIntInclusive(0, 10));
		if (damage > 0) magicDamage.accept(damage);
		return true;
	}
}
