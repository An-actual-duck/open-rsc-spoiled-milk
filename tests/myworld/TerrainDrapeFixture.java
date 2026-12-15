package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.GameObjectDef;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

/** Exercise actual model transforms on all rotations of the shipped one-tile vine. */
public final class TerrainDrapeFixture {
    public static void main(String[] args) throws Exception {
        EntityHandler.load(true);
        GameObjectDef def = EntityHandler.getObjectDef(1371);
        if (!TerrainDrape.enabled(def) || TerrainDrape.enabled(EntityHandler.getObjectDef(1370))
            || TerrainDrape.enabled(EntityHandler.getObjectDef(1372))) throw new AssertionError("opt-in");
        if (TerrainDrape.available(TerrainDrape.pack(World.PRESENTATION_ELEVATION_UNAVAILABLE, 0), 0))
            throw new AssertionError("incomplete row");

        RSModel source = new RSModel(Files.readAllBytes(Paths.get(args[0])), 0, false);
        Field y = RSModel.class.getDeclaredField("vertY");
        y.setAccessible(true);
        int[] original = ((int[]) y.get(source)).clone();
        GameObjectDef depleted = EntityHandler.getObjectDef(1373);
        if (!depleted.getObjectModel().equals(def.getObjectModel()) || !"WalkTo".equals(depleted.getCommand1()))
            throw new AssertionError("depleted ivy definition");
        int checked = 0;
        for (int[] c : new int[][]{{75,75,75,75},{0,240,0,240},{300,300,0,0},{-60,45,90,15},{63,6,9,255},{0,765,0,765},{765,0,0,765},{3279,3252,4764,4983},{2325,3273,2256,3465}}) {
            int south = TerrainDrape.pack(c[0], c[1]), north = TerrainDrape.pack(c[2], c[3]);
            for (int dir = 0; dir < 8; dir++) {
                RSModel copy = source.clone();
                int before = copy.faceHead;
                copy = StaticSceneryModels.gameObject(copy, def, 1371, 0, 0, dir, 128, 0, south, north);
                if (c[1]==240 && copy.faceHead < before*1.8) throw new AssertionError("missing repeats");
                RSModel cut = StaticSceneryModels.gameObject(source.clone(), depleted, 1373, 0, 0, dir, 128, 0, south, north);
                if (cut.faceHead >= copy.faceHead || (c[0]==75 ? cut.faceHead!=0 : cut.faceHead==0))
                    throw new AssertionError("depleted face count " + cut.faceHead);
                cut.clone();
                copy.clone(); // commits rotation and translation on copy
                if (c[1]==240 || c[0]==300) {
                    // Uphill is east on the first ramp and south on the second.
                    int rise = c[1]==240 ? 240 : 300;
                    double boundary = 128*128 / Math.hypot(128,rise);
                    int[] cutY = (int[]) y.get(cut);
                    java.util.Set<String> kept = new java.util.HashSet<>();
                    for (int i=0; i<cut.vertHead; i++) {
                        int x=cut.vertX[i], z=cut.vertZ[i];
                        if ((rise==240 ? x : 128-z) < boundary-.501) throw new AssertionError("bottom remains");
                        kept.add(x+","+z+","+cutY[i]);
                    }
                    int[] fullY = (int[]) y.get(copy);
                    for (int i=0; i<copy.vertHead; i++) {
                        int x=copy.vertX[i], z=copy.vertZ[i];
                        if ((rise==240 ? x : 128-z)>boundary+1 && !kept.contains(x+","+z+","+fullY[i]))
                            throw new AssertionError("upper ivy moved");
                    }
                }
                double uphillX=(c[1]-c[0]+c[3]-c[2])*.5, uphillZ=(c[2]-c[0]+c[3]-c[1])*.5;
                boolean eastWest=Math.abs(uphillX)>Math.abs(uphillZ);
                double grade=eastWest?uphillX:uphillZ;
                int buried=0;
                int[] actual = (int[]) y.get(copy);
                for (int i = 0; i < copy.vertHead; i++) {
                    int x = copy.vertX[i], z = copy.vertZ[i];
                    if (x < 0 || z < 0 || x > 128 || z > 128) throw new AssertionError("outside tile");
                    double expected = x+z<=128 ? c[0]+((c[1]-c[0])*x+(c[2]-c[0])*z)/128.0
                        : c[3]+((c[2]-c[3])*(128-x)+(c[1]-c[3])*(128-z))/128.0;
                    double clearance=-actual[i]-expected;
                    double edge=64-Math.signum(grade)*((eastWest?x:z)-64);
                    double distance=edge*Math.hypot(128,grade)/128;
                    if (distance>=48 && clearance<=0) throw new AssertionError("buried below crest");
                    if (clearance > 15+Math.max(Math.abs(c[1]-c[0])+Math.abs(c[2]-c[0]),
                        Math.abs(c[3]-c[1])+Math.abs(c[3]-c[2]))/256.0) throw new AssertionError("clearance "+clearance);
                    if (edge==0) {
                        if (clearance>=0) throw new AssertionError("exposed cut at crest");
                        buried++;
                    }
                    checked++;
                }
                if (Math.abs(grade)>=128 && buried==0) throw new AssertionError("missing crest on steep slope");
            }
        }
        if (!Arrays.equals(original, (int[]) y.get(source)) || checked == 0) throw new AssertionError("source changed");
        System.out.println("PASS " + checked + " vertex heights across 72 placements");
    }
}
