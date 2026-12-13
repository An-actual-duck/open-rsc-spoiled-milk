import com.openrsc.server.Server;
import com.openrsc.server.config.ServerConfigurationLoader;
import com.openrsc.server.database.DatabaseType;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.util.rsc.DataConversions;
import org.json.JSONObject;
import java.nio.file.*;
import java.sql.*;
import com.openrsc.server.database.ItemChargeCodec;
import com.openrsc.server.database.ItemChargeMigration;
import com.openrsc.server.database.ItemChargeStorage;
import com.openrsc.server.external.NPCLoc;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;

/** Disposable local world; no owner account or hosted-server state is accessed. */
public final class BrowserPrivateServer {
    public static void main(String[] args) throws Exception {
        final Path serverRoot = Paths.get(".").toRealPath();
        final Path run = serverRoot.getParent();
        if (!Files.isRegularFile(run.resolve("stage.json")) || !Files.isRegularFile(serverRoot.resolve("BROWSER-PRIVATE.json"))) throw new IllegalStateException("Private staged world required");
        if (args.length != 0 && args.length != 2) throw new IllegalArgumentException("Supply both loopback ports");
        int tcpPort = args.length == 0 ? 43629 : Integer.parseInt(args[0]);
        int wsPort = args.length == 0 ? 43529 : Integer.parseInt(args[1]);
        com.openrsc.server.config.ServerConfigurationLoadResult loaded = ServerConfigurationLoader.load("myworld.conf");
        com.openrsc.server.ServerConfiguration config = loaded.getLegacyConfiguration();
        if (!"127.0.0.1".equals(config.SERVER_BIND_ADDRESS) || loaded.getProcessNetwork().getServerPort() != tcpPort || loaded.getProcessNetwork().getWebsocketPort() != wsPort || !config.WANT_FEATURE_WEBSOCKETS || config.DB_TYPE != DatabaseType.SQLITE || !"browser_spike_dev".equals(config.DB_NAME)) throw new IllegalStateException("Private bindings/database required");
        if (config.WANT_DISCORD_BOT || config.WANT_DISCORD_GENERAL_LOGGING || config.WANT_DISCORD_AUCTION_UPDATES || config.WANT_DISCORD_ITEM_SHOWCASE || config.WANT_DISCORD_MONITORING_UPDATES) throw new IllegalStateException("External services must be disabled");
        Files.write(run.resolve("server.pid"), java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0].getBytes("UTF-8"));
        Path previewDb = serverRoot.resolve("inc/sqlite/browser_spike_dev.db");
        boolean seedCharges = false;
        if (ItemChargeStorage.ENABLED) {
            if (!Files.isRegularFile(previewDb) || !previewDb.toRealPath().equals(previewDb))
                throw new IllegalStateException("Expected an isolated private database");
            try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + previewDb)) {
                try (Statement s = db.createStatement(); ResultSet rows = s.executeQuery("SELECT COUNT(*) FROM players")) {
                    seedCharges = rows.next() && rows.getInt(1) == 0;
                }
                ItemChargeMigration migration = new ItemChargeMigration(db, "");
                if (seedCharges) migration.run();
                else migration.verifyStartup(true);
            }
        }
        final Server server = Server.startServer("myworld.conf");
        if (!server.getDatabase().playerExists("browserdemo")) {
            int id = server.getDatabase().createPlayer("browserdemo", "", DataConversions.hashPassword("BrowserProof13", null), System.currentTimeMillis() / 1000, "127.0.0.1");
            if (id < 0) throw new IllegalStateException("Could not create disposable browser account");
        }
        if (ItemChargeStorage.ENABLED) {
            if (seedCharges) seedTraders(server, previewDb);
            server.getWorld().registerNpc(new Npc(server.getWorld(), new NPCLoc(95, 412, 535, 412, 412, 535, 535)));
        }
        server.getGameEventHandler().add(new GameTickEvent(server.getWorld(), null, 1, "Private browser proof status", DuplicationStrategy.ONE_PER_SERVER) {
            private final boolean traceTravel = Boolean.getBoolean("spoiledmilk.browserTravelTrace");
            private final boolean protectWalk = Boolean.getBoolean("spoiledmilk.privateSafeWalkFixture");
            private final boolean mutateScenery = Boolean.getBoolean("spoiledmilk.surfaceSceneryMutation");
            private GameObject testScenery;
            private boolean sceneryRemoved;
            public void run() {
                try {
                    Player player = server.getWorld().getPlayer(DataConversions.usernameToHash("browserdemo"));
                    if (protectWalk && player != null && !player.stateIsInvulnerable()) player.setCacheInvulnerable(true);
                    if (mutateScenery && player != null && !sceneryRemoved && player.getY() == 609) {
                        if (player.getX() == 258 && testScenery == null) {
                            Point tile = Point.location(305, 620);
                            if (server.getWorld().getRegionManager().findInteractionScenery(tile, player) != null) {
                                throw new IllegalStateException("Private scenery fixture needs an empty tile");
                            }
                            testScenery = new GameObject(server.getWorld(), tile, SceneryId.ANVIL.id(), 0, 0);
                            server.getWorld().registerGameObject(testScenery);
                            System.out.println("PRIVATE_SURFACE_SCENERY added anvil at 305,620");
                        } else if (player.getX() == 259 && testScenery != null) {
                            server.getWorld().unregisterGameObject(testScenery);
                            sceneryRemoved = true;
                            System.out.println("PRIVATE_SURFACE_SCENERY removed anvil at 305,620");
                        }
                    }
                    JSONObject state = new JSONObject().put("online", player != null).put("private", true);
                    if (player != null) state.put("x", player.getX()).put("y", player.getY()).put("level", player.getWorldLocation().getCoordinate().getLevel());
                    Path temp = run.resolve("status.next"); Files.write(temp, state.toString().getBytes("UTF-8"));
                    Files.move(temp, run.resolve("status.json"), StandardCopyOption.REPLACE_EXISTING);
                    if (traceTravel && player != null) {
                        JSONObject row = state.put("time", System.currentTimeMillis()).put("tick", server.getCurrentTick());
                        Files.write(run.resolve("travel-server.ndjson"), (row + "\n").getBytes("UTF-8"),
                            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    }
                } catch (Exception error) { error.printStackTrace(); }
            }
        });
        boolean stopping = false;
        while (server.isRunning()) {
            if (!stopping && Files.exists(run.resolve("STOP"))) { stopping = true; Server.closeProcess(5, "Private browser test closing"); }
            server.checkShutdown(); Thread.sleep(500);
        }
        Files.deleteIfExists(run.resolve("server.pid"));
        System.exit(0);
    }

    /** Fresh private fixtures only. A restart must preserve both characters exactly. */
    private static void seedTraders(Server server, Path path) throws Exception {
        int friend = server.getDatabase().createPlayer("chargefriend", "", DataConversions.hashPassword("BrowserProof13", null),
            System.currentTimeMillis() / 1000, "127.0.0.1");
        int demo = server.getDatabase().playerIdFromUsername("browserdemo");
        if (friend < 0 || demo < 0 || friend == demo) throw new IllegalStateException("Missing preview accounts");
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + path)) {
            db.setAutoCommit(false);
            try (Statement sql = db.createStatement()) {
                sql.executeUpdate("UPDATE players SET x=411, y=CASE id WHEN " + demo + " THEN 535 ELSE 536 END,"
                    + " login_date=" + (System.currentTimeMillis()/1000 - 120) + ", login_ip='127.0.0.1', block_trade=0"
                    + " WHERE id IN (" + demo + "," + friend + ")");
                seedBag(server, sql, demo, true, 38, 999, 0, 1000);
                seedBag(server, sql, friend, false, 742);
                db.commit();
            } catch (Exception failure) {
                db.rollback();
                throw failure;
            }
        }
    }

    private static void seedBag(Server server, Statement sql, int owner, boolean skilling, int... balances) throws SQLException {
        int slot = 0;
        if (skilling) {
            seedItem(server, sql, owner, slot++, 1718, 1, 38);
            seedItem(server, sql, owner, slot++, 1718, 1, 2);
            seedItem(server, sql, owner, slot++, 2001, 1, null); // Level-one Tin Hatchet
        }
        for (int balance : balances) seedItem(server, sql, owner, slot++, 1662, 1, balance);
        seedItem(server, sql, owner, slot, 42, 500, null);
    }

    private static void seedItem(Server server, Statement sql, int owner, int slot, int catalog,
                                 int amount, Integer balance) throws SQLException {
        long id = server.incrementMaxItemID();
        Item item = new Item(catalog, amount);
        if (balance != null) item.setRemainingCharges(balance);
        try (PreparedStatement insert = sql.getConnection().prepareStatement(
                "INSERT INTO itemstatuses(itemID,catalogID,amount,noted,wielded,durability,charge_state) VALUES(?,?,?,0,0,?,?)")) {
            insert.setLong(1, id);
            insert.setInt(2, catalog);
            insert.setInt(3, amount);
            insert.setInt(4, item.getItemStatus().getDurability());
            insert.setString(5, ItemChargeCodec.write(item.getItemStatus()));
            insert.executeUpdate();
        }
        sql.executeUpdate("INSERT INTO invitems(playerID,itemID,slot) VALUES(" + owner + "," + id + "," + slot + ")");
    }
}
