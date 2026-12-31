package com.openrsc.server.plugins.custom.myworld.npcs;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.model.Shop;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.World;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.AbstractShop;
import com.openrsc.server.util.rsc.MessageType;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.openrsc.server.constants.ItemId.*;
import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

/** Independent markets in the eastern capital and the Ninja village. Each instance belongs to one world. */
public final class CapitalMerchants extends AbstractShop {
	private final Map<Integer, Shop> shops = new LinkedHashMap<>();
	private final Map<Integer, String> greetings = new LinkedHashMap<>();

	private static Item stock(ItemId id, int amount) {
		return new Item(id.id(), amount);
	}

	private static Item wanted(ItemId id) {
		return stock(id, 0);
	}

	private void merchant(NpcId owner, String greeting, Shop shop) {
		shops.put(owner.id(), shop);
		greetings.put(owner.id(), greeting);
	}

	public CapitalMerchants() {
		merchant(NpcId.GENJI, "Fresh off the boat? I'll buy your raw fish.",
			new Shop(false, 30000, 100, 70, 0,
				wanted(RAW_SHRIMP), wanted(RAW_SARDINE), wanted(RAW_HERRING), wanted(RAW_ANCHOVIES),
				wanted(RAW_MACKEREL), wanted(RAW_TROUT), wanted(RAW_COD), wanted(RAW_PIKE),
				wanted(RAW_SALMON), wanted(RAW_TUNA), wanted(RAW_LOBSTER), wanted(RAW_BASS),
				wanted(RAW_SWORDFISH), wanted(RAW_SHARK), wanted(RAW_SEA_TURTLE), wanted(RAW_MANTA_RAY))
				.withoutUnstockedResale());
		merchant(NpcId.TARO, "A good rod will last you longer than a good catch.",
			new Shop(false, 12000, 100, 70, 3,
				stock(FISHING_ROD, 5), stock(PINE_FISHING_ROD, 5), stock(OAK_FISHING_ROD, 5),
				stock(WILLOW_FISHING_ROD, 5), stock(PALM_FISHING_ROD, 5), stock(MAPLE_FISHING_ROD, 5)));
		merchant(NpcId.ISAMU, "You'll need both hands for my swords.",
			new Shop(false, 30000, 100, 60, 2,
				stock(TIN_2_HANDED_SWORD, 4), stock(COPPER_2_HANDED_SWORD, 4), stock(BRONZE_2_HANDED_SWORD, 4),
				stock(IRON_2_HANDED_SWORD, 3), stock(STEEL_2_HANDED_SWORD, 2), stock(MITHRIL_2_HANDED_SWORD, 1)));
		merchant(NpcId.AKIRA, "Longbows and arrows, if you've a steady hand.",
			new Shop(false, 5000, 100, 80, 1,
				stock(LONGBOW, 2), stock(OAK_LONGBOW, 4), stock(WILLOW_LONGBOW, 3),
				stock(TIN_ARROWS, 1000), stock(COPPER_ARROWS, 1000), stock(BRONZE_ARROWS, 1000),
				stock(IRON_ARROWS, 1000), stock(STEEL_ARROWS, 1000), stock(MITHRIL_ARROWS, 1000)));

		// Reserve the three counters until their own equipment exists.
		merchant(NpcId.SAYO, "I've sold my last fighting fan. Try me another day.", emptyShop());
		merchant(NpcId.GORO, "I'm waiting on a shipment of shells. No armour today.", emptyShop());
		merchant(NpcId.KINU, "My last Mystic robe is spoken for, I'm afraid.", emptyShop());

		// Some vegetables have a base value of one coin. A fixed 100% offer
		// keeps them worth selling, even when the player brings a full bag.
		merchant(NpcId.HANA, "I sell a few garden staples and buy fresh fruit and veg.",
			new Shop(false, 30000, 130, 100, 0,
				stock(CABBAGE, 5), stock(ONION, 5), stock(POTATO, 5),
				wanted(TOMATO), wanted(GARLIC), wanted(BANANA), wanted(COOKING_APPLE), wanted(REDBERRIES),
				wanted(GRAPES), wanted(PINEAPPLE), wanted(RED_APPLE), wanted(GRAPEFRUIT), wanted(PAPAYA),
				wanted(COCONUT), wanted(RED_CABBAGE), wanted(CORN), wanted(WHITE_PUMPKIN))
				.withoutUnstockedResale());
		merchant(NpcId.UME, "Tea and bread? I'll buy any meals you have to spare.",
			new Shop(false, 30000, 120, 70, 0,
				stock(CUP_OF_TEA, 5), stock(BREAD, 5), stock(COOKEDMEAT, 3),
				wanted(REDBERRY_PIE), wanted(MEAT_PIE), wanted(APPLE_PIE), wanted(STEW), wanted(CURRY),
				wanted(PLAIN_PIZZA), wanted(MEAT_PIZZA), wanted(ANCHOVIE_PIZZA), wanted(PINEAPPLE_PIZZA),
				wanted(CAKE), wanted(CHOCOLATE_CAKE), wanted(SHRIMP), wanted(SARDINE), wanted(HERRING),
				wanted(ANCHOVIES), wanted(MACKEREL), wanted(TROUT), wanted(COD), wanted(PIKE), wanted(SALMON),
				wanted(TUNA), wanted(LOBSTER), wanted(BASS), wanted(SWORDFISH), wanted(SHARK),
				wanted(SEA_TURTLE), wanted(MANTA_RAY)).withoutUnstockedResale());
		merchant(NpcId.JIRO, "Forgot something for your travels? Have a look.",
			new Shop(true, 15000, 130, 40, 3,
				stock(POT, 5), stock(JUG, 5), stock(BUCKET, 5), stock(BOWL, 5), stock(ROPE, 3),
				stock(KNIFE, 3), stock(TINDERBOX, 3), stock(HAMMER, 3), stock(CHISEL, 3))
				.withoutUnstockedResale());

		merchant(NpcId.REN, "Darts, knives or shuriken? You'll find the targets just up the path.",
			new Shop(false, 5000, 100, 80, 1,
				stock(TIN_THROWING_DART, 100), stock(COPPER_THROWING_DART, 100), stock(BRONZE_THROWING_DART, 100),
				stock(IRON_THROWING_DART, 75), stock(STEEL_THROWING_DART, 50), stock(MITHRIL_THROWING_DART, 25),
				stock(TIN_THROWING_KNIFE, 100), stock(COPPER_THROWING_KNIFE, 100), stock(BRONZE_THROWING_KNIFE, 100),
				stock(IRON_THROWING_KNIFE, 75), stock(STEEL_THROWING_KNIFE, 50), stock(MITHRIL_THROWING_KNIFE, 25),
				stock(TIN_SHURIKEN, 100), stock(COPPER_SHURIKEN, 100), stock(BRONZE_SHURIKEN, 100),
				stock(IRON_SHURIKEN, 75), stock(STEEL_SHURIKEN, 50), stock(MITHRIL_SHURIKEN, 25)));
	}

	private static Shop emptyShop() {
		return new Shop(false, 30000, 100, 60, 1);
	}

	@Override public boolean isMembers() {
		return false;
	}

	@Override public Shop[] getShops(World world) {
		return world.getServer().getConfig().WANT_MYWORLD ? shops.values().toArray(new Shop[0]) : new Shop[0];
	}

	@Override public Shop getShop() {
		throw new UnsupportedOperationException("Select the shop by merchant ID");
	}

	@Override public boolean blockTalkNpc(Player player, Npc npc) {
		return player.getConfig().WANT_MYWORLD && shops.containsKey(npc.getID());
	}

	private void open(Player player, Npc npc) {
		Shop shop = shops.get(npc.getID());
		if (shop == null || npc.isRemoved() || npc.isRespawning() || !player.withinRange(npc, 2)) return;
		player.setAccessingShop(shop);
		ActionSender.showShop(player, shop);
	}

	@Override public void onOpNpc(Player player, Npc npc, String command) {
		if (!blockTalkNpc(player, npc) || !player.getConfig().RIGHT_CLICK_TRADE
			|| !("Trade".equalsIgnoreCase(command) || "Shop".equalsIgnoreCase(command))) return;
		if (player.getQolOptOut()) {
			player.playerServerMessage(MessageType.QUEST, "Right click trading is a QoL feature which you are opted out of.");
			return;
		}
		open(player, npc);
	}

	@Override public void onTalkNpc(Player player, Npc npc) {
		if (!blockTalkNpc(player, npc)) return;
		npcsay(player, npc, greetings.get(npc.getID()));
		if (shops.get(npc.getID()).getShopSize() == 0) return;
		String offer = npc.getID() == NpcId.GENJI.id() ? "What are you paying?" : "Let's trade";
		if (multi(player, npc, offer, "No thanks") == 0) open(player, npc);
	}
}
