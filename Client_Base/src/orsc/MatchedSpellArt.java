package orsc;

import com.openrsc.client.model.Sprite;
import java.io.File;
import static com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.ICICLE_SHOT;
import static com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.ICE_FIEND;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static orsc.MatchedSpellArt.Role.*;

/** Source assignments for the established spell renderer. Keep its timing, anchors and compositing. */
final class MatchedSpellArt {
	enum Role { PROJECTILE, BEAM, IMPACT, ON_ENTITY }
	static final class Part {
		final SpellAnimation.Sheet sheet;
		final int size, playback;
		Part(SpellAnimation.Sheet sheet, int size, int playback) {
			this.sheet = sheet;
			this.size = size;
			this.playback = playback;
		}
	}
	private static final Map<Role, Map<Integer, Part[]>> assignments = new EnumMap<>(Role.class);
	private static final Map<Role, Map<Integer, Integer>> sizeOverrides = new EnumMap<>(Role.class);
	static {
		for (Role role : Role.values()) {
			assignments.put(role, new HashMap<>());
			sizeOverrides.put(role, new HashMap<>());
		}
		// hells-fire, lesser-demon-magic
		bind(ON_ENTITY, new int[]{1, 42},
			part("animation/pimen/Explosion VFX/Explosion VFX 15(32x32).png", 13, 1, 0, 13, 64));
		// hells-blaze, black-demon-magic
		bind(ON_ENTITY, new int[]{2, 45},
			part("animation/pimen/Explosion VFX/Explosion VFX 17(48x64).png", 11, 1, 0, 11, 64));
		// wind-slash
		bind(ON_ENTITY, new int[]{3},
			part("animation/pimen/Wind Effect 03/Slashes/Wind Slash 3.png", 6, 1, 0, 6, 64));
		// earth-burst
		bind(ON_ENTITY, new int[]{4},
			part("animation/pimen/Earth Effect 03/Earth Burst/Earth Burst (64x48).png", 13, 3, 0, 7, 64),
			part("animation/pimen/Earth Effect 03/Earth Burst/Earth Burst (64x48).png", 13, 3, 13, 10, 64),
			part("animation/pimen/Earth Effect 03/Earth Burst/Earth Burst (64x48).png", 13, 3, 26, 10, 64));
		// water-burst
		bind(ON_ENTITY, new int[]{5},
			part("animation/pimen/Water Effect 03/Water Burst/Burst Water -SpriteSheet.png", 4, 4, 0, 14, 64));
		// fire-claw
		bind(ON_ENTITY, new int[]{6},
			part("animation/pimen/Fire Effect 03/Fire Claw And Slashes/Fire Claw.png", 9, 1, 0, 9, 64));
		// wind-beam
		bind(ON_ENTITY, new int[]{7},
			part("animation/pimen/Wind Effect 03/Wind Beam/Wind Beam.png", 14, 1, 0, 14, 64));
		// earth-hammer
		bind(ON_ENTITY, new int[]{8},
			part("animation/pimen/Earth Effect 03/Earth Hammer/Earth Hammer (48x48).png", 5, 5, 0, 21, 64));
		// water-eruption, battle-mage-water
		bind(ON_ENTITY, new int[]{9, 49},
			part("animation/pimen/Water Effect 01/Water Effect SpriteSheet/Water Splash 01 - Spritesheet.png", 5, 4, 0, 20, 64));
		// explosion, fire-kin-magic
		bind(ON_ENTITY, new int[]{10, 55},
			part("animation/pimen/Explosion VFX/Explosion VFX 3(48x48).png", 13, 1, 0, 13, 64));
		// tornado, battle-mage-air
		bind(ON_ENTITY, new int[]{11, 47},
			part("animation/pimen/Wind Effect 03/Tornado/Tornado.png", 6, 3, 0, 5, 64),
			part("animation/pimen/Wind Effect 03/Tornado/Tornado.png", 6, 3, 6, 12, 64));
		// earth-impale
		bind(ON_ENTITY, new int[]{12},
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale1.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale2.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale3.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale4.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale5.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale6.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale7.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale8.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale9.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale10.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale11.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale12.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale13.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale14.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale15.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale16.png", 1, 1, 0, 1, 64),
			part("animation/pimen/Earth Effect 03/Impale/Earth Impale Separeted Frames/Earth Impale17.png", 1, 1, 0, 1, 64));
		// water-vortex
		bind(ON_ENTITY, new int[]{13},
			part("animation/pimen/Water Effect 2/Water Blast - Spritesheet/Water Blast - Start.png", 4, 3, 0, 12, 64),
			part("animation/pimen/Water Effect 2/Water Blast - Spritesheet/Water Blast - End.png", 3, 3, 0, 9, 64));
		// fire-pillar
		bind(ON_ENTITY, new int[]{14},
			part("animation/pimen/Fire Effect 03/Fire Beam/Fire Beam.png", 10, 1, 0, 10, 64));
		// hells-inferno
		bind(ON_ENTITY, new int[]{15},
			part("animation/pimen/Explosion VFX/Explosion VFX 1(32x32).png", 10, 1, 0, 9, 64));
		// lesser-heal
		bind(ON_ENTITY, new int[]{16},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 03.png", 16, 1, 0, 16, 64));
		// greater-heal
		bind(ON_ENTITY, new int[]{17},
			part("animation/pimen/buff n debuff vfx pack 07/Buff n Debuff P07 04.png", 19, 1, 0, 19, 64));
		// alchemy
		bind(ON_ENTITY, new int[]{18},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 09/Holy Effect 09(16x16).png", 12, 1, 0, 12, 32));
		// saradomin-strike
		bind(ON_ENTITY, new int[]{19},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 11/Dark VFX 11 (32x48).png", 14, 1, 0, 14, 64));
		// zamoraks-void
		bind(ON_ENTITY, new int[]{20},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 7/Dark VFX 7 Repeatable (48x48).png", 12, 1, 0, 12, 64),
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 7/Dark VFX 7 Ending (48x48).png", 17, 1, 0, 17, 64));
		// iban-blast
		bind(ON_ENTITY, new int[]{21},
			part("animation/pimen/Thunder Effect 03/Eletric Explosion(64x64)/Start Explosion wo blur.png", 13, 1, 0, 13, 64),
			part("animation/pimen/Thunder Effect 03/Eletric Explosion(64x64)/Explosion wo blur.png", 14, 1, 0, 14, 64));
		// eye-of-guthix
		bind(ON_ENTITY, new int[]{22},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 10/Dark VFX10 (48x48).png", 26, 1, 0, 26, 64));
		// zamoraks-apocolypse
		bind(ON_ENTITY, new int[]{23},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 4/Dark VFX 4 (48x56).png", 31, 1, 0, 31, 64));
		// saradomin-soul-slash
		bind(ON_ENTITY, new int[]{24},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 12/Dark VFX 12 (48x48).png", 13, 1, 0, 13, 64));
		// claw-of-guthix
		bind(ON_ENTITY, new int[]{25},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 6/Dark VFX 6 Diagonal (48x64).png", 16, 1, 0, 16, 64));
		// summon
		bind(ON_ENTITY, new int[]{26},
			part("animation/pimen/Wind Effect 03/Wind Buff/Wind buff.png", 20, 2, 0, 17, 64));
		// summon-combat
		bind(ON_ENTITY, new int[]{27},
			part("animation/pimen/Water Effect 03/Water Magic Circle/Water magic circle - SpriteSheet.png", 12, 3, 0, 12, 64),
			part("animation/pimen/Water Effect 03/Water Magic Circle/Water magic circle - SpriteSheet.png", 12, 3, 24, 10, 64));
		// summon-support
		bind(ON_ENTITY, new int[]{28},
			part("animation/pimen/Thunder Effect 03/Spell Circle (48X32)/Thunder Spell Circle w blur.png", 13, 3, 0, 12, 64),
			part("animation/pimen/Thunder Effect 03/Spell Circle (48X32)/Thunder Spell Circle w blur.png", 13, 3, 26, 13, 64),
			part("animation/pimen/Thunder Effect 03/Spell Circle (48X32)/Thunder Spell Circle w blur.png", 13, 3, 12, 1, 64));
		// summon-utility
		bind(ON_ENTITY, new int[]{29},
			part("animation/pimen/Smoke Effect 01/Smoke VFX 2.png", 13, 1, 0, 12, 64));
		// thunder-splash
		bind(ON_ENTITY, new int[]{30},
			part("animation/pimen/Thunder Effect 01/Hit/Thunder hit wo blur.png", 6, 1, 0, 6, 64));
		// ice-burst
		bind(ON_ENTITY, new int[]{31},
			part("animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 3/Ice VFX 3(48x48).png", 22, 1, 0, 20, 64));
		// acid-frog
		bind(ON_ENTITY, new int[]{32},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 9/Acid VFX 09(72x80).png", 23, 1, 0, 23, 64));
		// wood-drill
		bind(ON_ENTITY, new int[]{33},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 04/Wood VFX 04(32x48).png", 16, 1, 0, 15, 64));
		// thunder-strike
		bind(ON_ENTITY, new int[]{34},
			part("animation/pimen/Thunder Effect 02/Thunder Strike/Thunderstrike wo blur.png", 13, 1, 0, 13, 64));
		// ice-crystal
		bind(ON_ENTITY, new int[]{35},
			part("animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 2/Ice VFX 2(64x64).png", 34, 1, 0, 34, 64));
		// acid-gush
		bind(ON_ENTITY, new int[]{36},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 4/Acid VFX 04(48x48).png", 23, 1, 0, 23, 64));
		// battering-ram
		bind(ON_ENTITY, new int[]{37},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 08/Wood VFX 08(56x56).png", 14, 1, 0, 14, 64));
		// dragon-breath
		bind(ON_ENTITY, new int[]{38},
			part("animation/pimen/Fire Effect 1/Fire Breath SpriteSheet.png", 8, 3, 0, 3, 64),
			part("animation/pimen/Fire Effect 1/Fire Breath SpriteSheet.png", 8, 3, 8, 4, 64),
			part("animation/pimen/Fire Effect 1/Fire Breath SpriteSheet.png", 8, 3, 16, 8, 64));
		// divine-grace
		bind(ON_ENTITY, new int[]{39},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 04/Holy VFX 04(48x48).png", 17, 1, 0, 17, 64));
		// divine-retribution
		bind(ON_ENTITY, new int[]{40},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 02/Holy VFX 02.png", 16, 1, 0, 16, 64));
		// corrosive-aura
		bind(ON_ENTITY, new int[]{41},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 12/Acid VFX 12(64x48).png", 16, 1, 0, 16, 64));
		// greater-demon-magic, dragon-weapon-slash-2
		bind(ON_ENTITY, new int[]{43, 66},
			part("animation/pimen/Fire Effect 03/Fire Claw And Slashes/Slash 2.png", 12, 1, 0, 12, 64));
		// enemy-earth-basic
		bind(ON_ENTITY, new int[]{44},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 02/Wood VFX 02.png", 1, 1, 0, 1, 64));
		// balrog-magic
		bind(ON_ENTITY, new int[]{46},
			part("animation/pimen/Fire Effect 2/Explosion 2 SpriteSheet.png", 18, 1, 0, 18, 64));
		// battle-mage-earth
		bind(ON_ENTITY, new int[]{48},
			part("animation/pimen/Earth Effect 03/Earth Burst/Earth Burst (64x48).png", 13, 3, 0, 7, 64),
			part("animation/pimen/Earth Effect 03/Earth Burst/Earth Burst (64x48).png", 13, 3, 26, 8, 64));
		// battle-mage-fire
		bind(ON_ENTITY, new int[]{50},
			part("animation/pimen/Explosion VFX/Explosion VFX 10(32x32).png", 12, 1, 0, 12, 64));
		// green-dragon-magic
		bind(ON_ENTITY, new int[]{51},
			part("animation/pimen/Earth Effect 01/Irregular rock Spritesheet.png", 9, 3, 0, 27, 64));
		// fire-dragon-magic
		bind(ON_ENTITY, new int[]{52},
			part("animation/pimen/Explosion VFX/Explosion VFX 11(64x32).png", 32, 1, 0, 32, 64));
		// otherworldly-being-magic
		bind(ON_ENTITY, new int[]{53},
			part("animation/pimen/Dark VFX 01 - 12/Dark VFX 2/Dark VFX 2 (48x64).png", 12, 1, 0, 12, 64));
		// paladin-magic
		bind(ON_ENTITY, new int[]{54},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 03/Holy VFX 03(64x80).png", 20, 1, 0, 20, 64));
		// ice-kin-magic
		bind(ON_ENTITY, new int[]{56},
			part("animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 6/Ice VFX 6(48x32).png", 30, 1, 0, 30, 64));
		// earth-kin-magic
		bind(ON_ENTITY, new int[]{57},
			part("animation/pimen/Earth Effect 01/Irregular rock Spritesheet.png", 6, 2, 0, 12, 64));
		// dragon-weapon-breath
		bind(ON_ENTITY, new int[]{58},
			part("animation/pimen/Fire Effect 03/Fire Claw And Slashes/Slash 1.png", 13, 1, 0, 13, 64));
		// fire-sword
		bind(ON_ENTITY, new int[]{59},
			part("animation/pimen/Fire Effect 03/Fire combo/Fire Hit 3.png", 17, 1, 0, 17, 64));
		// ice-sword
		bind(ON_ENTITY, new int[]{60},
			part("animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 9/Ice VFX 9 Hit(32x32).png", 12, 1, 0, 12, 64));
		// earth-sword
		bind(ON_ENTITY, new int[]{61},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 05/Wood VFX 05(48x48).png", 17, 1, 0, 17, 64));
		// elder-dragon-burn
		bind(ON_ENTITY, new int[]{63},
			part("animation/pimen/buff n debuff vfx pack 07/Buff n Debuff P07 03.png", 16, 1, 0, 16, 64));
		// true-defense
		bind(ON_ENTITY, new int[]{64},
			part("animation/pimen/Buff n Debuff VFX pack 04/Buff n Debuff P4 06.png", 22, 1, 0, 22, 64));
		// teleport
		bind(ON_ENTITY, new int[]{65},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 04.png", 24, 1, 0, 24, 64));
		// cleric-mend
		bind(ON_ENTITY, new int[]{67},
			part("animation/pimen/Buff n Debuff VFX pack 04/Buff n Debuff P4 01.png", 27, 1, 0, 27, 48));
		// cleric-fervor, unnatural-might
		bind(ON_ENTITY, new int[]{68, 92},
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3  02.png", 14, 1, 0, 14, 48));
		// cleric-purify, sap-blood
		bind(ON_ENTITY, new int[]{69, 89},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 01.png", 17, 1, 0, 17, 48));
		// cleric-restore
		bind(ON_ENTITY, new int[]{70},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 02.png", 17, 1, 0, 17, 48));
		// cleric-ward
		bind(ON_ENTITY, new int[]{71},
			part("animation/pimen/Buff n Debuff VFX pack 04/Buff n Debuff P4 04.png", 23, 1, 0, 23, 48));
		// cleric-greater-mend
		bind(ON_ENTITY, new int[]{72},
			part("animation/pimen/buff n debuff vfx pack 07/Buff n Debuff P07 04.png", 19, 1, 0, 19, 48));
		// cleric-zeal, hallowed-strikes
		bind(ON_ENTITY, new int[]{73, 86},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 03/Holy VFX 03(64x80).png", 25, 1, 0, 25, 48));
		// cleric-thorns, barkskin
		bind(ON_ENTITY, new int[]{74, 90},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 10/Wood VFX 10(32x32).png", 21, 1, 0, 21, 32));
		// cleric-aegis, mending-flesh
		bind(ON_ENTITY, new int[]{75, 88},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 04/Holy VFX 04(48x48).png", 17, 1, 0, 17, 48));
		// cleric-rally, thorns
		bind(ON_ENTITY, new int[]{76, 91},
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3  03.png", 11, 1, 0, 11, 48));
		// cleric-respite
		bind(ON_ENTITY, new int[]{77},
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 02.png", 18, 1, 0, 18, 48));
		// quickened-pulse
		bind(ON_ENTITY, new int[]{87},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 06/Holy VFX 06(64x48).png", 13, 1, 0, 13, 48));
		// bloodrage
		bind(ON_ENTITY, new int[]{93},
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3 01.png", 11, 1, 0, 11, 48));
		// blood-hunger
		bind(ON_ENTITY, new int[]{94},
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 03.png", 17, 1, 0, 17, 48));
		// effect 95
		bind(ON_ENTITY, new int[]{95},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 03/Holy VFX 03(64x80).png", 25, 1, 0, 25, 48),
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 06/Holy VFX 06(64x48).png", 13, 1, 0, 13, 48));
		// effect 96
		bind(ON_ENTITY, new int[]{96},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 03/Holy VFX 03(64x80).png", 25, 1, 0, 25, 48),
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 06/Holy VFX 06(64x48).png", 13, 1, 0, 13, 48),
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 04/Holy VFX 04(48x48).png", 17, 1, 0, 17, 48));
		// effect 97
		bind(ON_ENTITY, new int[]{97},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 01.png", 17, 1, 0, 17, 48),
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 10/Wood VFX 10(32x32).png", 21, 1, 0, 21, 32));
		// effect 98
		bind(ON_ENTITY, new int[]{98},
			part("animation/pimen/Buff n Debuff VFX pack 01/Buff n Debuff P1 01.png", 17, 1, 0, 17, 48),
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 10/Wood VFX 10(32x32).png", 21, 1, 0, 21, 32),
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3  03.png", 11, 1, 0, 11, 48));
		// effect 99
		bind(ON_ENTITY, new int[]{99},
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3  02.png", 14, 1, 0, 14, 48),
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3 01.png", 11, 1, 0, 11, 48));
		// effect 100
		bind(ON_ENTITY, new int[]{100},
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3  02.png", 14, 1, 0, 14, 48),
			part("animation/pimen/Buff n Debuff VFX pack 03/Buff n Debuff P3 01.png", 11, 1, 0, 11, 48),
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 03.png", 17, 1, 0, 17, 48));
		// magical-allergy
		bind(ON_ENTITY, new int[]{101},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 02/Buff n Debuff P9 VFX 02 Var4.png", 11, 1, 0, 11, 24));
		// muscular-atrophy
		bind(ON_ENTITY, new int[]{102},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 01/Buff n Debuff P9 VFX 01 Var1.png", 10, 1, 0, 10, 24));
		// molecular-antipode
		bind(ON_ENTITY, new int[]{103},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 16/Buff n Debuff P9 VFX 16.png", 12, 1, 0, 12, 24));
		// toxiphobia
		bind(ON_ENTITY, new int[]{104},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 07/Buff n Debuff P9 VFX 06 Var2.png", 9, 1, 0, 9, 24));
		// agrizoophobia
		bind(ON_ENTITY, new int[]{105},
			part("animation/pimen/Buff n Debuff VFX pack 08/Buff n Debuff P08 05.png", 28, 1, 0, 28, 24, 12));
		// hematophobia
		bind(ON_ENTITY, new int[]{106},
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 01.png", 15, 1, 0, 15, 24, 12));
		// expose-weakness
		bind(ON_ENTITY, new int[]{107},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 11/Buff n Debuff P9 VFX 11 Var2.png", 10, 1, 0, 10, 24));
		// weak-legs
		bind(ON_ENTITY, new int[]{108},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 17/Buff n Debuff P9 VFX 17.png", 12, 1, 0, 12, 24));
		// weak-constitution
		bind(ON_ENTITY, new int[]{109},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 13/Buff n Debuff P9 VFX 13 Var2.png", 13, 1, 0, 13, 24));
		// effect 110
		bind(ON_ENTITY, new int[]{110},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 02/Buff n Debuff P9 VFX 02 Var4.png", 11, 1, 0, 11, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 01/Buff n Debuff P9 VFX 01 Var1.png", 10, 1, 0, 10, 24));
		// effect 111
		bind(ON_ENTITY, new int[]{111},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 02/Buff n Debuff P9 VFX 02 Var4.png", 11, 1, 0, 11, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 01/Buff n Debuff P9 VFX 01 Var1.png", 10, 1, 0, 10, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 16/Buff n Debuff P9 VFX 16.png", 12, 1, 0, 12, 24));
		// effect 112
		bind(ON_ENTITY, new int[]{112},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 07/Buff n Debuff P9 VFX 06 Var2.png", 9, 1, 0, 9, 24),
			part("animation/pimen/Buff n Debuff VFX pack 08/Buff n Debuff P08 05.png", 28, 1, 0, 28, 24, 12));
		// effect 113
		bind(ON_ENTITY, new int[]{113},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 07/Buff n Debuff P9 VFX 06 Var2.png", 9, 1, 0, 9, 24),
			part("animation/pimen/Buff n Debuff VFX pack 08/Buff n Debuff P08 05.png", 28, 1, 0, 28, 24, 12),
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 01.png", 15, 1, 0, 15, 24, 12));
		// effect 114
		bind(ON_ENTITY, new int[]{114},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 11/Buff n Debuff P9 VFX 11 Var2.png", 10, 1, 0, 10, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 17/Buff n Debuff P9 VFX 17.png", 12, 1, 0, 12, 24));
		// effect 115
		bind(ON_ENTITY, new int[]{115},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 11/Buff n Debuff P9 VFX 11 Var2.png", 10, 1, 0, 10, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 17/Buff n Debuff P9 VFX 17.png", 12, 1, 0, 12, 24),
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 13/Buff n Debuff P9 VFX 13 Var2.png", 13, 1, 0, 13, 24));
		// briar-seed-burst
		bind(ON_ENTITY, new int[]{116},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 03/Wood VFX 03(48x48).png", 30, 1, 0, 30, 48));
		// revelation-gain
		bind(ON_ENTITY, new int[]{117},
			part("animation/pimen/Buff n Debuff VFX pack 09/Buff n Debuff P9 VFX 11/Buff n Debuff P9 VFX 11 Var1.png", 10, 1, 0, 10, 24));
		// bleed-wound
		bind(ON_ENTITY, new int[]{118},
			part("animation/pimen/Buff n Debuff VFX pack 06/Buff n Debuff P6 01.png", 15, 1, 0, 15, 48));
		// poison-applied
		bind(ON_ENTITY, new int[]{119},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 12/Acid VFX 12(64x48).png", 16, 1, 0, 16, 24));
		bind(ON_ENTITY, new int[]{137},
			part("animation/core/Burn Flicker.png", 8, 1, 0, 8, 16));
		// blow_smoke
		bind(PROJECTILE, new int[]{7},
			part("animation/pimen/Smoke Effect 01/Smoke VFX3.png", 10, 1, 0, 8, 64));
		// fireball, enemy_fire_basic, fire_lead_2
		bind(PROJECTILE, new int[]{8, 21, 35},
			part("animation/pimen/Fire Effect 1/Firebolt SpriteSheet.png", 11, 1, 0, 4, 64));
		// fireball, enemy_fire_basic, fire_lead_2
		bind(IMPACT, new int[]{8, 21, 35},
			part("animation/pimen/Fire Effect 1/Firebolt SpriteSheet.png", 11, 1, 5, 6, 64));
		// rock_throw, earth_lead_2
		bind(PROJECTILE, new int[]{10, 34},
			part("animation/pimen/Earth Effect 01/Earth projectile Spritesheet .png", 6, 2, 0, 6, 64));
		// rock_throw, earth_lead_2
		bind(IMPACT, new int[]{10, 34},
			part("animation/pimen/Earth Effect 01/Earth projectile Spritesheet .png", 6, 2, 6, 4, 64));
		// water_ball, enemy_water_basic, blue_dragon_magic
		bind(PROJECTILE, new int[]{11, 26, 27},
			part("animation/pimen/Water Effect 2/Water Ball - Spritesheet/WaterBall - Startup and Infinite.png", 5, 5, 0, 21, 64));
		// water_ball, enemy_water_basic, blue_dragon_magic
		bind(IMPACT, new int[]{11, 26, 27},
			part("animation/pimen/Water Effect 2/Water Ball - Spritesheet/WaterBall - Impact.png", 4, 4, 0, 16, 64));
		// claws_of_guthix, holy_magic
		bind(PROJECTILE, new int[]{15, 22},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 01/Holy VFX 01 Initial.png", 2, 1, 0, 2, 64),
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 01/Holy VFX 01 Repeatable.png", 8, 1, 0, 8, 64));
		// claws_of_guthix, holy_magic
		bind(IMPACT, new int[]{15, 22},
			part("animation/pimen/Holy VFX 01 - 12/Holy VFX 01/Holy VFX 01 Impact.png", 7, 1, 0, 7, 64));
		// thunder_ball, chain_lightning_a, chain_lightning_b, chain_lightning_c
		bind(PROJECTILE, new int[]{16, 28, 29, 30},
			part("animation/pimen/Thunder Effect 03/Thunder Ball (56x56)/Thunder ball wo blur.png", 9, 2, 0, 9, 64));
		// thunder_ball, chain_lightning_a, chain_lightning_b, chain_lightning_c
		bind(IMPACT, new int[]{16, 28, 29, 30},
			part("animation/pimen/Thunder Effect 03/Thunder Ball (56x56)/Thunder ball wo blur.png", 9, 2, 9, 7, 64));
		// icicle_shot, ice_lead_2
		bind(PROJECTILE, new int[]{17, 36},
			part("animation/pimen/Ice Effect 01/Ice VFX 1/Ice VFX 1 Start.png", 3, 1, 0, 3, 64),
			part("animation/pimen/Ice Effect 01/Ice VFX 1/IceVFX 1 Repeatable.png", 10, 1, 0, 10, 64));
		// icicle_shot, ice_lead_2
		bind(IMPACT, new int[]{17, 36},
			part("animation/pimen/Ice Effect 01/Ice VFX 1/Ice VFX 1 Hit.png", 8, 1, 0, 8, 64));
		// acid_drop, acid_lead_2
		bind(PROJECTILE, new int[]{18, 37},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 1/Acid VFX 01.png", 16, 1, 0, 10, 64));
		// acid_drop, acid_lead_2
		bind(IMPACT, new int[]{18, 37},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 1/Acid VFX 01.png", 16, 1, 10, 6, 64));
		// branch_spore, wood_lead_2
		bind(PROJECTILE, new int[]{19, 38},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 01/Wood VFX 01 Repeatable.png", 8, 1, 0, 8, 64));
		// branch_spore, wood_lead_2
		bind(IMPACT, new int[]{19, 38},
			part("animation/pimen/Wood VFX 01 - 12/Wood VFX 01/Wood VFX 01 Hit.png", 7, 1, 0, 7, 64));
		// wind_static_2
		bind(BEAM, new int[]{31},
			part("animation/pimen/Wind Effect 01/Wind Breath.png", 12, 1, 0, 12, 0));
		// water_static_2
		bind(BEAM, new int[]{32},
			part("animation/pimen/Water Effect 03/Water Beam/Water Beam.png", 5, 5, 0, 25, 0));
		// thunder_bird
		bind(PROJECTILE, new int[]{33},
			part("animation/pimen/Thunder Effect 01/Projectile/Projectile 2 wo blur.png", 16, 1, 0, 16, 64));
		// thunder_bird
		bind(IMPACT, new int[]{33},
			part("animation/pimen/Thunder Effect 01/Hit/Thunder hit wo blur.png", 6, 1, 0, 6, 64));
		// acid_armor_proc
		bind(PROJECTILE, new int[]{39},
			part("animation/pimen/Acid VFX 01 - 15/Acid VFX 3/Acid VFX 03(56x48).png", 16, 1, 0, 16, 64));
		// ice_sword_stab
		bind(BEAM, new int[]{40},
			part("animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 10/Ice VFX 10(64x32).png", 22, 1, 0, 22, 0));
		// electric_disc
		bind(PROJECTILE, new int[]{42},
			part("animation/pimen/Thunder Effect 03/Eletric Disc (32x32)/Eletricity Disc wo blur.png", 13, 1, 0, 6, 64),
			part("animation/pimen/Thunder Effect 03/Eletric Disc (32x32)/Eletricity Disc wo blur.png", 13, 1, 7, 6, 64));
		// wind_arrow, enemy_air_basic
		bind(PROJECTILE, new int[]{9, 25},
			part("animation/core/Projectile 2.png", 8, 1, 0, 8, 64));
		// wind_arrow, enemy_air_basic
		bind(IMPACT, new int[]{9, 25},
			part("animation/core/Projectile 2 impact.png", 6, 1, 0, 6, 64));
		// summon_bat_vampirism
		bind(PROJECTILE, new int[]{23},
			part("animation/core/summon-bat-vampirism-reverse.png", 8, 1, 0, 8, 64));

		String frost = "animation/pimen/Ice Effect 02 (01 - 10)/Ice VFX 1/Ice VFX 1 ";
		bind(PROJECTILE, new int[]{ICE_FIEND.id()},
			part(frost + "Start(64x64).png", 3, 1, 0, 3, 64),
			part(frost + "Repeatable(64x64).png", 6, 1, 0, 6, 64));
		bind(IMPACT, new int[]{ICE_FIEND.id()},
			part(frost + "Hit(64x64).png", 26, 1, 0, 26, 64));

		sizePercent(PROJECTILE, ICICLE_SHOT.id(), 75);
		sizePercent(IMPACT, ICICLE_SHOT.id(), 75);
	}

	private static void sizePercent(Role role, int id, int percent) {
		if (!assignments.get(role).containsKey(id) || percent < 1 || percent > 1000)
			throw new IllegalArgumentException("Invalid animation size for " + role + " " + id);
		sizeOverrides.get(role).put(id, percent);
	}

	static int displaySize(Role role, int id, int baseSize) {
		Integer percent = sizeOverrides.get(role).get(id);
		if (percent == null || baseSize <= 0) return baseSize;
		return Math.max(1, Math.round(baseSize * percent / 100f));
	}

	private static Part part(String path, int cols, int rows, int first, int count, int size) {
		return part(path, cols, rows, first, count, size, count);
	}

	private static Part part(String path, int cols, int rows, int first, int count, int size, int playback) {
		return new Part(new SpellAnimation.Sheet(path, cols, rows, first, count), size, playback);
	}

	private static void bind(Role role, int[] ids, Part... sequence) {
		for (int id : ids) {
			if (assignments.get(role).put(id, sequence) != null)
				throw new IllegalArgumentException("Duplicate spell art: " + role + " " + id);
		}
	}

	static List<SpellAnimation.Sheet> sheets() {
		List<SpellAnimation.Sheet> result = new ArrayList<>();
		for (Map<Integer, Part[]> bindings : assignments.values()) {
			for (Part[] sequence : bindings.values()) {
				for (Part part : sequence) result.add(part.sheet);
			}
		}
		return result;
	}

	/** Return -1 for unassigned channels so custom equipment and uncatalogued effects keep their loaders. */
	static int load(Role role, int id, ClientExternalAssetLoader loader, Sprite[] destination) {
		Part[] sequence = assignments.get(role).get(id);
		if (sequence == null) return -1;
		int loaded = 0;
		for (Part part : sequence) {
			SpellAnimation.Sheet s = part.sheet;
			File file = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime"}, s.path);
			if (!loader.assetFileExists(file)) return -1;
			if (role == BEAM) {
				loaded = loader.appendExternalAnimationNativeGridSheetFrames(file, destination,
					s.columns, s.rows, s.first, s.count, loaded);
			} else {
				loaded = loader.appendExternalAnimationGridSheetFrames(file, destination, part.size,
					s.columns, s.rows, s.first, s.count, loaded, part.playback);
			}
		}
		return loaded;
	}
}
