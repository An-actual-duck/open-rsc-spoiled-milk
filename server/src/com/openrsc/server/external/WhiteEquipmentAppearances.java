package com.openrsc.server.external;

import com.openrsc.server.constants.AppearanceId;
import com.openrsc.server.constants.ItemId;

/** Worn White metal aliases and the silhouettes understood by older clients. */
public enum WhiteEquipmentAppearances {
    FULL_HELM(ItemId.LARGE_WHITE_HELMET, AppearanceId.SILVER_WHITE_HELMET, "fullhelm", 20, 20),
    PLATE_BODY(ItemId.WHITE_PLATE_MAIL_BODY, AppearanceId.SILVER_WHITE_PLATE_BODY, "platemailtop", 35, 35),
    PLATE_LEGS(ItemId.WHITE_PLATE_MAIL_LEGS, AppearanceId.SILVER_WHITE_PLATE_LEGS, "platemaillegs", 44, 44),
    FEMALE_PLATE_BODY(null, AppearanceId.SILVER_WHITE_FEMALE_PLATE_BODY, "fplatemailtop", 158, 158),
    MEDIUM_HELM(ItemId.MEDIUM_WHITE_HELMET, AppearanceId.SILVER_WHITE_MEDIUM_HELMET, "mediumhelm", 20, 72),
    CHAIN_BODY(ItemId.WHITE_CHAIN_MAIL_BODY, AppearanceId.SILVER_WHITE_CHAIN_BODY, "chainmail", 27, 23),
    SQUARE_SHIELD(ItemId.WHITE_SQUARE_SHIELD, AppearanceId.SILVER_WHITE_SQUARE_SHIELD, "squareshield", 1032, 100),
    PALADIN_SHIELD(ItemId.WHITE_KITE_SHIELD, AppearanceId.SILVER_WHITE_KITE_SHIELD, "kiteshield", 1026, 100),
    PLATE_SKIRT(ItemId.WHITE_PLATED_SKIRT, AppearanceId.SILVER_WHITE_PLATE_SKIRT, "skirt", 89, 94),
    CHAIN_LEGS(ItemId.WHITE_CHAIN_MAIL_LEGS, AppearanceId.SILVER_WHITE_CHAIN_LEGS, "chainmaillegs", 448, 39),
    CHAIN_TOP(ItemId.WHITE_CHAIN_MAIL_TOP, AppearanceId.SILVER_WHITE_CHAIN_TOP, "fchainmail", 530, 23),
    GAUNTLETS(ItemId.WHITE_GAUNTLETS, AppearanceId.SILVER_WHITE_GAUNTLETS, "gauntlets", 992, 47),
    GREAVES(ItemId.WHITE_GREAVES, AppearanceId.SILVER_WHITE_GREAVES, "greaves", 993, 12),
    DAGGER(ItemId.WHITE_DAGGER, AppearanceId.SILVER_WHITE_DAGGER, "dagger", 272, 50),
    SHORT_SWORD(ItemId.WHITE_SHORT_SWORD, AppearanceId.SILVER_WHITE_SHORT_SWORD, "shortsword", 265, 50),
    LONG_SWORD(ItemId.WHITE_LONG_SWORD, AppearanceId.SILVER_WHITE_LONG_SWORD, "sword", 54, 50),
    TWO_HANDED_SWORD(ItemId.WHITE_2_HANDED_SWORD, AppearanceId.SILVER_WHITE_TWO_HANDED_SWORD, "2hander", 286, 50),
    SCIMITAR(ItemId.WHITE_SCIMITAR, AppearanceId.SILVER_WHITE_SCIMITAR, "scimitar", 480, 50),
    BATTLE_AXE(ItemId.WHITE_BATTLE_AXE, AppearanceId.SILVER_WHITE_BATTLE_AXE, "battleaxe", 115, 111),
    MACE(ItemId.WHITE_MACE, AppearanceId.SILVER_WHITE_MACE, "mace", 122, 118),
    SPEAR(ItemId.WHITE_SPEAR, AppearanceId.SILVER_WHITE_SPEAR, "spear", 181, 181),
    SCYTHE(ItemId.WHITE_SCYTHE, AppearanceId.SILVER_WHITE_SCYTHE, "scythe", 1034, 229);

    public static final int FIRST_CLIENT_VERSION = 10065;
    private static final WhiteEquipmentAppearances[] ALIASES = values();
    private static final int FIRST_APPEARANCE = AppearanceId.SILVER_WHITE_HELMET.id();

    public final ItemId item;
    public final AppearanceId appearance;
    public final String customFamily;
    public final int classicAppearance;
    private final int previousCustomAppearance;

    WhiteEquipmentAppearances(ItemId item, AppearanceId appearance, String customFamily,
                               int previousCustomAppearance, int classicAppearance) {
        this.item = item;
        this.appearance = appearance;
        this.customFamily = customFamily;
        this.previousCustomAppearance = previousCustomAppearance;
        this.classicAppearance = classicAppearance;
    }

    public static WhiteEquipmentAppearances forAppearance(int appearance) {
        int offset = appearance - FIRST_APPEARANCE;
        return offset >= 0 && offset < ALIASES.length ? ALIASES[offset] : null;
    }

    public static WhiteEquipmentAppearances forAvatar(int appearance) {
        // The account-avatar exporter omits the external coating layers.
        if (appearance == 1109) return BATTLE_AXE;
        if (appearance == 1182) return SCIMITAR;
        return forAppearance(appearance);
    }

    public static int forClient(int appearance, int clientVersion, boolean customClient, boolean customSprites) {
        if (customClient && clientVersion >= FIRST_CLIENT_VERSION) {
            return appearance;
        }
        WhiteEquipmentAppearances alias = forAppearance(appearance);
        if (alias == null) {
            return appearance;
        }
        return customClient && customSprites ? alias.previousCustomAppearance : alias.classicAppearance;
    }
}
