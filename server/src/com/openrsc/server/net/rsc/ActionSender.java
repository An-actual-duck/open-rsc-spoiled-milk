package com.openrsc.server.net.rsc;

import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.content.OnlinePlayerList;
import com.openrsc.server.Server;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.clan.Clan;
import com.openrsc.server.content.clan.ClanManager;
import com.openrsc.server.content.clan.ClanPlayer;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.cleric.ClericSpellCatalog;
import com.openrsc.server.content.cleric.ClericSpellDefinition;
import com.openrsc.server.content.Devotion;
import com.openrsc.server.content.party.Party;
import com.openrsc.server.content.party.PartyManager;
import com.openrsc.server.content.party.PartyPlayer;
import com.openrsc.server.content.production.ProductionTabs;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.content.production.ProductionMemory;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.content.status.ActiveStatusInventory;
import com.openrsc.server.content.status.ClericActiveStatusCollector;
import com.openrsc.server.database.struct.HiscoreEntry;
import com.openrsc.server.database.struct.UsernameChangeType;
import com.openrsc.server.event.custom.HolidayDropEvent;
import com.openrsc.server.model.MenuOptionListener;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.Shop;
import com.openrsc.server.model.container.Bank;
import com.openrsc.server.model.container.BankFilterTabs;
import com.openrsc.server.model.container.BankPreset;
import com.openrsc.server.model.container.Equipment;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.PlayerSettings;
import com.openrsc.server.model.entity.player.PrayerCatalog;
import com.openrsc.server.model.world.WorldDayNightClock;
import com.openrsc.server.model.world.coordinate.LayeredCompatibilityPointAdapter;
import com.openrsc.server.net.Packet;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.generators.PayloadGenerator;
import com.openrsc.server.net.rsc.generators.impl.*;
import com.openrsc.server.net.rsc.struct.AbstractStruct;
import com.openrsc.server.net.rsc.struct.outgoing.*;
import com.openrsc.server.plugins.QuestInterface;
import com.openrsc.server.service.PlayerService;
import com.openrsc.server.util.EntityList;
import com.openrsc.server.util.rsc.CaptchaGenerator;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.Formulae;
import com.openrsc.server.util.rsc.MessageType;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Sends corresponding actions for use over the network layer
 * */
public class ActionSender {
	/**
	 * The asynchronous logger.
	 */
	private static final Logger LOGGER = LogManager.getLogger();
	private static final boolean LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS =
		Boolean.parseBoolean(System.getenv(
			"SPOILED_MILK_BOUNDARY_DIAGNOSTICS"));
	private static final String MYWORLD_STARTER_BANK_CACHE_KEY = "myworld_starter_bank_v1";
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_38_GENERATOR = new Payload38Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_69_GENERATOR = new Payload69Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_115_GENERATOR = new Payload115Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_140_GENERATOR = new Payload140Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_177_GENERATOR = new Payload177Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_196_GENERATOR = new Payload196Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_198_GENERATOR = new Payload198Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_199_GENERATOR = new Payload199Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_201_GENERATOR = new Payload201Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_202_GENERATOR = new Payload202Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_203_GENERATOR = new Payload203Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_235_GENERATOR = new Payload235Generator();
	private static final PayloadGenerator<OpcodeOut> PAYLOAD_CUSTOM_GENERATOR = new PayloadCustomGenerator();

	/**
	 * Get respective generator
	 * */
	public static PayloadGenerator<OpcodeOut> getGenerator(Player player) {
		PayloadGenerator<OpcodeOut> generator;
		if (player.isUsing38CompatibleClient() || player.isUsing39CompatibleClient()) {
			generator = PAYLOAD_38_GENERATOR;
		} else if (player.isUsing69CompatibleClient()) {
			generator = PAYLOAD_69_GENERATOR;
		} else if (player.isUsing233CompatibleClient()) {
			generator = PAYLOAD_235_GENERATOR;
		} else if (player.isUsing203CompatibleClient()) {
			generator = PAYLOAD_203_GENERATOR;
		} else if (player.isUsing202CompatibleClient()) {
			generator = PAYLOAD_202_GENERATOR;
		} else if (player.isUsing201CompatibleClient()) {
			generator = PAYLOAD_201_GENERATOR;
		} else if (player.isUsing199CompatibleClient()) {
			generator = PAYLOAD_199_GENERATOR;
		} else if (player.isUsing198CompatibleClient()) {
			generator = PAYLOAD_198_GENERATOR;
		} else if (player.isUsing196CompatibleClient()) {
			generator = PAYLOAD_196_GENERATOR;
		} else if (player.isUsing177CompatibleClient()) {
			generator = PAYLOAD_177_GENERATOR;
		} else if (player.isUsing140CompatibleClient()) {
			generator = PAYLOAD_140_GENERATOR;
		} else if (player.isUsing115CompatibleClient()) {
			generator = PAYLOAD_115_GENERATOR;
		} else {
			generator = PAYLOAD_CUSTOM_GENERATOR;
		}
		return generator;
	}

	/**
	 * Completes the payload with the specified Opcode
	 * and then attempts to send the generated packet.
	 * Silently fails out if the appropriate generator could not generate packet
	 * */
	public static void tryFinalizeAndSendPacket(OpcodeOut opcode, AbstractStruct<OpcodeOut> payload, Player player) {
		tryFinalizeAndSendPacketChecked(opcode, payload, player);
	}

	/**
	 * Result-bearing form for transactional protocol state which may advance
	 * only after a packet reaches the player's ordered outbound queue.
	 */
    private static boolean writeLoginPreparationOrQueue(Player player,Packet packet) {
        com.openrsc.server.login.StagedLoginSession pending=com.openrsc.server.login.StagedLoginSession.forPlayer(player);
        if(pending!=null&&!player.isLoggedIn())return pending.writePreparation(player,packet);
        player.write(packet);return true;
    }

	public static boolean tryFinalizeAndSendPacketChecked(
			OpcodeOut opcode,
			AbstractStruct<OpcodeOut> payload,
			Player player) {
		payload.setOpcode(opcode);
		try {
			Packet p = getGenerator(player).generate(payload, player);
			if (p != null) {
				if (opcode == OpcodeOut.SEND_LAYERED_TERRAIN_STAGE) {
					final List<Packet> terrainPackets;
					try {
						terrainPackets = LayeredTerrainStagePacketPager
							.pageIfRequired(
								p,
								(LayeredTerrainStageStruct) payload);
					} catch (IllegalArgumentException invalidStage) {
						LOGGER.error(
							"Refusing invalid layered terrain stage packet",
							invalidStage);
						return false;
					}
					for (Packet terrainPacket : terrainPackets) {
                        if(!writeLoginPreparationOrQueue(player,terrainPacket))return false;
					}
					if (LAYERED_TERRAIN_PROTOCOL_DIAGNOSTICS
						&& terrainPackets.size() > 1) {
						LOGGER.info(
							"LAYERED_TERRAIN_STAGE_PAGED protocol={} sequence={} "
								+ "context={} bytes={} pages={}",
							((LayeredTerrainStageStruct) payload).protocolVersion,
							((LayeredTerrainStageStruct) payload).sequence,
							((LayeredTerrainStageStruct) payload).contextSequence,
							p.getReadableBytes(),
							terrainPackets.size());
					}
				} else {
                    if(!writeLoginPreparationOrQueue(player,p))return false;
				}
				return true;
			}
		} catch (GameNetworkException gne) {
			// do nothing, the player just doesn't get the packet (possibly logged out) & script this is called from can continue
			String username, clientVersion;
			if (player != null) {
				username = player.getUsername();
				clientVersion = String.format("%d", player.getClientVersion());
			} else {
				username = "<null>";
				clientVersion = "<unknown>";
			}
			LOGGER.warn("GameNetworkException for player " + username + " with client version " + clientVersion + " on opcode " + opcode.name());
		}
		return false;
	}

	public static void sendWorldEditor(Player player, WorldEditorStruct struct) {
		tryFinalizeAndSendPacket(OpcodeOut.SEND_WORLD_EDITOR, struct, player);
	}

	public static boolean isRetroClient(Player player) {
		//return player.getClientVersion() == 38;
		return player.isUsing38CompatibleClient() || player.isUsing39CompatibleClient() || player.isUsing69CompatibleClient();
	}

	/**
	 * Returns a safe to use value for privacy setting, depending on the client (original or custom)
	 **/
	public static int getPrivacySettingValue(Player player, int setting, boolean fromAuthentic) {
		if (fromAuthentic) {
			return player.getSettings().getPrivacySetting(setting, false)
				!= PlayerSettings.BlockingMode.None.id() ? 1 : 0;
		} else {
			return player.getSettings().getPrivacySetting(setting, true);
		}
	}

	/**
	 * Hides the bank windows
	 */
	public static void hideBank(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_CLOSE, struct, player);
	}

	/**
	 * Hides a question menu
	 */
	public static void hideMenu(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPTIONS_MENU_CLOSE, struct, player);
	}

	public static void showProductionInterface(Player player, ProductionSession session) {
		showProductionInterface(player, session, -1);
	}

	public static void showProductionInterface(Player player, ProductionSession session, int defaultFurnaceTab) {
		ProductionMemory.Display display = ProductionMemory.prepareDisplay(player, session);
		if (display.isSuppressed() || (defaultFurnaceTab >= 0 && display.getSession() == session
			&& ProductionMemory.openFurnaceTab(player, session, defaultFurnaceTab))) {
			return;
		}
		ProductionInterfaceStruct struct = ProductionInterfaceStruct.open(
			display.getSession(), display.getSelectedRecipeId(), display.getUiFlags());
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRODUCTION_INTERFACE, struct, player);
	}

	public static void hideProductionInterface(Player player, int interfaceId) {
		ProductionInterfaceStruct struct = ProductionInterfaceStruct.hide(interfaceId);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRODUCTION_INTERFACE, struct, player);
	}

	/**
	 * Hides the shop window
	 */
	public static void hideShop(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SHOP_CLOSE, struct, player);
	}

	/**
	 * Sends a message box
	 */
	public static void sendBox(Player player, String message, boolean big) {
		MessageBoxStruct struct = new MessageBoxStruct();
		struct.message = message;
		OpcodeOut opcode = big ? OpcodeOut.SEND_BOX : OpcodeOut.SEND_BOX2;
		tryFinalizeAndSendPacket(opcode, struct, player);
	}

	public static void sendActivityNotice(Player player, String activity, String message, boolean big) {
		sendBox(player, activity + "%" + message, big);
	}

	/**
	 * Inform client to start displaying the appearance changing screen.
	 *
	 * @param player
	 */
	public static void sendAppearanceScreen(Player player) {
		player.setChangingAppearance(true);
		PlayerService.updateUnlockedPlayerSkins(player);
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_APPEARANCE_SCREEN, struct, player);
	}

	/**
	 * Send players using mudclients 61 to 75 a prototype Yoptin signup screen.
	 * @param player
	 */
	public static void sendYoptinScreen(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_YOPTIN, struct, player);
	}

	public static void sendMaxInventorySpaces(Player player, int size) {
		InventoryStruct struct = new InventoryStruct();
		struct.inventorySize = size;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_INVENTORY_SIZE, struct, player);
	}

	/** Custom, per-player capacity receipt. This is intentionally separate from
	 * the historical mudclient-69 inventory-size packet. */
    public static void sendPlayerMovementRate(Player viewer,Player actor) {
        if(!viewer.isUsingCustomClient()||viewer.getClientVersion()<com.openrsc.server.content.AgilityUtilityEquipment.FIRST_MOVEMENT_RATE_CLIENT_VERSION||viewer.getClientVersion()>=20000)return;
        String key="agility_seen_rate_"+actor.getIndex();int percent=com.openrsc.server.content.AgilityUtilityEquipment.lastStepSpeed(actor);
        if(viewer.<Integer>getAttribute(key,-1)==percent)return;
        PlayerMovementRateStruct rate=new PlayerMovementRateStruct();rate.serverIndex=actor.getIndex();rate.percent=percent;
        tryFinalizeAndSendPacket(OpcodeOut.SEND_PLAYER_MOVEMENT_RATE,rate,viewer);viewer.setAttribute(key,percent);
    }

	public static void sendInventoryCapacity(Player player) {
		if (player == null || !player.supportsExpandedInventory()) return;
		InventoryStruct struct = new InventoryStruct();
		struct.inventorySize = player.getCarriedItems().getInventory().getCapacity();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_INVENTORY_CAPACITY, struct, player);
	}

	public static void sendRecoveryScreen(Player player) {
		player.setChangingRecovery(true);
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPEN_RECOVERY, struct, player);
	}

	public static void sendDetailsScreen(Player player) {
		player.setChangingDetails(true);
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPEN_DETAILS, struct, player);
	}

	public static void sendPlayerOnTutorial(Player player) {
		PlayerOnTutorialStruct struct = new PlayerOnTutorialStruct();
		struct.onTutorial = player.getLocation().onTutorialIsland() &&
			player.getWorld().getServer().getConfig().SHOW_TUTORIAL_SKIP_OPTION ? 1 : 0;
		struct.faceNorthOnArrival = SemiTutorialIsland.isFirstDockArrival(player);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_ON_TUTORIAL, struct, player);
	}

	public static void sendPlayerOnBlackHole(Player player) {
		PlayerOnBlackHoleStruct struct = new PlayerOnBlackHoleStruct();
		struct.onBlackHole = player.getLocation().onBlackHole() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_ON_BLACK_HOLE, struct, player);
	}

	/**
	 * Inform client of log-out request denial.
	 */
	public static void sendCantLogout(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CANT_LOGOUT, struct, player);
	}

	/**
	 * Inform client of combat style
	 *
	 * This is generally not necessary, because remembered style is sent on log-in with opcode SEND_GAME_SETTINGS
	 *  and the client takes care of remembering the combat style in all other cases.
	 *
	 *  If some type of network unreliability issue happens, it is possible the server could interpret bad data
	 *  as a combat style change packet, and we would like to avoid a client-server desync combat style,
	 *  which is very important for Pure accounts.
	 *
	 * @param player
	 */
	public static void sendCombatStyle(Player player) {
		CombatStyleStruct struct = new CombatStyleStruct();
		struct.combatStyle = player.getCombatStyle();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_COMBAT_STYLE, struct, player);
	}

	/**
	 * Inform client to display the 'Oh dear...you are dead' screen.
	 *
	 * @param player
	 */
	public static void sendDied(Player player) {
		hideBank(player);
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DEATH, struct, player);
	}

	/**
	 * Inform client of everything on the duel screen
	 *
	 * @param player
	 */
	public static void sendDuelConfirmScreen(Player player) {
		Player with = player.getDuel().getDuelRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		DuelConfirmStruct struct = new DuelConfirmStruct();
		struct.targetPlayer = with.getUsername();
		int stakedSize, i;
		synchronized(with.getDuel().getDuelOffer().getItems()) {
			stakedSize = with.getDuel().getDuelOffer().getItems().size();
			struct.opponentDuelCount = stakedSize;
			struct.opponentCatalogIDs = new int[stakedSize];
			struct.opponentAmounts = new int[stakedSize];
			if (player.getConfig().WANT_BANK_NOTES) {
				struct.opponentNoted = new int[stakedSize];
			}
			i = 0;
			for (Item item : with.getDuel().getDuelOffer().getItems()) {
				struct.opponentCatalogIDs[i] = item.getCatalogId();
				if (item.getNoted() && !player.isUsingCustomClient()) {
					String itemName = item.getDef(player.getWorld()).getName();
					player.playerServerMessage(MessageType.QUEST,
						String.format("@ran@Please Confirm: @whi@Other player is staking @gre@%d @yel@%s", item.getAmount(), itemName));
				}
				if (struct.opponentNoted != null) {
					struct.opponentNoted[i] = item.getNoted() ? 1 : 0;
				}
				struct.opponentAmounts[i] = item.getAmount();
				i++;
			}
		}
		synchronized(player.getDuel().getDuelOffer().getItems()) {
			stakedSize = player.getDuel().getDuelOffer().getItems().size();
			struct.myCount = stakedSize;
			struct.myCatalogIDs = new int[stakedSize];
			struct.myAmounts = new int[stakedSize];
			if (player.getConfig().WANT_BANK_NOTES) {
				struct.myNoted = new int[stakedSize];
			}
			i = 0;
			for (Item item : player.getDuel().getDuelOffer().getItems()) {
				struct.myCatalogIDs[i] = item.getCatalogId();
				if (struct.myNoted != null) {
					struct.myNoted[i] = item.getNoted() ? 1 : 0;
				}
				struct.myAmounts[i] = item.getAmount();
				i++;
			}
		}
		struct.disallowRetreat = player.getDuel().getDuelSetting(0) ? 1 : 0;
		struct.disallowMagic = player.getDuel().getDuelSetting(1) ? 1 : 0;
		struct.disallowPrayer = player.getDuel().getDuelSetting(2) ? 1 : 0;
		struct.disallowWeapons = player.getDuel().getDuelSetting(3) ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_CONFIRMWINDOW, struct, player);
	}

	/**
	 * Inform client of duel accept
	 *
	 * @param player
	 */

	public static void sendOwnDuelAcceptUpdate(Player player) {
		Player with = player.getDuel().getDuelRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		DuelAcceptStruct struct = new DuelAcceptStruct();
		struct.accepted = player.getDuel().isDuelAccepted() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_ACCEPTED, struct, player);
	}

	public static void sendOpponentDuelAcceptUpdate(Player player) {
		Player with = player.getDuel().getDuelRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		DuelAcceptStruct struct = new DuelAcceptStruct();
		struct.accepted = with.getDuel().isDuelAccepted() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_OTHER_ACCEPTED, struct, player);
	}

	/**
	 * Inform client of the offer changes on duel window.
	 *
	 * @param player
	 */
	public static void sendDuelOpponentItems(Player player) {
		Player with = player.getDuel().getDuelRecipient();
		if (with == null) {
			return;
		}
		List<Item> items = with.getDuel().getDuelOffer().getItems();
		synchronized(items) {
			DuelStakeStruct struct = new DuelStakeStruct();
			int stakedSize = items.size();
			struct.count = stakedSize;
			struct.catalogIDs = new int[stakedSize];
			struct.amounts = new int[stakedSize];
			if (player.getConfig().WANT_BANK_NOTES) {
				struct.noted = new int[stakedSize];
			}
			int i = 0;
			for (Item item : items) {
				struct.catalogIDs[i] = item.getSafeItemId(player);
				if (item.getNoted() && !player.isUsingCustomClient()) {
					String itemName = item.getDef(player.getWorld()).getName();
					player.playerServerMessage(MessageType.QUEST,
						String.format("@whi@Other player is staking @gre@%d @yel@%s", item.getAmount(), itemName));
				}
				if (struct.noted != null) {
					struct.noted[i] = item.getNoted() ? 1 : 0;
				}
				struct.amounts[i] = item.getAmount();
				i++;
			}
			tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_OPPONENTS_ITEMS, struct, player);
		}
	}

	/**
	 * Inform client to update the duel settings on duel window.
	 *
	 * @param player
	 */
	public static void sendDuelSettingUpdate(Player player) {
		DuelSettingsStruct struct = new DuelSettingsStruct();
		struct.disallowRetreat = player.getDuel().getDuelSetting(0) ? 1 : 0;
		struct.disallowMagic = player.getDuel().getDuelSetting(1) ? 1 : 0;
		struct.disallowPrayer = player.getDuel().getDuelSetting(2) ? 1 : 0;
		struct.disallowWeapons = player.getDuel().getDuelSetting(3) ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_SETTINGS, struct, player);
	}

	/**
	 * Inform client to close the duel window
	 *
	 * @param player
	 */
	public static void sendDuelWindowClose(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_CLOSE, struct, player);
	}

	/**
	 * Inform client to open duel window
	 *
	 * @param player
	 */
	public static void sendDuelWindowOpen(Player player) {
		Player with = player.getDuel().getDuelRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		DuelShowWindowStruct struct = new DuelShowWindowStruct();
		struct.serverIndex = with.getIndex();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DUEL_WINDOW, struct, player);
	}

	/**
	 * Inform client to start drawing sleep screen and the captcha.
	 *
	 * @param player
	 */
	public static void sendEnterSleep(Player player) {
		if (!player.getConfig().FEATURES_SLEEP) {
			player.setSleeping(false);
			return;
		}

		player.setSleeping(true);
		SleepScreenStruct struct = new SleepScreenStruct();
		struct.image = CaptchaGenerator.generateCaptcha(player);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SLEEPSCREEN, struct, player);
	}

	/**
	 * Updates the equipment status
	 */
	public static void sendEquipmentStats(Player player) {
		sendEquipmentStats(player, -1);
	}

	public static void sendEquipmentStats(Player player, int slot) {
		player.syncHitsEquipmentBonuses();
		player.syncGiantMightEquipmentBonuses();
        sendDerivedEquipmentStats(player);
		if (player.getConfig().WANT_MYWORLD) {
			player.getPrayers().deactivateOverflowingPrayers();
		}

		if (player.isUsingCustomClient()) {
            if (player.getConfig().WANT_EQUIPMENT_TAB) {
                if (slot == -1)
                    sendEquipment(player);
                else
                    updateEquipmentSlot(player, slot);
            }
		}
	}

    /** Derived-stat packet only: no equipment inventory, prayer or Hits synchronization. */
    public static void sendDerivedEquipmentStats(Player player) {
		EquipmentStatsStruct struct = new EquipmentStatsStruct();
		struct.armourPoints = player.getRangedDefense();
		struct.weaponAimPoints = player.getMagicDefense();
		struct.weaponPowerPoints = player.getMeleeDefense();
		struct.magicPoints = player.getCarriedItems().getEquipment().getDisplayedMeleeOffense();
		struct.prayerPoints = player.getPrayerPoints() + SemiTutorialIsland.prayerBonus(player);
		struct.hidingPoints = player.getHidingPoints();
		struct.rangedPoints = player.getCarriedItems().getEquipment().getDisplayedRangedOffense();
		struct.magicPowerPoints = player.getCarriedItems().getEquipment().getDisplayedMagicOffense();
		struct.holyPowerPoints = player.getCarriedItems().getEquipment().getEquipmentHolyPower();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_EQUIPMENT_STATS, struct, player);
    }

	private static void debugJewelryEquipmentStats(final Player player, final EquipmentStatsStruct struct) {
	}

	private static String describeDebugItem(final Player player, final Item item) {
		if (item == null) {
			return "empty";
		}
		if (item.getDef(player.getWorld()) == null) {
			return "id=" + item.getCatalogId() + " missingDef";
		}
		return "id=" + item.getCatalogId()
			+ " name=\"" + item.getDef(player.getWorld()).getName() + "\""
			+ " slot=" + item.getDef(player.getWorld()).getWieldPosition()
			+ " wearable=" + item.getDef(player.getWorld()).getWearableId()
			+ " wielded=" + item.isWielded();
	}


	/**
	 * Sends fatigue
	 *
	 * @param player
	 */
	public static void sendFatigue(Player player) {
		FatigueStruct struct = new FatigueStruct();
		struct.serverFatigue = player.getFatigue();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_FATIGUE, struct, player);
	}

	public static void showPointsToGp(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPENPK_POINTS_TO_GP_RATIO, struct, player);
	}

	public static void sendNpcKills(Player player) {
	    MobKillsStruct struct = new MobKillsStruct();
	    struct.totalCount = player.getNpcKills();
	    struct.recentNpcId = player.getLastNpcKilledId();
	    struct.recentNpcKills = player.getRecentNpcKills();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_NPC_KILLS, struct, player);
	}

	public static void sendPoints(Player player) {
		PointsStruct struct = new PointsStruct();
		struct.amount = player.getOpenPkPoints();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPENPK_POINTS, struct, player);
	}

	public static void sendExpShared(Player player) {
		ExpSharedStruct struct = new ExpSharedStruct();
		struct.value = player.getExpShared();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_EXPSHARED, struct, player);
	}

	/**
	 * Sends the sleeping state fatigue
	 *
	 * @param player
	 * @param fatigue
	 */
	public static void sendSleepFatigue(Player player, int fatigue) {
		FatigueStruct struct = new FatigueStruct();
		struct.serverFatigue = fatigue;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SLEEP_FATIGUE, struct, player);
	}

	/**
	 * Sends friend list
	 *
	 * @param player
	 */
	public static void sendFriendList(Player player) {
		if (player.getClientVersion() <= 204) {
			final int sameWorld = player.getClientVersion() < 203 ? 99 : 255;
			FriendListStruct struct = new FriendListStruct();
			int listSize = player.getSocial().getFriendList().size();
			if (player.getBlockGlobalFriend()) {
				//We decrease the list size as to not send null data.
				listSize--;
			}
			int i = 0;
			struct.listSize = listSize;
			struct.name = new String[listSize];
			struct.formerName = new String[listSize];
			struct.onlineStatus = new int[listSize];
			struct.worldNumber = new int[listSize];

			for (final Map.Entry<Long, Integer> entry : player.getSocial().getFriendList().entrySet()) {
				long usernameHash = entry.getKey();
				String username = DataConversions.hashToUsername(usernameHash);

				int onlineStatus = 0; // offline
				struct.worldNumber[i] = 0;
				if (usernameHash == Long.MIN_VALUE && player.getConfig().WANT_GLOBAL_FRIEND) {
					if (player.getBlockGlobalFriend()) continue;
					onlineStatus = 6; // online and same world
					username = "Global$";
					struct.worldNumber[i] = sameWorld;
				} else if (player.getWorld().getPlayer(usernameHash) != null &&
					player.getWorld().getPlayer(usernameHash).isLoggedIn()) {
					onlineStatus = getPlayerOnlineStatus(player, usernameHash);
					try {
						// TODO: we won't be able to reach across servers like this if there's more than one server
						if (onlineStatus == 6) {
							struct.worldNumber[i] = sameWorld;
						} else if (onlineStatus != 0) {
							struct.worldNumber[i] = player.getWorld().getPlayer(usernameHash).getWorld().getServer().getConfig().WORLD_NUMBER;
						}
					} catch (Exception e) {
						struct.worldNumber[i] = sameWorld; // assume same world
					}
				}

				struct.name[i] = username;
				struct.formerName[i] = player.getSocial().getFriendListFormerNames().getOrDefault(usernameHash, "");
				struct.onlineStatus[i] = onlineStatus;
				i++;
			}
			tryFinalizeAndSendPacket(OpcodeOut.SEND_FRIEND_LIST, struct, player);
		} else {
			for (Entry<Long, Integer> entry : player.getSocial().getFriendListEntry()) {
				long usernameHash = entry.getKey();
				if (usernameHash == Long.MIN_VALUE && player.getConfig().WANT_GLOBAL_FRIEND) {
					if (!player.getBlockGlobalFriend()) {
						sendFriendUpdate(player, usernameHash, "Global$", "");
					}
					continue;
				}

				String username = player.getSocial().getFriendListNames().get(usernameHash);
				if (username == null || username.length() == 0) {
					username = DataConversions.hashToUsername(usernameHash);
				}
				String formerName = player.getSocial().getFriendListFormerNames().get(usernameHash);
				sendFriendUpdate(player, usernameHash, username, formerName == null ? "" : formerName);
			}
		}
	}

	public static int getPlayerOnlineStatus(Player player, long friendHash) {
		int onlineStatus = 0;

		Player otherPlayer = player.getWorld().getPlayer(friendHash);
		boolean blockAll = otherPlayer.getSettings().getPrivacySetting(PlayerSettings.PRIVACY_BLOCK_PRIVATE_MESSAGES, otherPlayer.isUsingCustomClient())
			== PlayerSettings.BlockingMode.All.id();
		boolean blockNone = otherPlayer.getSettings().getPrivacySetting(PlayerSettings.PRIVACY_BLOCK_PRIVATE_MESSAGES, otherPlayer.isUsingCustomClient())
			== PlayerSettings.BlockingMode.None.id();
		if (blockNone || (otherPlayer.getSocial().isFriendsWith(player.getUsernameHash()) && !blockAll) || player.isMod()) {
			onlineStatus |= 4 | 2; // 4 for is online and 2 for on same world. 1 would be if the User's name changed from original
		}

		return onlineStatus;
	}

	/**
	 * Updates a friends login status
	 * @param player - Our player
	 * @param usernameHash - the friend player's usernamehash
	 * @param username - the friend player's username (with proper capitalization)
	 */
	public static void sendFriendUpdate(Player player, long usernameHash, String username, String formerName) {
		sendFriendUpdate(player, usernameHash, username, false, formerName, false);
	}
	public static void sendFriendUpdate(Player player, long usernameHash, String username, boolean nameChangeEvent, String formerName, boolean caseSensitivityReportsFormerName) {
		FriendUpdateStruct struct = new FriendUpdateStruct();
		int onlineStatus = 0;
		struct.worldNumber = 0;
		final int sameWorld = player.getClientVersion() == 203 ? 255 : 99;

		if (usernameHash == Long.MIN_VALUE && player.getConfig().WANT_GLOBAL_FRIEND) {
			if (player.getBlockGlobalFriend()) return;
			onlineStatus = 6;
			username = "Global$";
			struct.worldNumber = sameWorld;
		} else if (player.getWorld().getPlayer(usernameHash) != null &&
			player.getWorld().getPlayer(usernameHash).isLoggedIn()) {
			onlineStatus = getPlayerOnlineStatus(player, usernameHash);
			try {
				// TODO: we won't be able to reach across servers like this if there's more than one server
				if (onlineStatus == 6) {
					struct.worldNumber = sameWorld;
				} else if (onlineStatus != 0) {
					struct.worldNumber = player.getWorld().getPlayer(usernameHash).getWorld().getServer().getConfig().WORLD_NUMBER;
				}
			} catch (Exception e) {
				struct.worldNumber = sameWorld; // assume same world
			}
		}

		struct.name = username;
		if (caseSensitivityReportsFormerName) {
			struct.formerName = formerName.equals(username) ? "" : formerName;
		} else {
			struct.formerName = formerName.equalsIgnoreCase(username) ? "" : formerName;
		}
		struct.onlineStatus = nameChangeEvent ? onlineStatus | 1 : onlineStatus;
		struct.worldName = (onlineStatus & 4) != 0 ? player.getConfig().SERVER_NAME : "";
		tryFinalizeAndSendPacket(OpcodeOut.SEND_FRIEND_UPDATE, struct, player);
	}

	/**
	 * Updates game settings, ie sound effects etc
	 */
	public static GameSettingsStruct buildGameSettings(Player player) {
		GameSettingsStruct struct = new GameSettingsStruct();
		struct.cameraModeAuto = player.getSettings().getGameSetting(PlayerSettings.GAME_SETTING_AUTO_CAMERA) ? 1 : 0;
		struct.mouseButtonOne = player.getSettings().getGameSetting(PlayerSettings.GAME_SETTING_MOUSE_BUTTONS) ? 1 : 0;
		struct.soundDisabled = player.getSettings().getGameSetting(PlayerSettings.GAME_SETTING_SOUND_EFFECTS) ? 1 : 0;
		struct.playerKiller = player.getPkMode();
		struct.pkChangesLeft = player.getPkChanges();
		List<Integer> customOptions = new ArrayList<>();
		if (player.isUsingCustomClient()) { // custom options
			// keep order same that custom client expects!
			customOptions.add(player.getCombatStyle());
			customOptions.add(player.getGlobalBlock());
			customOptions.add(player.getClanInviteSetting() ? 0 : 1);
			customOptions.add(player.getVolumeFunction());
			customOptions.add(player.getSwipeToRotateMode());
			customOptions.add(player.getSwipeToScrollMode());
			customOptions.add(player.getLongPressDelay());
			customOptions.add(player.getFontSize());
			customOptions.add(player.getHoldAndChoose() ? 1 : 0);
			customOptions.add(player.getSwipeToZoomMode());
			customOptions.add(player.getLastZoom());
			customOptions.add(player.getBatchProgressBar() ? 1 : 0);
			customOptions.add(player.getExperienceDrops() ? 1 : 0);
			customOptions.add(player.getHideRoofs() ? 1 : 0);
			customOptions.add(player.getHideFog() ? 1 : 0);
			customOptions.add(player.getGroundItemsToggle());
			customOptions.add(player.getAutoMessageSwitch() ? 1 : 0);
			customOptions.add(player.getHideSideMenu() ? 1 : 0);
			customOptions.add(player.getHideKillFeed() ? 1 : 0);
			customOptions.add(player.getFightModeSelectorToggle());
			customOptions.add(player.getExperienceCounterToggle());
			customOptions.add(player.getHideInventoryCount() ? 1 : 0);
			customOptions.add(player.getHideNameTag() ? 1 : 0);
			customOptions.add(player.getPartyInviteSetting() ? 1 : 0);
			customOptions.add(player.getAndroidInvToggle() ? 1 : 0);
			customOptions.add(player.getShowNPCKC() ? 1 : 0);
			customOptions.add(player.getCustomUI() ? 1 : 0);
			customOptions.add(player.getHideLoginBox() ? 1 : 0);
			customOptions.add(player.getBlockGlobalFriend() ? 1 : 0);
			customOptions.add(player.getHideUndergroundFlicker() ? 1 : 0);
			customOptions.add(player.getStatusBar());
			customOptions.add(player.getShowRecentNPCKC() ? 1 : 0);
			customOptions.add(player.getGroundItemNames() ? 1 : 0);
			customOptions.add(player.getNatureRuneProtection() ? 1 : 0);
			customOptions.add(player.getAutoRetaliate() ? 1 : 0);
			customOptions.add(player.getGatheringFocusMenuToggle());
			customOptions.add(player.getHitsXpFocusMenuToggle());
			customOptions.add(player.getHitsXpFocus());
			customOptions.add(player.getShowSummonHealthBars() ? 1 : 0);
		}
		struct.customOptions = customOptions;
		return struct;
	}

    public static void sendGameSettings(Player player){tryFinalizeAndSendPacket(OpcodeOut.SEND_GAME_SETTINGS,buildGameSettings(player),player);}

	public static void sendInitialServerConfigs(Server server, Channel channel) {
		LOGGER.info("Sending initial configs to: " + channel.remoteAddress());
		if (server.getConfig().DEBUG) {
			LOGGER.info("Debug server configs being sent:");
			LOGGER.info(server.getConfig().SERVER_NAME + " 1");
			LOGGER.info(server.getConfig().SERVER_NAME_WELCOME + " 2");
			LOGGER.info(server.getConfig().PLAYER_LEVEL_LIMIT + " 3");
			LOGGER.info(server.getConfig().SPAWN_AUCTION_NPCS + " 4");
			LOGGER.info(server.getConfig().SPAWN_IRON_MAN_NPCS + " 5");
			LOGGER.info(server.getConfig().SHOW_FLOATING_NAMETAGS + " 6");
			LOGGER.info(server.getConfig().WANT_CLANS + " 7");
			LOGGER.info(server.getConfig().WANT_KILL_FEED + " 8");
			LOGGER.info(server.getConfig().FOG_TOGGLE + " 9");
			LOGGER.info(server.getConfig().GROUND_ITEM_TOGGLE + " 10");
			LOGGER.info(server.getConfig().AUTO_MESSAGE_SWITCH_TOGGLE + " 11");
			LOGGER.info(server.getConfig().BATCH_PROGRESSION + " 12");
			LOGGER.info(server.getConfig().SIDE_MENU_TOGGLE + " 13");
			LOGGER.info(server.getConfig().INVENTORY_COUNT_TOGGLE + " 14");
			LOGGER.info(server.getConfig().ZOOM_VIEW_TOGGLE + " 15");
			LOGGER.info(server.getConfig().MENU_COMBAT_STYLE_TOGGLE + " 16");
			LOGGER.info(server.getConfig().FIGHTMODE_SELECTOR_TOGGLE + " 17");
			LOGGER.info(server.getConfig().EXPERIENCE_COUNTER_TOGGLE + " 18");
			LOGGER.info(server.getConfig().EXPERIENCE_DROPS_TOGGLE + " 19");
			LOGGER.info(server.getConfig().ITEMS_ON_DEATH_MENU + " 20");
			LOGGER.info(server.getConfig().SHOW_ROOF_TOGGLE + " 21");
			LOGGER.info(server.getConfig().WANT_HIDE_IP + " 22");
			LOGGER.info(server.getConfig().WANT_REMEMBER + " 23");
			LOGGER.info(server.getConfig().WANT_GLOBAL_CHAT + " 24");
			LOGGER.info(server.getConfig().WANT_SKILL_MENUS + " 25");
			LOGGER.info(server.getConfig().WANT_QUEST_MENUS + " 26");
			LOGGER.info(server.getConfig().WANT_EXPERIENCE_ELIXIRS + " 27");
			LOGGER.info(server.getConfig().WANT_KEYBOARD_SHORTCUTS + " 28");
			LOGGER.info(server.getConfig().WANT_CUSTOM_BANKS + " 29");
			LOGGER.info(server.getConfig().WANT_BANK_PINS + " 30");
			LOGGER.info(server.getConfig().WANT_BANK_NOTES + " 31");
			LOGGER.info(server.getConfig().WANT_CERT_DEPOSIT + " 32");
			LOGGER.info(server.getConfig().CUSTOM_FIREMAKING + " 33");
			LOGGER.info(server.getConfig().WANT_DROP_X + " 34");
			LOGGER.info(server.getConfig().WANT_EXP_INFO + " 35");
			LOGGER.info(server.getConfig().WANT_WOODCUTTING_GUILD + " 36");
			LOGGER.info(server.getConfig().WANT_DECANTING + " 37");
			LOGGER.info(server.getConfig().WANT_CERTER_BANK_EXCHANGE + " 38");
			LOGGER.info(server.getConfig().WANT_CUSTOM_RANK_DISPLAY + " 39");
			LOGGER.info(server.getConfig().RIGHT_CLICK_BANK + " 40");
			LOGGER.info(server.getConfig().FIX_OVERHEAD_CHAT + " 41");
			LOGGER.info(server.getConfig().WELCOME_TEXT + " 42");
			LOGGER.info(server.getConfig().MEMBER_WORLD + " 43");
			LOGGER.info(server.getConfig().DISPLAY_LOGO_SPRITE + " 44");
			LOGGER.info(server.getConfig().LOGO_SPRITE_ID + " 45");
			LOGGER.info(server.getConfig().FPS + " 46");
			LOGGER.info(server.getConfig().WANT_EMAIL + " 47");
			LOGGER.info(server.getConfig().WANT_REGISTRATION_LIMIT + " 48");
			LOGGER.info(server.getConfig().ALLOW_RESIZE + " 49");
			LOGGER.info(server.getConfig().LENIENT_CONTACT_DETAILS + " 50");
			LOGGER.info(server.getConfig().WANT_FATIGUE + " 51");
			LOGGER.info(server.getConfig().WANT_CUSTOM_SPRITES + " 52");
			LOGGER.info(server.getConfig().PLAYER_COMMANDS + " 53");
			LOGGER.info(server.getConfig().WANT_PETS + " 54");
			LOGGER.info(server.getConfig().MAX_WALKING_SPEED + " 55");
			LOGGER.info(server.getConfig().SHOW_UNIDENTIFIED_HERB_NAMES + " 56");
			LOGGER.info(server.getConfig().WANT_QUEST_STARTED_INDICATOR + " 57");
			LOGGER.info(server.getConfig().FISHING_SPOTS_DEPLETABLE + " 58");
			LOGGER.info(server.getConfig().IMPROVED_ITEM_OBJECT_NAMES + " 59");
			LOGGER.info(server.getConfig().WANT_RUNECRAFT + " 60");
			LOGGER.info(server.getConfig().WANT_CUSTOM_LANDSCAPE + " 61");
			LOGGER.info(server.getConfig().WANT_EQUIPMENT_TAB + " 62");
			LOGGER.info(server.getConfig().WANT_BANK_PRESETS + " 63");
			LOGGER.info(server.getConfig().WANT_PARTIES + " 64");
			LOGGER.info(server.getConfig().MINING_ROCKS_EXTENDED + " 65");
			LOGGER.info(server.getConfig().WANT_NEW_RARE_DROP_TABLES + "");
			LOGGER.info(server.getConfig().WANT_LEFTCLICK_WEBS + " 67");
			LOGGER.info(server.getConfig().WANT_CUSTOM_QUESTS + " 68");
			LOGGER.info(server.getConfig().WANT_CUSTOM_UI + " 69");
			LOGGER.info(server.getConfig().WANT_GLOBAL_FRIEND + " 70");
			LOGGER.info(server.getConfig().CHARACTER_CREATION_MODE + " 71");
			LOGGER.info(server.getConfig().SKILLING_EXP_RATE + " 72");
			LOGGER.info(server.getConfig().WANT_HARVESTING + " 73");
			LOGGER.info(server.getConfig().HIDE_LOGIN_BOX_TOGGLE + " 74");
			LOGGER.info(server.getConfig().WANT_GLOBAL_FRIEND + " 75");
			LOGGER.info(server.getConfig().RIGHT_CLICK_TRADE + " 76");
			LOGGER.info(server.getConfig().FEATURES_SLEEP + " 77");
			LOGGER.info(server.getConfig().WANT_EXTENDED_CATS_BEHAVIOR + " 78");
			LOGGER.info(server.getConfig().WANT_CERT_AS_NOTES + " 79");
			LOGGER.info(server.getConfig().WANT_OPENPK_POINTS + " 80");
			LOGGER.info(server.getConfig().OPENPK_POINTS_TO_GP_RATIO + " 81");
			LOGGER.info(server.getConfig().WANT_OPENPK_PRESETS + " 82");
			LOGGER.info(server.getConfig().SHOW_UNDERGROUND_FLICKER_TOGGLE + " 83");
			LOGGER.info(server.getConfig().DISABLE_MINIMAP_ROTATION + " 84");
			LOGGER.info(server.getConfig().ALLOW_BEARDED_LADIES + " 85");
			LOGGER.info(server.getConfig().PRIDE_MONTH + " 86");
			LOGGER.info(Crypto.getPublicExponent() + " 87");
			LOGGER.info(Crypto.getPublicModulus() + " 88");
			LOGGER.info(server.getConfig().GROUND_ITEM_NAMES + " 89");
			LOGGER.info(server.getConfig().WANT_NATURE_RUNE_PROTECTION + " 90");
		}
		Packet p = prepareServerConfigs(server, false, false);
		// ConnectionAttachment attachment = new ConnectionAttachment();
		// channel.attr(RSCConnectionHandler.attachment).set(attachment);
		if (p != null)
			channel.writeAndFlush(p);
		channel.close();
	}

	static void sendServerConfigs(Player player) {
		Packet p = prepareServerConfigs(player.getWorld().getServer(), DialoguePresentation.enabled(), QuestCompletionPresentation.enabled());
		if (p != null)
			player.write(p);
	}

	private static Packet prepareServerConfigs(Server server, boolean dialoguePreview, boolean questPreview) {
		PayloadCustomGenerator generator = new PayloadCustomGenerator();
		ServerConfigsStruct struct = new ServerConfigsStruct();

		int stepsPerFrame;
		if (server.getConfig().WANT_CUSTOM_WALK_SPEED)
			stepsPerFrame = (int)Math.round(4.0f * 640.0f / (double)server.getConfig().WALKING_TICK);
		else
			stepsPerFrame = (int)Math.round(4.0f * 640.0f / (double)server.getConfig().GAME_TICK);

		List<Object> configs = new ArrayList<>();
		configs.add(server.getConfig().SERVER_NAME); // 1
		configs.add(server.getConfig().SERVER_NAME_WELCOME); // 2
		configs.add((byte) server.getConfig().PLAYER_LEVEL_LIMIT); // 3
		configs.add((byte) (server.getConfig().SPAWN_AUCTION_NPCS ? 1 : 0)); // 4
		configs.add((byte) (server.getConfig().SPAWN_IRON_MAN_NPCS ? 1 : 0)); // 5
		configs.add((byte) (server.getConfig().SHOW_FLOATING_NAMETAGS ? 1 : 0)); // 6
		configs.add((byte) (server.getConfig().WANT_CLANS ? 1 : 0)); // 7
		configs.add((byte) (server.getConfig().WANT_KILL_FEED ? 1 : 0)); // 8
		configs.add((byte) (server.getConfig().FOG_TOGGLE ? 1 : 0)); // 9
		configs.add((byte) (server.getConfig().GROUND_ITEM_TOGGLE ? 1 : 0)); // 10
		configs.add((byte) (server.getConfig().AUTO_MESSAGE_SWITCH_TOGGLE ? 1 : 0)); // 11
		configs.add((byte) (server.getConfig().BATCH_PROGRESSION ? 1 : 0)); // 12
		configs.add((byte) (server.getConfig().SIDE_MENU_TOGGLE ? 1 : 0)); // 13
		configs.add((byte) (server.getConfig().INVENTORY_COUNT_TOGGLE ? 1 : 0)); // 14
		configs.add((byte) (server.getConfig().ZOOM_VIEW_TOGGLE ? 1 : 0)); // 15
		configs.add((byte) (server.getConfig().MENU_COMBAT_STYLE_TOGGLE ? 1 : 0)); // 16
		configs.add((byte) (server.getConfig().FIGHTMODE_SELECTOR_TOGGLE ? 1 : 0)); // 17
		configs.add((byte) (server.getConfig().EXPERIENCE_COUNTER_TOGGLE ? 1 : 0)); // 18
		configs.add((byte) (server.getConfig().EXPERIENCE_DROPS_TOGGLE ? 1 : 0)); // 19
		configs.add((byte) (server.getConfig().ITEMS_ON_DEATH_MENU ? 1 : 0)); // 20
		configs.add((byte) (server.getConfig().SHOW_ROOF_TOGGLE ? 1 : 0)); // 21
		configs.add((byte) (server.getConfig().WANT_HIDE_IP ? 1 : 0)); // 22
		configs.add((byte) (server.getConfig().WANT_REMEMBER ? 1 : 0)); // 23
		configs.add((byte) (server.getConfig().WANT_GLOBAL_CHAT ? 1 : 0)); // 24
		configs.add((byte) (server.getConfig().WANT_SKILL_MENUS ? 1 : 0)); // 25
		configs.add((byte) (server.getConfig().WANT_QUEST_MENUS ? 1 : 0)); // 26
		configs.add((byte) (server.getConfig().WANT_EXPERIENCE_ELIXIRS ? 1 : 0)); // 27
		configs.add((byte) server.getConfig().WANT_KEYBOARD_SHORTCUTS); // 28
		configs.add((byte) (server.getConfig().WANT_CUSTOM_BANKS ? 1 : 0)); // 29
		configs.add((byte) (server.getConfig().WANT_BANK_PINS || server.getConfig().TOLERATE_BANK_PINS ? 1 : 0)); // 30
		configs.add((byte) (server.getConfig().WANT_BANK_NOTES ? 1 : 0)); // 31
		configs.add((byte) (server.getConfig().WANT_CERT_DEPOSIT ? 1 : 0)); // 32
		configs.add((byte) (server.getConfig().CUSTOM_FIREMAKING ? 1 : 0)); // 33
		configs.add((byte) (server.getConfig().WANT_DROP_X ? 1 : 0)); // 34
		configs.add((byte) (server.getConfig().WANT_EXP_INFO ? 1 : 0)); // 35
		configs.add((byte) (server.getConfig().WANT_WOODCUTTING_GUILD ? 1 : 0)); // 36
		configs.add((byte) (server.getConfig().WANT_DECANTING ? 1 : 0)); // 37
		configs.add((byte) (server.getConfig().WANT_CERTER_BANK_EXCHANGE ? 1 : 0)); // 38
		configs.add((byte) (server.getConfig().WANT_CUSTOM_RANK_DISPLAY ? 1 : 0)); // 39
		configs.add((byte) (server.getConfig().RIGHT_CLICK_BANK ? 1 : 0)); // 40
		configs.add((byte) (server.getConfig().FIX_OVERHEAD_CHAT ? 1 : 0)); // 41
		configs.add(server.getConfig().WELCOME_TEXT); // 42
		configs.add((byte) (server.getConfig().MEMBER_WORLD ? 1 : 0)); // 43
		configs.add((byte) (server.getConfig().DISPLAY_LOGO_SPRITE ? 1 : 0)); // 44
		configs.add(server.getConfig().LOGO_SPRITE_ID); // 45
		configs.add((byte) server.getConfig().FPS); // 46
		int accountOptions = server.getConfig().WANT_EMAIL ? 1 : 0;
		if (server.getConfig().WANT_MYWORLD && !server.getConfig().WANT_EMAIL) {
			accountOptions |= 4;
			if (server.getDiscordService() != null && server.getDiscordService().accountBotAvailable()) accountOptions |= 2;
		}
		configs.add((byte) accountOptions); // 47: email required, Discord account entry, password symbols
		configs.add((byte) (server.getConfig().WANT_REGISTRATION_LIMIT ? 1 : 0)); // 48
		configs.add((byte) (server.getConfig().ALLOW_RESIZE ? 1 : 0)); // 49
		configs.add((byte) (server.getConfig().LENIENT_CONTACT_DETAILS ? 1 : 0)); // 50
		configs.add((byte) (server.getConfig().WANT_FATIGUE ? 1 : 0)); // 51
		configs.add((byte) (server.getConfig().WANT_CUSTOM_SPRITES ? 1 : 0)); // 52
		configs.add((byte) (server.getConfig().PLAYER_COMMANDS ? 1 : 0)); // 53
		configs.add((byte) (server.getConfig().WANT_PETS ? 1 : 0)); // 54
		configs.add((byte) server.getConfig().MAX_WALKING_SPEED); // 55
		configs.add((byte) (server.getConfig().SHOW_UNIDENTIFIED_HERB_NAMES ? 1 : 0)); // 56
		configs.add((byte) (server.getConfig().WANT_QUEST_STARTED_INDICATOR ? 1 : 0)); // 57
		configs.add((byte) (server.getConfig().FISHING_SPOTS_DEPLETABLE ? 1 : 0)); // 58
		configs.add((byte) (server.getConfig().IMPROVED_ITEM_OBJECT_NAMES ? 1 : 0)); // 59
		configs.add((byte) (server.getConfig().WANT_RUNECRAFT ? 1 : 0)); //60
		configs.add((byte) (server.getConfig().WANT_CUSTOM_LANDSCAPE ? 1 : 0)); //61
		configs.add((byte) (server.getConfig().WANT_EQUIPMENT_TAB ? 1 : 0)); //62
		configs.add((byte) (server.getConfig().WANT_BANK_PRESETS ? 1 : 0)); //63
		configs.add((byte) (server.getConfig().WANT_PARTIES ? 1 : 0)); //64
		configs.add((byte) (server.getConfig().MINING_ROCKS_EXTENDED ? 1 : 0)); //65
		configs.add((byte) stepsPerFrame); //66
		configs.add((byte) (server.getConfig().WANT_LEFTCLICK_WEBS ? 1 : 0)); //67
		configs.add((byte) (server.getConfig().NPC_KILL_COUNTERS ? 1 : 0)); //68
		configs.add((byte) (server.getConfig().WANT_CUSTOM_UI ? 1 : 0)); //69
		configs.add((byte) (server.getConfig().WANT_GLOBAL_FRIEND ? 1 : 0)); //70
		configs.add((byte) server.getConfig().CHARACTER_CREATION_MODE); //71
		configs.add((byte) server.getConfig().SKILLING_EXP_RATE); //72
		configs.add((byte) (server.getConfig().WANT_HARVESTING ? 1 : 0)); // 73
		configs.add((byte) (server.getConfig().HIDE_LOGIN_BOX_TOGGLE ? 1 : 0)); // 74
		configs.add((byte) (server.getConfig().WANT_GLOBAL_FRIEND ? 1 : 0)); // 75
		configs.add((byte) (server.getConfig().RIGHT_CLICK_TRADE ? 1 : 0)); // 76
		configs.add((byte) (server.getConfig().FEATURES_SLEEP ? 1 : 0)); // 77
		configs.add((byte) (server.getConfig().WANT_EXTENDED_CATS_BEHAVIOR ? 1 : 0)); // 78
		configs.add((byte) (server.getConfig().WANT_CERT_AS_NOTES ? 1 : 0)); // 79
		configs.add((byte) (server.getConfig().WANT_OPENPK_POINTS ? 1 : 0)); // 80
		configs.add((byte) (server.getConfig().OPENPK_POINTS_TO_GP_RATIO)); // 81
		configs.add((byte) (server.getConfig().WANT_OPENPK_PRESETS ? 1 : 0)); // 82
		configs.add((byte) (server.getConfig().SHOW_UNDERGROUND_FLICKER_TOGGLE ? 1 : 0)); // 83
		configs.add((byte) (server.getConfig().DISABLE_MINIMAP_ROTATION ? 1 : 0)); // 84
		configs.add((byte) (server.getConfig().ALLOW_BEARDED_LADIES ? 1 : 0)); // 85
		configs.add((byte) (server.getConfig().PRIDE_MONTH ? 1 : 0)); // 86
		configs.add(Crypto.getPublicExponent().toString()); // 87
		configs.add(Crypto.getPublicModulus().toString()); // 88
		configs.add((byte) (server.getConfig().GROUND_ITEM_NAMES ? 1 : 0)); // 89
		configs.add((byte) (server.getConfig().WANT_NATURE_RUNE_PROTECTION ? 1 : 0)); // 90
		configs.add((byte) (server.getConfig().WANT_HISCORES ? 1 : 0)); // 91

		if (dialoguePreview) {
			configs.add(DialoguePresentation.CONFIG_TAG);
		}
		if (questPreview) configs.add(QuestCompletionPresentation.CONFIG_TAG);
		if (server.getConfig().PLAYER_COMMANDS) configs.add(OnlinePlayerList.SIDEBAR_CAPABILITY);
		if (server.getConfig().ITEMS_ON_DEATH_MENU) configs.add(
			com.openrsc.server.net.rsc.handlers.DeathItemsRequestHandler.CAPABILITY);
		struct.configs = configs;
		struct.setOpcode(OpcodeOut.SEND_SERVER_CONFIGS);
		return generator.generate(struct, null);
	}

	/**
	 * Updates the friends list of a player who is online when someone they like changes their name
	 */
	public static void updateFriendListBecauseNameChange(Player playerToUpdate, String oldFriendName, String newFriendName) {
		ActionSender.sendFriendUpdate(playerToUpdate, DataConversions.usernameToHash(newFriendName), newFriendName, true, oldFriendName, true);
		if (playerToUpdate.getClientVersion() < 233) {
			// clients without support for name changes will be confused by the addition of a random person to their friends list.
			playerToUpdate.message("@whi@Your friend @red@\"" + oldFriendName + "\"@whi@ was renamed to @cya@\"" + newFriendName + "\"");
		}
	}


	/**
	 * Updates the ignore list of a player who is online when someone they hate changes their name
	 */
	public static void sendUpdateIgnoreBecauseOfNameChange(Player player, String username, String formerName, boolean updateExisting) {
		IgnoreListStruct struct = new IgnoreListStruct();
		struct.name = new String[1];
		struct.formerName = new String[1];
		struct.name[0] = username;
		struct.formerName[0] = formerName;
		struct.updateExisting = updateExisting;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_UPDATE_IGNORE_LIST_BECAUSE_NAME_CHANGE, struct, player);
		if (player.getClientVersion() < 233) {
			// clients without support for name changes will be confused by the addition of a random person to their ignore list.
			player.message("@red@\"" + formerName + "\"@whi@ on your ignore list was renamed to @red@\"" + username + "\"");
		}
	}

	/**
	 * Sends the whole ignore list
	 */
	public static void sendIgnoreList(Player player) {
		IgnoreListStruct struct = new IgnoreListStruct();
		int listSize = player.getSocial().getIgnoreList().size();
		int i = 0;
		struct.listSize = listSize;
		struct.name = new String[listSize];
		struct.formerName = new String[listSize];
		for (long usernameHash : player.getSocial().getIgnoreList()) {
			String username = DataConversions.hashToUsername(usernameHash);
			struct.name[i] = username;
			struct.formerName[i] = DataConversions.hashToUsername(player.getSocial().getIgnoreListFormerNames().get(usernameHash));
			if (struct.formerName[i].equalsIgnoreCase(struct.name[i])) {
				struct.formerName[i] = "";
			}
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_IGNORE_LIST, struct, player);
	}

	/**
	 * Incorrect sleep word!
	 */
	public static void sendIncorrectSleepword(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SLEEPWORD_INCORRECT, struct, player);
	}

	/**
	 * @param player sends the player inventory
	 */
	public static void sendInventory(Player player) {
		if (player == null)
			return; /* In this case, it is a trade offer */
		if (player.getCarriedItems().getInventory().getCapacity() > Inventory.BASE_SIZE
			&& !player.supportsExpandedInventory()) {
			player.message("This character requires a newer Spoiled Milk client before its expanded inventory can be loaded.");
			sendLogout(player);
			return;
		}
		sendInventoryCapacity(player);
		if (player.isUsing69CompatibleClient()) {
			// TODO: implement if user is Yoptin enabled
			boolean yoptinEnabled = true;
			sendMaxInventorySpaces(player, yoptinEnabled ? 35 : 30);
		}
		InventoryStruct struct = new InventoryStruct();
		int inventorySize, i;
		synchronized(player.getCarriedItems().getInventory().getItems()) {
			inventorySize = player.getCarriedItems().getInventory().getItems().size();
			struct.inventorySize = inventorySize;
			if (player.getAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, false)) {
				struct.displaySlots = player.getCarriedItems().getInventory().displaySlots();
			}
			struct.balances = new com.openrsc.server.model.container.ItemCharges[inventorySize];
			struct.wielded = new int[inventorySize];
			struct.catalogIDs = new int[inventorySize];
			struct.amount = new int[inventorySize];
			struct.noted = new int[inventorySize];
			i = 0;
			for (Item item : player.getCarriedItems().getInventory().getItems()) {
				struct.balances[i] = item.getItemStatus().getCharges();
				struct.wielded[i] = item.isWielded() ? 1 : 0;
				struct.catalogIDs[i] = item.getSafeItemId(player);
				struct.noted[i] = item.getNoted() ? 1 : 0;
				if (item.getDef(player.getWorld()).isStackable() || item.getNoted()) {
					// amount sent only for stackable
					struct.amount[i] = displayableStack(player, item.getAmount());
				}
				i++;
			}
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_INVENTORY, struct, player);
	}

	/**
	 * Sends the client all bank preset data
	 * @param player
	 */
	public static void sendBankPresets(final Player player) {
		for (int i = 0; i < BankPreset.PRESET_COUNT; i++) {
			sendBankPreset(player, i);
		}
	}

	/**
	 * Sends the client bank preset data for one slot
	 * @param player: player to send the information to
	 * @param slot: slot to send the data from
	 */
	public static void sendBankPreset(final Player player, final int slot) {
		//Various checks on the parameters
		if (player == null || slot >= BankPreset.PRESET_COUNT || slot < 0)
			return;

		BankPresetStruct struct = new BankPresetStruct();
		struct.slotIndex = slot;

		List<Object> inventoryItems = new ArrayList<>();
		for (Item item : player.getBank().getBankPreset(slot).getInventory()) {
			if (item == null || item.getDef(player.getWorld()) == null || item.getCatalogId() == ItemId.NOTHING.id()) {
				inventoryItems.add(new Object());
				continue;
			}
			// when itemAmount is 0, the field is not sent over at protocol level
			int itemAmount = item.getDef(player.getWorld()).isStackable() || item.getNoted() ?
				item.getAmount() : 0;
			Item itemAdd = new Item(item.getCatalogId(), itemAmount, item.getNoted());
			inventoryItems.add(itemAdd);
		}
		struct.inventoryItems = inventoryItems;

		List<Object> equipmentItems = new ArrayList<>();
		for (Item item : player.getBank().getBankPreset(slot).getEquipment()) {
			if (item == null || item.getDef(player.getWorld()) == null || item.getCatalogId() == ItemId.NOTHING.id()) {
				equipmentItems.add(new Object());
				continue;
			}
			// when itemAmount is 0, the field is not sent over at protocol level
			int itemAmount = item.getDef(player.getWorld()).isStackable() || item.getNoted() ?
				item.getAmount() : 0;
			Item itemAdd = new Item(item.getCatalogId(), itemAmount, item.getNoted());
			equipmentItems.add(itemAdd);
		}
		struct.equipmentItems = equipmentItems;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_PRESET, struct, player);
	}

	// Sends the player's equipment
	public static void refreshChargeDisplay(Player player, Item changed) {
		if (player == null || !player.isLoggedIn()) return;
		Item[] equipment = player.getCarriedItems().getEquipment().getList();
		for (int i = 0; i < equipment.length; i++) {
			if (equipment[i] == changed) {
				updateEquipmentSlot(player, i);
				return;
			}
		}
		List<Item> carried = player.getCarriedItems().getInventory().getItems();
		for (int i = 0; i < carried.size(); i++) {
			if (carried.get(i) == changed) {
				sendInventoryUpdateItem(player, i);
				return;
			}
		}
	}

	public static void sendEquipment(Player player) {
		if (player == null)
			return;

		if (!player.getConfig().WANT_EQUIPMENT_TAB)
			return;

		EquipmentStruct struct = new EquipmentStruct();
		struct.equipmentCount = player.getCarriedItems().getEquipment().equipCount();
		int realSize = 0;
		for (int i = 0; i < Equipment.SLOT_COUNT; i++) {
			if (player.getCarriedItems().getEquipment().get(i) != null) {
				realSize++;
			}
		}
		struct.realCount = realSize;
		struct.catalogIDs = new int[realSize];
		struct.wieldPositions = new int[realSize];
		struct.balances = new com.openrsc.server.model.container.ItemCharges[realSize];
		struct.amount = new int[realSize];

		int j = 0;
		Item item;
		for (int i = 0; i < Equipment.SLOT_COUNT; i++) {
			item = player.getCarriedItems().getEquipment().get(i);
			if (item != null) {
				struct.wieldPositions[j] = item.getDef(player.getWorld()).getWieldPosition();
				struct.balances[j] = item.getItemStatus().getCharges();
				struct.catalogIDs[j] =  item.getCatalogId();
				struct.amount[j] = item.getDef(player.getWorld()).isStackable() ? item.getAmount() : 0;
				j++;
			}
		}

		tryFinalizeAndSendPacket(OpcodeOut.SEND_EQUIPMENT, struct, player);
	}

	public static void updateEquipmentSlot(Player player, int slot) {
		if (player == null)
			return;

		if (!player.getConfig().WANT_EQUIPMENT_TAB)
			return;

		EquipmentUpdateStruct struct = new EquipmentUpdateStruct();
		struct.slotIndex = slot;
		Item item = player.getCarriedItems().getEquipment().get(slot);
		if (item != null) {
			struct.balances = item.getItemStatus().getCharges();
			struct.catalogID = item.getCatalogId();
			struct.amount = item.getDef(player.getWorld()).isStackable() ? item.getAmount() : 0;
		} else {
			struct.catalogID = 0xFFFF;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_EQUIPMENT_UPDATE, struct, player);
	}


	/**
	 * Displays the login box and last IP and login date
	 */
	private static void sendLoginBox(Player player) {
		WelcomeInfoStruct struct = new WelcomeInfoStruct();
		struct.lastIp = player.getLastIP();
		struct.daysSinceLogin = player.getDaysSinceLastLogin();
		long currently = Calendar.getInstance().getTimeInMillis() / (1000 * 86400);
		boolean recoveryNotSet = player.getDaysSinceLastRecoveryChangeRequest() - currently == 0;
		struct.daysSinceRecoveryChange = recoveryNotSet ? -1 : player.getDaysSinceLastRecoveryChangeRequest();
		struct.unreadMessages = 0; // TODO: if player.getUnreadMessages is implemented, place that here
		if (player.getConfig().WANT_MYWORLD && player.getLastLogin() == 0L) {
			struct.firstLoginIntroduction = "Welcome to RuneScape Spoiled Milk Edition%"
				+ "A lot has changed in Spoiled Milk, and there are plenty of ways to get help as you explore.%%"
				+ "Visit www.rscspoiledmilk.com for links to the wiki and Discord.%%"
				+ "For help in game, open Stats on the toolbar and click any skill to read its guide.%%"
				+ "If you still have a question, come ask us on Discord.";
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_WELCOME_INFO, struct, player);
	}

	/**
	 * Confirm logout allowed
	 */
	public static void sendLogout(final Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_LOGOUT, struct, player);
	}

	public static void sendLogoutRequestConfirm(final Player player) {
		Packet p;
		AbstractStruct<OpcodeOut> struct;
		if (!player.isUsing38CompatibleClient() && !player.isUsing39CompatibleClient() && !player.isUsing69CompatibleClient()) {
			NoPayloadStruct npStruct = new NoPayloadStruct();
			npStruct.setOpcode(OpcodeOut.SEND_LOGOUT_REQUEST_CONFIRM);
			struct = npStruct;
		} else {
			MessageStruct mStruct = new MessageStruct();
			mStruct.message = "@sys@k"; // special code to close connection (need to verify)
			mStruct.setOpcode(OpcodeOut.SEND_SERVER_MESSAGE);
			struct = mStruct;
		}
		p = getGenerator(player).generate(struct, player);
		if (p != null) {
			LOGGER.info("Closing channel for logout request with packet for player " + player.getUsername());
			player.getChannel().writeAndFlush(p).addListener(ChannelFutureListener.CLOSE);
		} else {
			LOGGER.info("Closing channel for logout request with null packet for player " + player.getUsername());
			// Packet was not able to be generated
			// Just proceed to close the channel
			player.getChannel().close();
		}
	}

	/**
	 * Sends quest names and stages
	 */
	private static void sendQuestInfo(Player player) {
		QuestInfoStruct struct = new QuestInfoStruct();
		List<QuestInterface> quests = player.getWorld().getQuests();
		struct.isUpdate = 0;
		int numberQuests = quests.size();
		struct.numberOfQuests = numberQuests;
		struct.questId = new int[numberQuests];
		struct.questStage = new int[numberQuests];
		struct.questName = new String[numberQuests];
		// Original clients expect exactly 50 quest-complete flags keyed by quest id.
		struct.questCompleted = new int[50];
		int i = 0;
		for (QuestInterface q : quests) {
			struct.questId[i] = q.getQuestId();
			struct.questStage[i] = player.getQuestStage(q);
			struct.questName[i] = q.getQuestName();
			if (q.getQuestId() >= 0 && q.getQuestId() < struct.questCompleted.length) {
				struct.questCompleted[q.getQuestId()] = player.getQuestStage(q) < 0 ? 1 : 0;
			}
			i++;
		}

		tryFinalizeAndSendPacket(OpcodeOut.SEND_QUESTS, struct, player);
	}

	/**
	 * Sends quest stage
	 */
	public static void sendQuestInfo(Player player, int questID, int stage) {
		if (!player.isUsingCustomClient()) {
			// authentic client does not care unless quest is complete.
			if (stage < 0) {
				sendQuestInfo(player);
			}
		} else {
			QuestInfoStruct struct = new QuestInfoStruct();
			struct.isUpdate = 1;
			struct.numberOfQuests = 1; // only quest to update
			struct.questId = new int[]{ questID };
			struct.questStage = new int[]{ stage };

			tryFinalizeAndSendPacket(OpcodeOut.SEND_QUESTS, struct, player);
		}
	}

	/**
	 * Shows a question menu
	 */
	public static void sendMenu(Player player, String[] options) {
		MenuOptionStruct struct = new MenuOptionStruct();
		int numOptions = options.length;
		struct.numOptions = numOptions;
		MenuOptionListener listener = player.getMenuHandler();
		if (listener != null) {
			struct.dialogueId = listener.getDialogueId();
		}
		struct.optionTexts = new String[numOptions];
		for (int i = 0; i < numOptions; i++){
			struct.optionTexts[i] = options[i];
		}

		if (!player.isUsingCustomClient() && numOptions > 5) {
			LOGGER.error("Truncated options menu for authentic client! This is an error in programming!");
			player.playerServerMessage(MessageType.QUEST, "@red@There is a bug in the server which prevented you from seeing all options.");
			player.playerServerMessage(MessageType.QUEST, "@ran@Please report this! @whi@You are missing these options:");

			for (int i = 5; i < numOptions; i++) {
				player.playerServerMessage(MessageType.QUEST, "@ora@" + (i + 1) + ") @whi@" + options[i]);
			}
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_OPTIONS_MENU_OPEN, struct, player);
	}

	public static void sendSystemMessage(Player player, String message) {
		String messageSend = "SYSTEM MESSAGE: " + message;

		sendPlayerServerMessage(player, MessageType.BROADCAST, messageSend);
	}

	public static void sendMessage(Player player, String message) {
		sendMessage(player, null, MessageType.GAME, message, 0, null);
	}

	public static void sendPlayerServerMessage(Player player, MessageType type, String message) {
		sendMessage(player, null, type, message, 0, null);
	}

	public static void sendMessage(Player player, Player sender, MessageType type, String message,
								   int iconSprite, String colorString) {
		MessageStruct struct = new MessageStruct();
		struct.iconSprite = iconSprite;
		struct.messageTypeRsId = type.getRsID();
		byte infoContained = 0;
		if (sender != null) {
			infoContained += 1;
		}
		if (colorString != null && !colorString.equals("")) {
			infoContained += 2;
		}

		struct.infoContained = infoContained;
		if (player.getClientVersion() <= 204 && type == MessageType.QUEST) {
			struct.message = "@que@" + message;
		} else {
			struct.message = message;
		}
		struct.senderName = sender != null ? sender.getUsername() : "";
		struct.colorString = colorString;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SERVER_MESSAGE, struct, player);
	}

	public static void sendPrayers(Player player, boolean[] activatedPrayers) {
		PrayersActiveStruct struct = new PrayersActiveStruct();
		int numPrayers = activatedPrayers.length;
		struct.prayerActive = new int[numPrayers];
		int i = 0;
		for (boolean prayerActive : activatedPrayers) {
			struct.prayerActive[i] = prayerActive ? 1 : 0;
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRAYERS_ACTIVE, struct, player);
        if (player.getConfig().WANT_MYWORLD) sendDerivedEquipmentStats(player);
	}

	public static void sendPrayerBook(Player player, PrayerCatalog.GodLine prayerBook) {
		PrayerBookStruct struct = new PrayerBookStruct();
		struct.prayerBook = SemiTutorialIsland.awaitingAlignment(player) ? 255 : PrayerCatalog.getBookId(prayerBook);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRAYER_BOOK, struct, player);
		sendDevotion(player);
	}

	public static void sendDevotion(Player player) {
		if (player == null || !player.isUsingCustomClient()) {
			return;
		}
		DevotionStruct struct = new DevotionStruct();
		struct.devotionHalfOfferingUnits = Devotion.getHalfOfferingUnits(player, player.getPrayerBook());
		tryFinalizeAndSendPacket(OpcodeOut.SEND_DEVOTION, struct, player);
	}

	public static void sendPrivacySettings(Player player) {
		PrivacySettingsStruct struct = new PrivacySettingsStruct();
		boolean fromAuthentic = !player.isUsingCustomClient();
		struct.blockChat = getPrivacySettingValue(player, PlayerSettings.PRIVACY_BLOCK_CHAT_MESSAGES, fromAuthentic);
		struct.blockPrivate = getPrivacySettingValue(player, PlayerSettings.PRIVACY_BLOCK_PRIVATE_MESSAGES, fromAuthentic);
		struct.blockTrade = getPrivacySettingValue(player, PlayerSettings.PRIVACY_BLOCK_TRADE_REQUESTS, fromAuthentic);
		struct.blockDuel = getPrivacySettingValue(player, PlayerSettings.PRIVACY_BLOCK_DUEL_REQUESTS, fromAuthentic);
		struct.hideStatus = getPrivacySettingValue(player, PlayerSettings.PRIVACY_HIDE_ONLINE_STATUS, fromAuthentic);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRIVACY_SETTINGS, struct, player);
	}

	/**
	 * Send a private message
	 */
	public static void sendPrivateMessageReceived(Player player, Player sender, String message, boolean isGlobal) {
		if (isGlobal && player.getBlockGlobalFriend())
			return;

		PrivateMessageStruct struct = new PrivateMessageStruct();
		// TODO: we won't be able to reach across servers like this to access incrementPrivateMessages if there's more than one server
		// It will need to be rewritten when there is a proper login server managing private messages.
		struct.totalSentMessages = sender.getWorld().getServer().incrementPrivateMessagesSent();
		struct.worldNumber = sender.getWorld().getServer().getConfig().WORLD_NUMBER;
		struct.message = message;
		if (!isGlobal) {
			struct.playerName = struct.formerName = sender.getUsername();
		} else {
			if (player.isUsing233CompatibleClient()) {
				struct.playerName = struct.formerName = "Global$";
				struct.message = "@ora@[@gre@" + sender.getUsername() + "@ora@]:@cya@ " + message;
			} else if (player.isUsing177CompatibleClient()) {
				struct.playerName = struct.formerName = "Global";
				// can't change colour mid line in 177 chat I think...
				struct.message = "[" + sender.getUsername() + "]: " + message;
			} else if (isRetroClient(player)) {
				struct.playerName = struct.formerName = "Global";
				struct.message = "@ora@[@gre@" + sender.getUsername() + "@ora@]:@cya@ " + message;
			} else {
				struct.playerName = struct.formerName = "Global$" + sender.getUsername();
			}
		}
		struct.iconSprite = player.isUsing233CompatibleClient() ? sender.getIconAuthentic() : sender.getIcon();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRIVATE_MESSAGE, struct, player);
	}

	public static void sendPrivateMessageSent(Player player, long usernameHash, String message, boolean isGlobal) {
		PrivateMessageStruct struct = new PrivateMessageStruct();
		struct.playerName = !isGlobal ? DataConversions.hashToUsername(usernameHash) : "Global$";
		struct.message = message;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PRIVATE_MESSAGE_SENT, struct, player);
	}

	public static void sendRemoveItem(Player player, int slot) {
		if (isRetroClient(player)) {
			// doesn't have the ability to update per item & must send entire inventory
			sendInventory(player);
		} else {
			InventoryUpdateStruct struct = new InventoryUpdateStruct();
			struct.slot = slot;
			tryFinalizeAndSendPacket(OpcodeOut.SEND_INVENTORY_REMOVE_ITEM, struct, player);
		}
	}

	/**
	 * Sends a sound effect
	 */
	public static void sendSound(Player player, String soundName) {
		if (!player.getWorld().getServer().getConfig().MEMBER_WORLD) {
			// F2P does not have sound effects
			return;
		}

		PlaySoundStruct struct = new PlaySoundStruct();
		struct.soundName = soundName;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PLAY_SOUND, struct, player);
	}

	/**
	 * Updates just one stat
	 */
	public static void sendStat(Player player, int stat) {
		StatUpdateStruct struct = new StatUpdateStruct();
		struct.statId = stat;
		struct.currentLevel = player.getSkills().getLevel(stat);
		struct.maxLevel = player.getSkills().getMaxStat(stat);
		struct.experience = player.getSkills().getExperience(stat);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STAT, struct, player);
        if (stat == com.openrsc.server.constants.Skill.PRAYER.id() && player.getConfig().WANT_MYWORLD) sendDerivedEquipmentStats(player);
	}

	public static void sendExperience(Player player, int stat) {
		ExperienceStruct struct = new ExperienceStruct();
		struct.statId = stat;
		struct.experience = player.getSkills().getExperience(stat);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_EXPERIENCE, struct, player);
	}

	public static void sendExperienceToggle(Player player) {
		ExperienceToggleStruct struct = new ExperienceToggleStruct();
		struct.isExperienceFrozen = player.isExperienceFrozen() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_EXPERIENCE_TOGGLE, struct, player);
	}

	/**
	 * Updates the users stats
	 */
	public static void sendStats(Player player) {
		StatInfoStruct struct = new StatInfoStruct();
		int skillCount = player.getWorld().getServer().getConstants().getSkills().getSkillsCount();
		for (int i = 0; i < skillCount; i++) {
			int lvl = player.getSkills().getLevel(i);
			switch (player.getWorld().getServer().getConstants().getSkills().getSkillName(i)) {
				case "Melee":
				case "Attack":
					struct.currentAttack = lvl;
					break;
				case "Defense":
					struct.currentDefense = lvl;
					break;
				case "Strength":
					struct.currentStrength = lvl;
					break;
				case "Hits":
					struct.currentHits = lvl;
					break;
				case "Ranged":
					struct.currentRanged = lvl;
					break;
				case "PrayGood":
					struct.currentPrayGood = lvl;
					break;
				case "PrayEvil":
					struct.currentPrayEvil = lvl;
					break;
				case "Prayer":
					struct.currentPrayer = lvl;
					break;
				case "GoodMagic":
					struct.currentGoodMagic = lvl;
					break;
				case "EvilMagic":
					struct.currentEvilMagic = lvl;
					break;
				case "Magic":
					struct.currentMagic = lvl;
					break;
				case "Cooking":
					struct.currentCooking = lvl;
					break;
				case "Woodcut":
				case "Woodcutting":
					struct.currentWoodcutting = lvl;
					break;
				case "Fletching":
					struct.currentFletching = lvl;
					break;
				case "Fishing":
					struct.currentFishing = lvl;
					break;
				case "Firemaking":
					struct.currentFiremaking = lvl;
					break;
				case "Crafting":
					struct.currentCrafting = lvl;
					break;
				case "Smithing":
					struct.currentSmithing = lvl;
					break;
				case "Mining":
					struct.currentMining = lvl;
					break;
				case "Herblaw":
					struct.currentHerblaw = lvl;
					break;
				case "Agility":
					struct.currentAgility = lvl;
					break;
				case "Thieving":
					struct.currentThieving = lvl;
					break;
				case "Magecraft":
				case "Enchanting":
				case "Runecraft":
					struct.currentRunecrafting = lvl;
					break;
				case "Harvesting":
					struct.currentHarvesting = lvl;
					break;
				case "Summoning":
					struct.currentSummoning = lvl;
					break;
				case "Blessing":
					struct.currentBlessing = lvl;
					break;
				case "Influence":
					struct.currentInfluence = lvl;
					break;
				case "Tailoring":
					struct.currentTailoring = lvl;
					break;
			}
		}

		for (int i = 0; i < skillCount; i++) {
			int lvl = player.getSkills().getMaxStat(i);
			switch (player.getWorld().getServer().getConstants().getSkills().getSkillName(i)) {
				case "Melee":
				case "Attack":
					struct.maxAttack = lvl;
					break;
				case "Defense":
					struct.maxDefense = lvl;
					break;
				case "Strength":
					struct.maxStrength = lvl;
					break;
				case "Hits":
					struct.maxHits = lvl;
					break;
				case "Ranged":
					struct.maxRanged = lvl;
					break;
				case "PrayGood":
					struct.maxPrayGood = lvl;
					break;
				case "PrayEvil":
					struct.maxPrayEvil = lvl;
					break;
				case "Prayer":
					struct.maxPrayer = lvl;
					break;
				case "GoodMagic":
					struct.maxGoodMagic = lvl;
					break;
				case "EvilMagic":
					struct.maxEvilMagic = lvl;
					break;
				case "Magic":
					struct.maxMagic = lvl;
					break;
				case "Cooking":
					struct.maxCooking = lvl;
					break;
				case "Woodcut":
				case "Woodcutting":
					struct.maxWoodcutting = lvl;
					break;
				case "Fletching":
					struct.maxFletching = lvl;
					break;
				case "Fishing":
					struct.maxFishing = lvl;
					break;
				case "Firemaking":
					struct.maxFiremaking = lvl;
					break;
				case "Crafting":
					struct.maxCrafting = lvl;
					break;
				case "Smithing":
					struct.maxSmithing = lvl;
					break;
				case "Mining":
					struct.maxMining = lvl;
					break;
				case "Herblaw":
					struct.maxHerblaw = lvl;
					break;
				case "Agility":
					struct.maxAgility = lvl;
					break;
				case "Thieving":
					struct.maxThieving = lvl;
					break;
				case "Magecraft":
				case "Enchanting":
				case "Runecraft":
					struct.maxRunecrafting = lvl;
					break;
				case "Harvesting":
					struct.maxHarvesting = lvl;
					break;
				case "Summoning":
					struct.maxSummoning = lvl;
					break;
				case "Blessing":
					struct.maxBlessing = lvl;
					break;
				case "Influence":
					struct.maxInfluence = lvl;
					break;
				case "Tailoring":
					struct.maxTailoring = lvl;
					break;
			}
		}

		for (int i = 0; i < skillCount; i++) {
			int exp = player.getSkills().getExperience(i);
			switch (player.getWorld().getServer().getConstants().getSkills().getSkillName(i)) {
				case "Melee":
				case "Attack":
					struct.experienceAttack = exp;
					break;
				case "Defense":
					struct.experienceDefense = exp;
					break;
				case "Strength":
					struct.experienceStrength = exp;
					break;
				case "Hits":
					struct.experienceHits = exp;
					break;
				case "Ranged":
					struct.experienceRanged = exp;
					break;
				case "PrayGood":
					struct.experiencePrayGood = exp;
					break;
				case "PrayEvil":
					struct.experiencePrayEvil = exp;
					break;
				case "Prayer":
					struct.experiencePrayer = exp;
					break;
				case "GoodMagic":
					struct.experienceGoodMagic= exp;
					break;
				case "EvilMagic":
					struct.experienceEvilMagic = exp;
					break;
				case "Magic":
					struct.experienceMagic = exp;
					break;
				case "Cooking":
					struct.experienceCooking = exp;
					break;
				case "Woodcut":
				case "Woodcutting":
					struct.experienceWoodcutting = exp;
					break;
				case "Fletching":
					struct.experienceFletching = exp;
					break;
				case "Fishing":
					struct.experienceFishing = exp;
					break;
				case "Firemaking":
					struct.experienceFiremaking = exp;
					break;
				case "Crafting":
					struct.experienceCrafting = exp;
					break;
				case "Smithing":
					struct.experienceSmithing = exp;
					break;
				case "Mining":
					struct.experienceMining = exp;
					break;
				case "Herblaw":
					struct.experienceHerblaw = exp;
					break;
				case "Agility":
					struct.experienceAgility = exp;
					break;
				case "Thieving":
					struct.experienceThieving = exp;
					break;
				case "Magecraft":
				case "Enchanting":
				case "Runecraft":
					struct.experienceRunecrafting = exp;
					break;
				case "Harvesting":
					struct.experienceHarvesting = exp;
					break;
				case "Summoning":
					struct.experienceSummoning = exp;
					break;
				case "Blessing":
					struct.experienceBlessing = exp;
					break;
				case "Influence":
					struct.experienceInfluence = exp;
					break;
				case "Tailoring":
					struct.experienceTailoring = exp;
					break;
			}
		}

		int questPoints = player.getQuestPoints();
		struct.questPoints = questPoints;

		struct.hasPrayDrain = !player.getConfig().LACKS_PRAYERS;

		// computed for compat if retro client on modern world
		struct.useInfluence = player.getConfig().INFLUENCE_INSTEAD_QP;
		int computedInfluence = DataConversions.questPointsToInfluence(questPoints, player.getConfig().PLAYER_LEVEL_LIMIT);
		struct.computedInfluence = computedInfluence;
		struct.computedExperienceInfluence = player.getSkills().experienceForLevel(computedInfluence);

		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATS, struct, player);
	}

	public static void sendTeleBubble(Player player, int x, int y, boolean grab) {
		TeleBubbleStruct struct = new TeleBubbleStruct();
		struct.isGrab = grab ? 1 : 0; // 1 for telegrab/Iban's magic; 0 for teleportation
		struct.localPoint = new Point(x - player.getX(), y - player.getY());
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BUBBLE, struct, player);
	}

	public static void sendSecondTradeScreen(Player player) {
		Player with = player.getTrade().getTradeRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}

		boolean bothPlayersSupportAllItems = true;
		int unhandledItemId = 0;

		TradeConfirmStruct struct = new TradeConfirmStruct();
		struct.targetPlayer = with.getUsername();

		int tradedSize, i;
		tradedSize = with.getTrade().getTradeOffer().getItems().size();
		struct.opponentTradeCount = tradedSize;
		struct.opponentCatalogIDs = new int[tradedSize];
		struct.opponentAmounts = new int[tradedSize];
		struct.theirs = new com.openrsc.server.model.container.ItemCharges[tradedSize];
		if (player.getConfig().WANT_BANK_NOTES && player.isUsingCustomClient()) {
			struct.opponentNoted = new int[tradedSize];
		}
		i = 0;
		for (Item item : with.getTrade().getTradeOffer().getItems()) {
			struct.opponentCatalogIDs[i] = item.getCatalogId();
			if (item.getNoted() && !player.isUsingCustomClient()) {
				String itemName = item.getDef(player.getWorld()).getName();
				player.playerServerMessage(MessageType.QUEST,
					String.format("@ran@Please Confirm: @whi@Other player is offering @gre@%d @yel@%s", item.getAmount(), itemName));
			}
			if (struct.opponentNoted != null) {
				struct.opponentNoted[i] = item.getNoted() ? 1 : 0;
			}
			struct.opponentAmounts[i] = item.getAmount();
			struct.theirs[i] = item.getItemStatus().getCharges();
			i++;
		}

		tradedSize = player.getTrade().getTradeOffer().getItems().size();
		struct.myCount = tradedSize;
		struct.myCatalogIDs = new int[tradedSize];
		struct.myAmounts = new int[tradedSize];
		struct.mine = new com.openrsc.server.model.container.ItemCharges[tradedSize];
		struct.sourceSlots = new int[tradedSize];
		struct.revision = player.getTrade().revision();
		if (player.getConfig().WANT_BANK_NOTES) {
			struct.myNoted = new int[tradedSize];
		}
		i = 0;
		for (Item item : player.getTrade().getTradeOffer().getItems()) {
			struct.myCatalogIDs[i] = item.getCatalogId();
			if (item.getCatalogId() > player.getClientLimitations().maxItemId || item.getCatalogId() > with.getClientLimitations().maxItemId) {
				bothPlayersSupportAllItems = false;
				unhandledItemId = item.getCatalogId();
				break;
			}
			if (struct.myNoted != null) {
				struct.myNoted[i] = item.getNoted() ? 1 : 0;
			}
			struct.myAmounts[i] = item.getAmount();
			struct.mine[i] = item.getItemStatus().getCharges();
			if (struct.revision != 0) struct.sourceSlots[i] = player.getTrade().selections().slot(i);
			i++;
		}
		if (bothPlayersSupportAllItems) {
			tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_OPEN_CONFIRM, struct, player);
		} else {
			// an unsupported catalog id was received by an outdated or authentic client
			sendMessage(player, String.format("At least one player cannot handle item ID %s", unhandledItemId));
			sendMessage(with, String.format("At least one player cannot handle item ID %s", unhandledItemId));
			player.getTrade().setTradeActive(false);
			with.getTrade().setTradeActive(false);
			sendTradeWindowClose(player);
			sendTradeWindowClose(with);
		}
	}

	public static void sendTradeAcceptUpdate(Player player) {
		Player with = player.getTrade().getTradeRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		TradeAcceptStruct struct = new TradeAcceptStruct();
		struct.accepted = with.getTrade().isTradeAccepted() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_OTHER_ACCEPTED, struct, player);
	}

	// authentically, this function is only called to confirm cancellation of previous trade acceptance (new items added)
	public static void sendOwnTradeAcceptUpdate(Player player) {
		Player with = player.getTrade().getTradeRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		TradeAcceptStruct struct = new TradeAcceptStruct();
		struct.accepted = player.getTrade().isTradeAccepted() ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_ACCEPTED, struct, player);
	}

	public static void sendTradeItems(Player player) {
		Player with = player.getTrade().getTradeRecipient();
		if (com.openrsc.server.database.ItemChargeStorage.ENABLED && player.getTrade().revision() == 0) return;
		if (with == null) { // This shouldn't happen
			return;
		}
		TradeTransactionStruct struct = new TradeTransactionStruct();
		List<Item> items = with.getTrade().getTradeOffer().getItems();
		int tradedSize, i;
		synchronized(items) {
			tradedSize = items.size();
			struct.opponentTradeCount = tradedSize;
			struct.opponentCatalogIDs = new int[tradedSize];
			struct.opponentAmounts = new int[tradedSize];
			struct.theirs = new com.openrsc.server.model.container.ItemCharges[tradedSize];
			if (player.getConfig().WANT_BANK_NOTES) {
				struct.opponentNoted = new int[tradedSize];
			}
			i = 0;
			for (Item item : items) {
				struct.opponentCatalogIDs[i] = item.getSafeItemId(player);
				if (item.getNoted() && !player.isUsingCustomClient()) {
					String itemName = item.getDef(player.getWorld()).getName();
					player.playerServerMessage(MessageType.QUEST,
						String.format("@whi@Other player offered @gre@%d @yel@%s", item.getAmount(), itemName));
				}
				if (struct.opponentNoted != null) {
					struct.opponentNoted[i] = item.getNoted() ? 1 : 0;
				}
				struct.opponentAmounts[i] = item.getAmount();
				struct.theirs[i] = item.getItemStatus().getCharges();
				i++;
			}
		}

		items = player.getTrade().getTradeOffer().getItems();
		synchronized (items) {
			tradedSize = items.size();
			struct.myCount = tradedSize;
			struct.myCatalogIDs = new int[tradedSize];
			struct.myAmounts = new int[tradedSize];
			struct.mine = new com.openrsc.server.model.container.ItemCharges[tradedSize];
			struct.sourceSlots = new int[tradedSize];
			struct.revision = player.getTrade().revision();
			if (player.getConfig().WANT_BANK_NOTES) {
				struct.myNoted = new int[tradedSize];
			}
			i = 0;
			for (Item item : items) {
				struct.myCatalogIDs[i] = item.getCatalogId();
				if (struct.myNoted != null) {
					struct.myNoted[i] = item.getNoted() ? 1 : 0;
				}
				struct.myAmounts[i] = item.getAmount();
				struct.mine[i] = item.getItemStatus().getCharges();
				if (struct.revision != 0) struct.sourceSlots[i] = player.getTrade().selections().slot(i);
				i++;
			}
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_OTHER_ITEMS, struct, player);
	}

	public static void sendTradeWindowClose(Player player) {
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_CLOSE, struct, player);
	}

	public static void sendTradeWindowOpen(Player player) {
		Player with = player.getTrade().getTradeRecipient();
		if (with == null) { // This shouldn't happen
			return;
		}
		TradeShowWindowStruct struct = new TradeShowWindowStruct();
		struct.serverIndex = with.getIndex();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_TRADE_WINDOW, struct, player);
	}

	public static void sendInventoryUpdateItem(Player player, int slot) {
		if (isRetroClient(player)) {
			// doesn't have the ability to update per item & must send entire inventory
			sendInventory(player);
		} else {
			Inventory inventory = player.getCarriedItems().getInventory();
			InventoryUpdateStruct struct = new InventoryUpdateStruct();
			struct.slot = slot;
			synchronized (inventory.getItems()) {
				Item item = inventory.get(slot);
				if (item == null) {
					sendRemoveItem(player, slot);
					return;
				}
				if (player.getAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, false)) {
					struct.displaySlot = inventory.displaySlots()[slot];
				}
				struct.balances = item.getItemStatus().getCharges();
				struct.catalogID = item.getSafeItemId(player);
				struct.wielded = item.isWielded() ? 1 : 0;
				struct.noted = item.getNoted() ? 1 : 0;
				struct.amount = item.getDef(player.getWorld()).isStackable() || item.getNoted() ?
					displayableStack(player, item.getAmount()) : 0;
			}
			tryFinalizeAndSendPacket(OpcodeOut.SEND_INVENTORY_UPDATEITEM, struct, player);
		}
	}

	private static int displayableStack(Player player, int amount) {
		final int MAXSTACK = !player.getConfig().SHORT_MAX_STACKS ? Integer.MAX_VALUE : (Short.MAX_VALUE - Short.MIN_VALUE);
		return Math.min(amount, MAXSTACK);
	}

	public static void sendWakeUp(Player player, boolean success, boolean silent) {
		if (!silent) {
			if (success) {
				player.handleWakeup();
				sendMessage(player, "You wake up - feeling refreshed");
			} else {
				sendMessage(player, "You are unexpectedly awoken! You still feel tired");
			}
		}
		player.setSleeping(false);
		NoPayloadStruct struct = new NoPayloadStruct();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STOPSLEEP, struct, player);
	}

	/**
	 * Sent when the user changes coords incase they moved up/down a level
	 */
	public static WorldInfoStruct buildWorldInfo(Player player) {
		WorldInfoStruct struct = new WorldInfoStruct();
		struct.serverIndex = player.getIndex();
		struct.planeWidth = 2304;
		struct.planeHeight = 1776;
		struct.planeFloor = player.isLayeredLocationAuthorityEnabled()
			? LayeredCompatibilityPointAdapter.clientPresentationPlane(
				player.getLayeredLocation())
			: Formulae.getHeight(player.getLocation());
		struct.distanceBetweenFloors = 944;
		return struct;
	}

    public static void sendWorldInfo(Player player){tryFinalizeAndSendPacket(OpcodeOut.SEND_WORLD_INFO,buildWorldInfo(player),player);}

	public static void sendWorldTime(Player player) {
		if (!player.isUsingCustomClient()) {
			return;
		}
		WorldDayNightClock clock = player.getWorld().getServer().getWorldDayNightClock();
		WorldTimeStruct struct = new WorldTimeStruct();
		struct.cycleMillis = clock.getCycleMillis();
		struct.currentCycleMillis = clock.getCurrentCycleMillis();
		struct.rateMultiplier = clock.getRateMultiplier();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_WORLD_TIME, struct, player);
	}

	/**
	 * Show the bank window
	 */
	public static void showBank(Player player) {
		// Slot IDs, tab memberships, gap masks and charges describe the same stock.
		Bank bank = player.getBank();
		BankStruct snapshot;
		synchronized (bank.getItems()) {
			snapshot = bankSnapshot(player, bank);
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_OPEN, snapshot, player);
	}

	private static BankStruct bankSnapshot(Player player, Bank bank) {
		final boolean includePins = player.isUsingCustomClient()
			&& player.getConfig().WANT_CUSTOM_BANKS
			&& player.getClientLimitations().supportsBankItemPinning;
		final List<Bank.DisplaySlot> displaySlots = includePins
			? bank.getDisplaySlots() : Collections.emptyList();
		int itemsInBank = includePins ? displaySlots.size() : bank.size();
		if (!player.isUsingCustomClient()) {
			if ((player.getWorld().getServer().getConfig().MEMBER_WORLD && itemsInBank > 192) ||
				(!player.getWorld().getServer().getConfig().MEMBER_WORLD && itemsInBank > 48)) {
				sendMessage(player, "Warning: Unable to display all items in bank!");
			}
			// If bank is filled to page 4 and bank size reports supporting more than 4 pages
			if (itemsInBank > (192 - 48) && player.getWorld().getMaxBankSize() > 192) {
				sendMessage(player, "Warning: Bank is unauthentically large. Deposited items may not be visible to be withdrawn!");
			}
		}

		BankStruct struct = new BankStruct();
		struct.itemsStoredSize = itemsInBank;
		struct.maxBankSize = player.getWorld().getMaxBankSize();
		struct.catalogIDs = new int[itemsInBank];
		struct.amount = new int[itemsInBank];
		struct.includesPinMetadata = includePins;
		if (bank.supportsItemTabs()) {
			struct.itemTabs = bank.itemTabMemberships(displaySlots);
			struct.activeItemTab = bank.activeItemTab();
			struct.tabSorts = bank.tabSorts();
			struct.tabGaps = bank.tabGaps();
			if (com.openrsc.server.database.ItemChargeStorage.ENABLED && struct.tabGaps != null) {
				struct.balances = new java.util.LinkedHashMap<>();
				for (int slot = 0; slot < displaySlots.size(); slot++) {
					Item held = displaySlots.get(slot).getItem();
					if (held != null && held.hasCharges()) struct.balances.put(slot, held.getItemStatus().getCharges());
				}
			}
		} else if (player.getAttribute(BankFilterTabs.CLIENT_ATTRIBUTE, false)) {
			struct.filterTabs = BankFilterTabs.load(player.getCache());
		}
		struct.pinned = new boolean[itemsInBank];
		if (includePins) {
			for (int i = 0; i < displaySlots.size(); i++) {
				final Bank.DisplaySlot slot = displaySlots.get(i);
				struct.catalogIDs[i] = slot.getItem() == null
					? slot.getCatalogId() : slot.getItem().getSafeItemId(player);
				struct.amount[i] = slot.getAmount();
				struct.pinned[i] = slot.isPinned();
			}
		} else {
			int i = 0;
			for (Item item : bank.getItems()) {
				struct.catalogIDs[i] = item.getSafeItemId(player);
				struct.amount[i] = item.getAmount();
				i++;
			}
		}
		return struct;
	}

	public static void showBankOther(Player player, List<Item> bank) {
		int itemsInBank = bank.size();
		if (!player.isUsingCustomClient()) {
			if ((player.getWorld().getServer().getConfig().MEMBER_WORLD && itemsInBank > 192) ||
				(!player.getWorld().getServer().getConfig().MEMBER_WORLD && itemsInBank > 48)) {
				sendMessage(player, "Warning: Unable to display all items in bank!");
			}
			// If bank is filled to page 4 and bank size reports supporting more than 4 pages
			if (itemsInBank > (192 - 48) && player.getWorld().getMaxBankSize() > 192) {
				sendMessage(player, "Warning: Bank is unauthentically large. Deposited items may not be visible to be withdrawn!");
			}
		}

		BankStruct struct = new BankStruct();
		struct.itemsStoredSize = itemsInBank;
		struct.maxBankSize = player.getWorld().getMaxBankSize();
		struct.catalogIDs = new int[itemsInBank];
		struct.amount = new int[itemsInBank];
		struct.includesPinMetadata = player.isUsingCustomClient()
			&& player.getConfig().WANT_CUSTOM_BANKS
			&& player.getClientLimitations().supportsBankItemPinning;
		struct.pinned = new boolean[itemsInBank];

		int i = 0;
		for (Item item : bank) {
			struct.catalogIDs[i] = item.getSafeItemId(player);
			struct.amount[i] = item.getAmount();
			i++;
		}

		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_OPEN, struct, player);

	}

	public static void showShop(Player player, Shop shop) {
		ShopStruct struct = new ShopStruct();
		int playerMaxId = player.isUsingCustomClient() ? ItemId.NOTHING.id() : player.getClientLimitations().maxItemId;
		int worldMaxId = player.getConfig().RESTRICT_ITEM_ID;
		int maxId = Integer.compareUnsigned(playerMaxId, worldMaxId) <= 0 ? playerMaxId : worldMaxId;
		int shopSize = shop.getFilteredSize(maxId);
		struct.itemsStockSize = shopSize;
		struct.isGeneralStore = shop.isGeneral() ? 1 : 0;
		struct.sellModifier = shop.getSellModifier();
		struct.buyModifier = shop.getBuyModifier();
		struct.stockSensitivity = shop.getPriceModifier(); // This is how much being over/understock affects the price
		struct.catalogIDs = new int[shopSize];
		struct.amount = new int[shopSize];
		struct.baseAmount = new int[shopSize];
		struct.price = new int[shopSize];
		if (player.getAttribute(ProductionTabs.SHOP_CLIENT_ATTRIBUTE, false)) {
			struct.displayCategories = new String[shopSize];
		}

		int idx = 0;
		for (int i = 0; i < shop.getShopSize(); i++) {
			Item item = shop.getShopItem(i);
			if (maxId > ItemId.NOTHING.id() && item.getCatalogId() > maxId)
				continue;
			struct.catalogIDs[idx] = item.getSafeItemId(player);
			struct.amount[idx] = item.getAmount();
			if (struct.displayCategories != null) {
				struct.displayCategories[idx] = shop.getDisplayCategory(item.getCatalogId());
			}
			struct.baseAmount[idx] = shop.getStock(item.getCatalogId());
			struct.price[idx] = 0; // TODO: get from shop list for early protocols??
			idx++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SHOP_OPEN, struct, player);
	}

	/**
	 * Instructs modern rsc clients to start system update timer
	 */
	public static void sendSystemUpdateTimer(Player player, int seconds) {
		SystemUpdateStruct struct = new SystemUpdateStruct();
		struct.seconds = seconds;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_SYSTEM_UPDATE, struct, player);
	}

	/**
	 * Sends the elixir timer
	 */
	public static void sendElixirTimer(Player player, int seconds) {
		if (!player.getConfig().WANT_EXPERIENCE_ELIXIRS) return;

		ElixirUpdateStruct struct = new ElixirUpdateStruct();
		struct.timeSeconds = seconds;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_ELIXIR, struct, player);
	}

	/**
	 * Replaces the custom client's bounded active-potion snapshot. The server
	 * remains authoritative for identity and expiry; the client only counts the
	 * supplied remaining seconds down for presentation.
	 */
	public static void sendActivePotionEffects(Player player) {
        com.openrsc.server.content.cleric.runtime.ClericTimedEffectRuntime.refreshDerivedDefense(player);
		if (!player.isUsingCustomClient()) {
			return;
		}

		List<ActiveStatusEntry> statuses = new ArrayList<ActiveStatusEntry>(
			player.getActivePotionEffectStatuses());
		SemiTutorialIsland.appendPrayerPracticeStatus(player, statuses);
		ClericActiveStatusCollector.append(player, statuses);
		com.openrsc.server.content.monsterslayer.GiantFrogCombat.appendStatuses(player, statuses);
		com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.appendStatuses(player, statuses);
		com.openrsc.server.content.monsterslayer.CockatriceCombat.appendStatuses(player, statuses);
        com.openrsc.server.content.monsterslayer.StirgeCombat.appendStatuses(player, statuses);
        com.openrsc.server.content.monsterslayer.IceFiendCombat.appendStatuses(player, statuses);
		com.openrsc.server.content.monsterslayer.BansheeCombat.appendStatuses(player, statuses);
		com.openrsc.server.content.monsterslayer.TerrorDogCombat.appendStatuses(player, statuses);
		com.openrsc.server.content.monsterslayer.DarkBeastCombat.appendStatuses(player, statuses);
		ActiveStatusInventory inventory = ActiveStatusInventory.select(statuses);
		List<ActiveStatusEntry> visible = inventory.getVisible();
		ActivePotionEffectsStruct struct = new ActivePotionEffectsStruct();
		struct.count = visible.size();
		struct.totalCount = inventory.getTotalCount();
		struct.itemIds = new int[struct.count];
		struct.remainingSeconds = new int[struct.count];
		struct.identityKinds = new int[struct.count];
		struct.stableIdentities = new int[struct.count];
		struct.ranks = new int[struct.count];
		struct.counterKinds = new int[struct.count];
		struct.remainingCounters = new int[struct.count];
		for (int i = 0; i < struct.count; i++) {
			ActiveStatusEntry status = visible.get(i);
			struct.itemIds[i] = status.getIconItemId();
			struct.remainingSeconds[i] = status.getRemainingSeconds();
			struct.identityKinds[i] = status.getIdentityKind().getCode();
			struct.stableIdentities[i] = status.getStableIdentity();
			struct.ranks[i] = status.getRank();
			struct.counterKinds[i] = status.getCounterKind().getCode();
			struct.remainingCounters[i] = status.getRemainingCounter();
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_ACTIVE_POTION_EFFECTS, struct, player);
	}

	/** Sends authoritative Cleric display metadata only to the maintained client. */
	public static void sendClericSpellbook(Player player) {
        if (!com.openrsc.server.net.rsc.ClericBlessingContract.supports(player.getClientVersion())) {
			return;
		}
		ClericSpellbookStruct struct = new ClericSpellbookStruct();
		struct.schemaVersion = ClericSpellCatalog.SCHEMA_VERSION;
		struct.gameTickMilliseconds = player.getConfig().GAME_TICK;
		struct.definitions = ClericSpellCatalog.getAll().toArray(
			new ClericSpellDefinition[0]);
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLERIC_SPELLBOOK, struct, player);
	}

	/**
	 * Updates the id and amount of an item in the bank
	 */
	public static void updateBankItem(Player player, int slot, Item newId, int amount) {
		BankUpdateStruct struct = new BankUpdateStruct();
		struct.slot = slot;
		struct.catalogID = amount == 0 && player.isUsingCustomClient() ? 0 : newId.getCatalogId();
		struct.amount = amount;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_UPDATE, struct, player);
		/**
		 * TODO: Logg would like an actual fix for updating bank items in the future.
		 * Below is a quickfix to allow banks to update the bank screen when the bank has more than 256 items.
		 * This is very similar to how the bank updates when using the sort/insert features in Cabbage bank.
		 */
		boolean sendWholeBank = (player.getClientVersion() == 10009 || player.getClientVersion() == 10010 || player.getClientVersion() == 10011 || player.getClientVersion() == 10012 || player.getClientVersion() == 10013);
		if (player.getConfig().WANT_CUSTOM_BANKS && sendWholeBank) {
			showBank(player);
		}
	}

	public static void sendRemoveProgressBar(Player player) {
		ProgressBarStruct struct = new ProgressBarStruct();
		struct.interfaceId = 2;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, struct, player);
	}

	public static void sendProgressBar(Player player, int delay, int repeatFor) {
		// TODO: it could be cool to abuse a textbox for original clients, or send an NPC with a health bar. :-)
		ProgressBarStruct struct = new ProgressBarStruct();
		struct.interfaceId = 1;
		struct.delay = delay;
		struct.timesRepeat = repeatFor;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, struct, player);
	}

	public static void sendUpdateProgressBar(Player player, int repeatFor) {
		ProgressBarStruct struct = new ProgressBarStruct();
		struct.interfaceId = 3;
		struct.timesRepeat = repeatFor;  //where is this called from
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, struct, player);
	}

	public static void sendProductionProgressStart(Player player, int itemId, int total) {
		ProgressBarStruct progress = new ProgressBarStruct();
		progress.interfaceId = 6;
		progress.itemId = itemId;
		progress.timesRepeat = total;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, progress, player);
	}

	public static void sendProductionProgressUpdate(Player player, int completed) {
		ProgressBarStruct progress = new ProgressBarStruct();
		progress.interfaceId = 7;
		progress.timesRepeat = completed;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, progress, player);
	}

	public static void sendProductionProgressEnd(Player player) {
		ProgressBarStruct progress = new ProgressBarStruct();
		progress.interfaceId = 8;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, progress, player);
	}

	public static void sendProductionProgressStep(Player player, int durationMillis) {
		ProgressBarStruct progress = new ProgressBarStruct();
		progress.interfaceId = 9;
		progress.delay = durationMillis;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, progress, player);
	}

	public static void sendActionProgressBar(Player player, int itemId, int delayTicks) {
		ProgressBarStruct struct = new ProgressBarStruct();
		struct.interfaceId = 4;
		struct.itemId = itemId;
		struct.delay = Math.max(1, delayTicks) * player.getConfig().GAME_TICK;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, struct, player);
	}

	public static void sendRemoveActionProgressBar(Player player) {
		ProgressBarStruct struct = new ProgressBarStruct();
		struct.interfaceId = 5;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_STATUS_PROGRESS_BAR, struct, player);
	}

	public static void sendProgress(Player player, long repeated) {
		AuctionProgressStruct struct = new AuctionProgressStruct();
		struct.interfaceId = 0;
		struct.delay = 3;
		struct.timesRepeat = (int)repeated;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_AUCTION_PROGRESS, struct, player);
	}

	public static void sendBankPinInterface(Player player) {
		BankPinStruct struct = new BankPinStruct();
		struct.isOpen = 1;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_PIN_INTERFACE, struct, player);
	}

	public static void sendCloseBankPinInterface(Player player) {
		BankPinStruct struct = new BankPinStruct();
		struct.isOpen = 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_BANK_PIN_INTERFACE, struct, player);
	}

	public static void sendInputBox(Player player, String s) {
		if (!player.isUsingCustomClient()) {
			sendMessage(player, "@lre@Input Box not implemented for authentic clients.");
			sendMessage(player, "@lre@Server asked the following: @whi@" + s);
			return;
		}
		InputBoxStruct struct = new InputBoxStruct();
		struct.messagePrompt = s;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_INPUT_BOX, struct, player);
	}

	private static boolean shouldUseMyWorldStarterLoadout(Player player, boolean playerInTutorialLanding) {
		return player.getConfig().WANT_MYWORLD
			&& player.getConfig().ARRIVE_LUMBRIDGE
			&& !playerInTutorialLanding && !SemiTutorialIsland.hasStarted(player);
	}

	private static boolean addMissingMyWorldStarterBankItem(Player player, int itemId, int targetAmount) {
		final int currentAmount = player.getBank().countId(itemId);
		if (currentAmount < targetAmount) {
			return player.getBank().add(new Item(itemId, targetAmount - currentAmount), false);
		}
		return true;
	}

	private static void addMyWorldStarterLoadout(Player player, boolean includeInventoryItems) {
		if (includeInventoryItems) {
			player.getCarriedItems().getInventory().add(new Item(ItemId.TIN_SHORT_SWORD.id()), false);
			player.getCarriedItems().getInventory().add(new Item(ItemId.TIN_SQUARE_SHIELD.id()), false);
		}

		final Item[] bankItems = {
			new Item(ItemId.TIN_AXE.id()),
			new Item(ItemId.TIN_PICKAXE.id()),
			new Item(ItemId.SHEARS.id()),
			new Item(ItemId.FISHING_ROD.id()),
			new Item(ItemId.SHORTBOW.id()),
			new Item(ItemId.STAFF.id()),
			new Item(ItemId.AIR_RUNE.id(), 100),
			new Item(ItemId.WATER_RUNE.id(), 100),
			new Item(ItemId.EARTH_RUNE.id(), 100),
			new Item(ItemId.FIRE_RUNE.id(), 100),
			new Item(ItemId.MIND_RUNE.id(), 100),
			new Item(ItemId.LIFE_RUNE.id(), 100),
			new Item(ItemId.TIN_ARROWS.id(), 100),
			new Item(ItemId.TINDERBOX.id()),
			new Item(ItemId.HAMMER.id()),
			new Item(ItemId.CHISEL.id()),
			new Item(ItemId.KNIFE.id()),
			new Item(ItemId.NEEDLE.id()),
			new Item(ItemId.THREAD.id(), 100),
			new Item(ItemId.RING_MOULD.id()),
			new Item(ItemId.NECKLACE_MOULD.id()),
			new Item(MyWorldItemId.BANGLE_MOULD),
			new Item(ItemId.HOLY_SYMBOL_MOULD.id()),
			new Item(ItemId.CAKE_TIN.id()),
			new Item(ItemId.PIE_DISH.id()),
			new Item(ItemId.BOLT_MOULD.id()),
			new Item(ItemId.DART_MOULD.id()),
			new Item(ItemId.THROWING_KNIFE_MOULD.id()),
			new Item(ItemId.ARROWHEAD_MOULD.id()),
			new Item(ItemId.SHURIKEN_MOULD.id()),
			new Item(ItemId.COINS.id(), 500),
		};

		boolean addedAllBankItems = true;
		for (Item item : bankItems) {
			addedAllBankItems &= addMissingMyWorldStarterBankItem(player, item.getCatalogId(), item.getAmount());
		}
		if (addedAllBankItems) {
			player.getCache().store(MYWORLD_STARTER_BANK_CACHE_KEY, true);
		}
	}

	private static void ensureMyWorldStarterLoadout(Player player, boolean playerInTutorialLanding, boolean includeInventoryItems) {
		if (shouldUseMyWorldStarterLoadout(player, playerInTutorialLanding)
			&& !player.getCache().hasKey(MYWORLD_STARTER_BANK_CACHE_KEY)) {
			addMyWorldStarterLoadout(player, includeInventoryItems);
		}
	}

	static void sendLogin(Player player) {
		try {
			if (player.getWorld().registerPlayer(player)) {
                sendPrivacySettings(player);
                sendMessage(player, null,  MessageType.QUEST, "Welcome to " + player.getConfig().SERVER_NAME + "!", 0, null);

				if (HolidayDropEvent.isOccurring(player)) {
				    sendMessage(player, null, MessageType.QUEST, "@mag@There is a Holiday Drop Event going on now! Type @gre@::drop@mag@ for more information.", 0, null);
                }

                sendGameSettings(player);
				sendWorldInfo(player);
                sendQuestInfo(player);
                sendPlayerOnTutorial(player);
                sendLoginBox(player);
                String rechargeNotice = com.openrsc.server.database.ItemChargeMigration.NOTICE;
                if (com.openrsc.server.database.ItemChargeStorage.ENABLED && player.getCache().hasKey(rechargeNotice)) {
                    player.message("@yel@Item Charges Updated");
                    player.message("Charges now stay with your equipment when you trade it.");
                    player.message("We've fully recharged your existing rechargeable equipment as a complimentary upgrade!");
                    player.getCache().remove(rechargeNotice);
                }

				sendPlayerOnBlackHole(player);
				sendUnlockedAppearances(player);

				final boolean playerInTutorialLanding = player.getLocation().inTutorialLanding();
				final boolean firstLogin = player.getLastLogin() == 0L;
				final boolean pendingTutorialAppearance = player.isChangingAppearance()
					|| player.getCache().hasKey("tutorial_appearance");

				if (firstLogin || pendingTutorialAppearance) {
					player.getCache().store("tutorial_appearance", false);

					sendAppearanceScreen(player);
				}

				if (firstLogin) {
					if (shouldUseMyWorldStarterLoadout(player, playerInTutorialLanding)) {
						addMyWorldStarterLoadout(player, true);
					} else if (!player.getConfig().USES_CLASSES && !SemiTutorialIsland.hasStarted(player)) {
						if (player.getConfig().WANT_OPENPK_POINTS) {
							for (Item item : player.getWorld().getServer().getConstants().OPENPK_STARTER_ITEMS) {
								player.getCarriedItems().getInventory().add(item, false);
							}
						} else {
							for (int itemId : player.getWorld().getServer().getConstants().STARTER_ITEMS) {
								Item i = new Item(itemId);
								player.getCarriedItems().getInventory().add(i, false);
							}
						}
					}
					//Block PK chat by default.
					player.getCache().set("setting_block_global", 3);
				}
				ensureMyWorldStarterLoadout(player, playerInTutorialLanding, false);

                sendInventory(player);
                player.checkEquipment();

                sendStats(player);
                sendEquipmentStats(player);
                Summoning.syncArmorSummon(player);
                sendPrayerBook(player, player.getPrayerBook());
                sendPrayers(player, player.getPrayers().getActivePrayers());
                sendFatigue(player);

                if (player.getCache().hasKey("openpk_points") && player.getCache().getLong("openpk_points") > 0) {
                	player.setOpenPkPoints(player.getCache().getLong("openpk_points"));
				}

				player.getWorld().getServer().getGameUpdater().sendUpdatePackets(player);
				// long timeTillShutdown = player.getWorld().getServer().getTimeUntilShutdown();
				// if (timeTillShutdown > -1)
				//	sendSystemUpdateTimer(player, (int)(timeTillShutdown / 1000));

				int elixir = player.getElixir();
				if (elixir > -1)
					sendElixirTimer(player, player.getElixir());
				sendClericSpellbook(player);
				sendActivePotionEffects(player);

				sendWakeUp(player, false, true);

				if (firstLogin && SemiTutorialIsland.active(player)) {
					sendBox(player, "@yel@Welcome to Spoiled Milk.% %@whi@Follow the dock to meet the Island Curator.", true);
				} else if (playerInTutorialLanding) {
					sendBox(player, "@gre@Welcome to the " + player.getConfig().SERVER_NAME + " tutorial.% %Most actions are performed with the mouse. To walk around left click on the ground where you want to walk. To interact with something, first move your mouse pointer over it. Then left click or right click to perform different actions% %Try left clicking on one of the guides to talk to her. She will tell you more about how to play", true);
				}

				sendNpcKills(player);

				sendCombatStyle(player);
				sendIronManMode(player);

				if (player.getConfig().WANT_BANK_PRESETS)
					sendBankPresets(player);

				if (!player.getConfig().WANT_FATIGUE)
					sendExperienceToggle(player);

				/*if (!getServer().getConfig().MEMBER_WORLD) {
					p.unwieldMembersItems();
				}*/

				if (!player.getLocation().inWilderness()) {
					if (player.getConfig().SPAWN_AUCTION_NPCS) {
						player.getWorld().getMarket().addCollectableItemsNotificationTask(player);
					}
				}

				//AchievementSystem.achievementListGUI(p);
				sendFriendList(player);
				sendIgnoreList(player);
			} else {
				LOGGER.info("Send Login, Failed: " + player.getUsername());
				player.getChannel().close();
			}
		} catch (Throwable e) {
			LOGGER.error("Exception during ActionSender sendLogin()", e);
		}
	}

	public static void sendReleasedNameExplanation(Player player, UsernameChangeType changeType) {
		if (changeType == UsernameChangeType.RELEASED) {
			player.playerServerMessage(MessageType.QUEST, "@cya@Your account was deemed inactive and the name claimed by someone else.");
			player.playerServerMessage(MessageType.QUEST, "@cya@Your username is now @ora@" + player.getUsername() + "@cya@ but can be changed with @mag@::rename");
			player.playerServerMessage(MessageType.QUEST, "@cya@Log in with your new username to stop receiving this message.");
		}
		if (changeType == UsernameChangeType.INAPPROPRIATE) {
			player.playerServerMessage(MessageType.QUEST, "@cya@Your account name was deemed inappropriate and has been changed.");
			player.playerServerMessage(MessageType.QUEST, "@cya@Your username is now @ora@" + player.getUsername() + "@cya@ but can be changed with @mag@::rename");
			player.playerServerMessage(MessageType.QUEST, "@cya@Log in with your new username to stop receiving this message.");
		}
	}

	public static void sendOnlineList(Player player, ArrayList<Player> players, ArrayList<String> locations,
									  boolean retroClientListsAll, boolean sidebar) {
		int online = players.size();
	    if (!player.isUsingCustomClient()) {
			if (player.getClientLimitations().supportsMessageBox) {
				StringBuilder onlinePlayers = new StringBuilder(String.format("@lre@Players online @gre@(%d) %%", online));
				for (int i = 0; i < players.size(); i++) {
					onlinePlayers.append("@whi@");
					onlinePlayers.append(players.get(i).getUsername());
					if (locations.get(i).length() > 0) {
						onlinePlayers.append(" @yel@(");
						onlinePlayers.append(locations.get(i));
						onlinePlayers.append(")");
					}
					if (i + 1 != players.size()) {
						onlinePlayers.append(" @mag@; ");
					}
				}

				ActionSender.sendBox(player, onlinePlayers.toString(), true);
			} else {
				// Client is older than 2002-01-29. Fallback to game messages.
				player.playerServerMessage(MessageType.QUEST, "@lre@Players online @gre@(" +  online + ")");
				int playerLimit = 20;
				if (!retroClientListsAll && players.size() > playerLimit) {
					player.playerServerMessage(MessageType.QUEST, "@red@Warning: @whi@Player list has been truncated due to too many players online.");
					player.playerServerMessage(MessageType.QUEST, "Visit the onlinelist of your server on the web to see the full list,");
					player.playerServerMessage(MessageType.QUEST, "or use the command @mag@::onlinelist all");
				}
				int playersToList = Math.min(players.size(), retroClientListsAll ? EntityList.DEFAULT_CAPACITY : playerLimit);
				int messagesSent = 0;

				StringBuilder onlinePlayers = new StringBuilder();
				int colorLength = 0;
				for (int i = 0; i < playersToList; i++) {
					onlinePlayers.append("@whi@");
					colorLength += 5;
					onlinePlayers.append(players.get(i).getUsername());
					if (i + 1 != players.size()) {
						onlinePlayers.append(" @mag@; ");
						colorLength += 5;
					}
					if (onlinePlayers.length() - colorLength > 70) {
						player.playerServerMessage(MessageType.QUEST, onlinePlayers.toString());
						colorLength = 0;
						onlinePlayers = new StringBuilder();
						messagesSent++;
					}
				}
				if (onlinePlayers.length() > 0) {
					player.playerServerMessage(MessageType.QUEST, onlinePlayers.toString());
					messagesSent++;
				}
				if (messagesSent > 4) {
					player.playerServerMessage(MessageType.QUEST, "@lre@Listed all @gre@(" +  online + ")@lre@ players online.");
				}
			}
        } else {
			OnlineListStruct struct = new OnlineListStruct();
			struct.sidebar = sidebar;
			struct.numberOnline = online;
			int count = players.size();
			struct.playerCount = count;
			struct.name = new String[count];
			struct.icon = new int[count];
			struct.location = new String[count];

			for (int i = 0; i < players.size(); i++) {
				Player friend = players.get(i);
				struct.name[i] = friend.getUsername();
				struct.icon[i] = friend.getIcon();
				struct.location[i] = locations.get(i);
			}

			tryFinalizeAndSendPacket(OpcodeOut.SEND_ONLINE_LIST, struct, player);
        }
	}

	public static void sendHiscores(Player player, int skillId, int ownRank, int ownLevel, long ownExperience, HiscoreEntry[] entries) {
		if (!player.isUsingCustomClient()) {
			return;
		}

		HiscoresStruct struct = new HiscoresStruct();
		struct.skillId = skillId;
		struct.ownRank = ownRank;
		struct.ownLevel = ownLevel;
		struct.ownExperience = ownExperience;
		struct.ownListIndex = 255;
		int count = Math.min(entries.length, 100);
		struct.count = count;
		struct.names = new String[count];
		struct.levels = new int[count];
		struct.experiences = new long[count];
		for (int i = 0; i < count; i++) {
			struct.names[i] = entries[i].username;
			struct.levels[i] = entries[i].level;
			struct.experiences[i] = entries[i].experience;
			if (struct.ownListIndex == 255 && entries[i].username != null
				&& entries[i].username.equalsIgnoreCase(player.getUsername())) {
				struct.ownListIndex = i;
			}
		}

		tryFinalizeAndSendPacket(OpcodeOut.SEND_HISCORES, struct, player);
	}

	public static void showFishingTrawlerInterface(Player player) {
        TrawlerUpdateStruct struct = new TrawlerUpdateStruct();
        struct.interfaceId = 6;
        struct.actionId = 0;
        tryFinalizeAndSendPacket(OpcodeOut.SEND_FISHING_TRAWLER, struct, player);
	}

	public static void hideFishingTrawlerInterface(Player player) {
		TrawlerUpdateStruct struct = new TrawlerUpdateStruct();
		struct.interfaceId = 6;
		struct.actionId = 2;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_FISHING_TRAWLER, struct, player);
	}

	public static void updateFishingTrawler(Player player, int waterLevel, int minutesLeft, int fishCaught,
											boolean netBroken) {
		TrawlerUpdateStruct struct = new TrawlerUpdateStruct();
		struct.interfaceId = 6;
		struct.actionId = 1;
		struct.waterLevel = waterLevel;
		struct.fishCaught = fishCaught;
		struct.minutesLeft = minutesLeft;
		struct.isNetBroken = netBroken ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_FISHING_TRAWLER, struct, player);
	}

	public static void sendKillUpdate(Player player, long killedHash, long killerHash, int type) {
		if (!player.getConfig().WANT_KILL_FEED) return;

		KillUpdateStruct struct = new KillUpdateStruct();
		struct.victim = DataConversions.hashToUsername(killedHash);
		struct.attacker = DataConversions.hashToUsername(killerHash);
		struct.killType = type;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_KILL_ANNOUNCEMENT, struct, player);
	}

	public static void sendOpenAuctionHouse(final Player player) {
		player.getWorld().getMarket().addRequestOpenAuctionHouseTask(player);
	}

	public static void sendClan(Player player) {
		ClanStruct struct = new ClanStruct();
		struct.actionId = 0;
		struct.clanName = player.getClan().getClanName();
		struct.clanTag = player.getClan().getClanTag();
		struct.leaderName = player.getClan().getLeader().getUsername();
		struct.isLeader = player.getClan().getLeader().getUsername().equalsIgnoreCase(player.getUsername()) ? 1 : 0;
		int clanSize = player.getClan().getPlayers().size();
		struct.clanSize = clanSize;
		struct.clanMembers = new String[clanSize];
		struct.memberRanks = new int[clanSize];
		struct.isMemberOnline = new int[clanSize];

		int i = 0;
		for (ClanPlayer m : player.getClan().getPlayers()) {
			struct.clanMembers[i] = m.getUsername();
			struct.memberRanks[i] = m.getRank().getRankIndex();
			struct.isMemberOnline[i] = m.isOnline() ? 1 : 0;
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLAN, struct, player);
	}

	public static void sendParty(Player player) {
		PartyStruct struct = new PartyStruct();
		struct.actionId = 0;
		struct.leaderName = player.getParty().getLeader().getUsername();
		struct.isLeader = player.getParty().getLeader().getUsername().equalsIgnoreCase(player.getUsername()) ? 1 : 0;
		int partySize = player.getParty().getPlayers().size();
		struct.partySize = partySize;
		struct.partyMembers = new String[partySize];
		struct.memberRanks = new int[partySize];
		struct.isMemberOnline = new int[partySize];
		struct.currentHitsMembers = new int[partySize];
		struct.maximumHitsMembers = new int[partySize];
		struct.combatLevelsMembers = new int[partySize];
		struct.isMemberSkulled = new int[partySize];
		struct.isMemberDead = new int[partySize];
		struct.isShareLoot = new int[partySize];
		struct.partyMemberTotal = new int[partySize];
		struct.isInCombat = new int[partySize];
		struct.shareExp = new int[partySize];
		struct.shareExp2 = new long[partySize];

		int i = 0;
		for (PartyPlayer m : player.getParty().getPlayers()) {
			struct.partyMembers[i] = m.getUsername();
			struct.memberRanks[i] = m.getRank().getRankIndex();
			struct.isMemberOnline[i] = m.isOnline() ? 1 : 0;
			struct.currentHitsMembers[i] = m.getCurHp();
			struct.maximumHitsMembers[i] = m.getMaxHp();
			struct.combatLevelsMembers[i] = m.getCbLvl();
			struct.isMemberSkulled[i] = m.getSkull();
			struct.isMemberDead[i] = m.getPartyMemberDead();
			struct.isShareLoot[i] = m.getShareLoot();
			struct.partyMemberTotal[i] = m.getPartyMembersTotal();
			struct.isInCombat[i] = m.getInCombat();
			struct.shareExp[i] = m.getShareExp();
			struct.shareExp2[i] = m.getExpShared2();
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PARTY, struct, player);
	}

	public static void sendClans(Player player) {
		ClanListStruct struct = new ClanListStruct();
		struct.actionId = 4;
		int totalClans = player.getWorld().getClanManager().getClans().size();
		struct.totalClans = totalClans;
		struct.clansInfo = new ClanStruct[totalClans];

		ClanStruct clan;
		player.getWorld().getClanManager().getClans().sort(ClanManager.CLAN_COMPERATOR);
		int i = 0;
		for (Clan c : player.getWorld().getClanManager().getClans()) {
			clan = new ClanStruct();
			clan.clanId = c.getClanID();
			clan.clanName = c.getClanName();
			clan.clanTag = c.getClanTag();
			clan.clanSize = c.getPlayers().size();
			clan.allowsSearchedJoin = c.getAllowSearchJoin();
			clan.clanPoints = c.getClanPoints();
			struct.clansInfo[i] = clan;
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLAN_LIST, struct, player);
	}

	public static void sendParties(Player player) {
		PartyListStruct struct = new PartyListStruct();
		struct.actionId = 4;
		int totalParties = player.getWorld().getPartyManager().getParties().size();
		struct.totalParties = totalParties;
		struct.partyInfo = new PartyStruct[totalParties];

		PartyStruct party;
		player.getWorld().getPartyManager().getParties().sort(PartyManager.PARTY_COMPERATOR);
		int i = 0;
		for (Party p : player.getWorld().getPartyManager().getParties()) {
			party = new PartyStruct();
			party.partyId = p.getPartyID();
			party.partySize = p.getPlayers().size();
			party.allowsSearchedJoin = p.getAllowSearchJoin();
			party.partyPoints = p.getPartyPoints();
			struct.partyInfo[i] = party;
			i++;
		}
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PARTY_LIST, struct, player);
	}

	public static void sendLeaveClan(Player playerReference) {
		ClanStruct struct = new ClanStruct();
		struct.actionId = 1;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLAN, struct, playerReference);
	}

	public static void sendLeaveParty(Player playerReference) {
		PartyStruct struct = new PartyStruct();
		struct.actionId = 1;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PARTY, struct, playerReference);
	}

	public static void sendClanInvitationGUI(Player invited, String name, String username) {
		ClanStruct struct = new ClanStruct();
		struct.actionId = 2;
		struct.nameInviter = username;
		struct.clanName = name;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLAN, struct, invited);
	}

	public static void sendPartyInvitationGUI(Player invited, String name, String username) {
		PartyStruct struct = new PartyStruct();
		struct.actionId = 2;
		struct.nameInviter = username;
		struct.partyName = name == null ? "" : name;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PARTY, struct, invited);
	}

	public static void sendClanSetting(Player player) {
		ClanSettingsStruct struct = new ClanSettingsStruct();
		struct.magicNumber = 3;
		struct.kickSetting = player.getClan().getKickSetting();
		struct.inviteSetting = player.getClan().getInviteSetting();
		struct.allowSearchJoin = player.getClan().getAllowSearchJoin();
		struct.allowSetting0 = player.getClan().isAllowed(0, player) ? 1 : 0;
		struct.allowSetting1 = player.getClan().isAllowed(1, player) ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_CLAN_SETTINGS, struct, player);
	}

	public static void sendPartySetting(Player player) {
		PartySettingsStruct struct = new PartySettingsStruct();
		struct.magicNumber = 3;
		struct.kickSetting = player.getParty().getKickSetting();
		struct.inviteSetting = player.getParty().getInviteSetting();
		struct.allowSearchJoin = player.getParty().getAllowSearchJoin();
		struct.allowSetting0 = player.getParty().isAllowed(0, player) ? 1 : 0;
		struct.allowSetting1 = player.getParty().isAllowed(1, player) ? 1 : 0;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_PARTY_SETTINGS, struct, player);
	}

	public static void sendUnlockedAppearances(Player player) {
		if (!player.supportsPlayerUnlockedAppearancesPacket()) {
			return;
		}
		UnlockedAppearancesStruct struct = new UnlockedAppearancesStruct();
		struct.unlockedHairStyles = new boolean[0];
		struct.unlockedBodyTypes = new boolean[0];
		struct.unlockedSkinColours = player.getUnlockedSkinColours();
		struct.unlockedHairColours = new boolean[0];
		struct.unlockedTopColours = new boolean[0];
		struct.unlockedBottomColours = new boolean[0];
		tryFinalizeAndSendPacket(OpcodeOut.SEND_UNLOCKED_APPEARANCES, struct, player);
	}

	public static void sendIronManMode(Player player) {
		IronManStruct struct = new IronManStruct();
		struct.interfaceId = 2;
		struct.actionId = 0;
		struct.ironmanType = player.getIronMan();
		struct.ironmanRestriction = player.getIronManRestriction();
		tryFinalizeAndSendPacket(OpcodeOut.SEND_IRONMAN, struct, player);
	}

	public static void sendIronManInterface(Player player) {
		IronManStruct struct = new IronManStruct();
		struct.interfaceId = 2;
		struct.actionId = 1;
		tryFinalizeAndSendPacket(OpcodeOut.SEND_IRONMAN, struct, player);
	}

	public static void sendHideIronManInterface(Player player) {
        IronManStruct struct = new IronManStruct();
        struct.interfaceId = 2;
        struct.actionId = 2;
        tryFinalizeAndSendPacket(OpcodeOut.SEND_IRONMAN, struct, player);
	}

}
