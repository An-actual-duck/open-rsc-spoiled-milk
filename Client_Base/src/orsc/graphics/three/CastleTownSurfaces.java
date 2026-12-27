package orsc.graphics.three;

import java.util.ArrayList;
import java.util.List;

/** Local projection of streamed scenery. Never alter cached terrain or collision cells. */
public final class CastleTownSurfaces {
	public static final int BRIDGE = 1376, TORII = 1377;
	// Top edges of the sixteen 40-unit planks in the approved OB3, in native units.
	private static final int[] HEIGHT = {0,10,20,28,34,39,42,44,44,44,42,39,34,28,20,10,0};
	private final List<Span> spans = new ArrayList<>();

	private static final class Span {
		final int x, z, elevation;
		final boolean straight, bridge;
		int occupied;
		Span(int id, int x, int z, int direction, int elevation) {
			this.x = x;
			this.z = z;
			this.elevation = elevation;
			bridge = id == BRIDGE;
			straight = direction == 0 || direction == 4;
		}
	}

	public void clear() { spans.clear(); }

	public void add(int id, int x, int z, int direction, int elevation) {
		if ((id == BRIDGE || id == TORII) && direction >= 0 && direction <= 6 && (direction & 1) == 0
				&& elevation != World.PRESENTATION_ELEVATION_UNAVAILABLE) {
			spans.add(new Span(id, x, z, direction, elevation));
		}
	}

	// A solid object and water share the same collision bit. Remove only the water block.
	public void protectObstacle(int x, int z, int width, int height) {
		for (Span p : spans) {
			if (!p.bridge) continue;
			for (int ix = Math.max(x, p.x); ix < Math.min(x + width, p.x + (p.straight ? 2 : 5)); ix++) {
				for (int iz = Math.max(z, p.z); iz < Math.min(z + height, p.z + (p.straight ? 5 : 2)); iz++) {
					int idx = p.straight ? (ix-p.x)*5 + (iz-p.z) : (iz-p.z)*5 + (ix-p.x);
					p.occupied |= 1 << idx;
				}
			}
		}
	}

	int elevation(int px, int pz, int ground) {
		for (int i = 0; i < spans.size(); i++) {
			Span p = spans.get(i);
			if (!p.bridge) continue;
			int x = px - 128*p.x, z = pz - 128*p.z;
			int across = p.straight ? x : z, along = p.straight ? z : x;
			if (across < 0 || across >= 256 || along < 0 || along >= 640) continue;
			int row = along / 40;
			return p.elevation + HEIGHT[row] + Math.round((HEIGHT[row+1]-HEIGHT[row]) * (along%40) / 40f);
		}
		return ground;
	}

	// Intersect the actual sloping planks before looking for the ground under them.
	int[] pick(double cx, double cy, double cz, double dx, double dy, double dz) {
		double best = Double.POSITIVE_INFINITY;
		for (int i = 0; i < spans.size(); i++) {
			Span p = spans.get(i);
			if (!p.bridge) continue;
			double x = cx - 128*p.x, z = cz - 128*p.z;
			double along = p.straight ? z : x, across = p.straight ? x : z;
			double da = p.straight ? dz : dx, db = p.straight ? dx : dz;
			for (int row = 0; row < HEIGHT.length - 1; row++) {
				double slope = (HEIGHT[row+1] - HEIGHT[row]) / 40.0;
				double denominator = dy + slope*da;
				if (denominator <= 0.000001) continue;
				double t = -(cy + p.elevation + HEIGHT[row] + slope*(along - row*40)) / denominator;
				if (t <= 0 || t >= best) continue;
				double u = along + da*t, v = across + db*t;
				if (u >= row*40 && u <= (row+1)*40 && v >= 3 && v < 253 && u < 640) best = t;
			}
		}
		return best == Double.POSITIVE_INFINITY ? null : new int[]{
			(int)Math.floor((cx + best*dx)/128), (int)Math.floor((cz + best*dz)/128)};
	}

	// Copy only affected rows, once per path search. Rails block in both directions.
	int[][] route(int[][] base, World terrain) {
		if (spans.isEmpty()) return base;
		int[][] flags = base.clone();
		for (Span p : spans) {
			for (int lane = 0; lane < 2; lane++) {
				if (!p.bridge) {
					set(base, flags, p.x + (p.straight ? lane*3 : 0), p.z + (p.straight ? 0 : lane*3),
						CollisionFlag.FULL_BLOCK_C, false);
					continue;
				}
				int side = lane == 0 ? -1 : 1;
				int low = p.straight ? CollisionFlag.WALL_EAST : CollisionFlag.WALL_NORTH;
				int high = p.straight ? CollisionFlag.WALL_WEST : CollisionFlag.WALL_SOUTH;
				for (int row = 0; row < 5; row++) {
					int x = p.x + (p.straight ? lane : row), z = p.z + (p.straight ? row : lane);
					boolean clearWater = (p.occupied & (1 << (lane*5 + row))) == 0 && terrain.isBridgeWater(x,z);
					set(base, flags, x, z, lane == 0 ? low : high, clearWater);
					set(base, flags, x + (p.straight ? side : 0), z + (p.straight ? 0 : side),
						lane == 0 ? high : low, false);
				}
			}
		}
		return flags;
	}

	private static void set(int[][] base, int[][] flags, int x, int z, int mask, boolean water) {
		if (x < 0 || x >= flags.length || z < 0 || z >= flags[x].length) return;
		if (base[x] == flags[x]) flags[x] = base[x].clone();
		if (water) flags[x][z] &= ~CollisionFlag.FULL_BLOCK_C;
		flags[x][z] |= mask;
	}
}
