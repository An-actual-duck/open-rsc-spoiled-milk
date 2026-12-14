package orsc.graphics.three;

import com.openrsc.client.model.Sector;
import com.openrsc.client.entityhandling.EntityHandler;
import orsc.NativeLayeredTerrainSnapshot;
import java.io.*;
import java.util.*;

/** Optional private pilot resource. Faces use sector-local coordinates, with absolute elevation. */
final class BuildingSkin {
    static final int FORMAT = 0x42534b32;
    private static final int SIDE = World.SECTION_SIZE;
    private static final BuildingSkin INSTALLED = readResource();
    final int sectorX, sectorZ, top;
    int ground, rise;
    final String revision;
    final boolean[] cover = new boolean[SIDE * SIDE];
    final List<Face> faces = new ArrayList<>();

    static final class Face {
        final int story, front, back;
        final int[] xyz;
        final Renderer3DMaterialFamily material;
        final float start, scale;

        Face(int story, Renderer3DMaterialFamily material, int front, int back, int[] xyz, float start, float scale) {
            this.story = story;
            this.material = material;
            this.front = front;
            this.back = back;
            this.xyz = xyz;
            this.start = start;
            this.scale = scale;
        }
    }

    BuildingSkin(String revision, int sectorX, int sectorZ, int top) {
        this.revision = revision;
        this.sectorX = sectorX;
        this.sectorZ = sectorZ;
        this.top = top;
    }

    // Merge adjacent solid-color squares. Textured floors keep their native UV scale.
    void addFloor(Sector floor, int height, int story, int[] palette) {
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE;) {
                int overlay = floor.getTile(x, z).groundOverlay & 255;
                if ((overlay == 0 && story > 0) || overlay == 8) {
                    x++;
                    continue;
                }
                int color = overlay == 0 ? palette[floor.getTile(x, z).groundTexture & 255] : EntityHandler.getTileDef(overlay - 1).getColour();
                int end = x + 1;
                while (overlay != 0 && color < 0 && end < SIDE && (floor.getTile(end, z).groundOverlay & 255) == overlay) end++;
                int l = x * 128, r = end * 128, a = z * 128, b = a + 128;
                faces.add(new Face(story, Renderer3DMaterialFamily.TERRAIN, color, color,
                    new int[]{r,-height,a, l,-height,a, l,-height,b, r,-height,b}, 0, 1));
                x = end;
            }
        }
    }

    private static BuildingSkin readResource() {
        InputStream resource = BuildingSkin.class.getResourceAsStream("/map-runtime/building-pilot.bin");
        if (resource == null) return null;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(resource))) {
            if (in.readInt() != FORMAT) throw new IOException("version");
            BuildingSkin skin = new BuildingSkin(in.readUTF(), in.readInt(), in.readInt(), in.readInt());
            skin.ground = in.readUnsignedShort();
            skin.rise = in.readUnsignedShort();
            if (skin.rise == 0 || skin.top < 1 || skin.top > 32) throw new IOException("height");
            for (int i = 0; i < skin.cover.length; i++) skin.cover[i] = in.readBoolean();
            int count = in.readInt();
            if (count < 1 || count > 65536) throw new IOException("face count");
            for (int i = 0; i < count; i++) {
                int story = in.readUnsignedByte();
                if (story > skin.top + 1) throw new IOException("story");
                Renderer3DMaterialFamily family = Renderer3DMaterialFamily.valueOf(in.readUTF());
                int front = in.readInt(), back = in.readInt();
                float start = in.readFloat(), scale = in.readFloat();
                int length = in.readUnsignedByte();
                if (length != 9 && length != 12) throw new IOException("vertices");
                int[] coords = new int[length];
                for (int v = 0; v < length; v++) coords[v] = in.readInt();
                skin.faces.add(new Face(story, family, front, back, coords, start, scale));
            }
            if (in.read() != -1) throw new IOException("trailing data");
            return skin;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Ignoring invalid building preview: " + e);
            return null;
        }
    }

    static boolean covers(NativeLayeredTerrainSnapshot snapshot, int tileX, int tileZ) {
        BuildingSkin skin = INSTALLED;
        if (skin == null || snapshot == null || snapshot.getLevel() != 0
                || !skin.revision.equals(snapshot.getManifestSha256())
                || !"global".equals(snapshot.getWorldSpace())) return false;
        int x = tileX - skin.sectorX * SIDE, z = tileZ - skin.sectorZ * SIDE;
        return x >= 0 && z >= 0 && x < SIDE && z < SIDE && skin.cover[x * SIDE + z];
    }

    // Tag the detached window only. The source snapshot and collision tiles stay unchanged.
    static void attach(Sector[] window, NativeLayeredTerrainSnapshot snapshot, int x, int z) {
        BuildingSkin skin = INSTALLED;
        if (skin == null || !skin.revision.equals(snapshot.getManifestSha256())
                || !"global".equals(snapshot.getWorldSpace()) || snapshot.getLevel() < 0
                || snapshot.getLevel() > skin.top) return;
        int dx = skin.sectorX * SIDE - x, dz = skin.sectorZ * SIDE - z;
        if (dx < 0 || dz < 0 || dx >= World.LOCAL_TILE_COUNT || dz >= World.LOCAL_TILE_COUNT
                || dx + SIDE > World.LOCAL_TILE_COUNT || dz + SIDE > World.LOCAL_TILE_COUNT
                || (snapshot.getLevel() == 0 && (dx % SIDE != 0 || dz % SIDE != 0))) return;
        int index = dz / SIDE * World.ACTIVE_SECTION_GRID + dx / SIDE;
        // Reject partial 24-tile streaming pages. Only a complete, matching sector may replace a shell.
        for (int u = 0; u < SIDE; u += 24) for (int v = 0; v < SIDE; v += 24) {
            if (!snapshot.covers("global", snapshot.getLevel(), x + dx + u, z + dz + v)) return;
        }
        // Upper presentation planes can split a single logical sector across several pages.
        boolean[] holes = new boolean[SIDE * SIDE];
        for (int u = 0; u < SIDE; u++) for (int v = 0; v < SIDE; v++) {
            int px = dx + u, pz = dz + v;
            Sector s = window[pz / SIDE * World.ACTIVE_SECTION_GRID + px / SIDE];
            if (s == null) return;
            int overlay = s.getTile(px % SIDE, pz % SIDE).groundOverlay & 255;
            holes[u * SIDE + v] = overlay == 0 || overlay == 8;
        }
        window[index] = new Page(window[index], skin, snapshot.getLevel(), dx, dz, holes);
    }

    static final class Page extends Sector {
        final BuildingSkin skin;
        final int level, dx, dz;
        final boolean[] holes;
        @Override public Sector copy() {
            return new Page(super.copy(), skin, level, dx, dz, holes);
        }
        Page(Sector source, BuildingSkin skin, int level, int dx, int dz, boolean[] holes) {
            super(source.isLoaded());
            this.skin = skin;
            this.level = level;
            this.dx = dx;
            this.dz = dz;
            this.holes = holes;
            for (int x = 0; x < SIDE; x++) for (int z = 0; z < SIDE; z++)
                setTile(x, z, source.getTile(x, z));
        }
    }
}
