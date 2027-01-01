package com.openrsc.server.content;

import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.npccombat.FrostSpecter;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.PlayerPvpCombat;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.util.rsc.CombatEffectUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Player version of Shuten's swipe. Keep the boss geometry and the player's area restrictions. */
public final class ShutenFlail {
	private ShutenFlail() {}

	public static boolean equipped(Mob owner) {
		return owner instanceof Player && owner.getConfig().WANT_MYWORLD
			&& ((Player) owner).getCarriedItems().getEquipment().hasEquipped(MyWorldItemId.SHUTENS_FLAIL);
	}

	private static boolean clear(Mob owner, Mob victim) {
		return owner.sharesSpatialDomain(victim) && PathValidation.checkEnemyCombatProjectilePath(
			owner.getWorld(), owner.getWorldLocation(), victim.getWorldLocation());
	}

	public static boolean outerReach(Mob owner, Mob victim) {
		return victim != null && Math.max(Math.abs(victim.getX()-owner.getX()), Math.abs(victim.getY()-owner.getY())) == 2
			&& equipped(owner) && clear(owner, victim);
	}

	/** Lock the heading before the primary hit can kill or relocate its target. */
	public static List<Mob> sweep(Player owner, Mob primary) {
		if (Summoning.isPlayerAreaEffectSuppressed(owner)) return Collections.emptyList();
		List<Mob> result = new ArrayList<>();
		int dx = primary.getX() - owner.getX(), dy = primary.getY() - owner.getY();
		Iterable<? extends Mob> candidates = primary instanceof Npc
			? owner.getViewArea().getNpcsInView() : owner.getViewArea().getPlayersInView();
		for (Mob other : candidates) {
			if (other != primary && FrostSpecter.inCrescent(dx, dy, other.getX()-owner.getX(), other.getY()-owner.getY())
					&& clear(owner, other) && eligible(owner, primary, other)) result.add(other);
		}
		return result;
	}

	public static boolean eligible(Player owner, Mob primary, Mob other) {
		if (other.isRemoved() || other.killed || other.isUnregistering() || !owner.sharesSpatialDomain(other)
				|| other.getLevel(com.openrsc.server.constants.Skill.HITS.id()) <= 0) return false;
		if (other instanceof Player) {
			return CombatEffectUtil.isPlayerOwnedPvpSplashTarget(owner, primary, other)
				&& PlayerPvpCombat.eligible(owner, (Player) other, CombatStyle.MELEE);
		}
		Npc npc = (Npc) other;
		return !npc.isRespawning() && npc.getDef().isAttackable() && !Summoning.isSummon(npc)
			&& Summoning.canSummonAttack(owner, npc);
	}
}
