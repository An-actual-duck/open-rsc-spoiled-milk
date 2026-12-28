package com.openrsc.server.model.combat;

/** Percentage returned from the Hits actually lost to one attack. */
public final class Recoil {
    private Recoil() {}

    public static int damage(int hitsLost, int percent) {
        if (hitsLost <= 0 || percent <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE, (long) hitsLost * percent / 100);
    }

    /** A successful Chaos ring roll retains its one-point minimum on damaging hits. */
    public static int chaosRing(int hitsLost) {
        return hitsLost <= 0 ? 0 : Math.max(1, damage(hitsLost, 25));
    }
}
