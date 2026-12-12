package com.openrsc.server.combat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.npccombat.*;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerData;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.entity.npc.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import java.nio.file.Paths;

import static com.openrsc.server.model.entity.npc.NpcMagicElement.*;

public final class IceFiendFixture {
	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.server().getConfig().WANT_MYWORLD = true;
			Player p = h.player("ice test", 450, 450);
			h.recordOutgoingPackets(p);
			Npc fiend = h.npc(893, 451, 450);
			NpcCombatDefinition d = CanonicalNpcCombat.definition(fiend);
			check(fiend.getDef().combatLevel == 70 && fiend.getLevel(Skill.HITS.id()) == 75, "level and HP");
			check(d.tags().contains("family.demons") && h.world().getNpcDrops().isDemon(893), "demon");
			check(d.weight(CombatStyle.MELEE) == 70 && d.weight(CombatStyle.MAGIC) == 30, "weights");
			NpcAttackStyleProfile profile = NpcAttackStyleProfile.forNpc(fiend);
			check(profile == NpcAttackStyleProfile.MELEE_MAGIC && profile.getProjectileRange(fiend) == 5, "attack styles");
			check(Projectile.ICE_FIEND == 47 && Projectile.SHORTBOW_ARROW == 46, "wire ids");
			check(profile.getMagicElement(fiend) == ICE && profile.getMagicProjectileVisual(fiend) == Projectile.ICE_FIEND, "cast");
			for (int id : new int[]{135,158,254,263,893,22}) {
				Npc n = id == 893 ? fiend : h.npc(id, 452, 450);
				for (NpcMagicElement element : NpcMagicElement.values()) {
					int expected = id == 22 ? 20 : element == FIRE || element == THUNDER ? 22
						: element == WATER || element == ICE ? 18 : 20;
					check(ColdNpcCombat.adjust(n, element, 20) == expected, id + " " + element);
					check(ColdNpcCombat.adjust(n, element, 0) == 0, "miss");
				}
			}
			java.lang.reflect.Method resistance = Class.forName("com.openrsc.server.net.rsc.handlers.SpellClassification")
				.getDeclaredMethod("getResistanceElement", com.openrsc.server.constants.Spells.class, boolean.class);
			resistance.setAccessible(true);
			for (String spell : new String[]{"FIRE_STRIKE", "WATER_STRIKE", "THUNDER_BALL", "ICE_BURST", "WIND_STRIKE"}) {
				com.openrsc.server.constants.Spells id = com.openrsc.server.constants.Spells.valueOf(spell);
				NpcMagicElement element = (NpcMagicElement) resistance.invoke(null, id, true);
				NpcMagicElement expected = spell.startsWith("WIND") ? NONE : NpcMagicElement.valueOf(spell.split("_")[0]);
				check(element == expected, spell);
				if (element == WATER || element == THUNDER)
					check(resistance.invoke(null, id, false) == NONE, "PvP unchanged");
				int hp = fiend.getLevel(Skill.HITS.id());
				ProjectileEvent shot = new ProjectileEvent(h.world(), p, fiend, ProjectileLaunchSpecification.builder(
					ProjectileLaunchSpecification.Producer.PLAYER_MAGIC, 10, 1).magicElement(element).build());
				shot.action();
				shot.action();
				int loss = hp - fiend.getLevel(Skill.HITS.id());
				check(loss == (element == NONE ? 10 : element == FIRE || element == THUNDER ? 11 : 9), element + " loss " + loss);
			}
			for (int mask = 0; mask < 16; mask++) {
				final boolean stirge = (mask & 1) != 0, ice = (mask & 2) != 0, specter = (mask & 4) != 0, mystic = (mask & 8) != 0;
				MonsterSlayerData roster = MonsterSlayerData.load(Paths.get("conf/server/defs/extras/MonsterSlayer.json"),
					new MonsterSlayerData.ReferenceCatalog() {
						public boolean npcExists(int id) { return true; }
						public boolean npcAttackable(int id) { return true; }
						public boolean itemExists(int id) { return true; }
						public boolean npcSpawned(int id) { return id == 895 ? mystic : id == 894 ? specter : id == 893 ? ice : id != 882 || stirge; }
					}, true);
				check(roster.getRosterVersion() == 5 + mask, "placement version");
				check((roster.getTask("legends.mystic_blue_dragon.repeatable") != null) == mystic, "Mystic placement");
				check((roster.getTask("champions.frost_specters") != null) == specter, "Specter mandatory");
				check((roster.getTask("champions.frost_specters.repeatable") != null) == specter, "Specter repeatable");
				check((roster.getTask("champions.ice_fiends") != null) == ice, "mandatory");
				check((roster.getTask("champions.ice_fiends.repeatable") != null) == ice, "rotation");
			}
			System.out.println("PASS Ice Fiend combat and placement");
		}
	}
}
