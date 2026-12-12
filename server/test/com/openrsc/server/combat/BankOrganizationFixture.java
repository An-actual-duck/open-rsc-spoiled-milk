package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.model.container.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.Packet;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.handlers.InterfaceOptionHandler;
import com.openrsc.server.net.rsc.parsers.impl.PayloadCustomParser;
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
			bank.depositItemFromInventorySlot(0,id,false,1,0);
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
			System.out.println("PASS bank grouping, pinned withdrawals, market staging and preset roundtrip");
		}
	}
}
