package orsc;

/** Distinguishes a held click from a drag once the pointer leaves the source dead zone. */
public final class ItemDrag {
	private static final int DEAD_ZONE = 5;
	private static final long HOLD_DELAY_NANOS = 180_000_000L;
	private final int startX;
	private final int startY;
	private boolean dragging;

	public ItemDrag(int startX, int startY) {
		this.startX = startX;
		this.startY = startY;
	}

	public void move(int x, int y) {
		if (Math.abs(x - startX) > DEAD_ZONE || Math.abs(y - startY) > DEAD_ZONE) dragging = true;
	}

	public static boolean hasHeld(long pressedAtNanos, long nowNanos) {
		return nowNanos - pressedAtNanos >= HOLD_DELAY_NANOS;
	}

	public boolean isDragging() {
		return dragging;
	}
}
