package com.openrsc.server.model.action;

import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.world.region.RegionManager;
import com.openrsc.server.io.AgilityShortcut;
import com.openrsc.server.io.NativeLayeredWorldPackage;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.world.coordinate.NativeLayeredGameObjectIdentity;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;

/** Surveyed approaches and landings for the scenery models fitted to this mountain. */
public final class MountainAgilityRoute {
	private static final int REQUIRED_LEVEL = 70;
	private static final int FIRST_MODEL_ID = 1358;
	private static final Obstacle[] OBSTACLES = {
		climb(394, 415, 394, 416, 394, 413),
		climb(394, 409, 394, 409, 392, 409),
		new Obstacle(tile(390, 408), tile(390, 408), new AgilityShortcut(AgilityShortcut.Template.BALANCE,
			REQUIRED_LEVEL, 65, 95, 99, tile(386, 408), tile(390, 417))),
		climb(385, 408, 386, 408, 384, 408),
		climb(382, 407, 382, 407, 380, 407),
		climb(379, 400, 379, 402, 379, 398)
	};
	// The long side of the sled borders impassable snow. Board at the clear corner.
	private static final WorldLocation SLED = tile(386, 402);
	private static final WorldLocation BOARDING = tile(385, 401);
	private static final WorldLocation DISEMBARK = tile(424, 411);
	// This shelf has no ordinary walking exit. Never strand a low-level player here.
	private static final Obstacle ICE_LEDGE = new Obstacle(tile(423, 415), tile(425, 415),
		new AgilityShortcut(AgilityShortcut.Template.JUMP, 1, 100, 100, 1, tile(424, 417), tile(424, 417)));

	public static AgilityShortcut iceLedgeJump(WorldLocation anchor, int direction, WorldLocation takeoff) {
		return direction == 0 && ICE_LEDGE.location.equals(anchor) && ICE_LEDGE.approach.equals(takeoff)
			? ICE_LEDGE.shortcut : null;
	}

	private static final class Obstacle {
		final WorldLocation location;
		final WorldLocation approach;
		final AgilityShortcut shortcut;
		Obstacle(WorldLocation location, WorldLocation approach, AgilityShortcut shortcut) {
			this.location = location;
			this.approach = approach;
			this.shortcut = shortcut;
		}
	}
	private MountainAgilityRoute() {}

	public static boolean approach(Player player, GameObject object) {
		if (object.getID() == ENTRANCE.id || object.getID() == EXIT.id) {
			boolean entering = object.getID() == ENTRANCE.id;
			approachCave(player, object, entering ? ENTRANCE : EXIT, entering ? EXIT : ENTRANCE);
			return true;
		}
		if (object.getID() == SceneryId.TOBOGGAN.id()) {
			approachSled(player, object);
			return true;
		}
		int index = object.getID() - FIRST_MODEL_ID;
		boolean ledge = object.getID() == SceneryId.ICE_LEDGE.id();
		if (!ledge && (index < 0 || index >= OBSTACLES.length)) return false;
		Obstacle obstacle = ledge ? ICE_LEDGE : OBSTACLES[index];
		NativeLayeredGameObjectIdentity identity = object.getLoc().getNativeLayeredGameObjectIdentity();
		if (identity == null || !"scenery".equals(identity.getKind()) || !obstacle.location.equals(identity.getLocation())
			|| (ledge && object.getDirection() != 0)) {
			if (ledge) player.message("There is no safe jump here.");
			return ledge;
		}
		if (ledge && player.getWorldLocation().getCoordinate().getY() > obstacle.approach.getCoordinate().getY()) {
			player.resetPath();
			player.message("You can only jump down from the top of the ledge.");
			return true;
		}

		NativeLayeredWorldPackage owner = player.getWorld().getRegionManager()
			.findNativeLayeredWorldPackage(identity.getPackageId()).orElse(null);
		if (owner == null || player.getWorld().getRegionManager()
			.findNativeLayeredWorldPackage(player.getWorldLocation()).orElse(null) != owner
			|| player.getWorldLocation().getCoordinate().getLevel() != obstacle.approach.getCoordinate().getLevel()) {
			return true;
		}

		// The client aims for the model pivot. The rope foot and some ledges use a different tile.
		walkTo(player, obstacle.approach, () ->
			ConfiguredAgilityShortcutHandler.begin(player, object, obstacle.shortcut, owner,
				() -> ledge
					? iceLedgeJump(identity.getLocation(), object.getDirection(), player.getWorldLocation()) != null
					: obstacle.approach.equals(player.getWorldLocation()), true,
				() -> player.getWorld().getServer().getCombatRandom().nextInt(10000)));
		return true;
	}

	private static final CaveMouth ENTRANCE = new CaveMouth(SceneryId.ICE_MOUNTAIN_CAVE_ENTRANCE, 412, 420, 0, 4, 421);
	private static final CaveMouth EXIT = new CaveMouth(SceneryId.ICE_MOUNTAIN_CAVE_EXIT, 410, 419, -1, 0, 418);

	private static final class CaveMouth {
		final int id, direction;
		final WorldLocation location, approach;

		CaveMouth(SceneryId scenery, int x, int y, int level, int direction, int approachY) {
			this.id = scenery.id();
			this.direction = direction;
			this.location = WorldLocation.global(new WorldCoordinate(x, y, level));
			this.approach = WorldLocation.global(new WorldCoordinate(x, approachY, level));
		}

		boolean matches(GameObject object) {
			return object != null && !object.isRemoved() && object.getID() == id
				&& object.getDirection() == direction && location.equals(object.getWorldLocation());
		}
	}

	private static void approachCave(Player player, GameObject object, CaveMouth from, CaveMouth to) {
		RegionManager regions = player.getWorld().getRegionManager();
		NativeLayeredWorldPackage owner = regions.findNativeLayeredWorldPackage(from.location).orElse(null);
		if (owner == null || !from.matches(object) || regions.findNativeLayeredScenery(from.location) != object
			|| regions.findNativeLayeredWorldPackage(player.getWorldLocation()).orElse(null) != owner
			|| player.getWorldLocation().getCoordinate().getLevel() != from.location.getCoordinate().getLevel()) {
			player.message("This passage is closed.");
			return;
		}
		walkTo(player, from.approach, () -> {
			if (!player.isLoggedIn() || player.isRemoved() || player.isBusy() || player.inCombat()
				|| player.getDuel().isDueling() || player.getSkills().getLevel(Skill.HITS.id()) <= 0) return;
			if (!from.matches(object) || regions.findNativeLayeredScenery(from.location) != object
				|| !to.matches(regions.findNativeLayeredScenery(to.location))) {
				player.message("This passage is closed.");
				return;
			}
			try {
				// Both sides must be usable so a player can always turn around.
				ConfiguredAgilityShortcutHandler.requireLanding(player, owner, from.approach, true);
				ConfiguredAgilityShortcutHandler.requireLanding(player, owner, to.approach, true);
			} catch (IllegalStateException blocked) {
				player.message("The passage is blocked.");
				return;
			}
			player.teleportLayered(to.approach, false);
		});
	}

	private static void approachSled(Player player, GameObject sled) {
		RegionManager regions = player.getWorld().getRegionManager();
		NativeLayeredGameObjectIdentity identity = sled.getLoc().getNativeLayeredGameObjectIdentity();
		if (identity == null || !"scenery".equals(identity.getKind()) || !SLED.equals(identity.getLocation())
			|| sled.getDirection() != 2) {
			player.message("There is no sled route here.");
			return;
		}
		NativeLayeredWorldPackage owner = regions.findNativeLayeredWorldPackage(identity.getPackageId()).orElse(null);
		if (owner == null || regions.findNativeLayeredWorldPackage(player.getWorldLocation()).orElse(null) != owner
			|| player.getWorldLocation().getCoordinate().getLevel() != BOARDING.getCoordinate().getLevel()) return;

		walkTo(player, BOARDING, () -> {
			if (!player.isLoggedIn() || player.isRemoved() || player.isBusy() || player.inCombat()
				|| player.getDuel().isDueling() || player.getSkills().getLevel(Skill.HITS.id()) <= 0
				|| sled.isRemoved() || regions.findNativeLayeredGameObject(sled) != sled) return;

			// The jump is the only exit. Check the whole route before leaving the summit.
			GameObject ledge = regions.findNativeLayeredScenery(ICE_LEDGE.location);
			if (ledge == null || ledge.isRemoved() || ledge.getID() != SceneryId.ICE_LEDGE.id() || ledge.getDirection() != 0) {
				player.message("The ice ledge is unavailable right now.");
				return;
			}
			try {
				ConfiguredAgilityShortcutHandler.requireLanding(player, owner, DISEMBARK, true);
				ConfiguredAgilityShortcutHandler.requireLanding(player, owner, ICE_LEDGE.approach, true);
				ConfiguredAgilityShortcutHandler.requireLanding(player, owner, ICE_LEDGE.shortcut.getSuccessDestination(), true);
			} catch (IllegalStateException unsafe) {
				player.message("There is no safe route down right now.");
				return;
			}
			player.teleportLayered(DISEMBARK, false);
			player.message("You ride the toboggan down to the ice ledge.");
		});
	}

	private static void walkTo(Player player, WorldLocation destination, Runnable onArrival) {
		player.resetPath();
		Point approach = Point.location(destination.getCoordinate().getX(), destination.getCoordinate().getY());
		player.setWalkToAction(new WalkToAction(player, approach) {
			@Override
			protected boolean shouldExecuteInternal() {
				return destination.equals(player.getWorldLocation());
			}
			@Override
			protected void executeInternal() {
				player.resetPath();
				if (!player.isRanging() && shouldExecuteInternal()) onArrival.run();
			}
		});
		if (!destination.equals(player.getWorldLocation())) {
			player.walkToEntityAStar(approach.getX(), approach.getY());
		}
	}

	private static Obstacle climb(int x, int y, int approachX, int approachY, int landingX, int landingY) {
		WorldLocation landing = tile(landingX, landingY);
		return new Obstacle(tile(x, y), tile(approachX, approachY),
			new AgilityShortcut(AgilityShortcut.Template.CLIMB, REQUIRED_LEVEL, 100, 100, REQUIRED_LEVEL, landing, landing));
	}

	private static WorldLocation tile(int x, int y) {
		return WorldLocation.global(new WorldCoordinate(x, y, 0));
	}
}
