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

	BankTabStrip(mudclient client, BankWorkspace workspace) {
		this.client = client;
		this.workspace = workspace;
	}

	boolean receive(int[] tabs, int selected, List<BankInterface.BankItem> items) {
		boolean changed = active != selected || supported() != (tabs != null);
		memberships = tabs;
		active = selected;
		count = 0;
		java.util.Arrays.fill(icons, null);
		if (tabs != null) {
			for (int i = 0; i < tabs.length; i++) {
				int tab = tabs[i];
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

	ArrayList<BankInterface.BankItem> filter(ArrayList<BankInterface.BankItem> items) {
		if (!supported()) return items;
		if (active > 0) {
			items.removeIf(item -> memberships[item.bankID] != active);
		} else {
			items.sort(Comparator.comparingInt(item -> memberships[item.bankID] == 0
				? LIMIT + 1 : memberships[item.bankID]));
		}
		return items;
	}

	void draw(int left, int top, int width, int height, int font, boolean canClick) {
		int step = Math.max(1, Math.min(height + 14, width / (LIMIT + 2)));
		int visible = count + 1 + (count < LIMIT ? 1 : 0);
		hitBoxes = new ItemSlotGrid(left, top, step, height, visible, visible, 0);
		int hover = tabAt(client.getMouseX(), client.getMouseY());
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
			else client.showMessage(false, null, "Drag an item onto + to create a tab.", MessageType.GAME, 0, null);
			client.setMouseClick(0);
		}
	}

	boolean hasMenu() {
		return menuTab >= 0;
	}

	void closeMenu() {
		menuTab = -1;
	}

	void drawMenu(int font) {
		String action = "Collapse tab";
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
			if (hover && client.getMouseClick() == 1) send(40, menuTab);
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
