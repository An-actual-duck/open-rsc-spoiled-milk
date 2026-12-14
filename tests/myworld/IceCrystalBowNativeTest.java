package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;

public final class IceCrystalBowNativeTest {
    public static void main(String[] args) throws Exception {
        java.io.PrintStream output = System.out;
        DockSupportNativeTest.loadClientModels(java.nio.file.Paths.get(args[0]));
        for (int id : new int[]{3495, 3496}) {
            if (EntityHandler.getItemDef(id).getPictureMask() != 0x72D6FA
                    || EntityHandler.getItemDef(id).getSpriteID() != (id == 3495 ? 119 : 54)
                    || EntityHandler.getItemDef(id).isWieldable() != (id == 3496))
                throw new AssertionError("Crystal bow inventory sprite " + id);
        }
        if (!"longbow".equals(EntityHandler.getAnimationDef(1259).getName())
                || EntityHandler.getAnimationDef(1259).getCharColour() != 0x72D6FA)
            throw new AssertionError("Ice Crystal Bow held animation");
        for (int id : new int[]{3497, 3498}) {
            if (EntityHandler.getItemDef(id).getPictureMask() != 0x72D6FA
                    || EntityHandler.getItemDef(id).getSpriteID() != (id == 3497 ? 11 : 207)
                    || !EntityHandler.getItemDef(id).isStackable())
                throw new AssertionError("Ice Scale Arrow sprites " + id);
        }
        output.println("PASS Ice Crystal Bow icons, worn animation and ice scale arrow sprites");
    }
}
