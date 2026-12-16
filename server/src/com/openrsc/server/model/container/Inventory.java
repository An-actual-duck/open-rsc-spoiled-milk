package com.openrsc.server.model.container;

import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.net.rsc.QuestCompletionPresentation;
import com.openrsc.server.constants.IronmanMode;
import com.openrsc.server.constants.Quests;
import com.openrsc.server.database.impl.mysql.queries.logging.DeathLog;
import com.openrsc.server.database.struct.PlayerInventory;
import com.openrsc.server.external.Gauntlets;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.Prayers;
import com.openrsc.server.model.struct.UnequipRequest;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerData;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerState;
import com.openrsc.server.util.rsc.DataConversions;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ListIterator;
import java.util.Optional;
import java.util.TreeMap;

public class Inventory {
	//Class members--------------------------------------------------
	/**
	 * The asynchronous logger
	 */
	private static final Logger LOGGER = LogManager.getLogger();
	/**
	 * The number of inventory slots per player
	 */
	/** The capacity every account has before Slayer backpack entitlements. */
	public static final int BASE_SIZE = 30;
	public static final String SLOT_LAYOUT_CLIENT_ATTRIBUTE = "inventory_slot_layout_client";
	/** Fixed storage/protocol boundary. Equipment slots begin after this range. */
	public static final int MAX_SUPPORTED_SIZE = 40;
	/**
	 * Item-use packets encode equipment immediately after the fixed protocol
	 * inventory range.  Keep this independent of a player's active capacity:
	 * a 30-slot account must still never be able to confuse slot 30 with an
	 * equipment action, and a 40-slot account owns the complete 0..39 range.
	 */
	public static final int EQUIPMENT_ACTION_SLOT_OFFSET = MAX_SUPPORTED_SIZE;
	/**
	 * Legacy callers which need a fixed array bound must reserve the full custom
	 * inventory range. Admission decisions must use {@link #getCapacity()}.
	 */
	public static final int MAX_SIZE = MAX_SUPPORTED_SIZE;

	// TODO: Use an ItemContainer rather than a list here.
	/**
	 * Holds all items in the logged-in users inventory
	 */
	private final List<Item> list = Collections.synchronizedList(new ArrayList<>());
	private final InventorySlots slots = new InventorySlots();
	private boolean transactionStaging;

	/**
	 * Reference back to the player who owns this inventory
	 */
	private Player player;

	//----------------------------------------------------------------
	//Constructors----------------------------------------------------
	public Inventory(Player player, PlayerInventory[] inventory) {
		this.player = player;
		for (int i = 0; i < inventory.length; i++) {
			Item item = new Item(inventory[i].itemId, inventory[i].item.getItemStatus());
			ItemDefinition itemDef = item.getDef(player.getWorld());
			if (item.isWieldable(player.getWorld()) && inventory[i].item.isWielded()) {
				if (itemDef != null) {
					if (!player.getConfig().WANT_EQUIPMENT_TAB) {
						item.getItemStatus().setWielded(true);
						player.updateWornItems(itemDef.getWieldPosition(), itemDef.getAppearanceId(), itemDef.getWearableId(), true);
					}
				}
			}
			list.add(item);
			slots.place(item, inventory[i].slot);
		}
	}
	//----------------------------------------------------------------
	//Class member modifiers------------------------------------------

	//----------------------------------------------------------------
	//Class member retrievers-----------------------------------------
	public List<Item> getItems() {
		// TODO: This should be made private and all calls converted to use API on ItemContainer. This could stay public, IF we copy the list to a new list before returning.
		synchronized (list) {
			return list;
		}
	}

	/** Detached staging only: it owns copies, never the live list or its ItemStatus values. */
	public Inventory copyForTransaction() {
		synchronized (list) {
			Inventory copy = new Inventory(player, new PlayerInventory[0]);
			copy.transactionStaging = true;
			int[] cells = displaySlots();
			for (int i = 0; i < cells.length; i++) {
				Item clone = list.get(i).copyForTransaction();
				copy.list.add(clone);
				copy.slots.place(clone, cells[i]);
			}
			return copy;
		}
	}

	/** Caller holds the economic boundary and both live container monitors. */
	public void publishTransaction(Inventory staged) {
		if (staged.player != player) throw new IllegalArgumentException("Different inventory owner");
		synchronized (list) {
			java.util.Map<Long, Item> original = new java.util.HashMap<>();
			for (Item item : list) original.put(item.getItemId(), item);
			List<Item> committed = new ArrayList<>();
			for (Item item : staged.list) {
				Item existing = original.get(item.getItemId());
				if (existing != null) {
					existing.setItemStatus(item.copyForTransaction().getItemStatus());
					committed.add(existing);
				} else committed.add(item);
			}
			list.clear();
			list.addAll(committed);
			int[] cells = staged.displaySlots();
			for (int i = 0; i < cells.length; i++) slots.place(list.get(i), cells[i]);
		}
	}

	public ListIterator<Item> iterator() {
		synchronized (list) {
			return list.listIterator();
		}
	}

	/** Server-authoritative active capacity; corrupt/unavailable Slayer state
	 * deliberately falls back to the safe legacy boundary rather than granting
	 * space. It never alters persisted items. */
	public int getCapacity() {
		MonsterSlayerData data = player.getWorld().getMonsterSlayerData();
		// The world only publishes this data for the MyWorld profile. Checking
		// the loaded authoritative definition instead of a mutable profile flag
		// also keeps test/reload worlds coherent.
		if (data == null) return BASE_SIZE;
		try {
			int capacity = MonsterSlayerState.read(player.getCache(), data).getDerivedInventoryCapacity();
			return capacity >= BASE_SIZE && capacity <= MAX_SUPPORTED_SIZE ? capacity : BASE_SIZE;
		} catch (RuntimeException ignored) {
			return BASE_SIZE;
		}
	}

	/** True only for a currently usable, server-authoritative inventory slot. */
	public boolean isValidSlot(int slot) {
		return slot >= 0 && slot < getCapacity();
	}

	/** True for the separate encoded range used by custom-client equipment use. */
	public static boolean isEquipmentActionSlot(int slot) {
		return slot >= EQUIPMENT_ACTION_SLOT_OFFSET
			&& slot < EQUIPMENT_ACTION_SLOT_OFFSET + Equipment.SLOT_COUNT;
	}

	/** Converts an encoded equipment action slot to its 0-based equipment slot. */
	public static int equipmentSlotFromActionSlot(int slot) {
		return slot - EQUIPMENT_ACTION_SLOT_OFFSET;
	}

	//----------------------------------------------------------------
	//Methods that can change the contents of list--------------------
	public Boolean add(Item item) {
		return add(item, true);
	}

	public Boolean add(Item itemToAdd, boolean sendInventory) {
		synchronized (list) {
			final int requestedAmount = itemToAdd.getAmount();
			final int MAXSTACK = !player.getConfig().SHORT_MAX_STACKS ? Integer.MAX_VALUE : (Short.MAX_VALUE - Short.MIN_VALUE);

			// Confirm we aren't attempting to add 0 or less of the item.
			if (itemToAdd.getAmount() <= 0) {
				return false;
			}

			// Confirm the ItemDef exists.
			ItemDefinition itemDef = itemToAdd.getDef(player.getWorld());
			if (itemDef == null) {
				if (player.isEvent()) {
					player.message("Item def doesn't exist for item " + itemToAdd.getItemId());
				}
				return false;
			}

			// Confirm world allows giving item
			if (player.getConfig().RESTRICT_ITEM_ID >= 0 && player.getConfig().RESTRICT_ITEM_ID < itemToAdd.getCatalogId()) {
				if (player.isEvent()) {
					player.message("World doesn't allow itemid " + itemToAdd.getCatalogId() + "; only allows up to " + player.getConfig().RESTRICT_ITEM_ID);
				}
				return false;
			}

			if (player.getWorld().getPlayer(DataConversions.usernameToHash(player.getUsername())) == null) {
				return false;
			}

			if (player.getConfig().WANT_MYWORLD && !itemDef.isStackable() && !itemToAdd.getNoted() && itemToAdd.getAmount() > 1) {
				boolean addedAll = true;
				final int amountToAdd = itemToAdd.getAmount();
				Item pending = itemToAdd.copy();
				for (int i = 0; i < amountToAdd; i++) {
					if (!add(pending.takePortion(1), sendInventory)) {
						addedAll = false;
					}
				}
				return addedAll;
			}

			if (player.getClientLimitations().maxItemId < itemToAdd.getCatalogId()) {
				if (transactionStaging) return false;
				player.message("Your client could not receive " + itemToAdd.getDef(player.getWorld()).getName() + ", it drops to the ground!");
				player.getWorld().registerItem(
					new GroundItem(player.getWorld(), itemToAdd.getCatalogId(), player.getX(), player.getY(),
						itemToAdd.getAmount(), player, itemToAdd.getNoted()).retainStatus(itemToAdd),
					player.getConfig().GAME_TICK * 150);

				return false;
			}

			// Confirm an existing stack to add the item to, if item is stackable.
			Item existingStack = null;
			int index = -1;
			if (itemDef.isStackable() || itemToAdd.getNoted()) {
				for (Item inventoryItem : list) {
					++index;
					//Check for matching catalogID
					if (inventoryItem.getCatalogId() != itemToAdd.getCatalogId())
						continue;

					//Check for matching noted status
					if (itemToAdd.getNoted() != inventoryItem.getNoted())
						continue;

					//Make sure there's room in the stack
					if (inventoryItem.getAmount() == MAXSTACK)
						continue;

					existingStack = inventoryItem;
					break;
				}
			}

			// There is no existing stack in the inventory (or the item is not a STACK)
			if (existingStack == null) {

				// Make sure they have room in the inventory
				if (list.size() >= getCapacity()) {
					if (transactionStaging) return false;
					if (player.getConfig().MESSAGE_FULL_INVENTORY) {
						player.message("Your Inventory is full, the " + itemToAdd.getDef(player.getWorld()).getName() + " drops to the ground!");
					}
					player.getWorld().registerItem(
						new GroundItem(player.getWorld(), itemToAdd.getCatalogId(), player.getX(), player.getY(),
							itemToAdd.getAmount(), player, itemToAdd.getNoted()).retainStatus(itemToAdd),
							player.getConfig().GAME_TICK * 150);

					return false;
				}

				// Update the Database - Add to the last slot and create a new itemID
				long itemID = player.getWorld().getServer().getDatabase().incrementMaxItemId(player);
				itemToAdd = itemToAdd.copyWithItemId(itemID);

				// Update the server inventory
				list.add(itemToAdd);

				//Update the client
				if (sendInventory)
					ActionSender.sendInventoryUpdateItem(player, list.size() - 1);

			// There is an existing stack in the inventory on which to add this item.
			} else {

				// Determine if the existing stack will overflow.
				int remainingSize = MAXSTACK - existingStack.getAmount();

				// The added items will not overflow the stack, add them to it normally.
				if (remainingSize >= itemToAdd.getAmount()) {

					// Update the Database and Server Inventory
					existingStack.absorb(itemToAdd);

					//Update the Client
					if (sendInventory)
						ActionSender.sendInventoryUpdateItem(player, index);

				// The added items will overflow the stack, create a second stack to hold the remainder.
				} else {

					// Determine how much is left over
					itemToAdd = itemToAdd.copy();
					Item filling = itemToAdd.takePortion(remainingSize);

					// Make sure they have room in the inventory for the second stack.
					if (list.size() >= getCapacity()) {
						if (transactionStaging) return false;
						if (player.getConfig().MESSAGE_FULL_INVENTORY) {
							player.message("Your Inventory is full, the " + itemToAdd.getDef(player.getWorld()).getName() + " drops to the ground!");
						}
						player.getWorld().registerItem(
							new GroundItem(player.getWorld(), itemToAdd.getCatalogId(), player.getX(), player.getY(),
								itemToAdd.getAmount(), player, itemToAdd.getNoted()).retainStatus(itemToAdd),
								player.getConfig().GAME_TICK * 150);
						return false;
					}

					// Update the existing stack amount to max value
					existingStack.absorb(filling);
					long itemID = player.getWorld().getServer().getDatabase().incrementMaxItemId(player);
					itemToAdd = itemToAdd.copyWithItemId(itemID);

					// Update the server inventory
					list.add(itemToAdd);

					// Update the Client - Both stacks
					if (sendInventory) {
						ActionSender.sendInventoryUpdateItem(player, index);
						ActionSender.sendInventoryUpdateItem(player, list.size() - 1);
					}
				}
			}
			if (!transactionStaging) QuestCompletionPresentation.item(player, itemToAdd.getCatalogId(), requestedAmount, itemToAdd.getNoted(),
				QuestCompletionPresentation.Destination.INVENTORY);
			return true;
		}
	}

	public long remove(Item item, boolean sendInventory) {
		return remove(item, sendInventory, false);
	}

	public long remove(Item item, boolean sendInventory, boolean bypassItemId) {
		synchronized (list) {
			// Confirm items exist in the inventory
			if (list.isEmpty())
				return -1;

			int catalogId = item.getCatalogId();
			int amount = item.getAmount();
			long itemID = item.getItemId();

			if (itemID == -1) {
				return -1;
			}

			int size = list.size();
			ListIterator<Item> iterator = list.listIterator(size);
			boolean continueRemoval = bypassItemId;
			int amountToRemove = amount;
			for (int index = size - 1; iterator.hasPrevious(); index--) {
				Item inventoryItem = iterator.previous();
				// Loop until we have the correct item.
				// Works since desired itemid is commonly last that matches desired catalog id
				// only case distinct is drop but that one is up to the stack of that position
				if ((inventoryItem.getItemId() != itemID && !continueRemoval) || (continueRemoval &&
					(inventoryItem.getCatalogId() != catalogId || inventoryItem.getNoted() != item.getNoted())))
					continue;
				// Confirm itemDef exists.
				ItemDefinition inventoryDef = inventoryItem.getDef(player.getWorld());
				if (inventoryDef == null)
					continue;

				if (inventoryDef.isStackable() || inventoryItem.getNoted()) {

					// Start removing whichever amount is possible from current stack
					if (inventoryItem.getAmount() < amountToRemove) {
						amountToRemove -= inventoryItem.getAmount();

						// Update the Server
						iterator.remove();

						// Update the client
						if (sendInventory)
							ActionSender.sendRemoveItem(player, index);

						continueRemoval = true;
					}

					// If we remove the entire stack, remove the item status.
					else if (inventoryItem.getAmount() == amountToRemove) {
						amountToRemove -= inventoryItem.getAmount();

						// Update the Server
						iterator.remove();

						// Update the client
						if (sendInventory)
							ActionSender.sendRemoveItem(player, index);

						continueRemoval = amountToRemove > 0;

					// Removing only part of the stack
					} else {

						// Update the Database and Server Bank
						if (inventoryItem.hasCharges()) inventoryItem.takePortion(amountToRemove);
						else inventoryItem.changeAmount(-amountToRemove);
						amountToRemove = 0;

						// Update the client
						if (sendInventory)
							ActionSender.sendInventoryUpdateItem(player, index);

						continueRemoval = false;
					}

				// Non-stacking items
				} else {

					// TODO: There needs to be a check here if the noted version should be allowed

					// Unequip if necessary (only non-stacking items equip currently)
					if (inventoryItem.isWielded())
						player.getCarriedItems().getEquipment().unequipItem(
							new UnequipRequest(player, inventoryItem, UnequipRequest.RequestType.FROM_INVENTORY, false)
						);

					amountToRemove -= inventoryItem.getAmount();

					// Update the Server Bank
					iterator.remove();

					// Update the client
					if (sendInventory)
						ActionSender.sendRemoveItem(player, index);

					continueRemoval = amountToRemove > 0;
				}

				if (!continueRemoval) return inventoryItem.getItemId();
			}
			if (continueRemoval) {
				// could not satisfy removal
				return -1;
			}
			System.out.println("Item not found: " + item.getItemId() + " for player " + player.getUsername());
		}
		return -1;
	}

	public void replace(Item itemToReplace, Item newItem, boolean sendInventory) {

	}

	/**
	 * Replaces one exact inventory instance in place.
	 *
	 * This is intended for transactional conversions where removing by catalog
	 * ID could consume a different item or fall through to equipped items. The
	 * replacement keeps the source instance's persistent item ID and slot.
	 */
	public boolean replaceExact(Item itemToReplace, Item newItem, boolean sendInventory) {
		if (itemToReplace == null || newItem == null || itemToReplace.getItemId() == Item.ITEM_ID_UNASSIGNED
			|| newItem.getAmount() != 1 || newItem.getNoted()) {
			return false;
		}
		final ItemDefinition replacementDef = newItem.getDef(player.getWorld());
		if (replacementDef == null
			|| (player.getConfig().RESTRICT_ITEM_ID >= 0 && player.getConfig().RESTRICT_ITEM_ID < newItem.getCatalogId())
			|| player.getClientLimitations().maxItemId < newItem.getCatalogId()) {
			return false;
		}

		synchronized (list) {
			for (int index = 0; index < list.size(); index++) {
				final Item existing = list.get(index);
				if (existing.getItemId() != itemToReplace.getItemId()
					|| existing.getCatalogId() != itemToReplace.getCatalogId()
					|| existing.getNoted() != itemToReplace.getNoted()
					|| existing.getAmount() != itemToReplace.getAmount()) {
					continue;
				}
				replaceInSlot(index, newItem.copyWithItemId(existing.getItemId()));
				if (sendInventory) {
					ActionSender.sendInventoryUpdateItem(player, index);
				}
				return true;
			}
		}
		return false;
	}

	/**
	 * Replaces one exact nonstacked instance with a bounded number of nonstacked
	 * copies. Capacity and client admission are checked before allocating IDs or
	 * changing inventory; this is used when moulding a bar into three sigil blanks.
	 */
	public boolean replaceExactWithCopies(Item source, int outputId, int count, boolean sendInventory) {
		if (source == null || source.getItemId() == Item.ITEM_ID_UNASSIGNED
			|| source.getAmount() != 1 || source.getNoted() || source.isWielded()
			|| count < 1 || count > MAX_SUPPORTED_SIZE) return false;
		ItemDefinition output = player.getWorld().getServer().getEntityHandler().getItemDef(outputId);
		if (output == null || output.isStackable()
			|| player.getClientLimitations().maxItemId < outputId
			|| (player.getConfig().RESTRICT_ITEM_ID >= 0 && player.getConfig().RESTRICT_ITEM_ID < outputId)) return false;
		synchronized (list) {
			if (list.size() - 1 + count > getCapacity()) return false;
			for (int index = 0; index < list.size(); index++) {
				Item existing = list.get(index);
				if (existing.getItemId() != source.getItemId() || existing.getCatalogId() != source.getCatalogId()
					|| existing.getNoted() || existing.getAmount() != 1 || existing.isWielded()) continue;
				List<Item> replacements = new ArrayList<Item>(count);
				replacements.add(new Item(outputId, 1).copyWithItemId(existing.getItemId()));
				for (int n = 1; n < count; n++) replacements.add(new Item(outputId, 1).copyWithItemId(
					player.getWorld().getServer().getDatabase().incrementMaxItemId(player)));
				replaceInSlot(index, replacements.get(0));
				list.addAll(replacements.subList(1, replacements.size()));
				if (sendInventory) ActionSender.sendInventory(player);
				return true;
			}
		}
		return false;
	}

	/** Returns whether an all-matching stack conversion can commit atomically. */
	public boolean canReplaceAllCatalogStacked(Item sourceItems, Item newItem) {
		if (!isSupportedStackReplacement(sourceItems, newItem)
			|| sourceItems.getCatalogId() == newItem.getCatalogId()) {
			return false;
		}
		synchronized (list) {
			return canReplaceAllCatalogStackedLocked(sourceItems, newItem);
		}
	}

	/**
	 * Replaces every matching source stack, requiring its total to equal the
	 * caller's preflight count. Existing compatible output stacks are reused;
	 * otherwise the first source slot and persistent item ID become the output.
	 */
	public boolean replaceAllCatalogStacked(Item sourceItems, Item newItem, boolean sendInventory) {
		if (!isSupportedStackReplacement(sourceItems, newItem)
			|| sourceItems.getCatalogId() == newItem.getCatalogId()) {
			return false;
		}
		synchronized (list) {
			if (!canReplaceAllCatalogStackedLocked(sourceItems, newItem)) {
				return false;
			}
			final int maxStack = getMaximumStackAmount();
			Item targetStack = null;
			Item firstSource = null;
			for (Item existing : list) {
				if (existing.getCatalogId() == sourceItems.getCatalogId()
					&& existing.getNoted() == sourceItems.getNoted() && firstSource == null) {
					firstSource = existing;
				}
				if (existing.getCatalogId() == newItem.getCatalogId()
					&& existing.getNoted() == newItem.getNoted()
					&& existing.getAmount() <= maxStack - newItem.getAmount()) {
					targetStack = existing;
				}
			}
			if (firstSource == null) {
				return false;
			}
			if (targetStack != null) {
				if (newItem.hasCharges()) targetStack.absorb(newItem);
				else targetStack.changeAmount(newItem.getAmount());
				list.removeIf(existing -> existing.getCatalogId() == sourceItems.getCatalogId()
					&& existing.getNoted() == sourceItems.getNoted());
			} else {
				final int firstSourceIndex = list.indexOf(firstSource);
				final Item replacement = newItem.copyWithItemId(firstSource.getItemId());
				replaceInSlot(firstSourceIndex, replacement);
				list.removeIf(existing -> existing != replacement
					&& existing.getCatalogId() == sourceItems.getCatalogId()
					&& existing.getNoted() == sourceItems.getNoted());
			}
			if (sendInventory) {
				ActionSender.sendInventory(player);
			}
			return true;
		}
	}

	private boolean canReplaceAllCatalogStackedLocked(Item sourceItems, Item newItem) {
		long matchingSourceAmount = 0L;
		boolean hasSource = false;
		final int maxStack = getMaximumStackAmount();
		boolean hasCompatibleTargetStack = false;
		for (Item existing : list) {
			if (existing.getCatalogId() == sourceItems.getCatalogId()
				&& existing.getNoted() == sourceItems.getNoted()) {
				matchingSourceAmount += existing.getAmount();
				hasSource = true;
			}
			if (existing.getCatalogId() == newItem.getCatalogId()
				&& existing.getNoted() == newItem.getNoted()
				&& existing.getAmount() <= maxStack - newItem.getAmount()) {
				hasCompatibleTargetStack = true;
			}
		}
		return hasSource
			&& matchingSourceAmount == sourceItems.getAmount()
			&& (hasCompatibleTargetStack || newItem.getAmount() <= maxStack);
	}

	private boolean isSupportedStackReplacement(Item sourceItems, Item newItem) {
		if (sourceItems == null || newItem == null || sourceItems.getAmount() <= 0
			|| newItem.getAmount() <= 0 || sourceItems.getNoted() || newItem.getNoted()) {
			return false;
		}
		final ItemDefinition replacementDef = newItem.getDef(player.getWorld());
		return replacementDef != null && replacementDef.isStackable()
			&& (player.getConfig().RESTRICT_ITEM_ID < 0
				|| player.getConfig().RESTRICT_ITEM_ID >= newItem.getCatalogId())
			&& player.getClientLimitations().maxItemId >= newItem.getCatalogId()
			&& newItem.getAmount() <= getMaximumStackAmount();
	}

	private int getMaximumStackAmount() {
		return player.getConfig().SHORT_MAX_STACKS
			? (Short.MAX_VALUE - Short.MIN_VALUE)
			: Integer.MAX_VALUE;
	}

	private void replaceInSlot(int index, Item replacement) {
		slots.replace(list.set(index, replacement), replacement);
	}

	/** One display cell per packed inventory entry, in packed index order. */
	void placePresetItem(int index, int cell) {
		synchronized (list) {
			if (isValidSlot(cell) && index >= 0 && index < list.size()) slots.place(list.get(index), cell);
		}
	}

	public int[] displaySlots() {
		synchronized (list) {
			return slots.snapshot(list, getCapacity());
		}
	}

	public boolean reorderDisplaySlots(int from, int to, boolean insert, int expectedItem) {
		synchronized (list) {
			return slots.move(list, getCapacity(), from, to, insert, expectedItem);
		}
	}

	// Used in custom bank interface to swap items.
	/** Move an inventory instance without discarding its equipment or item status. */
	public boolean reorder(int from, int to, boolean insert, int expectedItem) {
		synchronized (list) {
			int capacity = getCapacity();
			if (from < 0 || to < 0 || from >= capacity || to >= capacity
				|| from >= list.size() || to >= list.size() || from == to) return false;
			Item moving = list.get(from);
			if (moving == null) return false;
			int sourceItem = moving.getCatalogId() | (moving.getNoted() ? 0x8000 : 0);
			if (expectedItem >= 0 && expectedItem != sourceItem) return false;
			int[] originalCells = slots.snapshot(list, capacity);
			if (insert) {
				list.remove(from);
				list.add(to, moving);
			} else {
				Collections.swap(list, from, to);
			}
			for (int index = 0; index < list.size(); index++) slots.place(list.get(index), originalCells[index]);
			return true;
		}
	}

	public void swap(int slot, int to) {
		if (reorder(slot, to, false, -1)) ActionSender.sendInventory(player);
	}

	public boolean insert(int slot, int to) {
		return reorder(slot, to, true, -1);
	}

	private List<Item> orderedDeathItems() {
		// deathItemsMap: Compiles a list of Value : Items
		// Stacks receive a value of -1, as they are always removed.
		final TreeMap<Integer, ArrayList<Item>> deathItemsMap = new TreeMap<>(Collections.reverseOrder());

		// A list of all the items a player has prior to death.
		final ArrayList<Item> deathItemsList = new ArrayList<>();

		Integer key;
		ArrayList<Item> value;
		ItemDefinition def;

		// Add equipment items and values to deathItemsMap (only if config is enabled).
		if (player.getConfig().WANT_EQUIPMENT_TAB) {
			final Equipment equipment = player.getCarriedItems().getEquipment();

			for (int i = 0; i < Equipment.SLOT_COUNT; i++) {
				final Item item = equipment.get(i);

				if (item == null) continue;

				def = item.getDef(player.getWorld());
				key = def.isStackable() || item.getNoted() ? -1 : def.getDefaultPrice(); // Stacks are always lost.
				value = deathItemsMap.getOrDefault(key, new ArrayList<>());
				value.add(item);
				deathItemsMap.put(key, value);
			}
		}

		// Add inventory items and values to deathItemsMap
		List<Item> carried = getItems();
		synchronized (carried) {
			for (final Item item : carried) {
				def = item.getDef(player.getWorld());
				key = def.isStackable() || item.getNoted() ? -1 : def.getDefaultPrice(); // Stacks are always lost.
				value = deathItemsMap.getOrDefault(key, new ArrayList<>());
				value.add(item);
				deathItemsMap.put(key, value);
			}
		}

		deathItemsMap.values().forEach((list) -> {
			list.sort((c1, c2) -> {
				if (c1.getCatalogId() != c2.getCatalogId()) {
					return c1.getCatalogId() - c2.getCatalogId();
				}
				return c1.getAmount() - c2.getAmount();
			});
			deathItemsList.addAll(list);
		});
		return deathItemsList;
	}

	private int keptOnDeathCount(List<Item> deathItemsList) {
		final ListIterator<Item> iterator = deathItemsList.listIterator();

		// Save three most expensive items by ItemDef default price
		if (!player.isSkulled() && !player.isIronMan(IronmanMode.Ultimate.id())) {
			for (int items = 1; items <= 3 && iterator.hasNext(); items++) {
				if (iterator.next().getDef(player.getWorld()).isStackable()) {
					iterator.previous();
					break;
				}
			}
		}

		// Soul necklaces add extra kept-item slots on top of the current death baseline.
		final int extraKeptItems = player.getCarriedItems().getEquipment().getSoulNecklaceExtraKeptItems();
		for (int items = 0; items < extraKeptItems && iterator.hasNext(); items++) {
			if (iterator.next().getDef(player.getWorld()).isStackable()) {
				iterator.previous();
				break;
			}
		}

		// Save a fourth item if protect item prayer is enabled
		if (!player.getConfig().WANT_MYWORLD && player.getPrayers().isPrayerActivated(Prayers.PROTECT_ITEMS) && iterator.hasNext()) {
			if (iterator.next().getDef(player.getWorld()).isStackable()) {
				iterator.previous();
			}
		}
		return iterator.nextIndex();
	}

	public static final class DeathItems {
		public final List<Item> items;
		public final int keptCount;

		private DeathItems(List<Item> items, int keptCount) {
			this.items = Collections.unmodifiableList(items);
			this.keptCount = keptCount;
		}
	}

	public DeathItems previewOnDeath() {
		List<Item> items = orderedDeathItems();
		int keptCount = player.keepsInventoryOnDeath() ? items.size() : keptOnDeathCount(items);
		items.replaceAll(item -> item.copyWithItemId(Item.ITEM_ID_UNASSIGNED));
		return new DeathItems(items, keptCount);
	}

	public void dropOnDeath(final Mob mob, final WorldLocation deathLocation) {
		List<Item> deathItemsList = orderedDeathItems();
		final ListIterator<Item> iterator = deathItemsList.listIterator(keptOnDeathCount(deathItemsList));

		final DeathLog deathLog = new DeathLog(player, mob, false);

		// Remove items from inventory and drop them to either: the player, the mob, or the world
		while (iterator.hasNext()) {
			Item item = iterator.next();
			Item owned = item;
			item = item.hasCharges() ? item.copy() : new Item(item.getCatalogId(), item.getAmount(), item.getNoted());

			// Try to remove the item from the player's inventory
			if (item.hasCharges()) {
				Equipment equipment = player.getCarriedItems().getEquipment();
				if (getItems().stream().anyMatch(current -> current == owned)) {
					if (remove(item, false) == -1) continue;
				} else if (equipment.remove(owned, owned.getAmount(), false) == -1) continue;
			} else if (player.getCarriedItems().remove(item, false) == -1) continue;

			// Log the item removed
			deathLog.addDroppedItem(item);

			// Island death drops remain with the player.
			if (SemiTutorialIsland.isOnIsland(player) || item.getDef(player.getWorld()).isUntradable()) {
				final GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(),
					deathLocation, item.getAmount(), player, item.getNoted()).retainStatus(item);
				player.getWorld().registerItem(groundItem, player.getConfig().GAME_TICK * 1000);
				continue;
			}

			// Drop to the world if mob is null or npc
			if (mob == null || mob.isNpc()) {
				final GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(),
					deathLocation, item.getAmount(), null, item.getNoted()).retainStatus(item);
				groundItem.setAttribute("killedByMob", player.getUsernameHash());
				player.getWorld().registerItem(groundItem, player.getConfig().GAME_TICK * 1000);

				continue;
			}

			final Player playerMob = (Player) mob;

			// Drop to the mob if they aren't an ironman, otherwise to the player
			final Player dropOwner = playerMob.getIronMan() == IronmanMode.None.id() ? playerMob : player;

			final GroundItem groundItem = new GroundItem(player.getWorld(), item.getCatalogId(),
				deathLocation, item.getAmount(), dropOwner, item.getNoted()).retainStatus(item);

			groundItem.setAttribute("playerKill", true);
			groundItem.setAttribute("killerHash", playerMob.getUsernameHash());

			player.getWorld().registerItem(groundItem, player.getConfig().GAME_TICK * 1000);
		}

		deathLog.build();
		player.getWorld().getServer().getGameLogger().addQuery(deathLog);

		// Give player Family Crest gauntlets if they completed the quest but don't have them in bank/inventory.
		// This authentically duplicates them if they were just dropped on death
		if (player.getQuestStage(Quests.FAMILY_CREST) == -1) {
			if (player.getCache().hasKey("famcrest_gauntlets")) {
				final int itemId = Gauntlets.getById(player.getCache().getInt("famcrest_gauntlets")).catalogId();

				if (!player.getBank().hasItemId(itemId) && !player.getCarriedItems().hasCatalogID(itemId)) {
					add(new Item(itemId, 1), false);
				}
			} else {
				// This shouldn't be possible unless there is a bug
				player.setSuspiciousPlayer(true, "Missing famcrest_gauntlets cache key but quest is completed.");
			}
		}

		ActionSender.sendInventory(player);
		ActionSender.sendEquipmentStats(player);
		player.getUpdateFlags().setAppearanceChanged(true);
	}

	//----------------------------------------------------------------
    //Methods that search the list------------------------------------
	public Item get(int index) {
		synchronized (list) {
			if (index < 0 || index >= list.size()) {
				return null;
			}
			return list.get(index);
		}
	}

	public Item get(Item item) {
		synchronized (list) {
			for (int index = list.size() - 1; index >= 0; index--) {
				if (list.get(index).equals(item) && list.get(index).getAmount() >= item.getAmount()) {
					return list.get(index);
				}
			}
		}
		return null;
	}

	public boolean contains(Item i) {
		//synchronized (list) {
		//	return list.contains(i);
		//}
		return hasCatalogID(i.getCatalogId());
	}

	public int countId(int id) {
		return countId(id, Optional.of(false));
	}

	public int countId(int id, Optional<Boolean> noted) {
		synchronized (list) {
			int temp = 0;
			for (Item i : list) {
				if (i.getCatalogId() == id && (!noted.isPresent() || (i.getNoted() == noted.get()))) {
					final int amount = i.getAmount();
					if (amount > Integer.MAX_VALUE - temp)
						return Integer.MAX_VALUE;
					temp += amount;
				}
			}
			return temp;
		}
	}

	public int countSlotsOccupied(Item item, int totalAmount) {
		synchronized (list) {
			int slots = 0;
			int amountFound = 0;
			for (int x = list.size() - 1; x >= 0; x--) {
				if (amountFound >= totalAmount) break;
				Item i = list.get(x);
				if (i.getCatalogId() == item.getCatalogId() && i.getItemStatus().getNoted() == item.getItemStatus().getNoted()) {
					slots++;
					amountFound += i.getAmount();
				}
			}
			return slots;
		}
	}

	public int getLastIndexById(int id) {
		return getLastIndexById(id, Optional.empty());
	}

	public int getLastIndexById(int id, Optional<Boolean> wantNoted) {
		synchronized (list) {
			for (int index = list.size() - 1; index >= 0; index--) {
				Item item = list.get(index);
				if (item.getCatalogId() == id && (!wantNoted.isPresent() || item.getNoted() == wantNoted.get())) {
					return index;
				}
			}
		}
		return -1;
	}

	public boolean hasInInventory(int id) {
		synchronized (list) {
			for (Item i : list) {
				if (i.getCatalogId() == id)
					return true;
			}
		}
		return false;
	}

	public boolean hasCatalogID(int id) {
		synchronized (list) {
			for (Item i : list) {
				if (i.getCatalogId() == id)
					return true;
			}
		}

		if (player.getConfig().WANT_EQUIPMENT_TAB)
			return player.getCarriedItems().getEquipment().searchEquipmentForItem(id) != -1;
		else
			return false;
	}

	public boolean hasCatalogID(int id, boolean noted) {
		synchronized (list) {
			for (Item i : list) {
				if (i.getCatalogId() == id && i.getNoted() == noted)
					return true;
			}
		}

		if (player.getConfig().WANT_EQUIPMENT_TAB)
			return player.getCarriedItems().getEquipment().searchEquipmentForItem(id) != -1;
		else
			return false;
	}
	//----------------------------------------------------------------
	//Methods that check the list-------------------------------------
	//Methods that check the list-------------------------------------
	public boolean canHold(int itemCatelogId, int amount) {
		synchronized (list) {
			return (getCapacity() - list.size()) >= getRequiredSlots(itemCatelogId, amount, false);
		}
	}

	public boolean canHold(Item item) {
		synchronized (list) {
			return (getCapacity() - list.size()) >= getRequiredSlots(item);
		}
	}

	public boolean canHold(Item item, int addition) {
		synchronized (list) {
			return (getCapacity() - list.size() + addition) >= getRequiredSlots(item);
		}
	}

	public boolean full() {
		synchronized (list) {
			return list.size() >= getCapacity();
		}
	}

	public int getFreedSlots(Item item) {
		return ((item.getDef(player.getWorld()).isStackable() || item.getNoted()) && countId(item.getCatalogId(), Optional.of(item.getNoted())) > item.getAmount() ? 0 : 1);
	}

	public int getFreedSlots(List<Item> items) {
		int freedSlots = 0;
		for (Item item : items) {
			freedSlots += getFreedSlots(item);
		}
		return freedSlots;
	}

	public int getRequiredSlots(final Item item) {
		return this.getRequiredSlots(item.getCatalogId(), item.getAmount(), item.getNoted());
	}

	public int getRequiredSlots(final int itemCatalogId, final int itemAmount, final boolean isNoted) {
		synchronized (this.list) {
			final int maxItemStack = this.player.getConfig().SHORT_MAX_STACKS ?
				(Short.MAX_VALUE - Short.MIN_VALUE) :
				Integer.MAX_VALUE;

			final ItemDefinition itemDef = this.player.getWorld()
				.getServer()
				.getEntityHandler()
				.getItemDef(itemCatalogId);

			// Handle error state by returning max value
			if (itemDef == null) return maxItemStack;

			if (!itemDef.isStackable() && !isNoted) return itemAmount;

			// Check for existing stack
			for (final Item inventoryItem : this.list) {
				if (inventoryItem.getCatalogId() == itemCatalogId &&
					inventoryItem.getNoted() == isNoted &&
					inventoryItem.getAmount() != maxItemStack)
					return itemAmount > maxItemStack - inventoryItem.getAmount() ? 1 : 0;
			}

			// Require new stack
			return 1;
		}
	}

	public int getRequiredSlots(List<Item> items) {
		int requiredSlots = 0;
		for (Item item : items) {
			requiredSlots += getRequiredSlots(item);
		}
		return requiredSlots;
	}

	public int size() {
		synchronized (list) {
			return list.size();
		}
	}

	public int getFreeSlots() {
		return Math.max(0, getCapacity() - size());
	}
	//----------------------------------------------------------------
	//Various methods-------------------------------------------------
	public void sort() {
		synchronized (list) {
			Collections.sort(list);
		}
	}
	//----------------------------------------------------------------
}
