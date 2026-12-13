package com.openrsc.server.combat;

import com.openrsc.server.model.container.*;
import com.openrsc.server.model.Shop;
import com.openrsc.server.net.rsc.handlers.SpellHandler;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.external.SpellDef;
import com.openrsc.server.net.rsc.handlers.InterfaceShopHandler;
import com.openrsc.server.net.rsc.struct.incoming.ShopStruct;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.model.entity.GroundItem;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.struct.EquipRequest;
import com.openrsc.server.content.EnchantingItemEffects;

public final class ItemChargeTransferFixture {
    private static final int NECKLACE=1662;
    private static void check(boolean condition, String text) {
        if (!condition) throw new AssertionError(text);
    }
    private static int balance(Item item) {
        return item.getItemStatus().getCharges().singleBalance();
    }
    private static void verifyTelegrab(CurrentCombatHarness h) throws Exception {
        Player caster=h.player("grabber",441,446);
        h.recordOutgoingPackets(caster);
        caster.getClientLimitations().maxItemId=Integer.MAX_VALUE;
        Inventory bag=caster.getCarriedItems().getInventory();
        Item necklace=new Item(NECKLACE);
        necklace.setRemainingCharges(38);
        GroundItem drop=new GroundItem(h.world(),NECKLACE,caster.getX(),caster.getY(),1,caster,false).retainStatus(necklace);
        h.world().registerItem(drop);
        check(!caster.telegrabChargedItem(drop,()->false) && !drop.isRemoved() && bag.size()==0,"failed payment keeps drop");
        int rune=com.openrsc.server.constants.ItemId.LAW_RUNE.id();
        check(bag.add(new Item(rune,2),false),"runes");
        while(!bag.full()) check(bag.add(new Item(NECKLACE),false),"fill");
        check(!caster.telegrabChargedItem(drop,()->{throw new AssertionError("paid despite full bag");})
            && !drop.isRemoved() && balance(drop.pickupCopy())==38,"full bag keeps drop");
        check(bag.remove(bag.get(1),false)!=-1,"space");
        check(caster.telegrabChargedItem(drop,()->caster.getCarriedItems().remove(new Item(rune))!=-1)
            && bag.countId(rune)==1 && drop.isRemoved() && bag.getItems().stream().filter(x->x.hasCharges() && balance(x)==38).count()==1,
            "telegrab keeps charge and consumes payment");
        check(!caster.telegrabChargedItem(drop,()->{throw new AssertionError("paid twice");}),"no duplicate pickup");
    }
    private static void verifyAlchemy(CurrentCombatHarness h) throws Exception {
        Player caster=h.player("alchemist",443,446);
        h.recordOutgoingPackets(caster);
        caster.getClientLimitations().maxItemId=Integer.MAX_VALUE;
        Inventory bag=caster.getCarriedItems().getInventory();
        SpellDef spell=h.server().getEntityHandler().getSpellDef(Spells.ALCHEMY);
        for(java.util.Map.Entry<Integer,Integer> cost:spell.getRunesRequired())
            check(bag.add(new Item(cost.getKey(),cost.getValue()*3),false),"alchemy runes");
        for(int amount:new int[]{38,742,999}){
            Item necklace=new Item(NECKLACE);
            necklace.setRemainingCharges(amount);
            check(bag.add(necklace,false),"alchemy jewelry");
        }
        Item selected=bag.get(bag.size()-2);
        java.lang.reflect.Method alch=SpellHandler.class.getDeclaredMethod("highLevelAlchemy",Player.class,Item.class,SpellDef.class);
        alch.setAccessible(true);
        SpellHandler handler=new SpellHandler();
        alch.invoke(handler,caster,selected.copy(),spell);
        check(bag.countId(NECKLACE)==3,"stale selection ignored");
        alch.invoke(handler,caster,selected,spell);
        check(bag.countId(NECKLACE)==2 && bag.getItems().stream().noneMatch(i->i.hasCharges() && balance(i)==742),"destroy only selected copy");
        for(java.util.Map.Entry<Integer,Integer> cost:spell.getRunesRequired())
            check(bag.countId(cost.getKey())==cost.getValue()*2,"pay once");
    }
    private static void verifyShop(CurrentCombatHarness h) throws Exception {
        Player seller=h.player("merchant",440,446);
        seller.setUsername("merchant");
        h.recordOutgoingPackets(seller);
        seller.getClientLimitations().maxItemId=Integer.MAX_VALUE;
        Shop shop=new Shop(true,1,50,50,1);
        seller.setShop(shop);
        shop.addPlayer(seller);
        Inventory bag=seller.getCarriedItems().getInventory();
        Item item=new Item(NECKLACE);
        item.setRemainingCharges(38);
        bag.add(item);
        ShopStruct sale=new ShopStruct();
        sale.setOpcode(OpcodeIn.SHOP_SELL);
        sale.catalogID=NECKLACE;
        sale.amount=1;
        InterfaceShopHandler handler=new InterfaceShopHandler();
        handler.process(sale,seller);
        check(shop.getItemCount(NECKLACE)==0 && balance(bag.get(0))==38,"spent shop sale refused");
        bag.get(0).setRemainingCharges(1000);
        handler.process(sale,seller);
        check(shop.getItemCount(NECKLACE)==1 && bag.countId(NECKLACE)==0,"full shop sale");
    }
    public static void main(String[] args) throws Exception {
        try(CurrentCombatHarness h=new CurrentCombatHarness()) {
            h.server().getConfig().WANT_CUSTOM_BANKS=true;
            h.server().getConfig().WANT_BANK_NOTES=true;
            h.server().getConfig().WANT_EQUIPMENT_TAB=true;
            h.server().getConfig().MEMBER_WORLD=true;
            verifyShop(h);
            verifyAlchemy(h);
            verifyTelegrab(h);
            Player p=h.player("charge test",442,440);
            h.recordOutgoingPackets(p);
            p.getClientLimitations().maxItemId=Integer.MAX_VALUE;
            p.getClientLimitations().supportsBankItemPinning=true;
            p.setAttribute(Bank.ITEM_TABS_CLIENT_ATTRIBUTE,true);
            p.setAttribute(Inventory.SLOT_LAYOUT_CLIENT_ATTRIBUTE,true);
            p.setBank(new Bank(p));
            p.getSettings().setAppearance(new com.openrsc.server.model.PlayerAppearance(2,8,14,0,1,2));
            Bank bank=p.getBank();
            Inventory inv=p.getCarriedItems().getInventory();
            Equipment eq=p.getCarriedItems().getEquipment();
            p.setAccessingBank(true);
            for(int amount:new int[]{38,742,0,1000}){
                Item item=new Item(NECKLACE);
                check(balance(item)==1000,"fresh jewelry");
                item.setRemainingCharges(amount);
                check(inv.add(item),"add");
            }
            bank.depositItemFromInventorySlot(0,NECKLACE,false,1,0);
            check(balance(bank.get(0))==38 && balance(inv.get(0))==742,"selected instance");
            bank.depositAllFromInventory();
            check(inv.size()==0 && bank.get(0).getItemStatus().getCharges().total()==1780,"grouped deposit");
            bank.withdrawItemToInventory(NECKLACE,1,false,true,0,742);
            check(balance(inv.get(0))==742 && bank.get(0).getItemStatus().getCharges().total()==1038,"exact bank balance");
            bank.withdrawItemToInventory(NECKLACE,1,false,true,0,742);
            check(inv.size()==1 && bank.get(0).getAmount()==3,"stale balance rejected");
            bank.withdrawItemToInventory(NECKLACE,1,true,true,0,0);
            check(inv.get(1).getNoted() && balance(inv.get(1))==0,"exact empty note");
            bank.depositAllFromInventory();
            bank.withdrawItemToInventory(NECKLACE,1,false,true,0,742);
            check(inv.reorderDisplaySlots(0,29,false,NECKLACE),"sparse charge slot");
            BankPreset preset=bank.getBankPreset(0);
            preset.captureInventory();
            check(!preset.getInventory()[29].hasCharges(),"template owns no charges");
            preset.getEquipment()[Equipment.EquipmentSlot.SLOT_NECK.getIndex()]=BankPreset.template(inv.get(0));
            for(int reload=0;reload<2;reload++){
                p.setAccessingBank(true);
                preset.attemptPresetLoadout();
                check(eq.getEquippedNeckItem()!=null && balance(eq.getEquippedNeckItem())==38,"preset equips lowest positive");
                check(inv.size()==1 && balance(inv.get(0))==742 && inv.displaySlots()[0]==29,"preset duplicate in gap");
                check(bank.get(0).getItemStatus().getCharges().total()==1000 && bank.get(0).getAmount()==2,"preset remainder");
            }
            p.setAccessingBank(true);
            bank.depositAllFromEquipment();
            bank.depositAllFromInventory();
            bank.withdrawItemToInventory(NECKLACE,3,true);
            check(inv.size()==1 && inv.get(0).getNoted() && inv.get(0).getItemStatus().getCharges().total()==1780,"note conversion");
            check(balance(bank.get(0))==0,"empty last");
            bank.depositItemFromInventorySlot(0,NECKLACE,true,2,0);
            check(balance(inv.get(0))==1000 && bank.get(0).getItemStatus().getCharges().total()==780,"partial noted deposit");
            bank.depositAllFromInventory();
            bank.withdrawItemToInventory(NECKLACE,4,false);
            check(inv.size()==4 && balance(inv.get(0))==38 && balance(inv.get(1))==742 && balance(inv.get(2))==1000 && balance(inv.get(3))==0,"unnoting");
            Item a=inv.get(0), b=inv.get(1);
            GroundItem ground=new GroundItem(p.getWorld(),NECKLACE,p.getX(),p.getY(),1,p,false).retainStatus(a);
            Item pickup=ground.pickupCopy();
            check(balance(pickup)==38,"ground transfer");
            pickup.setRemainingCharges(0);
            check(balance(ground.pickupCopy())==38,"ground copy isolation");
            p.setAccessingBank(false);
            EquipRequest req=new EquipRequest(p,a,EquipRequest.RequestType.FROM_INVENTORY,false);
            req.inventorySlot=0;
            check(eq.equipItem(req,false),"equip");
            check(balance(eq.getEquippedNeckItem())==38 && balance(b)==742,"selected equipment");
            EnchantingItemEffects.setLawBankingItemCharges(p,eq.getEquippedNeckItem(),37);
            check(EnchantingItemEffects.getLawBankingItemCharges(p,b)==742,"duplicate balance");
            Item loot=new Item(NECKLACE);
            loot.setRemainingCharges(13);
            EnchantingItemEffects.setLawBankingItemCharges(p,eq.getEquippedNeckItem(),1);
            check(eq.tryBankMonsterLootWithLawNecklace(loot) && !eq.tryBankMonsterLootWithLawNecklace(loot),"last automatic charge");
            check(balance(eq.getEquippedNeckItem())==0 && balance(b)==742 && balance(bank.get(0))==13,"automatic bank preserves loot");
            p.setAccessingBank(true);
            bank.depositAllFromEquipment();
            check(bank.get(0).getAmount()==2 && bank.get(0).getItemStatus().getCharges().total()==13,"equipped deposit");
            bank.depositAllFromInventory();
            p.setAccessingBank(false);
            int nature=java.util.Arrays.stream(EnchantingItemEffects.rechargeableCatalogs())
                .filter(EnchantingItemEffects::isNatureAmulet).findFirst().getAsInt();
            int ring=java.util.Arrays.stream(EnchantingItemEffects.rechargeableCatalogs())
                .filter(EnchantingItemEffects::isLawRing).findFirst().getAsInt();
            Item first=new Item(nature);
            first.setRemainingCharges(0);
            check(inv.add(first) && inv.add(first) && inv.add(new Item(ring)),"seed ring and bangles");
            Item source=inv.get(2), target=inv.get(1);
            source.setRemainingCharges(1);
            com.openrsc.server.plugins.custom.myworld.skills.enchanting.LawJewelry law=
                new com.openrsc.server.plugins.custom.myworld.skills.enchanting.LawJewelry();
            check(!law.tryTelebank(p,source,target.copy()) && balance(source)==1,"stale telebank target");
            check(law.tryTelebank(p,source,target) && balance(source)==0 && balance(bank.get(1))==0,"last ring charge preserved empty target");
            check(!law.tryTelebank(p,source,inv.get(0)) && inv.size()==2,"spent ring");
            com.openrsc.server.plugins.custom.myworld.skills.enchanting.NatureAlchemyAmulet altar=
                new com.openrsc.server.plugins.custom.myworld.skills.enchanting.NatureAlchemyAmulet();
            int rune=com.openrsc.server.constants.ItemId.NATURE_RUNE.id();
            check(!altar.tryRecharge(p,inv.get(0)) && inv.add(new Item(rune,150)),"no free nature recharge");
            int cap=EnchantingItemEffects.getNatureAlchemyAmuletMaxCharges(nature);
            check(!altar.tryRecharge(p,target) && altar.tryRecharge(p,inv.get(0)) && balance(inv.get(0))==cap
                && inv.countId(rune)==150-10*((cap+99)/100) && balance(bank.get(1))==0,"nature exact debit and duplicate");
            Item natureItem=inv.get(0);
            natureItem.setRemainingCharges(1);
            EquipRequest wrist=new EquipRequest(p,natureItem,EquipRequest.RequestType.FROM_INVENTORY,false);
            wrist.inventorySlot=0;
            check(eq.equipItem(wrist,false),"equip nature");
            check(!eq.tryAlchemyMonsterLootWithNatureAmulet(new Item(10)) && balance(eq.getEquippedWristItem())==1,"rejected alchemy");
            check(eq.tryAlchemyMonsterLootWithNatureAmulet(new Item(rune,10000))
                && !eq.tryAlchemyMonsterLootWithNatureAmulet(new Item(rune,10000)) && balance(eq.getEquippedWristItem())==0,"last nature charge");
            Item skillRing = new Item(1718);
            skillRing.setRemainingCharges(38);
            check(inv.add(skillRing), "spare skilling ring");
            Item spare = inv.get(inv.size()-1);
            skillRing.setRemainingCharges(2);
            check(inv.add(skillRing), "two-charge skilling ring");
            EquipRequest finger = new EquipRequest(p, inv.get(inv.size()-1), EquipRequest.RequestType.FROM_INVENTORY, false);
            finger.inventorySlot = inv.size()-1;
            check(eq.equipItem(finger,false), "equip skilling ring");
            int logs = com.openrsc.server.constants.ItemId.LOGS.id();
            int oldLogs = bank.countId(logs);
            check(eq.bankSkillingDropWithLawRing(new Item(logs)) == 1 && balance(eq.getEquippedRingItem()) == 1,
                "one log costs one charge");
            check(eq.bankSkillingDropWithLawRing(new Item(logs,2)) == 1 && balance(eq.getEquippedRingItem()) == 0
                && eq.bankSkillingDropWithLawRing(new Item(logs)) == 0 && bank.countId(logs) == oldLogs+2
                && balance(spare) == 38, "last charge banks one log and leaves spare untouched");
            System.out.println("PASS player inventory, bank groups, notes, ground snapshots, duplicate equip and independent use");
        }
    }
}
