package com.openrsc.client.entityhandling;

import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.util.List;

/** Append-only worn appearances for the White metal palette. */
public final class WhiteEquipmentAppearances {
    public static final int COATED_WHITE_SCIMITAR_ITEM = 3454;
    private static final int FIRST_APPEARANCE = 1193;
    static final int FULL_HELM_ANIMATION = FIRST_APPEARANCE - 1;
    static final int PLATE_BODY_ANIMATION = FIRST_APPEARANCE;
    static final int PLATE_LEGS_ANIMATION = FIRST_APPEARANCE + 1;

    private WhiteEquipmentAppearances() { }

    public static boolean isWhiteMetalItem(int itemId) {
        return (itemId >= 2151 && itemId <= 2168)
            || itemId == 3133 || itemId == 3134
            || itemId == 3230 || itemId == 3233
            || itemId == 3422 || itemId == COATED_WHITE_SCIMITAR_ITEM;
    }

    static void appendAnimations(List<AnimationDef> animations, boolean customSprites) {
        if (animations.size() != FIRST_APPEARANCE - 1) {
            throw new IllegalStateException("White equipment appearance IDs moved");
        }
        // The coated White weapons already have their own wire IDs.
        animations.get(1109 - 1).useWhiteMetalPalette();
        animations.get(1182 - 1).useWhiteMetalPalette();

        // The authentic archive contains fewer equipment families. Use its
        // existing frames so palette aliases never allocate a new archive block.
        add(animations, "fullhelm");                                     // 1193
        add(animations, "platemailtop");                                 // 1194
        add(animations, "platemaillegs");                                // 1195
        add(animations, "fplatemailtop");                                // 1196
        add(animations, "mediumhelm");                                  // 1197
        add(animations, "chainmail");                                   // 1198
        add(animations, "squareshield");                                // 1199
        add(animations, customSprites ? "kiteshield" : "squareshield");  // 1200
        add(animations, "skirt");                                       // 1201
        add(animations, customSprites ? "chainmaillegs" : "platemaillegs"); // 1202
        add(animations, customSprites ? "fchainmail" : "chainmail");     // 1203
        add(animations, customSprites ? "gauntlets" : "leathergloves");   // 1204
        add(animations, customSprites ? "greaves" : "boots");            // 1205
        add(animations, customSprites ? "dagger" : "sword");              // 1206
        add(animations, customSprites ? "shortsword" : "sword");          // 1207
        add(animations, "sword");                                       // 1208
        add(animations, customSprites ? "2hander" : "sword");             // 1209
        add(animations, customSprites ? "scimitar" : "sword");            // 1210
        add(animations, "battleaxe");                                   // 1211
        add(animations, "mace");                                        // 1212
        add(animations, "spear");                                       // 1213
        add(animations, "scythe");                                      // 1214
    }

    private static void add(List<AnimationDef> animations, String family) {
        AnimationDef animation = new AnimationDef(family, "equipment", 0xFFFFFF, 0, true, false, 0);
        animation.useWhiteMetalPalette();
        animations.add(animation);
    }
}
