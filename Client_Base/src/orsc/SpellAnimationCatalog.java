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
		if (previewAcid) {
			projectiles.put(ACID_DROP.id(), new SpellAnimation(
				new Step(ACID_DROP_SHEET, Type.PROJECTILE, CASTER_MIDDLE, TARGET_TOP, 35, 0),
				Step.attached(ACID_ENDING, TARGET_TOP, 75, 12)));
		}
	}
}
