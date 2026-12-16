package orsc;

/** Shared pointer thresholds for picking up an item. */
public final class ItemDrag {
	private static final long HOLD_DELAY_NANOS = 180_000_000L;

	private static final int MOVE_THRESHOLD = 8;

	private ItemDrag() {
	}

	public static boolean hasHeld(long pressedAtNanos, long nowNanos) {
		return nowNanos - pressedAtNanos >= HOLD_DELAY_NANOS;
	}

	public static boolean hasMoved(int pressX, int pressY, int x, int y) {
		return Math.abs(x - pressX) >= MOVE_THRESHOLD || Math.abs(y - pressY) >= MOVE_THRESHOLD;
	}

}
