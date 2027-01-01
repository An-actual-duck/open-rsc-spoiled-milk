package com.openrsc.server.model.entity.npc;

import com.openrsc.server.content.npccombat.ShutenDoji;
import static com.openrsc.server.plugins.Functions.*;

import com.openrsc.server.Server;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.npccombat.FrostSpecter;
import com.openrsc.server.content.npccombat.MysticSpells;
import com.openrsc.server.content.npccombat.MysticBlueDragon;
import com.openrsc.server.content.Devotion;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.event.rsc.impl.combat.AggroEvent;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.PrayerCatalog;
import com.openrsc.server.model.entity.player.Prayers;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.MessageType;
import java.util.Optional;

public class NpcBehavior {
	private static final int ROAM_BASE_TICKS = 4;
	private static final int ROAM_JITTER_TICKS = 2;

	private volatile long nextRoamMovementAt;
	private long lastTackleAttempt;
	private static final int[] TACKLING_XP = {7, 10, 15, 20};
	private final long gameTickMillis;

	protected Npc npc;

	protected Mob target;
	private State state = State.ROAM;
	private int aggroRadius;

	private boolean draynorManorSkeleton;
	private boolean blackKnightsFortress;
	private boolean plaguedSheep;
	private boolean gnomeBaller;
	private int tickFactor;
	private long nextProjectileTick;
	private com.openrsc.server.model.combat.CombatParticipantSnapshot projectileCooldownLifetime;

	NpcBehavior(final Npc npc) {
		this.npc = npc;
		this.gameTickMillis = npc.getConfig().GAME_TICK;
		this.tickFactor = (int)Math.ceil(640.0 / npc.getConfig().GAME_TICK);
		this.nextRoamMovementAt = currentTimeMillis()
			+ (long)randomInclusive(0,
				(ROAM_BASE_TICKS + ROAM_JITTER_TICKS) * tickFactor) * gameTickMillis;
		this.blackKnightsFortress = npc.getLoc().startX() > 274 && npc.getLoc().startX() < 283
			&& npc.getLoc().startY() > 432 && npc.getLoc().startY() < 441;
		this.draynorManorSkeleton = npc.getID() == NpcId.SKELETON_LVL21.id()
			&& npc.getLoc().startX() >= 208 && npc.getLoc().startX() <= 211
			&& npc.getLoc().startY() >= 545 && npc.getLoc().startY() <= 546;
		this.plaguedSheep = npc.getID() == NpcId.FIRST_PLAGUE_SHEEP.id()
			|| npc.getID() == NpcId.SECOND_PLAGUE_SHEEP.id()
			|| npc.getID() == NpcId.THIRD_PLAGUE_SHEEP.id()
			|| npc.getID() == NpcId.FOURTH_PLAGUE_SHEEP.id();
		this.gnomeBaller = npc.getDef().getName().equalsIgnoreCase("gnome baller")
			&& !(npc.getID() == NpcId.GNOME_BALLER_TEAMNORTH.id() || npc.getID() == NpcId.GNOME_BALLER_TEAMSOUTH.id());

		switch (NpcId.getById(npc.getID())) {
			case BANDIT_AGGRESSIVE:
				aggroRadius = 2;
				break;
			case BLACK_KNIGHT:
				aggroRadius = 10;
				break;
			case UNDEADONE:
				aggroRadius = 3;
				break;
			default:
				aggroRadius = npc.getWorld().getServer().getConfig().AGGRO_RANGE;
		}
	}

	public void tick() {
		tick(npc.getWorld().getPlayers().size() > 0);
	}

	public void tick(final boolean hasPlayers) {
		if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.recovering(npc)) return;
		if (com.openrsc.server.content.monsterslayer.DarkBeastCombat.tryAttack(npc, target)) return;
		final long now = currentTimeMillis();
		final Server server = npc.getWorld().getServer();
		if (!server.isFoundationBenchmarkDeepNpcProfilingEnabled()) {
			if (state == State.ROAM) {
				handleRoam(now, hasPlayers);
			} else if (state == State.AGGRO) {
				handleAggro(now);
			} else if (state == State.COMBAT) {
				handleCombat(now);
			} else if (state == State.TACKLE) {
				handleTackle(now);
			} else if (state == State.RETREAT || state == State.TACKLE_RETREAT) {
				//NPCs only stop "retreating" after ~10 seconds authentically, even if their path is finished.
				//We can also cast and range at retreating enemies without them responding, so we need to clear that so they respond appropriately.
				if (npc.finishedPath() && checkCombatTimer(now, npc.getCombatTimer(), 15 * tickFactor)) {
					npc.setLastCombatState(CombatState.WAITING);
					setRoaming();
				}
			}
			return;
		}

		if (state == State.ROAM) {
			server.incrementLastNpcBehaviorRoamDuration(server.bench(() -> handleRoamProfiled(now, hasPlayers, server)));
		} else if (state == State.AGGRO) {
			server.incrementLastNpcBehaviorAggroDuration(server.bench(() -> handleAggro(now)));
		} else if (state == State.COMBAT) {
			server.incrementLastNpcBehaviorCombatDuration(server.bench(() -> handleCombat(now)));
		} else if (state == State.TACKLE) {
			server.incrementLastNpcBehaviorTackleDuration(server.bench(() -> handleTackle(now)));
		} else if (state == State.RETREAT || state == State.TACKLE_RETREAT) {
			//NPCs only stop "retreating" after ~10 seconds authentically, even if their path is finished.
			//We can also cast and range at retreating enemies without them responding, so we need to clear that so they respond appropriately.
			server.incrementLastNpcBehaviorRetreatDuration(server.bench(() -> {
				if (npc.finishedPath() && checkCombatTimer(now, npc.getCombatTimer(), 15 * tickFactor)) {
					npc.setLastCombatState(CombatState.WAITING);
					setRoaming();
				}
			}));
		}
	}

	private void handleRoam(final long now, final boolean hasPlayers) {
		if (handleRoamEligibility()) {
			return;
		}

		if (handleRoamAggroScan(now, hasPlayers)) {
			return;
		}

		if (handleRoamTackleScan(now, hasPlayers)) {
			return;
		}

		handleRoamRandomWalk(now, hasPlayers);
	}

	private void handleRoamProfiled(final long now, final boolean hasPlayers, final Server server) {
		final boolean[] handled = new boolean[1];
		server.incrementLastNpcRoamEligibilityDuration(server.bench(() -> handled[0] = handleRoamEligibility()));
		if (handled[0]) {
			return;
		}

		server.incrementLastNpcRoamAggroScanDuration(server.bench(() -> handled[0] = handleRoamAggroScan(now, hasPlayers)));
		if (handled[0]) {
			return;
		}

		server.incrementLastNpcRoamTackleScanDuration(server.bench(() -> handled[0] = handleRoamTackleScan(now, hasPlayers)));
		if (handled[0]) {
			return;
		}

		server.incrementLastNpcRoamRandomWalkDuration(server.bench(() -> handleRoamRandomWalk(now, hasPlayers)));
	}

	private boolean handleRoamEligibility() {
		// Plagued sheep shouldn't roam
		if (plaguedSheep) {
			return true;
		}

		// NPC is in combat or busy, do not set them to ROAM.
		if (npc.inCombat()) {
			state = State.COMBAT;
			target = npc.getOpponent();
			return true;
		} else if (npc.isBusy() || npc.isRespawning()) {
			return true;
		}

		return false;
	}

	private boolean handleRoamAggroScan(final long now, final boolean hasPlayers) {
		if (Summoning.isSummon(npc)) {
			return false;
		}
		if (!hasPlayers) {
			return false;
		}

		// Check if NPC will aggro
		if (checkCombatTimer(now, npc.getCombatTimer(), 5 * tickFactor)) {
			Player preferredThreatTarget = npc.getPreferredThreatTarget();
			if (preferredThreatTarget != null && canAggro(preferredThreatTarget, now)) {
				setChasing(preferredThreatTarget);
				handleAggro(now);
				new AggroEvent(npc.getWorld(), npc, preferredThreatTarget);
				return true;
			}

			final boolean naturalAggro = (npc.getDef().isAggressive() && !draynorManorSkeleton)
				|| npc.getLocation().inWilderness()
				|| blackKnightsFortress;
			final boolean devotionAggro = !naturalAggro && isGodFollower();
			if (naturalAggro || devotionAggro) {

				// We loop through all players in view.
				for (Player player : npc.getViewArea().getPlayersInView()) {

					if (!player.withinRange(npc, aggroRadius)) continue;

					final boolean devotionAggroTriggered = devotionAggro && shouldDevotionAggroPlayer(player);
					if (devotionAggro && !devotionAggroTriggered) {
						continue;
					}
					// Player is a new target AND can't aggro.
					if (!canAggro(player, now, devotionAggroTriggered)) {
						continue;
					}

					// Remove the opponent if the player has not been engaged in > 10 seconds
					if (npc.getLastOpponent() != null && npc.getLastOpponent().equals(player) && checkCombatTimer(now, npc.getLastOpponent().getCombatTimer(), 15 * tickFactor)) {
						npc.setLastOpponent(null);
						setRoaming();
					}

					// AggroEvent, as NPC should target this player.
					else {
						setChasing(player);
						handleAggro(now);
						new AggroEvent(npc.getWorld(), npc, player);
					}

					// We've found a target, or stopped our aggro,
					// so stop looping and take a tick break.
					return true;
				}
			}
		}

		return false;
	}

	private boolean shouldDevotionAggroPlayer(final Player player) {
		final PrayerCatalog.GodLine followerGod = getGodFollowerLine();
		if (followerGod == null) {
			return true;
		}
		final int devotionLevel = Devotion.getDevotionLevel(player, followerGod);
		if (devotionLevel >= 0) {
			return false;
		}
		final int hostilityChance = Math.min(1000, Math.abs(devotionLevel));
		return npc.getWorld().getServer().getCombatRandom().nextInt(1000) < hostilityChance;
	}

	private boolean isGodFollower() {
		return getGodFollowerLine() != null;
	}

	private PrayerCatalog.GodLine getGodFollowerLine() {
		if (npc == null || npc.getDef() == null || npc.getDef().getName() == null) {
			return null;
		}
		final String name = npc.getDef().getName().toLowerCase();
		if ("monk".equals(name)
			|| name.contains("saradomin")
			|| name.contains("white knight")
			|| name.contains("priest")) {
			return PrayerCatalog.GodLine.SARADOMIN;
		}
		if (name.contains("zamorak") || name.contains("black knight")) {
			return PrayerCatalog.GodLine.ZAMORAK;
		}
		if (name.contains("druid") || name.contains("grey knight")) {
			return PrayerCatalog.GodLine.GUTHIX;
		}
		return null;
	}

	private boolean handleRoamTackleScan(final long now, final boolean hasPlayers) {
		// Check for tackle
		if (now - lastTackleAttempt > gameTickMillis * 5 &&
			checkCombatTimer(now, npc.getCombatTimer(), 5)
			&& hasPlayers
			&& gnomeBaller) {
			for (Player player : npc.getViewArea().getPlayersInView()) {
				int range = 1;
        if (!player.withinRange(npc, range)
            || !player.getCarriedItems().hasCatalogID(ItemId.GNOME_BALL.id(), Optional.of(false))
            || !inArray(player.getAttribute("gnomeball_npc", -1), -1, 0))
          continue; // Not in range, does not have a gnome ball or a gnome baller already has ball.

				//set tackle
				state = State.TACKLE;
				target = player;
				return true;
			}
		}

		return false;
	}

	private void handleRoamRandomWalk(final long now, final boolean hasPlayers) {
		if (Summoning.isSummon(npc)) {
			return;
		}
		if (!hasPlayers) {
			return;
		}
		if (!npc.getWorld().getRegionManager().hasLocalPlayers(npc)) {
			return;
		}

		// If NPC has not moved and is out of combat
		// and is finished its previous path.
		if (now >= nextRoamMovementAt && checkCombatTimer(now, npc.getCombatTimer(), 5 * tickFactor) && npc.finishedPath()) {
			scheduleNextRoamMovement(now);
			int rand = DataConversions.random(0, 1);

			// NPC is not busy, and we rolled to move (50% chance)
			if (!npc.isBusy() && rand == 1 && !npc.isRemoved() && !npc.isRespawning()) {
				Point point = npc.walkablePoint(Point.location(npc.getLoc().minX(), npc.getLoc().minY()),
					Point.location(npc.getLoc().maxX(), npc.getLoc().maxY()));
				npc.walk(point.getX(), point.getY());
			}

			// Clear previous combatant player reference if it still exists
			if (npc.getLastOpponent() != null) {
				npc.setLastOpponent(null);
			}

			// Clear previous player interaction if it still exists
			if (npc.getInteractingPlayer() != null) {
				npc.setInteractingPlayer(null);
			}
		}
	}

	private void scheduleNextRoamMovement(final long now) {
		int delayTicks = (ROAM_BASE_TICKS + DataConversions.random(0, ROAM_JITTER_TICKS)) * tickFactor;
		nextRoamMovementAt = now + (long)delayTicks * gameTickMillis;
	}

	/**
	 * Controls only the next cadence decision for the explicitly enabled NPC
	 * roaming benchmark. Production callers must never alter the private roam
	 * timer directly.
	 */
	public void prepareBenchmarkRoamCadence(final boolean due) {
		if (!npc.getWorld().getServer().isNpcRoamingBenchmarkEnabled()) {
			throw new IllegalStateException(
				"NPC roam cadence control requires benchmark mode");
		}
		nextRoamMovementAt = due ? Long.MIN_VALUE : Long.MAX_VALUE;
	}

	private void handleAggro(final long now) {
		// There should not be hostility or aggro. Let's resume roaming.
		if (target == null || target.isRemoved() || npc.isRespawning() || npc.isRemoved()) {
			setRoaming();
			return;
		}
		if (!npc.sharesSpatialDomain(target)) {
			setRoaming();
			return;
		}

		if (!Summoning.canSummonAttack(npc, target)) {
			disengageFrom((Player) target);
			return;
		}

		Summoning.scareAwayForBoss(npc, target);
		if (target.isPlayer() && Summoning.hasImpProtection((Player) target)) {
			npc.setLastOpponent(null);
			npc.clearHostility();
			setRoaming();
			return;
		}

		if (targetRecentlyRetreated(target, now)) {
			npc.setLastOpponent(target);
			setRoaming();
			return;
		}

		// Target is not in range.
		if (target.getX() < (npc.getLoc().minX() - 4) || target.getX() > (npc.getLoc().maxX() + 4)
			|| target.getY() < (npc.getLoc().minY() - 4) || target.getY() > (npc.getLoc().maxY() + 4)) {

			// Send the NPC back to its original spawn point.
			if (npc.getConfig().WANT_IMPROVED_PATHFINDING) {
				Point origin = new Point(npc.getLoc().startX(), npc.getLoc().startY());
				npc.walkToEntityAStar(origin.getX(), origin.getY());
				npc.getSkills().normalize();
				npc.cure();
			}
			setRoaming();
			return;
		}

		// Reset the target if the wrong one is focused
		if (npc.isHostile() && npc.getHostileTarget() != target) {
			npc.setLastOpponent(null);
			setFighting(npc.getHostileTarget());
			return;
		}

		if (tryProjectileAttack(now)) {
			return;
		}

		if (FrostSpecter.outerReach(npc, target)) {
			setFighting(target);
			return;
		}

		// If target is not waiting for "run away" timer, send them chasing
		int numTicks = target.getCombatState() == CombatState.RUNNING ? 5 * tickFactor : (int)Math.ceil(640.0 / target.getConfig().GAME_TICK);
		if (checkCombatTimer(now, target.getCombatTimer(), numTicks)) {
			if (npc.getWorld().getServer().getConfig().WANT_IMPROVED_PATHFINDING)
				npc.walkToEntityAStar(target.getX(), target.getY());
			else
				npc.walkToEntity(target.getX(), target.getY());

			// Fight the target when in range (1 tile ahead, like players, while chasing).
			// TODO: Further investigation on whether NPCs would ignore diagonal blocks like players. For now, we let them ignore them for consistency.
			Point checkedPoint = npc.getWalkingQueue().getNextMovement();
			if (checkedPoint.withinRange(target.getLocation(), 1)
				&& canEngageTargetFrom(checkedPoint)) {
				if (target.isPlayer() && target.isHostile() && target.getHostileTarget() != npc) {
					npc.startCombat(target);
				} else {
					setFighting(target);
				}
			}
		}
	}

	private boolean canEngageTargetFrom(final Point checkedPoint) {
		if (!npc.sharesSpatialDomain(target)) {
			return false;
		}
		if (!npc.getConfig().WANT_LAYERED_SPATIAL_RUNTIME_AUTHORITY) {
			return PathValidation.checkAdjacentDistance(
				npc.getWorld(), checkedPoint.getX(), checkedPoint.getY(),
				target.getX(), target.getY(), true, false);
		}
		try {
			WorldLocation checkedLocation = npc.getWorld().getRegionManager()
				.fromRuntimeCompatibilityPoint(
					checkedPoint, npc.getWorldLocation(), false);
			return PathValidation.checkAdjacentDistance(
				npc.getWorld(), checkedLocation, target.getWorldLocation(),
				true, false);
		} catch (IllegalArgumentException | IllegalStateException
			invalidSpatialState) {
			return false;
		}
	}

	private void handleCombat(final long now) {
		if (target != null && target.isPlayer() && !Summoning.canSummonAttack(npc, target)) {
			disengageFrom((Player) target);
			return;
		}

		// No target, return to roaming.
		if (target == null || npc.isRespawning() || npc.isRemoved() || target.isRemoved()) {
			setRoaming();
		}

		/* Now handled in CombatEvent to let enemies retreat on their turn authentically.
		// Current NPC is in combat
		else if (npc.inCombat()) {
			target = npc.getOpponent();

			// Retreat if NPC hits remaining and > round 3
			if (shouldRetreat(npc) && npc.getSkills().getLevel(Skill.HITS.id()) > 0
				&& npc.getOpponent().getHitsMade() >= 3) {
				retreat();
			}


		}

		*/

		else if (npc.inCombat()) {
			target = npc.getOpponent();
			tryProjectileAttack(now);
		}

		// This case happens when the npc had a target that has
		// ran away. It will only change its state after 5 ticks.
		else if (!npc.inCombat() && checkCombatTimer(now, npc.getCombatTimer(), 5 * tickFactor)) {
			npc.setExecutedAggroScript(false);
			Player preferredThreatTarget = npc.getPreferredThreatTarget();
			if (preferredThreatTarget != null && canAggro(preferredThreatTarget, now)) {
				setChasing(preferredThreatTarget);
				return;
			}

			// If there is a valid target and NPC is aggressive, set AGGRO and target.
			if (canAggro(target, now) && target == npc.getLastOpponent()) {
				if (target.isPlayer()) {
					setChasing((Player)target);
				}
				else {
					setChasing((Npc)target);
				}

			// Otherwise, set roaming if NPC is not already following something
			} else {
				if (!npc.isFollowing())	setRoaming();
			}
		}
	}

	/** The melee event also uses this gate when its target moves out of reach. */
	public boolean tryBansheeProjectileAttack(final Mob opponent) {
		if (!com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(npc)) return false;
		target = opponent;
		return tryProjectileAttack(currentTimeMillis());
	}

	public boolean tryNagaProjectileAttack(final Mob opponent) {
		if (!com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(npc)) return false;
		target = opponent;
		return tryProjectileAttack(currentTimeMillis());
	}

	public boolean tryCanonicalProjectileAttack(final Mob opponent) {
        if(!com.openrsc.server.content.npccombat.CanonicalNpcCombat.generic(npc))return false;
        target=opponent;return tryProjectileAttack(currentTimeMillis());
    }

    private boolean holdProjectilePosition() {
        // face() uses walking/idle sprites (0..7). Do not erase a melee swing
        // just because the mixed-style projectile controller is on cooldown.
        final com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent melee = npc.getPvmMeleeEvent();
        final com.openrsc.server.content.npccombat.NpcCombatDefinition definition =
            com.openrsc.server.content.npccombat.CanonicalNpcCombat.definition(npc);
        final boolean preserveMelee = npc.inCombat() && definition != null
            && definition.uses(com.openrsc.server.model.combat.CombatStyle.MELEE)
            && melee != null && melee.isRunning() && melee.getTarget() == target;
        npc.resetPath();
        if (preserveMelee) npc.faceCombat(target);
        else npc.face(target);
        return true;
    }

	private boolean tryProjectileAttack(final long now) {
		if (com.openrsc.server.content.monsterslayer.BloodveldCombat.tryPull(npc, target)) return true;
		final NpcCombatProfile profile = NpcCombatProfile.resolve(npc);
		if (profile.isMeleeOnly() || target == null || target.isRemoved()) {
			return false;
		}

        final com.openrsc.server.content.npccombat.NpcCombatDefinition definition=
            com.openrsc.server.content.npccombat.CanonicalNpcCombat.definition(npc);
        final boolean canonical=definition!=null&&definition.genericDispatch;
        final int distance=Math.max(Math.abs(npc.getX()-target.getX()),Math.abs(npc.getY()-target.getY()));
        if(!canonical&&!profile.prefersProjectileAtDistance(distance))return false;
        final boolean clearShot=npc.withinRange(target,profile.getProjectileRange())
            &&PathValidation.checkEnemyCombatProjectilePath(npc.getWorld(),npc.getWorldLocation(),target.getWorldLocation());
        if(!clearShot)return false;
        boolean frostBreath = false;
        if(canonical){
            if(!com.openrsc.server.content.npccombat.CanonicalNpcCombat.ready(npc)
                ||!com.openrsc.server.content.Slow.ready(npc,com.openrsc.server.content.Slow.Cadence.RANGED))return holdProjectilePosition();
            final boolean same=npc.getX()==target.getX()&&npc.getY()==target.getY();
            final boolean adjacent=!same&&npc.withinRange(target,1)
                &&PathValidation.checkAdjacentDistance(npc,target,true,false);
            boolean closeAttack = MysticBlueDragon.matches(npc) ? MysticBlueDragon.canBreathe(npc, target)
                : adjacent || FrostSpecter.outerReach(npc, target);
            // Do not hold still waiting for a ranged shot when the crescent has no valid heading.
            if (ShutenDoji.matches(npc) && !closeAttack) return false;
            com.openrsc.server.model.combat.CombatStyle selected =
                com.openrsc.server.content.npccombat.CanonicalNpcCombat.select(npc, target, closeAttack, true);
            if (selected == com.openrsc.server.model.combat.CombatStyle.MELEE) {
                if (!MysticBlueDragon.matches(npc)) return false;
                frostBreath = true;
            }
            if(selected==null)return holdProjectilePosition();
        }
		final boolean banshee = com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(npc);
		final boolean naga = com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(npc);
		final boolean slowCooldown = projectileCooldownLifetime != null && projectileCooldownLifetime.matches(npc)
			&& npc.getWorld().getServer().getCurrentTick() < nextProjectileTick;
		if (naga ? !com.openrsc.server.content.monsterslayer.NagaCombat.attackReady(npc)
			: banshee ? !com.openrsc.server.content.monsterslayer.BansheeCombat.attackReady(npc)
			: !canonical && (slowCooldown || !checkCombatTimer(now, npc.getCombatTimer(), 3 * tickFactor))) {
			// A clear ranged shot on cooldown is not a reason to approach melee.
			if (canonical || banshee || com.openrsc.server.content.monsterslayer.GiantFrogCombat.isFrog(npc)) {
				npc.resetPath();
				npc.face(target);
				return true;
			}
			return false;
		}

    if (profile.usesRangedProjectiles()
        && target.isPlayer()
        && !((Player) target).getConfig().WANT_MYWORLD
        && ((Player) target).getPrayers().isPrayerActivated(Prayers.PROTECT_FROM_MISSILES)) {
      ((Player) target).message(npc + " is trying to shoot you!");
      return true;
    }
		npc.resetPath();
		npc.face(target);
		if (com.openrsc.server.content.monsterslayer.SlayerLeatherEffects.delayAttack(npc, com.openrsc.server.content.Slow.Cadence.RANGED)) return true;
		npc.setCombatTimer();
        com.openrsc.server.content.Slow.Interval interval = com.openrsc.server.content.Slow.plan(npc,3 * tickFactor);
        if(!banshee && !naga) com.openrsc.server.content.Slow.capture(npc, com.openrsc.server.content.Slow.Cadence.RANGED, interval.tier);
		projectileCooldownLifetime = interval.tier == 0 ? null
			: com.openrsc.server.model.combat.CombatParticipantSnapshot.capture(npc);
		nextProjectileTick = npc.getWorld().getServer().getCurrentTick()
			+ interval.ticks;
		if (banshee) com.openrsc.server.content.monsterslayer.BansheeCombat.recordAttack(npc, 3);
		if (naga) com.openrsc.server.content.monsterslayer.NagaCombat.recordAttack(npc,
			com.openrsc.server.content.monsterslayer.NagaCombat.THROW_TICKS);

    final com.openrsc.server.model.combat.AttackCommitment attack =
        ShutenDoji.matches(npc)
            ? com.openrsc.server.model.combat.AttackState.commitShutenPose(npc, target, true)
            : com.openrsc.server.model.combat.AttackState.commitAttack(npc, target);
        com.openrsc.server.content.npccombat.CanonicalNpcCombat.committed(npc,interval.ticks);
		if (profile.usesRangedProjectiles()) {

      com.openrsc.server.model.combat.AttackRoll roll =
          attack.isSuppressed()
              ? com.openrsc.server.model.combat.AttackRoll.normal(0)
              : CombatFormula.rollRangedDamage(
                  npc, ItemId.LONGBOW.id(), ItemId.BRONZE_ARROWS.id(), target, false);
      int damage = roll.getDamage();
			npc.setKillType(KillType.RANGED);
      npc.getWorld()
          .getServer()
          .getGameEventHandler()
          .add(
              new ProjectileEvent(
                  npc.getWorld(),
                  npc,
                  target,
                  ProjectileLaunchSpecification.builder(
                          ProjectileLaunchSpecification.Producer.NPC_RANGED, damage, 2)
                      .chase(true)
                      .presentation(profile.getRangedProjectileVisual(), 0, true)
                      .attackCommitment(attack)
                      .attackRoll(roll)
                      .build()));
			return true;
		}

		if (profile.usesMagicProjectiles()) {
			if (ShutenDoji.matches(npc)) {
				npc.setKillType(KillType.MAGIC);
				ShutenDoji.cast(npc, target, profile.getMagicSpellPower(), attack);
				return true;
			}
			if (MysticBlueDragon.matches(npc)) {
				npc.setKillType(frostBreath ? KillType.COMBAT : KillType.MAGIC);
				MysticBlueDragon.attack(npc, target, frostBreath, profile.getMagicSpellPower(), attack);
				return true;
			}
			if (FrostSpecter.isSpecter(npc)) {
				npc.setKillType(KillType.MAGIC);
				FrostSpecter.cast(npc, target, profile.getMagicSpellPower(), attack);
				return true;
			}
			final NpcMagicAttack magicAttack = profile.selectMagicAttack();
			final ProjectileLaunchSpecification spell = MysticSpells.launch(npc, target, magicAttack.getElement(), attack);
			if (spell != null) {
				npc.setKillType(KillType.MAGIC);
				npc.getWorld().getServer().getGameEventHandler().add(
					new ProjectileEvent(npc.getWorld(), npc, target, spell));
				return true;
			}
      com.openrsc.server.model.combat.AttackRoll roll =
          attack.isSuppressed()
              ? com.openrsc.server.model.combat.AttackRoll.normal(0)
              : CombatFormula.rollMagicDamage(npc, target, profile.getMagicSpellPower());
      int damage = roll.getDamage();
			int impactEffectType = magicAttack.getImpactEffect();
			int startleProcChancePercent = magicAttack.getStartleProcChancePercent();
			int acidPoisonPower = magicAttack.getAcidPoisonPower();
			int fireDefenseDebuffPercent = magicAttack.getFireDefenseDebuffPercent();
			int splinterProcChancePercent = magicAttack.getSplinterProcChancePercent();
			npc.setKillType(KillType.MAGIC);
      npc.getWorld()
          .getServer()
          .getGameEventHandler()
          .add(
              new ProjectileEvent(
                  npc.getWorld(),
                  npc,
                  target,
                  ProjectileLaunchSpecification.builder(
                          ProjectileLaunchSpecification.Producer.NPC_MAGIC, damage, 1)
                      .chase(true)
                      .elementalDebuffs(0, 0, 0, fireDefenseDebuffPercent)
                      .presentation(magicAttack.getProjectileVisual(), impactEffectType, true)
                      .magicElement(magicAttack.getElement())
                      .npcMagicGodLine(magicAttack.getGodLine())
                      .dualElementProcs(
                          startleProcChancePercent, acidPoisonPower, 0, splinterProcChancePercent)
                      .attackCommitment(attack)
                      .attackRoll(roll)
                      .build()));
			return true;
		}

		return false;
	}

	private void handleTackle(final long now) {
		// There should not be tackle. Let's resume roaming.
		if (target == null || npc.isRespawning() || npc.isRemoved() || target.isRemoved() || target.inCombat() || target.isBusy()) {
			setRoaming();
		}
		// Target is not in range.
		else if (target.getX() < (npc.getLoc().minX() - 4) || target.getX() > (npc.getLoc().maxX() + 4)
			|| target.getY() < (npc.getLoc().minY() - 4) || target.getY() > (npc.getLoc().maxY() + 4)) {
			setRoaming();
		}
		if (target.isPlayer()) {
			attemptTackle(npc, (Player) target, now);
			tackle_retreat();
		}
	}

	private synchronized void attemptTackle(final Npc n, final Player player, final long now) {
		int otherNpcId = player.getAttribute("gnomeball_npc", -1);
    if ((!inArray(otherNpcId, -1, 0) && npc.getID() != otherNpcId)
        || player.getAttribute("throwing_ball_game", false)) {
			return;
		}
		//TODO: FIXME: solve the thinkbubble requiring context
		//thinkbubble(new Item(ItemId.GNOME_BALL.id()));
		player.message("the gnome trys to tackle you");
		if (DataConversions.random(0, 1) == 0) {
      // successful avoiding tackles gives agility xp
      player.playerServerMessage(MessageType.QUEST, "You manage to push him away");
			npcYell(player, npc, "grrrrr");
			player.incExp(Skill.AGILITY.id(), TACKLING_XP[DataConversions.random(0, 3)], true);
		} else {
      if (!inArray(player.getAttribute("gnomeball_npc", -1), -1, 0)
          || player.getAttribute("throwing_ball_game", false)) {
				// some other gnome beat here or player is shooting at goal
				return;
			}
			player.setAttribute("gnomeball_npc", npc.getID());
			player.getCarriedItems().remove(new Item(ItemId.GNOME_BALL.id()));
			player.playerServerMessage(MessageType.QUEST, "he takes the ball...");
      player.playerServerMessage(MessageType.QUEST, "and pushes you to the floor");
			player.damage((int) (Math.ceil(player.getSkills().getLevel(Skill.HITS.id()) * 0.05)));
			say(player, "ouch");
			npcYell(player, npc, "yeah");
		}
		lastTackleAttempt = now;
	}

	public void retreat() {
		retreat(-1);
	}

	public void retreat(int time) {
		state = State.RETREAT;
		Mob opponent = npc.getOpponent();
		if (opponent == null) return;

		opponent.setLastOpponent(npc);
		npc.setLastOpponent(opponent);
		npc.setCombatTimer();
		if (opponent.isPlayer()) {
			Player victimPlayer = ((Player) opponent);
			// Don't resetAll() - this forces player back into combat state
			// Just clear hostility so player can move freely
			victimPlayer.clearHostility();
			victimPlayer.message("Your opponent is retreating!");
			ActionSender.sendSound(victimPlayer, "retreat");
		}
		npc.setLastCombatState(CombatState.RUNNING);
		opponent.setLastCombatState(CombatState.WAITING);
		npc.setRanAwayTimer();

		// Clear NPC hostility when opponent retreats
		npc.clearHostility();

		npc.resetCombatEvent();

		walk_retreat(time);
	}

	private void walk_retreat(int time) {
		Point walkTo;
		if (time == -1) {
			walkTo = Point.location(randomInclusive(npc.getLoc().minX(), npc.getLoc().maxX()),
				randomInclusive(npc.getLoc().minY(), npc.getLoc().maxY()));
		} else {
			final int newX = npc.getX() + (randomInclusive(-1, 1) * time);
			final int newY = npc.getY() + (randomInclusive(-1, 1) * time);
			walkTo = Point.location(newX, newY);
		}
		npc.walk(walkTo.getX(), walkTo.getY());
	}

	private void tackle_retreat() {
		state = State.TACKLE_RETREAT;
		npc.setLastCombatState(CombatState.RUNNING);
		target.setLastCombatState(CombatState.WAITING);
		npc.resetCombatEvent();

		Point walkTo = Point.location(randomInclusive(npc.getLoc().minX(), npc.getLoc().maxX()),
			randomInclusive(npc.getLoc().minY(), npc.getLoc().maxY()));
		npc.walk(walkTo.getX(), walkTo.getY());
	}

	private boolean aggressiveCheck(Mob target) {
		boolean bothInWilderness = (target.getLocation().inWilderness() && npc.getLocation().inWilderness());
		boolean levelMeetsStandard = target.getCombatLevel() < ((npc.getNPCCombatLevel() * 2) + 1);
		return npc.getDef().isAggressive() && (levelMeetsStandard || bothInWilderness || npc.getConfig().NPC_AGGRO_DONT_CHECK_LEVEL);
	}

	// We return false if the player cannot be aggro'd.
	private boolean canAggro(final Mob target, final long now) {
		return canAggro(target, now, false);
	}

	private boolean canAggro(final Mob target, final long now, final boolean forceAggressive) {
		if (target == null
			|| !npc.sharesSpatialDomain(target)
			|| !Summoning.canSummonAttack(npc, target)) {
			return false;
		}

		boolean outOfBounds = !target.getLocation().inBounds(npc.getLoc().minX - 4, npc.getLoc().minY - 4,
			npc.getLoc().maxX + 4, npc.getLoc().maxY + 4);

		boolean targetInCombat = target.inCombat() && !target.isPlayer();

		boolean isPlayer = target instanceof Player;

		boolean lastLogin = isPlayer && checkCombatTimer(now, ((Player)target).getLastLogin(), 5);

		int numTicks = target.getCombatState() == CombatState.RUNNING ? 5 : (int)(Math.ceil(640.0 / target.getConfig().GAME_TICK) - 1);

		boolean targetCombatTimeoutExceeded = target.isPlayer() && npc.getConfig().WANT_MYWORLD
			|| checkCombatTimer(now, target.getCombatTimer(), numTicks);

		boolean isAggressive = forceAggressive || aggressiveCheck(target);

		boolean impervious = isPlayer
			&& (((Player) target).isInvulnerableTo(npc) || ((Player) target).isInvisibleTo(npc));
		boolean protectedByImp = isPlayer && Summoning.hasImpProtection((Player) target) && !npc.isBoss();

		return isAggressive
			&& !impervious
			&& !protectedByImp
			&& !outOfBounds
			&& !targetInCombat
			&& !targetRecentlyRetreated(target, now)
			&& lastLogin
			&& targetCombatTimeoutExceeded;
	}

	private boolean targetRecentlyRetreated(final Mob target, final long now) {
		int retreatTicks = 5 * tickFactor;
		return target.getCombatState() == CombatState.RUNNING
			&& !checkCombatTimer(now, target.getRanAwayTimer(), retreatTicks);
	}

	private boolean grandTreeGnome(final Npc npc) {
		String npcName = npc.getDef().getName();
    return npcName.equalsIgnoreCase("gnome child") || npcName.equalsIgnoreCase("gnome local");
	}

	public State getBehaviorState() {
		return state;
	}

	boolean isChasing() {
		return state == State.AGGRO;
	}

	public void setChasing(final Player player) {
		if (!Summoning.canSummonAttack(npc, player)) {
			disengageFrom(player);
			return;
		}
		Summoning.scareAwayForBoss(npc, player);
		state = State.AGGRO;
		target = player;
	}

	public void setChasing(final Npc npc) {
		state = State.AGGRO;
		target = npc;
	}

	Player getChasedPlayer() {
		if (target != null && target.isPlayer())
			return (Player) target;
		return null;
	}

	Npc getChasedNpc() {
		if (target != null && target.isNpc())
			return (Npc) target;
		return null;
	}

	// Returns true if appropriate tick count has passed.
	private boolean checkCombatTimer(final long now, final long timer, final int ticks) {
		return (now - timer) >= (gameTickMillis * ticks);
	}

	public Mob getChaseTarget() {
		return target;
	}

	public void disengageFrom(final Player player) {
		if (player == null) {
			return;
		}
		if (npc.getPvmMeleeEvent() != null
			&& npc.getPvmMeleeEvent().isRunning()
			&& npc.getPvmMeleeEvent().getTarget() == player) {
			npc.getPvmMeleeEvent().resetCombat(false);
		}
		if (npc.getOpponent() == player) {
			npc.setOpponent(null);
		}
		if (npc.getLastOpponent() == player) {
			npc.setLastOpponent(null);
		}
		if (npc.isHostileToward(player)) {
			npc.clearHostility();
		}
		if (target == player) {
			setRoaming();
		}
	}

	public void setRoaming() {
		npc.setExecutedAggroScript(false);
		target = null;
		state = State.ROAM;
	}

	private void setFighting(final Mob target) {
		npc.startCombat(target);
		state = State.COMBAT;
	}

	public boolean shouldRetreat(final Npc npc) {
		if (!npc.getConfig().NPC_DONT_RETREAT) {
			if (npc.getWorld().getServer().getConstants().getRetreats().npcData.containsKey(npc.getID())) {
				return npc.getSkills().getLevel(Skill.HITS.id()) <= npc.getWorld().getServer().getConstants().getRetreats().npcData.get(npc.getID());
			}
		}

		return false;
	}

	private long currentTimeMillis() {
		return npc.getWorld().getServer().getGameClock().currentTimeMillis();
	}

	private int randomInclusive(final int low, final int high) {
		return npc.getWorld().getServer().getCombatRandom().nextIntInclusive(low, high);
	}

	enum State {
		ROAM, AGGRO, COMBAT, RETREAT, TACKLE, TACKLE_RETREAT;
	}
}
