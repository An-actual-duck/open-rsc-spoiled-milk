package orsc;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Collections;

/** Run with and without -Dspoiledmilk.nativeHdInterface=true in separate JVMs. */
public final class NativeHdInterfaceFixture {
	public static void main(String[] args) throws IOException {
		boolean preview = Boolean.getBoolean("spoiledmilk.nativeHdInterface");
		RenderSurfaceSettings.Mode expected = preview ? RenderSurfaceSettings.Mode.FULL_HD : RenderSurfaceSettings.Mode.WIDE;
		check(RenderSurfaceSettings.Mode.from("") == expected, "Default surface follows HD interface selection");
		check(RenderSurfaceSettings.getMode() == expected, "Explicit 1080p selection");
		check(RenderSurfaceSettings.getWidth() == (preview ? 1920 : 960), "Framebuffer width");
		check(RenderSurfaceSettings.getHeight() == (preview ? 1080 : 540), "Framebuffer height");
		check(RenderSurfaceSettings.usesNativeHdInterface(1080) == preview, "HD layout admission");
		check(!RenderSurfaceSettings.usesNativeHdInterface(540), "540p layout admission");
		RenderSurfaceSettings.setMode(RenderSurfaceSettings.Mode.WIDE);
		check(RenderSurfaceSettings.cycleMode() == (preview ? expected : RenderSurfaceSettings.Mode.SVGA),
			"Selectable resolutions");

		verifyAttackPose();
		verifyIndependentSizing();
		verifyCustomSizing();
		verifyAbilityBookSettings();
		verifySettingRows(preview);
		verifyGraphicsTuningDrag();
		verifySessionNoticeWrapping();
		verifyMinimapLandmarks();
		verifyCoordinateSearch();
		for (GameInterfaceSettings.Size size : GameInterfaceSettings.Size.values()) {
			GameInterfaceSettings.Size fitted = size.fits(540);
			for (GameInterfaceSettings.TextSize text : GameInterfaceSettings.TextSize.values()) {
				verifyChatBounds(chat(1920, 1080, size, text), 1920, 1080);
				verifyChatBounds(chat(960, 540, fitted, text), 960, 540);
				verifyChatBounds(chat(800, 600, fitted, text), 800, 600);
				verifyInventoryBounds(1920, 1080, size, text, false);
				verifyInventoryBounds(960, 540, fitted, text, false);
				verifyInventoryBounds(960, 540, fitted, text, true);
				verifyToolbarBounds(1920, 1080, size, text, false);
				verifyToolbarBounds(960, 540, fitted, text, false);
				verifyToolbarBounds(960, 540, fitted, text, true);
				verifyAccomplishmentsBounds(1920, 1080, size, text, false);
				verifyAccomplishmentsBounds(960, 540, fitted, text, false);
				verifyAccomplishmentsBounds(960, 540, fitted, text, true);
				verifyAbilityBounds(1920, 1080, size, text, false);
				verifyAbilityBounds(960, 540, fitted, text, false);
				verifyAbilityBounds(960, 540, fitted, text, true);
				verifySocialBounds(1920, 1080, size, text, false);
				verifySocialBounds(960, 540, fitted, text, false);
				verifySocialBounds(960, 540, fitted, text, true);
				verifySettingsBounds(1920, 1080, size, text, false);
				verifySettingsBounds(960, 540, fitted, text, false);
				verifySettingsBounds(960, 540, fitted, text, true);
				verifyContextMenu(1920, 1068, size, text);
				verifyContextMenu(960, 528, fitted, text);
				verifyMinimapFrame(1920, 1080, size, text, false);
				verifyMinimapFrame(960, 540, fitted, text, false);
				verifyMinimapFrame(960, 540, fitted, text, true);
				verifyWorldMapFrame(1920, 1080, size, text);
				verifyWorldMapFrame(960, 540, fitted, text);
				verifyBankPinLayout(1920, 1080, size, text);
				verifyBankPinLayout(960, 540, fitted, text);
			}
		}
		System.out.println("PASS native HD interface preview=" + preview);
	}

	private static void verifyAttackPose() {
		ORSCharacter caster = new ORSCharacter();
		ORSCharacter target = new ORSCharacter();
		caster.direction = orsc.enumerations.ORSCharacterDirection.NORTH;
		caster.startAttackPose(3, 1000);
		check(caster.attackFrame(1000) == 1 && caster.attackFrame(1100) == 2
			&& caster.attackFrame(1280) == 1 && caster.attackFrame(1360) == 0, "Single complete attack cycle");
		check(caster.attackDirection(1100).combatBaseDirection() == 3 && caster.attackDirection(1360) == caster.direction,
			"Attack facing never changes movement facing");
		check(target.attackFrame(1100) == 0, "Each actor owns its swing");
		target.currentX = 128;
		target.currentZ = -128;
		caster.startBowShot(target);
		target.incomingBowArrow = true;
		check(caster.bowShotFacing() == 1, "North-west shot follows the target");
		for (int tick = 0; tick <= 40; tick++) {
			target.projectileRange = 40 - tick;
			int frame = tick < 3 ? 0 : tick < 8 ? 1 : tick < 15 ? 2 : -1;
			check(caster.bowShotFrame() == frame, "Lift, draw, release, then recover");
			int range = target.visibleProjectileRange(40);
			check((tick < 8) == (range < 0), "Arrow first appears on release");
			if (tick == 8 || tick == 40) check(range == (tick == 8 ? 40 : 0), "Flight endpoints");
			caster.tickBowShot();
		}
		caster.startThrowPose(2, 1500, (4 << 12) | 1200);
		caster.layerAnimation[4] = 0;
		check(caster.appearanceForAttack(4, 1550) == 1200, "Last thrown item stays in the hand during its swing");
		check(caster.appearanceForAttack(4, 1720) == 0 && caster.appearanceForAttack(4, 1900) == 0, "Empty hand after final throw");
		caster.startBowShot(target);
		caster.clearTransientVisualState();
		check(caster.bowShotFrame() == -1, "Despawn clears bow draw");
		check(caster.attackFrame(1100) == 0, "Despawn clears a pending swing");
	}

	private static void verifyBankPinLayout(int width, int height,
			GameInterfaceSettings.Size size, GameInterfaceSettings.TextSize text) {
		int[] fontHeights = {12, 14, 14, 15, 15, 19, 24, 29};
		int bottom = chat(width, height, size, text).entryTop();
		BankPinWindow.Layout layout = new BankPinWindow.Layout(width, bottom, size, text,
			fontHeights[text.bodyFont], fontHeights[text.labelFont]);
		check(layout.frame.x >= 0 && layout.frame.x + layout.frame.width <= width
			&& layout.frame.y >= 0 && layout.frame.y + layout.frame.height <= bottom,
			"Bank PIN frame fits above chat");
		check(layout.keys.length == 10 && layout.slots.length == 4, "Bank PIN keypad and display count");
		for (int digit = 0; digit < layout.keys.length; digit++) {
			java.awt.Rectangle key = layout.keys[digit];
			check(layout.frame.contains(key) && !layout.cancel.intersects(key), "Bank PIN key fits inside frame");
			check(layout.digitAt(key.x + key.width / 2, key.y + key.height / 2) == digit,
				"Bank PIN key selects its displayed digit");
			check(layout.digitAt(key.x + key.width, key.y) < 0, "Bank PIN keypad gutters are inactive");
		}
		check(layout.frame.contains(layout.cancel) && layout.digitAt(layout.cancel.x, layout.cancel.y) < 0,
			"Bank PIN Cancel stays separate from the keypad");
	}

	private static void verifySessionNoticeWrapping() {
		java.util.List<String> lines = SessionNoticeWindow.wrap("@yel@alpha beta%%@whi@omega", 5, String::length);
		check(lines.size() == 4 && lines.get(0).equals("@yel@alpha") && lines.get(1).equals("@yel@beta")
			&& lines.get(2).isEmpty() && lines.get(3).endsWith("@whi@omega"),
			"Server notice wrapping preserves colors and explicit paragraph breaks");
		lines = SessionNoticeWindow.wrap("~120~a bcdefg\r\nz", 4, String::length);
		check(lines.equals(java.util.Arrays.asList("a", "bcde", "fg", "z")),
			"Long notice words wrap without dropping characters or carrying legacy pixel offsets");
	}

	private static void verifySettingRows(boolean preview) {
		RendererSettingsPanel.State state = RendererSettingsPanel.State.capture(false,
			ScaledWindow.ScalingAlgorithm.INTEGER_SCALING, 1, Collections.singletonList(1f),
			false, false, false, false);
		int sizeRow = -1;
		int textRow = -1;
		List<RendererSettingsPanel.Row> rows = RendererSettingsPanel.rows(state);
		for (RendererSettingsPanel.Row row : rows) {
			if (row.label.contains("UI Scaling -")) sizeRow = row.action;
			if (row.label.contains("Text size -")) textRow = row.action;
		}
		check(preview == (sizeRow >= 0 && textRow >= 0), "Sizing controls follow preview admission");
		if (preview) {
			check(sizeRow != textRow, "Each preference has its own action");
			List<GameInterfaceSettings.Element> selected = new ArrayList<>();
			RendererSettingsPanel.Actions actions = new RendererSettingsPanel.Actions() {
				@Override public void perform(RendererSettingsPanel.Action action) {
					throw new AssertionError("Element row dispatched a global action");
				}

				@Override public void rendererTuningChanged(String control, int level, float value) {
					throw new AssertionError("Element row dispatched a rendering adjustment");
				}

				@Override public void cycleInterfaceElementSize(GameInterfaceSettings.Element element) {
					selected.add(element);
				}
			};
			for (List<RendererSettingsPanel.Row> variant :
				java.util.Arrays.asList(rows, RendererSettingsPanel.previewRows(state))) {
				int first = 0;
				while (variant.get(first).action != sizeRow) first++;
				selected.clear();
				for (GameInterfaceSettings.Element element : GameInterfaceSettings.Element.ALL) {
					RendererSettingsPanel.Row row = variant.get(++first);
					check(row.label.contains(element.label + " -"), "Each element appears below UI Scaling");
					check(RendererSettingsPanel.applyRowAction(row.action, state, true, actions),
						"Each visible row accepts a click");
					check(selected.get(selected.size() - 1) == element, "The row changes its own element");
				}
			}
		}
	}

	private static ChatPanelLayout chat(int width, int height,
									  GameInterfaceSettings.Size size, GameInterfaceSettings.TextSize text) {
		int[] heights = {12, 14, 14, 15, 15, 19, 24, 29};
		return new ChatPanelLayout(width, height, size, text,
			heights[text.bodyFont], heights[text.labelFont], 130);
	}

	private static void verifyIndependentSizing() {
		Properties settings = new Properties();
		settings.setProperty(RenderSurfaceSettings.SURFACE_MODE_PROPERTY_KEY, "960x540");
		GameInterfaceSettings.loadFromClientSettings(settings);
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.STANDARD, "Legacy UI size fallback");
		check(GameInterfaceSettings.textSize() == GameInterfaceSettings.TextSize.STANDARD, "Legacy font fallback");
		check(!GameInterfaceSettings.chatBackground(), "Existing settings default to transparent chat");
		GameInterfaceSettings.toggleChatBackground();
		RenderSurfaceSettings.Mode renderMode = RenderSurfaceSettings.getMode();
		GameInterfaceSettings.cycleSize();
		check(GameInterfaceSettings.textSize() == GameInterfaceSettings.TextSize.STANDARD, "UI size preserves text size");
		GameInterfaceSettings.cycleTextSize();
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.EXTRA_LARGE, "Text size preserves UI size");
		GameInterfaceSettings.cycleSize();
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.DOUBLE, "2x follows 1.5x");
		GameInterfaceSettings.saveToClientSettings(settings);
		GameInterfaceSettings.loadFromClientSettings(new Properties());
		check(!GameInterfaceSettings.chatBackground(), "New settings default to transparent chat");
		GameInterfaceSettings.loadFromClientSettings(settings);
		check(GameInterfaceSettings.chatBackground(), "Shaded chat preference reloads");
		GameInterfaceSettings.toggleChatBackground();
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.DOUBLE, "2x reloads from settings");
		check(GameInterfaceSettings.Size.DOUBLE.fits(540) == GameInterfaceSettings.Size.LARGE
			&& GameInterfaceSettings.Size.DOUBLE.fits(1080) == GameInterfaceSettings.Size.DOUBLE,
			"Large UI preferences fit small surfaces and scale fully at 1080p");
		GameInterfaceSettings.cycleSize();
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.HALF, "0.5x follows 2x");
		GameInterfaceSettings.cycleSize();
		check(GameInterfaceSettings.sizePreference() == GameInterfaceSettings.Size.STANDARD, "1x follows 0.5x");
		check(GameInterfaceSettings.textSize() == GameInterfaceSettings.TextSize.EXTRA_LARGE, "Text size reload");
		check("960x540".equals(settings.getProperty(RenderSurfaceSettings.SURFACE_MODE_PROPERTY_KEY))
			&& RenderSurfaceSettings.getMode() == renderMode, "Sizing changes preserve framebuffer settings");

		ChatPanelLayout standard = chat(1920, 1080, GameInterfaceSettings.Size.STANDARD, GameInterfaceSettings.TextSize.STANDARD);
		ChatPanelLayout larger = chat(1920, 1080, GameInterfaceSettings.Size.LARGE, GameInterfaceSettings.TextSize.STANDARD);
		ChatPanelLayout biggerText = chat(1920, 1080, GameInterfaceSettings.Size.STANDARD, GameInterfaceSettings.TextSize.EXTRA_LARGE);
		ChatPanelLayout compactWithBigText = chat(960, 540, GameInterfaceSettings.Size.COMPACT, GameInterfaceSettings.TextSize.EXTRA_LARGE);
		check(larger.width > standard.width && larger.scrollbarWidth > standard.scrollbarWidth
			&& larger.bodyFont == standard.bodyFont, "UI sizing adjusts geometry with the same font");
		check(biggerText.bodyFont > standard.bodyFont && biggerText.lineHeight > standard.lineHeight
			&& biggerText.scrollbarWidth == standard.scrollbarWidth, "Text sizing adjusts type and line metrics");
		check(compactWithBigText.entryHeight >= compactWithBigText.lineHeight
			&& compactWithBigText.recentBaseline(4) - compactWithBigText.lineHeight >= compactWithBigText.historyTop(),
			"Compact geometry fits large text");
	}

	private static void verifyCustomSizing() {
		Properties settings = new Properties();
		settings.setProperty(GameInterfaceSettings.UI_SIZE_KEY, "200");
		settings.setProperty(GameInterfaceSettings.TEXT_SIZE_KEY, "medium");
		settings.setProperty(GameInterfaceSettings.Element.MAGE.key, "invalid");
		GameInterfaceSettings.loadFromClientSettings(settings);
		check(GameInterfaceSettings.sizePreference(GameInterfaceSettings.Element.MAGE) == GameInterfaceSettings.Size.DOUBLE,
			"Invalid overrides inherit the previous global preset");
		GameInterfaceSettings.cycleSize(GameInterfaceSettings.Element.MINIMAP);
		check("Custom".equals(GameInterfaceSettings.sizeLabel()), "A differing element selects Custom");
		check(GameInterfaceSettings.size(GameInterfaceSettings.Element.MINIMAP) == GameInterfaceSettings.Size.HALF,
			"The minimap supports 0.5x in a mixed layout");
		check(GameInterfaceSettings.sizePreference(GameInterfaceSettings.Element.TOOLBAR) == GameInterfaceSettings.Size.DOUBLE,
			"Scaling the minimap preserves toolbar scale");
		GameInterfaceSettings.saveToClientSettings(settings);
		GameInterfaceSettings.loadFromClientSettings(new Properties());
		GameInterfaceSettings.loadFromClientSettings(settings);
		check("Custom".equals(GameInterfaceSettings.sizeLabel())
			&& GameInterfaceSettings.sizePreference(GameInterfaceSettings.Element.MINIMAP) == GameInterfaceSettings.Size.HALF
			&& GameInterfaceSettings.textSize() == GameInterfaceSettings.TextSize.MEDIUM,
			"Mixed scales and independent text size survive restart");

		for (GameInterfaceSettings.Element element : GameInterfaceSettings.Element.ALL) {
			if (element != GameInterfaceSettings.Element.MINIMAP) GameInterfaceSettings.cycleSize(element);
		}
		check("0.5x".equals(GameInterfaceSettings.sizeLabel()), "Matching scales return to their shared preset");
		GameInterfaceSettings.saveToClientSettings(settings);
		check(!settings.containsKey(GameInterfaceSettings.Element.MINIMAP.key), "Uniform preset clears redundant overrides");
		GameInterfaceSettings.cycleSize(GameInterfaceSettings.Element.MAGE);
		GameInterfaceSettings.cycleSize();
		check("0.5x".equals(GameInterfaceSettings.sizeLabel()), "Cycling from Custom restores the uniform preset");
		GameInterfaceSettings.loadFromClientSettings(new Properties());
	}

	private static void verifyInventoryBounds(int width, int height, GameInterfaceSettings.Size size,
											  GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size,
			chat.left + chat.width, chat.entryTop());
		int launcher = bottomLauncher ? toolbar.top : toolbar.panelTop();
		int chatRight = chat.left + chat.width;
		InventoryEquipmentLayout panel = new InventoryEquipmentLayout(width, height - 12, launcher, bottomLauncher,
			chatRight, chat.entryTop(), size, text, chat.lineHeight, chat.tabsHeight - size.pixels(8), 250, 40, true);

		for (int slot = 0; slot < 40; slot++) {
			int x = panel.cellX(slot);
			int y = panel.cellY(slot);
			check(panel.contains(x, y) && panel.inventorySlotAt(x, y) == slot, "Inventory slot top-left " + slot);
			check(panel.inventorySlotAt(x + panel.cellWidth - 1, y + panel.cellHeight - 1) == slot,
				"Inventory slot bottom-right " + slot);
		}
		check(panel.inventorySlotAt(panel.cellX(4) + panel.cellWidth, panel.cellY(0)) == -1, "Right edge excludes padding");
		check(panel.inventorySlotAt(panel.cellX(39), panel.cellY(39) + panel.cellHeight) == -1,
			"Grid ends before the tab strip");
		int[] equippableX = {98, 98, 98, 153, 43, 43, 98, 98, 43, 153, 153, 43};
		int[] equippableY = {5, 85, 125, 85, 85, 165, 165, 45, 45, 45, 165, 125};
		for (int slot = 0; slot < equippableX.length; slot++) {
			int x = panel.equipmentLeft + panel.equipmentPixels(equippableX[slot]);
			int y = panel.equipmentTop + panel.equipmentPixels(equippableY[slot]);
			check(panel.equipmentSlotAt(equippableX, equippableY, equippableX.length, x, y) == slot, "Equipment slot " + slot);
			int outsideX = x + panel.equipmentPixels(EquipmentSlotHoverTarget.SLOT_WIDTH);
			check(panel.equipmentSlotAt(equippableX, equippableY, equippableX.length, outsideX, y) != slot,
				"Equipment slot excludes right edge " + slot);
		}
		check(panel.tabAt(panel.left, panel.tabsTop) == InventoryEquipmentLayout.EQUIPMENT, "Equipment tab starts at left");
		check(panel.tabAt(panel.left + panel.width / 2, panel.tabsTop) == InventoryEquipmentLayout.INVENTORY,
			"Inventory tab starts at the tab boundary");
		check(panel.tabAt(panel.left + panel.width - 1, panel.tabsTop) ==
			(panel.canSplit() ? InventoryEquipmentLayout.BOTH : InventoryEquipmentLayout.INVENTORY),
			"Combined view offered only when both panels fit");
		check(panel.tabAt(panel.left, panel.bottom()) == -1 && !panel.contains(panel.left + panel.width, panel.top),
			"Sidebar excludes bottom and right edges");
		check(panel.inventorySlotAt(panel.left, panel.tabsTop) == -1, "Tab clicks cannot hit inventory slots");
		check(panel.left >= 0 && panel.top >= 0 && panel.left + panel.width <= width && panel.bottom() <= height,
			"Sidebar fits the screen");
		if (panel.left < chatRight) {
			check(panel.bottom() <= chat.entryTop(), "Sidebar does not cover chat entry or tabs");
		}
		if (bottomLauncher) {
			check(panel.bottom() < launcher, "Sidebar stays above the lower launcher");
		}
	}

	private static void verifyToolbarBounds(int width, int height, GameInterfaceSettings.Size size,
											GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size,
			chat.left + chat.width, chat.entryTop());
		check(toolbar.left >= 0 && toolbar.right < width && toolbar.top >= 0 && toolbar.bottom() < height,
			"Toolbar fits the viewport");
		int room = (width - size.pixels(6)) / SideToolbarLayout.BUTTON_COUNT;
		check(toolbar.buttonSize == Math.min(room, size.pixels(bottomLauncher ? 42 : 53)),
			"Connected buttons scale together and fit the viewport");
		check(toolbar.iconSize == size.pixels(bottomLauncher ? 32 : 40)
			&& toolbar.buttonSize >= toolbar.iconSize + size.pixels(4), "Artwork scales inside each button");
		for (int index = 0; index < SideToolbarLayout.BUTTON_COUNT; index++) {
			int x = toolbar.leftOf(index);
			check(toolbar.buttonAt(x, toolbar.top) == index, "Button's visible leading edge " + index);
			check(toolbar.buttonAt(x + toolbar.buttonSize - 1, toolbar.bottom() - 1) == index,
				"Button's visible trailing edge " + index);
			int next = index + 1 < SideToolbarLayout.BUTTON_COUNT ? index + 1 : -1;
			check(toolbar.buttonAt(x + toolbar.buttonSize, toolbar.top) == next, "Adjacent buttons touch");
		}
		check(toolbar.buttonAt(toolbar.left, toolbar.bottom()) == -1, "Toolbar stops above sidebar title");
		check(toolbar.panelTop() - toolbar.bottom() == Math.max(16, size.pixels(23)), "Sidebar title height scales");
		if (bottomLauncher && toolbar.left < chat.left + chat.width) {
			check(toolbar.bottom() < chat.entryTop(), "Lower toolbar fits above chat");
		}
	}

	private static void verifyAccomplishmentsBounds(int width, int height, GameInterfaceSettings.Size size,
												   GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		int chatRight = chat.left + chat.width;
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size,
			chatRight, chat.entryTop());
		int anchor = bottomLauncher ? toolbar.top : toolbar.panelTop();
		String[] questNames = new String[60];
		questNames[1] = "An unusually long quest title with enough words to wrap at any supported panel width";
		for (int i = 3; i < questNames.length; i++) questNames[i] = "Quest " + i;
		int[] skills = {14, 19, 6, 8, 10, 4, 13};
		AccomplishmentsLayout panel = new AccomplishmentsLayout(width, anchor, bottomLauncher, chatRight, chat.entryTop(),
			size, text, chat.lineHeight, chat.tabsHeight - size.pixels(8), 150, 96, skills, questNames,
			value -> value.length() * 10);
		check(panel.tabAt(panel.left, panel.top) == AccomplishmentsLayout.STATS, "Stats tab first");
		check(panel.tabAt(panel.left + panel.width / 2, panel.top) == AccomplishmentsLayout.QUESTS, "Quests tab second");
		int firstSkillY = panel.listTop(AccomplishmentsLayout.STATS);
		check(panel.skillAt(panel.columnLeft(0), firstSkillY, 0) == skills[0], "First skill retains its ID");
		check(panel.skillAt(panel.columnLeft(1), firstSkillY, 0) == skills[panel.skillRows], "Second column uses the right ID");
		check(panel.skillAt(panel.columnLeft(0), firstSkillY, panel.rowHeight) == skills[1], "Scrolling selects the next skill");
		check(panel.skillAt(panel.scrollbarLeft(), firstSkillY, 0) == -1, "Scrollbar cannot activate a skill");
		int firstQuestY = panel.listTop(AccomplishmentsLayout.QUESTS);
		AccomplishmentsLayout.QuestRow firstQuest = panel.quests.get(0);
		check(firstQuest.lines.size() > 1, "Long quest name wraps");
		int firstQuestScroll = Math.max(0, firstQuest.height - (panel.listBottom() - firstQuestY - 1));
		int nextQuestY = firstQuestY + firstQuest.height - firstQuestScroll;
		check(panel.questAt(panel.bodyLeft(), nextQuestY - 1, firstQuestScroll) == 1, "Wrapped row keeps its first ID");
		check(panel.questAt(panel.bodyLeft(), nextQuestY, firstQuestScroll) == 3, "Next row skips missing quest IDs");
		int maxScroll = panel.clampScroll(AccomplishmentsLayout.QUESTS, 100_000);
		check(maxScroll > 0 && panel.questAt(panel.bodyLeft(), panel.listBottom() - 1, maxScroll) == 59,
			"Last visible quest at maximum scroll");
		if (panel.left < chatRight) {
			check(panel.bottom <= chat.entryTop(), "Accomplishments stays clear of chat input");
		}
		if (bottomLauncher) {
			check(panel.bottom < anchor, "Accomplishments stays above the lower toolbar");
		}
	}

	private static void verifyAbilityBookSettings() {
		Properties props = new Properties();
		props.setProperty(SpellbookLayoutSettings.PROPERTY_KEY, "text");
		SpellbookLayoutSettings.loadFromClientSettings(props);
		for (AbilityBook book : AbilityBook.values()) {
			check(SpellbookLayoutSettings.mode(book) == SpellbookLayoutSettings.Mode.ICONS, "Icons default in " + book);
			check(AbilityBook.forTab(book.toolbarTab) == book, "Direct routing for " + book);
			check(SideToolbarLayout.tabAtIndex(SideToolbarLayout.indexOf(book.toolbarTab)) == book.toolbarTab,
				"Distinct toolbar button for " + book);
		}
		SpellbookLayoutSettings.cycleMode(AbilityBook.MAGE);
		SpellbookLayoutSettings.cycleMode(AbilityBook.PRAYER);
		SpellbookLayoutSettings.saveToClientSettings(props);
		SpellbookLayoutSettings.loadFromClientSettings(new Properties());
		SpellbookLayoutSettings.loadFromClientSettings(props);
		check(SpellbookLayoutSettings.mode(AbilityBook.MAGE) == SpellbookLayoutSettings.Mode.TEXT, "Mage preference reload");
		check(SpellbookLayoutSettings.mode(AbilityBook.PRAYER) == SpellbookLayoutSettings.Mode.TEXT, "Prayer preference reload");
		check(SpellbookLayoutSettings.mode(AbilityBook.CLERIC) == SpellbookLayoutSettings.Mode.ICONS, "Cleric remains independent");
		check(SpellbookLayoutSettings.mode(AbilityBook.SUMMONING) == SpellbookLayoutSettings.Mode.ICONS, "Summoning remains independent");
		check(SpellbookLayoutSettings.usesTextLayout(), "Classic combined setting is preserved");
	}

	private static void verifyAbilityBounds(int width, int height, GameInterfaceSettings.Size size,
											GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		int chatRight = chat.left + chat.width;
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size, chatRight, chat.entryTop());
		int anchor = bottomLauncher ? toolbar.top : toolbar.bottom();
		AbilityPanelLayout panel = new AbilityPanelLayout(width, anchor, bottomLauncher, chatRight, chat.entryTop(),
			size, text, chat.lineHeight, chat.tabsHeight - size.pixels(8), size.pixels(112));
		check(panel.headerHeight == toolbar.headerHeight && panel.toggleTop() >= panel.top
			&& panel.toggleTop() + panel.toggleHeight() <= panel.top + panel.headerHeight,
			"Ability controls fit the shared compact header");
		check(panel.onToggle(panel.toggleLeft, panel.toggleTop()), "First visible toggle pixel is clickable");
		check(!panel.onToggle(panel.toggleLeft, panel.toggleTop() + panel.toggleHeight()), "Toggle stops at its border");
		for (boolean textMode : new boolean[] {false, true}) {
			int last = panel.visibleRows(textMode) * panel.columns(textMode) - 1;
			check(panel.entryAt(panel.entryX(last, textMode), panel.entryY(last, textMode), 0, 100, textMode) == last,
				"Last visible entry maps to its action");
			check(panel.entryAt(panel.entryX(0, textMode), panel.entryY(0, textMode), 1, 100, textMode)
				== panel.columns(textMode), "Scroll advances the right number of entries");
			check(panel.entryAt(panel.scrollbarLeft(), panel.firstRowY, 0, 100, textMode) == -1,
				"Scrollbar can't activate a spell");
			check(panel.entryAt(panel.entryX(0, textMode), panel.lastRowY, 0, 100, textMode) == -1,
				"Requirements area can't activate a spell");
		}
		int iconX = panel.entryX(0, false);
		check(panel.entryAt(iconX + panel.iconSize, panel.firstRowY, 0, 100, false) == -1, "Grid gaps aren't actions");
		if (panel.left < chatRight) {
			check(panel.bottom <= chat.entryTop(), "Ability book fits above chat");
		}
		if (bottomLauncher) check(panel.bottom < anchor, "Ability book fits above the lower toolbar");
	}

	private static void verifySocialBounds(int width, int height, GameInterfaceSettings.Size size,
											GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		int chatRight = chat.left + chat.width;
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size, chatRight, chat.entryTop());
		int anchor = bottomLauncher ? toolbar.top : toolbar.panelTop();
		for (boolean clans : new boolean[]{true, false}) {
			SocialPanelLayout panel = new SocialPanelLayout(width, anchor, bottomLauncher, chatRight, chat.entryTop(),
				size, text, clans, chat.lineHeight, chat.tabsHeight - size.pixels(8),
				label -> label.length() * (text == GameInterfaceSettings.TextSize.EXTRA_LARGE ? 12 : 8));
			check(panel.left >= 0 && panel.right <= width, "Social panel fits the screen");
			check(panel.tabLabel(SocialPanelLayout.ONLINE).equals("All Online"), "Online tab uses its shorter label");
			if (panel.left < chatRight) check(panel.bottom <= chat.entryTop(), "Social panel fits above chat");
			if (bottomLauncher) check(panel.bottom < anchor, "Social panel fits above the lower toolbar");
			for (int tab = SocialPanelLayout.FRIENDS; tab <= SocialPanelLayout.ONLINE; tab++) {
				int left = panel.tabLeft(tab);
				int tabWidth = panel.tabWidth(tab);
				if (tab == SocialPanelLayout.CLAN && !clans) {
					check(tabWidth == 0, "Disabled clans leave no dead tab space");
				} else {
					check(panel.tabAt(left, panel.top) == tab && panel.tabAt(left + tabWidth - 1, panel.top) == tab,
						"Social tab owns both visible edges");
				}
			}
			check(panel.tabAt(panel.left, panel.top + panel.tabHeight) == -1, "Social tabs end at the content");
			int activeList = clans ? SocialPanelLayout.CLAN : SocialPanelLayout.FRIENDS;
			int listTop = panel.listTop(activeList, clans);
			int rows = panel.visibleRows(activeList, listTop);
			check(rows > 0, "Social details leave room for members at " + width + "x" + height + " / " + size + " / " + text + " / bottom=" + bottomLauncher);
			check(panel.rowAt(activeList, panel.bodyLeft(), listTop + (rows - 1) * panel.rowHeight, listTop, 2, 100) == rows + 1,
				"Social hit testing honors scroll and last full row");
			check(panel.rowAt(activeList, panel.scrollbarLeft(), listTop, listTop, 2, 100) == -1, "Scrollbar excludes row actions");
			check(panel.rowAt(activeList, panel.bodyLeft(), panel.actionTop(), listTop, 2, 100) == -1,
				"Footer excludes row actions");
			int onlineTop = panel.listTop(SocialPanelLayout.ONLINE, false);
			int onlineRows = panel.visibleRows(SocialPanelLayout.ONLINE, onlineTop);
			check(onlineRows > 0 && panel.listBottom(SocialPanelLayout.ONLINE) > panel.actionTop(),
				"Online players can use the space below the other tabs' lists");
			int lastOnlineY = onlineTop + (onlineRows - 1) * panel.rowHeight;
			check(panel.rowAt(SocialPanelLayout.ONLINE, panel.bodyLeft(), lastOnlineY, onlineTop, onlineRows, onlineRows * 2)
				== onlineRows * 2 - 1, "The online list can select its last scrolled entry");
		}
	}

	private static void verifySettingsBounds(int width, int height, GameInterfaceSettings.Size size,
											  GameInterfaceSettings.TextSize text, boolean bottomLauncher) {
		ChatPanelLayout chat = chat(width, height, size, text);
		int chatRight = chat.left + chat.width;
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, bottomLauncher, size, chatRight, chat.entryTop());
		int anchor = bottomLauncher ? toolbar.top : toolbar.panelTop();
		SettingsPanelLayout panel = new SettingsPanelLayout(width, anchor, bottomLauncher, chatRight, chat.entryTop(),
			size, text, chat.lineHeight, chat.tabsHeight - size.pixels(8));
		for (int tab = 0; tab < SettingsPanelLayout.TAB_COUNT; tab++) {
			check(panel.tabAt(panel.tabLeft(tab), panel.top) == tab, "Settings tab left edge");
			check(panel.tabAt(panel.tabLeft(tab + 1) - 1, panel.top) == tab, "Settings tab right edge");
		}
		check(panel.sliderLeft() < panel.sliderRight(), "Slider has a usable track");
		check(panel.listHeight() >= panel.sliderHeight, "Slider fits in the scroll viewport");
		check(panel.overSlider(panel.sliderLeft(), panel.sliderY(panel.listTop()), panel.listTop()), "Track is clickable");
		check(!panel.overSlider(panel.sliderLeft(), panel.listTop(), panel.listTop()), "Slider label has no pointer action");
		check(!panel.overList(panel.listLeft(), panel.logoutTop()), "Log out stays outside scroll viewport");
		if (panel.left < chatRight) check(panel.bottom <= chat.entryTop(), "Settings fit above chat");
		if (bottomLauncher) check(panel.bottom < anchor, "Settings fit above the lower toolbar");
	}

	private static void verifyGraphicsTuningDrag() {
		RendererSettingsPanel.State state = RendererSettingsPanel.State.capture(true,
			ScaledWindow.ScalingAlgorithm.INTEGER_SCALING, 1, Collections.singletonList(1f),
			false, false, false, false);
		java.util.List<RendererSettingsPanel.Row> rows = RendererSettingsPanel.previewRows(state);
		check(rows.get(1).label.contains("Resolution") && rows.get(2).label.contains("Text size")
			&& rows.get(3).label.contains("UI Scaling"), "Display sizing options are grouped together");
		int sliders = 0;
		for (RendererSettingsPanel.Row row : rows) {
			if (RendererSettingsPanel.isRendererTuningSlider(row.action)) {
				sliders++;
				check(!row.label.contains("[") && !row.label.startsWith("@"), "Preview slider has a plain label");
			}
		}
		check(sliders == 6, "All image tuning sliders are available");

		int before = RendererColorDiagnosticSettings.getGammaLevel();
		RendererColorDiagnosticSettings.setGammaLevel(10);
		RendererSettingsPanel.TuningDrag drag = new RendererSettingsPanel.TuningDrag();
		int[] committed = {0, 0};
		RendererSettingsPanel.Actions actions = new RendererSettingsPanel.Actions() {
			@Override public void perform(RendererSettingsPanel.Action action) { throw new AssertionError(action); }
			@Override public void rendererTuningChanged(String control, int level, float value) {
				check("gamma".equals(control), "Drag retains the starting setting");
				committed[0]++;
				committed[1] = level;
			}
		};
		drag.begin(RendererSettingsPanel.GAMMA_SLIDER, 100, 290, 135);
		check(RendererColorDiagnosticSettings.getGammaLevel() == 5, "Track click rounds to the nearest existing level");
		drag.move(400);
		check(RendererColorDiagnosticSettings.getGammaLevel() == 20, "Dragging past the track clamps the maximum");
		drag.move(-4);
		check(RendererColorDiagnosticSettings.getGammaLevel() == 1 && committed[0] == 0,
			"Dragging updates live before saving");
		drag.finish(actions);
		check(committed[0] == 1 && committed[1] == 1 && !drag.isActive(), "Release saves only the final level");
		drag.begin(RendererSettingsPanel.GAMMA_SLIDER, 100, 290, 100);
		drag.move(200);
		drag.move(100);
		drag.finish(actions);
		check(committed[0] == 1, "Returning to the initial value skips persistence");
		RendererColorDiagnosticSettings.setGammaLevel(before);
	}

	private static void verifyContextMenu(int width, int height, GameInterfaceSettings.Size size,
										  GameInterfaceSettings.TextSize text) {
		String[] actions = new String[20];
		for (int index = 0; index < actions.length; index++) actions[index] = "Action " + index;
		int[] fontHeight = {12, 14, 14, 15, 15, 19, 24, 29};
		ContextMenuLayout menu = new ContextMenuLayout(width, height, width - 1, height - 1, size, text,
			fontHeight[text.bodyFont], fontHeight[text.labelFont], "Choose option", actions,
			label -> label.length() * 10, label -> label.length() * 8);
		check(menu.left >= 0 && menu.left + menu.width <= width, "Context menu fits the right edge");
		check(menu.top >= 0 && menu.top + menu.height <= height, "Context menu fits the bottom edge");
		check(menu.keepsOpenAt(width - 1, height - 1), "Opening at an edge keeps the menu open");
		check(!menu.keepsOpenAt(0, 0), "Moving away dismisses the menu");
		int x = menu.left + 1;
		check(menu.itemAt(x, menu.rowsTop() - 1, 0) == -1, "The menu heading is not an action");
		check(menu.itemAt(x, menu.rowsTop(), 0) == 0, "The first drawn row maps to the first action");
		check(menu.itemAt(x, menu.rowTop(1), 0) == 1, "A row starts where the previous row ends");
		check(menu.itemAt(x, menu.rowsTop() + menu.rowsHeight(), 0) == -1, "The frame below the items is not an action");
		int finalY = menu.rowsTop() + menu.rowsHeight() - 1;
		if (menu.maxScroll() > 0) {
			check(menu.overScrollbar(menu.scrollbarLeft(), finalY), "Long lists have a scrollbar");
			check(menu.itemAt(menu.scrollbarLeft(), finalY, 0) == -1, "The scrollbar cannot select an action");
			check(menu.scrollFor(finalY) == menu.maxScroll(), "The scrollbar can reach the end");
		}
		int last = menu.itemAt(x, finalY, menu.clampScroll(actions.length));
		check(last == actions.length - 1 && menu.label(last).equals(actions[last]), "Scrolling preserves the original action indices");
		check(menu.clampScroll(-10) == 0, "Scroll stays inside the action list");

		String longLabel = "Use @lre@" + String.join("", Collections.nCopies(30, "Very long target "));
		java.util.function.ToIntFunction<String> measure = label -> label.replaceAll("@...@", "").length() * 9;
		ContextMenuLayout narrow = new ContextMenuLayout(512, 346, 0, 0, size, text,
			fontHeight[text.bodyFont], fontHeight[text.labelFont], "Choose option",
			new String[]{longLabel}, measure, measure);
		check(narrow.label(0).startsWith("Use @lre@") && narrow.label(0).endsWith("..."),
			"A long actor label keeps the action and its colour");
		check(measure.applyAsInt(narrow.label(0)) <= narrow.width - 2 * narrow.padding, "A long label fits the frame");
		check(narrow.keepsOpenAt(0, 0), "Opening at the top-left remains possible");
	}

	private static void verifyMinimapLandmarks() throws IOException {
		MinimapAtlas atlas = MinimapAtlas.open(0);
		boolean lumbridgeBank = false;
		boolean varrockQuest = false;
		boolean alKharidTanner = false;
		boolean shifted = false;
		check(atlas != null, "Surface minimap atlas is packaged");
		for (int index = 0; index < atlas.landmarks.length; index++) {
			MinimapAtlas.Landmark point = atlas.landmarks[index];
			lumbridgeBank |= point.x == 111 && point.y == 650 && point.icon == MinimapMarkerIcon.BANK;
			varrockQuest |= point.x == 136 && point.y == 511 && point.icon == MinimapMarkerIcon.QUEST;
			alKharidTanner |= point.x == 84 && point.y == 676 && point.icon == MinimapMarkerIcon.LEATHER;
			shifted |= point.offsetX != 0 || point.offsetY != 0;
			check(!point.label.isEmpty(), "Landmark has a hover label");
			for (int prior = 0; prior < index; prior++) {
				MinimapAtlas.Landmark other = atlas.landmarks[prior];
				int dx = point.x + point.offsetX - other.x - other.offsetX;
				int dy = point.y + point.offsetY - other.y - other.offsetY;
				check(Math.max(Math.abs(dx), Math.abs(dy)) >= 4, "Landmark icon tiles are spaced apart");
			}
		}
		check(lumbridgeBank && varrockQuest && alKharidTanner, "Atlas contains landmarks in all three preview towns");
		check(shifted, "Atlas contains offsets to keep neighbouring icons visible");
		int sectorSize = MinimapAtlas.SECTOR_SIZE;
		check(atlas.sector(111 / sectorSize, 650 / sectorSize) != null, "Landmarks preserve the terrain sector data");
		assertLandmark(atlas, 325, 490, MinimapMarkerIcon.QUEST);
		assertLandmark(atlas, 439, 491, MinimapMarkerIcon.BANK);
		assertLandmark(MinimapAtlas.open(1), 717, 465, MinimapMarkerIcon.CLOTHING);
		assertLandmark(MinimapAtlas.open(-2), 320, 592, MinimapMarkerIcon.LAVA_FORGE);
		assertLandmark(MinimapAtlas.open(10), 174, 691, MinimapMarkerIcon.BANK);
	}

	private static void verifyCoordinateSearch() throws IOException {
		for (String query : new String[]{"392 708 -1", "392, 708, -1", "(392,708,L-1)"}) {
			WorldMapWindow.Location target = WorldMapWindow.Location.parse(query);
			check(target != null && target.x == 392 && target.y == 708 && target.level == -1,
				"Accept typed coordinates and the Death altar guide format");
			check(MinimapAtlas.open(target.level).hasTile(target.x, target.y), "Death altar exists underground");
		}
		for (String invalid : new String[]{"", "392 708", "392,,708,-1", "392 708 -", "999999999999 708 0"}) {
			check(WorldMapWindow.Location.parse(invalid) == null, "Reject malformed coordinates");
		}
		MinimapAtlas cosmicFloor = MinimapAtlas.open(10);
		check(cosmicFloor.hasTile(104, 724),
			"Cosmic altar is searchable in a sector with no baked ground art");
		check(!MinimapAtlas.open(-1).hasTile(-2000000, -2000000), "Reject a tile outside the atlas");
	}

	private static void assertLandmark(MinimapAtlas atlas, int x, int y, MinimapMarkerIcon icon) {
		check(atlas != null, "Landmark's level atlas is packaged");
		check(atlas.sector(Math.floorDiv(x, MinimapAtlas.SECTOR_SIZE), Math.floorDiv(y, MinimapAtlas.SECTOR_SIZE)) != null,
			"Landmark has terrain on the same floor");
		for (MinimapAtlas.Landmark point : atlas.landmarks) {
			if (point.x == x && point.y == y && point.icon == icon) return;
		}
		throw new AssertionError("Could not find " + icon + " at " + x + ", " + y);
	}

	private static void verifyMinimapFrame(int width, int height, GameInterfaceSettings.Size size,
										   GameInterfaceSettings.TextSize text, boolean floating) {
		ChatPanelLayout chat = chat(width, height, size, text);
		int chatRight = chat.left + chat.width;
		SideToolbarLayout toolbar = new SideToolbarLayout(width, height - 12, floating, size, chatRight, chat.entryTop());
		int anchor = floating ? toolbar.top : toolbar.bottom();
		int[] fontHeight = {12, 14, 14, 15, 15, 19, 24, 29};
		MinimapFrameLayout frame = new MinimapFrameLayout(width, height - 12, anchor, floating, chatRight,
			chat.entryTop(), size, text, fontHeight[text.labelFont]);
		check(frame.left >= 0 && frame.left + frame.width < width, "Map frame fits the right edge");
		check(frame.width >= size.pixels(400), "Map frame is comparable in width to the other sidebar panels");
		check(frame.viewport.pixelsPerTile == size.pixels(6), "Map zoom follows the UI size");
		check(frame.top == (floating ? frame.padding : toolbar.bottom()), "Map frame follows its existing anchor");
		check(frame.viewport.top > frame.top + frame.headerHeight, "Map viewport sits below the header");
		check(frame.contains(frame.expand.x, frame.expand.y), "Fullscreen button fits in the minimap");
		check(frame.headerHeight == toolbar.headerHeight && frame.expand.y >= frame.top
			&& frame.expand.y + frame.expand.height <= frame.top + frame.headerHeight,
			"Map expand button fits the shared compact header");
		check(frame.viewport.bottom > frame.viewport.top && frame.viewport.bottom == frame.bottom - frame.padding,
			"Map fills the frame down to its bottom padding");
		check(frame.viewport.contains(frame.viewport.left, frame.viewport.top), "Visible map corner accepts navigation");
		check(frame.viewport.contains(frame.viewport.left, frame.viewport.bottom - 1), "The bottom of the visible map accepts navigation");
		check(!frame.viewport.contains(frame.viewport.left, frame.viewport.bottom), "Bottom padding stays out of map navigation");
		if (floating) check(frame.bottom < toolbar.top, "Floating frame leaves the lower toolbar reachable");
		if (frame.left < chatRight) check(frame.bottom <= chat.entryTop(), "Frame leaves the chat controls reachable");
		check(frame.contains(frame.left + frame.width - 1, frame.bottom - 1), "The visible frame owns input");
		check(!frame.contains(frame.left + frame.width, frame.bottom - 1), "Input remains available beside the frame");
		check(!frame.contains(frame.left, frame.bottom), "Input remains available below the frame");
	}

	private static void verifyWorldMapFrame(int width, int height, GameInterfaceSettings.Size size,
											GameInterfaceSettings.TextSize text) {
		int[] fontHeight = {12, 14, 14, 15, 15, 19, 24, 29};
		WorldMapWindow.Layout frame = new WorldMapWindow.Layout(width, height, size, text, fontHeight[text.labelFont]);
		check(frame.close.x + frame.close.width < width && frame.close.y + frame.close.height <= frame.headerHeight,
			"Fullscreen map can close from the top-right");
		check(frame.search.x + frame.search.width <= frame.find.x && frame.find.x + frame.find.width <= width
			&& frame.search.y >= frame.headerHeight && frame.find.y + frame.find.height <= frame.viewport.top,
			"Coordinate controls fit above the map without taking drag or close input");
		check(frame.viewport.right < frame.key.x && frame.viewport.bottom <= height, "Map and key fit side by side");
		check(frame.viewport.contains(frame.viewport.left, frame.viewport.top), "Map canvas admits drag");
		check(!frame.viewport.contains(frame.key.x, frame.key.y), "Key stays out of drag bounds");
		check(!frame.viewport.contains(frame.close.x, frame.close.y), "Close stays out of drag bounds");
		check(frame.visibleKeyRows > 0 && frame.scrollbar.y + frame.scrollbar.height <= frame.key.y + frame.key.height,
			"Scrollable map key stays inside the panel");
		int entries = MinimapMarkerIcon.values().length + 1;
		check(frame.clampKeyOffset(-1) == 0 && frame.clampKeyOffset(entries) + frame.visibleKeyRows >= entries,
			"Key can show its first and last markers");
	}

	private static void verifyChatBounds(ChatPanelLayout chat, int width, int height) {
		check(chat.left == 0 && chat.bottom == height, "Chat is flush to the bottom-left corner");
		for (int tab = 0; tab < ChatPanelLayout.TAB_COUNT; tab++) {
			check(chat.tabAt(chat.tabBoundary(tab), chat.tabsTop()) == tab, "Tab starts " + tab);
			check(chat.tabAt(chat.tabBoundary(tab + 1) - 1, chat.bottom - 1) == tab, "Tab ends " + tab);
		}
		int right = chat.tabBoundary(ChatPanelLayout.TAB_COUNT);
		check(right <= width - chat.left, "Panel fits the frame");
		check(chat.tabAt(right, chat.tabsTop()) == -1, "Tabs exclude right margin");
		check(chat.tabAt(chat.left, chat.tabsTop() - 1) == -1, "Entry and tabs don't overlap");
		check(chat.tabAt(chat.left, chat.bottom) == -1, "Tabs stop at the viewport edge");
		check(chat.containsBackdrop(chat.left, chat.entryTop(), false), "Compact backdrop covers entry");
		check(!chat.containsBackdrop(chat.left, chat.historyTop(), false), "Compact backdrop excludes history");
		check(chat.containsBackdrop(chat.left, chat.historyTop(), true), "Expanded backdrop covers history");
		check(!chat.containsBackdrop(right, chat.historyTop(), true), "Backdrop excludes right margin");
		check(!chat.containsBackdrop(chat.left, chat.tabsTop(), true), "Backdrop excludes tabs");
		check(!chat.containsHistory(chat.left, chat.entryTop()), "History excludes entry");
	}

	private static void check(boolean condition, String description) {
		if (!condition) {
			throw new AssertionError(description);
		}
	}
}
