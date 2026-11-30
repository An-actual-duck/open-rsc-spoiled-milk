package orsc;

import java.util.Arrays;

/** Exercises wrapped response bounds and preserves server IDs through clipping and scrolling. */
public final class DialogueChoicesPanelFixture {
	public static void main(String[] args) {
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
		check(conversation.activate(960, 792) == 1, "Speech keeps the second choice at the existing position");
		check(conversation.activate(1530, 792) == DialogueChoicesPanel.CANCEL, "Outside the portrait panel still cancels");

		String lengthySpeech = String.join(" ", java.util.Collections.nCopies(120, "Long line"));
		transcript.add("Banker", false, lengthySpeech);
		DialogueChoicesPanel overflowing = new DialogueChoicesPanel(960, 540, 380, GameInterfaceSettings.Size.EXTRA_LARGE,
			GameInterfaceSettings.TextSize.EXTRA_LARGE, 29, 24, true, responses, responses.length,
			value -> value.length() * 12, transcript, false);
		check(overflowing.optionAt(480, 350) >= 0, "A long line leaves space for responses at 540p");
		overflowing.scrollRows(200);
		check(overflowing.activate(480, 350) == 19, "The final response remains reachable below speech");

		transcript.clear();
		transcript.add("Banker", false, "First line");
		transcript.add("Banker", false, "Second line");
		transcript.add("Banker", false, "Third line");
		DialogueChoicesPanel spaced = historyPanel(transcript, false);
		check(spaced.contains(960, 742) && !spaced.contains(960, 741),
			"Same speaker entries have two four-pixel gaps");

		transcript.clear();
		transcript.add("Banker", false, "This sentence needs to wrap at the default history width");
		transcript.add("Banker", false, "Next line");
		DialogueChoicesPanel wrapped = historyPanel(transcript, false);
		check(wrapped.contains(960, 746) && !wrapped.contains(960, 745),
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
		System.out.println("PASS dialogue spacing, wrapping, scrolling, and original response IDs");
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
