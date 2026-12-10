package com.openrsc.client.entityhandling;

import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.util.List;

/** Worn palettes follow their matching item icons, in server wire order. */
final class HeldThrownAppearances {
    private static final int[] KNIVES = {1996, 2007, 1076, 1075, 1077, 1081, 1078, 2018, 1079, 2029, 1080};
    private static final int[] DARTS = {2043, 2044, 1013, 1015, 1024, 1068, 2045, 1069, 2046, 1070};

    static void append(List<AnimationDef> animations, List<ItemDef> items) {
        if (animations.size() != 1225) throw new IllegalStateException("Held thrown alias IDs moved");
        appendFamily(animations, items, KNIVES, "heldthrowingknife");
        appendFamily(animations, items, DARTS, "heldthrowingdart");
    }

    private static void appendFamily(List<AnimationDef> animations, List<ItemDef> items, int[] ids, String family) {
        for (int id : ids) {
            animations.add(new AnimationDef(family, "equipment", items.get(id).getPictureMask(), 0, true, true, 0));
        }
    }

    private HeldThrownAppearances() { }
}
