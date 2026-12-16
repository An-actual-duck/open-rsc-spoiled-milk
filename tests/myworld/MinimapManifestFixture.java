package orsc;

import orsc.graphics.two.MudClientGraphics;

/** Exercise the same world identity check and terrain raster as the sidebar. */
public final class MinimapManifestFixture {
	public static void main(String[] args) throws Exception {
		String manifest = args[0];
		MinimapView map = new MinimapView();
		// The compass draws text. Keep the raster assertions independent of font artwork.
		for (int i = 0; i < 8; i++) orsc.graphics.two.Fonts.addFont(new byte[1024]);
		if (map.atlasFor(snapshot(manifest, 132, 513)) == null) {
			throw new AssertionError("Installed client manifest rejected by surface atlas");
		}
		String other = (manifest.startsWith("0") ? "1" : "0") + manifest.substring(1);
		if (map.atlasFor(snapshot(other, 132, 513)) != null) {
			throw new AssertionError("An unrelated world must not reuse the cached atlas");
		}
		verifyTown(map, manifest, 132, 513);
		verifyTown(map, manifest, 111, 650);
	}

	private static NativeLayeredTerrainSnapshot snapshot(String manifest, int x, int y) {
		return new NativeLayeredTerrainSnapshot("fixture", "0.5.0", manifest, 48, "global", 0,
			x / 48, y / 48, NativeLayeredTerrainSnapshot.UNIFORM_ENCODING, manifest, 0, 0, 0, 0, 0, 0, 0);
	}

	private static void verifyTown(MinimapView map, String manifest, int x, int y) {
		MudClientGraphics surface = new MudClientGraphics(420, 420, 1);
		MapViewport frame = new MapViewport(12, 20, 408, 400, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, 16);
		map.draw(surface, frame, snapshot(manifest, x, y), x + 0.5, y + 0.5,
			null, null, 0, null, 0, 128, -1, -1);
		int terrain = 0;
		int markers = 0;
		for (int pixel : surface.pixelData) {
			if (pixel == 0x384144 || pixel == 0x826F60) terrain++; // walls and roofs
			if (pixel == 0xFFFBEF) markers++; // landmark backing
		}
		if (!map.hasTerrain() || terrain < 1000 || markers == 0) {
			throw new AssertionError("Missing terrain or landmarks at " + x + "," + y);
		}
	}
}
