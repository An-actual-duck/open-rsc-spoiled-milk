package orsc.graphics.three;

import orsc.NativeLayeredTerrainChunk;
import com.openrsc.client.model.Sector;
import java.security.MessageDigest;
import java.util.zip.GZIPInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Sparse floor coverage. Unsupported footprints still block the view through them. */
public final class UpperWorld {
    static final UpperWorld INSTANCE = Boolean.parseBoolean(System.getProperty("spoiledmilk.lowerViewPilot", "true")) ? load() : null;
    final String revision;
    private final Map<Integer, java.util.BitSet> decks = new HashMap<>();
    private final Map<Integer, byte[]> data = new HashMap<>();
    private final Map<Integer, short[]> pages = new HashMap<>();

    private UpperWorld(String revision) { this.revision = revision; }

    private static UpperWorld load() {
        try (InputStream file = UpperWorld.class.getResourceAsStream("/map-runtime/upper-views.bin")) {
            if (file == null) return null;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            DataInputStream in = new DataInputStream(new java.security.DigestInputStream(file, digest));
            if (in.readInt() != 0x55505631) throw new IOException("floor version");
            byte[] hash = new byte[64];
            in.readFully(hash);
            UpperWorld result = new UpperWorld(new String(hash, StandardCharsets.US_ASCII));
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
            try (InputStream raw = UpperWorld.class.getResourceAsStream("/map-runtime/upper-terrain.bin")) {
                if (raw == null) return null;
                DataInputStream pages = new DataInputStream(new java.io.BufferedInputStream(raw));
                byte[] expected = new byte[32];
                pages.readFully(expected);
                if (!MessageDigest.isEqual(expected,digest.digest())) throw new IOException("atlas mismatch");
                if (pages.readInt() != 0x55505432) throw new IOException("terrain version");
                int decks = pages.readInt();
                if (decks < 0 || decks > n) throw new IOException("deck count");
                for (int i=0; i<decks; i++) {
                    int l = pages.readUnsignedByte(), x = pages.readUnsignedShort(), z = pages.readUnsignedShort();
                    if (result.height(l,x,z) <= 0) throw new IOException("orphan deck");
                    result.decks.computeIfAbsent(key(l,x,z), k -> new java.util.BitSet(2304)).set(x%48*48+z%48);
                }
                for (int l; (l = pages.read()) >= 0;) {
                    int sx = pages.readUnsignedShort(), sz = pages.readUnsignedShort();
                    int stride = pages.readUnsignedByte();
                    if (l > 2 || sx > 170 || sz > 170 || (stride != 10 && stride != 11)) throw new IOException("atlas range");
                    byte[] packed = new byte[pages.readUnsignedShort()];
                    pages.readFully(packed);
                    byte[] bytes = new byte[2304 * stride];
                    try (DataInputStream sector = new DataInputStream(new GZIPInputStream(new java.io.ByteArrayInputStream(packed)))) {
                        sector.readFully(bytes);
                        if (sector.read() != -1) throw new IOException("atlas length");
                    }
                    result.data.put(key(l,sx*48,sz*48),bytes);
                }
            }
            return result;
        } catch (IOException | java.security.NoSuchAlgorithmException e) {
            System.err.println("Lower views disabled: " + e);
            return null;
        }
    }

    private static int key(int floor, int x, int y) { return floor << 16 | x/48 << 8 | y/48; }
    int height(int floor, int x, int y) {
        if (x < 0 || y < 0 || x > 8191 || y > 8191) return -1;
        short[] page = pages.get(key(floor,x,y));
        return page == null ? 0 : page[x%48*48+y%48];
    }

    boolean supportedSector(orsc.NativeLayeredTerrainSnapshot snapshot) {
        int size = snapshot.getPresentationChunkSize();
        int x = snapshot.getCurrentChunkX()*size;
        int z = snapshot.getCurrentChunkY()*size;
        if (x < 0 || z < 0 || x > 8191 || z > 8191) return false;
        short[] page = pages.get(key(snapshot.getLevel(),x,z));
        if (page != null) for (short h : page) if (h > 0) return true;
        return false;
    }

    public static boolean valid(int x, int z, int story, int level) {
        return INSTANCE != null && level > 0 && level <= 2 && story >= 0 && story < level
            && INSTANCE.visible(x,z,story,level);
    }

    boolean visible(int x, int z, int story, int level) {
        for (int l = level; l > story; l--) if (height(l,x,z) != 0) return false;
        return story == 0 || height(story,x,z) > 0;
    }

    boolean isBuilding(int l,int x,int z) {
        if (height(l,x,z) <= 0) return false;
        java.util.BitSet deck = decks.get(key(l,x,z));
        return deck == null || !deck.get(x%48*48+z%48);
    }

    boolean groundVisible(int x, int z, int level) {
        for (int l=level; l>0; l--) {
            int h = height(l,x,z);
            if (h == 0) continue;
            if (h < 0) return false;
            java.util.BitSet mask = decks.get(key(l,x,z));
            if (mask == null || !mask.get(x%48*48 + z%48)) return false;
        }
        return true;
    }

    Sector[] window(int story, int sx, int sz) {
        Sector[] result = new Sector[9];
        for (int i=0; i<9; i++) {
            int x = sx+i%3-1, z = sz+i/3-1;
            Sector sector = result[i] = Sector.blankLoaded();
            byte[] bytes = x < 0 || z < 0 ? null : data.get(key(story,x*48,z*48));
            if (bytes == null) continue;
            NativeLayeredTerrainChunk chunk = NativeLayeredTerrainChunk.available(
                48,x,z,x,z,bytes.length == 23040 ? "raw-layered-sector-v1" : "raw-layered-sector-v2-u16",revision,bytes);
            for (int u=0; u<48; u++) for (int v=0; v<48; v++)
                sector.setTile(u,v,chunk.createTile(x*48+u,z*48+v));
        }
        return result;
    }
}
