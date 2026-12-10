package com.openrsc.server.combat;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.event.rsc.impl.projectile.ProjectileEvent;
import com.openrsc.server.event.rsc.impl.projectile.RangeEvent;
import com.openrsc.server.model.Shop;
import com.openrsc.server.model.container.Inventory;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.enums.OpcodeOut;
import com.openrsc.server.net.rsc.handlers.InterfaceOptionHandler;
import com.openrsc.server.net.rsc.handlers.InterfaceShopHandler;
import com.openrsc.server.net.rsc.struct.incoming.OptionsStruct;
import com.openrsc.server.net.rsc.struct.incoming.ShopStruct;
import java.util.Map;
import java.util.Optional;

/** Uses the same isolated world as SharedAttackFoundationFixture. */
public final class PlayerQualityOfLifeFixture {
    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }

    private static long attacks(Mob actor) {
        return actor.getUpdateFlags().getCombatEffects().stream()
            .filter(effect -> effect.getEffectType() >= CombatEffect.ATTACK_POSE_BASE
                && effect.getEffectType() < CombatEffect.ATTACK_POSES_ENABLED).count();
    }

    private static void verifyCombat(CurrentCombatHarness h) throws Exception {
        Player fighter = h.player("swords", 440, 440);
        Npc target = h.npc(NpcId.GREATER_DEMON.id(), 441, 440);
        SharedAttackFoundationFixture.healthy(fighter);
        SharedAttackFoundationFixture.healthy(target);
        fighter.startCombat(target);
        check(fighter.applyStagger(1), "force zero damage on the next real swing");
        fighter.getPvmMeleeEvent().run();
        check(attacks(fighter) == 1 && attacks(target) == 0, "the attacker swings on a zero");
        CombatEffect swing = fighter.getUpdateFlags().getCombatEffects().stream()
            .filter(effect -> effect.getEffectType() == CombatEffect.ATTACK_POSE_BASE + 2).findFirst().get();
        check(!swing.isVisibleTo(fighter), "older client ignores attack poses");
        OptionsStruct support = new OptionsStruct();
        support.index = 35;
        new InterfaceOptionHandler().process(support, fighter);
        check(swing.isVisibleTo(fighter), "registered client receives the west-facing swing");

        Player archer = h.player("arrows", 444, 440);
        Npc rangedTarget = h.npc(NpcId.GREATER_DEMON.id(), 446, 440);
        SharedAttackFoundationFixture.healthy(rangedTarget);
        h.equip(archer, ItemId.LONGBOW.id(), 1);
        RangeEvent range = new RangeEvent(h.world(), archer, 0, rangedTarget);
        archer.setRangeEvent(range);
        range.run();
        check(attacks(archer) == 0, "running out of ammo does not start a pose");
        h.equip(archer, ItemId.TIN_ARROWS.id(), 20);
        range = new RangeEvent(h.world(), archer, 0, rangedTarget);
        archer.setRangeEvent(range);
        range.run();
        check(attacks(archer) == 0, "release the projectile without replacing the held bow");
        ProjectileEvent shot = SharedAttackFoundationFixture.lastLaunch(h, archer);
        check(shot.getLaunchSnapshot().getSpecification().getProjectileType() == com.openrsc.server.model.entity.update.Projectile.ARROW,
            "longbows retain their established arrow presentation");
        shot.action();
        check(attacks(archer) == 0, "impact does not start another pose");

        Player shortbow = h.player("shortbows", 445, 440);
        h.equip(shortbow, ItemId.SHORTBOW.id(), 1);
        h.equip(shortbow, ItemId.TIN_ARROWS.id(), 20);
        RangeEvent quickShot = new RangeEvent(h.world(), shortbow, 0, rangedTarget);
        shortbow.setRangeEvent(quickShot);
        quickShot.run();
        int arrow = SharedAttackFoundationFixture.lastLaunch(h, shortbow).getLaunchSnapshot().getSpecification().getProjectileType();
        check(arrow == com.openrsc.server.model.entity.update.Projectile.SHORTBOW_ARROW, "observer can distinguish shortbow");
        shortbow.setClientVersion(10066);
        check(com.openrsc.server.content.GodCrossbows.projectileForViewer(arrow, shortbow) == com.openrsc.server.model.entity.update.Projectile.ARROW,
            "older observers see a standard arrow");
        shortbow.setClientVersion(10067);
        check(com.openrsc.server.content.GodCrossbows.projectileForViewer(arrow, shortbow) == arrow, "current observer sees the shortbow draw");

        Player mage = h.player("spells", 450, 440);
        mage.setUsername("spells");
        mage.getClientLimitations().maxItemId = Integer.MAX_VALUE;
        mage.getSkills().setTemporaryLevelAndMaxStat(Skill.MAGIC.id(), 99, 99, false);
        Npc magicTarget = h.npc(NpcId.GREATER_DEMON.id(), 452, 440);
        SharedAttackFoundationFixture.healthy(magicTarget);
        for (Map.Entry<Integer, Integer> rune : h.server().getEntityHandler().getSpellDef(Spells.EARTH_STRIKE).getRunesRequired()) {
            mage.getCarriedItems().getInventory().getItems().add(new Item(rune.getKey(), 20, false, 100 + rune.getKey()));
        }
        SharedAttackFoundationFixture.magic(h, mage, magicTarget);
        check(attacks(mage) == 1 && attacks(magicTarget) == 0, "caster starts its own pose");
    }

    private static void verifyShopAndInventory(CurrentCombatHarness h) throws Exception {
        Player player = h.player("merchant", 440, 446);
        player.setUsername("merchant");
        h.recordOutgoingPackets(player);
        player.getClientLimitations().maxItemId = Integer.MAX_VALUE;
        Shop shop = new Shop(true, 1, 50, 50, 1);
        player.setShop(shop);
        shop.addPlayer(player);
        int bones = ItemId.BONES.id();
        int ore = ItemId.TIN_ORE.id();
        Inventory bag = player.getCarriedItems().getInventory();
        bag.getItems().add(new Item(ItemId.COINS.id(), 1, false, 1));
        bag.getItems().add(new Item(bones, 1, false, 2));
        bag.getItems().add(new Item(bones, 1, false, 3));
        bag.getItems().add(new Item(ore, 3, true, 4));
        OptionsStruct move = new OptionsStruct();
        move.index = 4;
        move.slot = 1;
        move.to = 3;
        move.inventoryItem = ore;
        new InterfaceOptionHandler().process(move, player);
        check(bag.get(1).getItemId() == 2, "ignore a drag after the source changed");
        move.inventoryItem = bones;
        new InterfaceOptionHandler().process(move, player);
        check(bag.get(1).getItemId() == 4, "exchange the two item instances");
        move.index = 5;
        move.inventoryItem = ore | 0x8000;
        new InterfaceOptionHandler().process(move, player);
        check(bag.get(3).getItemId() == 4, "move to the end of compact inventory");

        ShopStruct sale = new ShopStruct();
        sale.setOpcode(OpcodeIn.SHOP_SELL);
        sale.catalogID = bones;
        sale.amount = 2;
        int before = h.countOutgoingPackets(player, OpcodeOut.SEND_INVENTORY);
        new InterfaceShopHandler().process(sale, player);
        check(shop.getItemCount(bones) == 2 && bag.countId(bones) == 0, "sell both individual items");
        check(h.countOutgoingPackets(player, OpcodeOut.SEND_INVENTORY) > before, "send complete inventory after sale");
        sale.catalogID = ore;
        sale.amount = 1;
        new InterfaceShopHandler().process(sale, player);
        check(shop.getItemCount(ore) == 1 && bag.countId(ore, Optional.of(true)) == 2, "partial note stack sale");
        sale.amount = 2;
        new InterfaceShopHandler().process(sale, player);
        check(shop.getItemCount(ore) == 3 && bag.countId(ore) == 0, "last note sold");
    }

    public static void main(String[] args) throws Exception {
        try (CurrentCombatHarness h = new CurrentCombatHarness()) {
            h.server().getConfig().WANT_MYWORLD = true;
            h.server().getConfig().WANT_FATIGUE = false;
            h.server().getConfig().WANT_EQUIPMENT_TAB = true;
            h.server().getConfig().MEMBER_WORLD = true;
            h.world().getRegionManager().preflightNativeLayeredPlacements();
            h.world().getRegionManager().populateNativeLayeredPlacements();
            h.openCombatProjectileRectangle(440, 460, 440, 455);
            verifyShopAndInventory(h);
            verifyCombat(h);
        }
        System.out.println("PASS player inventory, shops, and attack cues");
    }
}
