package com.openrsc.server.content;

import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.model.entity.player.Player;

import java.util.function.IntBinaryOperator;

/** Item IDs, eligible kills and reward pools for Spoiled Milk clue trails. */
public final class ClueTrails {
	public static final int SCROLL = 3502;
	public static final int FIND_HANS_SCROLL = 3503;
	public static final int FIND_FOUNTAIN_SCROLL = 3504;
	public static final int CASKET = 3505;
	public static final int TRIM_VOUCHER = 3506;

	public enum Tier {
		EASY("Easy", SCROLL, 30, 280),
		MEDIUM("Medium", 3507, 55, 200),
		HARD("Hard", 3511, 80, 140),
		ELITE("Elite", 3515, 110, 100);

		public final String label;
		public final int scrollId;
		public final int minimumCombat;
		public final int odds;

		Tier(String label, int scrollId, int minimumCombat, int odds) {
			this.label = label;
			this.scrollId = scrollId;
			this.minimumCombat = minimumCombat;
			this.odds = odds;
		}

		public int firstRewardId() {
			return ClueArmour.FIRST_ITEM_ID + ordinal() * ClueArmour.ITEMS_PER_TIER;
		}
	}

	private static final Tier[] TIERS = Tier.values();

	private ClueTrails() {
	}

	public static Tier forItem(int id) {
		for (Tier tier : TIERS) {
			if (id >= tier.scrollId && id <= tier.scrollId + 3) {
				return tier;
			}
		}
		return null;
	}

	public static Tier forKill(int npcCombat) {
		for (int index = TIERS.length - 1; index >= 0; index--) {
			if (npcCombat >= TIERS[index].minimumCombat) {
				return TIERS[index];
			}
		}
		return null;
	}

	/** The random source takes inclusive lower and upper bounds. */
	public static boolean rollScroll(Tier tier, IntBinaryOperator random) {
		return tier != null && random.applyAsInt(1, tier.odds) == 1;
	}

	private static boolean worldAllowsReward(Player player, int itemId) {
		if (player.getConfig().RESTRICT_ITEM_ID >= 0 && itemId > player.getConfig().RESTRICT_ITEM_ID) {
			return false;
		}
		ItemDefinition def = player.getWorld().getServer().getEntityHandler().getItemDef(itemId);
		return def != null && (player.getConfig().MEMBER_WORLD || !def.isMembersOnly());
	}

	public static int rollReward(Player player, Tier tier, IntBinaryOperator random) {
		int[] available = new int[ClueArmour.ITEMS_PER_TIER];
		int count = 0;
		int first = tier.firstRewardId();
		for (int id = first; id < first + ClueArmour.ITEMS_PER_TIER; id++) {
			if (worldAllowsReward(player, id)) {
				// A client that cannot represent the whole pool must not narrow its odds.
				if (player.getClientLimitations().maxItemId < id
					|| player.getClientLimitations().maxAnimationId < ClueArmour.appearanceId(id) - 1) {
					return -1;
				}
				available[count++] = id;
			}
		}
		return count == 0 ? -1 : available[random.applyAsInt(0, count - 1)];
	}
}