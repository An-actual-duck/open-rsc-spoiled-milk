package com.openrsc.server.model.container;

import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The backpack grid, separate from the packed item list used by gameplay packets. */
final class InventorySlots {
	private final Map<Item, Integer> positions = new IdentityHashMap<>();

	void place(Item item, int slot) {
		positions.put(item, slot);
	}

	void replace(Item oldItem, Item newItem) {
		Integer slot = positions.remove(oldItem);
		if (slot != null) place(newItem, slot);
	}

	int[] snapshot(List<Item> items, int capacity) {
		Set<Item> present = Collections.newSetFromMap(new IdentityHashMap<>());
		present.addAll(items);
		positions.keySet().retainAll(present);

		BitSet used = new BitSet(capacity);
		int[] slots = new int[items.size()];
		for (int i = 0; i < items.size(); i++) {
			Integer slot = positions.get(items.get(i));
			if (slot == null || slot < 0 || slot >= capacity || used.get(slot)) {
				slots[i] = -1;
			} else {
				slots[i] = slot;
				used.set(slot);
			}
		}
		for (int i = 0; i < slots.length; i++) {
			if (slots[i] >= 0) continue;
			int slot = used.nextClearBit(0);
			place(items.get(i), slot);
			slots[i] = slot;
			used.set(slot);
		}
		return slots;
	}

	boolean move(List<Item> items, int capacity, int from, int to, boolean insert, int expectedItem) {
		if (from < 0 || from >= capacity || to < 0 || to >= capacity || from == to) return false;
		int[] slots = snapshot(items, capacity);
		int source = -1;
		int target = -1;
		for (int i = 0; i < slots.length; i++) {
			if (slots[i] == from) source = i;
			if (slots[i] == to) target = i;
		}
		if (source < 0) return false;
		Item item = items.get(source);
		int identity = item.getCatalogId() | (item.getNoted() ? 0x8000 : 0);
		if (expectedItem != identity) return false;

		if (target >= 0) {
			if (insert) {
				int direction = from < to ? -1 : 1;
				int lower = Math.min(from, to);
				int upper = Math.max(from, to);
				for (int i = 0; i < slots.length; i++) {
					if (i != source && slots[i] >= lower && slots[i] <= upper) {
						place(items.get(i), slots[i] + direction);
					}
				}
			} else {
				place(items.get(target), from);
			}
		}
		place(item, to);
		return true;
	}
}
