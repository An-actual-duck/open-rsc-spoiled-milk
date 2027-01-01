package orsc;

import com.openrsc.client.entityhandling.defs.SpriteDef;

import orsc.enumerations.ORSCharacterDirection;

public final class ORSCharacter {
	private static final int BOW_RELEASE_TICK = 8;
	private int bowPoseTicks = -1;
	private int bowFacing;
	boolean shortbowShot;
	private int thrownLayer;

	boolean isShortbowShot() { return shortbowShot; }

	// Lower-view scratch slots alternate. Carry timing only for the same
	// continuous visual identity, never for a replacement at the same index.
	void inheritLowerPose(ORSCharacter old) {
		attackFacing = old == null ? null : old.attackFacing;
		shutenAction = old == null ? 0 : old.shutenAction;
		attackPoseStarted = old == null ? 0 : old.attackPoseStarted;
		thrownLayer = old == null ? 0 : old.thrownLayer;
		npcProjectileAttackStartedMillis = old == null ? 0 : old.npcProjectileAttackStartedMillis;
		bowPoseTicks = old == null ? -1 : old.bowPoseTicks;
		bowFacing = old == null ? 0 : old.bowFacing;
		shortbowShot = old != null && old.shortbowShot;
	}

	void startThrowPose(int facing, long now, int heldLayer) {
		startAttackPose(facing, now);
		thrownLayer = heldLayer;
	}

	int appearanceForAttack(int layer, long now) {
		// Once the item leaves the fingertips, the live equipment decides what remains.
		if (thrownLayer != 0 && (thrownLayer >>> 12) == layer && now - attackPoseStarted < 220 && attackFrame(now) != 0)
			return thrownLayer & 4095;
		return layerAnimation[layer];
	}
	boolean incomingBowArrow;
	SpellAnimation.Playback assignedProjectile, assignedEffect;
	boolean ownsProjectileVisual;

	void startBowShot(ORSCharacter target) {
		int x = Integer.compare(target.currentX, currentX);
		int z = Integer.compare(target.currentZ, currentZ);
		bowFacing = direction.rsDir & 7;
		for (int facing = 0; facing < 8; facing++) {
			ORSCharacterDirection candidate = ORSCharacterDirection.lookup(facing);
			if (candidate.x0 == x && candidate.z0 == z) {
				bowFacing = facing;
				break;
			}
		}
		bowPoseTicks = 0;
	}

	int bowShotFacing() { return bowFacing; }

	int bowShotFrame() {
		if (bowPoseTicks < 0) return -1;
		if (bowPoseTicks < 3) return 0;
		return bowPoseTicks < BOW_RELEASE_TICK ? 1 : 2;
	}

	void tickBowShot() {
		if (bowPoseTicks >= 0 && ++bowPoseTicks >= 15) bowPoseTicks = -1;
	}

	int visibleProjectileRange(int maximum) {
		if (!incomingBowArrow) return projectileRange;
		int flightTicks = maximum - BOW_RELEASE_TICK;
		if (projectileRange > flightTicks) return -1;
		return projectileRange * maximum / flightTicks;
	}

	private long attackPoseStarted;
	private int shutenAction;
	static final int SHUTEN_FIRE_BASE = 138, SHUTEN_DRINK_BASE = 146;

	void startShutenPose(int facing, long now, int action) {
		startAttackPose(facing, now);
		shutenAction = action;
	}

	// Three drawings per column. The fourth beat of the cast reuses its small flame.
	int shutenFrame(long now) {
		long t = now - attackPoseStarted;
		if (attackFacing == null || t < 0) return -1;
		if (shutenAction == 1) return t < 240 ? 18 : t < 380 ? 19 : t < 560 ? 20 : t < 700 ? 19 : -1;
		if (shutenAction == 2) return t < 200 ? 21 : t < 380 ? 22 : t < 620 ? 23 : -1;
		return t < 360 ? 15 + (int)(t / 120) : -1;
	}
	private ORSCharacterDirection attackFacing;

	void startAttackPose(int facing, long now) {
		thrownLayer = 0;
		shutenAction = 0;
		attackFacing = ORSCharacterDirection.lookup(8 + facing);
		attackPoseStarted = now;
	}

	int dragonBreathFrame(long now) {
		long elapsed = now - attackPoseStarted;
		return attackFacing != null && elapsed >= 0 && elapsed < 600 ? 15 + (int)(elapsed / 200) : -1;
	}

	boolean specterSwingActive(long now) {
		return attackFacing != null && now >= attackPoseStarted && now - attackPoseStarted < 360;
	}

	int attackFrame(long now) {
		long elapsed = now - attackPoseStarted;
		if (attackFacing == null || elapsed < 0 || elapsed >= 360) return 0;
		if (npcId == com.openrsc.client.entityhandling.SlayerMovementPreview.FROST_SPECTER.npcId) return (int) (elapsed / 120);
		// The fiend's claw trail has a one-way follow-through, never rewind the rake.
		if (npcId == com.openrsc.client.entityhandling.SlayerMovementPreview.ICE_FIEND.npcId)
			return elapsed < 160 ? 1 : 2;
		return elapsed < 60 || elapsed >= 220 ? 1 : 2;
	}

	ORSCharacterDirection attackDirection(long now) {
		if (npcId == com.openrsc.client.entityhandling.SlayerMovementPreview.SHUTEN_DOJI.npcId)
			return shutenFrame(now) >= 0 ? attackFacing : direction;
		if (npcId == com.openrsc.client.entityhandling.SlayerMovementPreview.MYSTIC_BLUE_DRAGON.npcId)
			return dragonBreathFrame(now) >= 0 ? attackFacing : direction;
		if (npcId == com.openrsc.client.entityhandling.SlayerMovementPreview.FROST_SPECTER.npcId)
			return specterSwingActive(now) ? attackFacing : direction;
		return attackFrame(now) != 0 ? attackFacing : direction;
	}

	public long npcProjectileAttackStartedMillis;
	public int darkBeastPose;
	public int abyssalPoseCode;
	public long abyssalPoseStartedMillis, abyssalPoseExpiresMillis;
	public long darkBeastPoseExpiresMillis;
	public static final int HIT_SPLAT_STANDARD = 0;
	public static final int HIT_SPLAT_POISON = 1;
	public static final int HIT_SPLAT_ARMOR_PROC = 2;
	public static final int HIT_SPLAT_HEAL = 3;
	public static final int HIT_SPLAT_SUMMON = 4;
	public static final int HIT_SPLAT_RECOIL = 5;
	public static final int HIT_SPLAT_BURN = 6;
	public static final int HIT_SPLAT_RANGED = 7;
	public static final int HIT_SPLAT_MAGIC = 8;
	public static final int HIT_SPLAT_BLEED = 9;
	public static final int HIT_SPLAT_COUNT = 10;
	public static final int HIT_SPLAT_TIMEOUT = 200;

	public String accountName;
	public int animationNext;
	public int attackingNpcServerIndex = 0;
	public int attackingPlayerServerIndex = 0;
	public int bubbleItem;
	public int bubbleTimeout = 0;
	public int colourBottom;
	public int colourHair;
	public int colourSkin;
	public int colourTop;
	public int combatTimeout = 0;
	// Allocated only for the local recipient, never for the 16K NPC registry.
	public ClericBuffPlayback clericBuffPlayback;
	// Lazy: no queue arrays are allocated for un-afflicted NPC registry slots.
	public ClericCursePlayback clericCursePlayback;
	public int combatEffectType = 0;
	public int combatEffectTime = 0;
	public int pendingCombatEffectType = 0;
	public boolean hasCombatEffectScreenAnchor = false;
	public int combatEffectScreenX = 0;
	public int combatEffectScreenY = 0;
	public int combatEffectScreenWidth = 0;
	public int combatEffectScreenHeight = 0;
	public boolean hasSceneScreenAnchor = false;
	public int sceneScreenCenterX = 0;
	public int sceneScreenCenterY = 0;
    public int sceneScreenHeight = 0;
	int healTimeout = 0;
	public int currentX;
	public int currentZ;
	public int damageTaken = 0;
	public final FloatingHitSplatState floatingHitSplats = new FloatingHitSplatState();
	public int skull = 0;
	public int wield = 0;
	public int wield2 = 0;
	int healTaken = 0;
	public String displayName;
	public int[] layerAnimation = new int[12];
	public int healthCurrent = 0;
	public int healthMax = 0;
	public SpriteDef incomingProjectileSprite;
	public int level = -1;
	public String message;
	public int messageTimeout = 0;
	public int waypointIndexNext;
	public int npcId;
	public int projectileRange = 0;
	public boolean projectileMirrored = false;
	public int projectileImpactId = -1;
	public int projectileImpactTime = 0;
	public int serverIndex;
	public int skullVisible = 0;
	int stepFrame;
	private long glideStart = -1, glideLastMove = -1;
	private static final int GLIDE_GAP_MS = 140;

	// Waypoints can run dry just before the next server step. Only an actual
	// displacement starts a glide, and diagonal moves advance the clock once.
	void recordSpecterMove(long now) {
		if (glideLastMove < 0 || now < glideLastMove || now-glideLastMove > GLIDE_GAP_MS)
			glideStart = now;
		glideLastMove = now;
	}

	int specterGlideFrame(long now, int walkModel) {
		boolean moving = glideLastMove >= 0 && now >= glideLastMove && now-glideLastMove <= GLIDE_GAP_MS;
		// Hold the last lean in a gap. One classic animation step is 20 ms.
		return com.openrsc.client.entityhandling.SlayerMovementPreview.FROST_SPECTER
			.movementFrame((int)((glideLastMove-glideStart)/20), walkModel, moving);
	}
	public int waypointIndexCurrent;
	public int[] waypointsX = new int[10];
	public int[] waypointsZ = new int[10];
	public long movementLastFrameMillis = 0L;
	public double movementPixelRemainder = 0.0D;
	public String clanTag;
	public String partyTag;
	public boolean isInvisible = false;
	public boolean isInvulnerable = false;
	public boolean suppressAttackOption = false;
	public boolean spiritSummon = false;
    public boolean nonCorporeal = false;
	int icon = 0;
	public int groupID = Group.DEFAULT_GROUP;
	ORSCharacterDirection direction = ORSCharacterDirection.NORTH;

	void rebaseMovementPosition(int offsetX, int offsetZ) {
		currentX -= offsetX;
		currentZ -= offsetZ;
		// The next unread waypoint can be above the write index when the ring wraps.
		for (int i = 0; i < waypointsX.length; i++) {
			waypointsX[i] -= offsetX;
			waypointsZ[i] -= offsetZ;
		}
	}

	public void setHitSplat(int type, int amount) {
        floatingHitSplats.typed(type, amount, FloatingHitSplatState.now());
    }

    public boolean hasActiveHitSplats() { return floatingHitSplats.isActive(); }

    public void tickHitSplats() { floatingHitSplats.advance(FloatingHitSplatState.now()); }

	public void clearTransientVisualState() {
		glideStart = glideLastMove = -1;
		attackFacing = null;
		thrownLayer = 0;
		shortbowShot = false;
		bowPoseTicks = -1;
		incomingBowArrow = false;
		assignedProjectile = null;
		assignedEffect = null;
		ownsProjectileVisual = false;
		if (clericBuffPlayback != null) clericBuffPlayback.clear();
		if (clericCursePlayback != null) clericCursePlayback.clear();
		bubbleItem = 0;
		bubbleTimeout = 0;
		combatTimeout = 0;
		combatEffectType = 0;
		combatEffectTime = 0;
		pendingCombatEffectType = 0;
		hasCombatEffectScreenAnchor = false;
		hasSceneScreenAnchor = false;
		damageTaken = 0;
		healTimeout = 0;
		healTaken = 0;
		message = null;
		messageTimeout = 0;
		projectileRange = 0;
		projectileMirrored = false;
		projectileImpactId = -1;
		projectileImpactTime = 0;
		incomingProjectileSprite = null;
		suppressAttackOption = false;
		spiritSummon = false;
        nonCorporeal = false;
		floatingHitSplats.clear();
	}

	// from com.openrsc.server.model.entity.player.Group.java

	private static final int OWNER = 0;
	private static final int ADMIN = 1;
	private static final int SUPER_MOD = 2;
	private static final int MOD = 3;
	private static final int DEV = 5;
	private static final int EVENT = 7;
	private static final int PLAYER_MOD = 8;
	private static final int TESTER = 9;
	private static final int USER = 10;

	public boolean isSuperMod() {
		return groupID == SUPER_MOD || isAdmin();
	}

	public boolean isMod() {
		return groupID == MOD || isSuperMod();
	}

	public boolean isDev() {
		return groupID == TESTER || groupID == DEV || isAdmin();
	}

	private boolean isEvent() {
		return groupID == EVENT || isMod() || isDev();
	}

	public boolean isOwner() {
		return groupID == OWNER;
	}

	public boolean isAdmin() {
		return groupID == ADMIN || isOwner();
	}

	public boolean isStaff() {
		return isEvent();
	}

	public String getStaffName() {
		return Group.getStaffPrefix(groupID) + displayName;
	}
}
