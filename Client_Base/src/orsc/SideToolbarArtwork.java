package orsc;

import com.openrsc.client.model.Sprite;
import java.io.File;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

/** Classic menu crops and the ability launchers' packaged artwork. */
final class SideToolbarArtwork {
	private static final int CLASSIC_BUTTON_COUNT = 6;
	private static final int CLASSIC_BUTTON_STRIDE = 33;
	static final int ICON_BACKING = 0x7092BE;

	private Sprite iconSource;
	private final Sprite[] icons = new Sprite[CLASSIC_BUTTON_COUNT];
	private final Map<String, Sprite> artwork = new HashMap<>();

	Sprite icon(Sprite source, int index) {
		if (iconSource != source) {
			iconSource = source;
			for (int button = 0; button < icons.length; button++) {
				icons[button] = crop(source, button * CLASSIC_BUTTON_STRIDE, 0,
					SideToolbarLayout.ICON_SIZE, SideToolbarLayout.ICON_SIZE);
			}
		}
		return icons[index];
	}

	Sprite icon(AbilityBook book, ClientExternalAssetLoader assets) {
		return namedIcon(book.name().toLowerCase(Locale.ROOT), assets);
	}

	Sprite iconForTab(Sprite source, int tab, ClientExternalAssetLoader assets) {
		String name = tab == Config.SKILLS_AND_QUESTS_TAB ? "accomplishments" : tab == Config.FRIENDS_TAB ? "social" : null;
		if (name != null) {
			Sprite custom = namedIcon(name, assets);
			if (custom != null) return custom;
		}
		return icon(source, Config.OPTIONS_TAB - tab);
	}

	private Sprite namedIcon(String name, ClientExternalAssetLoader assets) {
		if (!artwork.containsKey(name)) {
			File source = new File(ClientExternalAssetLoader.DEVELOPMENT_ASSET_ROOT + "ui/toolbar/" + name + ".png");
			int size = SideToolbarLayout.ICON_SIZE;
			artwork.put(name, assets.loadExternalInterfaceSprite(source, size, size));
		}
		return artwork.get(name);
	}

	private static Sprite crop(Sprite source, int x, int y, int width, int height) {
		if (source == null || x + width > source.getWidth() || y + height > source.getHeight()) return null;
		int[] pixels = new int[width * height];
		for (int row = 0; row < height; row++) {
			System.arraycopy(source.getPixels(), (y + row) * source.getWidth() + x, pixels, row * width, width);
		}
		return new Sprite(pixels, width, height);
	}
}
