package com.openrsc.server.model.container;

import com.openrsc.server.database.ItemChargeCodec;
import java.sql.*;
import java.util.Collections;
import java.util.Random;

public final class ItemChargesTest {
	private static final int NECKLACE = 1662;

	private static void check(boolean ok, String label) {
		if (!ok) throw new AssertionError(label);
	}

	private static void reject(Runnable action) {
		try {
			action.run();
			throw new AssertionError("Expected rejection");
		} catch (IllegalArgumentException | IllegalStateException | ArithmeticException expected) { }
	}

	private static ItemCharges copies(int balance, int count) {
		return ItemCharges.of(NECKLACE, Collections.singletonMap(balance, count));
	}

	private static Item loaded(int quantity, String encoded) {
		Item item = new Item(NECKLACE, quantity);
		ItemChargeCodec.read(item.getItemStatus(), encoded);
		return item;
	}

	public static void main(String[] args) throws Exception {
		int[] caps = {100, 200, 300, 500, 1000};
		for (int tier = 0; tier < 5; tier++) {
			for (int first : new int[]{1658, 1714, 1744})
				check(ItemCharges.capacityFor(first + tier) == caps[tier], "banking or alchemy capacity");
			check(ItemCharges.capacityFor(1709 + tier) == 3, "teleport capacity");
		}
		check(ItemChargeCodec.complimentaryRecharge(10, 1) == null, "ordinary items excluded");
		Item original = new Item(NECKLACE, 1, false, 123);
		original.getItemStatus().setCharges(copies(38, 1));
		original.getItemStatus().setDurability(71);
		original.setWielded(true);
		Item friend = original.copyWithItemId(456);
		check(friend.getItemId() == 456 && friend.isWielded() && friend.getItemStatus().getDurability() == 71,
			"new ID retains state");
		ItemCharges other = copies(742, 1);
		ItemCharges full = friend.getItemStatus().getCharges().recharge();
		friend.getItemStatus().setCharges(full);
		check(original.getItemStatus().getCharges().singleBalance() == 38, "no mutable alias");
		check(friend.copyForTransaction().getItemStatus().getCharges().singleBalance() == 1000, "return copy");
		check(other.singleBalance() == 742, "other copy unchanged");
		reject(() -> original.setAmount(2));
		reject(() -> original.setCatalogId(1658));
		reject(() -> copies(0, 1).spend(1));
		reject(() -> copies(1, 2).recharge());
		reject(() -> full.merge(ItemCharges.full(1718, 1)));
		reject(() -> copies(1000, Integer.MAX_VALUE).merge(full));
		check(copies(1000, Integer.MAX_VALUE).total() == 2147483647000L, "wide aggregate");

		ItemCharges bank = copies(1000, 8).merge(other).merge(copies(467, 1)).merge(copies(38, 1)).merge(copies(0, 1));
		check(bank.quantity() == 12 && bank.total() == 9247, "mixed bank stack");
		ItemStatus parent = new Item(NECKLACE, 12).getItemStatus();
		parent.setCharges(bank);
		parent.setDurability(71);
		ItemStatus stage = parent.copy();
		ItemStatus exact = stage.splitCharges(1, 467);
		check(exact.getDurability() == 71 && exact.getCharges().singleBalance() == 467, "exact selected state");
		check(parent.getAmount() == 12 && stage.getAmount() == 11, "detached split");
		exact.setNoted(true);
		reject(() -> stage.mergeCharges(exact));
		exact.setNoted(false);
		exact.setDurability(72);
		reject(() -> stage.mergeCharges(exact));
		exact.setDurability(71);
		reject(() -> stage.splitCharges(1, 467));
		check(stage.mergeCharges(exact).getCharges().counts().equals(bank.counts()), "full merge without mutation");
		check(stage.splitCharges(11, null).getAmount() == 11 && stage.getAmount() == 0, "withdraw all");
		reject(() -> ItemChargeCodec.write(stage));
		ItemCharges order = bank;
		for (int expected : new int[]{38,467,742,1000,1000,1000,1000,1000,1000,1000,1000,0}) {
			ItemCharges.Split split = order.take(1);
			check(split.selected.singleBalance() == expected, "withdrawal order");
			order = split.remaining;
		}
		check(order.quantity() == 0, "no phantom copy");
		reject(() -> bank.takeExact(38, 2));
		reject(() -> bank.take(13));
		Random rng = new Random(47);
		for (int i = 0; i < 2000; i++) {
			ItemCharges mixed = bank.merge(copies(rng.nextInt(1001), 1 + rng.nextInt(16)));
			ItemCharges.Split parts = mixed.take(1 + rng.nextInt(mixed.quantity()));
			Item note = new Item(NECKLACE, parts.selected.quantity(), true);
			note.getItemStatus().setCharges(parts.selected);
			Item restored = loaded(note.getAmount(), ItemChargeCodec.write(note.getItemStatus()));
			check(parts.remaining.merge(restored.getItemStatus().getCharges()).counts().equals(mixed.counts()),
				"split, serialize and merge conserve every balance");
		}
		for (String bad : new String[]{null,"","2/1662/38=1","1/1661/38=1","1/1662/38=1/38=1",
			"1/1662/1001=1","1/1662/-1=1","1/1662/1=0","1/1662/1=2"}) reject(() -> loaded(1, bad));
		sqliteRehearsal();
		System.out.println("PASS charges, copy isolation, 2000 mixed-stack round trips and SQLite rehearsal");
	}

	// Disposable model of the migration transaction. No production schema or account access.
	private static void sqliteRehearsal() throws Exception {
		try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
			 Statement sql = db.createStatement()) {
			sql.execute("CREATE TABLE sample (id INTEGER PRIMARY KEY, amount INTEGER, charges TEXT)");
			sql.execute("INSERT INTO sample VALUES(1,1,NULL),(2,8,NULL)");
			sql.execute("CREATE TABLE migrations (version INTEGER PRIMARY KEY)");
			db.setAutoCommit(false);
			migrate(db);
			db.rollback();
			check(migrate(db), "interrupted migration can retry");
			db.commit();
			try (ResultSet rows = sql.executeQuery("SELECT * FROM sample ORDER BY id")) {
				while (rows.next()) {
					int count = rows.getInt("amount");
					Item item = loaded(count, rows.getString("charges"));
					check(item.getItemStatus().getCharges().total() == count * 1000L, "full recharge per copy");
				}
			}
			Item spent = loaded(1, ItemChargeCodec.complimentaryRecharge(NECKLACE, 1));
			spent.getItemStatus().setCharges(spent.getItemStatus().getCharges().spend(1000));
			try (PreparedStatement save = db.prepareStatement("UPDATE sample SET charges=? WHERE id=1")) {
				save.setString(1, ItemChargeCodec.write(spent.getItemStatus()));
				save.executeUpdate();
			}
			db.commit();
			check(!migrate(db), "migration cannot run twice");
			try (ResultSet row = sql.executeQuery("SELECT charges FROM sample WHERE id=1")) {
				check(row.next() && loaded(1, row.getString(1)).getItemStatus().getCharges().singleBalance() == 0,
					"zero survives a second migration attempt");
			}
		}
	}

	private static boolean migrate(Connection db) throws SQLException {
		try (Statement sql = db.createStatement();
			 PreparedStatement write = db.prepareStatement("UPDATE sample SET charges=? WHERE id=?")) {
			if (sql.executeUpdate("INSERT OR IGNORE INTO migrations VALUES(1)") == 0) return false;
			try (ResultSet rows = sql.executeQuery("SELECT id,amount FROM sample")) {
				while (rows.next()) {
					write.setString(1, ItemChargeCodec.complimentaryRecharge(NECKLACE, rows.getInt(2)));
					write.setInt(2, rows.getInt(1));
					write.addBatch();
				}
			}
			write.executeBatch();
			return true;
		}
	}
}
