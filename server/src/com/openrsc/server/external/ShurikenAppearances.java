package com.openrsc.server.external;

import com.openrsc.server.constants.ItemId;

/** Append-only wire IDs shared with the game client's held shuriken palette. */
public final class ShurikenAppearances {
    private static final int FIRST_CLIENT_VERSION = 10066;
    static final int FIRST_METAL_APPEARANCE = 1216;
    static final int METAL_COUNT = ItemId.RUNE_SHURIKEN.id() - ItemId.TIN_SHURIKEN.id() + 1;

    private ShurikenAppearances() { }

    public static boolean isHeldMetal(int appearanceId) {
        return appearanceId >= FIRST_METAL_APPEARANCE
            && appearanceId < FIRST_METAL_APPEARANCE + METAL_COUNT;
    }

    public static int forClient(int appearanceId, int clientVersion, boolean customClient) {
        if (isHeldMetal(appearanceId) && (!customClient || clientVersion < FIRST_CLIENT_VERSION)) {
            return 0;
        }
        return appearanceId;
    }
}
