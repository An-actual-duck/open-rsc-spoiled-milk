package com.openrsc.server.plugins.custom.myworld.itemactions;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.monsterslayer.AbyssalDemonCombat;
import com.openrsc.server.content.monsterslayer.IceFiendCombat;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.plugins.triggers.OpInvTrigger;

public final class HotCocoa implements OpInvTrigger {
	@Override public boolean blockOpInv(Player p, Integer index, Item item, String command) {
		return p.getConfig().WANT_MYWORLD && item.getCatalogId() == MyWorldItemId.HOT_COCOA;
	}

	@Override public void onOpInv(Player p, Integer index, Item item, String command) {
		if (!blockOpInv(p, index, item, command) || !"Drink".equalsIgnoreCase(command)
			|| item.getNoted() || p.killed || p.getLevel(Skill.HITS.id()) <= 0 || AbyssalDemonCombat.actionsBlocked(p)) return;
		Inventory inventory = p.getCarriedItems().getInventory();
		if (inventory.get(index) == item && inventory.remove(item, true) != -1) IceFiendCombat.drink(p);
	}
}
