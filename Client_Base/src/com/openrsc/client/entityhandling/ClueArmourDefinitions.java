package com.openrsc.client.entityhandling;

import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import orsc.Config;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/** Named cache sprites for the eight clue reward sets. */
public final class ClueArmourDefinitions {
	private static final int FIRST_ITEM_ID = 3517;
	private static final int FIRST_ANIMATION = 1260;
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
	private static final String[] TIERS = {"Easy", "Medium", "Hard", "Elite"};
	private static final int[] SCROLLS = {3500, 3505, 3509, 3513};

	private ClueArmourDefinitions() {
	}

	static void addItems(IntFunction<ItemDef> getBaseItem, Consumer<ItemDef> register) {
		for (int tier = 0; tier < TIERS.length; tier++) {
			int scroll = SCROLLS[tier];
			for (int step = 0; step < 3; step++) {
				register.accept(new ItemDef("Clue scroll (" + TIERS[tier] + ")",
					"A handwritten hint leading to buried treasure.", "Read", 0, 29, "items:29",
					false, false, 0, 0, false, true, false, scroll + step));
			}
			register.accept(new ItemDef("Trail casket (" + TIERS[tier] + ")",
				"A small chest recovered from a clue trail.", "Open", 0, 187, "items:187",
				false, false, 0, 0, false, true, false, scroll + 3));
		}
		register.accept(new ItemDef("Armour trim voucher", "Redeem for a trimmed Bronze or Iron reward.",
			"Redeem", 0, 402, "items:402", false, false, 0, 0, false, true, false, 3504));

		int id = FIRST_ITEM_ID;
		for (int baseId : BASE_ITEMS) {
			ItemDef base = getBaseItem.apply(baseId);
			for (String finish : FINISHES) {
				String command = base.command == null ? "" : String.join(",", base.command);
				register.accept(new ItemDef(base.name + " (" + finish + ")", base.description, command,
					base.basePrice, base.spriteID, "items:" + spriteName(id), base.stackable, base.wieldable,
					base.wearableID, 0, base.membersItem, base.untradeable, base.noteable, id));
				id++;
			}
		}
	}

	static void appendAnimations(List<AnimationDef> animations) {
		if (!Config.S_WANT_CUSTOM_SPRITES) {
			return;
		}
		if (animations.size() != FIRST_ANIMATION) {
			throw new IllegalStateException("Clue armour appearance ID allocation moved");
		}
		for (int offset = 0; offset < BASE_ITEMS.length * FINISHES.length; offset++) {
			animations.add(new AnimationDef(spriteName(FIRST_ITEM_ID + offset),
				"equipment", 0, 0, true, false, 0));
		}
	}

	public static boolean isAnimation(int index) {
		return index >= FIRST_ANIMATION && index < FIRST_ANIMATION + BASE_ITEMS.length * FINISHES.length;
	}

	private static String spriteName(int itemId) {
		return "cluetrim" + itemId;
	}
}