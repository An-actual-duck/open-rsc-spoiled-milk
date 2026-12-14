package com.openrsc.interfaces.misc;

import com.openrsc.client.entityhandling.instances.Item;
import orsc.InterfacePalette;
import orsc.ItemSlotGrid;
import orsc.enumerations.MessageType;
import orsc.mudclient;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The manual bank tabs shared by both desktop bank layouts. */
final class BankTabStrip {
	private static final int LIMIT = 9;
	private final mudclient client;
	private final BankWorkspace workspace;
	private final Item[] icons = new Item[LIMIT + 1];
	private int[] memberships;
	private int count;
	private int active;
	private ItemSlotGrid hitBoxes;
	private int menuTab = -1;
	private int menuX;
	private int menuY;
	private boolean confirmCollapse;
	private boolean sorting;
	private int menuWidth, menuHeight;
	private static final String[] MODES = {"Manual", "Alphabetical", "Type", "ID"};
	private final int[] counts = new int[LIMIT + 1];
	int[] sorts = new int[LIMIT + 1];
	private int fingerprint;
	private int hoverTab = -1;
	private long selectionRevision = -1;
	private BankFilterSettings selectionFilter;
	private byte[] add, remove;
	private int adds, removes;

	boolean manual() { return !supported() || sorts[active] == 0; }

	private static int type(BankInterface.BankItem entry) {
		java.util.EnumSet<BankItemTag> tags = BankItemTag.classify(entry.getItem().getItemDef());
		for (BankItemTag tag : tags) if (tag.group == BankItemTag.Group.ITEM_TYPES) return tag.ordinal();
		return tags.isEmpty() ? Integer.MAX_VALUE : tags.iterator().next().ordinal();
	}

	private void sortGroup(List<BankInterface.BankItem> items) {
		int mode = sorts[active];
		if (mode == 0 || items.size() < 2) return;
		Comparator<BankInterface.BankItem> byName = Comparator.comparing(
			item -> item.getItem().getItemDef().getName(), String.CASE_INSENSITIVE_ORDER);
		Comparator<BankInterface.BankItem> byId = Comparator.comparingInt(item -> item.getItem().getCatalogID());
		Comparator<BankInterface.BankItem> order = byName.thenComparing(byId);
		if ((mode & 3) == 2) order = Comparator.comparingInt(BankTabStrip::type).thenComparing(order);
		if ((mode & 3) == 3) order = byId;
		List<BankInterface.BankItem> movable = new ArrayList<>();
		for (BankInterface.BankItem item : items) if (!item.isPinned()) movable.add(item);
		movable.sort(mode > 3 ? order.reversed() : order);
		int next = 0;
		for (int j = 0; j < items.size(); j++) if (!items.get(j).isPinned()) items.set(j, movable.get(next++));
	}

	void controls(BankWorkspaceLayout view, List<BankInterface.BankItem> items, BankFilterSettings filter, long revision) {
		int x = view.filters.x + view.gap, w = view.filters.width - 2 * view.gap;
		int h = view.button, y = view.filters.y + view.filters.height - h - view.gap;
		prepareSelection(items, filter, revision);
		drawControls(x, y, w, h, false, false, view.sort);
	}

	void legacyControls(int x, int y, List<BankInterface.BankItem> items, BankFilterSettings filter, long revision, boolean canClick) {
		prepareSelection(items, filter, revision);
		drawControls(x, y + 17, 180, 15, true, canClick, new Rectangle(x, y, 180, 15));
	}

	private void prepareSelection(List<BankInterface.BankItem> items, BankFilterSettings filter, long revision) {
		if (selectionRevision != revision || !filter.equals(selectionFilter)) {
			selectionRevision = revision;
			selectionFilter = filter;
			add = new byte[(items.size() + 7) / 8];
			remove = new byte[add.length];
			adds = removes = 0;
			if (!filter.tags.isEmpty()) {
				BankFilterSettings categories = new BankFilterSettings("", filter.tags, filter.andMode);
				for (BankInterface.BankItem item : items) {
					int slot = item.bankID;
					if (item.isPlaceholder() || !categories.matches(item.getItem().getItemDef())) continue;
					if (memberships[slot] == active) {
						remove[slot / 8] |= 1 << (slot % 8);
						removes++;
					} else {
						add[slot / 8] |= 1 << (slot % 8);
						adds++;
					}
				}
			}
		}
	}

	private boolean control(int x, int y, int w, int h, String label, boolean enabled, boolean legacy, boolean canClick) {
		if (!legacy) return workspace.button(x, y, w, h, label, false, enabled);
		boolean hover = new Rectangle(x, y, w, h).contains(client.getMouseX(), client.getMouseY());
		client.getSurface().drawBox(x, y, w, h, hover && enabled ? InterfacePalette.CONTROL_HOVER : InterfacePalette.CONTROL);
		client.getSurface().drawColoredStringCentered(x + w / 2, label, enabled ? BankWorkspace.TEXT : BankWorkspace.MUTED, 0, 0, y + h - 3);
		if (!canClick || !enabled || !hover || client.getMouseClick() != 1) return false;
		client.setMouseClick(0);
		return true;
	}

	private void drawControls(int x, int y, int w, int h, boolean legacy, boolean canClick, Rectangle sort) {
		boolean custom = active > 0;
		if (control(legacy ? x + w / 2 : x, y, legacy ? w / 2 : w, h, "Remove All (" + (custom ? removes : 0) + ")", custom && removes > 0, legacy, canClick))
			moveSelection(0, remove);
		if (!legacy) y -= h + 2;
		if (control(x, y, legacy ? w / 2 - 2 : w, h, "Add All (" + (custom ? adds : 0) + ")", custom && adds > 0, legacy, canClick))
			moveSelection(active, add);
		x = sort.x;
		y = sort.y;
		w = sort.width;
		int mode = sorts[active];
		int field = w - h - 2;
		String label = "Sort: " + MODES[mode & 3];
		if (control(x, y, field, h, legacy ? label : "", true, legacy, canClick)) {
			sorting = true;
			menuX = x;
			menuY = y + h;
			menuWidth = w;
			menuHeight = h;
		}
		if (control(x + w - h, y, h, h, legacy ? (mode > 3 ? "v" : "^") : "", mode != 0, legacy, canClick))
			send(42, active, mode ^ 4);
		if (!legacy) {
			int font = orsc.GameInterfaceSettings.textSize().labelFont;
			int inset = Math.max(3, h / 4);
			workspace.draw(workspace.fit(label, field - h - inset), x + inset,
				y + (h + client.getSurface().fontHeight(font)) / 2 - 2, font, BankWorkspace.TEXT);
			triangle(x + field - h / 2, y + h / 2, h, true, BankWorkspace.TEXT);
			triangle(x + w - h / 2, y + h / 2, h, mode > 3, mode == 0 ? InterfacePalette.BORDER : BankWorkspace.TEXT);
		}
	}

	private void triangle(int x, int y, int height, boolean down, int colour) {
		int radius = Math.max(2, height / 5);
		for (int row = 0; row < radius; row++) {
			int half = down ? radius - row - 1 : row;
			client.getSurface().drawLineHoriz(x - half, y - radius / 2 + row, half * 2 + 1, colour);
		}
	}

	private void moveSelection(int target, byte[] mask) {
		client.packetHandler.getClientStream().newPacket(199);
		client.packetHandler.getClientStream().bufferBits.putByte(43);
		client.packetHandler.getClientStream().bufferBits.putByte(active);
		client.packetHandler.getClientStream().bufferBits.putByte(target);
		client.packetHandler.getClientStream().bufferBits.putInt(fingerprint);
		for (byte bits : mask) client.packetHandler.getClientStream().bufferBits.putByte(bits & 255);
		client.packetHandler.getClientStream().finishPacket();
	}

	private void populateNewTab() {
		if (selectionFilter == null || selectionFilter.tags.isEmpty() || adds + removes == 0) {
			client.showMessage(false, null, "Drag an item onto + or select categories first.", MessageType.GAME, 0, null);
			return;
		}
		byte[] all = add.clone();
		for (int i = 0; i < all.length; i++) all[i] |= remove[i];
		moveSelection(count + 1, all);
	}

	BankTabStrip(mudclient client, BankWorkspace workspace) {
		this.client = client;
		this.workspace = workspace;
	}

	boolean receive(int[] tabs, int selected, List<BankInterface.BankItem> items) {
		boolean changed = active != selected || supported() != (tabs != null);
		memberships = tabs;
		selectionFilter = null;
		fingerprint = 1;
		java.util.Arrays.fill(counts, 0);
		active = selected;
		count = 0;
		java.util.Arrays.fill(icons, null);
		if (tabs != null) {
			for (int i = 0; i < tabs.length; i++) {
				int tab = tabs[i];
				fingerprint = 31 * (31 * fingerprint + items.get(i).getItem().getCatalogID()) + tab;
				if (!items.get(i).isPlaceholder()) {
					counts[0]++;
					if (tab != 0) counts[tab]++;
				}
				count = Math.max(count, tab);
				if (icons[tab] == null) icons[tab] = items.get(i).getItem();
			}
		}
		closeMenu();
		return changed;
	}

	boolean supported() {
		return memberships != null;
	}

	int tabAt(int x, int y) {
		return hitBoxes == null ? -1 : hitBoxes.slotAt(x, y);
	}

	boolean isCustomTab(int tab) {
		return tab >= 1 && tab <= count;
	}

	Item icon(int tab) {
		return icons[tab];
	}

	void clearHitBoxes() {
		hitBoxes = null;
	}

	byte[][] gaps;
	private final int[] starts = new int[LIMIT + 1];

	void place(int slot, int catalog, int index) {
		if (gaps == null || index < 0) return;
		for (int tab = LIMIT; tab >= 0; tab--) {
			if (starts[tab] < 0 || starts[tab] > index) continue;
			client.packetHandler.getClientStream().newPacket(199);
			client.packetHandler.getClientStream().bufferBits.putByte(44);
			client.packetHandler.getClientStream().bufferBits.putShort(slot);
			client.packetHandler.getClientStream().bufferBits.putShort(catalog);
			client.packetHandler.getClientStream().bufferBits.putByte(tab);
			client.packetHandler.getClientStream().bufferBits.putShort(index - starts[tab]);
			client.packetHandler.getClientStream().finishPacket();
			return;
		}
	}

	ArrayList<BankInterface.BankItem> filter(ArrayList<BankInterface.BankItem> items, int columns, boolean filtered) {
		if (!supported()) return items;
		java.util.Arrays.fill(starts, -1);
		if (active > 0) {
			items.removeIf(item -> memberships[item.bankID] != active);
		} else {
			items.sort(Comparator.comparingInt(item -> memberships[item.bankID]));
		}
		ArrayList<BankInterface.BankItem> result = new ArrayList<>();
		for (int start = 0; start < items.size();) {
			int end = start + 1;
			int group = memberships[items.get(start).bankID];
			while (end < items.size() && memberships[items.get(end).bankID] == group) end++;
			List<BankInterface.BankItem> section = items.subList(start, end);
			sortGroup(section);
			while (result.size() % columns != 0) result.add(null);
			starts[group] = result.size();
			if (filtered || !manual() || gaps == null) {
				result.addAll(section);
			} else {
				byte[] mask = gaps[group];
				int cell = 0;
				for (BankInterface.BankItem entry : section) {
					while (cell / 8 < mask.length && (mask[cell / 8] & (1 << (cell % 8))) != 0) {
						result.add(null);
						cell++;
					}
					result.add(entry);
					cell++;
				}
			}
			start = end;
		}
		return result;
	}

	void draw(int left, int top, int width, int height, int font, boolean canClick) {
		int step = Math.max(1, Math.min(height + 14, width / (LIMIT + 2)));
		int visible = count + 1 + (count < LIMIT ? 1 : 0);
		hitBoxes = new ItemSlotGrid(left, top, step, height, visible, visible, 0);
		int hover = hoverTab = tabAt(client.getMouseX(), client.getMouseY());
		for (int tab = 0; tab < visible; tab++) {
			int x = left + tab * step;
			int w = Math.max(1, step - 2);
			int colour = tab == active ? InterfacePalette.CONTROL_SELECTED
				: tab == hover ? InterfacePalette.CONTROL_HOVER : InterfacePalette.ROW;
			client.getSurface().drawBoxAlpha(x, top, w, height, colour, 228);
			client.getSurface().drawBoxBorder(x, w, top, height, BankWorkspace.BORDER);
			if (isCustomTab(tab) && icons[tab] != null) {
				int iconWidth = Math.max(1, w - 4);
				int iconHeight = Math.min(height - 2, Math.max(1, iconWidth * 2 / 3));
				workspace.drawItem(icons[tab], x + (w - iconWidth) / 2, top + (height - iconHeight) / 2,
					iconWidth, iconHeight, 0xFFFFFFFF);
			} else {
				client.getSurface().drawColoredStringCentered(x + w / 2, tab == 0 ? "All" : "+", BankWorkspace.TEXT,
					0, font, top + (height + client.getSurface().fontHeight(font)) / 2 - 3);
			}
		}
		if (!canClick || hover < 0) return;
		if (client.getMouseClick() == 2 && isCustomTab(hover)) {
			menuTab = hover;
			menuX = client.getMouseX();
			menuY = client.getMouseY();
			client.setMouseClick(0);
		} else if (client.getMouseClick() == 1) {
			if (hover <= count) select(hover);
			else populateNewTab();
			client.setMouseClick(0);
		}
	}

	boolean hasMenu() {
		return sorting || menuTab >= 0;
	}

	boolean boundary(int index) {
		if (supported() && active == 0) for (int start : starts) if (start == index) return true;
		return false;
	}

	String hint() {
		if (!supported() || hoverTab < 0) return "";
		if (hoverTab > count) return "Create tab from selected categories or drag an item here";
		return (hoverTab == 0 ? "All" : "Tab " + (hoverTab + 1)) + " - " + counts[hoverTab] + " occupied slots";
	}

	void closeMenu() {
		sorting = confirmCollapse = false;
		menuTab = -1;
	}

	void drawMenu(int font) {
		if (sorting) {
			for (int j = 0; j < MODES.length; j++) {
				int y = menuY + j * menuHeight;
				boolean hover = new Rectangle(menuX, y, menuWidth, menuHeight).contains(client.getMouseX(), client.getMouseY());
				client.getSurface().drawBox(menuX, y, menuWidth, menuHeight, hover ? InterfacePalette.CONTROL_HOVER : InterfacePalette.PANEL);
				workspace.draw(MODES[j], menuX + 5, y + (menuHeight + client.getSurface().fontHeight(font)) / 2 - 2, font, BankWorkspace.TEXT);
				if (hover && client.getMouseClick() == 1) send(42, active, j);
			}
			if (client.getMouseClick() != 0) {
				client.setMouseClick(0);
				closeMenu();
			}
			return;
		}
		String action = confirmCollapse ? "Confirm collapse into Tab 1" : "Collapse tab";
		int width = client.getSurface().stringWidth(font, action) + 12;
		int height = client.getSurface().fontHeight(font) + 8;
		int x = Math.max(0, Math.min(menuX, client.getGameWidth() - width));
		int y = Math.max(0, Math.min(menuY, client.getGameHeight() - height));
		boolean hover = new Rectangle(x, y, width, height).contains(client.getMouseX(), client.getMouseY());
		client.getSurface().drawBoxAlpha(x, y, width, height,
			hover ? InterfacePalette.CONTROL_HOVER : InterfacePalette.PANEL, 255);
		client.getSurface().drawBoxBorder(x, width, y, height, BankWorkspace.BORDER);
		workspace.draw(action, x + 6, y + height - 5, font, BankWorkspace.TEXT);
		if (client.getMouseClick() != 0) {
			if (hover && client.getMouseClick() == 1) {
				if (!confirmCollapse) {
					confirmCollapse = true;
					client.setMouseClick(0);
					return;
				}
				send(40, menuTab);
			}
			closeMenu();
			client.setMouseClick(0);
		}
	}

	void select(int tab) {
		if (tab != active && tab >= 0 && tab <= count) send(38, tab);
	}

	void swap(int from, int to) {
		if (from != to && isCustomTab(from) && isCustomTab(to)) send(41, from, to);
	}

	void move(int slot, int catalog, int tab) {
		if (tab < 0 || tab > LIMIT || memberships[slot] == tab) return;
		client.packetHandler.getClientStream().newPacket(199);
		client.packetHandler.getClientStream().bufferBits.putByte(39);
		client.packetHandler.getClientStream().bufferBits.putShort(slot);
		client.packetHandler.getClientStream().bufferBits.putShort(catalog);
		client.packetHandler.getClientStream().bufferBits.putByte(tab);
		client.packetHandler.getClientStream().finishPacket();
	}

	private void send(int option, int... bytes) {
		client.packetHandler.getClientStream().newPacket(199);
		client.packetHandler.getClientStream().bufferBits.putByte(option);
		for (int value : bytes) client.packetHandler.getClientStream().bufferBits.putByte(value);
		client.packetHandler.getClientStream().finishPacket();
	}
}
