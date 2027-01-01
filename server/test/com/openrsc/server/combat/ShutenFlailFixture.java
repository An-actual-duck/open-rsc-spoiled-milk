package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.content.Bleed;
import com.openrsc.server.content.ShutenFlail;
import com.openrsc.server.event.rsc.impl.combat.PvmMeleeEvent;
import com.openrsc.server.model.PlayerAppearance;
import com.openrsc.server.model.action.ActionType;
import com.openrsc.server.model.action.WalkToMobAction;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.struct.EquipRequest;
import java.util.List;

final class ShutenFlailFixture {
	private static final int FLAIL = MyWorldItemId.SHUTENS_FLAIL;
	private static void check(boolean value, String reason) {
		if (!value) throw new AssertionError(reason);
	}

	private static void equip(Player p, int id) {
		check(p.getCarriedItems().getInventory().add(new Item(id)), "add " + id);
		int slot = p.getCarriedItems().getInventory().getLastIndexById(id);
		EquipRequest request = new EquipRequest(p, p.getCarriedItems().getInventory().get(slot),
			EquipRequest.RequestType.FROM_INVENTORY, false);
		request.inventorySlot = slot;
		check(p.getCarriedItems().getEquipment().equipItem(request), "equip " + id);
	}

	static void run(CurrentCombatHarness h) throws Exception {
		CurrentCombatSecondaryEffectPolicyCharacterization.stablePolicyCatalog(h);
		int id = NpcId.SHUTEN_DOJI.id();
		h.random().reset(7);
		h.random().scriptDoubles(Math.nextDown(1.0/512), 1.0/512, 1.0/1024);
		List<Item> loot = h.world().getNpcDrops().rollHiddenUniqueDrops(id, 1);
		check(loot.size()==1 && loot.get(0).getCatalogId()==FLAIL && loot.get(0).getAmount()==1, "flail drop");
		check(h.world().getNpcDrops().rollHiddenUniqueDrops(id,1).isEmpty(), "drop boundary");
		check(h.world().getNpcDrops().rollHiddenUniqueDrops(id,0.5).isEmpty(), "contribution");
		check(h.world().getNpcDrops().rollHiddenUniqueDrops(NpcId.BLUE_ONI.id(),1).isEmpty(), "exclusive to Shuten");
		h.openCombatProjectileRectangle(457,464,457,464);
		Player p = h.player("flail",460,460);
		h.recordOutgoingPackets(p);
		p.getClientLimitations().maxItemId=65535;
		p.getSettings().setAppearance(new PlayerAppearance(2,8,14,0,1,2));
		check(!p.getCarriedItems().getEquipment().ableToEquip(new Item(FLAIL)), "Melee gate");
		p.getSkills().setTemporaryLevelAndMaxStat(Skill.ATTACK.id(),80,80,false);
		p.getSkills().setTemporaryLevelAndMaxStat(Skill.STRENGTH.id(),80,80,false);
		equip(p,ItemId.DRAGON_2_HANDED_SWORD.id());
		int reference = p.getMeleeOffense();
		equip(p,ItemId.WOODEN_SHIELD.id());
		check(!p.getCarriedItems().getEquipment().hasEquipped(ItemId.DRAGON_2_HANDED_SWORD.id()),"shield fitted");
		Npc front=h.npc(11,462,460), side=h.npc(11,460,458), corner=h.npc(11,462,462);
		Npc rear=h.npc(11,459,460), far=h.npc(11,463,460);
		Npc[] targets = {front,side,corner,rear,far};
		for (Npc n : targets) n.getSkills().setTemporaryLevelAndMaxStat(Skill.HITS.id(),500,500,false);
		check(!ShutenFlail.outerReach(p,front), "ordinary reach");
		equip(p,FLAIL);
		check(ShutenFlail.equipped(p) && !p.getCarriedItems().getEquipment().hasEquipped(ItemId.WOODEN_SHIELD.id()), "two hands");
		check(reference == p.getMeleeOffense() && new Item(FLAIL).getDef(h.world()).getMeleeOffense()==163, "dragon power");
		WalkToMobAction approach = new WalkToMobAction(p,front,1,true,ActionType.ATTACK) {
			public void executeInternal() {}
		};
		check(approach.shouldExecute() && !ShutenFlail.outerReach(p,far), "stop two tiles out");
		Npc blocked = h.npc(11,460,462);
		check(!ShutenFlail.outerReach(p,blocked) && !ShutenFlail.sweep(p,front).contains(blocked), "wall blocks direct and secondary");
		blocked.remove();
		check(ShutenFlail.sweep(p,corner).size()==1 && ShutenFlail.sweep(p,corner).contains(front), "diagonal heading");
		Player bystander=h.player("safe",461,461);
		h.recordOutgoingPackets(bystander);
		h.random().reset(1);
		Integer[] high=new Integer[45];
		java.util.Arrays.fill(high,-1);
		h.random().scriptInts(high);
		p.setOpponent(front);
		PvmMeleeEvent swing=new PvmMeleeEvent(h.world(),p,front);
		p.setPvmMeleeEvent(swing);
		swing.run();
		check(swing.getDelayTicks()==4, "four ticks, regardless of targets "+swing.getDelayTicks());
		for(Npc npc:targets) {
			boolean hit=npc==front || npc==side || npc==corner;
			check((npc.getLevel(Skill.HITS.id())<500)==hit, "hit selection "+npc.getLocation());
			check(Bleed.severity(p,npc)==(hit?2:0), "Bleed II "+npc.getLocation()+" hp "+npc.getLevel(Skill.HITS.id()));
			Bleed.clear(npc);
			npc.remove();
		}
		check(bystander.getLevel(Skill.HITS.id())==40 && Bleed.activeWounds(bystander)==0,"PvM bystander");
		swing.stop();
		h.logout(bystander);
		h.logout(p);
		h.random().reset(1);
		boolean pvp = h.server().getConfig().WANT_PVP;
		try {
			h.server().getConfig().WANT_PVP = true;
			Player wielder = h.player("wielder",180,425), primary = h.player("primary",182,425);
			Player nearby = h.player("nearby",181,425), safe = h.player("protected",181,427);
			h.equip(wielder, FLAIL, 1);
			check(ShutenFlail.sweep(wielder,primary).equals(java.util.Collections.singletonList(nearby)),
				"PvP sweep stops at Wilderness border");
			h.server().getConfig().WANT_PVP = false;
			check(ShutenFlail.sweep(wielder,primary).isEmpty(), "PvP disabled");
			for (Player test : new Player[]{wielder,primary,nearby,safe}) h.logout(test);
		} finally {
			h.server().getConfig().WANT_PVP = pvp;
		}
		System.out.println("PASS Shuten flail drop, equipment, reach, arc, cadence and bleed");
	}
}
