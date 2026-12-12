package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.Skill;
import static com.openrsc.server.constants.custom.MyWorldItemId.*;
import com.openrsc.server.content.production.ProductionSession;
import com.openrsc.server.event.rsc.impl.projectile.RangeUtils;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.model.PlayerAppearance;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.handlers.ItemUseOnItem;
import com.openrsc.server.net.rsc.handlers.ItemEquip;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.struct.incoming.EquipStruct;
import com.openrsc.server.net.rsc.struct.incoming.ItemOnItemStruct;
import com.openrsc.server.plugins.authentic.defaults.Default;
import com.openrsc.server.plugins.authentic.skills.fletching.Fletching;
import com.openrsc.server.plugins.triggers.UseInvTrigger;
import com.openrsc.server.util.rsc.Formulae;

public final class IceCrystalBowFixture {
	private static void check(boolean ok, String label) {
		if (!ok) throw new AssertionError(label);
	}

	private static void use(CurrentCombatHarness h, Player p, int first, int second) throws Exception {
		Inventory inv = p.getCarriedItems().getInventory();
		ItemOnItemStruct pair = new ItemOnItemStruct();
		pair.slotIndex1 = inv.getLastIndexById(first);
		pair.slotIndex2 = inv.getLastIndexById(second);
		new ItemUseOnItem().process(pair, p);
		for (int tick = 0; tick < 5; tick++) h.advanceOneCombatTick();
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.server().getConfig().WANT_FATIGUE = false;
			h.server().getConfig().MEMBER_WORLD = true;
			h.installPlugin(UseInvTrigger.class, new Fletching());
			h.installDefaultPlugin(new Default());
			Player p = h.player("crystal bow", 442, 440);
			h.recordOutgoingPackets(p);
			p.getSettings().setAppearance(new PlayerAppearance(2, 8, 14, 0, 1, 2));
			p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
			Inventory inv = p.getCarriedItems().getInventory();
			int knife = ItemId.KNIFE.id(), string = ItemId.BOW_STRING.id();
			int skill = Skill.CRAFTING.id();
			for (int id : new int[]{knife, ICE_CRYSTAL_LOGS, string}) check(inv.add(new Item(id)), "add input");
			p.getSkills().setTemporaryLevelAndMaxStat(skill, 89, 89, false);
			use(h, p, knife, ICE_CRYSTAL_LOGS);
			check(p.getAttribute("production_session", null) == null && inv.countId(ICE_CRYSTAL_LOGS) == 1, "level gate");
			p.getSkills().setTemporaryLevelAndMaxStat(skill, 90, 90, false);
			use(h, p, ICE_CRYSTAL_LOGS, knife);
			ProductionSession session = p.getAttribute("production_session", null);
			check(session != null && session.getRecipes().size() == 1
				&& session.getRecipeByItemId(UNSTRUNG_ICE_CRYSTAL_BOW) != null, "only bow is offered");
			check(!Fletching.beginProductionFromInterface(p, session, ItemId.ARROW_SHAFTS.id(), 1), "reject unrelated output");
			check(Fletching.beginProductionFromInterface(p, session, UNSTRUNG_ICE_CRYSTAL_BOW, 1), "shape");
			check(inv.countId(ICE_CRYSTAL_LOGS) == 0 && inv.countId(knife) == 1
				&& inv.countId(UNSTRUNG_ICE_CRYSTAL_BOW) == 1, "one log, keep knife");
			p.getSkills().setTemporaryLevelAndMaxStat(skill, 89, 89, false);
			use(h, p, string, UNSTRUNG_ICE_CRYSTAL_BOW);
			check(inv.countId(string) == 1 && inv.countId(UNSTRUNG_ICE_CRYSTAL_BOW) == 1, "stringing level gate");
			p.getSkills().setTemporaryLevelAndMaxStat(skill, 90, 90, false);
			use(h, p, UNSTRUNG_ICE_CRYSTAL_BOW, string);
			check(inv.countId(string) == 0 && inv.countId(UNSTRUNG_ICE_CRYSTAL_BOW) == 0
				&& inv.countId(ICE_CRYSTAL_BOW) == 1, "string bow");
			ItemDefinition bow = h.server().getEntityHandler().getItemDef(ICE_CRYSTAL_BOW);
			check(bow.getRequiredLevel() == 90 && bow.getRequiredSkillIndex() == 4
				&& bow.getRangedOffense() == 56 && bow.getWeaponSpeed() == 3 && bow.getWieldPosition() == 4, "tier 12");
			check(bow.getAppearanceId() == (h.server().getConfig().WANT_CUSTOM_SPRITES ? 1260 : 108), "appearance");
			for (int level : new int[]{89, 90}) {
				p.getSkills().setExperienceAndLevel(Skill.RANGED.id(), p.getSkills().experienceForLevel(level), level, false);
				EquipStruct equip = new EquipStruct();
				equip.setOpcode(OpcodeIn.ITEM_EQUIP_FROM_INVENTORY);
				equip.slotIndex = inv.getLastIndexById(ICE_CRYSTAL_BOW);
				new ItemEquip().process(equip, p);
				h.advanceOneCombatTick();
				check((p.getRangeEquip() == ICE_CRYSTAL_BOW) == (level == 90), "equip level " + level);
			}
			check(p.getRangeEquip() == ICE_CRYSTAL_BOW && !RangeUtils.isShortBow(ICE_CRYSTAL_BOW), "longbow");
			for (int arrow : Formulae.arrowIDs)
				check(RangeUtils.canFire(ICE_CRYSTAL_BOW, arrow) == RangeUtils.canFire(ItemId.DRAGON_LONGBOW.id(), arrow),
					"ordinary arrow compatibility " + arrow);
			for (int id = 0; id <= ICE_SCALE_ARROWS; id++)
				check(RangeUtils.canFire(id, ICE_SCALE_ARROWS) == (id == ICE_CRYSTAL_BOW), "exclusive arrow " + id);
			check(!RangeUtils.canFire(ICE_CRYSTAL_BOW, ItemId.DRAGON_BOLTS.id()), "no bolts");
			System.out.println("PASS Ice Crystal Bow carving, stringing, levels, equipment and ammunition");
		}
	}
}
