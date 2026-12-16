package com.openrsc.server.model.container;

import com.openrsc.server.database.ItemChargeCodec;
import com.openrsc.server.database.ItemChargeMigration;
import com.openrsc.server.content.EnchantingItemEffects;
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
		sqliteRehearsal(args[0]);
		System.out.println("PASS charges, copy isolation, 2000 mixed-stack round trips and SQLite rehearsal");
	}

	private static long value(Statement sql, String query) throws SQLException {
		try (ResultSet rows=sql.executeQuery(query)) {
			check(rows.next(),query);
			return rows.getLong(1);
		}
	}

	private static void sqliteRehearsal(String path) throws SQLException {
		String url="jdbc:sqlite:" + path;
		try (Connection db=DriverManager.getConnection(url); Statement s=db.createStatement()) {
			s.executeUpdate("INSERT INTO itemstatuses VALUES (11,1662,1,0,0,0),(12,1662,4,1,0,23),"
				+ "(13,1709,1,0,1,1),(14,1744,5,0,0,0),(15,10,300,0,0,71)");
			s.executeUpdate("INSERT INTO invitems VALUES (2,11,0),(2,12,2),(3,15,1)");
			s.executeUpdate("INSERT INTO equipped VALUES (3,13)");
			s.executeUpdate("INSERT INTO bank VALUES (2,14,17)");
			s.executeUpdate("INSERT INTO auctions VALUES (1,1662,6,2,251,2,'seller','',0,'111',0),"
				+ "(2,1662,1,0,119,3,'other','',1,'123',0)");
			s.executeUpdate("INSERT INTO expired_auctions(playerID,item_id,item_amount,time,claimed) VALUES "
				+ "(3,1662,3,'112',0),(3,1662,1,'114',1)");
			s.executeUpdate("INSERT INTO player_cache(playerID,type,`key`,value) VALUES "
				+ "(2,0,'"+EnchantingItemEffects.getLawBankingChargesCacheKey(1662)+"','38'),"
				+ "(2,0,'"+EnchantingItemEffects.getNatureAlchemyChargesCacheKey(1744)+"','1'),"
				+ "(2,0,'myworld_death_ring_charge_14','23')");
			ItemChargeMigration migration = new ItemChargeMigration(db,"");
			migration.verifyStartup(false);
			try { migration.verifyStartup(true); throw new AssertionError("unconverted startup"); }
			catch(SQLException expected){check(expected.getMessage().contains("Offline"),expected.toString());}
			s.executeUpdate("CREATE TRIGGER interrupt BEFORE UPDATE ON expired_auctions BEGIN SELECT RAISE(ABORT,'interrupted'); END");
			try { migration.run(); throw new AssertionError("Expected failure during claim migration"); }
			catch(SQLException expected) {check(expected.getMessage().contains("interrupted"),expected.toString());}
			check(db.getAutoCommit() && value(s,"SELECT COUNT(*) FROM item_charge_version")==0,"rolled back marker");
			check(value(s,"SELECT COUNT(charge_state) FROM itemstatuses")==0 && value(s,"SELECT COUNT(charge_state) FROM auctions")==0,"rolled back items");
			check(value(s,"SELECT COUNT(*) FROM player_cache")==3,"kept keys");
			try { migration.verifyStartup(true); throw new AssertionError("interrupted startup"); }
			catch(SQLException expected){check(expected.getMessage().contains("Incomplete"),expected.toString());}
			s.executeUpdate("DROP TRIGGER interrupt");
			s.executeUpdate("INSERT INTO equipped VALUES(4,11)");
			try {migration.run();throw new AssertionError("double custody");}
			catch(SQLException expected){check(expected.getMessage().contains("duplicate"),expected.toString());}
			s.executeUpdate("DELETE FROM equipped WHERE playerID=4");
			ItemChargeMigration.Audit audit=migration.run();
			check(audit.converted && audit.charges==10503 && audit.units.size()==5,"owner totals " + audit.units);
			check(audit.units.get("inventory/2/1662")==5 && audit.units.get("listing/2/1662")==2,"partial sale");
			check(value(s,"SELECT COUNT(*) FROM auctions WHERE charge_state IS NOT NULL AND price=251 AND time='111'")==1,"listing retained");
			check(value(s,"SELECT COUNT(charge_state) FROM expired_auctions")==1,"claimed excluded");
			String notice = "`key`='" + ItemChargeMigration.NOTICE + "'";
			check(value(s,"SELECT COUNT(DISTINCT playerID) FROM player_cache WHERE "+notice)==2,"notice per affected owner");
			check(s.executeUpdate("DELETE FROM player_cache WHERE "+notice)==2,"one notice per owner");
			check(value(s,"SELECT COUNT(*) FROM player_cache")==1 && value(s,"SELECT value FROM player_cache")==23,"only retired keys removed");
			check(value(s,"SELECT COUNT(*) FROM itemstatuses WHERE itemID IN (11,12) AND durability=1000")==2,
				"legacy jewelry counters agree after complimentary recharge");
			check(value(s,"SELECT durability FROM itemstatuses WHERE itemID=15")==71,"unrelated durability untouched");
			s.executeUpdate("UPDATE itemstatuses SET charge_state='1/1662/0=1' WHERE itemID=11");
			s.executeUpdate("UPDATE itemstatuses SET charge_state='1/1662/0=1/38=2/742=1' WHERE itemID=12");
		}
		try(Connection db=DriverManager.getConnection(url); Statement s=db.createStatement()){
			ItemChargeMigration migration=new ItemChargeMigration(db,"");
			ItemChargeMigration.Audit audit=migration.run();
			migration.verifyStartup(true);
			check(value(s,"SELECT COUNT(*) FROM player_cache")==1,"no repeat notice");
			try { migration.verifyStartup(false); throw new AssertionError("legacy downgrade"); }
			catch(SQLException expected){check(expected.getMessage().contains("legacy writer"),expected.toString());}
			check(!audit.converted && audit.charges==6321,"reopen preserves spent and mixed copies " + audit.charges);
			s.executeUpdate("UPDATE itemstatuses SET charge_state=NULL WHERE itemID=11");
			reject(() -> {try { migration.run(); } catch(SQLException ex){throw new AssertionError(ex);}});
			check(value(s,"SELECT COUNT(charge_state) FROM itemstatuses WHERE itemID=11")==0,"no silent refill");
		}
	}
}
