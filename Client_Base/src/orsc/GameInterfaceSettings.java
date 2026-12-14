package orsc;

import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/** Local preferences for the game interface. */
public final class GameInterfaceSettings {
	static final String UI_SIZE_KEY = "game_ui_size";
	static final String TEXT_SIZE_KEY = "game_ui_text_size";
	static final String CHAT_BACKGROUND_KEY = "game_ui_chat_background";
	private static final String DIALOGUE_AUTO_CLOSE_KEY = "game_ui_dialogue_auto_close";

	private static Size size = Size.STANDARD;
	private static final Map<Element, Size> elementSizes = new EnumMap<>(Element.class);
	private static TextSize textSize = TextSize.STANDARD;
	private static boolean chatBackground;
	private static boolean dialogueAutoClose;
	private static final String HIDE_UPPER_FLOORS_KEY = "hide_upper_floors";
	private static boolean hideUpperFloors = true;

	public static boolean upperFloorsHidden() {
		return hideUpperFloors;
	}

	static void toggleUpperFloors() {
		hideUpperFloors = !hideUpperFloors;
	}

	private GameInterfaceSettings() {
	}

	public static Size size() {
		return size.fits(RenderSurfaceSettings.getHeight());
	}

	public static Size size(Element element) {
		return sizePreference(element).fits(RenderSurfaceSettings.getHeight());
	}

	static Size sizePreference(Element element) {
		return elementSizes.getOrDefault(element, size);
	}

	static Size sizePreference() {
		return size;
	}

	static String sizeLabel() {
		return elementSizes.isEmpty() ? sizeLabel(size) : "Custom";
	}

	static String sizeLabel(Element element) {
		return sizeLabel(sizePreference(element));
	}

	private static String sizeLabel(Size preference) {
		Size fitted = preference.fits(RenderSurfaceSettings.getHeight());
		return preference.label + (fitted == preference ? "" : " (fits at " + fitted.label + ")");
	}

	public static TextSize textSize() {
		return textSize;
	}

	static boolean chatBackground() {
		return chatBackground;
	}

	static void toggleChatBackground() {
		chatBackground = !chatBackground;
	}

	static boolean dialogueAutoClose() {
		return dialogueAutoClose;
	}

	static void toggleDialogueAutoClose() {
		dialogueAutoClose = !dialogueAutoClose;
	}

	static void cycleSize() {
		if (elementSizes.isEmpty()) size = size.nextPreset();
		elementSizes.clear();
	}

	static void cycleSize(Element element) {
		setSize(element, sizePreference(element).nextPreset());
		normalizeElementSizes();
	}

	private static void setSize(Element element, Size choice) {
		if (choice == size) elementSizes.remove(element);
		else elementSizes.put(element, choice);
	}

	private static void normalizeElementSizes() {
		if (elementSizes.size() != Element.ALL.length) return;
		Size first = sizePreference(Element.ALL[0]);
		for (Size choice : elementSizes.values()) {
			if (choice != first) return;
		}
		size = first;
		elementSizes.clear();
	}

	static void cycleTextSize() {
		TextSize[] choices = TextSize.values();
		textSize = choices[(textSize.ordinal() + 1) % choices.length];
	}

	static void loadFromClientSettings(Properties properties) {
		hideUpperFloors = !"false".equalsIgnoreCase(properties.getProperty(HIDE_UPPER_FLOORS_KEY));
		chatBackground = Boolean.parseBoolean(properties.getProperty(CHAT_BACKGROUND_KEY));
		dialogueAutoClose = Boolean.parseBoolean(properties.getProperty(DIALOGUE_AUTO_CLOSE_KEY));
		size = Size.fromSetting(properties.getProperty(UI_SIZE_KEY), Size.STANDARD);
		elementSizes.clear();
		for (Element element : Element.ALL) {
			setSize(element, Size.fromSetting(properties.getProperty(element.key), size));
		}
		normalizeElementSizes();
		textSize = TextSize.STANDARD;
		for (TextSize choice : TextSize.values()) {
			if (choice.id.equals(properties.getProperty(TEXT_SIZE_KEY))) {
				textSize = choice;
			}
		}
	}

	static void saveToClientSettings(Properties properties) {
		properties.setProperty(HIDE_UPPER_FLOORS_KEY, Boolean.toString(hideUpperFloors));
		properties.setProperty(CHAT_BACKGROUND_KEY, Boolean.toString(chatBackground));
		properties.setProperty(DIALOGUE_AUTO_CLOSE_KEY, Boolean.toString(dialogueAutoClose));
		properties.setProperty(UI_SIZE_KEY, Integer.toString(size.percent));
		for (Element element : Element.ALL) {
			Size choice = elementSizes.get(element);
			if (choice == null) properties.remove(element.key);
			else properties.setProperty(element.key, Integer.toString(choice.percent));
		}
		properties.setProperty(TEXT_SIZE_KEY, textSize.id);
	}

	public enum Element {
		TOOLBAR("toolbar", "Toolbar"),
		INVENTORY("inventory", "Inventory and equipment"),
		MINIMAP("minimap", "Minimap"),
		ACCOMPLISHMENTS("accomplishments", "Skills and quests"),
		MAGE("mage", "Mage"),
		CLERIC("cleric", "Cleric"),
		PRAYER("prayer", "Prayer"),
		SUMMONING("summoning", "Summoning"),
		SOCIAL("social", "Social"),
		SETTINGS("settings", "Settings"),
		CHAT("chat", "Chat bar"),
		DIALOGUE("dialogue", "NPC dialogue"),
		CRAFTING("crafting", "Crafting"),
		SHOP("shop", "Shops");

		static final Element[] ALL = values();
		final String key;
		final String label;

		Element(String id, String label) {
			key = UI_SIZE_KEY + "_" + id;
			this.label = label;
		}
	}

	public enum Size {
		HALF(50, "0.5x"), COMPACT(75, "0.75x"), STANDARD(100, "1x"), LARGE(125, "1.25x"), EXTRA_LARGE(150, "1.5x"), DOUBLE(200, "2x");

		final int percent;
		final String label;

		Size(int percent, String label) {
			this.percent = percent;
			this.label = label;
		}

		static Size fromSetting(String value, Size fallback) {
			for (Size choice : values()) {
				if (Integer.toString(choice.percent).equals(value)) return choice;
			}
			return fallback;
		}

		Size nextPreset() {
			switch (this) {
				case HALF:
				case COMPACT:
					return STANDARD;
				case STANDARD:
				case LARGE:
					return EXTRA_LARGE;
				case EXTRA_LARGE:
					return DOUBLE;
				default:
					return HALF;
			}
		}

		public int pixels(int baseline) {
			return (baseline * percent + 50) / 100;
		}

		Size fits(int viewportHeight) {
			return viewportHeight < 1080 && percent > LARGE.percent ? LARGE : this;
		}
	}

	public enum TextSize {
		SMALL("small", "Small", 4, 3),
		MEDIUM("medium", "Medium", 5, 4),
		STANDARD("standard", "Large", 6, 5),
		EXTRA_LARGE("extra-large", "Extra large", 7, 6);

		final String id;
		final String label;
		public final int bodyFont;
		public final int labelFont;

		TextSize(String id, String label, int bodyFont, int labelFont) {
			this.id = id;
			this.label = label;
			this.bodyFont = bodyFont;
			this.labelFont = labelFont;
		}
	}
}
