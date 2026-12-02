package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Properties;
import orsc.enumerations.MessageTab;
import orsc.graphics.Renderer2DFrame;
import orsc.graphics.gui.Panel;
import orsc.graphics.two.MudClientGraphics;

/** Real toolbar/sidebar/chat writers and desktop world-composite readback, with no server or login. */
public final class DesktopUiGradientFixture {

	private static final int WIDTH = 960;
	private static final int HEIGHT = 540;
	private static final int WORLD_COLOR = 0x244838;
	private static final int TEST_BORDER = 0xECE946;

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static Method method(Class<?> type, String name, Class<?>... parameterTypes) throws Exception {
		Method method = type.getDeclaredMethod(name, parameterTypes);
		method.setAccessible(true);
		return method;
	}

	private static void set(Object target, String name, Object value) throws Exception {
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static mudclient createClient(MudClientGraphics surface, ChatPanelLayout chat, Path root) throws Exception {
		Field singleton = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		singleton.setAccessible(true);
		mudclient client = (mudclient) ((sun.misc.Unsafe) singleton.get(null)).allocateInstance(mudclient.class);
		client.setSurface(surface);
		set(client, "sideToolbarArtwork", new SideToolbarArtwork());
		set(client, "externalAssetLoader", new ClientExternalAssetLoader(root, DesktopUiGradientFixture.class));
		set(client, "chatLayout", chat);
		return client;
	}

	private static void comparePixel(MudClientGraphics surface, ByteBuffer readback, int x, int y, int scale) {
		int expected = surface.pixelData[y * WIDTH + x] & 0xffffff;
		for (int dy = 0; dy < scale; ++dy) {
			for (int dx = 0; dx < scale; ++dx) {
				int pixel = ((HEIGHT * scale - y * scale - dy - 1) * WIDTH * scale + x * scale + dx) * 4;
				int actual = (readback.get(pixel) & 255) << 16 | (readback.get(pixel + 1) & 255) << 8
					| (readback.get(pixel + 2) & 255);
				check(actual == expected, "Desktop RGB differs at " + x + "," + y + " at " + scale + "x: "
					+ Integer.toHexString(actual) + " instead of " + Integer.toHexString(expected));
			}
		}
	}

	private static void verifyChatBackground(mudclient client, MudClientGraphics surface, ChatPanelLayout chat) throws Exception {
		GameInterfaceSettings.loadFromClientSettings(new Properties());
		set(client, "messageTabSelected", MessageTab.QUEST);
		Method drawBackdrop = method(mudclient.class, "drawScaledChatBackdrop");
		Method blocksWorld = method(mudclient.class, "isMouseOverMessageUi", int.class, int.class);
		int x = chat.left + chat.width / 2;
		int historyY = chat.historyTop() + 10;
		int entryY = chat.entryTop() + 10;
		for (boolean background : new boolean[] {false, true}) {
			drawBackdrop.invoke(client);
			check((surface.pixelData[historyY * WIDTH + x] != WORLD_COLOR) == background,
				"Chat background visibility follows its setting");
			check((boolean) blocksWorld.invoke(client, x, historyY) == background,
				"Blank history passes world clicks when transparent");
			check((boolean) blocksWorld.invoke(client, x, entryY) == background,
				"Chat entry area passes world clicks when transparent");
			check((boolean) blocksWorld.invoke(client, x, chat.tabsTop()), "The chat tabs keep their hit targets");
			GameInterfaceSettings.toggleChatBackground();
		}
		Arrays.fill(surface.pixelData, WORLD_COLOR);
	}

	private static void verifyTransparentChatScrolling(MudClientGraphics surface, ChatPanelLayout chat) {
		Panel panel = new Panel(surface, 1);
		int control = panel.addScrollingList2(chat.left, chat.historyTop(), chat.width, chat.historyHeight, 20,
			chat.bodyFont, true);
		for (int row = 0; row < 20; row++) {
			panel.addToList("History line " + row, false, 0, "", "", control);
		}
		int scrollbarX = chat.left + chat.width - chat.scrollbarWidth / 2;
		int scrollbarY = chat.entryTop() - 5;
		panel.configureChatScrollbar(chat.scrollbarWidth, false);
		panel.handleMouse(scrollbarX, scrollbarY, 1, 1);
		panel.drawPanel();
		check(panel.getScrollPosition(control) == 0, "Hidden scrollbar leaves no clickable arrow");
		check(surface.pixelData[scrollbarY * WIDTH + scrollbarX] == WORLD_COLOR, "Hidden scrollbar leaves world visible");
		panel.scrollMethodList(control, 1);
		check(panel.getScrollPosition(control) == 1, "History still scrolls with the wheel");
		Arrays.fill(surface.pixelData, WORLD_COLOR);
	}

	private static void verifyMixedScaleLayouts(mudclient client, ChatPanelLayout chat) throws Exception {
		set(client, "gameWidth", WIDTH);
		set(client, "gameHeight", HEIGHT - 12);
		Method toolbarLayout = method(mudclient.class, "sideToolbarLayout");
		Method minimapLayout = method(mudclient.class, "minimapFrameLayout");
		Method abilityLayout = method(mudclient.class, "abilityPanelLayout", AbilityBook.class);
		SideToolbarLayout toolbar = (SideToolbarLayout) toolbarLayout.invoke(client);
		MinimapFrameLayout minimap = (MinimapFrameLayout) minimapLayout.invoke(client);
		AbilityPanelLayout mage = (AbilityPanelLayout) abilityLayout.invoke(client, AbilityBook.MAGE);

		for (int i = 0; i < 3; i++) {
			GameInterfaceSettings.cycleSize(GameInterfaceSettings.Element.MINIMAP);
			GameInterfaceSettings.cycleSize(GameInterfaceSettings.Element.MAGE);
		}
		MinimapFrameLayout smallMap = (MinimapFrameLayout) minimapLayout.invoke(client);
		check(smallMap.width < minimap.width && smallMap.expand.width > 0
			&& smallMap.contains(smallMap.expand.x, smallMap.expand.y), "The resized minimap updates drawing and click bounds");
		check(toolbarLayout.invoke(client) == toolbar && smallMap.top == minimap.top,
			"Resizing the minimap preserves its toolbar anchor and toolbar scale");

		AbilityPanelLayout smallMage = (AbilityPanelLayout) abilityLayout.invoke(client, AbilityBook.MAGE);
		AbilityPanelLayout cleric = (AbilityPanelLayout) abilityLayout.invoke(client, AbilityBook.CLERIC);
		check(smallMage.iconSize < mage.iconSize && cleric.iconSize == mage.iconSize,
			"Mage and Cleric compute different layouts from their own scales");
		GameInterfaceSettings.cycleSize(GameInterfaceSettings.Element.TOOLBAR);
		SideToolbarLayout bigToolbar = (SideToolbarLayout) toolbarLayout.invoke(client);
		MinimapFrameLayout movedMap = (MinimapFrameLayout) minimapLayout.invoke(client);
		check(bigToolbar.buttonSize > toolbar.buttonSize && movedMap.top == bigToolbar.bottom() && movedMap.width == smallMap.width,
			"A larger toolbar repositions the minimap at the same minimap scale");

		GameInterfaceSettings.loadFromClientSettings(new Properties());
		set(client, "chatLayout", chat);
	}

	public static void main(String[] args) throws Exception {
		System.setProperty("spoiledmilk.openglWorldUiReplay", "true");
		Path root = Paths.get(args[0]);
		method(FloatingHitSplatFixture.class, "fonts", Path.class).invoke(null, root);
		method(EntityHandler.class, "loadGUIParts").invoke(null);
		Config.F_CACHE_DIR = root.resolve("Client_Base/Cache").toString();
		Config.S_WANT_CUSTOM_SPRITES = false;
		MudClientGraphics surface = new MudClientGraphics(WIDTH, HEIGHT, 2048);
		check(surface.loadSprite(mudclient.spriteMedia, "media"), "Load the toolbar sprite strip");
		Arrays.fill(surface.pixelData, WORLD_COLOR);
		SideToolbarLayout toolbar = new SideToolbarLayout(WIDTH, HEIGHT, false, GameInterfaceSettings.Size.STANDARD, 0, 0);
		ChatPanelLayout chat = new ChatPanelLayout(WIDTH, HEIGHT, GameInterfaceSettings.Size.STANDARD,
			GameInterfaceSettings.TextSize.STANDARD, 14, 14, 50);
		mudclient client = createClient(surface, chat, root);
		verifyChatBackground(client, surface, chat);
		verifyTransparentChatScrolling(surface, chat);
		if (RenderSurfaceSettings.isInterfacePreviewEnabled()) verifyMixedScaleLayouts(client, chat);
		surface.beginRenderer2DFrame();
		surface.setRenderer2DPhase(Renderer2DFrame.Phase.UI_OVERLAY);
		method(mudclient.class, "drawSideToolbar", SideToolbarLayout.class).invoke(client, toolbar);
		method(mudclient.class, "drawSidebarTitle", String.class, int.class, int.class, int.class, int.class,
			GameInterfaceSettings.Size.class).invoke(client, "Satchel", toolbar.left, toolbar.bottom(), toolbar.width,
			toolbar.headerHeight, GameInterfaceSettings.Size.STANDARD);
		method(mudclient.class, "drawScaledChatTabs", boolean.class).invoke(client, true);

		surface.setClip(121, 144, 141, 125);
		surface.drawBox(118, 120, 40, 30, 0x7050b0);
		surface.drawVerticalGradient(118, 120, 40, 30, 0x0aff92, 0xfe0c56);
		surface.drawBox(124, 127, 3, 5, TEST_BORDER);
		surface.drawVerticalGradient(129, 136, 5, 1, 0x550071, 0x0021f4);
		surface.drawVerticalGradient(120, 146, 5, 5, 0xff2200, 0x775566);

		Renderer2DFrame captured = surface.consumeRenderer2DFrame();
		Renderer2DFrame.PrimitiveCommand[] commands = captured.getPrimitiveCommands();
		long gradients = Arrays.stream(commands).filter(Renderer2DFrame.PrimitiveCommand::isVerticalGradient).count();
		check(gradients == SideToolbarLayout.BUTTON_COUNT + ChatPanelLayout.TAB_COUNT + 3,
			"Each visible fill, including the three reported controls, must capture one gradient");
		Renderer2DFrame.PrimitiveCommand clipped = commands[commands.length - 3];
		check(clipped.isVerticalGradient() && clipped.getX() == 121 && clipped.getY() == 125
			&& clipped.getWidth() == 23 && clipped.getHeight() == 16, "Gradient replay bounds match software clipping");
		check(clipped.getSequence() > commands[commands.length - 4].getSequence()
			&& clipped.getSequence() < commands[commands.length - 2].getSequence(), "Draw order around the gradient");
		for (int row = 0; row < clipped.getHeight(); ++row) {
			check(clipped.getGradientRowColor(row) == surface.pixelData[(125 + row) * WIDTH + 122],
				"Vertical clipping retains original software color at row " + row);
		}

		LwjglBindings gl = LwjglBindings.load();
		check(gl.glfwInit(), "GLFW init");
		long window = 0;
		try {
			gl.glfwDefaultWindowHints();
			gl.glfwWindowHint(gl.GLFW_VISIBLE, gl.GLFW_FALSE);
			window = gl.glfwCreateWindow(WIDTH * 2, HEIGHT * 2, "Hidden desktop UI fixture", 0, 0);
			check(window != 0, "Hidden compatibility window");
			gl.glfwMakeContextCurrent(window);
			gl.createCapabilities();
			System.out.println("OpenGL renderer " + gl.glGetString(0x1F01));
			OpenGLFramePresenter presenter = new OpenGLFramePresenter("Desktop UI fixture", false, false);
			set(presenter, "gl", gl);
			method(OpenGLFramePresenter.class, "initializeOpenGLResources").invoke(presenter);
			Method replay = method(OpenGLFramePresenter.class, "drawSpriteOverlay", Frame.class, boolean.class);
			Frame frame = Frame.fromImage(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB), 1,
				null, new FrameBufferPool(), captured, null, null);
			try {
				for (int scale : new int[] {1, 2}) {
					int targetWidth = WIDTH * scale;
					int targetHeight = HEIGHT * scale;
					gl.glViewport(0, 0, targetWidth, targetHeight);
					gl.glClearColor(0x24 / 255f, 0x48 / 255f, 0x38 / 255f, 1);
					gl.glClear(gl.GL_COLOR_BUFFER_BIT);
					replay.invoke(presenter, frame, true);
					ByteBuffer readback = ByteBuffer.allocateDirect(targetWidth * targetHeight * 4);
					gl.glReadPixels(0, 0, targetWidth, targetHeight, gl.GL_RGBA, gl.GL_UNSIGNED_BYTE, readback);
					for (int y = toolbar.top + 2; y < toolbar.bottom() - 1; ++y) {
						comparePixel(surface, readback, toolbar.left + 3, y, scale);
					}
					for (int y = toolbar.bottom() + 1; y < toolbar.panelTop() - 1; ++y) {
						comparePixel(surface, readback, toolbar.right - 12, y, scale);
					}
					for (int y = chat.tabsTop() + 2; y < chat.bottom - 1; ++y) {
						comparePixel(surface, readback, 4, y, scale);
					}
					for (int y = 123; y <= 143; ++y) {
						for (int x = 119; x <= 146; ++x) {
							comparePixel(surface, readback, x, y, scale);
						}
					}
				}
			} finally {
				frame.release();
			}
		} finally {
			if (window != 0) {
				gl.glfwDestroyWindow(window);
			}
			gl.glfwTerminate();
		}
		System.out.println("PASS toolbar, sidebar, chat, clipping, row colors, and ordering at 960x540 and 1920x1080");
	}
}
