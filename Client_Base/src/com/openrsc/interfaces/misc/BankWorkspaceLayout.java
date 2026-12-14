package com.openrsc.interfaces.misc;

import java.awt.Rectangle;
import orsc.GameInterfaceSettings;
import orsc.mudclient;

/** Shared screen bounds for the bank preview's drawing, scrolling and hit tests. */
final class BankWorkspaceLayout {
	final Rectangle filters;
	final Rectangle bank;
	final Rectangle actions;
	final Rectangle stock;
	final Rectangle carried;
	final Rectangle sort;
	final int scrollWidth;
	final int font;
	final int titleFont;
	final int line;
	final int gap;
	final int header;
	final int button;
	final int actionButton;
	final int actionGap;
	final int tabHeight;
	final int stockColumns;
	final int stockRows;
	final int stockCellWidth;
	final int stockCellHeight;

	BankWorkspaceLayout(mudclient client, boolean hasPresets, boolean hasNotes) {
		font = GameInterfaceSettings.textSize().labelFont;
		titleFont = GameInterfaceSettings.textSize().bodyFont;
		line = client.getSurface().fontHeight(font);
		gap = size(8);
		header = Math.max(size(34), client.getSurface().fontHeight(titleFont) + gap);
		button = Math.max(size(25), line + 4);
		tabHeight = Math.max(size(35), line + 6);
		scrollWidth = Math.max(12, size(18));
		int windowWidth = Math.min(size(1244), client.getGameWidth() - 2 * gap);
		int filtersWidth = Math.min(windowWidth / 4,
			Math.max(size(230), client.getSurface().stringWidth(font, "Crafting: Jewelry") + 5 * gap + scrollWidth));
		int actionsWidth = Math.min(windowWidth / 3,
			Math.max(size(279), client.getSurface().stringWidth(font, "Deposit all inventory") + 4 * gap));
		int bankWidth = windowWidth - filtersWidth - actionsWidth - 2 * gap;
		int bottom = client.getCraftingPanelBottom();
		int height = Math.min(size(570), bottom - 2 * gap);
		int x = (client.getGameWidth() - windowWidth) / 2;
		int y = (bottom - height) / 2;
		filters = new Rectangle(x, y, filtersWidth, height);
		bank = new Rectangle(x + filtersWidth + gap, y, bankWidth, height);
		actions = new Rectangle(bank.x + bank.width + gap, y, actionsWidth, height);

		int stockWidth = bank.width - 2 * gap;
		stockColumns = Math.max(1, stockWidth / Math.max(size(54), client.getSurface().stringWidth(font, "999M") + 4));
		stockCellWidth = stockWidth / stockColumns;
		stockCellHeight = Math.max(size(39), line + 8);
		int sortWidth = Math.min(stockColumns * stockCellWidth,
			client.getSurface().stringWidth(font, "Sort: Alphabetical") + 2 * gap + button * 2);
		sort = new Rectangle(bank.x + gap + stockColumns * stockCellWidth - sortWidth,
			y + header + tabHeight + 2 * gap, sortWidth, button);
		int stockTop = sort.y + button + Math.max(3, gap / 2);
		int footer = button + line + 2 * gap;
		stockRows = Math.max(1, (y + height - stockTop - footer) / stockCellHeight);
		stock = new Rectangle(bank.x + gap, stockTop, stockColumns * stockCellWidth, stockRows * stockCellHeight);

		int actionRows = 4 + (hasPresets ? 2 : 0) + (hasNotes ? 1 : 0);
		actionGap = Math.min(4, gap / 2);
		int carryTarget = 2 * Math.max(size(30), line + 6) + line + 4 + actionGap;
		int actionHeight = (height - header - 2 * gap - line - carryTarget) / actionRows - actionGap;
		actionButton = Math.min(button, Math.max(line + 3, actionHeight));
		int carryTop = y + header + 2 * gap + actionRows * (actionButton + actionGap) + line;
		carried = new Rectangle(actions.x + gap, carryTop, actionsWidth - 2 * gap, y + height - carryTop - gap);
	}

	boolean contains(int x, int y) {
		return filters.contains(x, y) || bank.contains(x, y) || actions.contains(x, y);
	}

	static int size(int pixels) {
		return GameInterfaceSettings.size().pixels(pixels);
	}
}
