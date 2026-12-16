package com.openrsc.server.content;

import com.openrsc.server.model.entity.player.Player;

/** Session-bound protection. Keep underlying Slow power and expiration untouched. */
public final class ThawingPotion {
    public static final int FIRST = 3639;
    private static final String ITEM = "thawing_item", END = "thawing_until";
    private ThawingPotion() {}

    public static int tier(int id) {
        return id >= FIRST && id < FIRST + 9 ? 1 + (id - FIRST) / 3 : 0;
    }

    public static int doses(int id) {
        return tier(id) == 0 ? 0 : 3 - (id - FIRST) % 3;
    }

    public static long remaining(Player p) {
        Long end = p.getAttribute(END, null);
        if (end == null) return 0;
        long left = end - p.getWorld().getServer().getGameClock().currentTimeMillis();
        if (left <= 0) clear(p);
        return Math.max(0, left);
    }

    public static int item(Player p) {
        return remaining(p) > 0 ? p.getAttribute(ITEM, -1) : -1;
    }

    public static boolean canDrink(Player p, int id) {
        return tier(id) > 0 && !Slow.chilled(p) && tier(id) >= tier(item(p));
    }

    public static void activate(Player p, int id) {
        if (!canDrink(p, id)) return;
        p.setAttribute(ITEM, id);
        p.setAttribute(END, p.getWorld().getServer().getGameClock().currentTimeMillis() + 600_000L);
    }

    private static void clear(Player p) {
        p.removeAttribute(ITEM);
        p.removeAttribute(END);
    }

    public static void dissipate(Player p) {
        if (remaining(p) == 0) return;
        clear(p);
        p.message("Your thawing potion dissipates.");
    }
}
