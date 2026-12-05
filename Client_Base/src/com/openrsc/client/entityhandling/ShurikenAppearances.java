package com.openrsc.client.entityhandling;

import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.util.List;

/** Worn variants share the approved directional artwork and the inventory metal palettes. */
public final class ShurikenAppearances {
    public static final String FAMILY = "heldshuriken";
    public static final int FRAME_COUNT = 27;
    static final int TUTOR_ANIMATION = 1214;
    private static final int FIRST_METAL_ITEM = 3208;
    private static final int LAST_METAL_ITEM = 3217;

    private ShurikenAppearances() { }

    static void appendAnimations(List<AnimationDef> animations, List<ItemDef> items) {
        if (animations.size() != TUTOR_ANIMATION) {
            throw new IllegalStateException("Held shuriken appearance IDs moved");
        }
        animations.add(animation(0)); // 1215: preserve the tutor's approved silver artwork.
        for (int item = FIRST_METAL_ITEM; item <= LAST_METAL_ITEM; item++) {
            animations.add(animation(items.get(item).getPictureMask())); // 1216–1225
        }
    }

    private static AnimationDef animation(int metalMask) {
        return new AnimationDef(FAMILY, "equipment", metalMask, 0, false, true, 0);
    }
}
