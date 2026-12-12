package orsc;

/** Slot geometry shared by rendering and desktop pointer hit tests. */
public final class ItemSlotGrid {
	private final int left, top, cellWidth, cellHeight, columns, slots, firstSlot;

	public ItemSlotGrid(int left, int top, int cellWidth, int cellHeight, int columns, int slots, int firstSlot) {
		this.left = left;
		this.top = top;
		this.cellWidth = cellWidth;
		this.cellHeight = cellHeight;
		this.columns = columns;
		this.slots = slots;
		this.firstSlot = firstSlot;
	}

	public int slotAt(int x, int y) {
		if (x < left || x >= left + columns * cellWidth || y < top) return -1;
		int slot = (y - top) / cellHeight * columns + (x - left) / cellWidth;
		return slot < slots ? firstSlot + slot : -1;
	}
}
