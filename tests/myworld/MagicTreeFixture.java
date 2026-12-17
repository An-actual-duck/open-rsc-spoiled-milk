package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.data.DataOperations;
import orsc.graphics.two.MudClientGraphics;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Real decoder, scenery, sprite projection and depth-layer capture. Run from the checkout root. */
public final class MagicTreeFixture {
    static final int W = 480, H = 544;
    static final Path CACHE = Paths.get("Client_Base/Cache/video");
    final MudClientGraphics graphics = new MudClientGraphics(W, H, 4);
    final Scene scene = new Scene(graphics, 8, 2048, 32);
    final MagicTreeSparkles effect = new MagicTreeSparkles();
    int particles;

    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    static void texture(Scene scene, int id) throws IOException {
        int nativeId = EntityHandler.getTextureDef(id).getNativeSpriteId();
        if (nativeId < 0) nativeId = 3225 + id;
        try (ZipFile file = new ZipFile(CACHE.resolve("Authentic_Sprites.orsc").toFile());
             DataInputStream in = new DataInputStream(file.getInputStream(file.getEntry(String.valueOf(nativeId))))) {
            int size = in.readInt();
            check(in.readInt() == size, "Non-square texture");
            in.skipBytes(17);
            byte[] indices = new byte[size * size];
            List<Integer> palette = new ArrayList<>();
            palette.add(0xff00ff);
            for (int i = 0; i < indices.length; i++) {
                int rgb = in.readInt();
                if (rgb == 0) continue;
                if (!palette.contains(rgb)) palette.add(rgb);
                indices[i] = (byte) palette.indexOf(rgb);
            }
            scene.loadTexture(id, palette.stream().mapToInt(i -> i).toArray(), size / 64 - 1, indices);
        }
    }

    MagicTreeFixture(String modelName) throws Exception {
        byte[] archive = Files.readAllBytes(CACHE.resolve("models.orsc"));
        byte[] body = Arrays.copyOfRange(archive, 6, archive.length);
        int offset = DataOperations.getDataFileOffset(modelName + ".ob3", body);
        check(offset > 0, "Missing model");
        RSModel model = new RSModel(body, offset, true);
        model.setDiffuseLightAndColor(-50, -10, -50, 48, 48, true, -74);
        scene.setMidpoints(H/2, true, W, W/2, H/2, 9, W/2);
        scene.fogLandscapeDistance = scene.fogEntityDistance = 4000;
        scene.setFrustum(0, 11, 7, EntityHandler.textureCount());
        for (int id : new int[]{8, 17, 84}) texture(scene, id);
        scene.addModel(model);
    }

    void frame(int angle, long now, boolean sparkle) {
        graphics.beginRenderer2DFrame();
        graphics.setRenderer2DPhase(orsc.graphics.Renderer2DFrame.Phase.SCENE);
        Arrays.fill(graphics.pixelData, 0x293933);
        scene.reduceSprites((byte) 67, particles);
        check(scene.m_T.faceHead == 0, "Leaked particles");
        scene.setCamera(0, -144, 0, 972, angle, 0, 410);
        scene.d(25013, 17);
        particles = sparkle ? effect.draw(scene, now, 543, 443, 0, 0, 0, 0) : 0;
        check(scene.m_T.faceHead == particles, "Sprite count mismatch");
        scene.forceLegacyWorldRasterOnce();
        scene.endScene(0);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("spoiledmilk.renderer3DGeometryCapture", "true");
        System.setProperty("spoiledmilk.openglWorldUiReplay", "true");
        System.setProperty("spoiledmilk.openglWorldSpritesVisible", "true");
        EntityHandler.load(true);
        String name = EntityHandler.getObjectDef(310).getObjectModel();
        check("sm_magictree".equals(name), "Wrong tree " + name);
        MagicTreeFixture view = new MagicTreeFixture(name);
        int starPixels = 0;
        for (int i = 0; i < 64; i++) {
            view.frame((i % 8) * 128, i * 95L, true);
            Renderer3DFrame frame = view.scene.getRenderer3DFrame();
            check(frame.getWorldSpriteSnapshotCount() == view.particles && view.particles > 0, "Missing sparkles");
            for (Renderer3DFrame.WorldSpriteSnapshot s : frame.getWorldSpriteSnapshots()) {
                check(!s.isPickable(), "Particle intercepts clicks");
                check(s.getLayerCount() == 1, "Sprite missing from graphics capture");
            }
            for (int pixel : view.graphics.pixelData) if ((pixel >> 16 & 255) > 210) starPixels++;
        }
        check(starPixels > 100, "No bright pixels");
        view.frame(0, 6500L, false);
        check(view.scene.getRenderer3DFrame().getWorldSpriteSnapshotCount() == 0, "Stale glint");
        String stump = EntityHandler.getObjectDef(1374).getObjectModel();
        check("sm_magic_stump".equals(stump) && "treestump".equals(EntityHandler.getObjectDef(4).getObjectModel()),
            "Magic and ordinary stumps must remain distinct");
        MagicTreeFixture cut = new MagicTreeFixture(stump);
        for (int angle = 0; angle < 1024; angle += 128) {
            cut.frame(angle, 0, false);
            int visible = 0;
            for (int pixel : cut.graphics.pixelData) if (pixel != 0x293933) visible++;
            check(visible > 1000, "Missing stump geometry");
        }
        System.out.println("PASS magic tree and stump, eight angles, non-pickable sprite layers, cleanup");
    }
}
