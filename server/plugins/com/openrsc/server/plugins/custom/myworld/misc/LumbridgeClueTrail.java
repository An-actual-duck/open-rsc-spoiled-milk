package com.openrsc.server.plugins.custom.myworld.misc;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.ClueTrails;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.triggers.OpInvTrigger;
import com.openrsc.server.plugins.triggers.UseLocTrigger;
import com.openrsc.server.plugins.triggers.UseNpcTrigger;

import java.util.Optional;

public final class LumbridgeClueTrail implements OpInvTrigger, UseLocTrigger, UseNpcTrigger {
	private static final int SIGNPOST = 131;
	private static final WorldLocation SIGNPOST_LOCATION = WorldLocation.global(new WorldCoordinate(125, 646, 0));
	private static final int FOUNTAIN = 26;
	private static final WorldLocation FOUNTAIN_LOCATION = WorldLocation.global(new WorldCoordinate(124, 652, 0));

	@Override
	public boolean blockOpInv(Player player, Integer index, Item item, String command) {
		int id = item.getCatalogId();
		return player.getConfig().WANT_CLUE_SCROLL_PILOT && !item.getNoted()
			&& ((id >= ClueTrails.SCROLL && id <= ClueTrails.FIND_FOUNTAIN_SCROLL && "Read".equalsIgnoreCase(command))
				|| (id == ClueTrails.CASKET && "Open".equalsIgnoreCase(command)));
	}

	@Override
	public void onOpInv(Player player, Integer index, Item item, String command) {
		switch (item.getCatalogId()) {
			case ClueTrails.SCROLL:
				showClue(player, "Near Lumbridge Castle a post points travellers on their way.%Use this scroll on the signpost just north of the fountain.");
				break;
			case ClueTrails.FIND_HANS_SCROLL:
				showClue(player, "He wears no crown, yet knows each turn of the castle walls.%Show this scroll to Hans in Lumbridge.");
				break;
			case ClueTrails.FIND_FOUNTAIN_SCROLL:
				showClue(player, "Water sings where the road divides.%Use a spade on the Lumbridge Castle fountain.");
				break;
			case ClueTrails.CASKET:
				advance(player, item, ClueTrails.TRIM_VOUCHER, "You open the trail casket and find an armour trim voucher.");
				break;
			default:
				break;
		}
	}

	@Override
	public boolean blockUseLoc(Player player, GameObject object, Item item) {
		return player.getConfig().WANT_CLUE_SCROLL_PILOT && !item.getNoted()
			&& ((item.getCatalogId() == ClueTrails.SCROLL && isSignpost(object))
				|| (item.getCatalogId() == ItemId.SPADE.id() && isFountain(object) && findDigScroll(player) != null));
	}

	@Override
	public void onUseLoc(Player player, GameObject object, Item item) {
		if (isSignpost(object)) {
			advance(player, item, ClueTrails.FIND_HANS_SCROLL, "A note tucked behind the signpost leads you to the next clue.");
		} else if (isFountain(object) && inventory(player).countId(ItemId.SPADE.id(), Optional.of(false)) > 0) {
			Item scroll = findDigScroll(player);
			if (scroll != null) {
				advance(player, scroll, ClueTrails.CASKET, "You dig at the foot of the fountain and uncover a casket.");
			}
		}
	}

	@Override
	public boolean blockUseNpc(Player player, Npc npc, Item item) {
		return player.getConfig().WANT_CLUE_SCROLL_PILOT && npc.getID() == NpcId.HANS.id()
			&& item.getCatalogId() == ClueTrails.FIND_HANS_SCROLL && !item.getNoted();
	}

	@Override
	public void onUseNpc(Player player, Npc npc, Item item) {
		advance(player, item, ClueTrails.FIND_FOUNTAIN_SCROLL, "Hans remembers the clue and writes one last hint on your scroll.");
	}

	private static boolean isSignpost(GameObject object) {
		return object.getID() == SIGNPOST && SIGNPOST_LOCATION.equals(object.getWorldLocation());
	}

	private static boolean isFountain(GameObject object) {
		return object.getID() == FOUNTAIN && FOUNTAIN_LOCATION.equals(object.getWorldLocation());
	}

	private static Item findDigScroll(Player player) {
		Inventory inventory = inventory(player);
		return inventory.get(inventory.getLastIndexById(ClueTrails.FIND_FOUNTAIN_SCROLL, Optional.of(false)));
	}

	private static Inventory inventory(Player player) {
		return player.getCarriedItems().getInventory();
	}

	private static void showClue(Player player, String hint) {
		ActionSender.sendBox(player, "@yel@Clue scroll% %@whi@" + hint, true);
	}

	private static void advance(Player player, Item current, int nextId, String message) {
		if (inventory(player).replaceExact(current, new Item(nextId), true)) {
			player.message(message);
		}
	}
}
