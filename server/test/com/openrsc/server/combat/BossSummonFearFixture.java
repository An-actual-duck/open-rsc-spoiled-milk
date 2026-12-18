package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Summoning;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcBehavior;
import com.openrsc.server.model.entity.player.Player;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.json.JSONArray;
import org.json.JSONObject;

/** Exercise real summon casts and boss targeting in the isolated combat harness. */
public final class BossSummonFearFixture {
	private static final int IMP = 1, DOG = 10, X = 440, Y = 469;
	private static int serial;

	private static void check(boolean ok, String reason) {
		if (!ok) throw new AssertionError(reason);
	}

	private static Player owner(CurrentCombatHarness h) {
		Player p = h.player("pet" + (++serial), X, Y);
		p.getSkills().setTemporaryLevelAndMaxStat(Skill.SUMMONING.id(), 99, 99, false);
		p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
		for (ItemId item : new ItemId[]{ItemId.LIFE_RUNE, ItemId.BODY_RUNE, ItemId.SOUL_RUNE, ItemId.BONES, ItemId.ASHES}) {
			check(p.getCarriedItems().getInventory().add(new Item(item.id(), 4)), "cast materials");
		}
		return p;
	}

	private static GameTickEvent charge(Player p, int index) {
		Summoning.castSummon(p, index);
		return p.getWorld().getServer().getGameEventHandler().getEvents().stream()
			.filter(e -> e.getOwner() == p && e.isRunning() && "MyWorld Summon Charge".equals(e.getDescriptor()))
			.findFirst().orElseThrow(() -> new AssertionError("missing cast " + index));
	}

	private static Npc cast(Player p, int index) {
		charge(p, index).run();
		Npc pet = p.getAttribute("myworld_manual_summon", null);
		check(pet != null && !pet.isUnregistering(), "pet spawned");
		return pet;
	}

	private static void fled(Player p, Npc pet) {
		check(pet.isUnregistering() && p.getAttribute("myworld_manual_summon", null) == null, "dismissal");
		check(!Summoning.hasImpProtection(p) && !Summoning.isPlayerAreaEffectSuppressed(p), "protection cleared");
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			verify(h);
		}
	}

	static void verify(CurrentCombatHarness h) throws Exception {
		h.openCombatProjectileRectangle(X - 3, X + 3, Y - 3, Y + 3);
		Method scan = NpcBehavior.class.getDeclaredMethod("canAggro", Mob.class, long.class, boolean.class);
		scan.setAccessible(true);
		Npc cow = h.npc(NpcId.COW_ATTACKABLE.id(), X - 1, Y);
		Npc other = h.npc(NpcId.COW_ATTACKABLE.id(), X, Y + 1);
		JSONArray rows = new JSONObject(new String(Files.readAllBytes(Paths.get("conf/server/defs/NpcCombatMyWorld.json")), StandardCharsets.UTF_8))
			.getJSONArray("npcs");
		int bosses = 0;
		for (int i = 0; i < rows.length(); i++) {
			JSONObject row = rows.getJSONObject(i);
			if (!row.optBoolean("boss")) continue;
			Npc boss = h.npc(row.getInt("id"), X + 1, Y);
			check(boss.isBoss(), "boss classification");
			++bosses;
			for (int index : new int[]{IMP, DOG}) {
				Player p = owner(h);
				Npc pet = cast(p, index);
				if (index == DOG) {
					cow.setChasing(p);
					check(Summoning.isPlayerAreaEffectSuppressed(p), "dog suppresses splash");
					check(!Summoning.canSummonAttack(other, p), "dog still excludes a second ordinary enemy");
				} else {
					check(!(boolean)scan.invoke(cow.getBehavior(), p, System.currentTimeMillis(), true), "imp protects");
				}
				check((boolean)scan.invoke(boss.getBehavior(), p, System.currentTimeMillis(), true), "can target");
				check(!pet.isUnregistering(), "a candidate scan must not dismiss the pet");
				boss.setChasing(p);
				fled(p, pet);
				check(boss.getBehavior().getChaseTarget() == p && Summoning.canSummonAttack(other, p), "boss keeps chase");
				boss.getBehavior().disengageFrom(p);
				cow.getBehavior().disengageFrom(p);
			}

			Player p = owner(h);
			Npc pet = cast(p, DOG);
			p.setOpponent(boss);
			fled(p, pet);
			p.setOpponent(null);
			Player splash = owner(h);
			Npc imp = cast(splash, IMP);
			h.server().getResolvedDamageTransaction().apply(DamageRequest.resolvedLegacy(
				boss, splash, DamageRequest.SourceCategory.OWNED_EFFECT, "boss.area", 0)
				.style(CombatStyle.MAGIC).build());
			fled(splash, imp);

			Player caster = owner(h);
			GameTickEvent pending = charge(caster, DOG);
			boss.setChasing(caster);
			pending.run();
			check(caster.getAttribute("myworld_manual_summon", null) == null, "no recast during chase");
			check(caster.getCarriedItems().getInventory().countId(ItemId.LIFE_RUNE.id()) == 4, "no wasted runes");
			check(boss.getBehavior().getChaseTarget() == caster, "no forced disengagement");
			boss.getBehavior().disengageFrom(caster);
			Player spiderOwner = owner(h);
			Npc spider = cast(spiderOwner, 0);
			boss.setChasing(spiderOwner);
			Summoning.castSummon(spiderOwner, IMP);
			check(!spider.isUnregistering() && spiderOwner.getAttribute("myworld_manual_summon", null) == spider,
				"combat pet unaffected");
			check(h.server().getGameEventHandler().getEvents().stream()
				.noneMatch(e -> e.getOwner() == spiderOwner && e.isRunning()
					&& "MyWorld Summon Charge".equals(e.getDescriptor())), "blocked recast never starts");
			System.out.println("PASS " + row.getString("name"));
		}
		check(bosses >= 4, "missing boss entries");
	}
}
