package com.openrsc.server.model.world.region;

import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Sparse floor coverage. Unsupported footprints still block the view through them. */
final class UpperFloors {
    static final UpperFloors INSTANCE = load();
    private final String revision;
    private final Map<Integer, short[]> pages = new HashMap<>();

    private UpperFloors(String revision) { this.revision = revision; }

    private static UpperFloors load() {
        try (InputStream file = UpperFloors.class.getResourceAsStream("/map-runtime/upper-views.bin")) {
            if (file == null) return null;
            DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(file));
            if (in.readInt() != 0x55505631) throw new IOException("floor version");
            byte[] hash = new byte[64];
            in.readFully(hash);
            UpperFloors result = new UpperFloors(new String(hash, StandardCharsets.US_ASCII));
            int n = in.readInt();
            if (n < 1 || n > 200000) throw new IOException("floor count");
            for (int i = 0; i < n; i++) {
                int level = in.readUnsignedByte(), x = in.readUnsignedShort(), y = in.readUnsignedShort();
                int height = in.readUnsignedShort();
                if (level < 1 || level > 2 || x > 8191 || y > 8191 || height > 16384)
                    throw new IOException("floor range");
                short[] page = result.pages.computeIfAbsent(key(level,x,y), k -> new short[2304]);
                page[x%48*48+y%48] = (short)(height == 0 ? -1 : height);
            }
            if (in.read() != -1) throw new IOException("trailing floor data");
            return result;
        } catch (IOException e) {
            System.err.println("Lower views disabled: " + e);
            return null;
        }
    }

    private static int key(int floor, int x, int y) { return floor << 16 | x/48 << 8 | y/48; }
    private int height(int floor, int x, int y) {
        if (x < 0 || y < 0 || x > 8191 || y > 8191) return -1;
        short[] page = pages.get(key(floor,x,y));
        return page == null ? 0 : page[x%48*48+y%48];
    }

    boolean supports(WorldCoordinate eye, String hash) {
        return revision.equals(hash) && eye.getLevel() >= 1 && eye.getLevel() <= 2
            && height(eye.getLevel(), eye.getX(), eye.getY()) > 0;
    }

    boolean exposed(int floor, WorldCoordinate point) {
        int story = point.getLevel(), x = point.getX(), y = point.getY();
        if (story < 0 || story >= floor || (x < 48 && y >= 432 && y < 480)) return false;
        for (int l = floor; l > story; l--) if (height(l,x,y) != 0) return false;
        return story == 0 || height(story,x,y) > 0;
    }
}
