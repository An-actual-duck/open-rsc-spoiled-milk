package orsc;

import com.openrsc.client.entityhandling.instances.ChargeSummary;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ClericSpellDef;
import com.openrsc.client.entityhandling.defs.ClericEffectRankDef;
import com.openrsc.client.entityhandling.defs.SpriteDef;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.instances.Item;
import com.openrsc.client.model.Sprite;
import com.openrsc.interfaces.misc.HiscoreData;
import orsc.buffers.RSBufferUtils;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.MessageType;
import orsc.enumerations.ORSCharacterDirection;
import orsc.graphics.gui.KillAnnouncer;
import orsc.graphics.gui.SocialLists;
import orsc.graphics.three.RSModel;
import orsc.graphics.three.World;
import orsc.graphics.three.Renderer3DWorldChunkFrame;
import orsc.graphics.three.Renderer3DSettings;
import orsc.multiclient.ClientPort;
import orsc.net.Network_Socket;
import orsc.net.Opcodes;
import orsc.util.FastMath;
import orsc.util.GenUtil;
import orsc.util.StringUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import static orsc.Config.isAndroid;

public class PacketHandler {
	private static final int CUSTOM_MOB_COORD_OFFSET_BITS = 8;
	private static final int CUSTOM_MOB_COORD_OFFSET_SIGN = 1 << (CUSTOM_MOB_COORD_OFFSET_BITS - 1);
	private static final int CUSTOM_MOB_COORD_OFFSET_WRAP = 1 << CUSTOM_MOB_COORD_OFFSET_BITS;
	private static final int PLAYER_COORD_ADD_ENTRY_BITS = 11 + CUSTOM_MOB_COORD_OFFSET_BITS + CUSTOM_MOB_COORD_OFFSET_BITS + 4;
	private static final int NPC_COORD_ADD_ENTRY_BITS = NpcSpawnRecord.BITS;
	private static final int AUTHENTIC_LOCAL_MOB_COUNT_BITS = 8;
	private static final int CUSTOM_LOCAL_MOB_COUNT_BITS = 16;
	private static final int INCOMING_PACKET_BUFFER_INITIAL_SIZE = 30000;
	private static final int SCENE_BASELINE_PRESENTATION_HEADER_BYTES = 22;
	private static final int SCENE_BASELINE_PAGE_HEADER_BYTES = 7;
	private static final int SCENE_BASELINE_PAGE_SIZE = 64;
	private static final int SCENE_BASELINE_PRESENTATION_PAGE_SIZE = 512;
	private static final int SCENE_BASELINE_SECTOR_SIZE = 48;
	private static final boolean PERSISTENT_MOVEMENT_PREVIEW =
		BrowserWorldStreaming.allowsSurfaceFeatures()
			&& Boolean.getBoolean("spoiledmilk.persistentMovementPreview");
	private static final boolean SURFACE_SCENERY_CELLS = PERSISTENT_MOVEMENT_PREVIEW
		&& Boolean.getBoolean("spoiledmilk.persistentSurfaceCollision")
		&& Boolean.getBoolean("spoiledmilk.surfaceSceneryCells");
	private final SurfaceSceneryCells surfaceScenery = SURFACE_SCENERY_CELLS ? new SurfaceSceneryCells() : null;
	private int pendingLiveSurfaceContext, pendingSurfaceRolls, verifiedLiveSurfaceContext;
	private int preparedSurfaceAddPacketsChecked;
	private final int[] preparedSurfaceAddsWork = mudclient.PREPARED_SURFACE_ADDS ? new int[6] : null;
	private PredictedTerrainDecode pendingPredictedTerrainDecode;
	private SurfaceHandoffPackets surfaceHandoffPackets;
	private final long[] surfaceRollTiming = PERSISTENT_MOVEMENT_PREVIEW
		&& Boolean.getBoolean("spoiledmilk.browserPresentationOnly")
		&& Boolean.getBoolean("spoiledmilk.browserPresentationRollTimings") ? new long[32 * 3] : null;
	private volatile int surfaceRollTimingWords;
	private final long[] surfaceRollPacketTiming = surfaceRollTiming != null
		&& Boolean.getBoolean("spoiledmilk.browserPresentationRollPacketTimings") ? new long[32 * (2 + 32 * 3)] : null;
	private volatile int surfaceRollPacketTimingWords;
	private static final int SURFACE_REGION_TIMING_WORDS = 10;
	private final long[] surfaceRollRegionTiming = surfaceRollPacketTiming != null ? new long[32 * SURFACE_REGION_TIMING_WORDS] : null;
	private volatile int surfaceRollRegionTimingWords;

	int getVerifiedLiveSurfaceContext() { return verifiedLiveSurfaceContext; }

	public long[] getSurfaceRollTiming() {
		return surfaceRollTiming == null ? new long[0] : Arrays.copyOf(surfaceRollTiming, surfaceRollTimingWords);
	}

	public long[] getSurfaceRollPacketTiming() {
		return surfaceRollPacketTiming == null ? new long[0] : Arrays.copyOf(surfaceRollPacketTiming, surfaceRollPacketTimingWords);
	}

	public long[] getSurfaceRollRegionTiming() {
		return surfaceRollRegionTiming == null ? new long[0] : Arrays.copyOf(surfaceRollRegionTiming, surfaceRollRegionTimingWords);
	}

	public int[] getPreparedSurfaceAddsWork() {
		return preparedSurfaceAddsWork == null ? new int[0] : preparedSurfaceAddsWork.clone();
	}

	void recordSurfaceRollRegion(long total, long retirement, long terrain, long staticRebase, long materialize,
		long groundItems, long actors, long finalizeRegion, long baseline) {
		int at = surfaceRollRegionTimingWords;
		if (surfaceRollRegionTiming == null || at >= surfaceRollRegionTiming.length
			|| packetsIncoming != surfaceHandoffReplay || pendingLiveSurfaceContext <= 0) return;
		surfaceRollRegionTiming[at] = pendingLiveSurfaceContext;
		surfaceRollRegionTiming[at + 1] = total;
		surfaceRollRegionTiming[at + 2] = retirement;
		surfaceRollRegionTiming[at + 3] = terrain;
		surfaceRollRegionTiming[at + 4] = staticRebase;
		surfaceRollRegionTiming[at + 5] = materialize;
		surfaceRollRegionTiming[at + 6] = groundItems;
		surfaceRollRegionTiming[at + 7] = actors;
		surfaceRollRegionTiming[at + 8] = finalizeRegion;
		surfaceRollRegionTiming[at + 9] = baseline;
	}

	private RSBuffer_Bits packetsIncoming = new RSBuffer_Bits(INCOMING_PACKET_BUFFER_INITIAL_SIZE);
	private RSBuffer_Bits surfaceHandoffReplay;
	private Network_Socket clientStream;
	private mudclient mc;
	private boolean browserStagedPacket;
	private final SceneBaselineState sceneBaselineState = new SceneBaselineState();
	private final BrowserBaselineObjectReuse browserBaselineReuse = new BrowserBaselineObjectReuse();
    public static boolean isBrowserBaselineReuseEnabled() { return BrowserBaselineObjectReuse.isEnabled(); }
    public long[] getBrowserBaselineReuseWork() { return new long[]{1,BrowserBaselineObjectReuse.isEnabled()?1:0,browserBaselineReuse.reused,browserBaselineReuse.cloned,browserBaselineReuse.refused,browserBaselineReuse.resets,browserBaselineReuse.peakBytes,browserBaselineReuse.admitted,browserBaselineReuse.retainedBytes(),browserBaselineReuse.retainedTemplates()}; }
    public long getWholeZoneObjectAuthorityRevision(){return sceneBaselineState.wholeZoneAuthorityRevision();}
    public boolean isWholeZoneObjectPositionAuthoritative(int x,int y){return sceneBaselineState.wholeZoneObjectPositionAuthoritative(x,y);}
    public boolean isWholeZoneObjectCellAuthoritative(int tileX,int tileY,int size){return sceneBaselineState.wholeZoneObjectCellAuthoritative(tileX,tileY,size);}
	private final MovementSnapshotDiagnostics movementSnapshotDiagnostics = new MovementSnapshotDiagnostics();
	private final MovementSnapshotStage movementSnapshotStage = new MovementSnapshotStage();
	private final PersistentMovementReceipt persistentMovement = new PersistentMovementReceipt();
	private int persistentMovementApplied;
	private int persistentMovementOutsideCoverage;

	public int[] getPersistentMovementReceipt() {
		return new int[]{persistentMovement.generation(), persistentMovementApplied, persistentMovementOutsideCoverage,
			layeredSceneContextState.getSequence()};
	}
	public int getPersistentMovementGeneration() {
		return persistentMovement.generation();
	}
	final LowerView lowerView;
	orsc.graphics.three.LowerScenery lowerScenery() { return lowerView.scenery(layeredSceneContextState); }
	int prepareLowerView() { return lowerView.prepare(layeredSceneContextState); }
	private final LayeredSceneContextState layeredSceneContextState =
		new LayeredSceneContextState();
	private final LayeredSceneActivationState layeredSceneActivationState =
		new LayeredSceneActivationState();
	private final NativeLayeredTerrainResidentCache
		nativeLayeredTerrainResidentCache =
			newTerrainResidentCache();

	private static NativeLayeredTerrainResidentCache newTerrainResidentCache() {
		return NativeLayeredTerrainSnapshot.EXPANDED_SURFACE_DRAW_BORDER
			? new NativeLayeredTerrainResidentCache(128) : new NativeLayeredTerrainResidentCache();
	}
	private final NativeLayeredTerrainStageAssembler
		layeredTerrainStageAssembler =
			new NativeLayeredTerrainStageAssembler();
	private final NativeLayeredTerrainRecoveryState nativeTerrainRecovery =
		new NativeLayeredTerrainRecoveryState();
	private int quarantinedSceneDeltaCount;
	private int appliedSceneBaselineKey = 0;
	private int appliedScenePresentationKey = 0;
	private int layeredTerrainReadySequence = 0;
	private int layeredTerrainReadyReceipts = 0;
	private int layeredTerrainStageSequence = 0;
	private int layeredTerrainStageReceipts = 0;
	private int layeredTerrainStageCenterX = 0;
	private int layeredTerrainStageCenterY = 0;
	private Future<World.NativeLayeredTerrainPrebuildResult>
		pendingLayeredTerrainPrebuild;
	private Future<World.NativeLayeredTerrainHaloPrebuildResult>
		pendingLayeredTerrainHaloPrebuild;
	private NativeLayeredTerrainSnapshot pendingLayeredTerrainStage;
	private int pendingLayeredTerrainStageProtocol;
	private int pendingLayeredTerrainStageSequence;
	private int pendingLayeredTerrainContextSequence;
	private String pendingLayeredTerrainWorldSpace;
	private int pendingLayeredTerrainLogicalLevel;
	private long pendingLayeredTerrainDecodeNanos;
	private long pendingLayeredTerrainQueuedNanos;
	private int surfaceTravelContext;
	private boolean awaitingCompleteSurfaceTravelHalo;
	private World.NativeLayeredTerrainHaloPrebuildResult
		readyPredictedLayeredTerrainHalo;
	private NativeLayeredTerrainSnapshot readyPredictedLayeredTerrainStage;
	private static final boolean PREPARED_SURFACE_RECEIPT = Boolean.getBoolean("spoiledmilk.browserPreparedSurfaceReceipt");
	private NativeLayeredTerrainPacketDecoder.PreparedSurfaceReceipt preparedSurfaceReceipt;
	private int preparedSurfaceReceiptAttempts, preparedSurfaceReceiptsAccepted;
	private NativeLayeredTerrainSnapshot predictedSceneryTerrain;
	private NativeLayeredTerrainSnapshot
		readyPredictedLayeredTerrainStructureStage;
	private long readyPredictionDecodeNanos;
	private long readyPredictionBuildNanos;
	private long readyPredictionQueueLatencyNanos;
	private boolean readyPredictionProductCacheHit = true;
	private int readyPredictionTriangleCount;
	private int readyPredictionReusedCells;
	private int readyPredictionBuiltCells;

	public String getSceneBaselineDebugSummary() {
		return sceneBaselineState.summary();
	}

	public String[] getSceneBaselineDebugSummaryLines() {
		return sceneBaselineState.summaryLines(mc);
	}

	public String getMovementSnapshotDebugSummaryLine() {
		return movementSnapshotDiagnostics.summaryLines()[0];
	}

	public String[] getMovementSnapshotDebugSummaryLines() {
		return movementSnapshotDiagnostics.summaryLines();
	}

	public String getLayeredSceneContextDebugSummary() {
		return layeredSceneContextState.summary()
			+ " residentSectors="
			+ nativeLayeredTerrainResidentCache.size()
			+ " lastPayloads="
			+ nativeLayeredTerrainResidentCache.getLastPayloads()
			+ " lastReferences="
			+ nativeLayeredTerrainResidentCache.getLastReferences();
	}

	public String getLayeredTerrainDeliveryDebugSummaryLine() {
		String summary = layeredSceneContextState.terrainDeliverySummary(
			nativeLayeredTerrainResidentCache.size(),
			nativeLayeredTerrainResidentCache.getLastPayloads(),
			nativeLayeredTerrainResidentCache.getLastReferences());
		if (layeredTerrainReadySequence > 0) {
			summary += " | ack "
				+ layeredTerrainReadySequence + "/"
				+ layeredTerrainReadyReceipts;
		}
		if (layeredTerrainStageSequence > 0) {
			summary += " | stage "
				+ layeredTerrainStageSequence + "/"
				+ layeredTerrainStageReceipts
				+ "@" + layeredTerrainStageCenterX
				+ "," + layeredTerrainStageCenterY;
			if (pendingLayeredTerrainPrebuild != null
				|| pendingLayeredTerrainHaloPrebuild != null) {
				boolean prepared =
					pendingLayeredTerrainPrebuild != null
						? pendingLayeredTerrainPrebuild.isDone()
						: pendingLayeredTerrainHaloPrebuild.isDone();
				summary += pendingLayeredTerrainStageProtocol == 2
					? prepared ? " halo-ready" : " halo-building"
					: pendingLayeredTerrainStageProtocol == 3
						? prepared
							? " structure-ready"
							: " structure-building"
					: prepared ? " prepared" : " preparing";
			}
		}
		if (layeredSceneActivationState.hasStarted()) {
			summary += " | " + layeredSceneActivationState.summary();
		}
		if (mc != null && mc.getWorld() != null) {
			summary += " | "
				+ mc.getWorld().getNativeLayeredTerrainHaloDebugSummary();
		}
		return summary;
	}

	public boolean hasLayeredSceneContext() {
		return layeredSceneContextState.hasContext();
	}

	public int getLogicalWorldX(int compatibilityX) {
		return compatibilityX;
	}

	public int getLogicalPlayerX(int compatibilityX) {
		if (persistentMovement.generation() != 0) {
			return mc.getMidRegionBaseX() + mc.getLocalPlayerX();
		}
		return layeredSceneContextState.hasContext()
			? layeredSceneContextState.getLogicalX() : compatibilityX;
	}

	public int getLogicalPlayerY(int compatibilityX, int compatibilityY) {
		if (persistentMovement.generation() != 0) {
			return mc.getMidRegionBaseZ() + mc.getLocalPlayerZ();
		}
		return layeredSceneContextState.hasContext()
			? layeredSceneContextState.getLogicalY()
			: getLogicalWorldY(compatibilityX, compatibilityY);
	}

	public int getLogicalWorldY(int compatibilityX, int compatibilityY) {
		if (layeredSceneContextState.hasContext()) {
			return layeredSceneContextState.logicalYForCompatibilityPosition(
				compatibilityX, compatibilityY);
		}
		return Math.floorMod(
			compatibilityY, LayeredSceneContextState.LEVEL_STRIDE);
	}

	public int getLogicalWorldLevel(int compatibilityY) {
		if (layeredSceneContextState.hasContext()) {
			return layeredSceneContextState.getLogicalLevel();
		}
		switch (Math.floorDiv(
			compatibilityY, LayeredSceneContextState.LEVEL_STRIDE)) {
			case 0:
				return 0;
			case 1:
				return 1;
			case 2:
				return 2;
			case 3:
				return -1;
			default:
				return 0;
		}
	}

	public int getPlayerWildernessDepth(
		int compatibilityX, int compatibilityY) {
		return LayeredSceneContextState.wildernessDepthAtLogical(
			getLogicalPlayerX(compatibilityX),
			getLogicalPlayerY(compatibilityX, compatibilityY));
	}

	public int getWorldWildernessDepth(
		int compatibilityX, int compatibilityY) {
		return LayeredSceneContextState.wildernessDepthAtLogical(
			getLogicalWorldX(compatibilityX),
			getLogicalWorldY(compatibilityX, compatibilityY));
	}

	public String getLogicalWorldSpace() {
		return layeredSceneContextState.hasContext()
			? layeredSceneContextState.getWorldSpace() : "global";
	}

	public void resetLayeredSceneProtocolState() {
		surfaceHandoffPackets = null;
		surfaceRollTimingWords = 0;
		cancelPredictedTerrainDecode();
		pendingLiveSurfaceContext = verifiedLiveSurfaceContext = 0;
		if (pendingLayeredTerrainPrebuild != null) {
			pendingLayeredTerrainPrebuild.cancel(true);
		}
		if (pendingLayeredTerrainHaloPrebuild != null) {
			pendingLayeredTerrainHaloPrebuild.cancel(true);
		}
		lowerView.reset();
		layeredSceneContextState.reset();
		nativeTerrainRecovery.reset();
		quarantinedSceneDeltaCount = 0;
		layeredSceneActivationState.reset();
		if (mc != null) {
			mc.clearBrowserFloorScenery();
			mc.resetLayeredSceneActivationPresentation();
			mc.resetDetachedSceneryReuse();
			mc.clearStaticScenePresentation();
			if (mudclient.SURFACE_SCENERY_DRAW) mc.clearSurfaceSceneryDraw();
			if (mc.getWorld() != null) {
				mc.getWorld().clearSurfaceCollision();
				if (mudclient.LIVE_SURFACE_HANDOFF) mc.getWorld().invalidateIncomingSurfaceDraws();
			}
		}
		nativeLayeredTerrainResidentCache.clear();
		layeredTerrainStageAssembler.reset();
		sceneBaselineState.resetForScopeChange("none");
        browserBaselineReuse.clear();
        if(mc!=null)mc.clearBrowserPresentationCloneCache();
		movementSnapshotStage.reset();
		persistentMovement.reset();
		if (surfaceScenery != null) surfaceScenery.reset();
		persistentMovementApplied = persistentMovementOutsideCoverage = 0;
		appliedSceneBaselineKey = 0;
		appliedScenePresentationKey = 0;
		layeredTerrainReadySequence = 0;
		layeredTerrainReadyReceipts = 0;
		layeredTerrainStageSequence = 0;
		layeredTerrainStageReceipts = 0;
		layeredTerrainStageCenterX = 0;
		layeredTerrainStageCenterY = 0;
		clearPendingLayeredTerrainPrebuild();
		clearReadyPredictedLayeredTerrainHalo();
	}

	private void clearPendingLayeredTerrainPrebuild() {
		pendingLayeredTerrainPrebuild = null;
		pendingLayeredTerrainHaloPrebuild = null;
		pendingLayeredTerrainStage = null;
		pendingLayeredTerrainStageProtocol = 0;
		pendingLayeredTerrainStageSequence = 0;
		pendingLayeredTerrainContextSequence = 0;
		pendingLayeredTerrainWorldSpace = null;
		pendingLayeredTerrainLogicalLevel = 0;
		pendingLayeredTerrainDecodeNanos = 0L;
		pendingLayeredTerrainQueuedNanos = 0L;
		surfaceTravelContext = 0;
		awaitingCompleteSurfaceTravelHalo = false;
	}

	private void cancelPendingLayeredTerrainPrebuild() {
		cancelPredictedTerrainDecode();
		if (mudclient.LIVE_SURFACE_HANDOFF && mc.getWorld() != null) mc.getWorld().invalidateIncomingSurfaceDraws();
		if (pendingLayeredTerrainPrebuild != null) {
			pendingLayeredTerrainPrebuild.cancel(true);
		}
		if (pendingLayeredTerrainHaloPrebuild != null) {
			pendingLayeredTerrainHaloPrebuild.cancel(true);
		}
		clearPendingLayeredTerrainPrebuild();
	}

	List<Renderer3DWorldChunkFrame.ChunkMesh> getPreparedTerrainMeshes(boolean includeCenter) {
		return mc.getWorld().getPreparedTerrainMeshes(
			readyPredictedLayeredTerrainStructureStage == null ? null : readyPredictedLayeredTerrainHalo,
			includeCenter);
	}

	List<Renderer3DWorldChunkFrame.ChunkMesh> getPreparedFixedSurfaceDraw() {
		World world = mc.getWorld();
		if (world == null) return java.util.Collections.emptyList();
		return readyPredictedLayeredTerrainStructureStage == null ? world.getIncomingSurfaceDraws()
			: world.getPreparedFixedSurfaceDraw(readyPredictedLayeredTerrainHalo);
	}

	private void clearReadyPredictedLayeredTerrainHalo() {
		clearReadyPredictedLayeredTerrainHalo(false);
	}

	private void clearReadyPredictedLayeredTerrainHalo(boolean sceneryAuthorized) {
		predictedSceneryTerrain = null;
		if (!sceneryAuthorized && mudclient.PREDICTED_SCENERY_PREVIEW && mc != null) mc.clearPredictedScenery();
		readyPredictedLayeredTerrainHalo = null;
		readyPredictedLayeredTerrainStage = null;
		preparedSurfaceReceipt = null;
		readyPredictedLayeredTerrainStructureStage = null;
		readyPredictionDecodeNanos = 0L;
		readyPredictionBuildNanos = 0L;
		readyPredictionQueueLatencyNanos = 0L;
		readyPredictionProductCacheHit = true;
		readyPredictionTriangleCount = 0;
		readyPredictionReusedCells = 0;
		readyPredictionBuiltCells = 0;
	}

	private static final int SHORTBOW_ARROW = EntityHandler.PROJECTILE_TYPES.SHORTBOW_ARROW.id();

	private SpriteDef getProjectileDefForUpdate(int sprite, String targetType, int targetServerIndex, int shooterServerIndex) {
		if (sprite < 0 || sprite >= EntityHandler.projectiles.size()) {
			return null;
		}

		return EntityHandler.projectiles.get(sprite);
	}

	private void logThrownAmmoAmount(String source, int slot, int itemId, boolean noted, int amount) {
	}

	private int readCustomMobCoordOffset() {
		int offset = packetsIncoming.getBitMask(CUSTOM_MOB_COORD_OFFSET_BITS);
		if (offset >= CUSTOM_MOB_COORD_OFFSET_SIGN) {
			offset -= CUSTOM_MOB_COORD_OFFSET_WRAP;
		}
		return offset;
	}

	private int readLocalMobCount() {
		return packetsIncoming.getBitMask(
			Config.CLIENT_VERSION > 10000 ? CUSTOM_LOCAL_MOB_COUNT_BITS : AUTHENTIC_LOCAL_MOB_COUNT_BITS);
	}

	private int readSignedShort() {
		int value = packetsIncoming.getShort();
		return value > Short.MAX_VALUE ? value - 0x10000 : value;
	}

	private static final Map<Integer, String> incomingOpcodeMap = new HashMap<Integer, String>() {{
		put(4, "CLOSE_CONNECTION_NOTIFY");
		put(5, "QUEST_STATUS");
		put(6, "UPDATE_STAKED_ITEMS_OPPONENT");
		put(15, "UPDATE_TRADE_ACCEPTANCE");
		put(20, "SHOW_CONFIRM_TRADE");
		put(25, "FLOOR_SET");
		put(30, "SYNC_DUEL_SETTINGS");
		put(33, "UPDATE_XP");
		put(36, "DISPLAY_TELEPORT_TELEGRAB_BUBBLE");
		put(42, "OPEN_BANK");
		put(48, "SCENERY_HANDLER");
		put(51, "PRIVACY_SETTINGS");
		put(52, "UPDATE_SYSTEM_UPDATE_TIMER");
		put(53, "SET_INVENTORY");
		put(59, "SHOW_APPEARANCE_CHANGE");
		put(79, "NPC_COORDS");
		put(83, "DISPLAY_DEATH_SCREEN");
		put(84, "WAKE_UP");
		put(87, "SEND_PM");
		put(89, "SHOW_DIALOGUE_SERVER_MESSAGE_NOT_TOP");
		put(90, "SET_INVENTORY_SLOT");
		put(91, "BOUNDARY_HANDLER");
		put(92, "INITIATE_TRADE");
		put(97, "UPDATE_ITEMS_TRADED_TO_YOU");
		put(99, "GROUNDITEM_HANDLER");
		put(101, "SHOW_SHOP");
		put(104, "UPDATE_NPC");
		put(109, "SET_IGNORE");
		put(111, "COMPLETED_TUTORIAL");
		put(114, "SET_FATIGUE");
		put(117, "FALL_ASLEEP");
		put(120, "RECEIVE_PM");
		put(123, "REMOVE_INVENTORY_SLOT");
		put(128, "CONCLUDE_TRADE");
		put(131, "SEND_MESSAGE");
		put(137, "EXIT_SHOP");
		put(141, "MOVEMENT_UPDATE");
		put(142, "WORLD_TIME");
		put(149, "UPDATE_FRIEND");
		put(153, "SET_EQUIP_STATS");
		put(156, "SET_STATS");
		put(159, "UPDATE_STAT");
		put(160, "SET_INVENTORY_CAPACITY");
        put(161, "PLAYER_MOVEMENT_RATE");
		put(162, "UPDATE_TRADE_RECIPIENT_ACCEPTANCE");
		put(165, "CLOSE_CONNECTION");
		put(172, "SHOW_CONFIRM_DUEL");
		put(176, "SHOW_DIALOGUE_DUEL");
		put(182, "SHOW_WELCOME");
		put(183, "DENY_LOGOUT");
		put(191, "PLAYER_COORDS");
		put(194, "INCORRECT_SLEEPWORD");
		put(203, "CLOSE_BANK");
		put(204, "PLAY_SOUND");
		put(206, "SET_PRAYERS");
		put(210, "UPDATE_DUEL_ACCEPTANCE");
		put(211, "UPDATE_ENTITIES");
		put(213, "NO_OP_WHILE_WAITING_FOR_NEW_APPEARANCE");
		put(222, "SHOW_DIALOGUE_SERVER_MESSAGE_TOP");
		put(225, "CANCEL_DUEL_DIALOGUE");
		put(234, "UPDATE_PLAYERS");
		put(237, "UPDATE_IGNORE_BECAUSE_OF_NAME_CHANGE");
		put(240, "GAME_SETTINGS");
		put(244, "SET_FATIGUE_SLEEPING");
		put(245, "SHOW_DIALOGUE_MENU");
		put(249, "UPDATE_BANK_ITEMS_DISPLAY");
		put(252, "DISABLE_OPTION_MENU");
		put(253, "UPDATE_DUEL_OPPONENT_ACCEPTANCE");

		// CUSTOM
		put(19, "SEND_SERVER_CONFIGS");
		put(34, "FREEZE_EXPERIENCE_TOGGLE");
		put(113, "SEND_IRONMAN");
		put(115, "SEND_ON_BLACK_HOLE");
		put(129, "COMBAT_STYLE_CHANGED");
		put(135, "BANK_PIN_INTERFACE");
		put(136, "ONLINE_LIST");
		put(138, "PRODUCTION_INTERFACE");
		put(143, "SCENE_BASELINE");
		put(144, "SHOW_POINTS_TO_GP");
		put(146, "MOVEMENT_SNAPSHOT");
		put(147, "SEND_KILLS2");
		put(148, "SET_OPENPK_POINTS");
		put(150, "UPDATE_PRESET");
		put(151, "WORLD_EDITOR");
		put(152, "ACTIVE_POTION_EFFECTS");
		put(154, "LAYERED_TERRAIN_STAGE");
		put(163, "PREDICTED_SCENERY_CELL");
		put(164, "SURFACE_SCENERY_CELL");
		put(169, "LOWER_VIEW");
		put(155, "SEND_HISCORES");
		put(157, "LAYERED_SCENE_CONTEXT");
		put(167, "QUEST_COMPLETION_PRESENTATION");
		put(168, "DEATH_ITEMS_PREVIEW");
		put(250, "UPDATE_UNLOCKED_APPEARANCES");
		put(254, "UPDATE_EQUIPMENT");
		put(255, "UPDATE_EQUIPMENT_SLOT");
	}};


	public PacketHandler(mudclient mc) {
		lowerView = new LowerView(mc);
		this.mc = mc;
	}

	public Network_Socket getClientStream() {
		return clientStream;
	}

	public void setClientStream(Network_Socket clientStream) {
		this.clientStream = clientStream;
	}

	public void startThread(int andStart, Runnable proc) {
		try {

			Thread var3 = new Thread(proc);
			if (andStart == 1) {
				var3.setDaemon(true);
				var3.start();
			}
		} catch (RuntimeException var4) {
			throw GenUtil.makeThrowable(var4, "e.S(" + andStart + ',' + (proc != null ? "{...}" : "null") + ')');
		}
	}

	public final Socket openSocket(int port, String host) throws IOException {
		Socket s = new Socket(InetAddress.getByName(host), port);
		//s.setSendBufferSize(25000);
		//s.setReceiveBufferSize(25000);
		s.setSoTimeout(30000);
		s.setTcpNoDelay(true);
		return s;
	}

	public RSBuffer_Bits getPacketsIncoming() {
		return packetsIncoming;
	}

	public final void handlePacket(int opcode, int length) {
		if (length < 0) {
			throw new IllegalArgumentException("Incoming packet length is negative");
		}
		if (length <= 0) {
			return;
		}
		if (mudclient.LIVE_SURFACE_HANDOFF && !browserStagedPacket && receiveSurfaceHandoffPacket(opcode, length)) return;
		dispatchPacket(opcode, length);
	}

	private void dispatchPacket(int opcode, int length) {
		long packetStartedNanos = BoundaryLoadingDiagnostics.now();
		try {
			handlePacket1(opcode, length);
		} finally {
			BoundaryLoadingDiagnostics.recordPacket(
				opcode,
				length,
				packetStartedNanos,
				packetStartedNanos == 0L
					? 0L : System.nanoTime() - packetStartedNanos);
		}
	}

	void handleBrowserStagedScenePacket(int opcode,int length) {
		if(mc.browserStagedLoginSession()==null||!mc.browserStagedLoginSession().active()
			||opcode!=157&&opcode!=143&&opcode!=154&&opcode!=240)throw new IllegalStateException("Unexpected pending preparation packet");
		browserStagedPacket=true;
		try{handlePacket(opcode,length);}finally{browserStagedPacket=false;}
	}
	boolean isReceivingSurfaceHandoff() { return surfaceHandoffPackets != null; }

	public int[] getPreparedSurfaceReceiptWork() {
		return new int[]{preparedSurfaceReceiptAttempts, preparedSurfaceReceiptsAccepted};
	}

	private boolean receiveSurfaceHandoffPacket(int opcode, int length) {
		if (surfaceHandoffPackets == null) {
			if (opcode != 157 || !isPreparedSurfaceHandoffContext(length)) return false;
			surfaceHandoffPackets = new SurfaceHandoffPackets();
		}
		SurfaceHandoffPackets pending = surfaceHandoffPackets;
		pending.packets.add(Arrays.copyOf(packetsIncoming.dataBuffer, length));
		pending.bytes += length;
		byte[] bytes = packetsIncoming.dataBuffer;
		boolean fence = opcode == 143 && length >= 14 && (bytes[1] & 255) == SceneBaselineState.ATOMIC_FENCE_PROTOCOL_VERSION;
		if (fence || pending.packets.size() >= 32 || pending.bytes >= 256 * 1024) {
			publishSurfaceHandoffPackets();
		}
		return true;
	}

	void pollSurfaceHandoffPackets() {
		if (surfaceHandoffPackets != null
			&& System.nanoTime() - surfaceHandoffPackets.receivedAt >= 1_000_000_000L) {
			publishSurfaceHandoffPackets();
		}
	}

	private void publishSurfaceHandoffPackets() {
		SurfaceHandoffPackets pending = surfaceHandoffPackets;
		surfaceHandoffPackets = null;
		int previousContext = verifiedLiveSurfaceContext;
		int timingOffset = surfaceRollTiming == null ? -1 : surfaceRollTimingWords;
		boolean capture = timingOffset >= 0 && timingOffset < surfaceRollTiming.length;
		long startedAt = capture ? System.currentTimeMillis() : 0;
		int packetTimingStart = surfaceRollPacketTimingWords;
		int packetTimingAt = packetTimingStart + 2;
		boolean capturePackets = capture && surfaceRollPacketTiming != null
			&& packetTimingAt + pending.packets.size() * 3 <= surfaceRollPacketTiming.length;
		int regionTimingAt = surfaceRollRegionTimingWords;
		boolean captureRegion = capturePackets && regionTimingAt < surfaceRollRegionTiming.length;
		if (captureRegion) surfaceRollRegionTiming[regionTimingAt] = 0;
		// A receive may have left an incomplete wire packet in the socket parser's buffer.
		RSBuffer_Bits wire = packetsIncoming;
		if (surfaceHandoffReplay == null) surfaceHandoffReplay = new RSBuffer_Bits(INCOMING_PACKET_BUFFER_INITIAL_SIZE);
		packetsIncoming = surfaceHandoffReplay;
		preparedSurfaceAddPacketsChecked = 0;
		try {
			for (byte[] packet : pending.packets) {
				long packetStarted = capturePackets ? System.nanoTime() : 0;
				packetsIncoming.ensureCapacity(packet.length);
				System.arraycopy(packet, 0, packetsIncoming.dataBuffer, 0, packet.length);
				packetsIncoming.packetEnd = 1;
				int opcode = packet[0] & 255;
				dispatchPacket(opcode, packet.length);
				if (capturePackets) {
					surfaceRollPacketTiming[packetTimingAt++] = opcode;
					surfaceRollPacketTiming[packetTimingAt++] = packet.length;
					surfaceRollPacketTiming[packetTimingAt++] = System.nanoTime() - packetStarted;
				}
			}
		} finally {
			if (mudclient.PREPARED_SURFACE_ADDS) mc.finishRollingPreparedSurfaceAdds();
			packetsIncoming = wire;
		}
		if (capture && verifiedLiveSurfaceContext != previousContext && verifiedLiveSurfaceContext > 0) {
			surfaceRollTiming[timingOffset] = verifiedLiveSurfaceContext;
			surfaceRollTiming[timingOffset + 1] = startedAt;
			surfaceRollTiming[timingOffset + 2] = System.currentTimeMillis();
			surfaceRollTimingWords = timingOffset + 3;
			if (capturePackets) {
				surfaceRollPacketTiming[packetTimingStart] = verifiedLiveSurfaceContext;
				surfaceRollPacketTiming[packetTimingStart + 1] = pending.packets.size();
				surfaceRollPacketTimingWords = packetTimingAt;
			}
			if (captureRegion && surfaceRollRegionTiming[regionTimingAt] == verifiedLiveSurfaceContext) {
				surfaceRollRegionTimingWords += SURFACE_REGION_TIMING_WORDS;
			}
		}
	}

	private boolean isPreparedSurfaceHandoffContext(int length) {
		NativeLayeredTerrainSnapshot predicted = readyPredictedLayeredTerrainStructureStage;
		if (predicted == null || nativeTerrainRecovery.isPending() || persistentMovement.generation() == 0
			|| !mc.isRenderer3DWorldReady() || mc.shouldRetainLastPresentedFrame() || length < 22) return false;
		int offset = packetsIncoming.packetEnd;
		try {
			if (packetsIncoming.getUnsignedByte() != LayeredSceneContextState.ATOMIC_NATIVE_LAYERED_PROTOCOL_VERSION) return false;
			if (packetsIncoming.get32() != layeredSceneContextState.getSequence() + 1) return false;
			packetsIncoming.get32(); // server tick
			if (!"global".equals(packetsIncoming.readString())) return false;
			packetsIncoming.readString(); // projection identity is checked on dispatch
			int x = packetsIncoming.get32(), z = packetsIncoming.get32(), level = packetsIncoming.get32();
			return packetsIncoming.packetEnd + 4 <= length && level == 0 && predicted.getLevel() == level
				&& Math.floorDiv(x, World.SECTION_SIZE) == predicted.getCurrentChunkX()
				&& Math.floorDiv(z, World.SECTION_SIZE) == predicted.getCurrentChunkY();
		} catch (IndexOutOfBoundsException truncated) {
			return false;
		} finally {
			packetsIncoming.packetEnd = offset;
		}
	}

	private static final class SurfaceHandoffPackets {
		private final List<byte[]> packets = new ArrayList<>();
		private final long receivedAt = System.nanoTime();
		private int bytes;
	}

	boolean browserStagedContextMatches(BrowserStagedLogin.Destination d,int sequence) {
		NativeLayeredTerrainSnapshot source=layeredSceneContextState.getNativeTerrainSnapshot();
		return layeredSceneContextState.hasContext()&&layeredSceneContextState.getSequence()==sequence
			&&d.worldSpace.equals(layeredSceneContextState.getWorldSpace())&&d.level==layeredSceneContextState.getLogicalLevel()
			&&d.x==layeredSceneContextState.getLogicalX()&&d.y==layeredSceneContextState.getLogicalY()
			&&source!=null&&d.map.equals(source.getManifestSha256());
	}
	boolean browserStagedStaticReady(BrowserStagedLogin.Destination d,int sequence) {
		return browserStagedContextMatches(d,sequence)&&sceneBaselineState.isCompleteAndOriginLoaded(mc)
			&&sceneBaselineState.getLocationContextSequence()==sequence&&layeredSceneActivationState.hasStaticBaseline()
			&&!isLayeredTerrainPresentationStagePending();
	}
	private void beginBrowserAwareTerrainReceipt(int opcode) {
		BrowserStagedLogin.Session pending=mc.browserStagedLoginSession();
		if(pending!=null&&pending.active())pending.receipt(opcode);else clientStream.newPacket(opcode);
	}

	private void handlePacket1(int opcode, int length) {
		try {
			if (length > packetsIncoming.dataBuffer.length) {
				throw new IllegalArgumentException("Incoming packet exceeds its buffer");
			}
			// These legacy scene deltas contain no context identity. TCP orders
			// them behind the positively identified failed context, so interpreting
			// them using the retained old scene would cross scopes. Tagged packets
			// still take their full parsing/identity checks; non-scene traffic flows.
			if (nativeTerrainRecovery.hasContextGap()
				&& (opcode == 141 || opcode == 191 || opcode == 48 || opcode == 91
					|| opcode == 79 || opcode == 104 || opcode == 211 || opcode == 99)) {
				quarantinedSceneDeltaCount = Math.addExact(quarantinedSceneDeltaCount, 1);
				packetsIncoming.packetEnd = length;
				return;
			}
			if (Config.DEBUG) {
				System.out.println("Frame: " + mc.getFrameCounter()
					+ ", Opcode: " + incomingOpcodeMap.get(opcode) + " (" + opcode + "), Length: " + length);
			}

			// Unhandled Opcodes Received...
			/*if (opcode == 9 || opcode == 34 || opcode == 16
					|| opcode == 39 || opcode == 98 || opcode == 32
					|| opcode == 55 || opcode == 94 || opcode == 7
					|| opcode == 23 || opcode == 71 || opcode == 119
					|| opcode == 49 || opcode == 0 || opcode == 28
					|| opcode == 95 || opcode == 157 || opcode == 21
					|| opcode == 29 || opcode == 255 || opcode == 246
					|| opcode == 8 || opcode == 37) return;

			else */
			if (opcode == 88) createNPC();

			else if (opcode == 134) { // Batch Progression
				if (!Config.S_BATCH_PROGRESSION) return;
				updateBatchProgression();
			}

			else if (opcode == 138) {
				updateProductionInterface(length);
			}

			// Bank Pin Overlay
			else if (opcode == 135) displayBankPin();

				// Ironman Options
			else if (opcode == 113) setIronmanOptions();

				// Auction House Updates
			else if (opcode == 132) updateAuctionHouse();

				// Online List
			else if (opcode == 136) refreshOnlineList(length);

				// Fishing Trawler
			else if (opcode == 133) fishingTrawlerUpdate();

				// Clan Options
			else if (opcode == 112) updateClan();

			else if (opcode == 116) updateParty();

        /*else if(opcode == 50) { // Achievements
          int achievementStatus = this.packetsIncoming.getByte();
          if (achievementStatus == 1) {
            totalAchievements = this.packetsIncoming.getShort();
            for (int i = 0; i < totalAchievements; i++) {
              int achievementID = this.packetsIncoming.get32();
              byte progress = this.packetsIncoming.getByte();

              String achievementName = this.packetsIncoming.readString();
              String achievementTitle = this.packetsIncoming.readString();
              String achievementDesc = this.packetsIncoming.readString();

              achievementNames[achievementID] = achievementName;
              achievementTitles[achievementID] = achievementTitle;
              achievementDescs[achievementID] = achievementDesc;
              achievementProgress[achievementID] = progress;
            }
          } else if (achievementStatus == 2) {
            int achievementID = this.packetsIncoming.get32();
            byte progress = this.packetsIncoming.getByte();

            achievementProgress[achievementID] = progress;
          }
          return;
        }*/

			else if (opcode == 118) announceKill(); // Kill Announcement

			else if (opcode == 161 && length == 5) mc.applyPlayerMovementRate(packetsIncoming.getShort(), packetsIncoming.getShort());

			else if (opcode == 141) updateMovement();

			else if (opcode == 142) updateWorldTime(length);

			else if (opcode == 143) updateSceneBaseline(length);

			else if (opcode == 146) updateMovementSnapshot(length);

			else if (opcode == 131) showMessage(); // Chat Message

				// Close Connection and send packet
			else if (opcode == 4) mc.closeConnection(true);

				// No logout allowed
			else if (opcode == 183) mc.cantLogout((byte) -65);

				// Close Connection and do not send packet
			else if (opcode == 165) mc.closeConnection(false);

				// Log In/Out Message
			else if (opcode == 149) sendConnectionMessage();

				// Name changed, but not on ignore list. (Bad packet)
			else if (opcode == 237) ignoreListNameChangeFailure();

				// Ignore List Update
			else if (opcode == 109) updateIgnoreList();

				// Chat Blocking Settings
			else if (opcode == 51) updateChatBlockSettings();

				// Receive Private Message
			else if (opcode == 120) receivePrivateMessage();

				// Send Private Message
			else if (opcode == 87) sendPrivateMessage();

			else if (opcode == 150) updatePreset();

			else if (opcode == 151) updateWorldEditor();

			else if (opcode == 152) updateActivePotionEffects(length);

			else if (opcode == 154) updateLayeredTerrainStage(length);

			else if (opcode == 163) updatePredictedSceneryCell(length);

			else if (opcode == 164) updateSurfaceSceneryCell(length);
			else if (opcode == 169) lowerView.read(packetsIncoming, length, layeredSceneContextState);

				// Hiscores
			else if (opcode == 155) loadHiscores();

			else if (opcode == 157) updateLayeredSceneContext(length);

			else if (opcode == 158) updateClericSpellbook(length);

				// Set Server Configs
			else if (opcode == 19) setServerConfiguration(length);

			else if (opcode == 166) updateDialoguePresentation(length);
			else if (opcode == 167) showQuestReward(length);
			else if (opcode == 168) showDeathItems(length);

			else this.handlePacket2(opcode, length);

		} catch (RuntimeException var11) {
			throw GenUtil.makeThrowable(var11, "client.LD(" + "dummy" + ',' + length + ',' + opcode + ')');
		}
	}

	private void loadHiscores() {
		int skillId = packetsIncoming.getUnsignedByte();
		int ownRank = packetsIncoming.get32();
		int ownLevel = packetsIncoming.getShort();
		long ownExp = packetsIncoming.getLong(0) / 4L;
		int ownListIndex = packetsIncoming.getUnsignedByte();
		int count = packetsIncoming.getShort();
		if (count > HiscoreData.MAX_ENTRIES) {
			count = HiscoreData.MAX_ENTRIES;
		}
		String[] names = new String[count];
		int[] levels = new int[count];
		long[] exps = new long[count];
		for (int i = 0; i < count; i++) {
			names[i] = packetsIncoming.readString();
			levels[i] = packetsIncoming.getShort();
			exps[i] = packetsIncoming.getLong(0) / 4L;
		}

		HiscoreData data = mc.getHiscoreData();
		// Discard stale or unsolicited data - only keep it while the hiscores view is open
		if (!data.isRequested() || data.getSkillId() != skillId
			|| mc.skillGuideInterface == null || !mc.skillGuideInterface.isVisible()) {
			return;
		}
		data.setOwnStats(ownRank, ownLevel, ownExp, ownListIndex == 255 ? -1 : ownListIndex);
		data.setRows(names, levels, exps, count);
	}

	private void updateLayeredSceneContext(int length) {
		long contextStartedNanos = BoundaryLoadingDiagnostics.now();
		long phaseStartedNanos = contextStartedNanos;
		int protocolVersion = packetsIncoming.getUnsignedByte();
		int sequence = packetsIncoming.get32();
		int serverTick = packetsIncoming.get32();
		String worldSpace = packetsIncoming.readString();
		String projectionId = protocolVersion >= 2
			? packetsIncoming.readString()
			: LayeredSceneContextState.LEGACY_PROJECTION;
		int logicalX = packetsIncoming.get32();
		int logicalY = packetsIncoming.get32();
		int logicalLevel = packetsIncoming.get32();
		int legacyX = packetsIncoming.getShort();
		int legacyY = packetsIncoming.getShort();
		if (packetsIncoming.packetEnd > length) {
			throw new IllegalArgumentException("Layered scene-context header is truncated");
		}
		if (protocolVersion >= LayeredSceneContextState.RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION) {
			layeredSceneContextState.requireValidResidentHeader(protocolVersion, sequence,
				worldSpace, projectionId, logicalX, logicalY, logicalLevel, legacyX, legacyY);
		}
		BoundaryLoadingDiagnostics.beginContextTransition(
			protocolVersion,
			sequence,
			serverTick,
			logicalX,
			logicalY,
			logicalLevel,
			contextStartedNanos);
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"header-decode",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		phaseStartedNanos = BoundaryLoadingDiagnostics.now();
		NativeLayeredTerrainSnapshot nativeTerrain = null;
		// Recovery contexts must be self-contained. In-flight references cannot
		// re-establish the cache epoch the server just abandoned.
		NativeLayeredTerrainResidentCache contextCache = nativeTerrainRecovery.isPending()
			? newTerrainResidentCache() : nativeLayeredTerrainResidentCache;
		try {
		if (protocolVersion
				== LayeredSceneContextState.UNIFORM_NATIVE_LAYERED_PROTOCOL_VERSION) {
			nativeTerrain = new NativeLayeredTerrainSnapshot(
				packetsIncoming.readString(),
				packetsIncoming.readString(),
				packetsIncoming.readString(),
				packetsIncoming.getUnsignedByte(),
				worldSpace,
				logicalLevel,
				packetsIncoming.get32(),
				packetsIncoming.get32(),
				packetsIncoming.readString(),
				packetsIncoming.readString(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.getUnsignedByte(),
				packetsIncoming.get32());
		} else if (protocolVersion
					== LayeredSceneContextState
						.LEGACY_NATIVE_LAYERED_PROTOCOL_VERSION
				|| protocolVersion
					== LayeredSceneContextState.NATIVE_LAYERED_PROTOCOL_VERSION
				|| protocolVersion
					== LayeredSceneContextState
						.RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION
				|| protocolVersion
					== LayeredSceneContextState
						.READY_RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION
				|| protocolVersion
					== LayeredSceneContextState
						.ATOMIC_NATIVE_LAYERED_PROTOCOL_VERSION) {
			int bodyLength = length - packetsIncoming.packetEnd;
			if (bodyLength <= 0) {
				throw new IllegalArgumentException(
					"Native terrain packet body is missing");
			}
			byte[] body = new byte[bodyLength];
			packetsIncoming.readBytes(bodyLength, body);
			if (protocolVersion
					== LayeredSceneContextState
						.LEGACY_NATIVE_LAYERED_PROTOCOL_VERSION) {
				nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV4(
					body, worldSpace, logicalLevel);
			} else if (protocolVersion
					== LayeredSceneContextState
						.NATIVE_LAYERED_PROTOCOL_VERSION) {
				nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV5(
					body, worldSpace, logicalLevel);
			} else if (protocolVersion
					== LayeredSceneContextState
						.RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION) {
				nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV6(
					body,
					worldSpace,
					logicalLevel,
					contextCache);
			} else if (protocolVersion
					== LayeredSceneContextState
						.READY_RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION) {
				nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV7(
					body,
					worldSpace,
					logicalLevel,
					contextCache);
			} else if (mudclient.LIVE_SURFACE_HANDOFF && !nativeTerrainRecovery.isPending()
				&& readyPredictedLayeredTerrainStructureStage != null) {
				if (preparedSurfaceReceipt != null) {
					preparedSurfaceReceiptAttempts++;
					nativeTerrain = preparedSurfaceReceipt.accept(body, worldSpace, logicalLevel, contextCache);
					if (nativeTerrain != null) preparedSurfaceReceiptsAccepted++;
				}
				if (nativeTerrain == null) nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV8WithPreparedSurface(
					body, worldSpace, logicalLevel, contextCache, readyPredictedLayeredTerrainStage);
			} else {
				nativeTerrain = NativeLayeredTerrainPacketDecoder.decodeV8(
					body,
					worldSpace,
					logicalLevel,
					contextCache);
			}
		}
		} catch (NativeLayeredTerrainResidentCache.MissingReferenceException missing) {
			nativeTerrainRecovery.rejectContext(sequence, worldSpace, logicalLevel);
			requestNativeTerrainResynchronization(
				worldSpace, logicalLevel, "context", missing);
			packetsIncoming.packetEnd = length;
			return;
		}
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"terrain-decode",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		phaseStartedNanos = BoundaryLoadingDiagnostics.now();
		final boolean hadLayeredSceneContext =
			layeredSceneContextState.hasContext();
		final int previousLogicalX = hadLayeredSceneContext ? layeredSceneContextState.getLogicalX() : 0;
		final int previousLogicalY = hadLayeredSceneContext ? layeredSceneContextState.getLogicalY() : 0;
		final int previousLogicalLevel = hadLayeredSceneContext ? layeredSceneContextState.getLogicalLevel() : 0;
		if (nativeTerrainRecovery.isPending() && nativeTerrain == null) {
			throw new IllegalStateException("Recovery requires a verified native context");
		}
		LayeredSceneContextState.ApplyResult result = nativeTerrain == null
			? layeredSceneContextState.accept(
				protocolVersion,
				sequence,
				serverTick,
				worldSpace,
				projectionId,
				logicalX,
				logicalY,
				logicalLevel,
				legacyX,
				legacyY)
			: layeredSceneContextState.acceptNative(
				protocolVersion,
				sequence,
				serverTick,
				worldSpace,
				projectionId,
				logicalX,
				logicalY,
				logicalLevel,
				legacyX,
				legacyY,
				nativeTerrain);
		if (nativeTerrainRecovery.isPending()) {
			persistentMovement.reset();
			nativeLayeredTerrainResidentCache.replaceFrom(contextCache);
			String recovered = "NATIVE_TERRAIN_RECOVERED context=" + sequence
				+ " failedContexts=" + nativeTerrainRecovery.rejectedContextCount()
				+ " discardedSceneDeltas=" + quarantinedSceneDeltaCount;
			System.out.println(recovered);
			ClientRuntimeLogger.log(recovered);
			nativeTerrainRecovery.reset();
		}
		layeredTerrainStageAssembler.reset();
		cancelPredictedTerrainDecode();
		if (surfaceScenery != null) surfaceScenery.reset();
		pendingLiveSurfaceContext = verifiedLiveSurfaceContext = 0;
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"state-accept",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		phaseStartedNanos = BoundaryLoadingDiagnostics.now();
		final boolean atomicActivation = protocolVersion
			== LayeredSceneContextState
				.ATOMIC_NATIVE_LAYERED_PROTOCOL_VERSION;
		if (result.isScopeChanged()) {browserBaselineReuse.clear();mc.clearBrowserPresentationCloneCache();}
		if (result.isScopeChanged()) persistentMovement.reset();
		if (result.isScopeChanged() || atomicActivation) {
			sceneBaselineState.resetForScopeChange(
				layeredSceneContextState.scopeIdentity());
			movementSnapshotStage.reset();
			appliedSceneBaselineKey = 0;
			appliedScenePresentationKey = 0;
			/*
			 * A same-scope region shift has a large overlap between its old
			 * and new radius-two static rings. Keep that last complete visual
			 * product until the replacement is complete, then swap it in one
			 * operation. Clearing here exposed a deliberate empty frame for
			 * the context-to-baseline interval. A real scope change cannot
			 * safely retain records from another level or world space.
			 */
			if (result.isScopeChanged()) {
				mc.retainBrowserFloorScenery(result.getNativeTerrainSnapshot());
				mc.clearStaticScenePresentation();
			}
		}
		boolean ordinaryWalking = atomicActivation && hadLayeredSceneContext && !result.isScopeChanged()
			&& previousLogicalLevel == logicalLevel
			&& Math.abs((long) previousLogicalX - logicalX) <= 8L
			&& Math.abs((long) previousLogicalY - logicalY) <= 8L;
		mc.applyLayeredSceneScope(
			result.getLegacyPlane(),
			result.isScopeChanged(),
			result.isSyntheticDeepFixture(),
			result.getNativeTerrainSnapshot(),
			mudclient.LIVE_SURFACE_HANDOFF && ordinaryWalking ? readyPredictedLayeredTerrainHalo : null);
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"scope-apply",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		phaseStartedNanos = BoundaryLoadingDiagnostics.now();
		boolean predictedPublished = false;
		boolean keepSurfaceScenery = false;
		if (atomicActivation) {
			cancelPendingLayeredTerrainPrebuild();
			if (BrowserWorldStreaming.enabled() && hadLayeredSceneContext && !result.isScopeChanged()
				&& !ordinaryWalking && mc.isAreaLoadPending() && nativeTerrain != null
				&& logicalLevel == 0 && "global".equals(worldSpace)
				&& !WorldEditorBuildSettings.isEnabled() && !mc.getWorld().hasWholeOverworldTerrainPatches()) {
				surfaceTravelContext = sequence;
			}
			predictedPublished =
				publishReadyPredictedLayeredTerrainHalo(nativeTerrain, ordinaryWalking);
			long windowReadyStarted = BoundaryLoadingDiagnostics.now();
			keepSurfaceScenery = surfaceScenery != null && ordinaryWalking && predictedPublished
				&& mudclient.ROLLING_SURFACE_WINDOW;
			layeredSceneActivationState.begin(sequence);
			if (keepSurfaceScenery && persistentMovement.generation() > 0 && mc.canBeginLiveSurfaceHandoff(legacyX, legacyY)) {
				pendingLiveSurfaceContext = sequence;
				pendingSurfaceRolls = mc.getRollingSurfaceWindows();
				// Await the exact interactive receipt without declaring a new browser load epoch.
				mc.beginLayeredSceneActivation(true);
			} else {
				mc.beginLayeredSceneActivation(hadLayeredSceneContext && !result.isScopeChanged(), ordinaryWalking);
			}
			refreshLayeredSceneActivationCover();
			recordContextPhase("live-window-ready", windowReadyStarted);
		} else {
			clearReadyPredictedLayeredTerrainHalo();
		}
		if (surfaceScenery != null && !keepSurfaceScenery) mc.getWorld().clearIncomingSurfaceScenery();
		if (mudclient.SURFACE_SCENERY_DRAW) mc.finishSurfaceSceneryDraw(keepSurfaceScenery);
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"prediction-and-activation",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		if (nativeTerrain != null) {
			BoundaryLoadingDiagnostics.updateDestination(
				logicalLevel,
				nativeTerrain.getCurrentChunkX(),
				nativeTerrain.getCurrentChunkY(),
				result.isScopeChanged(),
				predictedPublished);
		}
		phaseStartedNanos = BoundaryLoadingDiagnostics.now();
		if (protocolVersion
				== LayeredSceneContextState
					.READY_RESIDENT_NATIVE_LAYERED_PROTOCOL_VERSION
			|| atomicActivation) {
			sendLayeredTerrainReady(
				sequence, worldSpace, logicalLevel, nativeTerrain);
		}
		BoundaryLoadingDiagnostics.recordPhase(
			"context",
			"ready-receipt",
			phaseStartedNanos,
			phaseStartedNanos == 0L
				? 0L : System.nanoTime() - phaseStartedNanos);
		String summary = getLayeredSceneContextDebugSummary();
		logTerrainStreaming(summary);
		packetsIncoming.packetEnd = length;
	}

	private void sendLayeredTerrainReady(
		final int contextSequence,
		final String worldSpace,
		final int logicalLevel,
		final NativeLayeredTerrainSnapshot terrain) {
		if (terrain == null || clientStream == null) {
			throw new IllegalStateException(
				"Protocol-v7 terrain receipt has no installed terrain");
		}
		beginBrowserAwareTerrainReceipt(Opcodes.Out.LAYERED_TERRAIN_READY.getOpcode());
		clientStream.bufferBits.putByte(1);
		clientStream.bufferBits.putInt(contextSequence);
		clientStream.bufferBits.putString(worldSpace);
		clientStream.bufferBits.putInt(logicalLevel);
		clientStream.bufferBits.putInt(terrain.getCurrentChunkX());
		clientStream.bufferBits.putInt(terrain.getCurrentChunkY());
		clientStream.bufferBits.putString(terrain.getManifestSha256());
		clientStream.finishPacket();
		layeredTerrainReadySequence = contextSequence;
		layeredTerrainReadyReceipts++;
	}

	private void requestNativeTerrainResynchronization(
		final String worldSpace,
		final int logicalLevel,
		final String source,
		final RuntimeException missing) {
		if(mc.browserStagedLoginSession()!=null&&mc.browserStagedLoginSession().active())
			throw new IllegalStateException("Pending preparation requires complete checked terrain");
		if (layeredSceneContextState.getNativeTerrainSnapshot() == null) {
			throw new IllegalStateException("Initial native context cannot reference absent terrain", missing);
		}
		if (!nativeTerrainRecovery.begin()) return;
		clearSurfaceSceneryPrediction();
		nativeLayeredTerrainResidentCache.clear();
		cancelPendingLayeredTerrainPrebuild();
		clearReadyPredictedLayeredTerrainHalo();
		layeredTerrainStageAssembler.reset();
		final NativeLayeredTerrainSnapshot activeTerrain =
			layeredSceneContextState.getNativeTerrainSnapshot();
		if (clientStream != null && activeTerrain != null) {
			clientStream.newPacket(
				Opcodes.Out.LAYERED_TERRAIN_READY.getOpcode());
			clientStream.bufferBits.putByte(2);
			clientStream.bufferBits.putInt(
				layeredSceneContextState.getSequence());
			clientStream.bufferBits.putString(layeredSceneContextState.getWorldSpace());
			clientStream.bufferBits.putInt(layeredSceneContextState.getLogicalLevel());
			clientStream.bufferBits.putInt(activeTerrain.getCurrentChunkX());
			clientStream.bufferBits.putInt(activeTerrain.getCurrentChunkY());
			clientStream.bufferBits.putString(activeTerrain.getManifestSha256());
			clientStream.finishPacket();
		}
		final String summary = "NATIVE_TERRAIN_RESYNC source=" + source
			+ " context=" + layeredSceneContextState.getSequence()
			+ " reason=" + missing.getMessage();
		System.out.println(summary);
		ClientRuntimeLogger.log(summary);
	}

	private void refreshLayeredSceneActivationCover() {
		if (mc != null) {
			mc.setLayeredSceneActivationPending(
				layeredSceneActivationState.isPending());
		}
	}

	private void updateLayeredTerrainStage(final int length) {
		final long stageStartedNanos =
			BoundaryLoadingDiagnostics.now();
		final int wireProtocolVersion = packetsIncoming.getUnsignedByte();
		if (wireProtocolVersion
				== NativeLayeredTerrainStageAssembler
					.TRANSPORT_PROTOCOL_VERSION) {
			updateLayeredTerrainStagePage(length, stageStartedNanos);
			packetsIncoming.packetEnd = length;
			return;
		}
		layeredTerrainStageAssembler.reset();
		processLayeredTerrainStage(
			packetsIncoming,
			length,
			wireProtocolVersion,
			stageStartedNanos,
			0,
			0);
	}

	private void updateLayeredTerrainStagePage(
			final int length,
			final long stageStartedNanos) {
		final int remainingHeaderBytes =
			NativeLayeredTerrainStageAssembler.PAGE_ENVELOPE_BYTES - 1;
		if (length - packetsIncoming.packetEnd < remainingHeaderBytes) {
			layeredTerrainStageAssembler.reset();
			return;
		}
		final int stageSequence = packetsIncoming.get32();
		final int contextSequence = packetsIncoming.get32();
		final int totalBytes = packetsIncoming.get32();
		final int expectedCrc32 = packetsIncoming.get32();
		final int pageIndex = packetsIncoming.getShort();
		final int pageCount = packetsIncoming.getShort();
		final int fragmentLength = packetsIncoming.getShort();
		if (BoundaryLoadingDiagnostics.isEnabled()) {
			final String pageSummary =
				"LAYERED_TERRAIN_STAGE_PAGE sequence=" + stageSequence
					+ " context=" + contextSequence
					+ " page=" + pageIndex + "/" + pageCount
					+ " totalBytes=" + totalBytes
					+ " fragmentBytes=" + fragmentLength
					+ " wireBytes=" + length;
			System.out.println(pageSummary);
			ClientRuntimeLogger.log(pageSummary);
		}
		if (fragmentLength <= 0
			|| fragmentLength != length - packetsIncoming.packetEnd) {
			layeredTerrainStageAssembler.reset();
			return;
		}
		final byte[] fragment = new byte[fragmentLength];
		packetsIncoming.readBytes(fragmentLength, fragment);
		final NativeLayeredTerrainStageAssembler.CompletedStage completed =
			layeredTerrainStageAssembler.accept(
				stageSequence,
				contextSequence,
				totalBytes,
				expectedCrc32,
				pageIndex,
				pageCount,
				fragment,
				layeredTerrainStageSequence,
				layeredSceneContextState.getSequence());
		if (completed == null) {
			return;
		}
		final byte[] serializedStage = completed.copyBytes();
		final RSBuffer_Bits assembled =
			new RSBuffer_Bits(serializedStage.length);
		assembled.writeBytes(serializedStage, serializedStage.length);
		assembled.packetEnd = 0;
		final int stageProtocolVersion = assembled.getUnsignedByte();
		processLayeredTerrainStage(
			assembled,
			serializedStage.length,
			stageProtocolVersion,
			stageStartedNanos,
			completed.getStageSequence(),
			completed.getContextSequence());
	}

	private void processLayeredTerrainStage(
			final RSBuffer_Bits input,
			final int length,
			final int protocolVersion,
			final long stageStartedNanos,
			final int transportStageSequence,
			final int transportContextSequence) {
		final int stageSequence = input.get32();
		final int contextSequence = input.get32();
		final int serverTick = input.get32();
		final String worldSpace = input.readString();
		final int logicalLevel = input.get32();
		if ((protocolVersion < 1 || protocolVersion > 5)
			|| (transportStageSequence > 0
				&& transportStageSequence != stageSequence)
			|| (transportContextSequence > 0
				&& transportContextSequence != contextSequence)
			|| stageSequence <= layeredTerrainStageSequence
			|| !layeredSceneContextState.matchesSequence(contextSequence)
			|| !worldSpace.equals(
				layeredSceneContextState.getWorldSpace())
			|| logicalLevel
				!= layeredSceneContextState.getLogicalLevel()) {
			throw new IllegalStateException(
				"Native terrain stage does not match the active context");
		}
		final int bodyLength = length - input.packetEnd;
		if (bodyLength <= 0) {
			throw new IllegalArgumentException(
				"Native terrain stage body is missing");
		}
		final long bodyCopyStartedNanos =
			BoundaryLoadingDiagnostics.now();
		final byte[] body = new byte[bodyLength];
		input.readBytes(bodyLength, body);
		final long bodyCopyNanos =
			bodyCopyStartedNanos == 0L
				? 0L : System.nanoTime() - bodyCopyStartedNanos;
		final NativeLayeredTerrainSnapshot activeTerrain =
			layeredSceneContextState.getNativeTerrainSnapshot();
		if (mudclient.LIVE_SURFACE_HANDOFF && !nativeTerrainRecovery.isPending()
			&& (protocolVersion == 4 || protocolVersion == 5) && "global".equals(worldSpace) && logicalLevel == 0) {
			if (pendingPredictedTerrainDecode != null || pendingLayeredTerrainPrebuild != null
				|| pendingLayeredTerrainHaloPrebuild != null) {
				throw new IllegalStateException("Native terrain stage arrived before its predecessor was prepared");
			}
			NativeLayeredTerrainPacketDecoder.ChunkedDecode decoder = NativeLayeredTerrainPacketDecoder.beginPredictedStage(
				body, worldSpace, logicalLevel, nativeLayeredTerrainResidentCache, activeTerrain, protocolVersion == 5);
			Future<NativeLayeredTerrainSnapshot> background = NativeLayeredTerrainPacketDecoder.hasPredictedSectorInflater()
				|| !Renderer3DSettings.isBrowserPresentationAvailable()
				? mc.getWorld().decodePredictedSurfaceTerrain(() -> decoder.advance(Long.MAX_VALUE)) : null;
			pendingPredictedTerrainDecode = new PredictedTerrainDecode(decoder, background, protocolVersion, stageSequence,
				contextSequence, serverTick, worldSpace, logicalLevel, bodyCopyNanos);
			if (protocolVersion == 4) {
				// A newer prediction may replace an acknowledged candidate after the player turns.
				clearReadyPredictedLayeredTerrainHalo();
				mc.getWorld().invalidateIncomingSurfaceDraws();
				beginSurfaceSceneryPrediction(stageSequence, contextSequence, decoder.centerX(), decoder.centerY(), activeTerrain);
			}
			return;
		}
		final long decodeStartedNanos =
			BoundaryLoadingDiagnostics.now();
		final NativeLayeredTerrainSnapshot stagedTerrain;
		NativeLayeredTerrainResidentCache stageCache = nativeTerrainRecovery.isPending()
			? newTerrainResidentCache() : nativeLayeredTerrainResidentCache;
		try {
		stagedTerrain =
			protocolVersion == 1
				? NativeLayeredTerrainPacketDecoder.decodeV7Stage(
					body,
					worldSpace,
					logicalLevel,
					stageCache,
					activeTerrain)
				: protocolVersion == 2
				? NativeLayeredTerrainPacketDecoder.decodeV9Halo(
					body,
					worldSpace,
					logicalLevel,
					stageCache,
					activeTerrain)
				: protocolVersion == 3
				? NativeLayeredTerrainPacketDecoder.decodeV10Structure(
					body,
					worldSpace,
					logicalLevel,
					stageCache,
					activeTerrain)
				: protocolVersion == 4
				? NativeLayeredTerrainPacketDecoder
					.decodePredictedSymmetricHalo(
						body,
						worldSpace,
						logicalLevel,
						stageCache,
						activeTerrain)
				: NativeLayeredTerrainPacketDecoder
					.decodePredictedSymmetricStructure(
						body,
						worldSpace,
						logicalLevel,
						stageCache,
						activeTerrain);
		} catch (NativeLayeredTerrainResidentCache.MissingReferenceException missing) {
			requestNativeTerrainResynchronization(
				worldSpace, logicalLevel, "stage", missing);
			input.packetEnd = length;
			return;
		}
		final long decodeNanos =
			decodeStartedNanos == 0L
				? 0L : System.nanoTime() - decodeStartedNanos;
		if (nativeTerrainRecovery.isPending()) {
			input.packetEnd = length;
			return; // validated stage is not a replacement context or readiness receipt
		}
		queueLayeredTerrainStage(stagedTerrain, activeTerrain, protocolVersion, stageSequence, contextSequence,
			serverTick, worldSpace, logicalLevel, bodyCopyNanos + decodeNanos, stageStartedNanos, false);
	}

	private void queueLayeredTerrainStage(NativeLayeredTerrainSnapshot stagedTerrain, NativeLayeredTerrainSnapshot activeTerrain,
		int protocolVersion, int stageSequence, int contextSequence, int serverTick, String worldSpace, int logicalLevel,
		long decodeNanos, long stageStartedNanos, boolean receivedSceneryEarly) {
		if (pendingLayeredTerrainPrebuild != null
			|| pendingLayeredTerrainHaloPrebuild != null) {
			throw new IllegalStateException(
				"Native terrain stage arrived before its predecessor was prepared");
		}
		layeredTerrainStageSequence = stageSequence;
		layeredTerrainStageReceipts++;
		layeredTerrainStageCenterX =
			stagedTerrain.getCurrentChunkX();
		layeredTerrainStageCenterY =
			stagedTerrain.getCurrentChunkY();
		if (mudclient.LIVE_SURFACE_HANDOFF && protocolVersion == 4 && "global".equals(worldSpace) && logicalLevel == 0) {
			// The visual stage supplies immutable cell data for the structural stage. Building a second
			// region here has no consumer in the fixed draw field.
			if (readyPredictedLayeredTerrainStage != null || readyPredictedLayeredTerrainHalo != null) {
				throw new IllegalStateException("Predicted terrain inputs replaced before activation");
			}
			if (!receivedSceneryEarly) beginSurfaceSceneryPrediction(stageSequence, contextSequence,
				stagedTerrain.getCurrentChunkX(), stagedTerrain.getCurrentChunkY(), activeTerrain);
			mc.completeSurfaceSceneryTerrain(stagedTerrain);
			readyPredictedLayeredTerrainStage = stagedTerrain;
			if (PREPARED_SURFACE_RECEIPT) preparedSurfaceReceipt = NativeLayeredTerrainPacketDecoder.prepareSurfaceReceipt(
				stagedTerrain, nativeLayeredTerrainResidentCache);
			readyPredictionDecodeNanos += decodeNanos;
			sendLayeredTerrainStageReady(protocolVersion, stageSequence, contextSequence, worldSpace, logicalLevel, stagedTerrain);
			logTerrainStreaming("layer terrain stage seq " + stageSequence + " visual inputs ready for surface cells");
			return;
		}
		if (protocolVersion == 2 && surfaceTravelContext != 0 && surfaceTravelContext == contextSequence
			&& mc.getWorld().stageNativeLayeredTerrainVisualSource(stagedTerrain, mc.getWorldOffsetX(), mc.getWorldOffsetZ())) {
			// The structure stage uses these exact terrain cells. While this landing is
			// covered, build the combined field once and wait for its publication.
			awaitingCompleteSurfaceTravelHalo = true;
			sendLayeredTerrainStageReady(protocolVersion, stageSequence, contextSequence, worldSpace, logicalLevel, stagedTerrain);
			return;
		}
		pendingLayeredTerrainStage = stagedTerrain;
		pendingLayeredTerrainStageProtocol = protocolVersion;
		pendingLayeredTerrainStageSequence = stageSequence;
		pendingLayeredTerrainContextSequence = contextSequence;
		pendingLayeredTerrainWorldSpace = worldSpace;
		pendingLayeredTerrainLogicalLevel = logicalLevel;
		pendingLayeredTerrainDecodeNanos = decodeNanos;
		pendingLayeredTerrainQueuedNanos =
			BoundaryLoadingDiagnostics.now();
		if (protocolVersion == 1) {
			pendingLayeredTerrainPrebuild =
				mc.getWorld().preloadNativeLayeredTerrainSnapshot(
					stagedTerrain,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ());
		} else if (protocolVersion == 2 || protocolVersion == 3) {
			pendingLayeredTerrainHaloPrebuild =
				mc.getWorld().preloadNativeLayeredTerrainHalo(
					stagedTerrain,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ());
			if (protocolVersion == 2
				&& layeredSceneActivationState.isPending()) {
				/*
				 * The server orders this terrain-only halo between the atomic
				 * context and its Player/static-scene packets. Publish it now
				 * so the activation cover cannot reveal the radius-one edge.
				 */
				pollLayeredTerrainHaloReady();
			}
		} else if (protocolVersion == 4) {
			if (activeTerrain != null && logicalLevel == 0 && "global".equals(worldSpace)) {
				if (!receivedSceneryEarly) beginSurfaceSceneryPrediction(stageSequence, contextSequence,
					stagedTerrain.getCurrentChunkX(), stagedTerrain.getCurrentChunkY(), activeTerrain);
				mc.completeSurfaceSceneryTerrain(stagedTerrain);
			}
			if (mudclient.PREDICTED_SCENERY_PREVIEW) {
				mc.clearPredictedScenery();
				predictedSceneryTerrain = stagedTerrain;
			}
			pendingLayeredTerrainHaloPrebuild =
				mc.getWorld().preloadPredictedNativeLayeredTerrainHalo(
					stagedTerrain,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ());
		} else {
			if (readyPredictedLayeredTerrainStage == null) {
				throw new IllegalStateException(
					"Predicted structure arrived before its visual field");
			}
			pendingLayeredTerrainHaloPrebuild =
				mc.getWorld()
					.preloadPredictedNativeLayeredTerrainStructure(
						readyPredictedLayeredTerrainStage,
						stagedTerrain,
						mc.getWorldOffsetX(),
						mc.getWorldOffsetZ());
		}
		BoundaryLoadingDiagnostics.recordPhase(
			"terrain-stage",
			"packet-and-queue",
			stageStartedNanos,
			stageStartedNanos == 0L
				? 0L : System.nanoTime() - stageStartedNanos);
		final String summary =
			"layer terrain stage seq " + stageSequence
				+ " context " + contextSequence
				+ " tick " + serverTick
				+ " " + worldSpace + " L" + logicalLevel
				+ " center " + layeredTerrainStageCenterX
				+ "," + layeredTerrainStageCenterY
				+ " resident "
				+ nativeLayeredTerrainResidentCache.size()
				+ (protocolVersion == 2
					? " symmetric halo queued"
					: protocolVersion == 3
						? " symmetric structure queued"
					: protocolVersion == 4
						? " predicted symmetric halo queued"
					: protocolVersion == 5
						? " predicted symmetric structure queued"
					: " prebuild queued");
		logTerrainStreaming(summary);
	}

	private static void logTerrainStreaming(String summary) {
		if (mudclient.LIVE_SURFACE_HANDOFF && Renderer3DSettings.isBrowserPresentationAvailable()) {
			ClientRuntimeLogger.logStreaming(summary);
		} else {
			System.out.println(summary);
			ClientRuntimeLogger.log(summary);
		}
	}

	private void beginSurfaceSceneryPrediction(int stage, int context, int x, int z,
		NativeLayeredTerrainSnapshot activeTerrain) {
		if (surfaceScenery == null) return;
		clearSurfaceSceneryPrediction();
		int dx = x - activeTerrain.getCurrentChunkX(), dz = z - activeTerrain.getCurrentChunkY();
		surfaceScenery.begin(stage, context, persistentMovement.generation(), x, z, dx, dz, mudclient.SURFACE_SCENERY_DRAW);
	}

	private void cancelPredictedTerrainDecode() {
		if (pendingPredictedTerrainDecode != null && pendingPredictedTerrainDecode.background != null) {
			pendingPredictedTerrainDecode.background.cancel(true);
		}
		pendingPredictedTerrainDecode = null;
	}

	private void pollPredictedTerrainDecode() {
		PredictedTerrainDecode pending = pendingPredictedTerrainDecode;
		if (pending == null) return;
		if (!layeredSceneContextState.matchesSequence(pending.contextSequence)) {
			cancelPredictedTerrainDecode();
			return;
		}
		if (pending.background != null && !pending.background.isDone()) return;
		long started = System.nanoTime();
		NativeLayeredTerrainSnapshot terrain;
		try {
			terrain = pending.background == null ? pending.decoder.advance(2_000_000L) : completedTerrainDecode(pending.background);
		} catch (NativeLayeredTerrainResidentCache.MissingReferenceException missing) {
			requestNativeTerrainResynchronization(pending.worldSpace, pending.level, "stage", missing);
			return;
		}
		pending.decodeNanos += System.nanoTime() - started;
		if (terrain == null) return;
		pendingPredictedTerrainDecode = null;
		queueLayeredTerrainStage(terrain, layeredSceneContextState.getNativeTerrainSnapshot(), pending.protocolVersion,
			pending.stageSequence, pending.contextSequence, pending.serverTick, pending.worldSpace, pending.level,
			pending.decodeNanos, BoundaryLoadingDiagnostics.now(), true);
	}

	private static NativeLayeredTerrainSnapshot completedTerrainDecode(Future<NativeLayeredTerrainSnapshot> background) {
		try {
			return background.get();
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted reading prepared surface terrain", interrupted);
		} catch (ExecutionException failed) {
			if (failed.getCause() instanceof RuntimeException) throw (RuntimeException) failed.getCause();
			throw new IllegalStateException("Surface terrain preparation failed", failed.getCause());
		}
	}

	private static final class PredictedTerrainDecode {
		private final NativeLayeredTerrainPacketDecoder.ChunkedDecode decoder;
		private final Future<NativeLayeredTerrainSnapshot> background;
		private final int protocolVersion, stageSequence, contextSequence, serverTick, level;
		private final String worldSpace;
		private long decodeNanos;

		private PredictedTerrainDecode(NativeLayeredTerrainPacketDecoder.ChunkedDecode decoder,
			Future<NativeLayeredTerrainSnapshot> background, int protocolVersion,
			int stageSequence, int contextSequence, int serverTick, String worldSpace, int level, long decodeNanos) {
			this.decoder = decoder;
			this.background = background;
			this.protocolVersion = protocolVersion;
			this.stageSequence = stageSequence;
			this.contextSequence = contextSequence;
			this.serverTick = serverTick;
			this.worldSpace = worldSpace;
			this.level = level;
			this.decodeNanos = decodeNanos;
		}
	}

	public void pollLayeredTerrainStageReady() {
		pollPredictedTerrainDecode();
		if (mudclient.SURFACE_SCENERY_DRAW) mc.pollSurfaceSceneryDraw();
		if (mc.getWorld() != null) {
			mc.getWorld().publishPendingSurfaceCollision(pendingLayeredTerrainHaloPrebuild);
			mc.getWorld().publishPendingSurfaceDraw();
		}
		if (pendingLayeredTerrainHaloPrebuild != null) {
			pollLayeredTerrainHaloReady();
			return;
		}
		if (predictedSceneryTerrain != null && readyPredictedLayeredTerrainStructureStage != null) {
			mc.dispatchPredictedSceneryBuild();
		}
		Future<World.NativeLayeredTerrainPrebuildResult> pending =
			pendingLayeredTerrainPrebuild;
		if (pending == null || !pending.isDone()) {
			return;
		}
		final World.NativeLayeredTerrainPrebuildResult result;
		try {
			result = pending.get();
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(
				"Interrupted while publishing native terrain prebuild",
				interrupted);
		} catch (ExecutionException failed) {
			throw new IllegalStateException(
				"Native terrain prebuild failed",
				failed.getCause());
		}
		if (pending != pendingLayeredTerrainPrebuild) {
			return;
		}
		if (!mc.getWorld().canActivateNativeLayeredTerrainPrebuild(
				result,
				pendingLayeredTerrainStage,
				mc.getWorldOffsetX(),
				mc.getWorldOffsetZ())) {
			pendingLayeredTerrainPrebuild =
				mc.getWorld().preloadNativeLayeredTerrainSnapshot(
					pendingLayeredTerrainStage,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ());
			final String retry =
				"native terrain prebuild scope changed before ack; retrying";
			System.out.println(retry);
			ClientRuntimeLogger.log(retry);
			return;
		}
		sendLayeredTerrainStageReady(
			1,
			pendingLayeredTerrainStageSequence,
			pendingLayeredTerrainContextSequence,
			pendingLayeredTerrainWorldSpace,
			pendingLayeredTerrainLogicalLevel,
			pendingLayeredTerrainStage);
		final String summary =
			result.summary()
				+ " ackStage="
				+ pendingLayeredTerrainStageSequence;
		System.out.println(summary);
		ClientRuntimeLogger.log(summary);
		clearPendingLayeredTerrainPrebuild();
	}

	boolean isLayeredTerrainActivationHaloPrebuildPending() {
		return pendingLayeredTerrainHaloPrebuild != null
			&& pendingLayeredTerrainStageProtocol == 2;
	}

	boolean isLayeredTerrainPresentationStagePending() {
		return awaitingCompleteSurfaceTravelHalo || pendingLayeredTerrainHaloPrebuild != null
			&& (pendingLayeredTerrainStageProtocol == 2
				|| pendingLayeredTerrainStageProtocol == 3)
			&& pendingLayeredTerrainContextSequence
				== layeredSceneContextState.getSequence();
	}

	int getPendingLayeredTerrainPresentationStageProtocol() {
		return awaitingCompleteSurfaceTravelHalo ? 3
			: isLayeredTerrainPresentationStagePending() ? pendingLayeredTerrainStageProtocol : 0;
	}

	int getPendingLayeredTerrainPresentationStageSequence() {
		return isLayeredTerrainPresentationStagePending()
			? pendingLayeredTerrainStageSequence : 0;
	}

	private void pollLayeredTerrainHaloReady() {
		Future<World.NativeLayeredTerrainHaloPrebuildResult> pending =
			pendingLayeredTerrainHaloPrebuild;
		if (pending == null || !pending.isDone()) {
			return;
		}
		final World.NativeLayeredTerrainHaloPrebuildResult result;
		try {
			result = pending.get();
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(
				"Interrupted while publishing native terrain halo",
				interrupted);
		} catch (ExecutionException failed) {
			throw new IllegalStateException(
				"Native terrain halo build failed",
				failed.getCause());
		}
		if (pending != pendingLayeredTerrainHaloPrebuild) {
			return;
		}
		if (pendingLayeredTerrainStageProtocol == 4) {
			if (!mc.getWorld().canAcceptPredictedNativeLayeredTerrainHalo(
					result,
					pendingLayeredTerrainStage,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ())) {
				pendingLayeredTerrainHaloPrebuild =
					mc.getWorld().preloadPredictedNativeLayeredTerrainHalo(
						pendingLayeredTerrainStage,
						mc.getWorldOffsetX(),
						mc.getWorldOffsetZ());
				pendingLayeredTerrainQueuedNanos =
					BoundaryLoadingDiagnostics.now();
				final String retry =
					"predicted terrain halo scope changed before ack; retrying";
				logTerrainStreaming(retry);
				return;
			}
			if (readyPredictedLayeredTerrainHalo != null
				|| readyPredictedLayeredTerrainStage != null) {
				throw new IllegalStateException(
					"Predicted terrain halo replaced before activation");
			}
			readyPredictedLayeredTerrainHalo = result;
			readyPredictedLayeredTerrainStage =
				pendingLayeredTerrainStage;
			readyPredictionDecodeNanos +=
				pendingLayeredTerrainDecodeNanos;
			readyPredictionBuildNanos +=
				result.getDiagnosticBuildNanos();
			readyPredictionQueueLatencyNanos +=
				pendingLayeredTerrainQueuedNanos == 0L
					? 0L
					: Math.max(
						0L,
						System.nanoTime()
							- pendingLayeredTerrainQueuedNanos);
			readyPredictionProductCacheHit &=
				result.isDiagnosticActiveProductCacheHit();
			readyPredictionTriangleCount =
				Math.max(
					readyPredictionTriangleCount,
					result.getDiagnosticTriangleCount());
			readyPredictionReusedCells +=
				result.getDiagnosticReusedCells();
			readyPredictionBuiltCells +=
				result.getDiagnosticBuiltCells();
			sendLayeredTerrainStageReady(
				pendingLayeredTerrainStageProtocol,
				pendingLayeredTerrainStageSequence,
				pendingLayeredTerrainContextSequence,
				pendingLayeredTerrainWorldSpace,
				pendingLayeredTerrainLogicalLevel,
				pendingLayeredTerrainStage);
			final String summary =
				result.summary()
					+ " cachedForActivation="
					+ pendingLayeredTerrainStageSequence;
			logTerrainStreaming(summary);
			clearPendingLayeredTerrainPrebuild();
			return;
		}
		if (pendingLayeredTerrainStageProtocol == 5) {
			if (!mc.getWorld()
					.canAcceptPredictedNativeLayeredTerrainStructure(
						result,
						readyPredictedLayeredTerrainStage,
						pendingLayeredTerrainStage,
						mc.getWorldOffsetX(),
						mc.getWorldOffsetZ())) {
				pendingLayeredTerrainHaloPrebuild =
					mc.getWorld()
						.preloadPredictedNativeLayeredTerrainStructure(
							readyPredictedLayeredTerrainStage,
							pendingLayeredTerrainStage,
							mc.getWorldOffsetX(),
							mc.getWorldOffsetZ());
				pendingLayeredTerrainQueuedNanos =
					BoundaryLoadingDiagnostics.now();
				final String retry =
					"predicted terrain structure scope changed before ack; retrying";
				logTerrainStreaming(retry);
				return;
			}
			readyPredictedLayeredTerrainHalo = result;
			readyPredictedLayeredTerrainStructureStage =
				pendingLayeredTerrainStage;
			readyPredictionDecodeNanos +=
				pendingLayeredTerrainDecodeNanos;
			readyPredictionBuildNanos +=
				result.getDiagnosticBuildNanos();
			readyPredictionQueueLatencyNanos +=
				pendingLayeredTerrainQueuedNanos == 0L
					? 0L
					: Math.max(
						0L,
						System.nanoTime()
							- pendingLayeredTerrainQueuedNanos);
			readyPredictionProductCacheHit &=
				result.isDiagnosticActiveProductCacheHit();
			readyPredictionTriangleCount =
				Math.max(
					readyPredictionTriangleCount,
					result.getDiagnosticTriangleCount());
			readyPredictionReusedCells +=
				result.getDiagnosticReusedCells();
			readyPredictionBuiltCells +=
				result.getDiagnosticBuiltCells();
			BoundaryLoadingDiagnostics.recordPrediction(
				pendingLayeredTerrainLogicalLevel,
				pendingLayeredTerrainStage.getCurrentChunkX(),
				pendingLayeredTerrainStage.getCurrentChunkY(),
				pendingLayeredTerrainStageProtocol,
				readyPredictionDecodeNanos,
				readyPredictionBuildNanos,
				readyPredictionQueueLatencyNanos,
				readyPredictionProductCacheHit,
				readyPredictionTriangleCount,
				readyPredictionReusedCells,
				readyPredictionBuiltCells);
			sendLayeredTerrainStageReady(
				pendingLayeredTerrainStageProtocol,
				pendingLayeredTerrainStageSequence,
				pendingLayeredTerrainContextSequence,
				pendingLayeredTerrainWorldSpace,
				pendingLayeredTerrainLogicalLevel,
				pendingLayeredTerrainStage);
			final String summary =
				result.summary()
					+ " completeForActivation="
					+ pendingLayeredTerrainStageSequence;
			logTerrainStreaming(summary);
			clearPendingLayeredTerrainPrebuild();
			return;
		}
		if (!mc.getWorld().publishNativeLayeredTerrainHalo(
				result,
				pendingLayeredTerrainStage,
				mc.getWorldOffsetX(),
				mc.getWorldOffsetZ())) {
			pendingLayeredTerrainHaloPrebuild =
				mc.getWorld().preloadNativeLayeredTerrainHalo(
					pendingLayeredTerrainStage,
					mc.getWorldOffsetX(),
					mc.getWorldOffsetZ());
			final String retry =
				"native terrain halo scope changed before ack; retrying";
			System.out.println(retry);
			ClientRuntimeLogger.log(retry);
			return;
		}
		sendLayeredTerrainStageReady(
			pendingLayeredTerrainStageProtocol,
			pendingLayeredTerrainStageSequence,
			pendingLayeredTerrainContextSequence,
			pendingLayeredTerrainWorldSpace,
			pendingLayeredTerrainLogicalLevel,
			pendingLayeredTerrainStage);
		final String summary =
			result.summary()
				+ " ackStage="
				+ pendingLayeredTerrainStageSequence;
		System.out.println(summary);
		ClientRuntimeLogger.log(summary);
		clearPendingLayeredTerrainPrebuild();
	}

	private boolean publishReadyPredictedLayeredTerrainHalo(
		NativeLayeredTerrainSnapshot activeTerrain, boolean ordinaryWalking) {
		if (readyPredictedLayeredTerrainHalo == null
			|| readyPredictedLayeredTerrainStage == null
			|| readyPredictedLayeredTerrainStructureStage == null) {
			clearReadyPredictedLayeredTerrainHalo();
			return false;
		}
		NativeLayeredTerrainSnapshot predicted =
			readyPredictedLayeredTerrainStage;
		boolean targetMatches = activeTerrain != null
			&& activeTerrain.packageIdentity().equals(
				predicted.packageIdentity())
			&& activeTerrain.getWorldSpace().equals(
				predicted.getWorldSpace())
			&& activeTerrain.getLevel() == predicted.getLevel()
			&& activeTerrain.getCurrentChunkX()
				== predicted.getCurrentChunkX()
			&& activeTerrain.getCurrentChunkY()
				== predicted.getCurrentChunkY();
		if (!targetMatches) {
			clearReadyPredictedLayeredTerrainHalo();
			return false;
		}
		long phaseStarted = BoundaryLoadingDiagnostics.now();
		boolean published =
			mc.getWorld().publishPredictedNativeLayeredTerrainHalo(
				readyPredictedLayeredTerrainHalo,
				predicted,
				readyPredictedLayeredTerrainStructureStage,
				mc.getWorldOffsetX(),
				mc.getWorldOffsetZ(), ordinaryWalking);
		recordContextPhase("halo-publication", phaseStarted);
		phaseStarted = BoundaryLoadingDiagnostics.now();
		boolean sceneryAuthorized = published && predicted == predictedSceneryTerrain;
		if (sceneryAuthorized) mc.authorizePredictedScenery(ordinaryWalking);
		clearReadyPredictedLayeredTerrainHalo(sceneryAuthorized);
		recordContextPhase("prediction-retire", phaseStarted);
		if (!published) {
			throw new IllegalStateException(
				"Acknowledged predicted terrain could not publish at activation");
		}
		phaseStarted = BoundaryLoadingDiagnostics.now();
		final String summary =
			"NATIVE_TERRAIN_PREDICTED_HALO_ACTIVATED center="
				+ predicted.getCurrentChunkX() + ","
				+ predicted.getCurrentChunkY();
		System.out.println(summary);
		ClientRuntimeLogger.log(summary);
		recordContextPhase("halo-activation-log", phaseStarted);
		return true;
	}

	private static void recordContextPhase(String phase, long started) {
		BoundaryLoadingDiagnostics.recordPhase("context", phase, started,
			started == 0L ? 0L : System.nanoTime() - started);
	}

	private void updatePredictedSceneryCell(int length) {
		if (!mudclient.PREDICTED_SCENERY_PREVIEW || predictedSceneryTerrain == null
			|| nativeTerrainRecovery.isPending()) {
			packetsIncoming.packetEnd = length;
			return;
		}
		if (length - packetsIncoming.packetEnd < 6) {
			throw new IllegalArgumentException("Incomplete predicted scenery cell header");
		}
		int stage = packetsIncoming.get32();
		int count = packetsIncoming.getShort();
		if (count <= 0 || count > 256 || length - packetsIncoming.packetEnd != count * 12) {
			throw new IllegalArgumentException("Invalid predicted scenery cell length");
		}
		if (stage != layeredTerrainStageSequence) {
			packetsIncoming.packetEnd = length;
			return;
		}
		NativeLayeredTerrainSnapshot active = layeredSceneContextState.getNativeTerrainSnapshot();
		NativeLayeredTerrainSnapshot predicted = predictedSceneryTerrain;
		int stepX = predicted.getCurrentChunkX() - active.getCurrentChunkX();
		int stepZ = predicted.getCurrentChunkY() - active.getCurrentChunkY();
		if (Math.abs(stepX) + Math.abs(stepZ) != 1) {
			packetsIncoming.packetEnd = length;
			return;
		}
		List<SceneBaselineState.Record> records = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int id = packetsIncoming.getShort();
			int x = packetsIncoming.get32();
			int z = packetsIncoming.get32();
			int direction = packetsIncoming.getUnsignedByte();
			int type = packetsIncoming.getUnsignedByte();
			long deltaX = (long) Math.floorDiv(x, World.SECTION_SIZE) - predicted.getCurrentChunkX();
			long deltaZ = (long) Math.floorDiv(z, World.SECTION_SIZE) - predicted.getCurrentChunkY();
			long along = deltaX * stepX + deltaZ * stepZ;
			long across = Math.abs(deltaX * stepZ + deltaZ * stepX);
			boolean validBand = (type & 2) != 0 ? along == 1 && across <= 1
				: (along == 2 && across <= 2) || (along == -2 && across <= 1);
			if (!validBand || type > 3 || !SurfaceSceneryCells.validDirection((type & 1) != 0, direction)) {
				throw new IllegalArgumentException("Invalid predicted scenery placement");
			}
			records.add(new SceneBaselineState.Record(id, x, z, direction, type));
		}
		mc.prebuildPredictedSceneryCell(predicted, records);
	}

	private void clearSurfaceSceneryPrediction() {
		if (surfaceScenery == null) return;
		surfaceScenery.reset();
		if (mc != null && mc.getWorld() != null) mc.getWorld().clearIncomingSurfaceScenery();
		if (mc != null && mudclient.SURFACE_SCENERY_DRAW) mc.clearSurfaceSceneryDraw();
	}

	private void updateSurfaceSceneryCell(int length) {
		if (surfaceScenery == null || nativeTerrainRecovery.isPending()) {
			packetsIncoming.packetEnd = length;
			return;
		}
		if (length - packetsIncoming.packetEnd < SurfaceSceneryCells.HEADER_BYTES) {
			throw new IllegalArgumentException("Incomplete surface scenery header");
		}
		int version = packetsIncoming.getUnsignedByte();
		int generation = packetsIncoming.get32(), context = packetsIncoming.get32(), stage = packetsIncoming.get32();
		int x = packetsIncoming.get32(), z = packetsIncoming.get32(), revision = packetsIncoming.get32();
		int page = packetsIncoming.getShort(), pages = packetsIncoming.getShort(), count = packetsIncoming.getShort();
		if (version != SurfaceSceneryCells.VERSION || generation <= 0 || context <= 0 || stage <= 0 || revision <= 0
			|| count > SurfaceSceneryCells.PAGE_SIZE || pages > SurfaceSceneryCells.MAX_PAGES
			|| (pages == 0 ? page != 0 || count != 0 : page >= pages)
			|| (page + 1 < pages && count != SurfaceSceneryCells.PAGE_SIZE)
			|| (pages > 1 && page + 1 == pages && count == 0)
			|| length - packetsIncoming.packetEnd != count * SurfaceSceneryCells.RECORD_BYTES) {
			throw new IllegalArgumentException("Invalid surface scenery page");
		}
		SurfaceSceneryCells.Cell cell = surfaceScenery.cell(stage, context, generation, x, z);
		if (cell == null || generation != persistentMovement.generation()) {
			packetsIncoming.packetEnd = length;
			return;
		}
		List<World.SurfaceSceneryPlacement> records = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int id = packetsIncoming.getShort(), tx = packetsIncoming.get32(), tz = packetsIncoming.get32();
			int direction = packetsIncoming.getUnsignedByte(), type = packetsIncoming.getUnsignedByte();
			if (Math.floorDiv(tx, World.SECTION_SIZE) != x || Math.floorDiv(tz, World.SECTION_SIZE) != z
				|| type > 1 || !SurfaceSceneryCells.validDirection(type == 1, direction)
				|| (type == 0 ? EntityHandler.getObjectDef(id) == null : EntityHandler.getDoorDef(id) == null)) {
				throw new IllegalArgumentException("Invalid surface scenery placement");
			}
			records.add(new World.SurfaceSceneryPlacement(id, tx, tz, direction, type));
		}
		boolean interactive = cell.band == SurfaceSceneryCells.Band.ENTERING_PLAY;
		if (cell.startsRevision(revision, page)) {
			if (interactive) mc.getWorld().invalidateIncomingSurfaceScenery(x, z);
			if (mudclient.SURFACE_SCENERY_DRAW) mc.invalidateSurfaceSceneryDraw(x, z);
		}
		List<World.SurfaceSceneryPlacement> complete = cell.accept(revision, page, pages, records);
		if (complete != null) {
			if (interactive) mc.getWorld().publishIncomingSurfaceScenery(x, z, revision, complete);
			if (mudclient.SURFACE_SCENERY_DRAW) mc.stageSurfaceSceneryDraw(x, z, cell.band, complete);
		}
	}

	private void sendLayeredTerrainStageReady(
		final int protocolVersion,
		final int stageSequence,
		final int contextSequence,
		final String worldSpace,
		final int logicalLevel,
		final NativeLayeredTerrainSnapshot terrain) {
		if (terrain == null || clientStream == null) {
			throw new IllegalStateException(
				"Terrain stage receipt has no resident terrain");
		}
		beginBrowserAwareTerrainReceipt(Opcodes.Out.LAYERED_TERRAIN_STAGE_READY.getOpcode());
		clientStream.bufferBits.putByte(protocolVersion);
		clientStream.bufferBits.putInt(stageSequence);
		clientStream.bufferBits.putInt(contextSequence);
		clientStream.bufferBits.putString(worldSpace);
		clientStream.bufferBits.putInt(logicalLevel);
		clientStream.bufferBits.putInt(terrain.getCurrentChunkX());
		clientStream.bufferBits.putInt(terrain.getCurrentChunkY());
		clientStream.bufferBits.putString(terrain.getManifestSha256());
		clientStream.finishPacket();
	}

	private void updateWorldEditor() {
		int type=packetsIncoming.getByte()&0xff, version=packetsIncoming.getByte()&0xff, sequence=packetsIncoming.get32();
		if(version!=1||mc.worldEditorInterface==null||Config.isAndroid())return;
		if(type==1){mc.worldEditorInterface.open(packetsIncoming.getLong(0),sequence);return;}
		if(type==2){mc.worldEditorInterface.closeFromServer();return;}
		if(type==8){int fieldMask=packetsIncoming.getByte()&0xff,count=packetsIncoming.getByte()&0xff;
			if(count<1||count>64){mc.worldEditorInterface.showError("Server returned an invalid terrain stroke size.");return;}
			int[][] tiles=new int[count][15];boolean[] projectiles=new boolean[count];
			for(int i=0;i<count;i++){int[] tile=tiles[i];tile[0]=packetsIncoming.getShort();tile[1]=packetsIncoming.getShort();tile[2]=packetsIncoming.getByte();
				tile[3]=packetsIncoming.getShort();tile[4]=packetsIncoming.getShort();tile[5]=packetsIncoming.getByte()&0xff;tile[6]=packetsIncoming.getByte()&0xff;
				tile[7]=packetsIncoming.getByte()&0xff;tile[8]=packetsIncoming.getByte()&0xff;tile[9]=packetsIncoming.getByte()&0xff;tile[10]=packetsIncoming.getByte()&0xff;
				tile[11]=packetsIncoming.getByte()&0xff;tile[12]=packetsIncoming.getByte()&0xff;tile[13]=packetsIncoming.get32();tile[14]=packetsIncoming.getShort()&0xffff;
				projectiles[i]=packetsIncoming.getByte()!=0;}
			mc.worldEditorInterface.acceptTerrainStroke(sequence,fieldMask,tiles,projectiles,packetsIncoming.readString());return;}
		if(type==3||type==7){int x=packetsIncoming.getShort(),y=packetsIncoming.getShort(),plane=packetsIncoming.getByte();
			int sx=packetsIncoming.getShort(),sy=packetsIncoming.getShort(),lx=packetsIncoming.getByte()&0xff,ly=packetsIncoming.getByte()&0xff;
			int elev=packetsIncoming.getByte()&0xff,texture=packetsIncoming.getByte()&0xff,overlay=packetsIncoming.getByte()&0xff,roof=packetsIncoming.getByte()&0xff;
			int hw=packetsIncoming.getByte()&0xff,vw=packetsIncoming.getByte()&0xff,diag=packetsIncoming.get32(),collision=packetsIncoming.getShort()&0xffff;
			boolean projectile=packetsIncoming.getByte()!=0,copied=packetsIncoming.getByte()!=0;
			int fieldMask=type==7?packetsIncoming.getByte()&0xff:0;
			String definitions=packetsIncoming.readString();
			if(type==7)mc.worldEditorInterface.acceptTerrainPaint(sequence,x,y,plane,sx,sy,lx,ly,elev,texture,overlay,roof,hw,vw,diag,collision,projectile,fieldMask,definitions);
			else mc.worldEditorInterface.showTerrain(sequence,x,y,plane,sx,sy,lx,ly,elev,texture,overlay,roof,hw,vw,diag,collision,projectile,copied,definitions);return;}
		String message=packetsIncoming.readString();if(sequence>0)mc.worldEditorInterface.setSequence(sequence);
		if(type==6)mc.worldEditorInterface.showError(message);else mc.worldEditorInterface.showInfo(type,message);
	}

	private void updateActivePotionEffects(int length) {
		int payloadLength = Math.max(0, length - packetsIncoming.packetEnd);
		byte[] payload = new byte[payloadLength];
		packetsIncoming.readBytes(payloadLength, payload);
		mc.replaceActiveStatuses(ActiveStatusPacketDecoder.decode(payload));
	}

    private void updateClericSpellbook(int length) {
        int payloadLength=Math.max(0,length-packetsIncoming.packetEnd);
        byte[] payload=new byte[payloadLength];packetsIncoming.readBytes(payloadLength,payload);
        try { mc.replaceClericSpellbook(ClericSpellbookCatalog.SCHEMA_VERSION,ClericSpellbookPacketDecoder.decode(payload)); }
        catch(IllegalArgumentException invalid){mc.clearClericSpellbook();System.out.println("Rejected Cleric catalog: "+invalid.getMessage());}
    }

	public final void handlePacket2(int opcode, int length) {
		try {

			// Show Other Players
			if (opcode == 191) showOtherPlayers(length);

				// Show Game Objects
			else if (opcode == 48) showGameObjects(length);

				// Inventory items
			else if (opcode == 53) updateInventory(length);

				//All Equipment sent
			else if (opcode == 254) updateEquipment(length);

				//Only update one slot
			else if (opcode == 255) updateEquipmentSlot(length);

				// Show Walls
			else if (opcode == 91) showWalls(length);

				// Show NPCs
			else if (opcode == 79) showNPCs(length);

				// NPC Appearances
			else if (opcode == 104) updateNPCAppearances();

				// Show Options Menu
			else if (opcode == 245) showOptionsMenu(length);

				// Load Area
			else if (opcode == 25) loadArea();

				// Load Stats and Experience
			else if (opcode == 156) {
				loadStats();
				loadExperience();
				loadQuestPoints();
				mc.updateQuestRewards();
				// Set Death Screen Timeout
			} else if (opcode == 83) mc.setDeathScreenTimeout(250);

				// Generate Object/Ground Items/Walls Counts
			else if (opcode == 211) generateCounts(length);

				// Appearance Change Menu
			else if (opcode == 59) mc.setShowAppearanceChange(true);

				// Trade Request
			else if (opcode == 92) showTradeDialog(length);

				// Confirm Trade
			else if (opcode == 128) setTradeConfirmed();

				// Trade Recipient Accept or Decline
			else if (opcode == 162) tradeRecipientDecision();

				// Close Shop Dialog
			else if (opcode == 137) mc.setShowDialogShop(false);

			else if (opcode == 139) mc.setPrayerBook(packetsIncoming.getUnsignedByte());

			else if (opcode == 145) mc.setCurrentDevotionHalfOfferingUnits(readSignedShort());

				// Trade Accept or Decline (Self)
			else if (opcode == 15) tradeSelfDecision();

				// Options Menu Settings
			else if (opcode == 240) updateOptionsMenuSettings(length);

			else if (opcode == 206) togglePrayer(length);

			else if (opcode == 232) mc.setShowContactDialogue(true);

			else if (opcode == 224) mc.setShowRecoveryDialogue(true);

				// Quest Stage Update
			else if (opcode == 5) {
				updateQuestStage();
				mc.updateQuestCommandOptions();
			}

			// Show Bank
			else if (opcode == 42) showBank(length);

				// Remove inventory item
			else if (opcode == 123) removeInventoryItem();

				// Update Experience
			else if (opcode == 33) updateIndividualExperience();

				// Close Duel Dialog
			else if (opcode == 225) closeDuelDialog();

				// Confirm and Complete Trade
			else if (opcode == 20) confirmTrade();

				// Show Duel Items
			else if (opcode == 6) showDuelItems();

				// Toggle Duel Setting
			else if (opcode == 30) toggleDuelSetting();

				// Update Bank
			else if (opcode == 249) updateBank();

				// Update Inventory
			else if (opcode == 90) updateInventoryItem(length);

				// Experience Updates & Notification
			else if (opcode == 159) updateExperience();

			// Custom per-player receipt; expanded inventory never relies on the
			// historical mudclient-69 size packet.
			else if (opcode == 160) updateInventoryCapacity();

				// Duel confirm / deny
			else if (opcode == 210) duelDecision();

				// Show Duel Confirm Dialog
			else if (opcode == 172) showDuelConfirmDialog();

				// Play Sound
			else if (opcode == 204) playSound();

				// Show Log In Dialog
			else if (opcode == 182) showLoginDialog(length);

				// Show Server Message Dialog
			else if (opcode == 222) showServerMessageDialog();

				// Show Sleep Screen
			else if (opcode == 117) showSleepScreen(length);

				// Not Sleeping
			else if (opcode == 84) {
				mc.setIsSleeping(false);
				if (isAndroid() && osConfig.F_SHOWING_KEYBOARD) {
					mc.clientPort.closeKeyboard();
				}
			}

				// Wrong Sleep Word
			else if (opcode == 194) mc.setSleepingStatusText("Incorrect - Please wait...");

				// System Update Timer
			else if (opcode == 52) mc.setSystemUpdate(packetsIncoming.getShort() * 32);

				// Elixir Timer
			else if (opcode == 54 && Config.S_WANT_EXPERIENCE_ELIXIRS)
				mc.setElixirTimer(packetsIncoming.getShort() * 32);

				// Sleeping Menu Fatigue
			else if (opcode == 244) {
				mc.setFatigueSleeping(packetsIncoming.getShort());
				mc.setFatigueSleepingAuthentic(packetsIncoming.getShort());
			}

				// Total Fatigue
			else if (opcode == 114) {
				mc.setStatFatigue(packetsIncoming.getShort());
				mc.setStatFatigueAuthentic(packetsIncoming.getShort());
			}

				// Kills2
			else if (opcode == 147) {
				mc.setStatKills2(packetsIncoming.get32());
				mc.setLastNpcKilledId(packetsIncoming.get32());
				mc.setStatKills3(packetsIncoming.get32());
			}

			else if (opcode == 148) // Set OpenPK Points
				mc.setPoints(packetsIncoming.getLong(0));

			else if (opcode == 98)
				mc.setExpShared(packetsIncoming.getShort());

			else if (opcode == 140)
				mc.setPetFatigue(packetsIncoming.getShort());

				// Server Message Input (Second Style)
			else if (opcode == 89) showServerMessageDialogTwo();

				// Teleport Bubbles
			else if (opcode == 36) drawTeleportBubbles();

				// Duel Acceptance
			else if (opcode == 253) duelOpponentDecision();

				// Drop Item
			else if (opcode == 123) removeItem();

				// Open Duel Dialog
			else if (opcode == 176) beginDuelOptions();

				// Bank Dialog
			else if (opcode == 203) mc.setShowDialogBank(false);

				// Shop Dialog
			else if (opcode == 101) showShopDialog(length);

			    // OpenPK gp exchange
			else if (opcode == 144) showPointsToGp();

				// Trade Dialog Update
			else if (opcode == 97) updateTradeDialog();

				// Equipment Stats
			else if (opcode == 153) updateEquipmentStats(length);

				// Hide Options Menu
			else if (opcode == 252) mc.setOptionsMenuShow(false);

				// Draw Nearby Players
			else if (opcode == 234) drawNearbyPlayers();

				// Inside Tutorial
			else if (opcode == 111) {
				mc.setInsideTutorial(packetsIncoming.getUnsignedByte() != 0);
				if (packetsIncoming.packetEnd < length && packetsIncoming.getUnsignedByte() == 1) {
					mc.faceTutorialArrivalCameraNorth();
				}
			}

				// Inside Black Hole
			else if (opcode == 115) mc.setInsideBlackHole(packetsIncoming.getUnsignedByte() != 0);

				// Draw Ground Items
			else if (opcode == 99) drawGroundItems(length);

				//toggle experience freeze
			else if (opcode == 34) mc.toggleExperienceFreeze(packetsIncoming.getByte());

			    //sync combat style with server (needed to compensate for network errors)
			else if (opcode == 129) gotCombatStylePacket();

				// sync unlocked hair/skin/clothing colours & styles
			else if (opcode == 250) gotUnlockedPlayerAppearancesPacket();

			else handleUnknownPacket(opcode);

		} catch (RuntimeException var17) {
			if(browserStagedPacket)throw var17;
			String var5 = "T2 - " + opcode + " - " + length + " rx:" + mc.getLocalPlayerX() + " ry:" + mc.getLocalPlayerZ()
				+ " num3l:" + mc.getGameObjectInstanceCount() + " - ";

			for (int var6 = 0; length > var6 && var6 < 50; ++var6) {
				var5 = var5 + packetsIncoming.getByte() + ",";
			}
			var17.printStackTrace();
			mc.closeConnection(true);
		}
	}

	private void handleUnknownPacket(int opcode) {
		this.mc.showMessage(false, null,
			"Unknown opcode " + opcode + " received. You may need to update your client.", MessageType.GAME, 0,
			null);
	}

	private void createNPC() {
		int id = packetsIncoming.getShort();

		String name = packetsIncoming.readString();
		String description = packetsIncoming.readString();

		String optionCommand = "";
		int commandLength = packetsIncoming.getByte() & 0xff;
		if (commandLength > 0) {
			optionCommand = packetsIncoming.readString();
		}

		int attack = packetsIncoming.getByte() & 0xff;
		int strength = packetsIncoming.getByte() & 0xff;
		int defense = packetsIncoming.getByte() & 0xff;
		int hits = packetsIncoming.getByte() & 0xff;
		boolean attackable = packetsIncoming.getByte() == 1;

		int spriteCount = packetsIncoming.getByte() & 0xff;
		int[] sprites = new int[spriteCount];
		for (int c = 0; c < spriteCount; c++) {
			sprites[c] = packetsIncoming.get32();
		}
		for (int c = spriteCount; c < 12; c++)
			sprites[c] = 0;

		int hairColour = packetsIncoming.get32();
		int topColour = packetsIncoming.get32();
		int bottomColour = packetsIncoming.get32();
		int skinColour = packetsIncoming.get32();

		int camera1 = packetsIncoming.getShort();
		int camera2 = packetsIncoming.getShort();

		int walkModel = packetsIncoming.getByte() & 0xff;
		int combatModel = packetsIncoming.getByte() & 0xff;
		int combatSprite = packetsIncoming.getByte() & 0xff;
		com.openrsc.client.entityhandling.defs.NPCDef newNpc = new com.openrsc.client.entityhandling.defs.NPCDef(name, description, optionCommand, attack, strength, hits, defense,
			attackable, sprites, hairColour, topColour, bottomColour, skinColour, camera1, camera2,
			walkModel, combatModel, combatSprite, id);
		com.openrsc.client.entityhandling.EntityHandler.setRuntimeNpcDefinition(id, newNpc);
	}

	private void updateBatchProgression() {
		/* Progress bar */
		int actionType = packetsIncoming.getByte() & 0xff;
		if (actionType == 4) {
			int itemId = packetsIncoming.getShort();
			int delayMillis = packetsIncoming.getShort();
			mc.startActionProgressBar(itemId, delayMillis);
			return;
		}
		if (actionType == 5) {
			mc.completeActionProgressBar();
			return;
		}
		if (actionType == 6) {
			mc.doSkillInterface.startCraftingProgress(packetsIncoming.getShort(), packetsIncoming.getByte() & 0xff);
			return;
		}
		if (actionType == 7) {
			mc.doSkillInterface.updateCraftingProgress(packetsIncoming.getByte() & 0xff);
			return;
		}
		if (actionType == 8) {
			mc.doSkillInterface.clearCraftingProgress();
			return;
		}
		if (actionType == 9) {
			mc.doSkillInterface.timeCraftingProgressStep(packetsIncoming.get32());
			return;
		}
		if (!Config.C_BATCH_PROGRESS_BAR) {
			mc.hideBatchProgressBar();
			return;
		}
		if (actionType == 1) {
			int delay = packetsIncoming.getShort();
			int repeatFor = packetsIncoming.getByte() & 0xff;
			mc.initializeBatchProgressVariables(repeatFor, delay);
			mc.showBatchProgressBar();
		}
		else if (actionType == 2) {
			mc.resetBatchProgressBar();
		}
		else if (actionType == 3) {
			int repeat = packetsIncoming.getByte() & 0xff;
			mc.updateBatchProgressBar(repeat);
		}
	}

	private void displayBankPin() {
		int action = packetsIncoming.getByte();
		if (action == 1) {
			mc.showBankPinInterface();
		} else if (action == 0) {
			mc.hideBankPinInterface();
		}
	}

	private void updateProductionInterface(int packetLength) {
		int interfaceId = packetsIncoming.getByte() & 0xff;
		int actionId = packetsIncoming.getByte() & 0xff;
		if (actionId == 1) {
			mc.doSkillInterface.closeProductionInterface();
			return;
		}

		String title = packetsIncoming.readString();
		int inputItemId = packetsIncoming.getShort();
		int resourceAmount = packetsIncoming.get32();
		int selectedRecipeId = packetsIncoming.getShort();
		int quantity = packetsIncoming.get32();
		int count = packetsIncoming.getByte() & 0xff;
		int[] itemIds = new int[count];
		int[] requiredLevels = new int[count];
		int[] inputAmounts = new int[count];
		int[] outputAmounts = new int[count];
		int[] flags = new int[count];
		int[][] ingredientItemIds = new int[count][];
		int[][] ingredientFallbackItemIds = new int[count][];
		int[][] ingredientAmounts = new int[count][];
		for (int i = 0; i < count; i++) {
			itemIds[i] = packetsIncoming.getShort();
			requiredLevels[i] = packetsIncoming.getShort();
			inputAmounts[i] = packetsIncoming.getShort();
			outputAmounts[i] = packetsIncoming.getShort();
			flags[i] = packetsIncoming.getByte() & 0xff;
			int ingredientCount = packetsIncoming.getByte() & 0xff;
			ingredientItemIds[i] = new int[ingredientCount];
			ingredientFallbackItemIds[i] = new int[ingredientCount];
			ingredientAmounts[i] = new int[ingredientCount];
			for (int j = 0; j < ingredientCount; j++) {
				ingredientItemIds[i][j] = packetsIncoming.getShort();
				ingredientFallbackItemIds[i][j] = packetsIncoming.getShort();
				ingredientAmounts[i][j] = packetsIncoming.getShort();
			}
		}
		int uiFlags = packetsIncoming.packetEnd < packetLength
			? packetsIncoming.getByte() & 0xff : 0;
		int pointCount = packetsIncoming.packetEnd < packetLength ? packetsIncoming.getByte() & 0xff : 0;
		int[] pointCodes = new int[pointCount];
		int[] pointBalances = new int[pointCount];
		for (int i = 0; i < pointCount; i++) {
			pointCodes[i] = packetsIncoming.getByte() & 0xff;
			pointBalances[i] = packetsIncoming.get32();
		}
		int[][] pointCostCodes = new int[count][];
		int[][] pointCostAmounts = new int[count][];
		int[] stockAmounts = new int[count];
		for (int i = 0; i < count; i++) {
			int pointCostCount = packetsIncoming.packetEnd < packetLength ? packetsIncoming.getByte() & 0xff : 0;
			pointCostCodes[i] = new int[pointCostCount];
			pointCostAmounts[i] = new int[pointCostCount];
			for (int j = 0; j < pointCostCount; j++) {
				pointCostCodes[i][j] = packetsIncoming.getByte() & 0xff;
				pointCostAmounts[i][j] = packetsIncoming.get32();
			}
			int stock = packetsIncoming.packetEnd < packetLength ? packetsIncoming.getShort() : 0xffff;
			stockAmounts[i] = stock == 0xffff ? -1 : stock;
		}
		int tabCount = packetsIncoming.packetEnd < packetLength ? packetsIncoming.getUnsignedByte() : 0;
		int selectedTab = tabCount > 0 ? packetsIncoming.getUnsignedByte() : 0;
		String[] shopTabs = new String[tabCount];
		for (int i = 0; i < tabCount; i++) shopTabs[i] = packetsIncoming.readString();
		mc.doSkillInterface.openProductionInterface(interfaceId, title, inputItemId, resourceAmount, selectedRecipeId, quantity,
			itemIds, requiredLevels, inputAmounts, outputAmounts, flags,
			ingredientItemIds, ingredientFallbackItemIds, ingredientAmounts, uiFlags,
			pointCodes, pointBalances, pointCostCodes, pointCostAmounts, stockAmounts, shopTabs, selectedTab);
	}

	private void setIronmanOptions() {
		int p = packetsIncoming.getByte();
		int iAction = packetsIncoming.getByte();
		if (iAction == 0) {
			mc.getIronmanInterface().setIronManMode(packetsIncoming.getByte());
			mc.getIronmanInterface().setIronManRestriction(packetsIncoming.getByte());
		} else if (iAction == 1) {
			mc.getIronmanInterface().setVisible(true);
		} else if (iAction == 2) {
			mc.getIronmanInterface().setVisible(false);
		}
	}

	private void updateAuctionHouse() {
		int packetType = packetsIncoming.getByte() & 0xff;
		if (packetType == 0) { // start receiving items
			mc.getAuctionHouse().resetAuctionItems();
		} else if (packetType == 1 || packetType == 2) { // read items
			int auctionItemCount = packetsIncoming.getShort();
			for (int i = 0; i < auctionItemCount; i++) {
				int auctionID = packetsIncoming.get32();
				int itemID = packetsIncoming.get32();
				int amount = packetsIncoming.get32();
				int price = packetsIncoming.get32();
				String seller = "";
				boolean isMyItem = packetsIncoming.getByte() == 1;
				if (isMyItem) {
					seller = mc.getLocalPlayer().displayName;
				} else {
					seller = packetsIncoming.readString();
				}
				int hoursLeft = packetsIncoming.getByte();
				int balance = packetType == 2 ? packetsIncoming.getShort() : 65535;
				mc.getAuctionHouse().addAuction(auctionID, itemID, amount, price, seller, hoursLeft, balance == 65535 ? null : balance);
			}
			mc.getAuctionHouse().setVisible(true);
		}
	}

	private void refreshOnlineList(int length) {
		if (length - packetsIncoming.packetEnd < 2) return;
		int count = packetsIncoming.getShort();
		if (count < 0 || count > (length - packetsIncoming.packetEnd) / 6) return;
		List<OnlinePlayerEntry> players = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			String name = readOnlineListString(length);
			if (name == null || length - packetsIncoming.packetEnd < 4) return;
			int crown = packetsIncoming.get32();
			String location = readOnlineListString(length);
			if (location == null) return;
			players.add(new OnlinePlayerEntry(name, crown, location));
		}
		if (packetsIncoming.packetEnd == length) {
			mc.getOnlineList().reset();
			for (OnlinePlayerEntry player : players) {
				mc.getOnlineList().addOnlineUser(player.name, player.crown, player.location);
			}
			mc.getOnlineList().setVisible(true);
		} else if (length - packetsIncoming.packetEnd == 1 && packetsIncoming.getUnsignedByte() == 1) {
			mc.receiveOnlineSidebar(players);
		}
	}

	private String readOnlineListString(int length) {
		for (int i = packetsIncoming.packetEnd; i < length; i++) {
			if (packetsIncoming.dataBuffer[i] == 10) return packetsIncoming.readString();
		}
		return null;
	}

	private void fishingTrawlerUpdate() {
		int action = packetsIncoming.getByte();
		// The custom server prefixes Trawler actions with interface ID 6.
		if (action == 6) action = packetsIncoming.getByte();
		switch (action) {
			case 0:
				mc.getFishingTrawlerInterface().show();
				break;
			case 1:
				mc.getFishingTrawlerInterface().setVariables(packetsIncoming.getShort(), packetsIncoming.getShort(),
					packetsIncoming.getByte(), packetsIncoming.getByte() == 1);
				break;
			case 2:
				mc.getFishingTrawlerInterface().hide();
				break;
		}
	}

	private void updateClan() {
		int actionType = packetsIncoming.getByte();
		//Clan clan = new Clan(mc);
		switch (actionType) {
			case 0: // Send clan
				mc.clan.setClanName(packetsIncoming.readString());
				mc.clan.setClanTag(packetsIncoming.readString());
				mc.clan.setClanLeaderUsername(packetsIncoming.readString());
				boolean isLeader = packetsIncoming.getByte() == 1;
				mc.clan.setClanLeader(isLeader);
				SocialLists.clanListCount = packetsIncoming.getByte();
				for (int id = 0; id < SocialLists.clanListCount; id++) {
					mc.clan.username[id] = packetsIncoming.readString();
					mc.clan.clanRank[id] = packetsIncoming.getByte();
					mc.clan.onlineClanMember[id] = packetsIncoming.getByte();
				}
				mc.clan.putClan(true);

				break;
			case 1: // Leave clan
				mc.clan.putClan(false);
				mc.clan.update();
				break;
			case 2: // Sent invitation
				mc.clan.getClanInterface().initializeInvite(packetsIncoming.readString(), packetsIncoming.readString());
				break;
			case 3: // Settings
				mc.clan.setClanSetting(0, packetsIncoming.getByte());
				mc.clan.setClanSetting(1, packetsIncoming.getByte());
				mc.clan.setClanSetting(2, packetsIncoming.getByte());
				mc.clan.allowed[0] = packetsIncoming.getByte() == 1;
				mc.clan.allowed[1] = packetsIncoming.getByte() == 1;
				break;
			case 4: // Clan search visual
				mc.clan.getClanInterface().resetClans();
				int clanCount = packetsIncoming.getShort();
				for (int i = 0; i < clanCount; i++) {
					int clanID = packetsIncoming.getShort();
					String clanName = packetsIncoming.readString();
					String clanTag = packetsIncoming.readString();
					int members = packetsIncoming.getByte();
					int canJoin = packetsIncoming.getByte();
					int clanPoints = packetsIncoming.get32();
					int clanRank = packetsIncoming.getShort();
					mc.clan.getClanInterface().addClan(clanID, clanName, clanTag, members, canJoin, clanPoints, clanRank);
				}
				break;
		}
	}

	private void updateParty() {
		int actionType = packetsIncoming.getByte();
		switch (actionType) {
			case 0: // Send party
				mc.party.setPartyLeaderUsername(packetsIncoming.readString());
				boolean isLeader = packetsIncoming.getByte() == 1;
				mc.party.setPartyLeader(isLeader);
				SocialLists.partyListCount = packetsIncoming.getByte();
				for (int id = 0; id < SocialLists.partyListCount; id++) {
					mc.party.username[id] = packetsIncoming.readString();
					mc.party.partyRank[id] = packetsIncoming.getByte();
					mc.party.onlinePartyMember[id] = packetsIncoming.getByte();
					mc.party.curHp[id] = packetsIncoming.getByte();
					mc.party.maxHp[id] = packetsIncoming.getByte();
					mc.party.cbLvl[id] = packetsIncoming.getByte();
					mc.party.skull[id] = packetsIncoming.getByte();
					mc.party.pMemD[id] = packetsIncoming.getByte();
					mc.party.shareLoot[id] = packetsIncoming.getByte();
					mc.party.partyMembersTotal[id] = packetsIncoming.getByte();
					mc.party.inCombat[id] = packetsIncoming.getByte();
					mc.party.shareExp[id] = packetsIncoming.getByte();
					mc.party.expShared[id] = packetsIncoming.getLong(0);
				}
				mc.party.putParty(true);
				break;
			case 1: // Leave party
				mc.party.putParty(false);
				mc.party.update();
				break;
			case 2: // Sent invitation
				mc.party.getPartyInterface().initializeInvite(packetsIncoming.readString(), packetsIncoming.readString());
				break;
			case 3: // Settings
				mc.party.setPartySetting(0, packetsIncoming.getByte());
				mc.party.setPartySetting(1, packetsIncoming.getByte());
				mc.party.setPartySetting(2, packetsIncoming.getByte());
				mc.party.allowed[0] = packetsIncoming.getByte() == 1;
				mc.party.allowed[1] = packetsIncoming.getByte() == 1;
				break;
			case 4: // Party search visual
				mc.party.getPartyInterface().resetPartys();
				int partyCount = packetsIncoming.getShort();
				for (int i = 0; i < partyCount; i++) {
					int partyID = packetsIncoming.getShort();
					int members = packetsIncoming.getByte();
					int canJoin = packetsIncoming.getByte();
					int partyPoints = packetsIncoming.get32();
					int partyRank = packetsIncoming.getShort();
					mc.party.getPartyInterface().addParty(partyID, members, canJoin, partyPoints, partyRank);
				}
				break;
		}
	}

	private void announceKill() {
		if (!Config.S_WANT_KILL_FEED) return;
		String killed = packetsIncoming.readString();
		String killer = packetsIncoming.readString();
		int killType = packetsIncoming.get32();
		mudclient.killQueue.addKill(new KillAnnouncer(killer, killed, killType));
	}

	private void showMessage() {
		int crown = packetsIncoming.get32();
		MessageType type = MessageType.lookup(packetsIncoming.getUnsignedByte());
		int messageType = packetsIncoming.getUnsignedByte();
		String message = packetsIncoming.readString();
		String sender = null;
		String clan = null;
		String colour = null;
		if ((messageType & 1) != 0) {
			sender = packetsIncoming.readString();
			clan = packetsIncoming.readString();
		}
		if ((messageType & 2) != 0) {
			colour = packetsIncoming.readString();
		}

		if (mc.worldEditorInterface != null) {
			mc.worldEditorInterface.observeGameMessage(message);
		}
		if (type == MessageType.GAME && sender == null) {
			mc.receivePasswordChangeMessage(message);
			if (mc.getAuctionHouse() != null) mc.getAuctionHouse().showStatus(message);
		}
		// Why is clan being sent into former name?
		mc.showMessage(true, sender, message, type, crown, clan, colour);
	}

	private void sendConnectionMessage() {
		String currentName = packetsIncoming.readString();
		String formerName = packetsIncoming.readString();
		int onlineStatus = packetsIncoming.getUnsignedByte();
		boolean rename = (onlineStatus & 1) != 0;
		boolean online = (4 & onlineStatus) != 0;
		String world = null;
		if (online) {
			world = packetsIncoming.readString();
		}
		for (int i = 0; i < SocialLists.friendListCount; ++i) {
			if (!rename) {
				if (SocialLists.friendList[i].equals(currentName)) {
					if (SocialLists.friendListWorld[i] == null && online) {
						mc.showMessage(false, null, currentName + " has logged in",
							MessageType.FRIEND_STATUS, 0, null);
					}

					if (null != SocialLists.friendListWorld[i] && !online) {
						mc.showMessage(false, null, currentName + " has logged out",
							MessageType.FRIEND_STATUS, 0, null);
					}

					SocialLists.friendListOld[i] = formerName;
					SocialLists.friendListWorld[i] = world;
					SocialLists.friendListOnlineStatus[i] = onlineStatus;
					mc.sortOnlineFriendsList();
					return;
				}
			} else if (SocialLists.friendList[i].equals(formerName)) {
				if (SocialLists.friendListWorld[i] == null && online) {
					mc.showMessage(false, null, currentName + " has logged in",
						MessageType.FRIEND_STATUS, 0, null);
				}

				if (SocialLists.friendListWorld[i] != null && !online) {
					mc.showMessage(false, null, currentName + " has logged out",
						MessageType.FRIEND_STATUS, 0, null);
				}

				SocialLists.friendList[i] = currentName;
				SocialLists.friendListOld[i] = formerName;
				SocialLists.friendListWorld[i] = world;
				SocialLists.friendListOnlineStatus[i] = onlineStatus;
				mc.sortOnlineFriendsList();
				return;
			}
		}

		if (rename) {
			System.out.println("Error: friend display name change packet received, but old name \'" + formerName
				+ "\' is not on friend list");
			return;
		}

		SocialLists.ensureFriendCapacity(SocialLists.friendListCount + 1);
		SocialLists.friendList[SocialLists.friendListCount] = currentName;
		SocialLists.friendListOld[SocialLists.friendListCount] = formerName;
		SocialLists.friendListWorld[SocialLists.friendListCount] = world;
		SocialLists.friendListOnlineStatus[SocialLists.friendListCount] = onlineStatus;
		++SocialLists.friendListCount;
		mc.sortOnlineFriendsList();
	}

	private void ignoreListNameChangeFailure() {
		String arg0 = packetsIncoming.readString();
		String replace = packetsIncoming.readString();
		if (replace.length() == 0) {
			replace = arg0;
		}

		String arg1 = packetsIncoming.readString();
		String find = packetsIncoming.readString();
		if (find.length() == 0) {
			find = arg0;
		}

		boolean rename = packetsIncoming.getUnsignedByte() == 1;

		for (int j = 0; j < SocialLists.ignoreListCount; ++j) {
			if (rename) {
				if (SocialLists.ignoreList[j].equals(find)) {
					SocialLists.ignoreListArg0[j] = arg0;
					SocialLists.ignoreList[j] = replace;
					SocialLists.ignoreListArg1[j] = arg1;
					SocialLists.ignoreListOld[j] = find;
					return;
				}
			} else if (SocialLists.ignoreList[j].equals(replace)) {
				return;
			}
		}

		if (rename) {
			System.out.println("Error: ignore display name change packet received, but old name \'" + find
				+ "\' is not on ignore list");
			return;
		}

		SocialLists.ensureIgnoreCapacity(SocialLists.ignoreListCount + 1);
		SocialLists.ignoreListArg0[SocialLists.ignoreListCount] = arg0;
		SocialLists.ignoreList[SocialLists.ignoreListCount] = replace;
		SocialLists.ignoreListArg1[SocialLists.ignoreListCount] = arg1;
		SocialLists.ignoreListOld[SocialLists.ignoreListCount] = find;
		++SocialLists.ignoreListCount;
	}

	private void updateIgnoreList() {
		SocialLists.ignoreListCount = packetsIncoming.getShort();
		SocialLists.ensureIgnoreCapacity(SocialLists.ignoreListCount);

		for (int var4 = 0; var4 < SocialLists.ignoreListCount; ++var4) {
			SocialLists.ignoreListArg0[var4] = packetsIncoming.readString();
			SocialLists.ignoreList[var4] = packetsIncoming.readString();
			SocialLists.ignoreListArg1[var4] = packetsIncoming.readString();
			SocialLists.ignoreListOld[var4] = packetsIncoming.readString();
		}
	}

	private void updateChatBlockSettings() {
		mc.setBlockChat(packetsIncoming.getUnsignedByte());
		mc.setBlockPrivate(packetsIncoming.getUnsignedByte());
		mc.setBlockTrade(packetsIncoming.getUnsignedByte());
		mc.setBlockDuel(packetsIncoming.getUnsignedByte());
	}

	private void receivePrivateMessage() {
		String sender = packetsIncoming.readString();
		String formerName = packetsIncoming.readString();
		int icon = packetsIncoming.get32();
		String message = RSBufferUtils.getEncryptedString(packetsIncoming);
		mc.showMessage(true, sender, message, MessageType.PRIVATE_RECIEVE, icon, formerName);
	}

	private void sendPrivateMessage() {
		String var13 = packetsIncoming.readString();
		String var14 = RSBufferUtils.getEncryptedString(packetsIncoming);
		mc.showMessage(false, var13, var14, MessageType.PRIVATE_SEND, 0, var13);
	}

	private void setServerConfiguration(int length) {
		mc.onlineSidebarSupported = false;
		mc.deathItemsSupported = false;
		Properties props = new Properties();
		String serverName, serverNameWelcome, welcomeText;
		int playerLevelLimit, spawnAuctionNpcs, spawnIronManNpcs;
		int showFloatingNametags, wantClans, wantKillFeed, fogToggle;
		int groundItemToggle, autoMessageSwitchToggle, batchProgression;
		int sideMenuToggle, inventoryCountToggle, zoomViewToggle;
		int menuCombatStyleToggle, fightmodeSelectorToggle, experienceCounterToggle;
		int experienceDropsToggle, itemsOnDeathMenu, showRoofToggle, showUndergroundFlickerToggle, wantHideIp, wantRemember;
		int wantGlobalChat, wantSkillMenus, wantQuestMenus, wantQuestStartedIndicator, maxWalkingSpeed;
		int wantExperienceElixirs, wantKeyboardShortcuts, wantMembers, displayLogoSprite;
		int wantCustomBanks, wantBankPins, wantBankNotes, wantCertDeposit, customFiremaking;
		int wantDropX, wantExpInfo, wantWoodcuttingGuild, wantFixedOverheadChat, wantPets, showUnidentifiedHerbNames;
		int wantDecanting, wantCertsToBank, wantCustomRankDisplay, wantRightClickBank, wantPlayerCommands;
		int getFPS, wantEmail, wantRegistrationLimit, allowResize, lenientContactDetails, wantFatigue, wantCustomSprites;
		int fishingSpotsDepletable, improvedItemObjectNames, wantRunecraft, wantCustomLandscape, wantEquipmentTab;
		int wantBankPresets, wantParties, miningRocksExtended, movePerFrame, wantLeftclickWebs, npcKillCounters;
		int wantCustomUI, wantGlobalFriend, characterCreationMode, skillingExpRate, wantHarvesting, hideLoginBox;
		int globalFriendChat, wantRightClickTrade, featuresSleep, wantExtendedCatsBehavior, wantCertAsNotes, wantOpenPkPoints, openPkPointsToGpRatio, wantOpenPkPresets;
		int disableMinimapRotation, allowBeardedLadies, prideMonth, groundItemNames, wantNatureRuneProtection;
		int wantHiscores;

		String logoSpriteID;

		if (!mc.gotInitialConfigs) {
			serverName = this.getClientStream().readString(); // 1
			serverNameWelcome = this.getClientStream().readString(); // 2
			playerLevelLimit = this.getClientStream().getUnsignedByte(); // 3
			spawnAuctionNpcs = this.getClientStream().getUnsignedByte(); // 4
			spawnIronManNpcs = this.getClientStream().getUnsignedByte(); // 5
			showFloatingNametags = this.getClientStream().getUnsignedByte(); // 6
			wantClans = this.getClientStream().getUnsignedByte(); // 7
			wantKillFeed = this.getClientStream().getUnsignedByte(); // 8
			fogToggle = this.getClientStream().getUnsignedByte(); // 9
			groundItemToggle = this.getClientStream().getUnsignedByte(); // 10
			autoMessageSwitchToggle = this.getClientStream().getUnsignedByte(); // 11
			batchProgression = this.getClientStream().getUnsignedByte(); // 12
			sideMenuToggle = this.getClientStream().getUnsignedByte(); // 13
			inventoryCountToggle = this.getClientStream().getUnsignedByte(); // 14
			zoomViewToggle = this.getClientStream().getUnsignedByte(); // 15
			menuCombatStyleToggle = this.getClientStream().getUnsignedByte(); // 16
			fightmodeSelectorToggle = this.getClientStream().getUnsignedByte(); // 17
			experienceCounterToggle = this.getClientStream().getUnsignedByte(); // 18
			experienceDropsToggle = this.getClientStream().getUnsignedByte(); // 19
			itemsOnDeathMenu = this.getClientStream().getUnsignedByte(); // 20
			showRoofToggle = this.getClientStream().getUnsignedByte(); // 21
			wantHideIp = this.getClientStream().getUnsignedByte(); // 22
			wantRemember = this.getClientStream().getUnsignedByte(); // 23
			wantGlobalChat = this.getClientStream().getUnsignedByte(); // 24
			wantSkillMenus = this.getClientStream().getUnsignedByte(); // 25
			wantQuestMenus = this.getClientStream().getUnsignedByte(); // 26
			wantExperienceElixirs = this.getClientStream().getUnsignedByte(); // 27
			wantKeyboardShortcuts = this.getClientStream().getUnsignedByte(); // 28
			wantCustomBanks = this.getClientStream().getUnsignedByte(); // 29
			wantBankPins = this.getClientStream().getUnsignedByte(); // 30
			wantBankNotes = this.getClientStream().getUnsignedByte(); // 31
			wantCertDeposit = this.getClientStream().getUnsignedByte(); // 32
			customFiremaking = this.getClientStream().getUnsignedByte(); // 33
			wantDropX = this.getClientStream().getUnsignedByte(); // 34
			wantExpInfo = this.getClientStream().getUnsignedByte(); // 35
			wantWoodcuttingGuild = this.getClientStream().getUnsignedByte(); // 36
			wantDecanting = this.getClientStream().getUnsignedByte(); // 37
			wantCertsToBank = this.getClientStream().getUnsignedByte(); // 38
			wantCustomRankDisplay = this.getClientStream().getUnsignedByte(); // 39
			wantRightClickBank = this.getClientStream().getUnsignedByte(); // 40
			wantFixedOverheadChat = this.getClientStream().getUnsignedByte(); // 41
			welcomeText = this.getClientStream().readString(); // 42
			wantMembers = this.getClientStream().getUnsignedByte(); // 43
			displayLogoSprite = this.getClientStream().getUnsignedByte(); // 44
			logoSpriteID = this.getClientStream().readString(); // 45
			getFPS = this.getClientStream().getUnsignedByte(); // 46
			wantEmail = this.getClientStream().getUnsignedByte(); // 47
			wantRegistrationLimit = this.getClientStream().getUnsignedByte(); // 48
			allowResize = this.getClientStream().getUnsignedByte(); // 49
			lenientContactDetails = this.getClientStream().getUnsignedByte(); // 50
			wantFatigue = this.getClientStream().getUnsignedByte(); // 51
			wantCustomSprites = this.getClientStream().getUnsignedByte(); // 52
			wantPlayerCommands = this.getClientStream().getUnsignedByte(); // 53
			wantPets = this.getClientStream().getUnsignedByte(); // 54
			maxWalkingSpeed = this.getClientStream().getUnsignedByte(); // 55
			showUnidentifiedHerbNames = this.getClientStream().getUnsignedByte(); // 56
			wantQuestStartedIndicator = this.getClientStream().getUnsignedByte(); // 57
			fishingSpotsDepletable = this.getClientStream().getUnsignedByte(); //58
			improvedItemObjectNames = this.getClientStream().getUnsignedByte(); //59
			wantRunecraft = this.getClientStream().getUnsignedByte(); //60
			wantCustomLandscape = this.getClientStream().getUnsignedByte(); //61
			wantEquipmentTab = this.getClientStream().getUnsignedByte(); //62
			wantBankPresets = this.getClientStream().getUnsignedByte(); //63
			wantParties = this.getClientStream().getUnsignedByte(); // 64
			miningRocksExtended = this.getClientStream().getUnsignedByte(); //65
			movePerFrame = this.getClientStream().getByte(); //66
			wantLeftclickWebs = this.getClientStream().getByte(); //67
			npcKillCounters = this.getClientStream().getByte(); //68
			wantCustomUI = this.getClientStream().getUnsignedByte(); //69
			wantGlobalFriend = this.getClientStream().getUnsignedByte(); //70
			characterCreationMode = this.getClientStream().getUnsignedByte(); //71
			skillingExpRate = this.getClientStream().getUnsignedByte(); //72
			wantHarvesting = this.getClientStream().getUnsignedByte(); //73
			hideLoginBox = this.getClientStream().getUnsignedByte(); // 74
			globalFriendChat = this.getClientStream().getUnsignedByte(); // 75
			wantRightClickTrade = this.getClientStream().getUnsignedByte(); // 76
			featuresSleep = this.getClientStream().getUnsignedByte(); // 77
			wantExtendedCatsBehavior = this.getClientStream().getUnsignedByte(); // 78
			wantCertAsNotes = this.getClientStream().getUnsignedByte(); // 79
			wantOpenPkPoints = this.getClientStream().getUnsignedByte(); // 80
			openPkPointsToGpRatio = this.getClientStream().getUnsignedByte(); // 81
			wantOpenPkPresets = this.getClientStream().getUnsignedByte(); // 82
			showUndergroundFlickerToggle = this.getClientStream().getUnsignedByte(); // 83
			disableMinimapRotation = this.getClientStream().getUnsignedByte(); // 84
			allowBeardedLadies = this.getClientStream().getUnsignedByte(); // 85
			prideMonth = this.getClientStream().getUnsignedByte(); // 86
			MiscFunctions.RSA_EXPONENT = new BigInteger(this.getClientStream().readString()); // 87
			MiscFunctions.RSA_MODULUS = new BigInteger(this.getClientStream().readString()); // 88
			groundItemNames = this.getClientStream().getUnsignedByte(); // 89
			wantNatureRuneProtection = this.getClientStream().getUnsignedByte(); // 90
			wantHiscores = this.getClientStream().getUnsignedByte(); // 91
		} else {
			serverName = packetsIncoming.readString(); // 1
			serverNameWelcome = packetsIncoming.readString(); // 2
			playerLevelLimit = packetsIncoming.getUnsignedByte(); // 3
			spawnAuctionNpcs = packetsIncoming.getUnsignedByte(); // 4
			spawnIronManNpcs = packetsIncoming.getUnsignedByte(); // 5
			showFloatingNametags = packetsIncoming.getUnsignedByte(); // 6
			wantClans = packetsIncoming.getUnsignedByte(); // 7
			wantKillFeed = packetsIncoming.getUnsignedByte(); // 8
			fogToggle = packetsIncoming.getUnsignedByte(); // 9
			groundItemToggle = packetsIncoming.getUnsignedByte(); // 10
			autoMessageSwitchToggle = packetsIncoming.getUnsignedByte(); // 11
			batchProgression = packetsIncoming.getUnsignedByte(); // 12
			sideMenuToggle = packetsIncoming.getUnsignedByte(); // 13
			inventoryCountToggle = packetsIncoming.getUnsignedByte(); // 14
			zoomViewToggle = packetsIncoming.getUnsignedByte(); // 15
			menuCombatStyleToggle = packetsIncoming.getUnsignedByte(); // 16
			fightmodeSelectorToggle = packetsIncoming.getUnsignedByte(); // 17
			experienceCounterToggle = packetsIncoming.getUnsignedByte(); // 18
			experienceDropsToggle = packetsIncoming.getUnsignedByte(); // 19
			itemsOnDeathMenu = packetsIncoming.getUnsignedByte(); // 20
			showRoofToggle = packetsIncoming.getUnsignedByte(); // 21
			wantHideIp = packetsIncoming.getUnsignedByte(); // 22
			wantRemember = packetsIncoming.getUnsignedByte(); // 23
			wantGlobalChat = packetsIncoming.getUnsignedByte(); // 24
			wantSkillMenus = packetsIncoming.getUnsignedByte(); // 25
			wantQuestMenus = packetsIncoming.getUnsignedByte(); // 26
			wantExperienceElixirs = packetsIncoming.getUnsignedByte(); // 27
			wantKeyboardShortcuts = packetsIncoming.getUnsignedByte(); // 28
			wantCustomBanks = packetsIncoming.getUnsignedByte(); // 29
			wantBankPins = packetsIncoming.getUnsignedByte(); // 30
			wantBankNotes = packetsIncoming.getUnsignedByte(); // 31
			wantCertDeposit = packetsIncoming.getUnsignedByte(); // 32
			customFiremaking = packetsIncoming.getUnsignedByte(); // 33
			wantDropX = packetsIncoming.getUnsignedByte(); // 34
			wantExpInfo = packetsIncoming.getUnsignedByte(); // 35
			wantWoodcuttingGuild = packetsIncoming.getUnsignedByte(); // 36
			wantDecanting = packetsIncoming.getUnsignedByte(); // 37
			wantCertsToBank = packetsIncoming.getUnsignedByte(); // 38
			wantCustomRankDisplay = packetsIncoming.getUnsignedByte(); // 39
			wantRightClickBank = packetsIncoming.getUnsignedByte(); // 40
			wantFixedOverheadChat = packetsIncoming.getUnsignedByte(); // 41
			welcomeText = packetsIncoming.readString(); // 42
			wantMembers = packetsIncoming.getUnsignedByte(); // 43
			displayLogoSprite = packetsIncoming.getUnsignedByte(); // 44
			logoSpriteID = packetsIncoming.readString(); // 45
			getFPS = packetsIncoming.getUnsignedByte(); // 46
			wantEmail = packetsIncoming.getUnsignedByte(); // 47
			wantRegistrationLimit = packetsIncoming.getUnsignedByte(); // 48
			allowResize = packetsIncoming.getUnsignedByte(); // 49
			lenientContactDetails = packetsIncoming.getUnsignedByte(); // 50
			wantFatigue = packetsIncoming.getUnsignedByte(); // 51
			wantCustomSprites = packetsIncoming.getUnsignedByte(); // 52
			wantPlayerCommands = packetsIncoming.getUnsignedByte(); // 53
			wantPets = packetsIncoming.getUnsignedByte(); // 54
			maxWalkingSpeed = packetsIncoming.getUnsignedByte(); // 55
			showUnidentifiedHerbNames = packetsIncoming.getUnsignedByte(); // 56
			wantQuestStartedIndicator = packetsIncoming.getUnsignedByte(); // 57
			fishingSpotsDepletable = packetsIncoming.getUnsignedByte(); //58
			improvedItemObjectNames = packetsIncoming.getUnsignedByte(); //59
			wantRunecraft = packetsIncoming.getUnsignedByte(); //60
			wantCustomLandscape = packetsIncoming.getUnsignedByte(); //61
			wantEquipmentTab = packetsIncoming.getUnsignedByte(); //62
			wantBankPresets = packetsIncoming.getUnsignedByte(); //63
			wantParties = packetsIncoming.getUnsignedByte(); // 64
			miningRocksExtended = packetsIncoming.getUnsignedByte(); //65
			movePerFrame = packetsIncoming.getByte(); //66
			wantLeftclickWebs = packetsIncoming.getByte(); //67
			npcKillCounters = packetsIncoming.getByte(); //68
			wantCustomUI = packetsIncoming.getUnsignedByte(); //69
			wantGlobalFriend = packetsIncoming.getUnsignedByte(); //70
			characterCreationMode = packetsIncoming.getUnsignedByte(); //71
			skillingExpRate = packetsIncoming.getUnsignedByte(); //72
			wantHarvesting = packetsIncoming.getUnsignedByte(); //73
			hideLoginBox = packetsIncoming.getUnsignedByte(); // 74
			globalFriendChat = packetsIncoming.getUnsignedByte(); // 75
			wantRightClickTrade = packetsIncoming.getUnsignedByte(); // 76
			featuresSleep = packetsIncoming.getUnsignedByte(); // 77
			wantExtendedCatsBehavior = packetsIncoming.getUnsignedByte(); // 78
			wantCertAsNotes = packetsIncoming.getUnsignedByte(); // 79
			wantOpenPkPoints = packetsIncoming.getUnsignedByte(); // 80
			openPkPointsToGpRatio = packetsIncoming.getUnsignedByte(); // 81
			wantOpenPkPresets = packetsIncoming.getUnsignedByte(); // 82
			showUndergroundFlickerToggle = packetsIncoming.getUnsignedByte(); // 83
			disableMinimapRotation = packetsIncoming.getUnsignedByte(); // 84
			allowBeardedLadies = packetsIncoming.getUnsignedByte(); // 85
			prideMonth = packetsIncoming.getUnsignedByte(); // 86
			MiscFunctions.RSA_EXPONENT = new BigInteger(packetsIncoming.readString()); // 87
			MiscFunctions.RSA_MODULUS = new BigInteger(packetsIncoming.readString()); // 88
			groundItemNames = packetsIncoming.getUnsignedByte(); // 89
			wantNatureRuneProtection = packetsIncoming.getUnsignedByte(); // 90
			wantHiscores = packetsIncoming.getUnsignedByte(); // 91
			requestInterfacePreviews(length);
		}

		if (Config.DEBUG) {
			System.out.println(
				"SERVER_NAME " + serverName + // 1
					"\nSERVER_NAME_WELCOME " + serverNameWelcome + // 2
					"\nS_PLAYER_LEVEL_LIMIT " + playerLevelLimit + // 3
					"\nS_SPAWN_AUCTION_NPCS " + spawnAuctionNpcs + // 4
					"\nS_SPAWN_IRON_MAN_NPCS " + spawnIronManNpcs + // 5
					"\nS_SHOW_FLOATING_NAMETAGS " + showFloatingNametags + // 6
					"\nS_WANT_CLANS " + wantClans + // 7
					"\nS_WANT_KILL_FEED " + wantKillFeed + // 8
					"\nS_FOG_TOGGLE " + fogToggle + // 9
					"\nS_GROUND_ITEM_TOGGLE " + groundItemToggle + // 10
					"\nS_AUTO_MESSAGE_SWITCH_TOGGLE " + autoMessageSwitchToggle + // 11
					"\nS_BATCH_PROGRESSION " + batchProgression + // 12
					"\nS_SIDE_MENU_TOGGLE " + sideMenuToggle + // 13
					"\nS_INVENTORY_COUNT_TOGGLE " + inventoryCountToggle + // 14
					"\nS_ZOOM_VIEW_TOGGLE " + zoomViewToggle + // 15
					"\nS_MENU_COMBAT_STYLE_TOGGLE " + menuCombatStyleToggle + // 16
					"\nS_FIGHTMODE_SELECTOR_TOGGLE " + fightmodeSelectorToggle + // 17
					"\nS_EXPERIENCE_COUNTER_TOGGLE " + experienceCounterToggle + // 18
					"\nS_EXPERIENCE_DROPS_TOGGLE " + experienceDropsToggle + // 19
					"\nS_ITEMS_ON_DEATH_MENU " + itemsOnDeathMenu + // 20
					"\nS_SHOW_ROOF_TOGGLE " + showRoofToggle + // 21
					"\nS_WANT_HIDE_IP " + wantHideIp + // 22
					"\nS_WANT_REMEMBER " + wantRemember + // 23
					"\nS_WANT_GLOBAL_CHAT " + wantGlobalChat + // 24
					"\nS_WANT_SKILL_MENUS " + wantSkillMenus + // 25
					"\nS_WANT_QUEST_MENUS " + wantQuestMenus + // 26
					"\nS_WANT_EXPERIENCE_ELIXIRS " + wantExperienceElixirs + // 27
					"\nS_WANT_KEYBOARD_SHORTCUTS " + wantKeyboardShortcuts + // 28
					"\nS_WANT_CUSTOM_BANKS " + wantCustomBanks + // 29
					"\nS_WANT_BANK_PINS " + wantBankPins + // 30
					"\nS_WANT_BANK_NOTES " + wantBankNotes + // 31
					"\nS_WANT_CERT_DEPOSIT " + wantCertDeposit + // 32
					"\nS_CUSTOM_FIREMAKING " + customFiremaking + // 33
					"\nS_WANT_DROP_X " + wantDropX + // 34
					"\nS_WANT_EXP_INFO " + wantExpInfo + // 35
					"\nS_WANT_WOODCUTTING_GUILD " + wantWoodcuttingGuild + // 36
					"\nS_WANT_DECANTING " + wantDecanting + // 37
					"\nS_WANT_CERTS_TO_BANK " + wantCertsToBank + // 38
					"\nS_WANT_CUSTOM_RANK_DISPLAY " + wantCustomRankDisplay + // 39
					"\nS_RIGHT_CLICK_BANK " + wantRightClickBank + // 40
					"\nS_WANT_FIXED_OVERHEAD_CHAT " + wantFixedOverheadChat + // 41
					"\nWELCOME_TEXT " + welcomeText + // 42
					"\nMEMBERS_FEATURES " + wantMembers + // 43
					"\nDISPLAY_LOGO_SPRITE " + displayLogoSprite + // 44
					"\nC_LOGO_SPRITE_ID " + logoSpriteID + // 45
					"\nC_FPS " + getFPS + // 46
					"\nC_WANT_EMAIL " + wantEmail + // 47
					"\nS_WANT_REGISTRATION_LIMIT " + wantRegistrationLimit + // 48
					"\nS_ALLOW_RESIZE " + allowResize + // 49
					"\nS_LENIENT_CONTACT_DETAILS " + lenientContactDetails + // 50
					"\nS_WANT_FATIGUE " + wantFatigue + // 51
					"\nS_WANT_CUSTOM_SPRITES " + wantCustomSprites + // 52
					"\nS_WANT_PLAYER_COMMANDS " + wantPlayerCommands + // 53
					"\nS_WANT_PETS " + wantPets + // 54
					"\nS_MAX_RUNNING_SPEED " + maxWalkingSpeed + //55
					"\nS_SHOW_UNIDENTIFIED_HERB_NAMES " + showUnidentifiedHerbNames + // 56
					"\nS_WANT_QUEST_STARTED_INDICATOR " + wantQuestStartedIndicator + // 57
					"\nS_FISHING_SPOTS_DEPLETABLE " + fishingSpotsDepletable + // 58
					"\nS_IMPROVED_ITEM_OBJECT_NAMES " + improvedItemObjectNames + // 59
					"\nS_WANT_RUNECRAFT " + wantRunecraft + // 60
					"\nS_WANT_CUSTOM_LANDSCAPE " + wantCustomLandscape + // 61
					"\nS_WANT_EQUIPMENT_TAB " + wantEquipmentTab + // 62
					"\nS_WANT_BANK_PRESETS " + wantEquipmentTab + // 63
					"\nS_WANT_PARTIES " + wantClans + // 64
					"\nS_MINING_ROCKS_EXTENDED " + miningRocksExtended + // 65
					"\nC_MOVE_PER_FRAME " + movePerFrame + // 66
					"\nS_WANT_LEFTCLICK_WEBS " + wantLeftclickWebs + // 67
					"\nS_NPC_KILL_COUNTERS " + npcKillCounters + // 68
					"\nS_WANT_CUSTOM_UI " + wantCustomUI + // 69
					"\nS_WANT_GLOBAL_FRIEND" + wantGlobalFriend + // 70
					"\nS_CHARACTER_CREATION_MODE" + characterCreationMode + // 71
					"\nS_SKILLING_EXP_RATE" + skillingExpRate + //72
					"\nS_WANT_HARVESTING " + wantHarvesting + // 73
					"\nS_HIDE_LOGIN_BOX " + hideLoginBox + // 74
					"\nS_WANT_GLOBAL_FRIEND" + globalFriendChat + // 75
					"\nS_RIGHT_CLICK_TRADE " + wantRightClickTrade + // 76
					"\nS_FEATURES_SLEEP " + featuresSleep + // 77
					"\nS_WANT_EXTENDED_CATS_BEHAVIOR " + wantExtendedCatsBehavior + // 78
					"\nS_WANT_CERT_AS_NOTES " + wantCertAsNotes + // 79
					"\nS_WANT_OPENPK_POINTS " + wantOpenPkPoints + // 80
					"\nS_OPENPK_POINTS_TO_GP_RATIO " + openPkPointsToGpRatio + // 81
					"\nS_WANT_OPENPK_PRESETS " + wantOpenPkPresets + // 82
					"\nS_SHOW_UNDERGROUND_FLICKER_TOGGLE " + showUndergroundFlickerToggle + // 83
					"\nS_DISABLE_MINIMAP_ROTATION " + disableMinimapRotation + // 84
					"\nS_ALLOW_BEARDED_LADIES " + allowBeardedLadies + // 85
					"\nS_PRIDE_MONTH " + prideMonth + // 86
					"\nRSA_EXPONENT " + MiscFunctions.RSA_EXPONENT + // 87
					"\nRSA_MODULUS " + MiscFunctions.RSA_MODULUS + // 88
					"\nS_GROUND_ITEM_NAMES " + groundItemNames + // 89
					"\nS_WANT_NATURE_RUNE_PROTECTION " + wantNatureRuneProtection // 90
			);
		}

		if (!mc.gotInitialConfigs || Config.isAndroid()) {
			props.setProperty("SERVER_IP", ClientPort.loadIP()); // 0
			props.setProperty("SERVER_PORT", String.valueOf(ClientPort.loadPort())); // 0
		}
		props.setProperty("SERVER_NAME", serverName); // 1
		props.setProperty("SERVER_NAME_WELCOME", serverNameWelcome); // 2
		props.setProperty("S_PLAYER_LEVEL_LIMIT", Integer.toString(playerLevelLimit)); // 3
		props.setProperty("S_SPAWN_AUCTION_NPCS", spawnAuctionNpcs == 1 ? "true" : "false"); // 4
		props.setProperty("S_SPAWN_IRON_MAN_NPCS", spawnIronManNpcs == 1 ? "true" : "false"); // 5
		props.setProperty("S_SHOW_FLOATING_NAMETAGS", showFloatingNametags == 1 ? "true" : "false"); // 6
		props.setProperty("S_WANT_CLANS", wantClans == 1 ? "true" : "false"); // 7
		props.setProperty("S_WANT_KILL_FEED", wantKillFeed == 1 ? "true" : "false"); // 8
		props.setProperty("S_FOG_TOGGLE", fogToggle == 1 ? "true" : "false"); // 9
		props.setProperty("S_GROUND_ITEM_TOGGLE", groundItemToggle == 1 ? "true" : "false"); // 10
		props.setProperty("S_AUTO_MESSAGE_SWITCH_TOGGLE", autoMessageSwitchToggle == 1 ? "true" : "false"); // 11
		props.setProperty("S_BATCH_PROGRESSION", batchProgression == 1 ? "true" : "false"); // 12
		props.setProperty("S_SIDE_MENU_TOGGLE", sideMenuToggle == 1 ? "true" : "false"); // 13
		props.setProperty("S_INVENTORY_COUNT_TOGGLE", inventoryCountToggle == 1 ? "true" : "false"); // 14
		props.setProperty("S_ZOOM_VIEW_TOGGLE", zoomViewToggle == 1 ? "true" : "false"); // 15
		props.setProperty("S_MENU_COMBAT_STYLE_TOGGLE", menuCombatStyleToggle == 1 ? "true" : "false"); // 16
		props.setProperty("S_FIGHTMODE_SELECTOR_TOGGLE", fightmodeSelectorToggle == 1 ? "true" : "false"); // 17
		props.setProperty("S_EXPERIENCE_COUNTER_TOGGLE", experienceCounterToggle == 1 ? "true" : "false"); // 18
		props.setProperty("S_EXPERIENCE_DROPS_TOGGLE", experienceDropsToggle == 1 ? "true" : "false"); // 19
		props.setProperty("S_ITEMS_ON_DEATH_MENU", itemsOnDeathMenu == 1 ? "true" : "false"); // 20
		props.setProperty("S_SHOW_ROOF_TOGGLE", showRoofToggle == 1 ? "true" : "false"); // 21
		props.setProperty("S_WANT_HIDE_IP", wantHideIp == 1 ? "true" : "false"); // 22
		props.setProperty("S_WANT_REMEMBER", wantRemember == 1 ? "true" : "false"); // 23
		props.setProperty("S_WANT_GLOBAL_CHAT", wantGlobalChat == 1 ? "true" : "false"); // 24
		props.setProperty("S_WANT_SKILL_MENUS", wantSkillMenus == 1 ? "true" : "false"); // 25
		props.setProperty("S_WANT_QUEST_MENUS", wantQuestMenus == 1 ? "true" : "false"); // 26
		props.setProperty("S_WANT_EXPERIENCE_ELIXIRS", wantExperienceElixirs == 1 ? "true" : "false"); // 27
		props.setProperty("S_WANT_KEYBOARD_SHORTCUTS", Integer.toString(wantKeyboardShortcuts)); // 28
		props.setProperty("S_WANT_CUSTOM_BANKS", wantCustomBanks == 1 ? "true" : "false"); // 29
		props.setProperty("S_WANT_BANK_PINS", wantBankPins == 1 ? "true" : "false"); // 30
		props.setProperty("S_WANT_BANK_NOTES", wantBankNotes == 1 ? "true" : "false"); // 31
		props.setProperty("S_WANT_CERT_DEPOSIT", wantCertDeposit == 1 ? "true" : "false"); // 32
		props.setProperty("S_CUSTOM_FIREMAKING", customFiremaking == 1 ? "true" : "false"); // 33
		props.setProperty("S_WANT_DROP_X", wantDropX == 1 ? "true" : "false"); // 34
		props.setProperty("S_WANT_EXP_INFO", wantExpInfo == 1 ? "true" : "false"); // 35
		props.setProperty("S_WANT_WOODCUTTING_GUILD", wantWoodcuttingGuild == 1 ? "true" : "false"); // 36
		props.setProperty("S_WANT_DECANTING", wantDecanting == 1 ? "true" : "false"); // 37
		props.setProperty("S_WANT_CERTS_TO_BANK", wantCertsToBank == 1 ? "true" : "false"); // 38
		props.setProperty("S_WANT_CUSTOM_RANK_DISPLAY", wantCustomRankDisplay == 1 ? "true" : "false"); // 39
		props.setProperty("S_RIGHT_CLICK_BANK", wantRightClickBank == 1 ? "true" : "false"); // 40
		props.setProperty("S_WANT_FIXED_OVERHEAD_CHAT", wantFixedOverheadChat == 1 ? "true" : "false"); // 41
		props.setProperty("WELCOME_TEXT", welcomeText); // 42
		props.setProperty("MEMBER_WORLD", wantMembers == 1 ? "true" : "false"); // 43
		props.setProperty("DISPLAY_LOGO_SPRITE", displayLogoSprite == 1 ? "true" : "false"); // 44
		props.setProperty("C_LOGO_SPRITE_ID", logoSpriteID); // 45
		props.setProperty("C_FPS", Integer.toString(getFPS)); // 46
		props.setProperty("C_WANT_EMAIL", (wantEmail & 1) != 0 ? "true" : "false"); // 47
		mc.discordAccountEntryAvailable = (wantEmail & 2) != 0;
		mc.passwordSymbolsAvailable = (wantEmail & 4) != 0;
		props.setProperty("S_WANT_REGISTRATION_LIMIT", wantRegistrationLimit == 1 ? "true" : "false"); // 48
		props.setProperty("S_ALLOW_RESIZE", allowResize == 1 ? "true" : "false"); // 49
		props.setProperty("S_LENIENT_CONTACT_DETAILS", lenientContactDetails == 1 ? "true" : "false"); // 50
		props.setProperty("S_WANT_FATIGUE", wantFatigue == 1 ? "true" : "false"); // 51
		props.setProperty("S_WANT_CUSTOM_SPRITES", wantCustomSprites == 1 ? "true" : "false"); // 52
		props.setProperty("S_WANT_PLAYER_COMMANDS", wantPlayerCommands == 1 ? "true" : "false"); // 53
		props.setProperty("S_WANT_PETS", wantPets == 1 ? "true" : "false"); // 54
		props.setProperty("S_MAX_WALKING_SPEED", Integer.toString(maxWalkingSpeed)); // 55
		props.setProperty("S_SHOW_UNIDENTIFIED_HERB_NAMES", showUnidentifiedHerbNames == 1 ? "true" : "false"); // 56
		props.setProperty("S_WANT_QUEST_STARTED_INDICATOR", wantQuestStartedIndicator == 1 ? "true" : "false"); // 57
		props.setProperty("S_FISHING_SPOTS_DEPLETABLE", fishingSpotsDepletable == 1 ? "true" : "false"); //58
		props.setProperty("S_IMPROVED_ITEM_OBJECT_NAMES", improvedItemObjectNames == 1 ? "true" : "false"); //59
		props.setProperty("S_WANT_RUNECRAFT", wantRunecraft == 1 ? "true" : "false"); //60
		props.setProperty("S_WANT_CUSTOM_LANDSCAPE", wantCustomLandscape == 1 ? "true" : "false"); //61
		props.setProperty("S_WANT_EQUIPMENT_TAB", wantEquipmentTab == 1 ? "true" : "false"); //62
		props.setProperty("S_WANT_BANK_PRESETS", wantBankPresets == 1 ? "true" : "false"); //63
		props.setProperty("S_WANT_PARTIES", wantParties == 1 ? "true" : "false"); //64
		props.setProperty("S_MINING_ROCKS_EXTENDED", miningRocksExtended == 1 ? "true" : "false"); //65
		props.setProperty("C_MOVE_PER_FRAME", String.valueOf(movePerFrame)); //66
		props.setProperty("C_NPC_MOVE_PER_FRAME", String.valueOf(movePerFrame)); //66
		props.setProperty("S_WANT_LEFTCLICK_WEBS", wantLeftclickWebs == 1 ? "true" : "false"); //67
		props.setProperty("S_NPC_KILL_COUNTERS", npcKillCounters == 1 ? "true" : "false"); //68
		props.setProperty("S_WANT_CUSTOM_UI", wantCustomUI == 1 ? "true" : "false"); //69
		props.setProperty("S_WANT_GLOBAL_FRIEND", wantGlobalFriend == 1 ? "true" : "false"); //70
		props.setProperty("S_CHARACTER_CREATION_MODE", Integer.toString(characterCreationMode)); //71
		props.setProperty("S_SKILLING_EXP_RATE", Integer.toString(skillingExpRate)); //72
		props.setProperty("S_WANT_HARVESTING", wantHarvesting == 1 ? "true" : "false"); // 73
		props.setProperty("S_HIDE_LOGIN_BOX", hideLoginBox == 1 ? "true" : "false"); // 74
		props.setProperty("S_WANT_GLOBAL_FRIEND", globalFriendChat == 1 ? "true" : "false"); // 75
		props.setProperty("S_RIGHT_CLICK_TRADE", wantRightClickTrade == 1 ? "true" : "false"); // 76
		props.setProperty("S_FEATURES_SLEEP", featuresSleep == 1 ? "true" : "false"); // 77
		props.setProperty("S_WANT_EXTENDED_CATS_BEHAVIOR", wantExtendedCatsBehavior == 1 ? "true" : "false"); // 78
		props.setProperty("S_WANT_CERT_AS_NOTES", wantCertAsNotes == 1 ? "true" : "false"); // 79
		props.setProperty("S_WANT_OPENPK_POINTS", wantOpenPkPoints == 1 ? "true" : "false"); // 80
		props.setProperty("S_OPENPK_POINTS_TO_GP_RATIO", String.valueOf(openPkPointsToGpRatio)); // 81
		props.setProperty("S_WANT_OPENPK_PRESETS", wantOpenPkPresets == 1 ? "true" : "false"); // 82
		props.setProperty("S_SHOW_UNDERGROUND_FLICKER_TOGGLE", showUndergroundFlickerToggle == 1 ? "true" : "false"); // 83
		props.setProperty("S_DISABLE_MINIMAP_ROTATION", disableMinimapRotation == 1 ? "true" : "false"); // 84
		props.setProperty("S_ALLOW_BEARDED_LADIES", allowBeardedLadies == 1 ? "true" : "false"); // 85
		props.setProperty("S_PRIDE_MONTH", prideMonth == 1 ? "true" : "false"); // 86
		props.setProperty("S_GROUND_ITEM_NAMES", groundItemNames == 1 ? "true" : "false"); // 89
		props.setProperty("S_WANT_NATURE_RUNE_PROTECTION", wantNatureRuneProtection == 1 ? "true" : "false"); // 90
		props.setProperty("S_WANT_HISCORES", wantHiscores == 1 ? "true" : "false"); // 91
		Config.updateServerConfiguration(props);

		mc.authenticSettings = !(
			Config.isAndroid() ||
				Config.S_WANT_CLANS || Config.S_WANT_KILL_FEED
				|| Config.S_FOG_TOGGLE || Config.S_GROUND_ITEM_TOGGLE
				|| Config.S_AUTO_MESSAGE_SWITCH_TOGGLE || Config.S_BATCH_PROGRESSION
				|| Config.S_SIDE_MENU_TOGGLE || Config.S_INVENTORY_COUNT_TOGGLE
				|| Config.S_MENU_COMBAT_STYLE_TOGGLE || Config.S_SHOW_UNDERGROUND_FLICKER_TOGGLE
				|| Config.S_FIGHTMODE_SELECTOR_TOGGLE || Config.S_SHOW_ROOF_TOGGLE
				|| Config.S_EXPERIENCE_COUNTER_TOGGLE || Config.S_WANT_GLOBAL_CHAT
				|| Config.S_EXPERIENCE_DROPS_TOGGLE || Config.S_ITEMS_ON_DEATH_MENU
				|| Config.S_HIDE_LOGIN_BOX || Config.S_WANT_GLOBAL_FRIEND
				|| Config.S_GROUND_ITEM_NAMES
				|| Config.S_WANT_NATURE_RUNE_PROTECTION );


		if (!mc.gotInitialConfigs) {
			mc.setExperienceArray(new int[Config.S_PLAYER_LEVEL_LIMIT]);
			mc.setExperienceArray();
			mc.gotInitialConfigs = true;
			mc.continueStartGame((byte) -92);
		}
	}

	private void showOtherPlayers(int length) {
		mc.setKnownPlayerCount(mc.getPlayerCount());

		for (int i = 0; mc.getKnownPlayerCount() > i; ++i) {
			mc.setKnownPlayer(i, mc.getPlayer(i));
		}

		packetsIncoming.startBitAccess();

		int packedLocalPlayerX = packetsIncoming.getBitMask(11);
		int packedLocalPlayerY = packetsIncoming.getBitMask(13);
		acceptLayeredPlayerPosition(
			packedLocalPlayerX, packedLocalPlayerY);
		mc.setLocalPlayerX(packedLocalPlayerX);
		mc.setLocalPlayerZ(packedLocalPlayerY);

		int direction = packetsIncoming.getBitMask(4);
		mc.preloadTerrainForIncomingWorldPosition(mc.getLocalPlayerX(), mc.getLocalPlayerZ());
		boolean needNextRegion = mc.loadNextRegion(mc.getLocalPlayerZ(), mc.getLocalPlayerX(), false);
		mc.setLocalPlayerX(mc.getLocalPlayerX() - mc.getMidRegionBaseX());
		mc.setLocalPlayerZ(mc.getLocalPlayerZ() - mc.getMidRegionBaseZ());

		int tileSize = mc.getTileSize();
		int currentX = mc.getLocalPlayerX() * tileSize + 64;
		int currentZ = mc.getLocalPlayerZ() * tileSize + 64;
		mc.traceLocalWalkServerUpdate(mc.getLocalPlayerX(), mc.getLocalPlayerZ(), currentX, currentZ, mc.getLocalPlayer());
		mc.setPlayerCount(0);
		if (needNextRegion && mc.consumeRegionLoadNeedsHardPlayerReset()) {
			mc.getLocalPlayer().waypointIndexNext = 0;
			mc.getLocalPlayer().waypointIndexCurrent = 0;
			mc.getLocalPlayer().currentX = mc.getLocalPlayer().waypointsX[0] = currentX;
			mc.getLocalPlayer().currentZ = mc.getLocalPlayer().waypointsZ[0] = currentZ;
		}

		mc.setLocalPlayer(
			mc.createPlayer(currentZ, mc.getLocalPlayerServerIndex(), currentX, 1,
				ORSCharacterDirection.lookup(direction)
			)
		);

		int dir = readLocalMobCount();

		for (int var9 = 0; dir > var9; ++var9) {
			ORSCharacter playerToShow = mc.getKnownPlayer(var9 + 1);
			int needsUpdate = packetsIncoming.getBitMask(1);
			if (needsUpdate != 0) {
				int updateType = packetsIncoming.getBitMask(1);
				if (updateType != 0) {
					int needsNextSprite = packetsIncoming.getBitMask(2);
					if (needsNextSprite == 3) {
						continue;
					}
					playerToShow.animationNext = packetsIncoming.getBitMask(2) + (needsNextSprite << 2);
				} else {
					int modelIndex = packetsIncoming.getBitMask(3);
					int var33 = playerToShow.waypointIndexCurrent;
					int var15 = playerToShow.waypointsX[var33];
					int var16 = playerToShow.waypointsZ[var33];
					if (modelIndex == 2 || modelIndex == 1 || modelIndex == 3) {
						var15 += tileSize;
					}

					if (modelIndex == 6 || modelIndex == 5 || modelIndex == 7) {
						var15 -= tileSize;
					}

					if (modelIndex == 4 || modelIndex == 3 || modelIndex == 5) {
						var16 += tileSize;
					}
					playerToShow.animationNext = modelIndex;
					if (modelIndex == 0 || modelIndex == 1 || modelIndex == 7) {
						var16 -= tileSize;
					}
					playerToShow.waypointIndexCurrent = var33 = (1 + var33) % 10;
					playerToShow.waypointsX[var33] = var15;
					playerToShow.waypointsZ[var33] = var16;
				}
			}

			mc.setPlayer(mc.getPlayerCount(), playerToShow);
			mc.setPlayerCount(mc.getPlayerCount() + 1);
		}

		while (length * 8 >= packetsIncoming.getBitHead() + PLAYER_COORD_ADD_ENTRY_BITS) {
			int var9 = packetsIncoming.getBitMask(11);
			int var10 = readCustomMobCoordOffset();
			int var11 = readCustomMobCoordOffset();

			direction = packetsIncoming.getBitMask(4);
			currentZ = (mc.getLocalPlayerZ() + var11) * tileSize + 64;
			currentX = (mc.getLocalPlayerX() + var10) * tileSize + 64;
			mc.createPlayer(currentZ, var9, currentX, 1, ORSCharacterDirection.lookup(direction));
		}

		packetsIncoming.endBitAccess();
	}

	private void acceptLayeredPlayerPosition(
		final int packedX,
		final int packedY) {
		if (!layeredSceneContextState.hasContext()) {
			return;
		}
		if (layeredSceneContextState.acceptLegacyPlayerPosition(
				packedX, packedY)) {
			boolean activationWasPending =
				layeredSceneActivationState.isPending();
			recordLayeredSceneActivationProgress(
				layeredSceneActivationState.acceptPlayerReceipt(
					layeredSceneContextState.getSequence()),
				"player",
				activationWasPending);
		}
	}

	private void updateMovement() {
		int localX = packetsIncoming.getShort();
		int localZ = packetsIncoming.getShort();
		int localDirection = packetsIncoming.getUnsignedByte();
		acceptLayeredPlayerPosition(localX, localZ);
		MovementSnapshotDiagnostics.Fingerprint fingerprint =
			movementSnapshotDiagnostics.createFingerprint(localX, localZ, localDirection);
		mc.applyCustomMovementUpdate(localX, localZ, localDirection);

		int playerCount = packetsIncoming.getShort();
		for (int i = 0; i < playerCount; i++) {
			int serverIndex = packetsIncoming.getShort();
			int x = packetsIncoming.getShort();
			int z = packetsIncoming.getShort();
			int direction = packetsIncoming.getUnsignedByte();
			fingerprint.addPlayer(serverIndex, x, z, direction);
			mc.applyCustomPlayerMovementUpdate(serverIndex, x, z, direction);
		}

		int npcCount = packetsIncoming.getShort();
		for (int i = 0; i < npcCount; i++) {
			int serverIndex = packetsIncoming.getShort();
			int x = packetsIncoming.getShort();
			int z = packetsIncoming.getShort();
			int direction = packetsIncoming.getUnsignedByte();
			fingerprint.addNpc(serverIndex, x, z, direction);
			mc.applyCustomNpcMovementUpdate(serverIndex, x, z, direction);
		}
		movementSnapshotDiagnostics.recordMovementUpdate(fingerprint);
		MovementTimingDiagnostics.recordMovementPacket(playerCount, npcCount);
	}

	private void updateMovementSnapshot(int length) {
		int protocolVersion = 0;
		int serverTick = 0;
		int sequence = 0;
		int localX = 0;
		int localZ = 0;
		int localDirection = 0;
		int playerCount = 0;
		int npcCount = 0;
		int recordsRead = 0;
		MovementSnapshotDiagnostics.CacheParity parity = movementSnapshotDiagnostics.createCacheParity();
		MovementSnapshotDiagnostics.Fingerprint snapshotFingerprint = null;
		MovementSnapshotStage.Frame stageFrame = null;
		boolean quarantinedContext = false;
		if (packetsIncoming.packetEnd + 16 <= length) {
			protocolVersion = packetsIncoming.getUnsignedByte();
			if (protocolVersion == PersistentMovementReceipt.PROTOCOL_VERSION && PERSISTENT_MOVEMENT_PREVIEW) {
				updatePersistentMovementSnapshot(length);
				return;
			}
			if (protocolVersion != 1 && protocolVersion != 2) {
				throw new IllegalArgumentException("Unsupported movement snapshot protocol");
			}
			int locationContextSequence = protocolVersion >= 2
				? packetsIncoming.get32()
				: 0;
			quarantinedContext = protocolVersion >= 2
				&& nativeTerrainRecovery.rejects(locationContextSequence);
			if (protocolVersion >= 2
				&& !quarantinedContext
				&& !layeredSceneContextState.matchesSequence(
					locationContextSequence)) {
				throw new IllegalStateException(
					"Movement snapshot does not match layered scene context");
			}
			serverTick = packetsIncoming.get32();
			sequence = packetsIncoming.get32();
			localX = packetsIncoming.getShort();
			localZ = packetsIncoming.getShort();
			localDirection = packetsIncoming.getUnsignedByte();
			if (protocolVersion >= 2 && !quarantinedContext) {
				acceptLayeredPlayerPosition(localX, localZ);
			}
			snapshotFingerprint = movementSnapshotDiagnostics.createFingerprint(localX, localZ, localDirection);
			stageFrame = new MovementSnapshotStage.Frame(protocolVersion, serverTick, sequence);
			stageFrame.setLocal(localX, localZ, localDirection);
			if (!quarantinedContext) {
				mc.applyCustomMovementUpdate(localX, localZ, localDirection);
				parity.checkLocal(mc, localX, localZ, localDirection);
			}
			playerCount = packetsIncoming.getShort();
			for (int i = 0; i < playerCount && packetsIncoming.packetEnd + 7 <= length; i++) {
				int serverIndex = packetsIncoming.getShort();
				int x = packetsIncoming.getShort();
				int z = packetsIncoming.getShort();
				int direction = packetsIncoming.getUnsignedByte();
				snapshotFingerprint.addPlayer(serverIndex, x, z, direction);
				stageFrame.addPlayer(serverIndex, x, z, direction);
				if (!quarantinedContext) {
					mc.applyCustomPlayerMovementUpdate(serverIndex, x, z, direction);
					parity.checkPlayer(mc, serverIndex, x, z, direction);
				}
				recordsRead++;
			}
			if (packetsIncoming.packetEnd + 2 <= length) {
				npcCount = packetsIncoming.getShort();
				for (int i = 0; i < npcCount && packetsIncoming.packetEnd + 7 <= length; i++) {
					int serverIndex = packetsIncoming.getShort();
					int x = packetsIncoming.getShort();
					int z = packetsIncoming.getShort();
					int direction = packetsIncoming.getUnsignedByte();
					snapshotFingerprint.addNpc(serverIndex, x, z, direction);
					stageFrame.addNpc(serverIndex, x, z, direction);
					if (!quarantinedContext) {
						mc.applyCustomNpcMovementUpdate(serverIndex, x, z, direction);
						parity.checkNpc(mc, serverIndex, x, z, direction);
					}
					recordsRead++;
				}
			}
		}
		if (quarantinedContext) {
			if (stageFrame == null || recordsRead != playerCount + npcCount
				|| packetsIncoming.packetEnd != length) {
				throw new IllegalArgumentException("Quarantined movement snapshot is malformed");
			}
			return;
		}
		MovementSnapshotStage.Result stageResult = movementSnapshotStage.replaceFromSnapshot(stageFrame, mc);
		movementSnapshotDiagnostics.recordSnapshot(
			protocolVersion,
			serverTick,
			sequence,
			localX,
			localZ,
			localDirection,
			playerCount,
			npcCount,
			recordsRead,
			parity,
			snapshotFingerprint,
			stageResult);
		MovementTimingDiagnostics.recordMovementSnapshot(
			serverTick,
			sequence,
			playerCount,
			npcCount);
		packetsIncoming.packetEnd = length;
	}

	private void updatePersistentMovementSnapshot(int length) {
		if (length - packetsIncoming.packetEnd < 26) {
			throw new IllegalArgumentException("Incomplete travel movement header");
		}
		int anchor = packetsIncoming.get32();
		int generation = packetsIncoming.get32();
		int opensTravel = packetsIncoming.getUnsignedByte();
		int tick = packetsIncoming.get32();
		int sequence = packetsIncoming.get32();
		MovementSnapshotStage.Frame frame = new MovementSnapshotStage.Frame(
			PersistentMovementReceipt.PROTOCOL_VERSION, tick, sequence);
		frame.setLocal(packetsIncoming.getShort(), packetsIncoming.getShort(), packetsIncoming.getUnsignedByte());
		int players = packetsIncoming.getShort();
		if (length - packetsIncoming.packetEnd < players * 7 + 2) {
			throw new IllegalArgumentException("Incomplete travel player movements");
		}
		for (int i = 0; i < players; i++) {
			frame.addPlayer(packetsIncoming.getShort(), packetsIncoming.getShort(),
				packetsIncoming.getShort(), packetsIncoming.getUnsignedByte());
		}
		int npcs = packetsIncoming.getShort();
		if (length - packetsIncoming.packetEnd != npcs * 7) {
			throw new IllegalArgumentException("Incomplete travel NPC movements");
		}
		for (int i = 0; i < npcs; i++) {
			frame.addNpc(packetsIncoming.getShort(), packetsIncoming.getShort(),
				packetsIncoming.getShort(), packetsIncoming.getUnsignedByte());
		}
		if (opensTravel > 1 || opensTravel == 1 && (players != 0 || npcs != 0)) {
			throw new IllegalArgumentException("Invalid travel movement baseline");
		}
		if (!layeredSceneContextState.hasContext() || nativeTerrainRecovery.isPending()) return;
		if (opensTravel == 1) {
			if (persistentMovement.open(generation, anchor, sequence, layeredSceneContextState.getSequence())) {
				clearSurfaceSceneryPrediction();
			}
			return;
		}
		if (!persistentMovement.accept(generation, anchor, sequence)) return;
		if (frame.applyToInstalledTerrain(mc)) {
			persistentMovementApplied++;
			MovementTimingDiagnostics.recordMovementSnapshot(tick, sequence, players, npcs);
		} else {
			persistentMovementOutsideCoverage++;
		}
	}

	private void updateWorldTime(int length) {
		int cycleMillis = packetsIncoming.get32();
		int currentCycleMillis = packetsIncoming.get32();
		int rateMultiplier = packetsIncoming.packetEnd < length ? packetsIncoming.get32() : 1;
		RendererDayNightCycle.syncServerTime(cycleMillis, currentCycleMillis, rateMultiplier);
	}

	private void updateSceneBaseline(int length) {
		int protocolVersion = 0;
		int serverTick = 0;
		int localX = 0;
		int localY = 0;
		int scenery = 0;
		int walls = 0;
		int groundItems = 0;
		int objectViewDistance = 0;
		int sceneryHash = 0;
		int wallsHash = 0;
		int groundItemsHash = 0;
		int presentationCenterSectorX = 0;
		int presentationCenterSectorY = 0;
		int presentationOuterRadius = 0;
		int presentationInnerRadius = 0;
		int presentationScenery = 0;
		int presentationWalls = 0;
		int presentationSceneryHash = 0;
		int presentationWallsHash = 0;
		int pageCategory = 0;
		int pageIndex = 0;
		int pageTotal = 0;
		int recordsRead = 0;
		int locationContextSequence = 0;
		String scopeIdentity = "legacy";
		boolean quarantinedContext = false;
		List<SceneBaselineState.Record> pageRecords = new ArrayList<SceneBaselineState.Record>();
		if (length >= 21) {
			protocolVersion = packetsIncoming.getUnsignedByte();
			if (!SceneBaselineState.supportsProtocol(protocolVersion)) {
				throw new IllegalArgumentException("Unsupported scene baseline protocol");
			}
			serverTick = packetsIncoming.get32();
			localX = packetsIncoming.getShort();
			localY = packetsIncoming.getShort();
			if (protocolVersion >= 6) {
				locationContextSequence = packetsIncoming.get32();
				quarantinedContext = nativeTerrainRecovery.rejects(locationContextSequence);
				if (!layeredSceneContextState.matchesSequence(
						locationContextSequence) && !quarantinedContext) {
					throw new IllegalStateException(
						"Scene baseline does not match layered scene context");
				}
				scopeIdentity = layeredSceneContextState.scopeIdentity();
			}
			packetsIncoming.getShort();
			packetsIncoming.getShort();
			scenery = packetsIncoming.getShort();
			walls = packetsIncoming.getShort();
			groundItems = packetsIncoming.getShort();
			if (protocolVersion >= 5 && packetsIncoming.packetEnd + 2 <= length) {
				objectViewDistance = packetsIncoming.getShort();
			}
		}
		if (packetsIncoming.packetEnd > length
			|| quarantinedContext && packetsIncoming.packetEnd + 20 > length) {
			throw new IllegalArgumentException("Scene baseline fixed header is truncated");
		}
		if (packetsIncoming.packetEnd + 20 <= length) {
			packetsIncoming.get32();
			packetsIncoming.get32();
			sceneryHash = packetsIncoming.get32();
			wallsHash = packetsIncoming.get32();
			groundItemsHash = packetsIncoming.get32();
		}
		if (protocolVersion
				>= SceneBaselineState.PRESENTATION_PROTOCOL_VERSION) {
			if (packetsIncoming.packetEnd
					+ SCENE_BASELINE_PRESENTATION_HEADER_BYTES
				> length) {
				throw new IllegalArgumentException(
					"Presentation scene baseline header is truncated");
			}
			presentationCenterSectorX = packetsIncoming.get32();
			presentationCenterSectorY = packetsIncoming.get32();
			presentationOuterRadius =
				packetsIncoming.getUnsignedByte();
			presentationInnerRadius =
				packetsIncoming.getUnsignedByte();
			presentationScenery = packetsIncoming.getShort();
			presentationWalls = packetsIncoming.getShort();
			presentationSceneryHash = packetsIncoming.get32();
			presentationWallsHash = packetsIncoming.get32();
			if (presentationOuterRadius <= presentationInnerRadius
				|| presentationOuterRadius > 16) {
				throw new IllegalArgumentException(
					"Presentation scene baseline has invalid radii");
			}
		}
		if (quarantinedContext && packetsIncoming.packetEnd + SCENE_BASELINE_PAGE_HEADER_BYTES > length) {
			throw new IllegalArgumentException("Quarantined scene baseline page header is truncated");
		}
		if (protocolVersion
				>= SceneBaselineState.PRESENTATION_PROTOCOL_VERSION
			&& packetsIncoming.packetEnd
					+ SCENE_BASELINE_PAGE_HEADER_BYTES
				> length) {
			throw new IllegalArgumentException(
				"Presentation scene baseline page header is truncated");
		}
		if (packetsIncoming.packetEnd
				+ SCENE_BASELINE_PAGE_HEADER_BYTES
			<= length) {
			pageCategory = packetsIncoming.getUnsignedByte();
			pageIndex = packetsIncoming.getShort();
			pageTotal = packetsIncoming.getShort();
			int recordCount = packetsIncoming.getShort();
			validateSceneBaselinePageHeader(
				protocolVersion,
				pageCategory,
				pageIndex,
				pageTotal,
				recordCount);
			final boolean presentationRecords =
				protocolVersion
						>= SceneBaselineState.PRESENTATION_PROTOCOL_VERSION
					&& (pageCategory
							== SceneBaselineState.PAGE_PRESENTATION_SCENERY
						|| pageCategory
							== SceneBaselineState.PAGE_PRESENTATION_WALLS);
			final int recordBytes = presentationRecords ? 12 : 8;
			if ((long) packetsIncoming.packetEnd
					+ (long) recordCount * recordBytes
				!= length) {
				throw new IllegalArgumentException(
					"Scene baseline page payload length disagrees with its record count");
			}
			for (int i = 0; i < recordCount; i++) {
				int id = packetsIncoming.getShort();
				int x = presentationRecords
					? packetsIncoming.get32()
					: packetsIncoming.getShort();
				int y = presentationRecords
					? packetsIncoming.get32()
					: packetsIncoming.getShort();
				int direction = packetsIncoming.getUnsignedByte();
				int type = packetsIncoming.getUnsignedByte();
				validateSceneBaselineRecord(
					protocolVersion,
					pageCategory,
					x,
					y,
					type,
					presentationCenterSectorX,
					presentationCenterSectorY,
					presentationOuterRadius,
					presentationInnerRadius);
				pageRecords.add(new SceneBaselineState.Record(id, x, y, direction, type));
				recordsRead++;
			}
		}
		if (quarantinedContext) {
			// Header, page count, records, radii and exact wire length have all
			// passed normal validation. Never publish this known failed context.
			packetsIncoming.packetEnd = length;
			return;
		}
		BoundaryLoadingDiagnostics.recordSceneBaselinePacket(
			protocolVersion,
			serverTick,
			locationContextSequence,
			pageCategory,
			pageIndex,
			pageTotal,
			recordsRead);
		if (protocolVersion
				== SceneBaselineState.ATOMIC_FENCE_PROTOCOL_VERSION
			&& pageCategory == SceneBaselineState.PAGE_ATOMIC_FENCE) {
			if (pageIndex != 0 || pageTotal != 0 || recordsRead != 0) {
				throw new IllegalStateException(
					"Atomic scene fence carried paged scene records");
			}
			long phaseStart = BoundaryLoadingDiagnostics.now();
			sceneBaselineState.pruneLegacyListsOutsideAtomicFenceRange(
				mc,
				localX,
				localY,
				objectViewDistance);
			phaseStart = finishSceneBaselinePhase("fence-prune", phaseStart);
			final SceneBaselineState.AtomicFenceResult fenceResult =
				sceneBaselineState.matchAtomicFence(
					mc,
					scenery,
					walls,
					sceneryHash,
					wallsHash);
			phaseStart = finishSceneBaselinePhase("fence-hash", phaseStart);
			final String fenceSummary =
				"ATOMIC_SCENE_FENCE seq "
					+ locationContextSequence + " "
					+ fenceResult.summary();
			logTerrainStreaming(fenceSummary);
			if (pendingLiveSurfaceContext == locationContextSequence && layeredSceneActivationState.isPending()) {
				pendingLiveSurfaceContext = 0;
				NativeLayeredTerrainSnapshot terrain = layeredSceneContextState.getNativeTerrainSnapshot();
				if (fenceResult.matches() && layeredSceneActivationState.hasPlayerReceipt()
					&& mc.getRollingSurfaceWindows() == pendingSurfaceRolls + 1 && terrain != null) {
					mc.publishVerifiedSurfaceWindow(terrain.getCurrentChunkX(), terrain.getCurrentChunkY());
					verifiedLiveSurfaceContext = locationContextSequence;
					recordLayeredSceneActivationProgress(layeredSceneActivationState.acceptStaticBaseline(locationContextSequence),
						"live-surface-fence", true);
				} else {
					mc.beginLayeredSceneActivation(true, true);
				}
			}
			finishSceneBaselinePhase("fence-publication", phaseStart);
			/*
			 * The fence proves that the gameplay-owned inner scene agrees
			 * with the server. It is not the complete protocol-v8 visual
			 * product: the outer presentation-only ring follows in paged
			 * baseline packets. Releasing the atomic cover here briefly
			 * rendered the retained previous ring against the new region
			 * base before its replacement arrived.
			 */
			packetsIncoming.packetEnd = length;
			return;
		}
		long phaseStart = BoundaryLoadingDiagnostics.now();
		sceneBaselineState.recordPacket(
			protocolVersion,
			serverTick,
			locationContextSequence,
			scopeIdentity,
			localX,
			localY,
			scenery,
			walls,
			groundItems,
			objectViewDistance,
			sceneryHash,
			wallsHash,
			groundItemsHash,
			presentationCenterSectorX,
			presentationCenterSectorY,
			presentationOuterRadius,
			presentationInnerRadius,
			presentationScenery,
			presentationWalls,
			presentationSceneryHash,
			presentationWallsHash,
			pageCategory,
			pageIndex,
			pageTotal,
			recordsRead,
			pageRecords);
		phaseStart = finishSceneBaselinePhase("page-records", phaseStart);
		sceneBaselineState.pruneLegacyListsOutsideSyncRange(mc);
		phaseStart = finishSceneBaselinePhase("page-prune", phaseStart);
		applyCompleteSceneBaselineToLegacyLists();
		applyCompleteStaticPresentation();
		acceptCompleteAtomicSceneBaseline();
		phaseStart = finishSceneBaselinePhase("page-apply", phaseStart);
		sceneBaselineState.recordSceneDiagnostics(mc);
		finishSceneBaselinePhase("page-diagnostics", phaseStart);
		packetsIncoming.packetEnd = length;
	}

	private static long finishSceneBaselinePhase(String phase, long started) {
		if (started == 0L) return 0L;
		long finished = System.nanoTime();
		BoundaryLoadingDiagnostics.recordPhase("baseline", phase, started, finished - started);
		return finished;
	}

	private static void validateSceneBaselinePageHeader(
		final int protocolVersion,
		final int pageCategory,
		final int pageIndex,
		final int pageTotal,
		final int recordCount) {
		final int recordLimit = protocolVersion
				>= SceneBaselineState.PRESENTATION_PROTOCOL_VERSION
			? SCENE_BASELINE_PRESENTATION_PAGE_SIZE
			: SCENE_BASELINE_PAGE_SIZE;
		if (recordCount < 0 || recordCount > recordLimit) {
			throw new IllegalArgumentException(
				"Scene baseline page exceeds its record limit");
		}
		if (pageCategory == 0) {
			if (pageIndex != 0 || pageTotal != 0 || recordCount != 0) {
				throw new IllegalArgumentException(
					"Empty scene baseline page carried paging state");
			}
			return;
		}
		if (pageCategory == SceneBaselineState.PAGE_ATOMIC_FENCE) {
			if (protocolVersion
					!= SceneBaselineState.ATOMIC_FENCE_PROTOCOL_VERSION
				|| pageIndex != 0
				|| pageTotal != 0
				|| recordCount != 0) {
				throw new IllegalArgumentException(
					"Invalid atomic scene baseline fence page");
			}
			return;
		}
		final boolean authoritative =
			pageCategory == 1 || pageCategory == 2;
		final boolean presentation =
			pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_SCENERY
				|| pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_WALLS;
		if (!authoritative
			&& (!presentation
				|| protocolVersion
					< SceneBaselineState.PRESENTATION_PROTOCOL_VERSION)) {
			throw new IllegalArgumentException(
				"Unsupported scene baseline page category");
		}
		if (pageTotal <= 0 || pageIndex < 0 || pageIndex >= pageTotal) {
			throw new IllegalArgumentException(
				"Scene baseline page index/total is invalid");
		}
	}

	private static void validateSceneBaselineRecord(
		final int protocolVersion,
		final int pageCategory,
		final int x,
		final int y,
		final int type,
		final int centerSectorX,
		final int centerSectorY,
		final int outerRadius,
		final int innerRadius) {
		final boolean scenery =
			pageCategory == 1
				|| pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_SCENERY;
		final boolean walls =
			pageCategory == 2
				|| pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_WALLS;
		if (!scenery && !walls || type != (scenery ? 0 : 1)) {
			throw new IllegalArgumentException(
				"Scene baseline record type disagrees with its page");
		}
		if (protocolVersion
				< SceneBaselineState.PRESENTATION_PROTOCOL_VERSION) {
			return;
		}
		final long outerMinX =
			((long) centerSectorX - outerRadius)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long outerMinY =
			((long) centerSectorY - outerRadius)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long outerMaxXExclusive =
			((long) centerSectorX + outerRadius + 1L)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long outerMaxYExclusive =
			((long) centerSectorY + outerRadius + 1L)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long innerMinX =
			((long) centerSectorX - innerRadius)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long innerMinY =
			((long) centerSectorY - innerRadius)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long innerMaxXExclusive =
			((long) centerSectorX + innerRadius + 1L)
				* SCENE_BASELINE_SECTOR_SIZE;
		final long innerMaxYExclusive =
			((long) centerSectorY + innerRadius + 1L)
				* SCENE_BASELINE_SECTOR_SIZE;
		final boolean inOuter = x >= outerMinX
			&& x < outerMaxXExclusive
			&& y >= outerMinY
			&& y < outerMaxYExclusive;
		final boolean inInner = x >= innerMinX
			&& x < innerMaxXExclusive
			&& y >= innerMinY
			&& y < innerMaxYExclusive;
		final boolean presentation =
			pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_SCENERY
				|| pageCategory
					== SceneBaselineState.PAGE_PRESENTATION_WALLS;
		if (!inOuter || presentation == inInner) {
			throw new IllegalArgumentException(
				"Scene baseline record is outside its ownership ring");
		}
	}

	private void applyCompleteSceneBaselineToLegacyLists() {
		applyCompleteSceneBaselineToLegacyLists(false);
	}

	public void reapplyCompleteSceneBaselineAfterRegionLoad() {
		// A death screen can defer the map load after the respawn baseline has
		// already arrived. Replay it against the new origin instead of waiting
		// for a server-side scenery change that may never occur.
		applyCompleteSceneBaselineToLegacyLists(true);
		applyCompleteStaticPresentation(true);
		acceptCompleteAtomicSceneBaseline();
	}

	private void applyCompleteSceneBaselineToLegacyLists(boolean force) {
		if (mc == null
			|| !sceneBaselineState.hasStoredCompleteBaseline()
			|| !sceneBaselineState.isBaselineOriginLoaded(mc)) {
			return;
		}
		int applyKey = sceneBaselineState.legacyApplyKey(mc);
		if (!force && applyKey == appliedSceneBaselineKey) {
			return;
		}
		if (sceneBaselineState.storedBaselineMatchesLegacy(mc)) {
			appliedSceneBaselineKey = applyKey;
			sceneBaselineState.recordLegacyBaselineVerified();
			return;
		}

        long baselineStart = BoundaryLoadingDiagnostics.now();
        List<SceneBaselineState.Record> scenery = sceneBaselineState.snapshotStoredSceneryRecords();
        boolean reuse = browserBaselineReuse.begin(mc, scenery);
        try {
            if (reuse) {
                RSModel[] removed = new RSModel[mc.getGameObjectInstanceCount() + mc.getWallObjectInstanceCount()];
                int count = 0;
                // Remove all collision flags first, then rebuild the original ordered list.
                // Retained overlapping footprints must not keep bits cleared by another removal.
                for (int i=0;i<mc.getGameObjectInstanceCount();i++) {
                    RSModel model=mc.deferGameObjectSceneRemoval(i);if(model!=null)removed[count++]=model;
                }
                for (int i=0;i<mc.getWallObjectInstanceCount();i++) {
                    RSModel model=mc.deferWallObjectSceneRemoval(i);if(model!=null)removed[count++]=model;
                }
                mc.removeSceneModels(removed,count);
            } else {
                for (int i=0;i<mc.getGameObjectInstanceCount();i++)mc.dematerializeGameObjectInstance(i);
                for (int i=0;i<mc.getWallObjectInstanceCount();i++)mc.dematerializeWallObjectInstance(i);
            }
            mc.setGameObjectInstanceCount(0);mc.setWallObjectInstanceCount(0);
            for (SceneBaselineState.Record record : scenery) addBaselineGameObject(record, reuse);
            for (SceneBaselineState.Record record : sceneBaselineState.snapshotStoredWallRecords()) addBaselineWallObject(record);
        } finally {
            browserBaselineReuse.finish();
            BoundaryLoadingDiagnostics.recordPhase("baseline", "legacy-reconcile", baselineStart,
                baselineStart==0?0:System.nanoTime()-baselineStart);
        }

		appliedSceneBaselineKey = sceneBaselineState.legacyApplyKey(mc);
		sceneBaselineState.recordLegacyBaselineApplied();
	}

	private void applyCompleteStaticPresentation() {
		applyCompleteStaticPresentation(false);
	}

	private void applyCompleteStaticPresentation(boolean force) {
		if (mc == null
			|| !sceneBaselineState.hasStoredCompletePresentation()) {
			return;
		}
		int applyKey = sceneBaselineState.presentationApplyKey(mc);
		if (!force && applyKey == appliedScenePresentationKey) {
			return;
		}
		mc.replaceStaticScenePresentation(
			sceneBaselineState
				.snapshotStoredPresentationSceneryRecords(),
			sceneBaselineState
				.snapshotStoredPresentationWallRecords());
		appliedScenePresentationKey = applyKey;
	}

	private void acceptCompleteAtomicSceneBaseline() {
		if (mc == null
			|| !sceneBaselineState.isCompleteAndOriginLoaded(mc)
			|| appliedSceneBaselineKey
				!= sceneBaselineState.legacyApplyKey(mc)
			|| sceneBaselineState.hasStoredCompletePresentation()
				&& appliedScenePresentationKey
					!= sceneBaselineState.presentationApplyKey(mc)) {
			return;
		}
		boolean activationWasPending =
			layeredSceneActivationState.isPending();
		recordLayeredSceneActivationProgress(
			layeredSceneActivationState.acceptStaticBaseline(
				sceneBaselineState.getLocationContextSequence()),
			"static-baseline",
			activationWasPending);
	}

	private void recordLayeredSceneActivationProgress(
		final boolean completed,
		final String receipt,
		final boolean activationWasPending) {
		refreshLayeredSceneActivationCover();
		BoundaryLoadingDiagnostics.recordAtomicActivationProgress(
			completed,
			layeredSceneActivationState.hasPlayerReceipt(),
			layeredSceneActivationState.hasStaticBaseline(),
			layeredSceneActivationState.getElapsedMillis());
		if (activationWasPending) {
			RendererDiagnosticSession.Record event =
				RendererDiagnosticSession.newEventRecord(
					"renderer.atomic-activation-progress");
			if (event != null) {
				BoundaryLoadingDiagnostics.appendCorrelation(event);
				event.string("receipt", receipt);
				event.number(
					"contextSequence",
					layeredSceneActivationState.getSequence());
				event.bool(
					"playerReceipt",
					layeredSceneActivationState.hasPlayerReceipt());
				event.bool(
					"staticBaseline",
					layeredSceneActivationState.hasStaticBaseline());
				event.bool("completed", completed);
				event.number(
					"elapsedMillis",
					layeredSceneActivationState.getElapsedMillis());
				RendererDiagnosticSession.writeEventRecord(event);
			}
		}
		if (!completed) {
			return;
		}
		final String summary =
			"ATOMIC_SCENE_ACTIVATION "
				+ layeredSceneActivationState.summary();
		logTerrainStreaming(summary);
	}

	private void addBaselineGameObject(SceneBaselineState.Record record, boolean reuse) {
		com.openrsc.client.entityhandling.defs.GameObjectDef def = EntityHandler.getObjectDef(record.id);
		if (def == null || def.modelID < 0) {
			return;
		}
		int localX = record.x - mc.getMidRegionBaseX();
		int localZ = record.y - mc.getMidRegionBaseZ();
		try {
			mc.getWorld().registerObjectDir(localX, localZ, record.direction);
		} catch (RuntimeException ex) {
			System.out.println("Scene baseline loc error: " + ex.getMessage());
			return;
		}

		int instanceIndex = mc.getGameObjectInstanceCount();
        RSModel model = reuse ? browserBaselineReuse.take(record) : null;
        boolean wasClone = model == null;
        if (wasClone) model = mc.cloneBrowserPresentationGameObject(record.id, BrowserPresentationCloneCache.BASELINE);
		applyExpandedGameObjectPickBounds(record.id, model);
		model.key = instanceIndex;
		if (wasClone) model.addRotation(0, record.direction * 32, 0);
		model.setDiffuseLightAndColor(-50, -10, -50, 48, 48, true, 117);

		mc.setGameObjectInstanceX(instanceIndex, localX);
		mc.setGameObjectInstanceZ(instanceIndex, localZ);
		mc.setGameObjectInstanceID(instanceIndex, record.id);
		mc.setGameObjectInstanceDir(instanceIndex, record.direction);
		mc.setGameObjectInstanceModel(instanceIndex, model);
		mc.setGameObjectInstanceMaterialized(instanceIndex, false);
		mc.materializeGameObjectInstance(instanceIndex);
		mc.setGameObjectInstanceCount(instanceIndex + 1);
        if (reuse) browserBaselineReuse.remember(mc, record.id, model, wasClone);
	}

	private void addBaselineWallObject(SceneBaselineState.Record record) {
		int instanceIndex = mc.getWallObjectInstanceCount();
		int localX = record.x - mc.getMidRegionBaseX();
		int localZ = record.y - mc.getMidRegionBaseZ();
		mc.setWallObjectInstanceModel(instanceIndex, null);
		mc.setWallObjectInstanceX(instanceIndex, localX);
		mc.setWallObjectInstanceZ(instanceIndex, localZ);
		mc.setWallObjectInstanceID(instanceIndex, record.id);
		mc.setWallObjectInstanceDir(instanceIndex, record.direction);
		mc.setWallObjectInstanceMaterialized(instanceIndex, false);
		mc.materializeWallObjectInstance(instanceIndex);
		mc.setWallObjectInstanceCount(instanceIndex + 1);
	}

	private void showGameObjects(int length) {
		if (applyPreparedSurfaceAdds(length, false)) return;
		LegacyStaticSceneDeltaBatch batch =
			new LegacyStaticSceneDeltaBatch(false);
		while (length > packetsIncoming.packetEnd) {
			if (packetsIncoming.getUnsignedByte() != 255) {
				--packetsIncoming.packetEnd;
				int id = packetsIncoming.getShort();
				int xTile = mc.getLocalPlayerX() + packetsIncoming.getByte();
				int zTile = mc.getLocalPlayerZ() + packetsIncoming.getByte();
				int dir = packetsIncoming.getByte();
				batch.addTileUpdate(id, xTile, zTile, dir);
			} else {
				int regionX = (mc.getLocalPlayerX()
					+ packetsIncoming.getByte()) >> 3;
				int regionZ = (mc.getLocalPlayerZ()
					+ packetsIncoming.getByte()) >> 3;
				batch.addRegionClear(regionX, regionZ);
			}
		}
		applyLegacyGameObjectBatch(batch);
	}

	private boolean applyPreparedSurfaceAdds(int length, boolean wall) {
		if (!mudclient.PREPARED_SURFACE_ADDS || packetsIncoming != surfaceHandoffReplay || pendingLiveSurfaceContext <= 0) return false;
		int kind = wall ? 2 : 1;
		if ((preparedSurfaceAddPacketsChecked & kind) != 0) return false;
		preparedSurfaceAddPacketsChecked |= kind;
		int offset = wall ? 3 : 0;
		preparedSurfaceAddsWork[offset]++;
		PreparedSurfaceSceneryAdds prepared = mc.getRollingPreparedSurfaceAdds();
		if (prepared == null || !prepared.at(mc.getMidRegionBaseX(), mc.getMidRegionBaseZ())
			|| !prepared.matches(packetsIncoming.dataBuffer, packetsIncoming.packetEnd, length,
				mc.getLocalPlayerX(), mc.getLocalPlayerZ(), wall)) return false;
		packetsIncoming.packetEnd = length;
		preparedSurfaceAddsWork[offset + 1]++;
		List<LegacyStaticSceneDeltaBatch.Record> additions = prepared.additions(wall);
		preparedSurfaceAddsWork[offset + 2] += additions.size();
		if (wall) {
			for (LegacyStaticSceneDeltaBatch.Record row : additions) {
				if (!mc.hasWallObjectInstanceCapacity()) break;
				addLegacyWallObject(row);
			}
		} else {
			for (LegacyStaticSceneDeltaBatch.Record row : additions) {
				mc.getWorld().registerObjectDir(row.getX(), row.getZ(), row.getDirection());
			}
			for (LegacyStaticSceneDeltaBatch.Record row : additions) addLegacyGameObject(row);
		}
		return true;
	}

	private void applyLegacyGameObjectBatch(
			final LegacyStaticSceneDeltaBatch batch) {
		RSModel[] sceneRemovals =
			new RSModel[mc.getGameObjectInstanceCount()];
		int sceneRemovalCount = 0;
		int retained = 0;
		for (int index = 0;
				index < mc.getGameObjectInstanceCount(); index++) {
			if (batch.removesExisting(
					mc.getGameObjectInstanceX(index),
					mc.getGameObjectInstanceZ(index),
					mc.getGameObjectInstanceDir(index))) {
				RSModel removed = mc.deferGameObjectSceneRemoval(index);
				if (removed != null) {
					sceneRemovals[sceneRemovalCount++] = removed;
				}
				continue;
			}
			if (retained != index) {
				mc.setGameObjectInstanceX(
					retained, mc.getGameObjectInstanceX(index));
				mc.setGameObjectInstanceZ(
					retained, mc.getGameObjectInstanceZ(index));
				mc.setGameObjectInstanceID(
					retained, mc.getGameObjectInstanceID(index));
				mc.setGameObjectInstanceDir(
					retained, mc.getGameObjectInstanceDir(index));
				mc.setGameObjectInstanceModel(
					retained, mc.getGameObjectInstanceModel(index));
				mc.setGameObjectInstanceMaterialized(
					retained, mc.isGameObjectInstanceMaterialized(index));
				mc.setGameObjectInstancePendingAreaLoad(
					retained, mc.isGameObjectInstancePendingAreaLoad(index));
			}
			retained++;
		}
		mc.removeSceneModels(sceneRemovals, sceneRemovalCount);
		mc.setGameObjectInstanceCount(retained);

		for (LegacyStaticSceneDeltaBatch.Record record : batch.records()) {
			if (!record.isRegionClear()) {
				mc.getWorld().registerObjectDir(
					record.getX(), record.getZ(), record.getDirection());
			}
		}
		for (LegacyStaticSceneDeltaBatch.Record record :
				batch.survivingAdds()) {
			addLegacyGameObject(record);
		}
	}

	private void addLegacyGameObject(
			final LegacyStaticSceneDeltaBatch.Record record) {
		if (!mc.hasGameObjectInstanceCapacity()) {
			return;
		}
		int instanceIndex = mc.getGameObjectInstanceCount();
		int id = record.getId();
		int dir = record.getDirection();
		int xTile = record.getX();
		int zTile = record.getZ();
		RSModel m = mc.takePreparedIncomingScenery(xTile, zTile, id, dir);
        if (m == null) m = mc.takeStreetModel(instanceIndex, id, xTile, zTile, dir);
		if (m == null) {
			m = mc.cloneBrowserPresentationGameObject(id, BrowserPresentationCloneCache.LEGACY_DELTA);
			m.addRotation(0, dir * 32, 0);
			m.setDiffuseLightAndColor(-50, -10, -50, 48, 48, true, 117);
		}
		applyExpandedGameObjectPickBounds(id, m);
		m.key = instanceIndex;

		mc.setGameObjectInstanceX(instanceIndex, xTile);
		mc.setGameObjectInstanceZ(instanceIndex, zTile);
		mc.setGameObjectInstanceID(instanceIndex, id);
		mc.setGameObjectInstanceDir(instanceIndex, dir);
		mc.setGameObjectInstanceModel(instanceIndex, m);
		mc.setGameObjectInstanceMaterialized(instanceIndex, false);
		mc.setGameObjectInstancePendingAreaLoad(instanceIndex, mc.isAreaLoadPending());
		mc.materializeGameObjectInstance(instanceIndex);
		mc.setGameObjectInstanceCount(instanceIndex + 1);
	}

	private void applyExpandedGameObjectPickBounds(int objectId, RSModel model) {
		if (model == null || !usesExpandedGameObjectPickBounds(objectId)) {
			return;
		}
		model.setPickBoundsScale(3);
	}

	private boolean usesExpandedGameObjectPickBounds(int objectId) {
		com.openrsc.client.entityhandling.defs.GameObjectDef def =
			com.openrsc.client.entityhandling.EntityHandler.getObjectDef(objectId);
		if (def == null) {
			return false;
		}
		if (objectId == 191) {
			return true;
		}
		return def.getType() == 0 && isHarvestCommand(def.getCommand1());
	}

	private boolean isHarvestCommand(String command) {
		return command != null && command.equalsIgnoreCase("Harvest");
	}

	private void removeItem() {
		int slot = packetsIncoming.getUnsignedByte();
		mc.setInventoryItemCount(mc.getInventoryItemCount() - 1);

		for (int index = slot; index < mc.getInventoryItemCount(); ++index) {
			mc.setInventoryItem(index, mc.getInventoryItem(index + 1).clone());
		}
		if (mc.getInventoryItemCount() < mc.getInventory().length) {
			mc.setInventoryItem(mc.getInventoryItemCount(), new Item());
		}
	}


	private void gotCombatStylePacket() {
		mc.timeOfLastCombatStylePacket = System.currentTimeMillis();
		mc.proposedStyle = packetsIncoming.getByte();
	}

	private void gotUnlockedPlayerAppearancesPacket() {
		int unlockedHairStyles = packetsIncoming.get32();
		int unlockedBodyTypes = packetsIncoming.get32();
		int unlockedSkinColours = packetsIncoming.get32();
		int unlockedHairColours = packetsIncoming.get32();
		int unlockedTopColours = packetsIncoming.get32();
		int unlockedBottomColours = packetsIncoming.get32();

		if (unlockedHairStyles > 256) {
			this.mc.showMessage(false, null,
				"UnlockedHairStyles out of byte boundary: " + unlockedHairStyles + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;
		}
		if (unlockedBodyTypes > 256) {
			this.mc.showMessage(false, null,
				"UnlockedBodyTypes out of byte boundary: " + unlockedBodyTypes + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;
		}
		if (unlockedSkinColours > 256) {
			this.mc.showMessage(false, null,
				"UnlockedSkinColours out of byte boundary: " + unlockedSkinColours + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;

		}
		if (unlockedHairColours > 256) {
			this.mc.showMessage(false, null,
				"UnlockedHairColours out of byte boundary: " + unlockedHairColours + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;
		}
		if (unlockedTopColours > 256) {
			this.mc.showMessage(false, null,
				"UnlockedTopColours out of byte boundary: " + unlockedTopColours + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;
		}
		if (unlockedBottomColours > 256) {
			this.mc.showMessage(false, null,
				"UnlockedBottomColours out of byte boundary: " + unlockedBottomColours + ". You will need a new client.", MessageType.GAME, 0,
				null);
			return;
		}

		packetsIncoming.startBitAccess();
		// for (int i = 0; i < unlockedHairStyles; i++) {
		packetsIncoming.getBitMask(unlockedHairStyles);
		// }
		//for (int i = 0; i < unlockedBodyTypes; i++) {
		packetsIncoming.getBitMask(unlockedBodyTypes);
		// }
		for (int i = 0; i < unlockedSkinColours; i++) {
			mc.unlockedSkinColours[i] = (packetsIncoming.getBitMask(1) == 1);
		}
		/*
		for (int i = 0; i < unlockedHairColours; i++) {

		}
		for (int i = 0; i < unlockedTopColours; i++) {

		}
		for (int i = 0; i < unlockedBottomColours; i++) {

		}
		 */
	}

	private ChargeSummary readChargeSummary(int length) {
		if (packetsIncoming.packetEnd >= length) return null;
		int cap = packetsIncoming.getShort();
		return cap == 0 ? null : new ChargeSummary(cap, packetsIncoming.getShort(), packetsIncoming.getShort());
	}

	private void updateInventoryItem(int length) {
		int encodedSlot = packetsIncoming.getUnsignedByte();
		int slot = encodedSlot & 0x7F;
		int cell = (encodedSlot & 0x80) != 0 ? packetsIncoming.getUnsignedByte() : slot;
		if (slot >= mc.getInventoryCapacity()) {
			throw new IllegalStateException("Inventory slot update exceeds negotiated capacity");
		}
		int itemID = packetsIncoming.getShort();
		boolean noted = packetsIncoming.getUnsignedByte() == 1;
		int stackSize = 1;
		if (com.openrsc.client.entityhandling.EntityHandler.getItemDef(itemID & 32767).isStackable() || noted) {
			stackSize = packetsIncoming.get32();
		}
		mc.setInventoryItemID(slot, FastMath.bitwiseAnd(itemID, 32767));
		mc.setInventoryItemEquipped(slot, itemID / '\u8000');
		mc.getInventoryItem(slot).setNoted(noted);
		mc.setInventoryItemSize(slot, stackSize);
		mc.getInventoryItem(slot).chargeSummary = readChargeSummary(length);
		logThrownAmmoAmount("inventory_slot", slot, itemID, noted, stackSize);
		mc.setInventoryDisplaySlot(slot, cell);
		if (slot >= mc.getInventoryItemCount()) {
			mc.setInventoryItemCount(1 + slot);
		}
	}

	private void updateInventory(int length) {
		for (int i = 0; i < Config.S_PLAYER_INVENTORY_SLOTS; i++) {
			Item item = mc.getInventoryItem(i);
			item.setItemDef(null);
			item.setAmount(0);
			item.setEquipped(false);
			item.setNoted(false);
			item.setCharges(0);
			item.chargeSummary = null;
			item.setDurability(0);
		}
		int encodedCount = packetsIncoming.getUnsignedByte();
		int count = encodedCount & 0x7F;
		if (count > mc.getInventoryCapacity()) {
			throw new IllegalStateException("Inventory packet exceeds negotiated capacity");
		}
		int[] positions = null;
		if ((encodedCount & 0x80) != 0) {
			positions = new int[Config.S_PLAYER_INVENTORY_SLOTS];
			for (int i = 0; i < count; i++) positions[i] = packetsIncoming.getUnsignedByte();
		}
		mc.setInventoryItemCount(count);
		for (int i = 0; i < mc.getInventoryItemCount(); ++i) {
			int itemID = packetsIncoming.getShort();
			mc.setInventoryItemID(i, itemID);
			mc.setInventoryItemEquipped(i, packetsIncoming.getByte());

			// must always check for this even if server config has notes off, in case they were enabled previously
			boolean noted = packetsIncoming.getByte() == 1;

			mc.getInventoryItem(i).setNoted(noted);
			if (com.openrsc.client.entityhandling.EntityHandler.getItemDef(itemID, noted).isStackable()) {
				mc.setInventoryItemSize(i, packetsIncoming.get32());
			} else {
				mc.setInventoryItemSize(i, 1);
			}
			logThrownAmmoAmount("inventory_full", i, itemID, noted, mc.getInventoryItemSize(i));
		}
		for (int i = 0; i < count; i++) mc.getInventoryItem(i).chargeSummary = readChargeSummary(length);
		mc.setInventoryDisplaySlots(positions);
	}

	private void updateInventoryCapacity() {
		mc.setInventoryCapacity(packetsIncoming.getUnsignedByte());
	}

	private void removeInventoryItem() {
		int slot = packetsIncoming.getUnsignedByte();
		int inventoryCount = mc.getInventoryItemCount();
		if (slot < 0 || slot >= inventoryCount) {
			return;
		}
		for (int i = slot; i < inventoryCount - 1; i++) {
			mc.setInventoryItem(i, mc.getInventoryItem(i + 1).clone());
		}
		Item lastItem = mc.getInventoryItem(inventoryCount - 1);
		lastItem.setItemDef((com.openrsc.client.entityhandling.defs.ItemDef) null);
		lastItem.setAmount(0);
		lastItem.chargeSummary = null;
		lastItem.setEquipped(false);
		lastItem.setNoted(false);
		lastItem.setCharges(0);
		lastItem.setDurability(0);
		mc.removeInventoryDisplaySlot(slot, inventoryCount);
		mc.setInventoryItemCount(inventoryCount - 1);
	}

	private void updateEquipmentSlot(int length) {
		int slot = EquipmentSlotMapping.serverToClient(packetsIncoming.getByte());
		int id = packetsIncoming.getShort();
		int amount = 1;
		if (id == 0xFFFF) {
			mc.equippedItems[slot] = null;
			mc.equippedItemAmount[slot] = 0;
		} else {
			ItemDef item = EntityHandler.getItemDef(id);
			if (item == null)
				return;
			if (item.isStackable())
				amount = packetsIncoming.get32();
			mc.equippedItems[slot] = item;
			mc.equippedItemAmount[slot] = amount;
			logThrownAmmoAmount("equipment_slot", slot, id, false, amount);
		}
		mc.equippedCharges[slot] = readChargeSummary(length);

	}

	private void updateEquipment(int length) {
		int equipCount = packetsIncoming.getUnsignedByte();
		int[] positions = new int[equipCount];
		java.util.Arrays.fill(mc.equippedCharges, null);

		int equipslot = 0;
		int itemID = 0;

		for (int i = 0; i < Config.S_PLAYER_SLOT_COUNT; i++) {
			mc.equippedItems[i] = null;
			mc.equippedItemAmount[i] = 0;
		}

		for (int i = 0; i < equipCount; i++) {
			equipslot = EquipmentSlotMapping.serverToClient(packetsIncoming.getByte());
			itemID = packetsIncoming.getShort();
			positions[i] = equipslot;
			mc.equippedItems[equipslot] = EntityHandler.getItemDef(itemID);
			if (mc.equippedItems[equipslot].isStackable())
				mc.equippedItemAmount[equipslot] = packetsIncoming.get32();
			else
				mc.equippedItemAmount[equipslot] = 1;
			logThrownAmmoAmount("equipment_full", equipslot, itemID, false, mc.equippedItemAmount[equipslot]);
		}
		for (int position : positions) mc.equippedCharges[position] = readChargeSummary(length);
	}

	private void showWalls(int length) {
		if (applyPreparedSurfaceAdds(length, true)) return;
		LegacyStaticSceneDeltaBatch batch =
			new LegacyStaticSceneDeltaBatch(true);
		while (length > packetsIncoming.packetEnd) {
			if (packetsIncoming.getUnsignedByte() == 255) {
				int regionX = (mc.getLocalPlayerX()
					+ packetsIncoming.getByte()) >> 3;
				int regionZ = (mc.getLocalPlayerZ()
					+ packetsIncoming.getByte()) >> 3;
				batch.addRegionClear(regionX, regionZ);
			} else {
				--packetsIncoming.packetEnd;
				int id = packetsIncoming.getShort();
				int x = mc.getLocalPlayerX() + packetsIncoming.getByte();
				int y = mc.getLocalPlayerZ() + packetsIncoming.getByte();
				int direction = packetsIncoming.getByte();
				batch.addTileUpdate(id, x, y, direction);
			}
		}
		applyLegacyWallObjectBatch(batch);
	}

	private void applyLegacyWallObjectBatch(
			final LegacyStaticSceneDeltaBatch batch) {
		RSModel[] sceneRemovals =
			new RSModel[mc.getWallObjectInstanceCount()];
		int sceneRemovalCount = 0;
		int retained = 0;
		for (int index = 0;
				index < mc.getWallObjectInstanceCount(); index++) {
			if (batch.removesExisting(
					mc.getWallObjectInstanceX(index),
					mc.getWallObjectInstanceZ(index),
					mc.getWallObjectInstanceDir(index))) {
				RSModel removed = mc.deferWallObjectSceneRemoval(index);
				if (removed != null) {
					sceneRemovals[sceneRemovalCount++] = removed;
				}
				continue;
			}
			if (retained != index) {
				mc.setWallObjectInstanceModel(
					retained, mc.getWallObjectInstanceModel(index));
				mc.setWallObjectInstanceX(
					retained, mc.getWallObjectInstanceX(index));
				mc.setWallObjectInstanceZ(
					retained, mc.getWallObjectInstanceZ(index));
				mc.setWallObjectInstanceDir(
					retained, mc.getWallObjectInstanceDir(index));
				mc.setWallObjectInstanceID(
					retained, mc.getWallObjectInstanceID(index));
				mc.setWallObjectInstanceMaterialized(
					retained, mc.isWallObjectInstanceMaterialized(index));
				mc.setWallObjectInstancePendingAreaLoad(
					retained, mc.isWallObjectInstancePendingAreaLoad(index));
			}
			retained++;
		}
		mc.removeSceneModels(sceneRemovals, sceneRemovalCount);
		mc.setWallObjectInstanceCount(retained);

		for (LegacyStaticSceneDeltaBatch.Record record :
				batch.survivingAdds()) {
			if (!mc.hasWallObjectInstanceCapacity()) {
				break;
			}
			addLegacyWallObject(record);
		}
	}

	private void addLegacyWallObject(LegacyStaticSceneDeltaBatch.Record record) {
		int instanceIndex = mc.getWallObjectInstanceCount();
		mc.setWallObjectInstanceModel(instanceIndex, null);
		mc.setWallObjectInstanceX(instanceIndex, record.getX());
		mc.setWallObjectInstanceZ(instanceIndex, record.getZ());
		mc.setWallObjectInstanceID(instanceIndex, record.getId());
		mc.setWallObjectInstanceDir(instanceIndex, record.getDirection());
		mc.setWallObjectInstanceMaterialized(instanceIndex, false);
		mc.setWallObjectInstancePendingAreaLoad(instanceIndex, mc.isAreaLoadPending());
		mc.materializeWallObjectInstance(instanceIndex);
		mc.setWallObjectInstanceCount(instanceIndex + 1);
	}

	private void showNPCs(int length) {
		mc.setNpcCacheCount(mc.getNpcCount());
		mc.setNpcCount(0);

		for (int i = 0; i < mc.getNpcCacheCount(); ++i) {
			mc.setNpcFromCache(i, mc.getNpc(i));
		}

		packetsIncoming.startBitAccess();
		int count = readLocalMobCount();
        if (count > mc.getNpcCacheCount() || count > NpcCapacityContract.VISIBLE_NPC_LIMIT
                || packetsIncoming.getBitHead() > length * 8) {
            throw new IllegalArgumentException("Invalid NPC local cache count");
        }
		int tileSize = mc.getTileSize();

		int waypointCurrentIndex, rsDir, waypointX, var12, i;
		for (i = 0; count > i; ++i) {
			ORSCharacter npc = mc.getNpcFromCache(i);
			int var7 = packetsIncoming.getBitMask(1);
			if (var7 != 0) {
				var12 = packetsIncoming.getBitMask(1);
				if (var12 != 0) {
					int nextSpriteOffset = packetsIncoming.getBitMask(2);
					if (nextSpriteOffset == 3) {
						mc.detachNpcCombatEffect(npc);
						if (npc != null) {
							mc.invalidateCustomNpcMovementTarget(npc.serverIndex);
                            mc.invalidateRemovedNpcProjectiles(npc.serverIndex);
							npc.clearTransientVisualState();
						}
						continue;
					}
					int nextSprite = (nextSpriteOffset << 2) + packetsIncoming.getBitMask(2);
					if (npc != null) {
						mc.invalidateCustomNpcMovementTarget(npc.serverIndex);
						npc.animationNext = nextSprite;
					}
				} else {
					rsDir = packetsIncoming.getBitMask(3);
					waypointCurrentIndex = npc.waypointIndexCurrent;
					waypointX = npc.waypointsX[waypointCurrentIndex];
					if (rsDir == 2 || rsDir == 1 || rsDir == 3) {
						waypointX += tileSize;
					}

					int waypointY = npc.waypointsZ[waypointCurrentIndex];
					if (rsDir == 6 || rsDir == 5 || rsDir == 7) {
						waypointX -= tileSize;
					}

					if (rsDir == 4 || rsDir == 3 || rsDir == 5) {
						waypointY += tileSize;
					}

					if (rsDir == 0 || rsDir == 1 || rsDir == 7) {
						waypointY -= tileSize;
					}

					npc.waypointIndexCurrent = waypointCurrentIndex = (waypointCurrentIndex + 1) % 10;
					npc.animationNext = rsDir;
					npc.waypointsX[waypointCurrentIndex] = waypointX;
					npc.waypointsZ[waypointCurrentIndex] = waypointY;
				}
			}

			mc.reconcileCustomNpcMovementTarget(npc);
			mc.setNpc(mc.getNpcCount(), npc);
			mc.setNpcCount(mc.getNpcCount() + 1);
		}

        while (length * 8 >= packetsIncoming.getBitHead() + NPC_COORD_ADD_ENTRY_BITS) {
            if (mc.getNpcCount() >= NpcCapacityContract.VISIBLE_NPC_LIMIT) {
                throw new IllegalArgumentException("NPC additions exceed supported view budget");
            }
            NpcSpawnRecord record = NpcSpawnRecord.read(packetsIncoming, length);
            mc.createNpc(record.sprite, record.definition,
                (record.offsetX + mc.getLocalPlayerX()) * tileSize + 64,
                (record.offsetZ + mc.getLocalPlayerZ()) * tileSize + 64, record.index);
        }
        NpcSpawnRecord.requirePadding(packetsIncoming, length);

		packetsIncoming.endBitAccess();
	}

	private void updateNPCAppearances() {
		int numberOfUpdates = packetsIncoming.getShort();

		for (int update = 0; numberOfUpdates > update; ++update) {
			int sender = packetsIncoming.getShort();
			ORSCharacter npc = mc.getNpcFromServer(sender);
			int updateType = packetsIncoming.getUnsignedByte();
			if (updateType == 1) { // NPC Chat
				int chatRecipient = packetsIncoming.getShort();
                String message = packetsIncoming.readString();
				if (npc != null) {
					npc.messageTimeout = 150;
					npc.message = message;
					if (mc.getLocalPlayer().serverIndex == chatRecipient) {
						mc.showMessage(false, null,
							com.openrsc.client.entityhandling.EntityHandler.getNpcDef(npc.npcId).getName() + ": " + npc.message,
							MessageType.QUEST, 0, null, "@yel@");

						// Discord update
						Discord.setLastUpdate("Questing");
					}
				}

			} else if (updateType == 2) { // NPC Hitpoints
				int damage = packetsIncoming.getUnsignedByte();
				int currentHits = packetsIncoming.getUnsignedByte();
				int maximumHits = packetsIncoming.getUnsignedByte();

				if (null != npc) {
					npc.damageTaken = damage;
					npc.floatingHitSplats.legacyDamage(damage);
					npc.healthMax = maximumHits;
					npc.combatTimeout = 200;
					npc.healthCurrent = currentHits;
				}
			} else if (updateType == 3) {
				int sprite = packetsIncoming.getShort();
				int shooterServerIndex = packetsIncoming.getShort();
				if (null != npc) {
					npc.attackingNpcServerIndex = shooterServerIndex;
					mc.markNpcProjectileAttack(shooterServerIndex);
					npc.projectileRange = mc.getProjectileMaxRange();
					npc.projectileMirrored = false;
					npc.pendingCombatEffectType = 0;
					npc.attackingPlayerServerIndex = -1;
					npc.incomingProjectileSprite = getProjectileDefForUpdate(sprite, "npc", sender, shooterServerIndex);
					npc.incomingBowArrow = false;
					mc.startAssignedProjectile(npc);
				}
			} else if (updateType == 4) {
				int sprite = packetsIncoming.getShort();
				int shooterServerIndex = packetsIncoming.getShort();
				if (npc != null) {
					npc.projectileRange = mc.getProjectileMaxRange();
					npc.projectileMirrored = false;
					npc.pendingCombatEffectType = 0;
					npc.attackingNpcServerIndex = -1;
					npc.attackingPlayerServerIndex = shooterServerIndex;
					npc.incomingProjectileSprite = getProjectileDefForUpdate(sprite, "npc", sender, shooterServerIndex);
					npc.incomingBowArrow = mc.startBowShot(shooterServerIndex, npc, sprite == SHORTBOW_ARROW);
					mc.startAssignedProjectile(npc);
				}
			} else if (updateType == 5) {
				int skull = packetsIncoming.getUnsignedByte();
				if (null != npc) {
					npc.skull = skull;
				}
			} else if (updateType == 6) {
				int wield = packetsIncoming.getUnsignedByte();
				int wield2 = packetsIncoming.getUnsignedByte();
				if (null != npc) {
					npc.wield = wield;
					npc.wield2 = wield2;
				}
			} else if (updateType == 7) {
				int itemType = packetsIncoming.getShort();
				if (null != npc) {
					//npc.bubbleTimeout = 150;
					npc.bubbleItem = itemType;
				}
			} else if (updateType == 10) {
				int effectType = packetsIncoming.getUnsignedByte();
				if (mc.receiveAttackPose(npc, effectType)) continue;
					if (npc != null) {
						if (effectType > 0 && !ClericBlessingContract.isRecipientOnlyBuffAnimation(effectType)
							&& !ClericBlessingContract.isNpcCurseAnimation(effectType)
							&& !DarkBeastChargePose.isPose(npc, effectType)) {
							mc.detachNpcCombatEffect(npc);
						}
						mc.applyNpcCombatEffectUpdate(npc, effectType);
					}
			} else if (updateType == 11) {
				int hitSplatType = packetsIncoming.getUnsignedByte();
				int amount = packetsIncoming.getUnsignedByte();
				int currentHits = packetsIncoming.getUnsignedByte();
				int maximumHits = packetsIncoming.getUnsignedByte();
				if (npc != null) {
					npc.healthMax = maximumHits;
						npc.healthCurrent = currentHits;
						npc.combatTimeout = Math.max(npc.combatTimeout, ORSCharacter.HIT_SPLAT_TIMEOUT);
						npc.setHitSplat(hitSplatType, amount);
					}
			} else if (updateType == 12) {
				boolean suppressAttackOption = packetsIncoming.getUnsignedByte() != 0;
				if (npc != null) {
					npc.suppressAttackOption = suppressAttackOption;
				}
			} else if (updateType == 13) {
				int currentHits = packetsIncoming.getUnsignedByte();
				int maximumHits = packetsIncoming.getUnsignedByte();
				if (npc != null) {
					npc.healthCurrent = currentHits;
					npc.healthMax = maximumHits;
				}
			} else if (updateType == 14) {
				int direction = packetsIncoming.getUnsignedByte();
				if (npc != null) {
					npc.animationNext = direction;
					npc.direction = ORSCharacterDirection.lookup(direction);
				}
			} else if (updateType == 15) {
				boolean spiritSummon = packetsIncoming.getUnsignedByte() != 0;
				if (npc != null) {
					npc.spiritSummon = spiritSummon;
				}
            } else if (updateType == 16) {
                int value=packetsIncoming.getUnsignedByte();
                if(value>1)throw new IllegalArgumentException("Invalid NPC phase flag");
                if(npc!=null)npc.nonCorporeal=value==1;
            } else {
                throw new IllegalArgumentException("Unsupported NPC appearance update type: " + updateType);
            }
		}
	}

	private void showOptionsMenu(int length) {
		int count = packetsIncoming.getUnsignedByte();
		mc.setOptionsMenuCount(count);
		for (int i = 0; count > i; ++i) {
			mc.setOptionsMenuText(i, packetsIncoming.readString());
		}
		int dialogueId = length - packetsIncoming.packetEnd == Integer.BYTES ? packetsIncoming.get32() : 0;
		mc.showOptionsMenu(dialogueId);
	}

	private void requestInterfacePreviews(int length) {
		if (!RenderSurfaceSettings.isInterfacePreviewEnabled() || Config.isAndroid()
			|| length > packetsIncoming.dataBuffer.length || length - packetsIncoming.packetEnd > 128) return;
		while (packetsIncoming.packetEnd < length) {
			int start = packetsIncoming.packetEnd;
			int end = start;
			while (end < length && packetsIncoming.dataBuffer[end] != 10) end++;
			if (end == length) return;
			String tag = new String(packetsIncoming.dataBuffer, start, end - start, java.nio.charset.StandardCharsets.US_ASCII);
			packetsIncoming.packetEnd = end + 1;
			if ("dialogue-presentation/1".equals(tag)) {
				clientStream.newPacket(157);
				clientStream.finishPacket();
			} else if ("online-sidebar/1".equals(tag)) {
				mc.onlineSidebarSupported = true;
			} else if ("death-items/1".equals(tag)) {
				mc.deathItemsSupported = true;
			} else if ("quest-completion/1".equals(tag)) {
				clientStream.newPacket(199);
				clientStream.bufferBits.putByte(33);
				clientStream.finishPacket();
			}
		}
	}

	private void showDeathItems(int length) {
		if (!mc.deathItemsSupported || length > packetsIncoming.dataBuffer.length
			|| length - packetsIncoming.packetEnd < 7) return;
		int requestId = packetsIncoming.get32();
		int status = packetsIncoming.getUnsignedByte();
		int kept = packetsIncoming.getUnsignedByte();
		int count = packetsIncoming.getUnsignedByte();
		if (requestId <= 0 || status > 1 || status == 1 && count != 0 || kept > count
			|| length - packetsIncoming.packetEnd != count * 11) return;
		java.util.List<DeathItemsWindow.Entry> entries = new java.util.ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int id = packetsIncoming.getShort();
			int amount = packetsIncoming.get32();
			int noted = packetsIncoming.getUnsignedByte();
			int basePrice = packetsIncoming.get32();
			if (amount <= 0 || noted > 1 || basePrice < 0) return;
			entries.add(new DeathItemsWindow.Entry(id, noted != 0, basePrice, amount));
		}
		mc.receiveDeathItems(requestId, entries, kept, status == 1);
	}

	private void showQuestReward(int length) {
		if (!RenderSurfaceSettings.isInterfacePreviewEnabled() || Config.isAndroid() || length > packetsIncoming.dataBuffer.length
			|| length - packetsIncoming.packetEnd < 3) return;
		int kind = packetsIncoming.getUnsignedByte();
		if (kind != 1 && kind != 2) return;
		String quest = readQuestRewardText(length);
		if (quest == null || quest.isEmpty() || packetsIncoming.packetEnd >= length) return;
		int count = packetsIncoming.getUnsignedByte();
		if (count > 120) return;
		java.util.List<String> rewards = new java.util.ArrayList<>(count);
		for (int row = 0; row < count; row++) {
			String reward = readQuestRewardText(length);
			if (reward == null) return;
			rewards.add(reward);
		}
		if (packetsIncoming.packetEnd == length) mc.showQuestReward(quest, rewards, kind == 2);
	}

	private String readQuestRewardText(int length) {
		if (packetsIncoming.packetEnd >= length) return null;
		int bytes = packetsIncoming.getUnsignedByte();
		int start = packetsIncoming.packetEnd;
		if (bytes > 240 || bytes > length - start) return null;
		packetsIncoming.packetEnd += bytes;
		return new String(packetsIncoming.dataBuffer, start, bytes, java.nio.charset.StandardCharsets.UTF_8);
	}

	private void updateDialoguePresentation(int length) {
		if (!RenderSurfaceSettings.isInterfacePreviewEnabled() || Config.isAndroid() || length < 7
			|| packetsIncoming.getUnsignedByte() != 1) return;

		int type = packetsIncoming.getUnsignedByte();
		int id = packetsIncoming.get32();
		if (id <= 0) return;
		int remaining = length - packetsIncoming.packetEnd;
		switch (type) {
			case 1:
				if (remaining == 2) mc.openDialoguePresentation(id, packetsIncoming.getShort() & 0xFFFF);
				break;
			case 2:
			case 3:
				if (remaining <= 2048) {
					String line = new String(packetsIncoming.dataBuffer, packetsIncoming.packetEnd, remaining,
						java.nio.charset.StandardCharsets.UTF_8);
					mc.updateDialogueLine(id, type == 2, line);
				}
				break;
			case 4:
				if (remaining == 0) mc.closeDialoguePresentation(id);
				break;
		}
	}

	private void loadArea() {
		int playerIndex=packetsIncoming.getShort(),offsetX=packetsIncoming.getShort(),offsetY=packetsIncoming.getShort(),plane=packetsIncoming.getShort(),stride=packetsIncoming.getShort();
		// Only the first exact post-COMMIT world-info packet may retain the
		// authenticated static preparation. Ordinary travel/reset still loads.
		if(!mc.consumeBrowserPreparedWorldInfo(offsetX,offsetY,plane,stride))mc.beginAreaLoad();
		mc.setLocalPlayerServerIndex(playerIndex);
		mc.setWorldOffsetX(offsetX);
		mc.setWorldOffsetZ(offsetY);
		mc.setRequestedPlane(plane);
		mc.setM_rc(stride);
		mc.setWorldOffsetZ(mc.getWorldOffsetZ() - (mc.getRequestedPlane() * mc.getM_rc()));
	}

	private void loadStats() {
		for (int stat = 0; stat < mudclient.skillCount; ++stat) {
			mc.setPlayerStatCurrent(stat, packetsIncoming.getUnsignedByte());
		}

		for (int stat = 0; stat < mudclient.skillCount; ++stat) {
			mc.setPlayerStatBase(stat, packetsIncoming.getUnsignedByte());
		}
	}

	private void loadExperience() {
		for (int skill = 0; skill < mudclient.skillCount; ++skill) {
			mc.setPlayerExperience(skill, (int)((packetsIncoming.get32() & 0xffffffffL) / 4));
		}
	}

	private void loadQuestPoints() {
		mc.setQuestPoints(packetsIncoming.getUnsignedByte());
	}

	private void generateCounts(int length) {
		int packets = (length - 1) / 4;

		// Ground Item Counts
		for (int i = 0; packets > i; ++i) {
			int x = mc.getLocalPlayerX() + packetsIncoming.get16_V2() >> 3;
			int z = mc.getLocalPlayerZ() + packetsIncoming.get16_V2() >> 3;

			int newIndex = 0;
			for (int oldIndex = 0; oldIndex < mc.getGroundItemCount(); ++oldIndex) {
				int offsetX = (mc.getGroundItemX(oldIndex) >> 3) - x;
				int offsetY = (mc.getGroundItemZ(oldIndex) >> 3) - z;
				if (offsetX != 0 || offsetY != 0) {
					if (newIndex != oldIndex) {
						mc.setGroundItemX(newIndex, mc.getGroundItemX(oldIndex));
						mc.setGroundItemZ(newIndex, mc.getGroundItemZ(oldIndex));
						mc.setGroundItemID(newIndex, mc.getGroundItemID(oldIndex));
						mc.setGroundItemHeight(newIndex, mc.getGroundItemHeight(oldIndex));
						if (Config.S_WANT_BANK_NOTES)
							mc.setGroundItemNoted(newIndex, mc.getGroundItemNoted(oldIndex));
					}

					++newIndex;
				}
			}

			mc.setGroundItemCount(newIndex);

			// Game Object Counts
			newIndex = 0;
			for (int oldIndex = 0; oldIndex < mc.getGameObjectInstanceCount(); ++oldIndex) {
				int var10 = (mc.getGameObjectInstanceX(oldIndex) >> 3) - x;
				int var11 = (mc.getGameObjectInstanceZ(oldIndex) >> 3) - z;
				if (var10 == 0 && var11 == 0) {
					mc.dematerializeGameObjectInstance(oldIndex);
				} else {
					if (oldIndex != newIndex) {
						mc.setGameObjectInstanceX(newIndex, mc.getGameObjectInstanceX(oldIndex));
						mc.setGameObjectInstanceZ(newIndex, mc.getGameObjectInstanceZ(oldIndex));
						mc.setGameObjectInstanceID(newIndex, mc.getGameObjectInstanceID(oldIndex));
						mc.setGameObjectInstanceDir(newIndex, mc.getGameObjectInstanceDir(oldIndex));
						mc.setGameObjectInstanceModel(newIndex, mc.getGameObjectInstanceModel(oldIndex));
						mc.setGameObjectInstanceMaterialized(newIndex, mc.isGameObjectInstanceMaterialized(oldIndex));
						mc.setGameObjectInstancePendingAreaLoad(newIndex, mc.isGameObjectInstancePendingAreaLoad(oldIndex));
					}

					++newIndex;
				}
			}

			mc.setGameObjectInstanceCount(newIndex);

			// Wall Object Counts
			newIndex = 0;
			for (int oldIndex = 0; mc.getWallObjectInstanceCount() > oldIndex; ++oldIndex) {
				int wallX = (mc.getWallObjectInstanceX(oldIndex) >> 3) - x;
				int wallZ = (mc.getWallObjectInstanceZ(oldIndex) >> 3) - z;
				if (wallX == 0 && wallZ == 0) {
					mc.dematerializeWallObjectInstance(oldIndex);
				} else {
					if (oldIndex != newIndex) {
						mc.setWallObjectInstanceModel(newIndex, mc.getWallObjectInstanceModel(oldIndex));
						mc.setWallObjectInstanceX(newIndex, mc.getWallObjectInstanceX(oldIndex));
						mc.setWallObjectInstanceZ(newIndex, mc.getWallObjectInstanceZ(oldIndex));
						mc.setWallObjectInstanceDir(newIndex, mc.getWallObjectInstanceDir(oldIndex));
						mc.setWallObjectInstanceID(newIndex, mc.getWallObjectInstanceID(oldIndex));
						mc.setWallObjectInstanceMaterialized(newIndex, mc.isWallObjectInstanceMaterialized(oldIndex));
						mc.setWallObjectInstancePendingAreaLoad(newIndex, mc.isWallObjectInstancePendingAreaLoad(oldIndex));
					}

					++newIndex;
				}
			}

			mc.setWallObjectInstanceCount(newIndex);
		}
	}

	private void showTradeDialog(int length) {
		int serverIndex = packetsIncoming.getShort();
		mc.exactTrade = length == 4 && packetsIncoming.getUnsignedByte() == 1;
		mc.tradeRevision = 0;
		ORSCharacter recipient = mc.getPlayerFromServer(serverIndex);
		mc.setTradeRecipientName(recipient == null ? "" : recipient.displayName);

		mc.setShowDialogTrade(true);
		mc.setTradeRecipientItemsCount(0);
		mc.setTradeItemCount(0);
		if (mc.exactTrade) mc.sendExactOffer(new int[0], new int[0], 0);
		mc.setTradeAccepted(false);
		mc.setTradeRecipientAccepted(false);
	}

	private void setTradeConfirmed() {
		mc.setShowDialogTradeConfirm(false);
		mc.setShowDialogTrade(false);
	}

	private void tradeRecipientDecision() {
		int accepted = packetsIncoming.getUnsignedByte();
		if (accepted != 1) {
			mc.setTradeRecipientAccepted(false);
		} else {
			mc.setTradeRecipientAccepted(true);
		}
	}

	private void tradeSelfDecision() {
		int accepted = packetsIncoming.getByte();
		if (accepted != 1) {
			mc.setTradeAccepted(false);
		} else {
			mc.setTradeAccepted(true);
		}
	}

	private void updateOptionsMenuSettings(int length) {
		mc.setOptionCameraModeAuto(packetsIncoming.getUnsignedByte() == 1); // byte index 0
		mc.setOptionMouseButtonOne(packetsIncoming.getUnsignedByte() == 1); // 1
		mc.setOptionSoundDisabled(packetsIncoming.getUnsignedByte() == 1); // 2
		mc.setCombatStyle(packetsIncoming.getUnsignedByte()); // ?
		mc.setSettingsBlockGlobal(packetsIncoming.getUnsignedByte()); // 9
		mc.setClanInviteBlockSetting(packetsIncoming.getUnsignedByte() == 1); // 11
		mc.setVolumeFunction(packetsIncoming.getUnsignedByte()); // 16
		mc.setSwipeToRotateMode(packetsIncoming.getUnsignedByte()); // 17
		mc.setSwipeToScrollMode(packetsIncoming.getUnsignedByte()); // 18
		mc.setLongPressDelay(packetsIncoming.getUnsignedByte()); // 19
		mc.setFontSize(packetsIncoming.getUnsignedByte()); // 20
		mc.setHoldAndChoose(packetsIncoming.getUnsignedByte() == 1); // 21
		mc.setSwipeToZoomMode(packetsIncoming.getUnsignedByte()); // 22
		mc.setLastZoom(packetsIncoming.getUnsignedByte()); // 23
		mc.setOptionBatchProgressBar(packetsIncoming.getUnsignedByte() == 1); // 24
		mc.setOptionExperienceDrops(packetsIncoming.getUnsignedByte() == 1); // 25
		mc.setOptionHideRoofs(packetsIncoming.getUnsignedByte() == 1); // 26
		mc.setOptionHideFog(packetsIncoming.getUnsignedByte() == 1); // 27
		mc.setGroundItemsToggle(packetsIncoming.getUnsignedByte()); // 28
		mc.setOptionAutoMessageSwitch(packetsIncoming.getUnsignedByte() == 1); // 29
		mc.setOptionSideMenu(packetsIncoming.getUnsignedByte() == 1); // 30
		mc.setOptionHideKillFeed(packetsIncoming.getUnsignedByte() == 1); // 31
		mc.setFightModeSelectorToggle(packetsIncoming.getUnsignedByte()); // 32
		mc.setExperienceCounterToggle(packetsIncoming.getUnsignedByte()); // 33
		mc.setHideInventoryCount(packetsIncoming.getUnsignedByte() == 1); // 34
		mc.setHideNameTag(packetsIncoming.getUnsignedByte() == 1); // 35
		mc.setBlockPartyInv(packetsIncoming.getUnsignedByte() == 1); // 36
		mc.setAndroidInvToggle(packetsIncoming.getUnsignedByte() == 1); // 37
		mc.setShowNPCKC(packetsIncoming.getUnsignedByte() == 1); // 38
		mc.setCustomUI(packetsIncoming.getUnsignedByte() == 1); //39
		mc.setHideLoginBox(packetsIncoming.getUnsignedByte() == 1); // 40
		mc.setBlockGlobalFriend(packetsIncoming.getUnsignedByte() == 1); // 41
		mc.setOptionHideUndergroundFlicker(packetsIncoming.getUnsignedByte() == 1); // 42
		mc.setStatusBar(packetsIncoming.getUnsignedByte()); // 43
		mc.setShowRecentNPCKC(packetsIncoming.getUnsignedByte() == 1); // 44
		mc.setGroundItemNames(packetsIncoming.getUnsignedByte() == 1); // 45
		mc.setNatureRuneProtection(packetsIncoming.getUnsignedByte() == 1); // 46
		mc.setAutoRetaliate(packetsIncoming.getUnsignedByte() == 1); // 47
		mc.setGatheringFocusMenuToggle(packetsIncoming.packetEnd < length ? packetsIncoming.getUnsignedByte() : 1); // 48
		mc.setHitsXpFocusMenuToggle(packetsIncoming.packetEnd < length ? packetsIncoming.getUnsignedByte() : 1); // 49
		mc.setHitsXpFocus(packetsIncoming.packetEnd < length ? packetsIncoming.getUnsignedByte() : 1); // 50
		mc.setSummonHealthBars(packetsIncoming.packetEnd < length ? packetsIncoming.getUnsignedByte() == 1 : true); // 51
	}

	private void togglePrayer(int length) {
		for (int i = 0; length - 1 > i; ++i) {
			boolean enabled = packetsIncoming.getByte() == 1;
			if (!mc.checkPrayerOn(i) && enabled && Config.MEMBER_WORLD) {
				soundPlayer.playSoundFile("prayeron");
			}
			if (mc.checkPrayerOn(i) && !enabled && Config.MEMBER_WORLD) {
				soundPlayer.playSoundFile("prayeroff");
			}

			mc.togglePrayer(i, enabled);
		}
	}

	private void updateQuestStage() {
		int updateQuestType = packetsIncoming.getByte();
		if (updateQuestType == 0) {
			int questCount = packetsIncoming.getByte();
			for (int i = 0; i < questCount; i++) {
				int questId = packetsIncoming.get32();
				int questStage = packetsIncoming.get32();

				String questName = packetsIncoming.readString();

				mc.setQuestName(questId, questName);
				mc.setQuestStage(questId, questStage);
			}
		} else if (updateQuestType == 1) {
			int questID = packetsIncoming.get32();
			int stage = packetsIncoming.get32();

			mc.setQuestStage(questID, stage);
		}

		// Discord status
		Discord.setLastUpdate("Questing");
	}

	private void showBank(int packetLength) {
		boolean opening = !mc.isShowDialogBank();
		mc.setShowDialogBank(true);
		mc.setNewBankItemCount(packetsIncoming.getShort());
		mc.setBankItemsMax(packetsIncoming.getShort());
			mc.getBank().resetBank();
			for (int slot = 0; slot < mc.getNewBankItemCount(); ++slot) {
				int itemId = packetsIncoming.getShort();
				int amount = packetsIncoming.get32();
				boolean pinned = Config.S_WANT_CUSTOM_BANKS && Config.CLIENT_VERSION >= 10047
					&& packetsIncoming.getUnsignedByte() == 1;
				mc.getBank().addBank(slot, itemId, amount, pinned);
			}

		if (Config.S_WANT_CUSTOM_BANKS) {
			int count = packetsIncoming.packetEnd < packetLength ? packetsIncoming.getUnsignedByte() : 0;
			String[] filterTabs = new String[count];
			for (int i = 0; i < count; i++) filterTabs[i] = packetsIncoming.readString();
			int[] itemTabs = null;
			int selectedTab = 0;
			if (packetsIncoming.packetEnd < packetLength) {
				selectedTab = packetsIncoming.getUnsignedByte();
				itemTabs = new int[mc.getNewBankItemCount()];
				for (int slot = 0; slot < itemTabs.length; slot++) {
					int tab = packetsIncoming.getUnsignedByte();
					itemTabs[slot] = tab <= 9 ? tab : 0;
				}
			}
			int[] sorts = new int[10];
			if (itemTabs != null && packetLength - packetsIncoming.packetEnd >= sorts.length) {
				for (int i = 0; i < sorts.length; i++) sorts[i] = packetsIncoming.getUnsignedByte() & 7;
			}
			byte[][] gaps = null;
			if (itemTabs != null && packetLength - packetsIncoming.packetEnd >= 20) {
				gaps = new byte[10][];
				for (int tab = 0; tab < gaps.length; tab++) {
					if (packetLength - packetsIncoming.packetEnd < 2) { gaps = null; break; }
					int length = packetsIncoming.getShort() & 65535;
					if (length > packetLength - packetsIncoming.packetEnd) { gaps = null; break; }
					gaps[tab] = new byte[length];
					for (int i = 0; i < length; i++) gaps[tab][i] = (byte) packetsIncoming.getUnsignedByte();
				}
			}
			if (gaps != null && packetsIncoming.packetEnd < packetLength) {
				int chargedSlots = packetsIncoming.getShort();
				for (int i = 0; i < chargedSlots; i++) {
					int slot = packetsIncoming.getShort(), cap = packetsIncoming.getShort();
					int empty = packetsIncoming.get32(), full = packetsIncoming.get32();
					long total = packetsIncoming.getLong(0);
					byte[] levels = new byte[packetsIncoming.getUnsignedByte()];
					for (int j = 0; j < levels.length; j++) levels[j] = (byte)packetsIncoming.getUnsignedByte();
					mc.getBank().receiveChargeLevels(slot, cap, empty, full, total, java.util.BitSet.valueOf(levels));
				}
			}
			mc.getBank().setTabGaps(gaps);
			mc.getBank().setTabSorts(sorts);
			mc.getBank().receiveItemTabs(itemTabs, selectedTab <= 9 ? selectedTab : 0, opening);
			if (itemTabs == null) {
				mc.getBank().receiveFilterTabs(filterTabs, opening);
				// A bank opened without manual tabs can retry after the server has finished login.
				if (opening) mc.requestBankItemTabs();
			}
			mc.getBank().calculateWealth();
		}

		// Discord update
		Discord.setLastUpdate("Banking");
	}

	private void updateIndividualExperience() {
		int skill = packetsIncoming.getUnsignedByte();
		mc.setPlayerExperience(skill, (int)((packetsIncoming.get32() & 0xffffffffL) / 4));
	}

	private void closeDuelDialog() {
		mc.setShowDialogDuel(false);
		mc.setShowDialogDuelConfirm(false);
	}

	private void confirmTrade() {
		mc.setShowDialogTrade(false);
		mc.setShowDialogTradeConfirm(true);
		mc.setTradeConfirmAccepted(false);
		mc.setTradeRecipientConfirmName(packetsIncoming.readString());
		mc.setTradeRecipientConfirmItemsCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; mc.getTradeRecipientConfirmItemsCount() > var4; ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setTradeRecipientConfirmItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getTradeRecipientConfirmItem(var4).setNoted(noted);
			mc.setTradeRecipientConfirmItemCount(var4, packetsIncoming.get32());
		}

		mc.setTradeConfirmItemsCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; var4 < mc.getTradeConfirmItemsCount(); ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setTradeConfirmItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getTradeConfirmItem(var4).setNoted(noted);
			mc.setTradeConfirmItemsCount(var4, packetsIncoming.get32());
		}
		readTradeBalances(true);
	}

	private void showDuelItems() {
		mc.setDuelOpponentItemsCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; mc.getDuelOpponentItemsCount() > var4; ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setDuelOpponentItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getDuelOpponentItem(var4).setNoted(noted);
			mc.setDuelOpponentItemCount(var4, packetsIncoming.get32());
		}

		mc.setDuelOfferAccepted(false);
		mc.setDuelOffsetOpponentAccepted(false);
	}

	private void toggleDuelSetting() {
		if (packetsIncoming.getUnsignedByte() == 1) {
			mc.setDuelSettingsRetreat(true);
		} else {
			mc.setDuelSettingsRetreat(false);
		}

		if (packetsIncoming.getUnsignedByte() != 1) {
			mc.setDuelSettingsMagic(false);
		} else {
			mc.setDuelSettingsMagic(true);
		}

		if (packetsIncoming.getUnsignedByte() != 1) {
			mc.setDuelSettingsPrayer(false);
		} else {
			mc.setDuelSettingsPrayer(true);
		}

		if (packetsIncoming.getUnsignedByte() != 1) {
			mc.setDuelSettingsWeapons(false);
		} else {
			mc.setDuelSettingsWeapons(true);
		}

		mc.setDuelOfferAccepted(false);
		mc.setDuelOffsetOpponentAccepted(false);
	}

	private void updateBank() {
		int slot = packetsIncoming.getShort();
		int item = packetsIncoming.getShort();
		int itemCount = packetsIncoming.get32();
		mc.getBank().updateBank(slot, item, itemCount);
		if (Config.S_WANT_CUSTOM_BANKS) {
			mc.getBank().calculateWealth();
		}
	}

	private void updateExperience() {
		int skill = packetsIncoming.getUnsignedByte();
		int oldXP = mc.getPlayerExperience(skill);
		int oldLvl = mc.getPlayerStatBase(skill);
		mc.setPlayerStatCurrent(skill, packetsIncoming.getUnsignedByte());
		mc.setPlayerStatBase(skill, packetsIncoming.getUnsignedByte());
		mc.setPlayerExperience(skill, (int)((packetsIncoming.get32() & 0xffffffffL) / 4));
		updateExperienceTracker(skill, oldXP, oldLvl);

		// Update the discord status
		if (skill == 0 || skill == 1 || skill == 2 || skill == 3) {
			Discord.setLastUpdate("Training Combat");
		} else {
			Discord.setLastUpdate("Training " + mc.getSkillNamesLong()[skill]);
		}
	}

	private void updateExperienceTracker(int skill, int oldXp, int oldLvl) {
		int receivedXp = mc.getPlayerExperience(skill) - oldXp;
		receivedXp = Math.max(receivedXp, 0);

		if (Config.S_EXPERIENCE_COUNTER_TOGGLE) {
			mc.setRecentSkill(skill);
			mc.setPlayerStatXpGained(skill, mc.getPlayerStatXpGained(skill) + receivedXp);
			if (mc.getXpGainedStartTime(skill) == 0) {
				mc.setXpGainedStartTime(skill, System.currentTimeMillis());
			}
			mc.setPlayerXpGainedTotal(mc.getPlayerXpGainedTotal() + (long) receivedXp);
			if (mc.totalXpGainedStartTime == 0) {
				mc.totalXpGainedStartTime = System.currentTimeMillis();
			}
		}

		if (Config.S_EXPERIENCE_DROPS_TOGGLE && Config.C_EXPERIENCE_DROPS) {
			if (receivedXp > 0) {
				mc.addXpNotification(skill, receivedXp, false);
			}
			if (oldLvl < mc.getPlayerStatBase(skill)) {
				mc.addXpNotification(skill, 1, true);
			}
		}
	}

	private void duelDecision() {
		int accepted = packetsIncoming.getByte();
		if (accepted != 1) {
			mc.setDuelOfferAccepted(false);
		} else {
			mc.setDuelOfferAccepted(true);
		}
	}

	private void showDuelConfirmDialog() {
		mc.setDuelConfirmed(false);
		mc.setShowDialogDuelConfirm(true);
		mc.setShowDialogDuel(false);
		mc.setDuelOpponentName(packetsIncoming.readString());
		mc.setDuelOpponentConfirmItemsCount(packetsIncoming.getUnsignedByte());
		for (int var4 = 0; var4 < mc.getDuelOpponentConfirmItemsCount(); ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setDuelOpponentConfirmItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getDuelOpponentConfirmItem(var4).setNoted(noted);
			mc.setDuelOpponentConfirmItemCount(var4, packetsIncoming.get32());
		}

		mc.setDuelConfirmItemsCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; mc.getDuelConfirmItemsCount() > var4; ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setDuelConfirmItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getDuelConfirmItem(var4).setNoted(noted);
			mc.setDuelConfirmItemCount(var4, packetsIncoming.get32());
		}

		mc.setDuelOptionRetreat(packetsIncoming.getUnsignedByte());
		mc.setDuelOptionMagic(packetsIncoming.getUnsignedByte());
		mc.setDuelOptionPrayer(packetsIncoming.getUnsignedByte());
		mc.setDuelOptionWeapons(packetsIncoming.getUnsignedByte());
	}

	private void playSound() {
		String filename = packetsIncoming.readString();
		soundPlayer.playSoundFile(filename);
	}

	private void showLoginDialog(int length) {
		if (!Config.C_HIDE_LOGIN_BOX) {
			if (!mc.getWelcomeScreenShown()) {
				mc.setWelcomeLastLoggedInIp(packetsIncoming.readString());
				mc.setWelcomeLastLoggedInDays(packetsIncoming.getShort());
				mc.setWelcomeRecoverySetDays(packetsIncoming.getShort());
				mc.setFirstLoginIntroduction(packetsIncoming.packetEnd < length ? packetsIncoming.readString() : null);
				mc.setWelcomeTipOfDay((int) (Math.random() * 6.0D));
				//this.welcomeUnreadMessages = packetsIncoming.getShort();
				mc.setShowDialogMessage(true);
				mc.setWelcomeLastLoggedInHost(null);
				mc.setWelcomeScreenShown(true);

				// Re-validate the current scaling upon logging in, in case something
				// went wrong during the initial window creation and resizing.
				mudclient.clientPort.validateViewportOnLogin();
				LegacySoftwareScalingSettings.clearLoginRedrawPending();
			}
		}
	}

	private void showServerMessageDialog() {
		mc.setServerMessage(packetsIncoming.readString());
		mc.setShowDialogServerMessage(true);
		mc.setServerMessageBoxTop(true);
	}

	private void showSleepScreen(int length) {
		if (!mc.getIsSleeping()) {
			mc.setFatigueSleeping(mc.getStatFatigue());
		}

		mc.setInputTextCurrent("");
		mc.setIsSleeping(true);
		mc.setInputTextFinal("");
		Sprite sprite = mc.makeSleepSprite(new ByteArrayInputStream(packetsIncoming.dataBuffer, 1, length));
		mc.getSurface().createCaptchaSprite(sprite);

		mc.setSleepingStatusText(null);

		if (isAndroid() && !osConfig.F_SHOWING_KEYBOARD) {
			mc.clientPort.drawKeyboard();
		}
	}

	private void showServerMessageDialogTwo() {
		mc.setServerMessage(packetsIncoming.readString());
		mc.setShowDialogServerMessage(true);
		mc.setServerMessageBoxTop(false);
	}

	private void drawTeleportBubbles() {
		if (mc.getTeleportBubbleCount() < 50) {
			int type = packetsIncoming.getUnsignedByte();
			int x = packetsIncoming.getByte() + mc.getLocalPlayerX();
			int z = packetsIncoming.getByte() + mc.getLocalPlayerZ();
			mc.setTeleportBubbleType(mc.getTeleportBubbleCount(), type);
			mc.setTeleportBubbleTime(mc.getTeleportBubbleCount(), 0);
			mc.setTeleportBubbleX(mc.getTeleportBubbleCount(), x);
			mc.setTeleportBubbleZ(mc.getTeleportBubbleCount(), z);
			mc.setTeleportBubbleCount(mc.getTeleportBubbleCount() + 1);
		}
	}

	private void duelOpponentDecision() {
		int accepted = packetsIncoming.getByte();
		if (accepted != 1) {
			mc.setDuelOffsetOpponentAccepted(false);
		} else {
			mc.setDuelOffsetOpponentAccepted(true);
		}
	}

	private void beginDuelOptions() {
		int var4 = packetsIncoming.getShort();
		if (null != mc.getPlayerFromServer(var4)) {
			mc.setDuelConfirmOpponentName(mc.getPlayerFromServer(var4).displayName);
		}

		mc.setDuelOfferAccepted(false);
		mc.setDuelSettingsPrayer(false);
		mc.setDuelOffsetOpponentAccepted(false);
		mc.setDuelSettingsWeapons(false);
		mc.setDuelSettingsRetreat(false);
		mc.setShowDialogDuel(true);
		mc.setDuelSettingsMagic(false);
		mc.setDuelOpponentItemsCount(0);
		mc.setDuelOfferItemsCount(0);
	}

	private void showShopDialog(int packetLength) {
		mc.setShowDialogShop(true);
		int shopItemCount = packetsIncoming.getUnsignedByte();
		int shopType = packetsIncoming.getByte();
		mc.setShopSellPriceMod(packetsIncoming.getUnsignedByte());
		mc.setShopBuyPriceMod(packetsIncoming.getUnsignedByte());
		mc.setShopPriceMultiplier(packetsIncoming.getUnsignedByte());

		boolean modernShop = mc.usesCraftingInterfacePreview();
		int slots = modernShop ? mc.getShopSlotCapacity() : 40;
		for (int i = 0; i < slots; ++i) {
			mc.setShopCategoryID(i, -1);
			mc.setShopItemNoted(i, false);
		}

		for (int i = 0; shopItemCount > i; ++i) {
			mc.setShopCategoryID(i, packetsIncoming.getShort());
			mc.setShopItemCount(i, packetsIncoming.getShort());
			mc.setShopItemPrice(i, packetsIncoming.getShort());
		}

		boolean shopExtension = packetsIncoming.packetEnd < packetLength && packetsIncoming.getUnsignedByte() == 1;
		String[] categories = new String[shopItemCount];
		if (shopExtension) {
			for (int i = 0; i < shopItemCount; i++) categories[i] = packetsIncoming.readString();
		}
		// The enlarged grid shows all general-store inventory candidates, even when stock fills the first page.
		int lastAvailableShopSlotIndex = modernShop ? shopItemCount : slots - 1;
		for (int inventoryIndex = 0; inventoryIndex < mc.getInventoryItemCount()
			&& (modernShop ? lastAvailableShopSlotIndex < slots : shopItemCount <= lastAvailableShopSlotIndex); ++inventoryIndex) {

			// The scaled catalog combines noted and unnoted inventory behind the stocked item's tile.
			// The classic catalog uses separate note tiles.
			if (!(shopType == 1
				|| (!modernShop && mc.getInventoryItem(inventoryIndex).getNoted() && mc.shopContains(mc.getInventoryItemID(inventoryIndex)))))
				continue;

			boolean foundEquivalentShopItem = false;
			for (int currentShopSlot = 0; currentShopSlot < slots; ++currentShopSlot) {

				// Can only match if category matches and not noted.
				if (mc.getInventoryItemID(inventoryIndex) == mc.getShopCategoryID(currentShopSlot)
					&& (modernShop || mc.getInventoryItem(inventoryIndex).getNoted() == mc.getShopItemNoted(currentShopSlot))) {
					foundEquivalentShopItem = true;
					break;
				}
			}

			if (mc.getInventoryItemID(inventoryIndex) == 10) {
				continue;
			}

			// If we have not found an inventory item in the shop stock, add the item to the end of the shop.
			if (!foundEquivalentShopItem) {
				mc.setShopCategoryID(lastAvailableShopSlotIndex, FastMath.bitwiseAnd(32767, mc.getInventoryItemID(inventoryIndex)));
				mc.setShopItemCount(lastAvailableShopSlotIndex, 0);
				mc.setShopItemPrice(lastAvailableShopSlotIndex, 0);
				mc.setShopItemNoted(lastAvailableShopSlotIndex, mc.getInventoryItem(inventoryIndex).getNoted());
				lastAvailableShopSlotIndex += modernShop ? 1 : -1;
			}
		}

		if (modernShop) {
			mc.updateShopPreview(shopType == 1, shopExtension, categories, lastAvailableShopSlotIndex);
		} else if (mc.getShopSelectedItemIndex() >= 0 && slots > mc.getShopSelectedItemIndex()
			&& mc.getShopSelectedItemType() != mc.getShopCategoryID(mc.getShopSelectedItemIndex())) {
			mc.setShopSelectedItemIndex(-1);
			mc.setShopSelectedItemType(-2);
		}

		// Discord status
		Discord.setLastUpdate("Shopping");
	}

	private void showPointsToGp() {
		mc.setShowPointsToGp(true);
	}

	private String readTradeBalance() {
		int maximum = packetsIncoming.getShort();
		if (maximum == 0) return "";
		int groups = packetsIncoming.getShort();
		StringBuilder label = new StringBuilder();
		for (int i = 0; i < groups; i++) {
			int balance = packetsIncoming.getShort(), count = packetsIncoming.get32();
			if (i > 0) label.append(", ");
			if (groups > 1 || count > 1) label.append(count).append(" x ");
			label.append(balance).append('/').append(maximum);
		}
		return label.toString();
	}

	private void readTradeBalances(boolean confirm) {
		if (mc.exactTrade) mc.tradeRevision = packetsIncoming.get32();
		int theirs = confirm ? mc.getTradeRecipientConfirmItemsCount() : mc.getTradeRecipientItemsCount();
		int mine = confirm ? mc.getTradeConfirmItemsCount() : mc.getTradeItemCount();
		for (int i = 0; i < theirs; i++) {
			(confirm ? mc.getTradeRecipientConfirmItem(i) : mc.getTradeRecipientItem(i)).setTradeBalance(
				mc.exactTrade ? readTradeBalance() : "");
		}
		for (int i = 0; i < mine; i++) {
			com.openrsc.client.entityhandling.instances.Item item = confirm ? mc.getTradeConfirmItem(i) : mc.getTradeItem(i);
			item.tradeSource = mc.exactTrade ? packetsIncoming.getUnsignedByte() : -1;
			item.setTradeBalance(mc.exactTrade ? readTradeBalance() : "");
		}
	}

	private void updateTradeDialog() {
		mc.setTradeRecipientItemsCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; var4 < mc.getTradeRecipientItemsCount(); ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setTradeRecipientItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getTradeRecipientItem(var4).setNoted(noted);
			mc.setTradeRecipientItemCount(var4, packetsIncoming.get32());
		}

		mc.setTradeItemCount(packetsIncoming.getUnsignedByte());

		for (int var4 = 0; var4 < mc.getTradeItemCount(); ++var4) {
			int itemID = packetsIncoming.getShort();
			mc.setTradeItemID(var4, itemID);
			boolean noted = false;
			if (Config.S_WANT_BANK_NOTES) {
				noted = packetsIncoming.getByte() == 1;
			}
			mc.getTradeItem(var4).setNoted(noted);
			mc.setTradeItemSize(var4, packetsIncoming.get32());
		}
		readTradeBalances(false);

		mc.setTradeRecipientAccepted(false);
		mc.setTradeAccepted(false);
	}

	private void updateEquipmentStats(int length) {
		for (int eq = 0; eq < 5; ++eq) {
			mc.setPlayerStatEquipment(eq, packetsIncoming.getUnsignedByte());
		}
		for (int eq = 5; eq < mc.playerStatEquipment.length; ++eq) {
			mc.setPlayerStatEquipment(eq, 0);
		}
		// Below is for newer clients to get armour stats as integers (will be ignored by older clients)
		int intCount = Math.max(0, (length - 5) / 4);
        mc.setClericHolyPowerKnown(intCount>=8);
		for (int eq = 0; eq < intCount; ++eq) {
			int value = (int)(packetsIncoming.get32() & 0xffffffffL);
			if (eq < mc.playerStatEquipment.length) {
				mc.setPlayerStatEquipment(eq, value);
			}
		}
	}

	private void drawNearbyPlayers() {
		int playerCount = packetsIncoming.getShort();
		for (int pp = 0; playerCount > pp; ++pp) {
			int playerServerIndex = packetsIncoming.getShort();
			ORSCharacter player = mc.getPlayerFromServer(playerServerIndex);
			int updateType = packetsIncoming.getByte();
			if (updateType == 0) {
				int itemType = packetsIncoming.getShort();
				if (null != player) {
					player.bubbleTimeout = 150;
					player.bubbleItem = itemType;
				}
			} else if (updateType == 1 || updateType == 6 || updateType == 7) {
				if (updateType == 1 || updateType == 7) {
					int crownID = packetsIncoming.get32();
					boolean muted = false, onTutorial = false;
					if (updateType == 7) {
						muted = packetsIncoming.getUnsignedByte() > 0;
						onTutorial = packetsIncoming.getUnsignedByte() > 0;
					}
					String message = packetsIncoming.readString();

					if (updateType == 7 && message.equalsIgnoreCase(""))
						continue;

					if (null != player) {
						boolean var29 = false;
						String displayName = StringUtil.displayNameToKey(player.accountName);
						if (null != displayName) {
							for (int modelIndex = 0; modelIndex < SocialLists.ignoreListCount; ++modelIndex) {
								if (displayName.equals(
									StringUtil.displayNameToKey(SocialLists.ignoreList[modelIndex]))) {
									var29 = true;
									break;
								}
							}
						}

						if (!var29) {
							player.messageTimeout = 150;
							player.message = message;
							mc.showMessage(
								/*!Config.S_WANT_CUSTOM_RANK_DISPLAY*/ true,
								(
									((updateType == 7 && muted) ? "@whi@[MUTED]@yel@ " : "") +
										((updateType == 7 && onTutorial) ? "@whi@[TUTORIAL]@yel@ " : "") +
										(player.clanTag != null ? "@whi@[@cla@" + player.clanTag + "@whi@]@yel@ " : "") +
										player.getStaffName()
								),
								player.message,
								MessageType.CHAT,
								crownID,
								player.accountName
							);
						}
					}
				} else {
					String message = packetsIncoming.readString();

					if (null != player) {
						player.message = message;
						player.messageTimeout = 150;
						if (mc.getLocalPlayer() == player) {
							mc.showMessage(false, (player.clanTag != null ? "@whi@[@cla@" + player.clanTag + "@whi@]@whi@ " + player.getStaffName() : player.getStaffName()), player.message, MessageType.QUEST, 0, player.accountName);
						}
					}
				}
			} else if (updateType == 2) {
				int damage = packetsIncoming.getUnsignedByte();
				int curhp = packetsIncoming.getUnsignedByte();
				int maxhp = packetsIncoming.getUnsignedByte();
				if (player != null) {
					player.healthMax = maxhp;
					player.healthCurrent = curhp;
					player.damageTaken = damage;
					player.floatingHitSplats.legacyDamage(damage);
					if (mc.getLocalPlayer() == player) {
						mc.setPlayerStatCurrent(3, curhp);
						mc.setPlayerStatBase(3, maxhp);
						mc.setShowDialogServerMessage(false);
						mc.setShowDialogMessage(false);
					}
					player.combatTimeout = 200;
				}
			} else if (updateType == 3) {
				int sprite = packetsIncoming.getShort();
				int shooterServerIndex = packetsIncoming.getShort();
				if (null != player) {
					player.attackingNpcServerIndex = shooterServerIndex;
					mc.markNpcProjectileAttack(shooterServerIndex);
					player.projectileRange = mc.getProjectileMaxRange();
					player.projectileMirrored = false;
					player.pendingCombatEffectType = 0;
					player.attackingPlayerServerIndex = -1;
					player.incomingProjectileSprite = getProjectileDefForUpdate(sprite, "player", playerServerIndex, shooterServerIndex);
					player.incomingBowArrow = false;
					mc.startAssignedProjectile(player);
				}
			} else if (updateType == 4) {
				int sprite = packetsIncoming.getShort();
				int shooterServerIndex = packetsIncoming.getShort();
				if (player != null) {
					player.projectileRange = mc.getProjectileMaxRange();
					player.projectileMirrored = false;
					player.pendingCombatEffectType = 0;
					player.attackingNpcServerIndex = -1;
					player.attackingPlayerServerIndex = shooterServerIndex;
					player.incomingProjectileSprite = getProjectileDefForUpdate(sprite, "player", playerServerIndex, shooterServerIndex);
					player.incomingBowArrow = mc.startBowShot(shooterServerIndex, player, sprite == SHORTBOW_ARROW);
					mc.startAssignedProjectile(player);
				}
			} else if (updateType == 5) {
				if (player == null) {
					//packetsIncoming.getShort();
					packetsIncoming.readString();
					//packetsIncoming.readString();
					int itemCount = packetsIncoming.getUnsignedByte();
					for (int i = 0; i < itemCount; ++i)
						packetsIncoming.getShort();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					if (packetsIncoming.getByte() == 1)
						packetsIncoming.readString();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.getUnsignedByte();
					packetsIncoming.get32();
				} else {
					//packetsIncoming.getShort();

					String playerName = packetsIncoming.readString();
					player.displayName = player.accountName = playerName;
					//player.displayName = packetsIncoming.readString();
					//player.accountName = packetsIncoming.readString();

					int itemCount = packetsIncoming.getUnsignedByte();
					for (int i = 0; i < itemCount; ++i) {
						player.layerAnimation[i] = packetsIncoming.getShort();
					}
					for (int i = itemCount; i < 12; ++i) {
						player.layerAnimation[i] = 0;
					}

					player.colourHair = packetsIncoming.getUnsignedByte();
					player.colourTop = packetsIncoming.getUnsignedByte();
					player.colourBottom = packetsIncoming.getUnsignedByte();
					player.colourSkin = packetsIncoming.getUnsignedByte();
					if (Config.S_WANT_CUSTOM_SPRITES && player == mc.getLocalPlayer()) {
						// Change mum's skin color to match the player's
						EntityHandler.getNpcDef(812).skinColour = mc.getPlayerSkinColors()[player.colourSkin];
					}
					player.level = packetsIncoming.getUnsignedByte();
					player.skullVisible = packetsIncoming.getUnsignedByte();
					if (packetsIncoming.getByte() == 1) {
						player.clanTag = packetsIncoming.readString();
					} else {
						player.clanTag = null;
					}

					player.isInvisible = packetsIncoming.getByte() > 0;
					player.isInvulnerable = packetsIncoming.getByte() > 0;
					player.groupID = packetsIncoming.getByte();
					player.icon = packetsIncoming.get32();
				}
			} else if (updateType == 8) {
				int heal = packetsIncoming.getUnsignedByte();
				int curhp = packetsIncoming.getUnsignedByte();
				int maxhp = packetsIncoming.getUnsignedByte();
				if (player != null) {
					player.healthMax = maxhp;
					player.healthCurrent = curhp;
					player.healTaken = heal;
					if (mc.getLocalPlayer() == player) {
						mc.setPlayerStatCurrent(3, curhp);
						mc.setPlayerStatBase(3, maxhp);
						mc.setShowDialogServerMessage(false);
						mc.setShowDialogMessage(false);
					}
					player.healTimeout = 200;
				}
			} else if (updateType == 9) {
				int curhp = packetsIncoming.getUnsignedByte();
				int maxhp = packetsIncoming.getUnsignedByte();
				if (player != null) {
					player.healthMax = maxhp;
					player.healthCurrent = curhp;
					if (mc.getLocalPlayer() == player) {
						mc.setPlayerStatCurrent(3, curhp);
						mc.setPlayerStatBase(3, maxhp);
						mc.setShowDialogServerMessage(false);
						mc.setShowDialogMessage(false);
					}
				}
			} else if (updateType == 10) {
				int effectType = packetsIncoming.getUnsignedByte();
				if (effectType >= 129 && effectType < 137) {
					int heldLayer = packetsIncoming.getShort() & 0xffff;
					if (player != null) player.startThrowPose(effectType - 129, System.currentTimeMillis(), heldLayer);
					continue;
				}
				if (mc.receiveAttackPose(player, effectType)) continue;
					if (player != null) {
						if (effectType > 0 && !ClericBlessingContract.isRecipientOnlyBuffAnimation(effectType)
							&& !ClericBlessingContract.isNpcCurseAnimation(effectType)) {
							mc.detachPlayerCombatEffect(player);
						}
						mc.applyCombatEffectUpdate(player, effectType);
					}
            } else if (updateType == ClericBlessingContract.PLAYER_PHASE_UPDATE) {
                int value=packetsIncoming.getUnsignedByte();
                if(value>1)throw new IllegalArgumentException("Invalid player phase flag");
                if(player!=null)player.nonCorporeal=value==1;
			} else if (updateType == 11) {
				int hitSplatType = packetsIncoming.getUnsignedByte();
				int amount = packetsIncoming.getUnsignedByte();
				int curhp = packetsIncoming.getUnsignedByte();
				int maxhp = packetsIncoming.getUnsignedByte();
				if (player != null) {
						player.healthMax = maxhp;
						player.healthCurrent = curhp;
						player.combatTimeout = Math.max(player.combatTimeout, ORSCharacter.HIT_SPLAT_TIMEOUT);
						player.setHitSplat(hitSplatType, amount);
						if (mc.getLocalPlayer() == player) {
							mc.setPlayerStatCurrent(3, curhp);
							mc.setPlayerStatBase(3, maxhp);
							mc.setShowDialogServerMessage(false);
							mc.setShowDialogMessage(false);
						}
					}
			}
		}
	}

	private void drawGroundItems(int length) {
		while (length > packetsIncoming.packetEnd) {

			boolean groundItemNoted = false;

			// Ground items that are in range
			if (packetsIncoming.getUnsignedByte() != 255) {
				--packetsIncoming.packetEnd;
				int groundItemID = packetsIncoming.getShort();
				int groundItemX = mc.getLocalPlayerX() + packetsIncoming.getByte();
				int groundItemY = mc.getLocalPlayerZ() + packetsIncoming.getByte();
				if (Config.S_WANT_BANK_NOTES)
					groundItemNoted = packetsIncoming.getByte() == 1;

				// Currently visible ground items
				if ((groundItemID & 32768) != 0) {
					groundItemID &= 32767;
					removeGroundItemsAt(groundItemX, groundItemY, groundItemID);

				// Currently invisible ground items
				} else {
					mc.setGroundItemX(mc.getGroundItemCount(), groundItemX);
					mc.setGroundItemZ(mc.getGroundItemCount(), groundItemY);
					mc.setGroundItemID(mc.getGroundItemCount(), groundItemID);
					mc.setGroundItemHeight(mc.getGroundItemCount(), 0);
					if (Config.S_WANT_BANK_NOTES) {
						mc.setGroundItemNoted(mc.getGroundItemCount(), groundItemNoted);
					}

					for (int var7 = 0; mc.getGameObjectInstanceCount() > var7; ++var7) {
						if (mc.getGameObjectInstanceX(var7) == groundItemX
							&& mc.getGameObjectInstanceZ(var7) == groundItemY) {
							// Ground item is on a game object
							mc.setGroundItemHeight(mc.getGroundItemCount(),
								com.openrsc.client.entityhandling.EntityHandler.getObjectDef(
									mc.getGameObjectInstanceID(var7)).getGroundItemVar());
							break;
						}
					}

					mc.setGroundItemCount(mc.getGroundItemCount() + 1);
				}

			// Ground items that are not in range.
			} else {
				int newIndex = 0;
				int offsetX = mc.getLocalPlayerX() + packetsIncoming.getByte() >> 3;
				int offsetY = mc.getLocalPlayerZ() + packetsIncoming.getByte() >> 3;

				if (Config.S_WANT_BANK_NOTES)
					groundItemNoted = packetsIncoming.getByte() == 1;

				for (int oldIndex = 0; mc.getGroundItemCount() > oldIndex; ++oldIndex) {
					int tileX = (mc.getGroundItemX(oldIndex) >> 3) - offsetX;
					int tileY = (mc.getGroundItemZ(oldIndex) >> 3) - offsetY;
					if (tileX != 0 || tileY != 0) {
						if (newIndex != oldIndex) {
							mc.setGroundItemX(newIndex, mc.getGroundItemX(oldIndex));
							mc.setGroundItemZ(newIndex, mc.getGroundItemZ(oldIndex));
							mc.setGroundItemID(newIndex, mc.getGroundItemID(oldIndex));
							mc.setGroundItemHeight(newIndex, mc.getGroundItemHeight(oldIndex));
							if (Config.S_WANT_BANK_NOTES)
								mc.setGroundItemNoted(newIndex, mc.getGroundItemNoted(oldIndex));
						}
						++newIndex;
					}
				}

				mc.setGroundItemCount(newIndex);
			}
		}
	}

	private void removeGroundItemsAt(int groundItemX, int groundItemY, int groundItemID) {
		int newIndex = 0;
		boolean removed = false;
		for (int oldIndex = 0; oldIndex < mc.getGroundItemCount(); ++oldIndex) {
			if (!removed && mc.getGroundItemX(oldIndex) == groundItemX && mc.getGroundItemZ(oldIndex) == groundItemY
				&& mc.getGroundItemID(oldIndex) == groundItemID) {
				removed = true;
				continue;
			}

			if (newIndex != oldIndex) {
				mc.setGroundItemX(newIndex, mc.getGroundItemX(oldIndex));
				mc.setGroundItemZ(newIndex, mc.getGroundItemZ(oldIndex));
				mc.setGroundItemID(newIndex, mc.getGroundItemID(oldIndex));
				mc.setGroundItemHeight(newIndex, mc.getGroundItemHeight(oldIndex));
				if (Config.S_WANT_BANK_NOTES)
					mc.setGroundItemNoted(newIndex, mc.getGroundItemNoted(oldIndex));
			}

			++newIndex;
		}

		mc.setGroundItemCount(newIndex);
	}

	private void updatePreset() {
		int slot = packetsIncoming.getShort();
		int itemID, amount;
		ItemDef item;
		Item[] inventoryItems = new Item[Config.S_PLAYER_INVENTORY_SLOTS];
		Item[] equipmentItems = new Item[Config.S_PLAYER_SLOT_COUNT];
		byte[] itemBytes = new byte[2];
		for (int i = 0; i < inventoryItems.length; i++) {
			itemBytes[0] = packetsIncoming.getByte();
			if (itemBytes[0] == -1)
				continue;
			itemBytes[1] = packetsIncoming.getByte();
			itemID = (((int) itemBytes[0] << 8) & 0xFF00) | (int) itemBytes[1] & 0xFF;
			item = EntityHandler.getItemDef(itemID);
			boolean noted = packetsIncoming.getByte() == 1;
			if (item != null) {
				if (item.isStackable() || noted)
					amount = packetsIncoming.get32();
				else
					amount = 1;
				inventoryItems[i] = new Item();
				inventoryItems[i].setItemDef(itemID);
				inventoryItems[i].setAmount(amount);
				inventoryItems[i].setNoted(noted);
			}
		}
		//The server uses 3 more slots than the client
		for (int i = 0; i < equipmentItems.length + 3; i++) {
			itemBytes[0] = packetsIncoming.getByte();
			if (itemBytes[0] == -1)
				continue;
			itemBytes[1] = packetsIncoming.getByte();
			itemID = (((int) itemBytes[0] << 8) & 0xFF00) | (int) itemBytes[1] & 0xFF;
			item = EntityHandler.getItemDef(itemID);
			if (item != null) {
				if (item.isStackable())
					amount = packetsIncoming.get32();
				else
					amount = 1;
				int equipslot = EquipmentSlotMapping.serverToClient(i);
				equipmentItems[equipslot] = new Item();
				equipmentItems[equipslot].setItemDef(itemID);
				equipmentItems[equipslot].setAmount(amount);
			}
		}
		mc.getBank().updatePreset(slot, inventoryItems, equipmentItems);
	}
}
