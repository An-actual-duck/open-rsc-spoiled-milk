package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sector;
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
        } finally {
            executor.shutdownNow();
        }
        System.out.println("Ascent timing, movement, early climb, wrong sector, adoption and geometry passed");
    }
}
