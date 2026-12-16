package com.openrsc.server.database;

import com.openrsc.server.model.container.ItemStatus;
import java.sql.*;

/** Transitional switch for isolated rehearsals. No automatic live conversion. */
public final class ItemChargeStorage {
    private ItemChargeStorage() {}
    public static final boolean ENABLED = Boolean.getBoolean("spoiledmilk.itemCharges")
        || Boolean.getBoolean("spoiledmilk.test.itemCharges");

    public static void read(ResultSet row, ItemStatus status) throws SQLException {
        if (ENABLED) ItemChargeCodec.read(status,row.getString("charge_state"));
    }

    public static void bind(PreparedStatement statement, int index, ItemStatus status) throws SQLException {
        if (ENABLED) statement.setString(index,ItemChargeCodec.write(status));
    }

    public static String columns() { return ENABLED ? ",charge_state" : ""; }
    public static String value() { return ENABLED ? ",?" : ""; }
    public static String assignment() { return ENABLED ? ",charge_state=?" : ""; }
}
