package orsc;

import com.openrsc.client.model.Sprite;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

final class SpellAnimationFrames {
	private final Map<SpellAnimation.Sheet, Sprite[]> frames = new HashMap<>();

	void load(SpellAnimationCatalog catalog, ClientExternalAssetLoader loader) {
		frames.clear();
		for (Map<Integer, SpellAnimation> bindings : java.util.Arrays.asList(catalog.projectiles, catalog.effects)) {
			for (SpellAnimation animation : bindings.values()) {
				for (SpellAnimation.Step step : animation.steps) {
					SpellAnimation.Sheet sheet = step.sheet;
					if (frames.containsKey(sheet)) continue;
					File source = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime"}, sheet.path);
					Sprite[] sprites = new Sprite[sheet.count];
					int count = loader.appendExternalAnimationNativeGridSheetFrames(source, sprites,
						sheet.columns, sheet.rows, sheet.first, sheet.count);
					if (count == sheet.count) frames.put(sheet, sprites);
					else System.err.println("Unable to load assigned animation: " + sheet.path);
				}
			}
		}
	}

	boolean containsSequence(SpellAnimation sequence) {
		if (sequence == null) return false;
		for (SpellAnimation.Step step : sequence.steps) if (!frames.containsKey(step.sheet)) return false;
		return true;
	}

	Sprite frame(SpellAnimation.Sheet sheet, int index) { return frames.get(sheet)[index]; }
}
