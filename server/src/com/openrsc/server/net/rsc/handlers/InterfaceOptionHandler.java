package com.openrsc.server.net.rsc.handlers;

import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.net.rsc.QuestCompletionPresentation;
import com.openrsc.server.constants.*;
import com.openrsc.server.constants.custom.*;
import com.openrsc.server.content.clan.Clan;
import com.openrsc.server.content.clan.ClanInvite;
import com.openrsc.server.content.clan.ClanPlayer;
import com.openrsc.server.content.clan.ClanRank;
import com.openrsc.server.content.market.AuctionFeedback;
import com.openrsc.server.content.party.Party;
import com.openrsc.server.content.party.PartyInvite;
import com.openrsc.server.content.party.PartyPlayer;
import com.openrsc.server.content.party.PartyRank;
import com.openrsc.server.content.production.ProductionTabs;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.content.production.ProductionStarter;
import com.openrsc.server.content.production.ProductionMemory;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.cleric.ClericSpellCatalog;
import com.openrsc.server.content.cleric.ClericSpellDefinition;
import com.openrsc.server.content.cleric.runtime.ClericSupportCasting;
import com.openrsc.server.event.rsc.PluginTask;
import com.openrsc.server.event.rsc.PluginTickEvent;
import com.openrsc.server.model.container.Bank;
import com.openrsc.server.model.container.BankFilterTabs;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.PayloadProcessor;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.struct.incoming.OptionsStruct;
import com.openrsc.server.plugins.PluginInterruptedException;
import com.openrsc.server.util.rsc.DataConversions;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import com.openrsc.server.model.entity.update.CombatEffect;

public class InterfaceOptionHandler implements PayloadProcessor<OptionsStruct, OpcodeIn> {

	/**
	 * The asynchronous logger.
	 */
	private static final Logger LOGGER = LogManager.getLogger();
	private static final String PRODUCTION_PLUGIN_NAME = "ProductionInterface.start";
	private static String[] badWords = {
		"fuck", "ass", "bitch", "admin", "mod", "dev", "developer", "nigger", "niger",
		"whore", "pussy", "porn", "penis", "chink", "faggot", "cunt", "clit", "cock"};

	@Override
	public void process(OptionsStruct payload, Player player) throws Exception {
		if (!player.getConfig().WANT_MYWORLD && player.inCombat()) {
			player.message("You can't do that whilst you are fighting");
			return;
		}

		final InterfaceOptions option = InterfaceOptions.getById(payload.index);
		if (option == null) {
			LOGGER.warn("Ignoring unknown interface option index={} player={} id={} amount={}",
				payload.index, player.getUsername(), payload.id, payload.amount);
			return;
		}

		switch (option) {
			case SWAP_CERT:
				if (!player.getConfig().WANT_CERT_DEPOSIT) return;
				player.setAttribute("swap_cert", payload.value == 1);
				break;
			case SWAP_NOTE:
				if (!player.getConfig().WANT_BANK_NOTES) return;
				player.setAttribute("swap_note", payload.value == 1);
				break;
			case BANK_SWAP:
			case BANK_INSERT:
				if (!player.getConfig().WANT_CUSTOM_BANKS) return;
				handleBankReorder(player, payload, option == InterfaceOptions.BANK_INSERT);
				break;
			case INVENTORY_INSERT: // Historical wire option 4 swaps two items.
			case INVENTORY_SWAP:   // Wire option 5 shifts the intervening items.
				Inventory inventory = player.getCarriedItems().getInventory();
				boolean insert = option == InterfaceOptions.INVENTORY_SWAP;
				boolean moved = payload.value == 1
					? player.getAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, false)
						&& inventory.reorderDisplaySlots(payload.slot, payload.to, insert, payload.inventoryItem)
					: inventory.reorder(payload.slot, payload.to, insert, payload.inventoryItem);
				if (moved) ActionSender.sendInventory(player);
				break;
			case INVENTORY_SLOT_LAYOUT:
				if (player.isUsingCustomClient() && !player.getAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, false)) {
					player.setAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, true);
					ActionSender.sendInventory(player);
				}
				break;
			case CANCEL_BATCH:
				if (!player.getConfig().BATCH_PROGRESSION) return;
				player.interruptPlugins();
				break;
			case IRONMAN_MODE:
				if (!player.getConfig().SPAWN_IRON_MAN_NPCS) return;
				handleIronmanMode(player, payload);
				break;
				case BANK_PIN:
					if (!player.getConfig().WANT_BANK_PINS && !player.getConfig().TOLERATE_BANK_PINS) return;
					handleBankPinEntry(player, payload);
					break;
				case BANK_ITEM_PIN:
					if (!player.getConfig().WANT_CUSTOM_BANKS
						|| !player.getClientLimitations().supportsBankItemPinning) return;
					handleBankItemPin(player, payload);
					break;
			case AUCTION:
				if (!player.getConfig().SPAWN_AUCTION_NPCS) return;
				if (SemiTutorialIsland.isOnIsland(player)) {
					player.message("The auction house is unavailable on Semi-Tutorial Island.");
					return;
				}
				handleAuction(player, payload);
				break;
			case CLAN:
				if (!player.getConfig().WANT_CLANS) return;
				handleClan(player, payload);
				break;
			case PARTY:
				if (!player.getConfig().WANT_PARTIES) return;
				handleParty(player, payload);
				break;
			case POINTS:
				if (!player.getConfig().WANT_OPENPK_POINTS) return;
				handlePoints(player, payload);
				break;
			case PRODUCTION_SELECT_RECIPE:
			case PRODUCTION_QUANTITY_DOWN_ONE:
			case PRODUCTION_QUANTITY_DOWN_FIVE:
			case PRODUCTION_QUANTITY_UP_ONE:
			case PRODUCTION_QUANTITY_UP_FIVE:
				handleLegacyProductionOption(player, option);
				break;
			case PRODUCTION_START:
				handleProductionStart(player, payload);
				break;
			case PRODUCTION_CLOSE:
				handleProductionClose(player);
				break;
			case PRODUCTION_REMEMBER_TOGGLE:
				handleProductionRememberToggle(player, payload);
				break;
			case PRODUCTION_KEEP_OPEN_TOGGLE:
				handleProductionKeepOpenToggle(player, payload);
				break;
			case PRODUCTION_TABS:
				if (player.isUsingCustomClient()) {
					player.setAttribute(ProductionSession.TABS_CLIENT_ATTRIBUTE, true);
					player.setAttribute(ProductionTabs.STATION_CLIENT_ATTRIBUTE, payload.value == 1);
				}
				break;
			case ATTACK_POSES:
				if (player.isUsingCustomClient() && !player.getAttribute(CombatEffect.ATTACK_POSE_CLIENT, false)) {
					player.setAttribute(CombatEffect.ATTACK_POSE_CLIENT, true);
					player.getUpdateFlags().queueAttackPose(new CombatEffect(player, CombatEffect.ATTACK_POSES_ENABLED));
				}
				break;
			case TUTORIAL_REWARD_CLOSED:
				// Tutorial reward windows are informational.
				break;
			case QUEST_COMPLETION_PRESENTATION:
				if (QuestCompletionPresentation.enabled() && player.isUsingCustomClient()) {
					player.setAttribute(QuestCompletionPresentation.CLIENT_ATTRIBUTE, true);
				}
				break;
			case BANK_ITEM_TABS:
				if (player.isUsingCustomClient() && player.getConfig().WANT_CUSTOM_BANKS) {
					boolean needsBankRefresh = !player.getBank().supportsItemTabs() && player.accessingBank();
					player.setAttribute(Bank.ITEM_TABS_CLIENT_ATTRIBUTE, true);
					if (needsBankRefresh && player.getBank().supportsItemTabs()) ActionSender.showBank(player);
				}
				break;
			case BANK_PLACE_ITEM:
			case BANK_MOVE_CATEGORY:
			case BANK_SORT_TAB:
			case BANK_SELECT_ITEM_TAB:
			case BANK_MOVE_ITEM_TO_TAB:
			case BANK_COLLAPSE_ITEM_TAB:
			case BANK_SWAP_ITEM_TABS:
				handleBankItemTab(player, option, payload);
				break;
			case BANK_FILTER_TABS:
				if (player.isUsingCustomClient() && player.getConfig().WANT_CUSTOM_BANKS) {
					player.setAttribute(BankFilterTabs.CLIENT_ATTRIBUTE, true);
				}
				break;
			case BANK_SAVE_FILTER_TAB:
				if (player.getAttribute(BankFilterTabs.CLIENT_ATTRIBUTE, false)) {
					BankFilterTabs.save(player.getCache(), payload.slot, payload.name);
				}
				break;
			case SHOP_TABS:
				if (player.isUsingCustomClient()) player.setAttribute(ProductionTabs.SHOP_CLIENT_ATTRIBUTE, true);
				break;
			case SHOP_SELECT_TAB:
				ProductionSession tabSession = player.getAttribute("production_session", null);
				if (tabSession != null && tabSession.getProductionTabs() != null && !player.isBusy() && !player.inCombat()) {
					tabSession.getProductionTabs().open(player, payload.value);
				}
				break;
			case PRODUCTION_BACK:
				handleProductionBack(player);
				break;
			case AUTO_CAST_SPELL:
				handleAutoCastSpell(player, payload);
				break;
			case CAST_SUMMON:
				Summoning.castSummon(player, payload.id);
				break;
			case CAST_CLERIC_SPELL:
				handleClericSpellCastRequest(player, payload);
				break;
		}
	}

	/** C06 request validation followed by C07's server-authoritative cast boundary. */
	private void handleClericSpellCastRequest(Player player, OptionsStruct payload) {
		if (!com.openrsc.server.net.rsc.ClericBlessingContract.supports(player.getClientVersion()) || !player.getConfig().WANT_MYWORLD) {
			return;
		}

		final ClericSpellDefinition definition;
		try {
			definition = ClericSpellCatalog.fromCode(payload.id);
		} catch (IllegalArgumentException e) {
			LOGGER.warn("Ignoring unknown Cleric spell code={} player={}",
				payload.id, player.getUsername());
			player.setSuspiciousPlayer(true, "invalid Cleric spell identity");
			return;
		}

		if (!ClericSupportCasting.canUseInCombatContext(player)) {
			player.message("Cleric spells cannot be cast during a duel");
			return;
		}
		if (player.getSkills().getMaxStat(Skill.PRAYER.id()) < definition.getWorshipLevel()) {
			player.message("You need Worship level " + definition.getWorshipLevel()
				+ " to cast " + definition.getDisplayName());
			return;
		}

		final ClericSupportCasting.CastResult result =
			ClericSupportCasting.cast(player, definition);
		switch (result.getOutcome()) {
			case SUCCESS:
				player.message("You cast " + definition.getDisplayName() + " on "
					+ result.getAffectedRecipientCount() + (definition.isHostile() ? " enemy" : " party member")
                    + (result.getAffectedRecipientCount() == 1 ? "" : "s"));
				break;
			case NO_USEFUL_RECIPIENT:
				player.message("There are no eligible " + (definition.isHostile()?"enemies":"party members") + " for "
					+ definition.getDisplayName());
				break;
            case TELEPORT_RESTRICTED:
                player.message("You cannot cast " + definition.getDisplayName()
                    + " from a teleport-restricted area or while carrying Ana.");
                player.message("Teleport spells are blocked at Wilderness level 20 and above.");
                break;
			case INSUFFICIENT_SIGILS:
				player.message("You do not have the blessed sigils required to cast "
					+ definition.getDisplayName());
				break;
			case NOT_IMPLEMENTED:
				player.message(definition.getDisplayName()
					+ " is not active until its Cleric support effect is implemented");
				break;
			default:
				throw new IllegalStateException("Unsupported Cleric cast outcome");
		}
	}

	private void handleAutoCastSpell(Player player, OptionsStruct payload) {
		if (payload.id < 0) {
			player.resetMagicCombat();
			player.setAutoCastSpell(null);
			return;
		}
		Spells spellEnum = Constants.spellToEnum(payload.id);
		if (!SpellHandler.isAutoCastableSpell(player, spellEnum, true)) {
			player.resetMagicCombat();
			player.setAutoCastSpell(null);
			return;
		}
		player.setAutoCastSpell(spellEnum);
	}

	private void handleProductionStart(Player player, OptionsStruct payload) {
		ProductionSession session = player.getAttribute("production_session", null);
		LOGGER.info("PRODUCTION_START player={} itemId={} amount={} hasSession={} hasStarter={}",
			player.getUsername(),
			payload.id,
			payload.amount,
			session != null,
			player.getAttribute("production_starter", null) != null);
		if (session == null) {
			player.message("That production option is no longer available");
			return;
		}
		if (player.isBusy()) {
			player.message("Finish your current production first");
			return;
		}
		ProductionStarter starter = player.getAttribute("production_starter", null);
		if (starter == null) {
			player.message("That production option is no longer available");
			return;
		}
		if (payload.amount < 1) {
			player.setSuspiciousPlayer(true, "production start quantity < 1");
			player.message("Choose at least one item to make");
			return;
		}
		if (session.getRecipeByItemId(payload.id) == null) {
			player.setSuspiciousPlayer(true,
				"production start recipe not present in session: " + payload.id);
			player.message("That production option is no longer available");
			clearProductionState(player, session);
			return;
		}

		scheduleProductionStart(player, session, starter, payload.id, payload.amount);
	}

	private void scheduleProductionStart(
		final Player player,
		final ProductionSession session,
		final ProductionStarter starter,
		final int itemId,
		final int quantity
	) {
		final PluginTask task = new PluginTask(player.getWorld(), player, "production", new Object[0]) {
			@Override
			public int action() {
				ProductionSession activeSession = player.getAttribute("production_session", null);
				ProductionStarter activeStarter = player.getAttribute("production_starter", null);
				if (activeSession != session || activeStarter != starter) {
					return 1;
				}

				ProductionMemory.beginStart(player, session, itemId);
				if (player.getAttribute(ProductionSession.TABS_CLIENT_ATTRIBUTE, false) && (session.isType(ProductionSession.TYPE_CRAFTING)
						|| session.isType(ProductionSession.TYPE_SMITHING) || session.isType(ProductionSession.TYPE_SMELTING))) {
					getScriptContext().setProductionProgressItem(itemId);
				}
				boolean started;
				try {
					started = starter.start(player, session, itemId, quantity);
				} catch (PluginInterruptedException e) {
					ProductionMemory.finishStart(player, session, itemId, false);
					return 1;
				} catch (RuntimeException e) {
					ProductionMemory.finishStart(player, session, itemId, false);
					LOGGER.error("Production start failed player={} itemId={} amount={} sessionType={}",
						player.getUsername(), itemId, quantity, session.getType(), e);
					player.message("Unable to start production");
					clearProductionState(player, session);
					return 0;
				}

				ProductionMemory.finishStart(player, session, itemId, started);

				ProductionSession currentSession = player.getAttribute("production_session", null);
				if (currentSession != session) {
					return 1;
				}

				if (started && isPointShop(session)
					&& (session.getProductionTabs() != null || ProductionMemory.isKeepOpenEnabled(player))) {
					ActionSender.showProductionInterface(player, session);
				} else if (started && !ProductionMemory.isKeepOpenEnabled(player)) {
					clearProductionState(player, session);
				} else if (!started) {
					player.message("Unable to start production");
				}
				return started ? 1 : 0;
			}
		};

		PluginTickEvent event = new PluginTickEvent(player.getWorld(), player, PRODUCTION_PLUGIN_NAME, null, task);
		if (!player.getWorld().getServer().getGameEventHandler().add(event)) {
			player.message("Production is already starting");
		}
	}

	private boolean isPointShop(ProductionSession session) {
		return session.isType(ProductionSession.TYPE_RANGERS_REDEMPTION)
			|| session.isType(ProductionSession.TYPE_MONSTER_SLAYER_REDEMPTION);
	}

	private void handleProductionClose(Player player) {
		ProductionSession session = player.getAttribute("production_session", null);
		if (session == null) {
			return;
		}
		clearProductionState(player, session);
	}

	private void handleProductionRememberToggle(Player player, OptionsStruct payload) {
		ProductionSession session = player.getAttribute("production_session", null);
		if (!ProductionMemory.isRememberable(session)) {
			return;
		}
		if (payload.value != 0 && payload.value != 1) {
			player.setSuspiciousPlayer(true, "invalid production remember preference");
			return;
		}
		ProductionMemory.setEnabled(player, payload.value == 1);
	}

	private void handleProductionKeepOpenToggle(Player player, OptionsStruct payload) {
		ProductionSession session = player.getAttribute("production_session", null);
		if (!ProductionMemory.isRememberable(session)) {
			return;
		}
		if (payload.value != 0 && payload.value != 1) {
			player.setSuspiciousPlayer(true, "invalid production keep-open preference");
			return;
		}
		ProductionMemory.setKeepOpenEnabled(player, payload.value == 1);
	}

	private void handleProductionBack(Player player) {
		ProductionSession parent = ProductionMemory.back(player);
		if (parent != null) {
			ActionSender.showProductionInterface(player, parent);
		}
	}

	private void handleLegacyProductionOption(Player player, InterfaceOptions option) {
		ProductionSession session = player.getAttribute("production_session", null);
		if (session == null) {
			return;
		}
		LOGGER.debug("Ignoring legacy production option player={} option={}", player.getUsername(), option.name());
	}

	private void clearProductionState(Player player, ProductionSession session) {
		player.removeAttribute("production_session");
		player.removeAttribute("production_starter");
		player.removeAttribute("production_context_item_uid");
		ProductionMemory.clearNavigation(player);
		ActionSender.hideProductionInterface(player, session.getType());
	}

	private void handleBankItemTab(Player player, InterfaceOptions option, OptionsStruct payload) {
		Bank bank = player.getBank();
		if (!bank.supportsItemTabs() || !player.accessingBank() || BankHandler.bankInteractionBlocked(player)) return;
		boolean changed;
		switch (option) {
			case BANK_PLACE_ITEM:
				changed = bank.placeInGap(payload.slot, payload.id, payload.to, payload.bankCell);
				break;
			case BANK_SELECT_ITEM_TAB:
				changed = bank.selectItemTab(payload.to);
				break;
			case BANK_SORT_TAB:
				changed = bank.sortTab(payload.slot, payload.to);
				break;
			case BANK_MOVE_CATEGORY:
				changed = bank.moveCategory(payload.slot, payload.to, payload.id, payload.bankSelection);
				break;
			case BANK_MOVE_ITEM_TO_TAB:
				changed = bank.moveItemToTab(payload.slot, payload.id, payload.to);
				break;
			case BANK_COLLAPSE_ITEM_TAB:
				changed = bank.collapseItemTab(payload.to);
				break;
			case BANK_SWAP_ITEM_TABS:
				changed = bank.swapItemTabs(payload.slot, payload.to);
				break;
			default:
				return;
		}
		if (changed) ActionSender.showBank(player);
	}

	private void handleBankReorder(Player player, OptionsStruct payload, boolean insert) {
		if (!player.accessingBank() || BankHandler.bankInteractionBlocked(player)) return;
		if (player.getBank().reorder(payload.slot, payload.to, insert, payload.bankItem)) {
			ActionSender.showBank(player);
		}
	}

	private void handleBankItemPin(Player player, OptionsStruct payload) {
		if (!player.accessingBank()) {
			return;
		}
		final boolean changed;
		if (payload.value == 1) {
			changed = player.getBank().pinDisplaySlot(payload.slot, payload.id);
		} else if (payload.value == 0) {
			changed = player.getBank().unpinDisplaySlot(payload.slot, payload.id);
		} else {
			return;
		}
		if (changed) {
			ActionSender.showBank(player);
		}
	}

	private void handleIronmanMode(final Player player, final OptionsStruct payload) {
		final int value = payload.value;

		if (value == 0) { // Change mode/status
			final int mode = payload.value2;

			if (mode < 0 || mode > 3) {
				player.setSuspiciousPlayer(true, "trying to set invalid ironman mode: " + mode);
				return;
			}

			final int currentMode = player.getIronMan();

			if (mode == currentMode) return;

			if (player.getLocation().onTutorialIsland()) {
				player.setIronMan(mode);
				ActionSender.sendIronManMode(player);
				return;
			}

			switch (mode) {
				case 0: // None
				case 1: // Regular
					if (mode == 1 && currentMode <= IronmanMode.None.id() || currentMode > IronmanMode.Transfer.id()) {
						player.message("You cannot become an Ironman after leaving Tutorial Island.");
						return;
					}

					if (player.getIronManRestriction() != 0) {
						player.message("Your Ironman status is permanent and cannot be changed.");
						return;
					}

					Npc ironManNpc = null;

					for (final Npc npc : player.getViewArea().getNpcsInView()) {
						final int id = npc.getID();
						if (id < NpcId.IRONMAN.id() || id > NpcId.HARDCORE_IRONMAN.id() || npc.isBusy()) continue;
						ironManNpc = npc;
						break;
					}

					ActionSender.sendHideIronManInterface(player);

					if (ironManNpc == null) {
						player.message("The Iron Men are currently busy. Please try again.");
						return;
					}

					player.setAttribute("ironman_delete", true);
					player.setAttribute("ironman_mode_new", mode);

					ironManNpc.initializeTalkScript(player);
					break;
				case 2: // Ultimate
					player.message("You cannot become an Ultimate Ironman after leaving Tutorial Island.");
					break;
				case 3: // Hardcore
					player.message("You cannot become a Hardcore Ironman after leaving Tutorial Island.");
					break;
			}
		} else if (value == 1) { // Change deactivation setting
			final int setting = payload.value2;

			if (setting < 0 || setting > 1) {
				player.setSuspiciousPlayer(true, "trying to set invalid ironman deactivation setting: " + setting);
				return;
			}

			if (!player.getLocation().onTutorialIsland()) {
				player.message("You cannot change this setting after leaving Tutorial Island.");
				return;
			}

			if (player.getIronMan() == IronmanMode.None.id()) {
				player.message("Select an Ironman mode before changing this setting.");
				return;
			}

			if (setting == 0) { // bank pin
				if (player.getCache().hasKey("bank_pin")) {
					player.setIronManRestriction(0);
					ActionSender.sendIronManMode(player);
					return;
				}

				Npc ironManNpc = null;

				for (final Npc npc : player.getViewArea().getNpcsInView()) {
					final int id = npc.getID();
					if (id < NpcId.IRONMAN.id() || id > NpcId.HARDCORE_IRONMAN.id() || npc.isBusy()) continue;
					ironManNpc = npc;
					break;
				}

				ActionSender.sendHideIronManInterface(player);

				if (ironManNpc == null) {
					player.message("The Iron Men are currently busy. Please try again.");
					return;
				}

				player.setAttribute("ironman_pin", true);
				ironManNpc.initializeTalkScript(player);
			} else { // permanent
				player.setIronManRestriction(1);
				ActionSender.sendIronManMode(player);
			}
		}
	}

	private void handleBankPinEntry(Player player, OptionsStruct payload) {
		int action = payload.value;
		if (action == 0) {
			String bankpin = payload.pin;
			if (bankpin.length() != 4) {
				return;
			}
			player.setAttribute("bank_pin_entered", bankpin);
		} else if (action == 1) {
			player.setAttribute("bank_pin_entered", "cancel");
		}
	}

	private void handleAuction(Player player, OptionsStruct payload) {
		if (player.isIronMan(IronmanMode.Ironman.id()) || player.isIronMan(IronmanMode.Ultimate.id())
			|| player.isIronMan(IronmanMode.Hardcore.id()) || player.isIronMan(IronmanMode.Transfer.id())) {
			AuctionFeedback.warning(player, "As an Ironman, you cannot use the Auction House.");
			return;
		}
		if (player.getWorld().getServer().getTimeUntilShutdown() > 0) {
			AuctionFeedback.warning(player, "The Auction House is closed until the server restarts.");
			return;
		}
		/* Set true when auctioneer opens AH window for the player */
		if (!player.getAttribute("auctionhouse", false)) {
			return;
		}

		if (player.getTotalLevel() < 100) {
			AuctionFeedback.warning(player, "You need a total skill level of 100 to use the Auction House.");
			return;
		}

		int type = payload.value;
		final AuctionOptions auctionOption = AuctionOptions.getById(type);
		switch (auctionOption) {
			case BUY:
				auctionBuyItem(player, payload);
				break;

			case CREATE:
				auctionCreate(player, payload);
				break;
			case ABORT:
				auctionCancel(player, payload);
				break;
			case REFRESH:
				auctionRefresh(player);
				break;
			case CLOSE:
				// Close Auction House
				player.setAttribute("auctionhouse", false);
				break;
			case DELETE:
				auctionModeratorDelete(player, payload);
				break;
		}

		player.setLastExchangeTime();
	}

	private void auctionBuyItem(Player player, OptionsStruct payload) {
		int auctionBuyID = payload.id;
		int amountBuy = payload.amount;
		if (System.currentTimeMillis() - player.getLastExchangeTime() < 3000) {
			AuctionFeedback.warning(player, "Wait 3 seconds between auction actions.");
			return;
		}

		player.getWorld().getMarket().addBuyAuctionItemTask(player, auctionBuyID, amountBuy);
	}

	private void auctionCreate(Player player, OptionsStruct payload) {
		int catalogID = payload.id;
		int amount = payload.amount;
		int price = payload.price;
		if (System.currentTimeMillis() - player.getLastExchangeTime() < 3000) {
			AuctionFeedback.warning(player, "Wait 3 seconds between auction actions.");
			return;
		}
		if (com.openrsc.server.database.ItemChargeStorage.ENABLED) {
			int cap = com.openrsc.server.model.container.ItemCharges.capacityFor(catalogID);
			if (cap > 0 && (payload.listingBalance == null || (payload.listingBalance != 0 && payload.listingBalance != cap))) {
				AuctionFeedback.warning(player, "Choose fully charged or empty jewelry to list.");
				return;
			}
		}
		player.getWorld().getMarket().addNewAuctionItemTask(player, catalogID, amount, price, payload.listingBalance);
	}

	private void auctionCancel(Player player, OptionsStruct payload) {
		int auctionID = payload.id;
		if (System.currentTimeMillis() - player.getLastExchangeTime() < 3000) {
			AuctionFeedback.warning(player, "Wait 3 seconds between auction actions.");
			return;
		}
		player.getWorld().getMarket().addCancelAuctionItemTask(player, auctionID);
	}

	private void auctionRefresh(Player player) {
		if (System.currentTimeMillis() - player.getAttribute("ah_refresh", (System.currentTimeMillis() - 5000)) < 5000) {
			AuctionFeedback.warning(player, "Wait 5 seconds between listing refreshes.");
			return;
		}

		player.setAttribute("ah_refresh", System.currentTimeMillis());

		AuctionFeedback.status(player, "Listings refreshed.");
		ActionSender.sendOpenAuctionHouse(player);
	}

	private void auctionModeratorDelete(Player player, OptionsStruct payload) {
		int auctionID = payload.id;
		player.getWorld().getMarket().addModeratorDeleteItemTask(player, auctionID);
	}

	private void handleClan(Player player, OptionsStruct payload) {
		int actionType = payload.value;
		final ClanOptions clanOption = ClanOptions.getById(actionType);
		switch (clanOption) {
			case CREATE:
				String clanName = payload.name;
				String clanTag = payload.tag;
				if (clanName.length() < 2) {
					ActionSender.sendBox(player, "Clan name must be at least 2 characters in length", false);
					return;
				} else if (clanName.length() > 16) {
					ActionSender.sendBox(player, "Clan name length cannot exceed 16 characters in length", false);
					return;
				} else if (clanTag.length() < 2) {
					ActionSender.sendBox(player, "Clan tag need to be minimum 2 characters", false);
					return;
				} else if (clanTag.length() > 5) {
					ActionSender.sendBox(player, "Clan tag maximum length is 5 characters", false);
					return;
				} else if (!clanName.matches("^[\\p{IsAlphabetic}\\p{IsDigit}\\p{Space}]+$") || !clanTag.matches("^[\\p{IsAlphabetic}\\p{IsDigit}\\p{Space}]+$")) {
					ActionSender.sendBox(player, "Clan name and Clan tag can only contain regular letters and numbers", false);
					return;
				}
				for (String s : badWords) { // check every word
					if (clanName.contains(s) || clanTag.contains(s)) {
						ActionSender.sendBox(player, "Bad clan name or clan tag, try with something else", false);
						return;
					}
				}
				if (player.getClan() != null) {
					ActionSender.sendBox(player, "You are already in a clan", false);
					return;
				}

				if (player.getWorld().getClanManager().getClan(clanName) == null && player.getWorld().getClanManager().getClan(clanTag) == null) {
					Clan clan = new Clan(player.getWorld());
					clan.setClanName(clanName);
					clan.setClanTag(clanTag);

					ClanPlayer clanMember = clan.addPlayer(player);
					clanMember.setRank(ClanRank.LEADER);
					clan.setLeader(clanMember);

					player.getWorld().getClanManager().createClan(clan);
					player.message("You have created clan: " + clanName);
				} else {
					ActionSender.sendBox(player, "There is already a clan with this Clan Name or Clan Tag", false);
				}

				break;
			case LEAVE:
				if (player.getClan() != null) {
					player.getClan().removePlayer(player.getUsername());
				}
				break;
			case INVITE_PLAYER:
				String playerInvited = payload.player;
				Player invited = player.getWorld().getPlayer(DataConversions.usernameToHash(playerInvited));
						/*if (!player.getClan().isAllowed(1, player)) {
							player.message("You are not allowed to invite into clan.");
							return;
						}*/
				if (invited != null) {
					ClanInvite.createClanInvite(player, invited);
				} else {
					ActionSender.sendBox(player, "Player is not online or could not be found!", false);
				}
				break;
			case ACCEPT_INVITE:
				if (player.getActiveClanInvite() != null) {
					player.getActiveClanInvite().accept();
				}
				break;
			case DECLINE_INVITE:
				if (player.getActiveClanInvite() != null) {
					player.getActiveClanInvite().decline();
				}
				break;
			case KICK_PLAYER:
				if (player.getClan() != null) {
					String playerToKick = payload.player;
					if (!player.getClan().isAllowed(0, player)) {
						player.message("You are not allowed to kick.");
						return;
					}
					if (player.getClan().getLeader().getUsername().equals(playerToKick)) {
						player.message("You can't kick the leader.");
						return;
					}
					player.getClan().removePlayer(playerToKick);
				}
				break;
			case RANK_PLAYER:
				if (player.getClan() != null) {
					String playerRank = payload.player;
					int rank = payload.value2;
					if (rank >= 3) {
						rank = 0;
					}
					if (!player.getClan().getLeader().getUsername().equals(player.getUsername().replaceAll("_", " "))) {
						player.message("You are not the leader of this clan");
						return;
					}
					if (player.getClan().getLeader().getUsername().equals(playerRank)) {
						player.message("You are already the leader of the clan");
						return;
					}
					player.getClan().updateRankPlayer(player, playerRank, rank);
				}
				break;
			case CLAN_SETTINGS:
				if (player.getClan() != null) {
					int settingPreference = payload.value2;
					if (settingPreference > 3) {
						return;
					}
					int state = payload.value3;
					if (state >= 3) {
						state = 0;
					}
					if (!player.getClan().getLeader().getUsername().equals(player.getUsername())) {
						player.message("You are not the leader of this clan");
						return;
					}
					if (settingPreference == 0) {
						if (player.getClan().getKickSetting() == state) {
							return;
						}
						player.getClan().setKickSetting(state);
					} else if (settingPreference == 1) {
						if (player.getClan().getInviteSetting() == state) {
							return;
						}
						player.getClan().setInviteSetting(state);
					} else if (settingPreference == 2) {
						if (player.getClan().getAllowSearchJoin() == state) {
							return;
						}
						player.getClan().setAllowSearchJoin(state);
					}
					player.message("[CLAN]: You have updated clan settings");
					player.getClan().updateClanSettings();

				}
				break;
			case SEND_CLAN_INFO:
				ActionSender.sendClans(player);
				break;
		}
	}

	private void handleParty(Player player, OptionsStruct payload) {
		int actionType2 = payload.value;
		final PartyOptions partyOption = PartyOptions.getById(actionType2);
		switch (partyOption) {
			case INIT: // CREATE PARTY
				if (player.getParty() != null) {
					ActionSender.sendBox(player, "Leave your current party before joining another", false);
					return;
				}
				if (player.isIronMan(IronmanMode.Ironman.id()) || player.isIronMan(IronmanMode.Ultimate.id())
					|| player.isIronMan(IronmanMode.Hardcore.id()) || player.isIronMan(IronmanMode.Transfer.id())) {
					player.message("You are an Ironman. You stand alone.");
					return;
				}

				Party party = new Party(player.getWorld());
				//party.setPartyName(partyName);
				//party.setPartyTag(partyTag);

				PartyPlayer partyMember = party.addPlayer(player);
				partyMember.setRank(PartyRank.LEADER);
				party.setLeader(partyMember);

				player.getWorld().getPartyManager().createParty(party);
				player.message("You have created a party: ");

				break;
			case LEAVE:
				if (player.getParty() != null) {
					player.getParty().removePlayer(player.getUsername());
				}
				break;
			case CREATE_OR_INVITE:
				Player invited = player.getWorld().getPlayer(payload.id);
				if (player.isIronMan(IronmanMode.Ironman.id()) || player.isIronMan(IronmanMode.Ultimate.id())
					|| player.isIronMan(IronmanMode.Hardcore.id()) || player.isIronMan(IronmanMode.Transfer.id())) {
					player.message("You are an Ironman. You stand alone.");
					return;
				}
				if (player.getParty() == null) {
					String partyName = payload.name;
					String partyTag = payload.tag;
					Party party1 = new Party(player.getWorld());
					party1.setPartyName(partyName);
					party1.setPartyTag(partyTag);

					PartyPlayer partyMember1 = party1.addPlayer(player);
					partyMember1.setRank(PartyRank.LEADER);
					party1.setLeader(partyMember1);

					player.getWorld().getPartyManager().createParty(party1);
					player.message("You have created a party: ");
				}
				if (player.getParty().getInviteSetting() == 1 && !player.getParty().getLeader().getUsername().equalsIgnoreCase(player.getUsername())) {
					player.message("Only the party owner can invite players to this party");
					return;
				}
				if (player.getParty().getInviteSetting() == 2 && !player.getParty().getPlayer(player.getUsername()).getRank().equals(PartyRank.GENERAL) && !player.getParty().getPlayer(player.getUsername()).getRank().equals(PartyRank.LEADER)) {
					player.message("Only the party owner can invite players to this party");
					return;
				}
				if (invited != null) {
					PartyInvite.createPartyInvite(player, invited);
				} else {
					ActionSender.sendBox(player, "Player is not online or could not be found!", false);
					return;
				}
				break;
			case ACCEPT_INVITE:
				if (player.getActivePartyInvite() != null) {
					player.getActivePartyInvite().accept();
				}
				break;
			case DECLINE_INVITE:
				if (player.getActivePartyInvite() != null) {
					player.getActivePartyInvite().decline();
				}
				break;
			case KICK_PLAYER:
				if (player.getParty() != null) {
					String playerToKick = payload.player;
					if (!player.getParty().isAllowed(0, player)) {
						player.message("You are not allowed to kick from this party.");
						return;
					}
					if (player.getParty().getLeader().getUsername().equals(playerToKick)) {
						player.message("You can't kick the leader of the party.");
						return;
					}
					player.getParty().removePlayer(playerToKick);
				}
				break;
			case RANK_PLAYER:
				if (player.getParty() != null) {
					String playerRank = payload.player;
					int rank = payload.value2;
					if (rank >= 3) {
						rank = 0;
					}
					if (!player.getParty().getLeader().getUsername().equals(player.getUsername().replaceAll("_", " "))) {
						player.message("You are not the leader of this party");
						return;
					}
					if (player.getParty().getLeader().getUsername().equals(playerRank)) {
						player.message("You are already the leader of the party");
						return;
					}
					player.getParty().updateRankPlayer(player, playerRank, rank);
				}
				break;
			case PARTY_SETTINGS:
				if (player.getParty() != null) {
					int settingPreference = payload.value2;
					if (settingPreference > 3) {
						return;
					}
					int state = payload.value3;
					if (state >= 3) {
						state = 0;
					}
					if (!player.getParty().getLeader().getUsername().equals(player.getUsername())) {
						player.message("You are not the leader of this party");
						return;
					}
					if (settingPreference == 0) {
						if (player.getParty().getKickSetting() == state) {
							return;
						}
						player.getParty().setKickSetting(state);
					} else if (settingPreference == 1) {
						if (player.getParty().getInviteSetting() == state) {
							return;
						}
						player.getParty().setInviteSetting(state);
					} else if (settingPreference == 2) {
						if (player.getParty().getAllowSearchJoin() == state) {
							return;
						}
						player.getParty().setAllowSearchJoin(state);
					}
					player.message("[PARTY]: You have updated party settings");
					player.getParty().updatePartySettings();

				}
				break;
			case SEND_PARTY_INFO:
				ActionSender.sendParties(player);
				break;
			case INVITE_PLAYER_OR_MAKE:
				String playerInvited2 = payload.player;
				Player invited2 = player.getWorld().getPlayer(DataConversions.usernameToHash(playerInvited2));

				if(player.getParty() != null){
					if (player.getParty().getInviteSetting() == 1 && !player.getParty().getLeader().getUsername().equalsIgnoreCase(player.getUsername())) {
						player.message("Only the party owner can invite players to this party");
						return;
					}
					if (player.getParty().getInviteSetting() == 2 && !player.getParty().getPlayer(player.getUsername()).getRank().equals(PartyRank.GENERAL) && !player.getParty().getPlayer(player.getUsername()).getRank().equals(PartyRank.LEADER)) {
						player.message("Only the party owner can invite players to this party");
						return;
					}
				}
				if (player.isIronMan(IronmanMode.Ironman.id()) || player.isIronMan(IronmanMode.Ultimate.id())
					|| player.isIronMan(IronmanMode.Hardcore.id()) || player.isIronMan(IronmanMode.Transfer.id())) {
					player.message("You are an Ironman. You stand alone.");
					return;
				}
				if (player.getParty() == null) {
					if (invited2 == null) {
						ActionSender.sendBox(player,
							"@lre@Party: %"
								+ " %"
								+ "This player is not online or does not exist %"
							, true);
						return;
					}
					if (invited2.equals(player)) {
						ActionSender.sendBox(player,
							"@lre@Party: %"
								+ " %"
								+ "You cannot invite yourself %"
							, true);
						return;
					}
					if (invited2.getParty() != null) {
						if (player.getParty() == invited2.getParty()) {
							player.message(invited2.getUsername() + " is already in your party");
							return;
						} else {
							invited2.message("@yel@" + player.getUsername() + "@whi@ tried to send you a party invite, but you are already in a party");
							ActionSender.sendBox(player,
								"@lre@Party: %"
									+ " %"
									+ invited2.getUsername() + " is already in a party %"
								, true);
							return;
						}
					} else {
						String partyName = payload.name;
						String partyTag = payload.tag;
						Party party1 = new Party(player.getWorld());
						party1.setPartyName(partyName);
						party1.setPartyTag(partyTag);

						PartyPlayer partyMember1 = party1.addPlayer(player);
						partyMember1.setRank(PartyRank.LEADER);
						party1.setLeader(partyMember1);

						player.getWorld().getPartyManager().createParty(party1);
						player.message("You have created a party: ");
					}
				} else {
					if (invited2 == null) {
						ActionSender.sendBox(player,
							"@lre@Party: %"
								+ " %"
								+ "This player is not online or does not exist %"
							, true);
						return;
					}
				}
				if (invited2 != null) {
					PartyInvite.createPartyInvite(player, invited2);
				} else {
					ActionSender.sendBox(player, "Player is not online or could not be found!", false);
					return;
				}
				break;
		}
	}

	private void handlePoints(Player player, OptionsStruct payload) {
		int option = payload.value;
		if (payload.amount < 0) {
			player.message("Please enter a positive number.");
			return;
		}

		switch (PointsOptions.getById(option)) {
			case REDUCE_DEFENSE:
				int amount1 = payload.amount;
				int amountx1 = amount1 * 4;
				if (!checkReduceLevelReqs(player, amountx1, Skill.DEFENSE.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.DEFENSE.id(), amountx1);
				player.getSkills().reduceExperience(Skill.HITS.id(), amountx1 / 3);
				if (player.getSkills().getMaxStat(Skill.HITS.id()) < 10) {
					player.getSkills().setSkill(Skill.HITS.id(), 10, 4616);
				}
				if (player.getSkills().getExperience(Skill.HITS.id()) < 1154) {
					player.getSkills().setExperience(Skill.HITS.id(), 1154);
				}
				player.addOpenPkPoints(amount1);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case INCREASE_DEFENSE:
				int amount = payload.amount;
				int amountx = amount * 4;
				if (!checkIncreaseLevelReqs(player, amountx, Skill.DEFENSE.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.DEFENSE.id(), amountx);
				player.getSkills().addExperience(Skill.HITS.id(), amountx / 3);
				player.subtractOpenPkPoints(amount);
				ActionSender.sendPoints(player);
				break;

			case INCREASE_ATTACK:
				int amount0 = payload.amount;
				int amountx0 = amount0 * 4;
				if (!checkIncreaseLevelReqs(player, amountx0, Skill.ATTACK.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.ATTACK.id(), amountx0);
				player.getSkills().addExperience(Skill.HITS.id(), amountx0 / 3);
				player.subtractOpenPkPoints(amount0);
				ActionSender.sendPoints(player);
				break;

			case INCREASE_STRENGTH:
				int amount2 = payload.amount;
				int amountx2 = amount2 * 4;
				if (!checkIncreaseLevelReqs(player, amountx2, Skill.STRENGTH.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.STRENGTH.id(), amountx2);
				player.getSkills().addExperience(Skill.HITS.id(), amountx2 / 3);
				player.subtractOpenPkPoints(amount2);
				ActionSender.sendPoints(player);
				break;

			case INCREASE_RANGED:
				int amount3 = payload.amount;
				int amountx3 = amount3 * 4;
				if (!checkIncreaseLevelReqs(player, amountx3, Skill.RANGED.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.RANGED.id(), amountx3);
				player.subtractOpenPkPoints(amount3);
				ActionSender.sendPoints(player);
				break;

			case INCREASE_PRAYER:
				int amount4 = payload.amount;
				int amountx4 = amount4 * 4;
				if (!checkIncreaseLevelReqs(player, amountx4, Skill.PRAYER.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.PRAYER.id(), amountx4);
				int maxPrayInc = player.getSkills().getMaxStat(Skill.PRAYER.id());
				int curPrayInc = player.getSkills().getLevel(Skill.PRAYER.id());
				if (maxPrayInc < 1) {
					player.getSkills().setSkill(Skill.PRAYER.id(), 1, 0);
					maxPrayInc = 1;
				}
				if (curPrayInc > maxPrayInc) {
					player.getSkills().setLevel(Skill.PRAYER.id(), maxPrayInc);
				} else if (curPrayInc < 0) {
					player.getSkills().setLevel(Skill.PRAYER.id(), 0);
				}
				player.subtractOpenPkPoints(amount4);
				ActionSender.sendPoints(player);
				break;

			case INCREASE_MAGIC:
				int amount5 = payload.amount;
				int amountx5 = amount5 * 4;
				if (!checkIncreaseLevelReqs(player, amountx5, Skill.MAGIC.id())) {
					return;
				}
				player.getSkills().addExperience(Skill.MAGIC.id(), amountx5);
				player.subtractOpenPkPoints(amount5);
				ActionSender.sendPoints(player);
				break;

			case REDUCE_ATTACK:
				int amount00 = payload.amount;
				int amountx00 = amount00 * 4;
				if (!checkReduceLevelReqs(player, amountx00, Skill.ATTACK.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.ATTACK.id(), amountx00);
				player.getSkills().reduceExperience(Skill.HITS.id(), amountx00 / 3);
				if (player.getSkills().getMaxStat(Skill.HITS.id()) < 10) {
					player.getSkills().setSkill(Skill.HITS.id(), 10, 4616);
				}
				if (player.getSkills().getExperience(Skill.HITS.id()) < 1154) {
					player.getSkills().setExperience(Skill.HITS.id(), 1154);
				}
				player.addOpenPkPoints(amount00);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case REDUCE_STRENGTH:
				int amount22 = payload.amount;
				int amountx22 = amount22 * 4;
				if (!checkReduceLevelReqs(player, amountx22, Skill.STRENGTH.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.STRENGTH.id(), amountx22);
				player.getSkills().reduceExperience(Skill.HITS.id(), amountx22 / 3);
				if (player.getSkills().getMaxStat(Skill.HITS.id()) < 10) {
					player.getSkills().setSkill(Skill.HITS.id(), 10, 4616);
				}
				if (player.getSkills().getExperience(Skill.HITS.id()) < 1154) {
					player.getSkills().setExperience(Skill.HITS.id(), 1154);
				}
				player.addOpenPkPoints(amount22);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case REDUCE_RANGED:
				int amount33 = payload.amount;
				int amountx33 = amount33 * 4;
				if (!checkReduceLevelReqs(player, amountx33, Skill.RANGED.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.RANGED.id(), amountx33);
				player.addOpenPkPoints(amount33);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case REDUCE_PRAYER:
				int amount44 = payload.amount;
				int amountx44 = amount44 * 4;
				if (!checkReduceLevelReqs(player, amountx44, Skill.PRAYER.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.PRAYER.id(), amountx44);
				int maxPray = player.getSkills().getMaxStat(Skill.PRAYER.id());
				int curPray = player.getSkills().getLevel(Skill.PRAYER.id());
				if (maxPray < 1) {
					player.getSkills().setSkill(Skill.PRAYER.id(), 1, 0);
					maxPray = 1;
				}
				if (curPray > maxPray) {
					player.getSkills().setLevel(Skill.PRAYER.id(), maxPray);
				} else if (curPray < 0) {
					player.getSkills().setLevel(Skill.PRAYER.id(), 0);
				}
				player.addOpenPkPoints(amount44);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case REDUCE_MAGIC:
				int amount55 = payload.amount;
				int amountx55 = amount55 * 4;
				if (!checkReduceLevelReqs(player, amountx55, Skill.MAGIC.id())) {
					return;
				}
				player.getSkills().reduceExperience(Skill.MAGIC.id(), amountx55);
				player.addOpenPkPoints(amount55);
				ActionSender.sendPoints(player);
				player.checkEquipment();
				break;

			case POINTS_TO_GP:
				int amount28 = payload.amount;
				if (player.getDuel().isDuelActive()) {
					player.message("You cannot do that while dueling");
					return;
				}
				if (player.inCombat()) {
					player.message("You cannot do that whilst fighting");
					return;
				}
				if ((((long) amount28) * player.getConfig().OPENPK_POINTS_TO_GP_RATIO) > Integer.MAX_VALUE) {
					amount28 = Integer.MAX_VALUE / player.getConfig().OPENPK_POINTS_TO_GP_RATIO;
					player.message("You can't convert that many points at once!");
					player.message("Your converted points has been adjusted to " + amount28);
				}
				if (player.getOpenPkPoints() < ((long) amount28) * player.getConfig().OPENPK_POINTS_TO_GP_RATIO) {
					player.message("You do not have enough points!");
					return;
				}
				Item item = new Item(ItemId.COINS.id(), amount28);
				if (player.getCarriedItems().getInventory().canHold(item)) {
					player.getCarriedItems().getInventory().add(item, false);
					ActionSender.sendInventory(player);
				} else {
					player.getWorld().registerItem(
						new GroundItem(player.getWorld(), ItemId.COINS.id(), player.getX(), player.getY(), amount28, player),
						player.getConfig().GAME_TICK * 145);
					player.message("You don't have room to hold the gp. It falls to the ground!");
				}
				player.subtractOpenPkPoints(((long) amount28) * player.getConfig().OPENPK_POINTS_TO_GP_RATIO);
				ActionSender.sendPoints(player);
				break;
		}
	}

	private final boolean checkReduceLevelReqs(Player player, int points, int stat) {
		if(player.getLocation().inWilderness()){
			player.message("You cannot do that in the wilderness");
			return false;
		}
		if(player.getDuel().isDuelActive()){
			player.message("You cannot do that while dueling");
			return false;
		}
		if(player.inCombat()){
			player.message("You cannot do that whilst fighting");
			return false;
		}
		if (player.getWorld().getServer().getGameClock().currentTimeMillis()
				- player.getCombatTimer() < 10000){
			player.message("You must be out of combat for 10 seconds before changing stats");
			return false;
		}
		if(player.getSkills().getExperience(stat) < points){
			player.message("You do not have that much exp in that stat");
			return false;
		}
		if(points > Skills.originalCurveExperienceArray[player.getConfig().PLAYER_LEVEL_LIMIT - 2]) {
			player.message("You cannot decrease your exp that much");
			return false;
		}
		return true;
	}
	private final boolean checkIncreaseLevelReqs(Player player, int points, int stat) {
		if(player.getLocation().inWilderness()){
			player.message("You cannot do that in the wilderness");
			return false;
		}
		if(player.getDuel().isDuelActive()){
			player.message("You cannot do that while dueling");
			return false;
		}
		if(player.inCombat()){
			player.message("You cannot do that whilst fighting");
			return false;
		}
		if (player.getWorld().getServer().getGameClock().currentTimeMillis()
				- player.getCombatTimer() < 10000){
			player.message("You must be out of combat for 10 seconds before changing stats");
			return false;
		}
		if(player.getOpenPkPoints() < (points / 4)){
			player.message("You do not have enough points");
			return false;
		}
		if((points > Skills.originalCurveExperienceArray[player.getConfig().PLAYER_LEVEL_LIMIT - 2]) || (player.getSkills().getExperience(stat) + points > Skills.originalCurveExperienceArray[player.getConfig().PLAYER_LEVEL_LIMIT - 2])) {
			player.message("You cannot increase your exp that much");
			return false;
		}
		//Additional check for exp beyond the maximum exp for a stat, may not be necessary but nice to have.
		if(player.getSkills().getExperience(stat) >= Skills.originalCurveExperienceArray[player.getConfig().PLAYER_LEVEL_LIMIT - 2]) {
			if (player.getSkills().getExperience(stat) > Skills.originalCurveExperienceArray[player.getConfig().PLAYER_LEVEL_LIMIT - 2]) {
				LOGGER.warn("Player " + player.getUsername() + " has exp higher than the exp cap for stat " + stat + " , this shouldn't be possible...");
			}
			player.message("You have reached the maximum exp for that stat");
			return false;
		}
		return true;
	}
}
