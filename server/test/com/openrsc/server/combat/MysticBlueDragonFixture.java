package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.Slow;
import com.openrsc.server.content.npccombat.CanonicalNpcCombat;
import com.openrsc.server.content.npccombat.ColdNpcCombat;
import com.openrsc.server.content.npccombat.MysticBlueDragon;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.event.rsc.impl.combat.scripts.all.DragonFireBreath;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.model.combat.AttackCommitment;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcMagicElement;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import java.util.ArrayList;

public final class MysticBlueDragonFixture {
	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	private static Player player(CurrentCombatHarness h, String name, int x, int y) throws Exception {
		Player p = h.player(name, x, y);
		p.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(), 99, 99, false);
		p.getCache().store("setting_auto_retaliate", false);
		h.recordOutgoingPackets(p);
		return p;
	}

	private static boolean marked(Player p) {
		return p.getUpdateFlags().getProjectiles().stream().anyMatch(v -> v.getType() == Projectile.MYSTIC_BLUE_ICE);
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.openCombatProjectileRectangle(445, 455, 445, 455);
			Npc dragon = h.npc(895, 450, 450);
			check(dragon.getCombatLevel() == 260, "computed dragon level " + dragon.getCombatLevel());
			check(dragon.isBoss() && h.world().getNpcDrops().isDragon(895)
				&& dragon.getMagicOffense() == 285 && dragon.getMeleeOffense() == 230, "dragon profile");
			check(ColdNpcCombat.adjust(dragon, NpcMagicElement.ICE, 10) == 9
				&& ColdNpcCombat.adjust(dragon, NpcMagicElement.FIRE, 10) == 11, "cold profile");
			Player primary = player(h, "primary", 452, 450);
			Player splash = player(h, "splash", 453, 451);
			Player behind = player(h, "behind", 449, 450);
			Player corner = player(h, "corner", 446, 446);
			Player outside = player(h, "outside", 455, 450);
			h.equip(splash, ItemId.ANTI_DRAGON_BREATH_SHIELD.id(), 1);
			check(!new DragonFireBreath().shouldExecute(dragon, primary), "no opening fire");
			check(MysticBlueDragon.canBreathe(dragon, primary) && !MysticBlueDragon.canBreathe(dragon, splash), "reach");
			MysticBlueDragon.attack(dragon, primary, true, 0, AttackCommitment.staggered());
			check(Slow.tier(primary) == 0, "suppressed breath");
			h.random().reset(7);
			h.random().scriptInts(39, 65, 13);
			check(dragon.getBehavior().tryCanonicalProjectileAttack(primary), "breath selected");
			check(primary.getLevel(Skill.HITS.id()) == 34 && splash.getLevel(Skill.HITS.id()) == 86,
				"unprotected and protected " + primary.getLevel(Skill.HITS.id()) + "/" + splash.getLevel(Skill.HITS.id()));
			check(Slow.tier(primary) == 1 && Slow.tier(splash) == 1 && Slow.tier(behind) == 0
				&& Slow.delay(splash, 3) == 4 && !marked(primary), "target-centered frost");
			check(!CanonicalNpcCombat.ready(dragon), "one shared cooldown");
			ArrayList<ActiveStatusEntry> hud = new ArrayList<>();
			Slow.appendStatus(primary, hud);
			check(hud.size() == 1 && hud.get(0).getRemainingSeconds() == 30, "HUD");
			h.clock().advanceMillis(29000);
			Slow.frostBreath(primary);
			Slow.chill(primary);
			check(Slow.tier(primary) == 5, "chill wins");
			Slow.clearChill(primary);
			h.clock().advanceMillis(1000);
			check(Slow.tier(primary) == 1 && Slow.tier(splash) == 0, "individual refresh");
			h.clock().advanceMillis(29000);
			check(Slow.tier(primary) == 0, "expiry");
			Slow.frostBreath(primary);
			Slow.clear(primary);
			check(Slow.tier(primary) == 0, "lifetime cleanup");
			for (int i = 0; i < 4; i++) h.advanceOneCombatTick();
			h.random().reset(73);
			h.random().scriptInts(40);
			check(dragon.getBehavior().tryCanonicalProjectileAttack(primary), "ice cast");
			check(marked(primary) && marked(splash) && marked(behind) && marked(corner) && !marked(outside),
				"four tiles around dragon");
			for (int i = 0; i < 2; i++) h.advanceOneCombatTick();
			check(behind.getLevel(Skill.HITS.id()) < 99 && corner.getLevel(Skill.HITS.id()) < 99
				&& outside.getLevel(Skill.HITS.id()) == 99, "ice damage settles");
			for (int i = 0; i < 2; i++) h.advanceOneCombatTick();
			check(!dragon.getBehavior().tryCanonicalProjectileAttack(outside), "out of range");
			h.random().reset(73);
			h.random().scriptInts(0);
			check(dragon.getBehavior().tryCanonicalProjectileAttack(corner) && marked(corner)
				&& Slow.tier(corner) == 0, "only magic available at four tiles");
			for (int i = 0; i < 4; i++) h.advanceOneCombatTick();
			h.random().reset(42);
			h.random().scriptInts(0, 1);
			PvmMeleeEvent melee = new PvmMeleeEvent(h.world(), dragon, behind);
			dragon.setPvmMeleeEvent(melee);
			melee.run();
			check(Slow.tier(behind) == 1 && !CanonicalNpcCombat.ready(dragon), "adjacent breath replaces melee");
			DragonFireBreath fire = new DragonFireBreath();
			for (int id = 877; id <= 881; id++) {
				Npc gem = h.npc(id, 450, 450);
				Player shielded = player(h, "shield" + id, 450, 451);
				h.equip(shielded, ItemId.ANTI_DRAGON_BREATH_SHIELD.id(), 1);
				check(fire.shouldExecute(gem, shielded), "legacy fire opener");
				fire.executeScript(gem, shielded);
				check(shielded.getLevel(Skill.HITS.id()) == 95 && Slow.tier(shielded) == 0, "gem fire " + id);
			}
			System.out.println("PASS Mystic Blue Dragon profile, breath, shield, splash, Slow HUD, cadence and ice area");
		}
	}
}
