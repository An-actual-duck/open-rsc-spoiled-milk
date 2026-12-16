package com.openrsc.server.model;

import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

/**
 * A WalkingQueue stores steps the client needs to walk and allows
 * this queue of steps to be modified.
 * The class will also process these steps when processNextMovement()
 * is called. This should be called once per server cycle.
 */
public class WalkingQueue {
	private boolean DEBUG = false;
	private Mob mob;

	public Path path;
	public boolean playerWasWalking;

	public WalkingQueue(Mob entity) {
		this.mob = entity;
	}

   /**
    * Handles logic to run when the player finishes walking. A player has finished walking if they 
	* were walking and then their path becomes null or empty.
    */ 
	private void handlePlayerFinishedWalking() {
		if (playerWasWalking) {
			Player currentPlayer = mob.isPlayer() ? (Player)mob : null;

			// Only track finished walking status of players.
			if (currentPlayer != null && !currentPlayer.isBusy()) {
				Point targetTile = currentPlayer.getLastTileClicked();

				if (targetTile != null) {
					// Target would be the other player currentPlayer clicked on.
					Player target = currentPlayer.getWorld()
						.getRegionManager().findInteractionPlayer(
							targetTile.getX(),
							targetTile.getY(),
							currentPlayer,
							false);

					if (target != null && target != currentPlayer) {
						// Is current player within 1 tile of target?
						boolean targetWithinOneTile = currentPlayer.withinRange(targetTile, 1);

						// Face the other player. This will have no effect if player_blocking config is disabled.
						if (targetWithinOneTile) {
							currentPlayer.face(target);
						}
					}
					
					// Reset lastTileClicked so the player doesn't re-face the last player they clicked on.
					currentPlayer.setLastTileClicked(null);
				}
			}
		}

		playerWasWalking = false;
	}

	/**
	 * Processes the next player's movement.
	 */
	public void processNextMovement() {
		processNextMovementAndReport();
	}

	/** Includes the one-time end-of-path cleanup, without inspecting checked world coordinates. */
	public boolean hasPendingMovementWork() {
		return path != null || playerWasWalking;
	}

	/** Existing void facade remains compatible; only an actual queued displacement earns cadence. */
	public boolean processNextMovementAndReport() {
		if (com.openrsc.server.content.Entangle.rooted(mob)) return false;
		if (com.openrsc.server.content.monsterslayer.SlayerRewardCombat.whipBlocked(mob)) return false;
		if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.actionsBlocked(mob)) return false;
		if (com.openrsc.server.content.monsterslayer.CockatriceCombat.movementBlocked(mob)) return false;
		if (path == null) {
			handlePlayerFinishedWalking();
			return false;
		} else if (path.isEmpty()) {
			handlePlayerFinishedWalking();
			reset();
			return false;
		}
		if (mob.isPlayer()
			&& mob.getWorld().getServer().getGameUpdater()
				.isNativeTerrainActivationMovementHeld((Player) mob)) {
			return false;
		}
		if (mob.isPlayer() && !mob.getAttribute("blink", false)
			&& mob.getWorld().getServer().getGameUpdater()
				.isOutsideInstalledSurfaceCoverage((Player) mob, path.getNextPoint())) {
			return false;
		}

		// Player is walking if path is not null or empty.
		playerWasWalking = true;

		Point walkPoint = path.poll();

		if (mob.getAttribute("blink", false)) {
			Point before = mob.getLocation();
			if (path.size() >= 1) {
				walkPoint = path.getLastPoint();
				((Player) mob).teleport(walkPoint.getX(), walkPoint.getY(), false);
			}
			return !before.equals(mob.getLocation());
		}

		int destX = walkPoint.getX();
		int destY = walkPoint.getY();
		int startX = mob.getX();
		int startY = mob.getY();
		if (!PathValidation.checkAdjacent(mob, startX, startY, destX, destY)) {
			reset();
			if (DEBUG && mob.isPlayer()) System.out.println("Failed adjacent check, not pathing.");
			return false;
		}

		if (mob.isNpc()) {
			Npc npc = (Npc) mob;
			Point destinationPoint = Point.location(destX, destY);
			if (NpcMovementBoundary.allows(npc, destinationPoint)
				|| (destX == 0 && destY == 0)) {
				mob.face(Point.location(destX, destY));
				mob.setLocation(Point.location(destX, destY));
			} else {
				reset();
				return false;
			}
		}
		else {
			Player player = (Player) mob;
			player.face(Point.location(destX, destY));
			player.setLocation(Point.location(destX, destY));
			player.stepIncrementActivity();
            com.openrsc.server.content.AgilityUtilityEquipment.walkedTile(player);
		}
		return startX != mob.getX() || startY != mob.getY();
	}

	public Point getNextMovement() {
		if (path == null || path.isEmpty()) {
			return mob.getLocation();
		}
		Point destPoint = path.getNextPoint();
		Point curPoint = mob.getLocation();
		if (!PathValidation.checkAdjacent(mob, curPoint.getX(), curPoint.getY(), destPoint.getX(), destPoint.getY())) {
			return curPoint;
		} else {
			return destPoint;
		}
	}

	public void reset() {
		path = null;
		if (this.mob.isPlayer()) {
			if (this.mob.getDropItemEvent() != null) {
				this.mob.runDropEvent(true);
			}
		}
		if (this.mob.getTalkToNpcEvent() != null) {
			this.mob.runTalkToNpcEvent();
		}
	}

	public boolean finished() {
		return path == null || path.isEmpty();
	}

	public void setPath(Path path) {
		this.path = path;
	}
}
