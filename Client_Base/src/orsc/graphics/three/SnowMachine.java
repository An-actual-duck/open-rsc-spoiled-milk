package orsc.graphics.three;

import com.openrsc.client.model.Sprite;
import orsc.util.FastMath;

/** Local-space powder jet and drifting ice crystals. Geometry remains cacheable. */
public final class SnowMachine {
	// After the magic tree glints. The next range starts at 51200 (combat effects).
	private static final int BASE = 51152;
	private static final int LEVELS = 16;
	private static final int JET = 8, FLAKES = 18;
	public static final int FRAME_BUDGET = 104;

	private SnowMachine() { }

	// A few crystals per billboard gives the plume volume at low sprite cost.
	private static final class Masks {
		static final Sprite[] ALL = {
			cluster(0,0,4, -4,-2,3, 3,-4,2, 4,2,3, -2,4,2, -7,2,1, 7,-3,1, -2,-7,1),
			cluster(0,0,1, 5,4,0, -6,-3,1, -3,6,0, 6,-6,0, 1,-5,0),
			cluster(0,0,0, 6,-3,0, -5,4,1, -4,-7,0, 4,6,0, -6,-2,0)
		};
	}

	private static Sprite cluster(int... dots) {
		int[] pixels = new int[17 * 17];
		for (int i = 0; i < dots.length; i += 3) {
			int r = dots[i + 2];
			for (int y = -r; y <= r; y++) {
				for (int x = -r; x <= r; x++) {
					if (x*x + y*y > r*r + r/2) continue;
					int slot = (8 + dots[i + 1] + y) * 17 + 8 + dots[i] + x;
					pixels[slot] = y > 0 ? 0xb9e5ff : y < 0 ? 0xffffff : 0xe8fbff;
				}
			}
		}
		Sprite result = new Sprite(pixels, 17, 17);
		result.setSomething(17, 17);
		return result;
	}

	public static boolean isSnow(int index) {
		return index >= BASE && index < BASE + 3 * LEVELS;
	}

	public static Sprite mask(int index) {
		return Masks.ALL[(index - BASE) / LEVELS];
	}

	public static int alpha(int index) {
		return 17 * ((index - BASE) % LEVELS);
	}

	// The outlet centre is (0,-140,-32) with a 3:4 rise. Rotate the entire
	// trajectory by the same fixed-point transform used by RSModel.rotate256.
	public static int draw(Scene scene, long now, int tileX, int tileZ, int direction,
		int x, int y, int z, int budget) {
		int rotation = (direction & 7) * 32;
		int sin = FastMath.trigTable256[rotation], cos = FastMath.trigTable256[rotation + 256];
		long time = now + (tileX * 7417L + tileZ * 2351L & 8191L);
		int count = 0;
		for (int i = 0; i < JET + FLAKES && count < budget; i++) {
			boolean jet = i < JET;
			int cycle = jet ? 480 : 2400;
			long phase = time + (jet ? i * cycle / JET : (i - JET) * cycle / FLAKES);
			double t = (phase % cycle) / (double) cycle;
			int bits = (int) (phase / cycle) * 0x1b873593 + i * 0x9e3779b9;
			bits ^= bits >>> 16;
			bits *= 0x7feb352d;
			double spread = (bits & 255) / 127.5 - 1;
			double lift = ((bits >>> 8) & 255) / 127.5 - 1;
			double sideways, forward, height, opacity;
			int size, kind;
			if (jet) {
				// Continuous stream, thinning into flecks above the bell.
				sideways = spread * (6 + 14*t);
				forward = 26 + (66 + lift*14)*t;
				height = 132 + (88 - lift*10)*t;
				size = (int) (20 + 40*t);
				opacity = .92 * (1 - t*t);
				kind = 0;
			} else {
				// Brisk lift, a spreading crest, then a slow flutter downwind.
				double drag = 1 - (1-t)*(1-t)*(1-t);
				sideways = spread * (6 + 108*t) + 13*t * Math.sin(12*t + i);
				forward = 32 + (124 + 44*lift)*drag + 20*t;
				height = 140 + (540 + 88*lift)*t - 644*t*t;
				size = (int) (22 + 13*drag) + (bits >>> 29);
				opacity = Math.min(1, Math.min(12*t, 4*(1-t)));
				kind = 1 + (i & 1);
			}
			int level = (int) Math.round(15 * opacity);
			if (level <= 0) continue;
			int dx = (int) Math.round(sideways), dz = -(int) Math.round(forward);
			int px = x + ((dx*cos + dz*sin) >> 15);
			int pz = z + ((dz*cos - dx*sin) >> 15);
			int face = scene.drawSprite(BASE + kind*LEVELS + level, pz, 0, px,
				y - (int) Math.round(height) + size/2, size, size, (byte) 109);
			if (face < 0) break;
			scene.setFaceSpriteLocalPlayer('\u8000', face); // Exclude snow from mouse picking.
			count++;
		}
		return count;
	}
}
