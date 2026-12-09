package com.openrsc.server.combat;

import com.google.common.collect.Multimap;
import com.openrsc.server.Server;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.database.JDBCDatabaseConnection;
import com.openrsc.server.database.impl.mysql.MySqlGameDatabase;
import com.openrsc.server.database.struct.ItemDrop;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.CombatTick;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Equipment;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.World;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerTaskService;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerData;
import com.openrsc.server.net.Packet;
import com.openrsc.server.net.rsc.ClientLimitations;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.plugins.handler.PluginHandler;
import com.openrsc.server.runtime.CombatDamageObserver;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.CollisionFlag;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import io.netty.util.DefaultAttributeMap;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Test-only fixture over the current production Server, World, Player, Npc,
 * scheduler, and plugin-handler implementations.
 *
 * <p>A02 supplies deterministic time and random-number sources through the
 * production Server constructor without installing alternate combat logic.</p>
 */
final class CurrentCombatHarness implements AutoCloseable {
	private static final long DEFAULT_CLOCK_MILLIS = 1_700_000_000_000L;
	private static final long DEFAULT_RANDOM_SEED = 0x5A17C0B4L;

	private final Server server;
	private final World world;
	private final MutableGameClock clock;
	private final SeededGameRandom random;
	private final List<Player> players = new ArrayList<Player>();
	private final List<Npc> npcs = new ArrayList<Npc>();
	private ThreadPoolExecutor pluginExecutor;
	private RecordingDropDatabase recordingDropDatabase;
	private boolean closed;

	CurrentCombatHarness() throws IOException {
		this(CombatDamageObserver.NONE);
	}

	CurrentCombatHarness(final CombatDamageObserver damageObserver)
			throws IOException {
		clock = new MutableGameClock(DEFAULT_CLOCK_MILLIS);
		random = new SeededGameRandom(DEFAULT_RANDOM_SEED);
		server = new Server("myworld.conf", clock, random, damageObserver);
		server.getConfig().WANT_THREADING__BREAK_PID_PRIORITY = false;
		server.getConfig().WANT_PVP = false;
		server.getConfig().COMBAT_EXP_RATE = 1.0D;
		server.getConfig().SKILLING_EXP_RATE = 1.0D;
		server.getConfig().IS_DOUBLE_EXP = false;
		server.getEntityHandler().load();
		world = server.getWorld();
		world.getNpcDrops().load();
        try { recordDropLogs(); } catch (ReflectiveOperationException e) { throw new IOException("Cannot install offline drop logger", e); }
	}

	Server server() {
		return server;
	}

	/** Offline drop-only boundary. Explicit database fixtures may replace it deliberately. */
	void recordDropLogs() throws ReflectiveOperationException {
		ensureOpen();
		if (recordingDropDatabase != null) return;
		recordingDropDatabase = new RecordingDropDatabase(server);
		final Field databaseField = Server.class.getDeclaredField("database");
		databaseField.setAccessible(true);
		databaseField.set(server, recordingDropDatabase);
	}

	/** FIFO barrier: the production logger has completed every preceding drop. */
	int awaitRecordedDropLogs() throws Exception {
		if (recordingDropDatabase == null) throw new IllegalStateException("No drop recorder installed");
		server.submitSqlLogging(() -> {}).get(10, TimeUnit.SECONDS);
		recordingDropDatabase.requireNoUnexpectedOperations();
		return recordingDropDatabase.drops.size();
	}

	private static final class RecordingDropDatabase extends MySqlGameDatabase {
		private final List<ItemDrop> drops = Collections.synchronizedList(new ArrayList<ItemDrop>());
		private final AtomicInteger rejectedOperations = new AtomicInteger();

		RecordingDropDatabase(Server server) { super(server); }

		@Override public void queryAddDropLog(ItemDrop drop) {
			if (drop.amount <= 0 || drop.itemId < 0 || drop.npcId < 0) {
				rejectedOperations.incrementAndGet();
				throw new AssertionError("Invalid production drop log");
			}
			drops.add(drop);
		}

		@Override public JDBCDatabaseConnection getConnection() {
			rejectedOperations.incrementAndGet();
			throw new AssertionError("Drop-only fixture attempted JDBC access");
		}

		void requireNoUnexpectedOperations() {
			if (rejectedOperations.get() != 0)
				throw new AssertionError("Unexpected JDBC access or invalid drop log in offline fixture");
		}
	}

	World world() {
		return world;
	}

	/** Installs only the optional Slayer service used by NPC death integration tests. */
	void installMonsterSlayerTaskService(final MonsterSlayerTaskService service)
			throws ReflectiveOperationException {
		final Field field = World.class.getDeclaredField("monsterSlayerTaskService");
		field.setAccessible(true);
		field.set(world, service);
	}

	/** Installs validated Slayer definitions without starting a full world profile. */
	void installMonsterSlayerData(final MonsterSlayerData data)
			throws ReflectiveOperationException {
		final Field field = World.class.getDeclaredField("monsterSlayerData");
		field.setAccessible(true);
		field.set(world, data);
	}


	MutableGameClock clock() {
		return clock;
	}

	SeededGameRandom random() {
		return random;
	}

	/**
	 * Advances the current event scheduler by one whole configured game tick.
	 * The production handler's private all-event boundary and Server's private
	 * tick increment remain the only scheduler authorities exercised here.
	 */
	CombatTick advanceOneCombatTick() throws ReflectiveOperationException {
		ensureOpen();
		invokePrivate(server.getGameEventHandler(), "processEvents",
			new Class<?>[0]);
		server.getGameEventHandler().cleanupEvents();
		invokePrivate(server, "advanceTicks", new Class<?>[] {long.class},
			Long.valueOf(1L));
		clock.advanceMillis(server.getConfig().GAME_TICK);
		return CombatTick.of(server.getCurrentTick());
	}

	Player player(final String name, final int x, final int packedY) {
		return player(name, x, packedY, null);
	}

	Player player(final String name, final int x, final int packedY,
			final Consumer<Player> beforeLogin) {
		ensureOpen();
		openTile(x, packedY);
		final Player player = new Player(
			world, DataConversions.usernameToHash(name));
		player.setClientVersion(server.getConfig().CLIENT_VERSION);
		player.setClientLimitations(ClientLimitations.forVersion(
			server.getConfig().CLIENT_VERSION));
		player.setInitialLocation(Point.location(x, packedY));
		setCombatSkills(player, 40, 40);
		if (beforeLogin != null) {
			beforeLogin.accept(player);
		}
		world.getPlayers().add(player);
		player.updateRegion();
		player.setBusy(false);
		player.setLoggedIn(true);
		players.add(player);
		return player;
	}

	void logout(final Player player) {
		ensureOpen();
		for (GameTickEvent event : new ArrayList<GameTickEvent>(
				server.getGameEventHandler().getPlayerEvents(player))) {
			event.stop();
		}
		server.getGameEventHandler().cleanupEvents();
		player.remove();
		world.getPlayers().remove(player);
		world.removePlayer(player.getUsernameHash());
		player.setLoggedIn(false);
	}

	Npc npc(final int id, final int x, final int packedY) {
		ensureOpen();
		openTile(x, packedY);
		final Npc npc = new Npc(world, id, x, packedY, 5);
		world.registerNpc(npc);
		npcs.add(npc);
		return npc;
	}

	void equip(final Player player, final int itemId, final int amount)
			throws ReflectiveOperationException {
		final int slot = server.getEntityHandler().getItemDef(itemId).getWieldPosition();
		if (slot < 0 || slot >= Equipment.SLOT_COUNT) {
			throw new IllegalArgumentException("Item has no equipment slot: " + itemId);
		}
		final Field list = Equipment.class.getDeclaredField("list");
		list.setAccessible(true);
		final Item item = new Item(itemId, amount, false, 10_000_000L + itemId);
		item.setWielded(true);
		((Item[]) list.get(player.getCarriedItems().getEquipment()))[slot] = item;
	}

	void recordOutgoingPackets(final Player player)
			throws ReflectiveOperationException {
		final DefaultAttributeMap attributes = new DefaultAttributeMap();
		final Channel channel = (Channel) Proxy.newProxyInstance(
			Channel.class.getClassLoader(), new Class<?>[] {Channel.class},
			(proxy, method, arguments) -> {
				final String name = method.getName();
				if ("attr".equals(name)) {
					return attributes.attr((AttributeKey<?>) arguments[0]);
				}
				if ("isOpen".equals(name) || "isActive".equals(name)
						|| "isWritable".equals(name)) {
					return Boolean.TRUE;
				}
				if ("equals".equals(name)) {
					return Boolean.valueOf(arguments != null
						&& arguments.length == 1
						&& System.identityHashCode(proxy)
							== System.identityHashCode(arguments[0]));
				}
				if ("hashCode".equals(name)) {
					return Integer.valueOf(System.identityHashCode(proxy));
				}
				if ("toString".equals(name)) {
					return "combat-fixture-channel";
				}
				return null;
			});
		final Field channelField = Player.class.getDeclaredField("channel");
		channelField.setAccessible(true);
		channelField.set(player, channel);
	}

	@SuppressWarnings("unchecked")
	int countOutgoingPackets(final Player player, final OpcodeOut opcode)
			throws ReflectiveOperationException {
		final int numericOpcode = ActionSender.getGenerator(player)
			.fromOpcodeEnum(opcode, player).getOpcode();
		final Field packetsField = Player.class.getDeclaredField(
			"outgoingPackets");
		packetsField.setAccessible(true);
		int matches = 0;
		for (Packet packet : (List<Packet>) packetsField.get(player)) {
			if (packet.getID() == numericOpcode) {
				matches++;
			}
		}
		return matches;
	}

	static Object readPrivateField(final Object target, final String fieldName)
			throws ReflectiveOperationException {
		final Field field = target.getClass().getDeclaredField(fieldName);
		field.setAccessible(true);
		return field.get(target);
	}

	void openTile(final int x, final int packedY) {
		world.getTile(x, packedY).traversalMask = 0;
		world.getTile(x, packedY).projectileAllowed = true;
		world.getTile(x, packedY).originalProjectileAllowed = true;
	}

	void openRectangle(final int minX, final int maxX,
			final int minY, final int maxY) {
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				openTile(x, y);
			}
		}
	}

	void openCombatProjectileRectangle(final int minX, final int maxX,
			final int minY, final int maxY) {
		openRectangle(minX, maxX, minY, maxY);
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				world.getTile(x, y).removeTerrainCollision(
					CollisionFlag.FULL_BLOCK
						| CollisionFlag.WALL_NORTH
						| CollisionFlag.WALL_EAST
						| CollisionFlag.WALL_SOUTH
						| CollisionFlag.WALL_WEST);
				world.getTile(x, y).initializeTerrainCollision();
			}
		}
	}

	@SuppressWarnings("unchecked")
	void installPlugin(final Class<?> triggerType, final Object plugin)
			throws ReflectiveOperationException {
		ensureOpen();
		final PluginHandler handler = server.getPluginHandler();
		final Field reloading = PluginHandler.class.getDeclaredField("reloading");
		reloading.setAccessible(true);
		reloading.setBoolean(handler, false);

		final Field instances = PluginHandler.class.getDeclaredField(
			"triggerTypeToInstance");
		instances.setAccessible(true);
		((Multimap<Class<?>, Object>) instances.get(handler)).put(triggerType, plugin);

		ensurePluginExecutor(handler);
	}

	void installDefaultPlugin(final Object plugin)
			throws ReflectiveOperationException {
		ensureOpen();
		final PluginHandler handler = server.getPluginHandler();
		final Field reloading = PluginHandler.class.getDeclaredField("reloading");
		reloading.setAccessible(true);
		reloading.setBoolean(handler, false);
		final Field defaultHandler = PluginHandler.class.getDeclaredField(
			"defaultHandler");
		defaultHandler.setAccessible(true);
		defaultHandler.set(handler, plugin);
		ensurePluginExecutor(handler);
	}

	/** Allows multiple suspended plugin tasks when a test exercises shared scenery. */
	void allowTwoActivePlugins() {
		pluginExecutor.setMaximumPoolSize(2);
		pluginExecutor.setCorePoolSize(2);
	}

	private void ensurePluginExecutor(final PluginHandler handler)
			throws ReflectiveOperationException {
		if (pluginExecutor != null) return;
		pluginExecutor = (ThreadPoolExecutor) Executors.newFixedThreadPool(1);
		final Field executor = PluginHandler.class.getDeclaredField("executor");
		executor.setAccessible(true);
		executor.set(handler, pluginExecutor);
	}

	GameTickEvent findEvent(final String descriptor) {
		GameTickEvent found = null;
		for (GameTickEvent event : server.getGameEventHandler().getEvents()) {
			if (descriptor.equals(event.getDescriptor())) found = event;
		}
		return found;
	}

	static Object invokePrivate(final Object target, final String methodName,
			final Class<?>[] parameterTypes, final Object... arguments)
			throws ReflectiveOperationException {
		final Method method = target.getClass().getDeclaredMethod(
			methodName, parameterTypes);
		method.setAccessible(true);
		return method.invoke(target, arguments);
	}

	private static void setCombatSkills(final Player player,
			final int combatLevel, final int hits) {
		player.getSkills().setTemporaryLevelAndMaxStat(
			Skill.MELEE.id(), combatLevel, combatLevel, false);
		player.getSkills().setTemporaryLevelAndMaxStat(
			Skill.RANGED.id(), combatLevel, combatLevel, false);
		player.getSkills().setTemporaryLevelAndMaxStat(
			Skill.MAGIC.id(), combatLevel, combatLevel, false);
		player.getSkills().setTemporaryLevelAndMaxStat(
			Skill.HITS.id(), hits, hits, false);
	}

	private void ensureOpen() {
		if (closed) {
			throw new IllegalStateException("Combat harness is closed");
		}
	}

	@Override
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		try {
			if (recordingDropDatabase != null) {
				final Field field = Server.class.getDeclaredField("sqlLoggingThreadPool");
				field.setAccessible(true);
				final ExecutorService logging = (ExecutorService) field.get(server);
				logging.shutdown();
				if (!logging.awaitTermination(10, TimeUnit.SECONDS)) {
					logging.shutdownNow();
					throw new IllegalStateException("Offline drop logging did not finish");
				}
				recordingDropDatabase.requireNoUnexpectedOperations();
			}
		} catch (InterruptedException failure) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while finishing offline drop logging", failure);
		} catch (ReflectiveOperationException failure) {
			throw new IllegalStateException("Unable to finish test-only drop logger", failure);
		} finally {
			for (GameTickEvent event : server.getGameEventHandler().getEvents()) {
				event.stop();
			}
			server.getGameEventHandler().cleanupEvents();
			world.getPlayers().clear();
			world.getNpcs().clear();
			world.getNpcDrops().unload();
			server.getEntityHandler().unload();
			shutdown(pluginExecutor);
			shutdownServerExecutor("sqlLoggingThreadPool");
			shutdownServerExecutor("sqlThreadPool");
			shutdownServerExecutor("onlineMonitorThreadPool");
			Server.serversList.remove(server.getName(), server);
		}
	}

	private void shutdownServerExecutor(final String fieldName) {
		try {
			final Field field = Server.class.getDeclaredField(fieldName);
			field.setAccessible(true);
			shutdown((ExecutorService) field.get(server));
		} catch (ReflectiveOperationException failure) {
			throw new IllegalStateException(
				"Unable to close test-only Server executor " + fieldName, failure);
		}
	}

	private static void shutdown(final ExecutorService executor) {
		if (executor != null) {
			executor.shutdownNow();
		}
	}
}
