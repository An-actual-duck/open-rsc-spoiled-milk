package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.model.container.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.Packet;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.handlers.BankHandler;
import com.openrsc.server.net.rsc.handlers.InterfaceOptionHandler;
import com.openrsc.server.net.rsc.parsers.impl.PayloadCustomParser;
import com.openrsc.server.net.rsc.struct.incoming.BankStruct;
import com.openrsc.server.net.rsc.struct.incoming.OptionsStruct;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.List;

public final class BankOrganizationFixture {
	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	private static int fingerprint(Bank bank) {
		int hash = 1;
		int[] tabs = bank.itemTabMemberships(bank.getDisplaySlots());
		int index = 0;
		for (Bank.DisplaySlot item : bank.getDisplaySlots())
			hash = 31 * (31 * hash + item.getCatalogId()) + tabs[index++];
		return hash;
	}

	private static void drop(CurrentCombatHarness h, Player player, int slot, int catalog, int tab, int cell)
			throws Exception {
		ByteBuf data = Unpooled.buffer(8).writeByte(44).writeShort(slot).writeShort(catalog).writeByte(tab).writeShort(cell);
		try {
			OptionsStruct request = (OptionsStruct) new PayloadCustomParser().parse(new Packet(199, data), player);
			check(request.index == 44, "destination " + cell + " overwrote bank command " + request.index);
			int before = h.countOutgoingPackets(player, OpcodeOut.SEND_BANK_OPEN);
			new InterfaceOptionHandler().process(request, player);
			check(h.countOutgoingPackets(player, OpcodeOut.SEND_BANK_OPEN) == before + 1, "bank refreshed after drop");
			List<?> sent = (List<?>) CurrentCombatHarness.readPrivateField(player, "outgoingPackets");
			ByteBuf response = ((Packet) sent.get(sent.size() - 1)).getBuffer().duplicate();
			int size = response.readUnsignedShort();
			check(size == player.getBank().getDisplaySlots().size(), "bank response stack count");
			response.skipBytes(2 + 7 * size + 2 + size + 10);
			for (byte[] expected : player.getBank().tabGaps()) {
				byte[] actual = new byte[response.readUnsignedShort()];
				response.readBytes(actual);
				check(Arrays.equals(expected, actual), "bank response gap mask");
			}
		} finally {
			data.release();
		}
	}

	private static void depositOnTab(Player player, int slot, int id, int tab) throws Exception {
		ByteBuf data = Unpooled.buffer(10).writeShort(id).writeInt(1).writeShort(slot).writeByte(1).writeByte(tab);
		try {
			BankStruct request = (BankStruct) new PayloadCustomParser().parse(new Packet(23, data), player);
			new BankHandler().process(request, player);
		} finally {
			data.release();
		}
	}

	static void selectAndWithdraw(Player player, int tab, int slot) throws Exception {
		ByteBuf select = Unpooled.buffer(2).writeByte(38).writeByte(tab);
		ByteBuf withdraw = Unpooled.buffer(9);
		try {
			PayloadCustomParser parser = new PayloadCustomParser();
			new InterfaceOptionHandler().process((OptionsStruct) parser.parse(new Packet(199, select), player), player);
			Bank bank = player.getBank();
			check(bank.activeItemTab() == tab, "selected tab " + tab);
			int id = bank.getDisplaySlot(slot).getCatalogId();
			check(bank.itemTabMemberships(bank.getDisplaySlots())[slot] == tab, "source belongs to selected tab");
			withdraw.writeShort(id).writeInt(1);
			if (player.getConfig().WANT_BANK_NOTES) withdraw.writeByte(0);
			withdraw.writeShort(slot);
			BankStruct request = (BankStruct) parser.parse(new Packet(22, withdraw), player);
			check(request.sourceSlot == slot, "preserve wide slot");
			new BankHandler().process(request, player);
			check(player.getCarriedItems().getInventory().countId(id) == 1, "withdraw from tab " + tab);
		} finally {
			select.release();
			withdraw.release();
		}
	}

	private static void checkReloginTabPacket(CurrentCombatHarness h, Player player) throws Exception {
		player.setClientVersion(10067);
		player.removeAttribute(Bank.ITEM_TABS_CLIENT_ATTRIBUTE);
		h.recordOutgoingPackets(player);
		ActionSender.showBank(player);
		List<?> packets = (List<?>) CurrentCombatHarness.readPrivateField(player, "outgoingPackets");
		ByteBuf initial = ((Packet) packets.get(packets.size() - 1)).getBuffer().duplicate();
		check(initial.readUnsignedShort() == 1 && initial.readableBytes() == 9, "bank has stock but no unregistered tab metadata");

		ByteBuf request = Unpooled.buffer(1).writeByte(37);
		try {
			OptionsStruct advertise = (OptionsStruct) new PayloadCustomParser().parse(new Packet(199, request), player);
			new InterfaceOptionHandler().process(advertise, player);
			check(h.countOutgoingPackets(player, OpcodeOut.SEND_BANK_OPEN) == 2, "registration refreshes the open bank");
			ByteBuf refreshed = ((Packet) packets.get(packets.size() - 1)).getBuffer().duplicate();
			refreshed.skipBytes(11);
			check(refreshed.readUnsignedByte() == 0, "no saved filter tabs in the manual tab snapshot");
			refreshed.readUnsignedByte(); // selected tab
			check(refreshed.readUnsignedByte() == 1, "refreshed snapshot restores the persisted tab membership");
			new InterfaceOptionHandler().process(advertise, player);
			check(h.countOutgoingPackets(player, OpcodeOut.SEND_BANK_OPEN) == 2, "duplicate registration leaves the open bank alone");
		} finally {
			request.release();
		}
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.server().getConfig().WANT_CUSTOM_BANKS = true;
			Player p = h.player("tab test", 442, 440);
			h.recordOutgoingPackets(p);
			p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
			p.getClientLimitations().supportsBankItemPinning = true;
			p.setAttribute(Bank.ITEM_TABS_CLIENT_ATTRIBUTE, true);
			p.setAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE, true);
			p.setBank(new Bank(p));
			p.getSettings().setAppearance(new com.openrsc.server.model.PlayerAppearance(2,8,14,0,1,2));
			Bank bank = p.getBank();
			Inventory inv = p.getCarriedItems().getInventory();
			int logs = ItemId.LOGS.id(), knife = ItemId.KNIFE.id(), chisel = ItemId.CHISEL.id();
			for (int id : new int[]{logs, knife, chisel}) check(inv.add(new Item(id)), "inventory input");
			check(inv.reorderDisplaySlots(0, 29, false, logs), "move into gap");
			check(inv.reorderDisplaySlots(2, 9, false, chisel), "move chisel");
			Inventory staged = inv.copyForTransaction();
			check(Arrays.equals(staged.displaySlots(), new int[]{29,1,9}), "market snapshot");
			inv.publishTransaction(staged);
			BankPreset preset = bank.getBankPreset(0);
			preset.captureInventory();
			check(preset.getInventory()[29].getCatalogId() == logs, "preset cell");
			p.setAccessingBank(true);
			bank.depositAllFromInventory();
			check(inv.size() == 0 && bank.getItems().size() == 3, "deposit");
			int first = bank.getDisplaySlot(0).getCatalogId();
			check(!bank.placeInGap(0, first, 0, 1), "reject occupied cell");
			check(!bank.placeInGap(0, first + 1, 0, 9), "reject stale source");
			drop(h, p, 0, first, 0, 9);
			check(bank.getDisplaySlot(2).getCatalogId() == first && bank.getItems().size() == 3, "packed order");
			bank.loadPinnedSlotsFromCache();
			check(Arrays.equals(bank.tabGaps()[0], new byte[]{(byte)249,1}), "blank cells survive reload");
			check(bank.sortTab(0, 1) && !bank.placeInGap(2, first, 0, 0), "no sparse drops while sorted");
			check(bank.sortTab(0, 0), "return to manual sort");
			drop(h, p, 2, first, 0, 0);
			check(bank.tabGaps()[0].length == 0 && bank.getDisplaySlot(0).getCatalogId() == first, "trim end gaps");
			bank.withdrawItemToInventory(first, 1, false, true, 0);
			check(bank.tabGaps()[0][0] == 1, "withdrawal leaves a gap");
			bank.depositItemFromInventorySlot(0, first, false, 1, 0);
			check(bank.tabGaps()[0].length == 0 && bank.getDisplaySlot(0).getCatalogId() == first, "reuse first gap");
			int hash = fingerprint(bank);
			check(!bank.moveCategory(0, 1, hash + 1, new byte[]{5}), "stale selection");
			check(bank.moveCategory(0, 1, hash, new byte[]{5}), "bulk create");
			check(Arrays.equals(bank.itemTabMemberships(bank.getDisplaySlots()), new int[]{0,1,1}), "assignment");
			check(bank.moveCategory(1, 0, fingerprint(bank), new byte[]{2}), "bulk remove");
			check(bank.activeItemTab() == 1, "remaining tab stays selected");
			int id = bank.getDisplaySlot(1).getCatalogId();
			check(bank.pinDisplaySlot(1,id), "pin in custom tab");
			drop(h, p, 1, id, 1, 6);
			bank.withdrawItemToInventory(id,1,false,true,1);
			check(bank.tabGaps()[1][0] == 63, "blank cells ahead of placeholder persist");
			check(bank.getDisplaySlot(1).getItem() == null && bank.activeItemTab() == 1, "empty pin stays");
			bank.depositItemFromInventorySlot(0,id,false,1,-1);
			check(bank.getDisplaySlot(1).getItem() != null && inv.size() == 0, "refill in original tab");
			preset.attemptPresetLoadout();
			check(Arrays.equals(inv.displaySlots(), new int[]{1,9,29}), "preset roundtrip " + Arrays.toString(inv.displaySlots()));
			check(inv.get(2).getCatalogId() == logs, "restored item");
			check(inv.remove(inv.get(1), false) >= 0, "use chisel before next load");
			p.setAccessingBank(true);
			preset.attemptPresetLoadout();
			check(Arrays.equals(inv.displaySlots(), new int[]{1,29}), "missing item leaves a gap");
			check(inv.add(new Item(logs, 7, true)), "noted stack");
			bank.depositItemFromInventorySlot(2, logs, true, 5, 0);
			check(inv.get(2).getAmount() == 2 && inv.get(1).getAmount() == 1
				&& bank.countId(logs) == 5, "noted deposit leaves ordinary item alone");
			Player dropper = h.player("tab drop", 442, 440);
			dropper.getClientLimitations().maxItemId = Integer.MAX_VALUE;
			dropper.getClientLimitations().supportsBankItemPinning = true;
			dropper.setAttribute(Bank.ITEM_TABS_CLIENT_ATTRIBUTE, true);
			dropper.setBank(new Bank(dropper));
			dropper.setAccessingBank(true);
			Bank dropBank = dropper.getBank();
			Inventory dropInventory = dropper.getCarriedItems().getInventory();
			check(dropBank.add(new Item(logs, 5), false), "seed existing bank stack");
			check(dropInventory.add(new Item(logs, 2, true)), "seed duplicate backpack stack");
			depositOnTab(dropper, 0, logs, 2);
			check(dropInventory.get(0).getAmount() == 2 && dropBank.countId(logs) == 5,
				"invalid tab drop leaves both containers alone");
			depositOnTab(dropper, 0, logs, 1);
			check(dropInventory.get(0).getAmount() == 1 && dropBank.countId(logs) == 6,
				"drop merges just the chosen amount");
			check(dropBank.itemTabMemberships(dropBank.getDisplaySlots())[0] == 1,
				"existing stack creates and joins the new tab");
			dropBank.loadPinnedSlotsFromCache();
			check(dropBank.selectItemTab(1) && dropBank.itemTabMemberships(dropBank.getDisplaySlots())[0] == 1,
				"populated tab and merged stock survive loading the cache");
			checkReloginTabPacket(h, dropper);
			System.out.println("PASS bank grouping, exact deposits, missing-tab refresh, pinned withdrawals, market staging and preset roundtrip");
		}
	}
}
