package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import com.openrsc.client.model.Sector;
import com.openrsc.server.constants.SceneryId;
import com.openrsc.server.event.rsc.GameTickEventRestorationCollisionFootprintPlanner;
import com.openrsc.server.event.rsc.GameTickEventRestorationCollisionFootprintPlanner.*;
import com.openrsc.server.model.world.NativeLayeredGameObjectRegistry;
import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.model.world.coordinate.WorldLocation;
import com.openrsc.server.model.world.region.TileValue;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;

public final class CastleTownNativeTest {
    static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    static WorldLocation at(int x, int z) {
        return WorldLocation.global(new WorldCoordinate(x,z,0));
    }
    static TileValue blocked(int overlay) {
        TileValue tile = new TileValue();
        tile.overlay = (byte) overlay;
        tile.initializeTerrainCollision();
        tile.setTerrainBlocked(true);
        return tile;
    }
    static void crossing(int dir) throws Exception {
        boolean straight = dir == 0 || dir == 4;
        int id = SceneryId.JP_BRIDGE.id();
        Result footprint = GameTickEventRestorationCollisionFootprintPlanner.plan(
            Operation.REGISTER, ConstructorState.of(id,47,47,dir,0),
            Definition.scenery(0,2,5,"Curved bridge",new String[0]), false, WorldBounds.of(200,200));
        require(footprint.getContributionTileCount()==20, "two lanes and reciprocal rails");
        NativeLayeredGameObjectRegistry<String> registry = new NativeLayeredGameObjectRegistry<>();
        long generation = registry.getGeneration();
        registry.register(generation,"test",at(47,47),0,dir,"test",footprint, Collections.emptyList());
        World w = new World(null,null,false);
        Field sectors = World.class.getDeclaredField("sectors");
        sectors.setAccessible(true);
        Sector[] cells = (Sector[]) sectors.get(w);
        for(int i=0;i<cells.length;i++) cells[i]=Sector.blankLoaded();
        for(int x=0;x<w.collisionFlags.length;x++) for(int z=0;z<w.collisionFlags.length;z++){
            int row = (straight ? z : x)-47;
            if(row>=0 && row<5) {
                w.collisionFlags[x][z]=64;
                cells[(z/48)*World.ACTIVE_SECTION_GRID+x/48].getTile(x%48,z%48).groundOverlay=2;
            }
        }
        int[] px = new int[30000], pz = new int[30000];
        int sx = straight?47:46, sz=straight?46:47, tx=straight?48:52, tz=straight?52:48;
        require(w.findPath(px,pz,sx,sz,tx,tx,tz,tz,false)<0,"water blocked");
        w.crossings.add(id,47,47,dir,24);
        require(w.findPath(px,pz,sx,sz,tx,tx,tz,tz,false)>0,"walk from bank to bank");
        require(w.findPath(px,pz,tx,tz,sx,sx,sz,sz,false)>0,"walk back");
        int[][] flags=w.crossings.route(w.collisionFlags,w);
        for(int row=0;row<5;row++)for(int lane=-1;lane<=2;lane++) {
            int x=47+(straight?lane:row), z=47+(straight?row:lane);
            TileValue tile = registry.applyCollision(at(x,z),blocked(2));
            require(tile.traversalMask==flags[x][z],"client/server tile mismatch "+dir+" "+lane+" "+row);
            require((flags[x][z]&64)==(lane<0||lane>1?64:0),"water outside only");
            require((flags[x][z]&15)!=0,"railing");
            if(lane<0||lane>1)continue;
            int[] hit=w.crossings.pick(x*128+64,-600,z*128+64,0,1,0);
            require(hit!=null && hit[0]==x && hit[1]==z,"walking destination");
            require(w.findPath(px,pz,sx,sz,x,x,z,z,false)>0,"clickable lane");
            require((registry.applyCollision(at(x,z),blocked(255)).traversalMask&64)!=0,"blocked land retained");
            require((registry.applyCollision(at(x,z),blocked(11)).traversalMask&64)!=0,"lava retained");
            require((registry.applyCollision(at(x,z),blocked(250)).traversalMask&64)==0,"packed water");
            tile.addBlockingScenery();
            require((tile.traversalMask&64)!=0,"separate obstacle retained");
        }
        int x=47*128+(straight?128:320),z=47*128+(straight?320:128);
        require(w.getWalkingElevation(x,z)==68,"arched middle");
        require(w.getWalkingElevation(47*128,47*128)==24,"landing");
        w.crossings.protectObstacle(47,47,1,1);
        flags=w.crossings.route(w.collisionFlags,w);
        require((flags[47][47]&64)!=0,"client retains separate obstacle");
        require(w.findPath(px,pz,sx,sz,tx,tx,tz,tz,false)>0,"other lane stays open");
        w.crossings.protectObstacle(47,47,2,2);
        require(w.findPath(px,pz,sx,sz,tx,tx,tz,tz,false)<0,"obstacles on both lanes");
        w.crossings.clear();
        registry.unregister(generation,"test","test");
        require(registry.getCollisionTileCount()==0 && (registry.applyCollision(at(47,47),blocked(2)).traversalMask&64)!=0,"removed bridge");
        require(w.findPath(px,pz,sx,sz,tx,tx,tz,tz,false)<0,"client water restored");
        w.crossings.add(SceneryId.JP_TORII.id(),10,10,dir,0);
        flags=w.crossings.route(w.collisionFlags,w);
        for(int j=0;j<4;j++)require(flags[10+(straight?j:0)][10+(straight?0:j)]==((j==0||j==3)?64:0),"gate posts");
    }
    private static void furnishing(SceneryId scenery, int id, String model, int width, int height,
                                   int vertices, int faces, RSModel[] models) {
        GameObjectDef def = EntityHandler.getObjectDef(id);
        require(scenery.id() == id && SceneryId.getById(id) == scenery && model.equals(def.getObjectModel()),
            "furnishing ID " + id);
        require(def.width == width && def.height == height && def.type == 1, "solid footprint " + id);
        RSModel mesh = models[def.modelID];
        require(mesh.vertHead == vertices && mesh.faceHead == faces, "complete mesh " + id);
    }

    public static void main(String[] args) throws Exception {
        java.io.PrintStream out=System.out;
        Path root=Paths.get(args[0]);
        com.openrsc.server.external.GameObjectDef[] server=DockSupportNativeTest.loadServerDefinitions(root);
        RSModel[] models=DockSupportNativeTest.loadClientModels(root);
        require(CastleTownSurfaces.BRIDGE==SceneryId.JP_BRIDGE.id() && CastleTownSurfaces.TORII==SceneryId.JP_TORII.id(),"ID parity");
        int altar = SceneryId.JP_KAMI_ALTAR.id();
        require(altar == 1419 && "sm_jp_kami_altar".equals(EntityHandler.getObjectDef(altar).getObjectModel()), "Kami altar");
        for(int id=1376;id<=SceneryId.JP_ROYAL_FUTON.id();id++) {
            GameObjectDef def=EntityHandler.getObjectDef(id);
            require(def.getObjectModel().equals(server[id].getObjectModel()) && def.getName().equals(server[id].getName())
                && def.getDescription().equals(server[id].getDescription()) && !def.getDescription().isEmpty()
                && def.getGroundItemVar()==server[id].getGroundItemVar()
                && def.width==server[id].width && def.height==server[id].height && def.type==server[id].type
                && "WalkTo".equals(def.getCommand1()) && "Examine".equals(def.getCommand2()),"registry "+id);
            if (id>=1404 && id<=SceneryId.JP_PERSIMMON_PICKED.id()) {
                boolean solid=id==altar || id==SceneryId.JP_PERSIMMON.id() || id==SceneryId.JP_PERSIMMON_PICKED.id()
                    ||  id==SceneryId.JP_SAKAKI.id() || id==SceneryId.JP_MOON_BAMBOO.id()
                    || id==SceneryId.JP_HORAI.id() || id==SceneryId.JP_SAKAKI_STUMP.id()
                    || (id>=SceneryId.JP_MOON_BAMBOO_CUT.id() && id<=SceneryId.JP_BAMBOO_3_CUT.id());
                require(SceneryId.getById(id).id()==id && def.width==1 && def.height==1
                    && def.type==(solid?1:0), "regional footprint "+id);
            }
            RSModel mesh=models[def.modelID];
            require(mesh!=null && mesh.vertHead>10 && mesh.faceHead>10, "mesh "+id);
        }
        // Open crates recess the item below the 44-unit rim. Closed crates support it on the lid.
        require(EntityHandler.getObjectDef(SceneryId.JP_TABLE.id()).getGroundItemVar()==49, "low table top");
        require(EntityHandler.getObjectDef(SceneryId.JP_SHELF.id()).getGroundItemVar()==60, "shelf top");
        require(EntityHandler.getObjectDef(SceneryId.JP_LONG_SHELF.id()).getGroundItemVar()==60, "long shelf top");
        require(EntityHandler.getObjectDef(SceneryId.JP_OPEN_CRATE.id()).getGroundItemVar()==24, "inside open crate");
        require(EntityHandler.getObjectDef(SceneryId.JP_SMALL_CRATE.id()).getGroundItemVar()==48, "crate lid");
        furnishing(SceneryId.JP_SHELF, 1426, "sm_jp_shelf", 1, 1, 192, 144, models);
        furnishing(SceneryId.JP_LONG_SHELF, 1427, "sm_jp_long_shelf", 2, 1, 192, 144, models);
        furnishing(SceneryId.JP_FISH_DISPLAY, 1428, "sm_jp_fish_display", 2, 1, 776, 732, models);
        furnishing(SceneryId.JP_DRYING_RACK, 1429, "sm_jp_drying_rack", 1, 1, 484, 429, models);
        furnishing(SceneryId.JP_OPEN_CRATE, 1430, "sm_jp_open_crate", 1, 1, 200, 150, models);
        furnishing(SceneryId.JP_SMALL_CRATE, 1431, "sm_jp_small_crate", 1, 1, 248, 186, models);
        furnishing(SceneryId.JP_SCROLL_SHELF, 1432, "sm_jp_scroll_shelf", 2, 1, 1024, 678, models);
        furnishing(SceneryId.JP_FLOOR_FUTON, 1433, "sm_jp_floor_futon", 1, 2, 232, 184, models);
        furnishing(SceneryId.JP_ROYAL_FUTON, 1434, "sm_jp_royal_futon", 2, 2, 312, 246, models);
        String[] crops = {"Rice", "Soybeans", "Wasabi", "Persimmon"};
        for (int i = 0; i < crops.length; i++) {
            int id = 3648 + i;
            String png = crops[i].toLowerCase(java.util.Locale.ROOT);
            com.openrsc.client.entityhandling.defs.ItemDef item = EntityHandler.getItemDef(id);
            require(crops[i].equals(item.getName()) && !item.isStackable()
                && item.getSpriteLocation().startsWith("external-png:" + png + "@"), "crop item " + id);
            String path = "/myworld-assets/sprites/items/inventory-ground/resources/" + png + ".png";
            try (java.io.InputStream in = CastleTownNativeTest.class.getResourceAsStream(path)) {
                require(in != null, "missing packaged sprite " + id);
                java.awt.image.BufferedImage icon = javax.imageio.ImageIO.read(in);
                require(icon.getWidth() == 48 && icon.getHeight() == 32, "crop canvas " + id);
            }
        }
        for(int t=85;t<=94;t++) require(EntityHandler.getTextureDef(t)!=null,"texture "+t);
        for(int d=229;d<=232;d++) require(EntityHandler.getDoorDef(d).getModelVar2()==88+d-229,"wall "+d);
        require(EntityHandler.getTileDef(82).getColour()==85 && EntityHandler.getTileDef(83).getColour()==86,"mats");
        require(EntityHandler.getElevationDef(6).getUnknown2()==87,"clay");
        for(int i=0;i<3;i++) {
            require(EntityHandler.getElevationDef(7+i).getUnknown2()==92+i,"capital roof "+i);
            require(EntityHandler.getTextureDef(92+i).getNativeSpriteId()==4137+i,"capital sprite "+i);
        }
        for(int dir=0;dir<8;dir+=2) crossing(dir);
        out.println("PASS castle town native definitions, all meshes, bridge path, picking, height, rails and removal");
    }
}
