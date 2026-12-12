package com.openrsc.server.combat;

import com.openrsc.server.model.container.*;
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
    public static void main(String[] args) throws Exception {
        try(CurrentCombatHarness h=new CurrentCombatHarness()) {
            h.server().getConfig().WANT_CUSTOM_BANKS=true;
            h.server().getConfig().WANT_BANK_NOTES=true;
            h.server().getConfig().WANT_EQUIPMENT_TAB=true;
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
            p.setAccessingBank(true);
            bank.depositAllFromEquipment();
            check(balance(bank.get(0))==37,"equipped deposit");
            System.out.println("PASS player inventory, bank groups, notes, ground snapshots, duplicate equip and independent use");
        }
    }
}
