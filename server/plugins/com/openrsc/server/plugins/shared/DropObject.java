package com.openrsc.server.plugins.shared;

import com.openrsc.server.constants.AppearanceId;
import com.openrsc.server.database.impl.mysql.queries.logging.GenericLog;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.triggers.DropObjTrigger;
import com.openrsc.server.util.rsc.DataConversions;

import java.util.Optional;

import static com.openrsc.server.plugins.Functions.*;

public class DropObject {
	public static void batchDrop(Player player, Item item, Boolean fromInventory, int amountToDrop, int totalToDrop, int invIndex) {
		Item searchItem;
		boolean found = false;
		if (fromInventory) {
			if (item.hasCharges() && invIndex >= player.getCarriedItems().getInventory().size()) return;
			if (invIndex >= 0 && invIndex < player.getCarriedItems().getInventory().size()) {
				// search inventory using specified index
				searchItem = player.getCarriedItems().getInventory().get(invIndex);
				if (item.hasCharges() && (searchItem == null || searchItem.getItemId() != item.getItemId())) return;
				if (searchItem.equals(item)) {
					item = searchItem;
					found = true;
				}
			}
			if (!found) {
				// Grab the last item by the ID we are trying to drop when batching.
				item = player.getCarriedItems().getInventory().get(
					player.getCarriedItems().getInventory().getLastIndexById(item.getCatalogId(), Optional.of(item.getNoted()))
				);
			}
		}
		else {
			Item equipped = player.getCarriedItems().getEquipment().get(
				player.getCarriedItems().getEquipment().searchEquipmentForItem(item.getCatalogId())
			);
			if (item.hasCharges() && (equipped == null || equipped.getItemId() != item.getItemId())) return;
			item = equipped;
		}

		if (item == null) {
			player.message("You don't have the entered amount to drop");
			return;
		}

		if (!item.hasCharges() && fromInventory && player.getConfig().WANT_MYWORLD && amountToDrop > 1) {
			int removingThisIteration = Math.min(amountToDrop,
				player.getCarriedItems().getInventory().countId(item.getCatalogId(), Optional.of(item.getNoted())));
			if (removingThisIteration <= 0 || item.getItemId() == -1) {
				player.message("You don't have the entered amount to drop");
				return;
			}

			long removedItemId = player.getCarriedItems().getInventory().remove(
				new Item(item.getCatalogId(), removingThisIteration, item.getNoted(), item.getItemId()),
				true,
				true);
			if (removedItemId == -1) {
				player.message("You don't have the entered amount to drop");
				return;
			}

			ActionSender.sendSound(player, "dropobject");

			if (player.getWorld().getPlayer(DataConversions.usernameToHash(player.getUsername())) == null) {
				return;
			}

			final ItemDefinition itemDef = item.getDef(player.getWorld());
			if (item.getNoted() || itemDef.isStackable()) {
				GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(), player.getX(), player.getY(), removingThisIteration, player, item.getNoted());
				player.getWorld().registerItem(groundItem, config().GAME_TICK * 300);
			} else {
				for (int i = 0; i < removingThisIteration; i++) {
					GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(), player.getX(), player.getY(), 1, player, false);
					player.getWorld().registerItem(groundItem, config().GAME_TICK * 300);
				}
			}
			player.getWorld().getServer().getGameLogger().addQuery(new GenericLog(player.getWorld(), player.getUsername() + " dropped " + item.getDef(player.getWorld()).getName() + " x"
				+ DataConversions.numberFormat(removingThisIteration) + " at " + player.getLocation().toString()));
			return;
		}

		Item dropped = item.copy();
		int removingThisIteration = 1;
		if (fromInventory) {
			// Stacks or notes need to check their amount compared to the amount to drop.
			if (item.getAmount() > 1) {
				removingThisIteration = Math.min(amountToDrop, item.getAmount());
			}
			if (item.getItemId() != -1) {
				if (item.hasCharges()) {
					if (player.getCarriedItems().getInventory().remove(item.portion(removingThisIteration), true) == -1) return;
				} else if (player.getCarriedItems().remove(new Item(item.getCatalogId(), removingThisIteration, item.getNoted(), item.getItemId())) == -1) return;
			} else {
				player.getCarriedItems().remove(new Item(item.getCatalogId(), removingThisIteration, item.getNoted()));
			}
			amountToDrop -= removingThisIteration;
		} else {
			int slot = player.getCarriedItems().getEquipment().searchEquipmentForItem(item.getCatalogId());
			if (slot == -1) return;

			// Always remove all when from equipment.
			removingThisIteration = item.getAmount();
			if (player.getCarriedItems().getEquipment().remove(item, removingThisIteration) == -1) return;
			ActionSender.sendEquipmentStats(player);

			final ItemDefinition itemDef = item.getDef(player.getWorld());
			final AppearanceId appearance = AppearanceId.getById(itemDef.getAppearanceId());
			if (itemDef.getWieldPosition() < 12 ||
				(itemDef.getWieldPosition() == AppearanceId.SLOT_MORPHING_RING && appearance.id() != AppearanceId.NOTHING.id())) {
				player.updateWornItems(itemDef.getWieldPosition(),
					player.getSettings().getAppearance().getSprite(itemDef.getWieldPosition()));
			}
			amountToDrop = 0;
		}

		GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(), player.getX(), player.getY(), removingThisIteration, player, item.getNoted());
		if (dropped.hasCharges()) groundItem.retainStatus(dropped.portion(removingThisIteration));
		ActionSender.sendSound(player, "dropobject");

		if (player.getWorld().getPlayer(DataConversions.usernameToHash(player.getUsername())) == null) {
			return;
		}

		player.getWorld().registerItem(groundItem, config().GAME_TICK * 300);
		player.getWorld().getServer().getGameLogger().addQuery(new GenericLog(player.getWorld(), player.getUsername() + " dropped " + item.getDef(player.getWorld()).getName() + " x"
			+ DataConversions.numberFormat(groundItem.getAmount()) + " at " + player.getLocation().toString()));

		// Display the Dropping x/y message only if we want batching,
		// we're dropping more than one item, and the item isn't a stack.
		if (config().BATCH_PROGRESSION && totalToDrop > 1 && removingThisIteration == 1) {
			player.message("Dropping " + (totalToDrop - amountToDrop) + "/" + totalToDrop
				+ " " + player.getWorld().getServer().getEntityHandler().getItemDef(item.getCatalogId()).getName());
		}

		// Repeat
		if (!ifinterrupted() && amountToDrop > 0) {
			delay();
			batchDrop(player, item, fromInventory, amountToDrop, totalToDrop, -1);
		}
	}
}
