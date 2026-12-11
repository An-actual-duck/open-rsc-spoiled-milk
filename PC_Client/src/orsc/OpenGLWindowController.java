package orsc;

/*
 * RENDERER-V2 OWNER: owns the GLFW window handle, mode transitions, persisted
 * windowed bounds, event/swap lifecycle, and best-effort native shutdown.
 */
final class OpenGLWindowController {
	/** Opt-in offscreen diagnostic window; never focuses or installs input. */
	static final boolean HIDDEN_DIAGNOSTIC =
		Boolean.getBoolean("spoiledmilk.openglHiddenDiagnostic");
	interface Delegate {
		void contextCreated();

		void releaseInputState();

		void suppressKeysUntilRelease();

		void saveWindowSettings();

		void closeClient();

		void log(String message);
	}

	static final class SurfaceSize {
		final int framebufferWidth;
		final int framebufferHeight;
		final int windowWidth;
		final int windowHeight;

		SurfaceSize(int framebufferWidth, int framebufferHeight, int windowWidth, int windowHeight) {
			this.framebufferWidth = framebufferWidth;
			this.framebufferHeight = framebufferHeight;
			this.windowWidth = windowWidth;
			this.windowHeight = windowHeight;
		}
	}

	private final LwjglBindings gl;
	private final String title;
	private final boolean primaryWindow;
	private final Delegate delegate;

	private boolean glfwInitialized;
	private long window;
	private int windowWidth;
	private int windowHeight;
	private OpenGLWindowSettings.Mode appliedWindowMode;
	private int windowedX = OpenGLWindowSettings.getWindowedX();
	private int windowedY = OpenGLWindowSettings.getWindowedY();
	private int windowedWidth = OpenGLWindowSettings.getWindowedWidth();
	private int windowedHeight = OpenGLWindowSettings.getWindowedHeight();
	private boolean hasWindowedBounds = OpenGLWindowSettings.hasWindowedBounds();
	private boolean windowedBoundsDirty;
	private boolean shutdownPrepared;
	// A coherent cached snapshot: -1 unknown, bit 0 visible, bit 1 iconified.
	// Only the context thread calls GLFW; diagnostic observers read this value.
	private volatile int diagnosticWindowFlags = -1;
	private final java.util.concurrent.locks.ReentrantLock diagnosticSurfaceLock = new java.util.concurrent.locks.ReentrantLock();
	private int diagnosticFramebufferWidth, diagnosticFramebufferHeight;
	private int diagnosticWindowWidth, diagnosticWindowHeight;

	OpenGLWindowController(
		LwjglBindings gl,
		String title,
		boolean primaryWindow,
		Delegate delegate) {
		this.gl = gl;
		this.title = title;
		this.primaryWindow = primaryWindow;
		this.delegate = delegate;
	}

	boolean initializeGlfw() throws Exception {
		glfwInitialized = gl.glfwInit();
		return glfwInitialized;
	}

	void createWindow(int width, int height, boolean vsyncEnabled) throws Exception {
		if (HIDDEN_DIAGNOSTIC) {
			width = Math.max(64, Math.min(8192,
				Integer.getInteger("spoiledmilk.openglHiddenWidth", width)));
			height = Math.max(64, Math.min(8192,
				Integer.getInteger("spoiledmilk.openglHiddenHeight", height)));
		}
		gl.glfwDefaultWindowHints();
		gl.glfwWindowHint(gl.GLFW_VISIBLE, gl.GLFW_FALSE);
		if (HIDDEN_DIAGNOSTIC) {
			gl.glfwWindowHint(gl.GLFW_FOCUSED, gl.GLFW_FALSE);
		}
		gl.glfwWindowHint(gl.GLFW_RESIZABLE, gl.GLFW_TRUE);
		gl.glfwWindowHint(gl.GLFW_DECORATED, gl.GLFW_TRUE);

		window = gl.glfwCreateWindow(width, height, title, 0L, 0L);
		if (window == 0L) {
			throw new IllegalStateException("GLFW returned a null window handle");
		}

		windowWidth = width;
		windowHeight = height;
		gl.glfwMakeContextCurrent(window);
		gl.createCapabilities();
		delegate.contextCreated();
		gl.glfwSwapInterval(vsyncEnabled ? 1 : 0);
		delegate.log("OpenGL vsync: " + (vsyncEnabled ? "enabled" : "disabled") + ".");
		if (!HIDDEN_DIAGNOSTIC) {
			syncWindowMode(width, height);
			gl.glfwShowWindow(window);
		}
	}

	long window() {
		return window;
	}

	int diagnosticWindowFlags() {
		return diagnosticWindowFlags;
	}

	/** Raw queried framebuffer/window dimensions, copied only on observer request. */
	int[] diagnosticSurfaceSize() {
		diagnosticSurfaceLock.lock();
		try { return new int[] {diagnosticFramebufferWidth, diagnosticFramebufferHeight,
			diagnosticWindowWidth, diagnosticWindowHeight}; }
		finally { diagnosticSurfaceLock.unlock(); }
	}

	boolean hasWindow() {
		return window != 0L;
	}

	boolean shouldClose() throws Exception {
		return gl.glfwWindowShouldClose(window);
	}

	void pollEvents() throws Exception {
		gl.glfwPollEvents();
	}

	void swapBuffers() throws Exception {
		gl.glfwSwapBuffers(window);
	}

	SurfaceSize prepareFrame(int targetWidth, int targetHeight) throws Exception {
		if (!HIDDEN_DIAGNOSTIC) {
			syncWindowMode(targetWidth, targetHeight);
		}

		if (appliedWindowMode == OpenGLWindowSettings.Mode.WINDOWED
			&& !primaryWindow
			&& (targetWidth != windowWidth || targetHeight != windowHeight)) {
			gl.glfwSetWindowSize(window, targetWidth, targetHeight);
			windowWidth = targetWidth;
			windowHeight = targetHeight;
			recordWindowedBounds(windowedX, windowedY, windowWidth, windowHeight);
		}

		int[] framebufferWidth = new int[1];
		int[] framebufferHeight = new int[1];
		gl.glfwGetFramebufferSize(window, framebufferWidth, framebufferHeight);

		int[] actualWindowWidth = new int[1];
		int[] actualWindowHeight = new int[1];
		gl.glfwGetWindowSize(window, actualWindowWidth, actualWindowHeight);
		windowWidth = Math.max(1, actualWindowWidth[0]);
		windowHeight = Math.max(1, actualWindowHeight[0]);
		if (!HIDDEN_DIAGNOSTIC) {
			captureWindowedBounds();
		}

		if (RendererDiagnosticSession.isEnabled()) {
			int visible = gl.glfwGetWindowAttrib(window, gl.GLFW_VISIBLE);
			int iconified = gl.glfwGetWindowAttrib(window, gl.GLFW_ICONIFIED);
			if (diagnosticSurfaceLock.tryLock()) {
				try {
					diagnosticFramebufferWidth = framebufferWidth[0]; diagnosticFramebufferHeight = framebufferHeight[0];
					diagnosticWindowWidth = actualWindowWidth[0]; diagnosticWindowHeight = actualWindowHeight[0];
					diagnosticWindowFlags = (visible == gl.GLFW_TRUE ? 1 : 0)
						| (iconified == gl.GLFW_TRUE ? 2 : 0);
				} finally { diagnosticSurfaceLock.unlock(); }
			}
		}

		return new SurfaceSize(
			Math.max(1, framebufferWidth[0]),
			Math.max(1, framebufferHeight[0]),
			windowWidth,
			windowHeight);
	}

	void prepareForShutdown() {
		if (shutdownPrepared) {
			return;
		}
		shutdownPrepared = true;
		try {
			captureWindowedBounds();
			persistWindowedBoundsIfDirty();
		} catch (Throwable t) {
			logCleanupFailure("persist windowed bounds", t);
		}
	}

	void shutdown(boolean windowCloseRequested) {
		boolean closeClient = glfwInitialized && window != 0L && windowCloseRequested && primaryWindow;
		prepareForShutdown();
		try {
			if (window != 0L) {
				gl.glfwDestroyWindow(window);
			}
		} catch (Throwable t) {
			logCleanupFailure("destroy window", t);
		} finally {
			window = 0L;
			diagnosticWindowFlags = -1;
		}

		try {
			if (glfwInitialized) {
				gl.glfwTerminate();
			}
		} catch (Throwable t) {
			logCleanupFailure("terminate GLFW", t);
		} finally {
			glfwInitialized = false;
		}

		if (closeClient) {
			delegate.closeClient();
		}
	}

	private void syncWindowMode(int targetWidth, int targetHeight) throws Exception {
		OpenGLWindowSettings.Mode desiredMode = OpenGLWindowSettings.getMode();
		if (desiredMode == appliedWindowMode) {
			return;
		}

		delegate.releaseInputState();
		delegate.suppressKeysUntilRelease();
		if (appliedWindowMode != null) {
			captureWindowedBounds();
			persistWindowedBoundsIfDirty();
			if (gl.glfwGetWindowAttrib(window, gl.GLFW_ICONIFIED) == gl.GLFW_TRUE
				|| (appliedWindowMode == OpenGLWindowSettings.Mode.WINDOWED
					&& gl.glfwGetWindowAttrib(window, gl.GLFW_MAXIMIZED) == gl.GLFW_TRUE)) {
				gl.glfwRestoreWindow(window);
			}
		}
		if (desiredMode == OpenGLWindowSettings.Mode.FULLSCREEN) {
			if (!enterFullscreen()) {
				desiredMode = OpenGLWindowSettings.Mode.BORDERLESS_FULLSCREEN;
				OpenGLWindowSettings.setMode(desiredMode);
				enterBorderlessFullscreen();
				delegate.saveWindowSettings();
			}
		} else if (desiredMode == OpenGLWindowSettings.Mode.BORDERLESS_FULLSCREEN) {
			enterBorderlessFullscreen();
		} else {
			enterWindowedMode(targetWidth, targetHeight);
		}
		if (appliedWindowMode != null) {
			gl.refreshDefaultCursor(window);
		}
		appliedWindowMode = desiredMode;
	}

	private void enterBorderlessFullscreen() throws Exception {
		MonitorMode monitorMode = gl.getPrimaryMonitorMode();
		gl.glfwSetWindowAttrib(window, gl.GLFW_DECORATED, gl.GLFW_FALSE);
		// Apply the monitor rectangle in one operation while keeping a windowed GLFW context.
		gl.glfwSetWindowMonitor(window, 0L, monitorMode.x, monitorMode.y,
			monitorMode.width, monitorMode.height, gl.GLFW_DONT_CARE);
		if (appliedWindowMode != null && gl.glfwGetWindowAttrib(window, gl.GLFW_VISIBLE) == gl.GLFW_FALSE) {
			gl.glfwShowWindow(window);
		}
		windowWidth = monitorMode.width;
		windowHeight = monitorMode.height;
		delegate.log(
			"OpenGL window mode: borderless fullscreen "
				+ monitorMode.width
				+ "x"
				+ monitorMode.height
				+ ".");
	}

	private boolean enterFullscreen() throws Exception {
		MonitorMode monitorMode = gl.getPrimaryMonitorMode();
		if (monitorMode.monitor == 0L) {
			delegate.log("Fullscreen unavailable without a monitor; using Borderless.");
			return false;
		}
		gl.glfwSetWindowAttrib(window, gl.GLFW_DECORATED, gl.GLFW_FALSE);
		int refreshRate = monitorMode.refreshRate > 0 ? monitorMode.refreshRate : gl.GLFW_DONT_CARE;
		gl.glfwSetWindowMonitor(window, monitorMode.monitor, 0, 0,
			monitorMode.width, monitorMode.height, refreshRate);
		windowWidth = monitorMode.width;
		windowHeight = monitorMode.height;
		delegate.log("OpenGL window mode: fullscreen "
			+ windowWidth + "x" + windowHeight
			+ (monitorMode.refreshRate > 0 ? " at " + monitorMode.refreshRate + " Hz."
				: " using desktop refresh rate."));
		return true;
	}

	private void enterWindowedMode(int targetWidth, int targetHeight) throws Exception {
		int restoreWidth = hasWindowedBounds ? windowedWidth : targetWidth;
		int restoreHeight = hasWindowedBounds ? windowedHeight : targetHeight;
		int restoreX = windowedX;
		int restoreY = windowedY;
		MonitorMode monitorMode = gl.getPrimaryMonitorMode();
		if (!hasWindowedBounds || isEffectivelyFullscreen(restoreWidth, restoreHeight, monitorMode)) {
			restoreWidth = Math.max(1, targetWidth);
			restoreHeight = Math.max(1, targetHeight);
			restoreX = monitorMode.x + Math.max(0, (monitorMode.width - restoreWidth) / 2);
			restoreY = monitorMode.y + Math.max(0, (monitorMode.height - restoreHeight) / 2);
		}

		boolean leavingScreenMode = appliedWindowMode != null
			&& appliedWindowMode != OpenGLWindowSettings.Mode.WINDOWED;
		if (leavingScreenMode) {
			gl.glfwHideWindow(window);
		}
		gl.glfwSetWindowAttrib(window, gl.GLFW_DECORATED, gl.GLFW_TRUE);
		if (appliedWindowMode == OpenGLWindowSettings.Mode.FULLSCREEN) {
			gl.glfwSetWindowMonitor(window, 0L, restoreX, restoreY,
				Math.max(1, restoreWidth), Math.max(1, restoreHeight), gl.GLFW_DONT_CARE);
		}
		gl.glfwSetWindowSize(window, Math.max(1, restoreWidth), Math.max(1, restoreHeight));
		gl.glfwSetWindowPos(window, restoreX, restoreY);
		if (leavingScreenMode) {
			gl.glfwShowWindow(window);
		}
		windowWidth = Math.max(1, restoreWidth);
		windowHeight = Math.max(1, restoreHeight);
		recordWindowedBounds(restoreX, restoreY, windowWidth, windowHeight);
		persistWindowedBoundsIfDirty();
		delegate.log("OpenGL window mode: windowed " + windowWidth + "x" + windowHeight + ".");
	}

	private void captureWindowedBounds() throws Exception {
		if (window == 0L || appliedWindowMode != OpenGLWindowSettings.Mode.WINDOWED) {
			return;
		}

		int[] x = new int[1];
		int[] y = new int[1];
		int[] width = new int[1];
		int[] height = new int[1];
		gl.glfwGetWindowPos(window, x, y);
		gl.glfwGetWindowSize(window, width, height);
		if (!OpenGLWindowSettings.isUsableWindowedBounds(x[0], y[0], width[0], height[0])
			|| (hasWindowedBounds && x[0] == windowedX && y[0] == windowedY
				&& width[0] == windowedWidth && height[0] == windowedHeight)
			|| gl.glfwGetWindowAttrib(window, gl.GLFW_ICONIFIED) == gl.GLFW_TRUE
			|| gl.glfwGetWindowAttrib(window, gl.GLFW_MAXIMIZED) == gl.GLFW_TRUE
			|| isEffectivelyFullscreen(width[0], height[0], gl.getPrimaryMonitorMode())) {
			return;
		}
		recordWindowedBounds(x[0], y[0], width[0], height[0]);
	}

	private void recordWindowedBounds(int x, int y, int width, int height) {
		if (!OpenGLWindowSettings.isUsableWindowedBounds(x, y, width, height)) {
			return;
		}
		windowedX = x;
		windowedY = y;
		windowedWidth = width;
		windowedHeight = height;
		hasWindowedBounds = true;
		if (OpenGLWindowSettings.setWindowedBounds(windowedX, windowedY, windowedWidth, windowedHeight)) {
			windowedBoundsDirty = true;
		}
	}

	private void persistWindowedBoundsIfDirty() {
		if (!windowedBoundsDirty) {
			return;
		}
		delegate.saveWindowSettings();
		windowedBoundsDirty = false;
	}

	private static boolean isEffectivelyFullscreen(
		int width,
		int height,
		MonitorMode monitorMode) {
		return width >= monitorMode.width - 32 && height >= monitorMode.height - 96;
	}

	private void logCleanupFailure(String operation, Throwable failure) {
		String message = failure.getMessage();
		delegate.log(
			"OpenGL window cleanup failure during "
				+ operation
				+ ": "
				+ failure.getClass().getName()
				+ (message == null || message.isEmpty() ? "" : ": " + message));
	}
}
