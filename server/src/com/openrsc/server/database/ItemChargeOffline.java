package com.openrsc.server.database;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;

/** Called on a newly created offline copy by scripts/prepare-item-charges.py. */
public final class ItemChargeOffline {
    private ItemChargeOffline() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !"--convert-copy".equals(args[0]))
            throw new IllegalArgumentException("Use scripts/prepare-item-charges.py");
        Path copy = Paths.get(args[1]);
        if (!Files.isRegularFile(copy) || Files.isSymbolicLink(copy) || Files.size(copy) == 0)
            throw new IllegalArgumentException("Missing SQLite copy");
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + copy.toAbsolutePath())) {
            ItemChargeMigration migration = new ItemChargeMigration(db, "");
            ItemChargeMigration.Audit first = migration.run();
            migration.verifyStartup(true);
            ItemChargeMigration.Audit second = migration.run();
            if (second.converted || !first.units.equals(second.units) || first.charges != second.charges)
                throw new SQLException("Repeat audit disagrees");
            System.out.println("Converted=" + first.converted + " groups=" + first.units.size()
                + " total charges=" + first.charges);
        }
    }
}
