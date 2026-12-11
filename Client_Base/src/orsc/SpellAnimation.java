package orsc;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** An ordered visual assignment. Sheet geometry belongs to the art, usage belongs to the step. */
final class SpellAnimation {
	enum Type { PROJECTILE, ON_ENTITY, BEAM }
	enum Anchor {
		CASTER_TOP(true, -1), CASTER_MIDDLE(true, 0), CASTER_BOTTOM(true, 1),
		TARGET_TOP(false, -1), TARGET_MIDDLE(false, 0), TARGET_BOTTOM(false, 1);

		final boolean caster;
		final int zone;
		Anchor(boolean caster, int zone) { this.caster = caster; this.zone = zone; }
	}

	static final class Sheet {
		final String path;
		final int columns, rows, first, count;
		Sheet(String path, int columns, int rows, int first, int count) {
			if (!path.startsWith("animation/") || !path.endsWith(".png")
					|| path.contains("..") || path.contains("\\") || path.contains("//")
					|| columns < 1 || rows < 1 || first < 0 || count < 1
					|| (long) first + count > (long) columns * rows)
				throw new IllegalArgumentException("Invalid animation sheet: " + path);
			this.path = path;
			this.columns = columns;
			this.rows = rows;
			this.first = first;
			this.count = count;
		}
	}

	static final class Step {
		final Sheet sheet;
		final Type type;
		final Anchor start, end;
		final int percent, ticks;
		/** Zero ticks uses the projectile packet's flight duration. Positive durations are client ticks. */
		Step(Sheet sheet, Type type, Anchor start, Anchor end, int ticks) {
			this(sheet, type, start, end, 100, ticks);
		}
		Step(Sheet sheet, Type type, Anchor start, Anchor end, int percent, int ticks) {
			if (sheet == null || type == null || start == null || end == null
					|| percent <= 0 || percent > 1000 || ticks < 0
					|| (type == Type.ON_ENTITY && start != end))
				throw new IllegalArgumentException("Invalid animation step");
			this.sheet = sheet;
			this.type = type;
			this.start = start;
			this.end = end;
			this.percent = percent;
			this.ticks = ticks;
		}
		static Step attached(Sheet sheet, Anchor anchor, int ticks) {
			return attached(sheet, anchor, 100, ticks);
		}
		static Step attached(Sheet sheet, Anchor anchor, int percent, int ticks) {
			return new Step(sheet, Type.ON_ENTITY, anchor, anchor, percent, ticks);
		}
	}

	final List<Step> steps;
	SpellAnimation(Step... steps) {
		if (steps.length == 0 || Arrays.asList(steps).contains(null))
			throw new IllegalArgumentException("Empty animation assignment");
		this.steps = Collections.unmodifiableList(Arrays.asList(steps.clone()));
	}

	static final class Playback {
		final SpellAnimation animation;
		final ORSCharacter caster;
		private final int flightTicks;
		private int index, elapsed;
		Playback(SpellAnimation animation, ORSCharacter caster, int flightTicks) {
			this.animation = animation;
			this.caster = caster;
			this.flightTicks = Math.max(1, flightTicks);
		}
		Step step() { return animation.steps.get(index); }
		int duration() { return step().ticks == 0 ? flightTicks : step().ticks; }
		int frame() { return (int)((long) elapsed * step().sheet.count / duration()); }
		double fraction() { return duration() == 1 ? 1 : (double) elapsed / (duration() - 1); }
		boolean advance() {
			if (++elapsed < duration()) return true;
			elapsed = 0;
			return ++index < animation.steps.size();
		}
	}
}
