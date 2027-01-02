package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import com.openrsc.data.DataOperations;
import orsc.graphics.two.MudClientGraphics;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.Arrays;
import javax.imageio.ImageIO;

import static orsc.graphics.three.MagicTreeFixture.*;

/** Render both trees at one scale with the native client decoder. Optional PNG output. */
public final class AncientTreeFixture {
    private static final int WIDTH = 600, HEIGHT = 674;
    private static final int BACKGROUND = 0x293933;

    private static int render(byte[] body, String name, BufferedImage comparison, int x) throws Exception {
        int offset = DataOperations.getDataFileOffset(name + ".ob3", body);
        check(offset > 0, "Missing " + name);
        ByteBuffer data = ByteBuffer.wrap(body);
        int count = data.getShort(offset) & 0xffff;
        int base = Integer.MIN_VALUE, peak = Integer.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            int y = data.getShort(offset + 4 + 2 * (count + i));
            base = Math.max(base, y);
            peak = Math.min(peak, y);
        }

        MudClientGraphics graphics = new MudClientGraphics(WIDTH, HEIGHT, 4);
        Scene scene = new Scene(graphics, 8, 4096, 32);
        RSModel model = new RSModel(body, offset, true);
        model.setDiffuseLightAndColor(-50, -10, -50, 48, 48, true, -74);
        scene.setMidpoints(HEIGHT / 2, true, WIDTH, WIDTH / 2, HEIGHT / 2, 9, WIDTH / 2);
        scene.fogLandscapeDistance = scene.fogEntityDistance = 4000;
        scene.setFrustum(0, 11, 7, EntityHandler.textureCount());
        for (int id : new int[]{8, 17, 111, 112}) texture(scene, id);
        scene.addModel(model);
        for (int angle = 0; angle < 1024; angle += 128) {
            graphics.beginRenderer2DFrame();
            graphics.setRenderer2DPhase(orsc.graphics.Renderer2DFrame.Phase.SCENE);
            Arrays.fill(graphics.pixelData, BACKGROUND);
            scene.setCamera(0, -299, 0, 1002, angle, 0, 615);
            scene.d(25013, 17);
            scene.forceLegacyWorldRasterOnce();
            scene.endScene(0);
            if (angle == 0) {
                int trim = x == 0 ? 150 : 0;
                comparison.setRGB(x, 0, WIDTH - trim * 2, HEIGHT, graphics.pixelData, trim, WIDTH);
            }
            if (x != 0) {
                int gold = 0;
                for (int rgb : graphics.pixelData) {
                    // The backlit side is dark amber. Test hue through the lighting change.
                    int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
                    if (red > 30 && red > green && green > blue * 2 && green * 2 > red) gold++;
                }
                check(gold > 10000, "Missing autumn foliage at " + angle);
            }
        }
        return base - peak;
    }

    public static void main(String[] args) throws Exception {
        EntityHandler.load(true);
        GameObjectDef def = EntityHandler.getObjectDef(1441);
        check("Ancient Tree".equals(def.getName()) && "Chop".equals(def.getCommand1())
            && "Examine".equals(def.getCommand2()), "Ancient Tree actions");
        check(def.getWidth() == 2 && def.getHeight() == 2 && def.getType() == 1, "Solid 2x2");
        byte[] cache = Files.readAllBytes(CACHE.resolve("models.orsc"));
        byte[] body = Arrays.copyOfRange(cache, 6, cache.length);
        BufferedImage pair = new BufferedImage(WIDTH * 3 / 2, HEIGHT, BufferedImage.TYPE_INT_RGB);
        int normal = render(body, "tree", pair, 0);
        int ancient = render(body, def.getObjectModel(), pair, WIDTH / 2);
        check(ancient >= 2 * normal, "Ancient Tree too short");
        if (args.length > 0) ImageIO.write(pair, "png", new File(args[0]));
        System.out.println("PASS eight angles, Ancient Tree " + ancient + ", ordinary tree " + normal);
    }
}
