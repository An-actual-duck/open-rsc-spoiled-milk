package com.openrsc.server.database;

import com.openrsc.server.model.container.ItemCharges;
import com.openrsc.server.model.container.ItemStatus;
import java.util.Map;
import java.util.TreeMap;

/** Versioned value for one item status row, including bank and noted stacks. */
public final class ItemChargeCodec {
	private ItemChargeCodec() { }

	/** Called only by a migration transaction for a known legacy row. */
	public static String complimentaryRecharge(int catalog, int quantity) {
		return ItemCharges.capacityFor(catalog) == 0 ? null : encode(ItemCharges.full(catalog, quantity));
	}

	private static String encode(ItemCharges charges) {
		StringBuilder result = new StringBuilder("1/").append(charges.catalog());
		for (Map.Entry<Integer, Integer> group : charges.counts().entrySet())
			result.append('/').append(group.getKey()).append('=').append(group.getValue());
		return result.toString();
	}

	/** Escrow rows are homogeneous. The same balance survives a partial sale. */
	public static Integer marketBalance(ItemStatus status) {
		ItemCharges charges = status.getCharges();
		if (charges == null && ItemCharges.capacityFor(status.getCatalogId()) == 0) return null;
		if (charges == null || charges.counts().size() != 1)
			throw new IllegalArgumentException("Mixed charges cannot be listed");
		int balance = charges.counts().firstKey();
		if (balance != 0 && balance != charges.capacity())
			throw new IllegalArgumentException("Only full or empty jewelry can be listed");
		return balance;
	}

	public static Integer readMarket(int catalog, int amount, String encoded) {
		ItemStatus status = new ItemStatus();
		status.setCatalogId(catalog);
		status.setAmount(amount);
		read(status, encoded);
		return marketBalance(status);
	}

	public static String writeMarket(int catalog, int amount, Integer balance) {
		if (balance == null && ItemCharges.capacityFor(catalog) == 0) return null;
		if (balance == null || (balance != 0 && balance != ItemCharges.capacityFor(catalog)))
			throw new IllegalArgumentException("Invalid auction condition");
		return encode(ItemCharges.of(catalog, java.util.Collections.singletonMap(balance, amount)));
	}

	public static String write(ItemStatus status) {
		ItemCharges charges = status.getCharges();
		if (charges != null) {
			if (charges.quantity() == 0) throw new IllegalStateException("Remove depleted stack before saving");
			return encode(charges);
		}
		if (ItemCharges.capacityFor(status.getCatalogId()) != 0)
			throw new IllegalStateException("Missing persistent charges on save");
		return null;
	}

	/** Read after catalog and amount. A missing balance never triggers a recharge. */
	public static void read(ItemStatus status, String value) {
		int catalog = status.getCatalogId();
		int capacity = ItemCharges.capacityFor(catalog);
		if (value == null && capacity == 0) return;
		if (value == null || capacity == 0 || value.length() > 32L + 24L * (capacity + 1))
			throw new IllegalArgumentException("Missing or unexpected charge data");
		String[] parts = value.split("/", -1);
		if (parts.length < 3 || !"1".equals(parts[0]) || !Integer.toString(catalog).equals(parts[1]))
			throw new IllegalArgumentException("Unsupported or mismatched charge record");
		Map<Integer, Integer> counts = new TreeMap<>();
		for (int i = 2; i < parts.length; i++) {
			int sep = parts[i].indexOf('=');
			if (sep < 1 || counts.put(Integer.parseInt(parts[i].substring(0, sep)),
					Integer.parseInt(parts[i].substring(sep + 1))) != null)
				throw new IllegalArgumentException("Invalid or duplicate charge group");
		}
		status.setCharges(ItemCharges.of(catalog, counts));
	}
}
