package com.openrsc.server.model.entity.player;

import com.openrsc.server.content.market.TradeSettlement;
import com.openrsc.server.model.container.ContainerListener;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.container.ItemContainer;
import com.openrsc.server.net.rsc.ActionSender;

public class Trade implements ContainerListener {

	private static final java.util.concurrent.atomic.AtomicInteger NEXT = new java.util.concurrent.atomic.AtomicInteger();
	private int revision;
	private TradeSettlement.Offer selections;

	public int revision() { return revision; }
	public TradeSettlement.Offer selections() { return selections; }
	public void advanceRevision() {
		revision = NEXT.updateAndGet(i -> i == Integer.MAX_VALUE ? 1 : i + 1);
	}

	private Player player;
	private Player tradeRecipient;

	private boolean tradeAccepted;
	private boolean tradeConfirmAccepted;

	private boolean tradeActive;

	private ItemContainer tradeOffer;

	public Trade(Player player) {
		this.player = player;
		this.tradeOffer = new ItemContainer(player, 12, false);
	}


	public ItemContainer getTradeOffer() {
		return tradeOffer;
	}

	public void setTradeOffer(ItemContainer tradeOffer) {
		this.tradeOffer = tradeOffer;
	}

	@Override
	public void fireItemChanged(int slot) {
		// Intentionally no-op: PlayerTradeHandler sends offer updates explicitly.
	}

	@Override
	public void fireItemsChanged() {
		// Intentionally no-op: PlayerTradeHandler sends offer updates explicitly.
	}

	public boolean isTradeActive() {
		return tradeActive;
	}

	public void setTradeActive(boolean tradeActive) {
		this.tradeActive = tradeActive;
	}

	public Player getTradeRecipient() {
		return tradeRecipient;
	}

	public void setTradeRecipient(Player tradeRecipient) {
		this.tradeRecipient = tradeRecipient;
	}

	public void resetAll() {
		if (tradeRecipient != null && !tradeRecipient.isFollowing()) {
			final Player tradeRecipient = this.tradeRecipient;

			this.tradeRecipient = null;

			if (player.equals(tradeRecipient.getTrade().getTradeRecipient())) {
				tradeRecipient.getTrade().resetAll();
			}
		}

		if (isTradeActive()) {
			ActionSender.sendTradeWindowClose(player);
		}

		setTradeActive(false);
		setTradeAccepted(false);
		setTradeConfirmAccepted(false);

		resetOffer();
	}

	public void resetOffer() {
		tradeOffer.clear();
		selections = null;
		if (tradeActive && com.openrsc.server.database.ItemChargeStorage.ENABLED) {
			selections = new TradeSettlement.Offer(player);
			advanceRevision();
		} else revision = 0;
	}

	public boolean isTradeAccepted() {
		return tradeAccepted;
	}

	public void setTradeAccepted(boolean tradeAccepted) {
		this.tradeAccepted = tradeAccepted;
	}

	public boolean isTradeConfirmAccepted() {
		return tradeConfirmAccepted;
	}

	public void setTradeConfirmAccepted(boolean tradeConfirmAccepted) {
		this.tradeConfirmAccepted = tradeConfirmAccepted;
	}

	public void addToOffer(Item tItem) {
		tradeOffer.add(tItem);
	}


	@Override
	public void fireContainerFull() {
		// Intentionally no-op: trade-offer capacity is validated by the handler.
	}
}
