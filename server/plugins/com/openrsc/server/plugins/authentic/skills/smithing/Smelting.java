package com.openrsc.server.plugins.authentic.skills.smithing;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.Quests;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.FoundryDragonSmeltingCost;
import com.openrsc.server.content.cleric.ClericMetalSigils;
import com.openrsc.server.plugins.custom.myworld.skills.blessing.SigilMoulding;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.production.ProductionMemory;
import com.openrsc.server.content.production.ProductionRecipe;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.content.production.ProductionStarter;
import com.openrsc.server.content.production.ProductionTabs;
import com.openrsc.server.external.Gauntlets;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.triggers.OpLocTrigger;
import com.openrsc.server.plugins.triggers.UseLocTrigger;
import com.openrsc.server.plugins.authentic.skills.crafting.Crafting;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.MessageType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.openrsc.server.plugins.Functions.*;

public class Smelting implements OpLocTrigger, UseLocTrigger {

	public static final int FURNACE = SceneryId.FURNACE.id();
	public static final int LAVA_FORGE = SceneryId.LAVA_FORGE.id();
	private static final int SMELTING_ACTION_DELAY_TICKS = 3;
	private static final int DRAGON_SMELTING_LEVEL = 80;
	private static final int RAW_DRAGON_METAL_XP = 1000;
	private static final int LAVA_FORGE_REPAIR_SCALE_AMOUNT = 100;
	private static final int LAVA_FORGE_REPAIR_COIN_AMOUNT = 1000000;
	private static final String DWARF_YOUTH_RESCUE_CACHE_KEY = "miniquest_dwarf_youth_rescue";
	private static final String LAVA_FORGE_REPAIRED_CACHE_KEY = "myworld_lava_forge_repaired";
	public static final int FURNACE_CATEGORY_BARS = ItemId.BRONZE_BAR.id();
	public static final int FURNACE_CATEGORY_JEWELRY = ItemId.GOLD_AMULET.id();
	public static final int FURNACE_CATEGORY_RINGS = ItemId.GOLD_RING.id();
	public static final int FURNACE_CATEGORY_NECKLACES = ItemId.GOLD_NECKLACE.id();
	public static final int FURNACE_CATEGORY_BANGLES = MyWorldItemId.GOLD_BANGLE;
	public static final int FURNACE_CATEGORY_HOLY_SYMBOLS = ItemId.UNSTRUNG_HOLY_SYMBOL_OF_SARADOMIN.id();
	public static final int FURNACE_CATEGORY_UNHOLY_SYMBOLS = ItemId.UNSTRUNG_UNHOLY_SYMBOL_OF_ZAMORAK.id();
	public static final int FURNACE_CATEGORY_GUTHIX_SYMBOLS = ItemId.UNSTRUNG_GUTHIX_SYMBOL.id();
	public static final int FURNACE_CATEGORY_BOLTS = ItemId.CROSSBOW_BOLTS.id();
	public static final int FURNACE_CATEGORY_ARROWHEADS = ItemId.TIN_ARROW_HEADS.id();
	public static final int FURNACE_CATEGORY_DARTS = ItemId.TIN_DART_TIPS.id();
	public static final int FURNACE_CATEGORY_THROWING_KNIVES = ItemId.TIN_THROWING_KNIFE.id();
	public static final int FURNACE_CATEGORY_SHURIKEN = ItemId.TIN_SHURIKEN.id();
	public static final int FURNACE_CATEGORY_SIGIL_BLANKS = ClericMetalSigils.BLANK_SILVER_SIGIL;
	public static final int FURNACE_CATEGORY_CANNONBALLS = ItemId.MULTI_CANNON_BALL.id();

	private static final int[] NORMAL_SMELTING_ITEMS = {
		ItemId.TIN_ORE.id(), ItemId.COPPER_ORE.id(), ItemId.IRON_ORE.id(),
		ItemId.PIG_IRON_BAR.id(), ItemId.COAL.id(), ItemId.MITHRIL_ORE.id(),
		ItemId.ADAMANTITE_ORE.id(), ItemId.RUNITE_ORE.id(), ItemId.SILVER.id(),
		ItemId.GOLD.id(), ItemId.GOLD_FAMILYCREST.id()
	};

	private static final SmeltRecipe[] RECIPES = {
		new SmeltRecipe(ItemId.TIN_BAR.id(), 1, 15, 1, ingredient(ItemId.TIN_ORE.id(), 1)),
		new SmeltRecipe(ItemId.COPPER_BAR.id(), 8, 15, 1, ingredient(ItemId.COPPER_ORE.id(), 1)),
		new SmeltRecipe(ItemId.BRONZE_BAR.id(), 15, 25, 1,
			ingredient(ItemId.TIN_ORE.id(), 1), ingredient(ItemId.COPPER_ORE.id(), 1)),
		new SmeltRecipe(ItemId.SILVER_BAR.id(), 20, 54, 1, ingredient(ItemId.SILVER.id(), 1)),
		new SmeltRecipe(ItemId.IRON_BAR.id(), 22, 50, 1, ingredient(ItemId.IRON_ORE.id(), 1)),
		new SmeltRecipe(ItemId.STEEL_BAR.id(), 30, 70, 1,
			ingredient(ItemId.COAL.id(), 1), either(ItemId.PIG_IRON_BAR.id(), ItemId.IRON_ORE.id(), 1)),
		new SmeltRecipe(ItemId.MITHRIL_BAR.id(), 38, 120, 1,
			ingredient(ItemId.MITHRIL_ORE.id(), 1), ingredient(ItemId.COAL.id(), 2)),
		new SmeltRecipe(ItemId.GOLD_BAR.id(), 40, 90, 1, ingredient(ItemId.GOLD.id(), 1)),
		new SmeltRecipe(ClericMetalSigils.MOONSILVER_BAR, ClericMetalSigils.MOONSILVER_SMITHING_LEVEL, 60, 1,
			ingredient(ItemId.SILVER_BAR.id(), 1), ingredient(ItemId.MITHRIL_BAR.id(), 1)),
		new SmeltRecipe(ItemId.TITAN_STEEL_BAR.id(), 46, 170, 1,
			ingredient(ItemId.MITHRIL_ORE.id(), 1), ingredient(ItemId.SILVER.id(), 1), ingredient(ItemId.COAL.id(), 3)),
		new SmeltRecipe(ItemId.ADAMANTITE_BAR.id(), 54, 150, 1,
			ingredient(ItemId.ADAMANTITE_ORE.id(), 1), ingredient(ItemId.COAL.id(), 4)),
		new SmeltRecipe(ItemId.ORICHALCUM_BAR.id(), 62, 190, 2,
			ingredient(ItemId.MITHRIL_ORE.id(), 1), ingredient(ItemId.ADAMANTITE_ORE.id(), 1),
			ingredient(ItemId.COAL.id(), 5)),
		new SmeltRecipe(ItemId.RUNITE_BAR.id(), 70, 200, 1,
			ingredient(ItemId.RUNITE_ORE.id(), 1), ingredient(ItemId.COAL.id(), 6))
	};

	private static final SmeltRecipe[] LAVA_FORGE_RECIPES = {
		new SmeltRecipe(ItemId.DRAGON_BAR.id(), DRAGON_SMELTING_LEVEL, RAW_DRAGON_METAL_XP, 1, "lava forge",
			ingredient(ItemId.RAW_DRAGON_METAL.id(), 1), ingredient(ItemId.DRAGON_SULFUR.id(), 6)),
		new SmeltRecipe(MyWorldItemId.PURIFIED_RUNE_BAR, 90, 500, 1, "lava forge",
			ingredient(ItemId.RUNITE_BAR.id(), 1), ingredient(ItemId.DRAGON_SULFUR.id(), 14))
	};

	@Override
	public boolean blockOpLoc(Player player, GameObject obj, String command) {
		return obj.getID() == FURNACE || obj.getID() == LAVA_FORGE;
	}

	@Override
	public void onOpLoc(Player player, GameObject obj, String command) {
		if (obj.getID() == LAVA_FORGE) {
			if (!isInFurnaceRange(player, obj)) {
				return;
			}
			handleLavaForgeOp(player);
			return;
		}
		if (obj.getID() != FURNACE) {
			return;
		}
		if (!isInFurnaceRange(player, obj)) {
			return;
		}
		if (ShiloFurnaceAccess.isShiloFurnace(obj) && !ShiloFurnaceAccess.ensureUnlocked(player)) {
			return;
		}
		openSmeltingInterface(player, obj);
	}

	@Override
	public void onUseLoc(Player player, GameObject obj, Item item) {
		if (obj.getID() == LAVA_FORGE) {
			if (!isInFurnaceRange(player, obj)) {
				return;
			}
			handleLavaForgeUse(player, item);
			return;
		}
		if (obj.getID() == FURNACE) {
			if (ShiloFurnaceAccess.isShiloFurnace(obj)
				&& (!isInFurnaceRange(player, obj) || !ShiloFurnaceAccess.ensureUnlocked(player))) {
				return;
			}
			if (item.getCatalogId() == ItemId.STEEL_BAR.id()
				&& player.getWorld().canYield(new Item(ItemId.MULTI_CANNON_BALL.id()))
				&& player.getConfig().MEMBER_WORLD) {
				if (player.getCarriedItems().hasCatalogID(ItemId.CANNON_AMMO_MOULD.id())) {
					int repeat = 1;
					if (player.getConfig().BATCH_PROGRESSION) {
						repeat = player.getCarriedItems().getInventory().countId(item.getCatalogId(), Optional.of(false));
					}
					startbatch(repeat);
					handleCannonBallSmelting(player);
				} else {
					player.message("you heat the steel bar");
				}
				return;
			}
			if (shouldOpenSmeltingChoice(item.getCatalogId()) && !ActionSender.isRetroClient(player)) {
				openSmeltingInterface(player, obj);
				return;
			}
			SmeltRecipe directRecipe = getDirectOreRecipe(item.getCatalogId());
			if (directRecipe != null) {
				int repeat = 1;
				if (player.getConfig().BATCH_PROGRESSION) {
					repeat = maxDirectSmelts(player, directRecipe);
				}
				makeSmeltingProduction(player, directRecipe, repeat);
				return;
			}
			if (DataConversions.inArray(NORMAL_SMELTING_ITEMS, item.getCatalogId())) {
				player.message("Use the furnace directly to choose what to smelt");
				return;
			}
			return;
		}
	}

	private void handleLavaForgeOp(Player player) {
		if (!hasDwarfYouthRescueAccess(player)) {
			player.message("You do not understand how to use this forge yet");
			return;
		}
		if (!isLavaForgeRepaired(player)) {
			offerLavaForgeRepair(player);
			return;
		}
		openLavaForgeInterface(player);
	}

	private void handleLavaForgeUse(Player player, Item item) {
		if (!hasDwarfYouthRescueAccess(player)) {
			player.message("You do not understand how to use this forge yet");
			return;
		}
		if (!isLavaForgeRepaired(player)) {
			offerLavaForgeRepair(player);
			return;
		}
		if (!ActionSender.isRetroClient(player)) {
			openLavaForgeInterface(player);
			return;
		}
		SmeltRecipe recipe = getRetroLavaForgeRecipe(item.getCatalogId());
		if (recipe == null) {
			player.message("Use dragon metal scrap or a runite bar on the repaired lava forge");
			return;
		}
		int repeat = player.getConfig().BATCH_PROGRESSION ? maxDirectSmelts(player, recipe) : 1;
		makeSmeltingProduction(player, recipe, repeat);
	}

	private boolean hasDwarfYouthRescueAccess(Player player) {
		return player.getCache().hasKey(DWARF_YOUTH_RESCUE_CACHE_KEY)
			&& player.getCache().getInt(DWARF_YOUTH_RESCUE_CACHE_KEY) == 2;
	}

	private boolean isLavaForgeRepaired(Player player) {
		return player.getCache().hasKey(LAVA_FORGE_REPAIRED_CACHE_KEY)
			&& player.getCache().getInt(LAVA_FORGE_REPAIRED_CACHE_KEY) == 1;
	}

	private void offerLavaForgeRepair(Player player) {
		player.playerServerMessage(MessageType.QUEST,
			"The lava forge is damaged. It needs " + LAVA_FORGE_REPAIR_SCALE_AMOUNT
				+ " black dragon scales and " + LAVA_FORGE_REPAIR_COIN_AMOUNT + " coins to repair.");
		if (inventoryCount(player, ItemId.KING_BLACK_DRAGON_SCALE.id()) < LAVA_FORGE_REPAIR_SCALE_AMOUNT
			|| inventoryCount(player, ItemId.COINS.id()) < LAVA_FORGE_REPAIR_COIN_AMOUNT) {
			player.message("You do not have enough materials to repair the lava forge");
			return;
		}
		int option = multi(player, "Repair the lava forge", "Leave it");
		if (option != 0) {
			return;
		}
		if (player.getCarriedItems().remove(new Item(ItemId.KING_BLACK_DRAGON_SCALE.id(), LAVA_FORGE_REPAIR_SCALE_AMOUNT)) < 0
			|| player.getCarriedItems().remove(new Item(ItemId.COINS.id(), LAVA_FORGE_REPAIR_COIN_AMOUNT)) < 0) {
			player.message("You do not have enough materials to repair the lava forge");
			return;
		}
		player.getCache().set(LAVA_FORGE_REPAIRED_CACHE_KEY, 1);
		player.playerServerMessage(MessageType.QUEST, "You repair the lava forge. Its heat stabilizes.");
	}

	private int inventoryCount(Player player, int itemId) {
		return player.getCarriedItems().getInventory().countId(itemId, Optional.of(false));
	}

	private void openSmeltingInterface(Player player, GameObject obj) {
		SigilMoulding.rememberFurnace(player, obj);
		if (ActionSender.isRetroClient(player)) {
			player.message("Use ore on the furnace to smelt with this client");
			return;
		}
		ProductionSession session = createFurnaceCategorySession(player, obj);
		player.setAttribute("production_session", session);
		player.setAttribute("production_starter", (ProductionStarter) Smelting::beginFurnaceCategoryFromInterface);
		ActionSender.showProductionInterface(player, session,
			session.getProductionTabs() == null ? -1 : FURNACE_CATEGORY_BARS);
	}

	private boolean shouldOpenSmeltingChoice(int itemId) {
		return itemId == ItemId.TIN_ORE.id()
			|| itemId == ItemId.COPPER_ORE.id();
	}

	private ProductionSession createFurnaceCategorySession(Player player, GameObject furnace) {
		boolean tabs = player.getAttribute(ProductionTabs.STATION_CLIENT_ATTRIBUTE, false);
		List<ProductionRecipe> recipes = new ArrayList<>();
		List<String> labels = new ArrayList<>();
		addFurnaceCategory(player, recipes, labels, "Bars", FURNACE_CATEGORY_BARS, -1);
		if (player.getConfig().WANT_MYWORLD) {
			addFurnaceCategory(player, recipes, labels, "Sigil blanks", FURNACE_CATEGORY_SIGIL_BLANKS, ClericMetalSigils.SIGIL_MOULD);
		}
		if (player.getAttribute(ProductionSession.TABS_CLIENT_ATTRIBUTE, false)) {
			recipes.add(categoryRecipe(FURNACE_CATEGORY_JEWELRY,
				has(player, ItemId.RING_MOULD.id()) || has(player, ItemId.NECKLACE_MOULD.id())
					|| has(player, MyWorldItemId.BANGLE_MOULD), -1));
			labels.add("Jewelry");
		} else {
			addFurnaceCategory(player, recipes, labels, "Rings", FURNACE_CATEGORY_RINGS, ItemId.RING_MOULD.id());
			addFurnaceCategory(player, recipes, labels, "Necklaces", FURNACE_CATEGORY_NECKLACES, ItemId.NECKLACE_MOULD.id());
			addFurnaceCategory(player, recipes, labels, "Bangles", FURNACE_CATEGORY_BANGLES, MyWorldItemId.BANGLE_MOULD);
		}
		addFurnaceCategory(player, recipes, labels, "Holy symbols", FURNACE_CATEGORY_HOLY_SYMBOLS, ItemId.HOLY_SYMBOL_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Unholy symbols", FURNACE_CATEGORY_UNHOLY_SYMBOLS, ItemId.UNHOLY_SYMBOL_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Guthix symbols", FURNACE_CATEGORY_GUTHIX_SYMBOLS, ItemId.GUTHIX_SYMBOL_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Bolts", FURNACE_CATEGORY_BOLTS, ItemId.BOLT_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Arrowheads", FURNACE_CATEGORY_ARROWHEADS, ItemId.ARROWHEAD_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Dart tips", FURNACE_CATEGORY_DARTS, ItemId.DART_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Throwing knives", FURNACE_CATEGORY_THROWING_KNIVES, ItemId.THROWING_KNIFE_MOULD.id());
		addFurnaceCategory(player, recipes, labels, "Shuriken", FURNACE_CATEGORY_SHURIKEN, ItemId.SHURIKEN_MOULD.id());
		if (!tabs || canCastCannonballs(player)) {
			addFurnaceCategory(player, recipes, labels, "Cannonballs", FURNACE_CATEGORY_CANNONBALLS, ItemId.CANNON_AMMO_MOULD.id());
		}
		ProductionSession session = new ProductionSession(ProductionSession.TYPE_FURNACE_CATEGORY, "What would you like to do?", -1, recipes);
		if (tabs) {
			session.setProductionTabs(new ProductionTabs(labels.toArray(new String[0]), 0, (p, tab) -> {
				if (furnace.isRemoved() || furnace.getWorld() != p.getWorld() || !isInFurnaceRange(p, furnace)
					|| (ShiloFurnaceAccess.isShiloFurnace(furnace) && !ShiloFurnaceAccess.isUnlocked(p))) {
					p.message("Move back to the furnace to use it");
					return;
				}
				ProductionMemory.openFurnaceTab(p, session, recipes.get(tab).getItemId());
			}));
		}
		return session;
	}

	private void addFurnaceCategory(Player player, List<ProductionRecipe> recipes, List<String> labels,
		String label, int itemId, int mouldId) {
		recipes.add(categoryRecipe(itemId, mouldId < 0 || has(player, mouldId), mouldId));
		labels.add(label);
	}

	private ProductionRecipe categoryRecipe(int itemId, boolean materialsMet, int mouldId) {
		if (mouldId < 0) {
			return new ProductionRecipe(itemId, 1, 1, 1, true, materialsMet);
		}
		return new ProductionRecipe(itemId, 1, 1, 1, true, materialsMet,
			new int[]{mouldId}, new int[]{-1}, new int[]{1});
	}

	private boolean has(Player player, int itemId) {
		return player.getCarriedItems().getInventory().countId(itemId, Optional.of(false)) > 0;
	}

	private ProductionSession createSmeltingProductionSession(Player player) {
		List<ProductionRecipe> recipes = new ArrayList<>();
		for (SmeltRecipe recipe : RECIPES) {
			if (recipe.barId == ClericMetalSigils.MOONSILVER_BAR && !player.getConfig().WANT_MYWORLD) continue;
			recipes.add(new ProductionRecipe(recipe.barId, recipe.requiredLevel,
				recipe.totalInputAmount(player), recipe.outputAmount,
				getCurrentLevel(player, Skill.SMITHING.id()) >= recipe.requiredLevel,
				recipe.hasMaterials(player), recipe.ingredientItemIds(player),
				recipe.ingredientFallbackItemIds(player), recipe.ingredientAmounts(player)));
		}
		return new ProductionSession(ProductionSession.TYPE_SMELTING, "Choose a bar to smelt", -1, recipes);
	}

	public static boolean beginProductionFromInterface(Player player, ProductionSession session, int itemId, int quantity) {
		if (session == null || !session.isType(ProductionSession.TYPE_SMELTING)) {
			return false;
		}
		if (quantity < 1) {
			player.message("Choose at least one bar to smelt");
			return false;
		}
		SmeltRecipe recipe = getRecipe(itemId);
		if (recipe == null) {
			player.message("Nothing interesting happens");
			return false;
		}
		return new Smelting().makeSmeltingProduction(player, recipe, quantity);
	}

	public static boolean beginLavaForgeProductionFromInterface(Player player, ProductionSession session, int itemId, int quantity) {
		if (session == null || !session.isType(ProductionSession.TYPE_SMELTING)) {
			return false;
		}
		if (quantity < 1) {
			player.message("Choose at least one bar to smelt");
			return false;
		}
		Smelting smelting = new Smelting();
		if (!smelting.hasDwarfYouthRescueAccess(player) || !smelting.isLavaForgeRepaired(player)) {
			player.message("You cannot use the lava forge yet");
			return false;
		}
		SmeltRecipe recipe = getLavaForgeRecipe(itemId);
		if (recipe == null) {
			player.message("Nothing interesting happens");
			return false;
		}
		return smelting.makeSmeltingProduction(player, recipe, quantity);
	}

	private void openLavaForgeInterface(Player player) {
		if (ActionSender.isRetroClient(player)) {
			player.message("Use dragon metal scrap or a runite bar on the repaired lava forge");
			return;
		}
		ProductionSession session = createLavaForgeProductionSession(player);
		player.setAttribute("production_session", session);
		player.setAttribute("production_starter", (ProductionStarter) Smelting::beginLavaForgeProductionFromInterface);
		ActionSender.showProductionInterface(player, session);
	}

	private ProductionSession createLavaForgeProductionSession(Player player) {
		List<ProductionRecipe> recipes = new ArrayList<>();
		for (SmeltRecipe recipe : LAVA_FORGE_RECIPES) {
			recipes.add(new ProductionRecipe(recipe.barId, recipe.requiredLevel,
				recipe.totalInputAmount(player), recipe.outputAmount,
				getCurrentLevel(player, Skill.SMITHING.id()) >= recipe.requiredLevel,
				recipe.hasMaterials(player), recipe.ingredientItemIds(player),
				recipe.ingredientFallbackItemIds(player), recipe.ingredientAmounts(player)));
		}
		return new ProductionSession(ProductionSession.TYPE_SMELTING, "Choose a lava forge bar", -1, recipes);
	}

	public static boolean beginFurnaceCategoryFromInterface(Player player, ProductionSession session, int itemId, int quantity) {
		if (session == null || !session.isType(ProductionSession.TYPE_FURNACE_CATEGORY)) {
			return false;
		}
		Smelting smelting = new Smelting();
		if (itemId == FURNACE_CATEGORY_BARS) {
			ProductionSession smeltingSession = smelting.createSmeltingProductionSession(player);
			player.setAttribute("production_session", smeltingSession);
			player.setAttribute("production_starter", (ProductionStarter) Smelting::beginProductionFromInterface);
			ActionSender.showProductionInterface(player, smeltingSession);
			return true;
		}
		if (itemId == FURNACE_CATEGORY_SIGIL_BLANKS) return SigilMoulding.openInterface(player);
		if (itemId == FURNACE_CATEGORY_CANNONBALLS) {
			return smelting.openCannonballProduction(player);
		}
		return new Crafting().openFurnaceCategory(player, itemId, session.getProductionTabs() != null);
	}

	private boolean canCastCannonballs(Player player) {
		return player.getConfig().MEMBER_WORLD && player.getWorld().canYield(new Item(ItemId.MULTI_CANNON_BALL.id()));
	}

	private boolean openCannonballProduction(Player player) {
		if (!canCastCannonballs(player)) {
			player.message("Nothing interesting happens");
			return false;
		}
		int level = getCurrentLevel(player, Skill.SMITHING.id());
		int steelCount = player.getCarriedItems().getInventory().countId(ItemId.STEEL_BAR.id(), Optional.of(false));
		boolean hasMould = player.getCarriedItems().hasCatalogID(ItemId.CANNON_AMMO_MOULD.id());
		List<ProductionRecipe> recipes = new ArrayList<>();
		recipes.add(new ProductionRecipe(ItemId.MULTI_CANNON_BALL.id(), 30, 1, 1,
			level >= 30, steelCount >= 1 && hasMould,
			new int[]{ItemId.STEEL_BAR.id(), ItemId.CANNON_AMMO_MOULD.id()},
			new int[]{-1, -1}, new int[]{1, 1}));
		ProductionSession cannonSession = new ProductionSession(ProductionSession.TYPE_SMELTING, "Choose cannonballs to cast", ItemId.STEEL_BAR.id(), recipes);
		player.setAttribute("production_session", cannonSession);
		player.setAttribute("production_starter", (ProductionStarter) Smelting::beginCannonballProductionFromInterface);
		ActionSender.showProductionInterface(player, cannonSession);
		return true;
	}

	public static boolean beginCannonballProductionFromInterface(Player player, ProductionSession session, int itemId, int quantity) {
		if (session == null || !session.isType(ProductionSession.TYPE_SMELTING)
			|| itemId != ItemId.MULTI_CANNON_BALL.id()) {
			return false;
		}
		if (quantity < 1) {
			player.message("Choose at least one item to make");
			return false;
		}
		int bars = player.getCarriedItems().getInventory().countId(ItemId.STEEL_BAR.id(), Optional.of(false));
		startbatch(player, Math.min(quantity, bars));
		new Smelting().handleCannonBallSmelting(player);
		return true;
	}

	private boolean makeSmeltingProduction(Player player, SmeltRecipe recipe, int requestedCount) {
		if (recipe.barId == ClericMetalSigils.MOONSILVER_BAR && !canSmeltMoonsilver(player)) return false;
		if (getCurrentLevel(player, Skill.SMITHING.id()) < recipe.requiredLevel) {
			player.playerServerMessage(MessageType.QUEST,
				"You need to be at least level-" + recipe.requiredLevel + " smithing to smelt "
					+ getBarName(player, recipe));
			return false;
		}
		if (!recipe.hasMaterials(player)) {
			player.playerServerMessage(MessageType.QUEST, recipe.requirementMessage(player));
			return false;
		}
		if (player.getConfig().WANT_FATIGUE && player.getConfig().STOP_SKILLING_FATIGUED >= 2
			&& player.getFatigue() >= player.MAX_FATIGUE) {
			player.message("You are too tired to smelt this ore");
			return false;
		}

		int made = 0;
		startbatch(player, Math.min(requestedCount, maxDirectSmelts(player, recipe)));
		while (!ifinterrupted() && !isbatchcomplete()) {
			if (!recipe.hasMaterials(player)) {
				stopbatch();
				break;
			}
			if (player.getConfig().WANT_FATIGUE && player.getConfig().STOP_SKILLING_FATIGUED >= 2
				&& player.getFatigue() >= player.MAX_FATIGUE) {
				player.message("You are too tired to smelt this ore");
				stopbatch();
				break;
			}

			player.playerServerMessage(MessageType.QUEST, recipe.startMessage(player));
			ActionSender.sendActionProgressBar(player, recipe.progressItemId(player), SMELTING_ACTION_DELAY_TICKS);
			delay(SMELTING_ACTION_DELAY_TICKS);
			if (recipe.barId == ClericMetalSigils.MOONSILVER_BAR && (ifinterrupted() || !canSmeltMoonsilver(player))) {
				stopbatch();
				break;
			}
			if (!recipe.consumeMaterials(player)) {
				player.playerServerMessage(MessageType.QUEST, recipe.requirementMessage(player));
				stopbatch();
				break;
			}
			Summoning.triggerFoundryDragonSmeltingAnimation(player);
			thinkbubble(new Item(recipe.barId));

			if (recipe.barId == ItemId.IRON_BAR.id() && DataConversions.random(0, 1) == 1) {
				if (natureRingSteadiesIronSmelt(player)) {
					player.message("@or1@Your nature ring steadies the smelt");
					give(player, ItemId.IRON_BAR.id(), 1);
					player.playerServerMessage(MessageType.QUEST, "You retrieve a bar of iron");
					player.incExp(Skill.SMITHING.id(), recipe.xp, true);
				} else {
					player.message("The ore is too impure, but you recover a bar of pig iron");
					give(player, ItemId.PIG_IRON_BAR.id(), 1);
				}
			} else {
				for (int i = 0; i < recipe.outputAmount; i++) {
					give(player, recipe.barId, 1);
				}
				player.playerServerMessage(MessageType.QUEST, "You retrieve "
					+ (recipe.outputAmount > 1 ? recipe.outputAmount + " bars" : "a bar")
					+ " of " + getBarName(player, recipe));
				int xp = recipe.xp;
				if (hasGoldsmithingBonus(player, recipe.barId)) {
					xp += 45;
				}
				player.incExp(Skill.SMITHING.id(), xp, true);
			}

			made++;
			updatebatch();
			if (!ifinterrupted() && !isbatchcomplete()) {
				delay();
			}
		}
		return made > 0;
	}

	private boolean canSmeltMoonsilver(Player player) {
		return player.getConfig().WANT_MYWORLD && SigilMoulding.isAtFurnace(player)
			&& getCurrentLevel(player, Skill.SMITHING.id()) >= ClericMetalSigils.MOONSILVER_SMITHING_LEVEL
			&& player.getClientLimitations().maxItemId >= ClericMetalSigils.MOONSILVER_BAR
			&& (player.getConfig().RESTRICT_ITEM_ID < 0 || player.getConfig().RESTRICT_ITEM_ID >= ClericMetalSigils.MOONSILVER_BAR);
	}

	private boolean natureRingSteadiesIronSmelt(Player player) {
		return false;
	}

	private boolean hasGoldsmithingBonus(Player player, int barId) {
		return barId == ItemId.GOLD_BAR.id()
			&& player.getCarriedItems().getEquipment().hasEquipped(ItemId.GAUNTLETS_OF_GOLDSMITHING.id())
			&& player.getCache().getInt("famcrest_gauntlets") == Gauntlets.GOLDSMITHING.id();
	}

	private void handleCannonBallSmelting(Player player) {
		if (getCurrentLevel(player, Skill.SMITHING.id()) < 30) {
			player.message("You need at least level 30 smithing to make cannon balls");
			return;
		}
		if (player.getQuestStage(Quests.DWARF_CANNON) != -1) {
			player.message("You need to complete the dwarf cannon quest");
			return;
		}
		if (player.getConfig().WANT_FATIGUE && player.getConfig().STOP_SKILLING_FATIGUED >= 2
			&& player.getFatigue() >= player.MAX_FATIGUE) {
			player.message("You are too tired to smelt a cannon ball");
			return;
		}
		if (player.getCarriedItems().getInventory().countId(ItemId.STEEL_BAR.id(), Optional.of(false)) < 1) {
			player.message("You have no steel bars left");
			stopbatch();
			return;
		}

		thinkbubble(new Item(ItemId.MULTI_CANNON_BALL.id(), 1));
		int messagedelay = player.getConfig().BATCH_PROGRESSION ? 1 : 2;
		mes("you heat the steel bar into a liquid state");
		delay(messagedelay);
		mes("and pour it into your cannon ball mould");
		delay(messagedelay);
		mes("you then leave it to cool for a short while");
		delay(messagedelay);

		player.getCarriedItems().remove(new Item(ItemId.STEEL_BAR.id()));
		if (player.getConfig().WANT_FATIGUE && player.getConfig().STOP_SKILLING_FATIGUED == 1
			&& player.getFatigue() >= player.MAX_FATIGUE) {
			player.message("you are too tired to lift the ammo");
			player.getWorld().registerItem(new GroundItem(player.getWorld(),
				ItemId.MULTI_CANNON_BALL.id(), player.getX(), player.getY(), 1, player));
			return;
		}
		player.incExp(Skill.SMITHING.id(), 100, true);
		player.getCarriedItems().getInventory().add(new Item(ItemId.MULTI_CANNON_BALL.id()));
		if (player.getConfig().DWARVEN_RING_BONUS > 0) {
			player.getCarriedItems().getInventory().add(new Item(ItemId.MULTI_CANNON_BALL.id(), player.getConfig().DWARVEN_RING_BONUS));
		}
		player.message("it's very heavy");

		updatebatch();
		if (!ifinterrupted() && !isbatchcomplete()) {
			player.message("you repeat the process");
			delay();
			handleCannonBallSmelting(player);
		}
	}

	private boolean isInFurnaceRange(Player player, GameObject obj) {
		if (ShiloFurnaceAccess.isShiloFurnace(obj)) {
			return !((player.getLocation().getY() == 841 && !player.withinRange(obj, 2))
				&& !player.withinRange90Deg(obj, 2));
		}
		return player.withinRange(obj, 1) || player.withinRange90Deg(obj, 2);
	}

	private static SmeltRecipe getRecipe(int itemId) {
		for (SmeltRecipe recipe : RECIPES) {
			if (recipe.barId == itemId) {
				return recipe;
			}
		}
		return null;
	}

	private static SmeltRecipe getLavaForgeRecipe(int itemId) {
		for (SmeltRecipe recipe : LAVA_FORGE_RECIPES) {
			if (recipe.barId == itemId) {
				return recipe;
			}
		}
		return null;
	}

	private static SmeltRecipe getRetroLavaForgeRecipe(int itemId) {
		if (itemId == ItemId.RAW_DRAGON_METAL.id()) {
			return getLavaForgeRecipe(ItemId.DRAGON_BAR.id());
		}
		if (itemId == ItemId.RUNITE_BAR.id()) {
			return getLavaForgeRecipe(MyWorldItemId.PURIFIED_RUNE_BAR);
		}
		return null;
	}

	private static SmeltRecipe getDirectOreRecipe(int itemId) {
		if (itemId == ItemId.TIN_ORE.id()) {
			return getRecipe(ItemId.TIN_BAR.id());
		}
		if (itemId == ItemId.COPPER_ORE.id()) {
			return getRecipe(ItemId.COPPER_BAR.id());
		}
		if (itemId == ItemId.IRON_ORE.id()) {
			return getRecipe(ItemId.IRON_BAR.id());
		}
		if (itemId == ItemId.SILVER.id()) {
			return getRecipe(ItemId.SILVER_BAR.id());
		}
		if (itemId == ItemId.GOLD.id()) {
			return getRecipe(ItemId.GOLD_BAR.id());
		}
		if (itemId == ItemId.MITHRIL_ORE.id()) {
			return getRecipe(ItemId.MITHRIL_BAR.id());
		}
		if (itemId == ItemId.ADAMANTITE_ORE.id()) {
			return getRecipe(ItemId.ADAMANTITE_BAR.id());
		}
		if (itemId == ItemId.RUNITE_ORE.id()) {
			return getRecipe(ItemId.RUNITE_BAR.id());
		}
		return null;
	}

	private static int maxDirectSmelts(Player player, SmeltRecipe recipe) {
		int max = Integer.MAX_VALUE;
		for (Ingredient ingredient : recipe.effectiveIngredients(player)) {
			max = Math.min(max, ingredient.availableCount(player) / ingredient.amount);
		}
		return Math.max(1, max == Integer.MAX_VALUE ? 1 : max);
	}

	private static Ingredient ingredient(int itemId, int amount) {
		return new Ingredient(itemId, -1, amount);
	}

	private static Ingredient either(int preferredItemId, int fallbackItemId, int amount) {
		return new Ingredient(preferredItemId, fallbackItemId, amount);
	}

	private static String getBarName(Player player, SmeltRecipe recipe) {
		return player.getWorld().getServer().getEntityHandler().getItemDef(recipe.barId)
			.getName().toLowerCase().replace("bar", "").trim();
	}

	@Override
	public boolean blockUseLoc(Player player, GameObject obj, Item item) {
		if (obj.getID() == LAVA_FORGE) {
			return item.getCatalogId() == ItemId.RAW_DRAGON_METAL.id()
				|| item.getCatalogId() == ItemId.RUNITE_BAR.id()
				|| item.getCatalogId() == ItemId.DRAGON_SULFUR.id()
				|| item.getCatalogId() == ItemId.KING_BLACK_DRAGON_SCALE.id()
				|| item.getCatalogId() == ItemId.COINS.id();
		}
		if (obj.getID() == FURNACE) {
			return item.getCatalogId() == ItemId.STEEL_BAR.id()
				|| DataConversions.inArray(NORMAL_SMELTING_ITEMS, item.getCatalogId());
		}
		return false;
	}

	private static final class SmeltRecipe {
		private final int barId;
		private final int requiredLevel;
		private final int xp;
		private final int outputAmount;
		private final String productionSite;
		private final Ingredient[] ingredients;

		private SmeltRecipe(int barId, int requiredLevel, int xp, int outputAmount, Ingredient... ingredients) {
			this(barId, requiredLevel, xp, outputAmount, "furnace", ingredients);
		}

		private SmeltRecipe(int barId, int requiredLevel, int xp, int outputAmount, String productionSite, Ingredient... ingredients) {
			this.barId = barId;
			this.requiredLevel = requiredLevel;
			this.xp = xp;
			this.outputAmount = outputAmount;
			this.productionSite = productionSite;
			this.ingredients = ingredients;
		}

		private int totalInputAmount(Player player) {
			int total = 0;
			for (Ingredient ingredient : effectiveIngredients(player)) {
				total += ingredient.amount;
			}
			return total;
		}

		private boolean hasMaterials(Player player) {
			return resolvedCosts(player) != null;
		}

		private int[] ingredientItemIds(Player player) {
			Ingredient[] effectiveIngredients = effectiveIngredients(player);
			int[] ids = new int[effectiveIngredients.length];
			for (int i = 0; i < effectiveIngredients.length; i++) {
				ids[i] = effectiveIngredients[i].itemId;
			}
			return ids;
		}

		private int[] ingredientFallbackItemIds(Player player) {
			Ingredient[] effectiveIngredients = effectiveIngredients(player);
			int[] ids = new int[effectiveIngredients.length];
			for (int i = 0; i < effectiveIngredients.length; i++) {
				ids[i] = effectiveIngredients[i].fallbackItemId;
			}
			return ids;
		}

		private int[] ingredientAmounts(Player player) {
			Ingredient[] effectiveIngredients = effectiveIngredients(player);
			int[] amounts = new int[effectiveIngredients.length];
			for (int i = 0; i < effectiveIngredients.length; i++) {
				amounts[i] = effectiveIngredients[i].amount;
			}
			return amounts;
		}

		private int progressItemId(Player player) {
			Ingredient[] effectiveIngredients = effectiveIngredients(player);
			return effectiveIngredients.length > 0 ? effectiveIngredients[0].itemId : barId;
		}

		private boolean consumeMaterials(Player player) {
			// Verify the full fuel first; 100% preservation still requires every
			// Fire/Nature rune to be present before the smelt can begin.
			Map<Integer, Integer> costs = resolvedCosts(player);
			if (costs == null || costs.isEmpty()) {
				return false;
			}
			costs = applyFoundryDragonRunePreservation(player, costs);
			Item[] items = new Item[costs.size()];
			int index = 0;
			for (Map.Entry<Integer, Integer> entry : costs.entrySet()) {
				items[index++] = new Item(entry.getKey(), entry.getValue());
			}
			if (!player.getCarriedItems().remove(items, false)) {
				return false;
			}
			ActionSender.sendInventory(player);
			return true;
		}

		private String requirementMessage(Player player) {
			StringBuilder builder = new StringBuilder("You need ");
			Ingredient[] effectiveIngredients = effectiveIngredients(player);
			for (int i = 0; i < effectiveIngredients.length; i++) {
				if (i > 0) {
					builder.append(i == effectiveIngredients.length - 1 ? " and " : ", ");
				}
				builder.append(effectiveIngredients[i].describe(player));
			}
			builder.append(" to smelt ").append(getBarName(player, this));
			return builder.toString();
		}

		private String startMessage(Player player) {
			return "You place the materials for " + getBarName(player, this) + " into the " + productionSite;
		}

		private Ingredient[] effectiveIngredients(Player player) {
			if (!Summoning.isFoundryDragonActive(player)) {
				return ingredients;
			}
			List<Ingredient> effective = new ArrayList<>();
			for (Ingredient ingredient : ingredients) {
				if (ingredient.itemId == ItemId.COAL.id() && ingredient.fallbackItemId < 0) {
					effective.add(ingredient(ItemId.FIRE_RUNE.id(),
						FoundryDragonSmeltingCost.fireRunesForCoal(ingredient.amount)));
					effective.add(ingredient(ItemId.NATURE_RUNE.id(),
						FoundryDragonSmeltingCost.natureRunesForCoal(ingredient.amount)));
				} else {
					effective.add(ingredient);
				}
			}
			return effective.toArray(new Ingredient[0]);
		}

		private Map<Integer, Integer> resolvedCosts(Player player) {
			Map<Integer, Integer> costs = new LinkedHashMap<>();
			for (Ingredient ingredient : effectiveIngredients(player)) {
				int selectedItemId = ingredient.selectItemId(player, costs);
				if (selectedItemId < 0) {
					return null;
				}
				costs.merge(selectedItemId, ingredient.amount, Math::addExact);
			}
			return costs;
		}

		private Map<Integer, Integer> applyFoundryDragonRunePreservation(Player player,
				Map<Integer, Integer> fullCosts) {
			if (!Summoning.isFoundryDragonActive(player)) {
				return fullCosts;
			}
			Map<Integer, Integer> adjustedCosts = new LinkedHashMap<>(fullCosts);
			for (int runeId : new int[] {ItemId.FIRE_RUNE.id(), ItemId.NATURE_RUNE.id()}) {
				Integer amount = adjustedCosts.get(runeId);
				if (amount != null && amount > 0
					&& FoundryDragonSmeltingCost.costAfterRunePreservation(player, runeId, amount) == 0) {
					adjustedCosts.remove(runeId);
				}
			}
			return adjustedCosts;
		}
	}

	private static final class Ingredient {
		private final int itemId;
		private final int fallbackItemId;
		private final int amount;

		private Ingredient(int itemId, int fallbackItemId, int amount) {
			this.itemId = itemId;
			this.fallbackItemId = fallbackItemId;
			this.amount = amount;
		}

		private String describe(Player player) {
			String name = player.getWorld().getServer().getEntityHandler().getItemDef(itemId).getName().toLowerCase();
			if (fallbackItemId > -1) {
				name += " or " + player.getWorld().getServer().getEntityHandler().getItemDef(fallbackItemId).getName().toLowerCase();
			}
			return amount + " " + name;
		}

		private static int count(Player player, int itemId) {
			return player.getCarriedItems().getInventory().countId(itemId, Optional.of(false));
		}

		private int availableCount(Player player) {
			int available = count(player, itemId);
			if (fallbackItemId > -1) {
				available = Math.max(available, count(player, fallbackItemId));
			}
			return available;
		}

		private int selectItemId(Player player, Map<Integer, Integer> accruedCosts) {
			int accruedPreferred = accruedCosts.getOrDefault(itemId, 0);
			if (count(player, itemId) >= Math.addExact(accruedPreferred, amount)) {
				return itemId;
			}
			if (fallbackItemId > -1) {
				int accruedFallback = accruedCosts.getOrDefault(fallbackItemId, 0);
				if (count(player, fallbackItemId) >= Math.addExact(accruedFallback, amount)) {
					return fallbackItemId;
				}
			}
			return -1;
		}
	}
}
