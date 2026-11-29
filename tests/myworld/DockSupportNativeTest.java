package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import com.openrsc.interfaces.misc.WorldEditorDefinitionCatalog;
import com.openrsc.server.Server;
import com.openrsc.server.ServerConfiguration;
import com.openrsc.server.model.CombatProjectileCollision;
import com.openrsc.server.util.PersistenceManager;
import java.io.File;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import orsc.Config;
import orsc.mudclient;
import orsc.multiclient.ClientPort;

/** Test the real definition loader and client scenery registry without a game server. */
public final class DockSupportNativeTest {
    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static <T> T blank(Class<T> type) throws ReflectiveOperationException {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Object allocator = field(unsafe, "theUnsafe").get(null);
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(allocator, type));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static com.openrsc.server.external.GameObjectDef[] loadServerDefinitions(Path root) throws Exception {
        Server server = blank(Server.class);
        ServerConfiguration configuration = new ServerConfiguration();
        configuration.CONFIG_DIR = root.resolve("server/conf/server").toString();
        field(Server.class, "config").set(server, configuration);
        return (com.openrsc.server.external.GameObjectDef[]) new PersistenceManager(server).load("defs/GameObjectDef.xml");
    }

    private static RSModel[] loadClientModels(Path root) throws Exception {
        String cache = root.resolve("Client_Base/Cache").toString() + File.separator;
        mudclient.clientPort = (ClientPort) Proxy.newProxyInstance(ClientPort.class.getClassLoader(),
            new Class<?>[]{ClientPort.class}, (proxy, method, args) -> "getCacheLocation".equals(method.getName()) ? cache : null);
        Config.F_CACHE_DIR = cache;
        Config.S_WANT_CUSTOM_SPRITES = true;
        EntityHandler.load(true);

        mudclient client = blank(mudclient.class);
        RSModel[] models = new RSModel[1000];
        field(mudclient.class, "modelCache").set(client, models);
        Method load = mudclient.class.getDeclaredMethod("loadModels");
        load.setAccessible(true);
        load.invoke(client);
        check(!field(mudclient.class, "errorLoadingData").getBoolean(client), "Native client archive loaded");
        return models;
    }

    private static void verifySupport(int id, String name, String model, int top, int bottom, RSModel[] models,
            com.openrsc.server.external.GameObjectDef server) throws Exception {
        GameObjectDef client = EntityHandler.getObjectDef(id);
        check(name.equals(client.getName()) && name.equals(server.getName()), "Exact support name " + id);
        check(model.equals(client.getObjectModel()) && model.equals(server.getObjectModel()), "Matching model definition " + id);
        check(client.getDescription().equals(server.getDescription()), "Matching examine description " + id);
        check("WalkTo".equals(client.getCommand1()) && "WalkTo".equals(server.command1)
            && "Examine".equals(client.getCommand2()) && "Examine".equals(server.command2), "Stock commands " + id);
        check(client.type == 1 && client.width == 1 && client.height == 1 && client.getGroundItemVar() == 0
            && server.type == 1 && server.width == 1 && server.height == 1 && server.groundItemVar == 0,
            "Stock one-tile blocking footprint " + id);
        check(!client.isInteractionOnly() && !server.isInteractionOnly()
            && CombatProjectileCollision.sceneryCover(server) == CombatProjectileCollision.Cover.NONE, "Ordinary visible scenery " + id);
        check(model.equals(EntityHandler.getModelName(client.modelID)), "Model name resolved in registry " + id);
        RSModel nativeModel = models[client.modelID];
        check(nativeModel.vertHead == 54 && nativeModel.faceHead == 35, "Approved native geometry loaded through model cache " + id);
        int[] y = (int[]) field(RSModel.class, "vertY").get(nativeModel);
        check(Arrays.stream(y, 0, nativeModel.vertHead).min().getAsInt() == top
            && Arrays.stream(y, 0, nativeModel.vertHead).max().getAsInt() == bottom, "Exact native heights " + id);
        check(name.equals(WorldEditorDefinitionCatalog.sceneryLabel(id)), "Visible editor label " + id);
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]).toAbsolutePath();
        PrintStream output = System.out;
        com.openrsc.server.external.GameObjectDef[] server = loadServerDefinitions(root);
        RSModel[] models = loadClientModels(root);
        check(server.length >= 1358 && server.length == EntityHandler.objectCount(), "Appended server/client scenery IDs");
        verifySupport(21, "Support", "supportnw", -184, 96, models, server[21]);
        verifySupport(1356, "Support short", "sm_support_short", -48, 96, models, server[1356]);
        verifySupport(1357, "Support tall", "sm_support_tall", -184, 192, models, server[1357]);
        output.println("PASS old/new Support definitions, real native scenery loader, dimensions, editor catalog and collision policy");
    }
}
