package com.openrsc.server.plugins.authentic.itemactions;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.production.ProductionRecipe;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.content.production.ProductionStarter;
import com.openrsc.server.content.production.ProductionTabs;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.triggers.OpLocTrigger;
import com.openrsc.server.plugins.triggers.UseLocTrigger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.openrsc.server.plugins.Functions.*;

public class SpinningWheel implements OpLocTrigger, UseLocTrigger {
	private static final SpinRecipe[] RECIPES = {
		new SpinRecipe(ItemId.WOOL.id(), ItemId.BALL_OF_WOOL.id(), 1, 10, "You spin the sheeps wool into a nice ball of wool"),
		new SpinRecipe(ItemId.FLAX.id(), ItemId.BOW_STRING.id(), 10, 60, "You make the flax into a bow string")
	};

	@Override
	public boolean blockOpLoc(Player player, GameObject obj, String command) {
		return obj.getID() == SceneryId.SPINNING_WHEEL.id() && "Spin".equalsIgnoreCase(command)
			&& player.getAttribute(ProductionTabs.STATION_CLIENT_ATTRIBUTE, false);
	}

	@Override
	public void onOpLoc(Player player, GameObject obj, String command) {
		List<ProductionRecipe> recipes = new ArrayList<>();
		int level = player.getSkills().getLevel(Skill.CRAFTING.id());
		for (SpinRecipe recipe : RECIPES) {
			recipes.add(new ProductionRecipe(recipe.output, recipe.level, 1, 1,
				level >= recipe.level, available(player, recipe) > 0,
				new int[]{recipe.input}, new int[]{-1}, new int[]{1}));
		}

		ProductionSession session = new ProductionSession(ProductionSession.TYPE_CRAFTING, "Spinning wheel", -1, recipes);
		ProductionStarter starter = (p, active, itemId, quantity) -> {
			if (obj.isRemoved() || obj.getWorld() != p.getWorld() || !p.withinRange(obj, 1)) {
				p.message("Move back to the spinning wheel to use it");
				return false;
			}
			for (SpinRecipe recipe : RECIPES) {
				if (recipe.output == itemId) return beginSpinning(p, recipe, quantity);
			}
			return false;
		};
		player.setAttribute("production_session", session);
		player.setAttribute("production_starter", starter);
		ActionSender.showProductionInterface(player, session);
	}

	@Override
	public boolean blockUseLoc(Player player, GameObject obj, Item item) {
		return obj.getID() == SceneryId.SPINNING_WHEEL.id();
	}

	@Override
	public void onUseLoc(Player player, GameObject obj, Item item) {
		for (SpinRecipe recipe : RECIPES) {
			if (recipe.input == item.getCatalogId()) {
				beginSpinning(player, recipe, Integer.MAX_VALUE);
				return;
			}
		}
		player.message("Nothing interesting happens");
	}

	private int available(Player player, SpinRecipe recipe) {
		return player.getCarriedItems().getInventory().countId(recipe.input, Optional.of(false));
	}

	private boolean beginSpinning(Player player, SpinRecipe recipe, int quantity) {
		int repeat = Math.min(available(player, recipe), player.getConfig().BATCH_PROGRESSION ? quantity : 1);
		if (repeat < 1 || !canSpin(player, recipe)) return false;
		startbatch(player, repeat);
		batchSpin(player, recipe);
		return true;
	}

	private boolean canSpin(Player player, SpinRecipe recipe) {
		if (player.getSkills().getLevel(Skill.CRAFTING.id()) < recipe.level) {
			mes("You need to have a crafting of level " + recipe.level + " or higher to make a "
				+ new Item(recipe.output).getDef(player.getWorld()).getName().toLowerCase());
			return false;
		}
		if (config().WANT_FATIGUE && config().STOP_SKILLING_FATIGUED >= 2 && player.getFatigue() >= player.MAX_FATIGUE) {
			player.message("You are too tired to craft");
			return false;
		}
		return true;
	}

	private void batchSpin(Player player, SpinRecipe recipe) {
		while (!ifinterrupted() && !isbatchcomplete() && canSpin(player, recipe)) {
			Item item = player.getCarriedItems().getInventory().get(
				player.getCarriedItems().getInventory().getLastIndexById(recipe.input, Optional.of(false)));
			if (item == null || player.getCarriedItems().remove(item) == -1) return;

			thinkbubble(item);
			player.playSound("mechanical");
			player.message(recipe.message);
			player.getCarriedItems().getInventory().add(new Item(recipe.output, 1));
			int experience = player.getConfig().OLD_SKILL_DEFS && recipe.input == ItemId.WOOL.id() ? 0 : recipe.experience;
			player.incExp(Skill.CRAFTING.id(), experience, true);
			updatebatch();
			if (!ifinterrupted() && !isbatchcomplete()) delay();
		}
	}

	private static final class SpinRecipe {
		final int input;
		final int output;
		final int level;
		final int experience;
		final String message;

		SpinRecipe(int input, int output, int level, int experience, String message) {
			this.input = input;
			this.output = output;
			this.level = level;
			this.experience = experience;
			this.message = message;
		}
	}
}
