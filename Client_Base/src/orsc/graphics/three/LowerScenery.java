package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import java.util.Arrays;

/** Complete viewer-specific approach. Group by sixteen-tile cells to retain unchanged meshes. */
public final class LowerScenery {
    public static final int LIMIT = 640;
    private static final int GROUND = BuildingSkin.WIDTH * BuildingSkin.HEIGHT;
    private static final int PAGE = 48 * 48;
    static final int CELLS = GROUND / (16 * 16);
    private final int[][] cells = new int[CELLS][];

    private LowerScenery() {}

    public static LowerScenery decode(int[] words, int floor) {
        if (words.length > LIMIT) return null;
        LowerScenery result = new LowerScenery();
        int[] counts = new int[CELLS];
        int previous = -1;
        for (int word : words) {
            int address = word >>> 16;
            if (word < previous || address >= GROUND + (floor - 1) * PAGE
                    || (word & 8191) >= EntityHandler.objectCount()) return null;
            if (address < GROUND && (x(address) >= 95 || row(address) >= 143)) return null;
            counts[cell(word)]++;
            previous = word;
        }
        for (int i = 0; i < CELLS; i++) result.cells[i] = new int[counts[i]];
        for (int i = words.length - 1; i >= 0; i--) {
            int cell = cell(words[i]);
            result.cells[cell][--counts[cell]] = words[i];
        }
        return result;
    }

    // Ground addresses start at (0,384), upper pages at the tower origin (0,432).
    private static int x(int address) {
        return address < GROUND ? address % 96 : (address - GROUND) % 48;
    }

    private static int row(int address) {
        return address < GROUND ? address / 96 : 48 + (address - GROUND) % PAGE / 48;
    }

    private static int cell(int word) {
        int address = word >>> 16;
        return x(address) / 16 + 6 * (row(address) / 16);
    }

    boolean matches(LowerScenery other, int cell) {
        return other == this || (other != null && Arrays.equals(cells[cell], other.cells[cell]));
    }

    boolean empty(int cell) { return cells[cell].length == 0; }

    Renderer3DWorldChunkFrame.ChunkMesh build(int cell, BuildingSkin.Page page,
            Renderer3DWorldChunkFrame.ChunkMesh anchor, java.util.function.IntFunction<RSModel> cloneModel) {
        int ox = cell % 6 * 16, oz = cell / 6 * 16 - 48;
        RSModel[] models = new RSModel[cells[cell].length];
        int count = 0;
        for (int word : cells[cell]) {
            int id = word & 8191, direction = (word >>> 13) & 7, address = word >>> 16;
            int story = address < GROUND ? 0 : 1 + (address - GROUND) / PAGE;
            int x = x(address), z = row(address) - 48;
            GameObjectDef def = EntityHandler.getObjectDef(id);
            if (def == null || def.modelID < 0 || def.isInteractionOnly()) continue;
            RSModel clone = cloneModel.apply(id);
            if (clone == null) continue;
            boolean straight = direction == 0 || direction == 4;
            int width = straight ? def.getWidth() : def.getHeight();
            int depth = straight ? def.getHeight() : def.getWidth();
            int y = story > 0 ? page.skin.datum(story) : page.skin.streetHeight(x * 128 + width * 64, (432 + z) * 128 + depth * 64);
            models[count] = StaticSceneryModels.gameObject(clone, def, id, x - ox, z - oz,
                direction, 128, count, y - page.skin.datum(page.level));
            count++;
        }
        if (count == 0) return null;
        return RSModel.buildRenderer3DObjectChunkMesh(anchor.getPlane(), anchor.getCenterSectionX(),
            anchor.getCenterSectionY(), anchor.getOriginWorldX() + ox * 128, anchor.getOriginWorldZ() + oz * 128,
            models, count, Renderer3DWorldChunkFrame.CHUNK_ROLE_STATIC_OBJECTS);
    }
}
