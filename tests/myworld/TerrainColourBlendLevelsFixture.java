package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.DoorDef;
import com.openrsc.client.entityhandling.defs.TileDef;
import com.openrsc.client.model.Sector;
import com.openrsc.client.model.Tile;
import com.openrsc.client.model.Sprite;
import orsc.graphics.three.CastleTownSurfaces;
import orsc.graphics.two.MudClientGraphics;
import java.lang.reflect.*;
import java.util.List;
import orsc.graphics.three.Renderer3DModelKind;
import orsc.graphics.three.Renderer3DWorldChunkFrame;
import orsc.graphics.three.World;
import orsc.util.GenUtil;

/** Actual terrain producers, with a synthetic palette and no map, server or GPU. */
public final class TerrainColourBlendLevelsFixture {
    static Field field(Class<?> owner,String name)throws Exception {
        Field result=owner.getDeclaredField(name);result.setAccessible(true);return result;
    }
    static Method method(String name,Class<?>... types)throws Exception {
        Method result=World.class.getDeclaredMethod(name,types);result.setAccessible(true);return result;
    }
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static Tile tile(Sector[] sectors,int x,int z)throws Exception {
        Sector sector=(Sector)method("sectorForLocalTile",Sector[].class,int.class,int.class).invoke(null,sectors,x,z);
        return sector.getTile(Math.floorMod(x,48),Math.floorMod(z,48));
    }
    static boolean flag(Object value,String name)throws Exception{return field(value.getClass(),name).getBoolean(value);}
    static Class<?> worldType(String name) throws ClassNotFoundException {
        return Class.forName(World.class.getName() + "$" + name);
    }
    static Object vertex(World world, Object source, int plane, int x, int z) throws Exception {
        Object[] vertices = (Object[]) method("collectTerrainVertexInputs", int.class, int.class, int.class,
            source.getClass(), worldType("TerrainPredictionSlice")).invoke(world, plane, 1, 1, source, null);
        return vertices[x * World.LOCAL_TILE_COUNT + z];
    }
    static void checkBlend(Object vertex, int quadrant, int color, int strength, String label) throws Exception {
        Method colorAt = vertex.getClass().getDeclaredMethod("blendColor", int.class);
        Method strengthAt = vertex.getClass().getDeclaredMethod("blendStrength", int.class);
        colorAt.setAccessible(true);
        strengthAt.setAccessible(true);
        check((int) colorAt.invoke(vertex, quadrant) == color && (int) strengthAt.invoke(vertex, quadrant) == strength, label);
    }
    static Object face(World world,Class<?> sourceType,Object source,int plane,int x,int z)throws Exception {
        Object[] faces=(Object[])method("collectTerrainTileFaceInputs",int.class,sourceType,
            worldType("TerrainPredictionSlice")).invoke(world,plane,source,null);
        int side=field(World.class,"LOCAL_FACE_TILE_COUNT").getInt(null);return faces[x*side+z];
    }
    static void checkTextureEdges(Object face,int edges)throws Exception {
        Method mask=face.getClass().getDeclaredMethod("variationMask");
        mask.setAccessible(true);
        check((int)mask.invoke(face)==(2|(edges<<2)),"Unexpected rocky snow edge mask");
        check(field(face.getClass(),"colorResource").getInt(face)==81
            &&field(face.getClass(),"res01").getInt(face)==81&&!flag(face,"collisionFullBlock"),
            "Rocky snow lost texture coverage or became blocked");
    }
    static void colours(Sector[] sectors,int x,int z)throws Exception {
        for(int dx=-1;dx<=0;dx++)for(int dz=-1;dz<=0;dz++){
            Tile tile=tile(sectors,x+dx,z+dz);tile.groundTexture=(byte)(dx<0?0:1);tile.groundOverlay=0;
        }
    }
    static Renderer3DWorldChunkFrame.ChunkMesh mesh(World world, Sector[] sectors, int plane) throws Exception {
        Object terrain = method("buildTerrainModelInput", int.class, int.class, int.class, Sector[].class)
            .invoke(world, plane, 1, 1, sectors);
        Object walls = method("buildWallModelInput", Sector[].class).invoke(world, (Object) sectors);
        terrain = method("applyWallEndpointShadows", terrain.getClass(), walls.getClass()).invoke(null, terrain, walls);
        Object gpu = method("buildWorldGpuChunkMesh", int.class, int.class, int.class, terrain.getClass(),
            walls.getClass(), worldType("RoofModelInput"), boolean.class).invoke(null, plane, 1, 1, terrain, walls, null, false);
        Method export = gpu.getClass().getDeclaredMethod("toRenderer3DWorldChunkMesh");
        export.setAccessible(true);
        return (Renderer3DWorldChunkFrame.ChunkMesh) export.invoke(gpu);
    }
    static void checkMeshCorner(Renderer3DWorldChunkFrame.ChunkMesh mesh, int tileX, int tileZ,
            int cornerX, int cornerZ, int color, int strength) {
        int matched = 0;
        for (int triangle = 0; triangle < mesh.getTriangleCount(); triangle++) {
            if (mesh.getTriangleModelKind(triangle) != Renderer3DModelKind.TERRAIN) continue;
            int x = 0;
            int z = 0;
            int corner = -1;
            for (int i = 0; i < 3; i++) {
                int vertex = mesh.getIndex(triangle * 3 + i);
                int vx = mesh.getVertexCoord(vertex * 3);
                int vz = mesh.getVertexCoord(vertex * 3 + 2);
                x += vx;
                z += vz;
                if (vx == cornerX * 128 && vz == cornerZ * 128) corner = vertex;
            }
            if (corner >= 0 && x / (3 * 128) == tileX && z / (3 * 128) == tileZ) {
                check(mesh.getVertexTerrainBlendColor(corner) == color
                    && mesh.getVertexTerrainBlendStrength(corner) == strength,
                    "Wall-side blend on emitted face " + tileX + "," + tileZ + " at " + cornerX + "," + cornerZ);
                matched++;
            }
        }
        check(matched > 0, "The emitted mesh contains the requested terrain corner");
    }
    static void shallowWater(World world, Class<?> sourceType, Object source, Sector[] sectors) throws Exception {
        for (int id : new int[]{2, 7, 25, 117, 118}) {
            TileDef def = EntityHandler.getTileDef(id - 1);
            boolean shallow = id == 117 || id == 118;
            check(def.isShallowWater() == shallow, "Wading flag for " + id);
            tile(sectors, 47, 30).groundOverlay = (byte)id;
            Object water = face(world, sourceType, source, 0, 47, 30);
            check(flag(water, "collisionFullBlock") == (id == 2 || id == 7), "Collision for " + id);
            check(def.getColour() == (id == 7 || id == 117 ? 25 : 1), "Water material for " + id);
        }
        World viewport = world;
        field(World.class, "crossings").set(viewport, new CastleTownSurfaces());
        field(World.class, "sectors").set(viewport, sectors);
        int x = 47 * 128, z = 30 * 128 + 64;
        tile(sectors, 47, 30).groundOverlay = 119;
        tile(sectors, 48, 30).groundOverlay = (byte)130;
        Object deep = face(world, sourceType, source, 0, 47, 30);
        Object shallow = face(world, sourceType, source, 0, 48, 30);
        check(flag(deep, "collisionFullBlock") && !flag(shallow, "collisionFullBlock"), "Depth changes collision");
        int[] left = (int[])field(deep.getClass(), "water").get(deep);
        int[] right = (int[])field(shallow.getClass(), "water").get(shallow);
        check(left[0] == 0x800000 && left[3] == 0x800000 && right[1] == 0x80ff00 && right[2] == 0x80ff00,
            "Equal edge mix but independent centers at a sector and depth boundary");
        check(viewport.wadingDepth(x + 64, z, 100) == 0 && viewport.wadingDepth(x + 192, z, 100) == 10,
            "Wading follows the selected depth even for unsigned palette IDs");
        tile(sectors, 47, 30).groundOverlay = 118;
        tile(sectors, 48, 30).groundOverlay = 117;
        check(viewport.wadingDepth(x - 1, z, 100) == 0, "Dry bank");
        check(viewport.wadingDepth(x + 16, z, 100) == 5, "Shore transition");
        check(viewport.wadingDepth(x + 127, z, 100) == 10 && viewport.wadingDepth(x + 128, z, 100) == 10,
            "No bob between adjacent water types across a sector boundary");
        check(viewport.wadingDepth(x + 192, z, 200) == 20, "Swamp depth scales with zoom");
        viewport.crossings.add(CastleTownSurfaces.BRIDGE, 47, 30, 0, 24);
        check(viewport.wadingDepth(x + 64, z, 100) == 0, "Bridge deck is dry");
        tile(sectors, 47, 30).groundOverlay = tile(sectors, 48, 30).groundOverlay = 0;

        MudClientGraphics g = new MudClientGraphics(64, 64, 1);
        g.beginSoftwareOwnedRenderer2DFrame();
        Sprite sprite = new Sprite(new int[]{0xd62221}, 1, 1);
        g.drawSpriteClipping(sprite, 5, 5, 20, 20, 0, 0, 0, false, 0, 1, -1, 21);
        check(g.pixelData[19 * 64 + 8] != 0 && g.pixelData[20 * 64 + 8] == 0, "Feet clipped at waterline");
        g.drawSpriteClipping(sprite, 5, 5, 20, 20, 0, 0, 0, false, 0, 1, -1);
        check(g.pixelData[24 * 64 + 8] != 0, "Other sprites retain full height");
    }
    public static void main(String[] args)throws Exception {
        Class<?> unsafeType=Class.forName("sun.misc.Unsafe");Object unsafe=field(unsafeType,"theUnsafe").get(null);
        World world=(World)unsafeType.getMethod("allocateInstance",Class.class).invoke(unsafe,World.class);
        int[] palette=new int[256];palette[0]=GenUtil.colorToResource(248,0,0);palette[1]=GenUtil.colorToResource(0,0,248);
        palette[2] = GenUtil.colorToResource(0,248,0);
        field(World.class,"colorToResource").set(world,palette);
        Sector[] sectors=new Sector[field(World.class,"ACTIVE_SECTION_COUNT").getInt(null)];
        for(int n=0;n<sectors.length;n++)sectors[n]=Sector.blankLoaded();
        Class<?> sourceType=Class.forName("orsc.graphics.three.World$TerrainModelInputSource");
        Constructor<?> ctor=sourceType.getDeclaredConstructor(Sector[].class);ctor.setAccessible(true);Object source=ctor.newInstance((Object)sectors);
        @SuppressWarnings("unchecked") List<TileDef> definitions=(List<TileDef>)field(EntityHandler.class,"tiles").get(null);
        definitions.clear();
        Method loadTiles = EntityHandler.class.getDeclaredMethod("loadTileDefinitions");
        loadTiles.setAccessible(true);
        loadTiles.invoke(null);
        shallowWater(world, sourceType, source, sectors);

        for (int id = 61; id <= 82; id++) {
            TileDef sand = definitions.get(id - 1);
            boolean blocked = id % 2 == 0;
            check(sand.getTileValue() == TileDef.BLENDED_COLOUR
                && sand.getColour() == definitions.get(blocked ? id - 2 : id).getColour(),
                "Sand pair mismatch at overlay " + id);
            tile(sectors, 31, 30).groundOverlay = (byte) id;
            Object sandFace = face(world, sourceType, source, 0, 31, 30);
            check(flag(sandFace, "collisionFullBlock") == blocked && flag(sandFace, "terrainVariationEligible"),
                "Incorrect sand collision or blending at overlay " + id);
        }

        TileDef hardCliff = definitions.get(8);
        TileDef blendedCliff = definitions.get(59);
        check(hardCliff.getColour() == blendedCliff.getColour()
            && hardCliff.getObjectType() == 1 && blendedCliff.getObjectType() == 1
            && hardCliff.getTileValue() == 1 && blendedCliff.getTileValue() == TileDef.BLENDED_COLOUR,
            "Both cliff floors must retain the original grey and block movement");
        tile(sectors, 31, 30).groundOverlay = 60;
        tile(sectors, 32, 30).groundOverlay = 9;
        Object smoothRock = face(world, sourceType, source, 0, 31, 30);
        Object hardRock = face(world, sourceType, source, 0, 32, 30);
        check(flag(smoothRock, "collisionFullBlock") && flag(smoothRock, "terrainVariationEligible")
            && flag(hardRock, "collisionFullBlock") && !flag(hardRock, "terrainVariationEligible"),
            "Only the blended cliff floor should accept terrain blending");
        tile(sectors, 31, 30).groundOverlay = 0;
        tile(sectors, 32, 30).groundOverlay = 0;

        TileDef blendedSwamp = definitions.get(129);
        definitions.clear();definitions.add(new TileDef(5,2,0));
        int iceWhite=GenUtil.colorToResource(248,248,248);
        int iceBlue=GenUtil.colorToResource(72,160,216);
        definitions.add(new TileDef(iceWhite,TileDef.BLENDED_COLOUR,0));
        definitions.add(new TileDef(iceBlue,TileDef.BLENDED_COLOUR,0));
        definitions.add(new TileDef(iceBlue,TileDef.BLENDED_COLOUR,1));
        definitions.add(new TileDef(81,TileDef.FEATHERED_TEXTURE,0,82,0xeef2fc));
        definitions.add(new TileDef(82,2,0,true));
        definitions.add(new TileDef(82,2,1,true));
        definitions.add(new TileDef(81,TileDef.FEATHERED_TEXTURE,1,82,0xeef2fc));
        definitions.add(new TileDef(83,TileDef.FEATHERED_TEXTURE,0,82,0xeef2fc));
        definitions.add(new TileDef(83,TileDef.FEATHERED_TEXTURE,1,82,0xeef2fc));
        Method loadTextures=EntityHandler.class.getDeclaredMethod("loadTextureDefinitions");
        loadTextures.setAccessible(true);
        loadTextures.invoke(null);
        check(EntityHandler.isTriplanarTerrainTexture(81)&&EntityHandler.isTriplanarTerrainTexture(82)
            &&EntityHandler.isTriplanarTerrainTexture(83)&&!EntityHandler.isTriplanarTerrainTexture(15)
            &&!EntityHandler.isTriplanarTerrainTexture(5),"Only the selected snow materials should repeat on slopes");
        @SuppressWarnings("unchecked") List<DoorDef> walls = (List<DoorDef>) field(EntityHandler.class, "doors").get(null);
        walls.clear();
        walls.add(new DoorDef("Wall", "", "WalkTo", "Examine", 1, 0, 192, 2, 2, 0));
        walls.add(new DoorDef("Invisible wall", "", "WalkTo", "Examine", 1, 1, 192, 2, 2, 1));

        // Plane 3 is logical level -1; the other ground-style signed levels use plane 0.
        for(int x:new int[]{24,48}){
            colours(sectors,x,24);
            for(int plane:new int[]{0,3}){
                checkBlend(vertex(world, source, plane, x, 24), 0, 0x7c007c, 255,
                    "Wrong shared-corner average/seam on plane " + plane);
                check(flag(face(world,sourceType,source,plane,x,24),"terrainVariationEligible"),"Shader blend mask disabled on plane "+plane);
            }
            for(int plane:new int[]{1,2}){
                checkBlend(vertex(world, source, plane, x, 24), 0, 0, 0, "Upper void acquired ground blending");
                check(!flag(face(world,sourceType,source,plane,x,24),"terrainVariationEligible"),"Upper void acquired shader mask");
            }
        }
        tile(sectors,24,24).groundOverlay=(byte)255;
        checkBlend(vertex(world, source, 3, 24, 24), 0, 0x7c007c, 255, "Blocked base ground excluded from blend");
        Object blocked=face(world,sourceType,source,3,24,24);
        check(flag(blocked,"terrainVariationEligible")&&flag(blocked,"collisionFullBlock"),"Blend changed blocking-ground semantics");

        int iceX=72,iceZ=48;
        tile(sectors,iceX-1,iceZ-1).groundOverlay=2;
        tile(sectors,iceX-1,iceZ).groundOverlay=2;
        tile(sectors,iceX,iceZ-1).groundOverlay=3;
        tile(sectors,iceX,iceZ).groundOverlay=4;
        for(int plane:new int[]{0,3}){
            checkBlend(vertex(world,source,plane,iceX,iceZ),0,0xa0cce8,255,
                "Ice shades did not share the ground blend across the sector seam");
            Object walkable=face(world,sourceType,source,plane,iceX,iceZ-1);
            Object unwalkable=face(world,sourceType,source,plane,iceX,iceZ);
            for(Object ice:new Object[]{walkable,unwalkable}){
                check(field(ice.getClass(),"colorResource").getInt(ice)==iceBlue
                    &&field(ice.getClass(),"res01").getInt(ice)==iceBlue
                    &&flag(ice,"terrainVariationEligible"),"Native floor rules replaced part of the ice face");
            }
            check(!flag(walkable,"collisionFullBlock")&&flag(unwalkable,"collisionFullBlock"),
                "Ice lost its walkable or blocking variant");
        }
        tile(sectors,iceX-1,iceZ).groundOverlay=0;
        checkBlend(vertex(world,source,0,iceX,iceZ),0,0xa08eaa,255,
            "Ice shades did not blend with ordinary ground");

        int pathX=48,pathZ=64;
        definitions.add(blendedSwamp);
        tile(sectors,pathX,pathZ).groundOverlay=(byte)definitions.size();
        Renderer3DWorldChunkFrame.ChunkMesh isolatedWater=mesh(world,sectors,0);
        boolean hasMix=false, hasSwamp=false;
        for(int i=0;i<isolatedWater.getTriangleCount();i++)
            hasMix |= isolatedWater.getTriangleTerrainVariationMask(i)==Renderer3DWorldChunkFrame.TERRAIN_WATER_MIX;
        for(int i=0;i<isolatedWater.getReferencedTextureCount();i++)
            hasSwamp |= isolatedWater.getReferencedTextureId(i)==EntityHandler.SWAMP_TEXTURE;
        check(hasMix && hasSwamp, "Isolated blended water requests the second texture");
        tile(sectors,pathX,pathZ).groundOverlay=5;
        tile(sectors,pathX,pathZ+1).groundOverlay=5;
        tile(sectors,pathX,pathZ-1).groundOverlay=1;
        tile(sectors,pathX-1,pathZ).groundOverlay=2;
        tile(sectors,pathX+1,pathZ).groundOverlay=3;
        checkTextureEdges(face(world,sourceType,source,0,pathX,pathZ),3);
        checkTextureEdges(face(world,sourceType,source,1,pathX,pathZ),0);
        tile(sectors,pathX,pathZ).horizontalWall=1;
        checkTextureEdges(face(world,sourceType,source,0,pathX,pathZ),2);
        tile(sectors,pathX,pathZ).horizontalWall=0;
        tile(sectors,pathX,pathZ).diagonalWalls=1;
        checkTextureEdges(face(world,sourceType,source,0,pathX,pathZ),0);
        tile(sectors,pathX,pathZ).diagonalWalls=0;

        // The same planar UV frame must span both triangles of a sloped path.
        tile(sectors,pathX+1,pathZ+1).groundElevation=5;
        Renderer3DWorldChunkFrame.ChunkMesh pathMesh=mesh(world,sectors,0);
        int pathTriangles=0;
        for(int triangle=0;triangle<pathMesh.getTriangleCount();triangle++){
            if(pathMesh.getTriangleFallbackColor(triangle)!=81)continue;
            int mask=pathMesh.getTriangleTerrainVariationMask(triangle);
            if(mask!=(2|(3<<2)|Renderer3DWorldChunkFrame.TRIPLANAR_TERRAIN_FLAG))continue;
            pathTriangles++;
            for(int i=0;i<3;i++){
                int v=pathMesh.getIndex(triangle*3+i);
                check(pathMesh.getVertexTextureU(v)==pathMesh.getVertexCoord(v*3)/128.0f-pathX
                    &&pathMesh.getVertexTextureV(v)==pathMesh.getVertexCoord(v*3+2)/128.0f-pathZ,
                    "Rocky snow sloped triangles did not share tile UVs");
            }
        }
        check(pathTriangles==2,"The mesh lost the rocky snow edges or a path triangle");

        tile(sectors,pathX-1,pathZ).groundOverlay=6;
        tile(sectors,pathX+1,pathZ).groundOverlay=7;
        Object snowPath=face(world,sourceType,source,0,pathX,pathZ);
        checkTextureEdges(snowPath,3);
        Object transition=field(snowPath.getClass(),"feather").get(snowPath);
        check(field(transition.getClass(),"fallbackColor").getInt(transition)==0xeef2fc,
            "Snow texture boundaries did not supply the declared snow tint");
        check(field(transition.getClass(),"packedMasks").getInt(transition)==0x30,"Both snow edges must sample the texture");
        Renderer3DWorldChunkFrame.ChunkMesh snowMesh=mesh(world,sectors,0);
        int texturedVertices=0;
        for(int triangle=0;triangle<snowMesh.getTriangleCount();triangle++){
            if(snowMesh.getTriangleFallbackColor(triangle)!=81)continue;
            if(snowMesh.getTriangleTerrainVariationMask(triangle)!=(2|(3<<2)|Renderer3DWorldChunkFrame.TRIPLANAR_TERRAIN_FLAG))continue;
            for(int i=0;i<3;i++){
                int vertex=snowMesh.getIndex(triangle*3+i);
                check(snowMesh.getVertexTerrainBlendStrength(vertex)==0x30,"Snow selectors lost in terrain mesh");
                texturedVertices++;
            }
        }
        check(texturedVertices==6,"Expected both triangles on the snow path");
        tile(sectors,pathX,pathZ).horizontalWall=1;
        Object walled=face(world,sourceType,source,0,pathX,pathZ);
        checkTextureEdges(walled,2);
        check(field(transition.getClass(),"packedMasks").getInt(field(walled.getClass(),"feather").get(walled))==0x20,
            "Snow texture crossed a wall");
        tile(sectors,pathX,pathZ).horizontalWall=0;

        for(int overlay=9;overlay<=10;overlay++){
            tile(sectors,pathX,pathZ).groundOverlay=(byte)overlay;
            Object powder=face(world,sourceType,source,0,pathX,pathZ);
            Method mask=powder.getClass().getDeclaredMethod("variationMask");mask.setAccessible(true);
            Object feather=field(powder.getClass(),"feather").get(powder);
            check(field(powder.getClass(),"colorResource").getInt(powder)==83
                &&(int)mask.invoke(powder)==(2|(3<<2))
                &&field(feather.getClass(),"packedMasks").getInt(feather)==0x30
                &&field(feather.getClass(),"fallbackColor").getInt(feather)==0xeef2fc
                &&flag(powder,"collisionFullBlock")== (overlay==10),
                "Powdery Rocky Snow should fade into Snow and keep its walking rules");
        }

        // A patch of an identical path material can share a diagonal fade
        // across walkable and blocked versions without cutting across a wall.
        int bendX=54, bendZ=70;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)tile(sectors,bendX+dx,bendZ+dz).groundOverlay=8;
        tile(sectors,bendX-1,bendZ-1).groundOverlay=6;
        tile(sectors,bendX-1,bendZ).groundOverlay=5;
        Object bend=face(world,sourceType,source,0,bendX,bendZ);
        Method blendMask=bend.getClass().getDeclaredMethod("variationMask");blendMask.setAccessible(true);
        check((int)blendMask.invoke(bend)==(2|Renderer3DWorldChunkFrame.TERRAIN_FEATHER_CORNERS_FLAG)
            &&flag(bend,"collisionFullBlock"),"Blocked Rocky Snow lost its corner fade or collision");
        Object snowBend=field(bend.getClass(),"feather").get(bend);
        check(field(snowBend.getClass(),"corners").getInt(snowBend)==1,"Wrong diagonal fade at path bend");
        tile(sectors,bendX,bendZ-1).horizontalWall=1;
        bend=face(world,sourceType,source,0,bendX,bendZ);
        check((int)blendMask.invoke(bend)==2,"Inside-corner fade crossed a wall");

        // All four corners share the existing byte with the texture selectors.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            Tile t=tile(sectors,bendX+dx,bendZ+dz);
            t.horizontalWall=t.verticalWall=0;
            t.groundOverlay=(byte)(dx*dz!=0 ? 6 : 8);
        }
        Object curve=face(world,sourceType,source,0,bendX,bendZ);
        check(field(snowBend.getClass(),"packedMasks").getInt(field(curve.getClass(),"feather").get(curve))==255,
            "Four rounded snow neighbors did not fit in the compact vertex byte");
        tile(sectors,bendX+1,bendZ).groundOverlay=2;
        Object mixed=face(world,sourceType,source,0,bendX,bendZ);
        check(field(snowBend.getClass(),"packedMasks").getInt(field(mixed.getClass(),"feather").get(mixed))==0x99,
            "Color edge changed the two opposite snow corners");

        // Opting the original Snow material in should preserve both of its
        // classic collision flags while fading into ordinary ground.
        for(int overlay=6;overlay<=7;overlay++){
            tile(sectors,bendX,bendZ).groundOverlay=(byte)overlay;
            tile(sectors,bendX+1,bendZ).groundOverlay=2;
            Object snow=face(world,sourceType,source,0,bendX,bendZ);
            check((int)blendMask.invoke(snow)==(2|(2<<2))&&flag(snow,"collisionObject")
                &&flag(snow,"collisionFullBlock")== (overlay==7),"Snow lost its colors or native collision");
        }

        tile(sectors,24,24).groundOverlay=1;
        check(!flag(face(world,sourceType,source,3,24,24),"terrainVariationEligible"),"Texture received ground blending");
        checkBlend(vertex(world, source, 3, 24, 24), 0, 0xa50052, 255,
            "Hidden base colour under a texture affected adjacent ground");
        for(int dx=-1;dx<=0;dx++)for(int dz=-1;dz<=0;dz++)tile(sectors,24+dx,24+dz).groundOverlay=1;
        checkBlend(vertex(world, source, 3, 24, 24), 0, 0, 0, "Textures contributed to ground blend");
        for(int dx=-1;dx<=0;dx++)for(int dz=-1;dz<=0;dz++){
            Tile tile=tile(sectors,24+dx,24+dz);tile.groundOverlay=0;tile.groundTexture=0;
        }
        checkBlend(vertex(world, source, 3, 24, 24), 0, 0xf80000, 0, "Uniform ground gained an unnecessary gradient");

        colours(sectors, 48, 24);
        tile(sectors, 48, 23).groundTexture = 2;
        tile(sectors, 48, 23).horizontalWall = 1;
        tile(sectors, 48, 24).horizontalWall = 1;
        for (int plane : new int[] {0, 3}) {
            Object divided = vertex(world, source, plane, 48, 24);
            checkBlend(divided, 0, 0xf80000, 0, "Wall bled into the west across a sector seam");
            checkBlend(divided, 2, 0x007c7c, 255, "Wall stopped same-side blending");
        }
        // Both quad and triangular faces must carry their own corner colors.
        tile(sectors, 49, 25).groundElevation = 1;
        Renderer3DWorldChunkFrame.ChunkMesh dividedMesh = mesh(world, sectors, 0);
        checkMeshCorner(dividedMesh, 47, 24, 48, 24, 0xf80000, 0);
        checkMeshCorner(dividedMesh, 48, 24, 48, 24, 0x007c7c, 255);

        tile(sectors, 48, 23).horizontalWall = 0;
        Object wallEnd = vertex(world, source, 0, 48, 24);
        checkBlend(wallEnd, 3, 0xf80000, 0, "Colors crossed the end of a wall");
        checkBlend(wallEnd, 2, 0x007c7c, 255, "Same-side blend disappeared at a wall endpoint");

        tile(sectors, 48, 24).verticalWall = 1;
        Object roomCorner = vertex(world, source, 0, 48, 24);
        checkBlend(roomCorner, 2, 0x0000f8, 0, "Opposite side bled into the enclosed corner");
        checkBlend(roomCorner, 3, 0xa55200, 255, "Exterior did not blend around the outside corner");

        tile(sectors, 48, 24).verticalWall = 0;
        tile(sectors, 48, 24).horizontalWall = 2;
        checkBlend(vertex(world, source, 0, 48, 24), 0, 0x7c3e3e, 255, "Invisible wall cut a visible seam");
        tile(sectors, 48, 24).horizontalWall = 0;
        tile(sectors, 48, 24).diagonalWalls = 12001;
        checkBlend(vertex(world, source, 0, 48, 24), 0, 0, 0, "Diagonal wall sampled across its endpoint");
        tile(sectors, 48, 24).diagonalWalls = 0;
        tile(sectors, 47, 24).diagonalWalls = 1;
        checkBlend(vertex(world, source, 0, 48, 24), 2, 0, 0, "Opposite diagonal sampled across its endpoint");
        System.out.println("PASS terrain blends, including wall sides, wall ends, corners, diagonal walls and invisible boundaries");
    }
}
