package com.openrsc.server.model.container;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.content.EnchantingItemEffects;
import com.openrsc.server.external.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Map;

public class Item implements Comparable<Item> {
	private static final Logger LOGGER = LogManager.getLogger();

	//Class members------------------------------------------------------
	/**
	 * A place to put a special attribute if needed
	 */
	protected final Map<String, Object> attributes = new HashMap<String, Object>();
	/**
	 * Value given to a newly generated item
	 */
	public final static int ITEM_ID_UNASSIGNED = -1;
	/**
	 * Values associated with this specific item - amount, noted flag etc
	 */
	private ItemStatus itemStatus;
	/**
	 * The unique number given to each item instance
	 */
	private long itemId;
	//-------------------------------------------------------------------
	//Class overridden methods--------------------------------------------

	@Override
	public boolean equals(Object o) {
		if (o instanceof Item) {
			Item item = (Item) o;
			return item.getCatalogId() == getCatalogId()
				&& item.getNoted() == getNoted();
		}
		return false;
	}

	@Override
	public String toString() {
		return "Item(" + getCatalogId() + ", " + getAmount() + ", " + getNoted() + ")";
	}
	//-----------------------------------------------------------------
	//Constructors------------------------------------------------------
	public Item(int catalogId) {
		this(catalogId, 1, false);
	}

	public Item(int catalogId, int amount) {
		this(catalogId, amount, false);
	}

	public Item(int catalogId, int amount, boolean noted) {
		this(catalogId, amount, noted, ITEM_ID_UNASSIGNED);
	}

	public Item(int catalogId, int amount, boolean noted, long itemId) {
		itemStatus = new ItemStatus();
		itemStatus.setCatalogId(catalogId);
		itemStatus.setAmount(amount);
		itemStatus.setNoted(noted);
		itemStatus.setDurability(EnchantingItemEffects.getInitialItemDurability(catalogId));
		if (amount > 0 && com.openrsc.server.database.ItemChargeStorage.ENABLED && ItemCharges.capacityFor(catalogId) > 0)
			itemStatus.setCharges(ItemCharges.full(catalogId, amount));
		this.itemId = itemId;
	}

	public Item(long itemId, ItemStatus itemStatus) {
		this.itemId = itemId;
		this.itemStatus = itemStatus;
	}

	public boolean hasCharges() { return itemStatus.getCharges() != null; }

	/** Select copies without changing the live source. */
	public Item portion(int amount) {
		if (amount <= 0 || amount > getAmount()) throw new IllegalArgumentException("Invalid source quantity");
		Item copy = copy();
		copy.setWielded(false);
		return copy.takePortion(amount);
	}

	/** Only for a detached working stack or an already admitted removal. */
	public Item takePortion(int amount) {
		if (amount <= 0 || amount > getAmount()) throw new IllegalArgumentException("Invalid source quantity");
		if (hasCharges()) return new Item(itemId, itemStatus.splitCharges(amount, null));
		Item result = copy();
		result.setAmount(amount);
		changeAmount(-amount);
		return result;
	}

	public void absorb(Item incoming) {
		if (hasCharges() || incoming.hasCharges()) {
			setItemStatus(itemStatus.mergeCharges(incoming.itemStatus));
		} else {
			setAmount(Math.addExact(getAmount(), incoming.getAmount()));
			itemStatus.setDurability(incoming.itemStatus.getDurability());
		}
	}

	public void setRemainingCharges(int balance) {
		if (!hasCharges() || getAmount() != 1 || getNoted())
			throw new IllegalStateException("Select a single unnoted charged item");
		itemStatus.setCharges(ItemCharges.of(getCatalogId(), java.util.Collections.singletonMap(balance, 1)));
	}

	public Item copy() {
		return copyWithItemId(itemId);
	}

	/** Detached economic staging retains opaque instance attributes as well as status. */
	public Item copyForTransaction() {
		Item copy = copy();
		copy.attributes.putAll(attributes);
		return copy;
	}

	public Item copyWithItemId(long newItemId) {
		return new Item(newItemId, itemStatus.copy());
	}
	//--------------------------------------------------------------
	//Class member modifiers----------------------------------------
	public final void setItemId(long itemId) {
		this.itemId = itemId;
	}

	public void setAmount(int amount) {
		this.itemStatus.setAmount(amount);

	}

	public void changeAmount(int delta) {
		setAmount(getAmount() + delta);
	}

	public void setNoted(boolean noted) {
		this.itemStatus.setNoted(noted);
	}

	public final void setCatalogId(int newid) {
		itemStatus.setCatalogId(newid);
	}

	public final void setItemStatus(ItemStatus itemStatus) {
		this.itemStatus = itemStatus;
	}

	public void setWielded(boolean wielded) {
		this.itemStatus.setWielded(wielded);
	}
	//---------------------------------------------------------------
	//Class Member Retrievals ----------------------------------------
	public final long getItemId() {
		return itemId;
	}

	public final ItemStatus getItemStatus() {
		return itemStatus;
	}

	public final int getCatalogId() {
		return itemStatus.getCatalogId();
	}

	private final int getCatalogIdAuthenticNoting(int maxItemId, World world) {
		if (getNoted()) {
			// Unfortunately, noted items will need to appear as some other stackable item.
			// There's no way to show a stack of an unstackable item in the authentic protocol.
			// At least when a placeholder is used, and that item is stackable,
			// most of the functions of the noted item are retained.

			// The Shantay Desert Pass is chosen due to its low value, untradability, & visual similarity to a note.
			if (maxItemId >= ItemId.SHANTAY_DESERT_PASS.id()) {
				return ItemId.SHANTAY_DESERT_PASS.id();
			}
			// an alternative placeholder stackable item supported by all clients.
			return ItemId.BRONZE_ARROWS.id();
		} else {
			if (getCatalogId() <= maxItemId) {
				return getCatalogId();
			}

			// client cannot display the item. Substitute an item it can handle.
			if (getDef(world).isStackable() || getNoted()) {
				return ItemId.BRONZE_ARROWS.id();
			} else {
				return ItemId.IRON_MACE.id();
			}
		}
	}

	private final int getUnobtaniumPlaceholderId(World world) {
		if (getDef(world).isStackable() || getNoted()) {
			return ItemId.UNOBTANIUM_STACKABLE.id();
		} else {
			return ItemId.UNOBTANIUM.id();
		}
	}

	// manipulates the item ID to report to the player depending on the limitations of their client
	public final int getSafeItemId(Player player) {
		int safeId;
		if (player.isUsingCustomClient()) {
			safeId = getCatalogId();
			if (safeId > player.getClientLimitations().maxItemId) {
				safeId = getUnobtaniumPlaceholderId(player.getWorld());
				LOGGER.warn(
					"ITEM_PLACEHOLDER_SUBSTITUTION player={} item={} amount={} noted={} safeItem={} clientVersion={} clientMaxItemId={} serverItemCount={}",
					player.getUsername(),
					getCatalogId(),
					getAmount(),
					getNoted(),
					safeId,
					player.getClientVersion(),
					player.getClientLimitations().maxItemId,
					player.getWorld().getServer().getEntityHandler().getItemCount()
				);
			}
		} else {
			safeId = getCatalogIdAuthenticNoting(player.getClientLimitations().maxItemId, player.getWorld());
		}
		return safeId;
	}

	public int getAmount() {
		return itemStatus.getAmount();
	}

	public boolean getNoted() { return itemStatus.getNoted(); }

	public boolean isWielded() {
		return itemStatus.isWielded();
	}
	//---------------------------------------------------------------
    //Various methods------------------------------------------------
	public int compareTo(Item item) {
		/*if (item.getDef().isStackable()) {
			return -1;
		}
		if (getDef().isStackable()) {
			return 1;
		}
		return item.getDef().getDefaultPrice() - getDef().getDefaultPrice();*/

		// TODO: The original bank sorting had to be broken for now because the Item doesn't have a reference to the World.
		// TODO: Said reference is not trivial to add due to static initializers in plugins. Whenever we have a solution, the getDef() calls should no longer require a world.
		return item.getCatalogId() - getCatalogId();
	}

	public int eatingHeals(World world) {
		if (!isEdible(world)) {
			return 0;
		}
		return world.getServer().getEntityHandler().getItemEdibleHeals(getCatalogId());
	}

	// Retro mechanic - old foods (cooked meat, bread and pies) healed 1 extra point each 15 cooking levels
	// https://web.archive.org/web/20020402192857/http://www.ngrunescape.com/skills.html
	public boolean canLevelDependentHeal(World world) {
		if (!isEdible(world)) {
			return false;
		}
		return world.getServer().getConfig().MEAT_HEAL_LEVEL_DEPENDENT
			&& (getCatalogId() == ItemId.COOKEDMEAT.id()
			|| getCatalogId() == ItemId.BREAD.id()
			|| getDef(world).getName().toLowerCase().contains("pie"));
	}

	public ItemCookingDef getCookingDef(World world) {
		return world.getServer().getEntityHandler().getItemCookingDef(getCatalogId());
	}

	public ItemPerfectCookingDef getPerfectCookingDef(World world) {
		return world.getServer().getEntityHandler().getItemPerfectCookingDef(getCatalogId());
	}

	public ItemDefinition getDef(World world) {
		return world.getServer().getEntityHandler().getItemDef(getCatalogId());
	}

	public ItemSmeltingDef getSmeltingDef(World world) {
		return world.getServer().getEntityHandler().getItemSmeltingDef(getCatalogId());
	}

	public ItemUnIdentHerbDef getUnIdentHerbDef(World world) {
		return world.getServer().getEntityHandler().getItemUnIdentHerbDef(getCatalogId());
	}

	public boolean isEdible(World world) {
		return world.getServer().getEntityHandler().getItemEdibleHeals(getCatalogId()) > 0;
	}

	public boolean isNoteable(World world) {
		return getDef(world).isNoteable();
	}

	public boolean isWieldable(World world) {
		return getDef(world).isWieldable();
	}

	public boolean wieldingAffectsItem(World world, Item i) {
		if (!i.isWieldable(world) || !isWieldable(world)) {
			return false;
		}
		for (int affected : world.getServer().getEntityHandler().getAffectedTypes(getDef(world).getWearableId())) {
			if (i.getDef(world).getWearableId() == affected) {
				return true;
			}
		}
		return false;
	}

	public void removeAttribute(String string) {
		attributes.remove(string);
	}

	public void setAttribute(String string, Object object) {
		attributes.put(string, object);
	}
	@SuppressWarnings("unchecked")
	public <T> T getAttribute(String string) {
		return (T) attributes.get(string);
	}

	@SuppressWarnings("unchecked")
	public <T> T getAttribute(String string, T fail) {
		T object = (T) attributes.get(string);
		if (object != null) {
			return object;
		}
		return fail;
	}
}
