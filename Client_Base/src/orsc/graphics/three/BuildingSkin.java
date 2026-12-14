package orsc.graphics.three;

import com.openrsc.client.model.Sector;
import com.openrsc.client.entityhandling.EntityHandler;
import orsc.NativeLayeredTerrainSnapshot;
import java.io.*;
import java.util.*;

/** Optional private pilot resource. Faces use sector-local coordinates, with absolute elevation. */
final class BuildingSkin {
    static final int FORMAT = 0x42534b38;
    private static final int SIDE = World.SECTION_SIZE;
    private static final BuildingSkin INSTALLED = readResource();
    final int sectorX, sectorZ, top;
    int ground, rise;
    boolean general;
    final String revision;
    final boolean[] cover = new boolean[SIDE * SIDE];
    final List<Face> faces = new ArrayList<>();

    // The tower sits at the X boundary. Bake through the neighboring pages
    // on the three available sides, leaving a vertex for interpolation.
    static final int WIDTH = SIDE * 2, HEIGHT = SIDE * 3;
    static final int FIRST_Y = 384;
    int[] street = new int[WIDTH * HEIGHT];

    int heightAt(int story, int x, int z) {
        if (story == 0) return streetHeight(x,z);
        return general ? UpperWorld.INSTANCE.height(story,x>>7,z>>7) : datum(story);
    }

    int streetHeight(int x, int z) {
        int stride = general ? HEIGHT : WIDTH;
        int u = (x >> 7) - (sectorX - (general ? 1 : 0)) * SIDE;
        int v = (z >> 7) - (general ? (sectorZ-1)*SIDE : FIRST_Y);
        if (u < 0 || u >= stride - 1 || v < 0 || v >= HEIGHT - 1) return ground;
        int index = v * stride + u, fx = x & 127, fz = z & 127;
        int step = 1;
        if (fx + fz > 128) {
            index += stride + 1;
            step = -1;
            fx = 128 - fx;
            fz = 128 - fz;
        }
        int h = street[index];
        return h + (street[index + step] - h) * fx / 128 + (street[index + step * stride] - h) * fz / 128;
    }

    static final class Face {
        final int story, through, front, back;
        final int[] xyz;
        final Renderer3DMaterialFamily material;
        final float start, scale;
        int[] lights, blend, strength;
        int variation;

        void shading(int[] lights, int[] blend, int[] strength, int variation) {
            this.lights = lights;
            this.blend = blend;
            this.strength = strength;
            this.variation = variation;
        }

        Face(int story, int through, Renderer3DMaterialFamily material, int front, int back, int[] xyz, float start, float scale) {
            this.story = story;
            this.through = through;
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

    // The ground view keeps authored elevations. Upper floors use a local zero.
    int datum(int level) {
        return level == 0 ? 0 : ground + rise * level;
    }

    // First solid tile above each column stops vertical visibility. Keep the full
    // exterior available for the ground view, independent of the cutaway.
    static int[] visibleThrough(Sector[] floors, int story) {
        int[] result = new int[SIDE * SIDE];
        for (int i = 0; i < result.length; i++) {
            int last = story;
            while (last + 1 < floors.length) {
                int overlay = floors[last + 1].getTile(i).groundOverlay & 255;
                if (overlay != 0 && overlay != 8) break;
                last++;
            }
            result[i] = last;
        }
        return result;
    }

    // Walls are visible from either neighboring column. Keep diagonal faces
    // and the sector perimeter conservatively for oblique viewing angles.
    static int wallThrough(int[] visibility, int[] xyz, int top) {
        int x = Math.min(xyz[0], xyz[9]) / 128;
        int z = Math.min(xyz[2], xyz[11]) / 128;
        if (x <= 0 || x >= SIDE || z <= 0 || z >= SIDE) return top;
        int i = x * SIDE + z;
        if (xyz[0] == xyz[9]) return Math.max(visibility[i], visibility[i - SIDE]);
        if (xyz[2] == xyz[11]) return Math.max(visibility[i], visibility[i - 1]);
        return top;
    }

    // Merge adjacent solid-color squares. Textured floors keep their native UV scale.
    void addFloor(Sector floor, int height, int story, int[] palette, int[] visibility) {
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE;) {
                int overlay = floor.getTile(x, z).groundOverlay & 255;
                if ((overlay == 0 && story > 0) || overlay == 8) {
                    x++;
                    continue;
                }
                int color = overlay == 0 ? palette[floor.getTile(x, z).groundTexture & 255] : EntityHandler.getTileDef(overlay - 1).getColour();
                int through = visibility[x * SIDE + z];
                int end = x + 1;
                while (overlay != 0 && color < 0 && end < SIDE && visibility[end * SIDE + z] == through
                        && (floor.getTile(end, z).groundOverlay & 255) == overlay) end++;
                int l = x * 128, r = end * 128, a = z * 128, b = a + 128;
                faces.add(new Face(story, through, Renderer3DMaterialFamily.TERRAIN, Scene.TRANSPARENT, color,
                    new int[]{r,-height,a, l,-height,a, l,-height,b, r,-height,b}, 0, 1));
                x = end;
            }
        }
    }

    private static BuildingSkin readResource() {
        if (!Boolean.parseBoolean(System.getProperty("spoiledmilk.lowerViewPilot", "true"))) return null;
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
                int story = in.readUnsignedByte(), through = in.readUnsignedByte();
                if (story > skin.top + 1 || through > skin.top + 1 || through < story) throw new IOException("story");
                Renderer3DMaterialFamily family = Renderer3DMaterialFamily.valueOf(in.readUTF());
                int front = in.readInt(), back = in.readInt();
                float start = in.readFloat(), scale = in.readFloat();
                int length = in.readUnsignedByte();
                if (length != 9 && length != 12) throw new IOException("vertices");
                int[] coords = new int[length];
                for (int v = 0; v < length; v++) coords[v] = in.readInt();
                Face face = new Face(story, through, family, front, back, coords, start, scale);
                if (in.readBoolean()) {
                    int n = length / 3;
                    int[] lights = new int[n], blend = new int[n], strength = new int[n];
                    for (int j = 0; j < n; j++) {
                        lights[j] = in.readInt();
                        blend[j] = in.readInt();
                        strength[j] = in.readInt();
                    }
                    face.shading(lights, blend, strength, in.readInt());
                }
                skin.faces.add(face);
            }
            for (int i = 0; i < skin.street.length; i++) skin.street[i] = in.readUnsignedShort();
            if (in.read() != -1) throw new IOException("trailing data");
            return skin;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Ignoring invalid building preview: " + e);
            return null;
        }
    }

    static boolean ownsLanding(NativeLayeredTerrainSnapshot snapshot) {
        BuildingSkin skin = INSTALLED;
        return skin != null && snapshot != null && snapshot.getLevel() >= 0 && snapshot.getLevel() <= skin.top
            && skin.revision.equals(snapshot.getManifestSha256()) && "global".equals(snapshot.getWorldSpace())
            && snapshot.getPresentationChunkSize() == SIDE
            && snapshot.getCurrentChunkX() == skin.sectorX && snapshot.getCurrentChunkY() == skin.sectorZ;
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
        UpperWorld atlas = UpperWorld.INSTANCE;
        int sx = Math.floorDiv(x+72,48), sz = Math.floorDiv(z+72,48);
        if (atlas != null && snapshot.getLevel() >= 1 && snapshot.getLevel() <= 2
                && "global".equals(snapshot.getWorldSpace()) && atlas.revision.equals(snapshot.getManifestSha256())
                && atlas.supportedSector(snapshot) && window[4] != null) {
            BuildingSkin tag = new BuildingSkin(atlas.revision,sx,sz,2);
            tag.general = true;
            window[4] = new Page(window[4],tag,snapshot.getLevel(),sx*48-x,sz*48-z,new boolean[2304]);
            return;
        }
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

    // Only enclosed voids have inner sides. Flood from the sector boundary so
    // open air beside the tower never becomes a solid curtain over the street.
    static void openingEdges(boolean[] holes, int rise, java.util.function.Consumer<int[]> sink) {
        boolean[] inside = holes.clone();
        int[] queue = new int[holes.length];
        int tail = 0;
        for (int i = 0; i < holes.length; i++) {
            int x = i / SIDE, z = i % SIDE;
            if (inside[i] && (x == 0 || z == 0 || x == SIDE-1 || z == SIDE-1)) {
                inside[i] = false;
                queue[tail++] = i;
            }
        }
        int[] steps = {-SIDE, SIDE, -1, 1};
        for (int head = 0; head < tail; head++) {
            for (int step : steps) {
                int next = queue[head] + step;
                // Both sides of a wrapped row are already outside.
                if (next >= 0 && next < inside.length && inside[next]) {
                    inside[next] = false;
                    queue[tail++] = next;
                }
            }
        }
        for (int i = 0; i < inside.length; i++) {
            if (!inside[i]) continue;
            int x = i / SIDE * 128, z = i % SIDE * 128;
            for (int step : steps) {
                if (holes[i + step]) continue;
                int x0 = step == SIDE ? x + 128 : x;
                int z0 = step == 1 ? z + 128 : z;
                int x1 = Math.abs(step) == 1 ? x + 128 : x0;
                int z1 = Math.abs(step) == SIDE ? z + 128 : z0;
                sink.accept(new int[]{x0,0,z0, x0,rise,z0, x1,rise,z1, x1,0,z1});
            }
        }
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
