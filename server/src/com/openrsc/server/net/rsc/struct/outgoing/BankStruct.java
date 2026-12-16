package com.openrsc.server.net.rsc.struct.outgoing;

import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.struct.AbstractStruct;

public class BankStruct extends AbstractStruct<OpcodeOut> {

	public int itemsStoredSize;
	public java.util.Map<Integer, com.openrsc.server.model.container.ItemCharges> balances;
	public int maxBankSize;
	public int[] catalogIDs;
	public int[] amount;
	public boolean includesPinMetadata;
	public boolean[] pinned;
	public String[] filterTabs;
	public int[] itemTabs;
	public int activeItemTab;
	public int[] tabSorts;
	public byte[][] tabGaps;
}
