package orsc.graphics.two;

import com.openrsc.client.model.Sprite;
import java.util.IdentityHashMap;
import java.util.Map;

/** Cached palette variants keep shared steel art and the original sprite coordinates intact. */
final class WhiteMetalSprites {
    private static final int[] SILVER = new int[256];

    static {
        for (int value = 0; value < SILVER.length; value++) {
            double tone = value / 255.0;
            int silver = (int) Math.round(value + 0.96 * value * (1.0 - tone));
            int red = silver - (int) Math.round(10 * tone);
            int green = silver - (int) Math.round(4 * tone);
            SILVER[value] = red << 16 | green << 8 | silver;
        }
    }

    private final Map<Sprite, Sprite> variants = new IdentityHashMap<>();
    private final Map<Sprite, Sprite> coatedScimitarVariants = new IdentityHashMap<>();

    Sprite resolve(Sprite source, boolean bakedWhiteScimitarIcon) {
        if (source.getSomething1() <= 0 || source.getSomething2() <= 0 || source.getPixels() == null) {
            return source;
        }
        Map<Sprite, Sprite> cache = bakedWhiteScimitarIcon ? coatedScimitarVariants : variants;
        Sprite cached = cache.get(source);
        if (cached != null) {
            return cached;
        }
        int[] pixels = source.getPixels();

        int[] recolored = null;
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int rgb = pixel & 0xFFFFFF;
            int replacement = silverRgb(rgb);
            if (replacement == rgb && bakedWhiteScimitarIcon) {
                replacement = silverBakedScimitarRgb(rgb);
            }
            if (replacement != rgb) {
                if (recolored == null) {
                    recolored = pixels.clone();
                }
                recolored[i] = (pixel & 0xFF000000) | replacement;
            }
        }

        if (recolored == null) {
            cache.put(source, source);
            return source;
        }
        Sprite variant = new Sprite(recolored, source.getWidth(), source.getHeight());
        variant.setName(source.getID(), source.getPackageName());
        variant.setRequiresShift(source.requiresShift());
        variant.setShift(source.getXShift(), source.getYShift());
        variant.setSomething(source.getSomething1(), source.getSomething2());
        variant.setUnknownByteArray(source.getUnknownByteArray());
        // Cached transparent pixels are derived from the original image and rebuilt on demand.
        cache.put(source, variant);
        return variant;
    }

    private static int silverRgb(int rgb) {
        int tone = rgb & 0xFF;
        return (rgb >>> 8 & 0xFF) == tone && (rgb >>> 16) == tone ? SILVER[tone] : rgb;
    }

    private static int silverBakedScimitarRgb(int rgb) {
        // This icon was exported with the old White metal shades already painted
        // underneath the coating. Only its four exposed blade colors need updating.
        switch (rgb) {
            case 0xC1BDB3: return 0xEEF4F7;
            case 0x7C7973: return 0xC3C6C8;
            case 0x615F59: return 0xA5A7A9;
            case 0x44423F: return 0x7E8081;
            default: return rgb;
        }
    }

    void clear() {
        variants.clear();
        coatedScimitarVariants.clear();
    }
}
