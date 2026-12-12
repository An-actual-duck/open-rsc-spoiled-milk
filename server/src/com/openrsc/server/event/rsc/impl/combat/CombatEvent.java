package com.openrsc.server.event.rsc.impl.combat;

import com.openrsc.server.constants.Constants;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.CorrosiveAura;
import com.openrsc.server.content.DivineGrace;
import com.openrsc.server.content.DivineRetribution;
import com.openrsc.server.content.ElderGreenDragonArmorEffect;
import com.openrsc.server.content.PoisonPower;
import com.openrsc.server.content.PoisonProcChance;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.content.TrueDefense;
import com.openrsc.server.content.cleric.runtime.ClericDirectCombatRuntime;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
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
import com.openrsc.server.model.combat.ElderGreenDragonArmorProc;
import com.openrsc.server.content.monsterslayer.MysticDragonArmor;
import com.openrsc.server.model.combat.ElementalSwordProc;
import com.openrsc.server.model.combat.HellsInfernoNpcSplash;
import com.openrsc.server.model.combat.InfernalFireProc;
import com.openrsc.server.model.combat.KingBlackDragonBreathFollowup;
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
import com.openrsc.server.runtime.ProductionGameRandom;
import com.openrsc.server.util.PidShuffler;
import com.openrsc.server.util.rsc.CombatEffectUtil;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.Formulae;

public class CombatEvent extends GameTickEvent {

	private static final SecondaryEffectPolicy AUXILIARY_MAGIC_DAMAGE_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_AUXILIARY_MAGIC;
	private static final SecondaryEffectPolicy AUXILIARY_TRUE_DAMAGE_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_AUXILIARY_TRUE;
	private static final SecondaryEffectPolicy FROSTBITE_REFLECTION_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_FROSTBITE_REFLECTION;
	private static final SecondaryEffectPolicy CLERIC_THORNS_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_CLERIC_THORNS;
	private static final SecondaryEffectPolicy JEWELRY_RECOIL_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_JEWELRY_RECOIL;
	private static final SecondaryEffectPolicy CHAIN_LIGHTNING_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_CHAIN_LIGHTNING;
	private static final SecondaryEffectPolicy DEATH_ROBE_OVERKILL_POLICY =
		SecondaryEffectPolicy.RECIPROCAL_MELEE_DEATH_ROBE_OVERKILL;
	private final Mob attackerMob, defenderMob;
	private int roundNumber = 0;
	boolean isPvPCombat = false;
	boolean forceTwoTickRounds = false;
	private double attackerDelayCarry = 0.0D;
	private double defenderDelayCarry = 0.0D;

	public CombatEvent(World world, Mob attacker, Mob defender) {
		super(world, null, 0, "Combat Event", DuplicationStrategy.ONE_PER_MOB);
		this.attackerMob = attacker;
		this.defenderMob = defender;
		//Reset retreat timers so it is possible to use spells if a retreating enemy attacks someone new before their timer expires.
		attackerMob.resetRanAwayTimer();
		defenderMob.resetRanAwayTimer();
		if (attackerMob.isPlayer() && defenderMob.isPlayer()) this.isPvPCombat = true;

		if (attackerMob.isNpc() && defenderMob.isPlayer()) forceTwoTickRounds = true;

		if (isPvPCombat) {
			//Dueling in RSC was always 2-2.
			if (((Player) attackerMob).getDuel().isDueling()) {
				forceTwoTickRounds = true;
			} else if (attackerMob.getConfig().SHUFFLE_PID_ORDER) {
				for (int curPid : PidShuffler.pidProcessingOrder) {
					Player p = getWorld().getPlayer(curPid);
					if (p == attackerMob) {
						//Attacker has lower PID, so we go to 2-2.
						forceTwoTickRounds = true;
						break;
					}
					if (p == defenderMob) {
						//Defender has lower PID, so this combat encounter is 3-1.
						break;
					}
				}
			} else {
				for (Player p : getWorld().getPlayers()) {
					if (p == attackerMob) {
						//Attacker has lower PID, so we go to 2-2.
						forceTwoTickRounds = true;
						break;
					}
					if (p == defenderMob) {
						//Defender has lower PID, so this combat encounter is 3-1.
						break;
					}
				}
			}
		}



		attacker.getWorld().getServer().getCombatScriptLoader().checkAndExecuteOnStartCombatScript(attacker, defender);
		if (attacker.isNpc()) {
			((Npc) attacker).setExecutedAggroScript(false);
		} else if (defender.isNpc()) {
			((Npc) defender).setExecutedAggroScript(false);
		}
	}

	private void onDeath(Mob killed, Mob killer) {

		/* Commented out useless codeblock. Can be put back if these plugins are implemented some day. 2021-03-05
		if (killer.isPlayer() && killed.isNpc()) {
			// this interface doesn't even exist anymore, so this code block is dead, never returns. 2021-03-05
			if (killed.getWorld().getServer().getPluginHandler().handlePlugin((Player)killer, "PlayerKilledNpc", new Object[]{((Player) killer), ((Npc) killed)})) {
				return;
			}
		} else if (killer.isPlayer() && killed.isPlayer()) {
			// no default action currently, so this code block is dead, never returns. 2021-03-05
			if (killed.getWorld().getServer().getPluginHandler().handlePlugin((Player)killer, "PlayerKilledPlayer", new Object[]{((Player) killer), ((Player) killed)})) {
				return;
			}
		}
		*/

		killed.setLastCombatState(CombatState.LOST);
		killer.setLastCombatState(CombatState.WON);

			if (!killed.getConfig().WANT_MYWORLD && killed.isPlayer() && killer.isPlayer()) {
				int[] skillsDist = new int[Skill.maxId(Skill.MELEE.name(), Skill.HITS.name()) + 1];

			Player playerKiller = (Player) killer;
			Player playerKilled = (Player) killed;

			int exp = Formulae.combatExperience(playerKilled);
				skillsDist[Skill.MELEE.id()] = 3;
				skillsDist[Skill.HITS.id()] = 1;
				playerKiller.incExp(skillsDist, exp, true);
			}

		// If `killed` is an NPC, xp distribution is handled by Npc.handleXpDistribution()

		killer.setKillType(KillType.COMBAT);
		killed.killedBy(killer);
		if (killer.isPlayer()) {
			updateParty((Player)killer);
		}
	}

	public final void run() {
		//In RSC combat against an NPC, the tick delay is dependent on if the defending mob is a player.
		//If it is, then the tick delay is always 2 ticks.
		//If it isn't, then there is a 3 tick delay after the attacker's round, and a 1 tick delay after the defender's round.
		//In PvP combat in the Wilderness, each combat encounter is assigned 3-1 or 2-2 tick cycles. This seems to be based on PID, based on footage before Jagex implemented PID shuffling in 2016.
		//In duels, combat was *always* 2-2.

		int delayTicks = 0;
		Mob hitter, target = null;

		if (roundNumber++ % 2 == 0) {
			hitter = attackerMob;
			target = defenderMob;
			delayTicks = 3;
		} else {
			hitter = defenderMob;
			target = attackerMob;
			delayTicks = 1;
		}

		if (forceTwoTickRounds) delayTicks = 2;
		setDelayTicks(getAdjustedMeleeDelayTicks(hitter, delayTicks));

		if (!combatCanContinue()) {
			hitter.setLastCombatState(CombatState.ERROR);
			target.setLastCombatState(CombatState.ERROR);
			resetCombat();
		} else {
            if (com.openrsc.server.content.npccombat.CanonicalNpcCombat.generic(hitter)) {
                Npc actor = (Npc) hitter;
                if (!com.openrsc.server.content.npccombat.CanonicalNpcCombat.ready(actor)) return;
                int range = com.openrsc.server.model.entity.npc.NpcCombatProfile.resolve(actor).getProjectileRange();
                boolean shot = actor.withinRange(target, range)
                    && com.openrsc.server.model.PathValidation.checkEnemyCombatProjectilePath(
                        getWorld(), actor.getWorldLocation(), target.getWorldLocation());
                boolean melee = actor.withinRange(target, 1)
                    && com.openrsc.server.model.PathValidation.checkAdjacentDistance(actor, target, true, false);
                if (com.openrsc.server.content.npccombat.CanonicalNpcCombat.select(actor, target, melee, shot)
                    != com.openrsc.server.model.combat.CombatStyle.MELEE) {
                    actor.getBehavior().tryCanonicalProjectileAttack(target);
                    return;
                }
            }
			if (com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(hitter)) {
				if (!hitter.withinRange(target, 1) || !com.openrsc.server.content.monsterslayer.NagaCombat.attackReady(hitter)) return;
			}
			if (com.openrsc.server.content.monsterslayer.DarkBeastCombat.tryAttack(hitter, target)) return;
			if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.recovering(hitter)) return;
			if (com.openrsc.server.content.monsterslayer.BloodveldCombat.isBloodveld(hitter)) {
				if (!hitter.withinRange(target, 1) || !com.openrsc.server.content.monsterslayer.BloodveldCombat.attackReady(hitter)) return;
			}
			hitter.faceCombat(target);
			if (com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(hitter)) {
				if (!hitter.withinRange(target, 1) || !com.openrsc.server.content.monsterslayer.BansheeCombat.attackReady(hitter)) return;
			}
			if (com.openrsc.server.content.monsterslayer.GiantFrogCombat.isFrog(hitter)
				|| com.openrsc.server.content.monsterslayer.SlayerCombatEffects.attacksBlocked(hitter)) return;

			if (hitter.isNpc() && ((Npc)hitter).getBehavior().shouldRetreat(((Npc)hitter)) && target.getHitsMade() >= 3) {
				//Authentically, retreating enemies retreat on their turn but before they do damage.
				((Npc)hitter).getBehavior().retreat();
				return;
			}
      if (!com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.attackReady(hitter)) {
        roundNumber--;
        setDelayTicks(1);
        return;
      }
      if (com.openrsc.server.content.monsterslayer.SlayerLeatherEffects.delayAttack(hitter, com.openrsc.server.content.Slow.Cadence.RECIPROCAL)) {
				roundNumber--; // Retry this hitter next tick instead of giving away its turn.
				setDelayTicks(1); return;
			}
			if (com.openrsc.server.content.monsterslayer.NagaCombat.isNaga(hitter))
				com.openrsc.server.content.monsterslayer.NagaCombat.recordAttack(hitter,
					com.openrsc.server.content.monsterslayer.NagaCombat.MELEE_TICKS);
			if (com.openrsc.server.content.monsterslayer.BloodveldCombat.isBloodveld(hitter))
				com.openrsc.server.content.monsterslayer.BloodveldCombat.recordAttack(hitter, 2);
			if (com.openrsc.server.content.monsterslayer.BansheeCombat.isBanshee(hitter))
				com.openrsc.server.content.monsterslayer.BansheeCombat.recordAttack(hitter, 2);

      // if(hitter.isNpc() && target.isPlayer() || target.isNpc() && hitter.isPlayer()) {
      final boolean attackSuppressed =
          com.openrsc.server.model.combat.AttackState.commitAttack(hitter, target).isSuppressed();
      com.openrsc.server.content.npccombat.CanonicalNpcCombat.committed(hitter, (int)getDelayTicks());
      com.openrsc.server.model.combat.AttackRoll primaryRoll =
          com.openrsc.server.model.combat.AttackRoll.normal(0);
			int damage;
      if (attackSuppressed) {
        damage = 0;
      } else if (getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
				damage = OSRSCombatFormula.Melee.doMeleeDamage(hitter, target);
			} else {
        primaryRoll = CombatFormula.rollMeleeDamage(hitter, target);
        damage = primaryRoll.getDamage();
			}
			if (hitter.isPlayer()) {
				damage = applyPlayerMeleeDamageBuff((Player) hitter, damage);
			}
			final Mob abyssalHitter = hitter;
			if (com.openrsc.server.content.monsterslayer.AbyssalDemonCombat.beforeMelee(
				hitter, target, attackSuppressed, (victim, hit) -> inflictDamage(abyssalHitter, victim, hit, false))) return;
			if (attackSuppressed) {
				damage = 0;
			}

			if(!com.openrsc.server.model.combat.NonCorporealState.blocks(hitter,target,com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL)) applyWeaponPoison(hitter, target, damage);
      final DamageResult primarySettlement=inflictDamage(hitter, target, damage, attackSuppressed, false, primaryRoll);
        final boolean effectsSuppressed=attackSuppressed
            || primarySettlement!=null && primarySettlement.isPvpSafetyBlocked();
        if(primarySettlement!=null && (primarySettlement.isNonCorporealBlocked()
            || primarySettlement.isPvpSafetyBlocked())) damage=0;
			if (com.openrsc.server.content.monsterslayer.NagaCombat.canOffhand(hitter, target, effectsSuppressed)) {
        com.openrsc.server.model.combat.AttackRoll offhandRoll =
            CombatFormula.rollOffhandMeleeDamage(hitter, target);
        inflictDamage(hitter, target, offhandRoll.getDamage(), false, true, offhandRoll);
			}
			com.openrsc.server.content.monsterslayer.CockatriceCombat.onMeleeSwing(hitter, target, effectsSuppressed);
			if (hitter.getSkills().getLevel(Skill.HITS.id()) <= 0) {
				return;
			}
      if (!effectsSuppressed) applyBearMaulSecondHit(hitter, target, damage);
			if (!effectsSuppressed && !getWorld().getServer().getConfig().OSRS_COMBAT_MELEE) {
				applyDragonWeaponBreathDamage(hitter, target);
				applyElementalSwordProc(hitter, target);
				applyDemonPitchforkHellBlazeProc(hitter, target, damage);
			}
			if(!effectsSuppressed) applyChaosAmuletChainLightning(hitter, target, damage);
			if (!effectsSuppressed && target.isPlayer()) {
				final Player targetPlayer = (Player) target;
				final double recoilChance = targetPlayer.getCarriedItems().getEquipment().getChaosRecoilChance();
				if (recoilChance > 0.0D) {
					final boolean recoilSuccess=com.openrsc.server.model.combat.CombatLuck.favorable(targetPlayer,recoilChance,()->DataConversions.getRandom().nextDouble(),()->DataConversions.getRandom().nextDouble()<recoilChance);
					final int divisor = targetPlayer.getCarriedItems().getEquipment().getChaosRecoilDamageDivisor();
					final int reflectedDamage = damage <= 0 ? 0 : Math.max(1, damage / divisor);
					final boolean proc = recoilSuccess;
					if (proc && reflectedDamage > 0) {
						inflictMeleeJewelryRecoilDamage(
							target, hitter, reflectedDamage);
					}
				}
			}
      hitter.consumeAttackBasedDebuffs();
			if (hitter.isPlayer()) {
				((Player) hitter).consumeLeatherSetAttackBuffs();
			}
		}
	}

	private void applyChaosAmuletChainLightning(final Mob hitter, final Mob target, final int baseDamage) {
		if (!hitter.isPlayer() || baseDamage <= 0) {
			return;
		}
		ChaosChainLightningProc.tryApply((Player) hitter, target, baseDamage,
			ProductionGameRandom.INSTANCE,
			anchor -> selectChaosChainLightningTarget((Player) hitter, anchor),
			(chainTarget, chainDamage) -> inflictChainLightningDamage(
				hitter, chainTarget, chainDamage));
	}

	private Mob selectChaosChainLightningTarget(final Player player,
			final Mob primaryTarget) {
		return ChainLightningTraversalPolicy.selectCombatant(
			player, primaryTarget, ProductionGameRandom.INSTANCE);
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
		final int poisonWeaponId = weapon == null || com.openrsc.server.content.coatings.BattleaxeCoatingCatalog.isCoated(weapon.getCatalogId()) ? -1 : weapon.getCatalogId();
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
		if (breathProcChance > 0.0D
				&& com.openrsc.server.model.combat.CombatLuck.favorable(player,breathProcChance,()->DataConversions.getRandom().nextDouble(),()->DataConversions.getRandom().nextDouble()<breathProcChance)) {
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

	private int getAdjustedMeleeDelayTicks(Mob hitter, int baseDelayTicks) {
		// Reciprocal PvP cadence is intentionally not a Slow consumer: its shared
		// timer would otherwise delay the opponent. PvM uses actor-owned events.
		if (com.openrsc.server.content.monsterslayer.SlayerRewardCombat.terrorDagger(hitter)) return 1;
		double multiplier = getCombatSpeedMultiplier(hitter);
		if (multiplier == 1.0D) {
			return baseDelayTicks;
		}

		double effectiveDelay = baseDelayTicks / multiplier;
		if (hitter == attackerMob) {
			effectiveDelay += attackerDelayCarry;
		} else if (hitter == defenderMob) {
			effectiveDelay += defenderDelayCarry;
		}

		int adjustedDelay = Math.max(1, (int) Math.floor(effectiveDelay));
		double carry = Math.max(0.0D, effectiveDelay - adjustedDelay);
		if (hitter == attackerMob) {
			attackerDelayCarry = carry;
		} else if (hitter == defenderMob) {
			defenderDelayCarry = carry;
		}
		return adjustedDelay;
	}

	private double getCombatSpeedMultiplier(Mob hitter) {
		double multiplier = 1.0D;
		if (hitter.isPlayer()) {
			Player player = (Player) hitter;
			multiplier = getWeaponSpeedMultiplier(player) * player.getPotionAttackSpeedMultiplier() * player.getLeatherSetAttackSpeedMultiplier();
		}
		return multiplier;
	}

	private double getWeaponSpeedMultiplier(Player player) {
		int weaponSpeed = player.getCarriedItems().getEquipment().getWeaponSpeed();
		double weaponMultiplier;
		switch (weaponSpeed) {
			case 1:
				weaponMultiplier = 0.8D;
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

	private void inflictDamage(final Mob hitter, final Mob target, int damage) {
		inflictDamage(hitter, target, damage, false);
	}

	private void inflictDamage(final Mob hitter, final Mob target, int damage, boolean attackSuppressed) {
		inflictDamage(hitter, target, damage, attackSuppressed, false);
	}

	private void inflictDamage(final Mob hitter, final Mob target, int damage, boolean attackSuppressed, boolean offhand) {
    inflictDamage(
        hitter,
        target,
        damage,
        attackSuppressed,
        offhand,
        com.openrsc.server.model.combat.AttackRoll.normal(damage));
  }

  private DamageResult inflictDamage(
      final Mob hitter,
      final Mob target,
      int damage,
      boolean attackSuppressed,
      boolean offhand,
      com.openrsc.server.model.combat.AttackRoll attackRoll) {
    final boolean committedSuppressed=attackSuppressed;
    final boolean magicalWail=com.openrsc.server.content.monsterslayer.BansheeCombat.usesWail(hitter,target);
    final boolean phaseBlocked=com.openrsc.server.model.combat.NonCorporealState.blocks(hitter,target,
        magicalWail?com.openrsc.server.model.combat.CombatHarmNature.MAGICAL:com.openrsc.server.model.combat.CombatHarmNature.NONMAGICAL);
    if(phaseBlocked)damage=0;
		if (!Summoning.canSummonAttack(hitter, target)) {
			return null;
		}
		if (!offhand) hitter.incHitsMade();
		damage = Summoning.applySummonOutgoingDamage(hitter, damage);

		if (target.isPlayer()) {
			Player targetPlayer = (Player) target;
			// side effects that may occur during combat (like poison) are regardless protect
			if (!attackSuppressed && !phaseBlocked) hitter.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatSideEffectScript(hitter, target);

			if (hitter.isNpc()) {
				// If the hitter is an NPC, we want to check and execute their combat script
				// However if the player has the paralyze prayer on, we just want to return
				// so that the NPC is stopped from damaging the player.
				if (!targetPlayer.getConfig().WANT_MYWORLD && targetPlayer.getPrayers().isPrayerActivated(Prayers.PARALYZE_MONSTER)) {
					return null;
				} else {
					hitter.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatScript(hitter, target);
				}
			}
		}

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

		// Reduce targets hits by supplied damage amount.
		int lastHits = target.getLevel(Skill.HITS.id());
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
                offhand
                    ? (com.openrsc.server.content.monsterslayer.TerrorDogCombat.isTerrorDog(hitter)
                        ? "terror-dog-feeding-frenzy"
                        : "naga-melee-offhand")
                    : "reciprocal-melee-primary",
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
		if (hitter.isPlayer()) {
			((Player) hitter).applyBloodAmuletLifesteal(damageDealt);
		}
		if (target.isPlayer() && hitter.isPlayer()) {
			DivineGrace.apply((Player) hitter, damageDealt);
		}
        if (!offhand) {
		final ClericDirectCombatRuntime.AfterDamage clericAfter =
			ClericDirectCombatRuntime.afterExistingLifesteal(hitter, target, damageResult.getActualDamage());
		if (clericAfter.getThornsDamage() > 0) {
			inflictClericThornsDamage(
				target, hitter, clericAfter.getThornsDamage());
		}
        }

		// Update players sound and party.
		if (target.isPlayer()) {
			sendSound((Player)target, hitter, damage > 0);
			ActionSender.sendStat((Player)target, Skill.HITS.id());
			updateParty((Player)target);
			if (hitter.getSkills().getLevel(Skill.HITS.id()) > 0) {
				CorrosiveAura.apply((Player) target, hitter, damageDealt);
				if (!offhand && !attackSuppressed
					&& com.openrsc.server.content.monsterslayer.SlayerRewardCombat.pendantHit(
						(Player)target, hitter, damageResult.getActualDamage())) onDeath(hitter, target);
				DivineRetribution.Result result = DivineRetribution.apply(
					(Player) target, hitter, damageDealt);
				if (result.killedAttacker()) {
					onDeath(hitter, target);
				}
			}
		}
		if (hitter.isPlayer()) {
			sendSound((Player)hitter, target, damage > 0);
			updateParty((Player)hitter);
		}

		if (target.getSkills().getLevel(Skill.HITS.id()) > 0) {

			// NPCs can run special combat scripts.
			// Custom: Ring of Life execution
			boolean ringOfLifeScript = false;
			if (target.isPlayer()) {
				Player player = (Player)target;
				ringOfLifeScript = !player.getDuel().isDuelActive() && player.checkRingOfLife(hitter);
			}
			if (target.isNpc() || ringOfLifeScript) {
				target.getWorld().getServer().getCombatScriptLoader().checkAndExecuteCombatScript(hitter, target);
			}
			if (!attackSuppressed) {
				int ice = MysticDragonArmor.strike(hitter, target, damageResult.getActualDamage());
				if (ice > 0) {
					inflictAuxiliaryTrueDamage(hitter, target, ice);
					if (target.killed || target.getLevel(Skill.HITS.id()) <= 0) return damageResult;
				}
				applyLeatherSetOnHitEffects(hitter, target, damage);
			}
		}

		// Mob has <= 0 hits.
		else {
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

	private void applyLeatherSetOnHitEffects(final Mob hitter, final Mob target, final int damage) {
		if (!hitter.isPlayer() || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final Player player = (Player) hitter;
		if (damage > 0) {
			player.applyElementalGiantMightDebuff(target);
		}
		OgreStaggeringBlowProc.tryApply(
			player, target, ProductionGameRandom.INSTANCE);
		BabyDragonSmokeProc.tryApply(
			player, target, ProductionGameRandom.INSTANCE);
		final int infernalMaxHit = player.getInfernalFireProcMaxHit();
		final int infernalPieces = player.getInfernalArmorPieceCount();
		final InfernalFireProc.Result infernal = InfernalFireProc.tryApply(player,
			target, ProductionGameRandom.INSTANCE,
			procDamage -> inflictAuxiliaryMagicDamage(hitter, target, procDamage),
			procDamageDealt -> applyHellsInfernoFollowup(player, target,
				infernalMaxHit, procDamageDealt));
		if (infernal.isConfigured()) {
      CombatEffectUtil.sendInfernalProcDebug(
          player,
          "pvp_melee",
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
          "pvp_melee",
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
		BlueDragonWaterProc.tryApply(player, target,
			ProductionGameRandom.INSTANCE,
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		EarthDragonSlowProc.tryApply(player, target,
			ProductionGameRandom.INSTANCE,
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		RedDragonFireProc.tryApply(player, target,
			ProductionGameRandom.INSTANCE,
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		final String dragonBreathProc = player.getAttribute("dragon_breath_armor_proc", "");
		if ("black".equals(dragonBreathProc) || "king_black".equals(dragonBreathProc)) {
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.DRAGON_BREATH));
		}
		BlackDragonBreathFollowup.tryApply(player, dragonBreathProc,
			ProductionGameRandom.INSTANCE,
			procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		KingBlackDragonBreathFollowup.tryApply(player, target, dragonBreathProc,
			ProductionGameRandom.INSTANCE, procDamage -> inflictAuxiliaryTrueDamage(
				hitter, target, procDamage,com.openrsc.server.model.combat.CombatHarmNature.MAGICAL));
		ElderGreenDragonArmorProc.tryApply(player, damage,
			ProductionGameRandom.INSTANCE, procDamage ->
				ElderGreenDragonArmorEffect.applyProc(player, target, procDamage));
	}

	private void applyHellsInfernoFollowup(final Player player, final Mob target,
			final int maxHit, final int primaryDamageDealt) {
		if (maxHit != CombatEffectUtil.HELLS_INFERNO_MAX_HIT) {
			return;
		}
		if (target.isNpc()) {
			applyHellsInfernoSplash(player, (Npc) target, primaryDamageDealt);
		} else if (target.isPlayer()) {
			applyHellsInfernoPvpSplash(player, (Player) target, primaryDamageDealt);
		}
	}

	private void applyHellsInfernoSplash(final Player player, final Npc primaryTarget,
			final int primaryDamageDealt) {
		HellsInfernoNpcSplash.apply(player, primaryTarget, primaryDamageDealt,
			(npc, splashDamage) -> inflictAuxiliaryMagicDamage(player, npc, splashDamage));
	}

	private void applyHellsInfernoPvpSplash(final Player player, final Player primaryTarget,
			final int primaryDamageDealt) {
		final int splashDamage = CombatEffectUtil.hellsInfernoSplashDamage(primaryDamageDealt);
		if (splashDamage <= 0) {
			return;
		}
		for (Player target : CombatEffectUtil.findPlayerOwnedPvpSplashTargets(player, primaryTarget,
			CombatEffectUtil.HELLS_INFERNO_SPLASH_RADIUS)) {
			applyHellsInfernoSplashDamage(player, target, splashDamage);
		}
	}

	private void applyHellsInfernoSplashDamage(final Player player, final Mob target,
			final int splashDamage) {
		target.getUpdateFlags().setCombatEffect(new CombatEffect(target, CombatEffect.HELLS_INFERNO));
		inflictAuxiliaryMagicDamage(player, target, splashDamage);
	}

	private int applyPlayerMeleeDamageBuff(final Player player, final int damage) {
		return PlayerMeleeDamageBuff.apply(player, damage);
	}

	private void applyBearMaulSecondHit(final Mob hitter, final Mob target, final int damage) {
		BearMaulSecondHit.tryApply(hitter, target, damage,
			procDamage -> inflictAuxiliaryTrueDamage(hitter, target, procDamage));
	}

	private void applyDragonWeaponBreathDamage(final Mob hitter, final Mob target) {
		DragonMeleeBreathFollowup.tryApply(hitter, target,
			ProductionGameRandom.INSTANCE,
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

	// Players in combat with an NPC will receive unique NPC
	// sounds dependent on npc type. Against Player is always combat2
	private void sendSound(Player player, Mob mob, boolean damaged) {
		String combatSound;
		boolean isNpc = mob.isNpc();
		boolean isPlayer = mob.isPlayer();
		if (isPlayer || DataConversions.inArray(Constants.ARMOR_NPCS, ((Npc)mob).getID())) {
			combatSound = damaged ? "combat2b" : "combat2a";
		} else if (isNpc && DataConversions.inArray(Constants.UNDEAD_NPCS, ((Npc)mob).getID())) {
			combatSound = damaged ? "combat3b" : "combat3a";
		} else {
			combatSound = damaged ? "combat1b" : "combat1a";
		}

		ActionSender.sendSound(player, combatSound);
	}

	private void updateParty(Player player) {
		if (getWorld().getServer().getConfig().WANT_PARTIES) {
			if(player.getParty() != null){
				player.getParty().sendParty();
			}
		}
	}

	public void resetCombat() {
		terminate(CombatEngagementTerminalReason.LEGACY_RESET);
	}

	public void terminate(final CombatEngagementTerminalReason reason) {
		final boolean attackerCurrent = attackerMob != null
			&& attackerMob.isCurrentCombatEvent(this);
		final boolean defenderCurrent = defenderMob != null
			&& defenderMob.isCurrentCombatEvent(this);
		if (!attackerCurrent && !defenderCurrent) {
			stop();
			return;
		}
		final boolean wasRunning = running;
		if (attackerCurrent) {
			attackerMob.clearCombatEventIfCurrent(this, reason);
		}
		if (defenderCurrent) {
			defenderMob.clearCombatEventIfCurrent(this, reason);
		}
		stop();
		if (defenderCurrent) {
			cleanupParticipant(defenderMob, wasRunning);
		}
		if (attackerCurrent) {
			cleanupParticipant(attackerMob, wasRunning);
		}
	}

	private void cleanupParticipant(final Mob participant,
			final boolean resetPlayerState) {
		if (resetPlayerState && participant.isPlayer()) {
			((Player) participant).resetAll();
		}
		participant.setHitsMade(0);
		if (participant.getSprite() > 7) {
			participant.setSprite(4);
			participant.face(participant.getX(), participant.getY() - 1);
		}
		if (resetPlayerState) {
			participant.setCombatTimer();
		}
	}

	private boolean combatCanContinue() {
		if (!attackerMob.isCurrentCombatEvent(this)
			|| !defenderMob.isCurrentCombatEvent(this)) {
			return false;
		}
		boolean removed = attackerMob.isRemoved() || defenderMob.isRemoved();
		boolean nextToVictim = attackerMob.getLocation().equals(defenderMob.getLocation());
		if (defenderMob.isNpc() && attackerMob.isNpc()) {
			return !removed && nextToVictim && running;
		}
		boolean bothLoggedIn = (attackerMob.isPlayer() && ((Player) attackerMob).loggedIn())
			|| (defenderMob.isPlayer() && ((Player) defenderMob).loggedIn());
		boolean respawning = (attackerMob.isNpc() && ((Npc)attackerMob).isRespawning())
			|| (defenderMob.isNpc() && ((Npc)defenderMob).isRespawning());
		return bothLoggedIn && !removed && !respawning && nextToVictim && running;
	}

	public Mob getAttacker() {
		return attackerMob;
	}

	public Mob getVictim() {
		return defenderMob;
	}

}
