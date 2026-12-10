package orsc;

import com.openrsc.data.DataFileDecrypter;
import com.openrsc.data.DataOperations;
import orsc.graphics.Renderer2DFrame;
import orsc.graphics.Renderer2DFrame.TextCommand.GlyphCommand;
import orsc.graphics.two.Fonts;
import orsc.graphics.two.MudClientGraphics;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises wrapped response bounds and preserves server IDs through clipping and scrolling. */
public final class DialogueChoicesPanelFixture {
	private static final MudClientGraphics SURFACE = new MudClientGraphics(1920, 1080, 1);

	public static void main(String[] args) throws Exception {
		System.setProperty("spoiledmilk.openglWorldUiReplay", "true");
		loadFonts();
		SURFACE.loggedIn = true;
		verifyGlyphClipping();
		verifyTranscriptRendering();
		DialogueChoicesPanel panel = new DialogueChoicesPanel(1920, 1080, 870, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, SURFACE, true,
			new String[] {"First response", "Second response", "Third response"}, 3, null, false);
		check(panel.optionAt(960, 755) == 0, "First row retains index zero");
		check(panel.optionAt(960, 792) == 1, "Second row retains index one");
		check(panel.activate(960, 830) == 2, "Third row retains index two");
		check(panel.activate(100, 830) == DialogueChoicesPanel.CANCEL, "Outside click cancels");

		String[] responses = new String[20];
		Arrays.fill(responses, "A longer response with enough text to wrap onto another line at this interface size.");
		DialogueChoicesPanel compact = new DialogueChoicesPanel(800, 540, 245, GameInterfaceSettings.Size.EXTRA_LARGE,
			GameInterfaceSettings.TextSize.EXTRA_LARGE, SURFACE, true, responses, 20, null, false);
		int firstResponseY = firstOptionY(compact, 400, 0, 245);
		check(compact.optionAt(400, firstResponseY + 34) == 0,
			"All wrapped lines are in the same response hit target");
		check(compact.activate(749, 210) == DialogueChoicesPanel.NO_SELECTION, "Scrollbar owns its click");
		compact.scrollRows(100);
		check(compact.activate(400, 220) == 19, "Last response is reachable at largest settings");
		compact.scrollRows(-100);
		check(compact.activate(400, firstResponseY) == 0, "Scrolling back restores the first response");
		DialogueChoicesPanel.Transcript transcript = new DialogueChoicesPanel.Transcript();
		transcript.add("Banker", false, "Good day, how may I help you?");
		DialogueChoicesPanel conversation = new DialogueChoicesPanel(1920, 1080, 870, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, SURFACE, true,
			new String[] {"First response", "Second response", "Third response"}, 3, transcript, false);
		check(conversation.activate(655, 620) == DialogueChoicesPanel.NO_SELECTION, "Clicking a portrait keeps choices open");
		check(conversation.activate(960, 749) == 1, "Speech and footer leave the second choice clickable");
		check(conversation.activate(620, 840) == DialogueChoicesPanel.TOGGLE_AUTO_CLOSE,
			"The active transcript has a distinct footer toggle");
		check(conversation.optionAt(620, 840) == DialogueChoicesPanel.CANCEL, "The toggle cannot activate a response");
		check(conversation.activate(1530, 792) == DialogueChoicesPanel.CANCEL, "Outside the portrait panel still cancels");

		String lengthySpeech = String.join(" ", java.util.Collections.nCopies(120, "Long line"));
		transcript.add("Banker", false, lengthySpeech);
		DialogueChoicesPanel overflowing = new DialogueChoicesPanel(960, 540, 380, GameInterfaceSettings.Size.EXTRA_LARGE,
			GameInterfaceSettings.TextSize.EXTRA_LARGE, SURFACE, true, responses, responses.length, transcript, false);
		check(overflowing.optionAt(480, 299) >= 0, "A long line leaves space for responses at 540p");
		overflowing.scrollRows(200);
		check(overflowing.activate(480, 299) == 19, "The final response remains reachable below speech");

		transcript.clear();
		transcript.add("Banker", false, "First line");
		transcript.add("Banker", false, "Second line");
		transcript.add("Banker", false, "Third line");
		DialogueChoicesPanel spaced = historyPanel(transcript, false);
		check(spaced.contains(960, 686) && !spaced.contains(960, 685),
			"Same speaker entries have two four-pixel gaps");

		transcript.clear();
		transcript.add("Banker", false, "This longer sentence needs to wrap onto another line at the default history width");
		transcript.add("Banker", false, "Next line");
		DialogueChoicesPanel wrapped = historyPanel(transcript, false);
		check(wrapped.contains(960, 690) && !wrapped.contains(960, 689),
			"A wrapped sentence adds only one gap before the next entry");

		transcript.clear();
		for (int i = 0; i < 24; i++) transcript.add("Banker", false, "Earlier line " + i);
		DialogueChoicesPanel history = historyPanel(transcript, false);
		check(history.contains(960, 540) && !history.contains(960, 539), "Transcript grows up to the midpoint");
		check(history.historyScroll() > 0, "Conversation initially follows the newest line");
		history.scrollTranscript(-4);
		int readingOffset = history.historyScroll();
		transcript.add("You", true, "Thank you!");
		history = historyPanel(transcript, true);
		check(history.historyScroll() == readingOffset, "New lines and completion preserve the reading position");
		history.scrollTranscript(100);
		transcript.add("Another banker", false, "Indeed.");
		DialogueChoicesPanel newer = historyPanel(transcript, true);
		check(newer.historyScroll() > history.historyScroll(), "Scrolling back to the end follows new lines");
		check(newer.activate(1296, 551) == DialogueChoicesPanel.DISMISS_HISTORY, "A finished transcript can be dismissed");
		check(newer.activate(960, 600) == DialogueChoicesPanel.NO_SELECTION, "Clicks in the transcript stay in the panel");
		check(newer.activate(620, 840) == DialogueChoicesPanel.TOGGLE_AUTO_CLOSE, "Finished history offers Auto close");
		verifyAutoCloseLifecycle();
		System.out.println("PASS complete dialogue text, glyph clipping, response IDs, and Auto close");
	}

	private static void loadFonts() throws Exception {
		byte[] archive = Files.readAllBytes(Paths.get("Client_Base/Cache/video/library.orsc"));
		int size = readMedium(archive, 0);
		int compressed = readMedium(archive, 3);
		byte[] library = new byte[size];
		if (size == compressed) System.arraycopy(archive, 6, library, 0, size);
		else DataFileDecrypter.unpackData(library, size, archive, compressed, 6);
		for (String name : new String[]{"h11p", "h12b", "h12p", "h13b", "h14b", "h16b", "h20b", "h24b"}) {
			Fonts.addFont(DataOperations.loadData(name + ".jf", 0, library));
		}
	}

	private static int readMedium(byte[] bytes, int i) {
		return (bytes[i] & 255) << 16 | (bytes[i + 1] & 255) << 8 | (bytes[i + 2] & 255);
	}

	private static void verifyGlyphClipping() {
		MudClientGraphics surface = new MudClientGraphics(100, 60, 1);
		surface.loggedIn = true;
		Arrays.fill(surface.pixelData, 0x345678);
		surface.drawString("Why?", 22, 29, 0xFFFFFF, 6);
		int[] full = surface.pixelData.clone();
		for (int[] clip : new int[][]{{28, 62, 30, 19}, {22, 41, 29, 14}}) {
			int[] expected = full.clone();
			for (int y = 0; y < 60; y++) {
				for (int x = 0; x < 100; x++) {
					if (x < clip[0] || x >= clip[1] - 1 || y >= clip[2] - 1 || y < clip[3]) {
						expected[y * 100 + x] = 0x345678;
					}
				}
			}
			Arrays.fill(surface.pixelData, 0x345678);
			int[] replay = surface.pixelData.clone();
			beginTextCapture(surface);
			surface.setClip(clip[0], clip[1], clip[2], clip[3]);
			surface.drawString("Why?", 22, 29, 0xFFFFFF, 6);
			for (Renderer2DFrame.TextCommand command : surface.consumeRenderer2DFrame().getTextCommands()) {
				for (GlyphCommand glyph : command.getGlyphs()) {
					for (int row = 0; row < glyph.getHeight(); row++) {
						int source = glyph.getDataAddress() + (glyph.getSourceY() + row) * glyph.getSourceWidth()
							+ glyph.getSourceX();
						int dest = (glyph.getY() + row) * 100 + glyph.getX();
						for (int col = 0; col < glyph.getWidth(); col++) {
							if (glyph.getFontData()[source + col] != 0) replay[dest + col] = glyph.getColor();
						}
					}
				}
			}
			check(Arrays.equals(surface.pixelData, expected), "Software glyphs obey all four clip boundaries");
			check(Arrays.equals(replay, expected), "OpenGL glyph commands retain every visible pixel");
			surface.clearClip();
		}
	}

	private static void verifyTranscriptRendering() {
		String speaker = "Enchanting Tutor";
		String[] lines = {"Life runes are used for summoning", "With a body rune you can summon a Broodling spider",
			"Here's a couple, try summoning one then talk to me again"};
		verifyRenderedText(746, GameInterfaceSettings.Size.STANDARD, GameInterfaceSettings.TextSize.STANDARD,
			speaker, lines);
		verifyRenderedText(512, GameInterfaceSettings.Size.LARGE, GameInterfaceSettings.TextSize.EXTRA_LARGE,
			"Enchanting Tutor and Keeper of the Northern Workshop", new String[]{"Try summoning one then talk to me again"});
	}

	private static void verifyRenderedText(int width, GameInterfaceSettings.Size size,
			GameInterfaceSettings.TextSize text, String speaker, String[] lines) {
		DialogueChoicesPanel.Transcript transcript = new DialogueChoicesPanel.Transcript();
		for (String line : lines) transcript.add(speaker, false, line);
		DialogueChoicesPanel panel = new DialogueChoicesPanel(width, 700, 655, size, text, SURFACE,
			false, new String[0], 0, transcript, true);
		check(panel.historyScroll() == 0, "These transcripts fit without scrolling");
		beginTextCapture(SURFACE);
		panel.draw(SURFACE, -1, -1, false, (x, y, portraitSize, player) -> {});
		List<Integer> actualSpeaker = new ArrayList<>();
		List<Integer> actualLines = new ArrayList<>();
		for (Renderer2DFrame.TextCommand command : SURFACE.consumeRenderer2DFrame().getTextCommands()) {
			for (GlyphCommand glyph : command.getGlyphs()) {
				if (!panel.inTranscript(glyph.getX(), glyph.getY())) continue;
				check(glyph.getWidth() == glyph.getSourceWidth() && glyph.getHeight() == glyph.getSourceHeight(),
					"Transcript text and shadows fit within the clip");
				if (glyph.getColor() == 0xFFDC82) addVisibleGlyph(actualSpeaker, glyph);
				else if (glyph.getColor() == 0xFFFFFF && glyph.getX() < width - size.pixels(44)) {
					addVisibleGlyph(actualLines, glyph);
				}
			}
		}
		check(actualSpeaker.equals(referenceGlyphs(speaker, text.labelFont)), "The full speaker name is drawn");
		check(actualLines.equals(referenceGlyphs(String.join(" ", lines), text.bodyFont)), "Every dialogue character is drawn");
	}

	private static List<Integer> referenceGlyphs(String text, int font) {
		beginTextCapture(SURFACE);
		SURFACE.drawLiteralString(text, 6, 40, 0xFFFFFF, font);
		List<Integer> result = new ArrayList<>();
		for (GlyphCommand glyph : SURFACE.consumeRenderer2DFrame().getTextCommands()[0].getGlyphs()) {
			if (glyph.getColor() == 0xFFFFFF) addVisibleGlyph(result, glyph);
		}
		return result;
	}

	private static void addVisibleGlyph(List<Integer> addresses, GlyphCommand glyph) {
		int start = glyph.getDataAddress();
		int end = start + glyph.getSourceWidth() * glyph.getSourceHeight();
		for (int pixel = start; pixel < end; pixel++) {
			if (glyph.getFontData()[pixel] != 0) {
				addresses.add(start);
				return;
			}
		}
	}

	private static void beginTextCapture(MudClientGraphics surface) {
		surface.beginRenderer2DFrame();
		surface.setRenderer2DPhase(Renderer2DFrame.Phase.UI_OVERLAY);
	}

	private static int firstOptionY(DialogueChoicesPanel panel, int x, int option, int bottom) {
		for (int y = 0; y < bottom; y++) {
			if (panel.optionAt(x, y) == option) return y;
		}
		throw new AssertionError("Response " + option + " is visible");
	}

	private static void verifyAutoCloseLifecycle() throws Exception {
		// Exercise the real client handlers without opening a game connection or window.
		Field singleton = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		singleton.setAccessible(true);
		mudclient client = (mudclient) ((sun.misc.Unsafe) singleton.get(null)).allocateInstance(mudclient.class);
		DialogueChoicesPanel.Transcript transcript = new DialogueChoicesPanel.Transcript();
		field("dialogueHistory").set(client, transcript);
		field("dialogueHistoryScroll").set(client, new AtomicInteger());
		field("dialogueScroll").set(client, new AtomicInteger());
		GameInterfaceSettings.loadFromClientSettings(new Properties());
		check(!GameInterfaceSettings.dialogueAutoClose(), "Existing players start with manual dismissal");
		transcript.add("Banker", false, "Goodbye");
		field("dialogueId").setInt(client, 1);
		client.closeDialoguePresentation(1);
		check(!transcript.isEmpty(), "Manual mode retains completed history");

		GameInterfaceSettings.toggleDialogueAutoClose();
		Properties saved = new Properties();
		GameInterfaceSettings.saveToClientSettings(saved);
		GameInterfaceSettings.loadFromClientSettings(new Properties());
		GameInterfaceSettings.loadFromClientSettings(saved);
		check(GameInterfaceSettings.dialogueAutoClose(), "Auto close reloads from the saved settings");

		transcript.clear();
		transcript.add("Banker", false, "Can I help you?");
		field("dialogueId").setInt(client, 2);
		field("dialogueMenuId").setInt(client, 2);
		field("optionsMenuShow").setBoolean(client, true);
		client.closeDialoguePresentation(1);
		check(!transcript.isEmpty() && field("optionsMenuShow").getBoolean(client), "A stale close preserves current speech and choices");
		client.closeDialoguePresentation(2);
		check(transcript.isEmpty() && !field("optionsMenuShow").getBoolean(client),
			"Auto close dismisses the transcript and its choices on matching completion");

		transcript.add("Banker", false, "One moment");
		field("dialogueId").setInt(client, 3);
		field("dialogueMenuId").setInt(client, 4);
		field("optionsMenuShow").setBoolean(client, true);
		client.closeDialoguePresentation(3);
		check(transcript.isEmpty() && field("optionsMenuShow").getBoolean(client), "Closing dialogue leaves an unrelated options menu open");
	}

	private static Field field(String name) throws ReflectiveOperationException {
		Field field = mudclient.class.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	private static DialogueChoicesPanel historyPanel(DialogueChoicesPanel.Transcript transcript, boolean finished) {
		return new DialogueChoicesPanel(1920, 1080, 870, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, SURFACE, true, new String[0], 0, transcript, finished);
	}

	private static void check(boolean condition, String description) {
		if (!condition) throw new AssertionError(description);
	}
}
