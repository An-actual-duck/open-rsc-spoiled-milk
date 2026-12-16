package com.openrsc.server.combat;

import com.openrsc.server.content.Slow;
import com.openrsc.server.content.ThawingPotion;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.model.entity.player.Player;
import java.util.ArrayList;

public final class ThawingPotionFixture {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            Player p = h.player("thaw", 450, 450);
            h.recordOutgoingPackets(p);
            for (int i = 0; i < 9; i++) {
                int id = ThawingPotion.FIRST + i;
                check(ThawingPotion.tier(id) == 1 + i / 3 && ThawingPotion.doses(id) == 3 - i % 3, "dose");
                check(h.server().getEntityHandler().getItemDef(id).getName().contains("Thawing"), "item");
                if (i % 3 == 0)
                    check(h.server().getEntityHandler().getItemHerbSecond(3499 + i / 3, 455).getPotionID() == id, "recipe");
            }
            Slow.frostBreath(p);
            ThawingPotion.activate(p, 3639);
            check(Slow.tier(p) == 0, "frost breath");
            Slow.apply(p, Slow.CAP_THREE, Slow.CAP_THREE);
            check(Slow.tier(p) == 2 && Slow.delay(p, 2) == 4, "partial reduction");
            ThawingPotion.activate(p, 3642);
            check(Slow.tier(p) == 1 && !ThawingPotion.canDrink(p, 3639), "stronger wins");
            ThawingPotion.activate(p, 3645);
            ArrayList<ActiveStatusEntry> statuses = new ArrayList<>();
            Slow.appendStatus(p, statuses);
            check(Slow.tier(p) == 0 && statuses.isEmpty(), "full suppression");
            h.clock().advanceMillis(600000);
            check(ThawingPotion.remaining(p) == 0, "expires");
            Slow.appendStatus(p, statuses);
            check(statuses.size() == 1 && Slow.tier(p) == 3, "underlying Slow III HUD after expiration");
            ThawingPotion.activate(p, 3647);
            Slow.chill(p);
            check(Slow.tier(p) == 5 && ThawingPotion.remaining(p) == 0 && !ThawingPotion.canDrink(p, 3645), "chill");
            System.out.println("PASS thawing recipes, suppression, timer and Ice Fiend");
        }
    }
}
