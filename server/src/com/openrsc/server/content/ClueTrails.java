package com.openrsc.server.content;

import java.util.function.IntBinaryOperator;

/** Item IDs and drop rules for Spoiled Milk clue trails. */
public final class ClueTrails {
	public static final int SCROLL = 3488;
	public static final int FIND_HANS_SCROLL = 3489;
	public static final int FIND_FOUNTAIN_SCROLL = 3490;
	public static final int CASKET = 3491;
	public static final int TRIM_VOUCHER = 3492;

	private ClueTrails() {
	}

	/** The random source takes inclusive lower and upper bounds. */
	public static boolean rollScroll(IntBinaryOperator random) {
		return random.applyAsInt(1, 400) == 1;
	}
}
