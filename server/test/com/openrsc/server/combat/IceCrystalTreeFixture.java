package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.model.PlayerAppearance;
import com.openrsc.server.model.Point;
import com.openrsc.server.model.entity.GameObject;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.handlers.GameObjectAction;
import com.openrsc.server.net.rsc.struct.incoming.TargetObjectStruct;
import com.openrsc.server.plugins.authentic.defaults.Default;
import com.openrsc.server.plugins.authentic.skills.woodcutting.Woodcutting;
import com.openrsc.server.plugins.triggers.OpLocTrigger;

public final class IceCrystalTreeFixture {
	private static void check(boolean ok, String label) {
		if (!ok) throw new AssertionError(label);
	}

	private static void chop(CurrentCombatHarness h, Player p, Point origin) throws Exception {
		TargetObjectStruct action = new TargetObjectStruct();
		action.setOpcode(OpcodeIn.OBJECT_COMMAND);
		action.coordObject = origin;
		new GameObjectAction().process(action, p);
		check(p.getWalkToAction() != null && p.getWalkToAction().shouldExecute(), "reachable tree");
		h.server().getGameUpdater().executeWalkToActions(p);
		for (int i = 0; i < 7; i++) h.advanceOneCombatTick();
	}

	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			h.server().getConfig().WANT_FATIGUE = false;
			h.server().getConfig().MEMBER_WORLD = true;
			h.server().getConfig().GATHER_TOOL_ON_SCENERY = false;
			h.installPlugin(OpLocTrigger.class, new Woodcutting());
			h.installDefaultPlugin(new Default());
			h.openCombatProjectileRectangle(438, 444, 438, 444);
			Player p = h.player("ice logger", 442, 440);
			h.recordOutgoingPackets(p);
			p.getSettings().setAppearance(new PlayerAppearance(2, 8, 14, 0, 1, 2));
			p.getClientLimitations().maxItemId = Integer.MAX_VALUE;
			p.setCombatStyle(Woodcutting.WOODCUTTING_FOCUS_NO_SEEDS);
			int skill = Skill.WOODCUTTING.id();
			int logs = MyWorldItemId.ICE_CRYSTAL_LOGS;
			int tree = SceneryId.ICE_CRYSTAL_TREE.id();
			int stump = SceneryId.ICE_CRYSTAL_STUMP.id();
			Point origin = Point.location(440, 440);
			h.world().registerGameObject(new GameObject(h.world(), origin, tree, 2, 0));
			check(h.server().getEntityHandler().getObjectWoodcuttingDef(stump) == null, "stump cannot be chopped");
			h.equip(p, 405, 1);
			p.getSkills().setExperienceAndLevel(skill, p.getSkills().experienceForLevel(89), 89, false);
			chop(h, p, origin);
			check(p.getViewArea().getGameObject(origin).getID() == tree
				&& p.getCarriedItems().getInventory().countId(logs) == 0, "level gate");
			p.getSkills().setExperienceAndLevel(skill, p.getSkills().experienceForLevel(90), 90, false);
			double xp = p.getSkills().getExperience(skill);
			chop(h, p, origin);
			check(p.getCarriedItems().getInventory().countId(logs) > 0, "ice crystal logs");
			check(p.getSkills().getExperience(skill) > xp, "woodcutting XP");
			GameObject depleted = p.getViewArea().getGameObject(origin);
			check(depleted.getID() == stump && depleted.getDirection() == 2, "aligned stump");
			for (int i = 0; i < 60000 / h.server().getConfig().GAME_TICK + 2; i++) h.advanceOneCombatTick();
			GameObject restored = p.getViewArea().getGameObject(origin);
			check(restored.getID() == tree && restored.getDirection() == 2, "tree regrowth");
			System.out.println("PASS Ice Crystal Tree level, harvest, XP, stump and regrowth");

			Point magic = Point.location(442, 441);
			h.world().registerGameObject(new GameObject(h.world(), magic, SceneryId.TREE_MAGIC.id(), 6, 0));
			int magicStump = SceneryId.MAGIC_TREE_STUMP.id();
			check(h.server().getEntityHandler().getObjectWoodcuttingDef(magicStump) == null, "inert magic stump");
			chop(h, p, magic);
			GameObject cut = p.getViewArea().getGameObject(magic);
			check(cut.getID() == magicStump && cut.getDirection() == 6, "aligned magic stump");
			check(p.getCarriedItems().getInventory().countId(ItemId.MAGIC_LOGS.id()) > 0, "magic logs");
			for (int i = 0; i < 45000 / h.server().getConfig().GAME_TICK + 2; i++) h.advanceOneCombatTick();
			GameObject regrown = p.getViewArea().getGameObject(magic);
			check(regrown.getID() == SceneryId.TREE_MAGIC.id() && regrown.getDirection() == 6, "magic tree regrowth");
			System.out.println("PASS Magic Tree harvest, aligned stump and regrowth");
		}
	}
}
