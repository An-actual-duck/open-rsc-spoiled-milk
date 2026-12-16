package com.openrsc.server.net.rsc.handlers;

import com.openrsc.server.constants.Constants;
import com.openrsc.server.constants.IronmanMode;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Quests;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.SpellDamages;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.FoundryDragonSmeltingCost;
import com.openrsc.server.content.RuneCostPreservation;
import com.openrsc.server.content.SkillCapes;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.database.impl.mysql.queries.logging.GenericLog;
import com.openrsc.server.event.MiniEvent;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.event.rsc.impl.ObjectRemover;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.event.rsc.impl.projectile.CustomProjectileEvent;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.event.rsc.impl.projectile.RangeUtils;
import com.openrsc.server.external.Gauntlets;
import com.openrsc.server.external.ItemSmeltingDef;
import com.openrsc.server.external.ReqOreDef;
import com.openrsc.server.external.SpellDef;
import com.openrsc.server.model.PathValidation;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.action.ActionType;
import com.openrsc.server.model.action.WalkToMobAction;
import com.openrsc.server.model.combat.AttackIntent;
import com.openrsc.server.model.combat.AttackTransactionResult;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.combat.DamageResult;
import com.openrsc.server.model.combat.PlayerAttackTransaction;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.combat.ProjectileResourceLedger;
import com.openrsc.server.model.combat.SecondaryEffectPolicy;
import com.openrsc.server.model.action.WalkToPointAction;
import com.openrsc.server.model.container.Equipment;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.EntityType;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcInteraction;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.ChatMessage;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.entity.update.Projectile;
import com.openrsc.server.model.states.CombatState;
import com.openrsc.server.model.struct.UnequipRequest;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.PayloadProcessor;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.struct.incoming.SpellStruct;
import com.openrsc.server.plugins.SpellFailureException;
import com.openrsc.server.plugins.triggers.SpellInvTrigger;
import com.openrsc.server.plugins.triggers.SpellLocTrigger;
import com.openrsc.server.plugins.triggers.SpellNpcTrigger;
import com.openrsc.server.plugins.triggers.SpellPlayerTrigger;
import com.openrsc.server.util.rsc.CertUtil;
import com.openrsc.server.util.rsc.CombatEffectUtil;
import com.openrsc.server.util.rsc.DataConversions;
import com.openrsc.server.util.rsc.Formulae;
import com.openrsc.server.util.rsc.MessageType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.openrsc.server.plugins.Functions.delay;
import static com.openrsc.server.plugins.Functions.getCurrentLevel;
import static com.openrsc.server.plugins.Functions.inArray;
import static com.openrsc.server.plugins.Functions.isNormalLevel;
import static com.openrsc.server.plugins.Functions.mes;
import static com.openrsc.server.plugins.Functions.npcsay;

public class SpellHandler implements PayloadProcessor<SpellStruct, OpcodeIn> {

	private static final String AMULET = "amulet";
	private static final String RING = "ring";
	private static final String NECKLACE = "necklace";
	private static final String CROWN = "crown";
	private static final String DEFAULT = "";
	private static final String HEAL_SPELL_ACTIVE_KEY = "heal_spell_active";
	private static final int HEAL_SPELL_PULSES = 3;
	private static final int HEAL_SPELL_INTERVAL_MS = 3000;
	private static final int LESSER_HEAL_POWER_PER_PULSE = 60;
	private static final int TELEPORT_CHARGE_MS = 5000;

	/**
	 * The asynchronous logger.
	 */
	private static final Logger LOGGER = LogManager.getLogger();

	private static boolean shouldMagicDebug(final Player player) {
		return false;
	}

	private static String describeMob(final Mob mob) {
		if (mob == null) {
			return "none";
		}
		if (mob.isNpc()) {
			Npc npc = (Npc) mob;
			return "npc:" + npc.getID() + ":" + npc.getDef().getName() + "#" + npc.getIndex();
		}
		if (mob.isPlayer()) {
			return "player:" + ((Player) mob).getUsername() + "#" + mob.getIndex();
		}
		return "mob:" + mob.getID() + "#" + mob.getIndex();
	}

	private static String describeSpell(final Spells spellEnum, final SpellDef spell) {
		if (spell == null) {
			return String.valueOf(spellEnum);
		}
		return spellEnum + ":" + spell.getName() + ":type=" + spell.getSpellType() + ":req=" + spell.getReqLevel();
	}

	private static void magicDebug(final Player player, final String message) {
	}

	private static int getMagicId(Player player, SpellDef spell) {
		return SpellValidationRules.magicSkillId(
			player.getConfig().DIVIDED_GOOD_EVIL, spell.isEvil());
	}

	private static boolean canCast(Player player) {
		// Retro RSC mechanic, could rapid cast spells
		if (!player.castTimer(player.getConfig().RAPID_CAST_SPELLS)) {
			// spell timer audited, see #3199 or `flying sno/flying sno (originals only)/penuslarge1/07-11-2018 16.12.51 autocast magic on some guards for 2 hours`
			player.message("You need to wait " + player.getSpellWait() + " seconds before you can cast another spell");
			player.resetPath();
			return false;
		}
		return true;
	}

	/**
	 * Checks if player can cast spell
	 * @param player
	 * @param spell
	 * @param rollMagicCape
	 * @return The set of required runes that would be consumed or null if the next cast should be free due to Magic Cape
	 * @throws SpellFailureException when player lacks the required runes to cast spell
	 */
	public static Set<Entry<Integer, Integer>> checkSpellRunes(Player player, SpellDef spell, boolean rollMagicCape) throws SpellFailureException {
        return checkSpellRunes(player,spell,rollMagicCape,false);
    }
    private static Set<Entry<Integer,Integer>> checkSpellRunes(Player player,SpellDef spell,boolean rollMagicCape,boolean combatLuck) throws SpellFailureException {
		if (rollMagicCape && (combatLuck?SkillCapes.shouldActivateForCombat(player,ItemId.MAGIC_CAPE):SkillCapes.shouldActivate(player,ItemId.MAGIC_CAPE))) {
			player.message("You manage to cast the spell without using any runes");
			return null;
		}
		Set<Entry<Integer, Integer>> runesToConsume = new HashSet<>();

		for (Entry<Integer, Integer> e : spell.getRunesRequired()) {
			int availableRunes = player.getCarriedItems().getInventory().countId(e.getKey());
			if (availableRunes < e.getValue()) {
				player.setSuspiciousPlayer(true, "player not all reagents for spell");
				magicDebug(player, "runes_missing spell=" + spell.getName() + " rune=" + e.getKey()
					+ " need=" + e.getValue() + " have=" + availableRunes);
				player.message("You don't have all the reagents you need for this spell");
				throw new SpellFailureException("Player does not have all the reagents you need for this spell");
			}
			int amountToConsume = e.getValue();
			double preservationChance = getRuneNegationChance(player, e.getKey());
			if (preservationChance > 0.0D && (combatLuck?com.openrsc.server.model.combat.CombatLuck.favorable(player,preservationChance,()->DataConversions.getRandom().nextDouble(),()->DataConversions.getRandom().nextDouble()<preservationChance):DataConversions.getRandom().nextDouble()<preservationChance)) {
				amountToConsume = 0;
			}
			if (amountToConsume > 0) {
				runesToConsume.add(new AbstractMap.SimpleEntry<>(e.getKey(), amountToConsume));
			}
		}
		return runesToConsume;
	}

	public static boolean isAutoCastableSpell(Player player, Spells spellEnum, boolean message) {
		SpellDef spell = spellEnum == null
			? null
			: player.getWorld().getServer().getEntityHandler().getSpellDef(spellEnum);
		boolean memberWorld = spell == null || player.getConfig().MEMBER_WORLD;
		SpellValidationRules.AutoCastRejection rejection = SpellValidationRules.validateAutoCast(
			spellEnum,
			spell != null,
			spell == null ? -1 : spell.getSpellType(),
			spell != null && spell.isMembers(),
			memberWorld,
			spell == null ? 0 : player.getSkills().getLevel(getMagicId(player, spell)),
			spell == null ? 0 : spell.getReqLevel());
		if (message) {
			switch (rejection) {
				case MISSING_SELECTION:
					player.message("That spell cannot be auto-cast");
					break;
				case NON_COMBAT:
					player.message("Only combat spells can be auto-cast");
					break;
				case MEMBERS_ONLY:
					player.message("You need to login to a members world to use this spell");
					break;
				case LEVEL_TOO_LOW:
					player.message("Your magic ability is not high enough for this spell.");
					break;
				default:
					break;
			}
		}
		return rejection == SpellValidationRules.AutoCastRejection.NONE;
	}

	public static boolean hasRequiredRunesForAutoCast(Player player, SpellDef spell) {
		for (Entry<Integer, Integer> e : spell.getRunesRequired()) {
			if (player.getCarriedItems().getInventory().countId(e.getKey()) < e.getValue()) {
				return false;
			}
		}
		return true;
	}

	public static void queueAutoCastCombatSpell(final Player player, final Mob affectedMob, final Spells spellEnum) {
		new SpellHandler().queueAutoCastCombatSpellInternal(player, affectedMob, spellEnum);
	}

	private void queueAutoCastCombatSpellInternal(final Player player, final Mob affectedMob, final Spells spellEnum) {
		if (player == null || affectedMob == null || affectedMob.isRemoved()) {
			return;
		}
		if ((player.isBusy() && !player.inCombat()) || player.isRanging()) {
			return;
		}
		if (!canCast(player) || !player.combatCastTimer(player.getConfig().RAPID_CAST_SPELLS)) {
			return;
		}
		OpcodeIn opcode = affectedMob.isPlayer() ? OpcodeIn.PLAYER_CAST_PVP : OpcodeIn.CAST_ON_NPC;
		SpellDef spell = spellSanityChecks(spellEnum, player, opcode);
		if (spell == null || spell.getSpellType() != 2) {
			return;
		}
		if (!spellSuccessCheck(player, spell)) {
			return;
		}
		player.resetAllExceptDueling();
		if (affectedMob.isPlayer()) {
			if (checkCastOnPlayer(player, (Player) affectedMob, spellEnum)) {
				return;
			}
		} else if (affectedMob.isNpc()) {
			if (checkCastOnNpc(player, (Npc) affectedMob, spell)) {
				return;
			}
		}
		handleMobCast(player, affectedMob, spellEnum, spell.getSpellType(), false);
	}

	private static double getRuneNegationChance(final Player player, final int runeId) {
		return RuneCostPreservation.getChance(player, runeId);
	}

	private static Item getEquippedNecklace(Player player) {
		if (player.getConfig().WANT_EQUIPMENT_TAB) {
			return player.getCarriedItems().getEquipment().getNeckItem();
		}
		synchronized (player.getCarriedItems().getInventory().getItems()) {
			for (Item item : player.getCarriedItems().getInventory().getItems()) {
				if (item.isWielded()
					&& item.getDef(player.getWorld()).getWieldPosition() == Equipment.EquipmentSlot.SLOT_NECK.getIndex()) {
					return item;
				}
			}
		}
		return null;
	}

	private static Item getEquippedRing(Player player) {
		if (player.getConfig().WANT_EQUIPMENT_TAB) {
			return player.getCarriedItems().getEquipment().getRingItem();
		}
		synchronized (player.getCarriedItems().getInventory().getItems()) {
			for (Item item : player.getCarriedItems().getInventory().getItems()) {
				if (item.isWielded()
					&& item.getDef(player.getWorld()).getWieldPosition() == Equipment.EquipmentSlot.SLOT_RING.getIndex()) {
					return item;
				}
			}
		}
		return null;
	}

	private static double applyElementalRingDamageBonus(Player player, Spells spellEnum, double baseMax) {
		return baseMax;
	}

	public static boolean checkAndRemoveRunes(Player player, SpellDef spell) {
		// check also against magic cape activation
		return checkAndRemoveRunes(player, spell, null);
	}

	public static boolean checkAndRemoveRunes(Player player, SpellDef spell, Boolean magicCapeActivated) {
		if (magicCapeActivated == null || !magicCapeActivated) {
			try {
				Set<Entry<Integer, Integer>> runesToConsume = checkSpellRunes(player, spell, magicCapeActivated == null);
				if (runesToConsume != null) {
					// remove now all the runes needed to be consumed
					for (Entry<Integer, Integer> r : runesToConsume) {
						player.getCarriedItems().remove(new Item(r.getKey(), r.getValue()));
					}
				}
			} catch (SpellFailureException re) {
				// cape did not activate and
				// player does not have all runes
				// message already displayed in checkSpellRunes
				return false;
			}
		}

		return true;
	}

    /** Called only after the selected damaging spell's own target/staff/quest admission. */
    private static ProjectileResourceLedger consumeCombatAttackRunes(final Player player,
            final SpellDef spell, final Spells spellEnum, final Boolean capeActivated,
            final ProjectileLaunchSpecification.Producer producer) {
        if (!Boolean.TRUE.equals(capeActivated) && !hasRequiredRunesForAutoCast(player,spell)) {
            // Existing failure message/ledger behavior, before any extra-delay token is latched.
            return consumeProjectileSpellRunes(player,spell,capeActivated,producer);
        }
        if (SpellClassification.isDamagingAttack(spellEnum)
                && com.openrsc.server.content.monsterslayer.SlayerLeatherEffects.delayAttack(
                    player,com.openrsc.server.content.Slow.Cadence.MAGIC)) return null;
        return consumeProjectileSpellRunes(player,spell,capeActivated,producer);
    }

	private static ProjectileResourceLedger consumeProjectileSpellRunes(
			final Player player, final SpellDef spell,
			final Boolean magicCapeActivated,
			final ProjectileLaunchSpecification.Producer producer) {
		final ProjectileResourceLedger resourceLedger =
			ProjectileResourceLedger.trackedLaunch(producer);
		final Set<Entry<Integer, Integer>> runesToConsume;
		if (Boolean.TRUE.equals(magicCapeActivated)) {
			runesToConsume = null;
		} else {
			try {
				runesToConsume = checkSpellRunes(
					player, spell, magicCapeActivated == null,
                        producer.getKind()==com.openrsc.server.model.combat.ProjectileLaunchSnapshot.Kind.DAMAGING);
			} catch (SpellFailureException failure) {
				return null;
			}
		}

		final Map<Integer, Integer> plannedRemoval =
			new LinkedHashMap<Integer, Integer>();
		if (runesToConsume != null) {
			for (Entry<Integer, Integer> rune : runesToConsume) {
				plannedRemoval.put(rune.getKey(), rune.getValue());
			}
		}
		final Map<Integer, Integer> countsBefore =
			new LinkedHashMap<Integer, Integer>();
		for (Entry<Integer, Integer> rune : spell.getRunesRequired()) {
			countsBefore.put(rune.getKey(), player.getCarriedItems()
				.getInventory().countId(rune.getKey()));
		}
		if (runesToConsume != null) {
			for (Entry<Integer, Integer> rune : runesToConsume) {
				player.getCarriedItems().remove(
					new Item(rune.getKey(), rune.getValue()));
			}
		}

		for (Entry<Integer, Integer> rune : spell.getRunesRequired()) {
			final int before = countsBefore.get(rune.getKey()).intValue();
			final int after = player.getCarriedItems().getInventory()
				.countId(rune.getKey());
			final int removed = Math.max(0, before - after);
			final int planned = plannedRemoval.containsKey(rune.getKey())
				? plannedRemoval.get(rune.getKey()).intValue() : 0;
			final ProjectileResourceLedger.Preservation preservation;
			if (runesToConsume == null) {
				preservation = ProjectileResourceLedger.Preservation.MAGIC_CAPE;
			} else if (planned == 0) {
				preservation =
					ProjectileResourceLedger.Preservation.EQUIPMENT_EFFECT;
			} else if (removed < rune.getValue()) {
				preservation = ProjectileResourceLedger.Preservation
					.REMOVAL_FAILED_COMPATIBILITY;
			} else {
				preservation = ProjectileResourceLedger.Preservation.NONE;
			}
			resourceLedger.recordItemCost(rune.getKey(), rune.getValue(),
				removed, ProjectileResourceLedger.ItemSource.INVENTORY,
				preservation);
		}
		return resourceLedger;
	}

	private static void completeProjectileSpellResources(
			final ProjectileResourceLedger resourceLedger,
			final Player player, final SpellDef spell,
			final int experienceBefore, final boolean giveExperience) {
		final int skillId = getMagicId(player, spell);
		resourceLedger.recordExperience(skillId,
			giveExperience ? spell.getExp() : 0,
			player.getSkills().getExperience(skillId) - experienceBefore,
			ProjectileResourceLedger.ExperienceBasis.MAGIC_BASE_CAST);
		resourceLedger.seal();
	}

	// Check all prohibiting factors that would prevent spell from being cast
	// If all good, return correct spell
	private SpellDef spellSanityChecks(Spells spellEnum, Player player, OpcodeIn opcode) {
		SpellDef spell = spellEnum == null
			? null
			: player.getWorld().getServer().getEntityHandler().getSpellDef(spellEnum);
		int currentMagicLevel = spell == null
			? 0
			: player.getSkills().getLevel(getMagicId(player, spell));
		boolean memberWorld = spell == null || player.getConfig().MEMBER_WORLD;
		SpellValidationRules.CastDefinitionRejection definitionRejection =
			SpellValidationRules.validateDefinition(
				spellEnum,
				spell != null,
				spell != null && spell.isMembers(),
				memberWorld,
				currentMagicLevel,
				spell == null ? 0 : spell.getReqLevel());
		switch (definitionRejection) {
			case MISSING_SELECTION:
			case MISSING_DEFINITION:
				magicDebug(player, "sanity_reject reason=missing_spell opcode=" + opcode + " enum=" + spellEnum);
				return null;
			case MEMBERS_ONLY:
				magicDebug(player, "sanity_reject reason=members spell=" + describeSpell(spellEnum, spell));
				player.message("You need to login to a members world to use this spell");
				player.resetPath();
				return null;
			case LEVEL_TOO_LOW:
				magicDebug(player, "sanity_reject reason=level spell=" + describeSpell(spellEnum, spell)
					+ " current=" + currentMagicLevel);
				player.setSuspiciousPlayer(true, "player magic ability not high enough");
				player.message("Your magic ability is not high enough for this spell.");
				player.resetPath();
				return null;
			default:
				break;
		}

		// Services.lookup(DatabaseManager.class).addQuery(new
		// GenericLog(player.getUsername() + " tried to cast spell 49 at " +
		// player.getLocation()));

		// Ensure player is allowed to teleport.
		if (SpellValidationRules.requiresTeleportValidation(opcode, spell.getSpellType(), spellEnum)
			&& !canTeleport(player, spell, spellEnum)) {
			magicDebug(player, "sanity_reject reason=teleport spell=" + describeSpell(spellEnum, spell));
			return null;
		}

		// You can't cast on things other than your opponent, while in a duel.
		if (SpellValidationRules.isDuelActionBlocked(opcode, player.getDuel().isDuelActive())) {
			magicDebug(player, "sanity_reject reason=duel spell=" + describeSpell(spellEnum, spell));
			player.message("You can't do that during a duel!");
			return null;
		}

		if (SpellClassification.isMobCastOpcode(opcode)) {
			magicDebug(player, "sanity_ok opcode=" + opcode + " spell=" + describeSpell(spellEnum, spell));
		}
		return spell;
	}

	private boolean spellSuccessCheck(Player player, SpellDef spell) {
		return true;
	}

	private static boolean isOffensiveSpell(Player player, Spells spell) {
		SpellDef definition = spell == null ? null : player.getWorld().getServer().getEntityHandler().getSpellDef(spell);
		return definition != null && definition.getSpellType() == 2;
	}

	public void process(SpellStruct payload, Player player) throws Exception {
		OpcodeIn opcode = payload.getOpcode();
		if (SpellClassification.isMobCastOpcode(opcode)) {
			magicDebug(player, "packet_recv opcode=" + opcode + " spell=" + payload.spell
				+ " targetIndex=" + payload.targetIndex + " busy=" + player.isBusy()
				+ " inCombat=" + player.inCombat() + " ranging=" + player.isRanging()
				+ " customClient=" + player.isUsingCustomClient());
		}
		if ((player.isBusy() && !player.inCombat()) || player.isRanging()) {
			if (SpellClassification.isMobCastOpcode(opcode)) {
				magicDebug(player, "packet_reject reason=busy_or_ranging busy=" + player.isBusy()
					+ " inCombat=" + player.inCombat() + " ranging=" + player.isRanging());
			}
			return;
		}
		if (!SpellClassification.isHealSpell(payload.spell) && (!canCast(player)
			|| (opcode == OpcodeIn.CAST_ON_NPC || opcode == OpcodeIn.PLAYER_CAST_PVP)
				&& isOffensiveSpell(player, payload.spell)
				&& !player.combatCastTimer(player.getConfig().RAPID_CAST_SPELLS))) {
			if (SpellClassification.isMobCastOpcode(opcode)) {
				magicDebug(player, "packet_reject reason=cast_timer wait=" + player.getSpellWait());
			}
			return;
		}

		if (opcode == null) {
			magicDebug(player, "packet_reject reason=null_opcode spell=" + payload.spell);
			return;
		}

		if (opcode == OpcodeIn.PLAYER_CAST_PVP && !player.getConfig().WANT_PVP) {
			player.message(player.getConfig().WANT_MYWORLD
				? "This is a PvM-only world"
				: "You can't attack other players on this world");
			player.resetPath();
			return;
		}

		if (opcode == OpcodeIn.CAST_ON_INVENTORY_ITEM
			&& (player.getTrade().isTradeActive() || (player.getDuel().isDuelActive() && !player.inCombat()))) {
			// prevent of changing inventory items via magic during trade & duels windows
			return;
		}

		final Mob selfHealRetaliationTarget = getSelfHealRetaliationTarget(player, payload);
		if (!SpellClassification.isMobCastOpcode(opcode)) {
			player.resetAllExceptDueling();
		}

		if (!player.isUsingCustomClient()) {
			//int idx = Constants.spellMap.getOrDefault(payload.spell, 0);
			SpellDef spell;

			switch (opcode) {
				case CAST_ON_SELF:
					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					if (spell.getSpellType() == 0 && SpellClassification.isTeleportSpell(payload.spell)) {
						handleTeleport(player, spell, payload.spell);
						return;
					} else if (SpellClassification.isHealSpell(payload.spell)) {
						handleHeal(player, spell, payload.spell, selfHealRetaliationTarget);
						return;
					} else if (SpellClassification.isBoostSpell(payload.spell)) {
						handleBoost(player, spell, payload.spell);
						return;
					}
					handleGroundCast(player, spell, payload.spell);
					break;
				case PLAYER_CAST_PVP:
					Player affectedPlayer = player.getWorld().getPlayer(payload.targetIndex);

					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}

					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					if (spell.getSpellType() == 1 || spell.getSpellType() == 2) {

						if (affectedPlayer == null) {
							player.resetPath();
							return;
						}

						if (checkCastOnPlayer(player, affectedPlayer, payload.spell)) return;

						handleMobCast(player, affectedPlayer, payload.spell, spell.getSpellType());
					}
					break;
				case CAST_ON_NPC:
					Npc affectedNpc = player.getWorld().getNpc(payload.targetIndex);

					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					if (spell.getSpellType() == 2) {

						if (affectedNpc == null) {
							magicDebug(player, "npc_cast_reject reason=missing_target targetIndex=" + payload.targetIndex
								+ " spell=" + describeSpell(payload.spell, spell));
							player.resetPath();
							return;
						}

						magicDebug(player, "npc_cast_target_ok target=" + describeMob(affectedNpc)
							+ " spell=" + describeSpell(payload.spell, spell));

						if (checkCastOnNpc(player, affectedNpc, spell)) {
							magicDebug(player, "npc_cast_reject reason=plugin_or_special_handled target=" + describeMob(affectedNpc)
								+ " spell=" + describeSpell(payload.spell, spell));
							return;
						}

						handleMobCast(player, affectedNpc, payload.spell, spell.getSpellType());
					} else {
						magicDebug(player, "npc_cast_reject reason=wrong_spell_type spell="
							+ describeSpell(payload.spell, spell));
					}
					break;
				case CAST_ON_INVENTORY_ITEM:
					// Have to throw in ugly exceptions for curse and enfeeble
					boolean runecraft = player.getConfig().WANT_RUNECRAFT;

					int invIndex = payload.targetIndex;
					Item item = player.getCarriedItems().getInventory().get(invIndex);

					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					if (spell.getSpellType() == 3
						|| (runecraft && (payload.spell == Spells.CURSE || payload.spell == Spells.ENFEEBLE))) {

						if (item == null) {
							player.resetPath();
							return;
						}

						// Swap these lines to allow alchemy on notes.
						/*if ((idx == 10 || idx == 28) && item.getNoted()) {*/
						if (item.getNoted()) {
							player.message("Nothing interesting happens");
							return;
						}

						// Attempt to find a spell in a plugin, otherwise use this file.
						if (player.getWorld().getServer().getPluginHandler().handlePlugin(SpellInvTrigger.class, player,
							new Object[]{player, invIndex, item.getCatalogId(), payload.spell})) {
							return;
						}
						handleItemCast(player, spell, payload.spell, item);
					}
					break;
				case CAST_ON_BOUNDARY:
					/* TODO:
					  -- 180c -- CLIENT_OPCODE_CAST_ON_BOUNDARY
					  elseif (clientOpcodeValue == 180) then
						-- standalone, doesn't require data from other opcodes
						opcodeField:add(clientCastOnBoundaryXCoord, buffer(1, 2))
						opcodeField:add(clientCastOnBoundaryYCoord, buffer(3, 2))
						opcodeField:add(clientCastOnBoundaryAlignment, buffer(5, 1))
						local spellField = opcodeField:add(clientCastOnGroundSpell, buffer(6, 2))
					 */
					player.message("@or1@This type of spell is not yet implemented.");
					break;
				case CAST_ON_SCENERY:
					int objectX = payload.targetCoord.getX();
					int objectY = payload.targetCoord.getY();

					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					GameObject gameObject = player.getViewArea().getGameObject(Point.location(objectX, objectY));
					if (gameObject == null) {
						return;
					}

					if (player.getWorld().getServer().getPluginHandler().handlePlugin(SpellLocTrigger.class, player,
						new Object[]{player, gameObject, spell})) {
						return;
					}

					handleChargeOrb(player, gameObject, payload.spell, spell);
					break;
				case CAST_ON_GROUND_ITEM:
					Point location = Point.location(payload.targetCoord.getX(), payload.targetCoord.getY());
					int itemId = payload.targetIndex;

					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					GroundItem affectedItem = player.getViewArea().getVisibleGroundItem(itemId, location, player);
					if (affectedItem == null) {
						return;
					}
					handleItemCast(player, spell, payload.spell, affectedItem);
					break;
				case CAST_ON_LAND:
					Point locationLand = Point.location(payload.targetCoord.getX(), payload.targetCoord.getY());
					spell = spellSanityChecks(payload.spell, player, opcode);
					if (spell == null) {
						return;
					}
					if (!spellSuccessCheck(player, spell)) {
						return;
					}

					handleGroundCast(player, spell, payload.spell);
					break;
				default:
					LOGGER.error("Wrong OPCODE passed to Spell Handler.");
					break;
			}

		} else {
			// Inauthentic client conveniently places Spell ID at the front for all Spell related packets.
			//int idx = Constants.spellMap.get(payload.spell);

			SpellDef spell = spellSanityChecks(payload.spell, player, opcode);
			if (spell == null) {
				return;
			}

			if (!spellSuccessCheck(player, spell)) {
				return;
			}

			switch (opcode) {
				case CAST_ON_SELF:
					if (spell.getSpellType() == 0 && SpellClassification.isTeleportSpell(payload.spell)) {
						handleTeleport(player, spell, payload.spell);
						return;
					} else if (SpellClassification.isHealSpell(payload.spell)) {
						handleHeal(player, spell, payload.spell, selfHealRetaliationTarget);
						return;
					} else if (SpellClassification.isBoostSpell(payload.spell)) {
						handleBoost(player, spell, payload.spell);
						return;
					}
					handleGroundCast(player, spell, payload.spell);
					break;
				case PLAYER_CAST_PVP:
					if (spell.getSpellType() == 1 || spell.getSpellType() == 2) {
						Player affectedPlayer = player.getWorld().getPlayer(payload.targetIndex);
						if (affectedPlayer == null) {
							player.resetPath();
							return;
						}

						if (checkCastOnPlayer(player, affectedPlayer, payload.spell)) return;

						handleMobCast(player, affectedPlayer, payload.spell, spell.getSpellType());
					}
					break;
				case CAST_ON_NPC:
					if (spell.getSpellType() == 2) {
						Npc affectedNpc = player.getWorld().getNpc(payload.targetIndex);
						if (affectedNpc == null) {
							magicDebug(player, "npc_cast_reject reason=missing_target targetIndex=" + payload.targetIndex
								+ " spell=" + describeSpell(payload.spell, spell));
							player.resetPath();
							return;
						}

						magicDebug(player, "npc_cast_target_ok target=" + describeMob(affectedNpc)
							+ " spell=" + describeSpell(payload.spell, spell));

						if (checkCastOnNpc(player, affectedNpc, spell)) {
							magicDebug(player, "npc_cast_reject reason=plugin_or_special_handled target=" + describeMob(affectedNpc)
								+ " spell=" + describeSpell(payload.spell, spell));
							return;
						}

						handleMobCast(player, affectedNpc, payload.spell, spell.getSpellType());
					} else {
						magicDebug(player, "npc_cast_reject reason=wrong_spell_type spell="
							+ describeSpell(payload.spell, spell));
					}
					break;
				case CAST_ON_INVENTORY_ITEM:
					// Have to throw in ugly exceptions for curse and enfeeble
					boolean runecraft = player.getConfig().WANT_RUNECRAFT;

					if (spell.getSpellType() == 3
						|| (runecraft && (payload.spell == Spells.CURSE || payload.spell == Spells.ENFEEBLE))) {

						int invIndex = payload.targetIndex;
						Item item = player.getCarriedItems().getInventory().get(invIndex);
						if (item == null) {
							player.resetPath();
							return;
						}

						// Swap these lines to allow alchemy on notes.
						/*if ((idx == 10 || idx == 28) && item.getNoted()) {*/
						if (item.getNoted()) {
							player.message("Nothing interesting happens");
							return;
						}

						// Attempt to find a spell in a plugin, otherwise use this file.
						if (player.getWorld().getServer().getPluginHandler().handlePlugin(SpellInvTrigger.class, player,
							new Object[]{player, invIndex, item.getCatalogId(), payload.spell})) {
							return;
						}
						handleItemCast(player, spell, payload.spell, item);
					}
					break;
				case CAST_ON_BOUNDARY:
					player.message("@or1@This type of spell is not yet implemented.");
					break;
				case CAST_ON_SCENERY:
					int objectX = payload.targetCoord.getX();
					int objectY = payload.targetCoord.getY();
					GameObject gameObject = player.getViewArea().getGameObject(Point.location(objectX, objectY));
					if (gameObject == null) {
						return;
					}

					if (player.getWorld().getServer().getPluginHandler().handlePlugin(SpellLocTrigger.class, player,
						new Object[]{player, gameObject, spell})) {
						return;
					}

					handleChargeOrb(player, gameObject, payload.spell, spell);
					break;
				case CAST_ON_GROUND_ITEM:
					Point location = Point.location(payload.targetCoord.getX(), payload.targetCoord.getY());
					int itemId = payload.targetIndex;
					GroundItem affectedItem = player.getViewArea().getVisibleGroundItem(itemId, location, player);
					if (affectedItem == null) {
						return;
					}
					handleItemCast(player, spell, payload.spell, affectedItem);
					break;
				case CAST_ON_LAND:
					Point locationLand = Point.location(payload.targetCoord.getX(), payload.targetCoord.getY());
					handleGroundCast(player, spell, payload.spell);
					break;
				default:
					LOGGER.error("Wrong OPCODE passed to Spell Handler.");
					break;
			}
		}
	}

	private boolean checkCastOnPlayer(Player player, Player affectedPlayer, Spells spellEnum) {
		// Duel with "No Magic" selected.
		if (player.getDuel().isDuelActive() && player.getDuel().getDuelSetting(1)) {
			player.message("Magic cannot be used during this duel!");
			return true;
		}

		// Note: Blocking magic casts near mage arena is inauthentic
		// see [Logg/Tylerbeg/08-05-2018 13.53.26 more pvp mechanics slash bugs with zephyr]
		// Only ranged & melee are authentically blocked in that safespot.

		// Stop the player if they are close enough to their opponent.
		if (player.withinRange(affectedPlayer, player.getConfig().SPELL_RANGE_DISTANCE + RangeUtils.PLAYER_COMBAT_RANGE_BONUS)) {
			player.resetPath();
		}

		return player.getWorld().getServer().getPluginHandler()
				.handlePlugin(SpellPlayerTrigger.class, player, new Object[]{player, affectedPlayer, spellEnum});
	}

	private boolean checkCastOnNpc(Player player, Npc affectedNpc, SpellDef spell) {
		NpcInteraction interaction = NpcInteraction.NPC_CAST_SPELL;

		// Demon Slayer
		if (affectedNpc.getID() == NpcId.DELRITH.id()) {
			player.message("Delrith can not be attacked without the Silverlight sword");
			return true;
		}

		// Temple of Ikov
		if (affectedNpc.getID() == NpcId.LUCIEN_EDGE.id() && (player.getQuestStage(Quests.TEMPLE_OF_IKOV) == -1
				|| player.getQuestStage(Quests.TEMPLE_OF_IKOV) == -2)) {
			player.message("You have already completed this quest");
			return true;
		}
		if (affectedNpc.getID() == NpcId.LUCIEN_EDGE.id() && !player.getCarriedItems().getEquipment().hasEquipped(ItemId.PENDANT_OF_ARMADYL.id())) {
			npcsay(player, affectedNpc, "I'm sure you don't want to attack me really",
					"I am your friend");
			mes("You decide you don't want to attack Lucien really");
			delay(3);
			mes("He is your friend");
			delay(3);
			return true;
		}

		// Stop movement if the player is within range.
		if (player.withinRange(affectedNpc, player.getConfig().SPELL_RANGE_DISTANCE + RangeUtils.PLAYER_COMBAT_RANGE_BONUS)) {
			player.resetPath();
		}

		// Family Crest
		if (affectedNpc.getID() == NpcId.CHRONOZON.id()) {
			if (spell.getName().contains("blast")) {
				String elementalType = spell.getName().split(" ")[0].toLowerCase();
				player.message("chronozon weakens");
				if (!player.getAttribute("chronoz_" + elementalType, false)) {
					player.setAttribute("chronoz_" + elementalType, true);
				}
			}
		}

		NpcInteraction.setInteractions(affectedNpc, player, interaction);

		return player.getWorld().getServer().getPluginHandler()
				.handlePlugin(SpellNpcTrigger.class, player, new Object[]{player, affectedNpc});
	}

	private void finalizeSpellNoMessage(Player player, SpellDef spell) {
		SpellHandler.finalizeSpell(player, spell, null);
	}

	public static void finalizeSpell(Player player, SpellDef spell, String message) {
		finalizeSpell(player, spell, message, true);
	}

	public static void finalizeSpell(Player player, SpellDef spell, String message, boolean giveExp) {
		finalizeSpell(player, spell, message, giveExp, true);
	}

	public static void finalizeSpell(Player player, SpellDef spell, String message, boolean giveExp, boolean setCastTimer) {
		player.lastCast = System.currentTimeMillis();
		player.playSound("spellok");
		// don't display a message if message is null (example superheat)
		if (message != null) {
			player.playerServerMessage(MessageType.QUEST, message.trim().isEmpty() ? "Cast spell successfully" : message);
		}
		if (giveExp) player.incExp(getMagicId(player, spell), spell.getExp(), true);
		if (setCastTimer) {
			player.setCastTimer();
			if (spell.getSpellType() == 2) player.scheduleCombatCast();
		}
	}

	public void godSpellObject(Player player, Mob affectedMob, Spells spellEnum) {
		final boolean useLegacySceneryEffect = !player.isUsingCustomClient() || spellEnum == Spells.CHARGE;
		switch (spellEnum) {
			case CLAWS_OF_GUTHIX:
			case CLAW_OF_GUTHIX:
				if (useLegacySceneryEffect) {
					GameObject guthix = new GameObject(affectedMob.getWorld(), affectedMob.getLocation(), 1142, 0, 0);
					player.getWorld().registerGameObject(guthix);
					player.getWorld().getServer().getGameEventHandler().add(new ObjectRemover(player.getWorld(), guthix, 2));
				}
				break;
			case SARADOMIN_STRIKE:
			case SARADOMIN_SOUL_SLASH:
				if (useLegacySceneryEffect) {
					GameObject sara = new GameObject(affectedMob.getWorld(), affectedMob.getLocation(), 1031, 0, 0);
					player.getWorld().registerGameObject(sara);
					player.getWorld().getServer().getGameEventHandler().add(new ObjectRemover(player.getWorld(), sara, 2));
				}
				break;
			case FLAMES_OF_ZAMORAK:
			case ZAMORAKS_APOCOLYPSE:
				if (useLegacySceneryEffect) {
					GameObject zammy = new GameObject(affectedMob.getWorld(), affectedMob.getLocation(), 1036, 0, 0);
					player.getWorld().registerGameObject(zammy);
					player.getWorld().getServer().getGameEventHandler().add(new ObjectRemover(player.getWorld(), zammy, 2));
				}
				break;
			case CHARGE:
				if (useLegacySceneryEffect) {
					GameObject charge = new GameObject(affectedMob.getWorld(), affectedMob.getLocation(), 1147, 0, 0);
					player.getWorld().registerGameObject(charge);
					player.getWorld().getServer().getGameEventHandler().add(new ObjectRemover(player.getWorld(), charge, 2));
				}
				break;
		}
	}

	private void handleGroundCast(Player player, SpellDef spell, Spells spellEnum) {
		switch (spellEnum) {
			case BONES_TO_BANANAS:
				if (!checkAndRemoveRunes(player, spell)) {
					return;
				}

				int boneCount = player.getCarriedItems().getInventory().countId(ItemId.BONES.id(), Optional.of(false));
				if (boneCount == 0) {
					player.message("You aren't holding any bones!");
					return;
				}
				for (int i = 0; i < boneCount; i++) {
					player.getCarriedItems().remove(
						player.getCarriedItems().getInventory().get(
							player.getCarriedItems().getInventory().getLastIndexById(ItemId.BONES.id(), Optional.of(false))
						)
					);
					player.getCarriedItems().getInventory().add(new Item(ItemId.BANANA.id()));
				}
				// needs verify if default message
				finalizeSpell(player, spell, DEFAULT);
				break;
			case CHARGE:
			/*if (!player.getLocation().isMembersWild()) {
				player.message("Members content can only be used in wild levels: " + World.membersWildStart + " - "
						+ World.membersWildMax);
				return;
			}*/
				if (player.getViewArea().getGameObject(player.getLocation()) != null) {
					player.message("You can't charge power here, please move to a different area");
					return;
				}
				if (!checkAndRemoveRunes(player, spell)) {
					return;
				}
				player.message("@gre@You feel charged with magic power");
				player.addCharge(6 * 60000);
				player.getCache().store("charge_remaining", 6 * 60000);
				// charge is on self
				godSpellObject(player, player, Spells.CHARGE);
				finalizeSpell(player, spell, DEFAULT);
				return;
		}
	}

	private void handleItemCast(Player player, SpellDef spell, Spells spellEnum, Item affectedItem) {
		switch (spellEnum) {

			// Enchant lvl-1 Sapphire Bangle
			case ENCHANT_LVL1_AMULET:
				enchantTierOneJewelry(player, affectedItem, spell);
				break;

			// Curse or Enfeeble on talisman
			case CURSE:
			case ENFEEBLE:
				buffTalisman(player, affectedItem, spell);
				break;

			// Low level alchemy
			case LOW_LEVEL_ALCHEMY:
				lowLevelAlchemy(player, affectedItem, spell);
				break;

			// Enchant lvl-2 Emerald Bangle
			case ENCHANT_LVL2_AMULET:
				enchantTierTwoJewelry(player, affectedItem, spell);
				break;

			// Superheat item
			case SUPERHEAT_ITEM:
				superheatItem(player, affectedItem, spell);
				break;

			// Enchant lvl-3 Ruby Bangle
			case ENCHANT_LVL3_AMULET:
				enchantTierThreeJewelry(player, affectedItem, spell);
				break;

			// High level alchemy
			case ALCHEMY:
				highLevelAlchemy(player, affectedItem, spell);
				break;

			// Enchant lvl-4 Diamond Bangle
			case ENCHANT_LVL4_AMULET:
				enchantTierFourJewelry(player, affectedItem, spell);
				break;

			// Enchant lvl-5 Dragonstone Bangle
			case ENCHANT_LVL5_AMULET:
				enchantTierFiveJewelry(player, affectedItem, spell);
				break;

		}
		if (affectedItem.isWielded()) {
			player.getCarriedItems().getEquipment().unequipItem(new UnequipRequest(player, affectedItem, UnequipRequest.RequestType.CHECK_IF_EQUIPMENT_TAB, false));
		}

	}

	private void enchantTierOneJewelry(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == MyWorldItemId.SAPPHIRE_BANGLE) {
			enchantBangle(player, affectedItem, spell, ItemId.SAPPHIRE_AMULET_OF_MAGIC.id());
		} else if (affectedItem.getCatalogId() == ItemId.SAPPHIRE_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Rings are enchanted at altars now.");
		} else if (affectedItem.getCatalogId() == ItemId.OPAL_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Opal rings no longer have a separate enchantment path.");
		} else {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on an unenchanted Sapphire Bangle.");
		}
	}

	private void buffTalisman(Player player, Item item, SpellDef spell) {
		player.message("Nothing interesting happens");
	}

	private void enchantTierTwoJewelry(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == MyWorldItemId.EMERALD_BANGLE) {
			enchantBangle(player, affectedItem, spell, ItemId.EMERALD_AMULET_OF_PROTECTION.id());
		} else if (affectedItem.getCatalogId() == ItemId.EMERALD_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Rings are enchanted at altars now.");
		} else {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on an unenchanted Emerald Bangle.");
		}
	}

	private void enchantTierThreeJewelry(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == MyWorldItemId.RUBY_BANGLE) {
			enchantBangle(player, affectedItem, spell, ItemId.RUBY_AMULET_OF_STRENGTH.id());
		} else if (affectedItem.getCatalogId() == ItemId.RUBY_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Rings are enchanted at altars now.");
		} else {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on an unenchanted Ruby Bangle.");
		}
	}

	private void enchantTierFourJewelry(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == MyWorldItemId.DIAMOND_BANGLE) {
			enchantBangle(player, affectedItem, spell, ItemId.DIAMOND_AMULET_OF_POWER.id());
		} else if (affectedItem.getCatalogId() == ItemId.DIAMOND_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Rings are enchanted at altars now.");
		} else {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on an unenchanted Diamond Bangle.");
		}
	}

	private void enchantTierFiveJewelry(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == MyWorldItemId.DRAGONSTONE_BANGLE) {
			enchantBangle(player, affectedItem, spell, ItemId.CHARGED_DRAGONSTONE_AMULET.id());
		} else if (affectedItem.getCatalogId() == ItemId.DRAGONSTONE_RING.id()) {
			player.playerServerMessage(MessageType.QUEST, "Rings are enchanted at altars now.");
		} else if (affectedItem.getCatalogId() == ItemId.DRAGONSTONE_NECKLACE.id()) {
			player.playerServerMessage(MessageType.QUEST, "Necklaces are enchanted at altars now.");
		} else {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on an unenchanted Dragonstone Bangle.");
		}
	}

	private void enchantBangle(Player player, Item affectedItem, SpellDef spell, int outputId) {
		if (!checkAndRemoveRunes(player, spell)) {
			return;
		}
		if (player.getCarriedItems().remove(affectedItem) == -1) {
			return;
		}
		player.getCarriedItems().getInventory().add(new Item(outputId));
		finalizeSpell(player, spell, "You enchant the Bangle");
	}

	private void lowLevelAlchemy(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == ItemId.COINS.id()) {
			player.playerServerMessage(MessageType.QUEST, "That's already made of gold!");
			return;
		}
		if (player.getConfig().WANT_OPENPK_POINTS) {
			for (Item starter : player.getWorld().getServer().getConstants().OPENPK_STARTER_ITEMS) {
				if (starter == null) continue;
				if (affectedItem.getCatalogId() == starter.getCatalogId()) {
					player.message("You can't alch starter items.");
					return;
				}
			}
			for (int item : player.getWorld().getServer().getConstants().OPENPK_NONSTARTER_UNALCHABLE_ITEMS) {
				if (affectedItem.getCatalogId() == item) {
					player.message("You can't alch this item.");
					return;
				}
			}
		}
		if (affectedItem.getNoted()) {
			player.message("You can't alch noted items");
			return;
		}
		// Never consume runes for a stale copy or alchemize a different necklace.
		if (affectedItem.hasCharges() && player.getCarriedItems().getInventory().getItems()
				.stream().noneMatch(held -> held == affectedItem)) return;
		if (!checkAndRemoveRunes(player, spell)) {
			return;
		}
		// ana in barrel kept but xp allowed
		if (affectedItem.getCatalogId() == ItemId.ANA_IN_A_BARREL.id()) {
			player.message("@gre@Ana: Don't you start casting spells on me!");
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.ALCHEMY));
			finalizeSpellNoMessage(player, spell);
		} else {
			if (affectedItem.hasCharges()) {
				if (player.getCarriedItems().getInventory().remove(affectedItem, true) == -1) return;
			} else if (player.getCarriedItems().remove(new Item(affectedItem.getCatalogId(), affectedItem.getAmount())) == -1) return;
			int value = (int) (affectedItem.getDef(player.getWorld()).getDefaultPrice() * 0.4D * affectedItem.getAmount());
			player.getCarriedItems().getInventory().add(new Item(ItemId.COINS.id(), value)); // 40%
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.ALCHEMY));
			finalizeSpell(player, spell, "Alchemy spell successful");
		}
	}

	private void highLevelAlchemy(Player player, Item affectedItem, SpellDef spell) {
		if (affectedItem.getCatalogId() == ItemId.COINS.id()) {
			player.playerServerMessage(MessageType.QUEST, "That's already made of gold!");
			return;
		}
		if (player.getConfig().WANT_OPENPK_POINTS) {
			for (Item starter : player.getWorld().getServer().getConstants().OPENPK_STARTER_ITEMS) {
				if (starter == null) continue;
				if (affectedItem.getCatalogId() == starter.getCatalogId()) {
					player.message("You can't alch starter items.");
					return;
				}
			}
			for (int item : player.getWorld().getServer().getConstants().OPENPK_NONSTARTER_UNALCHABLE_ITEMS) {
				if (affectedItem.getCatalogId() == item) {
					player.message("You can't alch this item.");
					return;
				}
			}
		}
		if (affectedItem.getNoted()) {
			player.message("You can't alch noted items");
			return;
		}
		// Never consume runes for a stale copy or alchemize a different necklace.
		if (affectedItem.hasCharges() && player.getCarriedItems().getInventory().getItems()
				.stream().noneMatch(held -> held == affectedItem)) return;
		if (!checkAndRemoveRunes(player, spell)) {
			return;
		}
		// ana in barrel kept but xp allowed
		if (affectedItem.getCatalogId() == ItemId.ANA_IN_A_BARREL.id()) {
			player.message("@gre@Ana: Don't you start casting spells on me!");
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.ALCHEMY));
			finalizeSpellNoMessage(player, spell);
		} else {
			if (affectedItem.hasCharges()) {
				if (player.getCarriedItems().getInventory().remove(affectedItem, true) == -1) return;
			} else if (player.getCarriedItems().remove(new Item(affectedItem.getCatalogId(), affectedItem.getAmount())) == -1) return;
			int value = (int) (affectedItem.getDef(player.getWorld()).getDefaultPrice() * 0.6D * affectedItem.getAmount());
			player.getCarriedItems().getInventory().add(new Item(ItemId.COINS.id(), value)); // 60%
			player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.ALCHEMY));
			finalizeSpell(player, spell, "Alchemy spell successful");
		}
	}

	private void superheatItem(Player player, Item affectedItem, SpellDef spell) {
		ItemSmeltingDef smeltingDef = affectedItem.getSmeltingDef(player.getWorld());
		if (smeltingDef == null || affectedItem.getCatalogId() == ItemId.COAL.id()) {
			player.playerServerMessage(MessageType.QUEST, "This spell can only be used on ore");
			return;
		}
		final boolean foundryDragonActive = Summoning.isFoundryDragonActive(player);
		for (ReqOreDef reqOre : smeltingDef.getReqOres()) {
			final boolean missingFoundryFuel = foundryDragonActive && reqOre.getId() == ItemId.COAL.id()
				&& (player.getCarriedItems().getInventory().countId(ItemId.FIRE_RUNE.id())
					< FoundryDragonSmeltingCost.fireRunesForCoal(reqOre.getAmount())
					|| player.getCarriedItems().getInventory().countId(ItemId.NATURE_RUNE.id())
					< FoundryDragonSmeltingCost.natureRunesForCoal(reqOre.getAmount()));
			final boolean missingOrdinaryOre = (!foundryDragonActive || reqOre.getId() != ItemId.COAL.id())
				&& player.getCarriedItems().getInventory().countId(reqOre.getId()) < reqOre.getAmount();
			if (missingFoundryFuel || missingOrdinaryOre) {
				if (affectedItem.getCatalogId() == ItemId.IRON_ORE.id()) {
					smeltingDef = player.getWorld().getServer().getEntityHandler().getItemSmeltingDef(9999);
					break;
				}
				if (affectedItem.getCatalogId() == ItemId.TIN_ORE.id() || affectedItem.getCatalogId() == ItemId.COPPER_ORE.id()) {
					player.playerServerMessage(MessageType.QUEST, "You also need some " + (affectedItem.getCatalogId() == ItemId.TIN_ORE.id() ? "copper" : "tin")
							+ " to make bronze");
					return;
				}
				if (missingFoundryFuel) {
					player.playerServerMessage(MessageType.QUEST, "You need "
						+ FoundryDragonSmeltingCost.fireRunesForCoal(reqOre.getAmount()) + " fire runes and "
						+ FoundryDragonSmeltingCost.natureRunesForCoal(reqOre.getAmount())
						+ " nature runes to replace the coal for this smelt");
					return;
				}
				player.playerServerMessage(MessageType.QUEST, "You need " + reqOre.getAmount() + " heaps of "
						+ player.getWorld().getServer().getEntityHandler().getItemDef(reqOre.getId()).getName().toLowerCase() + " to smelt "
						+ affectedItem.getDef(player.getWorld()).getName().toLowerCase().replaceAll("ore", ""));
				return;
			}
		}

		if (player.getSkills().getLevel(Skill.SMITHING.id()) < smeltingDef.getReqLevel()) {
			player.playerServerMessage(MessageType.QUEST, "You need to be at least level-" + smeltingDef.getReqLevel() + " smithing to smelt "
					+ player.getWorld().getServer().getEntityHandler().getItemDef(smeltingDef.barId).getName().toLowerCase().replaceAll("bar", ""));
			return;
		}
		final Set<Entry<Integer, Integer>> spellRunes;
		try {
			spellRunes = checkSpellRunes(player, spell, true);
		} catch (SpellFailureException failure) {
			return;
		}

		final Map<Integer, Integer> completeCost = new LinkedHashMap<>();
		final Map<Integer, Integer> foundryFuelCost = new LinkedHashMap<>();
		if (spellRunes != null) {
			for (Entry<Integer, Integer> rune : spellRunes) {
				addSuperheatCost(completeCost, rune.getKey(), rune.getValue());
			}
		}
		addSuperheatCost(completeCost, affectedItem.getCatalogId(), affectedItem.getAmount());
		boolean smithingCapeSavedCoal = false;
		for (ReqOreDef reqOre : smeltingDef.getReqOres()) {
			int amount = reqOre.getAmount();
			if (reqOre.getId() == ItemId.COAL.id()
				&& SkillCapes.shouldActivate(player, ItemId.SMITHING_CAPE)) {
				amount = reqOre.getAmount() / 2;
				smithingCapeSavedCoal = true;
			}
			if (foundryDragonActive && reqOre.getId() == ItemId.COAL.id()) {
				addFoundryDragonSuperheatFuelCost(completeCost, foundryFuelCost, ItemId.FIRE_RUNE.id(),
					FoundryDragonSmeltingCost.fireRunesForCoal(amount));
				addFoundryDragonSuperheatFuelCost(completeCost, foundryFuelCost, ItemId.NATURE_RUNE.id(),
					FoundryDragonSmeltingCost.natureRunesForCoal(amount));
			} else {
				addSuperheatCost(completeCost, reqOre.getId(), amount);
			}
		}
		if (!hasSuperheatCosts(player, completeCost)) {
			player.playerServerMessage(MessageType.QUEST,
				"You don't have all the reagents and smelting materials you need");
			return;
		}
		applyFoundryDragonSuperheatRunePreservation(player, completeCost, foundryFuelCost);
		Item[] completeCostItems = new Item[completeCost.size()];
		int costIndex = 0;
		for (Entry<Integer, Integer> cost : completeCost.entrySet()) {
			completeCostItems[costIndex++] = new Item(cost.getKey(), cost.getValue());
		}
		if (!player.getCarriedItems().remove(completeCostItems, false)) {
			player.playerServerMessage(MessageType.QUEST,
				"You don't have all the reagents and smelting materials you need");
			return;
		}
		Summoning.triggerFoundryDragonSmeltingAnimation(player);
		ActionSender.sendInventory(player);
		if (smithingCapeSavedCoal) {
			player.message(foundryDragonActive
				? "Your smithing cape halves the Foundry Dragon's replacement fuel"
				: "You heat the ore using half the usual amount of coal");
		}

		Item bar = new Item(smeltingDef.getBarId());
		player.playerServerMessage(MessageType.QUEST, "You make a bar of " + bar.getDef(player.getWorld()).getName().replace("bar", "").toLowerCase());
		player.getCarriedItems().getInventory().add(bar);
		player.incExp(Skill.SMITHING.id(), smeltingDef.getExp(), true);
		finalizeSpellNoMessage(player, spell);
	}

	private static void addFoundryDragonSuperheatFuelCost(final Map<Integer, Integer> completeCost,
			final Map<Integer, Integer> foundryFuelCost, final int runeId, final int fullAmount) {
		addSuperheatCost(completeCost, runeId, fullAmount);
		addSuperheatCost(foundryFuelCost, runeId, fullAmount);
	}

	private static boolean hasSuperheatCosts(final Player player, final Map<Integer, Integer> costs) {
		for (Entry<Integer, Integer> cost : costs.entrySet()) {
			if (player.getCarriedItems().getInventory().countId(cost.getKey()) < cost.getValue()) {
				return false;
			}
		}
		return true;
	}

	private static void applyFoundryDragonSuperheatRunePreservation(final Player player,
			final Map<Integer, Integer> completeCost, final Map<Integer, Integer> foundryFuelCost) {
		for (Entry<Integer, Integer> fuel : foundryFuelCost.entrySet()) {
			if (FoundryDragonSmeltingCost.costAfterRunePreservation(player, fuel.getKey(), fuel.getValue()) != 0) {
				continue;
			}
			final int remainingCost = completeCost.get(fuel.getKey()) - fuel.getValue();
			if (remainingCost > 0) {
				completeCost.put(fuel.getKey(), remainingCost);
			} else {
				completeCost.remove(fuel.getKey());
			}
		}
	}

	private static void addSuperheatCost(Map<Integer, Integer> costs, int itemId, int amount) {
		if (amount < 0) {
			throw new IllegalArgumentException("Superheat cost cannot be negative");
		}
		if (amount > 0) {
			costs.merge(itemId, amount, Math::addExact);
		}
	}

	private void handleItemCast(Player player, final SpellDef spell, Spells spellEnum, final GroundItem affectedItem) {
		player.setWalkToAction(new WalkToPointAction(player, affectedItem.getLocation(), 4) {
			public void executeInternal() {
				getPlayer().resetPath();
				if (!canCast(getPlayer()) || getPlayer().getViewArea().getVisibleGroundItem(affectedItem.getID(), getLocation(), getPlayer()) == null || affectedItem.isRemoved()) {
					return;
				}
				if (!PathValidation.checkPath(
					getPlayer().getWorld(), getPlayer().getWorldLocation(),
					affectedItem.getWorldLocation(), false)) {
					getPlayer().playerServerMessage(MessageType.QUEST, "I can't see the object from here");
					getPlayer().resetPath();
					return;
				}
				getPlayer().resetAllExceptDueling();
				switch (spellEnum) {
					case TELEKINETIC_GRAB:
						if (affectedItem.isInvisibleTo(getPlayer()))
						{
							return;
						}
						// fluffs gets its own message
						// same case with ana
						int[] ungrabbableArr = {
							//scythe
							ItemId.SCYTHE.id(),
							//bunny ears
							ItemId.BUNNY_EARS.id(),
							//orbs
							ItemId.ORB_OF_LIGHT_WHITE.id(), ItemId.ORB_OF_LIGHT_BLUE.id(), ItemId.ORB_OF_LIGHT_PINK.id(), ItemId.ORB_OF_LIGHT_YELLOW.id(),
							//cat (underground pass)
							ItemId.KARDIA_CAT.id(),
							//god capes
							ItemId.ZAMORAK_CAPE.id(), ItemId.SARADOMIN_CAPE.id(), ItemId.GUTHIX_CAPE.id(),
							//holy grail
							ItemId.HOLY_GRAIL.id(),
							//large cogs
							ItemId.LARGE_COG_BLUE.id(), ItemId.LARGE_COG_BLACK.id(), ItemId.LARGE_COG_RED.id(), ItemId.LARGE_COG_PURPLE.id(),
							//staff of armadyl,
							ItemId.STAFF_OF_ARMADYL.id(),
							//ice arrows
							ItemId.ICE_ARROWS.id(),
							//Firebird Feather
							ItemId.RED_FIREBIRD_FEATHER.id(),
							//Ball of Witch's House
							ItemId.BALL.id(),
							//skull of restless ghost
							ItemId.QUEST_SKULL.id()
						};
						List<Integer> ungrabbables = new ArrayList<Integer>();
						for (int item : ungrabbableArr) {
							ungrabbables.add(item);
						}

						int groundItemId = affectedItem.getID();
						int groundItemX = affectedItem.getX();
						int groundItemY = affectedItem.getY();

						//Carved rock gems should not be able to be telegrabbed, per Shasta.
						boolean isLegendsQuestGem = (groundItemId == ItemId.OPAL.id() && groundItemX == 471 && groundItemY == 3722)
							|| (groundItemId == ItemId.EMERALD.id() && groundItemX == 474 && groundItemY == 3730)
							|| (groundItemId == ItemId.RUBY.id() && groundItemX == 471 && groundItemY == 3734)
							|| (groundItemId == ItemId.DIAMOND.id() && groundItemX == 466 && groundItemY == 3739)
							|| (groundItemId == ItemId.SAPPHIRE.id() && groundItemX == 460 && groundItemY == 3737)
							|| (groundItemId == ItemId.RED_TOPAZ.id() && groundItemX == 464 && groundItemY == 3730)
							|| (groundItemId == ItemId.JADE.id() && groundItemX == 469 && groundItemY == 3728);

						if (isLegendsQuestGem) {
							return;
						}

						if (affectedItem.getID() == ItemId.PRESENT.id()) {
							return;
						} else if (ungrabbables.contains(affectedItem.getID())) { // list of ungrabbable items sharing this message
							getPlayer().playerServerMessage(MessageType.QUEST, "I can't use telekinetic grab on this object");
							return;
						}

						if (!getPlayer().getWorld().isTelegrabEnabled()) {
							getPlayer().message("Telegrab has been disabled");
							return;
						}
						if (affectedItem.getLocation().isInSeersPartyHallUpstairs()) {
							// Only the upstairs is affected, see "RSC 2001/LAST 2 DAYS REPLAYS (ACCOUNT 1)/flying sno train - 08-05-2018 22.55.55" at 33:00
							getPlayer().message("You can't cast this spell within the vicinity of the party hall");
							return;
						}
						if (affectedItem.getLocation().isInWatchtowerPedestal()) {
							getPlayer().playerServerMessage(MessageType.QUEST, "I can't see the object from here");
							return;
						}
						if (affectedItem.getID() == ItemId.A_BLUE_WIZARDS_HAT.id()) {
							getPlayer().message("The spell fizzles as the magical hat resists your spell.");
							return;
						}
						if (affectedItem.getID() == ItemId.GERTRUDES_CAT.id()) {
							getPlayer().message("I can't use telekinetic grab on the cat");
							return;
						}
						if (affectedItem.getID() == ItemId.ANA_IN_A_BARREL.id()) {
							getPlayer().message("I can't use telekinetic grab on Ana");
							return;
						}
						//coin respawn in Rashiliyia's Tomb can't be telegrabbed
						if (affectedItem.getID() == ItemId.COINS.id() && affectedItem.getLocation().equals(new Point(358, 3626))) {
							getPlayer().message("The coins turn to dust in your inventory...");
							return;
						}
						if (affectedItem.getLocation().inBounds(97, 1428, 106, 1440)) {
							// upstairs of Varrock Museum, where drop parties were sometimes held
							getPlayer().message("Telekinetic grab cannot be used in here");
							return;
						}
						if (player.getConfig().MICE_TO_MEET_YOU_EVENT && affectedItem.getLocation().inBounds(114, 532, 115, 535) && affectedItem.getID() == ItemId.PUMPKIN.id()) {
							getPlayer().message("A strange power prevents you from telegrabbing the pumpkin.");
							delay(3);
							getPlayer().message("@yel@Death: Do NOT cast magic on my belongings!!");
							return;
						}

						if (affectedItem.getLocation().inWilderness() && !affectedItem.belongsTo(getPlayer())
							&& affectedItem.getAttribute("playerKill", false)
							&& (getPlayer().isIronMan(IronmanMode.Ironman.id()) || getPlayer().isIronMan(IronmanMode.Ultimate.id())
							|| getPlayer().isIronMan(IronmanMode.Hardcore.id()) || getPlayer().isIronMan(IronmanMode.Transfer.id()))) {
							getPlayer().message("You're an Ironman, so you can't loot items from players.");
							return;
						}
						if (!affectedItem.belongsTo(getPlayer())
							&& (getPlayer().isIronMan(IronmanMode.Ironman.id()) || getPlayer().isIronMan(IronmanMode.Ultimate.id())
							|| getPlayer().isIronMan(IronmanMode.Hardcore.id()) || getPlayer().isIronMan(IronmanMode.Transfer.id()))) {
							getPlayer().message("You're an Ironman, so you can't take items that other players have dropped.");
							return;
						}

						if (!affectedItem.belongsTo(getPlayer()) && affectedItem.getAttribute("isTransferIronmanItem", false)) {
							getPlayer().message("That belongs to a Transfer Ironman player.");
							return;
						}

						if (CertUtil.isCert(affectedItem.getID()) && getPlayer().getCertOptOut()
							&& affectedItem.getOwnerUsernameHash() != 0 && !affectedItem.belongsTo(getPlayer())) {
							getPlayer().message("You have opted out of taking certs that other players have dropped.");
							return;
						}

						if (affectedItem.isRemoved()) {
							return;
						}

						Item item = affectedItem.pickupCopy();
						if (item.hasCharges()) {
							if (!getPlayer().telegrabChargedItem(affectedItem,
									() -> checkAndRemoveRunes(getPlayer(), spell))) return;
						} else {
							if (!checkAndRemoveRunes(getPlayer(), spell)) return;
							getPlayer().getWorld().unregisterItem(affectedItem);
						}
						finalizeSpell(getPlayer(), spell, "Spell successful");
						getPlayer().getWorld().getServer().getGameLogger().addQuery(
							new GenericLog(getPlayer().getWorld(), getPlayer().getUsername() + " telegrabbed " + affectedItem.getDef().getName()
								+ " x" + affectedItem.getAmount() + " from " + affectedItem.getLocation().toString()
								+ " while standing at " + getPlayer().getLocation().toString()));
						if (!item.hasCharges()) {
							if (affectedItem.getOwnerUsernameHash() == 0 || affectedItem.getAttribute("npcdrop", false)) {
								item.setAttribute("npcdrop", true);
							}
							getPlayer().getCarriedItems().getInventory().add(item);
						}
						break;
				}
			}
		});
	}

	private void handleMobCast(final Player player, final Mob affectedMob, Spells spellEnum, int spellType) {
		handleMobCast(player, affectedMob, spellEnum, spellType, true);
	}

	private void handleMobCast(final Player player, final Mob affectedMob,
			Spells spellEnum, int spellType, final boolean transactional) {
		final int spellRange = player.getConfig().SPELL_RANGE_DISTANCE + RangeUtils.PLAYER_COMBAT_RANGE_BONUS;
		final SpellDef debugSpell = player.getWorld().getServer().getEntityHandler().getSpellDef(spellEnum);
		magicDebug(player, "mobcast_start spell=" + describeSpell(spellEnum, debugSpell)
			+ " target=" + describeMob(affectedMob) + " playerLoc=" + player.getLocation()
			+ " targetLoc=" + affectedMob.getLocation() + " range=" + spellRange
			+ " inRange=" + player.withinRange(affectedMob, spellRange)
			+ " inCombat=" + player.inCombat() + " opponent=" + describeMob(player.getOpponent()));
		if (player.getDuel().isDuelActive() && affectedMob.isPlayer()) {
			Player aff = (Player) affectedMob;
			if (!player.getDuel().getDuelRecipient().getUsername().toLowerCase()
				.equals(aff.getUsername().toLowerCase())) {
				magicDebug(player, "mobcast_reject reason=duel_target target=" + describeMob(affectedMob));
				return;
			}
		}
		if (player.withinRange(affectedMob, spellRange)
			&& !PathValidation.checkCombatProjectilePath(
				player.getWorld(), player.getWorldLocation(),
				affectedMob.getWorldLocation())) {
			magicDebug(player, "mobcast_reject reason=no_clear_path playerLoc=" + player.getLocation()
				+ " targetLoc=" + affectedMob.getLocation());
			player.playerServerMessage(MessageType.QUEST, "I can't get a clear shot from here");
			player.resetPath();
			return;
		}

		if (affectedMob.isPlayer()) {
			Player other = (Player) affectedMob;
			boolean isInPkZone = player.getLocation().inWilderness() || player.getConfig().USES_PK_MODE;
			if (!player.getConfig().WANT_MYWORLD && isInPkZone && !other.canBeReattacked()) {
				magicDebug(player, "mobcast_reject reason=pvp_target_reattack target=" + describeMob(affectedMob));
				player.resetPath();
				// Effectively remove the attack timer from the player casting
				// Authentic: see ticket #2579
				player.resetRanAwayTimer();
				return;
			}
			if (!player.getConfig().WANT_MYWORLD && isInPkZone && !player.canBeReattacked()) {
				magicDebug(player, "mobcast_reject reason=pvp_self_reattack target=" + describeMob(affectedMob));
				player.resetPath();
				// TODO: ...? should probably display a message here instead of dying silently...?
				System.out.println("Killed pvp cast silently because they shot too fast");
				return;
			}
		}

		// Legacy combat blocked chase-to-cast while already fighting. MyWorld keeps combat free-form,
		// so the cast action is allowed to wait until the player reaches spell range.
		if (!player.withinRange(affectedMob, spellRange) && player.inCombat() && !player.getConfig().WANT_MYWORLD) {
			magicDebug(player, "mobcast_reject reason=legacy_incombat_range");
			return;
		}

		boolean retargetingNpcWhileInCombat = player.inCombat()
			&& affectedMob.isNpc()
			&& player.getOpponent() != null
			&& player.getOpponent().isNpc()
			&& !player.getOpponent().equals(affectedMob)
			&& !player.getDuel().isDueling();

		// Retro RSC mechanic, could not use magic if already engaged in combat
		// and spell was not personal spell (cast on self, type = 0)
		if (player.getConfig().BLOCK_USE_MAGIC_IN_COMBAT && player.inCombat() && !retargetingNpcWhileInCombat &&
			spellType != 0 && spellEnum != Spells.FEAR) {
			magicDebug(player, "mobcast_reject reason=blocked_in_combat retargeting=" + retargetingNpcWhileInCombat);
			player.message("You cannot do that whilst fighting!");
			return;
		}

		final boolean alreadyCanCast = player.withinRange(affectedMob, spellRange);
		final int spellApproachRange = alreadyCanCast ? spellRange : RangeUtils.getApproachRadius(spellRange);
		final AttackIntent intent = transactional
			? player.getAttackTransaction().issue(affectedMob, CombatStyle.MAGIC,
				AttackIntent.Channel.MAGIC, AttackIntent.Source.MANUAL, spellEnum)
			: null;
		magicDebug(player, "mobcast_walk_action_set range=" + spellRange + " approachRange=" + spellApproachRange
			+ " target=" + describeMob(affectedMob)
			+ " retargetingNpcWhileInCombat=" + retargetingNpcWhileInCombat);
		player.setFollowing(affectedMob, spellApproachRange, true, true);
		final WalkToMobAction approach = new WalkToMobAction(player, affectedMob, spellApproachRange, false, ActionType.ATTACKMAGIC) {
			private void cancelIntent() {
				if (transactional) {
					getPlayer().getAttackTransaction().cancel(intent,
						AttackTransactionResult.Reason.ELIGIBILITY_REJECTED);
				}
			}

			public void executeInternal() {
				magicDebug(getPlayer(), "walk_action_execute spell=" + describeSpell(spellEnum, debugSpell)
					+ " target=" + describeMob(affectedMob) + " playerLoc=" + getPlayer().getLocation()
					+ " targetLoc=" + affectedMob.getLocation()
					+ " inRange=" + getPlayer().withinRange(affectedMob, spellRange));
				if (transactional && !getPlayer().getAttackTransaction()
					.prepare(intent).isReadyToCommit()) {
					return;
				}
				if (!PathValidation.checkCombatProjectilePath(
					getPlayer().getWorld(), getPlayer().getWorldLocation(),
					affectedMob.getWorldLocation())) {
					magicDebug(getPlayer(), "walk_action_reject reason=no_clear_path playerLoc=" + getPlayer().getLocation()
						+ " targetLoc=" + affectedMob.getLocation());
					getPlayer().playerServerMessage(MessageType.QUEST, "I can't get a clear shot from here");
					getPlayer().resetPath();
					cancelIntent();
					return;
				}
				getPlayer().resetFollowing();
				getPlayer().resetPath();
				SpellDef spell = getPlayer().getWorld().getServer().getEntityHandler().getSpellDef(spellEnum);
				if (!canCast(getPlayer()) || (spellType == 2 && !getPlayer().combatCastTimer(getPlayer().getConfig().RAPID_CAST_SPELLS))
					|| affectedMob.getSkills().getLevel(Skill.HITS.id()) <= 0) {
					magicDebug(getPlayer(), "walk_action_reject reason=cast_timer_or_dead wait=" + getPlayer().getSpellWait()
						+ " targetHits=" + affectedMob.getSkills().getLevel(Skill.HITS.id()));
					getPlayer().resetPath();
					cancelIntent();
					return;
				}
				if (!getPlayer().checkAttack(affectedMob, true) && affectedMob.isPlayer()) {
					magicDebug(getPlayer(), "walk_action_reject reason=check_attack_player target=" + describeMob(affectedMob));
					getPlayer().resetPath();
					cancelIntent();
					return;
				}
				if (!getPlayer().checkAttack(affectedMob, true) && affectedMob.isNpc()) {
					// Exception for certain non-attackable mobs that attack you
					// We want to make sure that player is in combat with the mob.
					boolean inCombat = getPlayer().inCombat();
					boolean isRightMob = inArray(affectedMob.getID(),
						new int[]{
							NpcId.SHAPESHIFTER_SPIDER.id(),
							NpcId.SHAPESHIFTER_BEAR.id(),
							NpcId.SHAPESHIFTER_WOLF.id(),
							NpcId.THRANTAX.id(),
							NpcId.GUARDIAN_OF_ARMADYL_FEMALE.id(),
							NpcId.GUARDIAN_OF_ARMADYL_MALE.id(),
							NpcId.OGRE_TRADER_FOOD.id(),
							NpcId.OGRE_TRADER_ROCKCAKE.id(),
							NpcId.OGRE_TRADER_FOOD.id(),
							NpcId.CITY_GUARD.id(),
							NpcId.TOBAN.id()});
					boolean shouldCastSpell = inCombat && isRightMob;
					if (!shouldCastSpell) {
						magicDebug(getPlayer(), "walk_action_reject reason=check_attack_npc target=" + describeMob(affectedMob)
							+ " inCombat=" + inCombat + " specialMob=" + isRightMob);
						getPlayer().message("I can't attack that");
						getPlayer().resetPath();
						cancelIntent();
						return;
					}
				}
				boolean setChasing = true;
				Set<Entry<Integer, Integer>> necessaryRunes;
				try {
					necessaryRunes = checkSpellRunes(player,spell,true,SpellClassification.isDamagingAttack(spellEnum));
				} catch (SpellFailureException re) {
					// magic cape effect did not roll out and
					// player does not meet required spell runes
					// message already given out
					magicDebug(getPlayer(), "walk_action_reject reason=runes spell=" + describeSpell(spellEnum, spell));
					getPlayer().resetPath();
					cancelIntent();
					return;
				}
				boolean capeActivated = necessaryRunes == null;

				if (affectedMob.isNpc()) {
					Npc n = (Npc) affectedMob;

						if (n.getID() == NpcId.DRAGON.id() || n.getID() == NpcId.KING_BLACK_DRAGON.id()) {
							if (PathValidation.checkNpcDragonFireBreathPath(
								getPlayer().getWorld(),
								n.getWorldLocation(),
								getPlayer().getWorldLocation())) {
							getPlayer().playerServerMessage(MessageType.QUEST, "The dragon breathes fire at you");
							int percentage = 20;
							int fireDamage;
							if (getPlayer().getCarriedItems().getEquipment().hasEquipped(ItemId.ANTI_DRAGON_BREATH_SHIELD.id())) {
								if (n.getID() == NpcId.DRAGON.id()) {
									percentage = 10;
								} else if (n.getID() == NpcId.KING_BLACK_DRAGON.id()) {
									percentage = 4;
								} else {
									percentage = 0;
								}
								getPlayer().playerServerMessage(MessageType.QUEST, "Your shield prevents some of the damage from the flames");
							}
							fireDamage = (int) Math.floor(getCurrentLevel(getPlayer(), Skill.HITS.id()) * percentage / 100.0);
							com.openrsc.server.content.npccombat.NpcTrueDamage.dragonBreath(getPlayer(), fireDamage, false);

							//reduce ranged level (case for KBD)
							if (n.getID() == NpcId.KING_BLACK_DRAGON.id()) {
								int newLevel = getCurrentLevel(getPlayer(), Skill.RANGED.id()) - Formulae.getLevelsToReduceAttackKBD(getPlayer());
								getPlayer().getSkills().setLevelFromStatReduction(Skill.RANGED.id(), newLevel);
							}
						}
					}
					if (spellEnum == Spells.FEAR) {
						setChasing = false;
					}

				}
				if (transactional) {
					AttackTransactionResult committed = getPlayer().getAttackTransaction().commit(
						intent, new PlayerAttackTransaction.CommitAction() {
							@Override
							public boolean commit() {
								if (retargetingNpcWhileInCombat) {
									magicDebug(getPlayer(), "walk_action_reset_combat_for_retarget oldOpponent="
										+ describeMob(getPlayer().getOpponent()));
									getPlayer().resetCombatEvent();
								}
								getPlayer().resetAllExceptDueling();
								return true;
							}
						});
					if (!committed.isCommitted()) {
						return;
					}
				} else {
					getPlayer().resetAllExceptDueling();
				}
				EntityType entityType = mob.isPlayer() ? EntityType.PLAYER : EntityType.NPC;
				boolean isClaws = false;
				switch (spellEnum) {
					case FEAR:
						if (!getPlayer().getConfig().HAS_FEAR_SPELL) {
							getPlayer().playerServerMessage(MessageType.QUEST, "This world does not support fear spell");
							return;
						}
						if (!affectedMob.isNpc() || !((Npc)affectedMob).getDef().isAttackable() || !affectedMob.inCombat()) {
							getPlayer().playerServerMessage(MessageType.QUEST, "This spell can only be used on monsters engaged in combat");
							return;
						}

						final ProjectileResourceLedger fearResources =
							consumeProjectileSpellRunes(getPlayer(), spell,
								capeActivated, ProjectileLaunchSpecification.Producer
									.MAGIC_SCRIPTED_EFFECT);
						if (fearResources == null) {
							return;
						}
						final int fearExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));

						getPlayer().getWorld().getServer().getGameEventHandler().add(new CustomProjectileEvent(
							getPlayer().getWorld(), getPlayer(), affectedMob,
							ProjectileLaunchSpecification.builder(
								ProjectileLaunchSpecification.Producer.MAGIC_SCRIPTED_EFFECT,
								0, 1)
								.chase(setChasing)
								.build(), fearResources) {
							@Override
							public void doSpell() {
								// https://www.tip.it/runescape/times/view/615-forever-runescape-part-1
								// https://web.archive.org/web/20010410193705/http://www.geocities.com/ngrunescape/magic.html
								if (affectedMob.inCombat()) {
									((Npc)affectedMob).getBehavior().retreat();
									//This sends the message to the caster, which may not be the player in combat. Probably not correct?
									//retreat() already sends the message to the actual opponent.
									//getPlayer().message("Your opponent is retreating");
								}
							}
						});

						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(fearResources,
							getPlayer(), spell, fearExperienceBefore, true);
						break;

					case CONFUSE_R:
						double reduceBy = 0.02; // to date not known percentage, but possible
						int[] stats = CombatEffectUtil.remapLegacyPlayerMeleeStats(affectedMob, Skill.ATTACK.id(), Skill.DEFENSE.id());
						for (int affectedStat : stats) {
							if (affectedMob.getSkills().getLevel(affectedStat) < affectedMob.getSkills().getMaxStat(affectedStat)) {
								getPlayer().playerServerMessage(MessageType.QUEST, "Your opponent already has weakened stats");
								return;
							}
						}

						final ProjectileResourceLedger confuseResources =
							consumeProjectileSpellRunes(getPlayer(), spell,
								capeActivated, ProjectileLaunchSpecification.Producer
									.MAGIC_SCRIPTED_EFFECT);
						if (confuseResources == null) {
							return;
						}
						final int confuseExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));

						getPlayer().getWorld().getServer().getGameEventHandler().add(new CustomProjectileEvent(
							getPlayer().getWorld(), getPlayer(), affectedMob,
							ProjectileLaunchSpecification.builder(
								ProjectileLaunchSpecification.Producer.MAGIC_SCRIPTED_EFFECT,
								0, 1)
								.chase(setChasing)
								.build(), confuseResources) {
							@Override
							public void doSpell() {
								boolean reduced = false;
								for (int stat : stats) {
									int lowerBy = (int) Math.ceil((affectedMob.getSkills().getLevel(stat) * reduceBy));
									int newStat = affectedMob.getSkills().getLevel(stat) - lowerBy;
									reduced |= affectedMob.getSkills().setLevelFromStatReduction(stat, newStat);
								}

								// https://web.archive.org/web/20010410193705/http://www.geocities.com:80/ngrunescape/magic.html
								if (affectedMob.isPlayer() && reduced) {
									((Player) affectedMob).message("Your Attack and Defense have been lowered from a confuse spell!");
								}
							}
						});
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(confuseResources,
							getPlayer(), spell, confuseExperienceBefore, true);
						return;

					/*
					 * Confuse, reduces attack by 5% Weaken, reduces strength by 5%
					 * Curse reduces defense by 5%
					 *
					 * Vulnerability, reduces defense by 10% Enfeeble, reduces
					 * strength by 10% Stun, reduces attack by 10%
					 */
					case CONFUSE:
					case WEAKEN:
					case CURSE:
					case VULNERABILITY:
					case ENFEEBLE:
					case STUN:
						double lowersBy = 0.0;
						int affectsStat = -1;
						final String message;

						if (spellEnum == Spells.CONFUSE) {
							lowersBy = 0.05;
							affectsStat = Skill.ATTACK.id();
							message = "Your attack has been reduced by a confuse spell!";
						} else if (spellEnum == Spells.WEAKEN) {
							lowersBy = 0.05;
							affectsStat = Skill.STRENGTH.id();
							message = "Your strength has been reduced by a weaken spell!";
						} else if (spellEnum == Spells.CURSE) {
							lowersBy = 0.05;
							affectsStat = Skill.DEFENSE.id();
							message = "Your defense has been reduced by a curse spell!";
						} else if (spellEnum == Spells.VULNERABILITY) {
							lowersBy = 0.10;
							affectsStat = Skill.DEFENSE.id();
							message = "Your defense has been reduced by a vulnerability spell!";
						} else if (spellEnum == Spells.ENFEEBLE) {
							lowersBy = 0.10;
							affectsStat = Skill.STRENGTH.id();
							message = "Your strength has been reduced by an enfeeble spell!";
						} else if (spellEnum == Spells.STUN) {
							lowersBy = 0.10;
							affectsStat = Skill.ATTACK.id();
							message = "Your attack has been reduced by a stun spell!";
						} else {
							message = "Undefined spell";
						}
						affectsStat = CombatEffectUtil.remapLegacyPlayerMeleeStat(affectedMob, affectsStat);
						final String statName = affectsStat == Skill.MELEE.id()
							? "melee"
							: getPlayer().getWorld().getServer().getConstants().getSkills().getSkill(affectsStat).getDisplayName().toLowerCase();
						final String playerMessage;
						if (spellEnum == Spells.CONFUSE) {
							playerMessage = "Your " + statName + " has been reduced by a confuse spell!";
						} else if (spellEnum == Spells.WEAKEN) {
							playerMessage = "Your " + statName + " has been reduced by a weaken spell!";
						} else if (spellEnum == Spells.CURSE) {
							playerMessage = "Your " + statName + " has been reduced by a curse spell!";
						} else if (spellEnum == Spells.VULNERABILITY) {
							playerMessage = "Your " + statName + " has been reduced by a vulnerability spell!";
						} else if (spellEnum == Spells.ENFEEBLE) {
							playerMessage = "Your " + statName + " has been reduced by an enfeeble spell!";
						} else if (spellEnum == Spells.STUN) {
							playerMessage = "Your " + statName + " has been reduced by a stun spell!";
						} else {
							playerMessage = message;
						}

						/* How much to lower the stat */
						int lowerBy = (int) Math.ceil((affectedMob.getSkills().getLevel(affectsStat) * lowersBy));
						/* New current level */
						final int newStat = affectedMob.getSkills().getLevel(affectsStat) - lowerBy;
						if (affectedMob.getSkills().getLevel(affectsStat) < affectedMob.getSkills().getMaxStat(affectsStat)) {
							final String skillName = getPlayer().getWorld().getServer().getConstants().getSkills().getSkill(affectsStat).getDisplayName().toLowerCase();
							getPlayer().playerServerMessage(MessageType.QUEST, "Your opponent already has weakened " + skillName);
							return;
						}
						final ProjectileResourceLedger debuffResources =
							consumeProjectileSpellRunes(getPlayer(), spell,
								capeActivated, ProjectileLaunchSpecification.Producer
									.MAGIC_SCRIPTED_EFFECT);
						if (debuffResources == null) {
							return;
						}
						final int debuffExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));
						final int stat = affectsStat;
						getPlayer().getWorld().getServer().getGameEventHandler().add(new CustomProjectileEvent(
							getPlayer().getWorld(), getPlayer(), affectedMob,
							ProjectileLaunchSpecification.builder(
								ProjectileLaunchSpecification.Producer.MAGIC_SCRIPTED_EFFECT,
								0, 1)
								.chase(setChasing)
							.build(), debuffResources) {
							@Override
							public void doSpell() {
								if (affectedMob.getSkills().setLevelFromStatReduction(stat, newStat)
										&& affectedMob.isPlayer()) {
									((Player) affectedMob).message(playerMessage);
								}
							}
						});
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(debuffResources,
							getPlayer(), spell, debuffExperienceBefore, true);
						return;
					case CRUMBLE_UNDEAD:
						if (affectedMob.isPlayer()) {
							getPlayer().message("You can not use this spell on a Player");
							return;
						}
						Npc n = (Npc) affectedMob;
						String npcName = n.getDef().getName().toLowerCase();
						boolean isCrumbleTarget = npcName.contains("skeleton") || npcName.contains("zombie") || npcName.contains("ghost");
						if (!isCrumbleTarget) {
							getPlayer().playerServerMessage(MessageType.QUEST, "This spell can only be used on skeletons, zombies and ghosts");
							return;
						}

						final ProjectileResourceLedger crumbleResources =
							consumeCombatAttackRunes(getPlayer(), spell, spellEnum,
								capeActivated,
								ProjectileLaunchSpecification.Producer.PLAYER_MAGIC);
						if (crumbleResources == null) {
							return;
						}
                        final com.openrsc.server.model.combat.AttackCommitment crumbleAttack = com.openrsc.server.model.combat.AttackState.commitAttack(getPlayer(), affectedMob);
                        final com.openrsc.server.model.combat.AttackRoll crumbleRoll = crumbleAttack.isSuppressed() ? com.openrsc.server.model.combat.AttackRoll.normal(0) : CombatFormula.rollMagicDamage(getPlayer(),affectedMob,Constants.CRUMBLE_UNDEAD_MAX);
                        int damaga = crumbleRoll.getDamage();
						final int crumbleExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));
						getPlayer().getWorld().getServer().getGameEventHandler().add(
							new ProjectileEvent(getPlayer().getWorld(), getPlayer(),
								affectedMob, ProjectileLaunchSpecification.builder(
									ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,
									damaga, 1)
									.chase(setChasing)
									.attackCommitment(crumbleAttack).attackRoll(crumbleRoll).build(), crumbleResources));
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(crumbleResources,
							getPlayer(), spell, crumbleExperienceBefore, true);
						return;

					case IBAN_BLAST:
						if (getPlayer().getQuestStage(Quests.UNDERGROUND_PASS) != -1) {
							getPlayer().message("you need to complete underground pass quest to cast this spell");
							return;
						}
						if (!hasIbanBlastStaffEquipped(player)) {
							getPlayer().message("you need the staff of iban or staff of power to cast this spell");
							return;
						}
						final ProjectileResourceLedger ibanResources =
							consumeCombatAttackRunes(getPlayer(), spell, spellEnum,
								capeActivated, ProjectileLaunchSpecification.Producer
									.PLAYER_IBAN_MAGIC);
						if (ibanResources == null) {
							return;
						}
                        final com.openrsc.server.model.combat.AttackCommitment ibanAttack = com.openrsc.server.model.combat.AttackState.commitAttack(getPlayer(), affectedMob);
						final int ibanExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));
						final double ibanDamageCapPercent = SpellClassification.getSpellDamageCapPercent(spellEnum);
						final com.openrsc.server.model.combat.AttackRoll ibanRoll = ibanAttack.isSuppressed() ? com.openrsc.server.model.combat.AttackRoll.normal(0) : CombatFormula.rollMagicDamage(getPlayer(), affectedMob, 15, ibanDamageCapPercent);
                        final int ibanPrimaryDamage = ibanRoll.getDamage();
						getPlayer().getWorld().getServer().getGameEventHandler().add(
							new ProjectileEvent(getPlayer().getWorld(), getPlayer(),
								affectedMob, ProjectileLaunchSpecification.builder(
									ProjectileLaunchSpecification.Producer.PLAYER_IBAN_MAGIC,
									ibanPrimaryDamage, 4)
									.chase(setChasing)
									.presentation(Projectile.ELECTRIC_DISC,
										CombatEffect.IBAN_BLAST, true)
									.attackCommitment(ibanAttack).attackRoll(ibanRoll).build(), ibanResources));
						getPlayer().getWorld().getServer().getGameEventHandler().add(new MiniEvent(getPlayer().getWorld(), getPlayer(), getPlayer().getConfig().GAME_TICK, "Iban blast area effect") {
							@Override
							public void action() {
								if (!ibanAttack.isSuppressed()) applyIbanBlastAreaEffects(
									getPlayer(), affectedMob, getUUID());
							}
						});
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(ibanResources,
							getPlayer(), spell, ibanExperienceBefore, true);
						break;
					case CLAWS_OF_GUTHIX:
					case CLAW_OF_GUTHIX:
						isClaws = true;
					case SARADOMIN_STRIKE:
					case SARADOMIN_SOUL_SLASH:
					case FLAMES_OF_ZAMORAK:
					case ZAMORAKS_APOCOLYPSE:
						if (!getPlayer().getCarriedItems().getEquipment().hasEquipped(ItemId.STAFF_OF_GUTHIX.id())
							&& SpellClassification.isGuthixGodSpell(spellEnum)) {
							getPlayer().message("You lack the necessary holy artifact");
							return;
						}
						if (!getPlayer().getCarriedItems().getEquipment().hasEquipped(ItemId.STAFF_OF_SARADOMIN.id())
							&& SpellClassification.isSaradominGodSpell(spellEnum)) {
							getPlayer().message("You lack the necessary holy artifact");
							return;
						}
						if (!getPlayer().getCarriedItems().getEquipment().hasEquipped(ItemId.STAFF_OF_ZAMORAK.id())
							&& SpellClassification.isZamorakGodSpell(spellEnum)) {
							getPlayer().message("You lack the necessary holy artifact");
							return;
						}

						if(getPlayer().getConfig().WANT_OPENPK_POINTS) {
							if (getPlayer().getLocation().inWilderness() && !getPlayer().getLocation().inMageArena()
								&& (getPlayer().getLocation().wildernessLevel() < getPlayer().getWorld().godSpellsStart
										|| getPlayer().getLocation().wildernessLevel() > getPlayer().getWorld().godSpellsMax)) {
							getPlayer().message("God spells can only be used in wild levels: " + getPlayer().getWorld().godSpellsStart + " - "
									+ getPlayer().getWorld().godSpellsMax);
								return;
							}
						}

						final ProjectileResourceLedger godSpellResources =
							consumeCombatAttackRunes(getPlayer(), spell, spellEnum,
								capeActivated,
								ProjectileLaunchSpecification.Producer.PLAYER_MAGIC);
						if (godSpellResources == null) {
							return;
						}
                        final com.openrsc.server.model.combat.AttackCommitment godAttack = com.openrsc.server.model.combat.AttackState.commitAttack(getPlayer(), affectedMob);
						final int godSpellExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));

						boolean giveExp = true;
						if (getPlayer().getWorld().getRegionManager()
								.findInteractionScenery(
									affectedMob.getLocation(),
									getPlayer()) == null) {
							// Authentically, the Guthix god spell only gave XP if the opponent was not stat drained already. Just RSC things...
							if (affectedMob.getConfig().WANT_BUGGED_CLAWS_XP && isClaws && affectedMob.getSkills().getLevel(Skill.DEFENSE.id()) < affectedMob.getSkills().getMaxStat(Skill.DEFENSE.id())) {
								giveExp = false;
							}

							if (!godAttack.isSuppressed()) godSpellObject(getPlayer(), affectedMob, spellEnum);
						}
						final int godSpellProjectile = SpellClassification.getGodSpellProjectileVisual(spellEnum);
						final int godSpellImpact = SpellClassification.getGodSpellImpactEffect(spellEnum);
						final com.openrsc.server.model.combat.AttackRoll godRoll = godAttack.isSuppressed() ? com.openrsc.server.model.combat.AttackRoll.normal(0) : CombatFormula.rollGodSpellDamage(getPlayer(), affectedMob, spellEnum);
                        final int primaryDamage = godRoll.getDamage();
						final ProjectileEvent godSpellEvent = new ProjectileEvent(
							getPlayer().getWorld(), getPlayer(), affectedMob,
							ProjectileLaunchSpecification.builder(
								ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,
								primaryDamage, 1)
								.chase(setChasing)
								.presentation(godSpellProjectile, godSpellImpact, true)
								.attackCommitment(godAttack).attackRoll(godRoll).build(), godSpellResources);
						godSpellEvent.deferClericRally();
						getPlayer().getWorld().getServer().getGameEventHandler().add(godSpellEvent);
						getPlayer().getWorld().getServer().getGameEventHandler().add(new MiniEvent(getPlayer().getWorld(), getPlayer(), getPlayer().getConfig().GAME_TICK, "God spell area effect") {
							@Override
							public void action() {
								if (!godAttack.isSuppressed()) applyGodSpellAreaEffects(getPlayer(), affectedMob,
									spellEnum, primaryDamage, getUUID());
								godSpellEvent.resolveDeferredClericRally();
							}
						});
						finalizeSpell(getPlayer(), spell, DEFAULT, giveExp);
						completeProjectileSpellResources(godSpellResources,
							getPlayer(), spell, godSpellExperienceBefore, giveExp);
						break;

					case CHILL_BOLT:
					case SHOCK_BOLT:
					case ELEMENTAL_BOLT:
					case WIND_BOLT_R:
						final ProjectileResourceLedger boltResources =
							consumeCombatAttackRunes(getPlayer(), spell, spellEnum,
								capeActivated,
								ProjectileLaunchSpecification.Producer.PLAYER_MAGIC);
						if (boltResources == null) {
							return;
						}
                        final com.openrsc.server.model.combat.AttackCommitment boltAttack = com.openrsc.server.model.combat.AttackState.commitAttack(getPlayer(), affectedMob);
						final int boltExperienceBefore = getPlayer().getSkills()
							.getExperience(getMagicId(getPlayer(), spell));

						double maxR = getPlayer().getWorld().getServer().getConstants().getSpellDamages().getSpellDamage(spellEnum, entityType, SpellDamages.MagicType.GOODEVILMAGIC);
						maxR = applyElementalRingDamageBonus(getPlayer(), spellEnum, maxR);

						final com.openrsc.server.model.combat.AttackRoll boltRoll = boltAttack.isSuppressed() ? com.openrsc.server.model.combat.AttackRoll.normal(0) : CombatFormula.rollMagicDamage(getPlayer(), affectedMob, maxR);
                        final int damageR = boltRoll.getDamage();

						getPlayer().getWorld().getServer().getGameEventHandler().add(
							new ProjectileEvent(getPlayer().getWorld(), getPlayer(),
								affectedMob, ProjectileLaunchSpecification.builder(
									ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,
									damageR, 1)
									.chase(setChasing)
									.attackCommitment(boltAttack).attackRoll(boltRoll).build(), boltResources));
						getPlayer().setKillType(KillType.MAGIC);
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(boltResources,
							getPlayer(), spell, boltExperienceBefore, true);
						break;

					default:
						final ProjectileResourceLedger defaultSpellResources =
							consumeCombatAttackRunes(getPlayer(), spell, spellEnum,
								capeActivated,
								ProjectileLaunchSpecification.Producer.PLAYER_MAGIC);
						if (defaultSpellResources == null) {
							return;
						}
                        final com.openrsc.server.model.combat.AttackCommitment defaultAttack = com.openrsc.server.model.combat.AttackState.commitAttack(getPlayer(), affectedMob);
						final int defaultSpellExperienceBefore =
							getPlayer().getSkills().getExperience(
								getMagicId(getPlayer(), spell));
						// SALARIN THE TWISTED - STRIKE SPELLS
						if (affectedMob.getID() == NpcId.SALARIN_THE_TWISTED.id() && (spellEnum == Spells.WIND_STRIKE
							|| spellEnum == Spells.WATER_STRIKE || spellEnum == Spells.EARTH_STRIKE
							|| spellEnum == Spells.FIRE_STRIKE)) {
							final int firstDamage;
							final int secondAdditionalDamage;
							if (spellEnum == Spells.FIRE_STRIKE) {
								firstDamage = 12;
								secondAdditionalDamage = com.openrsc.server.model.combat.CombatLuck.higher(getPlayer(),com.openrsc.server.runtime.ProductionGameRandom.INSTANCE,()->DataConversions.getRandom().nextInt(5)); // 4 // max.
							} else if (spellEnum == Spells.EARTH_STRIKE) {
								firstDamage = 11;
								secondAdditionalDamage = com.openrsc.server.model.combat.CombatLuck.higher(getPlayer(),com.openrsc.server.runtime.ProductionGameRandom.INSTANCE,()->DataConversions.getRandom().nextInt(4)); // 3 // max.
							} else if (spellEnum == Spells.WATER_STRIKE) {
								firstDamage = 10;
								secondAdditionalDamage = com.openrsc.server.model.combat.CombatLuck.higher(getPlayer(),com.openrsc.server.runtime.ProductionGameRandom.INSTANCE,()->DataConversions.getRandom().nextInt(3)); // 2 // max.
							} else {
								firstDamage = 9;
								secondAdditionalDamage = com.openrsc.server.model.combat.CombatLuck.higher(getPlayer(),com.openrsc.server.runtime.ProductionGameRandom.INSTANCE,()->DataConversions.getRandom().nextInt(2)); // 1 // max														// max.
							}
							// Shout message from NPC when being maged
							affectedMob.getUpdateFlags().setChatMessage(new ChatMessage(affectedMob, "Aaarrgh my head", getPlayer()));
							// Fixed-damage primary still has explicit authored critical provenance.
                            final com.openrsc.server.model.combat.AttackRoll salarinRoll = defaultAttack.isSuppressed()
                                ? com.openrsc.server.model.combat.AttackRoll.normal(0)
                                : com.openrsc.server.content.cleric.runtime.ClericCriticalRuntime.primaryRoll(
                                    getPlayer(), affectedMob, firstDamage, true, CombatStyle.MAGIC, () -> firstDamage);
							// Deal first damage
							getPlayer().getWorld().getServer().getGameEventHandler().add(
								new ProjectileEvent(getPlayer().getWorld(), getPlayer(),
									affectedMob, ProjectileLaunchSpecification.builder(
									ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,
									salarinRoll.getDamage(), 1)
									.attackRoll(salarinRoll)
									.attackCommitment(defaultAttack).build(), defaultSpellResources));
							// Deal Second Damage
							getPlayer().getWorld().getServer().getGameEventHandler().add(new MiniEvent(getPlayer().getWorld(), getPlayer(), getPlayer().getConfig().GAME_TICK, "Salarin the Twisted Strike") {
								@Override
								public void action() {
									if (defaultAttack.isSuppressed()) return;
                                    int appliedSecondDamage = secondAdditionalDamage;
									if (affectedMob.isPlayer()) {
										appliedSecondDamage = ((Player) affectedMob).applyPotionMagicDamageReduction(appliedSecondDamage);
									}
									final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
										getPlayer(), affectedMob,
										DamageRequest.SourceCategory.OWNED_EFFECT,
										SecondaryEffectPolicy.DELAYED_SALARIN_STRIKE_SECONDARY
											.getStableKey(), appliedSecondDamage)
										.eventId(getUUID())
										.style(CombatStyle.MAGIC)
										.presentation(DamageRequest.Presentation.DAMAGE_ONLY)
										.build();
									final DamageResult damageResult = affectedMob.getWorld()
										.getServer().getResolvedDamageTransaction()
										.apply(damageRequest);
									if (affectedMob.isNpc() && appliedSecondDamage > 0) {
										((Npc) affectedMob).addMageDamage(getPlayer(),
											damageResult.getLegacyDamageDealt());
									}
									if (affectedMob.isPlayer()) {
										if (getPlayer().getConfig().WANT_PARTIES) {
											if(getPlayer().getParty() != null){
												getPlayer().getParty().sendParty();
											}
										}
									}
									if (affectedMob.getSkills().getLevel(Skill.HITS.id()) <= 0) {
										affectedMob.killedBy(getPlayer());
									}

								}
							});
							// Send finalize spell without giving XP
							getPlayer().lastCast = System.currentTimeMillis();
							getPlayer().playerServerMessage(MessageType.QUEST, "Cast spell successfully");
							// Note: it is authentic not to play the "spellok" sound when casting mind spells on Salarin. See kRiStOf/Salarin The Twisted
							getPlayer().setCastTimer();
							getPlayer().scheduleCombatCast();
							completeProjectileSpellResources(defaultSpellResources,
								getPlayer(), spell, defaultSpellExperienceBefore, false);
							return;
						}

						double max = getPlayer().getWorld().getServer().getConstants().getSpellDamages().getSpellDamage(spellEnum, entityType, SpellDamages.MagicType.MODERNMAGIC);
						max = applyElementalRingDamageBonus(getPlayer(), spellEnum, max);

						// Chaos gauntlets let mind-rune spells hit at the chaos-rune spell cap.
						final boolean chaosGauntletBonus = getPlayer().getCarriedItems().getEquipment().hasEquipped(ItemId.GAUNTLETS_OF_CHAOS.id())
							&& getPlayer().getCache().getInt("famcrest_gauntlets") == Gauntlets.CHAOS.id();
						double damageCapPercent = chaosGauntletBonus && SpellClassification.isMindSpell(spellEnum)
							? 0.60D
							: SpellClassification.getSpellDamageCapPercent(spellEnum);
						if (SpellClassification.isMindSpell(spellEnum)) {
							damageCapPercent += getPlayer().getMindRobeSpellCapBonus();
						}

						final int thunderSpireTier = com.openrsc.server.content.monsterslayer.SlayerRewardCombat.thunderTier(getPlayer(), spellEnum);
						damageCapPercent = com.openrsc.server.content.monsterslayer.SlayerRewardCombat.thunderCap(thunderSpireTier, damageCapPercent);
						final com.openrsc.server.model.combat.AttackRoll defaultRoll = defaultAttack.isSuppressed() ? com.openrsc.server.model.combat.AttackRoll.normal(0) : CombatFormula.rollMagicDamage(getPlayer(), affectedMob, max, damageCapPercent);
                        final int damage = defaultRoll.getDamage();

						final int windAccuracyDebuffPercent = SpellClassification.isAirSpell(spellEnum)
							? SpellClassification.getWindAccuracyDebuffPercent(spellEnum) : 0;
						final int waterMaxHitDebuffPercent = SpellClassification.isWaterSpell(spellEnum)
							? SpellClassification.getWaterMaxHitDebuffPercent(spellEnum) : 0;
						final int earthAttackSpeedDebuffPercent = SpellClassification.isEarthSpell(spellEnum)
							? SpellClassification.getEarthAttackSpeedDebuffPercent(spellEnum) : 0;
						final int fireDefenseDebuffPercent = SpellClassification.isFireSpell(spellEnum)
							? SpellClassification.getFireDefenseDebuffPercent(spellEnum) : 0;
						final int startleProcChancePercent = SpellClassification.getStartleProcChancePercent(spellEnum);
						final int acidPoisonPower = SpellClassification.getAcidPoisonPower(spellEnum);
						final int frostbiteProcChancePercent = SpellClassification.getFrostbiteProcChancePercent(spellEnum);
						final int splinterProcChancePercent = SpellClassification.getSplinterProcChancePercent(spellEnum);

						final int projectileVisual = SpellClassification.getSpellProjectileVisual(spellEnum);
						final int impactEffect = SpellClassification.getSpellImpactEffect(spellEnum);
						magicDebug(getPlayer(), "spell_projectile_enqueue spell=" + describeSpell(spellEnum, spell)
							+ " target=" + describeMob(affectedMob) + " damage=" + damage
							+ " max=" + max + " projectile=" + projectileVisual + " impact=" + impactEffect);
						getPlayer().getWorld().getServer().getGameEventHandler().add(
							new ProjectileEvent(getPlayer().getWorld(), getPlayer(),
								affectedMob, ProjectileLaunchSpecification.builder(
									ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,
									damage, 1)
									.chase(setChasing)
									.elementalImpact(getPlayer().getConfig().WANT_MYWORLD ? SpellClassification.impact(spellEnum) : null)
									.elementalDebuffs(windAccuracyDebuffPercent,
										waterMaxHitDebuffPercent,
										earthAttackSpeedDebuffPercent,
										fireDefenseDebuffPercent)
									.magicElement(SpellClassification.getResistanceElement(spellEnum, affectedMob.isNpc()))
									.presentation(projectileVisual, impactEffect,
										SpellClassification.shouldShowSpellProjectile(
											spellEnum, impactEffect))
									.dualElementProcs(startleProcChancePercent,
										acidPoisonPower, frostbiteProcChancePercent,
										splinterProcChancePercent)
									.bloodSpell(SpellClassification.isBloodSpell(spell))
									.thunderSpire(thunderSpireTier, max)
									.attackCommitment(defaultAttack).attackRoll(defaultRoll).build(), defaultSpellResources));
						getPlayer().setKillType(KillType.MAGIC);
						finalizeSpell(getPlayer(), spell, DEFAULT);
						completeProjectileSpellResources(defaultSpellResources,
							getPlayer(), spell, defaultSpellExperienceBefore, true);
						break;
				}
			}
		};
		player.setWalkToAction(approach);
		if (transactional) {
			player.getAttackTransaction().bindApproach(intent, approach);
		}
	}

	private Mob getSelfHealRetaliationTarget(Player player, SpellStruct payload) {
		if (payload.getOpcode() != OpcodeIn.CAST_ON_SELF
			|| !SpellClassification.isHealSpell(payload.spell)
			|| !player.getAutoRetaliate()) {
			return null;
		}

		Mob retaliationTarget = getIncomingPvmAttacker(player, player.getOpponent());
		if (retaliationTarget != null) {
			return retaliationTarget;
		}

		retaliationTarget = getIncomingPvmAttacker(player, player.getLastOpponent());
		if (retaliationTarget != null) {
			return retaliationTarget;
		}

		PvmMeleeEvent outgoingAttack = player.getPvmMeleeEvent();
		if (outgoingAttack != null && outgoingAttack.isRunning()) {
			retaliationTarget = getIncomingPvmAttacker(player, outgoingAttack.getTarget());
			if (retaliationTarget != null) {
				return retaliationTarget;
			}
		}

		Mob closestAttacker = null;
		int closestDistanceSquared = Integer.MAX_VALUE;
		for (Npc npc : player.getViewArea().getNpcsInView()) {
			retaliationTarget = getIncomingPvmAttacker(player, npc);
			if (retaliationTarget == null) {
				continue;
			}
			int distanceSquared = getDistanceSquared(player, retaliationTarget);
			if (distanceSquared < closestDistanceSquared) {
				closestAttacker = retaliationTarget;
				closestDistanceSquared = distanceSquared;
			}
		}
		return closestAttacker;
	}

	private Mob getIncomingPvmAttacker(Player player, Mob possibleAttacker) {
		if (possibleAttacker == null || !possibleAttacker.isNpc() || possibleAttacker.isRemoved()
			|| possibleAttacker.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return null;
		}

		PvmMeleeEvent incomingAttack = possibleAttacker.getPvmMeleeEvent();
		if (incomingAttack == null || !incomingAttack.isRunning() || incomingAttack.getTarget() != player) {
			return null;
		}
		return possibleAttacker;
	}

	private int getDistanceSquared(Mob first, Mob second) {
		int dx = first.getX() - second.getX();
		int dy = first.getY() - second.getY();
		return dx * dx + dy * dy;
	}

	private void resumeAutoRetaliateAfterSelfHeal(Player player, Mob retaliationTarget) {
		if (retaliationTarget == null || !player.getAutoRetaliate()
			|| player.getSkills().getLevel(Skill.HITS.id()) <= 0
			|| retaliationTarget.isRemoved()
			|| retaliationTarget.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}

		PvmMeleeEvent incomingAttack = retaliationTarget.getPvmMeleeEvent();
		if (incomingAttack == null || !incomingAttack.isRunning() || incomingAttack.getTarget() != player) {
			return;
		}

		PvmMeleeEvent outgoingAttack = player.getPvmMeleeEvent();
		if (outgoingAttack != null && outgoingAttack.isRunning()) {
			return;
		}

		if (!player.checkAttack(retaliationTarget, false)) {
			return;
		}
		player.startPvmCounterCombat(retaliationTarget);
	}

	private void applyGodSpellAreaEffects(final Player caster,
			final Mob primaryTarget, final Spells spellEnum,
			final int primaryDamage, final UUID eventId) {
		final boolean advancedSpell = SpellClassification.isAdvancedGodSpell(spellEnum);
		if (Summoning.isPlayerAreaEffectSuppressed(caster)) {
			applyGodSpellSpecialEffect(caster, primaryTarget, spellEnum, primaryDamage, true);
			applyGodSpellLifesteal(caster, spellEnum, Math.max(0, primaryDamage));
			return;
		}
		final double secondaryDamagePercent = advancedSpell ? 0.50D : 0.25D;
		final int secondaryMax = Math.max(1, (int) Math.ceil(CombatFormula.getGodSpellMax(caster, advancedSpell) * secondaryDamagePercent));
		int totalDamage = Math.max(0, primaryDamage);

		for (Npc npc : caster.getViewArea().getNpcsInView()) {
			if (npc == primaryTarget || !isValidGodSpellAreaTarget(primaryTarget, npc)) {
				continue;
			}
			final com.openrsc.server.model.combat.AttackRoll secondaryRoll =
                CombatFormula.rollSecondaryMagicDamage(caster, npc, secondaryMax);
            final int damage = secondaryRoll.getDamage();
			final int appliedDamage = applyGodSpellSecondaryDamage(
				caster, npc, damage,
				SecondaryEffectPolicy.DELAYED_GOD_SPELL_SECONDARY, eventId, secondaryRoll);
			totalDamage += appliedDamage;
			applyGodSpellSpecialEffect(caster, npc, spellEnum, appliedDamage, false);
		}

		if(primaryTarget instanceof Player) {
			for(Player target:com.openrsc.server.util.rsc.CombatEffectUtil.findPlayerOwnedPvpSplashTargets(caster,(Player)primaryTarget,2)) {
				com.openrsc.server.model.combat.AttackRoll roll=CombatFormula.rollSecondaryMagicDamage(caster,target,secondaryMax);
				int applied=com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(caster,primaryTarget,target,
					roll.getDamage(),com.openrsc.server.model.combat.CombatStyle.MAGIC,
					SecondaryEffectPolicy.DELAYED_GOD_SPELL_SECONDARY.getStableKey(),eventId,roll);
				totalDamage+=applied;
				applyGodSpellSpecialEffect(caster,target,spellEnum,applied,false);
			}
		}
		applyGodSpellSpecialEffect(caster, primaryTarget, spellEnum, primaryDamage, true);
		applyGodSpellLifesteal(caster, spellEnum, totalDamage);
	}

	private void applyIbanBlastAreaEffects(final Player caster,
			final Mob primaryTarget, final UUID eventId) {
		if (Summoning.isPlayerAreaEffectSuppressed(caster)) {
			return;
		}
		final int secondaryMax = 8;
		for (Npc npc : caster.getViewArea().getNpcsInView()) {
			if (npc == primaryTarget || !isValidIbanBlastAreaTarget(primaryTarget, npc)) {
				continue;
			}
			final com.openrsc.server.model.combat.AttackRoll secondaryRoll =
                CombatFormula.rollSecondaryMagicDamage(caster, npc, secondaryMax,
                    SpellClassification.getSpellDamageCapPercent(Spells.IBAN_BLAST));
            final int damage = secondaryRoll.getDamage();
			applyGodSpellSecondaryDamage(caster, npc, damage,
				SecondaryEffectPolicy.DELAYED_IBAN_BLAST_SECONDARY, eventId, secondaryRoll);
		}
		if(primaryTarget instanceof Player) {
			for(Player target:com.openrsc.server.util.rsc.CombatEffectUtil.findPlayerOwnedPvpSplashTargets(caster,(Player)primaryTarget,2)) {
				com.openrsc.server.model.combat.AttackRoll roll=CombatFormula.rollSecondaryMagicDamage(caster,target,secondaryMax,
					SpellClassification.getSpellDamageCapPercent(Spells.IBAN_BLAST));
				com.openrsc.server.model.combat.PlayerPvpCombat.secondaryDamage(caster,primaryTarget,target,
					roll.getDamage(),com.openrsc.server.model.combat.CombatStyle.MAGIC,
					SecondaryEffectPolicy.DELAYED_IBAN_BLAST_SECONDARY.getStableKey(),eventId,roll);
			}
		}
	}

	private boolean hasIbanBlastStaffEquipped(final Player player) {
		return player.getCarriedItems().getEquipment().hasEquipped(ItemId.STAFF_OF_IBAN.id())
			|| player.getCarriedItems().getEquipment().hasEquipped(ItemId.STAFF_OF_POWER.id());
	}

	private boolean isValidIbanBlastAreaTarget(final Mob primaryTarget, final Mob possibleTarget) {
		return possibleTarget != null && !possibleTarget.isRemoved()
			&& possibleTarget.isNpc()
			&& ((Npc) possibleTarget).getDef().isAttackable()
			&& !Summoning.isSummon(possibleTarget)
			&& possibleTarget.getSkills().getLevel(Skill.HITS.id()) > 0
			&& primaryTarget.getLocation().withinRange(possibleTarget.getLocation(), 2);
	}

	private boolean isValidGodSpellAreaTarget(final Mob primaryTarget, final Mob possibleTarget) {
		if (possibleTarget == null || possibleTarget.isRemoved()
			|| !possibleTarget.isNpc()
			|| !((Npc) possibleTarget).getDef().isAttackable()
			|| Summoning.isSummon(possibleTarget)
			|| possibleTarget.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return false;
		}
		return primaryTarget.getLocation().withinRange(possibleTarget.getLocation(), 2);
	}

	private int applyGodSpellSecondaryDamage(final Player caster, final Mob target, final int damage) {
		return applyGodSpellSecondaryDamage(caster, target, damage,
			SecondaryEffectPolicy.DELAYED_GOD_SPELL_SECONDARY, null);
	}

	private int applyGodSpellSecondaryDamage(final Player caster,
			final Mob target, int damage,
			final SecondaryEffectPolicy effectPolicy,
            final UUID eventId) {
        return applyGodSpellSecondaryDamage(caster, target, damage, effectPolicy, eventId,
            com.openrsc.server.model.combat.AttackRoll.normal(damage));
    }

    private int applyGodSpellSecondaryDamage(final Player caster, final Mob target, int damage,
            final SecondaryEffectPolicy effectPolicy, final UUID eventId,
            final com.openrsc.server.model.combat.AttackRoll attackRoll) {
        damage = com.openrsc.server.content.monsterslayer.DarkBeastCombat.mitigate(target, damage);
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return 0;
		}
		final int lastHits = target.getSkills().getLevel(Skill.HITS.id());
		final int appliedDamage;
		if (target.isNpc() && damage < lastHits) {
			final DamageRequest damageRequest = DamageRequest.resolvedLegacy(
				caster, target, DamageRequest.SourceCategory.OWNED_EFFECT,
				effectPolicy.getStableKey(), damage)
				.eventId(eventId)
				.style(CombatStyle.MAGIC)
				.hitSplatType(HitSplat.TYPE_STANDARD)
                .attackRoll(attackRoll)
				.build();
			final DamageResult damageResult = target.getWorld().getServer()
				.getResolvedDamageTransaction().apply(damageRequest);
			appliedDamage = damageResult.getLegacyDamageDealt();
		} else {
			// The compatibility helper invokes lethal death before presentation
			// and contribution. Preserve that path until death authority moves.
			target.damage(damage, HitSplat.TYPE_MAGIC);
			appliedDamage = Math.min(damage, lastHits);
		}
		if (target.isNpc()) {
			Npc npc = (Npc) target;
			npc.addMageDamage(caster, appliedDamage);
			if (!npc.isChasing() && !npc.inCombat() && npc.getCombatState() != CombatState.RUNNING) {
				npc.setChasing(caster);
			}
		}
		return appliedDamage;
	}

	private void applyGodSpellSpecialEffect(final Player caster, final Mob target, final Spells spellEnum,
											final int damage, final boolean primaryTarget) {
		if (damage <= 0 || target.getSkills().getLevel(Skill.HITS.id()) <= 0) {
			return;
		}
		final boolean advancedSpell = SpellClassification.isAdvancedGodSpell(spellEnum);
		if (SpellClassification.isGuthixGodSpell(spellEnum)) {
			applyGuthixGodSpellPoison(caster, target, advancedSpell, primaryTarget);
			return;
		}
		if (SpellClassification.isZamorakGodSpell(spellEnum)) {
			applyZamorakWithering(target, advancedSpell);
		}
	}

	private void applyGuthixGodSpellPoison(final Player caster, final Mob target, final boolean advancedSpell,
										   final boolean primaryTarget) {
		if (primaryTarget) {
			target.applyPoison(advancedSpell ? 40 : 20, advancedSpell ? 80 : 40, caster);
		} else {
			final double chance = advancedSpell ? 0.50D : 0.25D;
			if (!com.openrsc.server.model.combat.CombatLuck.favorable(caster,chance,()->DataConversions.getRandom().nextDouble(),()->DataConversions.getRandom().nextDouble()<chance)) {
				return;
			}
			target.applyPoison(advancedSpell ? 20 : 10, advancedSpell ? 40 : 20, caster);
		}
		if (target.isNpc()) {
			caster.message("@gr3@You @gr2@have @gr1@poisioned @gr2@the " + ((Npc) target).getDef().name + "!");
		}
	}

	private void applyZamorakWithering(final Mob target, final boolean advancedSpell) {
		final int percent = advancedSpell ? 20 : 10;
		target.applyWindDebuff(percent);
		target.applyWaterMaxHitDebuff(percent);
		com.openrsc.server.content.Slow.apply(target, advancedSpell ? 12 : 8,
			advancedSpell ? com.openrsc.server.content.Slow.CAP_TWO : com.openrsc.server.content.Slow.CAP_ONE);
		target.applyFireDefenseDebuff(percent);
	}

	private void applyGodSpellLifesteal(final Player caster, final Spells spellEnum, final int totalDamage) {
		if (!SpellClassification.isSaradominGodSpell(spellEnum) || totalDamage <= 0) {
			return;
		}
		final int currentHits = caster.getSkills().getLevel(Skill.HITS.id());
		final int maxHits = caster.getHealingMaximumHits();
		if (currentHits >= maxHits) {
			return;
		}
		final double lifestealPercent = SpellClassification.isAdvancedGodSpell(spellEnum) ? 0.20D : 0.10D;
		final int healing = Math.max(1, (int) Math.floor(totalDamage * lifestealPercent));
		final int nextHits = Math.min(maxHits, currentHits + healing);
		caster.getSkills().setLevel(Skill.HITS.id(), nextHits, true);
		final int healed = nextHits - currentHits;
		if (healed > 0) {
			caster.getUpdateFlags().addHitSplat(new HitSplat(caster, HitSplat.TYPE_HEAL, healed));
			ActionSender.sendStat(caster, Skill.HITS.id());
		}
	}

	private boolean canTeleport(Player player, SpellDef spell, Spells spellEnum) {
		boolean canTeleport = true;
        if (com.openrsc.server.util.rsc.TeleportRestrictions.isDuelBlocked(player)) {
            player.message("You cannot teleport during a duel.");
            return false;
        }
        if (com.openrsc.server.util.rsc.TeleportRestrictions.isLocationBlocked(player.getLocation())) {
			player.message("A mysterious force blocks your teleport spell!");
			player.message("You can't use teleport after level 20 wilderness");
			canTeleport = false;
		}
		// if (player.getLocation().inWilderness() && System.currentTimeMillis() - player.getCombatTimer() < 10000) {
		//	player.message("You need to stay out of combat for 10 seconds before using a teleport.");
		//	return;
		//}
		else if (player.getCarriedItems().getInventory().countId(ItemId.ANA_IN_A_BARREL.id()) > 0) {
			mes("You can't teleport while holding Ana,");
			delay(3);
			mes("It's just too difficult to concentrate.");
			delay(3);
			canTeleport = false;
		}
		else if (!player.getCache().hasKey("ardougne_scroll") && spellEnum == Spells.ARDOUGNE_TELEPORT) {
			player.message("You don't know how to cast this spell yet");
			player.message("You need to do the plague city quest");
			canTeleport = false;
		}
		else if (!player.getCache().hasKey("watchtower_scroll") && spellEnum == Spells.WATCHTOWER_TELEPORT) {
			player.message("You cannot cast this spell");
			player.message("You need to finish the watchtower quest first");
			canTeleport = false;
		}
		if (player.getLocation().inModRoom()) {
			canTeleport = false;
		}
		return canTeleport;
	}

	private void handleTeleport(Player player, SpellDef spell, Spells spellEnum) {
		if (!checkAndRemoveRunes(player, spell)) {
			return;
		}
		player.resetAllExceptDueling();
		player.setBusy(true);
		player.message("You begin charging the teleport spell");
		player.getUpdateFlags().setCombatEffect(new CombatEffect(player, CombatEffect.TELEPORT));
		player.getWorld().getServer().getGameEventHandler().add(new MiniEvent(player.getWorld(), player, TELEPORT_CHARGE_MS, "Teleport spell charge") {
			@Override
			public void action() {
				try {
					if (player.isRemoved() || player.getSkills().getLevel(Skill.HITS.id()) <= 0) {
						return;
					}
					completeTeleport(player, spell, spellEnum);
				} finally {
					player.setBusy(false);
				}
			}
		});
	}

	private void completeTeleport(Player player, SpellDef spell, Spells spellEnum) {
        if (com.openrsc.server.util.rsc.TeleportRestrictions.isBlocked(player)) {
            player.message("A mysterious force blocks your teleport spell!");
            return;
        }
		if (player.getLocation().inKaramja() || player.getLocation().inBrimhaven()) {
			while (player.getCarriedItems().getInventory().countId(ItemId.KARAMJA_RUM.id()) > 0) {
				player.getCarriedItems().remove(new Item(ItemId.KARAMJA_RUM.id()));
			}
		}
		if (player.getCarriedItems().hasCatalogID(ItemId.KARAMJA_RUM.id()) && (player.getLocation().inKaramja())) {
			player.getCarriedItems().remove(new Item(ItemId.KARAMJA_RUM.id()));
		}
		if (player.getCarriedItems().hasCatalogID(ItemId.PLAGUE_SAMPLE.id())) {
			player.message("the plague sample is too delicate...");
			player.message("it disintegrates in the crossing");
			while (player.getCarriedItems().getInventory().countId(ItemId.PLAGUE_SAMPLE.id()) > 0) {
				player.getCarriedItems().remove(new Item(ItemId.PLAGUE_SAMPLE.id()));
			}
		}
		switch (spellEnum) {
			case VARROCK_TELEPORT:
				player.teleport(120, 504, 0, false);
				break;
			case LUMBRIDGE_TELEPORT:
				player.teleport(120, 648, 0, false);
				break;
			case FALADOR_TELEPORT:
				player.teleport(312, 552, 0, false);
				break;
			case CAMELOT_TELEPORT:
				player.teleport(456, 456, 0, false);
				break;
			case ARDOUGNE_TELEPORT:
				player.teleport(588, 621, 0, false);
				break;
			case WATCHTOWER_TELEPORT:
				player.teleport(493, 693, -1, false);
				break;
			default:
				break;
		}
		finalizeSpellNoMessage(player, spell);
	}

	private void handleBoost(Player player, SpellDef spell, Spells spellEnum) {
		switch (spellEnum) {
			case BURST_OF_STRENGTH:
			case CAMOFLAUGE:
			case ROCK_SKIN:
			case THICK_SKIN:
				double raisesBy = 0.0;
				int affectedStat = -1;
				if (spellEnum == Spells.BURST_OF_STRENGTH) {
					raisesBy = 0.05;
					affectedStat = Skill.STRENGTH.id();
				} else if (spellEnum == Spells.THICK_SKIN) {
					raisesBy = 0.05;
					affectedStat = Skill.DEFENSE.id();
				} else if (spellEnum == Spells.ROCK_SKIN) {
					raisesBy = 0.10;
					affectedStat = Skill.DEFENSE.id();
				} else if (spellEnum == Spells.CAMOFLAUGE) {
					affectedStat = Skill.NONE.id();
				}
				if (affectedStat != Skill.NONE.id()) {
					affectedStat = CombatEffectUtil.remapLegacyPlayerMeleeStat(player, affectedStat);
				}

				if (!checkAndRemoveRunes(player, spell)) {
					return;
				}
				if (affectedStat != Skill.NONE.id()) {
					/* How much to boost the stat */
					int baseStat = player.getSkills().getLevel(affectedStat) > player.getSkills().getMaxStat(affectedStat) ? player.getSkills().getMaxStat(affectedStat) : player.getSkills().getLevel(affectedStat);
					if (player.getConfig().WAIT_TO_REBOOST && !isNormalLevel(player, affectedStat)) {
						player.playerServerMessage(MessageType.QUEST, "You already have boosted " + player.getWorld().getServer().getConstants().getSkills().getSkillDisplayName(affectedStat));
						return;
					}
					int newStat = baseStat
						+ DataConversions.roundUp(player.getSkills().getMaxStat(affectedStat) * raisesBy);
					boolean sendUpdate = player.getClientLimitations().supportsSkillUpdate;
					if (newStat > player.getSkills().getLevel(affectedStat)) {
						player.getSkills().setLevel(affectedStat, newStat, sendUpdate);
						if (!sendUpdate) {
							player.getSkills().sendUpdateAll();
						}
					}
				}
				finalizeSpell(player, spell, DEFAULT);
				return;
		}
	}

	private void handleHeal(Player player, SpellDef spell, Spells spellEnum, Mob retaliationTarget) {
		try {
			if (player.getAttribute(HEAL_SPELL_ACTIVE_KEY, false)) {
				player.message("A healing spell is already restoring your health");
				return;
			}
			final int currentHits = player.getSkills().getLevel(Skill.HITS.id());
			final int maxHits = player.getHealingMaximumHits();
			if (currentHits >= maxHits) {
				player.message("You are already at full health");
				return;
			}

			if (!checkAndRemoveRunes(player, spell)) {
				return;
			}

			final int healPerPulse = getHealSpellPulseAmount(player, spellEnum);
			final int effectType = SpellClassification.getHealCombatEffect(spellEnum);
			if (effectType > 0) {
				player.getUpdateFlags().setCombatEffect(new CombatEffect(player, effectType));
			}
			player.setAttribute(HEAL_SPELL_ACTIVE_KEY, true);
			final HealOverTimeEvent healEvent = new HealOverTimeEvent(player, healPerPulse, getHealSpellTickDelay(player));
			if (!player.getWorld().getServer().getGameEventHandler().add(healEvent)) {
				player.setAttribute(HEAL_SPELL_ACTIVE_KEY, false);
				player.message("A healing spell is already restoring your health");
				return;
			}
			finalizeSpell(player, spell, DEFAULT, true, false);
		} finally {
			resumeAutoRetaliateAfterSelfHeal(player, retaliationTarget);
		}
	}

	private int getHealSpellPulseAmount(final Player player, final Spells spellEnum) {
		if (spellEnum == Spells.STRONG_HEAL) {
			final int magicOffense = Math.max(0, player.getMagicOffense());
			return 2 + (magicOffense / 30);
		}
		final int magicPower = Math.max(0,
			player.getCarriedItems().getEquipment().getDisplayedMagicOffense());
		return getLesserHealPulseAmount(magicPower);
	}

	private int getLesserHealPulseAmount(final int magicPower) {
		return 1 + (Math.max(0, magicPower) / LESSER_HEAL_POWER_PER_PULSE);
	}

	private int getHealSpellTickDelay(final Player player) {
		final int gameTick = Math.max(1, player.getConfig().GAME_TICK);
		return Math.max(1, (HEAL_SPELL_INTERVAL_MS + gameTick - 1) / gameTick);
	}

	private static final class HealOverTimeEvent extends GameTickEvent {
		private final Player player;
		private final int healPerPulse;
		private int pulsesRemaining = HEAL_SPELL_PULSES;

		private HealOverTimeEvent(final Player player, final int healPerPulse, final int tickDelay) {
			super(player.getWorld(), player, tickDelay, "Heal spell over time", DuplicationStrategy.ONE_PER_MOB);
			this.player = player;
			this.healPerPulse = Math.max(1, healPerPulse);
		}

		@Override
		public void run() {
			if (player.isRemoved() || !player.loggedIn() || pulsesRemaining <= 0) {
				stop();
				return;
			}
			pulsesRemaining--;
			final int currentHits = player.getSkills().getLevel(Skill.HITS.id());
			final int maxHits = player.getHealingMaximumHits();
			if (currentHits < maxHits) {
				final int healed = Math.min(healPerPulse, maxHits - currentHits);
				player.getSkills().setLevel(Skill.HITS.id(), currentHits + healed, true);
				player.getUpdateFlags().addHitSplat(new HitSplat(player, HitSplat.TYPE_HEAL, healed));
				ActionSender.sendStat(player, Skill.HITS.id());
			}
			if (pulsesRemaining <= 0) {
				stop();
			}
		}

		@Override
		public void stop() {
			player.setAttribute(HEAL_SPELL_ACTIVE_KEY, false);
			super.stop();
		}
	}

	private void handleChargeOrb(Player player, GameObject gameObject, Spells spellEnum, SpellDef spell) {
		player.playerServerMessage(MessageType.QUEST,
			"Orb charging has been retired. Use a staff on the matching altar through Enchanting instead.");
	}

}
