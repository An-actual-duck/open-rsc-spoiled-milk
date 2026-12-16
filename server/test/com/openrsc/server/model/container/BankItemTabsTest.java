package com.openrsc.server.model.container;

import com.openrsc.server.model.Cache;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class BankItemTabsTest {
	public static void main(String[] args) {
		BankItemTabs tabs = new BankItemTabs();
		check(tabs.validDrop(1) && !tabs.validDrop(2), "only the next tab can be created");
		tabs.assign(100, 1);
		tabs.assign(101, 1);
		tabs.assign(200, 2);
		tabs.assign(300, 3);
		check(tabs.select(2), "existing tab can be selected");
		check(tabs.sort(2, 6) && !tabs.sort(1, 2), "sort only the current tab");
		check(tabs.swapTabs(1, 2), "tabs can be rearranged");
		check(tabs.sorts()[1] == 6, "sort follows swapped tab");
		check(tabs.tabOf(200) == 1 && tabs.active() == 1, "selected tab follows its items");
		check(tabs.collapse(2).equals(new HashSet<>(Arrays.asList(100, 101))), "collapse returns an entire group's items");
		check(tabs.tabOf(100) == 0 && tabs.tabOf(300) == 2, "collapse moves items to main and closes numbering gaps");

		tabs.select(1);
		check(tabs.retain(Collections.singleton(300)), "withdrawal can empty a tab");
		check(tabs.active() == 0 && tabs.tabOf(300) == 1, "empty active tab falls back to All");

		Cache cache = new Cache();
		for (int i = 0; i < 200; i++) tabs.assign(1000 + i, i % BankItemTabs.LIMIT + 1);
		tabs.select(3);
		check(tabs.sort(3, 7), "descending ID sort");
		tabs.save(cache);
		check(cache.getCacheMap().size() > 1, "large banks are saved in chunks");
		for (Map.Entry<String, Object> entry : cache.getCacheMap().entrySet()) {
			check(entry.getKey().length() <= 32 && entry.getValue().toString().length() <= 150,
				"cache chunks fit the existing database columns");
		}
		BankItemTabs loaded = new BankItemTabs();
		loaded.load(cache);
		for (int i = 0; i < 200; i++) check(loaded.tabOf(1000 + i) == tabs.tabOf(1000 + i), "tab membership survives reload");
		check(loaded.sorts()[3] == 7, "sort persists across reload");
		check(!loaded.validDrop(10), "the nine custom tab limit is enforced");
		while (loaded.count() > 0) loaded.collapse(1);
		loaded.save(cache);
		check(cache.getCacheMap().isEmpty(), "collapsed tabs clear persisted memberships");

		cache.store("bank_item_tabs_v1_2", "200:1,broken:2,201:2");
		loaded.load(cache);
		check(loaded.tabOf(200) == 1 && loaded.tabOf(201) == 2, "missing and malformed cache records preserve valid memberships");
		loaded.collapse(1);
		loaded.collapse(1);
		loaded.save(cache);
		check(cache.getCacheMap().isEmpty(), "obsolete chunks after a missing record are cleared");

		BankPinLayout.Layout layout = BankPinLayout.build(Arrays.asList(10, 20, 30),
			Collections.singletonMap(2, 99), 30);
		Set<Integer> collapsed = new HashSet<>(Arrays.asList(20, 99));
		BankPinLayout.Rearrangement reordered = BankPinLayout.moveToEnd(layout, collapsed);
		check(reordered.getSourceOrder().equals(Arrays.asList(0, 2, 1)), "moved items append in display order");
		check(reordered.getPins().equals(Collections.singletonMap(3, 99)), "empty pinned slots move with their tab");
		BankPinLayout.Layout mixed = BankPinLayout.build(Arrays.asList(3, 4, 1, 2), Collections.emptyMap(), 30);
		check(BankPinLayout.insertGrouped(mixed, id -> id > 2 ? 1 : 0, 0, 2)
			.getSourceOrder().equals(Arrays.asList(0, 2, 3, 1)), "insert follows visible sections");
		System.out.println("PASS: manual bank tabs, persisted membership, and pinned-slot order");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
