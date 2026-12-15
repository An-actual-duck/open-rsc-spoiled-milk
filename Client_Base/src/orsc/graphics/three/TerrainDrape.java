package orsc.graphics.three;

import com.openrsc.client.entityhandling.defs.GameObjectDef;
import orsc.NativeLayeredTerrainSnapshot;

/** Ground cover uses the two existing placement elevation words as four signed
 * native heights. Both rows therefore participate in scene cache keys and reach
 * the browser mesh worker without reading a mutable world on a background thread. */
public final class TerrainDrape {
	private static final int DEPLETED_WINTER_IVY = 1373;

	private TerrainDrape() {}

	public static boolean enabled(GameObjectDef def) {
		return def != null && def.getWidth() == 1 && def.getHeight() == 1
			&& def.getObjectModel() != null && def.getObjectModel().startsWith("drape_");
	}

	/** Coordinates are local for the installed world, absolute for a prediction. */
	public static int row(World world, NativeLayeredTerrainSnapshot prediction, int x, int z) {
		return prediction == null
			? pack(world.sceneryCorner(x, z), world.sceneryCorner(x + 1, z))
			: pack(World.predictedPresentationVertex(prediction, x, z),
				World.predictedPresentationVertex(prediction, x + 1, z));
	}

	static int pack(int west, int east) {
		if (west <= Short.MIN_VALUE || east <= Short.MIN_VALUE || west > Short.MAX_VALUE || east > Short.MAX_VALUE)
			return World.PRESENTATION_ELEVATION_UNAVAILABLE;
		return (west << 16) | (east & 0xffff);
	}

	public static boolean available(int south, int north) {
		return south != World.PRESENTATION_ELEVATION_UNAVAILABLE && north != World.PRESENTATION_ELEVATION_UNAVAILABLE;
	}

	public static int height(int south, int north, int dx, int dz) {
		return World.interpolatePresentationElevation(Math.max(0, Math.min(127, 64 + dx)),
			Math.max(0, Math.min(127, 64 + dz)), south >> 16, (short)south, north >> 16, (short)north);
	}

	public static RSModel place(RSModel model, GameObjectDef def, int objectId, int dir, int south, int north) {
		if (enabled(def) && def.getObjectModel().startsWith("drape_repeat_"))
			return model.repeatCover(dir, south, north, height(south, north, 0, 0), objectId == DEPLETED_WINTER_IVY);
		model.addRotation(0, dir * 32, 0);
		if (enabled(def)) model.fitToTerrain(south, north, height(south, north, 0, 0));
		return model;
	}
}
