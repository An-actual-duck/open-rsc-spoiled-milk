package orsc;

import java.util.Arrays;
import orsc.graphics.three.*;
import orsc.graphics.two.MudClientGraphics;

/** A slope shared by two triangles must shade identically from the street and upstairs. */
public final class FloorShadingFixture {
    private static Renderer3DWorldChunkFrame.ChunkMesh slope(boolean street) {
        Renderer3DModelKind kind = street ? Renderer3DModelKind.TERRAIN : Renderer3DModelKind.WALL;
        int[] blend = {0x44aa33,0x449933,0x448833,0x447733,0x44aa33,0x448833};
        return new Renderer3DWorldChunkFrame.ChunkMesh(0,0,0,0,0,
            new int[]{128,0,0, 0,0,0, 0,0,128, 128,96,128, 128,0,0, 0,0,128},
            null,null,null,blend,new int[]{100,120,150,160,100,150},new int[]{0,1,2,3,4,5},
            new int[]{12345678,12345678},new int[]{0x446622,0x446622},
            new Renderer3DModelKind[]{kind,kind},
            new Renderer3DMaterialFamily[]{Renderer3DMaterialFamily.TERRAIN,Renderer3DMaterialFamily.TERRAIN},
            null,null,new int[]{1,1},null,0,0,street?2:0,street?0:2,0,false,
            Renderer3DWorldChunkFrame.CHUNK_ROLE_WORLD,42L);
    }

    public static void main(String[] args) {
        Scene scene = new Scene(new MudClientGraphics(64,64,1),4,16,4);
        scene.setMidpoints(32,true,64,32,32,9,64);
        scene.setCamera(0,-4,0,768,0,0,600);
        scene.setFrustum(0,11,7,1);
        scene.endScene(0);
        Renderer3DFrame frame = scene.getRenderer3DFrame();
        OpenGLWorldChunkRenderer renderer = new OpenGLWorldChunkRenderer(null,null,null,true,true,false,false,true,true,false);
        Renderer3DWorldChunkFrame.ChunkMesh street=slope(true), below=slope(false);
        if (below.getTerrainTriangles()!=0 || below.getTriangleModelKind(0)!=Renderer3DModelKind.WALL)
            throw new AssertionError("View-only terrain changed ownership");
        OpenGLWorldChunkRenderer.prepareSurfaceDiffuseLighting(below);
        float[] previous=null;
        for (RendererGeometrySettings.Mode mode : new RendererGeometrySettings.Mode[]{
                RendererGeometrySettings.Mode.SMOOTH, RendererGeometrySettings.Mode.FACETED}) {
            RendererGeometrySettings.setMode(mode);
            float[] actual=renderer.copyBackendChunkVertices(below,frame);
            if (!Arrays.equals(actual,renderer.copyBackendChunkVertices(street,frame))
                    || !Arrays.equals(renderer.copyBackendCompactChunkVertices(below,frame),
                                      renderer.copyBackendCompactChunkVertices(street,frame)))
                throw new AssertionError("Floor shading mismatch in "+mode);
            if (Arrays.equals(previous,actual)) throw new AssertionError("Geometry toggle ineffective");
            previous=actual;
        }
        System.out.println("Smooth and faceted slope match in float and compact layouts");
    }
}
