package com.openrsc.client.entityhandling;

/** Owner-approved artwork fixtures; not production Slayer combat definitions. */
public enum SlayerMovementPreview {
	GIANT_FROG(863, "Giant frog", "giant-frog", 100, 100, 100, 100, 100, 100),
	COCKATRICE(864, "Cockatrice", "cockatrice", 100, 100, 100, 100, 100, 100),
	BANSHEE(865, "Banshee", "banshee", 100, 100, 100, 100, 100),
	NAGA(866, "Naga", "naga", 100, 100, 100, 100, 100, 100, 128),
	TERROR_DOG(867, "Terror dog", "terror-dog", 100, 100, 100, 100, 100, 100),
	BLOODVELD(868, "Bloodveld", "bloodveld", 120, 120, 120, 120, 120, 120, 220),
	DARK_BEAST(869, "Dark beast", "dark-beast", 120, 120, 120, 120, 120, 120, 120),
	ABYSSAL_DEMON(870, "Abyssal demon", "abyssal-demon", 100, 100, 100, 100, 100, 112, 144),
	MYSTIC_BLUE_DRAGON(895, "Mystic Blue Dragon", "mystic-blue-dragon", 226, 226, 226, 226, 226, 335, 335),
    FROST_SPECTER(894, "Frost Specter", "frost-specter", 72, 72, 72, 72, 72, 176, 100, 100),
    ICE_FIEND(893, "Ice Fiend", "ice-fiend", 106, 106, 106, 106, 106, 106, 106),
    STIRGE(882, "Stirge", "stirge", 210, 210, 210, 210, 210, 210),
	RED_ONI(940, "Red Oni", "oni-red", 106, 106, 106, 106, 106, 182, 182),
	RAIJU(941, "Raiju", "raiju", 130, 130, 130, 130, 130, 138, 138),
	BLUE_ONI(942, "Blue Oni", "oni-blue", 106, 106, 106, 106, 106, 182, 182),
	SHUTEN_DOJI(943, "Shuten-doji", "shuten-doji", 226, 226, 226, 226, 226, 308, 308, 308);

	public final int npcId;
	public final String displayName;
	public final String assetName;
	private final int[] columns;
	private static final SlayerMovementPreview[] LOOKUP = values();

	SlayerMovementPreview(int npcId, String displayName, String assetName, int... columns) {
		this.npcId = npcId;
		this.displayName = displayName;
		this.assetName = assetName;
		this.columns = columns;
	}

	public String animationName() { return "slayer-preview-" + assetName; }
	public boolean combatEnabled() { return true; }
	public boolean easternCavern() {
		return this == RED_ONI || this == BLUE_ONI || this == RAIJU || this == SHUTEN_DOJI;
	}
	public int loadedFrameCount() {
		if (this == SHUTEN_DOJI) return 24;
		if (this == MYSTIC_BLUE_DRAGON || this == RED_ONI || this == BLUE_ONI || this == RAIJU) return 21;
		if (this == FROST_SPECTER) return 23;
		return this == ICE_FIEND || this == NAGA || this == BLOODVELD || this == DARK_BEAST || this == ABYSSAL_DEMON ? 21 : 18;
	}
	public int projectileAttackFrame(long elapsed) {
		if (this == FROST_SPECTER) return 18 + (int)(elapsed / 120);
		return (this == MYSTIC_BLUE_DRAGON || this == ICE_FIEND || this == NAGA || this == BLOODVELD ? 18 : 15) + (int) (elapsed / 200); }
	/** Banshee has fifteen approved frames: reuse its side poses for both attack modes. */
	public orsc.graphics.two.SpriteArchive.Entry withCombatFrames(orsc.graphics.two.SpriteArchive.Entry source) {
		if (this != BANSHEE || source == null || source.getFrames().length != 15) return source;
		orsc.graphics.two.SpriteArchive.Entry result = new orsc.graphics.two.SpriteArchive.Entry(
			source.getID(), source.getType(), source.getLayer(), 18);
		for (int i = 0; i < 18; i++) result.getFrames()[i] = source.getFrames()[i < 15 ? i : i - 9].clone();
		return result;
	}
	public int[] columnWidths() { return columns.clone(); }
	public int frameHeight() {
		if (this == SHUTEN_DOJI) return 181;
		if (this == RED_ONI || this == BLUE_ONI) return 140;
		if (this == RAIJU) return 99;
		return this == MYSTIC_BLUE_DRAGON ? 163 : this == FROST_SPECTER ? 130 : this == ICE_FIEND ? 101 : this == STIRGE ? 160 : this == ABYSSAL_DEMON ? 112 : this == BLOODVELD || this == DARK_BEAST ? 110 : 100; }
	// The boss uses 5.25 world units per native pixel. Keep each actor at one scale across directions.
	public int cameraWidth() { return this == MYSTIC_BLUE_DRAGON ? 1187 : this == STIRGE ? 315 : columns[0] * 12 / 5; }
	public int cameraHeight() { return this == MYSTIC_BLUE_DRAGON ? 855 : this == STIRGE ? 240 : frameHeight() * 12 / 5; }

	public int movementFrame(int stepFrame, int walkModel, boolean moving) {
		if (!moving) return 0;
		int phase = Math.max(0, stepFrame) / Math.max(1, walkModel);
		// Frog: crouch -> kick -> land. Others: idle -> left -> idle -> right.
		if (this == FROST_SPECTER) return 1 + phase % 2;
		if (this == GIANT_FROG) return phase % 3;
		int beat = phase % 4;
		return beat == 1 ? 1 : beat == 3 ? 2 : 0;
	}

	public static SlayerMovementPreview forNpc(int id) {
		for(SlayerMovementPreview preview:LOOKUP)if(preview.npcId==id)return preview;
        return null;
	}

	public static boolean isAnimation(String name) {
		for (SlayerMovementPreview preview : LOOKUP) {
			if (preview.animationName().equalsIgnoreCase(name)) return true;
		}
		return false;
	}
}
