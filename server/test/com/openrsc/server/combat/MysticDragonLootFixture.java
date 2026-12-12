package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcDrops;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.DropTable;
import com.openrsc.server.content.npccombat.MysticBlueDragon;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MysticDragonLootFixture {
	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.recordDropLogs();
			h.server().getConfig().MEMBER_WORLD = true;
			h.server().getConfig().VALUABLE_DROP_MESSAGES = false;
			Player player = h.player("mysticloot", 440, 440);
			player.getClientLimitations().maxItemId = 65535;
			h.recordOutgoingPackets(player);
			NpcDrops drops = h.world().getNpcDrops();
			for (int id : new int[]{MysticBlueDragon.ID, NpcId.ELDER_GREEN_DRAGON.id()}) {
				for (double share : new double[]{1.0, 0.5}) {
					for (boolean win : new boolean[]{true, false}) {
						double limit = share / 64;
						double roll = win ? Math.nextDown(limit) : limit;
						h.random().reset(1);
						if (id == MysticBlueDragon.ID) h.random().scriptDoubles(roll);
						else h.random().scriptDoubles(0.9, roll);
						List<Item> result = drops.rollHiddenUniqueDrops(id, share);
						check(win ? result.size() == 1 && result.get(0).getCatalogId() == ItemId.RAW_DRAGON_METAL.id()
							: result.isEmpty(), "metal boundary " + id);
					}
				}
			}
			for (int n = 1; n <= 3; n++) {
				Npc dragon = h.npc(MysticBlueDragon.ID, 440 + n, 440);
				dragon.updateRegion();
				h.random().reset(1);
				h.random().scriptInts(n - 1, 0, 0).scriptDoubles(0.0);
				dragon.dropItems(player);
				for (int id : new int[]{ItemId.DRAGON_BONES.id(), MyWorldItemId.MYSTIC_BLUE_DRAGON_HIDE,
						MyWorldItemId.FROZEN_SCALE, ItemId.RAW_DRAGON_METAL.id(), ItemId.DEATH_RUNE.id()}) {
					GroundItem item = h.world().getRegionManager().getRegion(dragon.getLocation())
						.getItem(id, dragon.getLocation(), player);
					int amount = id == MyWorldItemId.FROZEN_SCALE ? n : id == ItemId.DEATH_RUNE.id() ? 100 : 1;
					check(item != null && item.getAmount() == amount, "ground drop " + id + " x" + amount);
				}
			}
			DropTable table = drops.getDropTable(MysticBlueDragon.ID).clone();
			table.invariableItems(player);
			check(table.getTotalWeight() == 128, "loot budget");
			Set<Integer> items = new HashSet<>();
			for (int slot = 0; slot < 128; slot++) {
				int count = slot < 96 ? 6 : slot < 120 ? 18 : 12;
				for (int index = 0; index < count; index++) {
					h.random().reset(1);
					h.random().scriptInts(slot, index);
					List<Item> loot = table.rollPersonalLoot(player, 1.0);
					check(loot.size() == 1, "one bonus drop " + slot);
					int id = loot.get(0).getCatalogId();
					if (index == count - 1)
						check(id == (slot < 96 ? ItemId.RUNE_SHURIKEN : slot < 120 ? ItemId.DEATH_MAGIC_STAFF
							: ItemId.SOUL_BLOOD_STAFF).id(), "tier " + slot);
					items.add(id);
				}
			}
			check(items.size() == 36, "all supply and gear variants");
			System.out.println("PASS Mystic Blue Dragon ground loot, 1-3 scales, Elder scrap parity and 36 rewards");
		}
	}
}
