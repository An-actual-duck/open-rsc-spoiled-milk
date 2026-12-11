package orsc;

enum DesktopPointerSettings {
	CLASSIC("Classic"), SYSTEM("System"), DRAWN("Classic (game-drawn)");

	static final String KEY = "desktop_pointer";
	static volatile DesktopPointerSettings mode = CLASSIC;
	static volatile boolean available;
	static boolean offersRecovery() {
		return available && System.getProperty("os.name", "").startsWith("Windows");
	}
	final String label;

	DesktopPointerSettings(String label) {
		this.label = label;
	}

	static void load(String saved) {
		for (DesktopPointerSettings choice : values()) {
			if (choice.name().equals(saved)) {
				mode = choice;
				return;
			}
		}
		mode = CLASSIC;
	}

	DesktopPointerSettings next() {
		switch (this) {
			case CLASSIC: return SYSTEM;
			case SYSTEM: return DRAWN;
			default: return CLASSIC;
		}
	}
}
