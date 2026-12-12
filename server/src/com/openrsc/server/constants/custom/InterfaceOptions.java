package com.openrsc.server.constants.custom;

import java.util.HashMap;
import java.util.Map;

public enum InterfaceOptions {

	SWAP_CERT(0), // market cert
	SWAP_NOTE(1), // bank cert
	BANK_SWAP(2),
	BANK_INSERT(3),
	INVENTORY_INSERT(4),
	INVENTORY_SWAP(5),
	CANCEL_BATCH(6),
	IRONMAN_MODE(7),
	BANK_PIN(8),
	UNUSED(9), // 9 unused
	AUCTION(10),
	CLAN(11),
	PARTY(12),
	POINTS(13),
	PRODUCTION_SELECT_RECIPE(14),
	PRODUCTION_QUANTITY_DOWN_ONE(15),
	PRODUCTION_QUANTITY_DOWN_FIVE(16),
	PRODUCTION_QUANTITY_UP_ONE(17),
	PRODUCTION_QUANTITY_UP_FIVE(18),
	PRODUCTION_START(19),
	PRODUCTION_CLOSE(20),
	AUTO_CAST_SPELL(21),
	CAST_SUMMON(22),
	BANK_ITEM_PIN(23),
	PRODUCTION_REMEMBER_TOGGLE(24),
	PRODUCTION_BACK(25),
	CAST_CLERIC_SPELL(26),
	PRODUCTION_KEEP_OPEN_TOGGLE(27),
	PRODUCTION_TABS(28),
	SHOP_TABS(29),
	SHOP_SELECT_TAB(30),
	BANK_FILTER_TABS(31),
	BANK_SAVE_FILTER_TAB(32),
	QUEST_COMPLETION_PRESENTATION(33),
	TUTORIAL_REWARD_CLOSED(34),
	ATTACK_POSES(35),
	INVENTORY_SLOT_LAYOUT(36),
	BANK_ITEM_TABS(37),
	BANK_SELECT_ITEM_TAB(38),
	BANK_MOVE_ITEM_TO_TAB(39),
	BANK_COLLAPSE_ITEM_TAB(40),
	BANK_SWAP_ITEM_TABS(41),
	BANK_SORT_TAB(42),
	BANK_MOVE_CATEGORY(43),
	BANK_PLACE_ITEM(44);

	private int option;

	private static final Map<Integer, InterfaceOptions> byId = new HashMap<Integer, InterfaceOptions>();

	static {
		for (InterfaceOptions option : InterfaceOptions.values()) {
			if (byId.put(option.id(), option) != null) {
				throw new IllegalArgumentException("duplicate id: " + option.id());
			}
		}
	}

	public static InterfaceOptions getById(Integer id) {
		return byId.getOrDefault(id, null);
	}

	InterfaceOptions(int option) {
		this.option = option;
	}

	public int id() {
		return this.option;
	}
}
