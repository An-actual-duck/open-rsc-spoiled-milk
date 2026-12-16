package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Compile the matching pilot map once, outside the frame loop. No arguments tests the result. */
public final class ExteriorBake {
    private final List<Integer> tiles = new ArrayList<>();
    private final List<BuildingSkin.Face> faces = new ArrayList<>();
    private int sx=171, sz=171;

    private void write(DataOutputStream out) throws IOException {
        out.writeInt(tiles.size());
        for (int tile:tiles) out.writeInt(tile);
        out.writeInt(faces.size());
        for (BuildingSkin.Face f:faces) {
            out.writeInt(f.material.getShaderId());
            out.writeInt(f.front);
            out.writeInt(f.back);
            out.writeFloat(f.start);
            out.writeFloat(f.scale);
            out.writeByte(f.xyz.length);
            for (int coord:f.xyz) out.writeInt(coord);
        }
    }

    private static int key(int x,int z) { return x<<16 | z; }

    private static void verify() {
        BuildingExteriors scene = new BuildingExteriors();
        Renderer3DWorldChunkFrame empty = Renderer3DWorldChunkFrame.EMPTY;
        Renderer3DWorldChunkFrame outside = scene.append(empty,131,668,96,624,false);
        int count = outside.getChunks().size();
        if (count<2 || outside!=scene.append(empty,131,668,96,624,false)) throw new AssertionError("street");
        if (scene.append(empty,135,661,96,624,false).getChunks().size()!=count-1) throw new AssertionError("cutaway");
        if (scene.append(empty,131,668,48,624,false).getChunks().size()!=count) throw new AssertionError("rebase");
        for (int x=0;x<1000;x+=48) for (int z=0;z<1000;z+=48) scene.append(empty,x,z,x-48,z-48,false);
        Renderer3DWorldChunkFrame open=scene.append(empty,131,668,96,624,true);
        if (open.getMaterialFamilyTriangleCount(Renderer3DMaterialFamily.ROOF)!=0 ||
                open.getMaterialFamilyTriangleCount(Renderer3DMaterialFamily.WALL)==0 ||
                outside.getTotalTriangleCount()<=open.getTotalTriangleCount()) throw new AssertionError("roof setting");
        // Same camera and input frame. Toggle twice without a sector change.
        for (int i=0; i<3; i++) {
            Renderer3DWorldChunkFrame restored = scene.append(empty,131,668,96,624,false);
            if (restored.getTotalTriangleCount()!=outside.getTotalTriangleCount()
                    || restored.getStaticPresentationSignature()!=outside.getStaticPresentationSignature()
                    || restored.getObjectShadowCasterSignature()!=outside.getObjectShadowCasterSignature())
                throw new AssertionError("roof restore after toggle");
            Renderer3DWorldChunkFrame hidden = scene.append(empty,131,668,96,624,true);
            if (hidden.getStaticPresentationSignature()!=open.getStaticPresentationSignature()
                    || hidden.getMaterialFamilyTriangleCount(Renderer3DMaterialFamily.ROOF)!=0
                    || hidden.getMaterialFamilyTriangleCount(Renderer3DMaterialFamily.WALL)
                        !=outside.getMaterialFamilyTriangleCount(Renderer3DMaterialFamily.WALL))
                throw new AssertionError("walls or roof changed across toggles");
        }
        int x=143*128+64, z=532*128+64;
        int street=scene.append(empty,143,532,0,0,false).getChunks().size();
        scene.sightline(x,-64,z,x,-564,z-1024,0,0);
        if (scene.append(empty,143,532,0,0,false).getChunks().size()>=street) throw new AssertionError("camera cut");
        scene.sightline(x,-64,z,x,-564,z+1024,0,0);
        if (scene.append(empty,143,532,0,0,false).getChunks().size()!=street) throw new AssertionError("camera restore");
        scene.clearView();
        System.out.println("Street, cutaway, rebase and sector sweep passed");
    }

    public static void main(String[] args) throws Exception {
        for (String name:new String[]{"loadDoorDefinitions","loadElevationDefinitions","loadTileDefinitions",
                "loadGameObjectDefinitionsA","loadGameObjectDefinitionsB"}) {
            Method method=EntityHandler.class.getDeclaredMethod(name);
            method.setAccessible(true);
            method.invoke(null);
        }
        if (args.length==0) { verify(); return; }
        UpperWorld atlas=Objects.requireNonNull(UpperWorld.INSTANCE);
        orsc.Config.F_CACHE_DIR=java.nio.file.Paths.get("Client_Base","Cache").toAbsolutePath().toString();
        World world=new World(null,null,false);
        TreeSet<Integer> remaining=new TreeSet<>(), sectors=new TreeSet<>();
        try (DataInputStream file=new DataInputStream(UpperWorld.class.getResourceAsStream("/map-runtime/upper-views.bin"))) {
            file.readFully(new byte[68]);
            for (int n=file.readInt();n>0;n--) {
                int l=file.readUnsignedByte(), x=file.readUnsignedShort(), z=file.readUnsignedShort();
                file.readUnsignedShort();
                if (!atlas.isBuilding(l,x,z)) continue;
                remaining.add(key(x,z));
                sectors.add(key(x/48,z/48));
            }
        }
        Map<Integer,ExteriorBake> owner=new HashMap<>();
        List<ExteriorBake> shells=new ArrayList<>();
        while (!remaining.isEmpty()) {
            ExteriorBake shell=new ExteriorBake();
            shells.add(shell);
            shell.tiles.add(remaining.pollFirst());
            for (int i=0;i<shell.tiles.size();i++) {
                int tile=shell.tiles.get(i);
                owner.put(tile,shell);
                shell.sx=Math.min(shell.sx,(tile>>>16)/48);
                shell.sz=Math.min(shell.sz,(tile&65535)/48);
                for (int delta:new int[]{1,-1,65536,-65536})
                    if (remaining.remove(tile+delta)) shell.tiles.add(tile+delta);
            }
        }
        for (int sector:sectors) {
            int sx=sector>>>16, sz=sector&65535;
            BuildingSkin skin=new BuildingSkin(atlas.revision,sx,sz,2);
            world.addStory(skin,1,3,true);
            world.addStory(skin,2,3,true);
            for (BuildingSkin.Face face:skin.faces) {
                int[] v=face.xyz;
                int x=0,z=0, unit=128*(v.length/3);
                for (int i=0;i<v.length;i+=3) { x+=v[i]; z+=v[i+2]; }
                int tx=Math.floorDiv(x,unit)+sx*48, tz=Math.floorDiv(z,unit)+sz*48;
                // Boundary walls may be encoded on the empty side of a footprint.
                if (!atlas.isBuilding(face.story,tx,tz)) {
                    if (x%unit==0 && atlas.isBuilding(face.story,tx-1,tz)) tx--;
                    else if (z%unit==0 && atlas.isBuilding(face.story,tx,tz-1)) tz--;
                    else continue;
                }
                if (tx/48!=sx || tz/48!=sz) continue;
                ExteriorBake shell=owner.get(key(tx,tz));
                for (int i=0;i<v.length;i+=3) {
                    v[i]+=(sx-shell.sx)*6144;
                    v[i+2]+=(sz-shell.sz)*6144;
                }
                shell.faces.add(face);
            }
        }
        int empty=(int)shells.stream().filter(s->s.faces.isEmpty()).count();
        shells.removeIf(s->s.faces.isEmpty());
        try (DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(args[0]))))) {
            out.writeInt(BuildingExteriors.FORMAT);
            out.writeUTF(atlas.revision);
            out.writeInt(shells.size());
            for (ExteriorBake shell:shells) shell.write(out);
        }
        System.out.println(shells.size()+" shells, "+empty+" empty, "+shells.stream().mapToInt(s->s.faces.size()).sum()+" faces");
    }
}
