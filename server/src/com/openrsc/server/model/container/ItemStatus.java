package com.openrsc.server.model.container;

public class ItemStatus {
	private int catalogId;
	private int amount;
	private boolean noted;
	private boolean wielded;
	private int durability;
	private ItemCharges charges;

	/** Immutable charge groups can be shared until one copy replaces its balance. */
	public ItemStatus copy() {
		ItemStatus copy = new ItemStatus();
		copy.catalogId = catalogId;
		copy.amount = amount;
		copy.noted = noted;
		copy.wielded = wielded;
		copy.durability = durability;
		copy.charges = charges;
		return copy;
	}

	public ItemCharges getCharges() { return charges; }

	public void setCharges(ItemCharges value) {
		if (value == null || value.catalog() != catalogId || value.quantity() != amount || amount <= 0)
			throw new IllegalArgumentException("Charges do not match item");
		charges = value;
	}

	public ItemStatus() {
		this.catalogId = -1;
		this.amount = 0;
		this.noted = false;
		this.wielded = false;
		this.durability = 100;
	}

	/** Stage a withdrawal on a detached status. A zero remainder removes the parent row. */
	public ItemStatus splitCharges(int quantity, Integer exactBalance) {
		if (charges == null || wielded) throw new IllegalStateException("Expected unequipped charged stack");
		ItemCharges.Split split = exactBalance == null ? charges.take(quantity)
			: charges.takeExact(exactBalance, quantity);
		ItemStatus selected = copy();
		selected.charges = split.selected;
		selected.amount = split.selected.quantity();
		charges = split.remaining;
		amount = split.remaining.quantity();
		return selected;
	}

	/** Build a replacement status without mutating either input during admission checks. */
	public ItemStatus mergeCharges(ItemStatus incoming) {
		if (charges == null || incoming.charges == null || amount == 0 || incoming.amount == 0
			|| incoming == this || wielded || incoming.wielded || noted != incoming.noted
			|| durability != incoming.durability)
			throw new IllegalArgumentException("Incompatible charged items");
		ItemStatus combined = copy();
		combined.charges = charges.merge(incoming.charges);
		combined.amount = combined.charges.quantity();
		return combined;
	}

	public int getCatalogId() {
		return catalogId;
	}

	public void setCatalogId(int catalogId) {
		if (charges != null && this.catalogId != catalogId)
			throw new IllegalStateException("Charged items require explicit conversion");
		this.catalogId = catalogId;
	}

	public int getAmount() {
		return amount;
	}

	public void setAmount(int amount) {
		if (charges != null && this.amount != amount)
			throw new IllegalStateException("Split or merge charges with the quantity");
		if (amount < 0) {
			amount = 0;
		}
		this.amount = amount;
	}

	public boolean getNoted() {
		return noted;
	}

	public void setNoted(boolean noted) {
		this.noted = noted;
	}

	public boolean isWielded() { return wielded; }

	public void setWielded(boolean wielded) { this.wielded = wielded; }

	public int getDurability() {
		return durability;
	}

	public void setDurability(int durability) {
		if (durability < 0) {
			durability = 0;
		} else if (durability > 10000) {
			durability = 10000;
		}
		this.durability = durability;
	}
}
