package com.openrsc.server;

import com.openrsc.server.constants.AppearanceId;
import com.openrsc.server.net.rsc.struct.outgoing.LowerViewStruct;
import com.openrsc.server.external.ShurikenAppearances;
import com.openrsc.server.external.HeldThrownAppearance;
import com.openrsc.server.external.WhiteEquipmentAppearances;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.database.DatabaseLookupResult;
import com.openrsc.server.database.GameDatabase;
import com.openrsc.server.database.impl.mysql.queries.logging.PMLog;
import com.openrsc.server.external.GameObjectLoc;
import com.openrsc.server.external.ItemLoc;
import com.openrsc.server.io.NativeLayeredTerrainChunk;
import com.openrsc.server.io.NativeLayeredTerrainSector;
import com.openrsc.server.io.NativeLayeredWorldPackage;
import com.openrsc.server.model.Path;
import com.openrsc.server.model.PlayerAppearance;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.PrivateMessage;
import com.openrsc.server.model.RSCString;
import com.openrsc.server.model.entity.Entity;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.UnregisterForcefulness;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.PlayerSettings;
import com.openrsc.server.model.entity.update.*;
import com.openrsc.server.model.world.World;
import com.openrsc.server.model.world.coordinate.LayeredSpatialWindowKey;
import com.openrsc.server.model.world.coordinate.LayeredCompatibilityPointAdapter;
import com.openrsc.server.model.world.coordinate.LegacyPackedPointAdapter;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.model.world.coordinate.WorldMapSectorId;
import com.openrsc.server.model.world.region.StaticScenePresentationSnapshot;
import com.openrsc.server.model.world.region.VisibilitySnapshot;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.NativeLayeredTerrainClientResidency;
import com.openrsc.server.net.rsc.NativeLayeredTerrainReadiness;
import com.openrsc.server.net.rsc.NativeLayeredTerrainStageReadiness;
import com.openrsc.server.net.rsc.NativeLayeredTerrainWireCache;
import com.openrsc.server.net.PacketFrameLengthGuard;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.struct.incoming.LayeredTerrainReadyStruct;
import com.openrsc.server.net.rsc.struct.incoming
	.LayeredTerrainStageReadyStruct;
import com.openrsc.server.net.rsc.struct.outgoing.*;
import com.openrsc.server.plugins.triggers.TimedEventTrigger;
import com.openrsc.server.util.EntityList;
import com.openrsc.server.util.rsc.AppearanceRetroConverter;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.MessageType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.*;
import java.util.zip.Deflater;

import static com.openrsc.server.net.rsc.ActionSender.isRetroClient;
import static com.openrsc.server.net.rsc.ActionSender.tryFinalizeAndSendPacket;
import static com.openrsc.server.net.rsc.ActionSender.tryFinalizeAndSendPacketChecked;

public final class GameStateUpdater {
	private static final boolean LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS =
		Boolean.parseBoolean(System.getenv(
			"SPOILED_MILK_BOUNDARY_DIAGNOSTICS"));
	private static final boolean COVERED_WALKING_PREVIEW =
		Boolean.getBoolean("spoiledmilk.coveredWalkingPreview");
	private static final boolean PREDICTED_SCENERY_PREVIEW =
		Boolean.getBoolean("spoiledmilk.predictedSceneryPreview");
	private static final boolean PREDICTED_SCENERY_OWNERSHIP_PREVIEW =
		Boolean.getBoolean("spoiledmilk.predictedSceneryOwnershipPreview");
	private static final int PREDICTED_SCENERY_CELL_TILES = 24;
	private static final int PREDICTED_SCENERY_CELL_MAX_RECORDS = 256;
	private enum VisibilitySnapshotMode {
		LEGACY,
		SNAPSHOT
	}

	private static final int CUSTOM_MOB_COORD_OFFSET_BITS = 8;
	private static final int CLIENT_LOCAL_SECTION_SIZE = 48;
	private static final int CLIENT_LOCAL_ACTIVE_SECTION_GRID = 3;
	private static final int CLIENT_LOCAL_ACTIVE_SECTION_ORIGIN_OFFSET = CLIENT_LOCAL_ACTIVE_SECTION_GRID / 2;
	private static final int CLIENT_LOCAL_TILE_COUNT = CLIENT_LOCAL_SECTION_SIZE * CLIENT_LOCAL_ACTIVE_SECTION_GRID;
	private static final int CLIENT_LOCAL_PLANE_WIDTH = 2304;
	private static final int CLIENT_LOCAL_PLANE_HEIGHT = 1776;
	private static final int CLIENT_LOCAL_REGION_RELOAD_RADIUS = 32;
	private static final int CUSTOM_CLIENT_REGION_REFRESH_RADIUS = 80;
	private static final int CUSTOM_MOVEMENT_UPDATE_LIMIT = 0xFFFF;
	private static final int AUTHENTIC_LOCAL_MOB_LIMIT = 255;
	private static final int CUSTOM_LOCAL_MOB_LIMIT = 0xFFFF;
	private static final int AUTHENTIC_LOCAL_MOB_COUNT_BITS = 8;
	private static final int CUSTOM_LOCAL_MOB_COUNT_BITS = 16;
	private static final int MOVEMENT_SNAPSHOT_PROTOCOL_VERSION = 1;
	private static final int LAYERED_MOVEMENT_SNAPSHOT_PROTOCOL_VERSION = 2;
	private static final int MOVEMENT_SNAPSHOT_FIXED_PAYLOAD_BYTES = 18;
	private static final int LAYERED_CONTEXT_SEQUENCE_BYTES = 4;
	private static final int MOVEMENT_SNAPSHOT_MOB_RECORD_BYTES = 7;
	private static final int SCENE_BASELINE_PROTOCOL_VERSION = 5;
	private static final int LAYERED_SCENE_BASELINE_PROTOCOL_VERSION = 6;
	private static final int LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION = 8;
	private static final int ATOMIC_SCENE_FENCE_PROTOCOL_VERSION = 7;
	private static final int LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION = 1;
	private static final int SYNTHETIC_DEEP_SCENE_CONTEXT_PROTOCOL_VERSION = 2;
	private static final int NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION = 5;
	private static final int RESIDENT_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION = 6;
	private static final int READY_RESIDENT_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION = 7;
	private static final int ATOMIC_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION = 8;
	private static final int LAYERED_TERRAIN_READY_PROTOCOL_VERSION = 1;
	private static final int LAYERED_TERRAIN_STAGE_PROTOCOL_VERSION = 1;
	private static final int LAYERED_TERRAIN_SYMMETRIC_RESIDENCY_PROTOCOL_VERSION = 2;
	private static final int LAYERED_TERRAIN_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION = 3;
	private static final int LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION = 4;
	private static final int
		LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION = 5;
	private static final int NATIVE_LAYERED_PREDICTIVE_LEAD_TILES = 48;
	private static final int COVERED_WALKING_MARGIN_TILES = 24;
	private static final int NATIVE_LAYERED_CHUNK_RADIUS = 1;
	private static final int NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS = 2;
	private static final int NATIVE_LAYERED_SURFACE_DRAW_SOURCE_RADIUS = 3;
	private static final boolean EXPANDED_SURFACE_DRAW_BORDER =
		Boolean.getBoolean("spoiledmilk.expandedSurfaceDrawBorder");
	private static final int NATIVE_LAYERED_WIRE_CHUNK_SIZE =
		NativeLayeredTerrainSector.SIZE;
	private static final int NATIVE_LAYERED_VISUAL_TILE_WIRE_BYTES = 3;
	private static final int NATIVE_LAYERED_WIDE_VISUAL_TILE_WIRE_BYTES = 4;
	private static final int NATIVE_LAYERED_STRUCTURAL_TILE_WIRE_BYTES = 7;
	private static final String NATIVE_LAYERED_VISUAL_ENCODING =
		"visual-layered-sector-v1";
	private static final String NATIVE_LAYERED_STRUCTURAL_ENCODING =
		"structural-layered-sector-v1";
	private static final String NATIVE_LAYERED_WIDE_VISUAL_ENCODING =
		"visual-layered-sector-v2-u16";
	private static final String NATIVE_LAYERED_WIDE_STRUCTURAL_ENCODING =
		"structural-layered-sector-v2-u16";
	private static final int SCENE_BASELINE_PAGE_SIZE = 64;
	private static final int SCENE_BASELINE_PAGE_BURST_LIMIT = 4;
	private static final int LAYERED_PRESENTATION_SCENE_BASELINE_PAGE_SIZE = 512;
	private static final int LAYERED_PRESENTATION_SCENE_BASELINE_PAGE_BURST_LIMIT = 8;
	private static final int SCENE_BASELINE_FIXED_PAYLOAD_BYTES = 48;
	private static final int SCENE_BASELINE_OBJECT_RECORD_BYTES = 8;
	private static final int SCENE_BASELINE_PRESENTATION_HEADER_BYTES = 22;
	private static final int SCENE_BASELINE_PRESENTATION_OBJECT_RECORD_BYTES = 12;
	private static final int SCENE_BASELINE_PAGE_NONE = 0;
	private static final int SCENE_BASELINE_PAGE_SCENERY = 1;
	private static final int SCENE_BASELINE_PAGE_WALLS = 2;
	private static final int SCENE_BASELINE_PAGE_ATOMIC_FENCE = 3;
	private static final int SCENE_BASELINE_PAGE_PRESENTATION_SCENERY = 4;
	private static final int SCENE_BASELINE_PAGE_PRESENTATION_WALLS = 5;
	private static final String NPC_DEATH_VISUAL_SENT_TICK_PREFIX = "npc_death_visual_sent_tick_";
	private static final String SCENE_BASELINE_SUMMARY_ATTRIBUTE = "scene_baseline_summary";
	private static final String STATIC_SCENE_SCAN_KEY_ATTRIBUTE = "static_scene_scan_key";
	private static final String WORLD_TIME_LAST_SYNC_MILLIS_ATTRIBUTE = "world_time_last_sync_millis";
	private static final String CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE = "custom_movement_client_mid_x";
	private static final String CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE = "custom_movement_client_mid_y";
	private static final String INSTALLED_SURFACE_COVERAGE_ATTRIBUTE = "installed_surface_coverage";
	private static final String LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE =
		"layered_scene_context_scope";
	private static final String LAYERED_ACTOR_SCENE_SCOPE_ATTRIBUTE =
		"layered_actor_scene_scope";
	private static final String LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE =
		"layered_actor_baseline_reset";
	private static final String TRAVEL_BASELINE_ATTRIBUTE = "persistent_travel_baseline";
	private static final String TRAVEL_GENERATION_ATTRIBUTE = "persistent_travel_generation";
	private static final boolean PERSISTENT_MOVEMENT_PREVIEW =
		Boolean.getBoolean("spoiledmilk.persistentMovementPreview");
	private static final boolean SURFACE_SCENERY_CELLS =
		Boolean.getBoolean("spoiledmilk.surfaceSceneryCells");
	private static final boolean SURFACE_SCENERY_DRAW = SURFACE_SCENERY_CELLS && EXPANDED_SURFACE_DRAW_BORDER
		&& Boolean.getBoolean("spoiledmilk.surfaceSceneryDraw");
	private static final boolean LIVE_SURFACE_HANDOFF = SURFACE_SCENERY_DRAW
		&& Boolean.getBoolean("spoiledmilk.liveSurfaceHandoff");
	private static final String SURFACE_SCENERY_CELLS_ATTRIBUTE = "surface_scenery_cells";
	private static final String LAYERED_SCENE_CONTEXT_SEQUENCE_ATTRIBUTE =
		"layered_scene_context_sequence";
	private static final String LAYERED_SCENE_CONTEXT_PROTOCOL_ATTRIBUTE =
		"layered_scene_context_protocol";
	private static final String ATOMIC_SCENE_FENCE_SEQUENCE_ATTRIBUTE =
		"atomic_scene_fence_sequence";
	private static final String ATOMIC_SCENE_BASELINE_PENDING_SEQUENCE_ATTRIBUTE =
		"atomic_scene_baseline_pending_sequence";
	private static final String NATIVE_TERRAIN_CLIENT_RESIDENCY_ATTRIBUTE =
		"native_terrain_client_residency";
	private static final String NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE =
		"native_terrain_pending_readiness";
	private static final String NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE =
		"native_terrain_accepted_readiness";
	private static final String NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE =
		"native_terrain_readiness_transaction";
	private static final String NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE =
		"native_terrain_self_appearance_pending";
	private static final String NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE =
		"native_terrain_stage_sequence";
	private static final String NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE =
		"native_terrain_pending_stage";
	private static final String NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE =
		"native_terrain_accepted_stage";
	private static final String NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE =
		"native_terrain_stage_transaction";
	private static final String NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE =
		"native_terrain_symmetric_visual_context";
	private static final String NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE =
		"native_terrain_symmetric_structure_context";
	private static final long WORLD_TIME_SYNC_INTERVAL_MILLIS = 15000L;
	private static final long WORLD_TIME_FAST_SYNC_INTERVAL_MILLIS = 250L;
	private static final int RECENT_VISIBILITY_SHADOW_LOG_LIMIT = 5;
	private static final String VISIBILITY_SHADOW_LOG_PREFIX = "VISIBILITY_SHADOW_RECENT";

	/**
	 * The asynchronous logger.
	 */
	private static final Logger LOGGER = LogManager.getLogger();

	private final Server server;
	private final NativeLayeredTerrainWireCache nativeTerrainWireCache =
		new NativeLayeredTerrainWireCache();
	private final Map<Long, CachedVisibilitySnapshot> visibilityTickSnapshotCache = new HashMap<>();
	private long visibilityTickSnapshotCacheTick = Long.MIN_VALUE;
	private int movementSnapshotSequence = 0;
	private final String[] recentVisibilityShadowLines = new String[RECENT_VISIBILITY_SHADOW_LOG_LIMIT];
	private int recentVisibilityShadowNext = 0;
	private int recentVisibilityShadowCount = 0;
	private int lastLoggedVisibilityShadowSignature = 0;

	public final Server getServer() {
		return server;
	}

	public GameStateUpdater(final Server server) {
		this.server = server;
	}

	public void load() {
	}

	public void unload() {
	}

	public void sendUpdatePackets(final Player player) {
		sendUpdatePackets(player, false);
	}

	private void sendUpdatePackets(final Player player, final boolean allowTickSnapshotCache) {
		// TODO: Should be private
		try {
			if (player.isUsing233CompatibleClient()) {
				if (player.isChangingAppearance()) {
					recordUpdateAppearanceKeepalive(() -> sendAppearanceKeepalive(player));
				} else {
					sendNormalUpdatePackets(player, allowTickSnapshotCache);
				}
			} else {
				sendNormalUpdatePackets(player, allowTickSnapshotCache);
			}
		} catch (final Exception e) {
			LOGGER.error("Exception during GameStateUpdater sendUpdatePackets", e);
			player.unregister(UnregisterForcefulness.FORCED, "Exception while updating player " + player.getUsername());
		}
	}

	private static final boolean LOWER_PILOT = Boolean.parseBoolean(System.getProperty("spoiledmilk.lowerViewPilot", "true"));
	private static final String LOWER_STATE = "tower.lower.observer";

	private static final class LowerState {
		final java.util.IdentityHashMap<Mob, Integer> keys = new java.util.IdentityHashMap<>();
		int next = 1;
		boolean sentDrops;
		int context, sceneryTick, sampleTick, moveSequence;
		int[] scenery;
		final int[] work = new int[LowerViewStruct.MAX_SCENERY];
		int used, left, north;
		boolean regional;
		final long[] ranked = new long[LowerViewStruct.MAX_SCENERY-1];
		int rankedSize;

		void begin(int x, int y) {
			used = 0;
			rankedSize = 0;
			regional = !(x >= 2 && x <= 42 && y >= 432 && y <= 476);
			if (!regional) return;
			left = Math.max(0, (x & ~7) - 32);
			north = Math.max(0, (y & ~7) - 32);
			// Negative first word identifies the local origin. Positive entries
			// follow in story, row, column order after sorting.
			work[used++] = Integer.MIN_VALUE | left << 15 | north;
		}

		// The next writable tick publishes a fresh snapshot, never a backlog
		// of moves. Null scenery forces a full replacement, even if empty.
		void suspend() {
			keys.clear();
			scenery = null;
		}

		void addScenery(GameObject object) {
			if (used == work.length) return;
			int id = object.getID(), direction = object.getDirection();
			if (id < 0 || id > 8191 || direction < 0 || direction > 7) return;
			com.openrsc.server.model.world.coordinate.WorldCoordinate point = object.getWorldLocation().getCoordinate();
			// One ground rectangle followed by four upper pages. The address
			// fits in 15 bits, preserving positive sort order and the full model ID.
			int address = regional
				? (point.getLevel()*72 + point.getY()-north)*72 + point.getX()-left
				: point.getLevel() == 0
				? (point.getY() - 384) * 96 + point.getX()
				: 96 * 144 + (point.getLevel() - 1) * 2304 + (point.getY() - 432) * 48 + point.getX();
			int word = (address << 16) | (direction << 13) | id;
			if (regional) offerRegional(word);
			else work[used++] = word;
		}

		// Keep a bounded max heap. The snapped centre stays fixed between
		// scenery updates, and equal distances have a stable wire-order tie.
		void offerRegional(int word) {
			int address = word >>> 16;
			int x = 2*(address%72)-71, y = 2*(address/72%72)-71;
			long key = ((long)(x*x+y*y)<<32) | word;
			if (rankedSize < ranked.length) {
				int i = rankedSize++;
				while (i > 0 && ranked[(i-1)/2] < key) {
					ranked[i] = ranked[(i-1)/2];
					i = (i-1)/2;
				}
				ranked[i] = key;
			} else if (key < ranked[0]) {
				int i = 0;
				while (2*i+1 < rankedSize) {
					int child = 2*i+1;
					if (child+1 < rankedSize && ranked[child+1] > ranked[child]) child++;
					if (ranked[child] <= key) break;
					ranked[i] = ranked[child];
					i = child;
				}
				ranked[i] = key;
			}
		}

		void prepareScenery(LowerViewStruct sample) {
			for (int i=0; i<rankedSize; i++) work[used++] = (int)ranked[i];
			java.util.Arrays.sort(work, 0, used);
			if (scenery != null && context == sample.context && scenery.length == used
					&& (used == 0 || ((sample.tick - sceneryTick) & Integer.MAX_VALUE) < 16)) {
				int i = 0;
				while (i < used && scenery[i] == work[i]) i++;
				if (i == used) return;
			}
			sample.scenery = java.util.Arrays.copyOf(work, used);
		}
	}

	private boolean lowerActorVisible(Player viewer, Mob mob) {
		if (mob.isTeleporting() || mob.isUnregistering()) return false;
		if (mob instanceof Npc) return npcAppearanceVisible(viewer, (Npc)mob);
		Player other = (Player)mob;
		return other.loggedIn() && other.getPossessing() == null && !other.stateIsInvisible() && !other.isInvisibleTo(viewer);
	}

	private static void lowerPosition(LowerViewStruct.Actor actor, Mob mob) {
		com.openrsc.server.model.world.coordinate.WorldCoordinate point = mob.getWorldLocation().getCoordinate();
		actor.x = point.getX();
		actor.z = point.getY();
		actor.story = point.getLevel();
		actor.direction = mob.getSprite() & 15;
		actor.walkMillis = Math.max(1, Math.min(2000, mob.getWalkingTick()));
	}

	private boolean sendLowerSteps(Player viewer, List<Player> players, List<Npc> npcs) {
		LowerState state = viewer.getAttribute(LOWER_STATE, null);
		if (state == null || state.keys.isEmpty() || !viewer.isLoggedIn() || viewer.isTeleporting()
				|| !hasEstablishedLayeredSceneContext(viewer) || !usesWorldStreaming(viewer)
				|| state.context != requireLayeredSceneContextSequence(viewer)
				|| !viewer.getChannel().attr(com.openrsc.server.net.RSCConnectionHandler.attachment).get().lowerView) return false;
		if (!viewer.getChannel().isWritable()) {
			state.suspend();
			return false;
		}
		LowerViewStruct delta = null;
		for (int pass = 0; pass < 2; pass++) {
			List<? extends Mob> moved = pass == 0 ? players : npcs;
			for (Mob mob : moved) {
				Integer key = state.keys.get(mob);
				if (key == null) continue;
				if (delta == null) {
					delta = new LowerViewStruct();
					delta.context = state.context;
					delta.tick = state.sampleTick;
					delta.level = viewer.getWorldLocation().getCoordinate().getLevel();
					delta.moveSequence = ++state.moveSequence;
				}
				LowerViewStruct.Actor step = new LowerViewStruct.Actor();
				step.key = key;
				if (lowerActorVisible(viewer, mob) && viewer.getWorld().getRegionManager().lowerStepVisible(viewer, mob))
					lowerPosition(step, mob);
				else state.keys.remove(mob); // Zero duration withdraws the key without sending hidden coordinates.
				delta.actors.add(step);
			}
		}
		if (delta == null) return false;
		if (tryFinalizeAndSendPacketChecked(OpcodeOut.SEND_LOWER_VIEW, delta, viewer)) return true;
		state.suspend();
		return false;
	}

	private void updateLowerView(Player viewer) {
		if (!usesWorldStreaming(viewer) || !viewer.getChannel().attr(
				com.openrsc.server.net.RSCConnectionHandler.attachment).get().lowerView) return;
		com.openrsc.server.model.world.coordinate.WorldLocation location = viewer.getWorldLocation();
		int level = location.getCoordinate().getLevel();
		if (level < 1 || level > 5 || !"global".equals(location.getWorldSpace().getValue())
				|| !viewer.isLoggedIn()) {
			viewer.removeAttribute(LOWER_STATE);
			return;
		}
		LowerState prior = viewer.getAttribute(LOWER_STATE, null);
		// Normal updates have established the destination context. Waiting for
		// isTeleporting to clear would leave the first frame without scenery.
		LayeredProtocolSceneScope scope = viewer.getAttribute(LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE, null);
		if (scope == null || scope.level != level || !scope.worldSpace.equals(location.getWorldSpace().getValue())
				|| !viewer.getChannel().isWritable()) {
			if (prior != null) prior.suspend();
			return;
		}
		boolean observing = viewer.getWorld().getRegionManager().canObserveLowerWorld(location);
		if (!observing && prior == null) return;
		final int context = requireLayeredSceneContextSequence(viewer);
		if (!observing && prior.context != context) {
			viewer.removeAttribute(LOWER_STATE);
			return;
		}
		final LowerViewStruct sample = new LowerViewStruct();
		sample.context = context;
		sample.tick = (int)(getServer().getCurrentTick() & 0x7fffffff);
		sample.tickMillis = getServer().getConfig().GAME_TICK;
		sample.level = level;
		if (!observing) {
			// Leaving the footprint can be an ordinary walk within one context.
			// Explicitly withdraw actors, items and scenery once before unsubscribing.
			prior.suspend();
			sample.scenery = new int[0];
			if (tryFinalizeAndSendPacketChecked(OpcodeOut.SEND_LOWER_VIEW, sample, viewer))
				viewer.removeAttribute(LOWER_STATE);
			return;
		}
		final LowerState state = prior == null ? new LowerState() : prior;
		final java.util.IdentityHashMap<Mob, Integer> present = new java.util.IdentityHashMap<>();
		final java.util.IdentityHashMap<Mob, LowerViewStruct.Actor> visuals = new java.util.IdentityHashMap<>();
		state.begin(location.getCoordinate().getX(), location.getCoordinate().getY());
		viewer.getWorld().getRegionManager().visitLowerWorld(viewer, entity -> {
			if (entity instanceof GameObject) {
				state.addScenery((GameObject)entity);
				return;
			}
			if (entity instanceof GroundItem) {
				GroundItem item = (GroundItem)entity;
				// GroundItem overloads isInvisibleTo(Player), so keep the concrete type.
				if (sample.drops.size() >= LowerViewStruct.LIMIT || item.isInvisibleTo(viewer)
						|| item.getID() < 0 || item.getID() > viewer.getClientLimitations().maxItemId) return;
				LowerViewStruct.Drop drop = new LowerViewStruct.Drop();
				drop.x = item.getWorldLocation().getCoordinate().getX();
				drop.z = item.getWorldLocation().getCoordinate().getY();
				drop.story = item.getWorldLocation().getCoordinate().getLevel();
				drop.appearance = item.getNoted() && getServer().getConfig().WANT_BANK_NOTES ? 65535 : item.getID();
				sample.drops.add(drop);
				return;
			}
			Mob mob = (Mob)entity;
			if ((mob instanceof Npc ? sample.npcs : sample.actors).size() >= LowerViewStruct.LIMIT
					|| !lowerActorVisible(viewer, mob)) return;
			LowerViewStruct.Actor actor = new LowerViewStruct.Actor();
			Integer key = state.keys.get(mob);
			actor.key = key == null ? state.next++ : key;
			present.put(mob, actor.key);
			lowerPosition(actor, mob);
			visuals.put(mob, actor);
			if (mob.getUpdateFlags().hasCombatEffect()) {
				for (CombatEffect effect : mob.getUpdateFlags().getCombatEffects()) {
					int facing = effect.getEffectType() - CombatEffect.ATTACK_POSE_BASE;
					int special = effect.getEffectType() - CombatEffect.SHUTEN_FIRE_BASE;
					boolean shuten = special >= 0 && special < 16 && com.openrsc.server.content.npccombat.ShutenDoji.matches(mob);
					if (shuten) facing = special & 7;
					if (facing < 0 || facing >= 8 || effect.getTarget() != mob || !effect.isVisibleTo(viewer)) continue;
					actor.attack = facing + 1;
					if (shuten) actor.heldLayer = 1 + special / 8;
					if (mob.isPlayer() && Projectile.supportsRangedPoses(viewer.getClientVersion()))
						actor.heldLayer = effect.getHeldLayer();
				}
			}
			if (mob instanceof Npc) {
				actor.appearance = ((Npc)mob).getID();
				sample.npcs.add(actor);
				return;
			}
			Player other = (Player)mob;
			PlayerAppearance appearance = other.getSettings().getAppearance();
			actor.hair = appearance.getHairColour();
			actor.top = appearance.getTopColour();
			actor.bottom = appearance.getTrouserColour();
			actor.skin = appearance.getSkinColour(viewer.getClientLimitations().maxSkinColor);
			int[] worn = other.getWornItemsForAppearanceUpdate();
			for (int i = 0; i < Math.min(worn.length, actor.layers.length); i++) {
				int item = WhiteEquipmentAppearances.forClient(worn[i], viewer.getClientVersion(),
					true, getServer().getConfig().WANT_CUSTOM_SPRITES);
				item = ShurikenAppearances.forClient(item, viewer.getClientVersion(), true);
				actor.layers[i] = HeldThrownAppearance.forClient(item, viewer.getClientVersion(), true);
			}
			sample.actors.add(actor);
		});
		if (state.used == 0 && prior == null && present.isEmpty() && sample.drops.isEmpty()) return;
		// Resolve only after visibility and roster limits. Never transmit a gameplay
		// index or an endpoint hidden on another floor. As in the normal client,
		// the last visible incoming projectile wins for each victim.
		visuals.forEach((victim, actor) -> {
			if (!victim.getUpdateFlags().hasFiredProjectile()) return;
			for (Projectile shot : victim.getUpdateFlags().getProjectiles()) {
				LowerViewStruct.Actor source = visuals.get(shot.getCaster());
				if (shot.getVictim() != victim || source == null || source.story != actor.story) continue;
				int id = com.openrsc.server.content.GodCrossbows.projectileForViewer(shot.getType(), viewer);
				if (id < 0 || id > 255) continue;
				actor.sourceSlot = shot.getCaster().isPlayer() ? 1 + sample.actors.indexOf(source)
					: 1 + sample.actors.size() + sample.npcs.indexOf(source);
				actor.projectile = id;
			}
		});
		state.prepareScenery(sample);
		if (present.isEmpty() && state.keys.isEmpty() && sample.drops.isEmpty()
				&& !state.sentDrops && sample.scenery == null) return;
		if (tryFinalizeAndSendPacketChecked(OpcodeOut.SEND_LOWER_VIEW, sample, viewer)) {
			state.sampleTick = sample.tick;
			state.moveSequence = 0;
			state.keys.clear();
			state.keys.putAll(present);
			state.sentDrops = !sample.drops.isEmpty();
			if (sample.scenery != null) {
				state.scenery = sample.scenery;
				state.sceneryTick = sample.tick;
				state.context = sample.context;
			}
			if (prior == null) viewer.setAttribute(LOWER_STATE, state);
		} else state.suspend();
	}

	private void sendNormalUpdatePackets(final Player player, final boolean allowTickSnapshotCache) {
		if (!ensureLayeredSceneContext(player)) {
			return;
		}
		final VisibilitySnapshot packetVisibility = buildPacketVisibilitySnapshot(player, allowTickSnapshotCache);
		final Collection<Player> visiblePlayers = packetVisibility.getPlayers();
		final Collection<Npc> visibleNpcs = packetVisibility.getNpcs();
		final Collection<GameObject> visibleSceneryObjects = packetVisibility.getSceneryObjects();
		final Collection<GameObject> visibleWallObjects = packetVisibility.getWallObjects();
		final Collection<GroundItem> visibleGroundItems = packetVisibility.getGroundItems();
		final StaticScenePresentationSnapshot staticPresentation =
			buildStaticScenePresentationSnapshot(player);
		recordVisibilityShadowSnapshot(player, packetVisibility, allowTickSnapshotCache);

		recordUpdatePlayers(() -> updatePlayers(player, visiblePlayers));
		recordUpdatePlayerAppearances(() -> updatePlayerAppearances(player));
		recordUpdateNpcs(() -> updateNpcs(player, visibleNpcs));
		recordUpdateNpcAppearances(() -> updateNpcAppearances(player));
		publishTravelBaseline(player);
		if (SURFACE_SCENERY_CELLS || usesWorldStreaming(player)) updateSurfaceSceneryCells(player);
		final boolean[] sceneryChanged = new boolean[1];
		final boolean[] wallsChanged = new boolean[1];
		final boolean[] groundItemsChanged = new boolean[1];
		final boolean skipStaticSceneScan = canSkipStaticSceneScan(player, packetVisibility);
		final boolean sendLegacyStaticScenePackets = shouldSendLegacyStaticScenePackets(player, skipStaticSceneScan);
		if (skipStaticSceneScan) {
			recordUpdateGameObjects(() -> {});
			recordUpdateWallObjects(() -> {});
		} else {
			recordUpdateGameObjects(() -> sceneryChanged[0] = updateGameObjects(
				player, visibleSceneryObjects, sendLegacyStaticScenePackets));
			recordUpdateWallObjects(() -> wallsChanged[0] = updateWallObjects(
				player, visibleWallObjects, sendLegacyStaticScenePackets));
			storeStaticSceneScanKey(player, packetVisibility);
		}
		recordUpdateGroundItems(() -> groundItemsChanged[0] = updateGroundItems(player, visibleGroundItems));
		if (LOWER_PILOT) updateLowerView(player);
		sendAtomicSceneActivationFenceIfNeeded(player);
		sendSceneBaselineIfEnabled(
			player,
			sceneryChanged[0],
			wallsChanged[0],
			groundItemsChanged[0],
			staticPresentation);
		recordUpdateTimeouts(() -> updateTimeouts(player));
		sendWorldTimeIfNeeded(player);
	}

    /** Detached browser login preparation: terrain/static packets only, never actors or timers. */
    public boolean sendStagedLoginScene(final Player player) {
        if(player.isLoggedIn()||com.openrsc.server.login.StagedLoginSession.forPlayer(player)==null)
            throw new IllegalStateException("Player is not a detached prepared login");
        if(!ensureLayeredSceneContext(player))return false;
        VisibilitySnapshot visible=buildPacketVisibilitySnapshot(player,false);
        updateGameObjects(player,visible.getSceneryObjects(),false);
        updateWallObjects(player,visible.getWallObjects(),false);
        StaticScenePresentationSnapshot presentation=buildStaticScenePresentationSnapshot(player);
        sendAtomicSceneActivationFenceIfNeeded(player);
        sendSceneBaselineIfEnabled(player,true,true,false,presentation);
        SceneBaselineSummary summary=player.getAttribute(SCENE_BASELINE_SUMMARY_ATTRIBUTE,null);
        int sequence=requireLayeredSceneContextSequence(player);
        boolean haloReady=!nativeTerrainSymmetricResidencyEnabled()
            ||Integer.valueOf(sequence).equals(player.getAttribute(NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE,null))
            &&Integer.valueOf(sequence).equals(player.getAttribute(NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,null));
        return hasAcceptedNativeTerrainReadiness(player)&&haloReady&&summary!=null&&summary.hasSentCompleteStaticBaseline();
    }
    public int stagedLoginContextSequence(Player player){return requireLayeredSceneContextSequence(player);}
    /** Hash exact current static content, not a global revision which changes elsewhere. */
    public byte[] stagedLoginSceneIdentity(final Player player) {
        try {
            updateCustomMovementClientRegion(player);
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();java.io.DataOutputStream out=new java.io.DataOutputStream(bytes);
            WorldLocation location=player.getWorldLocation();
            out.writeUTF(location.getWorldSpace().getValue());out.writeInt(location.getCoordinate().getX());out.writeInt(location.getCoordinate().getY());out.writeInt(location.getCoordinate().getLevel());
            out.writeInt(player.getX());out.writeInt(player.getY());
            com.openrsc.server.net.rsc.struct.outgoing.GameSettingsStruct options=ActionSender.buildGameSettings(player);
            out.writeInt(options.cameraModeAuto);out.writeInt(options.mouseButtonOne);out.writeInt(options.soundDisabled);out.writeInt(options.playerKiller);out.writeInt(options.pkChangesLeft);
            out.writeInt(options.customOptions.size());for(Integer option:options.customOptions)out.writeInt(option.intValue());
            NativeLayeredWorldPackage source=getServer().getWorld().getRegionManager().findNativeLayeredWorldPackage(location).orElseThrow(()->new IllegalStateException("No prepared login source"));
            out.writeUTF(source.getPackageId());out.writeUTF(source.getPackageVersion());out.writeUTF(source.getManifestSha256());out.writeUTF(getServer().getWorld().getRegionManager().runtimeProjectionId(location));
            VisibilitySnapshot visible=buildPacketVisibilitySnapshot(player,false);
            writeStagedObjectIdentity(out,visible.getSceneryObjects());writeStagedObjectIdentity(out,visible.getWallObjects());
            StaticScenePresentationSnapshot presentation=buildStaticScenePresentationSnapshot(player);
            if(presentation==null)throw new IllegalStateException("No native static preparation window");
            out.writeInt(presentation.getCenterSectorX());out.writeInt(presentation.getCenterSectorY());
            for(java.util.List<StaticScenePresentationSnapshot.Record> rows:java.util.Arrays.asList(presentation.getScenery(),presentation.getWalls())){
                java.util.List<StaticScenePresentationSnapshot.Record> sorted=new java.util.ArrayList<>(rows);
                sorted.sort(java.util.Comparator.comparingInt(StaticScenePresentationSnapshot.Record::getX)
                    .thenComparingInt(StaticScenePresentationSnapshot.Record::getY).thenComparingInt(StaticScenePresentationSnapshot.Record::getId)
                    .thenComparingInt(StaticScenePresentationSnapshot.Record::getDirection).thenComparingInt(StaticScenePresentationSnapshot.Record::getType));
                out.writeInt(sorted.size());for(StaticScenePresentationSnapshot.Record row:sorted){out.writeInt(row.getId());out.writeInt(row.getX());out.writeInt(row.getY());out.writeInt(row.getDirection());out.writeInt(row.getType());}
            }
            out.flush();return java.security.MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray());
        }catch(java.io.IOException|java.security.GeneralSecurityException impossible){throw new IllegalStateException("Cannot bind login preparation",impossible);}
    }
    private static void writeStagedObjectIdentity(java.io.DataOutputStream out,java.util.Collection<GameObject> objects)throws java.io.IOException {
        java.util.List<GameObject> sorted=new java.util.ArrayList<>(objects);
        sorted.sort(java.util.Comparator.comparing((GameObject object)->object.getWorldLocation().toString())
            .thenComparingInt(GameObject::getID).thenComparingInt(GameObject::getDirection).thenComparingInt(GameObject::getType));
        out.writeInt(sorted.size());for(GameObject object:sorted){out.writeInt(object.getID());out.writeInt(object.getDirection());out.writeInt(object.getType());out.writeUTF(object.getWorldLocation().toString());}
    }
    private static final String[] STAGED_LOGIN_SCENE_ATTRIBUTES = {
        LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE,
        LAYERED_SCENE_CONTEXT_SEQUENCE_ATTRIBUTE,
        LAYERED_SCENE_CONTEXT_PROTOCOL_ATTRIBUTE,
        LAYERED_ACTOR_SCENE_SCOPE_ATTRIBUTE,
        NATIVE_TERRAIN_CLIENT_RESIDENCY_ATTRIBUTE,
        NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE,
        NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE,
        NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE,
        NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE,
        NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
        // The client keeps its terrain stage sequence when preparation commits.
        NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE,
        NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE,
        NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE,
        NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE,
        NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE,
        SCENE_BASELINE_SUMMARY_ATTRIBUTE,
        ATOMIC_SCENE_FENCE_SEQUENCE_ATTRIBUTE,
        ATOMIC_SCENE_BASELINE_PENDING_SEQUENCE_ATTRIBUTE,
        CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE,
        CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE,
        INSTALLED_SURFACE_COVERAGE_ATTRIBUTE
    };

    public void resetStagedLoginScene(Player player) {
        if (player.isLoggedIn()) {
            throw new IllegalStateException("Cannot reset a live login");
        }
        for (String key : STAGED_LOGIN_SCENE_ATTRIBUTES) {
            player.removeAttribute(key);
        }
        player.getLocalGameObjects().clear();
        player.getLocalWallObjects().clear();
    }

    /** Transfer only checked terrain/static transport state into a freshly reloaded account. */
    public void adoptStagedLoginScene(Player from, Player to) {
        if (from.isLoggedIn() || to.isLoggedIn()
            || !from.getWorldLocation().equals(to.getWorldLocation())
            || !java.util.Arrays.equals(stagedLoginSceneIdentity(from), stagedLoginSceneIdentity(to))) {
            throw new IllegalStateException("Prepared login scene changed");
        }
        for (String key : STAGED_LOGIN_SCENE_ATTRIBUTES) {
            Object value = from.getAttribute(key, null);
            if (value != null) {
                to.setAttribute(key, value);
            }
        }
        to.getLocalGameObjects().addAll(from.getLocalGameObjects());
        to.getLocalWallObjects().addAll(from.getLocalWallObjects());
    }

	private boolean ensureLayeredSceneContext(final Player player) {
		return ensureLayeredSceneContext(player, true);
	}

	private boolean hasEstablishedLayeredSceneContext(
		final Player player) {
		return ensureLayeredSceneContext(player, false);
	}

	private boolean ensureLayeredSceneContext(
		final Player player,
		final boolean allowContextCreation) {
		if (!getServer().getConfig().WANT_LAYERED_PROTOCOL_CLIENT_AUTHORITY) {
			return true;
		}
		if (!player.isUsingCustomClient()
			|| player.getClientVersion() != getServer().getConfig().CLIENT_VERSION) {
			player.unregister(
				UnregisterForcefulness.FORCED,
				"Layered protocol/client authority requires the matched custom client");
			return false;
		}

		updateCustomMovementClientRegion(player);
		final WorldLocation location = player.getWorldLocation();
		final com.openrsc.server.model.world.region.RegionManager regionManager =
			getServer().getWorld().getRegionManager();
		final Point expectedLegacy =
			regionManager.toRuntimeCompatibilityPoint(location);
		final NativeLayeredSceneTerrain nativeTerrain =
			nativeLayeredSceneTerrain(player, location);
		final String projectionId = nativeTerrain == null
			? regionManager.runtimeProjectionId(location)
			: NativeLayeredWorldPackage.RUNTIME_PROJECTION_ID;
		if (expectedLegacy.getX() != player.getX()
			|| expectedLegacy.getY() != player.getY()) {
			throw new IllegalStateException(
				"Layered scene context legacy receipt disagrees with Player location");
		}

		final LayeredProtocolSceneScope nextScope =
			LayeredProtocolSceneScope.from(
				location,
				projectionId,
				nativeTerrain == null ? "" : nativeTerrain.scopeIdentity());
		final LayeredProtocolSceneScope previousScope =
			player.getAttribute(LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE, null);
		if (nextScope.equals(previousScope)) {
			final boolean ready = nativeTerrain == null
				|| !nativeTerrain.requiresBlockingReadiness()
				|| hasAcceptedNativeTerrainReadiness(player);
			/*
			 * The initial context and its symmetric halo are separate residency
			 * transactions. Do not construct the halo from the context's old
			 * cache version: wait until the matching readiness receipt commits
			 * that authoritative context first.
			 */
			final boolean residencyAcknowledged = nativeTerrain == null
				|| !nativeTerrain.requiresReadiness()
				|| hasAcceptedNativeTerrainReadiness(player);
			if (ready && residencyAcknowledged && nativeTerrain != null) {
				if (nativeTerrainSymmetricResidencyEnabled()) {
					maybeSendNativeTerrainSymmetricResidency(
						player, location, nativeTerrain);
					maybeSendNativeTerrainPredictedSymmetricResidency(
						player, location, nativeTerrain);
				} else {
					maybeSendNativeTerrainStage(
						player, location, nativeTerrain);
				}
			}
			return ready;
		}
		/*
		 * High-frequency movement streams must not originate a new context.
		 * Doing so starts the client's atomic presentation hold up to one
		 * 640 ms game tick before the complete Player/static-scene update can
		 * follow. The normal game-state update establishes the context and
		 * emits its baseline in the same ordered batch. The private preview can
		 * continue sending against the acknowledged coverage during that wait.
		 */
		if (!allowContextCreation) {
			return canContinueUsingInstalledSurface(player, nativeTerrain, previousScope);
		}
		if (previousScope == null) {
			clearNativeTerrainStage(player);
		}
		if (nativeTerrain != null) {
			maybeSendPendingNativeTerrainPredictedSymmetricStructure(
				player, location, nativeTerrain);
		}
		if (nativeTerrain != null
			&& !canActivateNativeTerrainStage(
				player, location, nativeTerrain)) {
			return canContinueUsingInstalledSurface(player, nativeTerrain, previousScope);
		}
		final boolean predictedSymmetricReady =
			nativeTerrain != null
				&& hasAcceptedPredictedSymmetricStage(
					player, location, nativeTerrain);

		final Integer previousSequence = player.getAttribute(
			LAYERED_SCENE_CONTEXT_SEQUENCE_ATTRIBUTE, Integer.valueOf(0));
		final int sequence = Math.addExact(previousSequence.intValue(), 1);
		final LayeredSceneContextStruct context = new LayeredSceneContextStruct();
		context.protocolVersion =
			nativeTerrain != null
				? nativeTerrain.protocolVersion()
				: LayeredCompatibilityPointAdapter.SYNTHETIC_DEEP_FIXTURE_ID
					.equals(projectionId)
				? SYNTHETIC_DEEP_SCENE_CONTEXT_PROTOCOL_VERSION
				: LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION;
		context.sequence = sequence;
		context.serverTick = (int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		context.worldSpace = location.getWorldSpace().getValue();
		context.projectionId = projectionId;
		context.logicalX = location.getCoordinate().getX();
		context.logicalY = location.getCoordinate().getY();
		context.logicalLevel = location.getCoordinate().getLevel();
		context.legacyX = expectedLegacy.getX();
		context.legacyY = expectedLegacy.getY();
		if (nativeTerrain != null) {
			boolean preparedSurface = usesLiveSurfaceHandoff(player) && predictedSymmetricReady
				&& context.protocolVersion == ATOMIC_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION
				&& !player.isTeleporting() && player.isLoggedIn()
				&& !player.getAttribute(LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE, false);
			nativeTerrain.populate(context, preparedSurface);
		}
		if (usesSurfaceSceneryDraw(player) && predictedSymmetricReady) {
			SurfaceScenerySubscription subscription = player.getAttribute(SURFACE_SCENERY_CELLS_ATTRIBUTE, null);
			if (subscription != null && subscription.matchesTarget(nativeTerrain.currentChunkX, nativeTerrain.currentChunkY)) {
				updateSurfaceSceneryCells(player);
			}
		}
		if (!tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_LAYERED_SCENE_CONTEXT, context, player)) {
			return false;
		}
		synchronizeLayeredActorScene(player, context);
		clearNativeTerrainStage(player);
		/*
		 * A queued packet is not proof of client residency. Keep its exact LRU
		 * transaction private until the matching readiness receipt arrives.
		 * This also means a superseded prediction can never make a later
		 * authoritative receipt reference data the client discarded.
		 */
		if (nativeTerrain != null && nativeTerrain.requiresReadiness()) {
			player.setAttribute(
				NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE,
				nativeTerrain);
		}
		player.setAttribute(LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE, nextScope);
		player.setAttribute(LAYERED_SCENE_CONTEXT_SEQUENCE_ATTRIBUTE, sequence);
		player.setAttribute(
			LAYERED_SCENE_CONTEXT_PROTOCOL_ATTRIBUTE,
			Integer.valueOf(context.protocolVersion));
		if (usesCoveredWalkingPreview(player)
			&& context.protocolVersion == ATOMIC_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION) {
			player.setAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, new InstalledSurfaceCoverage(context));
		} else {
			player.removeAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE);
		}
		if (predictedSymmetricReady) {
			/*
			 * The client already acknowledged the exact radius-two terrain and
			 * structural product for this new center. Carry both receipts
			 * across the context sequence change so activation does not resend
			 * either stage or hold presentation after the boundary.
			 */
			player.setAttribute(
				NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE,
				Integer.valueOf(sequence));
			player.setAttribute(
				NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
				Integer.valueOf(sequence));
		}
		if (nativeTerrain != null && nativeTerrain.requiresReadiness()) {
			player.setAttribute(
				NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE,
				NativeLayeredTerrainReadiness.from(context));
			player.setAttribute(
				NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE,
				Boolean.TRUE);
			player.removeAttribute(
				NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE);
			/*
			 * The initial symmetric halo is deliberately deferred until this
			 * context's readiness receipt commits its residency transaction.
			 * Sending both packets now would derive two transactions from one
			 * cache version, so acknowledgement ordering could make the second
			 * commit stale or reference an entry the client has already evicted.
			 */
			return !nativeTerrain.requiresBlockingReadiness();
		}
		player.removeAttribute(NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE);
		return true;
	}

	private boolean canContinueUsingInstalledSurface(final Player player,
		final NativeLayeredSceneTerrain nextTerrain, final LayeredProtocolSceneScope previousScope) {
		if (previousScope == null || nextTerrain == null || player.isTeleporting()
			|| !usesCoveredWalkingPreview(player) || !hasAcceptedNativeTerrainReadiness(player)
			|| player.getAttribute(LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE, false)) {
			return false;
		}
		final InstalledSurfaceCoverage installed = player.getAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, null);
		return installed != null && installed.matches(nextTerrain.terrainPackage)
			&& installed.contains(player.getX(), player.getY());
	}

	private void synchronizeLayeredActorScene(
		final Player player,
		final LayeredSceneContextStruct context) {
		final LayeredActorSceneScope next = new LayeredActorSceneScope(context);
		final LayeredActorSceneScope previous = player.getAttribute(
			LAYERED_ACTOR_SCENE_SCOPE_ATTRIBUTE, null);
		/*
		 * The client clears actor identities on a real scope change. Its next
		 * coordinate packets must therefore start with zero old locals, rather
		 * than removals indexed into the cache it just discarded. Terrain-center
		 * shifts keep those identities; their context generation is separate.
		 * The first context establishes a complete baseline as well.
		 * A failed terrain reference can quarantine already emitted actor deltas,
		 * so an explicit resync also needs a complete actor baseline.
		 */
		if (previous == null || !previous.equals(next)
			|| player.getAttribute(LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE, false)) {
			player.removeAttribute(TRAVEL_BASELINE_ATTRIBUTE);
			player.getLocalNpcs().clear();
			player.getLocalPlayers().clear();
			player.getKnownPlayerAppearanceIDs().clear();
		}
		player.setAttribute(LAYERED_ACTOR_SCENE_SCOPE_ATTRIBUTE, next);
		player.removeAttribute(LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE);
	}

	public void acceptLayeredTerrainReady(
		final Player player,
		final LayeredTerrainReadyStruct receipt) {
		if (!getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_READINESS
			|| !player.isUsingCustomClient()
			|| receipt == null) {
			return;
		}
		if (receipt.protocolVersion == 2) {
			/* Client detected an impossible reference. Drop all optimistic state
			 * and let the next update establish a full, acknowledged context. */
			player.removeAttribute(NATIVE_TERRAIN_CLIENT_RESIDENCY_ATTRIBUTE);
			clearNativeTerrainStage(player);
			player.removeAttribute(NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE);
			player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE);
			player.removeAttribute(NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE);
			player.removeAttribute(LAYERED_SCENE_CONTEXT_SCOPE_ATTRIBUTE);
			player.removeAttribute(TRAVEL_BASELINE_ATTRIBUTE);
			player.setAttribute(LAYERED_ACTOR_BASELINE_RESET_ATTRIBUTE, Boolean.TRUE);
			return;
		}
		if (receipt.protocolVersion != LAYERED_TERRAIN_READY_PROTOCOL_VERSION) {
			return;
		}
		final NativeLayeredTerrainReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE, null);
		if (pending == null || !pending.matches(receipt)) {
			if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
				LOGGER.info(
					"LAYERED_TERRAIN_READY_IGNORED pending={} receiptContext={} "
						+ "receiptWorld={} receiptLevel={} receiptCenter={},{}",
					pending,
					receipt.contextSequence,
					receipt.worldSpace,
					receipt.logicalLevel,
					receipt.centerSectorX,
					receipt.centerSectorY);
			}
			return;
		}
		if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
			LOGGER.info("LAYERED_TERRAIN_READY_ACCEPTED pending={}", pending);
		}
		final NativeLayeredSceneTerrain acknowledgedTerrain =
			player.getAttribute(
				NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE, null);
		if (acknowledgedTerrain != null) {
			acknowledgedTerrain.commitResidency();
			player.removeAttribute(NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE);
		}
		player.setAttribute(
			NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE, pending);
	}

	private boolean hasAcceptedNativeTerrainReadiness(final Player player) {
		final NativeLayeredTerrainReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_READINESS_ATTRIBUTE, null);
		final NativeLayeredTerrainReadiness accepted =
			player.getAttribute(
				NATIVE_TERRAIN_ACCEPTED_READINESS_ATTRIBUTE, null);
		return pending != null && pending.equals(accepted);
	}

	/**
	 * Keeps the authoritative queued path at the context anchor until the
	 * first Player-position/appearance scene receipt has been emitted. The
	 * path remains queued and resumes on the following movement tick.
	 */
	public boolean isNativeTerrainActivationMovementHeld(
		final Player player) {
		return getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_READINESS
			&& player.getAttribute(
				NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE,
				Boolean.FALSE).booleanValue();
	}

	public boolean isOutsideInstalledSurfaceCoverage(final Player player, final Point nextStep) {
		if (!usesCoveredWalkingPreview(player) || player.isTeleporting()) {
			return false;
		}
		final InstalledSurfaceCoverage installed = player.getAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, null);
		return installed != null && installed.contains(player.getX(), player.getY())
			&& !installed.inWindow(nextStep.getX(), nextStep.getY());
	}

	public void acceptLayeredTerrainStageReady(
		final Player player,
		final LayeredTerrainStageReadyStruct receipt) {
		if ((!nativeTerrainPredictionEnabled()
				&& !nativeTerrainSymmetricResidencyEnabled())
			|| !player.isUsingCustomClient()
			|| receipt == null
			|| receipt.protocolVersion
					!= LAYERED_TERRAIN_STAGE_PROTOCOL_VERSION
				&& receipt.protocolVersion
					!= LAYERED_TERRAIN_SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
				&& receipt.protocolVersion
					!= LAYERED_TERRAIN_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
				&& receipt.protocolVersion
					!= LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION
				&& receipt.protocolVersion
					!= LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			return;
		}
		final NativeLayeredTerrainStageReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		if (pending == null || !pending.matches(receipt)) {
			if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
				LOGGER.info(
					"LAYERED_TERRAIN_STAGE_READY_IGNORED pending={} receipt={}",
					pending,
					terrainStageReceiptSummary(receipt));
			}
			return;
		}
		final NativeLayeredSceneTerrain stagedTerrain =
			player.getAttribute(
				NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE, null);
		if (stagedTerrain == null) {
			if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
				LOGGER.info(
					"LAYERED_TERRAIN_STAGE_READY_IGNORED pending={} "
						+ "receipt={} reason=missing-transaction",
					pending,
					terrainStageReceiptSummary(receipt));
			}
			return;
		}
		if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
			LOGGER.info(
				"LAYERED_TERRAIN_STAGE_READY_ACCEPTED pending={} receipt={}",
				pending,
				terrainStageReceiptSummary(receipt));
		}
		if (receipt.protocolVersion
				!= LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION
			&& receipt.protocolVersion
				!= LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			stagedTerrain.commitResidency();
		}
		player.removeAttribute(
			NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE);
		player.setAttribute(
			NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE, pending);
		if (receipt.protocolVersion
				== LAYERED_TERRAIN_SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| receipt.protocolVersion
				== LAYERED_TERRAIN_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			player.setAttribute(
				receipt.protocolVersion
						== LAYERED_TERRAIN_SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
					? NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE
					: NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
				Integer.valueOf(receipt.contextSequence));
			player.removeAttribute(NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE);
			player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE);
		}
	}

	private static String terrainStageReceiptSummary(
			final LayeredTerrainStageReadyStruct receipt) {
		if (receipt == null) {
			return "none";
		}
		return "protocol=" + receipt.protocolVersion
			+ ",sequence=" + receipt.stageSequence
			+ ",context=" + receipt.contextSequence
			+ ",world=" + receipt.worldSpace
			+ ",level=" + receipt.logicalLevel
			+ ",center=" + receipt.centerSectorX + ","
				+ receipt.centerSectorY
			+ ",manifest=" + receipt.manifestSha256;
	}

	private boolean canActivateNativeTerrainStage(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain nativeTerrain) {
		if (!nativeTerrainPredictionEnabled()) {
			return true;
		}
		final NativeLayeredTerrainStageReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		if (pending == null
			|| !pending.matchesTarget(
				location.getWorldSpace().getValue(),
				location.getCoordinate().getLevel(),
				nativeTerrain.currentChunkX,
				nativeTerrain.currentChunkY,
				nativeTerrain.terrainPackage.getManifestSha256())) {
			return true;
		}
		if (usesCoveredWalkingPreview(player)) {
			final InstalledSurfaceCoverage installed = player.getAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, null);
			if (installed != null && installed.atOuterEdge(player.getX(), player.getY())) {
				// Use the complete context path if lookahead runs out of room.
				return true;
			}
		}
		final NativeLayeredTerrainStageReadiness accepted =
			player.getAttribute(
				NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE, null);
		if (pending.hasProtocolVersion(
				LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION)) {
			/*
			 * The terrain-only prediction is the first half of the
			 * transaction. Do not let the player activate its center until
			 * the matching structural half has also been prepared and
			 * acknowledged.
			 */
			return false;
		}
		return pending.equals(accepted);
	}

	private boolean hasAcceptedPredictedSymmetricStage(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain nativeTerrain) {
		final NativeLayeredTerrainStageReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		final NativeLayeredTerrainStageReadiness accepted =
			player.getAttribute(
				NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE, null);
		return pending != null
			&& pending.hasProtocolVersion(
				LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION)
			&& pending.matchesTarget(
				location.getWorldSpace().getValue(),
				location.getCoordinate().getLevel(),
				nativeTerrain.currentChunkX,
				nativeTerrain.currentChunkY,
				nativeTerrain.terrainPackage.getManifestSha256())
			&& pending.equals(accepted);
	}

	private void maybeSendNativeTerrainStage(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain activeTerrain) {
		if (!nativeTerrainPredictionEnabled()
			|| player.isTeleporting()
			|| player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null) != null) {
			return;
		}
		final int[] targetCenter =
			predictNativeTerrainCenter(player, activeTerrain);
		if (targetCenter == null) {
			return;
		}
		final NativeLayeredSceneTerrain stagedTerrain =
			new NativeLayeredSceneTerrain(
				getServer(),
				nativeTerrainWireCache,
				activeTerrain.residency,
				activeTerrain.terrainPackage,
				location,
				targetCenter[0],
				targetCenter[1]);
		final Integer previousSequence = player.getAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE,
			Integer.valueOf(0));
		final int sequence = Math.addExact(
			previousSequence.intValue(), 1);
		final LayeredTerrainStageStruct stage =
			new LayeredTerrainStageStruct();
		stage.protocolVersion = LAYERED_TERRAIN_STAGE_PROTOCOL_VERSION;
		stage.sequence = sequence;
		stage.contextSequence =
			requireLayeredSceneContextSequence(player);
		stage.serverTick =
			(int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		stage.worldSpace = location.getWorldSpace().getValue();
		stage.logicalLevel = location.getCoordinate().getLevel();
		stagedTerrain.populate(stage);
		if (!tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_LAYERED_TERRAIN_STAGE,
				stage,
				player)) {
			return;
		}
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE, sequence);
		player.setAttribute(
			NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE,
			NativeLayeredTerrainStageReadiness.from(stage));
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE,
			stagedTerrain);
		player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE);
	}

	/**
	 * Finishes a terrain prediction even if the authoritative player location
	 * reached the new scene scope between the visual receipt and the following
	 * game-state update. Without this bridge, activation would correctly wait
	 * for structure but the old-scope prediction loop could no longer send it.
	 */
	private void maybeSendPendingNativeTerrainPredictedSymmetricStructure(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain targetTerrain) {
		if (!nativeTerrainSymmetricResidencyEnabled()
			|| player.isTeleporting()) {
			return;
		}
		final NativeLayeredTerrainStageReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		final NativeLayeredTerrainStageReadiness accepted =
			player.getAttribute(
				NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE, null);
		if (pending == null
			|| !pending.hasProtocolVersion(
				LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION)
			|| !pending.equals(accepted)
			|| !pending.matchesTarget(
				location.getWorldSpace().getValue(),
				location.getCoordinate().getLevel(),
				targetTerrain.currentChunkX,
				targetTerrain.currentChunkY,
				targetTerrain.terrainPackage.getManifestSha256())) {
			return;
		}
		final int contextSequence =
			requireLayeredSceneContextSequence(player);
		final Integer structuralContext = player.getAttribute(
			NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
			Integer.valueOf(0));
		if (structuralContext.intValue() != contextSequence) {
			return;
		}
		sendNativeTerrainPredictedSymmetricStage(
			player, location, targetTerrain, true);
	}

	private boolean sendNativeTerrainPredictedSymmetricStage(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain stagedTerrain,
		final boolean structural) {
		final int contextSequence =
			requireLayeredSceneContextSequence(player);
		final Integer previousSequence = player.getAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE,
			Integer.valueOf(0));
		final int sequence = Math.addExact(
			previousSequence.intValue(), 1);
		final LayeredTerrainStageStruct stage =
			new LayeredTerrainStageStruct();
		stage.protocolVersion = structural
			? LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
			: LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION;
		stage.sequence = sequence;
		stage.contextSequence = contextSequence;
		stage.serverTick =
			(int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		stage.worldSpace = location.getWorldSpace().getValue();
		stage.logicalLevel = location.getCoordinate().getLevel();
		stagedTerrain.populate(stage, surfaceDrawSourceRadius(player), structural);
		if (!tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_LAYERED_TERRAIN_STAGE,
				stage,
				player)) {
			return false;
		}
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE, sequence);
		player.setAttribute(
			NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE,
			NativeLayeredTerrainStageReadiness.from(stage));
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE,
			stagedTerrain);
		player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE);
		return true;
	}

	private void sendPredictedSceneryCells(Player player, NativeLayeredSceneTerrain active,
		NativeLayeredSceneTerrain predicted, int stageSequence) {
		if (!PREDICTED_SCENERY_PREVIEW || !usesCoveredWalkingPreview(player)
			|| !player.isLoggedIn() || !getServer().getConfig().WANT_SYNC_SCENE_BASELINE) {
			return;
		}
		int stepX = predicted.currentChunkX - active.currentChunkX;
		int stepY = predicted.currentChunkY - active.currentChunkY;
		if (Math.abs(stepX) + Math.abs(stepY) != 1) {
			return;
		}
		int radius = NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS;
		final com.openrsc.server.model.world.region.RegionManager regions = getServer().getWorld().getRegionManager();
		StaticScenePresentationSnapshot presentation = regions.buildStaticScenePresentationSnapshot(
			player, predicted.currentChunkX, predicted.currentChunkY,
				radius, NATIVE_LAYERED_CHUNK_RADIUS);
		Map<Long, PredictedSceneryCellStruct> cells = new TreeMap<>();
		for (List<StaticScenePresentationSnapshot.Record> rows :
			Arrays.asList(presentation.getScenery(), presentation.getWalls())) {
			for (StaticScenePresentationSnapshot.Record row : rows) {
				int deltaX = Math.floorDiv(row.getX(), CLIENT_LOCAL_SECTION_SIZE) - predicted.currentChunkX;
				int deltaY = Math.floorDiv(row.getY(), CLIENT_LOCAL_SECTION_SIZE) - predicted.currentChunkY;
				int along = stepX * deltaX + stepY * deltaY;
				int across = Math.abs(stepY * deltaX + stepX * deltaY);
				if (along == radius || (PREDICTED_SCENERY_OWNERSHIP_PREVIEW
					&& along == -radius && across <= NATIVE_LAYERED_CHUNK_RADIUS)) {
					addPredictedSceneryPlacement(cells, row.getId(), row.getX(), row.getY(), row.getDirection(), row.getType());
				}
			}
		}
		if (PREDICTED_SCENERY_OWNERSHIP_PREVIEW) {
			WorldLocation location = player.getWorldLocation();
			int offsetX = player.getX() - location.getCoordinate().getX();
			int offsetY = player.getY() - location.getCoordinate().getY();
			int minX = predicted.currentChunkX + (stepX == 0 ? -1 : stepX);
			int minY = predicted.currentChunkY + (stepY == 0 ? -1 : stepY);
			int width = stepX == 0 ? 3 : 1;
			int height = stepY == 0 ? 3 : 1;
			VisibilitySnapshot entering = regions.buildClientSceneVisibilitySnapshot(player,
				minX * CLIENT_LOCAL_SECTION_SIZE + offsetX, minY * CLIENT_LOCAL_SECTION_SIZE + offsetY,
				(minX + width) * CLIENT_LOCAL_SECTION_SIZE + offsetX, (minY + height) * CLIENT_LOCAL_SECTION_SIZE + offsetY);
			for (Collection<GameObject> rows : Arrays.asList(entering.getSceneryObjects(), entering.getWallObjects())) {
				for (GameObject object : rows) {
					if (!object.isRemoved() && !object.isInvisibleTo(player)) {
						// Bit 1 marks a future live placement. Its animated models remain outside the static cache.
						addPredictedSceneryPlacement(cells, object.getID(), object.getX(), object.getY(),
							object.getDirection(), object.getType() | 2);
					}
				}
			}
		}
		for (PredictedSceneryCellStruct cell : cells.values()) {
			if (cell.records.size() <= PREDICTED_SCENERY_CELL_MAX_RECORDS) {
				cell.terrainStageSequence = stageSequence;
				tryFinalizeAndSendPacketChecked(OpcodeOut.SEND_PREDICTED_SCENERY_CELL, cell, player);
			}
		}
	}

	private static void addPredictedSceneryPlacement(Map<Long, PredictedSceneryCellStruct> cells,
		int id, int x, int y, int direction, int type) {
		int cellX = Math.floorDiv(x, PREDICTED_SCENERY_CELL_TILES);
		int cellY = Math.floorDiv(y, PREDICTED_SCENERY_CELL_TILES);
		long key = ((long) cellX << 32) | (cellY & 0xffffffffL);
		PredictedSceneryCellStruct cell = cells.computeIfAbsent(key, ignored -> new PredictedSceneryCellStruct());
		if (cell.records.size() <= PREDICTED_SCENERY_CELL_MAX_RECORDS) {
			cell.records.add(new SceneBaselineStruct.ObjectRecord(id, x, y, direction, type));
		}
	}

	private void maybeSendNativeTerrainSymmetricResidency(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain activeTerrain) {
		if (!nativeTerrainSymmetricResidencyEnabled()
			|| player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null) != null) {
			return;
		}
		final int contextSequence =
			requireLayeredSceneContextSequence(player);
		final Integer structuralContext = player.getAttribute(
			NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
			Integer.valueOf(0));
		if (structuralContext.intValue() == contextSequence) {
			return;
		}
		final Integer visualContext = player.getAttribute(
			NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE,
			Integer.valueOf(0));
		final boolean structural =
			visualContext.intValue() == contextSequence;
		final NativeLayeredSceneTerrain haloTerrain =
			new NativeLayeredSceneTerrain(
				getServer(),
				nativeTerrainWireCache,
				activeTerrain.residency,
				activeTerrain.terrainPackage,
				location,
				activeTerrain.currentChunkX,
				activeTerrain.currentChunkY);
		final Integer previousSequence = player.getAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE,
			Integer.valueOf(0));
		final int sequence = Math.addExact(
			previousSequence.intValue(), 1);
		final LayeredTerrainStageStruct halo =
			new LayeredTerrainStageStruct();
		halo.protocolVersion = structural
			? LAYERED_TERRAIN_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
			: LAYERED_TERRAIN_SYMMETRIC_RESIDENCY_PROTOCOL_VERSION;
		halo.sequence = sequence;
		halo.contextSequence = contextSequence;
		halo.serverTick =
			(int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		halo.worldSpace = location.getWorldSpace().getValue();
		halo.logicalLevel = location.getCoordinate().getLevel();
		haloTerrain.populate(halo, surfaceDrawSourceRadius(player), structural);
		if (!tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_LAYERED_TERRAIN_STAGE,
				halo,
				player)) {
			return;
		}
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE, sequence);
		player.setAttribute(
			NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE,
			NativeLayeredTerrainStageReadiness.from(halo));
		player.setAttribute(
			NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE,
			haloTerrain);
		player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE);
	}

	private void maybeSendNativeTerrainPredictedSymmetricResidency(
		final Player player,
		final WorldLocation location,
		final NativeLayeredSceneTerrain activeTerrain) {
		if (!nativeTerrainSymmetricResidencyEnabled()
			|| player.isTeleporting()) {
			return;
		}
		final NativeLayeredTerrainStageReadiness pending =
			player.getAttribute(
				NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		final NativeLayeredTerrainStageReadiness accepted =
			player.getAttribute(
				NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE, null);
		final boolean preparedRetargeting = usesLiveSurfaceHandoff(player);
		final boolean acknowledged = pending != null && pending.equals(accepted);
		final boolean visualReady = acknowledged && pending.hasProtocolVersion(LAYERED_TERRAIN_PREDICTED_SYMMETRIC_PROTOCOL_VERSION);
		final boolean structuralReady = acknowledged
			&& pending.hasProtocolVersion(LAYERED_TERRAIN_PREDICTED_SYMMETRIC_STRUCTURE_PROTOCOL_VERSION);
		if (pending != null && !visualReady && !(preparedRetargeting && structuralReady)) return;
		final int contextSequence =
			requireLayeredSceneContextSequence(player);
		final Integer structuralContext = player.getAttribute(
			NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE,
			Integer.valueOf(0));
		if (structuralContext.intValue() != contextSequence) {
			return;
		}
		final Path path = player.getWalkingQueue().path;
		final int[] coveredExit = preparedRetargeting && path != null
			? selectCoveredWalkingPredictionCenter(player.getX(), player.getY(),
				activeTerrain.currentChunkX, activeTerrain.currentChunkY, path.getWaypoints())
			: null;
		final int[] targetCenter = coveredExit == null
			? predictNativeTerrainCenter(player, activeTerrain) : coveredExit;
		if (targetCenter == null) {
			return;
		}
		final boolean sameTarget = pending != null && pending.matchesTarget(
			location.getWorldSpace().getValue(), location.getCoordinate().getLevel(),
			targetCenter[0], targetCenter[1], activeTerrain.terrainPackage.getManifestSha256());
		// A short path can start prefetching, but only a crossing on the
		// queued path can replace the prediction already in progress.
		if ((pending != null && !sameTarget && coveredExit == null) || (structuralReady && sameTarget)) {
			return;
		}
		final boolean advanceToStructure = visualReady && sameTarget;
		final NativeLayeredSceneTerrain stagedTerrain =
			new NativeLayeredSceneTerrain(
				getServer(),
				nativeTerrainWireCache,
				activeTerrain.residency,
				activeTerrain.terrainPackage,
				location,
				targetCenter[0],
				targetCenter[1]);
		if (!sendNativeTerrainPredictedSymmetricStage(player, location, stagedTerrain, advanceToStructure)) return;
		final NativeLayeredTerrainStageReadiness sent = player.getAttribute(
			NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE, null);
		if (!advanceToStructure && sent != null) {
			int sequence = player.getAttribute(NATIVE_TERRAIN_STAGE_SEQUENCE_ATTRIBUTE, 0);
			sendPredictedSceneryCells(player, activeTerrain, stagedTerrain, sequence);
			if ((SURFACE_SCENERY_CELLS || usesWorldStreaming(player)) && usesIndependentMovement(player) && player.isLoggedIn()) {
				int stepX = stagedTerrain.currentChunkX - activeTerrain.currentChunkX;
				int stepY = stagedTerrain.currentChunkY - activeTerrain.currentChunkY;
				TravelBaseline travel = player.getAttribute(TRAVEL_BASELINE_ATTRIBUTE, null);
				boolean drawCells = usesSurfaceSceneryDraw(player);
				boolean adjacent = drawCells ? Math.max(Math.abs(stepX), Math.abs(stepY)) == 1
					: Math.abs(stepX) + Math.abs(stepY) == 1;
				if (adjacent && travel != null && travel.relocation == player.getMovementRelocation()) {
					player.setAttribute(SURFACE_SCENERY_CELLS_ATTRIBUTE, new SurfaceScenerySubscription(
						contextSequence, travel.generation, sequence, stagedTerrain.currentChunkX,
						stagedTerrain.currentChunkY, stepX, stepY, drawCells));
				}
			}
		}
	}

	private void updateSurfaceSceneryCells(Player player) {
		SurfaceScenerySubscription subscription = player.getAttribute(SURFACE_SCENERY_CELLS_ATTRIBUTE, null);
		if (subscription == null) return;
		TravelBaseline travel = player.getAttribute(TRAVEL_BASELINE_ATTRIBUTE, null);
		if (!player.isLoggedIn() || player.isTeleporting() || !usesIndependentMovement(player)
			|| travel == null || travel.generation != subscription.generation
			|| subscription.context != requireLayeredSceneContextSequence(player)) {
			player.removeAttribute(SURFACE_SCENERY_CELLS_ATTRIBUTE);
			return;
		}
		subscription.update(player);
	}

	private int[] predictNativeTerrainCenter(
		final Player player,
		final NativeLayeredSceneTerrain activeTerrain) {
		if (player.getWalkingQueue().path == null
			|| player.getWalkingQueue().path.isEmpty()) {
			return null;
		}
		return selectNativeTerrainPredictionCenter(
			player.getX(),
			player.getY(),
			activeTerrain.currentChunkX,
			activeTerrain.currentChunkY,
			usesCenteredClientSceneWindow(player),
			player.getWalkingQueue().path.getWaypoints());
	}

	/**
	 * Covered walking retains its active center past the original sector
	 * boundary. Predict the first queued step that releases that center,
	 * using the same test as nativeLayeredSceneTerrain.
	 */
	static int[] selectCoveredWalkingPredictionCenter(
		final int playerX,
		final int playerY,
		final int activeCenterX,
		final int activeCenterY,
		final Iterable<Point> waypoints) {
		final int centerX = Math.multiplyExact(activeCenterX, NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		final int centerY = Math.multiplyExact(activeCenterY, NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		for (Point step : waypoints) {
			if (Math.max(Math.abs((long) step.getX() - playerX), Math.abs((long) step.getY() - playerY))
					> NATIVE_LAYERED_PREDICTIVE_LEAD_TILES) {
				return null;
			}
			if (!canRetainCoveredWalkingCenter(step.getX(), step.getY(), centerX, centerY)) {
				return new int[] {Math.floorDiv(step.getX(), NATIVE_LAYERED_WIRE_CHUNK_SIZE),
					Math.floorDiv(step.getY(), NATIVE_LAYERED_WIRE_CHUNK_SIZE)};
			}
		}
		return null;
	}

	static int[] selectNativeTerrainPredictionCenter(
		final int playerX,
		final int playerY,
		final int activeCenterX,
		final int activeCenterY,
		final boolean centeredSectionWindow,
		final Iterable<Point> waypoints) {
		if (waypoints == null) {
			return null;
		}
		/*
		 * Movement polling can consume more than one queued waypoint before the
		 * next game-state update emits a scene context. The first waypoint over
		 * one axis can therefore describe a transient cardinal center while the
		 * context actually activates the following diagonal center. Prepare for
		 * the furthest planned waypoint inside the existing bounded lead instead
		 * of pinning the prediction to that transient first crossing.
		 */
		Point predictedWaypoint = null;
		for (final Point waypoint : waypoints) {
			final int distance = Math.max(
				Math.abs(waypoint.getX() - playerX),
				Math.abs(waypoint.getY() - playerY));
			if (distance > NATIVE_LAYERED_PREDICTIVE_LEAD_TILES) {
				break;
			}
			predictedWaypoint = waypoint;
		}
		if (predictedWaypoint == null) {
			return null;
		}
		final int currentMidpointX =
			activeCenterX * NATIVE_LAYERED_WIRE_CHUNK_SIZE;
		final int currentMidpointY =
			activeCenterY * NATIVE_LAYERED_WIRE_CHUNK_SIZE;
		if (centeredSectionWindow
				? predictedWaypoint.getX() >= currentMidpointX
					&& predictedWaypoint.getX()
						< currentMidpointX + NATIVE_LAYERED_WIRE_CHUNK_SIZE
					&& predictedWaypoint.getY() >= currentMidpointY
					&& predictedWaypoint.getY()
						< currentMidpointY + NATIVE_LAYERED_WIRE_CHUNK_SIZE
				: predictedWaypoint.getX()
						> currentMidpointX - CLIENT_LOCAL_REGION_RELOAD_RADIUS
					&& predictedWaypoint.getX()
						< currentMidpointX + CLIENT_LOCAL_REGION_RELOAD_RADIUS
					&& predictedWaypoint.getY()
						> currentMidpointY - CLIENT_LOCAL_REGION_RELOAD_RADIUS
					&& predictedWaypoint.getY()
						< currentMidpointY + CLIENT_LOCAL_REGION_RELOAD_RADIUS) {
			return null;
		}
		final int targetCenterX = Math.floorDiv(
			centeredSectionWindow
				? clientLocalCenteredSectionAnchorForTile(
					predictedWaypoint.getX(), CLIENT_LOCAL_PLANE_WIDTH)
				: clientLocalMidpointForTile(
					predictedWaypoint.getX(), CLIENT_LOCAL_PLANE_WIDTH),
			NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		final int targetCenterY = Math.floorDiv(
			centeredSectionWindow
				? clientLocalCenteredSectionAnchorForTile(
					predictedWaypoint.getY(), CLIENT_LOCAL_PLANE_HEIGHT)
				: clientLocalMidpointForTile(
					predictedWaypoint.getY(), CLIENT_LOCAL_PLANE_HEIGHT),
			NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		final int deltaX = targetCenterX - activeCenterX;
		final int deltaY = targetCenterY - activeCenterY;
		if ((deltaX == 0 && deltaY == 0)
			|| Math.abs(deltaX) > 1
			|| Math.abs(deltaY) > 1) {
			return null;
		}
		return new int[] {targetCenterX, targetCenterY};
	}

	private boolean nativeTerrainPredictionEnabled() {
		return getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_PREDICTION
			&& getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_READINESS
			&& getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_RESIDENCY;
	}

	private boolean nativeTerrainSymmetricResidencyEnabled() {
		return getServer().getConfig()
				.WANT_LAYERED_NATIVE_TERRAIN_SYMMETRIC_RESIDENCY
			&& nativeTerrainPredictionEnabled();
	}

	private static void clearNativeTerrainStage(final Player player) {
		player.removeAttribute(SURFACE_SCENERY_CELLS_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_PENDING_STAGE_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_ACCEPTED_STAGE_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_STAGE_TRANSACTION_ATTRIBUTE);
		player.removeAttribute(NATIVE_TERRAIN_READINESS_TRANSACTION_ATTRIBUTE);
		player.removeAttribute(
			NATIVE_TERRAIN_SYMMETRIC_VISUAL_CONTEXT_ATTRIBUTE);
		player.removeAttribute(
			NATIVE_TERRAIN_SYMMETRIC_STRUCTURE_CONTEXT_ATTRIBUTE);
	}

	private NativeLayeredSceneTerrain nativeLayeredSceneTerrain(
		final Player player,
		final WorldLocation location) {
		if (!getServer().getConfig().WANT_LAYERED_NATIVE_TERRAIN_PACKAGE
			|| !getServer().getWorld().getRegionManager()
				.hasNativeLayeredTerrain(location)) {
			return null;
		}
		final NativeLayeredWorldPackage terrainPackage =
			getServer().getWorld().getRegionManager()
				.findNativeLayeredWorldPackage(location)
				.orElse(null);
		if (terrainPackage == null) {
			throw new IllegalStateException(
				"Native layered terrain gate has no loaded package");
		}
		final WorldMapSectorId sectorId = WorldMapSectorId.from(location);
		findNativeLayeredSceneSector(terrainPackage,sectorId)
			.orElseThrow(() -> new IllegalStateException(
				"Native layered scene has no terrain page at " + sectorId));
		int centerSectorX = Math.floorDiv(
			currentClientLocalMidpoint(
				player,
				CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE,
				CLIENT_LOCAL_PLANE_WIDTH),
			NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		int centerSectorY = Math.floorDiv(
			currentClientLocalMidpoint(
				player,
				CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE,
				CLIENT_LOCAL_PLANE_HEIGHT),
			NATIVE_LAYERED_WIRE_CHUNK_SIZE);
		if (usesCoveredWalkingPreview(player) && !player.isTeleporting()) {
			final InstalledSurfaceCoverage installed = player.getAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, null);
			if (installed != null && (!installed.matches(terrainPackage)
				|| !canRetainCoveredWalkingCenter(player.getX(), player.getY(), installed.centerX(), installed.centerY()))) {
				centerSectorX = sectorId.getSectorX();
				centerSectorY = sectorId.getSectorY();
			}
		}
		if (Math.abs(sectorId.getSectorX() - centerSectorX)
				> NATIVE_LAYERED_CHUNK_RADIUS
			|| Math.abs(sectorId.getSectorY() - centerSectorY)
				> NATIVE_LAYERED_CHUNK_RADIUS) {
			throw new IllegalStateException(
				"Native client-sector window does not cover the player");
		}
		NativeLayeredTerrainClientResidency residency = null;
		if (getServer().getConfig()
				.WANT_LAYERED_NATIVE_TERRAIN_RESIDENCY) {
			residency = player.getAttribute(
				NATIVE_TERRAIN_CLIENT_RESIDENCY_ATTRIBUTE, null);
			if (residency == null) {
				residency = usesWorldStreaming(player)
					|| EXPANDED_SURFACE_DRAW_BORDER && "127.0.0.1".equals(getServer().getConfig().SERVER_BIND_ADDRESS)
					? new NativeLayeredTerrainClientResidency(128) : new NativeLayeredTerrainClientResidency();
				player.setAttribute(
					NATIVE_TERRAIN_CLIENT_RESIDENCY_ATTRIBUTE,
					residency);
			}
		}
		return new NativeLayeredSceneTerrain(
			getServer(),
			nativeTerrainWireCache,
			residency,
			terrainPackage,
			location,
			centerSectorX,
			centerSectorY);
	}

	private Optional<NativeLayeredTerrainSector> findNativeLayeredSceneSector(
		final NativeLayeredWorldPackage terrainPackage,
		final WorldMapSectorId sectorId){
		if(getServer().getConfig().WORLD_BUILDER_MODE){
			return getServer().getWorldEditorSessions()
				.findNativeTerrainSector(terrainPackage,sectorId);
		}
		return terrainPackage.findSector(sectorId);
	}

	private int requireLayeredSceneContextSequence(final Player player) {
		final Integer sequence = player.getAttribute(
			LAYERED_SCENE_CONTEXT_SEQUENCE_ATTRIBUTE, null);
		if (sequence == null || sequence.intValue() <= 0) {
			throw new IllegalStateException(
				"Layered protocol packet has no established scene context");
		}
		return sequence.intValue();
	}

	private VisibilitySnapshot buildPacketVisibilitySnapshot(final Player player, final boolean allowTickSnapshotCache) {
        if(!player.isLoggedIn()&&com.openrsc.server.login.StagedLoginSession.forPlayer(player)!=null){
            int x=currentClientLocalBaseX(player),y=currentClientLocalBaseY(player);
            return getServer().getWorld().getRegionManager().buildStagedLoginStaticSnapshot(player,x,y,Math.addExact(x,CLIENT_LOCAL_TILE_COUNT),Math.addExact(y,CLIENT_LOCAL_TILE_COUNT));
        }
		return buildVisibilitySnapshot(
			player,
			useVisibilitySnapshotInput(player) ? VisibilitySnapshotMode.SNAPSHOT : VisibilitySnapshotMode.LEGACY,
			allowTickSnapshotCache,
			true);
	}

	private VisibilitySnapshot buildVisibilitySnapshot(
		final Player player,
		final VisibilitySnapshotMode mode,
		final boolean allowTickSnapshotCache,
		final boolean recordPacketMetrics) {
		if (allowTickSnapshotCache && getServer().getConfig().WANT_SYNC_VISIBILITY_TICK_CACHE) {
			return buildTickCachedVisibilitySnapshot(player, mode, recordPacketMetrics);
		}

		final long visibilitySnapshotStart = System.nanoTime();
		final VisibilitySnapshot snapshot = buildUncachedVisibilitySnapshot(player, mode);
		if (recordPacketMetrics) {
			recordVisibilitySnapshotMetrics(snapshot, System.nanoTime() - visibilitySnapshotStart);
		}
		return snapshot;
	}

	private VisibilitySnapshot buildTickCachedVisibilitySnapshot(
		final Player player,
		final VisibilitySnapshotMode mode,
		final boolean recordPacketMetrics) {
		final long currentTick = getServer().getCurrentTick();
		if (visibilityTickSnapshotCacheTick != currentTick) {
			visibilityTickSnapshotCache.clear();
			visibilityTickSnapshotCacheTick = currentTick;
		}

		final long cacheKey = visibilityTickSnapshotCacheKey(player, mode);
		final CachedVisibilitySnapshot cached = visibilityTickSnapshotCache.get(cacheKey);
		if (cached != null && cached.matches(player, mode, currentTick)) {
			getServer().recordVisibilityTickSnapshotCacheAccess(true);
			if (recordPacketMetrics) {
				recordVisibilitySnapshotMetrics(cached.snapshot, 0L);
			}
			return cached.snapshot;
		}

		getServer().recordVisibilityTickSnapshotCacheAccess(false);
		final long visibilitySnapshotStart = System.nanoTime();
		final VisibilitySnapshot snapshot = buildUncachedVisibilitySnapshot(player, mode);
		if (recordPacketMetrics) {
			recordVisibilitySnapshotMetrics(snapshot, System.nanoTime() - visibilitySnapshotStart);
		}
		visibilityTickSnapshotCache.put(cacheKey, new CachedVisibilitySnapshot(player, mode, currentTick, snapshot));
		return snapshot;
	}

	private long visibilityTickSnapshotCacheKey(final Player player, final VisibilitySnapshotMode mode) {
		return (((long)player.getIndex()) << 2) | mode.ordinal();
	}

	private VisibilitySnapshot buildUncachedVisibilitySnapshot(final Player player, final VisibilitySnapshotMode mode) {
		if (mode != VisibilitySnapshotMode.SNAPSHOT) {
			return buildLegacyVisibilitySnapshot(player);
		}
		final com.openrsc.server.model.world.region.RegionManager
			regionManager = getServer().getWorld().getRegionManager();
		if (player.isUsingCustomClient()
			&& regionManager.isLayeredSpatialRuntimeAuthorityEnabled()) {
			final int minX = currentClientLocalBaseX(player);
			final int minY = currentClientLocalBaseY(player);
			return regionManager.buildClientSceneVisibilitySnapshot(
				player,
				minX,
				minY,
				Math.addExact(minX, CLIENT_LOCAL_TILE_COUNT),
				Math.addExact(minY, CLIENT_LOCAL_TILE_COUNT));
		}
		return regionManager.buildVisibilitySnapshot(player);
	}

	private VisibilitySnapshot buildLegacyVisibilitySnapshot(final Player player) {
		return new VisibilitySnapshot(
			player.getViewArea().getPlayersInView(),
			player.getViewArea().getNpcsInView(),
			player.getViewArea().getGameObjectsInView(),
			player.getViewArea().getItemsInView(),
			0,
			0);
	}

	private boolean useVisibilitySnapshotInput(final Player player) {
		return player.isUsingCustomClient()
			&& (getServer().getConfig().WANT_SYNC_VISIBILITY_SNAPSHOT_INPUT
				|| getServer().getConfig().WANT_SYNC_SCENE_BASELINE
					&& nativeTerrainSymmetricResidencyEnabled());
	}

	private StaticScenePresentationSnapshot
		buildStaticScenePresentationSnapshot(final Player player) {
		final com.openrsc.server.model.world.region.RegionManager
			regionManager = getServer().getWorld().getRegionManager();
		final WorldLocation location = player.getWorldLocation();
		if (!player.isUsingCustomClient()
			|| !getServer().getConfig().WANT_SYNC_SCENE_BASELINE
			|| !nativeTerrainSymmetricResidencyEnabled()
			|| !regionManager.isLayeredSpatialRuntimeAuthorityEnabled()
			|| !regionManager.hasNativeLayeredTerrain(location)) {
			return null;
		}
		final Point runtimeReceipt =
			regionManager.toRuntimeCompatibilityPoint(location);
		final int runtimeOffsetX = Math.subtractExact(
			runtimeReceipt.getX(),
			location.getCoordinate().getX());
		final int runtimeOffsetY = Math.subtractExact(
			runtimeReceipt.getY(),
			location.getCoordinate().getY());
		final int centerSectorX = Math.floorDiv(
			Math.subtractExact(
				currentClientLocalMidpoint(
					player,
					CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE,
					CLIENT_LOCAL_PLANE_WIDTH),
				runtimeOffsetX),
			CLIENT_LOCAL_SECTION_SIZE);
		final int centerSectorY = Math.floorDiv(
			Math.subtractExact(
				currentClientLocalMidpoint(
					player,
					CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE,
					CLIENT_LOCAL_PLANE_HEIGHT),
				runtimeOffsetY),
			CLIENT_LOCAL_SECTION_SIZE);
        if(!player.isLoggedIn()&&com.openrsc.server.login.StagedLoginSession.forPlayer(player)!=null)
            return regionManager.buildStagedLoginPresentationSnapshot(player,centerSectorX,centerSectorY,NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS,NATIVE_LAYERED_CHUNK_RADIUS);
		return regionManager
			.buildStaticScenePresentationSnapshot(
				player,
				centerSectorX,
				centerSectorY,
				NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS,
				NATIVE_LAYERED_CHUNK_RADIUS);
	}

	/** A local delivery reset must rescan even when location and world version match. */
	public static void invalidateStaticSceneScan(final Player player) {
		player.removeAttribute(STATIC_SCENE_SCAN_KEY_ATTRIBUTE);
	}

	private boolean canSkipStaticSceneScan(final Player player, final VisibilitySnapshot packetVisibility) {
		if (!player.isUsingCustomClient() || !getServer().getConfig().WANT_SYNC_SCENE_BASELINE) {
			return false;
		}
		final SceneBaselineSummary summary = player.getAttribute(SCENE_BASELINE_SUMMARY_ATTRIBUTE);
		if (summary == null || !summary.hasSentCompleteStaticBaseline()) {
			return false;
		}
		final Object scanKey = staticSceneScanKey(player, packetVisibility);
		if (scanKey == null) {
			return false;
		}
		final Object previousScanKey =
			player.getAttribute(STATIC_SCENE_SCAN_KEY_ATTRIBUTE);
		return scanKey.equals(previousScanKey);
	}

	private void storeStaticSceneScanKey(final Player player, final VisibilitySnapshot packetVisibility) {
		final Object scanKey = staticSceneScanKey(player, packetVisibility);
		if (scanKey != null) {
			player.setAttribute(STATIC_SCENE_SCAN_KEY_ATTRIBUTE, scanKey);
		}
	}

	private Object staticSceneScanKey(
		final Player player,
		final VisibilitySnapshot packetVisibility) {
		if (packetVisibility.getObjectSnapshotVersion() <= 0L) {
			return null;
		}
		LayeredSpatialWindowKey layeredKey =
			packetVisibility.getLayeredObjectSnapshotKey();
		if (layeredKey != null) {
			return new LayeredStaticSceneScanKey(
				layeredKey,
				packetVisibility.getObjectSnapshotVersion(),
				player.getWorldLocation(),
				getServer().getConfig().OBJECT_VIEW_DISTANCE);
		}
		long hash = packetVisibility.getObjectSnapshotKey();
		hash = hash * 31 + packetVisibility.getObjectSnapshotVersion();
		hash = hash * 31 + player.getX();
		hash = hash * 31 + player.getY();
		hash = hash * 31 + getServer().getConfig().OBJECT_VIEW_DISTANCE;
		return Long.valueOf(hash == 0L ? 1L : hash);
	}

	private void sendSceneBaselineIfEnabled(
		final Player player,
		final boolean sceneryChanged,
		final boolean wallsChanged,
		final boolean groundItemsChanged,
		final StaticScenePresentationSnapshot staticPresentation) {
		if (!player.isUsingCustomClient() || !getServer().getConfig().WANT_SYNC_SCENE_BASELINE) {
			return;
		}

		final SceneBaselineSummary previous = player.getAttribute(SCENE_BASELINE_SUMMARY_ATTRIBUTE);
		final SceneBaselineSummary current = buildSceneBaselineSummary(
			player,
			previous,
			sceneryChanged,
			wallsChanged,
			groundItemsChanged,
			staticPresentation);
		final long deliveryStartedNanos =
			LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS
				? System.nanoTime() : 0L;
		final int outgoingQueueBefore =
			LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS
				? player.getOutgoingPacketQueueSize() : -1;
		final boolean channelWritableBefore =
			LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS
				&& player.isOutgoingChannelWritable();
		final int remainingPagesBefore =
			remainingSceneBaselinePageCount(current);
		final long remainingWireBytesBefore =
			remainingSceneBaselineWireBytes(current);
		final Integer atomicPendingSequence = player.getAttribute(
			ATOMIC_SCENE_BASELINE_PENDING_SEQUENCE_ATTRIBUTE,
			Integer.valueOf(0));
		final boolean atomicActivationPending =
			current.protocolVersion
				>= LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION
			&& atomicPendingSequence.intValue()
				== current.locationContextSequence;
		final SceneBaselineDeliveryPolicy.Decision delivery =
			SceneBaselineDeliveryPolicy.decide(
				sceneBaselinePageBurstLimit(current.protocolVersion),
				atomicActivationPending,
				remainingPagesBefore,
				remainingWireBytesBefore);
		int sentPages = 0;
		boolean sendFailed = false;
		final int pageBurstLimit = delivery.getPageLimit();
		while (sentPages < pageBurstLimit) {
			final SceneBaselinePage page = buildNextSceneBaselinePage(
				player, current, staticPresentation);
			if (page.isEmpty()) {
				break;
			}

			if (!sendSceneBaselinePacket(player, current, page)) {
				sendFailed = true;
				break;
			}
			current.recordSentPage(page);
			sentPages++;
		}

		if (sendFailed && sentPages == 0) {
			if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS) {
				LOGGER.warn(
					"LAYERED_SCENE_BASELINE_DELIVERY mode={} sent=0 "
						+ "sendFailed=true remainingPages={} remainingWireBytes={} "
						+ "deliveryNanos={} queueBefore={} queueAfter={} "
						+ "writableBefore={} writableAfter={}",
					delivery.getMode(),
					remainingPagesBefore,
					remainingWireBytesBefore,
					System.nanoTime() - deliveryStartedNanos,
					outgoingQueueBefore,
					player.getOutgoingPacketQueueSize(),
					channelWritableBefore,
					player.isOutgoingChannelWritable());
			}
			return;
		}

		if (sentPages == 0 && previous != null && current.sameStaticPayload(previous)) {
			clearCompletedAtomicSceneBaseline(
				player, current, atomicActivationPending);
			return;
		}

		if (sentPages == 0) {
			if (!sendSceneBaselinePacket(
					player, current, SceneBaselinePage.empty())) {
				return;
			}
		}

		player.setAttribute(SCENE_BASELINE_SUMMARY_ATTRIBUTE, current);
		clearCompletedAtomicSceneBaseline(
			player, current, atomicActivationPending);
		if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS
			&& (sentPages > 0 || sendFailed)) {
			LOGGER.info(
				"LAYERED_SCENE_BASELINE_PAGES mode={} atomicPending={} "
					+ "sent={} sendFailed={} remainingBeforePages={} "
					+ "remainingBeforeWireBytes={} remainingAfterPages={} "
					+ "remainingAfterWireBytes={} pageLimit={} "
					+ "completeCapPages={} completeCapWireBytes={} "
					+ "deliveryNanos={} queueBefore={} queueAfter={} "
					+ "writableBefore={} writableAfter={} progress={}",
				delivery.getMode(),
				atomicActivationPending,
				sentPages,
				sendFailed,
				remainingPagesBefore,
				remainingWireBytesBefore,
				remainingSceneBaselinePageCount(current),
				remainingSceneBaselineWireBytes(current),
				pageBurstLimit,
				SceneBaselineDeliveryPolicy.ATOMIC_COMPLETE_MAX_PAGES,
				SceneBaselineDeliveryPolicy.ATOMIC_COMPLETE_MAX_WIRE_BYTES,
				System.nanoTime() - deliveryStartedNanos,
				outgoingQueueBefore,
				player.getOutgoingPacketQueueSize(),
				channelWritableBefore,
				player.isOutgoingChannelWritable(),
				current.pageProgressSummary());
		}
	}

	private void clearCompletedAtomicSceneBaseline(
			final Player player,
			final SceneBaselineSummary current,
			final boolean atomicActivationPending) {
		if (atomicActivationPending
			&& current.hasSentCompleteStaticBaseline()) {
			player.removeAttribute(
				ATOMIC_SCENE_BASELINE_PENDING_SEQUENCE_ATTRIBUTE);
		}
	}

	private void sendAtomicSceneActivationFenceIfNeeded(
		final Player player) {
		if (!player.isUsingCustomClient()
			|| !getServer().getConfig().WANT_SYNC_SCENE_BASELINE) {
			return;
		}
		final Integer contextProtocol = player.getAttribute(
			LAYERED_SCENE_CONTEXT_PROTOCOL_ATTRIBUTE,
			Integer.valueOf(0));
		if (contextProtocol.intValue()
				!= ATOMIC_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION) {
			return;
		}
		final int contextSequence =
			requireLayeredSceneContextSequence(player);
		final Integer sentSequence = player.getAttribute(
			ATOMIC_SCENE_FENCE_SEQUENCE_ATTRIBUTE,
			Integer.valueOf(0));
		if (sentSequence.intValue() >= contextSequence) {
			return;
		}

		final SceneBaselineStruct fence = new SceneBaselineStruct();
		fence.protocolVersion = ATOMIC_SCENE_FENCE_PROTOCOL_VERSION;
		fence.locationContextSequence = contextSequence;
		fence.serverTick =
			(int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		fence.localX = player.getX();
		fence.localY = player.getY();
		fence.scenery = player.getLocalGameObjects().size();
		fence.walls = player.getLocalWallObjects().size();
		fence.groundItems = player.getLocalGroundItems().size();
		fence.objectViewDistance =
			getServer().getConfig().OBJECT_VIEW_DISTANCE;
		fence.sceneryHash = summarizeWireSceneGameObjects(
			player, player.getLocalGameObjects(), true);
		fence.wallsHash = summarizeWireSceneGameObjects(
			player, player.getLocalWallObjects(), false);
		fence.pageCategory = SCENE_BASELINE_PAGE_ATOMIC_FENCE;
		if (tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_SCENE_BASELINE, fence, player)) {
			player.setAttribute(
				ATOMIC_SCENE_FENCE_SEQUENCE_ATTRIBUTE,
				Integer.valueOf(contextSequence));
			player.setAttribute(
				ATOMIC_SCENE_BASELINE_PENDING_SEQUENCE_ATTRIBUTE,
				Integer.valueOf(contextSequence));
		}
	}

	private boolean sendSceneBaselinePacket(
		final Player player,
		final SceneBaselineSummary current,
		final SceneBaselinePage page) {
		final SceneBaselineStruct baseline = current.toStruct();
		page.applyTo(baseline);
		if (!tryFinalizeAndSendPacketChecked(
				OpcodeOut.SEND_SCENE_BASELINE, baseline, player)) {
			return false;
		}
		getServer().addSceneBaselineMetrics(
			page.recordCount(), page.payloadBytes(current.protocolVersion));
		return true;
	}

	private SceneBaselineSummary buildSceneBaselineSummary(
		final Player player,
		final SceneBaselineSummary previous,
		final boolean sceneryChanged,
		final boolean wallsChanged,
		final boolean groundItemsChanged,
		final StaticScenePresentationSnapshot staticPresentation) {
		final SceneBaselineSummary summary = new SceneBaselineSummary();
		final boolean layeredProtocol =
			getServer().getConfig().WANT_LAYERED_PROTOCOL_CLIENT_AUTHORITY;
		summary.protocolVersion = staticPresentation != null
			? LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION
			: layeredProtocol
			? LAYERED_SCENE_BASELINE_PROTOCOL_VERSION
			: SCENE_BASELINE_PROTOCOL_VERSION;
		summary.locationContextSequence = layeredProtocol
			? requireLayeredSceneContextSequence(player)
			: 0;
		summary.serverTick = (int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		summary.localX = player.getX();
		summary.localY = player.getY();
		summary.scenery = player.getLocalGameObjects().size();
		summary.walls = player.getLocalWallObjects().size();
		summary.groundItems = player.getLocalGroundItems().size();
		summary.objectViewDistance = getServer().getConfig().OBJECT_VIEW_DISTANCE;
		summary.sceneryHash = previous != null && !sceneryChanged && previous.scenery == summary.scenery
			? previous.sceneryHash
			: summarizeSceneGameObjects(player.getLocalGameObjects());
		summary.wallsHash = previous != null && !wallsChanged && previous.walls == summary.walls
			? previous.wallsHash
			: summarizeSceneGameObjects(player.getLocalWallObjects());
		summary.groundItemsHash = previous != null && !groundItemsChanged && previous.groundItems == summary.groundItems
			? previous.groundItemsHash
			: summarizeSceneGroundItems(player.getLocalGroundItems());
		if (staticPresentation != null) {
			summary.presentationCenterSectorX =
				staticPresentation.getCenterSectorX();
			summary.presentationCenterSectorY =
				staticPresentation.getCenterSectorY();
			summary.presentationOuterRadius =
				staticPresentation.getOuterRadius();
			summary.presentationInnerRadius =
				staticPresentation.getInnerRadius();
			summary.presentationScenery =
				staticPresentation.getScenery().size();
			summary.presentationWalls =
				staticPresentation.getWalls().size();
			summary.presentationSceneryHash =
				summarizeStaticPresentationRecords(
					staticPresentation.getScenery());
			summary.presentationWallsHash =
				summarizeStaticPresentationRecords(
					staticPresentation.getWalls());
		}
		/*
		 * The client stores all four page categories under one scene key. If
		 * any paged category changes, it resets that whole product. Preserve
		 * cursors only when the complete paged identity is unchanged; retaining
		 * an unchanged category's cursor would otherwise strand the client with
		 * an unfinishable mix of old and new pages.
		 */
		final boolean samePagedScene = previous != null
			&& summary.samePagedScenePayload(previous);
		summary.sceneryPageCursor = samePagedScene
			? previous.sceneryPageCursor : 0;
		summary.wallsPageCursor = samePagedScene
			? previous.wallsPageCursor : 0;
		summary.presentationSceneryPageCursor = samePagedScene
			? previous.presentationSceneryPageCursor : 0;
		summary.presentationWallsPageCursor = samePagedScene
			? previous.presentationWallsPageCursor : 0;
		return summary;
	}

	private SceneBaselinePage buildNextSceneBaselinePage(
		final Player player,
		final SceneBaselineSummary summary,
		final StaticScenePresentationSnapshot staticPresentation) {
		final int sceneryPageTotal = pageTotal(
			player.getLocalGameObjects().size(),
			summary.protocolVersion);
		if (summary.sceneryPageCursor < sceneryPageTotal) {
			final int pageIndex = summary.sceneryPageCursor;
			return buildSceneBaselineObjectPage(
				SCENE_BASELINE_PAGE_SCENERY,
				pageIndex,
				sceneryPageTotal,
				player.getLocalGameObjects(),
				summary.protocolVersion);
		}

		final int wallPageTotal = pageTotal(
			player.getLocalWallObjects().size(),
			summary.protocolVersion);
		if (summary.wallsPageCursor < wallPageTotal) {
			final int pageIndex = summary.wallsPageCursor;
			return buildSceneBaselineObjectPage(
				SCENE_BASELINE_PAGE_WALLS,
				pageIndex,
				wallPageTotal,
				player.getLocalWallObjects(),
				summary.protocolVersion);
		}

		if (staticPresentation != null) {
			final int presentationSceneryPageTotal =
				pageTotal(
					staticPresentation.getScenery().size(),
					summary.protocolVersion);
			if (summary.presentationSceneryPageCursor
					< presentationSceneryPageTotal) {
				final int pageIndex =
					summary.presentationSceneryPageCursor;
				return buildSceneBaselinePresentationPage(
					SCENE_BASELINE_PAGE_PRESENTATION_SCENERY,
					pageIndex,
					presentationSceneryPageTotal,
					staticPresentation.getScenery(),
					summary.protocolVersion);
			}

			final int presentationWallPageTotal =
				pageTotal(
					staticPresentation.getWalls().size(),
					summary.protocolVersion);
			if (summary.presentationWallsPageCursor
					< presentationWallPageTotal) {
				final int pageIndex =
					summary.presentationWallsPageCursor;
				return buildSceneBaselinePresentationPage(
					SCENE_BASELINE_PAGE_PRESENTATION_WALLS,
					pageIndex,
					presentationWallPageTotal,
					staticPresentation.getWalls(),
					summary.protocolVersion);
			}
		}

		return SceneBaselinePage.empty();
	}

	private static int sceneBaselinePageSize(final int protocolVersion) {
		return protocolVersion
				>= LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION
			? LAYERED_PRESENTATION_SCENE_BASELINE_PAGE_SIZE
			: SCENE_BASELINE_PAGE_SIZE;
	}

	private static int sceneBaselinePageBurstLimit(
		final int protocolVersion) {
		return protocolVersion
				>= LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION
			? LAYERED_PRESENTATION_SCENE_BASELINE_PAGE_BURST_LIMIT
			: SCENE_BASELINE_PAGE_BURST_LIMIT;
	}

	private static int sceneBaselineFixedPayloadBytes(
			final int protocolVersion) {
		return SCENE_BASELINE_FIXED_PAYLOAD_BYTES
			+ (protocolVersion >= LAYERED_SCENE_BASELINE_PROTOCOL_VERSION
				? LAYERED_CONTEXT_SEQUENCE_BYTES
				: 0)
			+ (protocolVersion
					>= LAYERED_PRESENTATION_SCENE_BASELINE_PROTOCOL_VERSION
				? SCENE_BASELINE_PRESENTATION_HEADER_BYTES
				: 0);
	}

	private static int sceneBaselineRecordBytes(final int category) {
		return category == SCENE_BASELINE_PAGE_PRESENTATION_SCENERY
			|| category == SCENE_BASELINE_PAGE_PRESENTATION_WALLS
			? SCENE_BASELINE_PRESENTATION_OBJECT_RECORD_BYTES
			: SCENE_BASELINE_OBJECT_RECORD_BYTES;
	}

	private static int remainingSceneBaselinePageCount(
			final SceneBaselineSummary summary) {
		final int pageSize = sceneBaselinePageSize(summary.protocolVersion);
		int remainingPages = 0;
		remainingPages = Math.addExact(
			remainingPages,
			SceneBaselineDeliveryPolicy.remainingPageCount(
				summary.scenery,
				summary.sceneryPageCursor,
				pageSize));
		remainingPages = Math.addExact(
			remainingPages,
			SceneBaselineDeliveryPolicy.remainingPageCount(
				summary.walls,
				summary.wallsPageCursor,
				pageSize));
		remainingPages = Math.addExact(
			remainingPages,
			SceneBaselineDeliveryPolicy.remainingPageCount(
				summary.presentationScenery,
				summary.presentationSceneryPageCursor,
				pageSize));
		return Math.addExact(
			remainingPages,
			SceneBaselineDeliveryPolicy.remainingPageCount(
				summary.presentationWalls,
				summary.presentationWallsPageCursor,
				pageSize));
	}

	private static long remainingSceneBaselineWireBytes(
			final SceneBaselineSummary summary) {
		final int pageSize = sceneBaselinePageSize(summary.protocolVersion);
		final int fixedPayloadBytes =
			sceneBaselineFixedPayloadBytes(summary.protocolVersion);
		long remainingWireBytes = 0L;
		remainingWireBytes = Math.addExact(
			remainingWireBytes,
			SceneBaselineDeliveryPolicy.remainingWireBytes(
				summary.scenery,
				summary.sceneryPageCursor,
				pageSize,
				fixedPayloadBytes,
				sceneBaselineRecordBytes(SCENE_BASELINE_PAGE_SCENERY),
				PacketFrameLengthGuard.SIMPLIFIED_FRAME_OVERHEAD_BYTES));
		remainingWireBytes = Math.addExact(
			remainingWireBytes,
			SceneBaselineDeliveryPolicy.remainingWireBytes(
				summary.walls,
				summary.wallsPageCursor,
				pageSize,
				fixedPayloadBytes,
				sceneBaselineRecordBytes(SCENE_BASELINE_PAGE_WALLS),
				PacketFrameLengthGuard.SIMPLIFIED_FRAME_OVERHEAD_BYTES));
		remainingWireBytes = Math.addExact(
			remainingWireBytes,
			SceneBaselineDeliveryPolicy.remainingWireBytes(
				summary.presentationScenery,
				summary.presentationSceneryPageCursor,
				pageSize,
				fixedPayloadBytes,
				sceneBaselineRecordBytes(
					SCENE_BASELINE_PAGE_PRESENTATION_SCENERY),
				PacketFrameLengthGuard.SIMPLIFIED_FRAME_OVERHEAD_BYTES));
		return Math.addExact(
			remainingWireBytes,
			SceneBaselineDeliveryPolicy.remainingWireBytes(
				summary.presentationWalls,
				summary.presentationWallsPageCursor,
				pageSize,
				fixedPayloadBytes,
				sceneBaselineRecordBytes(
					SCENE_BASELINE_PAGE_PRESENTATION_WALLS),
				PacketFrameLengthGuard.SIMPLIFIED_FRAME_OVERHEAD_BYTES));
	}

	private int pageTotal(
		final int recordCount,
		final int protocolVersion) {
		final int pageSize = sceneBaselinePageSize(protocolVersion);
		return (recordCount + pageSize - 1) / pageSize;
	}

	private SceneBaselinePage buildSceneBaselineObjectPage(
		final int category,
		final int pageIndex,
		final int pageTotal,
		final Collection<GameObject> gameObjects,
		final int protocolVersion) {
		final SceneBaselinePage page = new SceneBaselinePage(category, pageIndex, pageTotal);
		final int pageSize = sceneBaselinePageSize(protocolVersion);
		final int start = pageIndex * pageSize;
		final int end = start + pageSize;
		int index = 0;
		for (final GameObject gameObject : gameObjects) {
			if (index >= end) {
				break;
			}
			if (index >= start) {
				page.objectRecords.add(new SceneBaselineStruct.ObjectRecord(
					gameObject.getID(),
					gameObject.getX(),
					gameObject.getY(),
					gameObject.getDirection(),
					gameObject.getType()));
			}
			index++;
		}
		return page;
	}

	private SceneBaselinePage buildSceneBaselinePresentationPage(
		final int category,
		final int pageIndex,
		final int pageTotal,
		final List<StaticScenePresentationSnapshot.Record> records,
		final int protocolVersion) {
		final SceneBaselinePage page =
			new SceneBaselinePage(category, pageIndex, pageTotal);
		final int pageSize = sceneBaselinePageSize(protocolVersion);
		final int start = pageIndex * pageSize;
		final int end = Math.min(
			records.size(), start + pageSize);
		for (int index = start; index < end; index++) {
			final StaticScenePresentationSnapshot.Record record =
				records.get(index);
			page.objectRecords.add(
				new SceneBaselineStruct.ObjectRecord(
					record.getId(),
					record.getX(),
					record.getY(),
					record.getDirection(),
					record.getType()));
		}
		return page;
	}

	private int summarizeSceneGameObjects(final Collection<GameObject> gameObjects) {
		int summary = 0;
		for (final GameObject gameObject : gameObjects) {
			summary = addSceneIdentity(summary, sceneIdentity(
				gameObject.getID(),
				(gameObject.getType() << 8) | (gameObject.getDirection() & 0xFF),
				gameObject.getX(),
				gameObject.getY(),
				gameObject.getLoc().getId()));
		}
		return summary;
	}

	private int summarizeStaticPresentationRecords(
		final Collection<StaticScenePresentationSnapshot.Record> records) {
		int summary = 0;
		for (final StaticScenePresentationSnapshot.Record record : records) {
			summary = addSceneIdentity(summary, sceneIdentity(
				record.getId(),
				(record.getType() << 8)
					| (record.getDirection() & 0xFF),
				record.getX(),
				record.getY(),
				0));
		}
		return summary;
	}

	private int summarizeWireSceneGameObjects(
		final Player player,
		final Collection<GameObject> gameObjects,
		final boolean scenery) {
		int summary = 0;
		for (final GameObject gameObject : gameObjects) {
			final int id = scenery
				? retroRockConverter(player, gameObject.getLoc())
				: gameObject.getID();
			summary = addSceneIdentity(summary, sceneIdentity(
				id,
				(gameObject.getType() << 8)
					| (gameObject.getDirection() & 0xFF),
				gameObject.getX(),
				gameObject.getY(),
				0));
		}
		return summary;
	}

	private int summarizeSceneGroundItems(final Collection<GroundItem> groundItems) {
		int summary = 0;
		for (final GroundItem groundItem : groundItems) {
			final long ownerHash = groundItem.getOwnerUsernameHash();
			summary = addSceneIdentity(summary, sceneIdentity(
				groundItem.getID(),
				groundItem.getAmount(),
				groundItem.getX(),
				groundItem.getY(),
				(groundItem.getNoted() ? 1 : 0) ^ (int)(ownerHash ^ (ownerHash >>> 32))));
		}
		return summary;
	}

	private int sceneIdentity(final int a, final int b, final int c, final int d, final int e) {
		int hash = 0x811C9DC5;
		hash = mixSceneIdentity(hash, a);
		hash = mixSceneIdentity(hash, b);
		hash = mixSceneIdentity(hash, c);
		hash = mixSceneIdentity(hash, d);
		hash = mixSceneIdentity(hash, e);
		return hash;
	}

	private int mixSceneIdentity(final int hash, final int value) {
		return (hash ^ value) * 0x01000193;
	}

	private int addSceneIdentity(final int summary, final int identity) {
		return summary + identity + Integer.rotateLeft(identity, 16);
	}

	private static final class SceneBaselineSummary {
		private int protocolVersion;
		private int locationContextSequence;
		private int serverTick;
		private int localX;
		private int localY;
		private int scenery;
		private int walls;
		private int groundItems;
		private int objectViewDistance;
		private int sceneryHash;
		private int wallsHash;
		private int groundItemsHash;
		private int presentationCenterSectorX;
		private int presentationCenterSectorY;
		private int presentationOuterRadius;
		private int presentationInnerRadius;
		private int presentationScenery;
		private int presentationWalls;
		private int presentationSceneryHash;
		private int presentationWallsHash;
		private int sceneryPageCursor;
		private int wallsPageCursor;
		private int presentationSceneryPageCursor;
		private int presentationWallsPageCursor;

		private boolean sameStaticPayload(final SceneBaselineSummary other) {
			return protocolVersion == other.protocolVersion
				&& locationContextSequence == other.locationContextSequence
				&& scenery == other.scenery
				&& walls == other.walls
				&& groundItems == other.groundItems
				&& objectViewDistance == other.objectViewDistance
				&& sceneryHash == other.sceneryHash
				&& wallsHash == other.wallsHash
				&& groundItemsHash == other.groundItemsHash
				&& presentationCenterSectorX
					== other.presentationCenterSectorX
				&& presentationCenterSectorY
					== other.presentationCenterSectorY
				&& presentationOuterRadius
					== other.presentationOuterRadius
				&& presentationInnerRadius
					== other.presentationInnerRadius
				&& presentationScenery == other.presentationScenery
				&& presentationWalls == other.presentationWalls
				&& presentationSceneryHash
					== other.presentationSceneryHash
				&& presentationWallsHash
					== other.presentationWallsHash;
		}

		private boolean samePagedScenePayload(
			final SceneBaselineSummary other) {
			return protocolVersion == other.protocolVersion
				&& locationContextSequence
					== other.locationContextSequence
				&& scenery == other.scenery
				&& walls == other.walls
				&& sceneryHash == other.sceneryHash
				&& wallsHash == other.wallsHash
				&& presentationCenterSectorX
					== other.presentationCenterSectorX
				&& presentationCenterSectorY
					== other.presentationCenterSectorY
				&& presentationOuterRadius
					== other.presentationOuterRadius
				&& presentationInnerRadius
					== other.presentationInnerRadius
				&& presentationScenery
					== other.presentationScenery
				&& presentationWalls == other.presentationWalls
				&& presentationSceneryHash
					== other.presentationSceneryHash
				&& presentationWallsHash
					== other.presentationWallsHash;
		}

		private boolean hasSentCompleteStaticBaseline() {
			return sceneryPageCursor >= pageTotalFor(
					scenery, protocolVersion)
				&& wallsPageCursor >= pageTotalFor(
					walls, protocolVersion)
				&& presentationSceneryPageCursor
					>= pageTotalFor(
						presentationScenery, protocolVersion)
				&& presentationWallsPageCursor
					>= pageTotalFor(
						presentationWalls, protocolVersion);
		}

		private void recordSentPage(final SceneBaselinePage page) {
			if (page == null || page.isEmpty()) {
				throw new IllegalArgumentException(
					"Cannot advance an empty scene-baseline page");
			}
			if (page.pageIndex < 0
				|| page.pageIndex >= page.pageTotal) {
				throw new IllegalStateException(
					"Scene-baseline page index is outside its product");
			}
			switch (page.category) {
				case SCENE_BASELINE_PAGE_SCENERY:
					sceneryPageCursor = advanceCursor(
						sceneryPageCursor, page);
					break;
				case SCENE_BASELINE_PAGE_WALLS:
					wallsPageCursor = advanceCursor(
						wallsPageCursor, page);
					break;
				case SCENE_BASELINE_PAGE_PRESENTATION_SCENERY:
					presentationSceneryPageCursor = advanceCursor(
						presentationSceneryPageCursor, page);
					break;
				case SCENE_BASELINE_PAGE_PRESENTATION_WALLS:
					presentationWallsPageCursor = advanceCursor(
						presentationWallsPageCursor, page);
					break;
				default:
					throw new IllegalStateException(
						"Unknown scene-baseline page category "
							+ page.category);
			}
		}

		private static int advanceCursor(
				final int cursor,
				final SceneBaselinePage page) {
			if (cursor != page.pageIndex) {
				throw new IllegalStateException(
					"Out-of-order scene-baseline page: cursor="
						+ cursor + " page=" + page.pageIndex);
			}
			return Math.incrementExact(cursor);
		}

		private String pageProgressSummary() {
			return "context=" + locationContextSequence
				+ ",scenery=" + sceneryPageCursor + "/"
					+ pageTotalFor(scenery, protocolVersion)
				+ ",walls=" + wallsPageCursor + "/"
					+ pageTotalFor(walls, protocolVersion)
				+ ",presentationScenery="
					+ presentationSceneryPageCursor + "/"
					+ pageTotalFor(
						presentationScenery, protocolVersion)
				+ ",presentationWalls="
					+ presentationWallsPageCursor + "/"
					+ pageTotalFor(
						presentationWalls, protocolVersion);
		}

		private static int pageTotalFor(
			final int recordCount,
			final int protocolVersion) {
			final int pageSize =
				sceneBaselinePageSize(protocolVersion);
			return (recordCount + pageSize - 1) / pageSize;
		}

		private SceneBaselineStruct toStruct() {
			final SceneBaselineStruct struct = new SceneBaselineStruct();
			struct.protocolVersion = protocolVersion;
			struct.locationContextSequence = locationContextSequence;
			struct.serverTick = serverTick;
			struct.localX = localX;
			struct.localY = localY;
			struct.scenery = scenery;
			struct.walls = walls;
			struct.groundItems = groundItems;
			struct.objectViewDistance = objectViewDistance;
			struct.sceneryHash = sceneryHash;
			struct.wallsHash = wallsHash;
			struct.groundItemsHash = groundItemsHash;
			struct.presentationCenterSectorX =
				presentationCenterSectorX;
			struct.presentationCenterSectorY =
				presentationCenterSectorY;
			struct.presentationOuterRadius =
				presentationOuterRadius;
			struct.presentationInnerRadius =
				presentationInnerRadius;
			struct.presentationScenery = presentationScenery;
			struct.presentationWalls = presentationWalls;
			struct.presentationSceneryHash =
				presentationSceneryHash;
			struct.presentationWallsHash =
				presentationWallsHash;
			return struct;
		}
	}

	private static final class SceneBaselinePage {
		private final int category;
		private final int pageIndex;
		private final int pageTotal;
		private final List<SceneBaselineStruct.ObjectRecord> objectRecords = new ArrayList<>();

		private SceneBaselinePage(final int category, final int pageIndex, final int pageTotal) {
			this.category = category;
			this.pageIndex = pageIndex;
			this.pageTotal = pageTotal;
		}

		private static SceneBaselinePage empty() {
			return new SceneBaselinePage(SCENE_BASELINE_PAGE_NONE, 0, 0);
		}

		private boolean isEmpty() {
			return category == SCENE_BASELINE_PAGE_NONE;
		}

		private int recordCount() {
			return objectRecords.size();
		}

		private int payloadBytes(final int protocolVersion) {
			return Math.addExact(
				sceneBaselineFixedPayloadBytes(protocolVersion),
				Math.multiplyExact(
					recordCount(), sceneBaselineRecordBytes(category)));
		}

		private void applyTo(final SceneBaselineStruct struct) {
			struct.pageCategory = category;
			struct.pageIndex = pageIndex;
			struct.pageTotal = pageTotal;
			struct.objectRecords.addAll(objectRecords);
		}
	}

	private void recordVisibilitySnapshotMetrics(final VisibilitySnapshot packetVisibility, final long duration) {
		getServer().addVisibilitySnapshotMetrics(
			packetVisibility.getPlayers().size(),
			packetVisibility.getNpcs().size(),
			packetVisibility.getSceneryCount(),
			packetVisibility.getWallObjectCount(),
			packetVisibility.getGroundItems().size(),
			duration);
	}

	private void recordVisibilityShadowSnapshot(
		final Player player,
		final VisibilitySnapshot packetVisibility,
		final boolean allowTickSnapshotCache) {
		if (!getServer().getConfig().WANT_SYNC_VISIBILITY_SHADOW) {
			return;
		}

		final long start = System.nanoTime();
		final VisibilitySnapshot comparisonSnapshot = buildVisibilitySnapshot(
			player,
			useVisibilitySnapshotInput(player) ? VisibilitySnapshotMode.LEGACY : VisibilitySnapshotMode.SNAPSHOT,
			allowTickSnapshotCache,
			false);
		final boolean playersMatch = sameIdentityCollection(packetVisibility.getPlayers(), comparisonSnapshot.getPlayers());
		final boolean npcsMatch = sameIdentityCollection(packetVisibility.getNpcs(), comparisonSnapshot.getNpcs());
		final boolean gameObjectsMatch = sameIdentityCollection(packetVisibility.getGameObjects(), comparisonSnapshot.getGameObjects());
		final boolean groundItemsMatch = sameIdentityCollection(packetVisibility.getGroundItems(), comparisonSnapshot.getGroundItems());
		recordVisibilityShadowDiagnostics(
			player,
			packetVisibility,
			comparisonSnapshot,
			useVisibilitySnapshotInput(player),
			allowTickSnapshotCache,
			playersMatch,
			npcsMatch,
			gameObjectsMatch,
			groundItemsMatch);
		getServer().addVisibilityShadowMetrics(
			System.nanoTime() - start,
			playersMatch,
			npcsMatch,
			gameObjectsMatch,
			groundItemsMatch,
			Math.max(packetVisibility.getMobRegionCount(), comparisonSnapshot.getMobRegionCount()),
			Math.max(packetVisibility.getObjectRegionCount(), comparisonSnapshot.getObjectRegionCount()));
	}

	private void recordVisibilityShadowDiagnostics(
		final Player player,
		final VisibilitySnapshot packetVisibility,
		final VisibilitySnapshot comparisonSnapshot,
		final boolean snapshotInput,
		final boolean allowTickSnapshotCache,
		final boolean playersMatch,
		final boolean npcsMatch,
		final boolean gameObjectsMatch,
		final boolean groundItemsMatch) {
		final String line = buildVisibilityShadowLine(
			player,
			packetVisibility,
			comparisonSnapshot,
			snapshotInput,
			allowTickSnapshotCache,
			playersMatch,
			npcsMatch,
			gameObjectsMatch,
			groundItemsMatch);
		rememberVisibilityShadowLine(line);
		if (playersMatch && npcsMatch && gameObjectsMatch && groundItemsMatch) {
			return;
		}

		final int issueSignature = visibilityShadowIssueSignature(
			packetVisibility,
			comparisonSnapshot,
			snapshotInput,
			allowTickSnapshotCache,
			playersMatch,
			npcsMatch,
			gameObjectsMatch,
			groundItemsMatch);
		if (issueSignature != lastLoggedVisibilityShadowSignature) {
			lastLoggedVisibilityShadowSignature = issueSignature;
			logRecentVisibilityShadowLines();
		}
	}

	private String buildVisibilityShadowLine(
		final Player player,
		final VisibilitySnapshot packetVisibility,
		final VisibilitySnapshot comparisonSnapshot,
		final boolean snapshotInput,
		final boolean allowTickSnapshotCache,
		final boolean playersMatch,
		final boolean npcsMatch,
		final boolean gameObjectsMatch,
		final boolean groundItemsMatch) {
		return "tick " + getServer().getCurrentTick()
			+ " player " + player.getUsername() + "#" + player.getIndex()
			+ " pos " + player.getX() + "," + player.getY()
			+ " packetMode " + (snapshotInput ? "snapshot" : "legacy")
			+ " compareMode " + (snapshotInput ? "legacy" : "snapshot")
			+ " tickCache " + allowTickSnapshotCache
			+ " packet p/n/o/g " + visibilityCounts(packetVisibility)
			+ " compare p/n/o/g " + visibilityCounts(comparisonSnapshot)
			+ " match p/n/o/g " + boolFlag(playersMatch) + "/" + boolFlag(npcsMatch)
				+ "/" + boolFlag(gameObjectsMatch) + "/" + boolFlag(groundItemsMatch)
			+ " regions mob/object "
				+ packetVisibility.getMobRegionCount() + "/" + comparisonSnapshot.getMobRegionCount()
				+ "/" + packetVisibility.getObjectRegionCount() + "/" + comparisonSnapshot.getObjectRegionCount();
	}

	private String visibilityCounts(final VisibilitySnapshot snapshot) {
		return snapshot.getPlayers().size()
			+ "/" + snapshot.getNpcs().size()
			+ "/" + snapshot.getGameObjects().size()
			+ "/" + snapshot.getGroundItems().size();
	}

	private String boolFlag(final boolean value) {
		return value ? "ok" : "bad";
	}

	private int visibilityShadowIssueSignature(
		final VisibilitySnapshot packetVisibility,
		final VisibilitySnapshot comparisonSnapshot,
		final boolean snapshotInput,
		final boolean allowTickSnapshotCache,
		final boolean playersMatch,
		final boolean npcsMatch,
		final boolean gameObjectsMatch,
		final boolean groundItemsMatch) {
		int hash = snapshotInput ? 1 : 0;
		hash = hash * 31 + (allowTickSnapshotCache ? 1 : 0);
		hash = hash * 31 + (playersMatch ? 1 : 0);
		hash = hash * 31 + (npcsMatch ? 1 : 0);
		hash = hash * 31 + (gameObjectsMatch ? 1 : 0);
		hash = hash * 31 + (groundItemsMatch ? 1 : 0);
		hash = hash * 31 + packetVisibility.getPlayers().size();
		hash = hash * 31 + comparisonSnapshot.getPlayers().size();
		hash = hash * 31 + packetVisibility.getNpcs().size();
		hash = hash * 31 + comparisonSnapshot.getNpcs().size();
		hash = hash * 31 + packetVisibility.getGameObjects().size();
		hash = hash * 31 + comparisonSnapshot.getGameObjects().size();
		hash = hash * 31 + packetVisibility.getGroundItems().size();
		hash = hash * 31 + comparisonSnapshot.getGroundItems().size();
		return hash;
	}

	private void rememberVisibilityShadowLine(final String line) {
		recentVisibilityShadowLines[recentVisibilityShadowNext] = line;
		recentVisibilityShadowNext = (recentVisibilityShadowNext + 1) % RECENT_VISIBILITY_SHADOW_LOG_LIMIT;
		if (recentVisibilityShadowCount < RECENT_VISIBILITY_SHADOW_LOG_LIMIT) {
			recentVisibilityShadowCount++;
		}
	}

	private void logRecentVisibilityShadowLines() {
		LOGGER.warn("{} latest mismatch; last {} visibility shadow snapshots:",
			VISIBILITY_SHADOW_LOG_PREFIX, recentVisibilityShadowCount);
		for (int i = 0; i < recentVisibilityShadowCount; i++) {
			int index = recentVisibilityShadowNext - recentVisibilityShadowCount + i;
			if (index < 0) {
				index += RECENT_VISIBILITY_SHADOW_LOG_LIMIT;
			}
			LOGGER.warn("{} {}", VISIBILITY_SHADOW_LOG_PREFIX, recentVisibilityShadowLines[index]);
		}
	}

	private boolean sameIdentityCollection(final Collection<?> first, final Collection<?> second) {
		if (first.size() != second.size()) {
			return false;
		}
		final Set<Object> secondIdentities = Collections.newSetFromMap(new IdentityHashMap<>());
		secondIdentities.addAll(second);
		for (final Object item : first) {
			if (!secondIdentities.contains(item)) {
				return false;
			}
		}
		return true;
	}

	private static final class CachedVisibilitySnapshot {
		private final int x;
		private final int y;
		private final WorldLocation worldLocation;
		private final long tick;
		private final VisibilitySnapshotMode mode;
		private final VisibilitySnapshot snapshot;

		private CachedVisibilitySnapshot(
			final Player player,
			final VisibilitySnapshotMode mode,
			final long tick,
			final VisibilitySnapshot snapshot) {
			this.x = player.getX();
			this.y = player.getY();
			this.worldLocation = player.getWorldLocation();
			this.tick = tick;
			this.mode = mode;
			this.snapshot = snapshot;
		}

		private boolean matches(final Player player, final VisibilitySnapshotMode mode, final long tick) {
			return this.tick == tick
				&& this.mode == mode
				&& this.x == player.getX()
				&& this.y == player.getY()
				&& this.worldLocation.equals(player.getWorldLocation());
		}
	}

	private static final class LayeredStaticSceneScanKey {
		private final LayeredSpatialWindowKey windowKey;
		private final long version;
		private final WorldLocation playerLocation;
		private final int objectViewDistance;

		private LayeredStaticSceneScanKey(
			final LayeredSpatialWindowKey windowKey,
			final long version,
			final WorldLocation playerLocation,
			final int objectViewDistance) {
			this.windowKey = Objects.requireNonNull(windowKey, "windowKey");
			this.version = version;
			this.playerLocation = Objects.requireNonNull(
				playerLocation, "playerLocation");
			this.objectViewDistance = objectViewDistance;
		}

		@Override
		public boolean equals(final Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof LayeredStaticSceneScanKey)) {
				return false;
			}
			LayeredStaticSceneScanKey key =
				(LayeredStaticSceneScanKey) other;
			return version == key.version
				&& objectViewDistance == key.objectViewDistance
				&& windowKey.equals(key.windowKey)
				&& playerLocation.equals(key.playerLocation);
		}

		@Override
		public int hashCode() {
			int result = windowKey.hashCode();
			result = 31 * result
				+ (int) (version ^ (version >>> 32));
			result = 31 * result + playerLocation.hashCode();
			result = 31 * result + objectViewDistance;
			return result;
		}
	}

	private static final class NativeLayeredSceneTerrain {
		private final Server server;
		private final NativeLayeredTerrainWireCache wireCache;
		private final NativeLayeredTerrainClientResidency residency;
		private final NativeLayeredWorldPackage terrainPackage;
		private final WorldLocation location;
		private final int currentChunkX;
		private final int currentChunkY;
		private NativeLayeredTerrainClientResidency.Transaction
			residencyTransaction;

		private NativeLayeredSceneTerrain(
			final Server server,
			final NativeLayeredTerrainWireCache wireCache,
			final NativeLayeredTerrainClientResidency residency,
			final NativeLayeredWorldPackage terrainPackage,
			final WorldLocation location,
			final int currentChunkX,
			final int currentChunkY) {
			this.server = Objects.requireNonNull(server, "server");
			this.wireCache = Objects.requireNonNull(wireCache, "wireCache");
			this.residency = residency;
			this.terrainPackage = Objects.requireNonNull(
				terrainPackage, "terrainPackage");
			this.location = Objects.requireNonNull(location, "location");
			this.currentChunkX = currentChunkX;
			this.currentChunkY = currentChunkY;
		}

		private String scopeIdentity() {
			String identity=terrainPackage.getPackageId()
				+ "@" + terrainPackage.getPackageVersion()
				+ ":" + terrainPackage.getManifestSha256()
				+ ":" + location.getWorldSpace().getValue()
				+ ":" + location.getCoordinate().getLevel()
				+ ":center-" + currentChunkX + "," + currentChunkY
				+ ":chunk-" + NATIVE_LAYERED_WIRE_CHUNK_SIZE;
			return server.getConfig().WORLD_BUILDER_MODE
				?identity+":draft-"
					+server.getWorldEditorSessions()
						.nativeTerrainSceneRevision()
				:identity
					+(residency == null
						? ":snapshot-v5"
						: usesAtomicActivation()
							? ":atomic-resident-v8"
							: requiresReadiness()
								? ":ready-resident-v7"
							: ":resident-v6");
		}

		private int protocolVersion() {
			return residency == null
				? NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION
				: usesAtomicActivation()
					? ATOMIC_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION
					: requiresReadiness()
						? READY_RESIDENT_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION
					: RESIDENT_NATIVE_LAYERED_SCENE_CONTEXT_PROTOCOL_VERSION;
		}

		private boolean usesAtomicActivation() {
			return residency != null
				&& server.getConfig()
					.WANT_LAYERED_NATIVE_TERRAIN_ATOMIC_ACTIVATION
				&& server.getConfig().WANT_LAYERED_NATIVE_TERRAIN_PREDICTION
				&& server.getConfig().WANT_LAYERED_NATIVE_TERRAIN_READINESS
				&& server.getConfig().WANT_SYNC_SCENE_BASELINE;
		}

		private boolean requiresReadiness() {
			return residency != null
				&& server.getConfig()
					.WANT_LAYERED_NATIVE_TERRAIN_READINESS;
		}

		private boolean requiresBlockingReadiness() {
			/*
			 * Protocol-v8 context packets are installed synchronously by the
			 * client and are followed by an atomic Player/static-scene
			 * presentation barrier. Their readiness receipt remains useful
			 * for residency accounting, but delaying the already ordered
			 * Player/static packets until the next 640 ms server tick only
			 * adds visible latency. Protocol v7 retains the original blocking
			 * acknowledgement rollback.
			 */
			return requiresReadiness() && !usesAtomicActivation();
		}

		private void commitResidency() {
			if (residencyTransaction != null) {
				residencyTransaction.commit();
				residencyTransaction = null;
			}
		}

		private void populate(final LayeredSceneContextStruct context, boolean preparedSurface) {
			context.nativePackageId = terrainPackage.getPackageId();
			context.nativePackageVersion = terrainPackage.getPackageVersion();
			context.nativeManifestSha256 =
				terrainPackage.getManifestSha256();
			context.nativePresentationChunkSize =
				NATIVE_LAYERED_WIRE_CHUNK_SIZE;
			context.nativeCurrentChunkX = currentChunkX;
			context.nativeCurrentChunkY = currentChunkY;
			context.nativeChunkRadius = NATIVE_LAYERED_CHUNK_RADIUS;
			populateChunks(
				context.worldSpace,
				context.logicalLevel,
				context.nativePackageId,
				context.nativePackageVersion,
				context.nativeManifestSha256,
				context.nativePresentationChunkSize,
				context.nativeChunks, NATIVE_LAYERED_CHUNK_RADIUS, false, preparedSurface);
		}

		private void populate(final LayeredTerrainStageStruct stage) {
			populate(stage, NATIVE_LAYERED_CHUNK_RADIUS, false);
		}

		private void populate(
			final LayeredTerrainStageStruct stage,
			final int chunkRadius,
			final boolean structuralOnly) {
			if (chunkRadius < NATIVE_LAYERED_CHUNK_RADIUS
				|| chunkRadius > NATIVE_LAYERED_SURFACE_DRAW_SOURCE_RADIUS) {
				throw new IllegalArgumentException(
					"Unsupported native terrain stage radius");
			}
			stage.nativePackageId = terrainPackage.getPackageId();
			stage.nativePackageVersion = terrainPackage.getPackageVersion();
			stage.nativeManifestSha256 =
				terrainPackage.getManifestSha256();
			stage.nativePresentationChunkSize =
				NATIVE_LAYERED_WIRE_CHUNK_SIZE;
			stage.nativeCurrentChunkX = currentChunkX;
			stage.nativeCurrentChunkY = currentChunkY;
			stage.nativeChunkRadius = chunkRadius;
			populateChunks(
				stage.worldSpace,
				stage.logicalLevel,
				stage.nativePackageId,
				stage.nativePackageVersion,
				stage.nativeManifestSha256,
				stage.nativePresentationChunkSize,
				stage.nativeChunks,
				chunkRadius,
				structuralOnly, false);
		}

		private void populateChunks(
			final String worldSpace,
			final int logicalLevel,
			final String packageId,
			final String packageVersion,
			final String manifestSha256,
			final int presentationChunkSize,
			final List<LayeredSceneTerrainChunkStruct> chunks,
			final int chunkRadius,
			final boolean structuralOnly, final boolean preparedSurface) {
			if (residencyTransaction != null) {
				throw new IllegalStateException(
					"Native terrain residency receipt was populated twice");
			}
			if (residency != null) {
				residencyTransaction = residency.begin();
			}
			int availableSectors = 0;
			int payloadSectors = 0;
			int referencedSectors = 0;
			long rawBytes = 0L;
			long wireBytes = 0L;
			long cacheRequests = 0L;
			long cacheHits = 0L;
			long cacheMisses = 0L;
			long wireBuildNanos = 0L;
			for (int deltaX = -chunkRadius;
				deltaX <= chunkRadius;
				deltaX++) {
				for (int deltaY = -chunkRadius;
					deltaY <= chunkRadius;
					deltaY++) {
					final int chunkX = Math.addExact(currentChunkX, deltaX);
					final int chunkY = Math.addExact(currentChunkY, deltaY);
					final LayeredSceneTerrainChunkStruct output =
						new LayeredSceneTerrainChunkStruct();
					output.chunkX = chunkX;
					output.chunkY = chunkY;
					final boolean symmetricOuter = Math.max(Math.abs(deltaX), Math.abs(deltaY))
						>= NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS;
					final WorldMapSectorId sectorId=new WorldMapSectorId(
							location.getWorldSpace(),
							location.getCoordinate().getLevel(),
							chunkX,
							chunkY);
					final Optional<NativeLayeredTerrainSector> source =
						server.getConfig().WORLD_BUILDER_MODE
							?server.getWorldEditorSessions()
								.findNativeTerrainSector(
									terrainPackage,sectorId)
							:terrainPackage.findSector(sectorId);
					output.available =
						source.isPresent()
							&& (!structuralOnly || symmetricOuter);
					if (output.available) {
						availableSectors++;
						final NativeLayeredTerrainSector chunk = source.get();
						final boolean visualOnly =
							symmetricOuter && !structuralOnly;
						final boolean wide =
							NativeLayeredTerrainChunk.isWideEncoding(
								chunk.getSourceEncoding());
						final int fullTileBytes =
							NativeLayeredTerrainChunk.wireBytesForEncoding(
								chunk.getSourceEncoding());
						final int visualTileBytes = wide
							? NATIVE_LAYERED_WIDE_VISUAL_TILE_WIRE_BYTES
							: NATIVE_LAYERED_VISUAL_TILE_WIRE_BYTES;
						output.sourceSectorX =
							chunk.getIdentity().getSectorX();
						output.sourceSectorY =
							chunk.getIdentity().getSectorY();
						output.sourceEncoding = structuralOnly
							? wide
								? NATIVE_LAYERED_WIDE_STRUCTURAL_ENCODING
								: NATIVE_LAYERED_STRUCTURAL_ENCODING
							: visualOnly
								? wide
									? NATIVE_LAYERED_WIDE_VISUAL_ENCODING
									: NATIVE_LAYERED_VISUAL_ENCODING
								: chunk.getSourceEncoding();
						if(server.getConfig().WORLD_BUILDER_MODE){
							output.sourcePayloadSha256 =
								server.getWorldEditorSessions()
									.nativeTerrainSectorSha256(chunk);
						}else{
							output.sourcePayloadSha256=chunk.getSourceSha256();
						}
						output.payloadPresent =
							residencyTransaction == null
								|| residencyTransaction.requiresPayload(
									residentContentIdentity(
										packageId,
										packageVersion,
										manifestSha256,
										worldSpace,
										logicalLevel,
										presentationChunkSize,
										output));
						// The accepted visual input stage already delivered the exact raw inner sectors.
						// Keep the normal residency transaction so both peers promote them in the same order.
						if (preparedSurface && residencyTransaction != null) output.payloadPresent = false;
						if (output.payloadPresent) {
							payloadSectors++;
							final int expectedRawBytes =
								NativeLayeredTerrainSector.TILE_COUNT
									* (structuralOnly
										? NATIVE_LAYERED_STRUCTURAL_TILE_WIRE_BYTES
										: visualOnly
										? visualTileBytes
										: fullTileBytes);
							if(server.getConfig().WORLD_BUILDER_MODE){
								long buildStart = System.nanoTime();
								byte[] rawImage =
									server.getWorldEditorSessions()
										.copyNativeTerrainSectorWireBytes(chunk);
								output.tileBytes =
									compressNativeTerrain(
										structuralOnly
											? structuralTerrainWireBytes(
												rawImage, fullTileBytes, visualTileBytes)
											: visualOnly
											? visualTerrainWireBytes(
												rawImage, fullTileBytes, visualTileBytes)
											: rawImage);
								wireBuildNanos +=
									System.nanoTime() - buildStart;
							} else {
								NativeLayeredTerrainWireCache.Lookup lookup =
									wireCache.getOrCompress(
										terrainPackage.getPackageId()
											+ "@" + terrainPackage.getPackageVersion()
											+ ":" + terrainPackage.getManifestSha256()
											+ ":" + chunk.getIdentity()
											+ ":" + output.sourceEncoding,
										chunk.getSourceSha256()
											+ ":" + output.sourceEncoding,
										expectedRawBytes,
										() -> structuralOnly
											? structuralTerrainWireBytes(
												chunk.copyWireBytes(),
												fullTileBytes,
												visualTileBytes)
											: visualOnly
											? visualTerrainWireBytes(
												chunk.copyWireBytes(),
												fullTileBytes,
												visualTileBytes)
											: chunk.copyWireBytes());
								output.tileBytes = lookup.getCompressedBytes();
								cacheRequests++;
								if (lookup.isCacheHit()) {
									cacheHits++;
								} else {
									cacheMisses++;
								}
								wireBuildNanos += lookup.getBuildNanos();
							}
							rawBytes += expectedRawBytes;
							wireBytes += output.tileBytes.length;
						} else {
							referencedSectors++;
						}
					}
					chunks.add(output);
				}
			}
			server.addNativeTerrainTransferMetrics(
				1,
				chunks.size(),
				availableSectors,
				payloadSectors,
				referencedSectors,
				rawBytes,
				wireBytes,
				cacheRequests,
				cacheHits,
				cacheMisses,
				wireBuildNanos,
				wireCache.size());
		}

		private static String residentContentIdentity(
			final String packageId,
			final String packageVersion,
			final String manifestSha256,
			final String worldSpace,
			final int logicalLevel,
			final int presentationChunkSize,
			final LayeredSceneTerrainChunkStruct chunk) {
			return packageId
				+ "@" + packageVersion
				+ ":" + manifestSha256
				+ ":" + worldSpace
				+ ":" + logicalLevel
				+ ":" + presentationChunkSize
				+ ":" + chunk.chunkX + "," + chunk.chunkY
				+ ":" + chunk.sourceSectorX + "," + chunk.sourceSectorY
				+ ":" + chunk.sourceEncoding
				+ ":" + chunk.sourcePayloadSha256;
		}
	}

	private static byte[] visualTerrainWireBytes(
		final byte[] fullTerrainBytes,
		final int fullTileBytes,
		final int visualTileBytes) {
		final int expectedFullBytes =
			NativeLayeredTerrainSector.TILE_COUNT * fullTileBytes;
		if (fullTerrainBytes == null
			|| fullTerrainBytes.length != expectedFullBytes) {
			throw new IllegalArgumentException(
				"Full native terrain image is invalid");
		}
		final byte[] visual = new byte[
			NativeLayeredTerrainSector.TILE_COUNT
				* visualTileBytes];
		int source = 0;
		int target = 0;
		while (source < fullTerrainBytes.length) {
			System.arraycopy(
				fullTerrainBytes, source, visual, target, visualTileBytes);
			source += fullTileBytes;
			target += visualTileBytes;
		}
		return visual;
	}

	private static byte[] structuralTerrainWireBytes(
		final byte[] fullTerrainBytes,
		final int fullTileBytes,
		final int visualTileBytes) {
		final int expectedFullBytes =
			NativeLayeredTerrainSector.TILE_COUNT * fullTileBytes;
		if (fullTerrainBytes == null
			|| fullTerrainBytes.length != expectedFullBytes) {
			throw new IllegalArgumentException(
				"Full native terrain image is invalid");
		}
		final byte[] structural = new byte[
			NativeLayeredTerrainSector.TILE_COUNT
				* NATIVE_LAYERED_STRUCTURAL_TILE_WIRE_BYTES];
		int source = 0;
		int target = 0;
		while (source < fullTerrainBytes.length) {
			System.arraycopy(
				fullTerrainBytes,
				source + visualTileBytes,
				structural,
				target,
				NATIVE_LAYERED_STRUCTURAL_TILE_WIRE_BYTES);
			source += fullTileBytes;
			target += NATIVE_LAYERED_STRUCTURAL_TILE_WIRE_BYTES;
		}
		return structural;
	}

	private static byte[] compressNativeTerrain(final byte[] source) {
		final Deflater compressor = new Deflater(Deflater.BEST_SPEED);
		try {
			compressor.setInput(source);
			compressor.finish();
			final byte[] buffer = new byte[source.length + 128];
			final int length = compressor.deflate(buffer);
			if (!compressor.finished() || length <= 0
				|| length > 0xFFFF) {
				throw new IllegalStateException(
					"Native terrain sector compression exceeded one packet field");
			}
			return Arrays.copyOf(buffer, length);
		} finally {
			compressor.end();
		}
	}

	/** Matches the identity boundary in LayeredSceneContextState, excluding chunk centers. */
	private static final class LayeredActorSceneScope {
		private final String worldSpace;
		private final int level;
		private final String projectionId;
		private final String packageId;
		private final String packageVersion;
		private final String manifestSha256;

		private LayeredActorSceneScope(final LayeredSceneContextStruct context) {
			worldSpace = context.worldSpace;
			level = context.logicalLevel;
			projectionId = context.projectionId;
			packageId = context.nativePackageId;
			packageVersion = context.nativePackageVersion;
			manifestSha256 = context.nativeManifestSha256;
		}

		@Override
		public boolean equals(final Object other) {
			if (!(other instanceof LayeredActorSceneScope)) {
				return false;
			}
			final LayeredActorSceneScope scope = (LayeredActorSceneScope)other;
			return level == scope.level
				&& Objects.equals(worldSpace, scope.worldSpace)
				&& Objects.equals(projectionId, scope.projectionId)
				&& Objects.equals(packageId, scope.packageId)
				&& Objects.equals(packageVersion, scope.packageVersion)
				&& Objects.equals(manifestSha256, scope.manifestSha256);
		}

		@Override
		public int hashCode() {
			return Objects.hash(worldSpace, level, projectionId,
				packageId, packageVersion, manifestSha256);
		}
	}

	private static final class LayeredProtocolSceneScope {
		private final String worldSpace;
		private final int level;
		private final String projectionId;
		private final String nativeTerrainScopeIdentity;

		private LayeredProtocolSceneScope(
			final String worldSpace,
			final int level,
			final String projectionId,
			final String nativeTerrainScopeIdentity) {
			this.worldSpace = worldSpace;
			this.level = level;
			this.projectionId = projectionId;
			this.nativeTerrainScopeIdentity = nativeTerrainScopeIdentity;
		}

		private static LayeredProtocolSceneScope from(
			final WorldLocation location,
			final String projectionId,
			final String nativeTerrainScopeIdentity) {
			return new LayeredProtocolSceneScope(
				location.getWorldSpace().getValue(),
				location.getCoordinate().getLevel(),
				projectionId,
				nativeTerrainScopeIdentity);
		}

		@Override
		public boolean equals(final Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof LayeredProtocolSceneScope)) {
				return false;
			}
			final LayeredProtocolSceneScope scope =
				(LayeredProtocolSceneScope) other;
			return level == scope.level
				&& worldSpace.equals(scope.worldSpace)
				&& projectionId.equals(scope.projectionId)
				&& nativeTerrainScopeIdentity.equals(
					scope.nativeTerrainScopeIdentity);
		}

		@Override
		public int hashCode() {
			int result = 31 * worldSpace.hashCode() + level;
			result = 31 * result + projectionId.hashCode();
			return 31 * result + nativeTerrainScopeIdentity.hashCode();
		}
	}

	private void sendWorldTimeIfNeeded(final Player player) {
		if (!player.isUsingCustomClient()) {
			return;
		}
		final long now = System.currentTimeMillis();
		final long lastSyncMillis = player.getAttribute(WORLD_TIME_LAST_SYNC_MILLIS_ATTRIBUTE, 0L);
		final long syncIntervalMillis = getServer().getWorldDayNightClock().shouldSyncFrequently()
			? WORLD_TIME_FAST_SYNC_INTERVAL_MILLIS
			: WORLD_TIME_SYNC_INTERVAL_MILLIS;
		if (lastSyncMillis > 0L && now - lastSyncMillis < syncIntervalMillis) {
			return;
		}
		ActionSender.sendWorldTime(player);
		player.setAttribute(WORLD_TIME_LAST_SYNC_MILLIS_ATTRIBUTE, now);
	}

	private void recordUpdatePlayers(final Runnable update) {
		getServer().incrementLastUpdatePlayersDuration(getServer().bench(update));
	}

	private void recordUpdatePlayerAppearances(final Runnable update) {
		getServer().incrementLastUpdatePlayerAppearancesDuration(getServer().bench(update));
	}

	private void recordUpdateNpcs(final Runnable update) {
		getServer().incrementLastUpdateNpcsDuration(getServer().bench(update));
	}

	private void recordUpdateNpcAppearances(final Runnable update) {
		getServer().incrementLastUpdateNpcAppearancesDuration(getServer().bench(update));
	}

	private void recordUpdateGameObjects(final Runnable update) {
		getServer().incrementLastUpdateGameObjectsDuration(getServer().bench(update));
	}

	private void recordUpdateWallObjects(final Runnable update) {
		getServer().incrementLastUpdateWallObjectsDuration(getServer().bench(update));
	}

	private void recordUpdateGroundItems(final Runnable update) {
		getServer().incrementLastUpdateGroundItemsDuration(getServer().bench(update));
	}

	private void recordUpdateTimeouts(final Runnable update) {
		getServer().incrementLastUpdateTimeoutsDuration(getServer().bench(update));
	}

	private void recordUpdateAppearanceKeepalive(final Runnable update) {
		getServer().incrementLastUpdateAppearanceKeepaliveDuration(getServer().bench(update));
	}

	/**
	 * Checks if the player has moved within the last X minutes
	 */
	protected void updateTimeouts(final Player player) {
		final long curTime = System.currentTimeMillis();
		final int timeoutLimit = getServer().getConfig().IDLE_TIMER; // 5 minute idle log out
		final int autoSave = getServer().getConfig().AUTO_SAVE; // 30 second autosave by default
		final int timedEvents = getServer().getConfig().TIMED_EVENT_INTERVAL;
		if (player.isRemoved() || player.getAttribute("dummyplayer", false)) {
			return;
		}
		if (curTime - player.getLastSaveTime() >= (autoSave) && player.loggedIn()) {
			player.timeIncrementActivity();
			player.save();
			player.setLastSaveTime(curTime);
		}

		if (player.getConfig().WANT_CUSTOM_QUESTS && curTime - player.getLastTimedEvent() >= timedEvents && player.loggedIn()) {
			player.getWorld().getServer().getPluginHandler().handlePlugin(TimedEventTrigger.class, player, new Object[]{player});
			player.setLastTimedEvent(curTime);
		}

		if (curTime - player.getLastClientActivity() >= 30000) {
			player.unregister(UnregisterForcefulness.WAIT_UNTIL_COMBAT_ENDS, "Client activity time-out");
		}

		if (player.warnedToMove()) {
			if (curTime - player.getLastMoved() >= (timeoutLimit + 60000) &&
				player.loggedIn() &&
				!player.hasElevatedPriveledges() &&
				!(player.inCombat() && player.getDuel().isDuelActive())) {
				player.unregister(UnregisterForcefulness.FORCED, "Movement time-out");
			} else if (player.hasMoved()) {
				player.setWarnedToMove(false);
			}
		} else if (timeoutLimit > 0 && !player.isMod() &&
				(curTime - player.getLastMoved()) >= timeoutLimit) {
			if (player.isSleeping()) {
				player.setSleeping(false);
				ActionSender.sendWakeUp(player, false, false);
			}
			player.message("@cya@You have been standing here for " + (timeoutLimit / 60000)
				+ " mins! Please move to a new area");
			player.setWarnedToMove(true);
		}
	}

	public boolean sendMovementUpdatePacket(final Player player, final List<Player> movedPlayers, final List<Npc> movedNpcs) {
		boolean ordinary = sendSameFloorMovement(player, movedPlayers, movedNpcs);
		return (LOWER_PILOT && sendLowerSteps(player, movedPlayers, movedNpcs)) || ordinary;
	}

	private boolean sendSameFloorMovement(final Player player, final List<Player> movedPlayers, final List<Npc> movedNpcs) {
		if (!player.isUsingCustomClient() || usesIndependentMovement(player)) {
			return false;
		}
		if (!hasEstablishedLayeredSceneContext(player)) {
			return false;
		}
		updateCustomMovementClientRegion(player);

		MovementUpdateStruct struct = new MovementUpdateStruct();
		struct.localX = player.getX();
		struct.localY = player.getY();
		struct.localSprite = player.getSprite();

		for (final Player movedPlayer : movedPlayers) {
			if (struct.players.size() >= CUSTOM_MOVEMENT_UPDATE_LIMIT) {
				break;
			}
			if (movedPlayer.equals(player) || !player.getLocalPlayers().contains(movedPlayer)) {
				continue;
			}
			if (!isWithinMobPacketRange(player, movedPlayer)) {
				continue;
			}
			ActionSender.sendPlayerMovementRate(player,movedPlayer);
            struct.players.add(new MovementUpdateStruct.MobMovement(
				movedPlayer.getIndex(), movedPlayer.getX(), movedPlayer.getY(), movedPlayer.getSprite()));
		}

		for (final Npc movedNpc : movedNpcs) {
			if (struct.npcs.size() >= CUSTOM_MOVEMENT_UPDATE_LIMIT) {
				break;
			}
			if (!player.getLocalNpcs().contains(movedNpc)) {
				continue;
			}
			if (!isWithinMobPacketRange(player, movedNpc)) {
				continue;
			}
			struct.npcs.add(new MovementUpdateStruct.MobMovement(
				movedNpc.getIndex(), movedNpc.getX(), movedNpc.getY(), movedNpc.getSprite()));
		}

		if (!movedPlayers.contains(player) && struct.players.isEmpty() && struct.npcs.isEmpty()) {
			return false;
		}

		ActionSender.sendPlayerMovementRate(player,player);
        tryFinalizeAndSendPacket(OpcodeOut.SEND_MOVEMENT_UPDATE, struct, player);
		return true;
	}

	public boolean sendMovementSnapshotPacket(final Player player, final List<Player> movedPlayers, final List<Npc> movedNpcs) {
		if (!player.isUsingCustomClient() || !getServer().getConfig().WANT_SYNC_MOVEMENT_SNAPSHOT) {
			return false;
		}
		final boolean independent = usesIndependentMovement(player);
		final TravelBaseline travel = independent ? player.getAttribute(TRAVEL_BASELINE_ATTRIBUTE, null) : null;
		if (independent ? travel == null || travel.relocation != player.getMovementRelocation()
			: !hasEstablishedLayeredSceneContext(player)) {
			return false;
		}
		updateCustomMovementClientRegion(player);

		MovementSnapshotStruct struct = new MovementSnapshotStruct();
		final boolean layeredProtocol =
			getServer().getConfig().WANT_LAYERED_PROTOCOL_CLIENT_AUTHORITY;
		struct.protocolVersion = independent ? MovementSnapshotStruct.INDEPENDENT_TRAVEL_VERSION : layeredProtocol
			? LAYERED_MOVEMENT_SNAPSHOT_PROTOCOL_VERSION
			: MOVEMENT_SNAPSHOT_PROTOCOL_VERSION;
		struct.locationContextSequence = independent ? travel.anchorContext : layeredProtocol
			? requireLayeredSceneContextSequence(player)
			: 0;
		struct.travelGeneration = independent ? travel.generation : 0;
		struct.serverTick = (int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		struct.sequence = ++movementSnapshotSequence;
		struct.localX = player.getX();
		struct.localY = player.getY();
		struct.localSprite = player.getSprite();

		for (final Player movedPlayer : movedPlayers) {
			if (struct.players.size() >= CUSTOM_MOVEMENT_UPDATE_LIMIT) {
				break;
			}
			if (movedPlayer.equals(player) || !player.getLocalPlayers().contains(movedPlayer)) {
				continue;
			}
			if (!isWithinMobPacketRange(player, movedPlayer)) {
				continue;
			}
			ActionSender.sendPlayerMovementRate(player,movedPlayer);
            struct.players.add(new MovementSnapshotStruct.MobMovement(
				movedPlayer.getIndex(), movedPlayer.getX(), movedPlayer.getY(), movedPlayer.getSprite()));
		}

		for (final Npc movedNpc : movedNpcs) {
			if (struct.npcs.size() >= CUSTOM_MOVEMENT_UPDATE_LIMIT) {
				break;
			}
			if (!player.getLocalNpcs().contains(movedNpc)) {
				continue;
			}
			if (!isWithinMobPacketRange(player, movedNpc)) {
				continue;
			}
			struct.npcs.add(new MovementSnapshotStruct.MobMovement(
				movedNpc.getIndex(), movedNpc.getX(), movedNpc.getY(), movedNpc.getSprite()));
		}

		if (!movedPlayers.contains(player) && struct.players.isEmpty() && struct.npcs.isEmpty()) {
			return false;
		}

		ActionSender.sendPlayerMovementRate(player,player);
        tryFinalizeAndSendPacket(OpcodeOut.SEND_MOVEMENT_SNAPSHOT, struct, player);
		getServer().addMovementSnapshotMetrics(
			1 + struct.players.size() + struct.npcs.size(),
			MOVEMENT_SNAPSHOT_FIXED_PAYLOAD_BYTES
				+ (layeredProtocol ? LAYERED_CONTEXT_SEQUENCE_BYTES : 0)
				+ (independent ? Integer.BYTES + 1 : 0)
				+ ((struct.players.size() + struct.npcs.size()) * MOVEMENT_SNAPSHOT_MOB_RECORD_BYTES));
		return true;
	}

	private boolean usesIndependentMovement(final Player player) {
		return (PERSISTENT_MOVEMENT_PREVIEW || usesWorldStreaming(player))
			&& getServer().getConfig().WANT_SYNC_MOVEMENT_SNAPSHOT
			&& getServer().getConfig().WANT_LAYERED_PROTOCOL_CLIENT_AUTHORITY
			&& player.isUsingCustomClient()
			&& usesCoveredWalkingPreview(player);
	}

	/** Establish a stream only after the corresponding normal actor baseline was sent. */
	private void publishTravelBaseline(final Player player) {
		if (!usesIndependentMovement(player)) return;
		final int relocation = player.getMovementRelocation();
		final TravelBaseline previous = player.getAttribute(TRAVEL_BASELINE_ATTRIBUTE, null);
		if (previous != null && previous.relocation == relocation) return;
		final int generation = Math.addExact(player.getAttribute(TRAVEL_GENERATION_ATTRIBUTE, 0), 1);
		final int anchor = requireLayeredSceneContextSequence(player);
		// Queue an initial receipt with the baseline so an idle player can cross a
		// terrain revision before the first fast movement tick of this lifetime.
		MovementSnapshotStruct start = new MovementSnapshotStruct();
		start.protocolVersion = MovementSnapshotStruct.INDEPENDENT_TRAVEL_VERSION;
		start.locationContextSequence = anchor;
		start.travelGeneration = generation;
		start.opensTravel = true;
		start.serverTick = (int)(getServer().getCurrentTick() & 0x7FFFFFFF);
		start.sequence = ++movementSnapshotSequence;
		start.localX = player.getX();
		start.localY = player.getY();
		start.localSprite = player.getSprite();
		if (!tryFinalizeAndSendPacketChecked(OpcodeOut.SEND_MOVEMENT_SNAPSHOT, start, player)) return;
		player.setAttribute(TRAVEL_GENERATION_ATTRIBUTE, generation);
		player.setAttribute(TRAVEL_BASELINE_ATTRIBUTE, new TravelBaseline(generation, anchor, relocation));
	}

	private static final class TravelBaseline {
		private final int generation;
		private final int anchorContext;
		private final int relocation;

		private TravelBaseline(int generation, int anchorContext, int relocation) {
			this.generation = generation;
			this.anchorContext = anchorContext;
			this.relocation = relocation;
		}
	}

	private static boolean isWithinClientLocalTileWindow(final Player viewer, final int worldX, final int worldY) {
		if (!viewer.isUsingCustomClient()) {
			return true;
		}
		final int baseX = currentClientLocalBaseX(viewer);
		final int baseY = currentClientLocalBaseY(viewer);
		return worldX >= baseX
			&& worldY >= baseY
			&& worldX < baseX + CLIENT_LOCAL_TILE_COUNT
			&& worldY < baseY + CLIENT_LOCAL_TILE_COUNT;
	}

	/**
	 * Exact packet/render ownership for one mob in the custom client's active
	 * three-by-three sector square. Legacy clients retain their circular
	 * distance contract.
	 */
	private static boolean isWithinMobPacketRange(
		final Player viewer,
		final Entity candidate) {
		if (candidate == null || !candidate.sharesSpatialDomain(viewer)) {
			return false;
		}
		if (viewer.isUsingCustomClient()) {
			return isWithinClientLocalTileWindow(
				viewer, candidate.getX(), candidate.getY());
		}
		return candidate instanceof Mob
			&& ((Mob) candidate).withinAuthenticRangeAdditionally(viewer)
			&& viewer.withinRange(candidate);
	}

	/**
	 * Static entities and ground items inside the exact active square retain
	 * gameplay authority. The surrounding resident ring is presentation-only.
	 */
	private static boolean isWithinAuthoritativeSceneWindow(
		final Player viewer,
		final Entity candidate) {
		if (candidate == null || !candidate.sharesSpatialDomain(viewer)) {
			return false;
		}
		return viewer.isUsingCustomClient()
			? isWithinClientLocalTileWindow(
				viewer, candidate.getX(), candidate.getY())
			: viewer.withinObjectGridRange(candidate);
	}

	private static void updateCustomMovementClientRegion(final Player viewer) {
		if (!viewer.isUsingCustomClient()) {
			return;
		}
		if (usesCenteredClientSceneWindow(viewer)) {
			/*
			 * A native 3x3 scene owns the storage sector containing the
			 * player plus one complete sector on every side. The old rounded
			 * midpoint and +/-32 reload band belonged to the 2x2/96-tile
			 * client scene; retaining it after the 144-tile expansion left
			 * the player in the trailing sector and exposed a nearby strip
			 * where roaming NPCs could fall into presentation-only space.
			 */
			updateCenteredClientSceneWindow(viewer);
			return;
		}
		Integer midpointX = viewer.getAttribute(CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE, null);
		Integer midpointY = viewer.getAttribute(CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE, null);
		if (midpointX == null || midpointY == null) {
			final Point midpointRegion = viewer.getAttribute("midpointRegion", null);
			if (midpointRegion != null) {
				midpointX = midpointRegion.getX();
				midpointY = midpointRegion.getY();
			} else {
				midpointX = clientLocalMidpointForTile(viewer.getX(), CLIENT_LOCAL_PLANE_WIDTH);
				midpointY = clientLocalMidpointForTile(viewer.getY(), CLIENT_LOCAL_PLANE_HEIGHT);
			}
		}
		// A teleport forces the client to recenter even when its destination
		// remains inside the ordinary walking reload radius. Recenter the
		// server mirror in the same tick so terrain receipts and movement
		// coordinates describe the client's newly active section window.
		if (viewer.isTeleporting()) {
			midpointX = clientLocalMidpointForTile(
				viewer.getX(), CLIENT_LOCAL_PLANE_WIDTH);
			midpointY = clientLocalMidpointForTile(
				viewer.getY(), CLIENT_LOCAL_PLANE_HEIGHT);
		} else if (viewer.getX() <= midpointX - CLIENT_LOCAL_REGION_RELOAD_RADIUS
			|| viewer.getX() >= midpointX + CLIENT_LOCAL_REGION_RELOAD_RADIUS
			|| viewer.getY() <= midpointY - CLIENT_LOCAL_REGION_RELOAD_RADIUS
			|| viewer.getY() >= midpointY + CLIENT_LOCAL_REGION_RELOAD_RADIUS) {
			midpointX = clientLocalMidpointForTile(viewer.getX(), CLIENT_LOCAL_PLANE_WIDTH);
			midpointY = clientLocalMidpointForTile(viewer.getY(), CLIENT_LOCAL_PLANE_HEIGHT);
		}
		viewer.setAttribute(CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE, midpointX);
		viewer.setAttribute(CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE, midpointY);
	}

	private static void updateCenteredClientSceneWindow(final Player viewer) {
		viewer.setAttribute(CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE,
			clientLocalCenteredSectionAnchorForTile(viewer.getX(), CLIENT_LOCAL_PLANE_WIDTH));
		viewer.setAttribute(CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE,
			clientLocalCenteredSectionAnchorForTile(viewer.getY(), CLIENT_LOCAL_PLANE_HEIGHT));
	}

	private static int currentClientLocalBaseX(final Player viewer) {
		return currentClientLocalMidpoint(viewer, CUSTOM_MOVEMENT_CLIENT_MID_X_ATTRIBUTE, CLIENT_LOCAL_PLANE_WIDTH)
			- (CLIENT_LOCAL_ACTIVE_SECTION_ORIGIN_OFFSET * CLIENT_LOCAL_SECTION_SIZE);
	}

	private static int currentClientLocalBaseY(final Player viewer) {
		return currentClientLocalMidpoint(viewer, CUSTOM_MOVEMENT_CLIENT_MID_Y_ATTRIBUTE, CLIENT_LOCAL_PLANE_HEIGHT)
			- (CLIENT_LOCAL_ACTIVE_SECTION_ORIGIN_OFFSET * CLIENT_LOCAL_SECTION_SIZE);
	}

	private static int currentClientLocalMidpoint(
		final Player viewer,
		final String attribute,
		final int planeOffset
	) {
		if (usesCenteredClientSceneWindow(viewer)) {
			if (usesCoveredWalkingPreview(viewer) && !viewer.isTeleporting()) {
				final InstalledSurfaceCoverage installed = viewer.getAttribute(INSTALLED_SURFACE_COVERAGE_ATTRIBUTE, null);
				if (installed != null) {
					return planeOffset == CLIENT_LOCAL_PLANE_WIDTH ? installed.centerX() : installed.centerY();
				}
			}
			return clientLocalCenteredSectionAnchorForTile(
				planeOffset == CLIENT_LOCAL_PLANE_WIDTH
					? viewer.getX()
					: viewer.getY(),
				planeOffset);
		}
		final Integer midpoint = viewer.getAttribute(attribute, null);
		if (midpoint != null) {
			return midpoint;
		}
		updateCustomMovementClientRegion(viewer);
		final Integer updatedMidpoint = viewer.getAttribute(attribute, null);
		return updatedMidpoint == null
			? clientLocalMidpointForTile(planeOffset == CLIENT_LOCAL_PLANE_WIDTH ? viewer.getX() : viewer.getY(), planeOffset)
			: updatedMidpoint;
	}

	private static int clientLocalMidpointForTile(final int worldTile, final int planeOffset) {
		final int section = (worldTile + planeOffset + (CLIENT_LOCAL_SECTION_SIZE / 2))
			/ CLIENT_LOCAL_SECTION_SIZE;
		return (section * CLIENT_LOCAL_SECTION_SIZE) - planeOffset;
	}

	private static int clientLocalCenteredSectionAnchorForTile(
		final int worldTile,
		final int planeOffset) {
		final int projectedTile = Math.addExact(worldTile, planeOffset);
		final int section = Math.floorDiv(
			projectedTile, CLIENT_LOCAL_SECTION_SIZE);
		return Math.subtractExact(
			Math.multiplyExact(section, CLIENT_LOCAL_SECTION_SIZE),
			planeOffset);
	}

	private static boolean usesCenteredClientSceneWindow(
		final Player viewer) {
		return viewer.isUsingCustomClient()
			&& viewer.getConfig().WANT_LAYERED_NATIVE_TERRAIN_PACKAGE
			&& viewer.getWorld().getRegionManager()
				.hasNativeLayeredTerrain(viewer.getWorldLocation());
	}

	// This first milestone isolates walking within installed surface coverage.
	// A transition at the outer margin still uses the current scene protocol.
	private static boolean usesCoveredWalkingPreview(final Player viewer) {
		return (usesWorldStreaming(viewer) || COVERED_WALKING_PREVIEW
			&& "127.0.0.1".equals(viewer.getConfig().SERVER_BIND_ADDRESS))
			&& !viewer.getConfig().WORLD_BUILDER_MODE
			&& viewer.getWorldLocation().getCoordinate().getLevel() == 0
			&& "global".equals(viewer.getWorldLocation().getWorldSpace().getValue());
	}

	private static boolean usesWorldStreaming(Player player) {
		io.netty.channel.Channel channel = player.getChannel();
		if (channel == null || !player.isUsingCustomClient()) return false;
		com.openrsc.server.net.ConnectionAttachment connection =
			channel.attr(com.openrsc.server.net.RSCConnectionHandler.attachment).get();
		return connection != null && (connection.browserWorldStreaming.get() || connection.desktopWorldStreaming.get());
	}

	private static boolean usesSurfaceSceneryDraw(Player player) {
		return (SURFACE_SCENERY_DRAW || usesWorldStreaming(player)) && usesCoveredWalkingPreview(player);
	}

	private static boolean usesLiveSurfaceHandoff(Player player) {
		return (LIVE_SURFACE_HANDOFF || usesWorldStreaming(player)) && usesCoveredWalkingPreview(player);
	}

	private static int surfaceDrawSourceRadius(Player player) {
		return (EXPANDED_SURFACE_DRAW_BORDER || usesWorldStreaming(player)) && usesCoveredWalkingPreview(player)
			? NATIVE_LAYERED_SURFACE_DRAW_SOURCE_RADIUS : NATIVE_LAYERED_SYMMETRIC_RESIDENCY_RADIUS;
	}

	static boolean canRetainCoveredWalkingCenter(
		final int x, final int y, final int centerX, final int centerY) {
		final long offsetX = (long) x - centerX;
		final long offsetY = (long) y - centerY;
		final int limit = CLIENT_LOCAL_SECTION_SIZE + COVERED_WALKING_MARGIN_TILES;
		return offsetX >= -COVERED_WALKING_MARGIN_TILES && offsetX < limit
			&& offsetY >= -COVERED_WALKING_MARGIN_TILES && offsetY < limit;
	}

	private int safeNPCIndex(final Player player, final int npcIndex) {
		if (!player.isUsingCustomClient()) {
			if (npcIndex < 0 || npcIndex >= com.openrsc.server.net.rsc.NpcCapacityContract.supportedCapacity(player.getClientVersion())) {
                throw new IllegalStateException("NPC index is incompatible with classic client: " + npcIndex);
            }
            return npcIndex;
		}
		return npcIndex;
	}

	private static Map.Entry<Integer, Integer> bit(final int value, final int bits) {
		return new MobsUpdateStruct.BitUpdate(value, bits);
	}

	private static int mobCoordOffset(final int coord, final int referenceCoord) {
		int offset = coord - referenceCoord;
		if (offset < 0) {
			offset += 1 << CUSTOM_MOB_COORD_OFFSET_BITS;
		}
		return offset;
	}

	private static int npcDistanceToPlayer(final Player player, final Npc npc) {
		return Math.abs(npc.getX() - player.getX()) + Math.abs(npc.getY() - player.getY());
	}

	private static int npcPriorityRank(final Player player,
			final Mob playerOpponent, final Npc npc) {
		final Mob npcOpponent = npc.getOpponent();
		if (npc.equals(playerOpponent) || player.equals(npcOpponent)) {
			return 0;
		}
		if (npc.getSprite() >= 8 && npc.getSprite() <= 15
				&& npcOpponent != null) {
			return 1;
		}
		return 2;
	}

	private static boolean canSendNpcToPlayer(final Player player, final Npc npc) {
		return npcAppearanceVisible(player, npc) && isWithinMobPacketRange(player, npc);
	}

	private static boolean npcAppearanceVisible(final Player player, final Npc npc) {
		if (npc.isInvisibleTo(player)) {
			return false;
		}
		if (npc.getID() == NpcId.NED_BOAT.id() && !player.getCache().hasKey("ned_hired")) {
			return false;
		}
		return !npc.isRemoved()
			&& !npc.isRespawning();
	}

	private static List<Npc> prioritizeVisibleNpcs(final Player player, final Collection<Npc> visibleNpcs) {
		final int localNpcLimit = localNpcLimit(player);
		final HashSet<Npc> existingLocalNpcs = new HashSet<>(player.getLocalNpcs());
		final Mob playerOpponent = player.getOpponent();
		final ArrayList<Npc> directCombat = new ArrayList<>(visibleNpcs.size());
		final ArrayList<Npc> otherCombat = new ArrayList<>();
		final ArrayList<Npc> nonCombat = new ArrayList<>();
		for (final Npc npc : visibleNpcs) {
			if (!canSendNpcToPlayer(player, npc)) {
				continue;
			}
			switch (npcPriorityRank(player, playerOpponent, npc)) {
				case 0:
					directCombat.add(npc);
					break;
				case 1:
					otherCombat.add(npc);
					break;
				default:
					nonCombat.add(npc);
					break;
			}
		}
		final Comparator<Npc> withinPriority = (left, right) -> {
			int comparison;
			comparison = Integer.compare(npcDistanceToPlayer(player, left), npcDistanceToPlayer(player, right));
			if (comparison != 0) {
				return comparison;
			}
			comparison = Boolean.compare(!existingLocalNpcs.contains(left), !existingLocalNpcs.contains(right));
			if (comparison != 0) {
				return comparison;
			}
			return Integer.compare(left.getIndex(), right.getIndex());
		};
		directCombat.sort(withinPriority);
		otherCombat.sort(withinPriority);
		nonCombat.sort(withinPriority);
		directCombat.addAll(otherCombat);
		directCombat.addAll(nonCombat);
		final List<Npc> prioritizedNpcs = directCombat;
		if (prioritizedNpcs.size() > localNpcLimit) {
			return prioritizedNpcs.subList(0, localNpcLimit);
		}
		return prioritizedNpcs;
	}

	private static int localMobLimit(final Player player) {
		return player.isUsingCustomClient() ? CUSTOM_LOCAL_MOB_LIMIT : AUTHENTIC_LOCAL_MOB_LIMIT;
	}

    private static int localNpcLimit(final Player player) {
        return Math.min(localMobLimit(player), com.openrsc.server.net.rsc.NpcCapacityContract.VISIBLE_NPC_LIMIT);
    }

	private static int localMobCountBits(final Player player) {
		return player.isUsingCustomClient() ? CUSTOM_LOCAL_MOB_COUNT_BITS : AUTHENTIC_LOCAL_MOB_COUNT_BITS;
	}

	protected void updateNpcs(final Player playerToUpdate, final Collection<Npc> visibleNpcs) {
		MobsUpdateStruct struct = new MobsUpdateStruct();
		ClearMobsStruct clearStruct = new ClearMobsStruct();
		boolean isRetroClient = playerToUpdate.isUsing38CompatibleClient() || playerToUpdate.isUsing39CompatibleClient();
		if (isRetroClient) {
			// TODO: check impl
			List<Object> mobsUpdate = new ArrayList<>();
			List<Integer> clearIdx = new ArrayList<>();

			for (final Iterator<Npc> it$ = playerToUpdate.getLocalNpcs().iterator(); it$.hasNext(); ) {
				Npc localNpc = it$.next();

				if (!localNpc.withinAuthenticRangeAdditionally(playerToUpdate) || !playerToUpdate.withinRange(localNpc) || localNpc.isRemoved() || localNpc.isRespawning() || localNpc.isTeleporting() || localNpc.inCombat()) {
					if (!localNpc.inCombat() || localNpc.getOpponent() != playerToUpdate) {
						// TODO: check if more conditions need to be added from outer if
						clearIdx.add(localNpc.getIndex());
					}
					it$.remove();
				} else {
					final byte[] offsets = DataConversions.getMobPositionOffsets(localNpc.getLocation(), playerToUpdate.getLocation());

					int X = offsets[0];
					int Y = offsets[1];
					int packed = (localNpc.getIndex() << 6) | ((X & 0x1F) << 1) | ((Y & 0x1F) >> 4);
					mobsUpdate.add((short) packed);
					int packed2 = ((Y & 0xF) << 4) | (localNpc.getSprite() & 0xF);
					mobsUpdate.add((byte) packed2);
					mobsUpdate.add((byte) localNpc.getID());
				}
			}
			clearStruct.indices = clearIdx;
			for (final Npc newNPC : visibleNpcs) {
				if (playerToUpdate.getLocalNpcs().contains(newNPC) || newNPC.isRemoved() || newNPC.isRespawning()
					|| newNPC.getID() == NpcId.NED_BOAT.id() && !playerToUpdate.getCache().hasKey("ned_hired")
					|| !newNPC.withinAuthenticRangeAdditionally(playerToUpdate) || !playerToUpdate.withinRange(newNPC) || (newNPC.isTeleporting() && !newNPC.inCombat())) {
					continue;
				} else if (playerToUpdate.getLocalNpcs().size() >= 255) {
					break;
				}
				final byte[] offsets = DataConversions.getMobPositionOffsets(newNPC.getLocation(), playerToUpdate.getLocation());

				int X = offsets[0];
				int Y = offsets[1];
				int packed = (newNPC.getIndex() << 6) | ((X & 0x1F) << 1) | ((Y & 0x1F) >> 4);
				mobsUpdate.add((short) packed);
				int packed2 = ((Y & 0xF) << 4) | (newNPC.getSprite() & 0xF);
				mobsUpdate.add((byte) packed2);
				mobsUpdate.add((byte) newNPC.getID());

				if (!playerToUpdate.getConfig().DISABLE_NPC_LOCATION_CACHE) {
					playerToUpdate.getLocalNpcs().add(newNPC);
				}
			}

			struct.mobsUpdate = mobsUpdate;
		} else {
			final int localNpcCount = playerToUpdate.getLocalNpcs().size();
			final int visibleNpcCount = visibleNpcs.size();
			final int localNpcLimit = localNpcLimit(playerToUpdate);
			List<Map.Entry<Integer, Integer>> mobsUpdate =
				new ArrayList<>(1 + (localNpcCount * 3) + (Math.min(localNpcLimit, visibleNpcCount) * 5));
			final boolean traceNpcPackets = playerToUpdate.getAttribute("debug_npc_trace", false);
			final int traceRadius = playerToUpdate.getAttribute("debug_npc_trace_radius", 12);
			final ArrayList<String> packetTraceSamples = traceNpcPackets ? new ArrayList<>(6) : null;
			int packetTraceMoveCount = 0;
			final int MOVEMENT_UPDATE = 0;
			final int UPDATE_NOT_REQUIRED = 0;
			final int UPDATE_REQUIRED = 1;
			final int NOT_MOVING = 1;
			final int REMOVE_NPC = 3;
			final boolean useCustomMovementStream = playerToUpdate.isUsingCustomClient()
				&& getServer().getConfig().WANT_CUSTOM_WALK_SPEED;
			final List<Npc> prioritizedVisibleNpcs = (useCustomMovementStream
                || playerToUpdate.isUsingCustomClient() && visibleNpcCount > localNpcLimit)
				? prioritizeVisibleNpcs(playerToUpdate, visibleNpcs)
				: null;
			final HashSet<Npc> prioritizedVisibleNpcSet = prioritizedVisibleNpcs == null
				? null
				: new HashSet<>(prioritizedVisibleNpcs);

			mobsUpdate.add(bit(playerToUpdate.getLocalNpcs().size(), localMobCountBits(playerToUpdate)));
			for (final Iterator<Npc> it$ = playerToUpdate.getLocalNpcs().iterator(); it$.hasNext(); ) {
				Npc localNpc = it$.next();
				final UpdateFlags updateFlags = localNpc.getUpdateFlags();
				final long deathVisualTick = localNpc.getAttribute(Npc.DEATH_VISUAL_TICK_ATTRIBUTE, -1L);
				final String deathVisualViewerKey = NPC_DEATH_VISUAL_SENT_TICK_PREFIX + playerToUpdate.getIndex();
				final long deathVisualSentTick = localNpc.getAttribute(deathVisualViewerKey, Long.MIN_VALUE);
				final boolean hasPendingDeathVisual = playerToUpdate.isUsingCustomClient()
					&& (localNpc.isRemoved() || localNpc.isRespawning())
					&& isWithinMobPacketRange(playerToUpdate, localNpc)
					&& deathVisualTick >= 0
					&& deathVisualSentTick != deathVisualTick
					&& (updateFlags.hasCombatEffect() || updateFlags.hasHitSplats() || updateFlags.hasTakenDamage());
				final boolean spriteNeedsFullRefresh = useCustomMovementStream
					&& localNpc.spriteChanged()
					&& localNpc.getSprite() >= 12;
				final boolean evictForNpcPriority = prioritizedVisibleNpcSet != null
					&& !hasPendingDeathVisual
					&& !prioritizedVisibleNpcSet.contains(localNpc);
				if (hasPendingDeathVisual) {
					localNpc.setAttribute(deathVisualViewerKey, deathVisualTick);
				}

				if (localNpc.isInvisibleTo(playerToUpdate)) {
					it$.remove();
					mobsUpdate.add(bit(UPDATE_REQUIRED, 1));
					mobsUpdate.add(bit(NOT_MOVING, 1));
					mobsUpdate.add(bit(REMOVE_NPC, 2));
					continue;
				}

				if (!isWithinMobPacketRange(playerToUpdate, localNpc) || // remove because it left the exact client scene
					(localNpc.isRemoved() && !hasPendingDeathVisual) || // remove because they are removed
					localNpc.isTeleporting() || // if they've teleported, then they may have moved more than one square, and thus require a full coordinate refresh
					(localNpc.inCombat() && !hasPendingDeathVisual && !useCustomMovementStream) || // remove because when FIRST entering combat, they may have advanced towards the player, then their sprite is incompatible with a movement update (no direction, and > 7) TODO: should be inCombatChanged(), since it's only necessary on the first round of combat.
					spriteNeedsFullRefresh || // remove/re-add because the legacy no-move update reserves high two-bit value 3 as remove, colliding with sprites 12-15.
					evictForNpcPriority || // remove lower-priority locals so nearby/combat NPCs fit in the 8-bit local NPC cache.
					(localNpc.isRespawning() && !hasPendingDeathVisual) // removed because they have not yet respawned; may not be necessary, but there's no scenario where this is true & they shouldn't be removed.
					) {
					it$.remove(); // removes NPC from player's localNpcs list
					mobsUpdate.add(bit(UPDATE_REQUIRED, 1));
					mobsUpdate.add(bit(NOT_MOVING, 1));
					mobsUpdate.add(bit(REMOVE_NPC, 2));
				} else {
					if (hasPendingDeathVisual) {
						// Npc.remove() resets the server sprite to north before the final
						// damage/effect appearance update is sent. Keep the client's last
						// valid combat pose for that one update instead of turning every
						// dying NPC north; the following update removes it normally.
						mobsUpdate.add(bit(UPDATE_NOT_REQUIRED, 1));
					} else if (localNpc.hasMoved() && !useCustomMovementStream) {
						mobsUpdate.add(bit(UPDATE_REQUIRED, 1));
						mobsUpdate.add(bit(MOVEMENT_UPDATE, 1)); // Tell player that the NPC has moved 1 tile in the direction that their sprite is facing
						mobsUpdate.add(bit(localNpc.getSprite(), 3)); // sprite is limited to 3 bits for 8 directions, since NPC can't be fighting while moving
						if (traceNpcPackets && playerToUpdate.withinRange(localNpc, traceRadius)) {
							packetTraceMoveCount++;
							if (packetTraceSamples.size() < 6) {
								packetTraceSamples.add(localNpc.getID() + ":" + localNpc.getIndex() + "@"
									+ localNpc.getX() + "," + localNpc.getY() + " sprite=" + localNpc.getSprite());
							}
						}
					} else if (localNpc.spriteChanged()) {
						mobsUpdate.add(bit(UPDATE_REQUIRED, 1));
						mobsUpdate.add(bit(NOT_MOVING, 1));
						mobsUpdate.add(bit(localNpc.getSprite(), 4)); // 4 bits to accommodate sprites 8 & 9, used for fighting
					} else {
						mobsUpdate.add(bit(UPDATE_NOT_REQUIRED, 1));
					}
				}
			}

			for (final Npc newNPC : prioritizedVisibleNpcs == null ? visibleNpcs : prioritizedVisibleNpcs) {
				if (playerToUpdate.getLocalNpcs().contains(newNPC) || // The NPC is cached & updated successfully. Don't refresh & don't duplicate them in the localNpcs cache.
					!canSendNpcToPlayer(playerToUpdate, newNPC) // only have 5 bits in the rsc235 protocol, so the npc can only be shown up to 16 tiles away
					// || (newNPC.isTeleporting() && !newNPC.inCombat()) // ??? Might be a bug. If they teleported this tick, and ended up within range, we want to refresh them for sure, right?
					) {
					continue;
				} else if (playerToUpdate.getLocalNpcs().size() >= localNpcLimit) {
					break;
				}

				boolean forClient115 = playerToUpdate.isUsing115CompatibleClient();
				boolean forClient140 = playerToUpdate.isUsing140CompatibleClient();
				boolean forAuthentic = !playerToUpdate.isUsingCustomClient();
				int offsetBits = forAuthentic ? 5 : CUSTOM_MOB_COORD_OFFSET_BITS;
				mobsUpdate.add(bit(safeNPCIndex(playerToUpdate, newNPC.getIndex()), com.openrsc.server.net.rsc.NpcCapacityContract.indexBits(playerToUpdate.getClientVersion())));
				mobsUpdate.add(bit(mobCoordOffset(newNPC.getX(), playerToUpdate.getX()), offsetBits));
				mobsUpdate.add(bit(mobCoordOffset(newNPC.getY(), playerToUpdate.getY()), offsetBits));
				mobsUpdate.add(bit(newNPC.getSprite(), 4));
				int numBits = com.openrsc.server.net.rsc.NpcCapacityContract.definitionBits(playerToUpdate.getClientVersion());
				mobsUpdate.add(bit(newNPC.getID(), numBits));

				if (!playerToUpdate.getConfig().DISABLE_NPC_LOCATION_CACHE) {
					playerToUpdate.getLocalNpcs().add(newNPC);
				}
			}

			struct.mobs = mobsUpdate;
			if (traceNpcPackets) {
				LOGGER.info("NPC_TRACE packetTick player={} localNpcs={} movedPackets={} samples={}",
					playerToUpdate.getUsername(), playerToUpdate.getLocalNpcs().size(), packetTraceMoveCount, packetTraceSamples);
			}
		}
		if (clearStruct.indices != null && clearStruct.indices.size() > 0) {
			tryFinalizeAndSendPacket(OpcodeOut.SEND_REMOVE_WORLD_NPC, clearStruct, playerToUpdate);
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_NPC_COORDS, struct, playerToUpdate);
	}

	protected void updatePlayers(final Player playerToUpdate, final Collection<Player> visiblePlayers) {
		MobsUpdateStruct struct = new MobsUpdateStruct();
		ClearMobsStruct clearStruct = new ClearMobsStruct();

		Point midRegion = playerToUpdate.getAttribute("midpointRegion");
		if (midRegion != null) {
			int regionRefreshRadius = playerToUpdate.isUsingCustomClient() ? CUSTOM_CLIENT_REGION_REFRESH_RADIUS : 32;
			if (!playerToUpdate.getLocation().inBounds(midRegion.getX() - regionRefreshRadius,
				midRegion.getY() - regionRefreshRadius, midRegion.getX() + regionRefreshRadius,
				midRegion.getY() + regionRefreshRadius)) {
				playerToUpdate.setNextRegionLoad();
				playerToUpdate.changeZone();
			}
		} else {
			playerToUpdate.setNextRegionLoad();
		}

		boolean isRetroClient = playerToUpdate.isUsing38CompatibleClient() || playerToUpdate.isUsing39CompatibleClient();
		boolean usesKnownPlayers = playerToUpdate.getClientVersion() >= 61 && playerToUpdate.getClientVersion() <= 204;
		if (isRetroClient) {
			// TODO: check impl
			List<Object> mobsUpdate = new ArrayList<>();
			List<Integer> clearIdx = new ArrayList<>();

			mobsUpdate.add((short) playerToUpdate.getIndex());
			mobsUpdate.add((short) playerToUpdate.getX());
			mobsUpdate.add((short) playerToUpdate.getY());
			mobsUpdate.add((byte) playerToUpdate.getSprite());

			if (playerToUpdate.loggedIn()) {
				for (final Iterator<Player> it$ = playerToUpdate.getLocalPlayers().iterator(); it$.hasNext(); ) {
					final Player otherPlayer = it$.next();

					if (!isWithinMobPacketRange(playerToUpdate, otherPlayer) || !otherPlayer.loggedIn() || otherPlayer.isRemoved()
						|| otherPlayer.isTeleporting() || otherPlayer.isInvisibleTo(playerToUpdate)
						|| otherPlayer.inCombat() || otherPlayer.hasMoved() || otherPlayer.isUnregistering()) {
						if ((!otherPlayer.hasMoved() || !otherPlayer.withinAuthenticRangeAdditionally(playerToUpdate) || !playerToUpdate.withinRange(otherPlayer)) && !otherPlayer.inCombat()) {
							// TODO: check if more conditions need to be added from outer if
							clearIdx.add(otherPlayer.getIndex());
						}
						it$.remove();
						playerToUpdate.getKnownPlayerAppearanceIDs().remove(otherPlayer.getUsernameHash());
					} else {
						final byte[] offsets = DataConversions.getMobPositionOffsets(otherPlayer.getLocation(),
							playerToUpdate.getLocation());

						int X = offsets[0];
						int Y = offsets[1];
						if (otherPlayer.equals(playerToUpdate)) {
							int packed = ((X & 0x1F) << 5) | (Y & 0x1F);
							mobsUpdate.add((short) packed);
							int packed2 = (otherPlayer.getIndex() << 4) | (otherPlayer.getSprite() & 0xF);
							mobsUpdate.add((short) packed2);
						} else {
							int packed = (otherPlayer.getIndex() << 6) | ((X & 0x1F) << 1) | ((Y & 0x1F) >> 4);
							mobsUpdate.add((short) packed);
							int packed2 = ((Y & 0xF) << 4) | (otherPlayer.getSprite() & 0xF);
							mobsUpdate.add((byte) packed2);
						}
					}
				}
				clearStruct.indices = clearIdx;

				for (final Player otherPlayer : visiblePlayers) {
					if (playerToUpdate.getLocalPlayers().contains(otherPlayer) || otherPlayer.equals(playerToUpdate)
						|| !otherPlayer.withinAuthenticRangeAdditionally(playerToUpdate) || !otherPlayer.withinRange(playerToUpdate) || !otherPlayer.loggedIn() || otherPlayer.isUnregistering()
						|| otherPlayer.isRemoved() || otherPlayer.isInvisibleTo(playerToUpdate)
						|| (otherPlayer.isTeleporting() && !otherPlayer.inCombat())) {
						continue;
					}

					int X = mobCoordOffset(otherPlayer.getX(), playerToUpdate.getX());
					int Y = mobCoordOffset(otherPlayer.getY(), playerToUpdate.getY());
					if (otherPlayer.equals(playerToUpdate)) {
						int packed = ((X & 0x1F) << 5) | (Y & 0x1F);
						mobsUpdate.add((short) packed);
						int packed2 = (otherPlayer.getIndex() << 4) | (otherPlayer.getSprite() & 0xF);
						mobsUpdate.add((short) packed2);
					} else {
						int packed = (otherPlayer.getIndex() << 6) | ((X & 0x1F) << 1) | ((Y & 0x1F) >> 4);
						mobsUpdate.add((short) packed);
						int packed2 = ((Y & 0xF) << 4) | (otherPlayer.getSprite() & 0xF);
						mobsUpdate.add((byte) packed2);
					}

					playerToUpdate.getLocalPlayers().add(otherPlayer);
					if (playerToUpdate.getLocalPlayers().size() >= 255) {
						break;
					}
				}
			}

			struct.mobsUpdate = mobsUpdate;
		} else {
			final int localPlayerCount = playerToUpdate.getLocalPlayers().size();
			final int visiblePlayerCount = visiblePlayers.size();
			final int localPlayerLimit = localMobLimit(playerToUpdate);
			List<Map.Entry<Integer, Integer>> mobsUpdate =
				new ArrayList<>(4 + (localPlayerCount * 3) + (Math.min(localPlayerLimit, visiblePlayerCount) * 5));
			final boolean forAuthentic = !playerToUpdate.isUsingCustomClient();
			final int offsetBits = forAuthentic ? 5 : CUSTOM_MOB_COORD_OFFSET_BITS;

			if (playerToUpdate.isUsing140CompatibleClient() || playerToUpdate.isUsing115CompatibleClient() || playerToUpdate.isUsing69CompatibleClient()) {
				mobsUpdate.add(bit(playerToUpdate.getX(), 10));
				mobsUpdate.add(bit(playerToUpdate.getY(), 12));
			} else {
				mobsUpdate.add(bit(playerToUpdate.getX(), 11));
				mobsUpdate.add(bit(playerToUpdate.getY(), 13));
			}
			mobsUpdate.add(bit(playerToUpdate.getSprite(), 4));
			mobsUpdate.add(bit(playerToUpdate.getLocalPlayers().size(), localMobCountBits(playerToUpdate)));
			if (playerToUpdate.loggedIn()) {
				for (final Iterator<Player> it$ = playerToUpdate.getLocalPlayers().iterator(); it$.hasNext(); ) {
					final Player otherPlayer = it$.next();

					if (!isWithinMobPacketRange(playerToUpdate, otherPlayer) || !otherPlayer.loggedIn() || otherPlayer.isRemoved()
						|| otherPlayer.isTeleporting() || otherPlayer.isInvisibleTo(playerToUpdate)
						|| otherPlayer.inCombat() || otherPlayer.hasMoved())
					{
						mobsUpdate.add(bit(1, 1)); //Needs Update
						mobsUpdate.add(bit(1, 1)); //Update Type
						mobsUpdate.add(bit(3, 2)); //Animation type (Remove)
						it$.remove();
						playerToUpdate.getKnownPlayerAppearanceIDs().remove(otherPlayer.getUsernameHash());
					} else {
						if (!otherPlayer.hasMoved() && !otherPlayer.spriteChanged()) {
							mobsUpdate.add(bit(0, 1)); //Needs Update
						} else {
							// The player is actually going to be updated
							if (otherPlayer.hasMoved()) {
								mobsUpdate.add(bit(1, 1)); //Needs Update
								mobsUpdate.add(bit(0, 1)); //Update Type
								mobsUpdate.add(bit(otherPlayer.getSprite(), 3));
							} else if (otherPlayer.spriteChanged()) {
								mobsUpdate.add(bit(1, 1)); //Needs Update
								mobsUpdate.add(bit(1, 1)); //Update Type
								mobsUpdate.add(bit(otherPlayer.getSprite(), 4));
							}
						}
					}
				}

				for (final Player otherPlayer : visiblePlayers) {
					if (playerToUpdate.getLocalPlayers().contains(otherPlayer) || otherPlayer.equals(playerToUpdate)
						|| !isWithinMobPacketRange(playerToUpdate, otherPlayer) || !otherPlayer.loggedIn()
						|| otherPlayer.isRemoved() || otherPlayer.isInvisibleTo(playerToUpdate)
						|| (otherPlayer.isTeleporting() && !otherPlayer.inCombat())) {
						continue;
					}

					mobsUpdate.add(bit(otherPlayer.getIndex(), 11));
					mobsUpdate.add(bit(mobCoordOffset(otherPlayer.getX(), playerToUpdate.getX()), offsetBits));
					mobsUpdate.add(bit(mobCoordOffset(otherPlayer.getY(), playerToUpdate.getY()), offsetBits));
					mobsUpdate.add(bit(otherPlayer.getSprite(), 4));
					if (usesKnownPlayers) {
						mobsUpdate.add(bit(playerToUpdate.isKnownPlayer(otherPlayer.getIndex()) ? 1 : 0, 1));
					}

					playerToUpdate.getLocalPlayers().add(otherPlayer);
					if (playerToUpdate.getLocalPlayers().size() >= localPlayerLimit) {
						break;
					}
				}
			}

			struct.mobs = mobsUpdate;
		}
		if (clearStruct.indices != null && clearStruct.indices.size() > 0) {
			tryFinalizeAndSendPacket(OpcodeOut.SEND_REMOVE_WORLD_PLAYER, clearStruct, playerToUpdate);
		}
		if (playerToUpdate.getAttribute("debug_walk_trace", false)) {
			int budget = playerToUpdate.getAttribute("debug_walk_trace_budget", 0);
			if (budget > 0) {
				Point nextMovement = playerToUpdate.getWalkingQueue().getNextMovement();
				int pathSize = playerToUpdate.getWalkingQueue().path == null ? -1 : playerToUpdate.getWalkingQueue().path.size();
				LOGGER.info("WALK_TRACE send player={} budget={} local={},{} hasMoved={} sprite={} nextMovement={},{} pathSize={} pathFinished={} localPlayers={} localNpcs={}",
					playerToUpdate.getUsername(),
					budget,
					playerToUpdate.getX(), playerToUpdate.getY(),
					playerToUpdate.hasMoved(),
					playerToUpdate.getSprite(),
					nextMovement.getX(), nextMovement.getY(),
					pathSize,
					playerToUpdate.getWalkingQueue().finished(),
					playerToUpdate.getLocalPlayers().size(),
					playerToUpdate.getLocalNpcs().size());
				playerToUpdate.setAttribute("debug_walk_trace_budget", budget - 1);
			}
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PLAYER_COORDS, struct, playerToUpdate);
	}

	public void updateNpcAppearances(final Player player) {
		final ArrayDeque<Damage> npcsNeedingHitsUpdate = new ArrayDeque<>();
		final ArrayDeque<ChatMessage> npcMessagesNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Projectile> npcProjectilesNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Skull> npcSkullsNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Wield> npcWieldsNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<BubbleNpc> npcBubblesNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<CombatEffect> npcCombatEffectsNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<HitSplat> npcHitSplatsNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Npc> npcSummonFlagsNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Npc> npcSummonHealthNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Npc> npcSummonSpritesNeedingDisplayed = new ArrayDeque<>();
		final ArrayDeque<Npc> npcSpiritSummonFlagsNeedingDisplayed = new ArrayDeque<>();
        final ArrayDeque<Npc> npcPhaseFlagsNeedingDisplayed = new ArrayDeque<>();
        final boolean newPhaseSession=player.getAttribute("npc_phase_display_session",null)!=player.getTransientEffectSessionToken();
        final java.util.Map<java.util.UUID,Boolean> phaseCache=newPhaseSession||player.getAttribute("npc_phase_display_cache",null)==null
            ? new java.util.HashMap<java.util.UUID,Boolean>() : player.getAttribute("npc_phase_display_cache",null);
        player.setAttribute("npc_phase_display_session",player.getTransientEffectSessionToken());
        player.setAttribute("npc_phase_display_cache",phaseCache);
        final java.util.Set<java.util.UUID> currentPhaseIds=new java.util.HashSet<>();

		for (final Npc npc : player.getLocalNpcs()) {
			final UpdateFlags updateFlags = npc.getUpdateFlags();
            if(player.isUsingCustomClient()&&player.getClientVersion()>=com.openrsc.server.net.rsc.ClericBlessingContract.CLIENT_VERSION) {
                boolean active=com.openrsc.server.model.combat.NonCorporealState.isActive(npc);
                currentPhaseIds.add(npc.getUUID());
                Boolean previous=phaseCache.put(npc.getUUID(),active);
                if(previous==null||previous.booleanValue()!=active)npcPhaseFlagsNeedingDisplayed.add(npc);
            }
			if (player.isUsingCustomClient() && Summoning.isSummon(npc)) {
				npcSummonFlagsNeedingDisplayed.add(npc);
				npcSummonHealthNeedingDisplayed.add(npc);
				npcSummonSpritesNeedingDisplayed.add(npc);
				npcSpiritSummonFlagsNeedingDisplayed.add(npc);
			}
			if (updateFlags.hasChatMessage()) {
				ChatMessage chatMessage = updateFlags.getChatMessage();
				if (chatMessage.getRecipient() == null || chatMessage.getRecipient() == player) {
					npcMessagesNeedingDisplayed.add(chatMessage);
				}
			}
			if (updateFlags.hasSkulled()) {
				Skull skull = updateFlags.getSkull().get();
				npcSkullsNeedingDisplayed.add(skull);
			}
			if (updateFlags.changedWield()) {
				Wield wield = updateFlags.getWield().get();
				npcWieldsNeedingDisplayed.add(wield);
			}
			if (updateFlags.changedWield2()) {
				Wield wield2 = updateFlags.getWield2().get();
				npcWieldsNeedingDisplayed.add(wield2);
			}
			if (updateFlags.hasTakenDamage()) {
				Damage damage = updateFlags.getDamage().get();
				npcsNeedingHitsUpdate.add(damage);
			}
			if (updateFlags.hasFiredProjectile()) {
				for (Projectile projectileFired : updateFlags.getProjectiles()) {
					if (projectileFired.getCaster().getIndex() != -1 && projectileFired.getVictim().getIndex() != -1) {
						npcProjectilesNeedingDisplayed.add(projectileFired);
					}
				}
			}
			if (updateFlags.hasBubbleNpc()) {
				BubbleNpc bubble = updateFlags.getActionBubbleNpc().get();
				npcBubblesNeedingDisplayed.add(bubble);
			}
			if (player.isUsingCustomClient() && updateFlags.hasCombatEffect()) {
				for (CombatEffect effect : updateFlags.getCombatEffects()) {
					if (effect.isVisibleTo(player)) npcCombatEffectsNeedingDisplayed.add(effect);
				}
			}
			if (player.isUsingCustomClient() && updateFlags.hasHitSplats()) {
				npcHitSplatsNeedingDisplayed.addAll(updateFlags.getHitSplats());
			}
		}
		int updateSize = npcMessagesNeedingDisplayed.size() + npcsNeedingHitsUpdate.size();
		if (player.isUsingCustomClient()) {
			updateSize += npcProjectilesNeedingDisplayed.size() + npcSkullsNeedingDisplayed.size() + npcWieldsNeedingDisplayed.size()
				+ npcBubblesNeedingDisplayed.size() + npcCombatEffectsNeedingDisplayed.size() + npcHitSplatsNeedingDisplayed.size()
				+ npcSummonFlagsNeedingDisplayed.size() + npcSummonHealthNeedingDisplayed.size()
				+ npcSummonSpritesNeedingDisplayed.size() + npcSpiritSummonFlagsNeedingDisplayed.size() + npcPhaseFlagsNeedingDisplayed.size();
        phaseCache.keySet().retainAll(currentPhaseIds);
		}
		if (updateSize > 0) {
			AppearanceUpdateStruct struct = new AppearanceUpdateStruct();
			List<Object> updates = new ArrayList<>(1 + (updateSize * 5));

			updates.add((short) updateSize);

			ChatMessage chatMessage;
			while ((chatMessage = npcMessagesNeedingDisplayed.poll()) != null) {
				updates.add((short) safeNPCIndex(player, chatMessage.getSender().getIndex()));
				updates.add((byte) 1);
				updates.add((short) (chatMessage.getRecipient() == null ? -1 : chatMessage.getRecipient().getIndex()));
				if (isRetroClient(player)) {
					updates.add((byte) chatMessage.getMessageString().length());
					updates.add(chatMessage.getMessageString());
				} else if (player.isUsingCustomClient()) {
					updates.add(chatMessage.getMessageString());
				} else {
					updates.add(new RSCString(chatMessage.getMessageString()));
				}
			}
			Damage npcNeedingHitsUpdate;
			while ((npcNeedingHitsUpdate = npcsNeedingHitsUpdate.poll()) != null) {
				updates.add((short) safeNPCIndex(player, npcNeedingHitsUpdate.getIndex()));
				updates.add((byte) 2);
				updates.add((byte) npcNeedingHitsUpdate.getDamage());
				updates.add((byte) npcNeedingHitsUpdate.getCurHits());
				updates.add(((byte) npcNeedingHitsUpdate.getMaxHits()));
			}
			if (player.isUsingCustomClient()) {
				Projectile projectile;
				while ((projectile = npcProjectilesNeedingDisplayed.poll()) != null) {
					Entity caster = projectile.getCaster();
					Entity victim = projectile.getVictim();
					if (!victim.isNpc()) {
						continue;
					}
					updates.add((short) safeNPCIndex(player, victim.getIndex()));
					if (caster.isNpc()) {
						updates.add((byte) 3);
						updates.add((short) com.openrsc.server.content.GodCrossbows.projectileForViewer(projectile.getType(), player));
						updates.add((short) safeNPCIndex(player, caster.getIndex()));
					} else if (caster.isPlayer()) {
						updates.add((byte) 4);
						updates.add((short) com.openrsc.server.content.GodCrossbows.projectileForViewer(projectile.getType(), player));
						updates.add((short) caster.getIndex());
					}
				}
				Skull npcNeedingSkullUpdate;
				while ((npcNeedingSkullUpdate = npcSkullsNeedingDisplayed.poll()) != null) {
					updates.add((short) npcNeedingSkullUpdate.getIndex());
					updates.add((byte) 5);
					updates.add((byte) npcNeedingSkullUpdate.getSkull());
				}
				Wield npcNeedingWieldUpdate;
				while ((npcNeedingWieldUpdate = npcWieldsNeedingDisplayed.poll()) != null) {
					updates.add((short) npcNeedingWieldUpdate.getIndex());
					updates.add((byte) 6);
					updates.add((byte) npcNeedingWieldUpdate.getWield());
					updates.add((byte) npcNeedingWieldUpdate.getWield2());
				}
				BubbleNpc npcNeedingBubbleUpdate;
				while ((npcNeedingBubbleUpdate = npcBubblesNeedingDisplayed.poll()) != null) {
					updates.add((short) npcNeedingBubbleUpdate.getOwner().getIndex());
					updates.add((byte) 7);
					updates.add((short) npcNeedingBubbleUpdate.getID());
				}
				CombatEffect npcCombatEffect;
				while ((npcCombatEffect = npcCombatEffectsNeedingDisplayed.poll()) != null) {
					updates.add((short) npcCombatEffect.getTarget().getIndex());
					updates.add((byte) 10);
					updates.add((byte) npcCombatEffect.getEffectType());
				}
				HitSplat npcHitSplat;
				while ((npcHitSplat = npcHitSplatsNeedingDisplayed.poll()) != null) {
					updates.add((short) safeNPCIndex(player, npcHitSplat.getIndex()));
					updates.add((byte) 11);
					updates.add((byte) npcHitSplat.getType());
					updates.add((byte) npcHitSplat.getAmount());
					updates.add((byte) npcHitSplat.getCurHits());
					updates.add((byte) npcHitSplat.getMaxHits());
				}
				Npc summonedNpc;
				while ((summonedNpc = npcSummonFlagsNeedingDisplayed.poll()) != null) {
					updates.add((short) safeNPCIndex(player, summonedNpc.getIndex()));
					updates.add((byte) 12);
					updates.add((byte) 1);
				}
				Npc summonedNpcHealth;
				while ((summonedNpcHealth = npcSummonHealthNeedingDisplayed.poll()) != null) {
					updates.add((short) safeNPCIndex(player, summonedNpcHealth.getIndex()));
					updates.add((byte) 13);
					updates.add((byte) Summoning.getSummonCurrentHits(summonedNpcHealth));
					updates.add((byte) Summoning.getSummonMaxHits(summonedNpcHealth));
				}
				Npc summonedNpcSprite;
				while ((summonedNpcSprite = npcSummonSpritesNeedingDisplayed.poll()) != null) {
					updates.add((short) safeNPCIndex(player, summonedNpcSprite.getIndex()));
					updates.add((byte) 14);
					updates.add((byte) summonedNpcSprite.getSprite());
				}
                Npc phasedNpc;
                while((phasedNpc=npcPhaseFlagsNeedingDisplayed.poll())!=null) {
                    updates.add((short)safeNPCIndex(player,phasedNpc.getIndex()));
                    updates.add((byte)16);
                    updates.add((byte)(com.openrsc.server.model.combat.NonCorporealState.isActive(phasedNpc)?1:0));
                }

				Npc spiritSummonNpc;
				while ((spiritSummonNpc = npcSpiritSummonFlagsNeedingDisplayed.poll()) != null) {
					updates.add((short) safeNPCIndex(player, spiritSummonNpc.getIndex()));
					updates.add((byte) 15);
					updates.add((byte) (Summoning.isArmorSummon(spiritSummonNpc) ? 1 : 0));
				}
			}

			struct.info = updates;
			tryFinalizeAndSendPacket(OpcodeOut.SEND_UPDATE_NPC, struct, player);
		}
	}

	/**
	 * Handles the appearance updating for @param player
	 *
	 * @param player
	 */
	public void updatePlayerAppearances(final Player player) {
		final int localPlayerCount = player.getLocalPlayers().size();
		final int expectedUpdateCount = localPlayerCount + 1;
		final ArrayDeque<Bubble> bubblesNeedingDisplayed = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<ChatMessage> chatMessagesNeedingDisplayed = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<Projectile> projectilesNeedingDisplayed = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<Damage> playersNeedingDamageUpdate = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<HpUpdate> playersNeedingHpUpdate = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<Player> playersNeedingAppearanceUpdate = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<CombatEffect> combatEffectsNeedingDisplayed = new ArrayDeque<>(expectedUpdateCount);
		final ArrayDeque<HitSplat> hitSplatsNeedingDisplayed = new ArrayDeque<>(expectedUpdateCount);
		final boolean viewerUsesCustomClient = player.isUsingCustomClient();
		final byte chatPrivacySetting = player.getSettings().getPrivacySetting(
			PlayerSettings.PRIVACY_BLOCK_CHAT_MESSAGES, viewerUsesCustomClient);
		final boolean blockAll = chatPrivacySetting == PlayerSettings.BlockingMode.All.id();
		final boolean blockNone = chatPrivacySetting == PlayerSettings.BlockingMode.None.id();

		if (player.getUpdateFlags().hasBubble()) {
			Bubble bubble = player.getUpdateFlags().getActionBubble().get();
			bubblesNeedingDisplayed.add(bubble);
		}
		if (player.getUpdateFlags().hasFiredProjectile()) {
			for (Projectile projectileFired : player.getUpdateFlags().getProjectiles()) {
				if (projectileFired.getCaster().getIndex() != -1 && projectileFired.getVictim().getIndex() != -1) {
					projectilesNeedingDisplayed.add(projectileFired);
				}
			}
		}

		if (player.getUpdateFlags().hasChatMessage()) {
			ChatMessage chatMessage = player.getUpdateFlags().getChatMessage();
			if (!chatMessage.getMuted() || player.hasElevatedPriveledges()) {
				// late 2001 to 2006 clients locally echo player's own chat messages instead of having the server confirm what the player sent
				if (
					!(
						// is a client that echos their own local chat messages
						(player.getClientVersion() >= 92 && player.getClientVersion() <= 204) &&
							// is public chat & not quest/private message
							(chatMessage.getRecipient() == null || chatMessage.getRecipient().isPlayer()) &&
							// chat sender is chat receiver
							((Player)chatMessage.getSender()).getUsernameHash() == player.getUsernameHash()
					) || player.getUpdateFlags().isPluginChatMessage().get() //Plugin induced messages should always show up.
				)
				{
					chatMessagesNeedingDisplayed.add(chatMessage);
				}
			}
		}
		if (player.getUpdateFlags().hasTakenDamage()) {
			Damage damage = player.getUpdateFlags().getDamage().get();
			playersNeedingDamageUpdate.add(damage);
		}
		if (player.getUpdateFlags().hasTakenHpUpdate()) {
			HpUpdate hpUpdate = player.getUpdateFlags().getHpUpdate().get();
			playersNeedingHpUpdate.add(hpUpdate);
		}
		if (viewerUsesCustomClient && player.getUpdateFlags().hasCombatEffect()) {
			for (CombatEffect effect : player.getUpdateFlags().getCombatEffects()) {
					if (effect.isVisibleTo(player)) combatEffectsNeedingDisplayed.add(effect);
				}
		}
		if (viewerUsesCustomClient && player.getUpdateFlags().hasHitSplats()) {
			hitSplatsNeedingDisplayed.addAll(player.getUpdateFlags().getHitSplats());
		}
		final boolean selfAppearancePending = player.getAttribute(
			NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE, false);
		if (player.getUpdateFlags().hasAppearanceChanged()
			|| selfAppearancePending) {
			playersNeedingAppearanceUpdate.add(player);
		}
		for (final Player otherPlayer : player.getLocalPlayers()) {
			final UpdateFlags updateFlags = otherPlayer.getUpdateFlags();

			if (updateFlags.hasBubble()) {
				final Bubble bubble = updateFlags.getActionBubble().get();
				bubblesNeedingDisplayed.add(bubble);
			}
			if (updateFlags.hasFiredProjectile()) {
				projectilesNeedingDisplayed.addAll(updateFlags.getProjectiles());
			}

			if (updateFlags.hasChatMessage()) {
				ChatMessage chatMessage = updateFlags.getChatMessage();
				boolean directedToViewer = chatMessage.getRecipient() == player;
				boolean publicChatVisible = chatMessage.getRecipient() == null
					&& ((((player.getSocial().isFriendsWith(otherPlayer.getUsernameHash()) && !blockAll)
					|| (!player.getSocial().isFriendsWith(otherPlayer.getUsernameHash()) && blockNone))
					&& !player.getSocial().isIgnoring(otherPlayer.getUsernameHash()))
					|| player.isMod() || otherPlayer.isMod());
				if ((directedToViewer || publicChatVisible)
					&& (!chatMessage.getMuted() || player.hasElevatedPriveledges())) {
					chatMessagesNeedingDisplayed.add(chatMessage);
				}
			}
			if (updateFlags.hasTakenDamage()) {
				Damage damage = updateFlags.getDamage().get();
				playersNeedingDamageUpdate.add(damage);
			}
			if (updateFlags.hasTakenHpUpdate()) {
				HpUpdate hpUpdate = updateFlags.getHpUpdate().get();
				playersNeedingHpUpdate.add(hpUpdate);
			}
			if (viewerUsesCustomClient && updateFlags.hasCombatEffect()) {
				for (CombatEffect effect : updateFlags.getCombatEffects()) {
					if (effect.isVisibleTo(player)) combatEffectsNeedingDisplayed.add(effect);
				}
			}
			if (viewerUsesCustomClient && updateFlags.hasHitSplats()) {
				hitSplatsNeedingDisplayed.addAll(updateFlags.getHitSplats());
			}
			if (player.requiresAppearanceUpdateFor(otherPlayer)) {
				playersNeedingAppearanceUpdate.add(otherPlayer);
			}
		}
        Queue<Player> phases=collectPlayerPhaseFlags(player);
		issuePlayerAppearanceUpdatePacket(player, bubblesNeedingDisplayed, chatMessagesNeedingDisplayed,
			projectilesNeedingDisplayed, playersNeedingDamageUpdate, playersNeedingHpUpdate, playersNeedingAppearanceUpdate,
			combatEffectsNeedingDisplayed, hitSplatsNeedingDisplayed, phases);
		if (selfAppearancePending) {
			player.removeAttribute(
				NATIVE_TERRAIN_SELF_APPEARANCE_PENDING_ATTRIBUTE);
		}
	}

    private Queue<Player> collectPlayerPhaseFlags(Player viewer) {
        Queue<Player> changed=new ArrayDeque<>();
        if(!viewer.isUsingCustomClient() || viewer.getClientVersion()<com.openrsc.server.net.rsc.ClericBlessingContract.CLIENT_VERSION)return changed;
        boolean fresh=viewer.getAttribute("player_phase_display_session",null)!=viewer.getTransientEffectSessionToken();
        java.util.Map<java.util.UUID,Boolean> cache=fresh?null:viewer.getAttribute("player_phase_display_cache",null);
        if(cache==null)cache=new java.util.HashMap<>();
        viewer.setAttribute("player_phase_display_session",viewer.getTransientEffectSessionToken());
        viewer.setAttribute("player_phase_display_cache",cache);
        java.util.Set<java.util.UUID> current=new java.util.HashSet<>();
        List<Player> visible=new ArrayList<>(viewer.getLocalPlayers());visible.add(viewer);
        for(Player target:visible) {
            if(!current.add(target.getUUID()))continue;
            boolean active=com.openrsc.server.model.combat.NonCorporealState.isActive(target);
            Boolean previous=cache.put(target.getUUID(),active);
            if(previous==null || previous.booleanValue()!=active)changed.add(target);
        }
        cache.keySet().retainAll(current);
        return changed;
    }

	private void issuePlayerAppearanceUpdatePacket(final Player player, final Queue<Bubble> bubblesNeedingDisplayed,
												   final Queue<ChatMessage> chatMessagesNeedingDisplayed, final Queue<Projectile> projectilesNeedingDisplayed,
												   final Queue<Damage> playersNeedingDamageUpdate,final Queue<HpUpdate> playersNeedingHpUpdate,

												   final Queue<Player> playersNeedingAppearanceUpdate,
												   final Queue<CombatEffect> combatEffectsNeedingDisplayed,
												   final Queue<HitSplat> hitSplatsNeedingDisplayed,
                                                   final Queue<Player> phaseFlags) {

		if (player.loggedIn()) {
			final int playersNeedingAppearanceUpdateSize = playersNeedingAppearanceUpdate.size();
			final int combatEffectsNeedingDisplayedSize = player.isUsingCustomClient() ? combatEffectsNeedingDisplayed.size() : 0;
			final int hitSplatsNeedingDisplayedSize = player.isUsingCustomClient() ? hitSplatsNeedingDisplayed.size() : 0;
			final int updateSize = bubblesNeedingDisplayed.size() + chatMessagesNeedingDisplayed.size()
				+ playersNeedingDamageUpdate.size() + projectilesNeedingDisplayed.size()
				+ playersNeedingAppearanceUpdateSize + combatEffectsNeedingDisplayedSize + hitSplatsNeedingDisplayedSize + phaseFlags.size();

			// TODO: needs to be later revised for mc38
			if (updateSize > 0) {
				AppearanceUpdateStruct mainStruct = new AppearanceUpdateStruct();
				AppearanceUpdateStruct altStruct = new AppearanceUpdateStruct(); // for early mudclient, appearance update was sent appart;
				boolean isRetroClient = player.isUsing38CompatibleClient() || player.isUsing39CompatibleClient();
				boolean isCustomClient = player.isUsingCustomClient();
				boolean appearanceUpdateWithUsernameHash = player.getClientVersion() >= 61 && player.getClientVersion() <= 204;

				List<Object> updatesMain = new ArrayList<>(Math.max(4, (updateSize * 6) + playersNeedingHpUpdate.size() * 4));
				List<Object> updatesAlt = new ArrayList<>(Math.max(2, playersNeedingAppearanceUpdateSize * 20));
				if (isRetroClient) {
					if (updateSize - playersNeedingAppearanceUpdateSize > 0) {
						updatesMain.add((short) (updateSize - playersNeedingAppearanceUpdateSize));
					}
					if (playersNeedingAppearanceUpdateSize > 0) {
						updatesAlt.add((short) playersNeedingAppearanceUpdateSize);
					}
				} else if (!player.isUsingCustomClient()) {
					updatesMain.add((short) updateSize);
				} else {
					updatesMain.add((short) (updateSize + playersNeedingHpUpdate.size()));
				}

				// Note: The order that these updates are written to packet 234 is not authentic.
				// Probably the correct way to handle it is *not* having different arrays for every type of update.
				// It looks more like "playersNeedingXXXUpdate" would just be one array where mixed update types are put as-acquired.
				// There is no consistent order of update types in the real server's data.
				// It is also not consistent in order of PID. I suspect that they are ordered "as acquired and processed".
				// TODO: entire server structure regarding how UpdateFlags are used is probably wrong, but it doesn't matter much.
				// It'll be frame-accurate anyway. -- 2020-08-26 Logg

				// Update Type 0, Bubble
				Bubble b;
				while ((b = bubblesNeedingDisplayed.poll()) != null) {
					updatesMain.add((short) b.getOwner().getIndex());
					updatesMain.add((byte) 0);
					updatesMain.add((short) b.getID());
				}

				// Update Type 1: Chat Message
				// AND
				// Update Type 6: Quest Chat Message, 1 on retro client prefixed by "@que@"
				ChatMessage cm;
				while ((cm = chatMessagesNeedingDisplayed.poll()) != null) {
					Player sender = (Player) cm.getSender();
					boolean tutorialPlayer = sender.getLocation().onTutorialIsland() && !sender.hasElevatedPriveledges();
					boolean muted = cm.getMuted();

					// Determine Update Type
					int updateType;
					if (cm.getRecipient() == null) {
						if (tutorialPlayer || muted) {
							updateType = 7; // Not authentic! There is no update type 7.
						} else {
							updateType = 1; // Public Chat
						}
					} else {
						if (cm.getRecipient() instanceof Player) {
							if (tutorialPlayer || muted) {
								updateType = 7; // Not authentic! There is no update type 7.
							} else {
								updateType = 6; // Quest Chat
							}
						} else {
							updateType = 6; // Quest Chat
						}
					}

					if (isCustomClient) {
						// Non Authentic OpenRSC client
						updatesMain.add((short) cm.getSender().getIndex());
						updatesMain.add((byte) updateType);

						if (updateType == 1 || updateType == 7) {
							if (cm.getSender() != null && cm.getSender() instanceof Player)
								updatesMain.add((int) sender.getIcon());
						}

						if (updateType == 7) {
							updatesMain.add((byte) (sender.isMuted() ? 1 : 0));
							updatesMain.add((byte) (sender.getLocation().onTutorialIsland() ? 1 : 0));
						}

						if (updateType != 7 || player.isAdmin()) {
							updatesMain.add(cm.getMessageString());
						} else {
							updatesMain.add("");
						}
					} else {
						String message = cm.getMessageString();
						if (updateType == 7) {
							if (player.hasElevatedPriveledges()) {
								// Just prepend "Muted" to message, could be faked but doesn't matter.
								message = "(Muted) " + message;
								if (cm.getRecipient() == null) {
									updateType = 1;
								} else {
									updateType = 6;
								}
							}
						}
						if (updateType != 7) {
							updatesMain.add((short) cm.getSender().getIndex());
							updatesMain.add((byte) (!isRetroClient ? updateType : 1));
							if (updateType != 6 && (isCustomClient || player.isUsing233CompatibleClient())) {
								updatesMain.add((byte) sender.getIconAuthentic());
							}
							if (isRetroClient) {
								String messageUse = message;
								if (updateType == 6) messageUse = "@que@" + message;
								updatesMain.add((byte) messageUse.length());
								updatesMain.add(messageUse);
							} else {
								updatesMain.add(new RSCString(message));
							}
						} else {
							LOGGER.error("extraneous chat update packet will crash the authentic client...!");
						}
					}
				}

				// Update Type 2: Damage Update
				Damage playerNeedingHitsUpdate;
				while ((playerNeedingHitsUpdate = playersNeedingDamageUpdate.poll()) != null) {
					updatesMain.add((short) playerNeedingHitsUpdate.getIndex());
					updatesMain.add((byte) 2);
					updatesMain.add((byte) playerNeedingHitsUpdate.getDamage());
					updatesMain.add((byte) playerNeedingHitsUpdate.getCurHits());
					updatesMain.add((byte) playerNeedingHitsUpdate.getMaxHits());
				}

				// Update Types 3 & 4: Projectile Update (draws the projectile)
				Projectile projectile;
				while ((projectile = projectilesNeedingDisplayed.poll()) != null) {
					Entity caster = projectile.getCaster();
					Entity victim = projectile.getVictim();
					if (!victim.isPlayer()) {
						continue;
					}
					updatesMain.add((short) victim.getIndex());
					if (caster.isNpc()) {
						updatesMain.add((byte) 3);
						updatesMain.add((short) com.openrsc.server.content.GodCrossbows.projectileForViewer(projectile.getType(), player));
						updatesMain.add((short) caster.getIndex());
					} else if (caster.isPlayer()) {
						updatesMain.add((byte) 4);
						updatesMain.add((short) com.openrsc.server.content.GodCrossbows.projectileForViewer(projectile.getType(), player));
						updatesMain.add((short) caster.getIndex());
					}
				}

				// Update Type 5: Player appearance and identity
				Player playerNeedingAppearanceUpdate;
				while ((playerNeedingAppearanceUpdate = playersNeedingAppearanceUpdate.poll()) != null) {
					PlayerAppearance appearance = playerNeedingAppearanceUpdate.getSettings().getAppearance();

					if (isRetroClient) {
						updatesAlt.add((short) playerNeedingAppearanceUpdate.getIndex()); // server index
						updatesAlt.add((short) playerNeedingAppearanceUpdate.getIndex()); // server id
						updatesAlt.add((long) DataConversions.usernameToHash(playerNeedingAppearanceUpdate.getUsername()));
					} else {
						updatesMain.add((short) playerNeedingAppearanceUpdate.getIndex());
						updatesMain.add((byte) 5);
						if (player.isUsing233CompatibleClient()) {
							updatesMain.add((short) playerNeedingAppearanceUpdate.getAppearanceID());
							updatesMain.add(playerNeedingAppearanceUpdate.getUsername());

							// TODO: just send username twice if this packet can be chunked up better later
							// TODO: updatesMain.add(playerNeedingAppearanceUpdate.getUsername()); // Pretty sure this is unnecessary & always redundant authentically.
							if (playerNeedingAppearanceUpdate.equals(player) || playersNeedingAppearanceUpdateSize < 65) {
								updatesMain.add(playerNeedingAppearanceUpdate.getUsername());
							} else {
								// this current behaviour is slightly buggy esp on rsc+, but will save bytes towards the 5000 allowed.
								updatesMain.add(playerNeedingAppearanceUpdate.getUsername().substring(0, 1));
							}
						} else if (appearanceUpdateWithUsernameHash) {
							updatesMain.add((short) playerNeedingAppearanceUpdate.getAppearanceID());
							updatesMain.add(playerNeedingAppearanceUpdate.getUsernameHash());
						} else if (player.isUsingCustomClient()) {
							updatesMain.add(playerNeedingAppearanceUpdate.getUsername());
						}
					}

					if (playerNeedingAppearanceUpdate.getPossessing() != null) {
						// while possessing another creature
						// do not wish to see any sprites of our own character under any circumstance
						if (isRetroClient) {
							updatesAlt.add((byte) 0); // Equipment count
						} else {
							updatesMain.add((byte) 0); // Equipment count
						}
					} else if (!isCustomClient &&
						(playerNeedingAppearanceUpdate.stateIsInvisible() ||
							playerNeedingAppearanceUpdate.stateIsInvulnerable())) {
						// Handle Invisibility & Invulnerability in the authentic client

						int[] wornItems = playerNeedingAppearanceUpdate.getWornItemsForAppearanceUpdate();

						int bootColour = WhiteEquipmentAppearances.forClient(wornItems[AppearanceId.SLOT_BOOTS],
							player.getClientVersion(), false, false);
						if (wornItems[AppearanceId.SLOT_BOOTS] == 0) {
							if (isRetroClient) {
								bootColour = AppearanceId.LEATHER_BOOTS.id();
							} else {
								bootColour = AppearanceId.SHADOW_WARRIOR_BOOTS.id(); // default
							}
						}

						int shieldSprite = 0; // default to invisible
						if (playerNeedingAppearanceUpdate.stateIsInvulnerable()) {
							if (isRetroClient) {
								if (wornItems[AppearanceId.SLOT_SHIELD] == AppearanceId.ADAMANTITE_SQUARE_SHIELD.id()) {
									shieldSprite = AppearanceId.WOODEN_SHIELD.id();
								} else {
									shieldSprite = AppearanceId.ADAMANTITE_SQUARE_SHIELD.id();
								}
							} else {
								if (wornItems[AppearanceId.SLOT_SHIELD] == AppearanceId.DRAGON_SQUARE_SHIELD.id()) {
									shieldSprite = AppearanceId.RUNE_SQUARE_SHIELD.id();
								} else {
									shieldSprite = AppearanceId.DRAGON_SQUARE_SHIELD.id();
								}
							}
						}

						int gloveColour = WhiteEquipmentAppearances.forClient(wornItems[AppearanceId.SLOT_GLOVES],
							player.getClientVersion(), false, false);
						if (wornItems[AppearanceId.SLOT_GLOVES] == 0 && wornItems[AppearanceId.SLOT_WEAPON] != 0) {
							// give player gloves if they are wielding a weapon
							gloveColour = AppearanceId.LEATHER_GLOVES.id();
						}

						// if player is just invulnerable & not invisible, give them a dark-robed appearance
						int headSprite = 0; // default to invisible
						int hatSprite = 0;
						int bodySprite = 0;
						int legSprite = 0;
						int pantsSprite = 0;
						int shirtSprite = 0;
						int amuletSprite = wornItems[AppearanceId.SLOT_AMULET];
						if (!playerNeedingAppearanceUpdate.stateIsInvisible()) {
							headSprite = wornItems[AppearanceId.SLOT_HEAD];
							if (wornItems[AppearanceId.SLOT_HAT] == 0) {
								hatSprite = AppearanceId.LARGE_BLACK_HELMET.id();
								headSprite = AppearanceId.NOTHING.id();
							} else {
								hatSprite = WhiteEquipmentAppearances.forClient(wornItems[AppearanceId.SLOT_HAT],
									player.getClientVersion(), false, false);
							}

							// dark robes
							if (isRetroClient) {
								bodySprite = AppearanceId.DARKWIZARDS_ROBE.id();
								legSprite = AppearanceId.BLACK_SKIRT.id();
							} else {
								bodySprite = AppearanceId.SHADOW_WARRIOR_ROBE.id();
								legSprite = AppearanceId.SHADOW_WARRIOR_SKIRT.id();
							}
							pantsSprite = AppearanceId.COLOURED_PANTS.id();
							shirtSprite = AppearanceId.FEMALE_BODY.id();
							if (isRetroClient) {
								gloveColour = AppearanceId.LEATHER_GLOVES.id();
								amuletSprite = AppearanceId.SILVER_NECKLACE.id();
							} else {
								gloveColour = AppearanceId.ICE_GLOVES.id();
								amuletSprite = AppearanceId.PENDANT_OF_LUCIEN.id();
							}
						}

						int weaponSprite = WhiteEquipmentAppearances.forClient(wornItems[AppearanceId.SLOT_WEAPON],
							player.getClientVersion(), false, false);
						weaponSprite = ShurikenAppearances.forClient(weaponSprite, player.getClientVersion(), false);
						weaponSprite = HeldThrownAppearance.forClient(weaponSprite, player.getClientVersion(), false);
						// as char to indicate to the generator to use appearancebyte
						if (isRetroClient) {
							updatesAlt.add((byte) 11); // Equipment count
							updatesAlt.add((char) (AppearanceRetroConverter.convert(headSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(shirtSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(pantsSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(shieldSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(weaponSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(hatSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(bodySprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(legSprite) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(gloveColour) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(bootColour) & 0xFF));
							updatesAlt.add((char) (AppearanceRetroConverter.convert(amuletSprite) & 0xFF));
						} else {
							updatesMain.add((byte) 11); // Equipment count
							updatesMain.add((char) headSprite);
							updatesMain.add((char) shirtSprite);
							updatesMain.add((char) pantsSprite);
							updatesMain.add((char) shieldSprite);
							updatesMain.add((char) weaponSprite);
							updatesMain.add((char) hatSprite);
							updatesMain.add((char) bodySprite);
							updatesMain.add((char) legSprite);
							updatesMain.add((char) gloveColour);
							updatesMain.add((char) bootColour);
							updatesMain.add((char) amuletSprite);
						}
						// No Cape
					} else {
						// normal appearance update (not invisible)
						int[] wornItems = playerNeedingAppearanceUpdate.getWornItemsForAppearanceUpdate();
						if (isRetroClient) {
							updatesAlt.add((byte) wornItems.length);
						} else {
							updatesMain.add((byte) wornItems.length);
						}
						for (int wornAppearance : wornItems) {
							int i = WhiteEquipmentAppearances.forClient(wornAppearance, player.getClientVersion(),
								isCustomClient, getServer().getConfig().WANT_CUSTOM_SPRITES);
							i = ShurikenAppearances.forClient(i, player.getClientVersion(), isCustomClient);
							i = HeldThrownAppearance.forClient(i, player.getClientVersion(), isCustomClient);
							if (isRetroClient) {
								updatesAlt.add((char) (AppearanceRetroConverter.convert(i) & 0xFF));
							} else if (isCustomClient) {
								updatesMain.add((short) i);
							} else {
								updatesMain.add((char) (i & 0xFF));
							}
						}
					}

					if (isRetroClient) {
						updatesAlt.add((char) appearance.getHairColour());
						updatesAlt.add((char) appearance.getTopColour());
						updatesAlt.add((char) appearance.getTrouserColour());
						updatesAlt.add((char) appearance.getSkinColour(playerNeedingAppearanceUpdate.getClientLimitations().maxSkinColor));
						updatesAlt.add((byte) playerNeedingAppearanceUpdate.getPkMode()); //is player attackable?
						updatesAlt.add((byte) playerNeedingAppearanceUpdate.getCombatLevel());
						updatesAlt.add((byte) playerNeedingAppearanceUpdate.getSkullType());
					} else {
						updatesMain.add((char) appearance.getHairColour());
						updatesMain.add((char) appearance.getTopColour());
						updatesMain.add((char) appearance.getTrouserColour());
						updatesMain.add((char) appearance.getSkinColour(playerNeedingAppearanceUpdate.getClientLimitations().maxSkinColor));
						updatesMain.add((byte) playerNeedingAppearanceUpdate.getCombatLevel());
						updatesMain.add((byte) playerNeedingAppearanceUpdate.getSkullType());
					}

					if (isCustomClient) {
						if (playerNeedingAppearanceUpdate.getClan() != null) {
							updatesMain.add((byte) 1);
							updatesMain.add(playerNeedingAppearanceUpdate.getClan().getClanTag());
						} else {
							updatesMain.add((byte) 0);
						}

						updatesMain.add((byte) (playerNeedingAppearanceUpdate.stateIsInvisible() ? 1 : 0));
						updatesMain.add((byte) (playerNeedingAppearanceUpdate.stateIsInvulnerable() ? 1 : 0));
						updatesMain.add((byte) playerNeedingAppearanceUpdate.getGroupID());
						updatesMain.add((int) playerNeedingAppearanceUpdate.getIcon());
					}
				}

				if (isCustomClient) {
					// Non authentic type 10. Plays a client-side visual effect over the target.
					CombatEffect combatEffect;
					while ((combatEffect = combatEffectsNeedingDisplayed.poll()) != null) {
						updatesMain.add((short) combatEffect.getTarget().getIndex());
						updatesMain.add((byte) 10);
						if (combatEffect.getHeldLayer() != 0 && Projectile.supportsRangedPoses(player.getClientVersion())) {
							updatesMain.add((byte) (CombatEffect.THROW_POSE_BASE + combatEffect.getEffectType() - CombatEffect.ATTACK_POSE_BASE));
							updatesMain.add((short) combatEffect.getHeldLayer());
						} else {
							updatesMain.add((byte) combatEffect.getEffectType());
						}
					}

					// Non authentic type 11. Source-specific damage/healing indicators for custom clients.
					HitSplat hitSplat;
					while ((hitSplat = hitSplatsNeedingDisplayed.poll()) != null) {
						updatesMain.add((short) hitSplat.getIndex());
						updatesMain.add((byte) 11);
						updatesMain.add((byte) hitSplat.getType());
						updatesMain.add((byte) hitSplat.getAmount());
						updatesMain.add((byte) hitSplat.getCurHits());
						updatesMain.add((byte) hitSplat.getMaxHits());
					}

                    Player phased;
                    while((phased=phaseFlags.poll())!=null) {
                        updatesMain.add((short)phased.getIndex());
                        updatesMain.add((byte)com.openrsc.server.net.rsc.ClericBlessingContract.PLAYER_PHASE_UPDATE);
                        updatesMain.add((byte)(com.openrsc.server.model.combat.NonCorporealState.isActive(phased)?1:0));
                    }

					// Non authentic type 9. In authentic network protocol, this information is just in type 2.
					HpUpdate playerNeedingHpUpdate;
					while ((playerNeedingHpUpdate = playersNeedingHpUpdate.poll()) != null) {
						updatesMain.add((short) playerNeedingHpUpdate.getIndex());
						updatesMain.add((byte) 9);
						updatesMain.add((byte) playerNeedingHpUpdate.getCurHits());
						updatesMain.add((byte) playerNeedingHpUpdate.getMaxHits());
					}
				}

				mainStruct.info = updatesMain;
				altStruct.info = updatesAlt;
				if (updatesMain.size() > 0 ) {
					tryFinalizeAndSendPacket(OpcodeOut.SEND_UPDATE_PLAYERS, mainStruct, player);
				}
				if (updatesAlt.size() > 0) {
					tryFinalizeAndSendPacket(OpcodeOut.SEND_UPDATE_PLAYERS_RETRO, altStruct, player);
				}
			}
		}
	}

	protected boolean updateGameObjects(
		final Player playerToUpdate,
		final Collection<GameObject> visibleSceneryObjects,
		final boolean sendLegacyStaticScenePackets) {
		boolean changed = false;

		GameObjectsUpdateStruct struct = new GameObjectsUpdateStruct();
		List<GameObjectLoc> objectLocs = new ArrayList<>(playerToUpdate.getLocalGameObjects().size() + visibleSceneryObjects.size());

		for (final Iterator<GameObject> it$ = playerToUpdate.getLocalGameObjects().iterator(); it$.hasNext(); ) {
			final GameObject o = it$.next();
			final int offsetX = o.getX() - playerToUpdate.getX();
			final int offsetY = o.getY() - playerToUpdate.getY();
			if (!isWithinAuthoritativeSceneWindow(playerToUpdate, o)
				|| !isSceneDeltaSafeOffset(offsetX, offsetY)
				|| o.isRemoved()
				|| o.isInvisibleTo(playerToUpdate)) {
				if (isSignedByteOffset(offsetX, offsetY)) {
					objectLocs.add(new GameObjectLoc(60000, offsetX, offsetY, o.getDirection(), 0));
				}
				it$.remove();
				changed = true;
			}
		}

		// Add scenery
		for (final GameObject newObject : visibleSceneryObjects) {
			boolean skipAdd = newObject.isRemoved() ||
				newObject.isInvisibleTo(playerToUpdate) ||
				newObject.getType() != 0 ||
				playerToUpdate.getLocalGameObjects().contains(newObject);
			if (!playerToUpdate.isUsingCustomClient()) {
				// Honestly don't think this does anything because the scenery isn't iterated over in the view anyway
				// TODO: funny behaviour where if a rock is mined > 16 tiles from you, it can be removed but not replaced until you get closer.
				skipAdd |= !playerToUpdate.within4GridRange(newObject);
			} else {
				skipAdd |= !isWithinAuthoritativeSceneWindow(
					playerToUpdate, newObject);
			}
			if (skipAdd) {
				continue;
			}

			final int offsetX = newObject.getX() - playerToUpdate.getX();
			final int offsetY = newObject.getY() - playerToUpdate.getY();
			if (!isSceneDeltaSafeOffset(offsetX, offsetY)) {
				continue;
			}

			final int newObjectId = retroRockConverter(playerToUpdate, newObject.getLoc());

			objectLocs.add(new GameObjectLoc(newObjectId, offsetX, offsetY, newObject.getDirection(), 0));
			playerToUpdate.getLocalGameObjects().add(newObject);
			changed = true;
		}
		struct.objects = objectLocs;
		if (!objectLocs.isEmpty()) {
			if (sendLegacyStaticScenePackets) {
				tryFinalizeAndSendPacket(OpcodeOut.SEND_SCENERY_HANDLER, struct, playerToUpdate);
			} else {
				getServer().addSuppressedLegacyStaticSceneMetrics(false, objectLocs.size());
			}
		}
		return changed;
	}

	// Rocks should not have their appearances changed prior to client 157 which introduced fatigue & mining improvements
	private int retroRockConverter(Player playerToUpdate, GameObjectLoc curSceneryLoc) {
		int permId = curSceneryLoc.perm_id;
		int curId = curSceneryLoc.id;
		if (curId == SceneryId.ROCK_GENERIC.id()) {
			if (permId != SceneryId.ROCK_GENERIC.id()) {
				if (playerToUpdate.getClientVersion() < 157) {
					return permId;
				}
			}
		}
		return curId;
	}

	protected boolean updateGroundItems(final Player playerToUpdate, final Collection<GroundItem> visibleGroundItems) {
		boolean changed = false;

		GroundItemsUpdateStruct struct = new GroundItemsUpdateStruct();
		List<ItemLoc> itemLocs = new ArrayList<>(playerToUpdate.getLocalGroundItems().size() + visibleGroundItems.size());

		for (final Iterator<GroundItem> it$ = playerToUpdate.getLocalGroundItems().iterator(); it$.hasNext(); ) {
			final GroundItem groundItem = it$.next();
			final int offsetX = (groundItem.getX() - playerToUpdate.getX());
			final int offsetY = (groundItem.getY() - playerToUpdate.getY());

			if (!isWithinAuthoritativeSceneWindow(
					playerToUpdate, groundItem)
				|| !isSceneDeltaSafeOffset(offsetX, offsetY)
				|| groundItem.isRemoved()
				|| groundItem.isInvisibleTo(playerToUpdate)) {
				if (isSignedByteOffset(offsetX, offsetY)) {
					itemLocs.add(new ItemLoc(groundItem.getID() + 32768, offsetX, offsetY, groundItem.getAmount(), 0,
						groundItem.getNoted() && getServer().getConfig().WANT_BANK_NOTES ? 1 : 0));
				}
				it$.remove();
				changed = true;
			}
		}

		for (final GroundItem groundItem : visibleGroundItems) {
			if (!isWithinAuthoritativeSceneWindow(
					playerToUpdate, groundItem) || groundItem.isRemoved()
				|| groundItem.isInvisibleTo(playerToUpdate)
				|| playerToUpdate.getLocalGroundItems().contains(groundItem)) {
				continue;
			}
			final int offsetX = groundItem.getX() - playerToUpdate.getX();
			final int offsetY = groundItem.getY() - playerToUpdate.getY();
			if (!isSceneDeltaSafeOffset(offsetX, offsetY)) {
				continue;
			}
			itemLocs.add(new ItemLoc(groundItem.getID(), offsetX, offsetY, groundItem.getAmount(), 0,
				groundItem.getNoted() && getServer().getConfig().WANT_BANK_NOTES ? 1 : 0));
			playerToUpdate.getLocalGroundItems().add(groundItem);
			changed = true;
		}
		struct.objects = itemLocs;
		if (!itemLocs.isEmpty()) {
			tryFinalizeAndSendPacket(OpcodeOut.SEND_GROUND_ITEM_HANDLER, struct, playerToUpdate);
		}
		return changed;
	}

	protected boolean updateWallObjects(
		final Player playerToUpdate,
		final Collection<GameObject> visibleWallObjects,
		final boolean sendLegacyStaticScenePackets) {
		boolean changed = false;

		GameObjectsUpdateStruct struct = new GameObjectsUpdateStruct();
		List<GameObjectLoc> objectLocs = new ArrayList<>(playerToUpdate.getLocalWallObjects().size() + visibleWallObjects.size());

		// remove all boundaries that need to be removed
		for (final Iterator<GameObject> it$ = playerToUpdate.getLocalWallObjects().iterator(); it$.hasNext(); ) {
			final GameObject o = it$.next();
			final int offsetX = o.getX() - playerToUpdate.getX();
			final int offsetY = o.getY() - playerToUpdate.getY();
			if (!isWithinAuthoritativeSceneWindow(playerToUpdate, o)
				|| !isSceneDeltaSafeOffset(offsetX, offsetY)
				|| o.isRemoved()
				|| o.isInvisibleTo(playerToUpdate)) {
				if (isSignedByteOffset(offsetX, offsetY)) {
					if (!playerToUpdate.isUsingCustomClient()) {
						// The authentic server does not really send removals for boundaries.
						// The client is able to handle having boundaries overwritten by new boundaries, but
						// it doesn't correctly handle having boundaries outright removed.
						//
						// The RSC server may have sent proper removals at one time, the structure is there in the client,
						// but in 2018, the server does something which confuses me, and it should be considered a bug in the server.
						//
						// Sometimes when adding a boundary, it will send a removal for some unrelated coordinate first.
						// The coordinate it specifies for boundary removal *does not* have a boundary at that location.
						// If it did have a boundary, it would cause erroneous extraneous removals of nearby boundaries.
						// I haven't spent a lot of time looking at it to discern any further pattern, if there is one. Sorry.
						//
						// TODO: determine the pattern that the server uses to send its buggy "random" boundary removal instructions
						// Until this is implemented, the server will not be 100% authentic to 2018 RSC.
						// (Also, removals & additions are intertwined, not in a removal block & addition block, as structured here)
						//
						// I went through the effort of writing code in the RSCMinus scraper to check if the boundary removal command
						// *ever* successfully removed a boundary.
						// ...
						// **It never does.**
						// ...
						// Because X & Y coordinates never match with the coordinate of a boundary that has been added,
						// all instances where 0xFF removal are invoked are effectively NO-OPs.
						// Therefore, no buggy behaviour from omitting the ability to remove boundaries should arise.

                        /* RSC235 Compatible removal code, shouldn't be used
                        packet.writeByte(0xFF);
                        packet.writeByte(offsetX);
                        packet.writeByte(offsetY);
                        */

						/* Addendum - code is identical for pre-233 mudclients
						 * removal code likely was not used either
						 * */

					} else {
						objectLocs.add(new GameObjectLoc(60000, offsetX, offsetY, o.getDirection(), 1));
					}
				}
				it$.remove();
				changed = true;
			}
		}

		// add all new boundaries to be added
		for (final GameObject newObject : visibleWallObjects) {
			if (!isWithinAuthoritativeSceneWindow(
					playerToUpdate, newObject) || newObject.isRemoved()
				|| newObject.isInvisibleTo(playerToUpdate) || newObject.getType() != 1
				|| playerToUpdate.getLocalWallObjects().contains(newObject)) {
				continue;
			}

			final int offsetX = newObject.getX() - playerToUpdate.getX();
			final int offsetY = newObject.getY() - playerToUpdate.getY();
			if (!isSceneDeltaSafeOffset(offsetX, offsetY)) {
				continue;
			}
			objectLocs.add(new GameObjectLoc(newObject.getID(), offsetX, offsetY, newObject.getDirection(), 1));
			playerToUpdate.getLocalWallObjects().add(newObject);
			changed = true;
		}
		struct.objects = objectLocs;
		if (!objectLocs.isEmpty()) {
			if (sendLegacyStaticScenePackets) {
				tryFinalizeAndSendPacket(OpcodeOut.SEND_BOUNDARY_HANDLER, struct, playerToUpdate);
			} else {
				getServer().addSuppressedLegacyStaticSceneMetrics(true, objectLocs.size());
			}
		}
		return changed;
	}

	private boolean shouldSendLegacyStaticScenePackets(final Player player, final boolean staticSceneScanSkipped) {
		if (!player.isUsingCustomClient() || !getServer().getConfig().WANT_SYNC_SCENE_BASELINE) {
			return true;
		}
		return !staticSceneScanSkipped;
	}

	protected void sendAppearanceKeepalive(final Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_APPEARANCE_KEEPALIVE, struct, player);
	}

	private boolean isSignedByteOffset(final int offsetX, final int offsetY) {
		return offsetX >= Byte.MIN_VALUE && offsetX <= Byte.MAX_VALUE
			&& offsetY >= Byte.MIN_VALUE && offsetY <= Byte.MAX_VALUE;
	}

	/**
	 * Keeps one encodable tile of headroom at every legacy scene edge. Ordinary
	 * one-tile movement can therefore retire an object with a final signed-byte
	 * delta instead of silently losing removal authority at +128 or -129.
	 * Larger jumps are reconciled by the exact-context scene fence.
	 */
	private boolean isSceneDeltaSafeOffset(
		final int offsetX,
		final int offsetY) {
		return offsetX > Byte.MIN_VALUE && offsetX < Byte.MAX_VALUE
			&& offsetY > Byte.MIN_VALUE && offsetY < Byte.MAX_VALUE;
	}

	public final long updateWorld() {
		return getServer().bench(() -> getServer().getWorld().run());
	}

	public final long updateClient(final Player player) {
		return getServer().bench(() -> {
			sendUpdatePackets(player, true);
		});
	}

	public final long doCleanup() { // it can do the teleport at this time.
		return getServer().bench(() -> {
			World world = getServer().getWorld();
			world.getPlayers().forEachLive(Player::resetAfterUpdate);
			world.getNpcs().forEachLive(Npc::resetAfterUpdate);
		});
	}

	public final long executeWalkToActions(final Player player) {
		return getServer().bench(() -> {
			if (player.getWalkToAction() != null) {
				if (player.getWalkToAction().shouldExecute()) {
					player.getWalkToAction().execute();
				}
			}
		});
	}

	public final long processNpcs() {
		return getServer().bench(() -> {
			final boolean shouldUpdatePosition = !getServer().getConfig().WANT_CUSTOM_WALK_SPEED;
			final EntityList<Npc> npcs = getServer().getWorld().getNpcs();
			final boolean hasPlayers = getServer().getWorld().getPlayers().size() > 0;
			if (!getServer().isFoundationBenchmarkNpcProfilingEnabled()) {
				npcs.forEachLive(n -> {
					try {
						if (n.isUnregistering()) {
							getServer().getWorld().unregisterNpc(n);
							return;
						}
						if (shouldThrottleIdleNpc(n)) {
							getServer().incrementLastNpcIdleThrottleSkipped();
							return;
						}

						// NPC behavior stays on the game tick. Custom walking only changes movement cadence.
						if (shouldUpdatePosition) {
							n.updatePosition(hasPlayers);
						} else {
							n.updateBehavior(hasPlayers);
						}
					} catch (final Exception e) {
						LOGGER.error("Error while updating " + n + " at position " + n.getLocation() + " loc: " + n.getLoc());
						LOGGER.catching(e);
					}
				});
				return;
			}

			final long[] unregisterDuration = new long[1];
			final long[] behaviorDuration = new long[1];
			final long[] movementDuration = new long[1];
			npcs.forEachLive(n -> {
				try {
					if (n.isUnregistering()) {
						unregisterDuration[0] += getServer().bench(() -> getServer().getWorld().unregisterNpc(n));
						return;
					}
					if (shouldThrottleIdleNpc(n)) {
						getServer().incrementLastNpcIdleThrottleSkipped();
						return;
					}

					// NPC behavior stays on the game tick. Custom walking only changes movement cadence.
					behaviorDuration[0] += getServer().bench(() -> n.updateBehavior(hasPlayers));
					if (!shouldUpdatePosition) {
						return;
					}
					movementDuration[0] += getServer().bench(n::updateMovementOnly);
				} catch (final Exception e) {
					LOGGER.error("Error while updating " + n + " at position " + n.getLocation() + " loc: " + n.getLoc());
					LOGGER.catching(e);
				}
			});
			getServer().incrementLastProcessNpcUnregisterDuration(unregisterDuration[0]);
			getServer().incrementLastProcessNpcBehaviorDuration(behaviorDuration[0]);
			getServer().incrementLastProcessNpcMovementDuration(movementDuration[0]);
		});
	}

	private boolean shouldThrottleIdleNpc(final Npc npc) {
		if (!getServer().getConfig().WANT_NPC_IDLE_TICK_THROTTLE) {
			return false;
		}
		if (isActiveNpc(npc)) {
			return false;
		}

		final int interval = Math.max(1, getServer().getConfig().NPC_IDLE_TICK_THROTTLE_INTERVAL);
		return Math.floorMod(getServer().getCurrentTick() + npc.getIndex(), interval) != 0;
	}

	private boolean isActiveNpc(final Npc npc) {
		return npc.isRemoved()
			|| npc.isRespawning()
			|| npc.isBusy()
			|| npc.isUnregistering()
			|| npc.inCombat()
			|| npc.isHostile()
			|| npc.isFollowing()
			|| !npc.finishedPath()
			|| npc.getInteractingPlayer() != null
			|| npc.getPlayerWantsNpc();
	}

	/**
	 * Updates the messages queues for each player
	 */
	public final long processMessageQueue(final Player player) {
		return getServer().bench(() -> {
			final PrivateMessage pm = player.getNextPrivateMessage();
			if (pm != null) {
				Player affectedPlayer = getServer().getWorld().getPlayer(pm.getFriend());
				if (affectedPlayer != null) {
					boolean blockAll = affectedPlayer.getSettings().getPrivacySetting(PlayerSettings.PRIVACY_BLOCK_PRIVATE_MESSAGES, affectedPlayer.isUsingCustomClient())
						== PlayerSettings.BlockingMode.All.id();
					boolean blockNone = affectedPlayer.getSettings().getPrivacySetting(PlayerSettings.PRIVACY_BLOCK_PRIVATE_MESSAGES, affectedPlayer.isUsingCustomClient())
						== PlayerSettings.BlockingMode.None.id();
					if (!player.getSocial().isFriendsWith(affectedPlayer.getUsernameHash()) && !player.isPlayerMod()) {
						player.message("Unable to send message - player not on your friendlist.");
					} else if (((affectedPlayer.getSocial().isFriendsWith(player.getUsernameHash()) && !blockAll) || blockNone)
						&& !affectedPlayer.getSocial().isIgnoring(player.getUsernameHash()) || player.isMod()) {
						ActionSender.sendPrivateMessageSent(player, affectedPlayer.getUsernameHash(), pm.getMessage(), false);
						ActionSender.sendPrivateMessageReceived(affectedPlayer, player, pm.getMessage(), false);
					} else if (player.getClientVersion() <= 204) {
						player.playerServerMessage(MessageType.PRIVATE_SEND,"@cya@" + DataConversions.hashToUsername(pm.getFriend()) + " is offline or has privacy mode enabled");
					}

					player.getWorld().getServer().getGameLogger().addQuery(new PMLog(player.getWorld(), player.getUsername(), pm.getMessage(),
						DataConversions.hashToUsername(pm.getFriend())));
				} else {
					// player not online
					if (pm.getFriend() >= 0L) {
						processOfflinePrivateMessageLookup(player, pm);
					}
				}
			}

			if (player.requiresOfferUpdate()) {
				ActionSender.sendTradeItems(player);
				player.setRequiresOfferUpdate(false);
			}
		});
	}

	private void processOfflinePrivateMessageLookup(final Player player, final PrivateMessage privateMessage) {
		final GameDatabase database = player.getWorld().getServer().getDatabase();
		final DatabaseLookupResult<Integer> recipientLookup = DatabaseLookupResult.resolve(
			() -> database.playerIdFromUsername(DataConversions.hashToUsername(privateMessage.getFriend())),
			playerId -> playerId != null && playerId >= 0
		);

		if (recipientLookup.isFound()) {
			if (player.getClientVersion() <= 204) {
				player.playerServerMessage(
					MessageType.PRIVATE_SEND,
					"@cya@" + DataConversions.hashToUsername(privateMessage.getFriend())
						+ " is offline or has privacy mode enabled"
				);
			} else {
				player.message("Unable to send message - player unavailable.");
			}
			return;
		}

		if (recipientLookup.isNotFound()) {
			player.message("Unable to send message - unknown player.");
			return;
		}

		LOGGER.error(
			"Database lookup failed during offline private-message recipient check "
				+ "(databaseType={}, exceptionType={}, origin={})",
			database.getClass().getSimpleName(),
			recipientLookup.getFailureType(),
			recipientLookup.getFailureOrigin()
		);
		player.message("Unable to send message right now. Please try again later.");
	}

	/**
	 * Update the position of players, and check if who (and what) they are
	 * aware of needs updated
	 */
	public final long movePlayer(final Player player) {
		return getServer().bench(() -> {

			if (player.isUnregistering() && player.isLoggedIn()) {
				return;
			}

			// Only do the walking tick here if the Players' walking tick matches the game tick
			if(!getServer().getConfig().WANT_CUSTOM_WALK_SPEED) {
				player.updatePosition();
			}

			// TODO: maybe not this here, but maybe it's fine
			if (player.getUpdateFlags().hasAppearanceChanged()) {
				player.incAppearanceID();
			}
		});
	}

	public long executePidlessCatching() {
		return getServer().bench(() -> {
			if (getServer().getConfig().PIDLESS_CATCHING) {
				// Executed after all players have moved, we check a second time this tick
				// if the higher pid player is now close enough to catch the lower pid player.
				for (final Player player : getServer().getWorld().getPlayers()) {
					if (player.getWalkToAction() != null) {
						if (player.getWalkToAction().isPvPAttack()) {
							if (player.getWalkToAction().shouldExecute()) {
								player.getWalkToAction().execute();
							}
						}
					}
				}
			}
		});
	}
}
