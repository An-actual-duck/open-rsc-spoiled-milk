package com.openrsc.server.combat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Slow;
import com.openrsc.server.content.monsterslayer.IceFiendCombat;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.model.combat.AttackState;
import com.openrsc.server.model.container.*;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.plugins.triggers.OpInvTrigger;
import java.util.ArrayList;

public final class IceFiendRewardsFixture {
	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.server().getConfig().WANT_MYWORLD = true;
			h.server().getConfig().NO_LEVEL_REQUIREMENT_WIELD = false;
			Player p = h.player("frost", 450, 450);
			h.recordOutgoingPackets(p);
			p.getClientLimitations().maxItemId = 65535;
			Npc n = h.npc(893, 451, 450);
			AttackState.commitAttack(p, n);
			check(Slow.tier(p) == 5 && Slow.delay(p, 2) == 7, "attack before damage");
			ArrayList<ActiveStatusEntry> statuses = new ArrayList<>();
			Slow.appendStatus(p, statuses);
			check(statuses.get(0).getRemainingSeconds() == 30, "timer");
			check(statuses.get(0).getIconItemId() == 3477 && statuses.get(0).getStableIdentity() == 8, "talon icon for chill");
			for (int i=0; i<35; i++) statuses.add(ActiveStatusEntry.item("extra:"+i, 100+i, 60));
			check(com.openrsc.server.content.status.ActiveStatusInventory.select(statuses).getVisible().get(0).getStableIdentity()==8,
				"hazard remains visible during overflow");
			statuses.clear();
			h.clock().advanceMillis(29000);
			AttackState.commitAttack(p, n);
			h.clock().advanceMillis(29999);
			check(Slow.tier(p) == 5, "refresh");
			h.clock().advanceMillis(1);
			check(Slow.tier(p) == 0, "expiry");
			Slow.apply(p, Slow.CAP_ONE, Slow.CAP_ONE);
			AttackState.commitAttack(p, n);
			Inventory inv = p.getCarriedItems().getInventory();
			inv.add(new Item(10));
			inv.add(new Item(3478));
			OpInvTrigger drink = (OpInvTrigger) Class.forName("com.openrsc.server.plugins.custom.myworld.itemactions.HotCocoa")
				.getDeclaredConstructor().newInstance();
			int slot = inv.getLastIndexById(3478);
			drink.onOpInv(p, slot, inv.get(slot), "Drink");
			check(inv.countId(3478) == 0 && Slow.tier(p) == 1, "ordinary Slow survives cocoa");
			h.clock().advanceMillis(599999);
			AttackState.commitAttack(p, n);
			check(Slow.tier(p) != 5, "protected");
			h.clock().advanceMillis(1);
			AttackState.commitAttack(p, n);
			check(Slow.tier(p) == 5, "protection expired");

			Slow.clear(p);
			check(Slow.tier(p) == 0, "lifecycle clear");
			h.random().reset(1);
			h.random().scriptInts(90);
			Item ammo = h.world().getNpcDrops().getDropTable(893).rollItem(p).get(0);
			check(ammo.getCatalogId() == com.openrsc.server.constants.ItemId.MITHRIL_SHURIKEN.id()
				&& ammo.getAmount() == 25, "mithril shuriken");
			Equipment e = p.getCarriedItems().getEquipment();
			Item claw = new Item(3479);
			p.getSkills().setTemporaryLevelAndMaxStat(Skill.MELEE.id(), 69, 69, false);
			check(!e.ableToEquip(claw), "level 69");
			p.getSkills().setTemporaryLevelAndMaxStat(Skill.MELEE.id(), 70, 70, false);
			check(e.ableToEquip(claw), "level 70");
			int base = e.getMeleeOffense();
			h.equip(p, 3479, 1);
			check(e.getMeleeOffense() == base + 8 && e.getMagicOffense() == 0 && e.getRangedOffense() == 0, "power");
			check(e.getMagicDefense() == 0 && e.getMeleeDefense() == 0 && e.getRangedDefense() == 0, "defense");
			h.random().reset(1);
			h.random().scriptInts(10, 9);
			IceFiendCombat.clawHit(p, n, 0);
			IceFiendCombat.clawHit(p, n, 1);
			check(Slow.tier(n) == 0, "miss and failed roll");
			IceFiendCombat.clawHit(p, n, 1);
			check(Slow.tier(n) == 1, "successful roll");
			check(h.world().getNpcDrops().getSlayerBaselineDrop(893).getCatalogId() == 3476, "hide");
			h.random().scriptInts(0);
			check(h.world().getNpcDrops().rollSlayerComponentDrops(893, p, 1.0).get(0).getCatalogId() == 3477, "talon");
			for (int roll : new int[]{0, 399, 400, 499, 500}) {
				h.random().reset(1);
				h.random().scriptInts(roll, 0);
				check(h.world().getNpcDrops().rollSlayerEquipmentDrops(893, p, 1.0).size() == (roll < 500 ? 1 : 0), "gear " + roll);
			}
			System.out.println("PASS Ice Fiend chill, cocoa, claw, hide, talon and equipment");
		}
	}
}
