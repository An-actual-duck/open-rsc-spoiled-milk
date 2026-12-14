package com.openrsc.server.net.rsc.struct.outgoing;

import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.struct.AbstractStruct;
import java.util.ArrayList;
import java.util.List;

/** Complete, bounded visual sample. No target, account or interaction identifiers. */
public final class LowerViewStruct extends AbstractStruct<OpcodeOut> {
    public static final int LIMIT = 32;
    public int context, level, tick, tickMillis;
    public final List<Actor> actors = new ArrayList<>();

    public static final class Actor {
        public int key, x, z, direction, hair, top, bottom, skin;
        public final int[] layers = new int[12];
    }
}
