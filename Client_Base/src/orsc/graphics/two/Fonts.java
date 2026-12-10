package orsc.graphics.two;

public class Fonts {

	static byte[][] fontData = new byte[50][];
	static final int[] ascent = new int[fontData.length];
	static final int[] descent = new int[fontData.length];
	static int[] inputFilterCharFontAddr;
	public static String inputFilterChars;
	static boolean[] fontAntiAliased = new boolean[]{false, false, false, false, false, false, false, false, false,
		false, false, false};
	private static int tmpFontDataHead = 0;

	static {
		Fonts.inputFilterChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!\"\u00a3$%^&*()-_=+[{]};:\'@#~,<.>/?\\| ";
		Fonts.inputFilterCharFontAddr = new int[256];
		for (int code = 0; code < 256; ++code) {
			int index = Fonts.inputFilterChars.indexOf(code);
			if (index == -1) {
				index = 74;
			}

			Fonts.inputFilterCharFontAddr[code] = index * 9;
		}
	}

	public static int addFont(byte bytes[]) {
		int font = tmpFontDataHead++;
		fontData[font] = bytes;
		// Each glyph header stores its bitmap height and the baseline's offset from the top.
		for (int index = 0; index < inputFilterChars.length() * 9; index += 9) {
			ascent[font] = Math.max(ascent[font], bytes[index + 6]);
			descent[font] = Math.max(descent[font], bytes[index + 4] - bytes[index + 6]);
		}
		return font;
	}
}
