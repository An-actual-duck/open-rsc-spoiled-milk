package orsc.graphics.three;

import java.util.Arrays;
import orsc.graphics.three.Renderer3DWorldChunkFrame.ChunkMesh;

/**
 * Static draw data for a single building. Story indices follow the authored
 * order and never select a gameplay plane. Keep the cap separate so entering
 * the top floor does not require remeshing its walls.
 */
final class BuildingExterior {
    private final ChunkMesh[] walls;
    private final Renderer3DWorldChunkFrame outside;

    BuildingExterior(ChunkMesh[] walls, ChunkMesh cap) {
        this.walls = walls.clone();
        ChunkMesh[] complete = Arrays.copyOf(walls, walls.length + 1);
        complete[walls.length] = cap;
        outside = Renderer3DWorldChunkFrame.fromChunks(Arrays.asList(complete));
    }

    Renderer3DWorldChunkFrame outside() {
        return outside;
    }

    /** Owned by one view. Repeated frames and stair turns reuse the same geometry. */
    final class Cutaway {
        private int visibleCount = -1;
        private Renderer3DWorldChunkFrame view;

        Renderer3DWorldChunkFrame through(int story) {
            if (story < 0 || story >= walls.length) throw new IllegalArgumentException("Unknown story");
            if (visibleCount != story + 1) {
                view = Renderer3DWorldChunkFrame.fromChunks(Arrays.asList(walls).subList(0, story + 1));
                visibleCount = story + 1;
            }
            return view;
        }
    }
}
