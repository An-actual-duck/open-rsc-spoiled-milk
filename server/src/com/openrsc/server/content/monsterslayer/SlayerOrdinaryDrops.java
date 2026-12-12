package com.openrsc.server.content.monsterslayer;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.npccombat.MysticBlueDragon;
import com.openrsc.server.content.DropTable;
import com.openrsc.server.content.EnchantingItemEffects;
import com.openrsc.server.content.npccombat.ColdNpcCombat;
import com.openrsc.server.content.npccombat.FrostSpecter;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** MyWorld tower supplies and independent equipment drops; component odds are untouched. */
public final class SlayerOrdinaryDrops {
	private final Map<Integer, List<DropTable>> equipment = new HashMap<>();

	public SlayerOrdinaryDrops() {
		DropTable uncommon = new DropTable("Ice Fiend Expert robes and maple staves", true);
		addRobes(uncommon, EnchantingItemEffects.AIR_ALTAR, 5);
		addRobes(uncommon, EnchantingItemEffects.WATER_ALTAR, 5);
		uncommon.addItemDrop(ItemId.MAPLE_STAFF_OF_AIR.id(), 1, 1);
		uncommon.addItemDrop(ItemId.MAPLE_STAFF_OF_WATER.id(), 1, 1);
		DropTable rare = new DropTable("Ice Fiend Master robes and yew staves", true);
		addRobes(rare, EnchantingItemEffects.CHAOS_ALTAR, 6);
		rare.addItemDrop(ItemId.YEW_STAFF_OF_AIR.id(), 1, 1);
		rare.addItemDrop(ItemId.YEW_STAFF_OF_WATER.id(), 1, 1);
		rare.addItemDrop(ItemId.CHAOS_YEW_STAFF.id(), 1, 1);
		addMagicEquipment(ColdNpcCombat.ICE_FIEND, "Ice Fiend", uncommon, rare);

		DropTable master = new DropTable("Frost Specter Master robes and yew staves", true);
		addRobes(master, EnchantingItemEffects.AIR_ALTAR, 6);
		addRobes(master, EnchantingItemEffects.WATER_ALTAR, 6);
		addRobes(master, EnchantingItemEffects.COSMIC_ALTAR, 6);
		master.addItemDrop(ItemId.YEW_STAFF_OF_AIR.id(), 1, 1);
		master.addItemDrop(ItemId.YEW_STAFF_OF_WATER.id(), 1, 1);
		master.addItemDrop(ItemId.COSMIC_YEW_STAFF.id(), 1, 1);
		DropTable mystic = new DropTable("Frost Specter Mystic robes and ebony staves", true);
		addRobes(mystic, EnchantingItemEffects.CHAOS_ALTAR, 7);
		addRobes(mystic, EnchantingItemEffects.DEATH_ALTAR, 7);
		mystic.addItemDrop(ItemId.CHAOS_EBONY_STAFF.id(), 1, 1);
		mystic.addItemDrop(ItemId.DEATH_EBONY_STAFF.id(), 1, 1);
		addMagicEquipment(FrostSpecter.ID, "Frost Specter", master, mystic);

		addEquipment(BloodveldCombat.NPC_ID, ItemId.ORICHALCUM_LARGE_HELMET, 1000);
		addEquipment(BloodveldCombat.NPC_ID, ItemId.ORICHALCUM_GREAVES, 1000);
		addEquipment(BloodveldCombat.NPC_ID, ItemId.ORICHALCUM_GAUNTLETS, 1000);
		addEquipment(BloodveldCombat.NPC_ID, ItemId.ORICHALCUM_PLATE_MAIL_LEGS, 2000);
		addEquipment(BloodveldCombat.NPC_ID, ItemId.ORICHALCUM_PLATE_MAIL_BODY, 2000);
		addEquipment(DarkBeastCombat.NPC_ID, ItemId.BLOOD_LONGBOW, 2000);
		addEquipment(DarkBeastCombat.NPC_ID, ItemId.LARGE_RUNE_HELMET, 1000);
		addEquipment(DarkBeastCombat.NPC_ID, ItemId.RUNITE_GAUNTLETS, 1000);
		addEquipment(DarkBeastCombat.NPC_ID, ItemId.RUNITE_GREAVES, 1000);
		addEquipment(AbyssalDemonCombat.NPC_ID, ItemId.RUNE_PLATE_MAIL_LEGS, 1000);
	}

	/** Called after shared rare tables and existing-family adjustments have loaded. */
	public void register(Map<Integer, DropTable> target, DropTable rare) {
		DropTable table;

		target.put(MysticBlueDragon.ID, mysticBlueDragonDrops());

		table = new DropTable("Ice Fiend supplies");
		addCoins(table, 70);
		table.addItemDrop(ItemId.AIR_RUNE.id(), 50, 20);
		table.addItemDrop(ItemId.WATER_RUNE.id(), 50, 20);
		table.addItemDrop(ItemId.CHAOS_RUNE.id(), 15, 16);
		table.addItemDrop(ItemId.MITHRIL_SHURIKEN.id(), 25, 20);
		table.addItemDrop(ItemId.MITHRIL_BOLTS.id(), 20, 16);
		finish(target, ColdNpcCombat.ICE_FIEND, table, rare);

		table = new DropTable("Frost Specter supplies");
		addCoins(table, 80);
		table.addItemDrop(ItemId.AIR_RUNE.id(), 60, 8);
		table.addItemDrop(ItemId.WATER_RUNE.id(), 60, 8);
		table.addItemDrop(ItemId.COSMIC_RUNE.id(), 12, 8);
		table.addItemDrop(ItemId.CHAOS_RUNE.id(), 20, 8);
		table.addItemDrop(ItemId.DEATH_RUNE.id(), 10, 8);
		table.addItemDrop(ItemId.TITAN_STEEL_SHURIKEN.id(), 25, 10);
		table.addItemDrop(ItemId.ADAMANTITE_SHURIKEN.id(), 15, 6);
		table.addItemDrop(ItemId.UNIDENTIFIED_CADANTINE.id(), 2, 10, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_DWARF_WEED.id(), 2, 10, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_TORSTOL.id(), 1, 4, true);
		// Four times the usual Slayer chance to reach the shared key-half table.
		finish(target, FrostSpecter.ID, table, rare, 16);

		// Stirge: modest supplies, independent of its rare gland.
        table = new DropTable("Stirge supplies");
        addCoins(table, 35);
        table.addItemDrop(ItemId.AIR_RUNE.id(), 15, 12);
        table.addItemDrop(ItemId.WATER_RUNE.id(), 10, 12);
        table.addItemDrop(ItemId.UNIDENTIFIED_TARROMIN.id(), 1, 12, true);
        table.addItemDrop(ItemId.UNIDENTIFIED_HARRALANDER.id(), 1, 8, true);
        table.addEmptyDrop(48);
        finish(target, StirgeCombat.NPC_ID, table, rare);

        // Giant frog: Herbs, 64/128 of the ordinary roll.
		table = new DropTable("Giant frog Slayer supplies");
		table.addItemDrop(ItemId.UNIDENTIFIED_GUAM_LEAF.id(), 1, 20, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_MARRENTILL.id(), 1, 16, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_TARROMIN.id(), 1, 12, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_HARRALANDER.id(), 1, 8, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_RANARR_WEED.id(), 1, 6, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_IRIT_LEAF.id(), 1, 2, true);
		addCoins(table, 20);
		table.addItemDrop(ItemId.WATER_RUNE.id(), 10, 8);
		table.addItemDrop(ItemId.IRON_ARROWS.id(), 10, 8);
		table.addItemDrop(ItemId.FEATHER.id(), 15, 8);
		table.addItemDrop(ItemId.COPPER_ORE.id(), 3, 4, true);
		finish(target, GiantFrogCombat.NPC_ID, table, rare);

		// Cockatrice: Gems, 64/128 of the ordinary roll.
		table = new DropTable("Cockatrice Slayer supplies");
		table.addItemDrop(ItemId.UNCUT_SAPPHIRE.id(), 1, 28);
		table.addItemDrop(ItemId.UNCUT_EMERALD.id(), 1, 20);
		table.addItemDrop(ItemId.UNCUT_RUBY.id(), 1, 12);
		table.addItemDrop(ItemId.UNCUT_DIAMOND.id(), 1, 4);
		addCoins(table, 35);
		table.addItemDrop(ItemId.AIR_RUNE.id(), 20, 8);
		table.addItemDrop(ItemId.IRON_ARROWS.id(), 15, 8);
		table.addItemDrop(ItemId.COAL.id(), 3, 8, true);
		table.addItemDrop(ItemId.SILVER_BAR.id(), 1, 4, true);
		finish(target, CockatriceCombat.NPC_ID, table, rare);

		// Banshee: Runes, 64/128 of the ordinary roll.
		table = new DropTable("Banshee Slayer supplies");
		table.addItemDrop(ItemId.AIR_RUNE.id(), 50, 12);
		table.addItemDrop(ItemId.WATER_RUNE.id(), 50, 12);
		table.addItemDrop(ItemId.EARTH_RUNE.id(), 50, 12);
		table.addItemDrop(ItemId.FIRE_RUNE.id(), 50, 12);
		table.addItemDrop(ItemId.CHAOS_RUNE.id(), 15, 8);
		table.addItemDrop(ItemId.DEATH_RUNE.id(), 5, 4);
		table.addItemDrop(ItemId.LAW_RUNE.id(), 3, 4);
		addCoins(table, 50);
		table.addItemDrop(ItemId.UNIDENTIFIED_HARRALANDER.id(), 1, 8, true);
		table.addItemDrop(ItemId.STEEL_ARROWS.id(), 15, 8);
		table.addItemDrop(ItemId.COAL.id(), 5, 8, true);
		table.addItemDrop(ItemId.GOLD_BAR.id(), 1, 4, true);
		finish(target, BansheeCombat.NPC_ID, table, rare);

		// Naga: Food, 64/128 of the ordinary roll.
		table = new DropTable("Naga Slayer supplies");
		table.addItemDrop(ItemId.SALMON.id(), 4, 20, true);
		table.addItemDrop(ItemId.TUNA.id(), 4, 20, true);
		table.addItemDrop(ItemId.LOBSTER.id(), 3, 16, true);
		table.addItemDrop(ItemId.SWORDFISH.id(), 2, 8, true);
		addCoins(table, 60);
		table.addItemDrop(ItemId.WATER_RUNE.id(), 30, 8);
		table.addItemDrop(ItemId.STEEL_ARROWS.id(), 20, 8);
		table.addItemDrop(ItemId.COAL.id(), 5, 8, true);
		table.addItemDrop(ItemId.UNCUT_SAPPHIRE.id(), 1, 4);
		finish(target, NagaCombat.NPC_ID, table, rare);

		// Terror dog: Ammo, 64/128 of the ordinary roll.
		table = new DropTable("Terror dog Slayer supplies");
		table.addItemDrop(ItemId.STEEL_ARROWS.id(), 40, 16);
		table.addItemDrop(ItemId.MITHRIL_ARROWS.id(), 30, 16);
		table.addItemDrop(ItemId.TITAN_STEEL_ARROWS.id(), 20, 8);
		table.addItemDrop(ItemId.STEEL_BOLTS.id(), 30, 8);
		table.addItemDrop(ItemId.MITHRIL_BOLTS.id(), 20, 8);
		table.addItemDrop(ItemId.MITHRIL_SHURIKEN.id(), 10, 8);
		addCoins(table, 75);
		table.addItemDrop(ItemId.CHAOS_RUNE.id(), 10, 8);
		table.addItemDrop(ItemId.COAL.id(), 8, 8, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_HARRALANDER.id(), 2, 8, true);
		table.addItemDrop(ItemId.GOLD_BAR.id(), 2, 4, true);
		finish(target, TerrorDogCombat.NPC_ID, table, rare);

		// Bloodveld: Higher-tier herbs, 64/128 of the ordinary roll.
		table = new DropTable("Bloodveld Slayer supplies");
		table.addItemDrop(ItemId.UNIDENTIFIED_IRIT_LEAF.id(), 2, 14, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_AVANTOE.id(), 2, 14, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_KWUARM.id(), 2, 12, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_CADANTINE.id(), 2, 10, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_DWARF_WEED.id(), 2, 10, true);
		table.addItemDrop(ItemId.UNIDENTIFIED_TORSTOL.id(), 1, 4, true);
		addCoins(table, 85);
		table.addItemDrop(ItemId.NATURE_RUNE.id(), 8, 8);
		table.addItemDrop(ItemId.MITHRIL_ARROWS.id(), 20, 8);
		table.addItemDrop(ItemId.COAL.id(), 10, 8, true);
		table.addItemDrop(ItemId.UNCUT_RUBY.id(), 1, 4);
		finish(target, BloodveldCombat.NPC_ID, table, rare);

		// Dark beast: Higher-tier runes, 64/128 of the ordinary roll.
		table = new DropTable("Dark beast Slayer supplies");
		table.addItemDrop(ItemId.CHAOS_RUNE.id(), 35, 8);
		table.addItemDrop(ItemId.NATURE_RUNE.id(), 15, 12);
		table.addItemDrop(ItemId.LAW_RUNE.id(), 15, 12);
		table.addItemDrop(ItemId.DEATH_RUNE.id(), 20, 16);
		table.addItemDrop(ItemId.BLOOD_RUNE.id(), 10, 16);
		addCoins(table, 105);
		table.addItemDrop(ItemId.ADAMANTITE_ARROWS.id(), 15, 8);
		table.addItemDrop(ItemId.COAL.id(), 12, 8, true);
		table.addItemDrop(ItemId.GOLD_BAR.id(), 3, 8, true);
		table.addItemDrop(ItemId.UNCUT_DIAMOND.id(), 1, 4);
		finish(target, DarkBeastCombat.NPC_ID, table, rare);

		// Abyssal demon: Higher-tier ammo, 64/128 of the ordinary roll.
		table = new DropTable("Abyssal demon Slayer supplies");
		table.addItemDrop(ItemId.ADAMANTITE_ARROWS.id(), 30, 16);
		table.addItemDrop(ItemId.ORICHALCUM_ARROWS.id(), 20, 16);
		table.addItemDrop(ItemId.RUNE_ARROWS.id(), 10, 8);
		table.addItemDrop(ItemId.ADAMANTITE_BOLTS.id(), 20, 8);
		table.addItemDrop(ItemId.ORICHALCUM_BOLTS.id(), 15, 8);
		table.addItemDrop(ItemId.RUNE_SHURIKEN.id(), 5, 8);
		addCoins(table, 125);
		table.addItemDrop(ItemId.DEATH_RUNE.id(), 15, 8);
		table.addItemDrop(ItemId.COAL.id(), 15, 8, true);
		table.addItemDrop(ItemId.MITHRIL_BAR.id(), 3, 8, true);
		table.addItemDrop(ItemId.UNCUT_DIAMOND.id(), 1, 4);
		finish(target, AbyssalDemonCombat.NPC_ID, table, rare);
	}

	/** Same common/uncommon/rare split as the Elder Green Dragon. */
	private static DropTable mysticBlueDragonDrops() {
		DropTable supplies = new DropTable("Mystic Blue Dragon supplies");
		supplies.addItemDrop(ItemId.DEATH_RUNE.id(), 100, 1);
		supplies.addItemDrop(ItemId.BLOOD_RUNE.id(), 50, 1);
		supplies.addItemDrop(ItemId.SOUL_RUNE.id(), 30, 1);
		supplies.addItemDrop(ItemId.ADAMANTITE_SHURIKEN.id(), 100, 1);
		supplies.addItemDrop(ItemId.ORICHALCUM_SHURIKEN.id(), 75, 1);
		supplies.addItemDrop(ItemId.RUNE_SHURIKEN.id(), 50, 1);

		DropTable arcane = new DropTable("Mystic Blue Dragon Arcane wool and magic wood");
		addRobes(arcane, EnchantingItemEffects.AIR_ALTAR, 8);
		addRobes(arcane, EnchantingItemEffects.WATER_ALTAR, 8);
		addRobes(arcane, EnchantingItemEffects.DEATH_ALTAR, 8);
		arcane.addItemDrop(ItemId.MAGIC_WOOD_STAFF_OF_AIR.id(), 1, 1);
		arcane.addItemDrop(ItemId.MAGIC_WOOD_STAFF_OF_WATER.id(), 1, 1);
		arcane.addItemDrop(ItemId.DEATH_MAGIC_STAFF.id(), 1, 1);

		DropTable elder = new DropTable("Mystic Blue Dragon Elder wool and blood wood", true);
		addRobes(elder, EnchantingItemEffects.BLOOD_ALTAR, 9);
		addRobes(elder, EnchantingItemEffects.SOUL_ALTAR, 9);
		elder.addItemDrop(ItemId.BLOOD_RUNE_BLOOD_STAFF.id(), 1, 1);
		elder.addItemDrop(ItemId.SOUL_BLOOD_STAFF.id(), 1, 1);

		DropTable drops = new DropTable("Mystic Blue Dragon");
		drops.addItemDrop(MyWorldItemId.MYSTIC_BLUE_DRAGON_HIDE, 1, 0);
		drops.addTableDrop(supplies, 96);
		drops.addTableDrop(arcane, 24);
		drops.addTableDrop(elder, 8);
		return drops;
	}

	private void addMagicEquipment(int npcId, String name, DropTable uncommon, DropTable rare) {
		// One equipment roll, with base odds of 4/256 and 1/256 respectively.
		DropTable gear = new DropTable(name + " equipment");
		gear.addTableDrop(uncommon, 400);
		gear.addTableDrop(rare, 100);
		gear.addEmptyDrop(25100);
		equipment.computeIfAbsent(npcId, ignored -> new ArrayList<>()).add(gear);
	}

	private static void addRobes(DropTable table, int altar, int tier) {
		for (ItemId base : new ItemId[]{ItemId.WOOL_WIZARD_HAT, ItemId.WOOL_ROBE_TOP,
				ItemId.WOOL_ROBE_SKIRT, ItemId.WOOL_GLOVES, ItemId.WOOL_BOOTS}) {
			int id = EnchantingItemEffects.getWoolRobeProduct(altar, base.id(), tier);
			if (id < 0) throw new IllegalStateException("Missing robe " + base + " at altar " + altar + " tier " + tier);
			table.addItemDrop(id, 1, 1);
		}
	}

	private static void addCoins(DropTable table, int combatLevel) {
		table.addItemDrop(ItemId.COINS.id(), combatLevel, 20);
		table.addItemDrop(ItemId.COINS.id(), combatLevel * 3, 10);
		table.addItemDrop(ItemId.COINS.id(), combatLevel * 8, 2);
	}

	private static void finish(Map<Integer, DropTable> target, int npcId, DropTable table, DropTable rare) {
		finish(target, npcId, table, rare, 4);
	}

	private static void finish(Map<Integer, DropTable> target, int npcId, DropTable table, DropTable rare, int rareWeight) {
		table.addTableDrop(rare, rareWeight);
		if (table.getTotalWeight() != 128) throw new IllegalStateException("Slayer loot budget: " + npcId);
		target.put(npcId, table);
	}

	private void addEquipment(int npcId, ItemId item, int denominator) {
		DropTable reward = new DropTable("Slayer equipment " + item.id(), true);
		reward.addItemDrop(item.id(), 1, 1);
		DropTable access = new DropTable("Slayer equipment access " + item.id());
		// Hundredths retain fractional potion-luck weighting, as with Slayer components.
		access.addTableDrop(reward, 100);
		access.addEmptyDrop((denominator - 1) * 100);
		equipment.computeIfAbsent(npcId, ignored -> new ArrayList<>()).add(access);
	}

	public ArrayList<Item> rollEquipment(int npcId, Player owner, double contributionScale) {
		ArrayList<Item> result = new ArrayList<>();
		if (owner == null || !owner.getConfig().WANT_MYWORLD) return result;
		List<DropTable> tables = equipment.get(npcId);
		if (tables != null) {
			for (DropTable table : tables) result.addAll(table.rollPersonalLoot(owner, contributionScale));
		}
		return result;
	}
}
