package com.openrsc.server.database;

import com.openrsc.server.content.EnchantingItemEffects;
import com.openrsc.server.model.container.ItemCharges;
import com.openrsc.server.model.container.ItemStatus;
import java.sql.*;
import java.util.*;

/** Run offline on a dedicated connection. No gameplay writes may overlap conversion. */
public final class ItemChargeMigration {
    public static final String NOTICE = "item_charge_upgrade_v1_pending";
    private final Connection db;
    private final String prefix;
    private final boolean mysql;

    public ItemChargeMigration(Connection db, String prefix) throws SQLException {
        if (!prefix.matches("[A-Za-z0-9_]*")) throw new SQLException("Invalid table prefix");
        this.db = db;
        this.prefix = prefix;
        String product = db.getMetaData().getDatabaseProductName();
        mysql = product.equals("MySQL") || product.equals("MariaDB");
        if (!mysql && !product.equals("SQLite")) throw new SQLException("Unsupported charge database");
    }

    private String table(String name) { return "`" + prefix + name + "`"; }

    private boolean exists(String name) throws SQLException {
        try (ResultSet rows = db.getMetaData().getTables(db.getCatalog(), null, prefix + name, new String[]{"TABLE"})) {
            while (rows.next()) if ((prefix + name).equalsIgnoreCase(rows.getString("TABLE_NAME"))) return true;
        }
        return false;
    }

    private boolean column(String name) throws SQLException {
        try (Statement sql = db.createStatement();
             ResultSet rows = sql.executeQuery("SELECT * FROM " + table(name) + " WHERE 1=0")) {
            ResultSetMetaData meta = rows.getMetaData();
            for (int i=1; i<=meta.getColumnCount(); i++)
                if ("charge_state".equalsIgnoreCase(meta.getColumnName(i))) return true;
            return false;
        }
    }

    private void transactional(String name) throws SQLException {
        if (!mysql) return;
        try (PreparedStatement s = db.prepareStatement("SELECT ENGINE FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=?")) {
            s.setString(1, prefix + name);
            try (ResultSet r=s.executeQuery()) {
                if (!r.next() || !"InnoDB".equalsIgnoreCase(r.getString(1)))
                    throw new SQLException("Recharge conversion requires InnoDB for " + name);
            }
        }
    }

    public static final class Audit {
        public final Map<String,Long> units = new TreeMap<>();
        private final Set<Long> owners = new TreeSet<>();
        public long charges;
        public boolean converted;

        private void record(String location, long owner, ItemStatus item) {
            owners.add(owner);
            String key = location + "/" + owner + "/" + item.getCatalogId();
            units.merge(key, (long)item.getAmount(), Math::addExact);
            charges = Math.addExact(charges, item.getCharges().total());
        }
    }

    /** Normal startup is read-only. Only an explicit offline migration may grant charges. */
    public void verifyStartup(boolean enabled) throws SQLException {
        boolean marker = exists("item_charge_version");
        if (!enabled) {
            if (marker || (exists("itemstatuses") && column("itemstatuses")))
                throw new SQLException("Charge schema detected. Refusing to start a legacy writer over converted or interrupted data.");
            return;
        }
        if (!marker) throw new SQLException("Offline item charge conversion required");
        try (Statement sql = db.createStatement();
             ResultSet rows = sql.executeQuery("SELECT version_id FROM " + table("item_charge_version"))) {
            if (!rows.next() || rows.getInt(1) != 1 || rows.next())
                throw new SQLException("Incomplete or unknown item charge conversion");
        }
        boolean equipment = exists("equipped"), market = exists("auctions");
        if (market != exists("expired_auctions")) throw new SQLException("Incomplete market schema");
        for (String name : Arrays.asList("itemstatuses", "invitems", "bank", "item_charge_version", "player_cache"))
            transactional(name);
        if (equipment) transactional("equipped");
        if (market) {
            transactional("auctions");
            transactional("expired_auctions");
        }
        scan(equipment, market, false);
    }

    public Audit run() throws SQLException {
        if (!db.getAutoCommit()) throw new SQLException("Migration needs a dedicated connection");
        boolean equipment = exists("equipped"), market = exists("auctions");
        if (market != exists("expired_auctions")) throw new SQLException("Incomplete market schema");
        List<String> parents = new ArrayList<>(Collections.singletonList("itemstatuses"));
        if (market) Collections.addAll(parents, "auctions", "expired_auctions");
        transactional("invitems");
        transactional("bank");
        if (equipment) transactional("equipped");
        String version = table("item_charge_version");
        // MySQL DDL implicitly commits. Empty, nullable columns may safely survive a failed run.
        try (Statement sql = db.createStatement()) {
            sql.executeUpdate("CREATE TABLE IF NOT EXISTS " + version + " (version_id INTEGER PRIMARY KEY)" + (mysql ? " ENGINE=InnoDB" : ""));
            transactional("item_charge_version");
            transactional("player_cache");
            boolean done;
            try (ResultSet r = sql.executeQuery("SELECT version_id FROM " + version)) {
                done = r.next();
                if (done && (r.getInt(1)!=1 || r.next())) throw new SQLException("Unknown item charge schema");
            }
            for (String name : parents) {
                transactional(name);
                if (!column(name)) {
                    if (done) throw new SQLException("Lost charge column on " + name);
                    sql.executeUpdate("ALTER TABLE " + table(name) + " ADD COLUMN charge_state TEXT NULL");
                }
            }
            db.setAutoCommit(false);
            try {
                if (!done) sql.executeUpdate("INSERT INTO " + version + " (version_id) VALUES (1)");
                Audit before = scan(equipment, market, !done);
                if (!done) {
                    Audit after = scan(equipment, market, false);
                    if (!before.units.equals(after.units) || before.charges != after.charges)
                        throw new SQLException("Item recharge totals changed");
                    retireLegacyKeys();
                    queueNotices(before.owners);
                    before.converted=true;
                }
                db.commit();
                return before;
            } catch (SQLException | RuntimeException | Error failure) {
                db.rollback();
                throw failure;
            } finally {
                db.setAutoCommit(true);
            }
        }
    }

    private Audit scan(boolean equipment, boolean market, boolean convert) throws SQLException {
        Audit audit = new Audit();
        String owners = "SELECT itemID,playerID,'inventory' loc FROM " + table("invitems")
            + " UNION ALL SELECT itemID,playerID,'bank' FROM " + table("bank")
            + (equipment ? " UNION ALL SELECT itemID,playerID,'equipment' FROM " + table("equipped") : "");
        String sql = "SELECT s.itemID,s.catalogID,s.amount,s.charge_state,o.playerID,o.loc FROM (" + owners
            + ") o LEFT JOIN " + table("itemstatuses") + " s ON s.itemID=o.itemID ORDER BY s.itemID";
        scanRows(audit, "itemstatuses", "itemID", sql, convert);
        if (market) {
            scanRows(audit, "auctions", "auctionID", "SELECT auctionID,itemID,amount_left,charge_state,seller,'listing' FROM "
                + table("auctions") + " WHERE `sold-out`=0", convert);
            scanRows(audit, "expired_auctions", "claim_id", "SELECT claim_id,item_id,item_amount,charge_state,playerID,'claim' FROM "
                + table("expired_auctions") + " WHERE claimed=0", convert);
        }
        return audit;
    }

    private void scanRows(Audit audit, String name, String key, String query, boolean convert) throws SQLException {
        // Only the migrated jewelry catalogs used durability as a legacy charge mirror.
        // Retaining different old counters would prevent otherwise identical notes from merging.
        boolean owned = name.equals("itemstatuses");
        String resetMirror = owned ? ",durability=?" : "";
        try (Statement sql=db.createStatement(); ResultSet rows=sql.executeQuery(query);
             PreparedStatement update=db.prepareStatement("UPDATE " + table(name) + " SET charge_state=?" + resetMirror + " WHERE " + key + "=? AND charge_state IS NULL")) {
            Long previous=null;
            while (rows.next()) {
                long id=rows.getLong(1);
                if (rows.wasNull() || (previous!=null && previous==id)) throw new SQLException("Missing or duplicate owner reference in " + name);
                previous=id;
                int catalog=rows.getInt(2);
                String data=rows.getString(4);
                if (ItemCharges.capacityFor(catalog)==0 && data==null) continue;
                int amount=Math.toIntExact(rows.getLong(3));
                ItemStatus status=new ItemStatus();
                status.setCatalogId(catalog);
                status.setAmount(amount);
                if (convert) {
                    if (data!=null) throw new SQLException("Unexpected preexisting charge data in " + name);
                    data=ItemChargeCodec.complimentaryRecharge(catalog,amount);
                    update.setString(1,data);
                    if (owned) update.setInt(2,ItemCharges.capacityFor(catalog));
                    update.setLong(owned ? 3 : 2,id);
                    if (update.executeUpdate()!=1) throw new SQLException("Changed item during conversion");
                }
                ItemChargeCodec.read(status,data);
                ItemCharges charges=status.getCharges();
                if (!name.equals("itemstatuses") && (charges.counts().size()!=1 ||
                        !(charges.total()==0 || charges.total()==(long)amount*charges.capacity())))
                    throw new SQLException("Invalid escrow condition");
                audit.record(rows.getString(6),rows.getLong(5),status);
            }
        }
    }

    private void queueNotices(Set<Long> owners) throws SQLException {
        try (PreparedStatement insert=db.prepareStatement("INSERT INTO " + table("player_cache")
                + " (playerID,`type`,`key`,`value`) VALUES (?,2,?,'true')")) {
            insert.setString(2, NOTICE);
            for (long owner : owners) {
                insert.setLong(1, owner);
                if (insert.executeUpdate()!=1) throw new SQLException("Unable to queue recharge notice");
            }
        }
    }

    private void retireLegacyKeys() throws SQLException {
        try (PreparedStatement remove=db.prepareStatement("DELETE FROM " + table("player_cache") + " WHERE `key`=?")) {
            for (int id : EnchantingItemEffects.rechargeableCatalogs()) {
                if (EnchantingItemEffects.isLawBankingItem(id))
                    remove.setString(1,EnchantingItemEffects.getLawBankingChargesCacheKey(id));
                else if (EnchantingItemEffects.getNatureAlchemyAmuletMaxCharges(id)>0)
                    remove.setString(1,EnchantingItemEffects.getNatureAlchemyChargesCacheKey(id));
                else continue;
                remove.addBatch();
            }
            remove.executeBatch();
        }
    }
}
