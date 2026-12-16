package com.openrsc.server.plugins.custom.myworld.misc;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.ClueTrails;
import com.openrsc.server.content.ClueTrails.Tier;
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
import com.openrsc.server.util.rsc.DataConversions;

import java.util.Optional;

public final class LumbridgeClueTrail implements OpInvTrigger, UseLocTrigger, UseNpcTrigger {
	private static final int SIGNPOST = 131;
	private static final WorldLocation SIGNPOST_LOCATION = WorldLocation.global(new WorldCoordinate(125, 646, 0));
	private static final int FOUNTAIN = 26;
	private static final WorldLocation FOUNTAIN_LOCATION = WorldLocation.global(new WorldCoordinate(124, 652, 0));

	@Override
	public boolean blockOpInv(Player player, Integer index, Item item, String command) {
		if (!player.getConfig().WANT_CLUE_SCROLL_PILOT || item.getNoted()) {
			return false;
		}
		int id = item.getCatalogId();
		if (id == ClueTrails.TRIM_VOUCHER) {
			return "Redeem".equalsIgnoreCase(command);
		}
		Tier tier = ClueTrails.forItem(id);
		return tier != null && (id == tier.scrollId + 3 ? "Open" : "Read").equalsIgnoreCase(command);
	}

	@Override
	public void onOpInv(Player player, Integer index, Item item, String command) {
		int id = item.getCatalogId();
		if (id == ClueTrails.TRIM_VOUCHER) {
			openReward(player, item, Tier.EASY);
			return;
		}
		Tier tier = ClueTrails.forItem(id);
		switch (id - tier.scrollId) {
			case 0:
				showClue(player, tier, "Near Lumbridge Castle a post points travellers on their way.%Use this scroll on the signpost just north of the fountain.");
				break;
			case 1:
				showClue(player, tier, "He wears no crown, yet knows each turn of the castle walls.%Show this scroll to Hans in Lumbridge.");
				break;
			case 2:
				showClue(player, tier, "Water sings where the road divides.%Use a spade on the Lumbridge Castle fountain.");
				break;
			case 3:
				openReward(player, item, tier);
				break;
			default:
				break;
		}
	}

	@Override
	public boolean blockUseLoc(Player player, GameObject object, Item item) {
		int id = item.getCatalogId();
		Tier tier = ClueTrails.forItem(id);
		return player.getConfig().WANT_CLUE_SCROLL_PILOT && !item.getNoted()
			&& ((tier != null && id == tier.scrollId && isSignpost(object))
				|| (id == ItemId.SPADE.id() && isFountain(object) && findDigScroll(player) != null));
	}

	@Override
	public void onUseLoc(Player player, GameObject object, Item item) {
		if (isSignpost(object)) {
			advance(player, item, item.getCatalogId() + 1, "A note tucked behind the signpost leads you to the next clue.");
		} else if (isFountain(object) && inventory(player).countId(ItemId.SPADE.id(), Optional.of(false)) > 0) {
			Item scroll = findDigScroll(player);
			if (scroll != null) {
				advance(player, scroll, scroll.getCatalogId() + 1, "You dig at the foot of the fountain and uncover a casket.");
			}
		}
	}

	@Override
	public boolean blockUseNpc(Player player, Npc npc, Item item) {
		Tier tier = ClueTrails.forItem(item.getCatalogId());
		return player.getConfig().WANT_CLUE_SCROLL_PILOT && npc.getID() == NpcId.HANS.id()
			&& tier != null && item.getCatalogId() == tier.scrollId + 1 && !item.getNoted();
	}

	@Override
	public void onUseNpc(Player player, Npc npc, Item item) {
		advance(player, item, item.getCatalogId() + 1, "Hans remembers the clue and writes one last hint on your scroll.");
	}

	private static boolean isSignpost(GameObject object) {
		return object.getID() == SIGNPOST && SIGNPOST_LOCATION.equals(object.getWorldLocation());
	}

	private static boolean isFountain(GameObject object) {
		return object.getID() == FOUNTAIN && FOUNTAIN_LOCATION.equals(object.getWorldLocation());
	}

	private static Item findDigScroll(Player player) {
		Inventory inventory = inventory(player);
		Tier[] tiers = Tier.values();
		for (int index = tiers.length - 1; index >= 0; index--) {
			Item item = inventory.get(inventory.getLastIndexById(tiers[index].scrollId + 2, Optional.of(false)));
			if (item != null) {
				return item;
			}
		}
		return null;
	}

	private static Inventory inventory(Player player) {
		return player.getCarriedItems().getInventory();
	}

	private static void showClue(Player player, Tier tier, String hint) {
		ActionSender.sendBox(player, "@yel@" + tier.label + " clue scroll% %@whi@" + hint, true);
	}

	private static void openReward(Player player, Item source, Tier tier) {
		int reward = ClueTrails.rollReward(player, tier, DataConversions::random);
		if (reward < 0) {
			player.message("This client or world cannot receive the rewards from this clue.");
			return;
		}
		Item item = new Item(reward);
		advance(player, source, reward, "Your clue reward is: " + item.getDef(player.getWorld()).getName() + ".");
	}

	private static void advance(Player player, Item current, int nextId, String message) {
		if (inventory(player).replaceExact(current, new Item(nextId), true)) {
			player.message(message);
		}
	}
}