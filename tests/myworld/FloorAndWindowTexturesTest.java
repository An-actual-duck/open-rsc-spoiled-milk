package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.DoorDef;
import com.openrsc.client.entityhandling.defs.TileDef;
import com.openrsc.client.model.Sector;
import com.openrsc.interfaces.misc.WorldEditorDefinitionCatalog;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import javax.xml.parsers.DocumentBuilderFactory;
import orsc.Config;
import orsc.graphics.two.MudClientGraphics;
import orsc.mudclient;
import orsc.multiclient.ClientPort;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Prove the new world art in both native client load paths without a server. */
public final class FloorAndWindowTexturesTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... arguments) throws Exception {
        Method method = owner.getDeclaredMethod(name, arguments);
        method.setAccessible(true);
        return method;
    }

    private static int value(Element definition, String field) {
        return Integer.parseInt(definition.getElementsByTagName(field).item(0).getTextContent());
    }

    private static void verifyDefinitions(Path root) throws Exception {
        Path definitions = root.resolve("server/conf/server/defs");
        DocumentBuilderFactory documentFactory = DocumentBuilderFactory.newInstance();
        NodeList floors = documentFactory.newDocumentBuilder().parse(definitions.resolve("TileDef.xml").toFile())
            .getElementsByTagName("TileDef");
        NodeList walls = documentFactory.newDocumentBuilder().parse(definitions.resolve("DoorDef.xml").toFile())
            .getElementsByTagName("DoorDef");
        check(floors.getLength() == EntityHandler.tileCount() && floors.getLength() >= 30, "Client/server floor count");
        check(walls.getLength() == EntityHandler.doorCount() && walls.getLength() >= 229, "Client/server boundary count");

        for (int overlay = 119; overlay <= 130; overlay++) {
            TileDef client = EntityHandler.getTileDef(overlay - 1);
            Element server = (Element) floors.item(overlay - 1);
            check(client.isShallowWater() == (overlay >= 125), "Depth " + overlay);
            check(client.getColour() == 1 && client.getMixTexture() == 25 && client.getMixAmount() == (overlay - 119) % 6 * 51,
                "Water mix " + overlay);
            check(value(server, "colour") == client.getColour() && value(server, "unknown") == client.getTileValue()
                && value(server, "objectType") == client.getObjectType() && client.getObjectType() == (overlay < 125 ? 1 : 0),
                "Water client/server parity " + overlay);
        }
        for (int overlay : new int[]{117, 118}) {
            TileDef client = EntityHandler.getTileDef(overlay - 1);
            Element server = (Element) floors.item(overlay - 1);
            check(client.isShallowWater() && value(server, "colour") == client.getColour(), "Water material " + overlay);
            check(value(server, "unknown") == client.getTileValue(), "Water surface " + overlay);
            check(client.getObjectType() == 0 && value(server, "objectType") == 0, "Walkable water " + overlay);
            check(WorldEditorDefinitionCatalog.floorTextureLabel(overlay).equals(
                overlay == 117 ? "Shallow Swamp Water" : "Shallow Water"), "Shallow palette label " + overlay);
        }
        for (int overlay = 29; overlay <= 30; overlay++) {
            TileDef client = EntityHandler.getTileDef(overlay - 1);
            Element server = (Element) floors.item(overlay - 1);
            check(client.getColour() == 44 + overlay && value(server, "colour") == client.getColour(), "Floor material " + overlay);
            check(client.getTileValue() == 2 && value(server, "unknown") == 2, "Stock floor application " + overlay);
            check(client.getObjectType() == 0 && value(server, "objectType") == 0, "Walkable floor " + overlay);
        }
        check("Cobblestone".equals(WorldEditorDefinitionCatalog.floorTextureLabel(29)), "Cobblestone palette label");
        check("Brick Floor".equals(WorldEditorDefinitionCatalog.floorTextureLabel(30)), "Brick floor palette label");

        for (int id : new int[] {126, 228}) {
            DoorDef client = EntityHandler.getDoorDef(id);
            Element server = (Element) walls.item(id);
            check(client.getWallObjectHeight() == (id == 126 ? 192 : 275), "Roof-bearing height " + id);
            check(value(server, "modelVar1") == client.getWallObjectHeight(), "Server height " + id);
            check(value(server, "modelVar2") == 75 && value(server, "modelVar3") == 75, "Server window material " + id);
            check(client.getModelVar2() == 75 && client.getModelVar3() == 75, "Client window material " + id);
            check(client.getDoorType() == 1 && value(server, "doorType") == 1, "Wall blocks crossings " + id);
            check(client.getUnknown() == 0 && value(server, "unknown") == 0, "Visible wall " + id);
        }
        check(EntityHandler.getDoorDef(126).getWallLowerHeight() == 0, "Short window single face");
        DoorDef tall = EntityHandler.getDoorDef(228);
        Element serverTall = (Element) walls.item(228);
        check(tall.getWallLowerHeight() == 192 && value(serverTall, "wallLowerHeight") == 192, "Window cap boundary");
        check(tall.getWallUpperFront() == 3 && value(serverTall, "wallUpperFront") == 3, "Wooden cap front");
        check(tall.getWallUpperBack() == 3 && value(serverTall, "wallUpperBack") == 3, "Wooden cap back");
        for (int id = 216; id <= 219; id++) {
            DoorDef client = EntityHandler.getDoorDef(id);
            Element server = (Element) walls.item(id);
            int texture = 77 + id - 216;
            check(client.getWallObjectHeight() == 275 && value(server, "modelVar1") == 275, "Tall stone window height " + id);
            check(client.getModelVar2() == texture && client.getModelVar3() == texture, "Full-height stone window material " + id);
            check(value(server, "modelVar2") == texture && value(server, "modelVar3") == texture, "Server stone material parity " + id);
        }
    }

    private static Object blank(Class<?> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Object unsafe = field(unsafeClass, "theUnsafe").get(null);
        return unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }

    private static void verifyFloorFaces(World world, Sector[] sectors) throws Exception {
        sectors[0].getTile(2, 2).groundOverlay = 29;
        sectors[0].getTile(3, 2).groundOverlay = 30;
        Class<?> source = Class.forName(World.class.getName() + "$TerrainModelInputSource");
        Constructor<?> constructor = source.getDeclaredConstructor(Sector[].class);
        constructor.setAccessible(true);
        Object terrain = constructor.newInstance((Object) sectors);
        Class<?> slice = Class.forName(World.class.getName() + "$TerrainPredictionSlice");
        Object[] faces = (Object[]) method(World.class, "collectTerrainTileFaceInputs", int.class, source, slice)
            .invoke(world, 0, terrain, null);
        Class<?> faceType = faces.getClass().getComponentType();
        Field xField = field(faceType, "x"), zField = field(faceType, "z");
        Field a = field(faceType, "res01"), b = field(faceType, "colorResource");
        Field blocked = field(faceType, "collisionFullBlock"), object = field(faceType, "collisionObject");
        int found = 0;
        for (Object face : faces) {
            if (face == null || zField.getInt(face) != 2) continue;
            int x = xField.getInt(face);
            if (x != 2 && x != 3) continue;
            int texture = x == 2 ? 73 : 74;
            check(a.getInt(face) == texture && b.getInt(face) == texture, "Both halves retain new floor material");
            check(!blocked.getBoolean(face) && object.getBoolean(face), "New floor retains walkable plank collision semantics");
            found++;
        }
        check(found == 2, "Both floor overlays enter the production terrain collector");
    }

    private static void verifyTallWindowModel(mudclient client) {
        RSModel wall = client.createWallObjectModel(2, 3, 228, 0, 0);
        check(wall.faceHead == 2, "Tall wood model has two bands");
        check(wall.faceTextureFront[0] == 75 && wall.faceTextureFront[1] == 3, "Tall wood face materials");
        check(wall.getFaceTextureUStart(0) == 0.0f && wall.getFaceTextureUScale(0) == 1.0f,
            "Full inset texture on lower face");
        check(Math.abs(wall.getFaceTextureUStart(1) - 192.0f / 275) < 0.00001f, "Wood cap UV phase");
    }

    private static void verifyStoneMaterials(Renderer3DTextureData[] resources) {
        int size = 128;
        int[] stone = resources[2].getRgbaPixels();
        for (int texture = 77; texture <= 80; texture++) {
            int[] window = resources[texture].getRgbaPixels();
            check(!Arrays.equals(window, stone), "Window insert present " + texture);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    if (x == 0 || x >= 89 || y == 0 || y == size - 1) {
                        int pixel = y * size + x;
                        check(window[pixel] == stone[pixel], "Highwall stone matches every border and the space above the window " + texture);
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]).toAbsolutePath();
        Config.F_CACHE_DIR = root.resolve("Client_Base/Cache").toString();
        Config.S_WANT_CUSTOM_LANDSCAPE = false;
        Config.S_WANT_CUSTOM_SPRITES = true;
        EntityHandler.load(true);
        verifyDefinitions(root);
        mudclient.clientPort = (ClientPort) Proxy.newProxyInstance(ClientPort.class.getClassLoader(),
            new Class<?>[]{ClientPort.class}, (proxy, method, arguments) -> null);
        mudclient client = (mudclient) blank(mudclient.class);
        Class<?> externalLoader = Class.forName("orsc.ClientExternalAssetLoader");
        Constructor<?> constructor = externalLoader.getDeclaredConstructor();
        constructor.setAccessible(true);
        field(mudclient.class, "externalAssetLoader").set(client, constructor.newInstance());
        field(mudclient.class, "tileSize").setInt(client, 128);
        int[][] authentic = new int[8][];
        for (boolean custom : new boolean[]{false, true}) {
            Config.S_WANT_CUSTOM_SPRITES = custom;
            MudClientGraphics graphics = new MudClientGraphics(512, 384, 4501);
            client.setSurface(graphics);
            if (custom) check(graphics.fillSpriteTree(), "Load custom archive");
            Scene scene = new Scene(graphics, 64, 4096, 16);
            field(mudclient.class, "scene").set(client, scene);
            method(mudclient.class, custom ? "loadTextures" : "loadTexturesAuthentic").invoke(client);
            Renderer3DTextureData[] resources = (Renderer3DTextureData[]) field(Scene.class, "renderer3DTextures").get(scene);
            for (int texture = 73; texture <= 80; texture++) {
                Renderer3DTextureData material = resources[texture];
                int size = texture >= 76 ? 128 : 64;
                check(material != null && material.getWidth() == size && material.getHeight() == size, "New native material " + texture);
                int[] pixels = material.getRgbaPixels();
                if (custom) check(Arrays.equals(authentic[texture - 73], pixels), "Native source mode pixel parity " + texture);
                else authentic[texture - 73] = pixels;
            }
            verifyStoneMaterials(resources);
            World world = new World(scene, graphics, false);
            field(mudclient.class, "world").set(client, world);
            Sector[] sectors = (Sector[]) field(World.class, "sectors").get(world);
            for (int i = 0; i < sectors.length; i++) sectors[i] = Sector.blankLoaded();
            verifyFloorFaces(world, sectors);
            verifyTallWindowModel(client);
        }
        System.out.println("PASS floor/wall definition parity, usable editor labels, walkable terrain faces, wood window UVs, seamless stone materials, and both native texture loaders");
    }
}
