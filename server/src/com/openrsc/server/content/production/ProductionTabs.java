package com.openrsc.server.content.production;

import com.openrsc.server.model.entity.player.Player;

import java.util.function.ObjIntConsumer;

/** Selects an authoritative catalog within the current production interaction. */
public final class ProductionTabs {
	public static final String SHOP_CLIENT_ATTRIBUTE = "point_shop_tabs_client";
	public static final String STATION_CLIENT_ATTRIBUTE = "station_catalog_client";
	private final String[] labels;
	private final int selected;
	private final ObjIntConsumer<Player> openCatalog;

	public ProductionTabs(String[] labels, int selected, ObjIntConsumer<Player> openCatalog) {
		this.labels = labels.clone();
		this.selected = selected;
		this.openCatalog = openCatalog;
	}

	public String[] getLabels() { return labels.clone(); }
	public int getSelected() { return selected; }

	public ProductionTabs withSelection(int tab) {
		return new ProductionTabs(labels, tab, openCatalog);
	}

	public void open(Player player, int tab) {
		if (tab >= 0 && tab < labels.length && tab != selected) {
			openCatalog.accept(player, tab);
		}
	}
}
