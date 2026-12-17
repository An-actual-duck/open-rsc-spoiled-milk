package orsc.graphics.three;

import com.openrsc.client.model.Sprite;

/** Depth-tested motes on the leaf shell. Only the current sample is retained. */
public final class MagicTreeSparkles {
	// Between the altar orbs (51100..51113) and combat effects (51200+).
	private static final int BASE = 51120;
	private static final int STEPS = 16;
	private static final Sprite STAR = mask(9);
	private static final Sprite MOTE = mask(5);
	private static final int COUNT = 22;
	private static final int MAX_PER_FRAME = 96;

	private int dx, dy, dz, size, sprite;

	private static Sprite mask(int side) {
		int[] pixels = new int[side * side];
		int r = side / 2;
		for (int y = -r; y <= r; y++) {
			for (int x = -r; x <= r; x++) {
				int d = Math.abs(x) + Math.abs(y);
				if (d <= 2 || x == 0 || y == 0) {
					pixels[(y + r) * side + x + r] = d < 2 ? 0xfffff4 : d == 2 ? 0xffef98 : 0xeac85e;
				}
			}
		}
		Sprite mask = new Sprite(pixels, side, side);
		mask.setSomething(side, side);
		return mask;
	}

	public static boolean isGlint(int index) {
		return index >= BASE && index < BASE + 2 * STEPS;
	}

	public static Sprite maskFor(int index) {
		return index < BASE + STEPS ? STAR : MOTE;
	}

	public static int alphaFor(int index) {
		return 17 * ((index - BASE) % STEPS);
	}

	private static int mix(int x) {
		x ^= x >>> 16;
		x *= 0x7feb352d;
		x ^= x >>> 15;
		x *= 0x846ca68b;
		return x ^ (x >>> 16);
	}

	// Absolute tiles keep the phases continuous when the streaming origin moves.
	private boolean sample(int tileX, int tileZ, long now, int i) {
		int seed = mix(tileX * 73856093 ^ tileZ * 19349663 ^ i * 83492791);
		boolean falling = i % 4 == 0;
		long clock = now + (seed & 4095);
		int cycle = falling ? 3400 : 2100;
		int age = (int) (clock % cycle);
		double t = age / (falling ? 2380.0 : 1140.0);
		if (t >= 1) return false;
		double pulse = Math.sin(t * Math.PI);
		int brightness = (int) Math.round(15 * pulse * pulse);
		if (brightness == 0) return false;

		int state = mix(seed + (int) (clock / cycle));
		double angle = (i + (state & 255) / 256.0) * (2 * Math.PI / COUNT);
		double height = falling ? 174 - t * 107 : 155 + ((state >>> 8) % 120) - t * 7;
		// Follow the three overlapping skirts of the native canopy, including its peak.
		double radius = falling ? 90 + 8 * Math.sin(5 * t + i)
			: height < 185 ? 91 + .19 * (height - 155)
			: height < 238 ? 108 - .40 * (height - 185)
			: 98 - 1.94 * (height - 238);
		dx = (int) Math.round(radius * Math.cos(angle));
		dz = (int) Math.round(radius * Math.sin(angle));
		dy = -(int) Math.round(height);
		boolean star = (state & 0x10000) == 0;
		size = (int) Math.round(star ? 8 + 10 * pulse : 6 + 4 * pulse);
		sprite = BASE + (star ? 0 : STEPS) + brightness;
		return true;
	}

	public int draw(Scene scene, long now, int tileX, int tileZ, int x, int y, int z, int emitted) {
		for (int i = 0; i < COUNT && emitted < MAX_PER_FRAME; i++) {
			if (!sample(tileX, tileZ, now, i)) continue;
			int face = scene.drawSprite(sprite, z + dz, 0, x + dx, y + dy + size / 2, size, size, (byte) 109);
			if (face >= 0) {
				// Same non-pickable flag as the local player. Clicking through a star chops the tree.
				scene.setFaceSpriteLocalPlayer('\u8000', face);
				emitted++;
			}
		}
		return emitted;
	}
}
