package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.server.constants.SceneryId;
import java.nio.file.Paths;

public final class SnowMachineNativeTest {
    public static void main(String[] args) throws Exception {
        java.io.PrintStream out = System.out;
        java.nio.file.Path root = Paths.get(args[0]);
        com.openrsc.server.external.GameObjectDef[] server = DockSupportNativeTest.loadServerDefinitions(root);
        RSModel[] models = DockSupportNativeTest.loadClientModels(root);
        int id = SceneryId.SNOW_MACHINE.id();
        com.openrsc.client.entityhandling.defs.GameObjectDef def = EntityHandler.getObjectDef(id);
        RSModel mesh = models[def.modelID];
        if (!"Snow machine".equals(def.getName()) || !def.getName().equals(server[id].getName())
            || !"sm_snow_machine".equals(def.getObjectModel())
            || !def.getObjectModel().equals(server[id].getObjectModel())
            || def.width != 1 || def.height != 1 || def.type != 1
            || server[id].width != 1 || server[id].height != 1 || server[id].type != 1
            || !"WalkTo".equals(def.getCommand1()) || !"Examine".equals(def.getCommand2())
            || mesh.vertHead != 704 || mesh.faceHead != 840)
            throw new AssertionError("Snow machine registry, footprint or native mesh mismatch");
        out.println("PASS Snow machine #" + id + " native model, client and server definitions");
    }
}
