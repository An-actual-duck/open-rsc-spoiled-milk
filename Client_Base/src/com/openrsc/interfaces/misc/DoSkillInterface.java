package com.openrsc.interfaces.misc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.model.Sprite;
import orsc.graphics.gui.Panel;
import orsc.mudclient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.IOException;

import java.util.ArrayList;


public final class DoSkillInterface {
	public Panel doSkillPanel;
	int itemSelected = -1, rightClickMenuX = 0, rightClickMenuY = 0;
	int width = 430;
	int height = 320;
	private ArrayList<DoSkillItem> doSkillItems;
	final ArrayList<ProductionRecipeView> productionRecipes;
	private String skillToDo, skillDoing;
	String title = "";
	private boolean visible, rightClickMenu = false, productionMode = false;
	private mudclient mc;
	private int panelColour, textColour, bordColour;
	private int x, y, autoHeight;
	int selectedRecipeIndex = -1;
	int productionQuantity = 1;
	int inputItemId = -1;
	private int productionResourceAmount = 0;
	private int productionInterfaceId = -1;
	boolean productionRememberSupported = false;
	boolean productionRememberEnabled = false;
	boolean productionKeepOpenSupported = false;
	boolean productionKeepOpenEnabled = false;
	boolean productionCanGoBack = false;
	private int[] productionPointCodes = new int[0];
	private int[] productionPointBalances = new int[0];
	private static final int PRODUCTION_CONTENT_HEIGHT = 292;
	private static final int PRODUCTION_PREFERENCES_HEIGHT = 340;
	private static final int PRODUCTION_UI_REMEMBER_SUPPORTED = 1;
	private static final int PRODUCTION_UI_REMEMBER_ENABLED = 2;
	private static final int PRODUCTION_UI_CAN_GO_BACK = 4;
	private static final int PRODUCTION_UI_KEEP_OPEN_SUPPORTED = 8;
	private static final int PRODUCTION_UI_KEEP_OPEN_ENABLED = 16;
	private static final int PRODUCTION_SMITHING = 1;
	private static final int PRODUCTION_CRAFTING = 2;
	private static final int PRODUCTION_SMELTING = 3;
	private static final int PRODUCTION_SMITHING_MATERIAL = 4;
	private static final int PRODUCTION_FURNACE_CATEGORY = 5;
	private static final int FURNACE_CATEGORY_JEWELRY = 301;
	private static final int PRODUCTION_FURNACE_MATERIAL = 6;
	private static final int PRODUCTION_TELEPORT_DESTINATION = 7;
	private static final int PRODUCTION_RANGERS_REDEMPTION_CATEGORY = 8;
	private static final int PRODUCTION_RANGERS_REDEMPTION = 9;
	private static final int PRODUCTION_MONSTER_SLAYER_REDEMPTION = 10;
	private static final int PRODUCTION_MONSTER_SLAYER_SHOP_CATEGORY = 11;
	static final int PRODUCTION_ALL_QUANTITY = 1000000;
	/** The source mark is 59x41; preserve that proportion without clipping it. */
	private static final int POINT_COIN_WIDTH = 18;
	private static final int POINT_COIN_HEIGHT = 13;
	/* Standard sprite-mask shades: bronze, iron, steel, mithril, adamant, rune. */
	private static final int[] SLAYER_POINT_COIN_TINTS = {0x996633, 0xA8A8A8, 0x666666, 0x4F7F7F, 0x3F6F3F, 0x4A5FB5};
	private static Sprite slayerPointCoin;
	private static boolean slayerPointCoinLoadAttempted;
	private String pointCoinHover = "";
	private CraftingWindow craftingWindow;
	private PointShopWindow pointShopWindow;
	private int craftingProgressItem = -1;
	private int craftingProgressTotal;
	private int craftingProgressDone;
	private long craftingStepStartedNanos;
	private int craftingStepDurationMillis;

	public DoSkillInterface(mudclient mc) {
		this.mc = mc;
		skillToDo = mc.getSkillToDo();

		doSkillPanel = new Panel(mc.getSurface(), 15);

		x = (mc.getGameWidth() - width) / 2;
		y = (mc.getGameHeight() - height) / 2;

		doSkillItems = new ArrayList<DoSkillItem>();
		productionRecipes = new ArrayList<ProductionRecipeView>();
	}

	public void reposition() {
		x = (mc.getGameWidth() - width) / 2;

		if (autoHeight == 0) {
			y = (mc.getGameHeight() - height) / 2;
		} else {
			y = (mc.getGameHeight() - autoHeight) / 2;
		}
	}

	public void onRender() {
		if (productionMode) {
			autoHeight = 0;
		}
		reposition();

		panelColour = 0x989898;
		textColour = 0xFFFFFF;
		bordColour = 0x000000;

		doSkillPanel.handleMouse(mc.getMouseX(), mc.getMouseY(), mc.getMouseButtonDown(), mc.getLastMouseDown());
		autoHeight = y + height;

		if (productionMode) {
			if (pointShopWindow != null) pointShopWindow.render();
			else if (craftingWindow != null) craftingWindow.render();
			else renderProductionInterface();
			return;
		}

		// Draws the background
		mc.getSurface().drawBoxAlpha(x, y, width, autoHeight - y, panelColour, 160);
		mc.getSurface().drawBoxBorder(x, width, y, autoHeight - y, bordColour);

		// Draws the title
		drawStringCentered(title.isEmpty() ? mc.getSkillToDo() : title, x, y + 28, 5, textColour);

		int itemAmount = doSkillItems.size();
		switch (itemAmount) {
			case 1:
				width = mc.getSurface().stringWidth(5, title) + 80;
				break;
			case 2:
				width = mc.getSurface().stringWidth(5, title) + 80;
				break;
			case 3:
				width = 320;
				break;
			default:
				width = 430;
				break;
		}
		reposition();

		this.drawButton(x + width - 35, y + 5, 30, 30, "X", 5, false, new ButtonHandler() {
			@Override
			void handle() {
				setVisible(false);
			}
		});

		mc.getSurface().drawLineHoriz(x + 1, y + 40, width - 2, 0);

		drawSkillItems();
	}

	public void drawSkillItems() {
		reposition();

		// Gets all items in the list for what skill activity was chosen
		populateSkillItems();

		int curX = x + 30, spriteY = y + 45, textY = spriteY + 45;
		if (doSkillItems.size() == 1) {
			curX = x + width / 2 - 30;
		}

		// Determines if the text takes two lines
		boolean lotsaText = false;

		for (int i = 0; i < doSkillItems.size(); i++) {
			if (i >= 100) {
				break;
			}

			DoSkillItem curItem = doSkillItems.get(i);
			ItemDef def = EntityHandler.getItemDef(curItem.getItemID());
			int levelReq = Integer.parseInt(curItem.getLevelReq());
			String skillDetail = curItem.getSkillDetail();
			if (skillDetail.isEmpty()) {
				skillDetail = EntityHandler.getItemDef(curItem.getItemID()).getName();
			}

			lotsaText = skillDetail.length() >= 15;

			mc.getSurface().drawSpriteClipping(mc.spriteSelect(def),
				curX, spriteY, 48, 32, def.getPictureMask(), 0,
				def.getBlueMask(),false, 0, 1);

			int stringWidth = drawStringWrapped(skillDetail, curX, textY, 2, textColour);

			// Different size highlight box based on if there is text, and the length of the text
			int boxWidth = skillDetail.isEmpty() ? 48 : (stringWidth < 48 ? 54 : stringWidth + 10);
			int boxHeight = skillDetail.isEmpty() ? 38 : (lotsaText ? 64 : 52);
			int boxColor = 16711680;

			// Grays out box if player does not have required level to do
			if (mc.getPlayerStatCurrent(skillDoing.equals("Cooking") ? 7 : skillDoing.equals("Fletching") ? 9 : skillDoing.equals("Crafting") ? 12 : skillDoing.equals("Smithing") ? 13 : 15) < levelReq) {
				boxColor = 0x000000;
			}

			if (mc.getMouseX() >= curX - (boxWidth - 48) / 2 && mc.getMouseX() <= boxWidth + curX - (boxWidth - 48) / 2 && mc.getMouseY() >= spriteY - 2 && mc.getMouseY() <= spriteY + boxHeight
				&& !rightClickMenu) {
				mc.getSurface().drawBoxAlpha(curX - (boxWidth - 48) / 2, spriteY - 2, boxWidth, boxHeight, boxColor, 92);
				if (mc.mouseButtonClick == 1 && boxColor != 0x000000) {
					setVisible(false);
					itemSelected = curItem.getItemID();
					// send make all
					mc.setMouseClick(0);
				}
				if (mc.mouseButtonClick == 2 && boxColor != 0x000000) {
					rightClickMenuX = mc.getMouseX() - 10;
					rightClickMenuY = mc.getMouseY() - 10;
					itemSelected = curItem.getItemID();
					rightClickMenu = true;
					mc.setMouseClick(0);
				}
			}

			autoHeight = lotsaText ? spriteY + 70 : spriteY + 55;

			if (((i + 1) % 4) == 0) {
				curX = x + 30;
				spriteY += lotsaText ? 65 : 55;
				textY += lotsaText ? 65 : 55;
			} else {
				curX += 105;
			}
		}

		if (itemSelected >= 0) {
			String itemName = EntityHandler.getItemDef(itemSelected).getName();
			int menuWidth = mc.getSurface().stringWidth(2, itemName) > mc.getSurface().stringWidth(2, "Make-All") ? mc.getSurface().stringWidth(2, itemName) + 5 : mc.getSurface().stringWidth(2, "Make-All") + 5;
			int menuHeight = 105;

			if (rightClickMenuX + menuWidth > mc.getGameWidth()) {
				rightClickMenuX = mc.getGameWidth() - menuWidth - 5;
			}
			if (rightClickMenuY + menuHeight > mc.getGameHeight()) {
				rightClickMenuY = mc.getGameHeight() - menuHeight - 5;
			}

			if (mc.getMouseX() >= rightClickMenuX && mc.getMouseX() <= rightClickMenuX + menuWidth && mc.getMouseY() >= rightClickMenuY && mc.getMouseY() <= rightClickMenuY + menuHeight) {
				if (rightClickMenu) {
					mc.getSurface().drawBoxAlpha(rightClickMenuX, rightClickMenuY, menuWidth, 15, 0x000000, 255);
					mc.getSurface().drawBoxAlpha(rightClickMenuX, rightClickMenuY + 15, menuWidth, menuHeight - 15, 0x5C5548, 255);
					mc.getSurface().drawBoxBorder(rightClickMenuX, menuWidth, rightClickMenuY, menuHeight, 0x000000);


					drawString(itemName, rightClickMenuX + 1, rightClickMenuY + 11, 2, 0xFFFFFF);

					int hovering = 0;
					for (int f = 1; f <= 6; f++) {
							if (mc.getMouseX() >= rightClickMenuX + 1 && mc.getMouseX() < rightClickMenuX + menuWidth && mc.getMouseY() > rightClickMenuY + 11 + (f - 1) * 15 && mc.getMouseY() <= rightClickMenuY + 11 + f * 15) {
								hovering = f;
								if (mc.mouseButtonClick == 1) {
									switch (hovering) {
									case 1:
										;// send make 1
									case 2:
										;// send make 5
									case 3:
										;// send make 10
									case 4:
										;// send make x
									case 5:
										;// send make all
									case 6:
										rightClickMenu = false;
										break;
									default:
										break;
								}
							}
						}

						switch (f) {
							case 1:
								drawString("Make-1", rightClickMenuX + 1, rightClickMenuY + 26, 2, hovering == 1 ? 0xFF0000 : 0xFFFFFF);
							case 2:
								drawString("Make-5", rightClickMenuX + 1, rightClickMenuY + 41, 2, hovering == 2 ? 0xFF0000 : 0xFFFFFF);
							case 3:
								drawString("Make-10", rightClickMenuX + 1, rightClickMenuY + 56, 2, hovering == 3 ? 0xFF0000 : 0xFFFFFF);
							case 4:
								drawString("Make-X", rightClickMenuX + 1, rightClickMenuY + 71, 2, hovering == 4 ? 0xFF0000 : 0xFFFFFF);
							case 5:
								drawString("Make-All", rightClickMenuX + 1, rightClickMenuY + 86, 2, hovering == 5 ? 0xFF0000 : 0xFFFFFF);
							case 6:
								drawString("Cancel", rightClickMenuX + 1, rightClickMenuY + 101, 2, hovering == 6 ? 0xFF0000 : 0xFFFFFF);
								break;
							default:
								break;
						}
					}
				}
			} else {
				rightClickMenu = false;
			}
		}

		doSkillPanel.drawPanel();
	}

	private void renderProductionInterface() {
		width = 430;
		height = productionRememberSupported || productionKeepOpenSupported
			? PRODUCTION_PREFERENCES_HEIGHT : PRODUCTION_CONTENT_HEIGHT;
		autoHeight = 0;
		reposition();
		mc.getSurface().drawBoxAlpha(x, y, width, height, panelColour, 160);
		mc.getSurface().drawBoxBorder(x, width, y, height, bordColour);
		drawStringCentered(title, x, y + 28, 5, textColour);
		mc.getSurface().drawLineHoriz(x + 1, y + 40, width - 2, 0);

		this.drawButton(x + width - 35, y + 5, 30, 30, "X", 5, false, new ButtonHandler() {
			@Override
			void handle() {
				sendProductionClose();
				closeProductionInterface();
			}
		});
		if (productionCanGoBack) {
			this.drawButton(x + 6, y + 7, 58, 26, "Back", 2, false, new ButtonHandler() {
				@Override
				void handle() {
					sendProductionBack();
				}
			});
		}

		int columns = 6;
		int itemBoxWidth = 49;
		int itemBoxHeight = 34;
		int itemBoxStepX = 62;
		int itemBoxStepY = 46;
		int startX = x + 18;
		int startY = y + 56;
		String hoverText = "";
		pointCoinHover = "";

		for (int i = 0; i < productionRecipes.size(); i++) {
			ProductionRecipeView recipe = productionRecipes.get(i);
			ItemDef def = EntityHandler.getItemDef(recipe.getItemId());
			int column = i % columns;
			int row = i / columns;
			int boxX = startX + (column * itemBoxStepX);
			int boxY = startY + (row * itemBoxStepY);
			boolean hovered = mc.getMouseX() >= boxX && mc.getMouseX() <= boxX + itemBoxWidth
				&& mc.getMouseY() >= boxY && mc.getMouseY() <= boxY + itemBoxHeight;
			boolean selected = i == selectedRecipeIndex;
			int boxColour = recipe.isCraftable() ? 0x3A3026 : 0x222222;
			if (selected) {
				boxColour = 0x6E2E2E;
			} else if (hovered) {
				boxColour = recipe.isCraftable() ? 0x52463B : 0x2A2A2A;
			}
			mc.getSurface().drawBoxAlpha(boxX, boxY, itemBoxWidth, itemBoxHeight, boxColour, 192);
			mc.getSurface().drawBoxBorder(boxX, itemBoxWidth, boxY, itemBoxHeight, selected ? 0xC1B575 : (recipe.isCraftable() ? 0x777775 : 0x444444));
			if (isMonsterSlayerShopPicker()) {
				Sprite coin = slayerPointCoin();
				if (coin != null) mc.getSurface().drawSpriteClipping(coin,
					boxX + (itemBoxWidth - POINT_COIN_WIDTH) / 2,
					boxY + (itemBoxHeight - POINT_COIN_HEIGHT) / 2,
					POINT_COIN_WIDTH, POINT_COIN_HEIGHT, pointCoinTint(recipe.getItemId()), 0, 0, false, 0, 1);
			} else {
				mc.getSurface().drawSpriteClipping(mc.spriteSelect(def),
					boxX + 1, boxY + 1, 48, 32, def.getPictureMask(), 0,
					def.getBlueMask(), false, 0, 1);
			}
			if (isMonsterSlayerRedemptionInterface() && recipe.getOutputAmount() > 1) {
				String amount = "x" + recipe.getOutputAmount();
				drawString(amount, boxX + 31, boxY + 30, 1, 0xFFFF00);
			}
			if (!recipe.isCraftable()) {
				mc.getSurface().drawBoxAlpha(boxX + 1, boxY + 1, itemBoxWidth - 2, itemBoxHeight - 2, 0x000000, 128);
			}

			if (hovered && mc.mouseButtonClick == 1) {
				selectedRecipeIndex = i;
				mc.setMouseClick(0);
			}
			if (hovered) {
				if (isFurnaceCategoryPicker()) {
					hoverText = furnaceCategoryName(recipe.getItemId());
				} else if (isRangersRedemptionCategoryPicker()) {
					hoverText = rangersRedemptionCategoryName(recipe.getItemId());
				} else if (isMonsterSlayerShopPicker()) {
					hoverText = pointLabel(recipe.getItemId()) + " shop";
				} else if (isTeleportDestinationPicker()) {
					hoverText = altarDestinationName(recipe.getItemId());
				} else if (isMetalPicker()) {
					hoverText = metalName(def);
				} else if (isPointRedemptionInterface()) {
					hoverText = pointShopHoverName(def.getName(), recipe.getOutputAmount());
				} else {
					hoverText = def.getName() + " - lvl " + recipe.getRequiredLevel()
						+ " - produces " + recipe.getOutputAmount() + " "
						+ outputUnitName(def, recipe.getOutputAmount());
					if (!recipe.isLevelMet()) {
						hoverText += " (level too low)";
					} else if (!recipe.isMaterialsMet()) {
						hoverText += " (missing materials)";
					}
				}
			}
		}

		ProductionRecipeView selected = getSelectedRecipe();
		int footerY = y + PRODUCTION_CONTENT_HEIGHT - 84;
		int quantityY = y + PRODUCTION_CONTENT_HEIGHT - 40;
		int quantityX = x + width - 328;
		boolean showQuantityControls = !isPickerInterface();
		int materialDetailX = quantityX;
		int selectedDetailRightX = x + width - 16;
		if (selected != null) {
			ItemDef def = EntityHandler.getItemDef(selected.getItemId());
			String selectedHeader;
			if (isFurnaceCategoryPicker()) {
				selectedHeader = furnaceCategoryName(selected.getItemId());
			} else if (isRangersRedemptionCategoryPicker()) {
				selectedHeader = rangersRedemptionCategoryName(selected.getItemId());
			} else if (isMonsterSlayerShopPicker()) {
				selectedHeader = pointLabel(selected.getItemId()) + " shop";
			} else if (isTeleportDestinationPicker()) {
				selectedHeader = altarDestinationName(selected.getItemId());
			} else if (isPointRedemptionInterface()) {
				selectedHeader = def.getName();
			} else {
				selectedHeader = (isMetalPicker() ? metalName(def) : def.getName())
					+ " - Level " + selected.getRequiredLevel();
			}
			int selectedHeaderY = isPointRedemptionInterface() ? footerY - 10 : footerY + 2;
			drawStringRightAligned(selectedHeader, selectedDetailRightX, selectedHeaderY, 3, selected.isLevelMet() ? textColour : 0xFF5555);
			if (isRangersRedemptionCategoryPicker() || isMonsterSlayerShopPicker()) {
				drawStringRightAligned("Choose this category", selectedDetailRightX, footerY + 20, 1, textColour);
			} else if (isPointRedemptionInterface()) {
				drawPointRedemptionDetails(selected, selectedDetailRightX, footerY);
				if (!pointCoinHover.isEmpty()) hoverText = pointCoinHover;
				if (selected.hasIngredientDetails()) {
					String ingredientHover = drawProductionIngredientCosts(selected, x + 24, footerY + 4);
					if (!ingredientHover.isEmpty()) hoverText = ingredientHover;
				}
			} else if (selected.hasIngredientDetails()) {
				String ingredientHoverText = drawProductionIngredientCosts(selected, materialDetailX, footerY + 4);
				if (!ingredientHoverText.isEmpty()) {
					hoverText = ingredientHoverText;
				}
			} else if (isSmithingMaterialPicker()) {
				drawStringRightAligned("Requires hammer", selectedDetailRightX, footerY + 20, 1, textColour);
			} else if (isFurnaceCategoryPicker()) {
				String hint = selected.getItemId() == FURNACE_CATEGORY_JEWELRY
					? "Requires a jewelry mould" : "No required mould";
				drawStringRightAligned(hint, selectedDetailRightX, footerY + 20, 1, textColour);
			} else if (isFurnaceMaterialPicker()) {
				drawStringRightAligned("Choose this metal", selectedDetailRightX, footerY + 20, 1, textColour);
			} else if (isTeleportDestinationPicker()) {
				drawStringRightAligned("Consumes 1 Bangle charge", selectedDetailRightX, footerY + 20, 1, textColour);
			} else {
				String inputName = inputItemId >= 0 ? EntityHandler.getItemDef(inputItemId).getName() : "materials";
				String costText = inputItemId >= 0
					? "Cost: " + selected.getInputAmount() + " x " + inputName
					: "Cost: " + selected.getInputAmount() + " total " + inputName;
				drawStringRightAligned(costText, selectedDetailRightX, footerY + 20, 1, selected.isMaterialsMet() ? textColour : 0xFFAA55);
			}
		}
		if (!hoverText.isEmpty()) {
			mc.getSurface().drawBoxAlpha(x + 12, y + 43, width - 24, 12, panelColour, 220);
			drawString(hoverText, x + 16, y + 52, 1, 0xF0D8A8);
		}

		if (showQuantityControls) {
			if (isPointRedemptionInterface()) {
				int redemptionQuantityX = x + ((width - 234) / 2);
				drawQuantityButton(redemptionQuantityX, quantityY, 30, 20, "-100", -100);
				drawQuantityButton(redemptionQuantityX + 34, quantityY, 26, 20, "-50", -50);
				drawQuantityButton(redemptionQuantityX + 64, quantityY, 24, 20, "-1", -1);
				mc.getSurface().drawBoxAlpha(redemptionQuantityX + 92, quantityY, 50, 20, 0x222222, 192);
				mc.getSurface().drawBoxBorder(redemptionQuantityX + 92, 50, quantityY, 20, 0x777775);
				String quantityText = Integer.toString(productionQuantity);
				drawString(quantityText, redemptionQuantityX + 117 - (mc.getSurface().stringWidth(2, quantityText) / 2), quantityY + 15, 2, textColour);
				drawQuantityButton(redemptionQuantityX + 146, quantityY, 24, 20, "+1", 1);
				drawQuantityButton(redemptionQuantityX + 174, quantityY, 26, 20, "+50", 50);
				drawQuantityButton(redemptionQuantityX + 204, quantityY, 30, 20, "+100", 100);
			} else {
				drawQuantityButton(quantityX, quantityY, 26, 20, "<<", -5);
				drawQuantityButton(quantityX + 30, quantityY, 26, 20, "<", -1);
				mc.getSurface().drawBoxAlpha(quantityX + 60, quantityY, 56, 20, 0x222222, 192);
				mc.getSurface().drawBoxBorder(quantityX + 60, 56, quantityY, 20, 0x777775);
				String quantityText = Integer.toString(productionQuantity);
				drawString(quantityText, quantityX + 88 - (mc.getSurface().stringWidth(2, quantityText) / 2), quantityY + 15, 2, textColour);
				drawQuantityButton(quantityX + 120, quantityY, 26, 20, ">", 1);
				drawQuantityButton(quantityX + 150, quantityY, 26, 20, ">>", 5);
				final boolean canCraftAll = selected != null && selected.isCraftable();
				this.drawButton(quantityX + 180, quantityY, 44, 20, "All", 2, false, new ButtonHandler() {
					@Override
					void handle() {
						if (canCraftAll) {
							sendProductionStart(PRODUCTION_ALL_QUANTITY);
						}
					}
				});
				if (!canCraftAll) {
					mc.getSurface().drawBoxAlpha(quantityX + 180, quantityY, 44, 20, 0, 128);
				}
			}
		}

		boolean startEnabled = selected != null && selected.isCraftable();
		if (isPointRedemptionInterface()) {
			startEnabled = selected != null && selected.isLevelMet() && (selected.getStockAmount() < 0 || selected.getStockAmount() >= productionQuantity)
				&& canAffordPointCost(selected);
		}
		String actionLabel = isTeleportDestinationPicker() ? "Teleport"
			: isRangersRedemptionCategoryPicker() || isMonsterSlayerShopPicker() ? "Next"
			: isPointRedemptionInterface() ? "Redeem" : "Start";
		final boolean canStart = startEnabled;
		this.drawButton(x + width - 92, quantityY - 1, 76, 22, actionLabel, 3, false, new ButtonHandler() {
			@Override
			void handle() {
				if (canStart) {
					sendProductionStart(productionQuantity);
				}
			}
		});
		if (!startEnabled) {
			mc.getSurface().drawBoxAlpha(x + width - 92, quantityY - 1, 76, 22, 0, 128);
		}

		if (productionRememberSupported || productionKeepOpenSupported) {
			drawProductionPreferenceCheckboxes();
		}
	}

	private void drawProductionPreferenceCheckboxes() {
		final int checkboxX = x + 14;
		final int checkboxY = y + PRODUCTION_CONTENT_HEIGHT + 5;
		final int checkboxSize = 14;
		if (productionRememberSupported) {
			drawProductionPreferenceCheckbox(checkboxX, checkboxY, checkboxSize, "Remember last input",
				productionRememberEnabled, new ButtonHandler() {
					@Override
					void handle() {
						productionRememberEnabled = !productionRememberEnabled;
						sendProductionRememberPreference();
					}
				});
		}
		if (productionKeepOpenSupported) {
			final int keepOpenY = checkboxY + (productionRememberSupported ? 20 : 0);
			drawProductionPreferenceCheckbox(checkboxX, keepOpenY, checkboxSize, "Keep open",
				productionKeepOpenEnabled, new ButtonHandler() {
					@Override
					void handle() {
						productionKeepOpenEnabled = !productionKeepOpenEnabled;
						sendProductionKeepOpenPreference();
					}
				});
		}
	}

	private void drawProductionPreferenceCheckbox(final int checkboxX, final int checkboxY, final int checkboxSize,
		final String label, final boolean enabled, final ButtonHandler handler) {
		final int rowRight = checkboxX + 185;
		boolean hovered = mc.getMouseX() >= checkboxX && mc.getMouseX() <= rowRight
			&& mc.getMouseY() >= checkboxY && mc.getMouseY() <= checkboxY + checkboxSize;
		int background = hovered ? 0x52463B : 0x222222;
		mc.getSurface().drawBoxAlpha(checkboxX, checkboxY, checkboxSize, checkboxSize, background, 192);
		mc.getSurface().drawBoxBorder(checkboxX, checkboxSize, checkboxY, checkboxSize,
			enabled ? 0xC1B575 : 0x777775);
		if (enabled) {
			drawString("X", checkboxX + 3, checkboxY + 11, 2, 0xF0D8A8);
		}
		drawString(label, checkboxX + checkboxSize + 6, checkboxY + 11, 2, textColour);
		if (hovered && mc.getMouseClick() == 1) {
			handler.handle();
			mc.setMouseClick(0);
		}
	}

	private boolean isSmithingMaterialPicker() {
		return productionInterfaceId == PRODUCTION_SMITHING_MATERIAL;
	}

	private boolean isFurnaceCategoryPicker() {
		return productionInterfaceId == PRODUCTION_FURNACE_CATEGORY;
	}

	private boolean isFurnaceMaterialPicker() {
		return productionInterfaceId == PRODUCTION_FURNACE_MATERIAL;
	}

	private boolean isTeleportDestinationPicker() {
		return productionInterfaceId == PRODUCTION_TELEPORT_DESTINATION;
	}

	private boolean isRangersRedemptionCategoryPicker() {
		return productionInterfaceId == PRODUCTION_RANGERS_REDEMPTION_CATEGORY;
	}

	private boolean isRangersRedemptionInterface() {
		return productionInterfaceId == PRODUCTION_RANGERS_REDEMPTION;
	}

	boolean isMonsterSlayerRedemptionInterface() {
		return productionInterfaceId == PRODUCTION_MONSTER_SLAYER_REDEMPTION;
	}

	private boolean isMonsterSlayerShopPicker() {
		return productionInterfaceId == PRODUCTION_MONSTER_SLAYER_SHOP_CATEGORY;
	}

	private boolean isPointRedemptionInterface() {
		return isRangersRedemptionInterface() || isMonsterSlayerRedemptionInterface();
	}

	private boolean isPickerInterface() {
		return isSmithingMaterialPicker() || isFurnaceCategoryPicker() || isFurnaceMaterialPicker()
			|| isTeleportDestinationPicker() || isRangersRedemptionCategoryPicker()
			|| isMonsterSlayerShopPicker();
	}

	private boolean isMetalPicker() {
		return isSmithingMaterialPicker() || isFurnaceMaterialPicker();
	}

	String altarDestinationName(int itemId) {
		ItemDef def = EntityHandler.getItemDef(itemId);
		String runeName = def == null ? "Unknown" : def.getName();
		return runeName.replace("-rune", "").replace(" rune", "") + " Altar";
	}

	private String furnaceCategoryName(int itemId) {
		switch (itemId) {
			case 169:
			case 1955:
				return "Bars";
			case FURNACE_CATEGORY_JEWELRY:
				return "Jewelry";
			case 283:
				return "Rings";
			case 288:
				return "Necklaces";
			case 3292:
				return "Bangles";
			case 44:
				return "Holy symbols";
			case 1027:
				return "Unholy symbols";
			case 3173:
				return "Guthix symbols";
			case 190:
				return "Bolts";
			case 2004:
				return "Arrowheads";
			case 2043:
				return "Darts";
			case 1996:
				return "Throwing knives";
			case 3208:
				return "Shuriken";
			case 1041:
				return "Cannonballs";
			case 3431:
				return "Blank sigils";
			default:
				return EntityHandler.getItemDef(itemId).getName();
		}
	}

	private String rangersRedemptionCategoryName(int itemId) {
		switch (itemId) {
			case 188:
				return "Longbows";
			case 189:
				return "Shortbows";
			case 60:
				return "Crossbows";
			case 1076:
				return "Throwing Knives";
			case 1013:
				return "Darts";
			case 11:
				return "Arrows";
			case 2180:
				return "Bolts";
			case 3210:
				return "Shuriken";
			default:
				return EntityHandler.getItemDef(itemId).getName();
		}
	}

	private void drawPointRedemptionDetails(ProductionRecipeView selected, int selectedDetailRightX, int footerY) {
		if (!isMonsterSlayerRedemptionInterface()) {
			drawPointLine("Cost:", selected, false, selectedDetailRightX, footerY + 5,
				canAffordPointCost(selected) ? textColour : 0xFFAA55);
			drawPointLine("Earned:", selected, true, selectedDetailRightX, footerY + 20, textColour);
			return;
		}
		int pointColumnWidth = Math.max(pointLineWidth(selected, false), pointLineWidth(selected, true));
		int pointsX = selectedDetailRightX - pointColumnWidth;
		int labelRightX = pointsX - pointDigitPadding();
		drawPointLine("Cost:", selected, false, labelRightX, pointsX, footerY + 5,
			canAffordPointCost(selected) ? textColour : 0xFFAA55);
		drawPointLine("Earned:", selected, true, labelRightX, pointsX, footerY + 20, textColour);
	}
	private void drawPointLine(String label, ProductionRecipeView selected, boolean earned, int rightX, int y, int color) {
		if (!isMonsterSlayerRedemptionInterface()) {
			drawStringRightAligned(label + " " + (earned ? formatPointCount(productionResourceAmount) + " pts" : formatPointCount((long) selected.getInputAmount() * productionQuantity) + " pts"), rightX, y, 1, color);
			return;
		}
		int pointsX = rightX - pointLineWidth(selected, earned);
		drawPointLine(label, selected, earned, pointsX - pointDigitPadding(), pointsX, y, color);
	}
	private void drawPointLine(String label, ProductionRecipeView selected, boolean earned, int labelRightX, int pointsX, int y, int color) {
		drawStringRightAligned(label, labelRightX, y, 1, color);
		int x = pointsX;
		Sprite coin = slayerPointCoin();
		for (int i = 0; i < selected.getPointCostCount(); i++) {
			if (i > 0) {
				drawString("|", x, y, 1, color);
				x += mc.getSurface().stringWidth(1, "|") + pointDigitPadding();
			}
			int code = selected.getPointCostCode(i);
			long amount = earned ? pointBalance(code) : (long) selected.getPointCostAmount(i) * productionQuantity;
			if (coin != null) mc.getSurface().drawSpriteClipping(coin, x, y - POINT_COIN_HEIGHT, POINT_COIN_WIDTH, POINT_COIN_HEIGHT, pointCoinTint(code), 0, 0, false, 0, 1);
			if (mc.getMouseX() >= x && mc.getMouseX() <= x + POINT_COIN_WIDTH && mc.getMouseY() >= y - POINT_COIN_HEIGHT && mc.getMouseY() <= y) pointCoinHover = earned ? pointLabel(code) + " points: " + amount : "Costs " + amount + " " + pointLabel(code) + " points";
			x += POINT_COIN_WIDTH + pointDigitPadding();
			String value = Long.toString(amount);
			drawString(value, x, y, 1, color);
			x += mc.getSurface().stringWidth(1, value);
		}
	}
	private int pointLineWidth(ProductionRecipeView selected, boolean earned) {
		int width = 0;
		for (int i = 0; i < selected.getPointCostCount(); i++) {
			if (i > 0) width += mc.getSurface().stringWidth(1, "|") + pointDigitPadding();
			long amount = earned ? pointBalance(selected.getPointCostCode(i)) : (long) selected.getPointCostAmount(i) * productionQuantity;
			width += POINT_COIN_WIDTH + pointDigitPadding() + mc.getSurface().stringWidth(1, Long.toString(amount));
		}
		return width;
	}
	private int pointDigitPadding() { return mc.getSurface().stringWidth(1, "0"); }

	String pointBalancesText(ProductionRecipeView selected) { if (!isMonsterSlayerRedemptionInterface()) return formatPointCount(productionResourceAmount) + " pts"; StringBuilder b = new StringBuilder(); for (int i = 0; i < selected.getPointCostCount(); i++) { if (i > 0) b.append("; "); int code = selected.getPointCostCode(i); b.append(pointLabel(code)).append(": ").append(formatPointCount(pointBalance(code))); } return b.toString(); }
	String pointCostText(ProductionRecipeView selected) { if (!isMonsterSlayerRedemptionInterface()) return formatPointCount((long) selected.getInputAmount() * productionQuantity) + " pts"; StringBuilder b = new StringBuilder(); for (int i = 0; i < selected.getPointCostCount(); i++) { if (i > 0) b.append("; "); b.append(formatPointCount((long) selected.getPointCostAmount(i) * productionQuantity)).append(" ").append(pointLabel(selected.getPointCostCode(i))); } return b.toString(); }
	boolean canAffordPointCost(ProductionRecipeView selected) {
		if (!isMonsterSlayerRedemptionInterface()) return (long)selected.getInputAmount() * productionQuantity <= productionResourceAmount;
		for (int i = 0; i < selected.getPointCostCount(); i++)
			if (pointBalance(selected.getPointCostCode(i)) < (long)selected.getPointCostAmount(i) * productionQuantity) return false;
		for (int i = 0; i < selected.getIngredientCount(); i++)
			if (getOwnedIngredientCount(selected.getIngredientItemId(i), selected.getIngredientFallbackItemId(i))
				< (long)selected.getIngredientAmount(i) * productionQuantity) return false;
		return true;
	}
	private int pointBalance(int code) { for (int i = 0; i < productionPointCodes.length; i++) if (productionPointCodes[i] == code) return productionPointBalances[i]; return 0; }
	private String pointLabel(int code) { String[] labels = {"Fledgling", "Adept", "Veteran", "Elite", "Champion", "Hero"}; return code >= 0 && code < labels.length ? labels[code] : "Points"; }
	/** Shared material tint selected when the bundled grayscale coin sprite is drawn. */
	private int pointCoinTint(int code) { return code >= 0 && code < SLAYER_POINT_COIN_TINTS.length ? SLAYER_POINT_COIN_TINTS[code] : 0; }
	private Sprite slayerPointCoin() {
		if (slayerPointCoinLoadAttempted) return slayerPointCoin;
		slayerPointCoinLoadAttempted = true;
		try (InputStream in = DoSkillInterface.class.getClassLoader().getResourceAsStream("myworld-assets/ui/slayer/slayer-points-coin.png")) {
			BufferedImage image = in == null ? null : ImageIO.read(in);
			if (image == null) {
				System.err.println("Slayer point coin image is missing or unreadable; using the text fallback.");
				return null;
			}
			// The legacy and AWT nearest-neighbour scalers both omit the final
			// source interval. Scale explicitly with endpoint mapping instead, so
			// the final destination column/row is the authored right/bottom edge.
			int[] source = new int[image.getWidth() * image.getHeight()];
			image.getRGB(0, 0, image.getWidth(), image.getHeight(), source, 0, image.getWidth());
			int[] pixels = new int[POINT_COIN_WIDTH * POINT_COIN_HEIGHT];
			for (int targetY = 0; targetY < POINT_COIN_HEIGHT; targetY++) {
				int sourceY = targetY * (image.getHeight() - 1) / (POINT_COIN_HEIGHT - 1);
				for (int targetX = 0; targetX < POINT_COIN_WIDTH; targetX++) {
					int sourceX = targetX * (image.getWidth() - 1) / (POINT_COIN_WIDTH - 1);
					pixels[targetY * POINT_COIN_WIDTH + targetX] = source[sourceY * image.getWidth() + sourceX];
				}
			}
			slayerPointCoin = new Sprite(pixels, POINT_COIN_WIDTH, POINT_COIN_HEIGHT);
			return slayerPointCoin;
		} catch (IOException failure) {
			System.err.println("Unable to read the Slayer point coin image; using the text fallback: " + failure.getMessage());
			return null;
		}
	}
	private String stockText(ProductionRecipeView selected) { return selected.getStockAmount() >= 0 ? "  Stock: " + selected.getStockAmount() : ""; }
	private String pointShopHoverName(String name, int output) {
		if (output <= 1) return name;
		String[] words = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten"};
		String quantity = output < words.length ? words[output] : Integer.toString(output);
		String lower = name.toLowerCase();
		return quantity + " " + (lower.endsWith("s") ? lower : lower + "s");
	}

	private String formatPointCount(long value) {
		return Long.toString(Math.max(0, value));
	}

	private String ingredientCountLabel(long value) {
		if (value >= 1_000_000_000L) return value / 1_000_000_000L + "b";
		if (value >= 1_000_000L) return value / 1_000_000L + "m";
		if (value >= 1_000L) return value / 1_000L + "k";
		return Long.toString(value);
	}

	private String metalName(ItemDef def) {
		String name = def.getName();
		String lower = name.toLowerCase();
		if (lower.endsWith(" bar")) {
			name = name.substring(0, name.length() - 4);
		}
		if (name.length() < 1) {
			return name;
		}
		return name.substring(0, 1).toUpperCase() + name.substring(1);
	}

	private String outputUnitName(ItemDef def, int amount) {
		String name = def.getName().toLowerCase();
		if (name.endsWith(" bar")) {
			return amount == 1 ? "bar" : "bars";
		}
		return amount == 1 ? "item" : "items";
	}

	private String drawProductionIngredientCosts(ProductionRecipeView selected, int startX, int startY) {
		int count = selected.getIngredientCount();
		int stepX = Math.min(58, Math.max(42, (x + width - 110 - startX) / Math.max(1, count)));
		String hoverText = "";
		for (int i = 0; i < count; i++) {
			int itemId = selected.getIngredientItemId(i);
			int fallbackItemId = selected.getIngredientFallbackItemId(i);
			long required = (long)selected.getIngredientAmount(i) * (isPointRedemptionInterface() ? productionQuantity : 1);
			int owned = getOwnedIngredientCount(itemId, fallbackItemId);
			int displayItemId = getDisplayIngredientItemId(itemId, fallbackItemId, required);
			ItemDef ingredientDef = EntityHandler.getItemDef(displayItemId);
			int iconX = startX + (i * stepX);
			int iconY = startY;
			mc.getSurface().drawSpriteClipping(mc.spriteSelect(ingredientDef),
				iconX, iconY, 32, 24, ingredientDef.getPictureMask(), 0,
				ingredientDef.getBlueMask(), false, 0, 1);
			String amountText = isPointRedemptionInterface()
				? ingredientCountLabel(owned) + "/" + ingredientCountLabel(required) : owned + "/" + required;
			int amountColour = owned >= required ? 0x00FF00 : 0xFFAA55;
			drawString(amountText,
				iconX + 16 - (mc.getSurface().stringWidth(1, amountText) / 2),
				iconY + 36, 1, amountColour);
			boolean hovered = mc.getMouseX() >= iconX && mc.getMouseX() <= iconX + 32
				&& mc.getMouseY() >= iconY && mc.getMouseY() <= iconY + 38;
			if (hovered) {
				hoverText = ingredientTooltip(itemId, fallbackItemId, owned, required);
			}
		}
		return hoverText;
	}

	String ingredientTooltip(int itemId, int fallbackItemId, int owned, long required) {
		String text = EntityHandler.getItemDef(itemId).getName();
		if (isValidItemId(fallbackItemId)) {
			text += " or " + EntityHandler.getItemDef(fallbackItemId).getName();
		}
		return text + " - " + owned + "/" + required;
	}

	int getDisplayIngredientItemId(int itemId, int fallbackItemId, long required) {
		if (isValidItemId(fallbackItemId)
			&& mc.getInventoryCount(itemId, false) < required
			&& mc.getInventoryCount(fallbackItemId, false) >= required) {
			return fallbackItemId;
		}
		return itemId;
	}

	int getOwnedIngredientCount(int itemId, int fallbackItemId) {
		int owned = mc.getInventoryCount(itemId, false);
		if (isValidItemId(fallbackItemId)) {
			owned = Math.max(owned, mc.getInventoryCount(fallbackItemId, false));
		}
		return owned;
	}

	boolean isValidItemId(int itemId) {
		return itemId >= 0 && itemId < EntityHandler.itemCount();
	}

	private void drawQuantityButton(int x, int y, int width, int height, String text, final int delta) {
		this.drawButton(x, y, width, height, text, 2, false, new ButtonHandler() {
			@Override
			void handle() {
				productionQuantity += delta;
				if (productionQuantity < 1) {
					productionQuantity = 1;
				} else if (productionQuantity > 1000000) {
					productionQuantity = 1000000;
				}
			}
		});
	}

	void sendProductionStart(int quantity) {
		ProductionRecipeView selected = getSelectedRecipe();
		if (selected == null) {
			return;
		}
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(19);
		mc.packetHandler.getClientStream().bufferBits.putInt(selected.getItemId());
		mc.packetHandler.getClientStream().bufferBits.putInt(quantity);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendCancelProductionBatch() {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(6);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendProductionTab(int tab) {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(30);
		mc.packetHandler.getClientStream().bufferBits.putByte(tab);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendProductionClose() {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(20);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendProductionRememberPreference() {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(24);
		mc.packetHandler.getClientStream().bufferBits.putByte(productionRememberEnabled ? 1 : 0);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendProductionKeepOpenPreference() {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(27);
		mc.packetHandler.getClientStream().bufferBits.putByte(productionKeepOpenEnabled ? 1 : 0);
		mc.packetHandler.getClientStream().finishPacket();
	}

	void sendProductionBack() {
		mc.packetHandler.getClientStream().newPacket(199);
		mc.packetHandler.getClientStream().bufferBits.putByte(25);
		mc.packetHandler.getClientStream().finishPacket();
	}

	ProductionRecipeView getSelectedRecipe() {
		if (selectedRecipeIndex < 0 || selectedRecipeIndex >= productionRecipes.size()) {
			return null;
		}
		return productionRecipes.get(selectedRecipeIndex);
	}

	public void openProductionInterface(int interfaceId, String title, int inputItemId, int resourceAmount, int selectedRecipeId, int quantity,
		int[] itemIds, int[] requiredLevels, int[] inputAmounts, int[] outputAmounts, int[] flags,
		int[][] ingredientItemIds, int[][] ingredientFallbackItemIds, int[][] ingredientAmounts, int uiFlags,
		int[] pointCodes, int[] pointBalances, int[][] pointCostCodes, int[][] pointCostAmounts, int[] stockAmounts, String[] shopTabs, int selectedShopTab) {
		boolean recipes = interfaceId >= PRODUCTION_SMITHING && interfaceId <= PRODUCTION_SMELTING;
		boolean teleportPicker = interfaceId == PRODUCTION_TELEPORT_DESTINATION;
		boolean shopPreview = mc.usesCraftingInterfacePreview() && shopTabs.length > 0
			&& (interfaceId == PRODUCTION_RANGERS_REDEMPTION || interfaceId == PRODUCTION_MONSTER_SLAYER_REDEMPTION);
		boolean sameTab = shopPreview && pointShopWindow != null && productionInterfaceId == interfaceId
			&& pointShopWindow.currentTab() == selectedShopTab;
		ProductionRecipeView previous = getSelectedRecipe();
		if (sameTab) {
			if (previous != null) selectedRecipeId = previous.getItemId();
			quantity = productionQuantity;
		}
		this.title = title;
		this.productionInterfaceId = interfaceId;
		this.inputItemId = inputItemId;
		this.productionResourceAmount = Math.max(0, resourceAmount);
		this.productionQuantity = Math.max(1, quantity);
		this.productionRecipes.clear();
		this.productionMode = true;
		this.rightClickMenu = false;
		this.itemSelected = -1;
		this.selectedRecipeIndex = -1;
		this.productionRememberSupported = (uiFlags & PRODUCTION_UI_REMEMBER_SUPPORTED) != 0;
		this.productionRememberEnabled = (uiFlags & PRODUCTION_UI_REMEMBER_ENABLED) != 0;
		this.productionCanGoBack = (uiFlags & PRODUCTION_UI_CAN_GO_BACK) != 0;
		this.productionKeepOpenSupported = (uiFlags & PRODUCTION_UI_KEEP_OPEN_SUPPORTED) != 0;
		this.productionKeepOpenEnabled = (uiFlags & PRODUCTION_UI_KEEP_OPEN_ENABLED) != 0;
		this.productionPointCodes = pointCodes == null ? new int[0] : pointCodes.clone();
		this.productionPointBalances = pointBalances == null ? new int[0] : pointBalances.clone();
		for (int i = 0; i < itemIds.length; i++) {
			ProductionRecipeView recipe = new ProductionRecipeView(itemIds[i], requiredLevels[i], inputAmounts[i],
				outputAmounts[i], flags[i], ingredientItemIds[i], ingredientFallbackItemIds[i], ingredientAmounts[i],
				pointCostCodes[i], pointCostAmounts[i], stockAmounts[i]);
			this.productionRecipes.add(recipe);
			if (itemIds[i] == selectedRecipeId) {
				this.selectedRecipeIndex = i;
			}
		}
		if (this.selectedRecipeIndex < 0 && !this.productionRecipes.isEmpty()) {
			this.selectedRecipeIndex = 0;
		}
		if (shopPreview) {
			if (pointShopWindow == null || !java.util.Arrays.equals(pointShopWindow.tabs(), shopTabs)) {
				pointShopWindow = new PointShopWindow(mc, this);
			}
			pointShopWindow.update(shopTabs, selectedShopTab);
		} else {
			pointShopWindow = null;
		}
		boolean directCatalog = interfaceId == PRODUCTION_CRAFTING && inputItemId == -1 && shopTabs.length == 0;
		craftingWindow = mc.usesCraftingInterfacePreview() && (recipes || teleportPicker)
			? new CraftingWindow(mc, this, recipes ? shopTabs : new String[0], selectedShopTab, teleportPicker, directCatalog)
			: null;
		setVisible(true);
	}

	public void startCraftingProgress(int itemId, int total) {
		if (!mc.usesCraftingInterfacePreview() || total <= 0) return;
		craftingProgressItem = itemId;
		craftingProgressTotal = total;
		craftingProgressDone = 0;
		craftingStepDurationMillis = 0;
		if (craftingWindow != null && !productionKeepOpenEnabled) closeProductionInterface();
	}

	public void timeCraftingProgressStep(int durationMillis) {
		if (hasCraftingProgress() && durationMillis > 0) {
			craftingStepStartedNanos = System.nanoTime();
			craftingStepDurationMillis = durationMillis;
		}
	}

	public void updateCraftingProgress(int completed) {
		if (completed <= craftingProgressDone) return;
		craftingProgressDone = Math.min(craftingProgressTotal, completed);
		craftingStepDurationMillis = 0;
	}

	public void clearCraftingProgress() {
		craftingProgressItem = -1;
		craftingProgressDone = 0;
		craftingProgressTotal = 0;
		craftingStepDurationMillis = 0;
	}

	public boolean hasCraftingProgress() {
		return craftingProgressItem >= 0;
	}

	String craftingProgressName() {
		return CraftingRecipeTabs.itemName(craftingProgressItem);
	}

	boolean hasInWindowCraftingProgress() {
		return visible && craftingWindow != null && productionKeepOpenEnabled;
	}

	public boolean hasOverheadCraftingProgress(boolean craftingWindowCovered) {
		return craftingWindowCovered || !hasInWindowCraftingProgress();
	}

	boolean hasCraftingMaterials(ProductionRecipeView recipe) {
		if (!recipe.isMaterialsMet()) return false;
		if (inputItemId == CraftingRecipeTabs.GOLD_BAR || productionInterfaceId == PRODUCTION_CRAFTING && inputItemId == -1
			|| craftingWindow != null && craftingWindow.isFurnace()) {
			for (int i = 0; i < recipe.getIngredientCount(); i++) {
				if (getOwnedIngredientCount(recipe.getIngredientItemId(i), recipe.getIngredientFallbackItemId(i))
						< recipe.getIngredientAmount(i)) return false;
			}
			return true;
		}
		if (productionInterfaceId != PRODUCTION_SMITHING || inputItemId != -1 || !recipe.hasIngredientDetails()) return true;
		return mc.getInventoryCount(recipe.getIngredientItemId(0), false) >= recipe.getIngredientAmount(0);
	}

	public void drawCraftingProgress(int x, int y, int width, int height, int font) {
		if (!hasCraftingProgress()) return;
		mc.getSurface().drawBoxAlpha(x, y, width, height, 0x111923, 225);
		int usableWidth = width - 2;
		int finishedWidth = usableWidth * craftingProgressDone / craftingProgressTotal;
		mc.getSurface().drawBoxAlpha(x + 1, y + 1, finishedWidth, height - 2, 0x366B61, 225);
		if (craftingStepDurationMillis > 0 && craftingProgressDone < craftingProgressTotal) {
			double elapsedMillis = (System.nanoTime() - craftingStepStartedNanos) / 1_000_000.0;
			double step = Math.max(0, Math.min(0.98, elapsedMillis / craftingStepDurationMillis));
			int stepWidth = usableWidth * (craftingProgressDone + 1) / craftingProgressTotal - finishedWidth;
			mc.getSurface().drawBoxAlpha(x + 1 + finishedWidth, y + 1, (int) (stepWidth * step), height - 2, 0x438D82, 225);
		}
		mc.getSurface().drawBoxBorder(x, width, y, height, 0x728D99);
		String count = craftingProgressDone + " / " + craftingProgressTotal;
		drawString(count, x + (width - mc.getSurface().stringWidth(font, count)) / 2,
			y + (height + mc.getSurface().fontHeight(font)) / 2 - 2, font, 0xFFFFFF);
	}

	public boolean isPointShopPreviewVisible() {
		return visible && pointShopWindow != null;
	}

	public boolean scrollCraftingWindow(int amount) {
		if (!visible) return false;
		if (pointShopWindow != null) pointShopWindow.scroll(amount);
		else if (craftingWindow != null) craftingWindow.scroll(amount);
		else return false;
		return true;
	}

	public void closeProductionInterface() {
		this.productionMode = false;
		this.craftingWindow = null;
		this.pointShopWindow = null;
		this.productionRecipes.clear();
		this.selectedRecipeIndex = -1;
		this.productionQuantity = 1;
		this.inputItemId = -1;
		this.productionResourceAmount = 0;
		this.productionInterfaceId = -1;
		this.productionRememberSupported = false;
		this.productionRememberEnabled = false;
		this.productionKeepOpenSupported = false;
		this.productionKeepOpenEnabled = false;
		this.productionCanGoBack = false;
		this.productionPointCodes = new int[0];
		this.productionPointBalances = new int[0];
		setVisible(false);
	}

	public void drawString(String str, int x, int y, int font, int color) {
		mc.getSurface().drawString(str, x, y, color, font);
	}

	public void drawStringRightAligned(String str, int rightX, int y, int font, int color) {
		mc.getSurface().drawString(str, rightX - mc.getSurface().stringWidth(font, str), y, color, font);
	}

	public void drawStringCentered(String str, int x, int y, int font, int color) {
		int stringWid = mc.getSurface().stringWidth(font, str);
		mc.getSurface().drawString(str, x + (width / 2) - (stringWid / 2) - 2, y, color, font);
	}

	public int drawStringWrapped(String text, int x, int y, int font, int color) {
		int strWidth = mc.getSurface().stringWidth(font, text);
		if (text.length() >= 15) {
			String text1 = text.substring(0, 15);
			text1 = text.substring(0, text1.lastIndexOf(" "));
			int strWidth1 = mc.getSurface().stringWidth(font, text1);
			drawString(text1, x + 24 - (strWidth1 / 2), y, font, color);

			String text2 = text.substring(text1.lastIndexOf(" ") + 1);
			text2 = text2.substring(text2.indexOf(" ") + 1);
			int strWidth2 = mc.getSurface().stringWidth(font, text2);
			drawString(text2, x + 24 - (strWidth2 / 2), y + 15, font, color);
			return text1.length() >= text2.length() ? strWidth1 : strWidth2;
		} else {
			drawString(text, x + 24 - (strWidth / 2), y, font, color);
			return strWidth;
		}
	}

	private void drawButton(int x, int y, int width, int height, String text, int font, boolean checked, ButtonHandler handler) {
		int bgBtnColour = 0x333333; // grey
		if (checked) {
			bgBtnColour = 16711680; // red
		}
		if (mc.getMouseX() >= x && mc.getMouseY() >= y && mc.getMouseX() <= x + width && mc.getMouseY() <= y + height) {
			if (!checked)
				bgBtnColour = 16711680; // blue
			if (mc.getMouseClick() == 1) {
				handler.handle();
				mc.setMouseClick(0);
			}
		}
		mc.getSurface().drawBoxAlpha(x, y, width, height, bgBtnColour, 192);
		mc.getSurface().drawBoxBorder(x, width, y, height, 0x242424);
		mc.getSurface().drawString(text, x + (width / 2) - (mc.getSurface().stringWidth(font, text) / 2) - 1, y + height / 2 + 5, textColour, font);
	}

	public void populateSkillItems() {
		doSkillItems.clear();
		skillToDo = mc.getSkillToDo();
		if (skillToDo.equals("Leather")) {
			title = "Choose a leather item to craft";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(16, "1", ""));
			doSkillItems.add(new DoSkillItem(17, "7", ""));
			doSkillItems.add(new DoSkillItem(15, "14", ""));
		} else if (skillToDo.equals("Clay")) {
			title = "Choose a clay item to craft";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(135, "1", ""));
			doSkillItems.add(new DoSkillItem(251, "4", ""));
			doSkillItems.add(new DoSkillItem(341, "7", ""));
		} else if (skillToDo.equals("Spin")) {
			title = "Choose an item to spin";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(207, "1", "Wool"));
			doSkillItems.add(new DoSkillItem(676, "10", "Flax"));
		} else if (skillToDo.equals("Glass")) {
			title = "Choose a glass item to blow";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(623, "1", ""));
			doSkillItems.add(new DoSkillItem(620, "3", ""));
			doSkillItems.add(new DoSkillItem(1018, "10", ""));
			doSkillItems.add(new DoSkillItem(465, "33", ""));
			doSkillItems.add(new DoSkillItem(611, "46", ""));
		} else if (skillToDo.equals("Silver")) {
			title = "Choose a jewellry piece to craft";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(44, "16", ""));
			doSkillItems.add(new DoSkillItem(1027, "17", ""));
		} else if (skillToDo.equals("Gold")) {
			title = "Choose a jewellry piece to craft";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(283, "5", ""));
			doSkillItems.add(new DoSkillItem(288, "6", ""));
			doSkillItems.add(new DoSkillItem(3292, "13", ""));
			doSkillItems.add(new DoSkillItem(284, "8", ""));
			doSkillItems.add(new DoSkillItem(289, "10", ""));
			doSkillItems.add(new DoSkillItem(3282, "13", ""));
			doSkillItems.add(new DoSkillItem(285, "18", ""));
			doSkillItems.add(new DoSkillItem(290, "24", ""));
			doSkillItems.add(new DoSkillItem(3283, "30", ""));
			doSkillItems.add(new DoSkillItem(286, "30", ""));
			doSkillItems.add(new DoSkillItem(291, "40", ""));
			doSkillItems.add(new DoSkillItem(287, "42", ""));
			doSkillItems.add(new DoSkillItem(3284, "50", ""));
			doSkillItems.add(new DoSkillItem(543, "55", ""));
			doSkillItems.add(new DoSkillItem(292, "56", ""));
			doSkillItems.add(new DoSkillItem(3285, "70", ""));
			doSkillItems.add(new DoSkillItem(544, "72", ""));
			doSkillItems.add(new DoSkillItem(3286, "80", ""));
		} else if (skillToDo.equals("Cut opal")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(891, "1", ""));
		} else if (skillToDo.equals("Cut jade")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(890, "13", ""));
		} else if (skillToDo.equals("Cut topaz")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(889, "16", ""));
		} else if (skillToDo.equals("Cut sapphire")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(160, "20", ""));
		} else if (skillToDo.equals("Cut emerald")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(159, "27", ""));
		} else if (skillToDo.equals("Cut ruby")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(158, "34", ""));
		} else if (skillToDo.equals("Cut diamond")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(157, "43", ""));
		} else if (skillToDo.equals("Cut dragonstone")) {
			title = "Choose an amount to cut";
			skillDoing = "Crafting";
			doSkillItems.add(new DoSkillItem(542, "55", ""));
		} else if (skillToDo.equals("Smelt")) {
			title = "Choose a bar type to smelt";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(169, "1", "1 Tin ore & 1 copper ore"));
			doSkillItems.add(new DoSkillItem(170, "15", "1 Iron ore"));
			doSkillItems.add(new DoSkillItem(384, "20", "1 Silver nugget"));
			doSkillItems.add(new DoSkillItem(171, "30", "2 Coal & 1 iron ore"));
			doSkillItems.add(new DoSkillItem(172, "40", "1 Gold nugget"));
			doSkillItems.add(new DoSkillItem(173, "50", "4 Coal & 1 mithril ore"));
			doSkillItems.add(new DoSkillItem(174, "70", "6 Coal & 1 adamantite ore"));
			doSkillItems.add(new DoSkillItem(408, "85", "8 Coal & 1 runite ore"));
		} else if (skillToDo.equals("Bronze")) {
			title = "Choose a bronze item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(62, "1", "1 Bar"));
			doSkillItems.add(new DoSkillItem(87, "1", "1 Bar"));
			doSkillItems.add(new DoSkillItem(94, "1", "1 Bar"));
			doSkillItems.add(new DoSkillItem(104, "3", "1 Bar"));
			doSkillItems.add(new DoSkillItem(66, "4", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1062, "4", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(979, "4", "1 Bar"));
			doSkillItems.add(new DoSkillItem(82, "5", "2 Bars"));
			doSkillItems.add(new DoSkillItem(669, "5", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(70, "6", "2 Bars"));
			doSkillItems.add(new DoSkillItem(108, "7", "2 Bars"));
			doSkillItems.add(new DoSkillItem(124, "8", "2 Bars"));
			doSkillItems.add(new DoSkillItem(205, "10", "3 Bars"));
			doSkillItems.add(new DoSkillItem(113, "11", "3 Bars"));
			doSkillItems.add(new DoSkillItem(128, "12", "3 Bars"));
			doSkillItems.add(new DoSkillItem(76, "14", "3 Bars"));
			doSkillItems.add(new DoSkillItem(206, "16", "3 Bars"));
			doSkillItems.add(new DoSkillItem(117, "18", "5 Bars"));
		} else if (skillToDo.equals("Iron")) {
			title = "Choose an iron item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(28, "15", "1 Bar"));
			doSkillItems.add(new DoSkillItem(12, "16", "1 Bar"));
			doSkillItems.add(new DoSkillItem(0, "17", "1 Bar"));
			doSkillItems.add(new DoSkillItem(5, "18", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1, "19", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1063, "19", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(83, "20", "2 Bars"));
			doSkillItems.add(new DoSkillItem(670, "20", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(71, "21", "2 Bars"));
			doSkillItems.add(new DoSkillItem(6, "22", "2 Bars"));
			doSkillItems.add(new DoSkillItem(3, "23", "2 Bars"));
			doSkillItems.add(new DoSkillItem(89, "25", "3 Bars"));
			doSkillItems.add(new DoSkillItem(7, "26", "3 Bars"));
			doSkillItems.add(new DoSkillItem(2, "27", "3 Bars"));
			doSkillItems.add(new DoSkillItem(77, "29", "3 Bars"));
			doSkillItems.add(new DoSkillItem(9, "31", "3 Bars"));
			doSkillItems.add(new DoSkillItem(8, "33", "5 Bars"));
		} else if (skillToDo.equals("Steel")) {
			title = "Choose a steel item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(63, "30", "1 Bar"));
			doSkillItems.add(new DoSkillItem(88, "31", "1 Bar"));
			doSkillItems.add(new DoSkillItem(95, "32", "1 Bar"));
			doSkillItems.add(new DoSkillItem(105, "33", "1 Bar"));
			doSkillItems.add(new DoSkillItem(67, "34", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1064, "34", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(84, "35", "2 Bars"));
			doSkillItems.add(new DoSkillItem(671, "35", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(1041, "35", "1 Bar makes 2"));
			doSkillItems.add(new DoSkillItem(72, "36", "2 Bars"));
			doSkillItems.add(new DoSkillItem(109, "37", "2 Bars"));
			doSkillItems.add(new DoSkillItem(125, "38", "2 Bars"));
			doSkillItems.add(new DoSkillItem(90, "40", "3 Bars"));
			doSkillItems.add(new DoSkillItem(114, "41", "3 Bars"));
			doSkillItems.add(new DoSkillItem(129, "42", "3 Bars"));
			doSkillItems.add(new DoSkillItem(78, "44", "3 Bars"));
			doSkillItems.add(new DoSkillItem(121, "46", "3 Bars"));
			doSkillItems.add(new DoSkillItem(118, "48", "5 Bars"));
		} else if (skillToDo.equals("Mithril")) {
			title = "Choose a mithril item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(64, "50", "1 Bar"));
			doSkillItems.add(new DoSkillItem(203, "51", "1 Bar"));
			doSkillItems.add(new DoSkillItem(96, "52", "1 Bar"));
			doSkillItems.add(new DoSkillItem(106, "53", "1 Bar"));
			doSkillItems.add(new DoSkillItem(68, "54", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1065, "54", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(85, "55", "2 Bars"));
			doSkillItems.add(new DoSkillItem(672, "55", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(73, "56", "2 Bars"));
			doSkillItems.add(new DoSkillItem(110, "57", "2 Bars"));
			doSkillItems.add(new DoSkillItem(126, "58", "2 Bars"));
			doSkillItems.add(new DoSkillItem(91, "60", "3 Bars"));
			doSkillItems.add(new DoSkillItem(115, "61", "3 Bars"));
			doSkillItems.add(new DoSkillItem(130, "62", "3 Bars"));
			doSkillItems.add(new DoSkillItem(79, "64", "3 Bars"));
			doSkillItems.add(new DoSkillItem(122, "66", "3 Bars"));
			doSkillItems.add(new DoSkillItem(119, "68", "5 Bars"));
		} else if (skillToDo.equals("Adamant")) {
			title = "Choose an adamant item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(65, "70", "1 Bar"));
			doSkillItems.add(new DoSkillItem(204, "71", "1 Bar"));
			doSkillItems.add(new DoSkillItem(97, "72", "1 Bar"));
			doSkillItems.add(new DoSkillItem(107, "73", "1 Bar"));
			doSkillItems.add(new DoSkillItem(69, "74", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1066, "74", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(86, "75", "2 Bars"));
			doSkillItems.add(new DoSkillItem(673, "75", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(71, "76", "2 Bars"));
			doSkillItems.add(new DoSkillItem(111, "77", "2 Bars"));
			doSkillItems.add(new DoSkillItem(127, "78", "2 Bars"));
			doSkillItems.add(new DoSkillItem(92, "80", "3 Bars"));
			doSkillItems.add(new DoSkillItem(116, "81", "3 Bars"));
			doSkillItems.add(new DoSkillItem(131, "82", "3 Bars"));
			doSkillItems.add(new DoSkillItem(80, "84", "3 Bars"));
			doSkillItems.add(new DoSkillItem(123, "86", "3 Bars"));
			doSkillItems.add(new DoSkillItem(120, "88", "5 Bars"));
		} else if (skillToDo.equals("Rune")) {
			title = "Choose a rune item to smith";
			skillDoing = "Smithing";
			doSkillItems.add(new DoSkillItem(396, "85", "1 Bar"));
			doSkillItems.add(new DoSkillItem(405, "86", "1 Bar"));
			doSkillItems.add(new DoSkillItem(98, "87", "1 Bar"));
			doSkillItems.add(new DoSkillItem(399, "88", "1 Bar"));
			doSkillItems.add(new DoSkillItem(397, "89", "1 Bar"));
			doSkillItems.add(new DoSkillItem(1067, "89", "1 Bar makes 7"));
			doSkillItems.add(new DoSkillItem(398, "90", "2 Bars"));
			doSkillItems.add(new DoSkillItem(674, "90", "1 Bar makes 10"));
			doSkillItems.add(new DoSkillItem(75, "91", "2 Bars"));
			doSkillItems.add(new DoSkillItem(112, "92", "2 Bars"));
			doSkillItems.add(new DoSkillItem(403, "93", "2 Bars"));
			doSkillItems.add(new DoSkillItem(93, "95", "3 Bars"));
			doSkillItems.add(new DoSkillItem(400, "96", "3 Bars"));
			doSkillItems.add(new DoSkillItem(404, "97", "3 Bars"));
			doSkillItems.add(new DoSkillItem(81, "99", "3 Bars"));
			doSkillItems.add(new DoSkillItem(402, "99", "3 Bars"));
			doSkillItems.add(new DoSkillItem(401, "99", "5 Bars"));
		} else if (skillToDo.equals("Fletch normal")) {
			title = "Choose an item to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(280, "1", ""));
			doSkillItems.add(new DoSkillItem(277, "5", ""));
			doSkillItems.add(new DoSkillItem(188, "8", ""));
		} else if (skillToDo.equals("Fletch oak")) {
			title = "Choose a bow to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(659, "19", ""));
			doSkillItems.add(new DoSkillItem(658, "22", ""));
		} else if (skillToDo.equals("Fletch willow")) {
			title = "Choose a bow to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(661, "26", ""));
			doSkillItems.add(new DoSkillItem(660, "29", ""));
		} else if (skillToDo.equals("Fletch maple")) {
			title = "Choose a bow to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(663, "40", ""));
			doSkillItems.add(new DoSkillItem(662, "43", ""));
		} else if (skillToDo.equals("Fletch yew")) {
			title = "Choose a bow to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(665, "47", ""));
			doSkillItems.add(new DoSkillItem(664, "50", ""));
		} else if (skillToDo.equals("Fletch magic")) {
			title = "Choose a bow to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(667, "61", ""));
			doSkillItems.add(new DoSkillItem(666, "64", ""));
		} else if (skillToDo.equals("String normal short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(189, "5", ""));
		} else if (skillToDo.equals("String normal long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(188, "8", ""));
		} else if (skillToDo.equals("String oak short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(649, "19", ""));
		} else if (skillToDo.equals("String oak long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(648, "22", ""));
		} else if (skillToDo.equals("String willow short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(651, "26", ""));
		} else if (skillToDo.equals("String willow long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(650, "29", ""));
		} else if (skillToDo.equals("String maple short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(653, "40", ""));
		} else if (skillToDo.equals("String maple long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(652, "43", ""));
		} else if (skillToDo.equals("String yew short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(655, "47", ""));
		} else if (skillToDo.equals("String yew long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(654, "50", ""));
		} else if (skillToDo.equals("String magic short")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(657, "61", ""));
		} else if (skillToDo.equals("String magic long")) {
			title = "Choose an amount to string";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(656, "64", ""));
		} else if (skillToDo.equals("Fletch headless arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(637, "1", ""));
		} else if (skillToDo.equals("Fletch bronze arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(11, "1", ""));
		} else if (skillToDo.equals("Fletch iron arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(638, "15", ""));
		} else if (skillToDo.equals("Fletch steel arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(640, "30", ""));
		} else if (skillToDo.equals("Fletch mithril arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(642, "45", ""));
		} else if (skillToDo.equals("Fletch adamant arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(644, "60", ""));
		} else if (skillToDo.equals("Fletch rune arrows")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(646, "75", ""));
		} else if (skillToDo.equals("Fletch bronze darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1013, "1", ""));
		} else if (skillToDo.equals("Fletch iron darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1015, "22", ""));
		} else if (skillToDo.equals("Fletch steel darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1024, "37", ""));
		} else if (skillToDo.equals("Fletch mithril darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1068, "52", ""));
		} else if (skillToDo.equals("Fletch adamant darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1069, "67", ""));
		} else if (skillToDo.equals("Fletch rune darts")) {
			title = "Choose an amount to fletch";
			skillDoing = "Fletching";
			doSkillItems.add(new DoSkillItem(1070, "82", ""));
		} else if (skillToDo.equals("Mix guam")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(454, "1", ""));
		} else if (skillToDo.equals("Mix marrentill")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(455, "1", ""));
		} else if (skillToDo.equals("Mix tarromin")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(456, "1", ""));
		} else if (skillToDo.equals("Mix harralander")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(457, "1", ""));
		} else if (skillToDo.equals("Mix ranarr")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(458, "1", ""));
		} else if (skillToDo.equals("Mix irit")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(459, "1", ""));
		} else if (skillToDo.equals("Mix avantoe")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(460, "46", ""));
		} else if (skillToDo.equals("Mix kwuarm")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(461, "1", ""));
		} else if (skillToDo.equals("Mix cadantine")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(462, "1", ""));
		} else if (skillToDo.equals("Mix dwarfweed")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(463, "1", ""));
		} else if (skillToDo.equals("Mix attack")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(474, "3", ""));
		} else if (skillToDo.equals("Mix cure poison")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(566, "5", ""));
		} else if (skillToDo.equals("Mix strength")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(222, "12", ""));
		} else if (skillToDo.equals("Mix stat restore")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(477, "22", ""));
		} else if (skillToDo.equals("Mix defense")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(480, "30", ""));
		} else if (skillToDo.equals("Mix prayer")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(483, "38", ""));
		} else if (skillToDo.equals("Mix super attack")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(486, "45", ""));
		} else if (skillToDo.equals("Mix weak antidote")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(3402, "8", ""));
		} else if (skillToDo.equals("Mix strong antidote")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(3405, "38", ""));
		} else if (skillToDo.equals("Mix poison antidote") || skillToDo.equals("Mix antidote")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(1474, "22", ""));
		} else if (skillToDo.equals("Mix fishing")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(489, "50", ""));
		} else if (skillToDo.equals("Mix super strength")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(492, "55", ""));
		} else if (skillToDo.equals("Mix weapon poison")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(572, "60", ""));
		} else if (skillToDo.equals("Mix super defense")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(495, "66", ""));
		} else if (skillToDo.equals("Mix ranging")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(498, "72", ""));
		} else if (skillToDo.equals("Mix zamorak")) {
			title = "Choose an amount to mix";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(963, "78", ""));
		} else if (skillToDo.equals("Grind horn")) {
			title = "Choose an amount to grind";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(473, "1", ""));
		} else if (skillToDo.equals("Grind scale")) {
			title = "Choose an amount to grind";
			skillDoing = "Herblaw";
			doSkillItems.add(new DoSkillItem(472, "1", ""));
			} else if (skillToDo.equals("Wine")) {
				title = "Choose an amount to create";
				skillDoing = "Cooking";
				doSkillItems.add(new DoSkillItem(142, "35", ""));
			}
	}

	public boolean isVisible() {
		return visible;
	}

	public void setVisible(boolean visible) {
		this.visible = visible;
	}
}

class DoSkillItem {

	private int itemID;
	private String levelReq, skillDetail;

	public DoSkillItem(int itemID, String levelReq, String skillDetail) {
		this.itemID = itemID;
		this.levelReq = levelReq;
		this.skillDetail = skillDetail;
	}

	public int getItemID() {
		return itemID;
	}

	public void setItemID(int itemID) {
		this.itemID = itemID;
	}

	public String getLevelReq() {
		return levelReq;
	}

	public void setLevelReq(String levelReq) {
		this.levelReq = levelReq;
	}

	public String getSkillDetail() {
		return skillDetail;
	}

	public void setSkillDetail(String skillDetail) {
		this.skillDetail = skillDetail;
	}
}

class ProductionRecipeView {
	private final int itemId;
	private final int requiredLevel;
	private final int inputAmount;
	private final int outputAmount;
	private final int flags;
	private final int[] ingredientItemIds;
	private final int[] ingredientFallbackItemIds;
	private final int[] ingredientAmounts;
	private final int[] pointCostCodes;
	private final int[] pointCostAmounts;
	private final int stockAmount;

	ProductionRecipeView(int itemId, int requiredLevel, int inputAmount, int outputAmount, int flags,
		int[] ingredientItemIds, int[] ingredientFallbackItemIds, int[] ingredientAmounts,
		int[] pointCostCodes, int[] pointCostAmounts, int stockAmount) {
		this.itemId = itemId;
		this.requiredLevel = requiredLevel;
		this.inputAmount = inputAmount;
		this.outputAmount = outputAmount;
		this.flags = flags;
		this.ingredientItemIds = ingredientItemIds == null ? new int[0] : ingredientItemIds;
		this.ingredientFallbackItemIds = ingredientFallbackItemIds == null ? new int[0] : ingredientFallbackItemIds;
		this.ingredientAmounts = ingredientAmounts == null ? new int[0] : ingredientAmounts;
		this.pointCostCodes = pointCostCodes == null ? new int[0] : pointCostCodes;
		this.pointCostAmounts = pointCostAmounts == null ? new int[0] : pointCostAmounts;
		this.stockAmount = stockAmount;
	}

	public int getItemId() {
		return itemId;
	}

	public int getRequiredLevel() {
		return requiredLevel;
	}

	public int getInputAmount() {
		return inputAmount;
	}

	public int getOutputAmount() {
		return outputAmount;
	}

	public int getPointCostCount() { return pointCostCodes.length; }
	public int getPointCostCode(int index) { return pointCostCodes[index]; }
	public int getPointCostAmount(int index) { return pointCostAmounts[index]; }
	public int getStockAmount() { return stockAmount; }

	public boolean hasIngredientDetails() {
		return ingredientItemIds.length > 0;
	}

	public int getIngredientCount() {
		return ingredientItemIds.length;
	}

	public int getIngredientItemId(int index) {
		return ingredientItemIds[index];
	}

	public int getIngredientFallbackItemId(int index) {
		return ingredientFallbackItemIds[index];
	}

	public int getIngredientAmount(int index) {
		return ingredientAmounts[index];
	}

	public boolean isLevelMet() {
		return (flags & 1) != 0;
	}

	public boolean isMaterialsMet() {
		return (flags & 2) != 0;
	}

	public boolean isCraftable() {
		return isLevelMet() && isMaterialsMet();
	}
}
