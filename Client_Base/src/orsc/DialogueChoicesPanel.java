package orsc;

import orsc.graphics.two.GraphicsController;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Layout, rendering, and hit targets for dialogue history and server response choices. */
final class DialogueChoicesPanel {
	static final int CANCEL = -1;
	static final int NO_SELECTION = -2;
	static final int DISMISS_HISTORY = -3;
	static final int TOGGLE_AUTO_CLOSE = -4;
	private static final String HEADING = "Choose a response";
	private static final String AUTO_CLOSE = "Auto close";
	private static final int TEXT_INSET = 2;

	private final int left, top, width, bottom, padding;
	private final int speechHeight, portraitSize, historyLeft, historyRight;
	private final int headerHeight, lineHeight, scrollWidth;
	private final int labelFont, labelHeight, labelAscent, bodyFont, bodyBaseline;
	private final int closeSize;
	private final int footerHeight;
	private final int checkSize;
	private final Rectangle autoCloseButton;
	private final Transcript transcript;
	private final boolean finished;
	private final List<SpeechLine> speech = new ArrayList<>();
	private final List<Response> responses = new ArrayList<>();
	private final int historyMaxScroll, responseMaxScroll;
	private int responseScroll;

	DialogueChoicesPanel(int viewportWidth, int viewportHeight, int anchorBottom, GameInterfaceSettings.Size size,
						 GameInterfaceSettings.TextSize text, GraphicsController surface,
						 boolean numbered, String[] choices, int count, Transcript transcript, boolean finished) {
		padding = size.pixels(12);
		bodyFont = text.bodyFont;
		labelFont = text.labelFont;
		labelAscent = surface.fontAscent(labelFont);
		labelHeight = labelAscent + surface.fontDescent(labelFont) + 1;
		int bodyAscent = surface.fontAscent(bodyFont);
		int bodyHeight = bodyAscent + surface.fontDescent(bodyFont) + 1;
		lineHeight = Math.max(bodyHeight, labelHeight) + 2;
		bodyBaseline = bodyAscent + (lineHeight - bodyHeight) / 2;
		ToIntFunction<String> measure = value -> surface.stringWidth(bodyFont, value);
		this.transcript = transcript;
		this.finished = finished;
		headerHeight = count == 0 ? 0 : labelHeight + padding * 2;
		width = Math.min(viewportWidth - 2 * padding, size.pixels(720));
		left = (viewportWidth - width) / 2;
		bottom = anchorBottom;
		scrollWidth = size.pixels(24);
		closeSize = Math.max(labelHeight + 4, size.pixels(20));

		checkSize = Math.max(size.pixels(13), labelHeight - 3);
		int buttonHeight = Math.max(size.pixels(26), labelHeight + padding);
		footerHeight = transcript == null ? 0 : buttonHeight + padding;
		autoCloseButton = transcript == null ? null : new Rectangle(left + padding,
			bottom - footerHeight, Math.min(width - 2 * padding,
				checkSize + surface.stringWidth(labelFont, AUTO_CLOSE) + 3 * padding),
			buttonHeight);
		int hardLimit = Math.max(1, anchorBottom - padding - footerHeight);
		int responsePadding = count == 0 ? 0 : padding;
		int responseHeight = layoutResponses(numbered, choices, count, measure);
		if (transcript == null) {
			portraitSize = 0;
			historyLeft = 0;
			historyRight = 0;
			speechHeight = 0;
			historyMaxScroll = 0;
			top = bottom - Math.min(headerHeight + responseHeight + responsePadding, hardLimit);
		} else {
			int responseMinimum = count == 0 ? 0 : lineHeight + padding;
			int responseOverhead = headerHeight + responsePadding;
			portraitSize = Math.max(0, Math.min(Math.min(size.pixels(64), width / 7),
				hardLimit - responseOverhead - responseMinimum - padding * 2));
			historyLeft = left + padding * 3 + portraitSize;
			historyRight = left + width - padding * 3 - portraitSize - scrollWidth;
			int textWidth = Math.max(1, historyRight - historyLeft - TEXT_INSET * 2);
			int historyHeight = layoutSpeech(textWidth, size.pixels(4), measure,
				value -> surface.literalStringWidth(labelFont, value));
			int speechMinimum = Math.min(Math.max(portraitSize, lineHeight * 2) + padding * 2,
				Math.max(0, hardLimit - responseOverhead - responseMinimum));
			int halfScreenLimit = anchorBottom - viewportHeight / 2 - footerHeight;
			int panelLimit = Math.min(hardLimit, Math.max(halfScreenLimit,
				speechMinimum + responseOverhead + responseMinimum));
			int responseRoom = panelLimit - speechMinimum - responseOverhead;
			int responseViewport = responseHeight <= responseRoom ? responseHeight
				: Math.min(responseRoom, Math.max(responseMinimum, (panelLimit - responseOverhead) / 2));
			speechHeight = Math.min(Math.max(portraitSize, historyHeight) + padding * 2,
				panelLimit - responseOverhead - responseViewport);
			top = bottom - footerHeight - speechHeight - responseOverhead - responseViewport;
			historyMaxScroll = Math.max(0, historyHeight - (speechHeight - padding * 2));
		}
		responseMaxScroll = Math.max(0, responseHeight - (visibleBottom() - visibleTop()));
	}

	private int layoutResponses(boolean numbered, String[] choices, int count, ToIntFunction<String> measure) {
		int textWidth = Math.max(1, width - scrollWidth - padding * 4);
		int offset = 0;
		for (int choice = 0; choice < count; choice++) {
			String response = numbered ? (choice + 1) + ". " + choices[choice] : choices[choice];
			List<String> lines = ClericTextLayout.wrap(response, textWidth, measure);
			int rowHeight = Math.max(1, lines.size()) * lineHeight + padding;
			responses.add(new Response(lines, offset, rowHeight));
			offset += rowHeight;
		}
		return offset;
	}

	private int layoutSpeech(int textWidth, int entryGap, ToIntFunction<String> measure,
							 ToIntFunction<String> measureLabel) {
		Transcript.Entry previous = null;
		int offset = 0;
		for (Transcript.Entry entry : transcript.entries) {
			if (previous != null) offset += entryGap;
			if (previous == null || previous.player != entry.player || !previous.speaker.equals(entry.speaker)) {
				for (String row : ClericTextLayout.wrap(entry.speaker, textWidth, measureLabel)) {
					speech.add(new SpeechLine(row, measureLabel.applyAsInt(row), entry.player, true, offset));
					offset += lineHeight;
				}
			}
			List<String> rows = ClericTextLayout.wrap(entry.line, textWidth, measure);
			if (rows.size() == 2 && measure.applyAsInt(rows.get(1)) < textWidth / 3) {
				List<String> balanced = ClericTextLayout.wrap(entry.line, textWidth * 4 / 5, measure);
				if (balanced.size() == rows.size()) rows = balanced;
			}
			for (String row : rows) {
				speech.add(new SpeechLine(row, measure.applyAsInt(row), entry.player, false, offset));
				offset += lineHeight;
			}
			previous = entry;
		}
		return offset;
	}

	boolean contains(int x, int y) {
		return x >= left && x < left + width && y >= top && y < bottom;
	}

	boolean inTranscript(int x, int y) {
		return transcript != null && contains(x, y) && y < top + speechHeight;
	}

	int activate(int mouseX, int mouseY) {
		if (!contains(mouseX, mouseY)) return CANCEL;
		if (autoCloseButton != null && autoCloseButton.contains(mouseX, mouseY)) return TOGGLE_AUTO_CLOSE;
		if (finished && mouseX >= left + width - padding - closeSize && mouseX < left + width - padding
			&& mouseY >= top + padding / 2 && mouseY < top + padding / 2 + closeSize) {
			return DISMISS_HISTORY;
		}
		if (inTranscript(mouseX, mouseY)) {
			if (historyMaxScroll > 0 && mouseX >= historyRight && mouseX < historyRight + scrollWidth) {
				scrollTranscript(mouseY < top + speechHeight / 2 ? -3 : 3);
			}
			return NO_SELECTION;
		}
		if (responseMaxScroll > 0 && mouseX >= responseScrollX() && mouseX < responseScrollX() + scrollWidth
			&& mouseY >= visibleTop() && mouseY < visibleBottom()) {
			scrollRows(mouseY < (visibleTop() + visibleBottom()) / 2 ? -1 : 1);
			return NO_SELECTION;
		}
		int response = optionAt(mouseX, mouseY);
		return response == CANCEL ? NO_SELECTION : response;
	}

	void scrollRows(int direction) {
		responseScroll = clamp(responseScroll + direction * lineHeight, responseMaxScroll);
	}

	void scrollTranscript(int rows) {
		if (transcript == null || rows == 0) return;
		int offset = clamp(historyScroll() + rows * lineHeight, historyMaxScroll);
		transcript.scrollFromTop = offset == historyMaxScroll ? Transcript.FOLLOW_LATEST : offset;
	}

	int historyScroll() {
		return transcript.scrollFromTop == Transcript.FOLLOW_LATEST ? historyMaxScroll
			: clamp(transcript.scrollFromTop, historyMaxScroll);
	}

	private static int clamp(int value, int maximum) {
		return Math.max(0, Math.min(maximum, value));
	}

	int optionAt(int x, int y) {
		if (x < left + padding || x >= responseRight() || y < visibleTop() || y >= visibleBottom()) {
			return CANCEL;
		}
		int offset = y - visibleTop() + responseScroll;
		for (int option = 0; option < responses.size(); option++) {
			Response response = responses.get(option);
			if (offset < response.offset + response.height) return option;
		}
		return CANCEL;
	}

	@FunctionalInterface
	interface PortraitPainter {
		void draw(int x, int y, int size, boolean player);
	}

	void draw(GraphicsController surface, int mouseX, int mouseY, boolean autoClose, PortraitPainter portraits) {
		surface.drawBoxAlpha(left, top, width, bottom - top, InterfacePalette.PANEL, 224);
		surface.drawBoxBorder(left, width, top, bottom - top, InterfacePalette.BORDER);
		if (transcript != null) {
			drawTranscript(surface, portraits, mouseX, mouseY);
			drawAutoClose(surface, mouseX, mouseY, autoClose);
		}
		if (responses.isEmpty()) return;

		surface.drawString(HEADING, left + padding * 2, top + speechHeight + padding + labelAscent,
			0xFFDC82, labelFont);
		int highlighted = optionAt(mouseX, mouseY);
		surface.setClip(left + 1, responseRight(), visibleBottom(), visibleTop());
		try {
			for (int option = 0; option < responses.size(); option++) {
				Response response = responses.get(option);
				int y = visibleTop() + response.offset - responseScroll;
				if (y + response.height <= visibleTop() || y >= visibleBottom()) continue;
				int color = option == highlighted ? 0xFFDC82 : 0xFFFFFF;
				if (option == highlighted) {
					surface.drawBoxAlpha(left + padding, y, responseRight() - left - padding,
						response.height, InterfacePalette.CONTROL_SELECTED, 176);
				}
				int baseline = y + padding / 2 + bodyBaseline;
				for (String line : response.lines) {
					surface.drawString(line, left + padding * 2, baseline, color, bodyFont);
					baseline += lineHeight;
				}
			}
		} finally {
			surface.clearClip();
		}
		if (responseMaxScroll > 0) {
			drawScrollControls(surface, responseScrollX(), visibleTop(), visibleBottom(), responseScroll, responseMaxScroll);
		}
	}

	private void drawAutoClose(GraphicsController surface, int mouseX, int mouseY, boolean checked) {
		Rectangle button = autoCloseButton;
		int color = button.contains(mouseX, mouseY) ? InterfacePalette.CONTROL_HOVER : InterfacePalette.ROW;
		surface.drawBoxAlpha(button.x, button.y, button.width, button.height, color, 224);
		int checkX = button.x + padding / 2;
		int checkY = button.y + (button.height - checkSize) / 2;
		surface.drawBox(checkX, checkY, checkSize, checkSize, checked ? InterfacePalette.CONTROL_SELECTED : InterfacePalette.INSET);
		surface.drawBoxBorder(checkX, checkSize, checkY, checkSize, InterfacePalette.BORDER);
		int baseline = labelBaseline(button.y, button.height);
		if (checked) {
			surface.drawColoredStringCentered(checkX + checkSize / 2, "X", InterfacePalette.TEXT, 0, labelFont, baseline);
		}
		surface.drawString(AUTO_CLOSE, checkX + checkSize + padding / 2, baseline, InterfacePalette.TEXT, labelFont);
	}

	private void drawTranscript(GraphicsController surface, PortraitPainter portraits, int mouseX, int mouseY) {
		int portTop = top + padding;
		int portBottom = top + speechHeight - padding;
		int offset = historyScroll();
		if (portraitSize > 0) {
			int portraitY = top + (speechHeight - portraitSize) / 2;
			portraits.draw(left + 2 * padding, portraitY, portraitSize, true);
			portraits.draw(left + width - 2 * padding - portraitSize, portraitY, portraitSize, false);
		}
		surface.setClip(historyLeft, historyRight, portBottom, portTop);
		try {
			for (SpeechLine row : speech) {
				int y = portTop + row.offset - offset;
				if (y + lineHeight <= portTop || y >= portBottom) continue;
				int x = row.player ? historyLeft + TEXT_INSET : historyRight - TEXT_INSET - row.width;
				if (row.label) {
					surface.drawLiteralString(row.text, x, labelBaseline(y, lineHeight), 0xFFDC82, labelFont);
				} else {
					surface.drawString(row.text, x, y + bodyBaseline, 0xFFFFFF, bodyFont);
				}
			}
		} finally {
			surface.clearClip();
		}
		if (historyMaxScroll > 0) {
			drawScrollControls(surface, historyRight, portTop, portBottom, offset, historyMaxScroll);
		}
		if (finished) {
			int closeX = left + width - padding - closeSize;
			int closeY = top + padding / 2;
			int color = mouseX >= closeX && mouseX < closeX + closeSize && mouseY >= closeY
				&& mouseY < closeY + closeSize ? InterfacePalette.CONTROL_SELECTED : InterfacePalette.ROW;
			surface.drawBoxAlpha(closeX, closeY, closeSize, closeSize, color, 224);
			surface.drawColoredStringCentered(closeX + closeSize / 2, "X", 0xFFFFFF, 0, labelFont,
				labelBaseline(closeY, closeSize));
		}
	}

	private void drawScrollControls(GraphicsController surface, int x, int y, int end, int offset, int maximum) {
		int middle = (y + end) / 2;
		drawScrollControl(surface, x, y, middle, "^", offset > 0);
		drawScrollControl(surface, x, middle, end, "v", offset < maximum);
	}

	private void drawScrollControl(GraphicsController surface, int x, int y, int end, String arrow, boolean enabled) {
		surface.drawBoxAlpha(x, y, scrollWidth, end - y, InterfacePalette.ROW, 224);
		surface.drawColoredStringCentered(x + scrollWidth / 2, arrow,
			enabled ? 0xFFFFFF : InterfacePalette.SCROLL_THUMB, 0, labelFont, labelBaseline(y, end - y));
	}

	private int labelBaseline(int y, int height) {
		return y + (height - labelHeight) / 2 + labelAscent;
	}

	private int responseScrollX() {
		return left + width - padding - scrollWidth;
	}

	private int responseRight() {
		return responseMaxScroll > 0 ? responseScrollX() : left + width - padding;
	}

	private int visibleTop() {
		return top + speechHeight + headerHeight;
	}

	private int visibleBottom() {
		return bottom - footerHeight - (responses.isEmpty() ? 0 : padding);
	}

	static final class Transcript {
		private static final int MAX_ENTRIES = 128;
		private static final int FOLLOW_LATEST = -1;
		private final List<Entry> entries = new ArrayList<>();
		private int scrollFromTop = FOLLOW_LATEST;

		boolean isEmpty() {
			return entries.isEmpty();
		}

		void add(String speaker, boolean player, String line) {
			if (entries.size() == MAX_ENTRIES) entries.remove(0);
			entries.add(new Entry(speaker, player, line));
		}

		void clear() {
			entries.clear();
			scrollFromTop = FOLLOW_LATEST;
		}

		private static final class Entry {
			final String speaker;
			final boolean player;
			final String line;

			Entry(String speaker, boolean player, String line) {
				this.speaker = speaker;
				this.player = player;
				this.line = line;
			}
		}
	}

	private static final class SpeechLine {
		final String text;
		final boolean player, label;
		final int width, offset;

		SpeechLine(String text, int width, boolean player, boolean label, int offset) {
			this.text = text;
			this.width = width;
			this.player = player;
			this.label = label;
			this.offset = offset;
		}
	}

	private static final class Response {
		final List<String> lines;
		final int offset, height;

		Response(List<String> lines, int offset, int height) {
			this.lines = lines;
			this.offset = offset;
			this.height = height;
		}
	}
}
