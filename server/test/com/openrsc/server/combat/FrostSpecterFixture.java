package com.openrsc.server.combat;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcDrops;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.content.DropTable;
import com.openrsc.server.content.EnchantingItemEffects;
import java.util.HashSet;
import java.util.Set;
import com.openrsc.server.content.cleric.UndeadClassification;
import com.openrsc.server.content.npccombat.*;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.model.entity.npc.*;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.Projectile;
import java.util.List;

public final class FrostSpecterFixture {
	private static void check(boolean ok, String msg) {
		if (!ok) throw new AssertionError(msg);
	}

	private static Player player(CurrentCombatHarness h, String name, int x, int y) throws Exception {
		Player p = h.player(name,x,y);
		p.getCache().store("setting_auto_retaliate", false);
		h.recordOutgoingPackets(p);
		return p;
	}

	private static boolean marked(Player p) {
		return p.getUpdateFlags().getProjectiles().stream().anyMatch(v -> v.getType() == Projectile.FROST_SPECTER);
	}

	private static void loot(CurrentCombatHarness h, Player player) {
		NpcDrops drops = h.world().getNpcDrops();
		DropTable supplies = drops.getDropTable(894);
		check(supplies.getTotalWeight() == 128 && supplies.hasItemDrop(ItemId.COINS.id(), 80, 20, false)
			&& supplies.hasItemDrop(ItemId.TITAN_STEEL_SHURIKEN.id(), 25, 10, false)
			&& supplies.hasItemDrop(ItemId.ADAMANTITE_SHURIKEN.id(), 15, 6, false)
			&& supplies.hasItemDrop(ItemId.COSMIC_RUNE.id(), 12, 8, false)
			&& supplies.hasItemDrop(ItemId.DEATH_RUNE.id(), 10, 8, false), "supplies");
		check(supplies.hasItemDrop(ItemId.UNIDENTIFIED_CADANTINE.id(), 2, 10, true)
			&& supplies.hasItemDrop(ItemId.UNIDENTIFIED_DWARF_WEED.id(), 2, 10, true)
			&& supplies.hasItemDrop(ItemId.UNIDENTIFIED_TORSTOL.id(), 1, 4, true), "noted high herbs");
		// Force each key half on the nested roll and count how many base rolls reach it.
		for (int half = 0; half < 2; half++) {
			int key = (half == 0 ? ItemId.TOOTH_KEY_HALF : ItemId.LOOP_KEY_HALF).id();
			int hits = 0;
			for (int roll = 0; roll < 128; roll++) {
				h.random().reset(1);
				h.random().scriptInts(roll, 59 + half);
				for (Item item : supplies.rollPersonalLoot(player, 1.0))
					if (item.getCatalogId() == key) hits++;
			}
			check(hits == 16, "key half " + key + " accessible on " + hits + " of 128 rolls");
		}
		check(drops.getSlayerBaselineDrop(894) == null && drops.rollSlayerComponentDrops(894, player, 1).isEmpty(),
			"no hide or unique component");
		for (int id : new int[]{NpcId.ICE_GIANT.id(), FrostSpecter.ID}) {
			for (double share : new double[]{1.0, 0.5}) {
				double chance = share / 4096;
				h.random().reset(1);
				h.random().scriptDoubles(Math.nextDown(chance), chance);
				List<Item> win = drops.rollHiddenUniqueDrops(id, share);
				check(win.size() == 1 && win.get(0).getCatalogId() == ItemId.ICE_SWORD.id()
					&& win.get(0).getAmount() == 1, "Ice sword just below cutoff " + id);
				check(drops.rollHiddenUniqueDrops(id, share).isEmpty(), "Ice sword cutoff " + id);
			}
		}
		for (int roll : new int[]{0, 399, 400, 499}) {
			Set<Integer> gear = new HashSet<>();
			for (int index = 0; index < (roll < 400 ? 18 : 12); index++) {
				h.random().reset(1);
				h.random().scriptInts(roll, index);
				gear.add(drops.rollSlayerEquipmentDrops(894, player, 1).get(0).getCatalogId());
			}
			boolean master = roll < 400;
			int altar = master ? EnchantingItemEffects.COSMIC_ALTAR : EnchantingItemEffects.DEATH_ALTAR;
			check(gear.size() == (master ? 18 : 12)
				&& gear.contains((master ? ItemId.COSMIC_YEW_STAFF : ItemId.DEATH_EBONY_STAFF).id())
				&& gear.contains(EnchantingItemEffects.getWoolRobeProduct(altar, ItemId.WOOL_ROBE_TOP.id(), master ? 6 : 7)),
				"equipment pool " + roll);
		}
		h.random().reset(1);
		h.random().scriptInts(500);
		check(drops.rollSlayerEquipmentDrops(894, player, 1).isEmpty(), "equipment cutoff");
	}

	public static void main(String[] args) throws Exception {
		for (int x=-1; x<=1; x++) for (int y=-1; y<=1; y++) {
			if (x==0 && y==0) continue;
			int count=0;
			for(int dx=-3;dx<=3;dx++) for(int dy=-3;dy<=3;dy++)
				if(FrostSpecter.inCrescent(x,y,dx,dy)) count++;
			check(count==14 && FrostSpecter.inCrescent(x,y,2*x,2*y)
				&& FrostSpecter.inCrescent(x,y,2*y,-2*x) && FrostSpecter.inCrescent(x,y,-2*y,2*x)
				&& !FrostSpecter.inCrescent(x,y,-x,-y), "crescent "+x+","+y);
		}
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.openCombatProjectileRectangle(447,453,447,453);
			Npc n = h.npc(894,450,450);
			check(UndeadClassification.isUndead(n) && h.world().getNpcDrops().isBoneless(894)
				&& !h.world().getNpcDrops().isDemon(894), "undead drops");
			check(ColdNpcCombat.adjust(n, NpcMagicElement.FIRE, 10)==11, "cold affinity");
			Player front = player(h,"front",452,450), left = player(h,"left",450,448);
			Player corner = player(h,"corner",452,452), rear = player(h,"rear",449,450);
			Player distant = player(h,"distant",453,450);
			loot(h, front);
			List<Player> sweep = FrostSpecter.secondaries(n,front,false);
			check(sweep.size()==2 && sweep.contains(left) && sweep.contains(corner), "side and corner " + sweep.size());
			h.random().reset(42); h.random().scriptInts(0);
			PvmMeleeEvent melee = new PvmMeleeEvent(h.world(),n,front);
			n.setPvmMeleeEvent(melee);
			melee.run();
			check(n.getHitsMade()==1 && n.getPvmMeleeEvent()==melee, "one attack");
			for(Player victim:new Player[]{front,left,corner,rear,distant})
				check((victim.getUpdateFlags().getDamage().get()!=null)==(victim==front || sweep.contains(victim)), "swing " + victim.getUsername());

			n.remove();
			for(Player p:new Player[]{front,left,corner,rear,distant}) h.logout(p);
			Npc mage = h.npc(894,450,450);
			Player primary = player(h,"primary",454,450);
			Player a = player(h,"a",457,453), b = player(h,"b",454,447);
			Player outside = player(h,"outside",454,454);
			h.openCombatProjectileRectangle(450,458,446,455);
			check(mage.withinRange(primary, 5), "within range");
			check(com.openrsc.server.model.PathValidation.checkEnemyCombatProjectilePath(h.world(),mage.getWorldLocation(),primary.getWorldLocation()), "open");
			h.random().reset(37); h.random().scriptInts(0,1);
			check(mage.getBehavior().tryCanonicalProjectileAttack(primary), "cast");
			check(marked(primary) && (marked(a) != marked(b)) && !marked(outside), "independent selection");
			for(int i=0;i<2;i++)h.advanceOneCombatTick();
			check(primary.getLevel(Skill.HITS.id())<40 && (a.getLevel(Skill.HITS.id())<40 != (b.getLevel(Skill.HITS.id())<40))
				&& outside.getLevel(Skill.HITS.id())==40, "both selected strikes settle");
			h.random().reset(22); h.random().scriptInts(1,1);
			check(FrostSpecter.secondaries(mage,primary,true).isEmpty(),"both miss");
			h.random().reset(23); h.random().scriptInts(0,0);
			check(FrostSpecter.secondaries(mage,primary,true).size()==2,"both selected");
			System.out.println("PASS Frost Specter loot, eight facings, reach, actual melee, primary and independent area magic");
		}
	}
}
