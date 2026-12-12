package com.openrsc.server.model.container;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class InventorySlotsTest {
	public static void main(String[] args) {
		Item sword = new Item(1, 1, false, 11);
		Item note = new Item(2, 5, true, 12);
		Item shield = new Item(3, 1, false, 13);
		List<Item> items = new ArrayList<>(Arrays.asList(sword, note, shield));
		InventorySlots slots = new InventorySlots();

		checkSlots(slots, items, 0, 1, 2);
		check(slots.move(items, 30, 0, 29, false, 1), "move to last empty cell");
		checkSlots(slots, items, 29, 1, 2);
		check(!slots.move(items, 30, 1, 6, false, 2), "noted identity is checked");
		check(!slots.move(items, 30, 29, 30, false, 1), "locked cell is rejected");
		check(slots.move(items, 30, 29, 2, false, 1), "swap occupied cells");
		checkSlots(slots, items, 2, 1, 29);
		check(slots.move(items, 30, 2, 9, true, 1), "insert into empty cell leaves all other positions");
		checkSlots(slots, items, 9, 1, 29);
		check(slots.move(items, 30, 1, 9, true, 0x8002), "insert into occupied cell");
		checkSlots(slots, items, 8, 9, 29);

		int[] savedSlots = slots.snapshot(items, 30);
		InventorySlots loaded = new InventorySlots();
		for (int index = 0; index < items.size(); index++) loaded.place(items.get(index), savedSlots[index]);
		checkSlots(loaded, items, 8, 9, 29);

		items.remove(note);
		Item food = new Item(4, 1, false, 14);
		items.add(food);
		checkSlots(loaded, items, 8, 29, 0);
		Item converted = new Item(5, 1, false, 11);
		loaded.replace(items.set(0, converted), converted);
		checkSlots(loaded, items, 8, 29, 0);
		System.out.println("PASS: backpack gaps, swap and insert, persistence layout, and slot reuse");
	}

	private static void checkSlots(InventorySlots slots, List<Item> items, int... expected) {
		int[] actual = slots.snapshot(items, 30);
		check(Arrays.equals(actual, expected), "expected " + Arrays.toString(expected) + ", got " + Arrays.toString(actual));
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
