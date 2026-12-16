package com.openrsc.server.model.world.region;

import com.openrsc.server.io.NativeLayeredTerrainSector;
import com.openrsc.server.io.NativeLayeredWorldPackage;
import com.openrsc.server.model.world.coordinate.WorldMapSectorId;
import com.openrsc.server.model.world.coordinate.WorldRegionWindow;
import com.openrsc.server.model.world.coordinate.WorldSpaceId;
import java.util.ArrayList;
import java.util.List;

/** Private tower pilot. Index the first solid surface below each opening once per map. */
final class TowerOpenings {
    private static final int SIDE = 48;
    private static final int BASE_Y = 432;
    final NativeLayeredWorldPackage source;
    private final byte[][] below = new byte[6][SIDE * SIDE];
    private final List<List<WorldRegionWindow>> windows = new ArrayList<>();

    TowerOpenings(NativeLayeredWorldPackage source) {
        this.source = source;
        int[] surface = new int[SIDE * SIDE]; // Ground is terrain even where its overlay is zero.
        windows.add(new ArrayList<>());
        for (int floor = 1; floor <= 5; floor++) {
            NativeLayeredTerrainSector sector = source.findSector(
                new WorldMapSectorId(WorldSpaceId.GLOBAL, floor, 0, 9)).get();
            boolean[] needed = new boolean[floor];
            java.util.Arrays.fill(below[floor], (byte)-1);
            for (int x = 0; x < SIDE; x++) for (int z = 0; z < SIDE; z++) {
                int i = x * SIDE + z;
                int overlay = sector.getTile(x, z).getOverlay();
                if (overlay != 0 && overlay != 8) {
                    surface[i] = floor;
                } else if (surface[i] > 0 || (z < 43 && overlay == 8)) {
                    // Overlay 8 marks a stair void. Empty exterior columns use the street pass.
                    below[floor][i] = (byte)surface[i];
                    needed[surface[i]] = true;
                }
            }
            List<WorldRegionWindow> selected = new ArrayList<>();
            for (int story = 0; story < floor; story++) {
                if (needed[story]) selected.add(new WorldRegionWindow(WorldSpaceId.GLOBAL, story, 0, 9, 0, 9));
            }
            windows.add(selected);
        }
    }

    List<WorldRegionWindow> windows(int floor) { return windows.get(floor); }

    boolean visible(int floor, int x, int y, int story) {
        return x >= 0 && x < SIDE && y >= BASE_Y && y < BASE_Y + SIDE
            && below[floor][x * SIDE + y - BASE_Y] == story;
    }
}
