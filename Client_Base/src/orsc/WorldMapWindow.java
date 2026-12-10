package orsc;

import orsc.graphics.two.MudClientGraphics;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class WorldMapWindow {
	private static final MinimapMarkerIcon[] ICONS = MinimapMarkerIcon.values();
	private static final int KEY_ROWS = ICONS.length + 1;
	private static final int BACKGROUND = InterfacePalette.PANEL;
	private static final int BORDER = InterfacePalette.BORDER;
	private static final int GOLD = 0xFFDC82;
	private static final int TEXT = InterfacePalette.TEXT;

	static final class Location {
		private static final String SEPARATOR = "(?:\\s*,\\s*|\\s+)";
		private static final Pattern TRIPLE = Pattern.compile("(-?\\d+)" + SEPARATOR + "(-?\\d+)" + SEPARATOR + "[Ll]?(-?\\d+)");
		final int x, y, level;

		private Location(int x, int y, int level) {
			this.x = x;
			this.y = y;
			this.level = level;
		}

		static Location parse(String input) {
			String value = input.trim();
			if (value.startsWith("(") && value.endsWith(")")) value = value.substring(1, value.length() - 1).trim();
			Matcher match = TRIPLE.matcher(value);
			if (!match.matches()) return null;
			try {
				return new Location(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
					Integer.parseInt(match.group(3)));
			} catch (NumberFormatException outOfRange) {
				return null;
			}
		}
	}

	private String input = "";
	private String pendingSearch;
	private String error = "";
	private boolean focused = true;
	private boolean selected;
	private Location flag;
	private Layout layout;
	private MinimapAtlas atlas;
	private double centerX;
	private double centerY;
	private int mouseX = -1;
	private int mouseY = -1;
	private int keyOffset;
	private boolean dragging;
	private boolean closePressed;
	private boolean closeRequested;

	WorldMapWindow(double playerX, double playerY) {
		centerX = playerX;
		centerY = playerY;
	}

	synchronized void press(int x, int y, boolean primary) {
		move(x, y);
		if (!primary || layout == null || closeRequested) return;
		focused = layout.search.contains(x, y);
		selected = false;
		if (focused) return;
		if (layout.find.contains(x, y)) {
			pendingSearch = input;
		} else if (layout.close.contains(x, y)) {
			closePressed = true;
		} else if (layout.viewport.contains(x, y)) {
			dragging = true;
		} else if (layout.maxKeyOffset > 0 && layout.scrollbar.contains(x, y)) {
			int scrollHeight = layout.scrollbar.height - layout.thumbHeight();
			int offset = (y - layout.scrollbar.y - layout.thumbHeight() / 2) * layout.maxKeyOffset
				/ Math.max(1, scrollHeight);
			keyOffset = layout.clampKeyOffset(offset);
		}
	}

	synchronized void move(int x, int y) {
		if (dragging && atlas != null) {
			centerX = atlas.clampX(centerX + (x - mouseX) / (double) layout.viewport.pixelsPerTile);
			centerY = atlas.clampY(centerY - (y - mouseY) / (double) layout.viewport.pixelsPerTile);
		}
		mouseX = x;
		mouseY = y;
	}

	synchronized void release(int x, int y) {
		if (x >= 0 && y >= 0) {
			move(x, y);
			if (closePressed && layout.close.contains(x, y)) requestClose();
		} else {
			mouseX = mouseY = -1;
		}
		dragging = false;
		closePressed = false;
	}

	synchronized void scroll(int x, int y, int amount) {
		if (layout != null && layout.key.contains(x, y)) {
			keyOffset = layout.clampKeyOffset(keyOffset + amount);
		}
	}

	synchronized void key(int code, char character, boolean shortcut) {
		if (code == KeyEvent.VK_ESCAPE) {
			requestClose();
		} else if (focused && !closeRequested) {
			if (shortcut && code == KeyEvent.VK_A) {
				selected = !input.isEmpty();
			} else if (code == KeyEvent.VK_ENTER) {
				pendingSearch = input;
			} else if (code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE && selected) {
				input = selected || input.isEmpty() ? "" : input.substring(0, input.length() - 1);
				selected = false;
				error = "";
			} else if (!shortcut && (character >= '0' && character <= '9' || character == ','
					|| character == ' ' || character == '-' || character == 'L' || character == 'l'
					|| character == '(' || character == ')') && (selected || input.length() < 36)) {
				input = (selected ? "" : input) + character;
				selected = false;
				error = "";
			}
		}
	}

	private void search(MinimapView map, NativeLayeredTerrainSnapshot terrain) {
		Location target = Location.parse(pendingSearch);
		pendingSearch = null;
		focused = true;
		selected = !input.isEmpty();
		if (target == null) {
			error = "Enter X, Y, L";
			return;
		}
		MinimapAtlas destination = map.atlasFor(terrain, target.level);
		if (destination == null || !destination.hasTile(target.x, target.y)) {
			error = destination == null ? "No map for this floor" : "Tile outside mapped area";
			return;
		}
		atlas = destination;
		flag = target;
		centerX = target.x + 0.5;
		centerY = target.y + 0.5;
		dragging = false;
		error = "";
	}

	synchronized void requestClose() {
		closeRequested = true;
		dragging = false;
	}

	synchronized boolean shouldClose() {
		return closeRequested;
	}

	void draw(MudClientGraphics surface, MinimapView map, NativeLayeredTerrainSnapshot terrain,
			  double playerX, double playerY) {
		GameInterfaceSettings.Size size = GameInterfaceSettings.size();
		GameInterfaceSettings.TextSize text = GameInterfaceSettings.textSize();
		String query;
		String hint;
		boolean inputFocused;
		boolean inputSelected;
		Location marker;
		MinimapAtlas active;
		Layout frame;
		double mapX;
		double mapY;
		int pointerX;
		int pointerY;
		int offset;
		boolean isDragging;
		synchronized (this) {
			if (layout == null || !layout.matches(surface.width2, surface.height2, size, text)) {
				layout = new Layout(surface.width2, surface.height2, size, text, surface.fontHeight(text.labelFont));
			}
			if (flag != null && !atlas.matchesWorld(terrain)) flag = null;
			if (flag == null) {
				MinimapAtlas current = map.atlasFor(terrain);
				if (atlas != current) {
					atlas = current;
					centerX = playerX;
					centerY = playerY;
					dragging = false;
				}
			}
			if (pendingSearch != null) search(map, terrain);
			marker = flag;
			query = input;
			hint = error;
			inputFocused = focused;
			inputSelected = selected;
			active = atlas;
			frame = layout;
			mapX = centerX;
			mapY = centerY;
			pointerX = mouseX;
			pointerY = mouseY;
			keyOffset = frame.clampKeyOffset(keyOffset);
			offset = keyOffset;
			isDragging = dragging;
		}

		surface.drawBox(0, 0, frame.width, frame.height, BACKGROUND);
		surface.drawVerticalGradient(0, 0, frame.width, frame.headerHeight, InterfacePalette.HEADER_LIGHT, InterfacePalette.HEADER_DARK);
		surface.drawLineHoriz(0, frame.headerHeight - 1, frame.width, BORDER);
		int baseline = (frame.headerHeight + frame.labelLine) / 2 - 2;
		String title = "World map";
		surface.drawString(title, frame.padding, baseline, GOLD, text.labelFont);
		int hintX = frame.padding * 2 + surface.stringWidth(text.labelFont, title);
		String message = hint.isEmpty() ? "Drag to pan" : hint;
		int hintFont = text.labelFont;
		while (hintFont > 0 && surface.stringWidth(hintFont, message) > frame.close.x - hintX - 4) hintFont--;
		surface.drawString(message, hintX, baseline, hint.isEmpty() ? TEXT : GOLD, hintFont);
		drawSearch(surface, frame, query, inputFocused, inputSelected, frame.find.contains(pointerX, pointerY));
		drawControl(surface, frame.close, frame.close.contains(pointerX, pointerY), true);
		map.drawWorld(surface, frame.viewport, active, mapX, mapY, playerX, playerY,
			isDragging ? -1 : pointerX, isDragging ? -1 : pointerY,
			active != null && terrain != null && active.level == terrain.getLevel(), marker);
		if (active != null && frame.viewport.contains(pointerX, pointerY)) {
			int x = map.paintedTileX(pointerX);
			int y = map.paintedTileY(pointerY);
			if (active.hasTile(x, y)) {
				String coords = "X " + x + "   Y " + y + "   L " + active.level;
				int left = frame.viewport.left + 3;
				int bottom = frame.viewport.bottom - 3;
				surface.drawBoxAlpha(left, bottom - frame.labelLine - 6,
					surface.stringWidth(text.labelFont, coords) + 10, frame.labelLine + 6, InterfacePalette.INSET, 235);
				surface.drawString(coords, left + 5, bottom - 5, TEXT, text.labelFont);
			}
		}
		drawKey(surface, frame, offset);
	}

	private static void drawSearch(MudClientGraphics surface, Layout frame, String input, boolean focused,
								   boolean selected, boolean hoverFind) {
		Rectangle box = frame.search;
		int font = frame.text.labelFont;
		int baseline = box.y + (box.height + frame.labelLine) / 2 - 2;
		int inset = Math.max(3, frame.padding / 2);
		surface.drawBox(box.x, box.y, box.width, box.height, InterfacePalette.INSET);
		surface.drawBoxBorder(box.x, box.width, box.y, box.height, focused ? GOLD : BORDER);
		String value = input.isEmpty() ? "X, Y, L" : input;
		while (value.length() > 1 && surface.stringWidth(font, value) > box.width - 2 * inset - 3) {
			value = value.substring(1);
		}
		int width = surface.stringWidth(font, value);
		if (selected) surface.drawBox(box.x + inset, box.y + 2, width, box.height - 4, BORDER);
		surface.drawString(value, box.x + inset, baseline, TEXT, font);
		if (focused && !selected) {
			int caretX = box.x + inset + (input.isEmpty() ? -2 : width + 1);
			surface.drawLineVert(caretX, box.y + inset, GOLD, box.height - 2 * inset);
		}
		Rectangle button = frame.find;
		surface.drawBox(button.x, button.y, button.width, button.height, hoverFind ? BORDER : InterfacePalette.ROW);
		surface.drawBoxBorder(button.x, button.width, button.y, button.height, BORDER);
		surface.drawColoredStringCentered(button.x + button.width / 2, "Find", TEXT, 0, font, baseline);
	}

	private static void drawKey(MudClientGraphics surface, Layout frame, int offset) {
		Rectangle key = frame.key;
		surface.drawBox(key.x, key.y, key.width, key.height, InterfacePalette.ROW_ALTERNATE);
		surface.drawBoxBorder(key.x, key.width, key.y, key.height, BORDER);
		surface.drawString("Map key", key.x + frame.padding, frame.keyRowsTop - frame.padding, GOLD, frame.text.labelFont);
		surface.drawLineHoriz(key.x + frame.padding, frame.keyRowsTop - 4, key.width - frame.padding * 2, BORDER);
		int left = key.x + frame.padding;
		int iconSize = frame.viewport.markerSize;
		int labelX = left + iconSize + frame.padding;
		for (int row = 0; row < frame.visibleKeyRows && row + offset < KEY_ROWS; row++) {
			int index = row + offset;
			int y = frame.keyRowsTop + row * frame.keyRowHeight;
			int middle = y + frame.keyRowHeight / 2;
			if (index == 0) {
				MinimapView.drawLocalPlayer(surface, left + iconSize / 2, middle, frame.viewport.dotRadius + 1);
			} else {
				MinimapView.drawLocationMarker(surface, left, middle - iconSize / 2, iconSize, ICONS[index - 1].symbol);
			}
			String label = index == 0 ? "You" : ICONS[index - 1].keyLabel;
			surface.drawString(label, labelX, middle + frame.labelLine / 2 - 2, TEXT, frame.text.labelFont);
		}
		if (frame.maxKeyOffset > 0) {
			Rectangle bar = frame.scrollbar;
			int thumb = frame.thumbHeight();
			int top = bar.y + offset * (bar.height - thumb) / frame.maxKeyOffset;
			surface.drawBox(bar.x, bar.y, bar.width, bar.height, InterfacePalette.INSET);
			surface.drawBox(bar.x, top, bar.width, thumb, BORDER);
		}
	}

	static void drawControl(MudClientGraphics surface, Rectangle bounds, boolean hover, boolean close) {
		surface.drawBox(bounds.x, bounds.y, bounds.width, bounds.height, hover ? InterfacePalette.BORDER : InterfacePalette.ROW);
		surface.drawBoxBorder(bounds.x, bounds.width, bounds.y, bounds.height, BORDER);
		int edge = bounds.width / 4;
		int left = bounds.x + edge;
		int top = bounds.y + edge;
		int right = bounds.x + bounds.width - edge - 1;
		int bottom = bounds.y + bounds.height - edge - 1;
		if (close) {
			for (int step = 0; step <= right - left; step++) {
				surface.drawBox(left + step, top + step, 2, 2, TEXT);
				surface.drawBox(right - step, top + step, 2, 2, TEXT);
			}
		} else {
			int arm = Math.max(3, bounds.width / 6);
			surface.drawLineHoriz(left, top, arm, TEXT);
			surface.drawLineHoriz(right - arm + 1, top, arm, TEXT);
			surface.drawLineHoriz(left, bottom, arm, TEXT);
			surface.drawLineHoriz(right - arm + 1, bottom, arm, TEXT);
			surface.drawLineVert(left, top, TEXT, arm);
			surface.drawLineVert(right, top, TEXT, arm);
			surface.drawLineVert(left, bottom - arm + 1, TEXT, arm);
			surface.drawLineVert(right, bottom - arm + 1, TEXT, arm);
		}
	}

	static final class Layout {
		final int width;
		final int height;
		final GameInterfaceSettings.Size size;
		final GameInterfaceSettings.TextSize text;
		final int labelLine;
		final int padding;
		final int headerHeight;
		final MapViewport viewport;
		final Rectangle close;
		final Rectangle search;
		final Rectangle find;
		final Rectangle key;
		final Rectangle scrollbar;
		final int keyRowsTop;
		final int keyRowHeight;
		final int visibleKeyRows;
		final int maxKeyOffset;

		Layout(int width, int height, GameInterfaceSettings.Size size, GameInterfaceSettings.TextSize text, int labelLine) {
			this.width = width;
			this.height = height;
			this.size = size;
			this.text = text;
			this.labelLine = labelLine;
			padding = size.pixels(14);
			int closeSize = size.pixels(32);
			headerHeight = Math.max(size.pixels(52), labelLine + padding * 2);
			close = new Rectangle(width - padding - closeSize, (headerHeight - closeSize) / 2, closeSize, closeSize);
			int keyWidth = Math.min(Math.max(size.pixels(250), labelLine * 12), width / 2);
			int rowTop = headerHeight + Math.max(3, padding / 2);
			int rowHeight = Math.max(size.pixels(30), labelLine + 8);
			int fieldWidth = Math.min(width / 2, Math.max(size.pixels(200), labelLine * 10));
			search = new Rectangle(padding, rowTop, fieldWidth, rowHeight);
			find = new Rectangle(search.x + fieldWidth + padding / 2, rowTop,
				Math.max(size.pixels(55), labelLine * 3), rowHeight);
			int top = rowTop + rowHeight + Math.max(3, padding / 2);
			int bottom = height - padding;
			key = new Rectangle(width - padding - keyWidth, top, keyWidth, bottom - top);
			viewport = new MapViewport(padding, top, key.x - padding, bottom, size, text, labelLine);
			keyRowsTop = top + labelLine + padding * 2;
			keyRowHeight = Math.max(viewport.markerSize, labelLine) + size.pixels(5);
			visibleKeyRows = Math.max(0, (bottom - padding - keyRowsTop) / keyRowHeight);
			maxKeyOffset = Math.max(0, KEY_ROWS - visibleKeyRows);
			scrollbar = new Rectangle(width - padding * 2 - size.pixels(6), keyRowsTop, size.pixels(6),
				Math.max(0, visibleKeyRows * keyRowHeight));
		}

		boolean matches(int width, int height, GameInterfaceSettings.Size size, GameInterfaceSettings.TextSize text) {
			return this.width == width && this.height == height && this.size == size && this.text == text;
		}

		int clampKeyOffset(int offset) {
			return Math.max(0, Math.min(offset, maxKeyOffset));
		}

		int thumbHeight() {
			return Math.min(scrollbar.height, Math.max(size.pixels(20), scrollbar.height * visibleKeyRows / KEY_ROWS));
		}
	}
}
