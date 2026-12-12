package com.openrsc.server.content.monsterslayer;

import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.Slow;
import com.openrsc.server.content.npccombat.ColdNpcCombat;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import java.util.List;

public final class IceFiendCombat {
	private static final String COCOA = "slayer_hot_cocoa_until";
	private static final long WARMTH = 600_000L;

	private IceFiendCombat() {}

	private static long now(Player player) {
		return player.getWorld().getServer().getGameClock().currentTimeMillis();
	}

	private static long warmth(Player player) {
		return player.getCache().hasKey(COCOA) ? Math.max(0, player.getCache().getLong(COCOA) - now(player)) : 0;
	}

	public static void drink(Player player) {
		player.getCache().store(COCOA, now(player) + WARMTH);
		Slow.clearChill(player);
		ActionSender.sendActivePotionEffects(player);
		player.message("The hot cocoa protects you from Ice Fiend chills for 10 minutes.");
	}

	public static void appendStatuses(Player player, List<ActiveStatusEntry> statuses) {
		long remaining = warmth(player);
		if (remaining > 0) statuses.add(ActiveStatusEntry.item("slayer:hot_cocoa", MyWorldItemId.HOT_COCOA,
			(int) ((remaining + 999) / 1000)));
	}

	/** At attack commitment, before the next interval is calculated, even on a miss. */
	public static void attacked(Mob attacker, Mob target) {
		if (!(target instanceof Npc) || target.getID() != ColdNpcCombat.ICE_FIEND
			|| !(attacker instanceof Player) || !attacker.getConfig().WANT_MYWORLD) return;
		Player player = (Player) attacker;
		if (warmth(player) == 0) Slow.chill(player);
	}

	/** One chance per damaging primary melee strike, never a proc or recoil. */
	public static void clawHit(Mob attacker, Mob target, int damage) {
		if (damage <= 0 || !(attacker instanceof Player) || !attacker.getConfig().WANT_MYWORLD) return;
		Player player = (Player) attacker;
		if (player.getCarriedItems().getEquipment().hasEquipped(MyWorldItemId.ICE_FIEND_CLAW)
			&& player.getWorld().getServer().getCombatRandom().nextInt(100) < 10)
			Slow.apply(target, Slow.CAP_ONE, Slow.CAP_ONE);
	}
}
