package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sector;
import java.lang.reflect.Method;
import java.io.DataInputStream;
import java.util.HashSet;

/** Walk every supported page in the paired test world, plus a real sector seam. */
public final class UpperWorldFixture {
    private static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    private static void checkCastleCorners(World world, UpperWorld atlas) {
        BuildingSkin skin = new BuildingSkin(atlas.revision,2,13,2);
        // Four exposed corners of the southern turret and an intact tile inside it.
        int[][] samples = {{137,664,0}, {140,664,1}, {137,669,2}, {140,669,3}, {139,667,-1}};
        world.addStory(skin,2,3,true);
        for (int[] sample : samples) {
            int x = (sample[0]-96)*128, z = (sample[1]-624)*128;
            int expected = sample[2]<0 ? 15 : 15 ^ (1 << sample[2]);
            int found = 0;
            for (BuildingSkin.Face face : skin.faces) {
                if (face.material != Renderer3DMaterialFamily.TERRAIN) continue;
                int mask = 0;
                for (int i=0; i<face.xyz.length; i+=3) {
                    int dx = face.xyz[i]-x, dz = face.xyz[i+2]-z;
                    if ((dx!=0 && dx!=128) || (dz!=0 && dz!=128)) { mask=0; break; }
                    mask |= 1 << (dx/128 + 2*(dz/128));
                }
                if (mask==0) continue;
                check(mask==expected, "wrong castle corner at "+sample[0]+","+sample[1]);
                found++;
            }
            check(found==1, "missing or duplicated castle floor at "+sample[0]+","+sample[1]);
        }
    }

    public static void main(String[] args) throws Exception {
        for (String name : new String[]{"loadDoorDefinitions", "loadElevationDefinitions", "loadTileDefinitions",
                "loadGameObjectDefinitionsA", "loadGameObjectDefinitionsB"}) {
            Method loader = EntityHandler.class.getDeclaredMethod(name);
            loader.setAccessible(true);
            loader.invoke(null);
        }
        UpperWorld atlas = UpperWorld.INSTANCE;
        check(atlas != null, "missing atlas");
        check(!UpperWorld.valid(135,661,0,1), "underneath first floor");
        check(UpperWorld.valid(135,661,1,2), "exposed first floor");
        check(!UpperWorld.valid(137,665,1,2), "covered by second floor");
        check(UpperWorld.valid(132,664,0,2), "courtyard");
        check(atlas.height(1,1,20)<0, "independent map");
        check(atlas.height(1,75,697)<0 && atlas.height(1,594,547)<0, "staff room and isolated battlement");
        check(atlas.height(1,636,692)>0 && atlas.height(1,653,696)>0, "village decks");
        check(atlas.groundVisible(653,696,1) && !UpperWorld.valid(653,696,0,1), "terrain only below deck");
        check(atlas.groundVisible(692,505,2) && !UpperWorld.valid(692,505,0,2), "mixed wooden deck");
        check(!atlas.groundVisible(135,661,1), "indoors");
        check(atlas.height(2,685,508)==atlas.height(2,693,506) && atlas.height(2,685,508)>0, "agility swing");
        check(atlas.height(2,703,440)==atlas.height(2,703,461) && atlas.height(2,703,440)>0, "Grand Tree spans");
        check(atlas.height(1,143,528)>0 && atlas.height(1,143,528)==atlas.height(1,144,528), "seam height");
        int marker = Integer.MIN_VALUE | 104 << 15 | 632;
        LowerScenery layout = LowerScenery.decode(new int[]{marker, 0, 5184<<16},2);
        check(layout != null && !layout.empty(0), "regional pages");
        check(!layout.matches(LowerScenery.decode(new int[]{marker+8,0,5184<<16},2),0), "origin invalidation");
        check(LowerScenery.decode(new int[]{marker,5184<<16},1)==null, "out of range story");
        orsc.Config.F_CACHE_DIR = java.nio.file.Paths.get("Client_Base","Cache").toAbsolutePath().toString();
        World world = new World(null,null,false);
        checkCastleCorners(world,atlas);
        Method build = World.class.getDeclaredMethod("prepareLower",BuildingSkin.Page.class);
        build.setAccessible(true);
        int blendedPages = 0;
        HashSet<Integer> seen = new HashSet<>();
        try (DataInputStream file = new DataInputStream(UpperWorld.class.getResourceAsStream("/map-runtime/upper-views.bin"))) {
            file.readFully(new byte[68]);
            int count = file.readInt();
            for (int i=0;i<count;i++) {
                int l=file.readUnsignedByte(), x=file.readUnsignedShort(), z=file.readUnsignedShort(), h=file.readUnsignedShort();
                int sx=x/48, sz=z/48;
                if (h==0 || !seen.add(l<<16 | sx<<8 | sz)) continue;
                BuildingSkin tag = new BuildingSkin(atlas.revision,sx,sz,2);
                tag.general = true;
                BuildingSkin.Page page = new BuildingSkin.Page(Sector.blankLoaded(),tag,l,48,48,new boolean[2304]);
                // Start every independent sector visit detached from the last one.
                world.lowerFocus(-1,-1);
                check(build.invoke(world,page)==null, "initial detach");
                world.lowerFocus(x,z);
                BuildingSkin.Page prepared = (BuildingSkin.Page)build.invoke(world,page);
                check(prepared != null && prepared.skin.ground==h, "landing "+x+","+z);
                check(prepared == build.invoke(world,page), "retained floor");
                Renderer3DWorldChunkFrame.ChunkMesh result = world.lowerPresentation(prepared,l);
                check(result != null, "no mesh");
                check(result.getTerrainTriangles()==0, "background became active terrain");
                boolean blended = false;
                for (int t=0; t<result.getTriangleCount(); t++) {
                    if (result.getTriangleMaterialFamily(t)!=Renderer3DMaterialFamily.TERRAIN) continue;
                    check(result.getTriangleShadingKind(t)==Renderer3DModelKind.TERRAIN, "flat background");
                    if (result.getTriangleTerrainVariationMask(t)!=0
                            && result.getVertexTerrainBlendStrength(result.getIndex(3*t))>0) blended = true;
                }
                if (blended) blendedPages++;
                if (Boolean.getBoolean("test.meshSignatures"))
                    System.out.println(sx+","+sz+","+l+" "+result.getTriangleCount()+" "+result.getStorageSignature()+" "+result.getSignature());
                world.lowerFocus(-1,-1);
                check(build.invoke(world,page)==null, "detached");
                world.lowerFocus(x,z);
                BuildingSkin.Page retry = (BuildingSkin.Page)build.invoke(world,page);
                check(retry!=prepared && retry.skin==prepared.skin, "reuse static geometry only "+sx+","+sz+" prepared "+prepared.skin.sectorX+","+prepared.skin.sectorZ);
            }
        }
        check(blendedPages>0,"lost landscape blend inputs");
        System.out.println("Blended landscape pages "+blendedPages);
        check(seen.size()>=66,"coverage");
        System.out.println("Passed "+seen.size()+" level/sector combinations");
    }
}
