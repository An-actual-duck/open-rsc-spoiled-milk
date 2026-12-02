package orsc;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises wrapped response bounds and preserves server IDs through clipping and scrolling. */
public final class DialogueChoicesPanelFixture {
	public static void main(String[] args) throws Exception {
		DialogueChoicesPanel panel = new DialogueChoicesPanel(1920, 1080, 870, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, 24, 19, true,
			new String[] {"First response", "Second response", "Third response"}, 3, value -> value.length() * 10, null, false);
		check(panel.optionAt(960, 755) == 0, "First row retains index zero");
		check(panel.optionAt(960, 792) == 1, "Second row retains index one");
		check(panel.activate(960, 830) == 2, "Third row retains index two");
		check(panel.activate(100, 830) == DialogueChoicesPanel.CANCEL, "Outside click cancels");

		String[] responses = new String[20];
		Arrays.fill(responses, "A longer response with enough text to wrap onto another line at this interface size.");
		DialogueChoicesPanel compact = new DialogueChoicesPanel(800, 540, 245, GameInterfaceSettings.Size.EXTRA_LARGE,
			GameInterfaceSettings.TextSize.EXTRA_LARGE, 29, 24, true, responses, 20, value -> value.length() * 14, null, false);
		check(compact.optionAt(400, 82) == 0 && compact.optionAt(400, 114) == 0,
			"All wrapped lines are in the same response hit target");
		check(compact.activate(749, 210) == DialogueChoicesPanel.NO_SELECTION, "Scrollbar owns its click");
		compact.scrollRows(100);
		check(compact.activate(400, 220) == 19, "Last response is reachable at largest settings");
		compact.scrollRows(-100);
		check(compact.activate(400, 82) == 0, "Scrolling back restores the first response");
		DialogueChoicesPanel.Transcript transcript = new DialogueChoicesPanel.Transcript();
		transcript.add("Banker", false, "Good day, how may I help you?");
		DialogueChoicesPanel conversation = new DialogueChoicesPanel(1920, 1080, 870, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, 24, 19, true,
			new String[] {"First response", "Second response", "Third response"}, 3,
			value -> value.length() * 10, transcript, false);
		check(conversation.activate(655, 700) == DialogueChoicesPanel.NO_SELECTION, "Clicking a portrait keeps choices open");
		check(conversation.activate(960, 749) == 1, "Speech and footer leave the second choice clickable");
		check(conversation.activate(620, 840) == DialogueChoicesPanel.TOGGLE_AUTO_CLOSE,
			"The active transcript has a distinct footer toggle");
		check(conversation.optionAt(620, 840) == DialogueChoicesPanel.CANCEL, "The toggle cannot activate a response");
		check(conversation.activate(1530, 792) == DialogueChoicesPanel.CANCEL, "Outside the portrait panel still cancels");

		String lengthySpeech = String.join(" ", java.util.Collections.nCopies(120, "Long line"));
		transcript.add("Banker", false, lengthySpeech);
		DialogueChoicesPanel overflowing = new DialogueChoicesPanel(960, 540, 380, GameInterfaceSettings.Size.EXTRA_LARGE,
			GameInterfaceSettings.TextSize.EXTRA_LARGE, 29, 24, true, responses, responses.length,
			value -> value.length() * 12, transcript, false);
		check(overflowing.optionAt(480, 299) >= 0, "A long line leaves space for responses at 540p");
		overflowing.scrollRows(200);
		check(overflowing.activate(480, 299) == 19, "The final response remains reachable below speech");

		transcript.clear();
		transcript.add("Banker", false, "First line");
		transcript.add("Banker", false, "Second line");
		transcript.add("Banker", false, "Third line");
		DialogueChoicesPanel spaced = historyPanel(transcript, false);
		check(spaced.contains(960, 699) && !spaced.contains(960, 698),
			"Same speaker entries have two four-pixel gaps");

		transcript.clear();
		transcript.add("Banker", false, "This sentence needs to wrap at the default history width");
		transcript.add("Banker", false, "Next line");
		DialogueChoicesPanel wrapped = historyPanel(transcript, false);
		check(wrapped.contains(960, 703) && !wrapped.contains(960, 702),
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
		System.out.println("PASS dialogue layout, response IDs, and Auto close preference and lifecycle");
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
			GameInterfaceSettings.TextSize.STANDARD, 24, 19, true, new String[0], 0,
			value -> value.length() * 10, transcript, finished);
	}

	private static void check(boolean condition, String description) {
		if (!condition) throw new AssertionError(description);
	}
}
