package orsc.graphics.three;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import orsc.graphics.three.Renderer3DWorldChunkFrame.ChunkMesh;

/** Offline upper shells for street views. No collision, objects or interaction handles. */
final class BuildingExteriors {
    static final int FORMAT = 0x55505831;
    private static final Layout DATA = load();
    private final Map<Shell,ChunkMesh> meshes = new HashMap<>();
    private Renderer3DWorldChunkFrame input, output;
    private int sx, sz, originX, originZ;
    private Shell hidden;
    private BuildingSkin tower;
    private ChunkMesh towerMesh;
    private boolean roofsHidden;
    private final BitSet obscuring = new BitSet(), previous = new BitSet();

    private static final class Layout {
        final Map<Integer,Shell> owners = new HashMap<>();
        final List<Shell> shells = new ArrayList<>();
    }

    private static final class Shell {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX, maxZ;
        int id, top;
        BuildingSkin.Face[] faces;

        boolean nearby(int x,int z) {
            return minX <= x+1 && maxX >= x-1 && minZ <= z+1 && maxZ >= z-1;
        }
    }

    private static int count(DataInputStream in,int limit) throws IOException {
        int value = in.readInt();
        if (value <= 0 || value > limit) throw new IOException("Exterior count");
        return value;
    }

    private static Layout load() {
        if (UpperWorld.INSTANCE == null) return null;
        try (InputStream file = BuildingExteriors.class.getResourceAsStream("/map-runtime/upper-exteriors.bin")) {
            if (file == null) return null;
            DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(file)));
            if (in.readInt()!=FORMAT || !UpperWorld.INSTANCE.revision.equals(in.readUTF())) return null;
            Layout result = new Layout();
            int remainingTiles = 100000, remainingFaces = 200000;
            for (int n=count(in,4096); n>0; n--) {
                Shell shell = new Shell();
                int tiles = count(in,remainingTiles);
                remainingTiles -= tiles;
                for (int i=0; i<tiles; i++) {
                    int key = in.readInt(), x = (key>>>16)/48, z = (key&65535)/48;
                    if (x>170 || z>170 || result.owners.put(key,shell)!=null) throw new IOException("Exterior tile");
                    shell.minX = Math.min(shell.minX,x);
                    shell.minZ = Math.min(shell.minZ,z);
                    shell.maxX = Math.max(shell.maxX,x);
                    shell.maxZ = Math.max(shell.maxZ,z);
                }
                shell.faces = new BuildingSkin.Face[count(in,remainingFaces)];
                remainingFaces -= shell.faces.length;
                for (int i=0; i<shell.faces.length; i++) {
                    Renderer3DMaterialFamily material = Renderer3DMaterialFamily.fromShaderId(in.readInt());
                    int front = in.readInt(), back = in.readInt();
                    float start = in.readFloat(), scale = in.readFloat();
                    int length = in.readUnsignedByte();
                    if (length!=9 && length!=12) throw new IOException("Exterior polygon");
                    int[] xyz = new int[length];
                    for (int j=0;j<length;j++) xyz[j] = in.readInt();
                    for (int j=1;j<length;j+=3) shell.top = Math.min(shell.top,xyz[j]);
                    shell.faces[i] = new BuildingSkin.Face(0,0,material,front,back,xyz,start,scale);
                }
                shell.id = result.shells.size();
                result.shells.add(shell);
            }
            if (in.read()!=-1) throw new IOException("Trailing exterior data");
            return result;
        } catch (IOException e) {
            System.err.println("Upper exteriors disabled: "+e);
            return null;
        }
    }

    // Trace from the character to the camera through upper-floor columns.
    // World Y decreases with altitude. Stop cutting once above the roofline.
    void sightline(int px,int py,int pz,int cx,int cy,int cz,int ox,int oz) {
        obscuring.clear();
        if (DATA==null) return;
        int steps = 1 + Math.max(Math.abs(cx-px),Math.abs(cz-pz))/32;
        for (int i=1;i<=steps;i++) {
            int x = ox + ((px+(cx-px)*i/steps)>>7);
            int z = oz + ((pz+(cz-pz)*i/steps)>>7);
            Shell shell = DATA.owners.get(x<<16 | z);
            if (shell!=null && py+(cy-py)*i/steps>=shell.top) obscuring.set(shell.id);
        }
    }

    void clearView() {
        obscuring.clear();
        input = output = null;
        // Keep only the most recent neighborhood's static shells for descent.
        // The next append evicts every shell outside the new sector window.
    }

    Renderer3DWorldChunkFrame append(Renderer3DWorldChunkFrame frame,int x,int z,int ox,int oz,boolean hideRoofs) {
        return append(frame,x,z,ox,oz,hideRoofs,null);
    }

    Renderer3DWorldChunkFrame append(Renderer3DWorldChunkFrame frame,int x,int z,int ox,int oz,
            boolean hideRoofs, BuildingSkin visibleTower) {
        // Keep the tower out of cached terrain so toggling never needs a region reload.
        if (tower != visibleTower || roofsHidden != hideRoofs) {
            tower = visibleTower;
            towerMesh = null;
            input = output = null;
        }
        if (DATA==null || x<0 || z<0) return frame;
        if (roofsHidden!=hideRoofs) {
            roofsHidden=hideRoofs;
            meshes.clear();
            input=output=null;
        }
        Shell inside = DATA.owners.get(x<<16 | z);
        if (input==frame && sx==x/48 && sz==z/48 && hidden==inside && originX==ox && originZ==oz && previous.equals(obscuring)) return output;
        previous.clear();
        previous.or(obscuring);
        sx=x/48;
        sz=z/48;
        originX=ox;
        originZ=oz;
        hidden=inside;
        meshes.keySet().removeIf(shell -> !shell.nearby(sx,sz));
        List<ChunkMesh> chunks = null;
        for (Shell shell : DATA.shells) {
            if (shell==hidden || obscuring.get(shell.id) || !shell.nearby(sx,sz)) continue;
            ChunkMesh mesh = meshes.get(shell);
            if (mesh==null) mesh = World.exteriorMesh(shell.minX,shell.minZ,shell.faces,hideRoofs);
            if (mesh==null || mesh.getTriangleCount()==0) continue;
            int dx = (shell.minX*48-ox)*128 - mesh.getVertexOffsetX();
            int dz = (shell.minZ*48-oz)*128 - mesh.getVertexOffsetZ();
            if (dx!=0 || dz!=0) mesh = mesh.rebasePresentation(dx,dz);
            meshes.put(shell,mesh);
            if (chunks==null) chunks = new ArrayList<>(frame.getChunks());
            chunks.add(mesh);
        }
        if (tower != null) {
            if (towerMesh == null) {
                BuildingSkin.Face[] upper = tower.faces.stream().filter(face -> face.story > 0)
                    .toArray(BuildingSkin.Face[]::new);
                towerMesh = World.exteriorMesh(tower.sectorX,tower.sectorZ,upper,hideRoofs);
            }
            int dx = (tower.sectorX*48-ox)*128 - towerMesh.getVertexOffsetX();
            int dz = (tower.sectorZ*48-oz)*128 - towerMesh.getVertexOffsetZ();
            if (dx!=0 || dz!=0) towerMesh = towerMesh.rebasePresentation(dx,dz);
            if (chunks==null) chunks = new ArrayList<>(frame.getChunks());
            chunks.add(towerMesh);
        }
        input=frame;
        return output = chunks==null ? frame : Renderer3DWorldChunkFrame.fromChunks(chunks);
    }
}
