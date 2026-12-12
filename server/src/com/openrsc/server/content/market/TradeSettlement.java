package com.openrsc.server.content.market;

import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Server-side selections from a single version of a trade offer. */
public final class TradeSettlement {
    private static final class Selection {
        final int slot;
        final Item source, snapshot, portion;
        Selection(int slot, Item source, int count) {
            this.slot = slot;
            this.source = source;
            snapshot = source.copyForTransaction();
            portion = source.portion(count);
        }
        boolean current(Inventory live) {
            return live.get(slot) == source && source.equals(snapshot)
                && source.getItemId() == snapshot.getItemId() && !source.isWielded()
                && source.getAmount() == snapshot.getAmount()
                && source.getItemStatus().getDurability() == snapshot.getItemStatus().getDurability()
                // Charge groups are immutable. Any spend or recharge replaces this object.
                && source.getItemStatus().getCharges() == snapshot.getItemStatus().getCharges();
        }
    }

    public static final class Offer {
        private final Player player;
        private final MarketOperation session;
        private final List<Selection> selections = new ArrayList<>();
        private boolean sealed;

        public Offer(Player player) {
            this.player = player;
            session = new MarketOperation(MarketOperation.Kind.TRADE, player, 0, 0, 0, 0);
        }

        public Item select(int slot, int catalog, boolean noted, int count) {
            Item source = inventory().get(slot);
            if (sealed || selections.size() >= 12 || source == null || source.isWielded()
                    || source.getCatalogId() != catalog || source.getNoted() != noted
                    || count < 1 || count > source.getAmount() || source.getItemId() < 0)
                throw new IllegalArgumentException("Invalid trade selection");
            for (Selection existing : selections)
                if (existing.slot == slot || existing.source.getItemId() == source.getItemId())
                    throw new IllegalArgumentException("Duplicate trade selection");
            Selection selection = new Selection(slot, source, count);
            selections.add(selection);
            return selection.portion.copyForTransaction();
        }

        public int slot(int index) { return selections.get(index).slot; }

        private Inventory inventory() { return player.getCarriedItems().getInventory(); }

        private Inventory stage() {
            if (!session.hasCurrentActor()) return null;
            Inventory copy = inventory().copyForTransaction();
            for (Selection s : selections) {
                if (!s.current(inventory()) || copy.remove(s.portion, false) != s.snapshot.getItemId()) return null;
            }
            return copy;
        }

        private boolean deliver(Inventory destination) {
            for (Selection s : selections)
                if (!destination.add(s.portion.copyForTransaction(), false)) return false;
            return true;
        }

        private void persist(MarketJdbcStore store, Connection connection, Inventory staged) throws SQLException {
            List<Item> equipped = new ArrayList<>();
            for (Item i : player.getCarriedItems().getEquipment().getList())
                if (i != null) equipped.add(i.copyForTransaction());
            store.saveContainers(connection, session.actorId, staged.getItems(),
                player.getBank().getItems(), equipped, staged.displaySlots());
        }
    }

    private final Offer first, second;
    private final MarketOperation receipt;

    public TradeSettlement(Offer a, Offer b) {
        if (a.sealed || b.sealed || a.session.actorId == b.session.actorId
                || a.player.getWorld() != b.player.getWorld())
            throw new IllegalArgumentException("Invalid trade participants");
        first = a.session.actorId < b.session.actorId ? a : b;
        second = first == a ? b : a;
        a.sealed = b.sealed = true;
        receipt = new MarketOperation(MarketOperation.Kind.TRADE, first.player, second.session.actorId, 0, 0, 0);
    }

    /** The handler has checked trade permissions and both confirmations on the game tick. */
    public boolean commit(MarketJdbcStore store) throws SQLException {
        if (first.player.getConfig().WANT_THREADING__BREAK_PID_PRIORITY) return false;
        synchronized (first.player.getEconomicStateLock()) {
            synchronized (second.player.getEconomicStateLock()) {
                return locked(first, () -> locked(second, () -> settle(store)));
            }
        }
    }

    private interface Work { boolean run() throws SQLException; }
    private static boolean locked(Offer offer, Work work) throws SQLException {
        synchronized (offer.player.getCarriedItems().getEquipment().getList()) {
            synchronized (offer.player.getBank().getItems()) {
                synchronized (offer.inventory().getItems()) { return work.run(); }
            }
        }
    }

    private boolean settle(MarketJdbcStore store) throws SQLException {
        Inventory a = first.stage(), b = second.stage();
        if (a == null || b == null || !first.deliver(b) || !second.deliver(a)) return false;
        boolean committed = false;
        try {
            committed = store.transact(receipt, c -> {
                first.persist(store, c, a);
                store.checkpoint("between-traders");
                second.persist(store, c, b);
                if (!first.session.hasCurrentActor() || !second.session.hasCurrentActor())
                    throw new SQLException("Trader disconnected");
            });
            if (!committed) return false;
            store.checkpoint("before-publish");
            first.inventory().publishTransaction(a);
            second.inventory().publishTransaction(b);
            return true;
        } catch (SQLException | RuntimeException failure) {
            if (committed || failure instanceof MarketJdbcStore.UnresolvedCommit) {
                first.player.requireEconomicReload();
                second.player.requireEconomicReload();
            }
            throw failure;
        }
    }
}
