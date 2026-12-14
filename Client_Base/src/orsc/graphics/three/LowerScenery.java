package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import java.util.Arrays;

/** Complete viewer-specific approach. Group by eight-tile cells to retain unchanged meshes. */
public final class LowerScenery {
    public static final int LIMIT = 192;
    static final int CELLS = 48;
    private final int[][] cells = new int[CELLS][];

    private LowerScenery() {}

    public static LowerScenery decode(int[] words, int floor) {
        if (words.length > LIMIT) return null;
        LowerScenery result = new LowerScenery();
        int[] counts = new int[CELLS];
        int previous = -1;
        for (int word : words) {
            int story = (word >>> 16) & 7, row = (word >>> 19) & 63;
            if (word < previous || (word >>> 25) >= 48 || row >= 63 || story >= floor
                    || (row >= 45 && story != 0) || (word & 8191) >= EntityHandler.objectCount()) return null;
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

    private static int cell(int word) {
        return (word >>> 28) + 6 * ((word >>> 22) & 7);
    }

    boolean matches(LowerScenery other, int cell) {
        return other == this || (other != null && Arrays.equals(cells[cell], other.cells[cell]));
    }

    boolean empty(int cell) { return cells[cell].length == 0; }

    Renderer3DWorldChunkFrame.ChunkMesh build(int cell, BuildingSkin.Page page,
            Renderer3DWorldChunkFrame.ChunkMesh anchor, java.util.function.IntFunction<RSModel> cloneModel) {
        int ox = cell % 6 * 8, oz = cell / 6 * 8;
        RSModel[] models = new RSModel[cells[cell].length];
        int count = 0;
        for (int word : cells[cell]) {
            int id = word & 8191, direction = (word >>> 13) & 7, story = (word >>> 16) & 7;
            int x = word >>> 25, z = (word >>> 19) & 63;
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
