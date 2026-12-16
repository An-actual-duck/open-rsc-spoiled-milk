package com.openrsc.server.model.container;

import com.openrsc.server.content.EnchantingItemEffects;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Immutable distribution of remaining uses for one catalog and otherwise
 * identical copies. A bank slot or noted stack can hold several balances.
 * Empty distributions are intermediate results, never persisted items.
 */
public final class ItemCharges {
	private final int catalog;
	private final int capacity;
	private final int quantity;
	private final long total;
	private final NavigableMap<Integer, Integer> counts;

	public static int capacityFor(int catalog) {
		int law = EnchantingItemEffects.getLawItemMaxCharges(catalog);
		return law > 0 ? law : EnchantingItemEffects.getNatureAlchemyAmuletMaxCharges(catalog);
	}

	public static ItemCharges full(int catalog, int quantity) {
		return of(catalog, Collections.singletonMap(capacityFor(catalog), quantity));
	}

	public static ItemCharges of(int catalog, Map<Integer, Integer> counts) {
		if (counts.isEmpty()) throw new IllegalArgumentException("Missing charge distribution");
		return new ItemCharges(catalog, new TreeMap<>(counts));
	}

	private ItemCharges(int catalog, TreeMap<Integer, Integer> owned) {
		this.catalog = catalog;
		capacity = capacityFor(catalog);
		if (capacity <= 0) throw new IllegalArgumentException("Item has no charge capacity");
		int units = 0;
		long uses = 0;
		for (Map.Entry<Integer, Integer> group : owned.entrySet()) {
			int balance = group.getKey();
			int count = group.getValue();
			if (balance < 0 || balance > capacity || count <= 0)
				throw new IllegalArgumentException("Invalid balance or quantity");
			units = Math.addExact(units, count);
			uses += (long) balance * count;
		}
		quantity = units;
		total = uses;
		counts = Collections.unmodifiableNavigableMap(owned);
	}

	public int catalog() { return catalog; }
	public int capacity() { return capacity; }
	public int quantity() { return quantity; }
	public long total() { return total; }
	public NavigableMap<Integer, Integer> counts() { return counts; }

	public int singleBalance() {
		if (quantity != 1) throw new IllegalStateException("Select exactly one item");
		return counts.firstKey();
	}

	public ItemCharges spend(int cost) {
		int current = singleBalance();
		if (cost <= 0 || cost > current) throw new IllegalArgumentException("Invalid charge cost");
		return of(catalog, Collections.singletonMap(current - cost, 1));
	}

	public ItemCharges recharge() {
		singleBalance();
		return full(catalog, 1);
	}

	public ItemCharges merge(ItemCharges incoming) {
		if (catalog != incoming.catalog) throw new IllegalArgumentException("Different item types");
		TreeMap<Integer, Integer> merged = new TreeMap<>(counts);
		incoming.counts.forEach((balance, count) -> merged.merge(balance, count, Math::addExact));
		return new ItemCharges(catalog, merged);
	}

	public static final class Split {
		public final ItemCharges selected;
		public final ItemCharges remaining;

		private Split(ItemCharges selected, ItemCharges remaining) {
			this.selected = selected;
			this.remaining = remaining;
		}
	}

	public Split takeExact(int balance, int amount) {
		if (amount <= 0 || amount > counts.getOrDefault(balance, 0))
			throw new IllegalArgumentException("Selected balance unavailable");
		TreeMap<Integer, Integer> rest = new TreeMap<>(counts);
		remove(rest, balance, amount);
		return new Split(of(catalog, Collections.singletonMap(balance, amount)), new ItemCharges(catalog, rest));
	}

	/** Withdraw the lowest positive balances first, then full, then empty. */
	public Split take(int amount) {
		if (amount <= 0 || amount > quantity) throw new IllegalArgumentException("Invalid withdrawal");
		TreeMap<Integer, Integer> selected = new TreeMap<>();
		TreeMap<Integer, Integer> rest = new TreeMap<>(counts);
		while (amount > 0) {
			Integer positive = rest.higherKey(0);
			int balance = positive == null ? 0 : positive;
			int moved = Math.min(amount, rest.get(balance));
			selected.put(balance, moved);
			remove(rest, balance, moved);
			amount -= moved;
		}
		return new Split(new ItemCharges(catalog, selected), new ItemCharges(catalog, rest));
	}

	private static void remove(TreeMap<Integer, Integer> counts, int balance, int amount) {
		int left = counts.get(balance) - amount;
		if (left == 0) counts.remove(balance);
		else counts.put(balance, left);
	}
}
