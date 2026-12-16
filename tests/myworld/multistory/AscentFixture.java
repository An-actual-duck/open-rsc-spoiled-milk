package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sector;
import orsc.NativeLayeredTerrainChunk;
import orsc.NativeLayeredTerrainSnapshot;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/** Use the real paired atlas and preload queue, with a deterministic rest timer. */
public final class AscentFixture {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static Object get(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void set(World world, String name, Object value) throws Exception {
        Field f = World.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(world, value);
    }

    private static NativeLayeredTerrainSnapshot snapshot(UpperWorld atlas, int level) throws Exception {
        java.util.Map<?,?> data = (java.util.Map<?,?>)get(atlas, "data");
        NativeLayeredTerrainChunk[] chunks = new NativeLayeredTerrainChunk[9];
        int i = 0;
        for (int x=2; x<=4; x++) for (int z=10; z<=12; z++) {
            byte[] bytes = (byte[])data.get(level << 16 | x << 8 | z);
            chunks[i++] = bytes == null ? NativeLayeredTerrainChunk.voidChunk(48,x,z)
                : NativeLayeredTerrainChunk.available(48,x,z,x,z,
                    bytes.length == 23040 ? "raw-layered-sector-v1" : "raw-layered-sector-v2-u16",
                    atlas.revision,bytes);
        }
        return new NativeLayeredTerrainSnapshot(8,"rsc-remastered.spoiled-milk-layered-world",
            "0.5.0",atlas.revision,48,"global",level,3,11,1,chunks);
    }

    // Compare all static tile flags against the normal foreground builders.
    private static void checkCollision(World world, Object product, Object prepared) throws Exception {
        Object terrain = get(product,"terrainInput"), walls = get(product,"wallInput");
        Class<?> raster = Class.forName(World.class.getName()+"$NativeMinimapRaster");
        Method ground = World.class.getDeclaredMethod("publishTerrainAuthorityProduct",terrain.getClass(),raster);
        Method boundaries = World.class.getDeclaredMethod("emitWallProduct",walls.getClass(),boolean.class,raster);
        ground.setAccessible(true);
        boundaries.setAccessible(true);
        Field size = World.class.getDeclaredField("MODEL_BUFFER_CAPACITY");
        size.setAccessible(true);
        int capacity = size.getInt(null);
        set(world,"modelAccumulate",new RSModel(capacity,capacity,true,true,false,false,true));
        set(world,"sectors",get(prepared,"tiles"));
        ground.invoke(world,terrain,null);
        boundaries.invoke(world,walls,true,null);
        int[][] actual = (int[][])get(prepared,"collision");
        int[][] reference = (int[][])get(world,"collisionFlags");
        check(java.util.Arrays.deepEquals(actual,reference),"static street collision differs");
        check(java.util.Arrays.stream(reference).flatMapToInt(java.util.Arrays::stream).anyMatch(v -> v!=0),
            "empty collision comparison");
    }

    private static void checkReturn(World world, UpperWorld atlas, ExecutorService executor) throws Exception {
        NativeLayeredTerrainSnapshot street = snapshot(atlas,0), upper = snapshot(atlas,1);
        world.setLayeredTerrainScope(false,street,0,0,null);
        set(world,"nativeTerrainAuthorityOnlyActive",true);
        set(world,"nativeLayeredTerrainAppliedSectionX",3);
        set(world,"nativeLayeredTerrainAppliedSectionY",11);
        for (String test : new String[]{"immediate", "ready", "roofs", "offset"}) {
            world.setLayeredTerrainScope(false,upper,0,0,null);
            Object request = get(world,"streetReturn");
            check(request!=null,"street source missing");
            if (!test.equals("immediate")) {
                world.prepareStreetReturn();
                executor.submit(() -> {}).get(10,TimeUnit.SECONDS);
                check(get(request,"ready")!=null,"street build failed");
            }
            boolean roofs = orsc.Config.C_HIDE_ROOFS;
            try {
                if (test.equals("roofs")) orsc.Config.C_HIDE_ROOFS = !roofs;
                world.setLayeredTerrainScope(false,street,test.equals("offset") ? 48 : 0,0,null);
            } finally {
                orsc.Config.C_HIDE_ROOFS = roofs;
            }
            Object installed = get(world,"pendingLocalTerrain");
            check(get(world,"streetReturn")==null,"request not consumed");
            if (test.equals("ready")) {
                check(installed==get(request,"ready"),"missed prepared street");
                checkCollision(world,get(request,"product"),installed);
                check(get(installed,"collision")!=get(world,"collisionFlags"),"shared live collision grid");
                check((long)get(installed,"revision")==world.getWholeOverworldSourceRevision(),"stale revision");
            } else check(installed==null,"accepted invalid return " + test);
        }
    }

    private static void rest(World world, UpperWorld atlas, boolean stairs) {
        world.considerAscent(atlas, () -> {throw new AssertionError("early scan");}, 1);
        world.considerAscent(atlas, () -> {throw new AssertionError("early scan");}, 749_999_999L);
        world.considerAscent(atlas, () -> stairs, 750_000_001L);
    }

    public static void main(String[] args) throws Exception {
        for (String name : new String[]{"loadDoorDefinitions", "loadElevationDefinitions", "loadTileDefinitions",
                "loadGameObjectDefinitionsA", "loadGameObjectDefinitionsB"}) {
            Method loader = EntityHandler.class.getDeclaredMethod(name);
            loader.setAccessible(true);
            loader.invoke(null);
        }
        orsc.Config.F_CACHE_DIR = java.nio.file.Paths.get("Client_Base","Cache").toAbsolutePath().toString();
        UpperWorld atlas = UpperWorld.INSTANCE;
        World world = new World(null,null,false);
        Method prepare = World.class.getDeclaredMethod("prepareLower",BuildingSkin.Page.class);
        prepare.setAccessible(true);
        ExecutorService executor = (ExecutorService)get(world, "sectorPreloadExecutor");
        CountDownLatch gate = new CountDownLatch(1);
        long expected;
        int sx=145/48, sz=528/48;
        BuildingSkin tag = new BuildingSkin(atlas.revision,sx,sz,2);
        tag.general = true;
        BuildingSkin.Page page = new BuildingSkin.Page(Sector.blankLoaded(),tag,1,48,48,new boolean[2304]);
        try {
            world.lowerFocus(145,532,128,128);
            rest(world,atlas,false);
            check(get(world,"forecast")==null,"prepared without stairs");
            executor.execute(() -> {
                try { gate.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            world.lowerFocus(145,532,129,128);
            rest(world,atlas,true);
            Object cancelled = get(world,"forecast");
            check(cancelled!=null,"no work queued");
            world.lowerFocus(145,532,130,128);
            check(get(world,"forecast")==null,"movement did not cancel");
            rest(world,atlas,true);
            Object early = get(world,"forecast");
            world.lowerFocus(145,528);
            BuildingSkin.Page fallback = (BuildingSkin.Page)prepare.invoke(world,page);
            check(fallback.skin != get(early,"skin"),"accepted partial work");
            expected = world.lowerPresentation(fallback,1).getStorageSignature();
            gate.countDown();
            executor.submit(() -> {}).get(10,TimeUnit.SECONDS);
            check(get(early,"ready")==null && get(cancelled,"ready")==null,"late publication");

            // A different sector must never replace the active page.
            world.lowerFocus(-1,-1);
            prepare.invoke(world,page);
            world.lowerFocus(327,537,256,256);
            rest(world,atlas,true);
            executor.submit(() -> {}).get(10,TimeUnit.SECONDS);
            Object wrong = get(world,"forecast");
            check(get(wrong,"ready")!=null,"shop preparation failed");
            world.lowerFocus(145,528);
            BuildingSkin.Page retry = (BuildingSkin.Page)prepare.invoke(world,page);
            check(retry.skin==fallback.skin,"foreign sector adopted");
            check(world.lowerPresentation(retry,1).getStorageSignature()==expected,"changed after rejection");
        } finally {
            gate.countDown();
            executor.shutdownNow();
        }

        World fresh = new World(null,null,false);
        executor = (ExecutorService)get(fresh,"sectorPreloadExecutor");
        try {
            fresh.lowerFocus(145,532,128,128);
            rest(fresh,atlas,true);
            executor.submit(() -> {}).get(10,TimeUnit.SECONDS);
            Object completed = get(fresh,"forecast");
            check(get(completed,"ready")!=null,"Varrock preparation failed");
            fresh.lowerFocus(145,528,128,640);
            BuildingSkin.Page landed = (BuildingSkin.Page)prepare.invoke(fresh,page);
            check(landed.skin==get(completed,"skin"),"missed forecast");
            check(get(fresh,"forecast")==null,"forecast not consumed");
            check(landed.holes==page.holes,"coverage did not come from destination");
            check(fresh.lowerPresentation(landed,1).getStorageSignature()==expected,"mesh changed");
            checkReturn(fresh,atlas,executor);
        } finally {
            executor.shutdownNow();
        }
        System.out.println("Ascent timing, movement, early climb, wrong sector, adoption, street collision and geometry passed");
    }
}
