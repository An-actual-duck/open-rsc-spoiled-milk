package com.openrsc.server.content;

/** IDs reserved for the forty approved base pieces, ordered by reward tier. */
public final class ClueArmour {
	public static final int FIRST_ITEM_ID = 3517;
	public static final int FIRST_APPEARANCE_ID = 1261;
	public static final int ITEMS_PER_TIER = 30;
	private static final String[] FINISHES = {"G", "T", "B"};
	private static final int[] BASE_ITEMS = {
		108, 117, 206, 128, 124, // Bronze
		6, 8, 9, 2, 3, // Iron
		109, 118, 121, 129, 125, // Steel
		230, 196, 248, 433, 432, // Black
		110, 119, 122, 130, 126, // Mithril
		111, 120, 123, 131, 127, // Adamant
		112, 401, 402, 404, 403, // Rune
		1425, 1427, 1429, 1426, 1278 // Dragon
	};
	public static final int LAST_ITEM_ID = FIRST_ITEM_ID + BASE_ITEMS.length * FINISHES.length - 1;

	private ClueArmour() {
	}

	public static int baseId(int itemId) {
		if (itemId < FIRST_ITEM_ID || itemId > LAST_ITEM_ID) {
			return itemId;
		}
		return BASE_ITEMS[(itemId - FIRST_ITEM_ID) / FINISHES.length];
	}

	public static int appearanceId(int itemId) {
		return FIRST_APPEARANCE_ID + itemId - FIRST_ITEM_ID;
	}

	public static String suffix(int itemId) {
		return " (" + FINISHES[(itemId - FIRST_ITEM_ID) % FINISHES.length] + ")";
	}
}