package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.instances.Item;
import com.openrsc.client.model.Sprite;
import com.openrsc.interfaces.misc.CustomBankInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import orsc.enumerations.InputXAction;
import orsc.graphics.two.MudClientGraphics;
import sun.misc.Unsafe;

/** Exercises desktop item capture and checks the real client raster for the held sprite. */
public final class BankItemGhostFixture {
	private static final int WIDTH = 960;
	private static final int HEIGHT = 540;
	private static final int BACKGROUND = 0x182634;
	private static final int ITEM_ID = 1;

	public static void main(String[] args) throws Exception {
		Path root = Paths.get(args[0]);
		Config.F_CACHE_DIR = root.resolve("Client_Base/Cache").toString();
		Config.S_WANT_CUSTOM_BANKS = true;
		Config.S_WANT_CUSTOM_SPRITES = false;
		Config.S_WANT_EQUIPMENT_TAB = false;
		Config.C_CUSTOM_UI = false;

		method(FloatingHitSplatFixture.class, "fonts", Path.class).invoke(null, root);
		method(EntityHandler.class, "loadGUIParts").invoke(null);
		ItemDef definition = new ItemDef("Ghost test item", "", 0, "items:0", ITEM_ID);
		method(EntityHandler.class, "addItemDefinition", ItemDef.class).invoke(null, definition);

		MudClientGraphics surface = new MudClientGraphics(WIDTH, HEIGHT, 7000);
		surface.loadSprite(mudclient.spriteMedia, "media");
		int[] pixels = new int[48 * 32];
		Arrays.fill(pixels, 0xFF00FF);
		surface.sprites[mudclient.spriteItem] = new Sprite(pixels, 48, 32);

		Unsafe allocator = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
		mudclient client = (mudclient) allocator.allocateInstance(mudclient.class);
		client.setSurface(surface);
		client.inputX_Action = InputXAction.ACT_0;
		field(mudclient.class, "externalAssetLoader").set(client, new ClientExternalAssetLoader(root, BankItemGhostFixture.class));
		field(mudclient.class, "gameWidth").setInt(client, WIDTH);
		field(mudclient.class, "gameHeight").setInt(client, HEIGHT - 12);
		field(mudclient.class, "m_cl").setInt(client, 30);
		field(mudclient.class, "inventoryCapacity").setInt(client, 30);
		field(mudclient.class, "inventoryItemCount").setInt(client, 1);
		Item[] inventory = new Item[30];
		inventory[0] = new Item(definition);
		field(mudclient.class, "inventory").set(client, inventory);

		CustomBankInterface bank = new CustomBankInterface(client);
		bank.addBank(0, ITEM_ID, 1, false);
		field(mudclient.class, "bank").set(client, bank);
		Method drawInventory = method(mudclient.class, "drawUiTab1", int.class, boolean.class);
		for (boolean preview : new boolean[]{false, true}) {
			ChatPanelLayout chat = preview ? new ChatPanelLayout(WIDTH, HEIGHT, GameInterfaceSettings.Size.STANDARD,
				GameInterfaceSettings.TextSize.STANDARD, 14, 14, 50) : null;
			field(mudclient.class, "chatLayout").set(client, chat);
			client.setShowDialogBank(true);
			bank.onRender();
			for (int mode = 0; mode < (preview ? 1 : 3); mode++) {
				field(CustomBankInterface.class, "organizeMode").setInt(bank, mode);
				checkBankGhost(client, bank, surface, "bankItemGrid", "bank stock", preview);
				checkBankGhost(client, bank, surface, "carriedItemGrid", "bank backpack", preview);
			}
			client.setShowDialogBank(false);
			field(mudclient.class, "inventoryDragPanelDrawn").setBoolean(client, true);
			drawInventory.invoke(client, -15252, false);
			ItemSlotGrid grid = (ItemSlotGrid) field(mudclient.class, "draggableInventory").get(client);
			positionPointer(client, grid);
			render(surface, () -> drawInventory.invoke(client, -15252, false));
			check(!hasGhost(surface, client), "backpack before press");
			check(client.beginInventoryPress(client.mouseX, client.mouseY), "capture backpack press");
			Thread.sleep(210);
			render(surface, () -> drawInventory.invoke(client, -15252, false));
			check(hasGhost(surface, client), "backpack ghost, preview=" + preview);
			movePointer(client);
			render(surface, () -> drawInventory.invoke(client, -15252, false));
			check(hasGhost(surface, client), "backpack ghost follows pointer outside the grid");
			client.endInventoryPress(-1, -1);
			render(surface, () -> drawInventory.invoke(client, -15252, false));
			check(!hasGhost(surface, client), "backpack release clears ghost");
		}
		System.out.println("PASS: visible held item in bank, bank backpack, and standalone backpack in both desktop layouts");
	}

	private static void checkBankGhost(mudclient client, CustomBankInterface bank, MudClientGraphics surface,
		String gridField, String label, boolean preview) throws Exception {
		positionPointer(client, (ItemSlotGrid) field(CustomBankInterface.class, gridField).get(bank));
		render(surface, bank::onRender);
		check(!hasGhost(surface, client), label + " before press");
		check(bank.beginItemPress(client.mouseX, client.mouseY), "capture " + label + " press");
		render(surface, bank::onRender);
		check(!hasGhost(surface, client), label + " before hold");
		Thread.sleep(210);
		render(surface, bank::onRender);
		check(hasGhost(surface, client), label + " ghost, preview=" + preview);
		movePointer(client);
		render(surface, bank::onRender);
		check(hasGhost(surface, client), label + " ghost follows pointer outside the grid");
		bank.endItemPress(-1, -1);
		render(surface, bank::onRender);
		check(!hasGhost(surface, client), label + " release clears ghost");
	}

	private static void positionPointer(mudclient client, ItemSlotGrid grid) throws Exception {
		check(grid != null, "draw registered an item grid");
		client.mouseX = field(ItemSlotGrid.class, "left").getInt(grid) + field(ItemSlotGrid.class, "cellWidth").getInt(grid) - 4;
		client.mouseY = field(ItemSlotGrid.class, "top").getInt(grid) + field(ItemSlotGrid.class, "cellHeight").getInt(grid) - 4;
	}

	private static void movePointer(mudclient client) {
		client.mouseX = 80;
		client.mouseY = 130;
	}

	private static boolean hasGhost(MudClientGraphics surface, mudclient client) {
		int x = Math.min(client.mouseX + 14, WIDTH - 35);
		int y = client.mouseY + 12;
		int pixel = surface.pixelData[y * WIDTH + x];
		return (pixel >> 16 & 255) > 140 && (pixel >> 8 & 255) < 100 && (pixel & 255) > 140;
	}

	private static void render(MudClientGraphics surface, Draw draw) throws Exception {
		Arrays.fill(surface.pixelData, BACKGROUND);
		surface.clearClip();
		draw.run();
	}

	private interface Draw {
		void run() throws Exception;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}

	private static Field field(Class<?> owner, String name) throws Exception {
		Field value = owner.getDeclaredField(name);
		value.setAccessible(true);
		return value;
	}

	private static Method method(Class<?> owner, String name, Class<?>... parameters) throws Exception {
		Method value = owner.getDeclaredMethod(name, parameters);
		value.setAccessible(true);
		return value;
	}
}
