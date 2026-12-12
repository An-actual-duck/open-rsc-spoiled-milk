package com.openrsc.client.entityhandling.instances;

/** A single balance or the range of balances in a noted stack. */
public final class ChargeSummary {
	public final int capacity, lowest, highest;
	public ChargeSummary(int capacity, int lowest, int highest) {
		if (lowest < 0 || lowest > highest || highest > capacity || capacity <= 0)
			throw new IllegalArgumentException("Invalid item charge range");
		this.capacity = capacity;
		this.lowest = lowest;
		this.highest = highest;
	}

	public int color() {
		if (lowest != highest) return 0x90CAFF;
		if (lowest == 0) return 0xAAAAAA;
		if (lowest * 10 <= capacity) return 0xFF665C;
		return lowest * 2 <= capacity ? 0xFFDD44 : 0x66EE66;
	}

	public String label() {
		return (lowest == highest ? "Charges " + lowest : "Mixed charges " + lowest + "-" + highest) + "/" + capacity;
	}
}
