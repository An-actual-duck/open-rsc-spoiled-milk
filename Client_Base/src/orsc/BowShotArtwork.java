package orsc;

import com.openrsc.client.model.Sprite;
import java.io.File;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Classic profile combat canvas shared by the torso, armour, gloves and held bow. */
final class BowShotArtwork {
    private static final int WIDTH = 84;
    private static final int HEIGHT = 102;
    private static final int FRAMES = 3;
    private final Map<Sprite, Sprite[]> posedLayers = new IdentityHashMap<>();
    private static final String[] FAMILIES = {
        "longbow", "leachingbow", "shortbow", "crossbow",
        "saradomincrossbow", "guthixcrossbow", "zamorakcrossbow"
    };
    private final Map<String, Sprite[]> weapons = new HashMap<>();
    private Sprite bowArms;
    private Sprite crossbowArms;

    void load(ClientExternalAssetLoader loader) {
        File folder = new File(ClientExternalAssetLoader.DEVELOPMENT_ASSET_ROOT, "sprites/equipment/bow-shot");
        bowArms = loader.loadExternalInterfaceSprite(new File(folder, "arm-map.png"), WIDTH * FRAMES, HEIGHT * 3);
        crossbowArms = loader.loadExternalInterfaceSprite(new File(folder, "crossbow-arm-map.png"), WIDTH * FRAMES, HEIGHT * 3);
        posedLayers.clear();
        for (String family : FAMILIES) {
            Sprite[] frames = new Sprite[FRAMES];
            for (int frame = 0; frame < FRAMES; frame++) {
                frames[frame] = loader.loadExternalInterfaceSprite(new File(folder, family + "-" + frame + ".png"), WIDTH, HEIGHT);
            }
            weapons.put(family, frames);
        }
    }

    Sprite bow(String name, int frame, boolean shortbow) {
        if ((name.endsWith("crossbow") ? crossbowArms : bowArms) == null) return null;
        Sprite[] frames = weapons.get(shortbow && "longbow".equals(name) ? "shortbow" : name);
        return frames == null ? null : frames[frame];
    }

    Sprite poseArms(Sprite source, int frame, boolean crossbow) {
        if (source.getSomething1() != WIDTH || source.getSomething2() != HEIGHT) return source;
        Sprite armMap = crossbow ? crossbowArms : bowArms;
        int slot = crossbow ? FRAMES + frame : frame;
        Sprite[] frames = posedLayers.computeIfAbsent(source, key -> new Sprite[FRAMES * 2]);
        if (frames[slot] != null) return frames[slot];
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
        frames[slot] = posed;
        return posed;
    }
}
