package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.ItemDef;
import com.openrsc.client.entityhandling.instances.ChargeSummary;
import com.openrsc.client.entityhandling.instances.Item;
import java.lang.reflect.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import orsc.buffers.RSBuffer_Bits;
import sun.misc.Unsafe;

/** Test the actual client decoder, including a legacy server and physical inventory gaps. */
public final class ItemChargeClientFixture {
    static Field field(Class<?> type, String name)throws Exception {
        Field f=type.getDeclaredField(name); f.setAccessible(true); return f;
    }
    static void check(boolean yes,String message){if(!yes) throw new AssertionError(message);}
    static void packet(PacketHandler handler,int opcode,int... bytes)throws Exception {
        RSBuffer_Bits data=new RSBuffer_Bits(bytes.length+1);
        data.putByte(opcode);
        for(int b:bytes)data.putByte(b);
        int length=data.packetEnd;
        data.packetEnd=1;
        field(PacketHandler.class,"packetsIncoming").set(handler,data);
        handler.handlePacket2(opcode,length);
        check(data.packetEnd==length,"packet length "+opcode);
    }
    public static void main(String[] args)throws Exception {
        Config.S_WANT_BANK_NOTES=true;
        Method add=EntityHandler.class.getDeclaredMethod("addItemDefinition",ItemDef.class);
        add.setAccessible(true); add.invoke(null,new ItemDef("Law necklace","",0,"items:0",1));
        Unsafe allocator=(Unsafe)field(Unsafe.class,"theUnsafe").get(null);
        mudclient mc=(mudclient)allocator.allocateInstance(mudclient.class);
        for(String name:new String[]{"inventory","trade","tradeRecipient","tradeConfirm","tradeRecipientConfirm"}){
            Item[] items=new Item[Config.S_PLAYER_INVENTORY_SLOTS];
            Arrays.setAll(items,i->new Item());
            field(mudclient.class,name).set(mc,items);
        }
        field(mudclient.class,"inventoryCapacity").setInt(mc,30);
        field(mudclient.class,"tradePreviewWheel").set(mc,new AtomicInteger());
        field(mudclient.class,"equippedCharges").set(mc,new ChargeSummary[Config.S_PLAYER_SLOT_COUNT]);
        mc.equippedItems=new ItemDef[Config.S_PLAYER_SLOT_COUNT];
        mc.equippedItemAmount=new int[Config.S_PLAYER_SLOT_COUNT];
        PacketHandler handler=new PacketHandler(mc);
        packet(handler,53,130,2,6,0,1,0,0,0,1,0,0,3,232,0,38,0,38,3,232,2,230,2,230);
        check(mc.inventoryIndexAtCell(6)==1 && mc.getInventoryItem(1).chargeSummary.lowest==742,"second necklace");
        check(mc.getInventoryItem(0).chargeSummary.label().equals("Charges 38/1000"),"first necklace");
        packet(handler,90,128,2,0,1,0,3,232,0,0,0,0);
        check(mc.getInventoryItem(0).chargeSummary.color()==0xAAAAAA,"spent");
        packet(handler,123,0);
        check(mc.inventoryIndexAtCell(6)==0 && mc.getInventoryItem(0).chargeSummary.lowest==742,"slot shift");
        packet(handler,53,1,0,1,0,0);
        check(mc.getInventoryItem(0).chargeSummary==null,"legacy clears state");
        packet(handler,254,1,0,0,1,3,232,0,38,0,38);
        int slot=EquipmentSlotMapping.serverToClient(0);
        check(mc.equippedCharges[slot].lowest==38,"equipment");
        packet(handler,255,0,255,255,0,0);
        check(mc.equippedCharges[slot]==null,"equipment removed");
        mc.exactTrade=true;
        packet(handler,97,0,1,0,1,0,0,0,0,1,0,0,0,9,2,3,232,0,1,0,38,0,0,0,1);
        check(mc.tradeRevision==9 && mc.getTradeItem(0).tradeSource==2
            && mc.getTradeItem(0).tradeBalance.equals("38/1000"),"offer");
        packet(handler,20,65,10,1,0,1,1,0,0,0,3,0,0,0,0,9,3,232,0,2,0,0,0,0,0,2,2,230,0,0,0,1);
        check(mc.getTradeRecipientConfirmItem(0).tradeBalance.equals("2 x 0/1000, 1 x 742/1000"),"mixed confirmation");
        int[] colors={0xAAAAAA,0xFF665C,0xFF665C,0xFFDD44,0xFFDD44,0x66EE66};
        int i=0;
        for(int x:new int[]{0,1,100,101,500,501})
            check(new ChargeSummary(1000,x,x).color()==colors[i++],"threshold "+x);
        System.out.println("PASS client charge packets, sparse inventory, equipment, offers, mixed confirmation and color thresholds");
    }
}
