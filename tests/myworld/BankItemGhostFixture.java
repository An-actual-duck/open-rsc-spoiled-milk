package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.instances.Item;
import com.openrsc.client.model.Sprite;
import com.openrsc.interfaces.misc.CustomBankInterface;
import java.awt.event.MouseEvent;
import orsc.net.Network_Socket;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.InputXAction;
import orsc.graphics.two.MudClientGraphics;
import sun.misc.Unsafe;

/** Exercises desktop item capture and checks the real client raster for the held sprite. */
public final class BankItemGhostFixture {
	private static final int WIDTH = Integer.getInteger("fixture.width", 960);
	private static final int HEIGHT = Integer.getInteger("fixture.height", 540);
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

		method(EntityHandler.class, "addItemDefinition", ItemDef.class).invoke(null,
			new ItemDef("Air rune", "", 0, "items:0", 2));
		method(EntityHandler.class, "addItemDefinition", ItemDef.class).invoke(null,
			new ItemDef("Zinc ore", "", 0, "items:0", 3));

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
		Item[] inventory = new Item[Config.S_PLAYER_INVENTORY_SLOTS];
		Arrays.setAll(inventory, index -> new Item());
		field(mudclient.class, "inventory").set(client, inventory);
		checkSlotPackets(client);

		CustomBankInterface bank = new CustomBankInterface(client);
		bank.addBank(0, ITEM_ID, 1, false);
		field(mudclient.class, "bank").set(client, bank);
		Method drawInventory = method(mudclient.class, "drawUiTab1", int.class, boolean.class);
		for (boolean preview : new boolean[]{false, true}) {
			Config.S_WANT_BANK_PRESETS = preview;
			Config.S_WANT_BANK_NOTES = preview;
			ChatPanelLayout chat = preview ? new ChatPanelLayout(WIDTH, HEIGHT, GameInterfaceSettings.Size.STANDARD,
				GameInterfaceSettings.TextSize.STANDARD, 14, 14, 50) : null;
			field(mudclient.class, "chatLayout").set(client, chat);
			client.setInventoryDisplaySlots(null);
			client.setShowDialogBank(true);
			bank.onRender();
			for (int mode = 0; mode < (preview ? 1 : 3); mode++) {
				field(CustomBankInterface.class, "organizeMode").setInt(bank, mode);
				checkBankGhost(client, bank, surface, "bankItemGrid", "bank stock", preview);
				checkBankGhost(client, bank, surface, "carriedItemGrid", "bank backpack", preview);
			}
			int[] positions = new int[Config.S_PLAYER_INVENTORY_SLOTS];
			positions[0] = 2;
			client.setInventoryDisplaySlots(positions);
			check(client.inventoryIndexAtCell(0) == -1 && client.inventoryIndexAtCell(2) == 0,
				"empty cells are distinct from packed item indexes");
			checkBankGhost(client, bank, surface, "carriedItemGrid", "bank backpack with a gap", preview, 2);
			client.setShowDialogBank(false);
			field(mudclient.class, "inventoryDragPanelDrawn").setBoolean(client, true);
			drawInventory.invoke(client, -15252, false);
			ItemSlotGrid grid = (ItemSlotGrid) field(mudclient.class, "draggableInventory").get(client);
			positionPointer(client, grid, 2);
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
			checkManualBankTabs(client, bank, surface);
			if (preview) {
				checkNativeDrag(allocator, client, bank);
				checkFastBackpackDrag(allocator, client, drawInventory);
				checkBankTabRetry(allocator, client, bank);
				checkFullBankTabs(allocator, client, bank);
			}
		}
		System.out.println("PASS: held item centered on the pointer in the bank and backpack in both desktop layouts");
	}

	private static void checkManualBankTabs(mudclient client, CustomBankInterface bank, MudClientGraphics surface) throws Exception {
		client.setShowDialogBank(true);
		bank.resetBank();
		bank.addBank(0, ITEM_ID, 1, false);
		bank.addBank(1, ITEM_ID, 1, false);
		bank.receiveItemTabs(new int[]{0, 1}, 1, true);
		bank.onRender();
		Field displayed = field(CustomBankInterface.class, "visibleStock");
		java.util.List<?> visible = (java.util.List<?>) displayed.get(bank);
		check(visible.size() == 1 && field(visible.get(0).getClass(), "bankID").getInt(visible.get(0)) == 1,
			"the selected tab displays the assigned bank slot");

		PacketHandler handler = new PacketHandler(client);
		RSBuffer_Bits packet = new RSBuffer_Bits(256);
		packet.putShort(2);
		packet.putShort(300);
		for (int slot = 0; slot < 2; slot++) {
			packet.putShort(ITEM_ID);
			packet.putInt(1);
			if (Config.CLIENT_VERSION >= 10047) packet.putByte(0);
		}
		packet.putByte(0); // filter count
		packet.putByte(1); // selected tab
		packet.putByte(0);
		packet.putByte(1);
		for (int tab = 0; tab < 10; tab++) packet.putByte(0);
		for (int tab = 0; tab < 10; tab++) {
			packet.putShort(tab == 1 ? 1 : 0);
			if (tab == 1) packet.putByte(7);
		}
		packet.putShort(1); // one charged stack
		packet.putShort(1); // second bank slot
		packet.putShort(1000);
		packet.putInt(0); packet.putInt(0); packet.putLong(742);
		java.util.BitSet levels = new java.util.BitSet();
		levels.set(742);
		byte[] bits = levels.toByteArray();
		packet.putByte(bits.length);
		for (byte value : bits) packet.putByte(value);
		int length = packet.packetEnd;
		packet.packetEnd = 0;
		field(PacketHandler.class, "packetsIncoming").set(handler, packet);
		method(PacketHandler.class, "showBank", int.class).invoke(handler, length);
		check(packet.packetEnd == length, "bank packet consumed including gap masks and charges");
		java.util.Map<?, ?> groups = (java.util.Map<?, ?>)field(CustomBankInterface.class, "chargeSlots").get(bank);
		Object group = groups.get(1);
		check(groups.size() == 1 && levels.equals(field(group.getClass(), "levels").get(group))
			&& field(group.getClass(), "summary").get(group).equals("0 full, 1 partial, 0 empty, 742 charges"),
			"charge metadata matches the physical bank slot across tabs and gaps");
		bank.onRender();
		visible = (java.util.List<?>) displayed.get(bank);
		check(visible.size() == 4 && visible.get(0) == null && visible.get(2) == null && visible.get(3) != null,
			"manual gaps are visible before the first stack");
		bank.setTabGaps(null);
		bank.setTabSorts(new int[10]);
		bank.onRender();
		Object tabStrip = field(CustomBankInterface.class, "itemTabs").get(bank);
		if (bank.usesWorkspace()) checkSidebars(client, bank, tabStrip);
		ItemSlotGrid tabs = (ItemSlotGrid) field(tabStrip.getClass(), "hitBoxes").get(tabStrip);
		positionPointer(client, tabs, 1);
		check(bank.beginItemPress(client.mouseX, client.mouseY), "the custom tab captures a drag");
		Thread.sleep(210);
		movePointer(client);
		render(surface, bank::onRender);
		check(hasGhost(surface, client), "the tab's item icon follows its drag");
		bank.endItemPress(-1, -1);
		bank.onRender();

		bank.receiveItemTabs(new int[]{0, 1}, 0, false);
		bank.onRender();
		visible = (java.util.List<?>) displayed.get(bank);
		check(visible.size() > 2 && visible.get(1) == null
			&& field(visible.get(0).getClass(), "bankID").getInt(visible.get(0)) == 0
			&& field(visible.get(0).getClass(), "bankID").getInt(visible.get(visible.size() - 1)) == 1,
			"All starts with unassigned items and separates the next section");
		bank.resetBank();
		bank.addBank(0, 3, 1, false);
		bank.addBank(1, 1, 0, true);
		bank.addBank(2, 2, 1, false);
		for (int mode : new int[]{1, 5, 3, 7, 2, 0}) {
			int[] settings = new int[10];
			settings[1] = mode;
			bank.setTabSorts(settings);
			bank.receiveItemTabs(new int[]{1, 1, 1}, 1, false);
			bank.onRender();
			visible = (java.util.List<?>) displayed.get(bank);
			Field id = field(visible.get(0).getClass(), "bankID");
			check(id.getInt(visible.get(1)) == 1, "empty pin remains in place");
			check(id.getInt(visible.get(0)) == (mode == 1 || mode == 3 ? 2 : 0), "sort mode " + mode);
		}
		bank.resetBank();
		bank.addBank(0, ITEM_ID, 1, false);
		bank.receiveItemTabs(null, 0, false);
		client.setShowDialogBank(false);
	}

	private static void checkSidebars(mudclient client, CustomBankInterface bank, Object tabs) throws Exception {
		Object workspace = field(CustomBankInterface.class, "workspace").get(bank);
		Object layout = field(workspace.getClass(), "layout").get(workspace);
		Object filters = field(workspace.getClass(), "filterSidebar").get(workspace);
		java.awt.Rectangle area = (java.awt.Rectangle) field(filters.getClass(), "scrollArea").get(filters);
		java.awt.Rectangle carried = (java.awt.Rectangle) field(layout.getClass(), "carried").get(layout);
		java.awt.Rectangle sort = (java.awt.Rectangle) field(layout.getClass(), "sort").get(layout);
		java.awt.Rectangle stock = (java.awt.Rectangle) field(layout.getClass(), "stock").get(layout);
		check(sort.y + sort.height <= stock.y && sort.x + sort.width == stock.x + stock.width, "sort above grid");
		Field first = field(filters.getClass(), "firstRow");
		Field row = field(workspace.getClass(), "carriedRow");
		for (java.awt.Rectangle box : new java.awt.Rectangle[]{area, carried}) {
			Field current = box == area ? first : row;
			Object owner = box == area ? filters : workspace;
			client.mouseX = box.x + box.width - 6;
			client.mouseY = box.y + 4;
			bank.scrollWorkspace(1);
			bank.onRender();
			check(current.getInt(owner) == 1, "side wheel scroll " + box + " row " + current.getInt(owner));
			bank.scrollWorkspace(-1);
			bank.onRender();
			client.setMouseButtonDown(1);
			bank.onRender();
			client.mouseY = box.y + box.height - 1;
			bank.onRender();
			check(current.getInt(owner) > 0, "drag sidebar thumb");
			check((box == area ? row.getInt(workspace) : first.getInt(filters)) == 0, "other list unchanged");
			client.mouseY = box.y + 4;
			bank.onRender();
			client.setMouseButtonDown(0);
			bank.onRender();
		}
		client.mouseX = sort.x + 5;
		client.mouseY = sort.y + 5;
		client.setMouseClick(1);
		bank.onRender();
		check(field(tabs.getClass(), "sorting").getBoolean(tabs), "sort opens");
		check(field(tabs.getClass(), "menuY").getInt(tabs) == sort.y + sort.height, "menu opens downward");
		client.setMouseClick(2);
		bank.onRender();
		check(!field(tabs.getClass(), "sorting").getBoolean(tabs), "menu dismisses");
	}

	private static void checkNativeDrag(Unsafe allocator, mudclient client, CustomBankInterface bank) throws Exception {
		ORSCApplet applet = (ORSCApplet) allocator.allocateInstance(ORSCApplet.class);
		field(ORSCApplet.class, "mudclient").set(null, client);
		ORSCApplet.MouseHandler mouse = applet.new MouseHandler();
		client.packetHandler = new PacketHandler(client);
		client.setShowDialogBank(true);
		bank.resetBank();
		bank.addBank(0, 1, 3, false);
		bank.addBank(1, 2, 1, false);
		bank.setTabGaps(new byte[10][0]);
		bank.receiveItemTabs(new int[]{0, 0}, 0, true);
		bank.onRender();
		java.awt.Canvas window = new java.awt.Canvas();
		for (int action = 0; action < 5; action++) {
			Network_Socket stream = (Network_Socket) allocator.allocateInstance(Network_Socket.class);
			stream.bufferBits = new RSBuffer_Bits(128);
			client.packetHandler.setClientStream(stream);
			ItemSlotGrid grid = (ItemSlotGrid) field(CustomBankInterface.class, "bankItemGrid").get(bank);
			positionPointer(client, grid, 0);
			field(CustomBankInterface.class, "insertBankItems").setBoolean(bank, action == 1);
			mouse.nativePointer(new MouseEvent(window, MouseEvent.MOUSE_PRESSED, 0, 0, client.mouseX, client.mouseY,
				1, false, MouseEvent.BUTTON1), MouseEvent.BUTTON1, true);
			check(bank.capturesItemPress(), "native press without focus change");
			mouse.mouseMoved(new MouseEvent(window, MouseEvent.MOUSE_MOVED, 0, 0, 0, 0, 0, false));
			check(bank.capturesItemPress(), "stray Swing motion cannot steal native drag");
			if (action == 3) grid = (ItemSlotGrid) field(CustomBankInterface.class, "carriedItemGrid").get(bank);
			if (action == 4) {
				Object strip = field(CustomBankInterface.class, "itemTabs").get(bank);
				grid = (ItemSlotGrid) field(strip.getClass(), "hitBoxes").get(strip);
			}
			positionPointer(client, grid, action == 2 ? 5 : 1);
			mouse.nativePointer(new MouseEvent(window, MouseEvent.MOUSE_RELEASED, 0, 0, client.mouseX, client.mouseY,
				1, false, MouseEvent.NOBUTTON), MouseEvent.BUTTON1, false);
			bank.onRender();
			byte[] sent = stream.bufferBits.dataBuffer;
			check((sent[2] & 255) == (action == 3 ? 22 : 199), "drop packet " + action);
			if (action != 3) check(sent[3] == new int[]{2,3,44,0,39}[action], "drop operation " + action);
		}
	}

	private static void checkFastBackpackDrag(Unsafe allocator, mudclient client, Method drawInventory) throws Exception {
		client.setShowDialogBank(false);
		Network_Socket stream = (Network_Socket) allocator.allocateInstance(Network_Socket.class);
		stream.bufferBits = new RSBuffer_Bits(128);
		client.packetHandler.setClientStream(stream);
		field(mudclient.class, "inventoryDragPanelDrawn").setBoolean(client, true);
		drawInventory.invoke(client, -15252, false);
		ItemSlotGrid grid = (ItemSlotGrid) field(mudclient.class, "draggableInventory").get(client);
		positionPointer(client, grid, 2);
		check(client.beginInventoryPress(client.mouseX, client.mouseY), "fast backpack press captured");
		field(mudclient.class, "inventoryPressedAt").setLong(client, System.nanoTime() + 1_000_000_000L);
		positionPointer(client, grid, 5);
		check(client.endInventoryPress(client.mouseX, client.mouseY), "fast backpack release captured");
		method(mudclient.class, "handleInventoryDrop", int.class).invoke(client, 5);
		byte[] sent = stream.bufferBits.dataBuffer;
		check((sent[2] & 255) == 199 && sent[3] == 4 && sent[7] == 2 && sent[11] == 5,
			"moving before the hold delay still sends a swap to the exact backpack cell");
	}

	private static void checkBankTabRetry(Unsafe allocator, mudclient client, CustomBankInterface bank) throws Exception {
		Network_Socket stream = (Network_Socket) allocator.allocateInstance(Network_Socket.class);
		stream.bufferBits = new RSBuffer_Bits(128);
		client.packetHandler.setClientStream(stream);
		client.setShowDialogBank(false);
		field(mudclient.class, "bankItemTabsRequested").setBoolean(client, true);
		// A relogin can receive a bank snapshot with stock and no manual-tab metadata.
		int[] stockOnly = {0, 2, 1, 244, 0, 1, 0, 0, 0, 1, 0, 0, 2, 0, 0, 0, 1, 0};
		applyInventoryPacket(client.packetHandler, "showBank", stockOnly);
		byte[] sent = stream.bufferBits.dataBuffer;
		check((sent[2] & 255) == 199 && sent[3] == 37, "bank open retries tab registration after an incomplete login handshake");
		int position = stream.bufferBits.packetEnd;
		applyInventoryPacket(client.packetHandler, "showBank", stockOnly);
		check(stream.bufferBits.packetEnd == position, "a second stock-only refresh does not repeat registration");
		bank.receiveFilterTabs(new String[]{"1|0|0|missing"}, true);
		int[] withTabs = Arrays.copyOf(stockOnly, stockOnly.length + 4);
		withTabs[stockOnly.length + 2] = 1;
		withTabs[stockOnly.length + 3] = 2;
		applyInventoryPacket(client.packetHandler, "showBank", withTabs);
		Object strip = field(CustomBankInterface.class, "itemTabs").get(bank);
		check(field(strip.getClass(), "count").getInt(strip) == 2, "the refreshed bank restores both custom tabs");
		bank.onRender();
		check(bank.bank.getControlText(bank.bankSearch).isEmpty(), "legacy filters must not hide stock after restoring tabs");
	}

	private static void checkFullBankTabs(Unsafe allocator, mudclient client, CustomBankInterface bank) throws Exception {
		// Full tab strip and a gap in the middle. All stock must be available without searching.
		int size = 119;
		client.setShowDialogBank(false);
		for (int selected = 0; selected <= 9; selected++) {
			RSBuffer_Bits data = new RSBuffer_Bits(2048);
			data.putShort(size);
			data.putShort(500);
			for (int i = 0; i < size; i++) {
				data.putShort(1 + i % 3);
				data.putInt(1);
				data.putByte(0);
			}
			data.putByte(0);
			data.putByte(selected);
			for (int i = 0; i < size; i++) data.putByte(i % 10);
			for (int t = 0; t < 10; t++) data.putByte(0);
			for (int t = 0; t < 10; t++) {
				data.putShort(t == 5 ? 1 : 0);
				if (t == 5) data.putByte(17);
			}
			data.putShort(0);
			int length = data.packetEnd;
			data.packetEnd = 0;
			field(PacketHandler.class, "packetsIncoming").set(client.packetHandler, data);
			method(PacketHandler.class, "showBank", int.class).invoke(client.packetHandler, length);
			client.setMouseClick(0);
			bank.onRender();
			java.util.List<?> visible = (java.util.List<?>) field(CustomBankInterface.class, "visibleStock").get(bank);
			java.util.BitSet seen = new java.util.BitSet();
			for (Object item : visible) {
				if (item != null) seen.set(field(item.getClass(), "bankID").getInt(item));
			}
			for (int i = 0; i < size; i++) check(seen.get(i) == (selected == 0 || i % 10 == selected),
				"stock without search, tab " + selected + " slot " + i);
			if (selected > 0) {
				Network_Socket withdrawal = (Network_Socket) allocator.allocateInstance(Network_Socket.class);
				withdrawal.bufferBits = new RSBuffer_Bits(128);
				client.packetHandler.setClientStream(withdrawal);
				ItemSlotGrid grid = (ItemSlotGrid) field(CustomBankInterface.class, "bankItemGrid").get(bank);
				positionPointer(client, grid, selected == 5 ? 1 : 0);
				check(bank.beginItemPress(client.mouseX, client.mouseY), "press first item");
				check(bank.endItemPress(client.mouseX, client.mouseY), "release first item");
				bank.onRender();
				byte[] request = withdrawal.bufferBits.dataBuffer;
				check(request[2] == 22 && request[4] == 1 + selected % 3 && request[11] == selected,
					"withdraw uses physical slot from tab " + selected);
			}
			if (selected == 9) break;
			Object strip = field(CustomBankInterface.class, "itemTabs").get(bank);
			ItemSlotGrid tabs = (ItemSlotGrid) field(strip.getClass(), "hitBoxes").get(strip);
			positionPointer(client, tabs, selected + 1);
			Network_Socket stream = (Network_Socket) allocator.allocateInstance(Network_Socket.class);
			stream.bufferBits = new RSBuffer_Bits(128);
			client.packetHandler.setClientStream(stream);
			check(bank.beginItemPress(client.mouseX, client.mouseY), "press tab");
			if (selected % 2 == 0) field(CustomBankInterface.class, "itemPressedAt").setLong(bank, System.nanoTime() - 300000000L);
			check(bank.endItemPress(client.mouseX, client.mouseY), "release tab");
			bank.onRender();
			byte[] sent = stream.bufferBits.dataBuffer;
			check((sent[2] & 255) == 199 && sent[3] == 38 && sent[4] == selected + 1, "select tab " + (selected + 1));
		}
	}

	private static void checkSlotPackets(mudclient client) throws Exception {
		PacketHandler packets = new PacketHandler(client);
		applyInventoryPacket(packets, "updateInventory", 0x81, 2, 0, ITEM_ID, 0, 0);
		check(client.inventoryIndexAtCell(0) == -1 && client.inventoryIndexAtCell(2) == 0,
			"full snapshot supplies the physical cell");
		applyInventoryPacket(packets, "updateInventoryItem", 0x81, 6, 0, ITEM_ID, 0);
		check(client.inventoryIndexAtCell(2) == 0 && client.inventoryIndexAtCell(6) == 1,
			"incremental pickup uses the server's cell");
		applyInventoryPacket(packets, "removeInventoryItem", 0);
		check(client.inventoryIndexAtCell(2) == -1 && client.inventoryIndexAtCell(6) == 0,
			"removing a packed index leaves all other items in their cells");
	}

	private static void applyInventoryPacket(PacketHandler packets, String opcode, int... values) throws Exception {
		RSBuffer_Bits payload = new RSBuffer_Bits(values.length);
		for (int value : values) payload.putByte(value);
		payload.packetEnd = 0;
		field(PacketHandler.class, "packetsIncoming").set(packets, payload);
		if ("removeInventoryItem".equals(opcode)) method(PacketHandler.class, opcode).invoke(packets);
		else method(PacketHandler.class, opcode, int.class).invoke(packets, values.length);
	}

	private static void checkBankGhost(mudclient client, CustomBankInterface bank, MudClientGraphics surface,
		String gridField, String label, boolean preview) throws Exception {
		checkBankGhost(client, bank, surface, gridField, label, preview, 0);
	}

	private static void checkBankGhost(mudclient client, CustomBankInterface bank, MudClientGraphics surface,
		String gridField, String label, boolean preview, int cell) throws Exception {
		positionPointer(client, (ItemSlotGrid) field(CustomBankInterface.class, gridField).get(bank), cell);
		render(surface, bank::onRender);
		check(!hasGhost(surface, client), label + " before press");
		check(bank.beginItemPress(client.mouseX, client.mouseY), "first press");
		bank.cancelOrphanedPress();
		check(!bank.capturesItemPress(), "button-up motion cancels a lost release");
		check(bank.beginItemPress(client.mouseX, client.mouseY), "retry press");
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
		bank.cancelOrphanedPress();
		check(field(CustomBankInterface.class, "desktopRelease").get(bank) != null, "queued release preserved");
		render(surface, bank::onRender);
		check(!hasGhost(surface, client), label + " release clears ghost");
	}

	private static void positionPointer(mudclient client, ItemSlotGrid grid, int cell) throws Exception {
		check(grid != null, "draw registered an item grid");
		int width = field(ItemSlotGrid.class, "cellWidth").getInt(grid);
		int height = field(ItemSlotGrid.class, "cellHeight").getInt(grid);
		int columns = field(ItemSlotGrid.class, "columns").getInt(grid);
		client.mouseX = field(ItemSlotGrid.class, "left").getInt(grid) + (cell % columns + 1) * width - 4;
		client.mouseY = field(ItemSlotGrid.class, "top").getInt(grid) + (cell / columns + 1) * height - 4;
	}

	private static void movePointer(mudclient client) {
		client.mouseX = 80;
		client.mouseY = 130;
	}

	private static boolean hasGhost(MudClientGraphics surface, mudclient client) {
		int x = client.mouseX;
		int y = client.mouseY;
		return isGhostPixel(surface, x, y)
			&& isGhostPixel(surface, x - 4, y - 4)
			&& isGhostPixel(surface, x + 4, y + 4);
	}

	private static boolean isGhostPixel(MudClientGraphics surface, int x, int y) {
		int pixel = surface.pixelData[y * WIDTH + x];
		int red = pixel >> 16 & 255;
		int blue = pixel & 255;
		return red > 140 && red < 250 && (pixel >> 8 & 255) < 100 && blue > 140 && blue < 250;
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
