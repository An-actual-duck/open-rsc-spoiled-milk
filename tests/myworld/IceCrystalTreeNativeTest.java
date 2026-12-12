package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.interfaces.misc.WorldEditorDefinitionCatalog;
import java.nio.file.Path;

public final class IceCrystalTreeNativeTest {
    public static void main(String[] args) throws Exception {
        java.io.PrintStream output = System.out;
        Path root = java.nio.file.Paths.get(args[0]);
        com.openrsc.server.external.GameObjectDef[] server = DockSupportNativeTest.loadServerDefinitions(root);
        RSModel[] models = DockSupportNativeTest.loadClientModels(root);
        for (int id : new int[]{1364, 1365}) {
            com.openrsc.client.entityhandling.defs.GameObjectDef def = EntityHandler.getObjectDef(id);
            RSModel mesh = models[def.modelID];
            boolean standing = id == 1364;
            if (!def.getName().equals(WorldEditorDefinitionCatalog.sceneryLabel(id))
                || !def.getName().equals(server[id].getName())
                || !def.getObjectModel().equals(server[id].getObjectModel())
                || !def.getCommand1().equals(standing ? "Chop" : "WalkTo")
                || def.type != 1 || def.width != 2 || def.height != 2
                || server[id].width != 2 || server[id].height != 2 || server[id].type != 1
                || mesh.vertHead != (standing ? 1647 : 52) || mesh.faceHead != (standing ? 1913 : 76))
                throw new AssertionError("Tree model or definition " + id);
        }
        com.openrsc.client.entityhandling.defs.ItemDef logs = EntityHandler.getItemDef(3494);
        if (!logs.getSpriteLocation().equals(EntityHandler.getItemDef(2114).getSpriteLocation())
            || logs.getPictureMask() != 0x72D6FA) throw new AssertionError("Ice Crystal Logs mask");
        output.println("PASS Ice Crystal Tree and stump native models, editor labels and log palette");
    }
}
