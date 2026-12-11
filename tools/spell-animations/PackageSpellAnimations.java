package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import javax.imageio.ImageIO;

/** Run after client compilation. A clean build needs only versioned runtime sheets. */
public final class PackageSpellAnimations {
	public static void main(String[] args) throws Exception {
		boolean importing = args[0].equals("import");
		Path runtimeRoot = Paths.get(args[1]);
		Path otherRoot = Paths.get(args[2]);
		SpellAnimationCatalog catalog = new SpellAnimationCatalog(true);
		java.util.List<SpellAnimation.Sheet> sheets = MatchedSpellArt.sheets();
		for (java.util.Map<Integer, SpellAnimation> bindings :
				java.util.Arrays.asList(catalog.projectiles, catalog.effects)) {
			for (SpellAnimation animation : bindings.values()) {
				for (SpellAnimation.Step step : animation.steps) sheets.add(step.sheet);
			}
		}
		java.util.Set<String> copied = new java.util.HashSet<>();
		for (SpellAnimation.Sheet sheet : sheets) {
			Path runtime = runtimeRoot.resolve(sheet.path);
			if (importing) {
				if (Files.isRegularFile(runtime)) continue;
				Path original = otherRoot.resolve(sheet.path.substring("animation/".length()));
				if (!Files.isRegularFile(original))
					throw new IllegalStateException("Missing assigned runtime PNG: " + runtime);
				Files.createDirectories(runtime.getParent());
				Files.copy(original, runtime);
				continue;
			}
			BufferedImage image = ImageIO.read(runtime.toFile());
			if (image == null || image.getWidth() % sheet.columns != 0 || image.getHeight() % sheet.rows != 0)
				throw new IllegalArgumentException("Invalid sheet grid: " + sheet.path);
			if (!copied.add(sheet.path)) continue;
			Path packaged = otherRoot.resolve(sheet.path);
			Files.createDirectories(packaged.getParent());
			Files.copy(runtime, packaged, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
