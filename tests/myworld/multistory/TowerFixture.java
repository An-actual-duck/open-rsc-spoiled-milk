package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sector;
import orsc.NativeLayeredTerrainChunk;
import orsc.NativeLayeredTerrainSnapshot;
import java.nio.file.*;
import java.security.MessageDigest;
import java.lang.reflect.Method;

public final class TowerFixture {
    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    public static void main(String[] args) throws Exception {
        for (String name : new String[]{"loadDoorDefinitions", "loadElevationDefinitions", "loadTileDefinitions", "loadGameObjectDefinitionsA", "loadGameObjectDefinitionsB"}) {
            Method loader = EntityHandler.class.getDeclaredMethod(name);
            loader.setAccessible(true);
            loader.invoke(null);
        }
        // The pilot targets one verified map. Reject revised or mixed tower input.
        String[] expectedHashes = {
            "f1ebb0e6767262f9211716b082ce984506b881a1a19d1477a3e2435bcda29c0e",
            "aefdda9517f8f7f579afa4d2dfd8671809dc838dc02b9226e99beb844862abd3",
            "53d4073636b63f603e112287177b957da2dbbcc608bb2b70dce4192f293be8c5",
            "86bfd5aeb7fcb19cc0014dffdeef606aff7c70db55c0a8e53d0f9fdd658b3efa",
            "85edd7283679832c2847e847e3dc496384ac5847547873e188a8a5aa83f6a9d9",
            "52e53b27dfbb1b3be104d0fdcafe562e7c08d3c787450749efe4e1c421ebffb7"
        };
        NativeLayeredTerrainChunk ground = null;
        Sector[] floors = new Sector[6];
        for (int n = 0; n < floors.length; n++) {
            byte[] bytes = Files.readAllBytes(Paths.get(args[0], n + ".raw"));
            StringBuilder hash = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
                hash.append(String.format("%02x", b & 255));
            check(expectedHashes[n].equals(hash.toString()), "unreviewed source for level " + n);
            NativeLayeredTerrainChunk chunk = NativeLayeredTerrainChunk.available(
                48, 0, 9, 0, 9, "raw-layered-sector-v2-u16", hash.toString(), bytes);
            if (n == 0) ground = chunk;
            floors[n] = Sector.blankLoaded();
            for (int x = 0; x < 48; x++) for (int z = 0; z < 48; z++)
                floors[n].setTile(x, z, chunk.createTile(x, z + 432));
        }
        orsc.Config.F_CACHE_DIR = Paths.get("Client_Base", "Cache").toAbsolutePath().toString();
        World world = new World(null, null, false);
        String manifest = "d476cdc56105ef05ae2a030a1029bf982a1a939fd57f50bb19c7c75ffb2dd7a1";
        BuildingSkin skin = new BuildingSkin(manifest, 0, 9, 5);
        int[] groundView = BuildingSkin.visibleThrough(floors, 0);
        check(groundView[22*48 + 40] == 0, "solid interior floor exposed");
        check(groundView[22*48 + 46] == 5, "entrance street hidden");
        for (int level = 1; level <= 5; level++) {
            int x = level % 2 == 1 ? 6 : 37;
            boolean[] holes = new boolean[48 * 48];
            for (int i = 0; i < holes.length; i++) {
                int overlay = floors[level].getTile(i).groundOverlay & 255;
                holes[i] = overlay == 0 || overlay == 8;
            }
            java.util.List<int[]> edges = new java.util.ArrayList<>();
            BuildingSkin.openingEdges(holes, 275, edges::add);
            check(edges.size() == (level == 4 ? 18 : 10), "unexpected edges on " + level + " count " + edges.size());
            for (int[] e : edges) {
                check(e[1] == 0 && e[4] == 275 && e[7] == 275 && e[10] == 0, "edge height");
                check(Math.abs(e[0]-e[6]) + Math.abs(e[2]-e[8]) == 128, "edge width");
                int u = Math.min(e[0], e[6])/128, v = Math.min(e[2], e[8])/128;
                int index = u*48 + v;
                check(holes[index] != holes[index - (e[0] == e[6] ? 48 : 1)], "internal edge");
            }
            int[] visible = BuildingSkin.visibleThrough(floors, level - 1);
            for (int i = x; i <= x + 1; i++) for (int z = 40; z <= 42; z++)
                check(visible[i*48 + z] == level, "blocked flight " + level);
            check(visible[(x+2)*48 + 41] == level - 1, "exposed covered tile " + level);
        }
        check(BuildingSkin.visibleThrough(floors, 3)[30*48+14] == 4, "shaft should close at level five");
        check(BuildingSkin.wallThrough(groundView, new int[]{22*128,0,42*128,0,0,0,0,0,0,23*128,0,42*128},5) == 5,
            "outside wall masked");
        long start = System.nanoTime();
        BuildingExterior building = world.buildBuildingExterior(0, 9, floors, 8, skin);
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
        if (args.length == 2 && args[1].equals("--installed")) {
            BuildingExteriors display = new BuildingExteriors();
            Renderer3DWorldChunkFrame base = Renderer3DWorldChunkFrame.EMPTY;
            int street = display.append(base,22,478,-48,384,false).getTotalTriangleCount();
            int full = display.append(base,22,478,-48,384,false,skin).getTotalTriangleCount();
            int uncapped = display.append(base,22,478,-48,384,true,skin).getTotalTriangleCount();
            check(full > uncapped && uncapped > street, "tower walls and cap independent");
            check(display.append(base,22,478,-48,384,false).getTotalTriangleCount()==street,
                "tower not removed after cutaway");
            checkInstalled(world, floors, ground, manifest);
        } else if (args.length == 2) {
            Sector[] window = new Sector[9];
            for (int i = 0; i < 9; i++) window[i] = Sector.blankLoaded();
            window[1] = neighbor(0,8,"6cd781d354b0795debd733a6f89aed41534f2f206b295c7c271e605b3ac15fc0");
            window[2] = neighbor(1,8,"552fc7bf2748077c075b0d82cbba294931bf8518c7b51940faa6ce5ac9f859d4");
            window[4] = floors[0];
            window[5] = neighbor(1,9,"7c3be8c3706f632068004b3b58ad9ca9b308634705589faeb8b5c42317be7c54");
            window[7] = neighbor(0,10,"2b1ef10a5422077708df926775abc53e44549987df4ad512c86352ed53d93a4a");
            window[8] = neighbor(1,10,"a5cf62abea4d1daccf61a783a86dfe20e6211dd46b46f1d4a717bfb5521ea683");
            world.bakeLowerLandscape(skin, window, groundView);
            bakeApproach(world, skin, window, groundView);
            check(skin.faces.stream().anyMatch(f -> f.lights != null && f.xyz[2] >= 48*128 && f.xyz[1] != -384),
                "sloped ground outside entrance missing");
            check(skin.faces.stream().anyMatch(f -> f.lights != null && f.xyz[2] < -40 * 128)
                && skin.faces.stream().anyMatch(f -> f.lights != null && f.xyz[2] > 88 * 128)
                && skin.faces.stream().anyMatch(f -> f.lights != null && f.xyz[0] > 88 * 128),
                "landscape clipped to old pilot footprint");
            write(skin, Paths.get(args[1]));
        }
        floors[3].getTile(10,10).roofTexture = 3;
        try {
            world.buildBuildingExterior(0, 9, floors, 8, skin);
            throw new AssertionError("Accepted ambiguous intermediate roof");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("Intermediate roof"), "unexpected exception");
        }
    }

    private static void checkInstalled(World world, Sector[] floors, NativeLayeredTerrainChunk ground, String revision) throws Exception {
        NativeLayeredTerrainChunk[] pages = new NativeLayeredTerrainChunk[9];
        for (int x = -1, i = 0; x < 2; x++) for (int y = 8; y < 11; y++)
            pages[i++] = x == 0 && y == 9 ? ground : NativeLayeredTerrainChunk.voidChunk(48, x, y);
        int[] cloned = {0};
        int[] reference = approachWords();
        java.lang.reflect.Field field = World.class.getDeclaredField("sectors");
        field.setAccessible(true);
        Renderer3DWorldChunkFrame.ChunkMesh[] retained = new Renderer3DWorldChunkFrame.ChunkMesh[6];
        for (int level : new int[]{0, 1, 2, 3, 4, 5, 4, 3, 2, 1, 10, -1}) {
            for (String hash : new String[]{revision, "0" + revision.substring(1)}) {
                NativeLayeredTerrainSnapshot snap = new NativeLayeredTerrainSnapshot(8,
                    "rsc-remastered.spoiled-milk-layered-world", "0.5.0", hash, 48, "global",
                    level, 0, 9, 1, pages);
                boolean match = revision.equals(hash);
                check(BuildingSkin.covers(snap, 22, 473) == (match && level == 0), "interior coverage");
                check(!BuildingSkin.covers(snap, 22, 474), "outside entrance covered");
                if (match && (level == 1 || level == 5)) {
                    // The legacy presentation of level one shifts logical tiles by 16.
                    int dz = level == 1 ? 64 : 48;
                    Sector[] window = new Sector[9];
                    for (int i = 0; i < 9; i++) window[i] = Sector.blankLoaded();
                    for (int x = 0; x < 48; x++) for (int z = 0; z < 48; z++)
                        window[1 + (dz + z)/48*3].setTile(x, (dz+z)%48, floors[level].getTile(x, z));
                    BuildingSkin.attach(window, snap, -48, 432-dz);
                    for (int i = 0; i < window.length; i++) window[i] = window[i].copy();
                    field.set(world, window);
                    check(world.hasLowerStreet(level), "split page or copy lost");
                    check(world.lowerViewDepth(level, level-1, 6*128, 472*128) == 275, "adjacent story depth");
                    check(world.lowerStreetDepth(level) == 275 * level, "actor registration");
                    check(!world.isLowerViewOpening(48+22, dz+40), "solid floor rejected");
                    check(world.isLowerViewOpening(48+22, dz+46), "air selectable");
                    check(world.isLowerViewOpening(48+22, dz+55), "blank approach selectable");
                    window[7].getTile(22, (dz+55)%48).groundOverlay = 3;
                    check(!world.isLowerViewOpening(48+22, dz+55), "solid neighboring floor blocked");
                    if (level == 5) check(world.isLowerViewOpening(48+6, dz+40), "stair opening selectable");
                }
                for (int index = 0; index < 9; index++) {
                    Sector[] window = new Sector[9];
                    window[index] = level >= 0 && level < floors.length ? floors[level].copy() : Sector.blankLoaded();
                    BuildingSkin.attach(window, snap, -48*(index%3), 432-48*(index/3));
                    boolean tagged = window[index] instanceof BuildingSkin.Page;
                    check(tagged == (match && level >= 0 && level <= 5), "page selection");
                    if (tagged && level > 0) {
                        BuildingSkin.Page page = (BuildingSkin.Page)window[index];
                        Renderer3DWorldChunkFrame.ChunkMesh mesh = world.lowerPresentation(page, 0);
                        // Each staircase has ten exposed edges.
                        for (int t = mesh.getTriangleCount()-20; t < mesh.getTriangleCount(); t++)
                            check(mesh.getTriangleTexture(t) == Scene.TRANSPARENT
                                && mesh.getTriangleFallbackColor(t) == 0x383028, "opening edge missing solid color");
                        field.set(world, window);
                        int before = cloned[0];
                        Renderer3DWorldChunkFrame base = Renderer3DWorldChunkFrame.fromChunks(java.util.Collections.singletonList(mesh));
                        int[] words = reference.clone();
                        LowerScenery layout = LowerScenery.decode(words, level);
                        java.util.function.IntFunction<RSModel> factory = id -> {
                            cloned[0]++;
                            RSModel model = new RSModel(3, 1);
                            model.insertVertex(0, 0, 0);
                            model.insertVertex(0, -64, 0);
                            model.insertVertex(64, 0, 0);
                            model.insertFace(3, new int[]{0,1,2}, -1, -1, false);
                            return model;
                        };
                        Renderer3DWorldChunkFrame view = world.withLowerScenery(base, layout, factory);
                        check(base.getChunkCount() == 1 && view.getChunkCount() > 2, "draw-only attachment");
                        Renderer3DWorldChunkFrame.ChunkMesh props = view.getChunks().get(1);
                        check(props.isObjectChunk() && props.getTriangleCount() > 0, "missing prop mesh");
                        check(props.getLogicalWorldOffsetX() == mesh.getLogicalWorldOffsetX()
                            && props.getLogicalWorldOffsetZ() == mesh.getLogicalWorldOffsetZ(),
                            "prop offset drift");
                        check(world.withLowerScenery(base, layout, id -> null) == view, "frame rebuilt");
                        int expected = retained[level] == null ? words.length : 0;
                        check(cloned[0] - before == expected, "duplicate prop build");
                        if (index == 4 && (level == 1 || level == 5)) {
                            int tree = ((103 * 96 + 24) << 16) | (1 << 13);
                            int door = ((90 * 96 + 22) << 16) | (6 << 13) | 1337;
                            int target = java.util.Arrays.binarySearch(words, level == 1 ? door : tree);
                            check(target >= 0, "approach placement missing");
                            words[target] = level == 1 ? door + 1 : tree | 4;
                            Renderer3DWorldChunkFrame changed = world.withLowerScenery(base, LowerScenery.decode(words, level), factory);
                            check(changed.getChunkCount() == view.getChunkCount(), "lost surroundings");
                            int changes = 0;
                            for (int j = 0; j < changed.getChunkCount(); j++)
                                if (changed.getChunks().get(j) != view.getChunks().get(j)) changes++;
                            check(changes == 1, "door or tree replacement rebuilt other cells");
                            world.withLowerScenery(base, layout, factory);
                        }
                        check(mesh == world.lowerPresentation(page, 0), "stationary cutaway rebuilt");
                        check(mesh.getVertexOffsetX() == page.dx * 128 && mesh.getVertexOffsetZ() == page.dz * 128,
                            "cutaway offset drift");
                        check(mesh.getTriangleCount() > 0 && page.skin.datum(level) == 384 + level * 275, "cutaway height");
                        if (retained[level] != null) {
                            check(mesh.getStorageSignature() == retained[level].getStorageSignature(), "storage changed");
                            check(mesh.getVertexCoord(0) == retained[level].getVertexCoord(0) + page.dx * 128, "vertex drift");
                        }
                        if (index == 0) retained[level] = mesh;
                    }
                }
            }
        }
        System.out.println("Revision, signed levels, door coverage and all nine page positions passed");
    }

    private static Sector neighbor(int x, int z, String hash) throws Exception {
        Path path = Paths.get("Client_Base", "world-builder", "packages",
            "4047dd10a42433ba1374910b6c4d76c4ae529fabb986896492cc66a7efe15d05",
            "package/terrain/global/lp0", "xp"+x+"-yp"+z+".raw");
        byte[] bytes = Files.readAllBytes(path);
        StringBuilder digest = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
            digest.append(String.format("%02x", b & 255));
        check(hash.equals(digest.toString()), "unreviewed neighboring sector");
        NativeLayeredTerrainChunk chunk = NativeLayeredTerrainChunk.available(
            48, x, z, x, z, x == 1 && z == 8 ? "raw-layered-sector-v1" : "raw-layered-sector-v2-u16", hash, bytes);
        Sector result = Sector.blankLoaded();
        for (int u = 0; u < 48; u++) for (int v = 0; v < 48; v++)
            result.setTile(u, v, chunk.createTile(x*48+u, z*48+v));
        return result;
    }

    private static void bakeApproach(World world, BuildingSkin skin, Sector[] window, int[] visibility) throws Exception {
        java.lang.reflect.Field field = World.class.getDeclaredField("sectors");
        field.setAccessible(true);
        field.set(world, window);
        java.lang.reflect.Method elevation = World.class.getDeclaredMethod("getTileElevation", int.class, int.class);
        elevation.setAccessible(true);
        for (int x = 0; x < 96; x++) for (int z = 384; z < 528; z++) {
            if (x < 48 && z >= 475 && z < 480 && (z >= 477 || (x >= 11 && x <= 33)))
                check(visibility[x * 48 + z - 432] == skin.top, "covered street column");
            skin.street[(z - 384) * 96 + x] = (Integer)elevation.invoke(world, 48 + x, z - 384);
        }
        for (int x = 0; x < 95; x++) for (int z = 384; z < 527; z++) {
            for (int f : new int[]{16, 64, 112}) {
                int px = x * 128 + f, pz = z * 128 + f;
                check(skin.streetHeight(px, pz) == world.getElevation(px + 48 * 128, pz - 384 * 128),
                    "street elevation disagrees with ground");
            }
        }
    }

    private static int[] approachWords() throws Exception {
        Path path = Paths.get("server/world-builder/packages",
            "4047dd10a42433ba1374910b6c4d76c4ae529fabb986896492cc66a7efe15d05",
            "package/placements/global/lp0.json");
        byte[] bytes = Files.readAllBytes(path);
        StringBuilder digest = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
            digest.append(String.format("%02x", b & 255));
        check("26d66981aaad300c5e2f64692b759c347c694eb6ac37a1a1317acb8b137ca8e7".equals(digest.toString()),
            "unreviewed entrance scenery");
        org.json.JSONArray entries = new org.json.JSONObject(new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
            .getJSONArray("scenery");
        java.util.List<Integer> words = new java.util.ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            org.json.JSONObject row = entries.getJSONObject(i), point = row.getJSONObject("position");
            int x = point.getInt("x"), z = point.getInt("y") - 477;
            boolean entrance = x == 22 && z == -3 && row.getInt("sceneryId") == 1337 && row.getInt("direction") == 6;
            if (!entrance && (x < 0 || x >= 48 || z < 0 || z >= 18)) continue;
            words.add((((z + 93) * 96 + x) << 16) | (row.getInt("direction") << 13) | row.getInt("sceneryId"));
        }
        check(words.size() == 69, "unexpected entrance scenery");
        return words.stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    private static void write(BuildingSkin skin, Path file) throws Exception {
        Files.createDirectories(file.getParent());
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(
                new java.io.BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeInt(BuildingSkin.FORMAT);
            out.writeUTF(skin.revision);
            out.writeInt(skin.sectorX);
            out.writeInt(skin.sectorZ);
            out.writeInt(skin.top);
            out.writeShort(skin.ground);
            out.writeShort(skin.rise);
            for (boolean covered : skin.cover) out.writeBoolean(covered);
            out.writeInt(skin.faces.size());
            for (BuildingSkin.Face face : skin.faces) {
                out.writeByte(face.story);
                out.writeByte(face.through);
                out.writeUTF(face.material.name());
                out.writeInt(face.front);
                out.writeInt(face.back);
                out.writeFloat(face.start);
                out.writeFloat(face.scale);
                out.writeByte(face.xyz.length);
                for (int v : face.xyz) out.writeInt(v);
                out.writeBoolean(face.lights != null);
                if (face.lights != null) {
                    for (int i = 0; i < face.lights.length; i++) {
                        out.writeInt(face.lights[i]);
                        out.writeInt(face.blend[i]);
                        out.writeInt(face.strength[i]);
                    }
                    out.writeInt(face.variation);
                }
            }
            for (int height : skin.street) out.writeShort(height);
        }
        System.out.println("Pilot faces " + skin.faces.size() + ", file bytes " + Files.size(file));
    }
}
