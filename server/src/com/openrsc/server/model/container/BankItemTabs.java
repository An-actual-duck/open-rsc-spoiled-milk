package com.openrsc.server.model.container;

import com.openrsc.server.content.LegacyAmuletCompatibility;
import com.openrsc.server.model.Cache;

import java.util.BitSet;
import java.util.Base64;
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
	// Bank's list lock guards tab changes together with stock. Keep all
	// selection reads and writes under the same monitor, including remaps.
	private int active;
	private static final String SORT_KEY = "bank_tab_sort_v1";
	private final int[] sorts = new int[LIMIT + 1];

	// Each bit skips one visual cell in the packed, pin-aware order of this tab.
	private final BitSet[] gaps = new BitSet[LIMIT + 1];

	BankItemTabs() {
		for (int tab = 0; tab <= LIMIT; tab++) gaps[tab] = new BitSet();
	}

	byte[][] gapMasks() {
		byte[][] masks = new byte[gaps.length][];
		for (int tab = 0; tab <= LIMIT; tab++) masks[tab] = gaps[tab].toByteArray();
		return masks;
	}

	private int cell(int tab, int ordinal) {
		int cell = 0;
		while (ordinal-- > 0) cell = gaps[tab].nextClearBit(cell) + 1;
		return gaps[tab].nextClearBit(cell);
	}

	int fillFirstGap(int tab) {
		int index = gaps[tab].nextSetBit(0);
		if (index >= 0) gaps[tab].clear(index);
		return index;
	}

	boolean trim(int tab, int count) {
		BitSet mask = gaps[tab];
		if (mask.isEmpty()) return false;
		int end = count == 0 ? 0 : cell(tab, count - 1) + 1;
		if (end >= mask.length()) return false;
		mask.clear(end, mask.length());
		return true;
	}

	void vacate(int tab, int ordinal) {
		gaps[tab].set(cell(tab, ordinal));
	}

	/** Returns the packed insertion index, rejecting stale drops onto occupied cells. */
	synchronized int place(int tab, int count, int sourceOrdinal, int destination) {
		if (tab < 0 || tab > count() || (active != 0 && active != tab) || sorts[active] != 0) return -1;
		BitSet mask = gaps[tab];
		int end = count == 0 ? 0 : cell(tab, count - 1) + 1;
		if (destination < end && !mask.get(destination)) return -1;
		if (sourceOrdinal >= 0) vacate(tab, sourceOrdinal);
		if (destination > end) mask.set(end, destination);
		mask.clear(destination);
		int index = destination - mask.get(0, destination).cardinality();
		trim(tab, count + (sourceOrdinal < 0 ? 1 : 0));
		return index;
	}

	int[] sorts() { return sorts.clone(); }

	synchronized boolean sort(int tab, int mode) {
		if (tab != active || mode < 0 || mode > 7 || mode == 4) return false;
		sorts[tab] = mode;
		return true;
	}

	int tabOf(int catalogId) {
		return memberships.getOrDefault(catalogId, 0);
	}

	int count() {
		int count = 0;
		for (int tab : memberships.values()) count = Math.max(count, tab);
		return count;
	}

	synchronized int active() {
		return active;
	}

	synchronized boolean select(int tab) {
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

	synchronized boolean swapTabs(int first, int second) {
		int count = count();
		if (first < 1 || second < 1 || first > count || second > count || first == second) return false;
		memberships.replaceAll((catalog, tab) -> swapped(tab, first, second));
		BitSet mask = gaps[first];
		gaps[first] = gaps[second];
		gaps[second] = mask;
		int sort = sorts[first];
		sorts[first] = sorts[second];
		sorts[second] = sort;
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

	private synchronized boolean compact() {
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
		for (int tab = 1; tab <= LIMIT; tab++) {
			if (used[tab]) {
				sorts[remap[tab]] = sorts[tab];
				gaps[remap[tab]] = gaps[tab];
			}
		}
		java.util.Arrays.fill(sorts, next + 1, sorts.length, 0);
		for (int tab = next + 1; tab <= LIMIT; tab++) gaps[tab] = new BitSet();
		active = remap[active];
		return changed;
	}

	synchronized void load(Cache cache) {
		memberships.clear();
		for (int tab = 0; tab <= LIMIT; tab++) {
			String prefix = "bank_gaps_v1_" + tab + "_";
			StringBuilder value = new StringBuilder();
			for (int n = 0; cache.hasKey(prefix + n); n++) value.append(cache.getString(prefix + n));
			try {
				gaps[tab] = BitSet.valueOf(Base64.getDecoder().decode(value.toString()));
			} catch (IllegalArgumentException malformed) {
				gaps[tab].clear();
			}
		}
		int encoded = cache.hasKey(SORT_KEY) ? cache.getInt(SORT_KEY) : 0;
		for (int i = 0; i <= LIMIT; i++) sorts[i] = (encoded >>> (3 * i)) & 7;
		active = 0;
		// Recover the remaining chunks if a saved record is missing or malformed.
		Map<Integer, String> chunks = new TreeMap<>();
		cache.getCacheMap().forEach((key, value) -> {
			int index = membershipChunk(key);
			if (index >= 0 && value instanceof String) chunks.put(index, (String) value);
		});
		Map<Integer, Integer> legacyMemberships = new TreeMap<>();
		for (String chunk : chunks.values()) {
			for (String entry : chunk.split(",")) {
				int separator = entry.indexOf(':');
				if (separator < 0) continue;
				try {
					int catalog = Integer.parseInt(entry.substring(0, separator));
					int tab = Integer.parseInt(entry.substring(separator + 1));
					if (catalog >= 0 && tab >= 1 && tab <= LIMIT) {
						int currentCatalog = LegacyAmuletCompatibility.canonicalCatalogId(catalog);
						if (currentCatalog == catalog) assign(catalog, tab);
						else legacyMemberships.putIfAbsent(currentCatalog, tab);
					}
				} catch (NumberFormatException ignored) {
					// Keep the other valid memberships in this chunk.
				}
			}
		}
		// The bank loads legacy jewelry under its current catalog ID.
		legacyMemberships.forEach((catalog, tab) -> {
			if (tabOf(catalog) == 0) assign(catalog, tab);
		});
		compact();
	}

	private static int membershipChunk(String key) {
		if (!key.startsWith(KEY)) return -1;
		try {
			return Integer.parseInt(key.substring(KEY.length()));
		} catch (NumberFormatException ignored) {
			return -1;
		}
	}

	void save(Cache cache) {
		synchronized (cache) {
			writeCache(cache);
		}
	}

	private void writeCache(Cache cache) {
		for (int tab = 0; tab <= LIMIT; tab++) {
			String prefix = "bank_gaps_v1_" + tab + "_";
			String value = Base64.getEncoder().encodeToString(gaps[tab].toByteArray());
			int n = 0;
			for (int start = 0; start < value.length(); start += CHUNK_LENGTH) {
				cache.store(prefix + n++, value.substring(start, Math.min(value.length(), start + CHUNK_LENGTH)));
			}
			while (cache.hasKey(prefix + n)) cache.remove(prefix + n++);
		}
		int encoded = 0;
		for (int i = 0; i <= LIMIT; i++) encoded |= sorts[i] << (3 * i);
		if (encoded != 0) cache.store(SORT_KEY, encoded);
		else if (cache.hasKey(SORT_KEY)) cache.remove(SORT_KEY);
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
		int writtenChunks = chunk;
		cache.getCacheMap().keySet().removeIf(key -> membershipChunk(key) >= writtenChunks);
	}
}
