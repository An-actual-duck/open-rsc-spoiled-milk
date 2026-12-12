package com.openrsc.interfaces.misc;

import java.awt.Rectangle;
import orsc.InterfacePalette;
import orsc.mudclient;

/** A row-based scrollbar shared by the two independently scrolling bank sidebars. */
final class BankScrollBar {
	private int grab = -1;

	void reset() { grab = -1; }

	int draw(mudclient client, ItemWorkspaceStyle style, Rectangle track, int row, int visible, int total) {
		int max = total - visible;
		if (max <= 0 || track.height < 2) {
			reset();
			return 0;
		}
		int height = Math.min(track.height - 1, Math.max(track.width, track.height * visible / total));
		int travel = track.height - height;
		int y = client.getMouseY() - track.y;
		int top = Math.round(row * (float) travel / max);
		if (client.getMouseButtonDown() != 1) reset();
		if (style.click(track.x, track.y, track.width, track.height)) {
			grab = y >= top && y < top + height ? y - top : height / 2;
		}
		if (grab >= 0) {
			row = Math.max(0, Math.min(max, Math.round((y - grab) * (float) max / travel)));
			top = Math.round(row * (float) travel / max);
		}
		client.getSurface().drawBox(track.x, track.y, track.width, track.height, InterfacePalette.SCROLL_TRACK);
		client.getSurface().drawBoxBorder(track.x, track.width, track.y, track.height, InterfacePalette.BORDER);
		boolean over = track.contains(client.getMouseX(), client.getMouseY()) && y >= top && y < top + height;
		client.getSurface().drawBox(track.x + 2, track.y + top + 1, track.width - 4, height - 2,
			grab >= 0 || over ? InterfacePalette.MUTED_TEXT : InterfacePalette.SCROLL_THUMB);
		return row;
	}
}
