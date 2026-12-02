package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.event.rsc.impl.projectile.MagicCombatEvent;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.event.rsc.impl.projectile.RangeEvent;
import com.openrsc.server.event.rsc.impl.projectile.ThrowingEvent;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import java.lang.reflect.Method;

final class CurrentSummonAssistCharacterization {
	private static final int Y = 469;

	static void zeroDamageAssist(final CurrentCombatHarness harness) throws Exception {
		harness.openCombatProjectileRectangle(436, 476, Y - 2, Y + 2);
		final Player caster = harness.player("assist mage", 439, Y);
		caster.getSkills().setTemporaryLevelAndMaxStat(Skill.SUMMONING.id(), 1, 1, false);
		caster.getClientLimitations().maxItemId = Integer.MAX_VALUE;
		if (!caster.getCarriedItems().getInventory().add(new Item(ItemId.LIFE_RUNE.id()))
			|| !caster.getCarriedItems().getInventory().add(new Item(ItemId.BODY_RUNE.id()))) {
			throw new AssertionError("Summoning runes could not be placed in inventory");
		}
		Summoning.castSummon(caster, 0);
		findEvent(caster, "MyWorld Summon Charge").run();
		final Npc spider = caster.getAttribute("myworld_manual_summon", null);
		if (spider == null || spider.getID() != NpcId.GIANT_SPIDER_LVL8.id()) {
			throw new AssertionError("Broodling Spider failed to summon");
		}

		try {
			final Npc magicTarget = harness.npc(NpcId.COW_ATTACKABLE.id(), 440, Y);
			caster.setMagicCombatEvent(new MagicCombatEvent(harness.world(), caster, 1, magicTarget, Spells.WIND_STRIKE));
			checkProjectileAssist(harness, caster, spider, magicTarget, 1, "Magic");
			caster.setMagicCombatEvent(null);

			final Npc rangedTarget = harness.npc(NpcId.COW_ATTACKABLE.id(), 441, Y);
			caster.setRangeEvent(new RangeEvent(harness.world(), caster, 1, rangedTarget));
			checkProjectileAssist(harness, caster, spider, rangedTarget, 2, "Ranged");
			caster.setRangeEvent(null);

			final Npc throwingTarget = harness.npc(NpcId.COW_ATTACKABLE.id(), 442, Y);
			caster.setThrowingEvent(new ThrowingEvent(harness.world(), caster, 1, throwingTarget));
			checkProjectileAssist(harness, caster, spider, throwingTarget, 2, "Thrown");
		} finally {
			Summoning.dismissAll(caster);
		}

		checkArmorAssist(harness, "assist hell", 454, NpcId.HELLHOUND,
			ItemId.HELLHOUND_COIF, ItemId.HELLHOUND_GLOVES, ItemId.HELLHOUND_BOOTS,
			ItemId.HELLHOUND_CHAPS, ItemId.HELLHOUND_CUIRASS);
		checkArmorAssist(harness, "assist wolf", 466, NpcId.GREY_WOLF,
			ItemId.WOLF_COIF, ItemId.WOLF_GLOVES, ItemId.WOLF_BOOTS,
			ItemId.WOLF_CHAPS, ItemId.WOLF_CUIRASS);
	}

	private static void checkArmorAssist(final CurrentCombatHarness harness, final String name,
			final int x, final NpcId expectedSummon, final ItemId... equipment) throws Exception {
		final Player owner = harness.player(name, x, Y);
		for (ItemId piece : equipment) {
			harness.equip(owner, piece.id(), 1);
		}
		Summoning.syncArmorSummon(owner);
		final Npc summon = owner.getAttribute("myworld_armor_summon", null);
		if (summon == null || summon.getID() != expectedSummon.id() || !Summoning.isArmorSummon(summon)) {
			throw new AssertionError(expectedSummon + " failed to summon from armor");
		}
		try {
			final Npc target = harness.npc(NpcId.COW_ATTACKABLE.id(), x + 1, Y);
			final int originalHits = target.getLevel(Skill.HITS.id());
			owner.startCombat(target);
			checkWaiting(summon, expectedSummon + " before first hit");

			final Method settle = PvmMeleeEvent.class.getDeclaredMethod("inflictDamage",
				Mob.class, Mob.class, int.class, boolean.class, boolean.class);
			settle.setAccessible(true);
			settle.invoke(owner.getPvmMeleeEvent(), owner, target, 0, true, false);
			checkWaiting(summon, expectedSummon + " after suppressed hit");

			settle.invoke(owner.getPvmMeleeEvent(), owner, target, 0, false, false);
			checkJoined(owner, summon, target, originalHits, expectedSummon.toString());
		} finally {
			Summoning.dismissAll(owner);
		}
	}

	private static void checkProjectileAssist(final CurrentCombatHarness harness, final Player owner,
			final Npc summon, final Npc target, final int projectileType, final String style) {
		checkWaiting(summon, style + " before first impact");
		final int originalHits = target.getLevel(Skill.HITS.id());
		new ProjectileEvent(harness.world(), owner, target, 0, projectileType, false).action();
		checkJoined(owner, summon, target, originalHits, style);
		summon.resetCombatEvent();
		summon.setOpponent(null);
	}

	private static void checkWaiting(final Npc summon, final String label) {
		findEvent(summon, "MyWorld Summon Runtime").run();
		if (summon.getPvmMeleeEvent() != null) {
			throw new AssertionError(label + ": summon attacked before an eligible hit");
		}
	}

	private static void checkJoined(final Player owner, final Npc summon, final Npc target,
			final int originalHits, final String label) {
		if (target.getLevel(Skill.HITS.id()) != originalHits || target.hasDamageFrom(owner)) {
			throw new AssertionError(label + ": the owner should have dealt zero damage");
		}
		findEvent(summon, "MyWorld Summon Runtime").run();
		final PvmMeleeEvent assist = summon.getPvmMeleeEvent();
		if (assist == null || !assist.isRunning() || assist.getTarget() != target) {
			throw new AssertionError(label + ": summon failed to attack after the owner hit zero");
		}
	}

	private static GameTickEvent findEvent(final Mob owner, final String descriptor) {
		return owner.getWorld().getServer().getGameEventHandler().getEvents().stream()
			.filter(event -> event.getOwner() == owner && descriptor.equals(event.getDescriptor()))
			.findFirst()
			.orElseThrow(() -> new AssertionError("Missing event: " + descriptor));
	}
}
