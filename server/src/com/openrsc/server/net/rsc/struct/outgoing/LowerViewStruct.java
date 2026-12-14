package com.openrsc.server.net.rsc.struct.outgoing;

import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.struct.AbstractStruct;
import java.util.ArrayList;
import java.util.List;

/** Complete, bounded visual sample. No target, account or interaction identifiers. */
public final class LowerViewStruct extends AbstractStruct<OpcodeOut> {
    public static final int LIMIT = 32;
    public static final int VERSION = 8;
    public static final int MAX_SCENERY = 640;
    // Null retains the last complete approach. An empty array clears it.
    public int[] scenery;
    public int context, level, tick, tickMillis;
    // A zero tick duration is a movement delta for the last complete sample.
    public int moveSequence;
    public final List<Actor> actors = new ArrayList<>();

    public final List<Actor> npcs = new ArrayList<>();
    public final List<Drop> drops = new ArrayList<>();

    public static final class Drop {
        public int x, z, story, appearance;
    }

    public static final class Actor {
        // sourceSlot is one-based within this sample, players followed by NPCs.
        public int attack, heldLayer, sourceSlot, projectile;
        public int appearance;
        public int key, x, z, story, walkMillis, direction, hair, top, bottom, skin;
        public final int[] layers = new int[12];
    }
}
