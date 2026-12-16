package com.openrsc.interfaces.misc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.instances.Item;
import com.openrsc.client.entityhandling.instances.ChargeSummary;
import com.openrsc.client.model.Sprite;
import orsc.Config;
import orsc.enumerations.InputXAction;
import orsc.enumerations.MessageType;
import orsc.InterfacePalette;
import orsc.ItemDrag;
import orsc.ItemSlotGrid;
import orsc.graphics.gui.InputXPrompt;
import orsc.mudclient;
import orsc.util.BankUtil;
import orsc.util.GenUtil;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

import static orsc.Config.*;
import static orsc.net.Opcodes.Out.ITEM_REMOVE_TO_BANK;
import static orsc.osConfig.C_MENU_SIZE;

public final class CustomBankInterface extends BankInterface {
	private static final int HOVER_TOOLTIP_FONT = 0;
	private static int fontSize = Config.isAndroid() ? C_MENU_SIZE : 1;
	private static int fontSizeHeight;
	private static final int FILTER_PANEL_WIDTH = 158;
	private static final int FILTER_PANEL_GAP = 4;
	private static final int FILTER_ROW_HEIGHT = 13;
	private static final int INTERFACE_OPTION_BANK_ITEM_PIN = 23;
	private static final int INVENTORY_SCROLLBAR_WIDTH = 12;
	private static final int INVENTORY_VIEWPORT_X_OFFSET = 6;
	private static final int INVENTORY_VIEWPORT_Y_OFFSET = 225;
	private int[] equipmentViewOrder = new int[]{0, 1, 2, 7, 4, 3, 8, 9, 5, 6, 10, 11};
	private final int presetCount = 2;
	public Preset[] presets = new Preset[presetCount];
	public int selectedInventorySlot = -1;
	private int selectedEquipmentSlot = -1;
	private int selectedPresetSlot = 0;
	private int selectedPresetTab = -1;
	public int bankSearch;
	public int bankScroll;
	public int lastXAmount = 0;
	private int hotkey = -1;
	private boolean saveXAmount = false;
	private boolean rightClickMenu;
	private int organizeMode = 0;
	private boolean insertBankItems;
	private static final int[] TRANSFER_AMOUNTS = {1, 5, 10, 0, Integer.MAX_VALUE};
	private int quantityMode;
	private WorkspaceItem workspaceSelection;
	private final Map<Integer, BankCharges> chargeSlots = new java.util.HashMap<>();
	private int chargePage = -1;

	private static final class BankCharges {
		final int cap;
		final String summary;
		final java.util.BitSet levels;

		BankCharges(int amount, int cap, int empty, int full, long total, java.util.BitSet levels) {
			this.cap = cap;
			this.levels = levels;
			summary = full + " full, " + (amount - full - empty) + " partial, " + empty + " empty, " + total + " charges";
		}
	}

	public void receiveChargeLevels(int slot, int cap, int empty, int full, long total, java.util.BitSet levels) {
		if (slot < 0 || slot >= bankItems.size() || cap <= 0 || levels.isEmpty() || levels.length() > cap + 1) return;
		chargeSlots.put(slot, new BankCharges(bankItems.get(slot).getItem().getAmount(), cap, empty, full, total, levels));
	}
	private WorkspaceItem pressedItem;
	private int pressedTab = -1;
	private long itemPressedAt;
	private boolean itemHeld;
	private int pressX, pressY;
	private boolean desktopItemPress;
	private BankRelease desktopRelease;
	private ItemSlotGrid bankItemGrid;
	private ItemSlotGrid carriedItemGrid;
	private ArrayList<BankItem> visibleStock;
	private boolean pointerOverBankStock;
	private int hoveredBankSlot = -1;
	private int hoveredCarriedSlot = -1;
	private boolean equipmentMode = false;
	private boolean presetMode = false;
	private int rightClickMenuX;
	private int rightClickMenuY;
	private boolean swapNoteMode;
	private boolean swapCertMode;
	private int x, y;
	private int[] bankItemSelector = {0, 0, 40, 80, 120, 160, 200};
	private BankTabShow bankTabShow = BankTabShow.FIRST_ITEM_IN_TAB;
	private long totalWealth;
	private final EnumSet<BankItemTag> selectedTags = EnumSet.noneOf(BankItemTag.class);
	private boolean filterAndMode;
	private boolean filterDrawerOpen;
	private int filterPanelX;
	private boolean filterPanelDocked;
	private int inventoryScrollRow;
	private boolean draggingInventoryScrollbar;
	private final BankWorkspace workspace;
	private final BankTabStrip itemTabs;
	private long contentsRevision;

	public CustomBankInterface(mudclient mc) {
		super(mc);
		workspace = new BankWorkspace(this, mc);
		itemTabs = new BankTabStrip(mc, workspace);
		if (Config.S_WANT_CUSTOM_BANKS) {
			width = 509;
			height = 331;
			x = (mc.getGameWidth() - width) / 2;
			y = (mc.getGameHeight() - height) / 2;
			bankScroll = bank.addScrollingList(x + 4, y + 21, width - 5, 172, 500, 7, true);
			bankSearch = bank.addLeftTextEntry(x + 8, y + 45, FILTER_PANEL_WIDTH - 16, 18, 0, 30, false, true);
		}
	}

	private void positionLegacyBank() {
		filterPanelDocked = mc.getGameWidth() >= width + FILTER_PANEL_WIDTH + FILTER_PANEL_GAP + 4;
		if (filterPanelDocked) {
			filterPanelX = (mc.getGameWidth() - width - FILTER_PANEL_WIDTH - FILTER_PANEL_GAP) / 2;
			x = filterPanelX + FILTER_PANEL_WIDTH + FILTER_PANEL_GAP;
			filterDrawerOpen = true;
		} else {
			x = (mc.getGameWidth() - width) / 2;
			filterPanelX = x + 4;
		}
		y = (mc.getGameHeight() - height) / 2 - 3;
		bank.reposition(bankSearch, filterPanelX + 8, y + 45, FILTER_PANEL_WIDTH - 16, 18);
		bank.setTextFont(bankSearch, 0);
		bank.reposition(bankScroll, x + 4, y + 57, width - 5, 137);
		inventoryScrollRow = BankInventoryViewport.clampScrollRow(
			inventoryScrollRow, mc.getInventoryCapacity());
	}

	private boolean drawLegacyBankHeader() {
		int tapPresetXOffset = x + 380 - presetCount * 17;
		int tapPresetYOffset = y + 3;
		mc.getSurface().drawBox(x, y, width, 21, 192);
		int colour = 0x989898;
		mc.getSurface().drawBoxAlpha(x, y + 21, width, 309, colour, 160);
		mc.getSurface().drawBoxBorder(x, width, y, 331, 0x000000);

		int wealthLength = String.valueOf(totalWealth).length();
		drawString("Total wealth: " + this.totalWealth + " gp", x + (196 - (4 * wealthLength)), y + 15, 1, 0xFFFF00);

		int j3 = 0xFFFFFF;
		if (mc.getMouseX() > x + 415 && mc.getMouseY() >= y && mc.getMouseX() < x + width && mc.getMouseY() < y + 12 + 9) {
			j3 = 16711680;
		}
		if (S_WANT_BANK_PRESETS) {
			if (mc.getMouseX() >= tapPresetXOffset && mc.getMouseX() < tapPresetXOffset + presetCount * 17
				&& mc.getMouseY() >= tapPresetYOffset && mc.getMouseY() < tapPresetYOffset + 17) {
				if (mc.mouseButtonClick == 0)
					selectedPresetTab = (mc.getMouseX() - tapPresetXOffset) / 17;
				else if (selectedPresetTab != -1){
					loadPreset(selectedPresetTab);
					mc.mouseButtonClick = 0;
				}
			} else if (mc.mouseButtonClick == 1 && mc.getMouseX() > x + 380 && mc.getMouseX() < x + 420
				&& mc.getMouseY() >= y && mc.getMouseY() < y + 12 + 9) {
				presetMode = true;
			} else
				selectedPresetTab = -1;

			for (int p = 0; p < presetCount; p++) {
				mc.getSurface().drawBoxAlpha(tapPresetXOffset + 17 * p, tapPresetYOffset, 17, 17, selectedPresetTab == p ? 0x7E1F1C : 0x5A5A55 , 160);
				mc.getSurface().drawBoxBorder(tapPresetXOffset + 17 * p, 17, tapPresetYOffset, 17, 0x000000);
				drawString("" + (p + 1), tapPresetXOffset + 17 * p + 6, tapPresetYOffset + fontSizeHeight, 1, 0xFFFFFF);

			}

			mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.GUIPARTS.BANK_PRESET_OPTIONS.getDef()),
				x + 390, y + 3, 17, 17, 0, 0, 0,false, 0, 0, 0xCCFFFFFF);
		}

		drawString("Close Window", x + 401 + 19, y + 15, 1, j3);
		if (!filterPanelDocked) {
			drawFilterDrawerButton();
		}

		if (hasItemTabs()) {
			itemTabs.legacyControls(x + width - 186, y + 23, bankItems, currentBankFilters(), contentsRevision, workspaceCanClick());
			drawItemTabs(x + 6, y + 23, width - 196, 32, 1);
		} else drawLegacyBankPages();

		boolean filterPanelVisible = filterPanelDocked || filterDrawerOpen;
		if (filterPanelVisible && !itemTabs.hasMenu()) {
			handleFilterPanelClick();
		}
		if (!filterPanelDocked && filterDrawerOpen) {
			drawFilterPanel();
			bank.drawPanel();
			return true;
		}

		return false;
	}

	private void drawLegacyBankPages() {
		int tabWidth = 48;
		int tabHeight = 32;
		int tabX = x + 6;
		int tabY = y + 23;
		int bankPages = 0;
		if (bankItems.size() > 0 && bankItems.size() <= 40) {
			if (mc.bankPage == 2)
				mc.bankPage = 1;
			bankPages = 1;
		} else if (bankItems.size() > 40 && bankItems.size() <= 80) {
			if (mc.bankPage == 3)
				mc.bankPage = 2;
			bankPages = 2;
		} else if (bankItems.size() > 80 && bankItems.size() <= 120) {
			if (mc.bankPage == 4)
				mc.bankPage = 3;
			bankPages = 3;
		} else if (bankItems.size() > 120 && bankItems.size() <= 160) {
			if (mc.bankPage == 5)
				mc.bankPage = 4;
			bankPages = 4;
		} else if (bankItems.size() > 160 && bankItems.size() <= 200) {
			if (mc.bankPage == 6)
				mc.bankPage = 5;
			bankPages = 5;
		} else if (bankItems.size() > 200) {
			bankPages = 6;
		}

		for (int tabs = 0; tabs < bankPages + 1; tabs++) {
			int colorTab = 0x5A5A55;
			if (tabs == mc.bankPage) {
				colorTab = 0x989898;
			}
			mc.getSurface().drawBoxAlpha(tabX, tabY, tabWidth, tabHeight, colorTab, 192);
			mc.getSurface().drawBoxBorder(tabX, tabWidth + 1, tabY, tabHeight, 0x2D2C24);
			mc.getSurface().drawBoxBorder(tabX + 1, tabWidth - 1, tabY + 1, tabHeight - 2, 0x706452);
			int first_item = -1;
			for (BankItem bankItem : bankItems) {
				if (bankItem.getItem().getCatalogID() > 0) {
					first_item = bankItems.get(bankItemSelector[tabs]).getItem().getCatalogID();
					break;
				}
			}
			if (tabs != 0) {
				switch (bankTabShow) {
					case DIGIT:
						mc.getSurface().drawString("" + tabs, tabX, tabY, 0xFFFFFF, 1);
						break;
					case FIRST_ITEM_IN_TAB:
						mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.getItemDef(first_item)),
							tabX, tabY, 48, 32, EntityHandler.getItemDef(first_item).getPictureMask(), 0, EntityHandler.getItemDef(first_item).getBlueMask(),false, 0, 1);
						mc.getSurface().drawString("" + tabs, tabX + 2, tabY + 12, 0xFFFFFF, 3);
						break;
				}
			} else {
				mc.getSurface().drawString("ALL", tabX + 15, tabY + 20, 0xFFFFFF, 1);
			}
			if (mc.inputX_Action == InputXAction.ACT_0 && mc.mouseButtonClick != 0) {
				if (mc.getMouseX() > tabX && mc.getMouseY() >= tabY && mc.getMouseX() < tabX + tabWidth && mc.getMouseY() < tabY + tabHeight) {
					clearFilters();
					mc.bankPage = tabs;
					mc.setMouseClick(0);
				}
			}
			tabX += 51;
		}
	}

	private void handleLegacyBankControls(int modeWidth, int modeOffset) {
		if (pressedItem != null || pressedTab >= 0 || itemTabs.hasMenu()) return;
		boolean filterPanelVisible = filterPanelDocked || filterDrawerOpen;
		if (mc.getMouseClick() != 0 || mc.getMouseButtonDownTime() >= 0) {
			boolean insideBank = mc.getMouseX() >= x && mc.getMouseX() <= x + width
				&& mc.getMouseY() >= y && mc.getMouseY() <= y + height;
			boolean insideFilters = filterPanelVisible && mc.getMouseX() >= filterPanelX
				&& mc.getMouseX() <= filterPanelX + FILTER_PANEL_WIDTH
				&& mc.getMouseY() >= y && mc.getMouseY() <= y + height;
			if (!insideBank && !insideFilters) {
				if (!rightClickMenu && mc.mouseButtonClick != 0) {
					resetVar();
					bankClose();
				}
			}

			if (mc.getMouseClick() != 0 && !rightClickMenu) {
				if (mc.getMouseX() >= x + 420 && mc.getMouseY() >= y && mc.getMouseX() < x + width
					&& mc.getMouseY() < y + 12 + 9) { // close bank button
					resetVar();
					bankClose();
				} else if (mc.getMouseX() >= x + 8 && mc.getMouseX() <= x + 83 && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					if (equipmentMode)
						sendDepositAllEquipment();
					else
						sendDepositAllInventory();
				} else if (Config.S_WANT_EQUIPMENT_TAB && mc.getMouseX() >= modeOffset - 68
					&& mc.getMouseX() < modeOffset - 40 && mc.getMouseY() > y + 197 && mc.getMouseY() < y + 225) {
					equipmentMode = false;
					selectedInventorySlot = -1;
					selectedBankSlot = -1;
					selectedEquipmentSlot = -1;
					rightClickMenu = false;
				} else if (Config.S_WANT_EQUIPMENT_TAB && mc.getMouseX() >= modeOffset - 40
					&& mc.getMouseX() < modeOffset - 12 && mc.getMouseY() > y + 197 && mc.getMouseY() < y + 225) {
					equipmentMode = true;
					selectedInventorySlot = -1;
					selectedBankSlot = -1;
					selectedEquipmentSlot = -1;
					rightClickMenu = false;
					swapNoteMode = false;
				} else if (mc.getMouseX() >= x + 349 && mc.getMouseX() <= x + 422 && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					swapNoteMode = false;
				} else if (!equipmentMode && mc.getMouseX() >= x + 423 && mc.getMouseX() <= x + 498 && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					swapNoteMode = true;
				} else if (mc.getMouseX() >= modeOffset && mc.getMouseX() <= modeOffset + modeWidth && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					organizeMode = 1;
				} else if (mc.getMouseX() >= modeOffset + modeWidth && mc.getMouseX() <= modeOffset + 2 * modeWidth && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					organizeMode = 2;
				} else if (mc.getMouseX() >= modeOffset + 2 * modeWidth && mc.getMouseX() <= modeOffset + 3 * modeWidth && mc.getMouseY() >= y + 206
					&& mc.getMouseY() <= y + 220) {
					organizeMode = 0;
				}
			}
		}
	}

	private void drawLegacyStockTile(BankItem bankItem, ItemDef bankDef, int drawX, int drawY) {
		int boxColour = 0xd0d0d0;
		int boxColourGreyed = 0x101010;
		if (!equipmentMode || (equipmentMode && bankDef != null && bankDef.isWieldable()))
			mc.getSurface().drawBoxAlpha(drawX, drawY, 49, 34, boxColour, 160);
		else
			mc.getSurface().drawBoxAlpha(drawX, drawY, 49, 34, boxColourGreyed, 160);

		mc.getSurface().drawBoxBorder(drawX, 50, drawY, 35, 0);
		if (bankItem == null) return;
		if (bankItem.isPinned()) {
			mc.getSurface().drawBoxBorder(drawX, 50, drawY, 35, 0xFFD24A);
		}

		// Noted Items
		if (bankItem.getItem().getCatalogID() != -1) {
			ItemDef def = bankItem.getItem().getItemDef();
			if (!isDraggingItem(true, bankItem.bankID)) {
				final int itemTint = bankItem.isPlaceholder()
					? 0x60FFFFFF
					: (equipmentMode && !def.isWieldable()) ? 0x60FFFFFF : 0xFFFFFFFF;
				mc.getSurface().drawSpriteClipping(mc.spriteSelect(def), drawX, drawY, 48, 32,
					def.getPictureMask(), 0, def.getBlueMask(), false, 0, 1, itemTint);
				if (bankItem.getItem().getNoted()) {
					if (S_WANT_CERT_AS_NOTES) {
						mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.noteDef), drawX, drawY, 48, 32,
							EntityHandler.noteDef.getPictureMask(), 0, EntityHandler.noteDef.getBlueMask(), false, 0, 1, itemTint);
						mc.getSurface().drawSpriteClipping(mc.spriteSelect(def), drawX + 7,
							drawY + 8, 29, 19, def.getPictureMask(), 0,
							def.getBlueMask(), false, 0, 1);
					} else {
						mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.certificateDef), drawX, drawY, 48, 32,
							EntityHandler.certificateDef.getPictureMask(), 0, EntityHandler.certificateDef.getBlueMask(), false, 0, 1, itemTint);
					}
				} else {
					mc.getSurface().drawSpriteClipping(mc.spriteSelect(def), drawX, drawY, 48, 32,
						def.getPictureMask(), 0, def.getBlueMask(), false, 0, 1, itemTint);
				}

				// If we hover over the stack, display the full amount
				if (mc.getMouseX() >= drawX && mc.getMouseX() <=  drawX + 48
					&& mc.getMouseY() >= drawY && mc.getMouseY() <= drawY + 32) {
					drawString("" + bankItem.getItem().getAmount(), drawX + 1, drawY + 10, 1, 0x00ff00);
				} else {
					drawString(mudclient.formatStackAmount(bankItem.getItem().getAmount()), drawX + 1, drawY + 10, 1,
						bankItem.isPlaceholder() ? 0xFFD24A : (equipmentMode && !def.isWieldable()) ? 0x404040 : 65280);
				}
				if (bankItem.isPinned()) {
					drawString("P", drawX + 40, drawY + 29, 1, 0xFFD24A);
				}
			}
		}

	}

	@Override
	public synchronized boolean onRender() {
		if (!Config.S_WANT_CUSTOM_BANKS) return super.onRender();
		bankItemGrid = carriedItemGrid = null;
		itemTabs.clearHitBoxes();

		BankWorkspaceLayout view = usesWorkspace() ? workspace.begin(S_WANT_BANK_PRESETS, S_WANT_BANK_NOTES) : null;
		if (view != null) {
			x = view.bank.x;
			y = view.bank.y;
			bank.hide(bankScroll);
		} else {
			positionLegacyBank();
		}
		fontSizeHeight = mc.getSurface().fontHeight(fontSize);

		if (presetMode) {
			if (view == null) renderPresetEdit();
			else renderWorkspacePresets(view);
			if (mc.inputX_Action == InputXAction.ACT_0) mc.setMouseClick(0);
			hotkey = -1;
			return true;
		}

		if (mc.controlPressed) {
			switch (hotkey) {
				case (int)'1':
					loadPreset(0);
					break;
				case (int)'2':
					loadPreset(1);
					break;
				case 4:
					if (equipmentMode) sendDepositAllEquipment();
					else sendDepositAllInventory();
					break;
				default:
					break;
			}
		}
		if (hotkey == 27) {
			bankClose();
			hotkey = -1;
			return true;
		}
		hotkey = -1;

		int modeWidth = Config.S_WANT_EQUIPMENT_TAB ? 55 : 75;
		int modeOffset = x + (Config.S_WANT_EQUIPMENT_TAB ? 162 : 112);
		if (view == null) {
			if (drawLegacyBankHeader()) {
				cancelItemPress();
				return true;
			}
			handleLegacyBankControls(modeWidth, modeOffset);
		} else {
			if (workspaceCanClick() && mc.getMouseClick() == 1 && !view.contains(mc.getMouseX(), mc.getMouseY())) {
				bankClose();
				mc.setMouseClick(0);
				return true;
			}
			workspace.drawCatalog();
			workspace.drawFilters();
			drawWorkspaceActions(view);
			if (!mc.isShowDialogBank()) return true;
		}

		if (!mc.isShowDialogBank()) return true;
		hoveredBankSlot = hoveredCarriedSlot = -1;
		if ((pressedItem != null || pressedTab >= 0) && (itemPressDown() || desktopRelease != null)) {
			long now = desktopRelease == null ? System.nanoTime() : desktopRelease.when;
			itemHeld = ItemDrag.hasHeld(itemPressedAt, now) || (desktopItemPress &&
				(desktopRelease == null ? movedFromPress(mc.getMouseX(), mc.getMouseY()) : desktopRelease.moved));
		}
		drawStock(view);

		if (view == null) {
			drawLegacyCarriedItems(modeWidth, modeOffset);
			if (!itemTabs.hint().isEmpty()) drawString(itemTabs.hint(), x + 85, y + 15, 0, 0xFFFFFF);
		}
		else {
			drawWorkspaceCarriedItems(view);
			int searchX = view.filters.x + view.gap;
			int searchY = view.filters.y + view.header + view.gap + view.line;
			mc.getSurface().setClip(searchX + 2, view.filters.x + view.filters.width - view.gap - 2,
				searchY + view.button - 1, searchY + 1);
			bank.drawPanel();
			mc.getSurface().clearClip();
		}

		handleBankItemInput(view != null);
		if (itemTabs.hasMenu()) itemTabs.drawMenu(view == null ? 1 : view.font);
		else if (view != null && workspaceSelection != null && rightClickMenu) drawWorkspaceTransferMenu(view);
		else drawTransferMenu();
		return true;
	}

	private void drawStock(BankWorkspaceLayout view) {
		ArrayList<BankItem> searchList = view == null ? itemsInCurrentTab(filteredBankItems(), 10) : workspace.stock();
		boolean filtersActive = filtersActive();
		int scrollSize = searchList.size();
		if (itemTabs.gaps != null && !filtersActive && itemTabs.manual() && scrollSize > 0)
			scrollSize += view == null ? 10 : view.stockColumns;
		if (view == null && (filtersActive || hasItemTabs()) && mc.bankPage != 0) {
			mc.bankPage = 0;
		}
		int bankCount = 0;
		int bankSlotStart = (mc.bankPage - 1) * 40;

		// Scrollable first page
		if (view != null) {
			bankSlotStart = workspace.stockStart(scrollSize);
		} else if (mc.bankPage == 0) {
			bank.clearList(bankScroll);
			bank.show(bankScroll);
			bankCount = BankWorkspace.rows(scrollSize, 10);
			for (int i = 0; i < bankCount; i++) {
				bank.setListEntry(bankScroll, i, "", 0, (String) null, (String) null);
			}
			int row = bank.getScrollPosition(bankScroll);
			int clampedRow = Math.max(0, Math.min(row, bankCount - 4));
			bankSlotStart = clampedRow * 10;
			if (row != clampedRow) bank.resetListToIndex(bankScroll, clampedRow);
		} else {
			bank.hide(bankScroll);
		}

		int columns = view == null ? 10 : view.stockColumns;
		int rows = view == null ? 4 : view.stockRows;
		int tileWidth = view == null ? 49 : view.stockCellWidth;
		int tileHeight = view == null ? 34 : view.stockCellHeight;
		int stockX = view == null ? x + 6 : view.stock.x;
		int stockY = view == null ? y + 57 : view.stock.y;
		bankItemGrid = new ItemSlotGrid(stockX, stockY, tileWidth, tileHeight, columns, rows * columns, bankSlotStart);
		visibleStock = searchList;
		pointerOverBankStock = inside(stockX, stockY, columns * tileWidth, rows * tileHeight);

		for (int verticalSlots = 0; verticalSlots < rows; verticalSlots++) {
			for (int horizonalSlots = 0; horizonalSlots < columns; horizonalSlots++) {

				BankItem bankItem = null;
				ItemDef bankDef = null;
				if (bankSlotStart >= 0 && bankSlotStart < searchList.size()) {
					bankItem = searchList.get(bankSlotStart);
				}
				if (bankItem != null)
					bankDef = bankItem.getItem().getItemDef();

				int drawX = stockX + horizonalSlots * tileWidth;
				int drawY = stockY + verticalSlots * tileHeight;

				if (bankItem != null && inside(drawX, drawY, tileWidth, tileHeight)) hoveredBankSlot = bankItem.bankID;
				if (view != null) {
					drawWorkspaceStockTile(view, bankItem, drawX, drawY);
					bankSlotStart++;
					continue;
				}
				drawLegacyStockTile(bankItem, bankDef, drawX, drawY);
				if (bankItem != null) {
					// Drawing item name
					if (view == null && mc.getMouseX() > drawX && mc.getMouseX() < drawX + tileWidth && mc.getMouseY() > drawY && mc.getMouseY() < drawY + tileHeight) {
						if (bankItems.get(bankItem.bankID).getItem().getCatalogID() != -1) {
							drawString((bankItem.isPinned() ? "Pinned: " : "")
								+ bankItems.get(bankItem.bankID).getItem().getItemDef().getName(),
								x + 7, y + 15, HOVER_TOOLTIP_FONT,
								bankItem.isPinned() ? 0xFFD24A : 0xFFFFFF);
						}

					} else if (view == null && (mc.getMouseX() <= x + 6 || mc.getMouseX() >= x + 496 || mc.getMouseY() <= y + 57 ||
						(mc.getMouseY() >= y + 193 && mc.getMouseY() <= y + 227) || mc.getMouseY() >= y + 329)) {
						drawString(Integer.toString(bankItems.size()), x + 7, y + 15, 1, 0xFFFFFF);
						mc.getSurface().drawLineVert(x + 13 + (mc.getSurface().stringWidth(0, "" + bankItems.size())), y + 6, 0xFFFFFF, 10);
						drawString(Integer.toString(mc.bankItemsMax), x + 17 + (mc.getSurface().stringWidth(0, "" + bankItems.size())), y + 15, 1, 0xFFFFFF);
					}

				}
				bankSlotStart++;
			}
			int first = bankSlotStart - columns;
			if (first > 0 && first < searchList.size() && itemTabs.boundary(first)) {
				mc.getSurface().drawLineHoriz(stockX, stockY + verticalSlots * tileHeight - 1, columns * tileWidth, BankWorkspace.GOLD);
			}
		}
		if (view != null) {
			if (!itemTabs.hint().isEmpty()) drawWorkspaceStockHint(view, itemTabs.hint());
			workspace.drawStockFooter(scrollSize, mc.bankItemsMax);
		}
	}

	private void drawLegacyCarriedItems(int modeWidth, int modeOffset) {
		int textStart = modeOffset + modeWidth / 2 - 14;
		int boxColour = 0xd0d0d0;
		int boxColourGreyed = 0x101010;
		if (filterPanelDocked) {
			drawFilterPanel();
		}
		bank.drawPanel();

		int inventorySlot = inventoryScrollRow * BankInventoryViewport.COLUMNS;

		int settingsY = y + 206;

		mc.getSurface().drawBoxAlpha(x + 6, settingsY - 1, 75, 16, 0x5A5A55, 192);
		mc.getSurface().drawBoxBorder(x + 6, 75, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(x + 7, 73, settingsY, 14, 0x706452);
		drawString("Deposit All", x + 12, settingsY + 11, 1, 0xffffff);

		if (Config.S_WANT_EQUIPMENT_TAB) {
			mc.getSurface().drawBoxAlpha(modeOffset - 68, settingsY - 10, 28, 28, equipmentMode ? 0x5A5A55 : 0x7E1F1C, 192);
			mc.getSurface().drawBoxAlpha(modeOffset - 40, settingsY - 10, 28, 28, equipmentMode ? 0x7E1F1C : 0x5A5A55, 192);
			mc.getSurface().drawBoxBorder(modeOffset - 68, 28, settingsY - 10, 28, 0x2D2C24);
			mc.getSurface().drawBoxBorder(modeOffset - 67, 26, settingsY - 9, 26, 0x706452);
			mc.getSurface().drawBoxBorder(modeOffset - 40, 28, settingsY - 10, 28, 0x2D2C24);
			mc.getSurface().drawBoxBorder(modeOffset - 39, 26, settingsY - 9, 26, 0x706452);
			mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.GUIPARTS.BANK_EQUIP_BAG.getDef()),
				modeOffset - 67, settingsY - 10,
				26,26,0x0,0x0,0,false,0,0);
			mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.GUIPARTS.BANK_EQUIP_HELM.getDef()),
				modeOffset - 39, settingsY - 10,
				26,26,0x0,0x0,0,false,0,0);
		}
		drawString("Rearrange mode:", x + 190, settingsY - 3, 1, 0xF89922);

		mc.getSurface().drawBoxAlpha(modeOffset, settingsY - 1, modeWidth, 16, (organizeMode == 1 ? 0x7E1F1C : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(modeOffset, modeWidth, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(modeOffset + 1, modeWidth - 2, settingsY, 14, 0x706452);
		drawString("Swap", textStart, settingsY + 11, 1, 0xffffff);

		mc.getSurface().drawBoxAlpha(modeOffset + modeWidth - 1, settingsY - 1, modeWidth, 16, (organizeMode == 2 ? 0x7E1F1C : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(modeOffset + modeWidth - 1, modeWidth, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(modeOffset + modeWidth, modeWidth - 2, settingsY, 14, 0x706452);
		drawString("Insert", textStart + modeWidth - 3, settingsY + 11, 1, 0xffffff);

		mc.getSurface().drawBoxAlpha(modeOffset + 2 * (modeWidth - 1), settingsY - 1, modeWidth, 16, (organizeMode == 0 ? 0x7E1F1C : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(modeOffset + 2 * (modeWidth - 1), modeWidth, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(modeOffset + 2 * modeWidth - 1, modeWidth - 2, settingsY, 14, 0x706452);
		drawString("None", textStart + 2 * modeWidth, settingsY + 11, 1, 0xffffff);

		drawString("Withdraw as:", x + 378 + 14, settingsY - 3, 1, 0xF89922);

		mc.getSurface().drawBoxAlpha(x + 423 - 75, settingsY - 1, 75, 16, (!swapNoteMode ? 0x7E1F1C : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(x + 423 - 75, 75, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(x + 424 - 75, 73, settingsY, 14, 0x706452);
		drawString("Item", x + 26 + 423 - 75, settingsY + 11, 1, 0xffffff);

		mc.getSurface().drawBoxAlpha(x + 422, settingsY - 1, 75, 16, equipmentMode ? boxColourGreyed : (swapNoteMode ? 0x7E1F1C : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(x + 422, 75, settingsY - 1, 16, 0x2D2C24);
		mc.getSurface().drawBoxBorder(x + 423, 73, settingsY, 14, 0x706452);
		if (S_WANT_CERT_AS_NOTES) {
			drawString("Note", x + 26 + 422, settingsY + 11, 1, 0xffffff);
		} else {
			drawString("Certificate", x + 26 + 406, settingsY + 11, 1, 0xffffff);
		}

		// Inventory Items Loop
		if (Config.S_WANT_EQUIPMENT_TAB && equipmentMode) {
			int xOffset = x + 20;
			int yOffset = settingsY + 20;
			Sprite todraw;
			mc.getSurface().drawBoxAlpha(x + 6, yOffset - 1, (width - 16)/2, 104, boxColour, 192);
			mc.getSurface().drawBoxAlpha(xOffset + 231, yOffset - 1, (width - 16)/2 + 1, 104, 0x0, 192);
			mc.getSurface().drawBoxBorder(x + 6, width - 16, yOffset - 1, 104, 0x0);
			mc.getSurface().drawLineVert(xOffset + 231, yOffset - 1, 0x0, 104);
			for (int currSkill = 0; currSkill < 3; ++currSkill) {
				mc.getSurface().drawString(mc.equipmentStatNames[currSkill] + ":@yel@" + mc.playerStatEquipment[currSkill],
					xOffset + 249, yOffset + 26 + currSkill * 13, 0xFFFFFF, 1);
				int rightStat = currSkill == 0 ? 3 : currSkill + 4;
				mc.getSurface().drawString(
					mc.equipmentStatNames[rightStat] + ":@yel@" + mc.playerStatEquipment[rightStat],
					xOffset + 348, yOffset + 26 + currSkill * 13, 0xFFFFFF, 1);
				mc.getSurface().drawLineHoriz(xOffset, yOffset + 228, 245, 0);
			}
			for (int i = 0; i < Config.S_PLAYER_SLOT_COUNT; i++) {
				if (mc.equippedItems[this.equipmentViewOrder[i]] == null) {
					todraw = mc.getEquipmentSlotSprite(this.equipmentViewOrder[i]);
					mc.getSurface().drawSpriteClipping(todraw,
						xOffset,
						yOffset,
						todraw.getWidth(), todraw.getHeight(),
						0, 0, 0,false, 0, 0, 0x80FFFFFF);
				} else {
					todraw = mc.spriteSelect(EntityHandler.GUIPARTS.EQUIPSLOT_HIGHLIGHT.getDef());
					mc.getSurface().drawSpriteClipping(
						todraw,
						xOffset,
						yOffset,
						todraw.getWidth(), todraw.getHeight(),
						mc.equippedItems[this.equipmentViewOrder[i]].getPictureMask(), 0,0, false, 0, 0, 0xC0FFFFFF);
					todraw = mc.spriteSelect(mc.equippedItems[this.equipmentViewOrder[i]]);
					mc.getSurface().drawSpriteClipping(
						todraw,
						xOffset,
						yOffset,
						todraw.getSomething1(), todraw.getSomething2(),
						mc.equippedItems[this.equipmentViewOrder[i]].getPictureMask(), 0,
						mc.equippedItems[this.equipmentViewOrder[i]].getBlueMask(),false, 0, 0);
					if (mc.equippedItems[this.equipmentViewOrder[i]].isStackable())
						mc.getSurface().drawString("" + mc.equippedItemAmount[this.equipmentViewOrder[i]],
							xOffset,
							yOffset + 15, 0xFFFF00, 1);
				}
				if ((i % 4) == 3) {
					xOffset = x + 20;
					yOffset += 35;
				} else {
					xOffset += 55;
				}
			}

			if (selectedEquipmentSlot == -1) {
				int xDiff = mc.getMouseX() - (x + 20);
				int yDiff = mc.getMouseY() - (settingsY + 20);
				if (xDiff % 55 < 49 && xDiff >= 0 && xDiff < x + 234
					&& yDiff >= 0 && yDiff <= 105) {

					selectedEquipmentSlot = (xDiff / 55) + (yDiff / 35) * 4;
					if (selectedEquipmentSlot < Config.S_PLAYER_SLOT_COUNT) {
						selectedEquipmentSlot = this.equipmentViewOrder[selectedEquipmentSlot];
						if (mc.equippedItems[selectedEquipmentSlot] != null) {
							drawString(mc.equippedItems[selectedEquipmentSlot].getName(), x + 7, y + 15, HOVER_TOOLTIP_FONT, 0xFFFFFF);
							if (mc.getMouseClick() == 2) {
								rightClickMenuX = mc.getMouseX();
								rightClickMenuY = mc.getMouseY();
								rightClickMenu = true;
							} else if (mc.getMouseClick() == 1) {
								mc.packetHandler.getClientStream().newPacket(ITEM_REMOVE_TO_BANK.getOpcode());
								mc.packetHandler.getClientStream().bufferBits.putByte(selectedEquipmentSlot & 0xFF);
								mc.packetHandler.getClientStream().finishPacket();
								selectedEquipmentSlot = -1;
								rightClickMenu = false;
							} else
								selectedEquipmentSlot = -1;
						} else {
							selectedEquipmentSlot = -1;
							rightClickMenu = false;
						}
						mc.setMouseClick(0);
					} else {
						selectedEquipmentSlot = -1;
						rightClickMenu = false;
					}
				}
			}

		} else {
			// Three rows fit below the bank controls. The negotiated fourth row is
			// available through this viewport instead of escaping the bank window.
			int inventoryViewportX = x + INVENTORY_VIEWPORT_X_OFFSET;
			int inventoryViewportY = y + INVENTORY_VIEWPORT_Y_OFFSET;
			int hoveredInventorySlot = -1;
			handleInventoryScrollbar(inventoryViewportX, inventoryViewportY);
			inventorySlot = inventoryScrollRow * BankInventoryViewport.COLUMNS;
			carriedItemGrid = new ItemSlotGrid(inventoryViewportX, inventoryViewportY,
				BankInventoryViewport.SLOT_WIDTH, BankInventoryViewport.SLOT_HEIGHT, BankInventoryViewport.COLUMNS,
				Math.min(BankInventoryViewport.VISIBLE_ROWS * BankInventoryViewport.COLUMNS,
					mc.getInventoryCapacity() - inventorySlot), inventorySlot);
			mc.getSurface().setClip(inventoryViewportX,
				inventoryViewportX + BankInventoryViewport.CONTENT_WIDTH,
				inventoryViewportY + BankInventoryViewport.VIEWPORT_HEIGHT,
				inventoryViewportY);
			for (int verticalSlots = 0;
				 verticalSlots < BankInventoryViewport.VISIBLE_ROWS; verticalSlots++) {
				for (int horizonalSlots = 0;
					 horizonalSlots < BankInventoryViewport.COLUMNS; horizonalSlots++) {

					int drawX = inventoryViewportX
						+ horizonalSlots * BankInventoryViewport.SLOT_WIDTH;
					int drawY = inventoryViewportY
						+ verticalSlots * BankInventoryViewport.SLOT_HEIGHT;
					boolean slotAvailable = inventorySlot < mc.getInventoryCapacity();
					boolean mouseOverSlot = BankInventoryViewport.slotAt(
						mc.getMouseX(), mc.getMouseY(), inventoryViewportX,
						inventoryViewportY, inventoryScrollRow,
						mc.getInventoryCapacity()) == inventorySlot;

					if (slotAvailable) {
						mc.getSurface().drawBoxAlpha(drawX, drawY,
							BankInventoryViewport.SLOT_WIDTH,
							BankInventoryViewport.SLOT_HEIGHT, boxColour, 160);
						mc.getSurface().drawBoxBorder(drawX,
							BankInventoryViewport.SLOT_WIDTH + 1, drawY,
							BankInventoryViewport.SLOT_HEIGHT + 1, 0);
					}

					if (mouseOverSlot) hoveredCarriedSlot = inventorySlot;

					int index = mc.inventoryIndexAtCell(inventorySlot);
					if (index >= 0 && !isDraggingItem(false, inventorySlot)) {
						ItemDef def = mc.getInventoryItem(index).getItemDef();

						if (mc.getInventoryItem(index).getNoted()) { // Noted items
							def = ItemDef.asNote(def);
							if (S_WANT_CERT_AS_NOTES) {
								mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.noteDef), drawX, drawY, 48, 32,
									EntityHandler.noteDef.getPictureMask(), 0,
									EntityHandler.noteDef.getBlueMask(),false, 0, 1);

								mc.getSurface().drawSpriteClipping(mc.spriteSelect(def),
									drawX + 7, drawY + 8, 29, 19, def.getPictureMask(), 0,
									def.getBlueMask(),false,
									0, 1);
							} else {
								mc.getSurface().drawSpriteClipping(mc.spriteSelect(EntityHandler.certificateDef), drawX, drawY, 48, 32,
									EntityHandler.certificateDef.getPictureMask(), 0,
									EntityHandler.certificateDef.getBlueMask(),false, 0, 1);
							}
						} else {
							mc.getSurface().drawSpriteClipping(mc.spriteSelect(def), drawX, drawY, 48, 32,
								def.getPictureMask(), 0,
								def.getBlueMask(),false, 0, 1);
						}
						if (def.isStackable()) { // Stack items
							// If we hover over the stack, display the full amount
							if (mouseOverSlot) {
								drawString("" + mc.getInventoryItemAmount(index), drawX + 1, drawY + 10, 1, 0x00ff00);
							} else {
								drawString(mudclient.formatStackAmount(mc.getInventoryItemAmount(index)),
									drawX + 1, drawY + 10, 1, '\uffff');
							}
						}
					}

					if (mouseOverSlot) hoveredInventorySlot = index;
					inventorySlot++;
				}
			}
			mc.getSurface().clearClip();
			drawInventoryScrollbar(inventoryViewportX, inventoryViewportY);
			if (hoveredInventorySlot >= 0) {
				drawString(EntityHandler.getItemDef(
					mc.getInventoryItemID(hoveredInventorySlot),
					mc.getInventory()[hoveredInventorySlot].getNoted()).getName(),
					x + 7, y + 15, HOVER_TOOLTIP_FONT, 0xFFFFFF);
			}
		}
	}

	private void drawTransferMenu() {
		if (rightClickMenu && mc.inputX_Action == InputXAction.ACT_0) {
			// Recalcs menu height and width based on fontSize
			final BankItem selectedBankItem = selectedBankSlot >= 0 && selectedBankSlot < bankItems.size()
				? bankItems.get(selectedBankSlot) : null;
			int offset = selectedBankItem != null && selectedBankItem.isPlaceholder() ? 1 : 8;
			if (selectedBankItem != null && !selectedBankItem.isPlaceholder()
				&& lastXAmount > 1 && lastXAmount != 5 && lastXAmount != 10 && lastXAmount != 50) {
				offset++;
			}
			if (selectedBankItem != null && !selectedBankItem.isPlaceholder()) {
				offset++;
			}
			if (selectedBankItem != null && !selectedBankItem.isPlaceholder() && !equipmentMode
				&& selectedBankItem.getItem().getItemDef().isWieldable()) {
				offset++;
			}
			int menuHeight = fontSizeHeight * offset + 5;
			int menuWidth = mc.getSurface().stringWidth(fontSize, "Withdraw-All-But-1") + 8;
			menuWidth = Math.max(menuWidth, mc.getSurface().stringWidth(fontSize, "Unpin") + 8);
			if (equipmentMode)
				menuHeight = fontSizeHeight * (selectedBankItem != null && !selectedBankItem.isPlaceholder() ? 2 : 1) + 5;
			if (selectedBankSlot > -1 && selectedBankSlot < bankItems.size()) {
				int checkMenuWidth = mc.getSurface().stringWidth(fontSize, bankItems.get(selectedBankSlot).getItem().getItemDef().getName()) + 8;
				if (menuWidth < checkMenuWidth) {
					menuWidth = checkMenuWidth;
				}

				if (rightClickMenuX + menuWidth >= mc.getGameWidth()) {
					rightClickMenuX = mc.getGameWidth() - menuWidth - 5;
				}
				if (rightClickMenuY + menuHeight + 15 >= mc.getGameHeight()) {

					rightClickMenuY = mc.getGameHeight() - menuHeight - 25;
				}

				if (mc.getMouseX() >= rightClickMenuX - 10 && mc.getMouseX() <= rightClickMenuX + menuWidth + 5
					&& mc.getMouseY() >= rightClickMenuY - 5
					&& mc.getMouseY() <= rightClickMenuY + menuHeight + 20) {

					if (10 + mc.getSurface().stringWidth(fontSize, bankItems.get(selectedBankSlot).getItem().getItemDef().getName()) > menuWidth) {
						menuWidth = 10 + mc.getSurface().stringWidth(fontSize, bankItems.get(selectedBankSlot).getItem().getItemDef().getName());
					}

					mc.getSurface().drawBoxAlpha(rightClickMenuX, rightClickMenuY, menuWidth + 2, menuHeight + 20, 0x5C5548, 255);
					mc.getSurface().drawBoxAlpha(rightClickMenuX + 1, rightClickMenuY + 1, menuWidth, fontSize + 18, 0x000000, 255);
					mc.getSurface().drawBoxBorder(rightClickMenuX + 1, menuWidth, rightClickMenuY + 18, menuHeight + 1, 0x000000);

					drawString(bankItems.get(selectedBankSlot).getItem().getItemDef().getName(), rightClickMenuX + 4, rightClickMenuY + fontSize + 15, fontSize, 0xFFFFFF);

					int i = 0xffffff;


					if (equipmentMode) {
						if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + 20
							&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight + 20) {
							if (mc.getMouseClick() == 1) {
								mc.packetHandler.getClientStream().newPacket(172);
								mc.packetHandler.getClientStream().bufferBits.putShort(selectedBankSlot);
								mc.packetHandler.getClientStream().finishPacket();
								selectedBankSlot = -1;
								rightClickMenu = false;
							} else if (mc.getMouseClick() == 0)
								i = 0xFDFF21;
						}
						drawString("Wield", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight + 20, fontSize, i);
						if (!selectedBankItem.isPlaceholder()) {
							drawBankExamineAction(selectedBankItem, 1, menuWidth);
						}
					} else if (selectedBankItem.isPlaceholder()) {
						drawBankPinAction(selectedBankItem, 0, menuWidth);
					} else {
						offset = 0;
						int iq = 0xFFFFFF;
						if (selectedBankSlot > -1 && bankItems.get(selectedBankSlot).getItem().getItemDef().isWieldable()) {
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + 20
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight + 20) {
								if (mc.getMouseClick() == 1) {
									mc.packetHandler.getClientStream().newPacket(172);
									mc.packetHandler.getClientStream().bufferBits.putShort(selectedBankSlot);
									mc.packetHandler.getClientStream().finishPacket();
									selectedBankSlot = -1;
									rightClickMenu = false;
								} else if (mc.getMouseClick() == 0)
									iq = 0xFDFF21;
							}
							offset++;
						}
						if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 20
							&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
							i = 0xFDFF21;
							if (mc.getMouseClick() == 1) {
								sendWithdraw(1);
							}
						}
						offset++;
						int is = 0xffffff;
						if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
							&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
							is = 0xFDFF21;
							if (mc.getMouseClick() == 1) {
								sendWithdraw(5);
							}
						}
						offset++;
						int i3 = 0xffffff;
						if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
							&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
							i3 = 0xFDFF21;
							if (mc.getMouseClick() == 1) {
								sendWithdraw(10);
							}
						}
						offset++;
						int i4 = 0xffffff;
						if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
							&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
							i4 = 0xFDFF21;
							if (mc.getMouseClick() == 1) {
								sendWithdraw(50);
							}
						}
						offset++;
						int i5 = 0xffffff, i6 = 0xffffff, i7 = 0xffffff, i8 = 0xffffff;
						if (lastXAmount > 1 && lastXAmount != 5 && lastXAmount != 10 && lastXAmount != 50) {

							// Send "Withdraw X" after filling out input.
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i5 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = false;
									sendWithdraw(lastXAmount);
								}
							}
							offset++;

							// Open "Withdraw X" input.
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i6 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = true;
									mc.showItemModX(InputXPrompt.bankWithdrawX, InputXAction.BANK_WITHDRAW, true);
									rightClickMenu = false;
									mc.setMouseClick(0);
								}
							}
							offset++;

							// Send "Withdraw" with max value.
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i7 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = false;
									sendWithdraw(Integer.MAX_VALUE);
								}
							}
							offset++;

							// Send "Withdraw" with "all-but-one".
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i8 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = false;
									sendWithdraw(bankItems.get(selectedBankSlot).getItem().getAmount() - 1);
								}
							}
						} else {
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i5 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = true;
									mc.showItemModX(InputXPrompt.bankWithdrawX, InputXAction.BANK_WITHDRAW, true);
									rightClickMenu = false;
									mc.setMouseClick(0);
								}
							}
							offset++;
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i6 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = false;
									sendWithdraw(bankItems.get(selectedBankSlot).getItem().getAmount() - 1);
								}
							}
							offset++;
							if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * offset + 21
								&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * (offset + 1) + 20) {
								i7 = 0xFDFF21;
								if (mc.getMouseClick() == 1) {
									saveXAmount = false;
									sendWithdraw(Integer.MAX_VALUE);
								}
							}
						}
						offset = 1;
						if (selectedBankSlot > -1 && bankItems.get(selectedBankSlot).getItem().getItemDef().isWieldable()) {
							drawString("Wield", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight + 20, fontSize, iq);
							offset++;
						}
						drawString("Withdraw-1", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i);
						offset++;
						drawString("Withdraw-5", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, is);
						offset++;
						drawString("Withdraw-10", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i3);
						offset++;
						drawString("Withdraw-50", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i4);
						offset++;
						if (lastXAmount > 1 && lastXAmount != 5 && lastXAmount != 10 && lastXAmount != 50) {
							drawString("Withdraw-" + lastXAmount, rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i5);
							offset++;
							drawString("Withdraw-X", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i6);
							offset++;
							drawString("Withdraw-All", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i7);
							offset++;
							drawString("Withdraw-All-But-1", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i8);
						} else {
							drawString("Withdraw-X", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i5);
							offset++;
							drawString("Withdraw-All-But-1", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i6);
							offset++;
							drawString("Withdraw-All", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * offset + 20, fontSize, i7);
						}
						final int pinRow = (selectedBankItem.getItem().getItemDef().isWieldable() ? 1 : 0)
							+ (lastXAmount > 1 && lastXAmount != 5 && lastXAmount != 10 && lastXAmount != 50 ? 8 : 7);
						drawBankPinAction(selectedBankItem, pinRow, menuWidth);
						drawBankExamineAction(selectedBankItem, pinRow + 1, menuWidth);
					}

				} else {
					rightClickMenu = false;
					selectedBankSlot = -1;
				}
			} else if (selectedInventorySlot > -1) {
				final boolean L_WANT_CERT_DEPOSIT = Config.S_WANT_CERT_DEPOSIT && BankUtil.isCert(mc.getInventoryItemID(selectedInventorySlot));
				// Recalcs menu height and width based on fontSize
				menuHeight = fontSizeHeight * (L_WANT_CERT_DEPOSIT ? 8 : 6);

				menuWidth = mc.getSurface().stringWidth(fontSize, "Deposit-All") + 8;
				if (BankUtil.isCert(mc.getInventoryItemID(selectedInventorySlot))) {
					menuWidth = mc.getSurface().stringWidth(fontSize, "Uncert+Deposit-All") + 8;
				}
				int checkMenuWidth = mc.getSurface().stringWidth(fontSize, EntityHandler.getItemDef(mc.getInventoryItemID(selectedInventorySlot)).getName()) + 8;
				if (menuWidth < checkMenuWidth) {
					menuWidth = checkMenuWidth;
				}

				if (rightClickMenuX + menuWidth >= mc.getGameWidth()) {
					rightClickMenuX = mc.getGameWidth() - menuWidth - 5;
				}
				if (rightClickMenuY + menuHeight + 15 >= mc.getGameHeight()) {
					rightClickMenuY = mc.getGameHeight() - menuHeight - 25;
				}

				if (mc.getMouseX() >= rightClickMenuX - 10 && mc.getMouseX() <= rightClickMenuX + menuWidth + 5
					&& mc.getMouseY() >= rightClickMenuY - 5
					&& mc.getMouseY() <= rightClickMenuY + menuHeight + 20) {
					mc.getSurface().drawBoxAlpha(rightClickMenuX, rightClickMenuY, menuWidth + 2, menuHeight + 20, 0x5C5548, 255);
					mc.getSurface().drawBoxAlpha(rightClickMenuX + 1, rightClickMenuY + 1, menuWidth, 16, 0x000000, 255);
					mc.getSurface().drawBoxBorder(rightClickMenuX + 1, menuWidth, rightClickMenuY + 18, menuHeight + 1, 0x000000);

					drawString(EntityHandler.getItemDef(mc.getInventoryItemID(selectedInventorySlot)).getName(), rightClickMenuX + 4, rightClickMenuY + 13, fontSize, 0xFFFFFF);

					int i = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + 15
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight + 15) {
						i = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(1);
						}
					}
					int is = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 2 + 15) {
						is = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(5);
						}
					}
					int i3 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 2 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 3 + 15) {
						i3 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(10);
						}
					}
					int i4 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 3 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 4 + 15) {
						i4 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(50);
						}
					}
					int i5 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 4 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 5 + 15) {
						i5 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							tryChangeCertMode(false);
							mc.showItemModX(InputXPrompt.bankDepositX, InputXAction.BANK_DEPOSIT, true);
							mc.setMouseClick(0);
							rightClickMenu = false;
						}
					}
					int i6 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 5 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 6 + 15) {
						i6 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(Integer.MAX_VALUE);
						}
					}
					int i7 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 6 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 7 + 15) {
						i7 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							tryChangeCertMode(true);
							mc.showItemModX(InputXPrompt.bankDepositX, InputXAction.BANK_DEPOSIT, true);
							mc.setMouseClick(0);
							rightClickMenu = false;
						}
					}
					int i8 = 0xffffff;
					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + fontSizeHeight * 7 + 16
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight * 8 + 15) {
						i8 = 0xFDFF21;
						if (mc.getMouseClick() == 1) {
							sendDeposit(Integer.MAX_VALUE, true);
						}
					}
					drawString("Deposit-1", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight + 15, fontSize, i);
					drawString("Deposit-5", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 2 + 15, fontSize, is);
					drawString("Deposit-10", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 3 + 15, fontSize, i3);
					drawString("Deposit-50", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 4 + 15, fontSize, i4);
					drawString("Deposit-X", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 5 + 15, fontSize, i5);
					drawString("Deposit-All", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 6 + 15, fontSize, i6);
					if (L_WANT_CERT_DEPOSIT) {
						drawString("Uncert+Deposit-X", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 7 + 15, fontSize, i7);
						drawString("Uncert+Deposit-All", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight * 8 + 15, fontSize, i8);
					}
				} else {
					rightClickMenu = false;
					selectedInventorySlot = -1;
				}


			} else if (selectedEquipmentSlot > -1) {
				if (mc.equippedItems[selectedEquipmentSlot] != null) {
					menuWidth = mc.getSurface().stringWidth(fontSize, mc.equippedItems[selectedEquipmentSlot].getName()) + 8;
					int menuWidth2 = mc.getSurface().stringWidth(fontSize, "Unequip to bank") + 8;
					if (menuWidth2 > menuWidth)
						menuWidth = menuWidth2;
					menuHeight = fontSizeHeight*2 + 8;
					mc.getSurface().drawBoxAlpha(rightClickMenuX, rightClickMenuY, menuWidth + 1, menuHeight, 0x5C5548, 255);
					mc.getSurface().drawBoxAlpha(rightClickMenuX + 1, rightClickMenuY + 1, menuWidth, fontSize + 18, 0x000000, 255);
					mc.getSurface().drawBoxBorder(rightClickMenuX + 1, menuWidth, rightClickMenuY, menuHeight + 1, 0x000000);

					drawString(mc.equippedItems[selectedEquipmentSlot].getName(), rightClickMenuX + 4, rightClickMenuY + fontSize + 15, fontSize, 0xFFFFFF);
					int color = 0xFFFFFFFF;

					if (mc.getMouseX() > rightClickMenuX && mc.getMouseY() >= rightClickMenuY + 25
						&& mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() < rightClickMenuY + fontSizeHeight + 20) {
						if (mc.getMouseClick() == 1) {
							if (mc.equippedItems[selectedEquipmentSlot] != null) {
								mc.packetHandler.getClientStream().newPacket(ITEM_REMOVE_TO_BANK.getOpcode());
								mc.packetHandler.getClientStream().bufferBits.putByte(selectedEquipmentSlot & 0xFF);
								mc.packetHandler.getClientStream().finishPacket();
							}
							selectedEquipmentSlot = -1;
							rightClickMenu = false;
						} else if (mc.getMouseClick() == 0) {
							color = 0xFDFF21;
						}
					} else if (mc.getMouseX() < rightClickMenuX || mc.getMouseX() > rightClickMenuX + menuWidth
					|| mc.getMouseY() < rightClickMenuY || mc.getMouseY() > rightClickMenuY + menuHeight){
							rightClickMenu = false;
							selectedEquipmentSlot = -1;
					}
					drawString("Unequip to bank", rightClickMenuX + 4, rightClickMenuY + fontSizeHeight + 20, fontSize, color);
				}
			}
		}
	}

	public boolean usesWorkspace() {
		return S_WANT_CUSTOM_BANKS && mc.usesCraftingInterfacePreview();
	}

	public synchronized void receiveItemTabs(int[] memberships, int selected, boolean opening) {
		// An older server can send saved filter tabs before the manual layout.
		// Treat that handoff as a fresh view so a legacy query cannot hide stock.
		boolean enteringManualTabs = memberships != null && !itemTabs.supported();
		boolean changed = itemTabs.receive(memberships, selected, bankItems);
		if (changed) contentsRevision++;
		if (memberships != null && (opening || changed)) {
			if (opening || enteringManualTabs) applyBankFilters(BankFilterSettings.ALL);
			bank.resetListToIndex(bankScroll, 0);
			workspace.resetStockScroll();
			if (opening) presetMode = false;
			resetWorkspaceSelection();
		}
	}

	boolean hasItemTabs() {
		return itemTabs.supported();
	}

	public void setTabGaps(byte[][] gaps) {
		itemTabs.gaps = gaps;
	}

	public void setTabSorts(int[] modes) {
		itemTabs.sorts = modes;
		contentsRevision++;
	}

	void drawOrganization(BankWorkspaceLayout view) {
		itemTabs.controls(view, bankItems, currentBankFilters(), contentsRevision);
	}

	ArrayList<BankItem> itemsInCurrentTab(ArrayList<BankItem> items, int columns) {
		return itemTabs.filter(items, columns, filtersActive());
	}

	boolean drawItemTabs(int left, int top, int width, int height, int font) {
		if (!hasItemTabs()) return false;
		itemTabs.draw(left, top, width, height, font, workspaceCanClick());
		return true;
	}

	public void receiveFilterTabs(String[] tabs, boolean opening) {
		if (!usesWorkspace()) return;
		workspace.receive(tabs, opening);
		if (opening) {
			presetMode = false;
			resetWorkspaceSelection();
		}
	}

	public boolean scrollWorkspace(int amount) {
		if (!usesWorkspace()) return false;
		if (!presetMode && !rightClickMenu) workspace.scroll(amount);
		return true;
	}

	@Override
	public synchronized void resetBank() {
		super.resetBank();
		chargeSlots.clear();
		chargePage = -1;
		contentsRevision++;
		cancelItemPress();
		bankItemGrid = carriedItemGrid = null;
		if (selectedInventorySlot == -1 && selectedEquipmentSlot == -1) rightClickMenu = false;
	}

	@Override
	public synchronized void updateBank(int slot, int itemID, int amount) {
		super.updateBank(slot, itemID, amount);
		chargeSlots.remove(slot);
		contentsRevision++;
		if (amount == 0 && usesWorkspace()) {
			if (selectedBankSlot >= 0) rightClickMenu = false;
			selectedBankSlot = -1;
			if (pressedItem != null && pressedItem.bank && pressedItem.current() == null) cancelItemPress();
		}
	}

	long bankContentsRevision() {
		return contentsRevision;
	}

	int getWorkspaceUsedSlots() {
		return bankItems.size();
	}

	String workspaceWealth() {
		return totalWealth + " gp";
	}

	boolean workspaceCanClick() {
		return !rightClickMenu && !itemTabs.hasMenu() && pressedItem == null && pressedTab < 0
			&& mc.inputX_Action == InputXAction.ACT_0;
	}

	BankFilterSettings currentBankFilters() {
		return new BankFilterSettings(bank.getControlText(bankSearch), selectedTags, filterAndMode);
	}

	void applyBankFilters(BankFilterSettings settings) {
		bank.setText(bankSearch, settings.query);
		selectedTags.clear();
		selectedTags.addAll(settings.tags);
		filterAndMode = settings.andMode;
		bank.setFocus(-1);
		resetWorkspaceSelection();
	}

	void updateWorkspaceFilters(BankFilterSettings settings) {
		if (settings == BankFilterSettings.ALL) {
			applyBankFilters(settings);
			return;
		}
		selectedTags.clear();
		selectedTags.addAll(settings.tags);
		filterAndMode = settings.andMode;
		resetWorkspaceSelection();
	}

	@Override
	void bankClose() {
		if (usesWorkspace() && !hasItemTabs()) workspace.rememberActive(currentBankFilters());
		resetWorkspaceSelection();
		super.bankClose();
	}

	private void resetWorkspaceSelection() {
		chargePage = -1;
		workspaceSelection = null;
		cancelItemPress();
		itemTabs.closeMenu();
		selectedBankSlot = selectedInventorySlot = selectedEquipmentSlot = -1;
		rightClickMenu = false;
	}

	private void drawWorkspaceStockTile(BankWorkspaceLayout view, BankItem item, int left, int top) {
		int w = view.stockCellWidth - 2;
		int h = view.stockCellHeight - 2;
		boolean hovered = inside(left, top, view.stockCellWidth, view.stockCellHeight);
		boolean available = item != null && (!equipmentMode || item.getItem().getItemDef().isWieldable());
		mc.getSurface().drawBoxAlpha(left, top, w, h, hovered && available ? InterfacePalette.CONTROL_HOVER : InterfacePalette.ROW, 242);
		mc.getSurface().drawBoxBorder(left, w, top, h, item != null && item.isPinned() ? BankWorkspace.GOLD : BankWorkspace.BORDER);
		if (item == null || isDraggingItem(true, item.bankID)) return;

		int iconWidth = Math.min(BankWorkspaceLayout.size(48), w - 4);
		int iconHeight = Math.min(BankWorkspaceLayout.size(32), h - 4);
		workspace.drawItem(item.getItem(), left + (w - iconWidth) / 2, top + (h - iconHeight) / 2,
			iconWidth, iconHeight, available && !item.isPlaceholder() ? 0xFFFFFFFF : 0x60FFFFFF);
		int amount = item.getItem().getAmount();
		workspace.draw(mudclient.formatStackAmount(amount), left + 2, top + view.line, view.font,
			item.isPlaceholder() ? BankWorkspace.GOLD : BankWorkspace.TEXT);
		if (hovered) {
			String name = (item.isPinned() ? "Pinned: " : "") + item.getItem().getItemDef().getName();
			if (amount > 1) name += " (" + amount + ")";
			BankCharges charges = chargeSlots.get(item.bankID);
			drawWorkspaceStockHint(view, charges == null ? name : charges.summary);
		}
	}

	private static String chargeHint(ItemDef def, ChargeSummary charges) {
		return charges == null ? def.getName() : charges.label() + "  " + def.getName();
	}

	private void drawWorkspaceStockHint(BankWorkspaceLayout view, String name) {
		int top = view.stock.y - view.line - 3;
		int width = hasItemTabs() ? view.sort.x - view.stock.x - view.gap : view.stock.width;
		if (width <= 0) return;
		mc.getSurface().drawBoxAlpha(view.stock.x, top, width, view.line + 2, InterfacePalette.PANEL, 245);
		workspace.draw(workspace.fit(name, width), view.stock.x, view.stock.y - 5, view.font, BankWorkspace.GOLD);
	}

	private void drawWorkspaceActions(BankWorkspaceLayout view) {
		workspace.panel(view.actions, "Bank actions");
		int left = view.actions.x + view.gap;
		int width = view.actions.width - 2 * view.gap;
		int row = view.actionButton + view.actionGap;
		int top = view.actions.y + view.header + view.gap;
		int close = view.button + view.gap;
		if (workspace.button(view.actions.x + view.actions.width - close - view.gap / 2,
			view.actions.y + view.gap / 3, close, view.button, "X", false, true)) {
			bankClose();
			return;
		}
		int half = width / 2;
		if (S_WANT_EQUIPMENT_TAB) {
			if (workspace.button(left, top, half - 2, view.actionButton, "Inventory", !equipmentMode, true) && equipmentMode) {
				workspace.resetCarriedScroll();
				equipmentMode = false;
				resetWorkspaceSelection();
			}
			if (workspace.button(left + half, top, width - half, view.actionButton, "Equipment", equipmentMode, true) && !equipmentMode) {
				workspace.resetCarriedScroll();
				equipmentMode = true;
				swapNoteMode = false;
				resetWorkspaceSelection();
			}
		}
		top += row;
		String depositLabel = equipmentMode ? "Deposit all equipment" : "Deposit all inventory";
		if (workspace.button(left, top, width, view.actionButton, depositLabel, false, true)) {
			if (equipmentMode) sendDepositAllEquipment();
			else sendDepositAllInventory();
		}
		top += row;
		if (S_WANT_BANK_PRESETS) {
			if (workspace.button(left, top, width, view.actionButton, "Inventory presets", false, true)) {
				presetMode = true;
				bank.setFocus(-1);
				resetWorkspaceSelection();
			}
			top += row;
			if (workspace.button(left, top, half - 2, view.actionButton, "Load preset 1", false, true)) loadPreset(0);
			if (workspace.button(left + half, top, width - half, view.actionButton, "Load preset 2", false, true)) loadPreset(1);
			top += row;
		}
		if (S_WANT_BANK_NOTES) {
			String note = S_WANT_CERT_AS_NOTES ? "As note" : "As certificate";
			if (workspace.button(left, top, half - 2, view.actionButton, "As item", !swapNoteMode, true)) swapNoteMode = false;
			if (workspace.button(left + half, top, width - half, view.actionButton, note, swapNoteMode, !equipmentMode)) swapNoteMode = true;
			top += row;
		}
		if (workspace.button(left, top, half - 2, view.actionButton, "Swap", !insertBankItems, true)) insertBankItems = false;
		if (workspace.button(left + half, top, width - half, view.actionButton, "Insert", insertBankItems, true)) insertBankItems = true;
		top += row;
		String[] labels = {"1", "5", "10", "X", "All"};
		for (int mode = 0; mode < labels.length; mode++) {
			int start = width * mode / labels.length;
			int end = width * (mode + 1) / labels.length;
			if (workspace.button(left + start, top, end - start - 1, view.actionButton,
					labels[mode], quantityMode == mode, true)) quantityMode = mode;
		}
	}

	private void drawWorkspaceCarriedItems(BankWorkspaceLayout view) {
		Rectangle area = view.carried;
		String title = equipmentMode ? "Worn equipment" : "Carried items";
		workspace.draw(title, area.x, area.y - 3, view.font, BankWorkspace.MUTED);
		int width = area.width - view.scrollWidth - view.gap;
		int columns = Math.max(1, width / BankWorkspaceLayout.size(48));
		int tileWidth = width / columns;
		int gridSpace = area.height;
		int tileHeight = Math.min(Math.max(view.line + 6, gridSpace),
			Math.max(view.line + 6, BankWorkspaceLayout.size(view.actionButton < view.button ? 30 : 39)));
		int count = equipmentMode ? Math.min(S_PLAYER_SLOT_COUNT, equipmentViewOrder.length) : mc.getInventoryCapacity();
		int rows = Math.max(1, gridSpace / tileHeight);
		tileHeight = gridSpace / rows;
		int start = workspace.carriedStart(count, columns, rows);
		if (!equipmentMode) {
			carriedItemGrid = new ItemSlotGrid(area.x, area.y, tileWidth, tileHeight, columns,
				Math.min(rows * columns, count - start), start);
		}
		for (int i = 0; i < rows * columns && start + i < count; i++) {
			int slot = start + i;
			int x = area.x + i % columns * tileWidth;
			int y = area.y + i / columns * tileHeight;
			boolean hovered = inside(x, y, tileWidth, tileHeight);
			mc.getSurface().drawBoxAlpha(x, y, tileWidth - 2, tileHeight - 2, hovered ? InterfacePalette.CONTROL_HOVER : InterfacePalette.ROW, 245);
			mc.getSurface().drawBoxBorder(x, tileWidth - 2, y, tileHeight - 2, BankWorkspace.BORDER);
			if (equipmentMode) {
				drawWorkspaceEquipmentSlot(view, equipmentViewOrder[slot], x, y, tileWidth, tileHeight, hovered);
			} else {
				if (hovered) hoveredCarriedSlot = slot;
				int index = mc.inventoryIndexAtCell(slot);
				if (index >= 0 && !isDraggingItem(false, slot)) {
					drawWorkspaceInventorySlot(view, index, x, y, tileWidth, tileHeight, hovered);
				}
			}
		}
	}

	private void drawWorkspaceInventorySlot(BankWorkspaceLayout view, int slot, int x, int y,
		int width, int height, boolean hovered) {
		Item item = mc.getInventoryItem(slot);
		ItemDef def = item.getItemDef();
		workspace.drawItem(item, x + 2, y + 2, width - 5, height - 5, 0xFFFFFFFF);
		if (def.isStackable() || item.getNoted()) {
			workspace.draw(mudclient.formatStackAmount(item.getAmount()), x + 3, y + view.line, view.font, BankWorkspace.TEXT);
		}
		mc.drawChargeMark(item.chargeSummary, x, y, width, height);
		if (hovered) drawWorkspaceStockHint(view, chargeHint(def, item.chargeSummary));
	}

	private boolean isDraggingItem(boolean fromBank, int slot) {
		return pressedItem != null && itemHeld && itemPressDown()
			&& pressedItem.bank == fromBank && pressedItem.slot == slot && pressedItem.current() != null;
	}

	private void handleBankItemInput(boolean workspaceLayout) {
		if (mc.inputX_Action != InputXAction.ACT_0 || rightClickMenu || itemTabs.hasMenu()) {
			cancelItemPress();
			return;
		}
		if (pressedTab >= 0) {
			handlePressedTab();
			return;
		}
		int click = mc.getMouseClick();
		if (pressedItem != null) {
			if (click != 2) {
				handlePressedItem(workspaceLayout);
				return;
			}
			cancelItemPress();
		}
		if (click != 1 && click != 2) return;

		boolean fromBank = hoveredBankSlot >= 0;
		int slot = fromBank ? hoveredBankSlot : hoveredCarriedSlot;
		Item item = workspaceItem(fromBank, slot);
		if (item == null || item.getCatalogID() < 0 || (equipmentMode && (!fromBank || item.getAmount() <= 0
			|| !item.getItemDef().isWieldable()))) return;
		WorkspaceItem source = new WorkspaceItem(fromBank, slot, item);

		if (click == 2) {
			selectWorkspaceItem(source);
			if (!workspaceLayout) workspaceSelection = null;
			openWorkspaceItemMenu();
			return;
		}
		mc.setMouseClick(0);
		if (equipmentMode) {
			wieldBankItem(slot);
		} else if (mc.controlPressed && item.getAmount() > 0) {
			workspaceTransfer(source, Integer.MAX_VALUE, false);
		} else if (source.bank && mc.shiftPressed && !Config.isAndroid()) {
			sendBankPinAction(bankItems.get(slot));
		} else if (mc.getMouseButtonDown() == 1) {
			pressedItem = source;
			itemPressedAt = System.nanoTime();
			itemHeld = false;
		} else {
			transferOnClick(workspaceLayout, source, item);
		}
	}

	/** Desktop mouse capture uses the last drawn slots and survives until the actual release event. */
	public synchronized boolean beginItemPress(int x, int y) {
		// A new press cannot belong to an unreleased previous gesture.
		cancelOrphanedPress();
		if (!mc.isShowDialogBank() || presetMode || !workspaceCanClick()
			|| mc.controlPressed || mc.shiftPressed) return false;
		pressX = x;
		pressY = y;
		int tab = itemTabs.tabAt(x, y);
		if (itemTabs.isCustomTab(tab)) {
			pressedTab = tab;
			startDesktopItemPress();
			return true;
		}
		if (equipmentMode) return false;
		int stockIndex = bankItemGrid == null ? -1 : bankItemGrid.slotAt(x, y);
		BankItem bankItem = stockIndex >= 0 && stockIndex < visibleStock.size() ? visibleStock.get(stockIndex) : null;
		int carriedSlot = carriedItemGrid == null ? -1 : carriedItemGrid.slotAt(x, y);
		Item item = bankItem == null ? workspaceItem(false, carriedSlot) : bankItem.getItem();
		if (item == null || item.getCatalogID() < 0) return false;

		pressedItem = new WorkspaceItem(bankItem != null, bankItem == null ? carriedSlot : bankItem.bankID, item);
		startDesktopItemPress();
		return true;
	}

	private void startDesktopItemPress() {
		itemPressedAt = System.nanoTime();
		itemHeld = false;
		desktopItemPress = true;
	}

	private boolean movedFromPress(int x, int y) {
		return ItemDrag.hasMoved(pressX, pressY, x, y);
	}

	public synchronized boolean endItemPress(int x, int y) {
		if (!desktopItemPress || desktopRelease != null) return false;
		int stockIndex = bankItemGrid == null ? -1 : bankItemGrid.slotAt(x, y);
		int bankSlot = stockIndex >= 0 && stockIndex < visibleStock.size() && visibleStock.get(stockIndex) != null ? visibleStock.get(stockIndex).bankID : -1;
		int carriedSlot = carriedItemGrid == null ? -1 : carriedItemGrid.slotAt(x, y);
		desktopRelease = new BankRelease(System.nanoTime(), bankSlot, carriedSlot, itemTabs.tabAt(x, y), stockIndex, movedFromPress(x, y));
		return true;
	}

	public synchronized void cancelOrphanedPress() {
		// Preserve completed drops queued for the next render.
		if (desktopItemPress && desktopRelease == null) cancelItemPress();
	}

	public synchronized boolean capturesItemPress() {
		return desktopItemPress && desktopRelease == null;
	}

	private boolean itemPressDown() {
		return desktopItemPress ? desktopRelease == null : mc.getMouseButtonDown() == 1;
	}

	private void cancelItemPress() {
		pressedItem = null;
		pressedTab = -1;
		desktopItemPress = false;
		desktopRelease = null;
	}

	private static final class BankRelease {
		final long when;
		final int bankSlot;
		final int carriedSlot;
		final int tab;
		final int stockIndex;
		final boolean moved;

		BankRelease(long when, int bankSlot, int carriedSlot, int tab, int stockIndex, boolean moved) {
			this.moved = moved;
			this.when = when;
			this.bankSlot = bankSlot;
			this.carriedSlot = carriedSlot;
			this.tab = tab;
			this.stockIndex = stockIndex;
		}
	}

	private void handlePressedTab() {
		int tab = pressedTab;
		if (itemPressDown()) {
			Item icon = itemTabs.icon(tab);
			if (itemHeld && icon != null) mc.drawItemDragGhost(icon, 36, 24);
			return;
		}
		int target = desktopRelease.tab;
		if (tab == target) itemTabs.select(tab);
		else if (itemHeld) itemTabs.swap(tab, target);
		cancelItemPress();
		mc.setMouseClick(0);
	}

	private void handlePressedItem(boolean workspaceLayout) {
		WorkspaceItem source = pressedItem;
		Item item = source.current();
		if (itemPressDown()) {
			if (itemHeld && item != null) {
				int width = workspaceLayout ? BankWorkspaceLayout.size(48) : 48;
				int height = workspaceLayout ? BankWorkspaceLayout.size(32) : 32;
				mc.drawItemDragGhost(item, width, height);
			}
			return;
		}
		int stockIndex = desktopRelease != null ? desktopRelease.stockIndex
			: bankItemGrid == null ? -1 : bankItemGrid.slotAt(mc.getMouseX(), mc.getMouseY());
		int targetTab = desktopRelease == null ? itemTabs.tabAt(mc.getMouseX(), mc.getMouseY()) : desktopRelease.tab;
		if (desktopRelease != null) {
			hoveredBankSlot = desktopRelease.bankSlot;
			hoveredCarriedSlot = desktopRelease.carriedSlot;
			pointerOverBankStock = stockIndex >= 0;
		}
		cancelItemPress();
		mc.setMouseClick(0);
		if (item == null) return;
		if (itemHeld) dropBankItem(workspaceLayout, source, item, targetTab, stockIndex);
		else if (source.slot == (source.bank ? hoveredBankSlot : hoveredCarriedSlot)) {
			transferOnClick(workspaceLayout, source, item);
		}
	}

	private Item workspaceItem(boolean fromBank, int slot) {
		if (slot < 0) return null;
		if (fromBank) return slot < bankItems.size() ? bankItems.get(slot).getItem() : null;
		int index = mc.inventoryIndexAtCell(slot);
		return index >= 0 ? mc.getInventoryItem(index) : null;
	}

	private void dropBankItem(boolean workspaceLayout, WorkspaceItem source, Item item, int targetTab, int stockIndex) {
		if (targetTab >= 0) {
			if (source.bank) {
				itemTabs.move(source.slot, source.id, targetTab);
			} else {
				selectWorkspaceItem(source);
				sendDeposit(item.getAmount(), false, targetTab);
			}
			return;
		}
		boolean rearrange = workspaceLayout || organizeMode != 0;
		boolean insert = workspaceLayout ? insertBankItems : organizeMode == 2;
		if (source.bank && hoveredCarriedSlot >= 0) {
			transferOnClick(workspaceLayout, source, item);
		} else if (source.bank) {
			if (rearrange && !filtersActive() && itemTabs.manual()) {
				if (hoveredBankSlot < 0) {
					itemTabs.place(source.slot, source.id, stockIndex);
				} else if (source.slot != hoveredBankSlot) {
					sendBankReorder(insert ? 3 : 2, source, hoveredBankSlot);
				}
			}
		} else if (hoveredCarriedSlot >= 0) {
			if (rearrange) mc.sendInventoryReorder(source.slot, hoveredCarriedSlot, insert);
		} else if (pointerOverBankStock) {
			workspaceTransfer(source, item.getAmount(), false);
		}
	}

	private void sendBankReorder(int option, WorkspaceItem source, int target) {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(option);
		mc.packetHandler.getClientStream().bufferBits.putInt(source.slot);
		mc.packetHandler.getClientStream().bufferBits.putInt(target);
		mc.packetHandler.getClientStream().bufferBits.putShort(source.id);
		mc.packetHandler.getClientStream().finishPacket();
	}

	private void transferOnClick(boolean workspaceLayout, WorkspaceItem source, Item item) {
		if (item.getAmount() <= 0) return;
		int amount = workspaceLayout ? TRANSFER_AMOUNTS[quantityMode] : 1;
		workspaceTransfer(source, amount == 0 ? lastXAmount : amount, false);
	}

	private void selectWorkspaceItem(WorkspaceItem source) {
		workspaceSelection = source;
		selectedBankSlot = source.bank ? source.slot : -1;
		selectedInventorySlot = source.bank ? -1 : mc.inventoryIndexAtCell(source.slot);
	}

	private void workspaceTransfer(WorkspaceItem source, int amount, boolean uncert) {
		selectWorkspaceItem(source);
		if (amount > 0) {
			if (source.bank) sendWithdraw(amount);
			else sendDeposit(amount, uncert);
		} else {
			tryChangeCertMode(uncert);
			mc.showItemModX(source.bank ? InputXPrompt.bankWithdrawX : InputXPrompt.bankDepositX,
				source.bank ? InputXAction.BANK_WITHDRAW : InputXAction.BANK_DEPOSIT, true);
		}
	}

	private void wieldBankItem(int slot) {
		mc.packetHandler.getClientStream().newPacket(172);
		mc.packetHandler.getClientStream().bufferBits.putShort(slot);
		mc.packetHandler.getClientStream().finishPacket();
	}

	private void showChargePage(WorkspaceItem source, int page) {
		if (source.current() == null) return;
		selectWorkspaceItem(source);
		chargePage = page;
		rightClickMenu = true;
	}

	private void withdrawBalance(WorkspaceItem source, int balance) {
		if (source.current() == null) return;
		selectWorkspaceItem(source);
		sendWithdraw(1, balance);
	}

	private void chargeActions(Map<String, Runnable> actions, WorkspaceItem source, BankCharges charges, int rows) {
		int page = chargePage;
		java.util.BitSet levels = charges.levels;
		int lowest = levels.nextSetBit(1);
		if (lowest >= 0) actions.put("Lowest charged (" + lowest + ")", () -> withdrawBalance(source, lowest));
		if (levels.get(charges.cap)) actions.put("Fully charged", () -> withdrawBalance(source, charges.cap));
		if (levels.get(0)) actions.put("Uncharged", () -> withdrawBalance(source, 0));
		int partial = levels.get(1, charges.cap).cardinality();
		int index = 0;
		for (int level = lowest; level > 0 && level < charges.cap; level = levels.nextSetBit(level + 1)) {
			if (index++ < page * rows) continue;
			if (index > (page + 1) * rows) break;
			int exact = level;
			actions.put("Withdraw " + exact + "/" + charges.cap, () -> withdrawBalance(source, exact));
		}
		if (page > 0) actions.put("Previous", () -> showChargePage(source, page - 1));
		if ((page + 1) * rows < partial) actions.put("Next", () -> showChargePage(source, page + 1));
		actions.put("Back", () -> showChargePage(source, -1));
	}

	private void drawWorkspaceTransferMenu(BankWorkspaceLayout view) {
		WorkspaceItem source = workspaceSelection;
		Item item = source.current();
		if (item == null) {
			resetWorkspaceSelection();
			return;
		}
		Map<String, Runnable> actions = new LinkedHashMap<>();
		BankCharges charges = source.bank && !equipmentMode ? chargeSlots.get(source.slot) : null;
		String name = item.getItemDef().getName();
		if (charges != null && chargePage >= 0) {
			name = "Withdraw one";
			chargeActions(actions, source, charges, Math.max(1, Math.min(7, mc.getGameHeight() / (view.line + 4) - 7)));
		} else {
			if (charges != null) actions.put("Manage charges", () -> showChargePage(source, 0));
			if (source.bank && item.getAmount() > 0 && item.getItemDef().isWieldable()) {
				actions.put("Wield", () -> wieldBankItem(source.slot));
			}
			if (!equipmentMode && item.getAmount() > 0) {
				String verb = source.bank ? "Withdraw-" : "Deposit-";
				for (int amount : new int[]{1, 5, 10}) {
					actions.put(verb + amount, () -> workspaceTransfer(source, amount, false));
				}
				if (lastXAmount > 0 && lastXAmount != 1 && lastXAmount != 5 && lastXAmount != 10) {
					int amount = lastXAmount;
					actions.put(verb + amount, () -> workspaceTransfer(source, amount, false));
				}
				actions.put(verb + "X", () -> workspaceTransfer(source, 0, false));
				actions.put(verb + "All", () -> workspaceTransfer(source, Integer.MAX_VALUE, false));
				if (source.bank && item.getAmount() > 1) {
					actions.put("Withdraw-All-But-1", () -> workspaceTransfer(source, item.getAmount() - 1, false));
				}
				if (!source.bank && S_WANT_CERT_DEPOSIT && BankUtil.isCert(source.id)) {
					actions.put("Uncert+Deposit-X", () -> workspaceTransfer(source, 0, true));
					actions.put("Uncert+Deposit-All", () -> workspaceTransfer(source, Integer.MAX_VALUE, true));
				}
			}
			if (source.bank && !equipmentMode) {
				BankItem bankItem = bankItems.get(source.slot);
				actions.put(bankItem.isPinned() ? "Unpin" : "Pin", () -> sendBankPinAction(bankItem));
			}
			actions.put("Examine", () -> mc.showMessage(false, null, item.getItemDef().getDescription(), MessageType.GAME, 0, null));

		}
		int width = mc.getSurface().stringWidth(view.font, name) + 12;
		for (String label : actions.keySet()) width = Math.max(width, mc.getSurface().stringWidth(view.font, label) + 12);
		int row = view.line + 4;
		int height = (actions.size() + 1) * row;
		int left = Math.max(0, Math.min(rightClickMenuX, mc.getGameWidth() - width));
		int top = Math.max(0, Math.min(rightClickMenuY, mc.getGameHeight() - height));
		workspace.panel(new Rectangle(left, top, width, height), "");
		workspace.draw(name, left + 6, top + view.line, view.font, BankWorkspace.GOLD);
		Runnable picked = null;
		int y = top + row;
		for (Map.Entry<String, Runnable> entry : actions.entrySet()) {
			boolean hover = inside(left, y, width, row);
			workspace.draw(entry.getKey(), left + 6, y + view.line, view.font, hover ? BankWorkspace.GOLD : BankWorkspace.TEXT);
			if (hover) picked = entry.getValue();
			y += row;
		}
		if (mc.getMouseClick() != 0) {
			boolean activate = mc.getMouseClick() == 1 && picked != null;
			resetWorkspaceSelection();
			mc.setMouseClick(0);
			if (activate) picked.run();
		}
	}

	private final class WorkspaceItem {
		final boolean bank;
		final int slot;
		final int id;
		final boolean noted;

		WorkspaceItem(boolean bank, int slot, Item item) {
			this.bank = bank;
			this.slot = slot;
			this.id = item.getCatalogID();
			this.noted = item.getNoted();
		}

		Item current() {
			Item item = workspaceItem(bank, slot);
			return item != null && item.getCatalogID() == id && item.getNoted() == noted ? item : null;
		}
	}

	private void drawWorkspaceEquipmentSlot(BankWorkspaceLayout view, int slot, int x, int y,
		int width, int height, boolean hovered) {
		ItemDef def = mc.equippedItems[slot];
		if (def == null) {
			Sprite empty = mc.getEquipmentSlotSprite(slot);
			if (empty != null) mc.getSurface().drawSpriteClipping(empty, x + 2, y + 2, width - 5, height - 5,
				0, 0, 0, false, 0, 0, 0x80FFFFFF);
			return;
		}
		mc.getSurface().drawSpriteClipping(mc.spriteSelect(def), x + 2, y + 2, width - 5, height - 5,
			def.getPictureMask(), 0, def.getBlueMask(), false, 0, 1);
		if (def.isStackable()) {
			workspace.draw(mudclient.formatStackAmount(mc.equippedItemAmount[slot]), x + 3, y + view.line, view.font, BankWorkspace.TEXT);
		}
		ChargeSummary charges = mc.getEquippedCharges(slot);
		mc.drawChargeMark(charges, x, y, width, height);
		if (!hovered) return;
		drawWorkspaceStockHint(view, chargeHint(def, charges));
		if (!workspaceCanClick()) return;
		if (mc.getMouseClick() == 2) {
			workspaceSelection = null;
			selectedBankSlot = selectedInventorySlot = -1;
			selectedEquipmentSlot = slot;
			openWorkspaceItemMenu();
		} else if (mc.getMouseClick() == 1) {
			mc.packetHandler.getClientStream().newPacket(ITEM_REMOVE_TO_BANK.getOpcode());
			mc.packetHandler.getClientStream().bufferBits.putByte(slot);
			mc.packetHandler.getClientStream().finishPacket();
			mc.setMouseClick(0);
		}
	}

	private void openWorkspaceItemMenu() {
		chargePage = -1;
		rightClickMenuX = mc.getMouseX();
		rightClickMenuY = mc.getMouseY();
		rightClickMenu = true;
		mc.setMouseClick(0);
	}

	private void renderWorkspacePresets(BankWorkspaceLayout view) {
		workspace.panel(view.bank, "Inventory presets");
		workspace.panel(view.actions, "Preset actions");
		int left = view.actions.x + view.gap;
		int width = view.actions.width - 2 * view.gap;
		int row = view.button + view.gap;
		int top = view.actions.y + view.header + view.gap;
		if (hotkey == 27 || workspace.button(left, top, width, view.button, "Back to bank", false, true)) {
			presetMode = false;
			return;
		}
		for (int i = 0; i < presetCount; i++) {
			if (workspace.button(left, top + (i + 1) * row, width, view.button, "Preset " + (i + 1),
				selectedPresetSlot == i, true)) selectedPresetSlot = i;
		}
		Preset preset = presets[selectedPresetSlot];
		if (preset == null) return;
		if (workspace.button(left, top + 3 * row, width, view.button, "Load preset", false, true)) {
			loadPreset(selectedPresetSlot);
			presetMode = false;
		}
		if (workspace.button(left, top + 4 * row, width, view.button, "Save current setup", false, true)) {
			saveSetup(selectedPresetSlot);
		}
		int gridX = view.bank.x + view.gap;
		int gridY = view.bank.y + view.header + view.gap;
		int gridWidth = view.bank.width - 2 * view.gap;
		int tile = Math.min(BankWorkspaceLayout.size(48), Math.max(24, gridWidth / 8));
		drawPresetItems(view, preset.inventory, "Inventory", gridX, gridY, gridWidth, tile);
		int gearY = gridY + view.line + view.gap + BankWorkspace.rows(preset.inventory.length, gridWidth / tile) * tile;
		drawPresetItems(view, preset.equipment, "Equipment", gridX, gearY, gridWidth, tile);
	}

	private void drawPresetItems(BankWorkspaceLayout view, Item[] items, String title, int x, int y, int width, int cell) {
		workspace.draw(title, x, y + view.line, view.font, BankWorkspace.MUTED);
		int columns = width / cell;
		int gridY = y + view.line + view.gap / 2;
		for (int i = 0; i < items.length; i++) {
			int left = x + i % columns * cell;
			int top = gridY + i / columns * cell;
			mc.getSurface().drawBoxAlpha(left, top, cell - 2, cell - 2, InterfacePalette.ROW, 242);
			mc.getSurface().drawBoxBorder(left, cell - 2, top, cell - 2, BankWorkspace.BORDER);
			if (items[i] != null && items[i].getItemDef() != null) {
				workspace.drawItem(items[i], left + 2, top + 2, cell - 5, cell - 5, 0xFFFFFFFF);
				if (items[i].getAmount() > 1) workspace.draw(mudclient.formatStackAmount(items[i].getAmount()),
					left + 2, top + view.line, view.font, BankWorkspace.TEXT);
			}
		}
	}

	public boolean scrollInventory(int delta) {
		if (!Config.S_WANT_CUSTOM_BANKS || equipmentMode || delta == 0) return false;
		int viewportX = x + INVENTORY_VIEWPORT_X_OFFSET;
		int viewportY = y + INVENTORY_VIEWPORT_Y_OFFSET;
		boolean insideViewport = mc.getMouseX() >= viewportX
			&& mc.getMouseX() < x + width
			&& mc.getMouseY() >= viewportY
			&& mc.getMouseY() < viewportY + BankInventoryViewport.VIEWPORT_HEIGHT;
		if (!insideViewport) return false;
		inventoryScrollRow = BankInventoryViewport.scrollBy(
			inventoryScrollRow, delta, mc.getInventoryCapacity());
		return true;
	}

	private void handleInventoryScrollbar(int viewportX, int viewportY) {
		int maxScroll = BankInventoryViewport.maxScrollRow(mc.getInventoryCapacity());
		if (maxScroll == 0) {
			draggingInventoryScrollbar = false;
			inventoryScrollRow = 0;
			return;
		}
		int scrollbarX = viewportX + BankInventoryViewport.CONTENT_WIDTH;
		boolean overScrollbar = mc.getMouseX() >= scrollbarX
			&& mc.getMouseX() < scrollbarX + INVENTORY_SCROLLBAR_WIDTH
			&& mc.getMouseY() >= viewportY
			&& mc.getMouseY() < viewportY + BankInventoryViewport.VIEWPORT_HEIGHT;
		if (mc.getMouseButtonDown() != 1) draggingInventoryScrollbar = false;
		if (mc.getMouseClick() == 1 && overScrollbar) {
			if (mc.getMouseY() < viewportY + INVENTORY_SCROLLBAR_WIDTH) {
				inventoryScrollRow = BankInventoryViewport.scrollBy(
					inventoryScrollRow, -1, mc.getInventoryCapacity());
			} else if (mc.getMouseY() >= viewportY
				+ BankInventoryViewport.VIEWPORT_HEIGHT - INVENTORY_SCROLLBAR_WIDTH) {
				inventoryScrollRow = BankInventoryViewport.scrollBy(
					inventoryScrollRow, 1, mc.getInventoryCapacity());
			} else {
				draggingInventoryScrollbar = true;
				setInventoryScrollFromScrollbar(viewportY, maxScroll);
			}
			mc.setMouseClick(0);
		}
		if (draggingInventoryScrollbar && mc.getMouseButtonDown() == 1) {
			setInventoryScrollFromScrollbar(viewportY, maxScroll);
		}
	}

	private void setInventoryScrollFromScrollbar(int viewportY, int maxScroll) {
		int trackTop = viewportY + INVENTORY_SCROLLBAR_WIDTH;
		int trackHeight = BankInventoryViewport.VIEWPORT_HEIGHT
			- INVENTORY_SCROLLBAR_WIDTH * 2;
		int relative = Math.max(0, Math.min(trackHeight - 1, mc.getMouseY() - trackTop));
		inventoryScrollRow = (relative * (maxScroll + 1)) / trackHeight;
		inventoryScrollRow = Math.min(maxScroll, inventoryScrollRow);
	}

	private void drawInventoryScrollbar(int viewportX, int viewportY) {
		int maxScroll = BankInventoryViewport.maxScrollRow(mc.getInventoryCapacity());
		if (maxScroll == 0) return;
		int scrollbarX = viewportX + BankInventoryViewport.CONTENT_WIDTH;
		int height = BankInventoryViewport.VIEWPORT_HEIGHT;
		mc.getSurface().drawBoxBorder(scrollbarX, INVENTORY_SCROLLBAR_WIDTH,
			viewportY, height, 0);
		mc.getSurface().drawSprite(mc.getSurface().spriteSelect(
			EntityHandler.GUIPARTS.MINIARROWUP.getDef()), scrollbarX + 1, viewportY + 1);
		mc.getSurface().drawSprite(mc.getSurface().spriteSelect(
			EntityHandler.GUIPARTS.MINIARROWDOWN.getDef()), scrollbarX + 1,
			viewportY + height - INVENTORY_SCROLLBAR_WIDTH + 1);
		int trackTop = viewportY + INVENTORY_SCROLLBAR_WIDTH;
		int trackHeight = height - INVENTORY_SCROLLBAR_WIDTH * 2;
		int thumbHeight = Math.max(16, trackHeight / (maxScroll + 1));
		int thumbTravel = trackHeight - thumbHeight;
		int thumbY = trackTop + thumbTravel * inventoryScrollRow / maxScroll;
		mc.getSurface().drawBox(scrollbarX + 1, trackTop,
			INVENTORY_SCROLLBAR_WIDTH - 2, trackHeight, 0x5A5A55);
		mc.getSurface().drawBox(scrollbarX + 3, thumbY,
			INVENTORY_SCROLLBAR_WIDTH - 6, thumbHeight, 0x989898);
	}

	private void tryChangeCertMode(boolean mode) {
		if (swapCertMode != mode) {
			sendCertMode(mode);
			swapCertMode = mode;
		}
	}

	public boolean getUncertMode() {
		return swapCertMode;
	}

	public void resetUncertMode() {
		swapCertMode = false;
	}

	private void sendCertMode(boolean mode) {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(0);
		mc.packetHandler.getClientStream().bufferBits.putByte(mode ? 1 : 0);
		mc.packetHandler.getClientStream().finishPacket();
	}

	private void drawBankPinAction(BankItem bankItem, int row, int menuWidth) {
		int colour = 0xFFFFFF;
		if (mc.getMouseX() > rightClickMenuX
			&& mc.getMouseY() >= rightClickMenuY + fontSizeHeight * row + 20
			&& mc.getMouseX() < rightClickMenuX + menuWidth
			&& mc.getMouseY() < rightClickMenuY + fontSizeHeight * (row + 1) + 20) {
			colour = 0xFDFF21;
			if (mc.getMouseClick() == 1) {
				sendBankPinAction(bankItem);
				return;
			}
		}
		drawString(bankItem.isPinned() ? "Unpin" : "Pin",
			rightClickMenuX + 4,
			rightClickMenuY + fontSizeHeight * (row + 1) + 20,
			fontSize,
			colour);
	}

	/** Mirrors the ordinary inventory Examine action without withdrawing the bank item. */
	private void drawBankExamineAction(BankItem bankItem, int row, int menuWidth) {
		int colour = 0xFFFFFF;
		if (mc.getMouseX() > rightClickMenuX
			&& mc.getMouseY() >= rightClickMenuY + fontSizeHeight * row + 20
			&& mc.getMouseX() < rightClickMenuX + menuWidth
			&& mc.getMouseY() < rightClickMenuY + fontSizeHeight * (row + 1) + 20) {
			colour = 0xFDFF21;
			if (mc.getMouseClick() == 1) {
				mc.showMessage(false, null, bankItem.getItem().getItemDef().getDescription(),
					MessageType.GAME, 0, null);
				rightClickMenu = false;
				selectedBankSlot = -1;
				mc.setMouseClick(0);
				return;
			}
		}
		drawString("Examine", rightClickMenuX + 4,
			rightClickMenuY + fontSizeHeight * (row + 1) + 20, fontSize, colour);
	}

	private void sendBankPinAction(BankItem bankItem) {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(INTERFACE_OPTION_BANK_ITEM_PIN);
		mc.packetHandler.getClientStream().bufferBits.putByte(bankItem.isPinned() ? 0 : 1);
		mc.packetHandler.getClientStream().bufferBits.putInt(bankItem.bankID);
		mc.packetHandler.getClientStream().bufferBits.putInt(bankItem.getItem().getCatalogID());
		mc.packetHandler.getClientStream().finishPacket();
		rightClickMenu = false;
		selectedBankSlot = -1;
		mc.setMouseClick(0);
		if (!usesWorkspace()) mc.setMouseButtonDown(0);
	}

	public void sendDeposit(int i) {
		this.sendDeposit(i, false);
	}

	public void sendDeposit(int i, boolean uncertMode) {
		sendDeposit(i, uncertMode, -1);
	}

	private void sendDeposit(int i, boolean uncertMode, int targetTab) {
		WorkspaceItem source = workspaceSelection;
		if (source != null && (source.bank || source.current() == null || i <= 0)) {
			resetWorkspaceSelection();
			return;
		}
		tryChangeCertMode(uncertMode);
		if (Config.S_WANT_CUSTOM_BANKS) {
			if (source != null) selectedInventorySlot = mc.inventoryIndexAtCell(source.slot);
			mc.packetHandler.getClientStream().newPacket(23);
			int catalogId = mc.getInventoryItemID(selectedInventorySlot);
			mc.packetHandler.getClientStream().bufferBits.putShort(catalogId);
			if (source == null) i = Math.min(i, mc.getInventoryCount(catalogId));
			mc.packetHandler.getClientStream().bufferBits.putInt(i);
			if (source != null) {
				mc.packetHandler.getClientStream().bufferBits.putShort(selectedInventorySlot);
				mc.packetHandler.getClientStream().bufferBits.putByte(source.noted ? 1 : 0);
				if (targetTab >= 0) mc.packetHandler.getClientStream().bufferBits.putByte(targetTab);
				workspaceSelection = null;
			}
			mc.packetHandler.getClientStream().finishPacket();
			rightClickMenu = false;
			mc.setMouseClick(0);
			if (!usesWorkspace()) mc.setMouseButtonDown(0);
			if (source != null || mc.getInventoryCount(catalogId) < 1) selectedInventorySlot = -1;
			if (swapCertMode && BankUtil.isCert(catalogId)
				&& !bankItems.contains(BankUtil.uncertedID(catalogId))) selectedBankSlot = -1;
		} else {
			// Authentic Bank Deposit
			super.sendDeposit(i);
		}
	}


	private void sendDepositAllInventory() {
		mc.packetHandler.getClientStream().newPacket(24);
		mc.packetHandler.getClientStream().finishPacket();
		rightClickMenu = false;
		mc.setMouseClick(0);
		if (!usesWorkspace()) mc.setMouseButtonDown(0);
		selectedInventorySlot = -1;
	}
	private void sendDepositAllEquipment() {
		mc.packetHandler.getClientStream().newPacket(26);
		mc.packetHandler.getClientStream().finishPacket();
		rightClickMenu = false;
		mc.setMouseClick(0);
		if (!usesWorkspace()) mc.setMouseButtonDown(0);
		selectedEquipmentSlot = -1;
	}
	public void sendWithdraw(int i) {
		sendWithdraw(i, null);
	}

	private void sendWithdraw(int i, Integer balance) {
		if (Config.S_WANT_CUSTOM_BANKS) {
			WorkspaceItem source = workspaceSelection;
			if (selectedBankSlot < 0 || selectedBankSlot >= bankItems.size()
				|| bankItems.get(selectedBankSlot).isPlaceholder() || i <= 0
				|| (source != null && (!source.bank || source.current() == null))) {
				workspaceSelection = null;
				rightClickMenu = false;
				selectedBankSlot = -1;
				mc.setMouseClick(0);
				if (!usesWorkspace()) mc.setMouseButtonDown(0);
				return;
			}
			mc.packetHandler.getClientStream().newPacket(22);
			mc.packetHandler.getClientStream().bufferBits.putShort(bankItems.get(selectedBankSlot).getItem().getCatalogID());
			if (i > bankItems.get(selectedBankSlot).getItem().getAmount()) {
				i = bankItems.get(selectedBankSlot).getItem().getAmount();
			}
			mc.packetHandler.getClientStream().bufferBits.putInt(i);

			if (Config.S_WANT_BANK_NOTES)
				mc.packetHandler.getClientStream().bufferBits.putByte(swapNoteMode ? 1 : 0);

			if (source != null) {
				mc.packetHandler.getClientStream().bufferBits.putShort(source.slot);
				if (balance != null) mc.packetHandler.getClientStream().bufferBits.putShort(balance);
				workspaceSelection = null;
			}
			mc.packetHandler.getClientStream().finishPacket();
			rightClickMenu = false;
			selectedBankSlot = -1;
			mc.setMouseClick(0);
			if (!usesWorkspace()) mc.setMouseButtonDown(0);
		} else {
			super.sendWithdraw(i);
		}
	}


	public void keyDown(int key) {
		if (mc.inputX_Action == InputXAction.ACT_0) {
			if (usesWorkspace() && key == 27) {
				if (bank.focusOn(bankSearch)) bank.setFocus(-1);
				else hotkey = 27;
				return;
			}
			if (key == 27 && !bank.focusOn(-1)) {
				resetVar();
				return;
			}
			if (bank.focusOn(bankSearch)) {
				if (mc.bankPage != 0)
					mc.bankPage = 0;
				bank.keyPress(key);
			} else {
				this.hotkey = key;
			}
		}

		return;
	}

	private void resetVar() {
		clearFilters();
		bank.setFocus(-1);
		swapNoteMode = false;
		filterDrawerOpen = false;
		inventoryScrollRow = 0;
		draggingInventoryScrollbar = false;
	}

	private void drawFilterDrawerButton() {
		int buttonX = x + 292;
		int buttonY = y + 3;
		boolean hovered = mc.getMouseX() >= buttonX && mc.getMouseX() < buttonX + 48
			&& mc.getMouseY() >= buttonY && mc.getMouseY() < buttonY + 16;
		mc.getSurface().drawBoxAlpha(buttonX, buttonY, 48, 16,
			filterDrawerOpen ? 0x7E1F1C : (hovered ? 0x706452 : 0x5A5A55), 192);
		mc.getSurface().drawBoxBorder(buttonX, 48, buttonY, 16, 0x2D2C24);
		drawString("Filters", buttonX + 7, buttonY + 12, 1, 0xFFFFFF);
		if (hovered && mc.getMouseClick() == 1 && mc.inputX_Action == InputXAction.ACT_0) {
			filterDrawerOpen = !filterDrawerOpen;
			if (!filterDrawerOpen) {
				bank.setFocus(-1);
			}
			mc.setMouseClick(0);
		}
	}

	private void drawFilterPanel() {
		mc.getSurface().drawBox(filterPanelX, y, FILTER_PANEL_WIDTH, 21, 192);
		mc.getSurface().drawBoxAlpha(filterPanelX, y + 21, FILTER_PANEL_WIDTH, height - 21, 0x989898, 220);
		mc.getSurface().drawBoxBorder(filterPanelX, FILTER_PANEL_WIDTH, y, height, 0x000000);
		drawString("Filters", filterPanelX + 7, y + 15, 1, 0xFFFFFF);

		drawFilterModeButton("AND", filterPanelX + FILTER_PANEL_WIDTH - 58, filterAndMode);
		drawFilterModeButton("OR", filterPanelX + FILTER_PANEL_WIDTH - 30, !filterAndMode);

		drawString("Search", filterPanelX + 8, y + 36, 1, 0xFFFFFF);
		mc.getSurface().drawBoxAlpha(filterPanelX + 7, y + 39, FILTER_PANEL_WIDTH - 14, 18, 0x222222, 255);
		mc.getSurface().drawBoxBorder(filterPanelX + 7, FILTER_PANEL_WIDTH - 14, y + 39, 18, 0x474843);

		int rowY = y + 76;
		drawString("Skills", filterPanelX + 8, rowY, 1, 0xF89922);
		rowY += FILTER_ROW_HEIGHT;
		rowY = drawFilterRows(BankItemTag.Group.SKILLS, rowY);
		rowY += 3;
		drawString("Item Types", filterPanelX + 8, rowY, 1, 0xF89922);
		rowY += FILTER_ROW_HEIGHT;
		drawFilterRows(BankItemTag.Group.ITEM_TYPES, rowY);
	}

	private void drawFilterModeButton(String label, int buttonX, boolean selected) {
		int buttonY = y + 3;
		mc.getSurface().drawBoxAlpha(buttonX, buttonY, 26, 15, selected ? 0x7E1F1C : 0x5A5A55, 192);
		mc.getSurface().drawBoxBorder(buttonX, 26, buttonY, 15, 0x2D2C24);
		drawString(label, buttonX + (label.length() == 2 ? 7 : 4), buttonY + 11, 1, 0xFFFFFF);
	}

	private int drawFilterRows(BankItemTag.Group group, int rowY) {
		for (BankItemTag tag : BankItemTag.values()) {
			if (tag.group != group) {
				continue;
			}
			boolean selected = selectedTags.contains(tag);
			mc.getSurface().drawBoxAlpha(filterPanelX + 9, rowY - 9, 9, 9,
				selected ? 0x7E1F1C : 0x222222, 255);
			mc.getSurface().drawBoxBorder(filterPanelX + 9, 9, rowY - 9, 9, 0x474843);
			if (selected) {
				drawString("x", filterPanelX + 11, rowY - 1, 1, 0xFFFFFF);
			}
			drawString(tag.label, filterPanelX + 23, rowY, 1, 0xFFFFFF);
			rowY += FILTER_ROW_HEIGHT;
		}
		return rowY;
	}

	private void handleFilterPanelClick() {
		if (mc.getMouseClick() != 1 || mc.inputX_Action != InputXAction.ACT_0) {
			return;
		}

		int modeY = y + 3;
		int andX = filterPanelX + FILTER_PANEL_WIDTH - 58;
		int orX = filterPanelX + FILTER_PANEL_WIDTH - 30;
		if (inside(andX, modeY, 26, 15)) {
			filterAndMode = true;
			mc.setMouseClick(0);
			return;
		}
		if (inside(orX, modeY, 26, 15)) {
			filterAndMode = false;
			mc.setMouseClick(0);
			return;
		}

		int rowY = y + 76 + FILTER_ROW_HEIGHT;
		if (toggleFilterAt(BankItemTag.Group.SKILLS, rowY)) {
			return;
		}
		rowY += countTags(BankItemTag.Group.SKILLS) * FILTER_ROW_HEIGHT + 3 + FILTER_ROW_HEIGHT;
		toggleFilterAt(BankItemTag.Group.ITEM_TYPES, rowY);
	}

	private boolean toggleFilterAt(BankItemTag.Group group, int rowY) {
		for (BankItemTag tag : BankItemTag.values()) {
			if (tag.group != group) {
				continue;
			}
			if (inside(filterPanelX + 7, rowY - 11, FILTER_PANEL_WIDTH - 14, FILTER_ROW_HEIGHT)) {
				if (!selectedTags.remove(tag)) {
					selectedTags.add(tag);
				}
				mc.bankPage = 0;
				selectedBankSlot = -1;
				rightClickMenu = false;
				mc.setMouseClick(0);
				return true;
			}
			rowY += FILTER_ROW_HEIGHT;
		}
		return false;
	}

	private int countTags(BankItemTag.Group group) {
		int count = 0;
		for (BankItemTag tag : BankItemTag.values()) {
			if (tag.group == group) {
				count++;
			}
		}
		return count;
	}

	private boolean inside(int areaX, int areaY, int areaWidth, int areaHeight) {
		return mc.getMouseX() >= areaX && mc.getMouseX() < areaX + areaWidth
			&& mc.getMouseY() >= areaY && mc.getMouseY() < areaY + areaHeight;
	}

	private ArrayList<BankItem> filteredBankItems() {
		return filterBankItems(currentBankFilters());
	}

	ArrayList<BankItem> filterBankItems(BankFilterSettings filters) {
		ArrayList<BankItem> filtered = new ArrayList<>();
		for (BankItem item : bankItems) {
			if (item != null && item.getItem() != null && filters.matches(item.getItem().getItemDef())) {
				filtered.add(item);
			}
		}
		return filtered;
	}

	private boolean filtersActive() {
		return !selectedTags.isEmpty() || !bank.getControlText(bankSearch).trim().isEmpty();
	}

	private void clearFilters() {
		bank.clearList(this.bankSearch);
		bank.setText(this.bankSearch, "");
		selectedTags.clear();
		selectedBankSlot = -1;
		rightClickMenu = false;
	}

	public enum BankTabShow {
		FIRST_ITEM_IN_TAB,
		DIGIT;
	}
	public void initPresets() {
		for (int p = 0; p < presetCount; p++)
			presets[p] = new Preset();

	}

	public void updatePreset(int id, Item[] inventoryItems, Item[] equipmentItems) {
		for (int i = 0; i < Config.S_PLAYER_INVENTORY_SLOTS; i++)
		{
			if (inventoryItems[i] != null) {
				presets[id].inventory[i].setItemDef(inventoryItems[i].getItemDef());
				presets[id].inventory[i].setAmount(inventoryItems[i].getAmount());
				presets[id].inventory[i].setNoted(inventoryItems[i].getNoted());
			} else {
				presets[id].inventory[i].setItemDef(null);
				presets[id].inventory[i].setAmount(0);
			}
		}

		for (int i = 0; i < S_PLAYER_SLOT_COUNT; i++)
		{
			if (equipmentItems[i] != null) {
				presets[id].equipment[i].setItemDef(equipmentItems[i].getItemDef());
				presets[id].equipment[i].setAmount(equipmentItems[i].getAmount());
			} else {
				presets[id].equipment[i].setItemDef(null);
				presets[id].equipment[i].setAmount(0);
			}
		}
	}

	private void saveSetup(int slot) {
		Item[] inventoryItems = new Item[S_PLAYER_INVENTORY_SLOTS];
		Item[] equipmentItems = new Item[S_PLAYER_SLOT_COUNT];
		for (int i = 0; i < S_PLAYER_INVENTORY_SLOTS; i++) {
			int index = mc.inventoryIndexAtCell(i);
			if (index >= 0)
				inventoryItems[i] = mc.getInventoryItem(index);
			else
				inventoryItems[i] = new Item();
		}
		for (int i = 0; i < S_PLAYER_SLOT_COUNT; i++) {
			if (mc.equippedItems[i] != null) {
				equipmentItems[i] = new Item();
				equipmentItems[i].setItemDef(mc.equippedItems[i].id);
				equipmentItems[i].setAmount(mc.equippedItemAmount[i]);
			}
		}
		updatePreset(slot, inventoryItems, equipmentItems);
		mc.packetHandler.getClientStream().newPacket(27);
		mc.packetHandler.getClientStream().bufferBits.putShort(slot);
		mc.packetHandler.getClientStream().finishPacket();
	}

	private void loadPreset(int slot) {
		if (! S_WANT_BANK_PRESETS)
			return;
		mc.packetHandler.getClientStream().newPacket(28);
		mc.packetHandler.getClientStream().bufferBits.putShort(slot);
		mc.packetHandler.getClientStream().finishPacket();
	}

	private void renderPresetEdit() {
		int invcolumns = 5;
		int invrows = (int)(Config.S_PLAYER_INVENTORY_SLOTS / invcolumns);
		int inventoryXOffset = x + width - invcolumns * 49 -2;
		int inventoryYOffset = y + 21;
		int presetButtonWidth = width / presetCount;
		mc.getSurface().drawBox(x, y, width, 21, 192);
		mc.getSurface().drawBoxAlpha(x, y + 21, width, 309, 0x989898, 160);
		mc.getSurface().drawBoxBorder(x, width, y, 331, 0x000000);
		drawString("Assign Presets", x + 208, y + 15, 1, 0xFFFFFF);
		int color = 0xFFFFFFFF;
		if (mc.getMouseX() > x + width || mc.getMouseX() < x
		|| mc.getMouseY() > y + height || mc.getMouseY() < y) {
			if (mc.mouseButtonClick != 0)
				presetMode = false;
		} else if (mc.getMouseX() >= x + 420 && mc.getMouseX() <= x + 420 + mc.getSurface().stringWidth(1, "Close Window")
		&& mc.getMouseY() >= y && mc.getMouseY() < y+15) {
			if (mc.mouseButtonClick != 0) {
				presetMode = false;
			} else
				color = 0xFFFF0000;
		} else if (mc.getMouseY() >= inventoryYOffset + invrows * 34 + 1
			&& mc.getMouseY() < inventoryYOffset + invrows * 34 + 35) {
			if (mc.mouseButtonClick != 0) {
				selectedPresetSlot = (mc.getMouseX() - x) / presetButtonWidth;
			}
		} else if (mc.getMouseY() >= inventoryYOffset + invrows * 34 + 35) {
			if (mc.mouseButtonClick != 0) {
				saveSetup(selectedPresetSlot);
			}
		}
		drawString("Close Window", x + 420, y + 15, 1, color);
		for (int i = 0; i < presetCount; i++) {
			mc.getSurface().drawBoxAlpha(x + i * presetButtonWidth, inventoryYOffset + invrows * 34 + 1, presetButtonWidth, 33, selectedPresetSlot == i ? 0x7E1F1C :0x989898, 160);
			mc.getSurface().drawBoxBorder(x + i * presetButtonWidth, presetButtonWidth, inventoryYOffset + invrows * 34, 34, 0x000000);
			drawString("Preset Slot " + (i + 1), x + presetButtonWidth / 2 + presetButtonWidth * i - mc.getSurface().stringWidth(1, "Preset Slot 1") / 2, inventoryYOffset + invrows * 34 + 21, 1, 0xFFFFFF);
		}

		drawString("Click here to save your inventory and equipment to the currently selected preset slot", x + 10, inventoryYOffset + invrows * 34 + 75,1,0x0);

		//Draw the inventory panel on the screen
		for (int i = 0; i < invcolumns; i++) {
			mc.getSurface().drawLineVert(inventoryXOffset + i * 49, inventoryYOffset, 0, invrows * 34);
		}
		for (int i = 0; i < invrows + 1; i++) {
			mc.getSurface().drawLineHoriz(inventoryXOffset, inventoryYOffset + i * 34, invcolumns * 49, 0);
		}
		int row = 0, col = 0;
		for (int i = 0; i < Config.S_PLAYER_INVENTORY_SLOTS; i++) {
			mc.getSurface().drawBoxAlpha(inventoryXOffset + col * 49 + 1, inventoryYOffset + row * 34 + 1, 48, 33, GenUtil.buildColor(181, 181, 181), 128);
			Item item = presets[selectedPresetSlot].inventory[i];
			ItemDef def = item.getItemDef();
			if (def != null) {
				if (item.getNoted()) {
					if (S_WANT_CERT_AS_NOTES) {
						mc.getSurface().drawSpriteClipping(
							mc.spriteSelect(EntityHandler.noteDef),
							inventoryXOffset + col * 49 + 1, inventoryYOffset + row * 34 + 1,
							48, 32, EntityHandler.noteDef.getPictureMask(), 0,
							EntityHandler.noteDef.getBlueMask(), false, 0, 1);
						mc.getSurface().drawSpriteClipping(mc.spriteSelect(def),
							inventoryXOffset + col * 49 + 7,inventoryYOffset + row * 34 + 7, 33, 23,
							def.getPictureMask(), 0,
							def.getBlueMask(), false, 0, 1);
					} else {
						mc.getSurface().drawSpriteClipping(
							mc.spriteSelect(EntityHandler.certificateDef),
							inventoryXOffset + col * 49 + 1, inventoryYOffset + row * 34 + 1,
							48, 32, EntityHandler.certificateDef.getPictureMask(), 0,
							EntityHandler.certificateDef.getBlueMask(), false, 0, 1);
					}
				} else {
					mc.getSurface().drawSpriteClipping(
						mc.spriteSelect(def),
						inventoryXOffset + col * 49 + 1, inventoryYOffset + row * 34 + 1,
						48, 32, def.getPictureMask(), 0,
						def.getBlueMask(), false, 0, 0);
				}
				if (def.isStackable() || item.getNoted()) {
					mc.getSurface().drawString("" + presets[selectedPresetSlot].inventory[i].getAmount(),
						inventoryXOffset + col * 49 + 1,inventoryYOffset + row * 34 - 3 + fontSizeHeight,
						0xFFFF00, 1);
				}
			}
			col++;
			if (col >= invcolumns) {
				col = 0;
				row++;
			}
		}

		//draw the equipment tab on the screen
		ItemDef equipDef;
		Sprite todraw;
		for (int i = 0; i < Config.S_PLAYER_SLOT_COUNT; i++) {
			Item item = presets[selectedPresetSlot].equipment[i];
			equipDef = item.getItemDef();
			if (equipDef == null) {
				todraw = mc.getEquipmentSlotSprite(i);
				mc.getSurface().drawSpriteClipping(todraw
					, x + mc.equipIconXLocations[i]
					, y + 21 + mc.equipIconYLocations[i],
					todraw.getWidth(), todraw.getHeight(),
					0, 0, 0,false, 0, 0, 0x80FFFFFF);
			} else {
				todraw = mc.spriteSelect(EntityHandler.GUIPARTS.EQUIPSLOT_HIGHLIGHT.getDef());
				mc.getSurface().drawSpriteClipping(
					todraw,
					x + mc.equipIconXLocations[i],
					y + 21 + mc.equipIconYLocations[i],
					todraw.getWidth(), todraw.getHeight(),
					0, 0, 0, false, 0, 0, 0xC0FFFFFF);
				todraw = mc.spriteSelect(equipDef);
				mc.getSurface().drawSpriteClipping(
					todraw,
					x + mc.equipIconXLocations[i],
					y + 21 + mc.equipIconYLocations[i],
					todraw.getSomething1(), todraw.getSomething2(),
					equipDef.getPictureMask(), 0,
					equipDef.getBlueMask(),false, 0, 0 ^ -15251);
				if (equipDef.isStackable())
					mc.getSurface().drawString("" + presets[selectedPresetSlot].equipment[i].getAmount(),
						x + mc.equipIconXLocations[i] + 2,
						y + 21 + mc.equipIconYLocations[i] + 11, 0xFFFF00, 1);
			}
		}
	}

	/**
	 * Calculate the value of the player's tradeable items
	 */
	public void calculateWealth() {
		long totalWealth = 0;
		for (BankItem item : bankItems) {
			// Get the item's definition
			ItemDef itemDef = item.getItem().getItemDef();
			int amount = item.getItem().getAmount();

			if (itemDef == null) continue;

			if (!itemDef.untradeable) {
				totalWealth += (itemDef.getBasePrice() * amount);
			}
		}

		this.totalWealth = totalWealth;
	}

	public static class Preset {
		public Item[] inventory;
		public Item[] equipment;

		public Preset() {
			inventory = new Item[Config.S_PLAYER_INVENTORY_SLOTS];
			equipment = new Item[Config.S_PLAYER_SLOT_COUNT];

			for (int i = 0; i < inventory.length; i++)
				inventory[i] = new Item();
			for (int i = 0; i < equipment.length; i++)
				equipment[i] = new Item();
		}
	}
}
