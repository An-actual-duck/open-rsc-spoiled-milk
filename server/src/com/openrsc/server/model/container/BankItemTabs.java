package com.openrsc.server.model.container;

import com.openrsc.server.model.Cache;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Manual bank tab membership. Identical stacks and their pinned placeholder share a tab. */
final class BankItemTabs {
	static final int LIMIT = 9;
	private static final String KEY = "bank_item_tabs_v1_";
	private static final int CHUNK_LENGTH = 145;
	private final Map<Integer, Integer> memberships = new TreeMap<>();
	private int active;

	int tabOf(int catalogId) {
		return memberships.getOrDefault(catalogId, 0);
	}

	int count() {
		int count = 0;
		for (int tab : memberships.values()) count = Math.max(count, tab);
		return count;
	}

	int active() {
		return active;
	}

	boolean select(int tab) {
		if (tab < 0 || tab > count()) return false;
		active = tab;
		return true;
	}

	boolean validDrop(int tab) {
		return tab >= 0 && tab <= LIMIT && tab <= count() + 1;
	}

	void assign(int catalogId, int tab) {
		if (tab == 0) memberships.remove(catalogId);
		else memberships.put(catalogId, tab);
	}

	Set<Integer> collapse(int tab) {
		Set<Integer> affected = new HashSet<>();
		if (tab < 1 || tab > count()) return affected;
		memberships.entrySet().removeIf(entry -> {
			if (entry.getValue() != tab) return false;
			affected.add(entry.getKey());
			return true;
		});
		compact();
		return affected;
	}

	boolean swapTabs(int first, int second) {
		int count = count();
		if (first < 1 || second < 1 || first > count || second > count || first == second) return false;
		memberships.replaceAll((catalog, tab) -> swapped(tab, first, second));
		active = swapped(active, first, second);
		return true;
	}

	private static int swapped(int tab, int first, int second) {
		if (tab == first) return second;
		return tab == second ? first : tab;
	}

	boolean retain(Set<Integer> present) {
		boolean removed = memberships.keySet().retainAll(present);
		return compact() || removed;
	}

	private boolean compact() {
		boolean[] used = new boolean[LIMIT + 1];
		for (int tab : memberships.values()) used[tab] = true;
		int[] remap = new int[LIMIT + 1];
		boolean changed = false;
		int next = 0;
		for (int tab = 1; tab <= LIMIT; tab++) {
			if (used[tab]) {
				remap[tab] = ++next;
				changed |= remap[tab] != tab;
			}
		}
		if (changed) memberships.replaceAll((catalog, tab) -> remap[tab]);
		active = remap[active];
		return changed;
	}

	void load(Cache cache) {
		memberships.clear();
		active = 0;
		for (int chunk = 0; cache.hasKey(KEY + chunk); chunk++) {
			try {
				for (String entry : cache.getString(KEY + chunk).split(",")) {
					int separator = entry.indexOf(':');
					if (separator < 0) continue;
					int catalog = Integer.parseInt(entry.substring(0, separator));
					int tab = Integer.parseInt(entry.substring(separator + 1));
					if (catalog >= 0 && tab >= 1 && tab <= LIMIT) assign(catalog, tab);
				}
			} catch (IllegalArgumentException ignored) {
				// A malformed preference cannot prevent the account from loading.
			}
		}
		compact();
	}

	void save(Cache cache) {
		int chunk = 0;
		StringBuilder contents = new StringBuilder();
		for (Map.Entry<Integer, Integer> entry : memberships.entrySet()) {
			String value = entry.getKey() + ":" + entry.getValue();
			if (contents.length() + value.length() + 1 > CHUNK_LENGTH) {
				cache.store(KEY + chunk++, contents.toString());
				contents.setLength(0);
			}
			if (contents.length() > 0) contents.append(',');
			contents.append(value);
		}
		if (contents.length() > 0) cache.store(KEY + chunk++, contents.toString());
		while (cache.hasKey(KEY + chunk)) cache.remove(KEY + chunk++);
	}
}
