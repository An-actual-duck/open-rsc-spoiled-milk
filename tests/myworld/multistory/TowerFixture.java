package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sector;
import orsc.NativeLayeredTerrainChunk;
import java.nio.file.*;
import java.security.MessageDigest;
import java.lang.reflect.Method;

public final class TowerFixture {
    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    public static void main(String[] args) throws Exception {
        for (String name : new String[]{"loadDoorDefinitions", "loadElevationDefinitions"}) {
            Method loader = EntityHandler.class.getDeclaredMethod(name);
            loader.setAccessible(true);
            loader.invoke(null);
        }
        Sector[] floors = new Sector[6];
        for (int n = 0; n < floors.length; n++) {
            byte[] bytes = Files.readAllBytes(Paths.get(args[0], n + ".raw"));
            StringBuilder hash = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
                hash.append(String.format("%02x", b & 255));
            NativeLayeredTerrainChunk chunk = NativeLayeredTerrainChunk.available(
                48, 0, 9, 0, 9, "raw-layered-sector-v2-u16", hash.toString(), bytes);
            floors[n] = Sector.blankLoaded();
            for (int x = 0; x < 48; x++) for (int z = 0; z < 48; z++)
                floors[n].setTile(x, z, chunk.createTile(x, z + 432));
        }
        orsc.Config.F_CACHE_DIR = Paths.get("Client_Base", "Cache").toAbsolutePath().toString();
        World world = new World(null, null, false);
        long start = System.nanoTime();
        BuildingExterior building = world.buildBuildingExterior(0, 9, floors, 8);
        System.out.println("Cold detached mesh build ms " + (System.nanoTime() - start) / 1e6);
        Renderer3DWorldChunkFrame.ChunkMesh[] meshes = building.outside().getChunks()
            .toArray(new Renderer3DWorldChunkFrame.ChunkMesh[0]);
        check(meshes.length == 7, "six stories and one roof");
        WholeRamData.Pool pool = new WholeRamData.Pool();
        int[] ids = new int[meshes.length];
        for (int i = 0; i < meshes.length; i++) {
            Renderer3DWorldChunkFrame.ChunkMesh m = meshes[i];
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, roofLow = Integer.MAX_VALUE;
            for (int t = 0; t < m.getTriangleCount(); t++) {
                for (int j = 0; j < 3; j++) {
                    int height = -m.getVertexCoord(m.getIndex(t * 3 + j) * 3 + 1);
                    if (m.getTriangleModelKind(t) == Renderer3DModelKind.ROOF)
                        roofLow = Math.min(roofLow, height);
                    else {
                        low = Math.min(low, height);
                        high = Math.max(high, height);
                    }
                }
            }
            if (i < 6) {
                System.out.printf("L%d walls %d..%d triangles %d%n", i, low, high, m.getWallTriangles());
                check(low == 384 + i * 275 && high == low + 275, "story base and top");
                check(m.getRoofTriangles() == 0, "premature roof");
            } else {
                check(roofLow == 2034 && m.getWallTriangles() == 0, "roof alignment");
                System.out.printf("Roof base %d triangles %d%n", roofLow, m.getRoofTriangles());
            }
            ids[i] = m.captureWholeRamCell(pool);
        }
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        pool.write(new WholeRamIO.Output(bytes));
        WholeRamData.Pool restored = WholeRamData.Pool.read(new WholeRamIO.Input(
            new java.io.ByteArrayInputStream(bytes.toByteArray())));
        for (int i = 0; i < ids.length; i++) {
            Renderer3DWorldChunkFrame.ChunkMesh copy =
                Renderer3DWorldChunkFrame.ChunkMesh.restoreWholeRamCell(restored, ids[i]);
            check(copy.getTriangleCount() == meshes[i].getTriangleCount(), "prepared triangle count");
            for (int j = 0; j < copy.getIndexCount(); j++) for (int axis = 0; axis < 3; axis++)
                check(copy.getVertexCoord(copy.getIndex(j)*3 + axis)
                    == meshes[i].getVertexCoord(meshes[i].getIndex(j)*3 + axis), "prepared vertex");
        }
        System.out.println("Prepared geometry pool bytes " + bytes.size());
        BuildingExterior.Cutaway cut = building.new Cutaway();
        for (int pass = 0; pass < 10; pass++) for (int step = 0; step <= 10; step++) {
            int active = Math.min(step, 10 - step);
            Renderer3DWorldChunkFrame frame = cut.through(active);
            check(frame == cut.through(active), "rebuilt unchanged cutaway");
            check(frame.getChunkCount() == active + 1, "cutaway count");
            for (int i = 0; i <= active; i++)
                check(frame.getChunks().get(i) == meshes[i], "retained story lost");
        }
        check(floors[5].getTile(6,40).groundOverlay == 8, "opening changed");
        floors[3].getTile(10,10).roofTexture = 3;
        try {
            world.buildBuildingExterior(0, 9, floors, 8);
            throw new AssertionError("Accepted ambiguous intermediate roof");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("Intermediate roof"), "unexpected exception");
        }
    }
}
