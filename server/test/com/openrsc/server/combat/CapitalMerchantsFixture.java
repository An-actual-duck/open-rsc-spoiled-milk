package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.model.Shop;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.handlers.InterfaceShopHandler;
import com.openrsc.server.net.rsc.struct.incoming.ShopStruct;
import com.openrsc.server.plugins.custom.myworld.npcs.CapitalMerchants;
import java.util.HashSet;
import java.util.Set;

/** Exercise the public shop operations against two offline players. */
public final class CapitalMerchantsFixture {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Player customer(CurrentCombatHarness h, String name) throws Exception {
        Player p = h.player(name, 440, 446);
        p.setUsername(name);
        h.recordOutgoingPackets(p);
        p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
        check(p.getCarriedItems().getInventory().add(new Item(ItemId.COINS.id(), 50000)), "Starting coins");
        return p;
    }

    private static void trade(Player p, OpcodeIn command, ItemId id) throws Exception {
        ShopStruct request = new ShopStruct();
        request.setOpcode(command);
        request.catalogID = id.id();
        request.amount = 1;
        new InterfaceShopHandler().process(request, p);
    }

    private static int count(Player p, ItemId id) {
        return p.getCarriedItems().getInventory().countId(id.id());
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            h.server().getConfig().WANT_MYWORLD = true;
            h.server().getConfig().MEMBER_WORLD = true;
            h.server().getConfig().RIGHT_CLICK_TRADE = true;
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            h.openCombatProjectileRectangle(440, 460, 440, 455);
            CapitalMerchants plugin = new CapitalMerchants();
            Player seller = customer(h, "marketone");
            Player buyer = customer(h, "markettwo");
            Set<Shop> shops = new HashSet<>();
            NpcId[] owners = {NpcId.GENJI, NpcId.TARO, NpcId.ISAMU, NpcId.AKIRA, NpcId.SAYO,
                NpcId.GORO, NpcId.KINU, NpcId.HANA, NpcId.UME, NpcId.JIRO, NpcId.REN};
            ItemId[] goods = {null, ItemId.FISHING_ROD, ItemId.TIN_2_HANDED_SWORD, ItemId.LONGBOW,
                null, null, null, ItemId.CABBAGE, ItemId.BREAD, ItemId.POT, ItemId.TIN_THROWING_DART};
            for (int i = 0; i < owners.length; i++) {
                NpcId owner = owners[i];
                Npc npc = h.npc(owner.id(), 441, 446);
                check(npc.getDef().getName().equalsIgnoreCase(owner.name()), "Definition for " + owner);
                for (Player p : new Player[]{buyer, seller}) {
                    p.resetShop();
                    check(plugin.blockOpNpc(p, npc, "Trade"), "Trade option " + owner);
                    plugin.onOpNpc(p, npc, "Trade");
                }
                Shop shop = seller.getShop();
                check(shop != null && shop == buyer.getShop() && shops.add(shop), "Shared market " + owner);
                for (int slot = 0; slot < shop.getShopSize(); slot++) {
                    Item item = shop.getShopItem(slot);
                    int id = item.getCatalogId();
                    check(item.getDef(h.world()) != null, "Missing item " + id);
                    if (owner == NpcId.GENJI) check(item.getAmount() == 0, "Fish inventory");
                    if (item.getAmount() == 0) {
                        check(!item.getDef(h.world()).isUntradable(), "Cannot sell " + id);
                        check(shop.getItemSellPrice(seller, id, item.getDef(h.world()).getDefaultPrice(), 1) > 0,
                            "No payment for " + id);
                    }
                }
                if (owner == NpcId.REN) {
                    check(!npc.getDef().isAttackable() && npc.getDef().getSprite(5) == -1
                        && npc.getDef().getSprite(6) == 1462, "Hoodless Raider merchant");
                    String[] metals = {"TIN", "COPPER", "BRONZE", "IRON", "STEEL", "MITHRIL"};
                    int[] amounts = {100, 100, 100, 75, 50, 25};
                    check(shop.getShopSize() == 18, "Only plain throwing weapons");
                    for (String weapon : new String[]{"THROWING_DART", "THROWING_KNIFE", "SHURIKEN"}) {
                        for (int k = 0; k < metals.length; k++) {
                            ItemId item = ItemId.valueOf(metals[k] + "_" + weapon);
                            check(shop.getItemCount(item.id()) == amounts[k], "Stock " + item);
                            if (item == goods[i]) continue;
                            trade(buyer, OpcodeIn.SHOP_BUY, item);
                            check(count(buyer, item) == 1, "Purchase " + item);
                            shop.restock();
                            check(shop.getItemCount(item.id()) == amounts[k], "Restock " + item);
                        }
                    }
                }
                if (goods[i] != null) {
                    int stock = shop.getItemCount(goods[i].id());
                    int cash = count(buyer, ItemId.COINS);
                    trade(buyer, OpcodeIn.SHOP_BUY, goods[i]);
                    check(count(buyer, goods[i]) == 1 && count(buyer, ItemId.COINS) < cash, "Purchase " + owner);
                    check(shop.getItemCount(goods[i].id()) == stock - 1, "Stock " + owner);
                    shop.restock();
                    check(shop.getItemCount(goods[i].id()) == stock, "Restock " + owner);
                } else if (owner != NpcId.GENJI) {
                    check(shop.getShopSize() == 0 && !shop.shouldStock(ItemId.POT.id()), "Reserved " + owner);
                }
                ItemId sale = owner == NpcId.GENJI ? ItemId.RAW_SHARK : owner == NpcId.HANA ? ItemId.PINEAPPLE
                    : owner == NpcId.UME ? ItemId.SHARK : null;
                if (sale == null) continue;
                check(seller.getCarriedItems().getInventory().add(new Item(sale.id(), 1)), "Starting goods");
                int before = count(seller, ItemId.COINS);
                trade(seller, OpcodeIn.SHOP_SELL, sale);
                check(count(seller, sale) == 0 && count(seller, ItemId.COINS) > before, "Sale " + owner);
                check(shop.getItemCount(sale.id()) == 0, "No resale " + owner);
                shop.restock();
                trade(buyer, OpcodeIn.SHOP_BUY, sale);
                check(count(buyer, sale) == 0 && shop.getItemCount(sale.id()) == 0, "No restock " + owner);
            }
            Shop ordinary = new Shop(true, 30000, 100, 60, 1);
            ordinary.addShopItem(new Item(ItemId.RAW_SHARK.id(), 1));
            check(ordinary.getItemCount(ItemId.RAW_SHARK.id()) == 1, "Other stores still resell goods");
            check(shops.size() == owners.length && plugin.getShops(h.world()).length == owners.length, "All markets registered");
        }
        System.out.println("PASS eastern merchants");
    }
}
