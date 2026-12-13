package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.content.ClueTrails;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.model.world.region.Region;
import com.openrsc.server.plugins.triggers.OpInvTrigger;
import com.openrsc.server.plugins.triggers.UseLocTrigger;
import com.openrsc.server.plugins.triggers.UseNpcTrigger;
import com.openrsc.server.util.rsc.DataConversions;

import java.util.Random;

/** Verifies the pilot's drop rate and exact inventory exchanges with production item definitions. */
public final class ClueTrailsFixture {
	public static void main(String[] args) throws Exception {
		int winningRolls = 0;
		for (int outcome = 1; outcome <= 400; outcome++) {
			final int roll = outcome;
			if (ClueTrails.rollScroll((low, high) -> {
				check(low == 1 && high == 400, "one inclusive 1-in-400 roll");
				return roll;
			})) {
				winningRolls++;
			}
		}
		check(winningRolls == 1, "exactly one of 400 outcomes yields a scroll");

		try (CurrentCombatHarness harness = new CurrentCombatHarness()) {
			Player player = harness.player("cluefinder", 125, 646);
			Player other = harness.player("cluewitness", 125, 646);
			player.getClientLimitations().maxItemId = ClueTrails.TRIM_VOUCHER;
			other.getClientLimitations().maxItemId = ClueTrails.TRIM_VOUCHER;
			harness.recordOutgoingPackets(player);
			Object plugin = Class.forName("com.openrsc.server.plugins.custom.myworld.misc.LumbridgeClueTrail")
				.getConstructor().newInstance();
			OpInvTrigger inventoryActions = (OpInvTrigger) plugin;
			UseLocTrigger sceneryActions = (UseLocTrigger) plugin;
			UseNpcTrigger npcActions = (UseNpcTrigger) plugin;
			Inventory inventory = player.getCarriedItems().getInventory();
			check(inventory.add(new Item(ClueTrails.SCROLL)), "the scroll can enter a player's inventory");
			check(inventory.add(new Item(ItemId.SPADE.id())), "the spade can enter inventory");
			while (inventory.size() < inventory.getCapacity()) {
				check(inventory.add(new Item(ItemId.CHISEL.id())), "fill inventory before clue steps");
			}
			Item scroll = inventory.get(0);
			Item spade = inventory.get(1);
			long scrollIdentity = scroll.getItemId();
			GameObject sign = scenery(harness, 131, 125, 646);
			GameObject anotherSign = scenery(harness, 131, 126, 646);
			GameObject fountain = scenery(harness, 26, 124, 652);
			Npc hans = harness.npc(NpcId.HANS.id(), 137, 651);

			check(!inventoryActions.blockOpInv(player, 0, scroll, "Read"), "pilot starts disabled");
			harness.server().getConfig().WANT_CLUE_SCROLL_PILOT = true;
			check(inventoryActions.blockOpInv(player, 0, scroll, "Read"), "the scroll can be read");
			check(!npcActions.blockUseNpc(player, hans, scroll), "Hans requires the signpost step first");
			check(!sceneryActions.blockUseLoc(player, anotherSign, scroll), "matching scenery elsewhere cannot advance the clue");
			check(sceneryActions.blockUseLoc(player, sign, scroll), "the Lumbridge signpost accepts the first clue");
			sceneryActions.onUseLoc(player, sign, scroll);
			check(npcActions.blockUseNpc(player, hans, inventory.get(0)), "Hans accepts the second clue");
			npcActions.onUseNpc(player, hans, inventory.get(0));
			check(sceneryActions.blockUseLoc(player, fountain, spade), "the fountain accepts a spade with the final clue");
			sceneryActions.onUseLoc(player, fountain, spade);
			Item casket = inventory.get(0);
			check(casket.getCatalogId() == ClueTrails.CASKET, "the third step yields the trail casket");
			check(inventoryActions.blockOpInv(player, 0, casket, "Open"), "the trail casket can be opened");
			inventoryActions.onOpInv(player, 0, casket, "Open");
			inventoryActions.onOpInv(player, 0, casket, "Open");
			check(inventory.get(0).getItemId() == scrollIdentity, "all exchanges preserve the original item slot and identity");
			check(inventory.countId(ClueTrails.TRIM_VOUCHER) == 1, "stale open cannot duplicate the voucher");
			check(inventory.countId(ItemId.SPADE.id()) == 1 && inventory.size() == inventory.getCapacity(),
				"the spade and all occupied inventory slots are retained");

			Npc victim = harness.npc(NpcId.COUNT_DRAYNOR.id(), 126, 647);
			Region region = harness.world().getRegionManager().getRegion(victim.getLocation());
			long winningSeed = 0;
			while (new Random(winningSeed).nextInt(400) != 0) {
				winningSeed++;
			}
			DataConversions.getRandom().setSeed(winningSeed);
			victim.removeAfterCreditedCombatKill(player);
			GroundItem drop = region.getItem(ClueTrails.SCROLL, victim.getLocation(), player);
			check(drop != null && drop.belongsTo(player), "a successful scripted kill drops one personal clue scroll");
			check(region.getItem(ClueTrails.SCROLL, victim.getLocation(), other) == null
				&& !other.canTakeVisibleGroundItem(drop), "the uncredited player cannot find or take the scroll");
			Npc secondVictim = harness.npc(NpcId.COUNT_DRAYNOR.id(), 126, 647);
			DataConversions.getRandom().setSeed(winningSeed);
			secondVictim.removeAfterCreditedCombatKill(other);
			GroundItem otherDrop = region.getItem(ClueTrails.SCROLL, secondVictim.getLocation(), other);
			check(otherDrop != null && otherDrop.belongsTo(other) && otherDrop != drop
				&& region.getItem(ClueTrails.SCROLL, victim.getLocation(), player) == drop,
				"two overlapping personal drops resolve to their respective owners");
			harness.world().unregisterItem(drop);
			DataConversions.getRandom().setSeed(winningSeed);
			victim.removeAfterCreditedCombatKill(player);
			check(region.getItem(ClueTrails.SCROLL, victim.getLocation(), player) == null,
				"repeating the same scripted death cannot drop a second clue scroll");
		}
		System.out.println("PASS clue trails: drop odds, personal scripted loot, and full-inventory trail");
	}

	private static GameObject scenery(CurrentCombatHarness harness, int id, int x, int y) {
		GameObject object = new GameObject(harness.world(), Point.location(x, y), id, 0, 0);
		object.setInitialWorldLocation(WorldLocation.global(new WorldCoordinate(x, y, 0)));
		return object;
	}

	private static void check(boolean result, String message) {
		if (!result) {
			throw new AssertionError(message);
		}
	}
}
