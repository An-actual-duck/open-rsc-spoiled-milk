package orsc;

import java.util.LinkedHashMap;
import java.util.Map;
import static orsc.SpellAnimation.*;
import static orsc.SpellAnimation.Anchor.*;
import static com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.ACID_DROP;

/** Bind packet IDs here. Source paths have no playback semantics. */
final class SpellAnimationCatalog {
	final Map<Integer, SpellAnimation> projectiles = new LinkedHashMap<>();
	final Map<Integer, SpellAnimation> effects = new LinkedHashMap<>();

	static final Sheet ACID_DROP_SHEET = new Sheet(
		"animation/pimen/Acid VFX 01 - 15/Acid VFX 1/Acid VFX 01.png", 16, 1, 0, 10);
	static final Sheet ACID_ENDING = new Sheet(
		"animation/pimen/Acid VFX 01 - 15/Acid VFX 1/Acid VFX 01.png", 16, 1, 10, 6);

	SpellAnimationCatalog(boolean previewAcid) {
		String ice = "animation/pimen/Ice Effect 02 (01 - 10)/";
		projectiles.put(com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.FROST_SPECTER.id(),
			new SpellAnimation(
				Step.attached(new Sheet(ice + "Ice VFX 7/Ice VFX 7(48x64).png", 21, 1, 0, 21), TARGET_TOP, 0),
				Step.attached(new Sheet(ice + "Ice VFX 1/Ice VFX 1 Hit(64x64).png", 26, 1, 0, 26), TARGET_TOP, 52)));
		projectiles.put(com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.MYSTIC_BLUE_ICE.id(),
			new SpellAnimation(Step.attached(new Sheet(ice + "Ice VFX 6/Ice VFX 6(48x32).png", 20, 1, 0, 20), TARGET_BOTTOM, 0)));
		projectiles.put(com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES.KING_BLACK_ACID.id(),
			new SpellAnimation(Step.attached(new Sheet(
				"animation/pimen/Acid VFX 01 - 15/Acid VFX 8/Acid VFX 08(48x48).png", 21, 1, 0, 21), TARGET_MIDDLE, 0)));
		if (previewAcid) {
			projectiles.put(ACID_DROP.id(), new SpellAnimation(
				new Step(ACID_DROP_SHEET, Type.PROJECTILE, CASTER_MIDDLE, TARGET_TOP, 35, 0),
				Step.attached(ACID_ENDING, TARGET_TOP, 75, 12)));
		}
	}
}
