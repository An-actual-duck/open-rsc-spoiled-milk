package orsc;

/** Hold delay for picking up an item with the pointer. */
public final class ItemDrag {
	private static final long HOLD_DELAY_NANOS = 180_000_000L;

	private ItemDrag() {
	}

	public static boolean hasHeld(long pressedAtNanos, long nowNanos) {
		return nowNanos - pressedAtNanos >= HOLD_DELAY_NANOS;
	}

}
