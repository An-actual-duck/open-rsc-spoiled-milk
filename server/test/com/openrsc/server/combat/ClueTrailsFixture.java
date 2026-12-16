package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.ClueArmour;
import com.openrsc.server.content.ClueTrails;
import com.openrsc.server.content.ClueTrails.Tier;
import com.openrsc.server.external.ItemDefinition;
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
		check(ClueTrails.forKill(3) == null, "chickens never qualify");
		check(ClueTrails.forKill(29) == null, "anything under combat 30 is excluded");
		check(ClueTrails.forKill(30) == Tier.EASY && ClueTrails.forKill(54) == Tier.EASY, "easy band is inclusive");
		check(ClueTrails.forKill(55) == Tier.MEDIUM && ClueTrails.forKill(79) == Tier.MEDIUM, "medium band is inclusive");
		check(ClueTrails.forKill(80) == Tier.HARD && ClueTrails.forKill(109) == Tier.HARD, "hard band is inclusive");
		check(ClueTrails.forKill(110) == Tier.ELITE, "elite band starts at 110");
		check(!ClueTrails.rollScroll(null, (a, b) -> {
			throw new AssertionError("ineligible kills must not consume a random roll");
		}), "no tier means no clue");
		for (Tier tier : Tier.values()) {
			int winningRolls = 0;
			for (int outcome = 1; outcome <= tier.odds; outcome++) {
				final int roll = outcome;
				if (ClueTrails.rollScroll(tier, (low, high) -> {
					check(low == 1 && high == tier.odds, "one inclusive tier roll");
					return roll;
				})) {
					winningRolls++;
				}
			}
			check(winningRolls == 1, "one winning drop outcome per tier");
		}

		try (CurrentCombatHarness harness = new CurrentCombatHarness()) {
			Player player = harness.player("cluefinder", 125, 646);
			Player other = harness.player("cluewitness", 125, 646);
			player.getClientLimitations().maxItemId = ClueArmour.LAST_ITEM_ID;
			other.getClientLimitations().maxItemId = ClueArmour.LAST_ITEM_ID;
			player.getClientLimitations().maxAnimationId = ClueArmour.appearanceId(ClueArmour.LAST_ITEM_ID) - 1;
			other.getClientLimitations().maxAnimationId = player.getClientLimitations().maxAnimationId;
			for (Tier tier : Tier.values()) {
				for (int offset = 0; offset < ClueArmour.ITEMS_PER_TIER; offset++) {
					final int roll = offset;
					int id = ClueTrails.rollReward(player, tier, (low, high) -> {
						check(low == 0 && high == 29, "member worlds roll among all thirty rewards");
						return roll;
					});
					check(id == tier.firstRewardId() + offset, "all tier rewards are obtainable");
					ItemDefinition reward = harness.server().getEntityHandler().getItemDef(id);
					ItemDefinition base = harness.server().getEntityHandler().getItemDef(ClueArmour.baseId(id));
					check(reward.getAppearanceId() == ClueArmour.appearanceId(id)
						&& reward.getName().equals(base.getName() + ClueArmour.suffix(id))
						&& reward.getArmourBonus() == base.getArmourBonus()
						&& reward.getRequiredLevel() == base.getRequiredLevel()
						&& reward.getRequiredSkillIndex() == base.getRequiredSkillIndex()
						&& reward.getWieldPosition() == base.getWieldPosition()
						&& reward.getMeleeDefense() == base.getMeleeDefense()
						&& reward.getRangedDefense() == base.getRangedDefense()
						&& reward.getMagicDefense() == base.getMagicDefense(),
						"trim keeps the effective item stats and uses its own appearance");
				}
			}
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

			harness.server().getConfig().WANT_CLUE_SCROLL_PILOT = false;
			check(!inventoryActions.blockOpInv(player, 0, scroll, "Read"), "disabled pilot does not accept clues");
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
			int rewardId = inventory.get(0).getCatalogId();
			check(rewardId >= Tier.EASY.firstRewardId() && rewardId < Tier.MEDIUM.firstRewardId()
				&& inventory.countId(rewardId) == 1, "a stale casket cannot duplicate its trimmed reward");
			check(inventory.countId(ItemId.SPADE.id()) == 1 && inventory.size() == inventory.getCapacity(),
				"the spade and all occupied inventory slots are retained");

			check(inventory.replaceExact(inventory.get(2), new Item(ClueTrails.TRIM_VOUCHER), true),
				"old vouchers still exist in player inventories");
			Item voucher = inventory.get(2);
			check(inventoryActions.blockOpInv(player, 2, voucher, "Redeem"), "old vouchers can be redeemed");
			inventoryActions.onOpInv(player, 2, voucher, "Redeem");
			check(inventory.get(2).getCatalogId() >= Tier.EASY.firstRewardId()
				&& inventory.get(2).getCatalogId() < Tier.MEDIUM.firstRewardId(), "old voucher yields an easy reward");

			check(inventory.replaceExact(inventory.get(2), new Item(Tier.ELITE.scrollId), true), "create an elite trail");
			sceneryActions.onUseLoc(player, sign, inventory.get(2));
			npcActions.onUseNpc(player, hans, inventory.get(2));
			sceneryActions.onUseLoc(player, fountain, spade);
			Item eliteCasket = inventory.get(2);
			check(eliteCasket.getCatalogId() == Tier.ELITE.scrollId + 3, "trail preserves elite tier");
			inventoryActions.onOpInv(player, 2, eliteCasket, "Open");
			check(inventory.get(2).getCatalogId() >= Tier.ELITE.firstRewardId(), "elite caskets grant Rune or Dragon");

			Npc victim = harness.npc(NpcId.COUNT_DRAYNOR.id(), 126, 647);
			Region region = harness.world().getRegionManager().getRegion(victim.getLocation());
			long winningSeed = 0;
			while (new Random(winningSeed).nextInt(Tier.EASY.odds) != 0) {
				winningSeed++;
			}
			Npc chicken = harness.npc(NpcId.CHICKEN.id(), 126, 647);
			DataConversions.getRandom().setSeed(winningSeed);
			chicken.removeAfterCreditedCombatKill(player);
			check(region.getItem(ClueTrails.SCROLL, victim.getLocation(), player) == null,
				"a chicken cannot drop a scroll even on a winning seed");
			DataConversions.getRandom().setSeed(winningSeed);
			victim.removeAfterCreditedCombatKill(player);
			GroundItem drop = region.getItem(ClueTrails.SCROLL, victim.getLocation(), player);
			check(drop != null && drop.belongsTo(player), "a successful scripted kill drops one personal clue scroll");
			check(region.getItem(ClueTrails.SCROLL, victim.getLocation(), other) == null
				&& !other.canTakeVisibleGroundItem(drop), "the uncredited player cannot find or take the scroll");
			for (Skill skill : new Skill[]{Skill.MELEE, Skill.HITS, Skill.RANGED, Skill.MAGIC}) {
				other.getSkills().setTemporaryLevelAndMaxStat(skill.id(), 99, 99, false);
			}
			Npc secondVictim = harness.npc(NpcId.COUNT_DRAYNOR.id(), 126, 647);
			check(other.getCombatLevel() > secondVictim.getNPCCombatLevel() + 30,
				"the second player is far above the NPC's combat level");
			DataConversions.getRandom().setSeed(winningSeed);
			secondVictim.removeAfterCreditedCombatKill(other);
			GroundItem otherDrop = region.getItem(ClueTrails.SCROLL, secondVictim.getLocation(), other);
			check(otherDrop != null && otherDrop.belongsTo(other) && otherDrop != drop
				&& region.getItem(ClueTrails.SCROLL, victim.getLocation(), player) == drop,
				"both players receive the same NPC clue tier with separate loot ownership");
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
