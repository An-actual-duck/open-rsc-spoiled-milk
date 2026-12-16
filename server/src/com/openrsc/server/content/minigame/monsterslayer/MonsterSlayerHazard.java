package com.openrsc.server.content.minigame.monsterslayer;

/** Explicit preparation hazards attached to a Slayer task definition. */
public enum MonsterSlayerHazard {
	DESERT_HEAT,
	WILDERNESS,
	PRAYER_DRAIN,
	POISON,
	DRAGON_FIRE,
	FROG_SPIT,
	STONY_GLARE,
	BANSHEE_WAIL,
	FEEDING_FRENZY,
	MARKED_LIGHTNING,
	STICKY_FLESH,
    BLOOD_DRINKING,
	// Strategy-only entries: these do not require a gimmick consumable.
	NAGA_STRATEGY,
	BLOODVELD_STRATEGY,
	BALROG,
	ELDER_DRAGON,
	ICE_FIEND_CHILL,
	MYSTIC_BLUE_DRAGON;

	/** Short, mechanically specific preparation lines, also used on active-task reminders. */
	public String[] getPreparationLines() {
		switch (this) {
		case BALROG: return new String[] {
			"Use the Dwarven Mine ladder after rescuing the dwarven youth.",
			"Bring strong magic defense and plenty of food. Its magic splashes nearby players."
		};
		case MYSTIC_BLUE_DRAGON: return new String[] {
			"Bring an anti-dragon breath shield and strong magic defense.",
			"Its ice magic reaches four tiles in every direction.",
			"Spread out. Its frost breath also hits anyone next to its target and slows attacks for 30 seconds."
		};
		case ELDER_DRAGON: return new String[] {
			"The elite Mining Guild area requires level 80 Mining.",
			"Bring dragonfire protection, food and poison treatment. Watch for its area attacks."
		};
		case FROG_SPIT: return new String[] {
			"Bring Slime Solvent to stop Slimy Spit from blocking your attacks.",
			"Bring an antidote for its poison as well."
		};
		case ICE_FIEND_CHILL: return new String[] {
			"Attacking an Ice Fiend gives you Fiend's Chill for 30 seconds.",
			"It delays attacks by five ticks and dispels thawing potions.",
			"Hot cocoa clears Fiend's Chill and protects you for 10 minutes."
		};
		case BLOOD_DRINKING: return new String[] {
            "Spray Bug Off to prevent Stirge Bites for ten minutes.",
            "Their wounds grow worse with each hit, and they drink the blood to heal.",
            "Melee and magic get through their defenses more easily than ranged attacks."
        };
        case STONY_GLARE: return new String[] {
			"Use Eye Drops to prevent Stony Glare from freezing you and stopping your attacks."
		};
		case BANSHEE_WAIL: return new String[] {
			"Insert Wax earplugs before fighting. They dissolve after ten minutes.",
			"Banshee Wail is deadly without them, whether she attacks up close or with magic."
		};
		case FEEDING_FRENZY: return new String[] {
			"Scatter Dog Treats before fighting to prevent Feeding Frenzy for ten minutes.",
			"Nearby terror dogs add extra bites, so packs are dangerous without treats."
		};
		case MARKED_LIGHTNING: return new String[] {
			"Bring Static discharge wipes. Use one to clear Static Charge.",
			"Running away will not remove the mark.",
			"One wipe clears all your current marks, but a later charge needs another wipe."
		};
		case STICKY_FLESH: return new String[] {
			"Use Slime Solvent before fighting and bring spare doses.",
			"Each damaging hit wears five seconds off its protection.",
			"Without it, Sticky Flesh stops you moving, fighting or using items.",
			"Bring a melee weapon; its magic and ranged defenses are very high."
		};
		case NAGA_STRATEGY: return new String[] {
			"Bring food for its paired sword strikes. Melee gets through its defenses best.",
			"Fighting at a distance avoids the paired strikes while it throws swords and closes in."
		};
		case BLOODVELD_STRATEGY: return new String[] {
			"Bring food; it heals itself by feeding on the damage it deals.",
			"Its tongue can pull you into melee, so do not rely on keeping your distance."
		};
		default: return new String[0];
		}
	}

	public static MonsterSlayerHazard fromKey(String key) {
		try {
			return valueOf(key);
		} catch (RuntimeException failure) {
			throw new IllegalArgumentException("Unknown Monster Slayer hazard: " + key, failure);
		}
	}
}
