package orsc;

import com.openrsc.client.model.Sprite;
import java.io.File;
import java.util.IdentityHashMap;
import java.util.Map;

/** Classic profile combat canvas shared by the torso, armour, gloves and held bow. */
final class BowShotArtwork {
    private static final int WIDTH = 84;
    private static final int HEIGHT = 102;
    private static final int FRAMES = 3;
    private final Map<Sprite, Sprite[]> posedLayers = new IdentityHashMap<>();
    private final Sprite[][] bows = new Sprite[2][FRAMES];
    private Sprite armMap;

    void load(ClientExternalAssetLoader loader) {
        File folder = new File(ClientExternalAssetLoader.DEVELOPMENT_ASSET_ROOT, "sprites/equipment/bow-shot");
        armMap = loader.loadExternalInterfaceSprite(new File(folder, "arm-map.png"), WIDTH * FRAMES, HEIGHT * 3);
        posedLayers.clear();
        for (int frame = 0; frame < FRAMES; frame++) {
            bows[0][frame] = loader.loadExternalInterfaceSprite(new File(folder, "longbow-" + frame + ".png"), WIDTH, HEIGHT);
            bows[1][frame] = loader.loadExternalInterfaceSprite(new File(folder, "leachingbow-" + frame + ".png"), WIDTH, HEIGHT);
        }
    }

    Sprite bow(String name, int frame) {
        if (armMap == null) return null;
        if ("longbow".equals(name)) return bows[0][frame];
        if ("leachingbow".equals(name)) return bows[1][frame];
        return null;
    }

    Sprite poseArms(Sprite source, int frame) {
        if (source.getSomething1() != WIDTH || source.getSomething2() != HEIGHT) return source;
        Sprite[] frames = posedLayers.computeIfAbsent(source, key -> new Sprite[FRAMES]);
        if (frames[frame] != null) return frames[frame];
        int[] result = new int[WIDTH * HEIGHT];
        int[] mapping = armMap.getPixels();
        // Maps sample the actual equipped pixels, preserving material, sleeve and skin masks.
        for (int layer = 0; layer < 3; layer++) {
            for (int y = 0; y < HEIGHT; y++) {
                int row = (layer * HEIGHT + y) * armMap.getWidth() + frame * WIDTH;
                for (int x = 0; x < WIDTH; x++) {
                    int sample = mapping[row + x];
                    if (sample == 0) continue;
                    int sx = ((sample >>> 16) & 255) - 1 - source.getXShift();
                    int sy = ((sample >>> 8) & 255) - 1 - source.getYShift();
                    if (sx < 0 || sx >= source.getWidth() || sy < 0 || sy >= source.getHeight()) continue;
                    int pixel = source.getPixels()[sy * source.getWidth() + sx];
                    if (pixel != 0) result[y * WIDTH + x] = pixel;
                }
            }
        }
        Sprite posed = new Sprite(result, WIDTH, HEIGHT);
        posed.setSomething(WIDTH, HEIGHT);
        frames[frame] = posed;
        return posed;
    }
}
