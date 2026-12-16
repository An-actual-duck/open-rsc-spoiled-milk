package com.openrsc.server.content.market;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.IronmanMode;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.model.container.Bank;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.World;
import com.openrsc.server.net.rsc.ActionSender;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Game-event economic settlement. Only detached containers are changed before COMMIT. */
public final class MarketTransactions {
    private static final Logger LOGGER = LogManager.getLogger();
    private final World world;
    private final MarketJdbcStore store;

    private static final class Receipt {
        MarketItem listing;
        String message;
        final List<CollectibleItem> collected = new ArrayList<>();
        int uncollected;
    }

    private static final class CollectionBlocked extends SQLException {
        CollectionBlocked(String message) { super(message); }
    }

    public MarketTransactions(World world, MarketJdbcStore store) { this.world = world; this.store = store; }

    public void execute(MarketOperation op) {
        Player p = op.actor;
        if (p == null || p.getWorld() != world || !op.hasCurrentActor()) return;
        if (p.getConfig().WANT_THREADING__BREAK_PID_PRIORITY) {
            AuctionFeedback.warning(p, "The Auction House is unavailable with concurrent player events enabled.");
            return;
        }
        // Tick-owned gameplay and the save economic boundary exclude other
        // writers; this is not a new global lock order for historical bank APIs.
        synchronized (p.getEconomicStateLock()) {
            synchronized (p.getCarriedItems().getEquipment().getList()) {
                synchronized (p.getBank().getItems()) {
                    synchronized (p.getCarriedItems().getInventory().getItems()) {
                        settleAndPublish(op, p);
                    }
                }
            }
        }
    }

    private void settleAndPublish(MarketOperation op, Player p) {
        if (!op.hasCurrentActor()) return;
        Inventory inventory = p.getCarriedItems().getInventory().copyForTransaction();
        Bank bank = p.getBank().copyForTransaction();
        java.util.List<Item> equipped = new ArrayList<>();
        for (Item item : p.getCarriedItems().getEquipment().getList()) if (item != null) equipped.add(item.copyForTransaction());
        boolean committed = false;
        Receipt receipt = new Receipt();
        try {
            committed = store.transact(op, c -> {
                settle(c, op, inventory, bank, receipt);
                store.saveContainers(c, op.actorId, inventory.getItems(), bank.getItems(), equipped, inventory.displaySlots());
            });
            if (committed) {
                store.checkpoint("before-publish");
                p.getCarriedItems().getInventory().publishTransaction(inventory);
                p.getBank().publishTransaction(bank);
            }
        } catch (MarketJdbcStore.UnresolvedCommit ex) {
            LOGGER.error("Unresolved market commit {}; detaching player {} for ordinary reload", op.id, op.actorId, ex);
            p.requireEconomicReload();
            return;
        } catch (CollectionBlocked ex) {
            AuctionFeedback.collection(p, ex.getMessage());
            return;
        } catch (SQLException | RuntimeException ex) {
            if (committed) {
                LOGGER.error("Committed market state could not be published {}; detaching player {}", op.id, op.actorId, ex);
                p.requireEconomicReload();
            } else {
                String message = "The auction action could not be completed. Your items and coins have not changed.";
                if (op.kind == MarketOperation.Kind.COLLECT) AuctionFeedback.collection(p, message);
                else AuctionFeedback.warning(p, message + " Refresh the listings and try again.");
                LOGGER.warn("Market operation {} did not commit", op.id, ex);
            }
            return;
        }
        // All external publication follows the durable commit. No queued
        // player save is needed; inventory/bank are already persisted.
        if (committed) {
            ActionSender.sendInventory(p);
            if (p.accessingBank()) ActionSender.showBank(p);
            if (op.kind == MarketOperation.Kind.COLLECT) {
                AuctionFeedback.collection(p, receipt.collected, true, receipt.uncollected);
                return;
            }
            AuctionFeedback.status(p, receipt.message);
            try {
                if (p.getAttribute("auctionhouse", false)) world.getMarket().addRequestOpenAuctionHouseTask(p);
                if (receipt.listing != null && (op.kind == MarketOperation.Kind.BUY || op.kind == MarketOperation.Kind.MODERATE)) {
                    Player seller = world.getPlayerID(receipt.listing.getSeller());
                    if (seller != null) {
                        String message = op.kind == MarketOperation.Kind.BUY
                            ? "Auction sold. Collect your proceeds from a banker."
                            : "A moderator removed your listing. Collect the items from a banker.";
                        AuctionFeedback.status(seller, message);
                    }
                }
                com.openrsc.server.net.DiscordService discord = world.getServer().getDiscordService();
                if (discord != null && receipt.listing != null) {
                    if (op.kind == MarketOperation.Kind.CREATE) discord.auctionAdd(receipt.listing);
                    else if (op.kind == MarketOperation.Kind.BUY) discord.auctionBuy(receipt.listing);
                }
            } catch (RuntimeException notification) { LOGGER.warn("Auction committed; notification failed for {}", op.id, notification); }
        } else AuctionFeedback.status(p, "That auction request was already completed.");
    }

    private void settle(Connection c, MarketOperation op, Inventory inventory, Bank bank, Receipt receipt) throws SQLException {
        Player p = op.actor;
        if (!op.hasCurrentActor()) throw new SQLException("Auction session changed");
        if (p.isIronMan(IronmanMode.Ironman.id()) || p.isIronMan(IronmanMode.Ultimate.id())
                || p.isIronMan(IronmanMode.Hardcore.id()) || p.isIronMan(IronmanMode.Transfer.id()))
            throw new SQLException("Ironman accounts cannot use the auction");
        switch (op.kind) {
            case BUY: {
                MarketItem listing = requireListing(c, op.auctionId);
                if (listing.getSeller() == op.actorId) throw new SQLException("Cannot buy your own auction");
                ItemDefinition def = definition(listing.getCatalogID());
                if (def.isUntradable()) throw new SQLException("This legacy item is no longer tradable");
                int amount = Math.min(op.amount, listing.getAmountLeft());
                if (amount <= 0) throw new SQLException("Invalid auction quantity");
                int unit = listing.getPrice() / listing.getAmountLeft();
                long total = (long) amount * unit;
                if (unit <= 0 || total <= 0 || total > Integer.MAX_VALUE) throw new SQLException("Invalid auction price");
                debit(inventory, ItemId.COINS.id(), (int) total, false, null);
                boolean banked = credit(p, inventory, bank, listing.getCatalogID(), amount, false, listing.chargeBalance);
                store.checkpoint("buyer-stage");
                store.creditClaim(c, listing.getSeller(), ItemId.COINS.id(), (int) total, "Auction sale", null);
                int remaining = listing.getAmountLeft() - amount;
                String buyer = "[" + (System.currentTimeMillis()/1000) + ": " + p.getUsername() + ": x" + amount + "]";
                listing.setBuyers(listing.getBuyers().isEmpty() ? buyer : listing.getBuyers() + ", \n" + buyer);
                store.changeListing(c, listing, remaining, Math.multiplyExact(remaining, unit), false);
                listing.setAmountLeft(remaining);
                listing.setPrice(Math.multiplyExact(remaining, unit));
                receipt.listing = listing;
                receipt.message = "Bought " + AuctionFeedback.describe(p, listing.getCatalogID(), amount)
                    + " for " + AuctionFeedback.number((int) total) + " gp. Sent to your " + (banked ? "bank." : "inventory.");
                break;
            }
            case CREATE: {
                ItemDefinition def = definition(op.catalogId);
                if (op.catalogId == ItemId.COINS.id() || def.isUntradable() || op.amount <= 0 || op.price < op.amount)
                    throw new SQLException("Invalid auction listing");
                int cap = com.openrsc.server.database.ItemChargeStorage.ENABLED
                    ? com.openrsc.server.model.container.ItemCharges.capacityFor(op.catalogId) : 0;
                if (cap > 0 ? (op.listingBalance == null || (op.listingBalance != 0 && op.listingBalance != cap))
                        : op.listingBalance != null) throw new SQLException("Invalid jewelry condition");
                Integer balance = debit(inventory, op.catalogId, op.amount, true, op.listingBalance);
                store.checkpoint("seller-stage");
                store.createListing(c, op, p.getUsername(), balance);
                receipt.listing = new MarketItem(-1, op.catalogId, op.amount, op.amount, op.price, op.actorId, p.getUsername(), "", System.currentTimeMillis()/1000);
                receipt.listing.chargeBalance = balance;
                receipt.message = "Listed " + AuctionFeedback.describe(p, op.catalogId, op.amount)
                    + " for " + AuctionFeedback.number(op.price) + " gp.";
                break;
            }
            case CANCEL: {
                MarketItem listing = requireListing(c, op.auctionId);
                if (listing.getSeller() != op.actorId) throw new SQLException("Only the seller may cancel this auction");
                boolean banked = credit(p, inventory, bank, listing.getCatalogID(), listing.getAmountLeft(), false, listing.chargeBalance);
                store.changeListing(c, listing, 0, 0, true);
                receipt.message = "Listing cancelled. Returned to your " + (banked ? "bank." : "inventory.");
                break;
            }
            case MODERATE: {
                if (!p.isMod()) throw new SQLException("Moderator permission required");
                MarketItem listing = requireListing(c, op.auctionId);
                store.creditClaim(c, listing.getSeller(), listing.getCatalogID(), listing.getAmountLeft(), "Removed by moderator", listing.chargeBalance);
                store.changeListing(c, listing, 0, 0, true);
                receipt.listing = listing;
                receipt.message = "Listing removed. The seller can collect their items from a banker.";
                break;
            }
            case COLLECT: {
                List<CollectibleItem> claims = store.claims(c, op.actorId);
                if (claims.isEmpty()) throw new CollectionBlocked("You have no auction proceeds or items to collect.");
                for (CollectibleItem claim : claims) {
                    if (claim.item_amount <= 0) throw new SQLException("Invalid auction claim amount");
                    if (!bank.canHold(new Item(claim.item_id, claim.item_amount))) break;
                    credit(p, inventory, bank, claim.item_id, claim.item_amount, true, claim.chargeBalance);
                    store.claim(c, op.actorId, claim.claim_id);
                    receipt.collected.add(claim);
                }
                if (receipt.collected.isEmpty()) throw new CollectionBlocked("Make room in your bank before collecting your auction items.");
                receipt.uncollected = claims.size() - receipt.collected.size();
                break;
            }
            default: throw new SQLException("Unsupported player auction operation");
        }
    }

    private MarketItem requireListing(Connection c, int id) throws SQLException {
        MarketItem item = store.listing(c, id);
        if (item == null || item.getAmountLeft() <= 0 || item.getAmountLeft() > item.getAmount())
            throw new SQLException("Auction unavailable; refresh the list");
        return item;
    }

    private ItemDefinition definition(int catalog) throws SQLException {
        ItemDefinition def = world.getServer().getEntityHandler().getItemDef(catalog);
        if (def == null) throw new SQLException("Unknown auction item");
        return def;
    }

    private boolean credit(Player player, Inventory inventory, Bank bank, int catalog, int amount, boolean bankOnly, Integer balance) throws SQLException {
        ItemDefinition def = definition(catalog);
        if (amount <= 0 || (player.getConfig().RESTRICT_ITEM_ID >= 0 && player.getConfig().RESTRICT_ITEM_ID < catalog))
            throw new SQLException("Item is not available in this world");
        boolean note = !def.isStackable() && amount > 1;
        Item delivery = new Item(catalog, amount, note);
        if (delivery.hasCharges()) {
            if (balance == null) throw new SQLException("Missing charge state for delivery");
            delivery.getItemStatus().setCharges(com.openrsc.server.model.container.ItemCharges.of(catalog,
                    java.util.Collections.singletonMap(balance, amount)));
        }
        if (!bankOnly && catalog <= player.getClientLimitations().maxItemId && (!note || def.isNoteable())
                && MarketInventoryAdmission.canReceive(inventory, catalog, amount, def.isStackable())) {
            if (!inventory.add(delivery, false)) throw new SQLException("Auction inventory admission failed");
            return false;
        }
        delivery.setNoted(false);
        if (!bank.canHold(delivery) || !bank.add(delivery, false))
            throw new SQLException("No space in inventory or bank");
        return true;
    }

    private Integer debit(Inventory inventory, int catalog, int amount, boolean allowNotes, Integer requiredBalance) throws SQLException {
        long available = 0;
        for (Item item : inventory.getItems()) if (item.getCatalogId() == catalog && (allowNotes || !item.getNoted()) && !item.isWielded())
            available += item.getAmount();
        if (amount <= 0 || available < amount) throw new SQLException("Not enough unequipped items or coins");
        Integer balance = null;
        int remaining = amount;
        for (Item item : new ArrayList<Item>(inventory.getItems())) {
            if (remaining == 0) break;
            if (item.getCatalogId() != catalog || (!allowNotes && item.getNoted()) || item.isWielded()) continue;
            if (requiredBalance != null && (!item.hasCharges()
                    || item.getItemStatus().getCharges().counts().size() != 1
                    || !item.getItemStatus().getCharges().counts().containsKey(requiredBalance))) continue;
            int take = Math.min(remaining, item.getAmount());
            Item exact = item.portion(take);
            if (exact.hasCharges()) {
                Integer current = com.openrsc.server.database.ItemChargeCodec.marketBalance(exact.getItemStatus());
                if (balance != null && !balance.equals(current)) throw new SQLException("List full and empty jewelry separately");
                balance = current;
            }
            if (inventory.remove(exact, false) == -1) throw new SQLException("Auction item admission changed");
            remaining -= take;
        }
        if (remaining != 0) throw new SQLException("Incomplete auction debit");
        return balance;
    }

    public java.util.ArrayList<MarketItem> activeListings() throws SQLException { return store.activeListings(); }

    public boolean expire(MarketItem cached) {
        MarketOperation op = MarketOperation.expiry(cached.getAuctionID());
        try {
            return store.transact(op, c -> {
                MarketItem item = store.listing(c, op.auctionId);
                if (item == null || item.getHoursLeft() > 0) throw new SQLException("Auction is not expired");
                store.creditClaim(c, item.getSeller(), item.getCatalogID(), item.getAmountLeft(), "Expired", item.chargeBalance);
                store.changeListing(c, item, 0, 0, false);
            });
        } catch (SQLException | RuntimeException ex) { LOGGER.warn("Auction expiry {} will be retried", op.auctionId, ex); return false; }
    }
}
