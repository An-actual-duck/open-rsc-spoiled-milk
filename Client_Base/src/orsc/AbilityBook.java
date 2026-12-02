package orsc;

/** The four ability launchers used by the desktop interface preview. */
enum AbilityBook {
	MAGE(Config.MAGIC_AND_PRAYER_TAB, "Mage", "M", GameInterfaceSettings.Element.MAGE),
	CLERIC(7, "Cleric", "C", GameInterfaceSettings.Element.CLERIC),
	PRAYER(8, "Prayer", "P", GameInterfaceSettings.Element.PRAYER),
	SUMMONING(9, "Summoning", "S", GameInterfaceSettings.Element.SUMMONING);

	final int toolbarTab;
	final String title;
	final String letter;
	final GameInterfaceSettings.Element uiElement;

	AbilityBook(int toolbarTab, String title, String letter, GameInterfaceSettings.Element uiElement) {
		this.toolbarTab = toolbarTab;
		this.title = title;
		this.letter = letter;
		this.uiElement = uiElement;
	}

	private static final AbilityBook[] BOOKS = values();

	static AbilityBook forTab(int tab) {
		for (AbilityBook book : BOOKS) {
			if (book.toolbarTab == tab) return book;
		}
		return null;
	}
}
