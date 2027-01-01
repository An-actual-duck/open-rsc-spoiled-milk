package com.openrsc.server.event.rsc.impl.combat;

import com.openrsc.server.content.npccombat.ShutenDoji;
import com.openrsc.server.content.ShutenFlail;
import com.openrsc.server.model.combat.AttackRoll;
import com.openrsc.server.constants.Constants;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.npccombat.FrostSpecter;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.CorrosiveAura;
import com.openrsc.server.content.DivineGrace;
import com.openrsc.server.content.DivineRetribution;
import com.openrsc.server.content.PoisonPower;
import com.openrsc.server.content.PoisonProcChance;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.TrueDefense;
import com.openrsc.server.content.cleric.runtime.ClericDirectCombatRuntime;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.event.rsc.impl.projectile.MagicCombatEvent;
import com.openrsc.server.model.Path;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.combat.AttackIntent;
import com.openrsc.server.model.combat.BabyDragonSmokeProc;
import com.openrsc.server.model.combat.BearMaulSecondHit;
import com.openrsc.server.model.combat.BlackDragonBreathFollowup;
import com.openrsc.server.model.combat.BlueDragonWaterProc;
import com.openrsc.server.model.combat.ChainLightningTraversalPolicy;
import com.openrsc.server.model.combat.ChaosChainLightningProc;
import com.openrsc.server.model.combat.CombatEngagement;
import com.openrsc.server.model.combat.CombatEngagementTerminalReason;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.combat.DamageResult;
import com.openrsc.server.model.combat.DeathRobeOverkillSplash;
import com.openrsc.server.model.combat.DemonPitchforkHellBlazeProc;
import com.openrsc.server.model.combat.DragonMeleeBreathFollowup;
import com.openrsc.server.model.combat.EarthDragonSlowProc;
import com.openrsc.server.content.monsterslayer.MysticDragonArmor;
import com.openrsc.server.model.combat.ElementalSwordProc;
import com.openrsc.server.model.combat.HellsInfernoNpcSplash;
import com.openrsc.server.model.combat.InfernalFireProc;
import com.openrsc.server.model.combat.KingBlackDragonBreathFollowup;
import com.openrsc.server.model.combat.KolodionFireClawProc;
import com.openrsc.server.model.combat.OgreStaggeringBlowProc;
import com.openrsc.server.model.combat.PlayerMeleeDamageBuff;
import com.openrsc.server.model.combat.RedDragonFireProc;
import com.openrsc.server.model.combat.SecondaryEffectPolicy;
import com.openrsc.server.model.container.Equipment.EquipmentSlot;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.player.Prayers;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.model.world.World;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.runtime.GameRandom;
import com.openrsc.server.util.rsc.CombatEffectUtil;
import com.openrsc.server.util.rsc.DataConversions;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class PvmMeleeEvent extends GameTickEvent {
	private static final Logger LOGGER = LogManager.getLogger();
	private static final SecondaryEffectPolicy AUXILIARY_MAGIC_DAMAGE_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_AUXILIARY_MAGIC;
	private static final SecondaryEffectPolicy AUXILIARY_TRUE_DAMAGE_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_AUXILIARY_TRUE;
	private static final SecondaryEffectPolicy FROSTBITE_REFLECTION_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_FROSTBITE_REFLECTION;
	private static final SecondaryEffectPolicy CLERIC_THORNS_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_CLERIC_THORNS;
	private static final SecondaryEffectPolicy JEWELRY_RECOIL_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_JEWELRY_RECOIL;
	private static final SecondaryEffectPolicy CHAIN_LIGHTNING_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_CHAIN_LIGHTNING;
	private static final SecondaryEffectPolicy DEATH_ROBE_OVERKILL_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_DEATH_ROBE_OVERKILL;
	private static final SecondaryEffectPolicy SCYTHE_CLEAVE_POLICY =
		SecondaryEffectPolicy.PVM_MELEE_SCYTHE_CLEAVE;
	private static final double KOLODION_DEMON_FIRE_CLAW_PROC_CHANCE = 0.10D;
	private static final int FIRE_CLAW_FIRE_DEFENSE_DEBUFF_PERCENT = 6;
	private static final int[] SCYTHE_IDS = {
		ItemId.TIN_SCYTHE.id(), ItemId.COPPER_SCYTHE.id(), ItemId.BRONZE_SCYTHE.id(),
		ItemId.IRON_SCYTHE.id(), ItemId.STEEL_SCYTHE.id(), ItemId.MITHRIL_SCYTHE.id(),
		ItemId.TITAN_STEEL_SCYTHE.id(), ItemId.ADAMANTITE_SCYTHE.id(),
		ItemId.ORICHALCUM_SCYTHE.id(), ItemId.RUNE_SCYTHE.id(),
		MyWorldItemId.EXALTED_RUNE_SCYTHE,
		ItemId.BLACK_SCYTHE.id(), ItemId.WHITE_SCYTHE.id(), ItemId.GREY_SCYTHE.id()
	};
	private final Mob attackerMob;
	private final Mob targetMob;

	public PvmMeleeEvent(final World world, final Mob attacker, final Mob target) {
		super(world, attacker, 1, "PvM Melee Event", DuplicationStrategy.ONE_PER_MOB);
		this.attackerMob = attacker;
		this.targetMob = target;
		attackerMob.resetRanAwayTimer();
		targetMob.resetRanAwayTimer();
		attacker.getWorld().getServer().getCombatScriptLoader().checkAndExecuteOnStartCombatScript(attacker, target);
		if (attacker.isNpc()) {
			((Npc) attacker).setExecutedAggroScript(false);
		} else if (target.isNpc()) {
			((Npc) target).setExecutedAggroScript(false);
		}
	}

	private boolean targetCanFreelyRetreat() {
		if (!targetMob.isPlayer()) {
			return false;
		}
		Player targetPlayer = (Player) targetMob;
        if(com.openrsc.server.model.combat.PlayerPvpCombat.applies(Summoning.killCredit(attackerMob),targetMob))return false;
		if (targetPlayer.getAutoRetaliate()) {
			return false;
		}
		if (targetMob.getCombatState() != CombatState.RUNNING) {
			return false;
		}
		int retreatTicks = 5;
		long retreatWindowMs = TimeUnit.MILLISECONDS.convert(retreatTicks * attackerMob.getConfig().GAME_TICK, TimeUnit.MILLISECONDS);
		long timeSinceRetreat = attackerMob.getWorld().getServer().getGameClock()
			.currentTimeMillis() - targetMob.getRanAwayTimer();
		return timeSinceRetreat < retreatWindowMs;
	}

	public Mob getAttacker() {
		return attackerMob;
	}

	public Mob getTarget() {
		return targetMob;
	}

	private boolean isNpcMeleeDisabled() {
		return com.openrsc.server.content.monsterslayer.GiantFrogCombat.isFrog(attackerMob)
			|| attackerMob.isNpc() && ((Npc) attackerMob).getID() == NpcId.KOLODION_HUMAN.id();
	}

	@Override
	public void run() {
		if (!combatCanContinue()) {
			attackerMob.setLastCombatState(CombatState.ERROR);
			targetMob.setLastCombatState(CombatState.ERROR);
			resetCombat();
			return;
		}

		if (isNpcMeleeDisabled()) {
			attackerMob.faceCombat(targetMob);
			setDelayTicks(3);
			return;
		}

		if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.recovering(attackerMob)) {
			setDelayTicks(1);
			return;
		}
		if (com.openrsc.server.content.Slow.ready(attackerMob, com.openrsc.server.content.Slow.Cadence.MELEE)
			&& com.openrsc.server.content.monsterslayer.DarkBeastCombat.tryAttack(attackerMob, targetMob)) {
			setDelayTicks(1);
			return;
		}
		if (com.openrsc.server.content.monsterslayer.SlayerCombatEffects.attacksBlocked(attackerMob)) {
			setDelayTicks(1);
			return;
		}

		if (attackerMob.isNpc() && ((Npc) attackerMob).getBehavior().shouldRetreat(((Npc) attackerMob)) && targetMob.getHitsMade() >= 3) {
			((Npc) attackerMob).getBehavior().retreat();
			return;
		}

		if (attackerMob.isPlayer() && isManualDisengage()) {
			attackerMob.setLastOpponent(targetMob);
			attackerMob.setCombatTimer();
			resetCombat();
			return;
		}

		boolean sameTile = attackerMob.sharesSpatialDomain(targetMob)
			&& attackerMob.getX() == targetMob.getX()
			&& attackerMob.getY() == targetMob.getY();
		if (com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(attackerMob)
			&& !com.openrsc.server.content.monsterslayer.BansheeCombat.attackReady(attackerMob)) {
			attackerMob.resetPath();
			setDelayTicks(1);
			return;
		}
		boolean adjacent = !sameTile && PathValidation.checkAdjacentDistance(
			attackerMob, targetMob, true, false);
		boolean crowdedSummonAssistReach = Summoning.canSummonUseCrowdedAssistReach(attackerMob, targetMob);
		if ((!attackerMob.withinRange(targetMob, 1) || !adjacent) && !crowdedSummonAssistReach
			&& !FrostSpecter.outerReach(attackerMob, targetMob) && !ShutenFlail.outerReach(attackerMob, targetMob)) {
			// Don't force player to walk back if they're hostile and trying to run away
			if (attackerMob.isPlayer() && attackerMob.isHostile() && !attackerMob.finishedPath()) {
				setDelayTicks(1);
				return;
			}
			if (attackerMob.isNpc() && !Summoning.isSummon(attackerMob) && targetOutsideNpcLeash((Npc) attackerMob, targetMob)) {
				Npc attackerNpc = (Npc) attackerMob;
				if (attackerMob.getConfig().WANT_IMPROVED_PATHFINDING) {
					Point origin = new Point(attackerNpc.getLoc().startX(), attackerNpc.getLoc().startY());
					attackerMob.walkToEntityAStar(origin.getX(), origin.getY());
				}
				attackerMob.getSkills().normalize();
				attackerMob.cure();
				attackerNpc.getBehavior().setRoaming();
				resetCombat(false);
				return;
			}
			if (com.openrsc.server.content.npccombat.CanonicalNpcCombat.generic(attackerMob)
                && ((Npc) attackerMob).getBehavior().tryCanonicalProjectileAttack(targetMob)) {
                setDelayTicks(1); return;
            }
			if (com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(attackerMob)
				&& ((Npc) attackerMob).getBehavior().tryBansheeProjectileAttack(targetMob)) {
				setDelayTicks(1);
				return;
			}
			if (com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(attackerMob)
				&& ((Npc) attackerMob).getBehavior().tryNagaProjectileAttack(targetMob)) {
				setDelayTicks(1);
				return;
			}
			if (com.openrsc.server.content.monsterslayer.BloodveldCombat.isBloodveld(attackerMob)
				&& com.openrsc.server.content.monsterslayer.BloodveldCombat.tryPull((Npc) attackerMob, targetMob)) {
				setDelayTicks(1);
				return;
			}
			attackerMob.walkAdjacentToEntity(targetMob);
			setDelayTicks(1);
			return;
		}

        if (com.openrsc.server.content.npccombat.CanonicalNpcCombat.generic(attackerMob)) {
            Npc actor = (Npc) attackerMob;
            if (!com.openrsc.server.content.npccombat.CanonicalNpcCombat.ready(actor)) {
                setDelayTicks(1); return;
            }
            int range = com.openrsc.server.model.entity.npc.NpcCombatProfile.resolve(actor).getProjectileRange();
            boolean shot = actor.withinRange(targetMob, range)
                && PathValidation.checkEnemyCombatProjectilePath(getWorld(), actor.getWorldLocation(), targetMob.getWorldLocation());
            com.openrsc.server.model.combat.CombatStyle selected =
                com.openrsc.server.content.npccombat.CanonicalNpcCombat.select(actor, targetMob, true, shot);
            if (selected != com.openrsc.server.model.combat.CombatStyle.MELEE
                || com.openrsc.server.content.npccombat.MysticBlueDragon.matches(actor)) {
                if (!actor.getBehavior().tryCanonicalProjectileAttack(targetMob))
                    actor.walkAdjacentToEntity(targetMob);
                setDelayTicks(1); return;
            }
        }
		if (!com.openrsc.server.content.Slow.ready(attackerMob, com.openrsc.server.content.Slow.Cadence.MELEE)) {
			setDelayTicks(1); return;
		}
		attackerMob.resetPath();
		// Sticky Skin is consumed only when an attack can actually happen, not while
		// chasing or waiting out a shared melee/projectile cooldown.
		if ((com.openrsc.server.content.monsterslayer.BloodveldCombat.isBloodveld(attackerMob)
			&& !com.openrsc.server.content.monsterslayer.BloodveldCombat.attackReady(attackerMob))
			|| (com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(attackerMob)
			&& !com.openrsc.server.content.monsterslayer.NagaCombat.attackReady(attackerMob))
			|| !com.openrsc.server.content.monsterslayer.DarkBeastCombat.attackReady(attackerMob)) {
			setDelayTicks(1); return;
		}
    if (!com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.attackReady(attackerMob)) {
      setDelayTicks(1);
      return;
    }
    if (com.openrsc.server.content.monsterslayer.SlayerLeatherEffects.delayAttack(attackerMob)) {
			setDelayTicks(1); return;
		}
		if (com.openrsc.server.content.monsterslayer.BloodveldCombat.isBloodveld(attackerMob)) {
			com.openrsc.server.content.monsterslayer.BloodveldCombat.recordAttack(attackerMob, 2);
		}
		if (com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(attackerMob)) {
			com.openrsc.server.content.monsterslayer.NagaCombat.recordAttack(attackerMob,
				com.openrsc.server.content.monsterslayer.NagaCombat.MELEE_TICKS);
		}
		attackerMob.faceCombat(targetMob);
		if (com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(attackerMob))
			com.openrsc.server.content.monsterslayer.BansheeCombat.recordAttack(attackerMob, 2);

		if (ShutenDoji.tryDrink(attackerMob, targetMob)) {
			com.openrsc.server.content.Slow.Interval interval = getAdjustedMeleePlan(attackerMob, 2);
			com.openrsc.server.content.Slow.commit(attackerMob, com.openrsc.server.content.Slow.Cadence.MELEE, interval.ticks, interval.tier);
			com.openrsc.server.content.npccombat.CanonicalNpcCombat.committed(attackerMob, interval.ticks);
			setDelayTicks(interval.ticks);
			return;
		}
		boolean attackSuppressed =
			com.openrsc.server.model.combat.AttackState.commitAttack(attackerMob, targetMob).isSuppressed();
		boolean sake = !attackSuppressed && ShutenDoji.beginAttack(attackerMob, false);
		if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.beforeMelee(
			attackerMob, targetMob, attackSuppressed,
			(victim, hit) -> inflictDamage(attackerMob, victim, hit, false))) {
            com.openrsc.server.content.npccombat.CanonicalNpcCombat.committed(attackerMob, 1);
			setDelayTicks(1);
			return;
		}
		if (ElderGreenDragonSpecialAttacks.shouldUseMeleeSweep(attackerMob, targetMob, attackSuppressed)) {
			ElderGreenDragonSpecialAttacks.applyMeleeSweep(getWorld(), (Npc) attackerMob, targetMob, false);
			if (attackerMob.getSkills().getLevel(Skill.HITS.id()) <= 0) {
				return;
			}
      attackerMob.consumeAttackBasedDebuffs();
			com.openrsc.server.content.Slow.Interval interval = getAdjustedMeleePlan(attackerMob, 2);
            int delay = interval.ticks;
			com.openrsc.server.content.Slow.commit(attackerMob, com.openrsc.server.content.Slow.Cadence.MELEE, delay, interval.tier);
			setDelayTicks(delay);
			return;
		}

        final boolean flail = ShutenFlail.equipped(attackerMob);
        final int committedPrimaryWeapon = flail ? MyWorldItemId.SHUTENS_FLAIL : attackerMob instanceof Player
            ? com.openrsc.server.content.coatings.ScimitarCoatingCatalog.equipped((Player)attackerMob) : -1;
    com.openrsc.server.model.combat.AttackRoll primaryRoll =
        com.openrsc.server.model.combat.AttackRoll.normal(0);
		int damage;
		if (attackSuppressed) {
			damage = 0;
		} else if (getWorld().getServer().getConfig().OSRS_COMBAT_MELEE && !flail && !ShutenDoji.matches(attackerMob)) {
			damage = OSRSCombatFormula.Melee.doMeleeDamage(attackerMob, targetMob);
		} else {
      primaryRoll = CombatFormula.rollMeleeDamage(attackerMob, targetMob, sake);
      damage = primaryRoll.getDamage();
		}
		if (attackerMob.isPlayer()) {
			damage = applyPlayerMeleeDamageBuff((Player) attackerMob, damage);
		}
		if(!com.openrsc.server.model.combat.NonCorporealState.blocks(attackerMob,targetMob,com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL)) applyWeaponPoison(attackerMob, targetMob, damage);
		java.util.List<Player> crescent = !attackSuppressed && FrostSpecter.usesCrescent(attackerMob)
			? FrostSpecter.secondaries((Npc) attackerMob, targetMob, false) : java.util.Collections.emptyList();
		java.util.List<Mob> sweep = flail && !attackSuppressed
			? ShutenFlail.sweep((Player) attackerMob, targetMob) : java.util.Collections.emptyList();
    final DamageResult primarySettlement=inflictDamage(
        attackerMob,
        targetMob,
        damage,
        attackSuppressed,
        false,
        committedPrimaryWeapon,
        primaryRoll);
        final boolean effectsSuppressed=attackSuppressed
            || primarySettlement!=null && primarySettlement.isPvpSafetyBlocked();
		if (!effectsSuppressed && !sweep.isEmpty()) applyFlailSweep((Player) attackerMob, sweep);
        if(primarySettlement!=null && (primarySettlement.isNonCorporealBlocked()
            || primarySettlement.isPvpSafetyBlocked())) damage=0;
		for (Player victim : crescent) {
			if (attackerMob.isRemoved() || attackerMob.getLevel(Skill.HITS.id()) <= 0) break;
			com.openrsc.server.model.combat.AttackRoll swing = CombatFormula.rollMeleeDamage(attackerMob, victim, sake);
			inflictDamage(attackerMob, victim, swing.getDamage(), false, false, -1, swing);
		}
		if (com.openrsc.server.content.monsterslayer.NagaCombat.canOffhand(attackerMob, targetMob, effectsSuppressed)) {
      com.openrsc.server.model.combat.AttackRoll offhandRoll =
          CombatFormula.rollOffhandMeleeDamage(attackerMob, targetMob);
      inflictDamage(attackerMob, targetMob, offhandRoll.getDamage(), false, true, -1, offhandRoll);
		}
		com.openrsc.server.content.monsterslayer.CockatriceCombat.onMeleeSwing(attackerMob, targetMob, effectsSuppressed);
		if (attackerMob.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
    if (!effectsSuppressed) applyBearMaulSecondHit(attackerMob, targetMob, damage);
		if (!effectsSuppressed && !getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
			applyDragonWeaponBreathDamage(attackerMob, targetMob);
			applyElementalSwordProc(attackerMob, targetMob);
			applyDemonPitchforkHellBlazeProc(attackerMob, targetMob, damage);
			applyNpcMeleeSpecialProc(attackerMob, targetMob, damage);
		}
		if(!effectsSuppressed) applyChaosAmuletChainLightning(attackerMob, targetMob, damage);
		int scytheTargetsHit = 1;
		if (!effectsSuppressed && attackerMob.isPlayer() && targetMob.isNpc()) {
			scytheTargetsHit += applyScytheNpcCleave((Player) attackerMob, (Npc) targetMob);
		}
		if(!effectsSuppressed && attackerMob instanceof Player && targetMob instanceof Player)
			scytheTargetsHit+=applyScythePvpCleave((Player)attackerMob,(Player)targetMob);
		if (!effectsSuppressed && targetMob.isPlayer()) {
			final Player targetPlayer = (Player) targetMob;
			final double recoilChance = targetPlayer.getCarriedItems().getEquipment().getChaosRecoilChance();
			if (recoilChance > 0.0D) {
				final boolean recoilSuccess=com.openrsc.server.model.combat.CombatLuck.favorable(targetPlayer,recoilChance,combatRandom()::nextDouble,()->combatRandom().nextDouble()<recoilChance);
				final int reflectedDamage = primarySettlement == null ? 0 :
					com.openrsc.server.model.combat.Recoil.chaosRing(primarySettlement.getActualDamage());
				if (recoilSuccess && reflectedDamage > 0) {
					inflictMeleeJewelryRecoilDamage(
						targetMob, attackerMob, reflectedDamage);
				}
			}
		}
    attackerMob.consumeAttackBasedDebuffs();
		if (attackerMob.isPlayer()) {
			((Player) attackerMob).consumeLeatherSetAttackBuffs();
		}

		com.openrsc.server.content.Slow.Interval interval = getAdjustedMeleePlan(attackerMob,
			com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.isDemon(attackerMob) ? 1
				: attackerMob.isNpc() && targetMob.isPlayer() ? 2 : 3);
        int delayTicks = interval.ticks;
		if (scytheTargetsHit > 1) {
			delayTicks += scytheTargetsHit - 1;
		}
		com.openrsc.server.content.Slow.commit(attackerMob, com.openrsc.server.content.Slow.Cadence.MELEE, delayTicks, interval.tier);
        com.openrsc.server.content.npccombat.CanonicalNpcCombat.committed(attackerMob, delayTicks);
		setDelayTicks(delayTicks);
	}

	private boolean isManualDisengage() {
		if (!attackerMob.isPlayer() || attackerMob.getWalkingQueue().path == null || attackerMob.finishedPath()) {
			return false;
		}
		return attackerMob.getWalkingQueue().path.getPathType() == Path.PathType.WALK_TO_POINT;
	}

	private boolean combatCanContinue() {
		if (!attackerMob.isCurrentPvmMeleeEvent(this)) {
			return false;
		}
		if (com.openrsc.server.model.combat.PlayerPvpCombat.applies(attackerMob,targetMob)
			&& !com.openrsc.server.model.combat.PlayerPvpCombat.eligible(
				(Player)attackerMob,(Player)targetMob,CombatStyle.MELEE)) return false;
		boolean attackerLoggedIn = !attackerMob.isPlayer() || ((Player) attackerMob).loggedIn();
		boolean targetLoggedIn = !targetMob.isPlayer() || ((Player) targetMob).loggedIn();
		boolean attackerRespawning = attackerMob.isNpc() && ((Npc) attackerMob).isRespawning();
		boolean targetRespawning = targetMob.isNpc() && ((Npc) targetMob).isRespawning();
		boolean removed = attackerMob.isRemoved() || targetMob.isRemoved();
		boolean living = attackerMob.getSkills().getLevel(Skill.HITS.id()) > 0 && targetMob.getSkills().getLevel(Skill.HITS.id()) > 0;
		return running && Summoning.canSummonAttack(attackerMob, targetMob)
			&& attackerLoggedIn && targetLoggedIn && !attackerRespawning && !targetRespawning && !removed && living;
	}

	private boolean targetOutsideNpcLeash(final Npc attackerNpc, final Mob target) {
		return target.getX() < (attackerNpc.getLoc().minX() - 4)
			|| target.getX() > (attackerNpc.getLoc().maxX() + 4)
			|| target.getY() < (attackerNpc.getLoc().minY() - 4)
			|| target.getY() > (attackerNpc.getLoc().maxY() + 4);
	}

	private void inflictDamage(final Mob hitter, final Mob target, int damage) {
		inflictDamage(hitter, target, damage, false);
	}

	private void inflictDamage(final Mob hitter, final Mob target, int damage, boolean attackSuppressed) {
		inflictDamage(hitter, target, damage, attackSuppressed, false);
	}

    private void inflictDamage(final Mob hitter, final Mob target, int damage, boolean attackSuppressed, boolean offhand) {
        int weapon=hitter instanceof Player?com.openrsc.server.content.coatings.BattleaxeCoatings.equipped((Player)hitter):-1;
        inflictDamage(hitter,target,damage,attackSuppressed,offhand,weapon);
    }

    private void inflictDamage(final Mob hitter, final Mob target, int damage, boolean attackSuppressed, boolean offhand, int committedCoatingWeapon) {
    inflictDamage(
        hitter,
        target,
        damage,
        attackSuppressed,
        offhand,
        committedCoatingWeapon,
        com.openrsc.server.model.combat.AttackRoll.normal(damage));
  }

  private DamageResult inflictDamage(
      final Mob hitter,
      final Mob target,
      int damage,
      boolean attackSuppressed,
      boolean offhand,
      int committedCoatingWeapon,
      com.openrsc.server.model.combat.AttackRoll attackRoll) {
    final boolean committedSuppressed=attackSuppressed;
    final boolean magicalWail=com.openrsc.server.content.monsterslayer.BansheeCombat.usesWail(hitter,target);
    final boolean phaseBlocked=com.openrsc.server.model.combat.NonCorporealState.blocks(hitter,target,
        magicalWail?com.openrsc.server.model.combat.CombatHarmNature.MAGICAL:com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL);
    if(phaseBlocked)damage=0;
		if (!Summoning.canSummonAttack(hitter, target)) {
			return null;
		}
		boolean crescentHit = target != targetMob && FrostSpecter.usesCrescent(hitter);
		if (!offhand && !crescentHit) hitter.incHitsMade();
		damage = Summoning.applySummonOutgoingDamage(hitter, damage);

		if (target.isPlayer()) {
			Player targetPlayer = (Player) target;
			if (!attackSuppressed && !phaseBlocked) hitter.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatSideEffectScript(hitter, target);

			if (hitter.isNpc()) {
				if (!targetPlayer.getConfig().WANT_MYWORLD && targetPlayer.getPrayers().isPrayerActivated(Prayers.PARALYZE_MONSTER)) {
					setDelayTicks(2);
					return null;
				} else {
					hitter.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatScript(hitter, target);
				}
			}
		}

		int lastHits = target.getLevel(Skill.HITS.id());
		final boolean wail = !attackSuppressed && com.openrsc.server.content.monsterslayer.BansheeCombat.usesWail(hitter, target);
		if (wail) {
			damage = com.openrsc.server.content.monsterslayer.BansheeCombat.rollWail(hitter, (Player) target);
		} else {
			if (target.isPlayer()) {
				Player targetPlayer = (Player) target;
				damage = targetPlayer.applyRobeDamageMitigation(damage);
				damage = targetPlayer.applyPotionMeleeDamageReduction(damage);
				if (hitter.isNpc()) {
					damage = Summoning.applySummonDamageAbsorption(targetPlayer, hitter, damage);
				}
			}
			damage = applyFrostbiteReflection(hitter, target, damage);
			if (target.isPlayer()) {
				damage = TrueDefense.apply((Player) target, damage);
			}
            if (!offhand) {
			final ClericDirectCombatRuntime.BeforeDamage clericDamage =
				ClericDirectCombatRuntime.beforeDirectDamage(hitter, target, damage);
			damage = clericDamage.getDamage();
			if (target.isPlayer() && clericDamage.getPreventedDamage() > 0) {
				((Player) target).updateDamageAndBlockedDamageTracking(
					hitter, 0, clericDamage.getPreventedDamage());
			}
            }
		}
		damage = com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage);
		final int rawDamage = damage;
		final int hitSplatType = Summoning.getSummonDamageHitSplatType(hitter);
		final CombatEngagement engagement = hitter.getOutgoingCombatEngagement();
		final java.util.UUID encounterId = engagement != null
			&& engagement.peerOf(hitter) == target
			? engagement.getEncounterId() : null;
    final DamageRequest damageRequest =
        DamageRequest.resolvedLegacy(
                hitter,
                target,
                DamageRequest.SourceCategory.ACTOR,
                crescentHit ? (ShutenDoji.matches(hitter) ? "shuten-flail-crescent" : "frost-specter-crescent") : offhand
                    ? (com.openrsc.server.content.monsterslayer.TerrorDogCombat.isTerrorDog(hitter)
                        ? "terror-dog-feeding-frenzy"
                        : "naga-melee-offhand")
                    : "pvm-melee-primary",
                damage)
            .eventId(getUUID())
            .encounterId(encounterId)
            .style(CombatStyle.MELEE)
            .harmNature(magicalWail?com.openrsc.server.model.combat.CombatHarmNature.MAGICAL:com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL)
            .hitSplatType(hitSplatType)
            .attackCommitment(
                committedSuppressed
                    ? com.openrsc.server.model.combat.AttackCommitment.staggered()
                    : com.openrsc.server.model.combat.AttackCommitment.normal())
            .attackRoll(attackRoll)
            .build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		if (!offhand) {
			Summoning.recordOwnerAttackForSummonAssist(damageResult);
		}
        if(!offhand&&!attackSuppressed)com.openrsc.server.content.coatings.BattleaxeCoatings.primaryHit(
            hitter,target,committedCoatingWeapon,damageResult.getActualDamage());
        if(!offhand&&!attackSuppressed&&!damageResult.isPvpSafetyBlocked()&&!damageResult.isNonCorporealBlocked())
            com.openrsc.server.content.Bleed.primaryHit(hitter,target,
                committedCoatingWeapon == MyWorldItemId.SHUTENS_FLAIL ? 2 : com.openrsc.server.content.coatings.ScimitarCoatingCatalog.severity(committedCoatingWeapon),
                attackRoll,damageResult.getActualDamage());
        if (damageResult.isPvpSafetyBlocked()) return damageResult;
		final int damageDealt = damageResult.getLegacyDamageDealt();
		damage = damageResult.getRequest().getResolvedDamage();
        if(target instanceof Player)com.openrsc.server.model.combat.PlayerPvpCombat.recordPrimaryDamage(hitter,(Player)target,damageResult.getActualDamage());
		if (!offhand && !attackSuppressed) com.openrsc.server.content.monsterslayer.IceFiendCombat.clawHit(
			hitter, target, damageResult.getActualDamage());
		if (!offhand && !attackSuppressed) com.openrsc.server.content.monsterslayer.SlayerRewardCombat.whipHit(
			hitter, target, damageResult.getActualDamage());
		if (!attackSuppressed) com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.onDamage(
			hitter, target, damageResult.getActualDamage());
        if(!offhand&&!damageResult.isNonCorporealBlocked())com.openrsc.server.content.monsterslayer.StirgeCombat.primaryHit(
            hitter,target,damageResult.getActualDamage(),attackSuppressed);
		com.openrsc.server.content.monsterslayer.BloodveldCombat.lifesteal(hitter, damageResult.getActualDamage());
		com.openrsc.server.content.monsterslayer.BansheeCombat.onDamage(target, damageDealt, wail);
		Summoning.applySummonLifesteal(hitter, target, damageDealt);
		if (target.isNpc() && hitter.isPlayer()) {
			Npc n = (Npc) target;
			Player player = ((Player) hitter);
			damage = Math.min(damage, lastHits);
			n.addCombatDamage(player, damage);
			if (offhand) {
				Summoning.recordOwnerCombatSummonDamage(player, n, damage);
			}
			DivineGrace.apply(player, damage);
      if (!attackSuppressed
          && target.getSkills().getLevel(Skill.HITS.id()) > 0
          && player.applyDeathRingChargeHit(n)) {
				onDeath(target, hitter);
				return damageResult;
			}
		}
        if(!attackSuppressed && target instanceof Player && hitter instanceof Player
            && target.getLevel(Skill.HITS.id())>0 && ((Player)hitter).applyDeathRingChargeHit(target)) {
            onDeath(target,hitter);return damageResult;
        }
		if (hitter.isPlayer()) {
			((Player) hitter).applyBloodAmuletLifesteal(damageDealt);
		}
		if (target.isPlayer() && hitter.isPlayer()) {
			DivineGrace.apply((Player) hitter, damageDealt);
		}
        if (!offhand && !phaseBlocked && !damageResult.isAttackSuppressed()) {
		final ClericDirectCombatRuntime.AfterDamage clericAfter =
			ClericDirectCombatRuntime.afterExistingLifesteal(hitter, target, damageResult.getActualDamage());
		if (clericAfter.getThornsDamage() > 0) {
			inflictClericThornsDamage(
				target, hitter, clericAfter.getThornsDamage());
		}
        }

		if (target.isPlayer()) {
			sendSound((Player) target, hitter, damage > 0);
			ActionSender.sendStat((Player) target, Skill.HITS.id());
			updateParty((Player) target);
			if (hitter.getSkills().getLevel(Skill.HITS.id()) > 0) {
				CorrosiveAura.apply((Player) target, hitter, damageDealt);
				if (!offhand && !attackSuppressed
					&& com.openrsc.server.content.monsterslayer.SlayerRewardCombat.pendantHit(
						(Player)target, hitter, damageResult.getActualDamage())) onDeath(hitter, target);
				DivineRetribution.Result result = DivineRetribution.apply(
					(Player) target, hitter, damageResult.getActualDamage());
				if (result.killedAttacker()) {
					onDeath(hitter, target);
				}
			}
		}
		if (hitter.isPlayer()) {
			sendSound((Player) hitter, target, damage > 0);
			updateParty((Player) hitter);
		}

		if (target.getSkills().getLevel(Skill.HITS.id()) > 0) {
			boolean ringOfLifeScript = false;
			if (target.isPlayer()) {
				Player player = (Player) target;
				ringOfLifeScript = !player.getDuel().isDuelActive() && player.checkRingOfLife(hitter);
			}
			if (target.isNpc() || ringOfLifeScript) {
				target.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatScript(hitter, target);
			}

			if (damage > 0) {
				target.setLastOpponent(hitter);
				target.setCombatTimer();
			}
      if (!attackSuppressed && Summoning.applySummonOnHitEffects(hitter, target, damage)) {
				onDeath(target, hitter);
				return damageResult;
			}
			if (!attackSuppressed) {
				int ice = MysticDragonArmor.strike(hitter, target, damageResult.getActualDamage());
				if (ice > 0) {
					inflictAuxiliaryTrueDamage(hitter, target, ice);
					if (target.killed || target.getLevel(Skill.HITS.id()) <= 0) return damageResult;
				}
				applyLeatherSetOnHitEffects(hitter, target, damage);
			}
			tryAutoRetaliateAfterIncomingAttack(hitter, target);
		} else {
			if (target.isNpc() && hitter.isPlayer()) {
				applyDeathRobeOverkillSplash((Player) hitter, (Npc) target, rawDamage - lastHits);
			} else if (target instanceof Player && hitter instanceof Player) {
                com.openrsc.server.model.combat.DeathRobeOverkillSplash.applyPlayers((Player)hitter,(Player)target,
                    rawDamage-lastHits,(child,amount)->com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(
                        (Player)hitter,target,child,amount,CombatStyle.MELEE,DEATH_ROBE_OVERKILL_POLICY.getStableKey(),getUUID(),
                        com.openrsc.server.model.combat.AttackRoll.normal(amount)));
            }
			onDeath(target, hitter);
		}
		if (!offhand && !damageResult.isTargetTerminal()) {
			com.openrsc.server.content.monsterslayer.TerrorDogCombat.applyFrenzy(
				hitter, target, damageResult.getActualDamage(), attackSuppressed,
				bite -> inflictDamage(hitter, target, bite, false, true));
		}
        return damageResult;
	}

	private void applyDeathRobeOverkillSplash(final Player player, final Npc primaryTarget, final int overkillDamage) {
		DeathRobeOverkillSplash.apply(player, primaryTarget, overkillDamage,
			(npc, splashDamage) -> {
			final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
				player, npc, DamageRequest.SourceCategory.OWNED_EFFECT,
				DEATH_ROBE_OVERKILL_POLICY.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(npc, splashDamage))
				.eventId(getUUID())
				.style(CombatStyle.MELEE)
				.hitSplatType(HitSplat.TYPE_ARMOR_PROC)
				.build();
			final DamageResult damageResult = npc.getWorld().getServer()
				.getResolvedDamageTransaction().apply(damageRequest);
			final int damageDealt = damageResult.getLegacyDamageDealt();
			npc.addCombatDamage(player, damageDealt);
			Summoning.recordOwnerCombatSummonDamage(player, npc, damageDealt);
			if (npc.getSkills().getLevel(Skill.HITS.id()) <= 0) {
				npc.setLastCombatState(CombatState.LOST);
				player.setKillType(KillType.COMBAT);
				npc.killedBy(player);
			}
		});
	}

	private void tryAutoRetaliateAfterIncomingAttack(final Mob hitter, final Mob target) {
		if (com.openrsc.server.model.combat.PlayerPvpCombat.applies(Summoning.killCredit(hitter),target)) {
			com.openrsc.server.model.combat.PlayerPvpCombat.retaliate((Player)target,hitter);
			return;
		}
		if (!hitter.isNpc() || !target.isPlayer()) {
			return;
		}
		Player targetPlayer = (Player) target;
		if (!targetPlayer.getAutoRetaliate()
			|| targetPlayer.getSkills().getLevel(Skill.HITS.id()) <= 0
			|| hitter.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		PvmMeleeEvent outgoingAttack = targetPlayer.getPvmMeleeEvent();
		if (outgoingAttack != null && outgoingAttack.isRunning() && outgoingAttack.getTarget() == hitter) {
			return;
		}
		if (!targetPlayer.checkAttack(hitter, false)) {
			return;
		}
		if (targetPlayer.getAutoCastSpell() != null && MagicCombatEvent.start(
			targetPlayer, hitter, AttackIntent.Source.RETALIATION)) {
			return;
		}
		targetPlayer.startPvmCounterCombat(hitter);
	}

	private int applyFrostbiteReflection(final Mob hitter, final Mob target, int incomingDamage) {
		if (incomingDamage <= 0) {
			return incomingDamage;
		}
		final Mob source = hitter.consumeFrostbiteSource();
		if (source == null) {
			return incomingDamage;
		}
		final int reflectedDamage = Math.max(1, (int) Math.ceil(incomingDamage / 2.0D));
		inflictFrostbiteReflectedDamage(source, hitter, reflectedDamage);
		return Math.max(0, incomingDamage - reflectedDamage);
	}

	private void inflictFrostbiteReflectedDamage(final Mob source, final Mob target, final int damage) {
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final Mob creditedSource = source != null ? source : target;
		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			creditedSource, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			FROSTBITE_REFLECTION_POLICY.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
			.eventId(getUUID())
			.style(CombatStyle.MAGIC)
			.hitSplatType(HitSplat.TYPE_STANDARD)
			.build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		if (target.isNpc() && creditedSource.isPlayer()) {
			((Npc) target).addMageDamage(
				(Player) creditedSource, damageResult.getLegacyDamageDealt());
		}
		if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			onDeath(target, creditedSource);
		}
	}

	private void applyLeatherSetOnHitEffects(final Mob hitter, final Mob target, final int damage) {
		if (!hitter.isPlayer() || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final Player player = (Player) hitter;
		if (damage > 0) {
			player.applyElementalGiantMightDebuff(target);
		}
		OgreStaggeringBlowProc.tryApply(player, target, combatRandom());
		BabyDragonSmokeProc.tryApply(player, target, combatRandom());
		final int infernalMaxHit = player.getInfernalFireProcMaxHit();
		final int infernalPieces = player.getInfernalArmorPieceCount();
		final InfernalFireProc.Result infernal = InfernalFireProc.tryApply(player,
			target, combatRandom(),
			procDamage -> inflictAuxiliaryMagicDamage(hitter, target, procDamage),
			procDamageDealt -> {
				if (infernalMaxHit == CombatEffectUtil.HELLS_INFERNO_MAX_HIT) {
                    if(target instanceof Npc)applyHellsInfernoSplash(player,(Npc)target,procDamageDealt);
                    else if(target instanceof Player)HellsInfernoNpcSplash.applyPlayers(player,(Player)target,procDamageDealt,
                        (child,amount)->com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(player,target,child,amount,
                            CombatStyle.MAGIC,AUXILIARY_MAGIC_DAMAGE_POLICY.getStableKey(),getUUID(),
                            com.openrsc.server.model.combat.AttackRoll.normal(amount)));
                }
			});
		if (infernal.isConfigured()) {
      CombatEffectUtil.sendInfernalProcDebug(
          player,
          "pvm_melee",
          target,
          damage,
          infernalPieces,
          infernal.getMaxHit(),
          infernal.getRoll(),
          infernal.getChance(),
          infernal.isTriggered(),
          infernal.getRolledDamage(),
          infernal.getDamageDealt());
		} else if (infernalPieces > 0) {
      CombatEffectUtil.sendInfernalProcDebug(
          player,
          "pvm_melee",
          target,
          damage,
          infernalPieces,
          infernal.getMaxHit(),
          -1.0D,
          0.0D,
          false,
          0,
          0);
		}
		BlueDragonWaterProc.tryApply(player, target, combatRandom(),
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		EarthDragonSlowProc.tryApply(player, target, combatRandom(),
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		RedDragonFireProc.tryApply(player, target, combatRandom(),
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		final String dragonBreathProc = damage > 0 ? player.getAttribute("dragon_breath_armor_proc", "") : "";
		player.removeAttribute("dragon_breath_armor_proc");
		if ("black".equals(dragonBreathProc)) {
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.DRAGON_BREATH));
		}
		BlackDragonBreathFollowup.tryApply(player, dragonBreathProc,
			combatRandom(), procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		KingBlackDragonBreathFollowup.tryApply(player, target, dragonBreathProc,
			combatRandom(), procDamage -> inflictAuxiliaryMagicDamage(
				hitter, target, procDamage));
	}

	private void applyHellsInfernoSplash(final Player player, final Npc primaryTarget,
			final int primaryDamageDealt) {
		HellsInfernoNpcSplash.apply(player, primaryTarget, primaryDamageDealt,
			(npc, splashDamage) -> inflictAuxiliaryMagicDamage(player, npc, splashDamage));
	}

	private int applyPlayerMeleeDamageBuff(final Player player, final int damage) {
		return PlayerMeleeDamageBuff.apply(player, damage);
	}

	private void applyBearMaulSecondHit(final Mob hitter, final Mob target, final int damage) {
		BearMaulSecondHit.tryApply(hitter, target, damage,
			procDamage -> inflictAuxiliaryTrueDamage(hitter, target, procDamage));
	}

	private void applyDragonWeaponBreathDamage(final Mob hitter, final Mob target) {
		DragonMeleeBreathFollowup.tryApply(hitter, target, combatRandom(),
			() -> CombatFormula.rollDragonMeleeBreathDamage(hitter),
			procDamage -> inflictAuxiliaryTrueDamage(hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL, HitSplat.TYPE_STANDARD));
	}

	private void applyElementalSwordProc(final Mob hitter, final Mob target) {
		ElementalSwordProc.tryApply(hitter, target,
			() -> CombatFormula.getElementalSwordProcEffect(hitter),
			() -> CombatFormula.rollElementalSwordProcChance(hitter),
			effect -> CombatFormula.applyElementalSwordProcDebuff(target, effect),
			() -> CombatFormula.rollElementalSwordProcDamage(hitter),
			procDamage -> inflictAuxiliaryTrueDamage(hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL, HitSplat.TYPE_STANDARD));
	}

	private void applyDemonPitchforkHellBlazeProc(final Mob hitter, final Mob target, final int damage) {
		DemonPitchforkHellBlazeProc.tryApply(target, damage,
			() -> CombatFormula.rollDemonPitchforkHellBlazeProc(hitter),
			() -> CombatFormula.rollDemonPitchforkHellBlazeDamage(hitter),
			procDamage -> inflictAuxiliaryMagicDamage(hitter, target, procDamage, HitSplat.TYPE_STANDARD));
	}

	private void applyNpcMeleeSpecialProc(final Mob hitter, final Mob target, final int damage) {
		if (!KolodionFireClawProc.tryApply(hitter, target, damage,
			KOLODION_DEMON_FIRE_CLAW_PROC_CHANCE, combatRandom())) {
			return;
		}
		target.getUpdateFlags().setCombatEffect(new CombatEffect(target, CombatEffect.FIRE_CLAW));
		target.applyFireDefenseDebuff(FIRE_CLAW_FIRE_DEFENSE_DEBUFF_PERCENT);
	}

	private void applyPvpCleaveRecovery(Player player, Player target, int dealt) {
		DivineGrace.apply(player, dealt);
		player.applyBloodAmuletLifesteal(dealt);
		Summoning.applySummonLifesteal(player, target, dealt);
	}

	private void applyFlailSweep(Player player, java.util.List<Mob> victims) {
		for (Mob victim : victims) {
			if (player.isRemoved() || player.killed || player.getLevel(Skill.HITS.id()) <= 0) break;
			if (!ShutenFlail.eligible(player, targetMob, victim)) continue;
			AttackRoll roll = CombatFormula.rollMeleeDamage(player, victim);
			int damage = applyPlayerMeleeDamageBuff(player, roll.getDamage());
			if (victim instanceof Npc) {
				com.openrsc.server.content.monsterslayer.IceFiendCombat.attacked(player, victim);
				inflictCleaveDamage(player, (Npc) victim, damage, roll);
			} else {
				Player target = (Player) victim;
				int dealt = com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(
					player, targetMob, target, Summoning.applySummonOutgoingDamage(player, damage),
					CombatStyle.MELEE, SecondaryEffectPolicy.PVM_MELEE_FLAIL_SWEEP.getStableKey(), getUUID(), roll);
				com.openrsc.server.content.Bleed.primaryHit(player, target, 2, roll, dealt);
				applyPvpCleaveRecovery(player, target, dealt);
			}
		}
	}

	private int applyScytheNpcCleave(final Player player, final Npc primaryTarget) {
		if (Summoning.isPlayerAreaEffectSuppressed(player) || !isScytheEquipped(player)) {
			return 0;
		}

		int extraTargetsHit = 0;
		for (Npc npc : player.getViewArea().getNpcsInView()) {
			if (!isValidScytheCleaveTarget(player, primaryTarget, npc)) {
				continue;
			}
			int damage;
			if (getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
				damage = OSRSCombatFormula.Melee.doSecondaryMeleeDamage(player, npc);
			} else {
				damage = CombatFormula.doSecondaryMeleeDamage(player, npc);
			}
			damage = applyPlayerMeleeDamageBuff(player, damage);
			com.openrsc.server.content.monsterslayer.IceFiendCombat.attacked(player, npc);
			inflictScytheCleaveDamage(player, npc, damage);
            if(com.openrsc.server.model.combat.NonCorporealState.blocks(player,npc,com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL))damage=0;
			applyBearMaulSecondHit(player, npc, damage);
			if (!getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
				applyDragonWeaponBreathDamage(player, npc);
				applyElementalSwordProc(player, npc);
			}
			if (player.getSkills().getLevel(Skill.HITS.id()) <= 0) {
				return extraTargetsHit;
			}
			applyWeaponPoison(player, npc, damage);
			extraTargetsHit++;
		}
		return extraTargetsHit;
	}

	private boolean isScytheEquipped(final Player player) {
		Item weapon = player.getCarriedItems().getEquipment().get(EquipmentSlot.SLOT_MAINHAND.getIndex());
		if (weapon == null) {
			return false;
		}
		for (int scytheId : SCYTHE_IDS) {
			if (weapon.getCatalogId() == scytheId) {
				return true;
			}
		}
		return false;
	}

	private int applyScythePvpCleave(Player player,Player primary) {
		if(Summoning.isPlayerAreaEffectSuppressed(player)||!isScytheEquipped(player))return 0;
		int count=0;
		for(Player target:player.getViewArea().getPlayersInView()) {
			if(!CombatEffectUtil.isPlayerOwnedPvpSplashTarget(player,primary,target)
				||!player.withinRange(target,1)
				||target.getX()==player.getX()&&target.getY()==player.getY())continue;
			int damage=getWorld().getServer().getConfig().OSRS_COMBAT_MELEE
				?OSRSCombatFormula.Melee.doSecondaryMeleeDamage(player,target)
				:CombatFormula.doSecondaryMeleeDamage(player,target);
			damage=Summoning.applySummonOutgoingDamage(player,applyPlayerMeleeDamageBuff(player,damage));
			int dealt=com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(player,primary,target,damage,
				CombatStyle.MELEE,SCYTHE_CLEAVE_POLICY.getStableKey(),getUUID(),
				com.openrsc.server.model.combat.AttackRoll.normal(damage));
			applyPvpCleaveRecovery(player, target, dealt);
            if (!CombatEffectUtil.isPlayerOwnedPvpSplashTarget(player,primary,target)) {
                count++;
                continue;
            }
            if (player.applyDeathRingChargeHit(target)) {
                player.setKillType(KillType.COMBAT);
                target.killedBy(player);
                count++;
                continue;
            }
            if (com.openrsc.server.model.combat.NonCorporealState.blocks(player,target,
                    com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL)) damage=0;
			applyBearMaulSecondHit(player,target,damage);
			if(!getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
				applyDragonWeaponBreathDamage(player,target);
				applyElementalSwordProc(player,target);
			}
			applyWeaponPoison(player,target,damage);
			count++;
			if(player.getLevel(Skill.HITS.id())<=0)break;
		}
		return count;
	}

	private boolean isValidScytheCleaveTarget(final Player player, final Npc primaryTarget, final Npc npc) {
		if (npc == null || npc == primaryTarget || npc.isRemoved() || npc.isRespawning()) {
			return false;
		}
		if (npc.getSkills().getLevel(Skill.HITS.id()) <= 0 || Summoning.isSummon(npc)
			|| !npc.getDef().isAttackable()) {
			return false;
		}
		int xDiff = Math.abs(player.getX() - npc.getX());
		int yDiff = Math.abs(player.getY() - npc.getY());
		return xDiff <= 1 && yDiff <= 1 && (xDiff != 0 || yDiff != 0);
	}

	private void inflictScytheCleaveDamage(final Player player, final Npc npc, int damage) {
		inflictCleaveDamage(player, npc, damage, null);
	}

	/** A flail rolls a wound for each victim. Scythes retain their ordinary secondary damage. */
	private void inflictCleaveDamage(final Player player, final Npc npc, int damage, AttackRoll flailRoll) {
		if (Summoning.isSummon(npc)) {
			return;
		}
		if (damage <= 0 || npc.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			if (damage == 0 && npc.getSkills().getLevel(Skill.HITS.id()) > 0) {
				applyCleaveSettlement(player, npc, 0, flailRoll);
				triggerScytheCleaveAggro(player, npc);
			}
			return;
		}
		damage = Summoning.applySummonOutgoingDamage(player, damage);
		final int lastHits = npc.getLevel(Skill.HITS.id());
		final DamageResult damageResult = applyCleaveSettlement(player, npc, damage, flailRoll);
		if (flailRoll != null && !damageResult.isAttackSuppressed())
			com.openrsc.server.content.Bleed.primaryHit(player, npc, 2, flailRoll, damageResult.getActualDamage());
		final int damageDealt = damageResult.getLegacyDamageDealt();
		npc.addCombatDamage(player, damageDealt);
		Summoning.recordOwnerCombatSummonDamage(player, npc, damageDealt);
		DivineGrace.apply(player, damageDealt);
		player.applyBloodAmuletLifesteal(damageDealt);
		Summoning.applySummonLifesteal(player, npc, damageDealt);
		if (npc.getSkills().getLevel(Skill.HITS.id()) > 0 && player.applyDeathRingChargeHit(npc)) {
			npc.setLastCombatState(CombatState.LOST);
			player.setKillType(KillType.COMBAT);
			npc.killedBy(player);
			updateParty(player);
			return;
		}
		if (npc.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			npc.setLastCombatState(CombatState.LOST);
			player.setKillType(KillType.COMBAT);
			applyDeathRobeOverkillSplash(player, npc, damage - lastHits);
			npc.killedBy(player);
			updateParty(player);
		} else if (damage > 0) {
			npc.setLastOpponent(player);
			npc.setCombatTimer();
			triggerScytheCleaveAggro(player, npc);
		}
	}

	private DamageResult applyCleaveSettlement(final Player player,
			final Npc npc, final int damage, AttackRoll flailRoll) {
		SecondaryEffectPolicy policy = flailRoll == null ? SCYTHE_CLEAVE_POLICY : SecondaryEffectPolicy.PVM_MELEE_FLAIL_SWEEP;
		final int mitigated = com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(npc, damage);
		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			player, npc, DamageRequest.SourceCategory.OWNED_EFFECT, policy.getStableKey(), mitigated)
			.attackRoll(flailRoll == null ? AttackRoll.normal(mitigated) : flailRoll)
			.eventId(getUUID())
			.style(CombatStyle.MELEE)
			.hitSplatType(HitSplat.TYPE_STANDARD)
			.build();
		return npc.getWorld().getServer().getResolvedDamageTransaction()
			.apply(damageRequest);
	}

	private void triggerScytheCleaveAggro(final Player player, final Npc npc) {
		if (npc.getSkills().getLevel(Skill.HITS.id()) <= 0 || Summoning.isSummon(npc)) {
			return;
		}
		PvmMeleeEvent existingEvent = npc.getPvmMeleeEvent();
		if (existingEvent != null && existingEvent.isRunning()) {
			return;
		}
		npc.startPvmCounterCombat(player);
	}

	private int inflictAuxiliaryMagicDamage(final Mob hitter, final Mob target, int damage) {
		return inflictAuxiliaryMagicDamage(hitter, target, damage, HitSplat.TYPE_ARMOR_PROC);
	}

	private int inflictAuxiliaryMagicDamage(final Mob hitter, final Mob target, int damage, final int presentationType) {
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return 0;
		}
		if (target.isPlayer()) {
			Player targetPlayer = (Player) target;
			damage = targetPlayer.applyRobeDamageMitigation(damage);
			damage = targetPlayer.applyPotionMagicDamageReduction(damage);
		}
		if (damage <= 0) {
			return 0;
		}

		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			hitter, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			AUXILIARY_MAGIC_DAMAGE_POLICY.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
			.eventId(getUUID())
			.style(CombatStyle.MAGIC)
			.hitSplatType(presentationType)
			.build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		final int damageDealt = damageResult.getLegacyDamageDealt();
		if (target.isNpc() && hitter.isPlayer()) {
			((Npc) target).addMageDamage((Player) hitter, damageDealt);
		}
		if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			onDeath(target, hitter);
		}
		return damageDealt;
	}

	private void inflictAuxiliaryTrueDamage(final Mob hitter, final Mob target, int damage) {
        inflictAuxiliaryTrueDamage(hitter, target, damage, com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL, HitSplat.TYPE_ARMOR_PROC);
    }
    private void inflictAuxiliaryTrueDamage(final Mob hitter, final Mob target, int damage, com.openrsc.server.model.combat.CombatHarmNature nature) {
        inflictAuxiliaryTrueDamage(hitter, target, damage, nature, HitSplat.TYPE_ARMOR_PROC);
    }
    private void inflictAuxiliaryTrueDamage(final Mob hitter, final Mob target, int damage, com.openrsc.server.model.combat.CombatHarmNature nature, final int presentationType) {
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		if (target.isPlayer()) {
			damage = ((Player) target).applyRobeDamageMitigation(damage);
		}
		if (damage <= 0) {
			return;
		}

		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			hitter, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			AUXILIARY_TRUE_DAMAGE_POLICY.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
			.eventId(getUUID())
			.style(CombatStyle.MELEE)
            .harmNature(nature)
			.hitSplatType(presentationType)
			.build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		if (target.isNpc() && hitter.isPlayer()) {
			((Npc) target).addCombatDamage(
				(Player) hitter, damageResult.getLegacyDamageDealt());
		}
		if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			onDeath(target, hitter);
		}
	}

	private void onDeath(final Mob killed, final Mob killer) {
		killed.setLastCombatState(CombatState.LOST);
		boolean secondary = killed != targetMob && FrostSpecter.usesCrescent(killer);
		if (!secondary) killer.setLastCombatState(CombatState.WON);
		killer.setKillType(KillType.COMBAT);
        Summoning.killCredit(killer).setKillType(KillType.COMBAT);
		killed.killedBy(killer);
		if (secondary) return;
		if (killer.isPlayer() && killer != attackerMob) {
			updateParty((Player) killer);
		}
		resetCombat();
	}

	private void applyChaosAmuletChainLightning(final Mob hitter, final Mob target, final int baseDamage) {
		if (!hitter.isPlayer() || baseDamage <= 0) {
			return;
		}
		ChaosChainLightningProc.tryApply((Player) hitter, target, baseDamage,
			combatRandom(), anchor -> selectChaosChainLightningTarget(
				(Player) hitter, anchor), (chainTarget, chainDamage) ->
				inflictChainLightningDamage(hitter, chainTarget, chainDamage));
	}

	private Mob selectChaosChainLightningTarget(final Player player,
			final Mob primaryTarget) {
		return ChainLightningTraversalPolicy.selectCombatant(
			player, primaryTarget, combatRandom());
	}

	private void inflictChainLightningDamage(final Mob hitter, final Mob target, final int damage) {
        if (hitter instanceof Player && target instanceof Player) {
            com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage((Player)hitter,hitter,(Player)target,damage,
                CombatStyle.MELEE,CHAIN_LIGHTNING_POLICY.getStableKey(),getUUID(),com.openrsc.server.model.combat.AttackRoll.normal(damage));
            return;
        }
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			hitter, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			CHAIN_LIGHTNING_POLICY.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
			.eventId(getUUID())
			.style(CombatStyle.MELEE)
			.hitSplatType(HitSplat.TYPE_ARMOR_PROC)
			.build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		if (target.isNpc() && hitter.isPlayer()) {
			((Npc) target).addCombatDamage(
				(Player) hitter, damageResult.getLegacyDamageDealt());
		}
		if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			onDeath(target, hitter);
		}
	}

	private void inflictMeleeJewelryRecoilDamage(final Mob source,
			final Mob target, final int damage) {
		inflictReflectedCombatDamage(
			source, target, damage, JEWELRY_RECOIL_POLICY);
	}

	private void inflictClericThornsDamage(final Mob source,
			final Mob target, final int damage) {
		inflictReflectedCombatDamage(
			source, target, damage, CLERIC_THORNS_POLICY);
	}

	private void inflictReflectedCombatDamage(final Mob source,
			final Mob target, final int damage,
			final SecondaryEffectPolicy effectPolicy) {
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
			source, target, DamageRequest.SourceCategory.OWNED_EFFECT,
			effectPolicy.getStableKey(), com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage))
			.eventId(getUUID())
			.style(CombatStyle.MELEE)
			.hitSplatType(effectPolicy == JEWELRY_RECOIL_POLICY
				? HitSplat.TYPE_RECOIL : HitSplat.TYPE_STANDARD)
			.build();
		final DamageResult damageResult = target.getWorld().getServer()
			.getResolvedDamageTransaction().apply(damageRequest);
		if (target.isNpc() && source.isPlayer()) {
			((Npc) target).addCombatDamage(
				(Player) source, damageResult.getLegacyDamageDealt());
		}
		if (target.isPlayer()) {
			ActionSender.sendStat((Player) target, Skill.HITS.id());
		}
		if (target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			onDeath(target, source);
		}
	}

	private void applyWeaponPoison(final Mob hitter, final Mob target, final int damage) {
        if (com.openrsc.server.model.combat.PlayerCombatSafety.blocks(hitter,target)) return;
		if (!hitter.isPlayer()) {
			return;
		}
		final Player player = (Player) hitter;
		player.removeAttribute("dragon_breath_armor_proc");
		if (damage <= 0) {
			return;
		}
		final Item weapon = player.getCarriedItems().getEquipment().get(EquipmentSlot.SLOT_MAINHAND.getIndex());
		final int poisonWeaponId = weapon == null ? -1 : weapon.getCatalogId();
		final int weaponMaxPower = PoisonPower.getWeaponMaxPoisonPower(poisonWeaponId);
		final int styleArmorMaxPower = player.getMeleePoisonArmorMaxPower();
		final int breathArmorMaxPower = player.getDragonBreathArmorMaxPoisonPower();
		final int armorMaxPower = styleArmorMaxPower + breathArmorMaxPower;
		final int totalMaxPower = weaponMaxPower + armorMaxPower;
		if (totalMaxPower <= 0) {
			return;
		}

		int appliedPoisonPower = 0;
		if (weaponMaxPower > 0 && PoisonProcChance.rollWeapon(player, target, poisonWeaponId)) {
			appliedPoisonPower = Math.max(appliedPoisonPower, PoisonPower.getWeaponAppliedPoisonPower(poisonWeaponId));
		}
		final boolean armorPoisonProc = styleArmorMaxPower > 0
			&& PoisonProcChance.rollArmor(player, target, "melee");
		if (armorPoisonProc) {
			appliedPoisonPower = Math.max(appliedPoisonPower, player.getMeleePoisonArmorAppliedPower());
			target.getUpdateFlags().setProjectile(new Projectile(player, target, Projectile.ACID_ARMOR_PROC));
		}
		final double breathProcChance = player.getDragonBreathArmorProcChance();
		if (breathProcChance > 0.0D && com.openrsc.server.model.combat.CombatLuck.roll(player,breathProcChance,combatRandom())) {
			appliedPoisonPower = Math.max(appliedPoisonPower,
				player.getDragonBreathArmorAppliedPoisonPower());
			player.setAttribute("dragon_breath_armor_proc",
				player.getDragonBreathArmorProcKey());
		}
		if (appliedPoisonPower <= 0) {
			return;
		}

			target.applyPoison(appliedPoisonPower, totalMaxPower, player);
		if (target.isNpc()) {
      player.message(
          "@gr3@You @gr2@have @gr1@poisioned @gr2@the " + ((Npc) target).getDef().name + "!");
		}
	}

    private int getAdjustedMeleeDelayTicks(final Mob hitter, final int baseDelayTicks) {
        return getAdjustedMeleePlan(hitter,baseDelayTicks).ticks;
    }
    private com.openrsc.server.content.Slow.Interval getAdjustedMeleePlan(final Mob hitter, final int baseDelayTicks) {
        if (com.openrsc.server.content.monsterslayer.SlayerRewardCombat.terrorDagger(hitter))
            return com.openrsc.server.content.Slow.plan(hitter,1);
        double effectiveDelay = baseDelayTicks / getCombatSpeedMultiplier(hitter);
        return com.openrsc.server.content.Slow.plan(hitter,Math.max(1,(int)Math.floor(effectiveDelay)));
    }

	private double getCombatSpeedMultiplier(final Mob hitter) {
		double multiplier = 1.0D;
		if (hitter.isPlayer()) {
			Player player = (Player) hitter;
			multiplier = getWeaponSpeedMultiplier(player) * player.getPotionAttackSpeedMultiplier() * player.getLeatherSetAttackSpeedMultiplier();
		}
		return multiplier;
	}

	private double getWeaponSpeedMultiplier(final Player player) {
		int weaponSpeed = player.getCarriedItems().getEquipment().getWeaponSpeed();
		double weaponMultiplier;
		switch (weaponSpeed) {
			case 1:
				// The normal 0.8 multiplier rounds back to three ticks. The flail needs four.
				weaponMultiplier = ShutenFlail.equipped(player) ? 0.75D : 0.8D;
				break;
			case 2:
				weaponMultiplier = 0.9D;
				break;
			case 4:
				weaponMultiplier = 1.1D;
				break;
			case 5:
				weaponMultiplier = 1.2D;
				break;
			case 3:
			default:
				weaponMultiplier = 1.0D;
				break;
		}
		return weaponMultiplier * player.getArmorSpeedMultiplier();
	}

	private void sendSound(final Player player, final Mob mob, final boolean damaged) {
		final String combatSound;
		if (mob.isPlayer() || DataConversions.inArray(Constants.ARMOR_NPCS, mob.getID())) {
			combatSound = damaged ? "combat2b" : "combat2a";
		} else if (mob.isNpc() && DataConversions.inArray(Constants.UNDEAD_NPCS, mob.getID())) {
			combatSound = damaged ? "combat3b" : "combat3a";
		} else {
			combatSound = damaged ? "combat1b" : "combat1a";
		}
		ActionSender.sendSound(player, combatSound);
	}

	private void updateParty(final Player player) {
		if (getWorld().getServer().getConfig().WANT_PARTIES && player.getParty() != null) {
			player.getParty().sendParty();
		}
	}

	public void resetCombat() {
		terminate(CombatEngagementTerminalReason.LEGACY_RESET, true);
	}

	public void resetCombat(final boolean resetAttackerState) {
		terminate(CombatEngagementTerminalReason.LEGACY_RESET,
			resetAttackerState);
	}

	public void terminate(final CombatEngagementTerminalReason reason,
			final boolean resetAttackerState) {
		if (attackerMob == null
			|| !attackerMob.isCurrentPvmMeleeEvent(this)) {
			stop();
			return;
		}
		attackerMob.clearPvmMeleeEventIfCurrent(this, reason);
		stop();
		if (resetAttackerState && attackerMob.isPlayer()) {
			((Player) attackerMob).resetAll();
		}
		if (attackerMob.isHostileToward(targetMob)) {
			attackerMob.clearHostility();
		}
		attackerMob.setHitsMade(0);
		if (attackerMob.getSprite() > 7) {
			attackerMob.setSprite(4);
			attackerMob.face(attackerMob.getX(), attackerMob.getY() - 1);
		}
		attackerMob.setCombatTimer();
		if (targetMob != null && targetMob.getOpponent() == attackerMob
			&& !targetStillHasOutgoingCombat()) {
			targetMob.setOpponent(null);
			if (targetMob.isHostileToward(attackerMob)) {
				targetMob.clearHostility();
			}
			targetMob.setHitsMade(0);
			if (targetMob.getCombatEvent() == null && targetMob.getPvmMeleeEvent() == null && targetMob.getSprite() > 7) {
				targetMob.setSprite(4);
				targetMob.face(targetMob.getX(), targetMob.getY() - 1);
			}
		}
	}

	private boolean targetStillHasOutgoingCombat() {
		return targetMob.getOutgoingCombatTarget() == attackerMob;
	}

	private GameRandom combatRandom() {
		return getWorld().getServer().getCombatRandom();
	}
}
