package orsc.graphics.three;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.DoorDef;
import com.openrsc.client.entityhandling.defs.TileDef;
import com.openrsc.client.model.Sector;
import com.openrsc.client.model.Tile;
import com.openrsc.data.DataConversions;
import orsc.Config;
import orsc.NativeLayeredTerrainSnapshot;
import orsc.RenderTelemetry;
import orsc.WorldBuilderClientProfile;
import orsc.WorldBuilderTerrainBootstrap;
import orsc.WorldBuilderTerrainOverlay;
import orsc.WorldEditorBuildSettings;
import orsc.graphics.two.GraphicsController;
import orsc.util.FastMath;
import orsc.util.GenUtil;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;


public final class World {
	private static final boolean PRESENTATION_HALO_MATCH_REUSE = !"false".equalsIgnoreCase(
		System.getProperty("spoiledmilk.presentationHaloMatchReuse", "true"));
	private static final boolean PACE_BROWSER_TERRAIN_PREDICTION = orsc.BrowserWorldStreaming.allowsSurfaceFeatures()
		&& Boolean.getBoolean("spoiledmilk.browserPaceTerrainPrediction");
	private static final boolean PREPARE_BROWSER_LOCAL_TERRAIN = orsc.BrowserWorldStreaming.allowsSurfaceFeatures()
		&& (Boolean.getBoolean("spoiledmilk.browserPrepareLocalTerrain")
			|| Boolean.getBoolean("spoiledmilk.rollingSurfaceWindow"));
	private static final boolean PERSISTENT_SURFACE_COLLISION = orsc.BrowserWorldStreaming.allowsSurfaceFeatures()
		&& Boolean.getBoolean("spoiledmilk.persistentSurfaceCollision");
	private static final boolean FIXED_SURFACE_DRAW = orsc.BrowserWorldStreaming.allowsSurfaceFeatures()
		&& Boolean.getBoolean("spoiledmilk.fixedSurfaceDraw");
	private static final boolean REUSE_TRAVEL_TERRAIN = orsc.BrowserWorldStreaming.enabled()
		|| Boolean.getBoolean("spoiledmilk.desktopWorldStreaming");
	private volatile SurfaceTerrainDrawField fixedSurfaceDraw;
	private volatile SurfaceHaloMeshes retainedVisualSurfaceHalo;
	private volatile List<SurfaceHaloMeshes> retainedCompleteSurfaceHalos = Collections.emptyList();
	private volatile SurfaceDrawPreparation preparedSurfaceDraw;
	private SurfaceDrawPreparation activeSurfaceDrawPreparation;
	private static final boolean LIVE_SURFACE_DRAW_PREPARATION = FIXED_SURFACE_DRAW
		&& Boolean.getBoolean("spoiledmilk.liveSurfaceHandoff");
	private final SurfaceCollisionCells surfaceCollision = PERSISTENT_SURFACE_COLLISION ? new SurfaceCollisionCells() : null;
	private final AtomicReference<IncomingSurfaceCollision> incomingSurfaceCollision =
		PERSISTENT_SURFACE_COLLISION ? new AtomicReference<>() : null;
	private int earlySurfaceCollisionCells;
	private static final int RENDERER_3D_WALL_SHADOW_MAX_FOOTPRINT = 512;

	public static final int SECTION_SIZE = 48;
	public static final int ACTIVE_SECTION_GRID = 3;
	public static final int LOCAL_TILE_COUNT = SECTION_SIZE * ACTIVE_SECTION_GRID;
	public static final int LOCAL_TILE_MAX = LOCAL_TILE_COUNT - 1;
	public static final int LOCAL_FACE_TILE_COUNT = LOCAL_TILE_COUNT - 1;
	public static final int PRESENTATION_ELEVATION_UNAVAILABLE =
		Integer.MIN_VALUE;
	public static final int LEGACY_MINIMAP_TILE_COUNT = SECTION_SIZE * 2;
	public static final int LEGACY_MINIMAP_FACE_TILE_COUNT = LEGACY_MINIMAP_TILE_COUNT - 1;
	public static final int NATIVE_MINIMAP_FACE_TILE_COUNT = LOCAL_FACE_TILE_COUNT;
	private static final int ACTIVE_SECTION_ORIGIN_OFFSET = ACTIVE_SECTION_GRID / 2;
	private static final int ACTIVE_SECTION_COUNT = ACTIVE_SECTION_GRID * ACTIVE_SECTION_GRID;
	private static final int MODEL_GRID_TILE_SIZE = 12;
	private static final int MODEL_GRID_AXIS = LOCAL_TILE_COUNT / MODEL_GRID_TILE_SIZE;
	private static final int MODEL_GRID_COUNT = MODEL_GRID_AXIS * MODEL_GRID_AXIS;
	private static final int MODEL_GRID_WORLD_SIZE = MODEL_GRID_TILE_SIZE * 128;
	private static final int MODEL_BUFFER_CAPACITY = LOCAL_TILE_COUNT * LOCAL_TILE_COUNT * 4;
	private static final int MODEL_SPLIT_VERTEX_LIMIT = 512;
	private static final int ALL_TERRAIN_BLEND_QUADRANTS = 0b1111;
	private static final int MINIMAP_PIXEL_SIZE = LEGACY_MINIMAP_FACE_TILE_COUNT * 3;
	private static final int NATIVE_MINIMAP_PIXEL_SIZE = NATIVE_MINIMAP_FACE_TILE_COUNT * 3;
	private static final int LEGACY_MINIMAP_LOCAL_CENTER_PIXEL = 6040;
	private static final int NATIVE_MINIMAP_LOCAL_CENTER_PIXEL =
		LEGACY_MINIMAP_LOCAL_CENTER_PIXEL
			+ (NATIVE_MINIMAP_FACE_TILE_COUNT - LEGACY_MINIMAP_FACE_TILE_COUNT) * 64;
	private static final int SECTOR_CACHE_LIMIT = 256;
	private static final int CPU_SECTION_WINDOW_CACHE_LIMIT = 24;
	private static final int TERRAIN_MODEL_INPUT_CACHE_LIMIT = 24;
	private static final int WALL_MODEL_INPUT_CACHE_LIMIT = 24;
	private static final int ROOF_MODEL_INPUT_CACHE_LIMIT = 24;
	private static final int WORLD_MODEL_PRODUCT_CACHE_LIMIT = 48;
	private static final int PREPARED_RENDERER_CHUNK_CACHE_LIMIT = 4;
	private static final int LAVA_GLOW_OVERLAY_ID = 11;
	private static final int LAVA_GLOW_COLOR = 0xff5a18;
	private static final int LAVA_GLOW_RADIUS = 384;
	private static final int LAVA_GLOW_INTENSITY = 96;
	private static final int LAVA_GLOW_NON_OVERWORLD_INTENSITY = 72;
	private static final int ROOF_ELEVATION_MARKER = 1_000_000_000;
	private static final AtomicLong LEGACY_LANDSCAPE_READ_ATTEMPTS =
		new AtomicLong();
	private static final int SYNTHETIC_DEEP_MIN_X = 440;
	private static final int SYNTHETIC_DEEP_MAX_X = 460;
	private static final int SYNTHETIC_DEEP_MIN_Z = 590;
	private static final int SYNTHETIC_DEEP_MAX_Z = 610;
	private static final int SECTOR_PRELOAD_LOW_OFFSET = -ACTIVE_SECTION_ORIGIN_OFFSET - 1;
	private static final int SECTOR_PRELOAD_HIGH_OFFSET = ACTIVE_SECTION_GRID - ACTIVE_SECTION_ORIGIN_OFFSET;
	private final int[] colorToResource = new int[256];
	private final int[][] tileElevationCache = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
	private final int[][] pathFindSource = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
	private final int[][] tileDirection = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
	private final Object sectorCacheLock = new Object();
	private final Object cpuSectionWindowCacheLock = new Object();
	private final Object terrainModelInputCacheLock = new Object();
	private final Object wallModelInputCacheLock = new Object();
	private final Object roofModelInputCacheLock = new Object();
	private final Object worldModelProductCacheLock = new Object();
	private final Object preparedRendererChunkCacheLock = new Object();
	private final Object tileArchiveLock = new Object();
	private final Object worldEditorTerrainPatchLock = new Object();
	private final Map<String, Map<Integer, TerrainPatch>> worldEditorTerrainPatches =
		new HashMap<String, Map<Integer, TerrainPatch>>();
	private final AtomicLong worldEditorTerrainRevision = new AtomicLong();
	private volatile boolean worldEditorTerrainWasEdited;
	private volatile boolean syntheticDeepFixtureTerrain;
	private volatile int syntheticDeepFixtureOffsetX;
	private volatile int syntheticDeepFixtureOffsetZ;
	private volatile NativeLayeredTerrainSnapshot nativeLayeredTerrainSnapshot;
	private volatile int nativeLayeredTerrainAppliedTiles;
	private volatile int nativeLayeredTerrainNonVoidTiles;
	private volatile int nativeLayeredTerrainAppliedSectionX;
	private volatile int nativeLayeredTerrainAppliedSectionY;
	private volatile String nativeLayeredTerrainActivationSummary = "";
	private volatile boolean nativeTerrainAuthorityOnlyActive;
	private PreparedLocalTerrain pendingLocalTerrain;
	private PreparedLocalTerrain installedDetachedTerrain;
	private int detachedSurfaceGameplayInstalls;
	private volatile int acceptedSurfaceTerrainWordReplies;
	private volatile int acceptedSurfaceGameplayWordReplies;
	private volatile int acceptedSurfaceCompatibilityReplies;
	private volatile int localSurfaceCompatibilityBuilds;

	public int getDetachedSurfaceGameplayInstalls() { return detachedSurfaceGameplayInstalls; }
	public int getAcceptedSurfaceTerrainWordReplies() { return acceptedSurfaceTerrainWordReplies; }
	public int getAcceptedSurfaceGameplayWordReplies() { return acceptedSurfaceGameplayWordReplies; }
	public int getAcceptedSurfaceCompatibilityReplies() { return acceptedSurfaceCompatibilityReplies; }
	public int getLocalSurfaceCompatibilityBuilds() { return localSurfaceCompatibilityBuilds; }
	private final Map<String, Sector> sectorTemplateCache = Collections.synchronizedMap(
		new LinkedHashMap<String, Sector>(SECTOR_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, Sector> eldest) {
				return size() > SECTOR_CACHE_LIMIT;
			}
		}
	);
	private final Set<String> sectorPreloadsInFlight = Collections.synchronizedSet(new HashSet<String>());
	private final Map<String, CpuSectionWindow> cpuSectionWindowCache =
		new LinkedHashMap<String, CpuSectionWindow>(CPU_SECTION_WINDOW_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, CpuSectionWindow> eldest) {
				return size() > CPU_SECTION_WINDOW_CACHE_LIMIT;
			}
		};
	private final Map<String, TerrainModelInput> terrainModelInputCache =
		new LinkedHashMap<String, TerrainModelInput>(TERRAIN_MODEL_INPUT_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, TerrainModelInput> eldest) {
				return size() > TERRAIN_MODEL_INPUT_CACHE_LIMIT;
			}
		};
	private final Map<String, WallModelInput> wallModelInputCache =
		new LinkedHashMap<String, WallModelInput>(WALL_MODEL_INPUT_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, WallModelInput> eldest) {
				return size() > WALL_MODEL_INPUT_CACHE_LIMIT;
			}
		};
	private final Map<String, RoofModelInput> roofModelInputCache =
		new LinkedHashMap<String, RoofModelInput>(ROOF_MODEL_INPUT_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, RoofModelInput> eldest) {
				return size() > ROOF_MODEL_INPUT_CACHE_LIMIT;
			}
		};
	private final Map<String, WorldModelProduct> worldModelProductCache =
		new LinkedHashMap<String, WorldModelProduct>(WORLD_MODEL_PRODUCT_CACHE_LIMIT, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, WorldModelProduct> eldest) {
				return size() > WORLD_MODEL_PRODUCT_CACHE_LIMIT;
			}
		};
	/*
	 * Converting a product into its renderer form clones the large mesh arrays
	 * and derives normals. Native prediction performs that work before the
	 * boundary is crossed, while this deliberately small cache keeps only the
	 * current and immediately useful neighboring results resident.
	 */
	private final Map<PreparedRendererChunkKey, Renderer3DWorldChunkFrame.ChunkMesh>
		preparedRendererChunkCache =
			new LinkedHashMap<PreparedRendererChunkKey, Renderer3DWorldChunkFrame.ChunkMesh>(
				PREPARED_RENDERER_CHUNK_CACHE_LIMIT, 0.75F, true) {
				@Override
				protected boolean removeEldestEntry(
					Map.Entry<PreparedRendererChunkKey,
						Renderer3DWorldChunkFrame.ChunkMesh> eldest) {
					return size() > PREPARED_RENDERER_CHUNK_CACHE_LIMIT;
				}
			};
	private final Set<String> cpuSectionWindowBuildsInFlight = new HashSet<String>();
	private final Set<String> terrainModelInputBuildsInFlight = new HashSet<String>();
	private final Set<String> wallModelInputBuildsInFlight = new HashSet<String>();
	private final Set<String> roofModelInputBuildsInFlight = new HashSet<String>();
	private final Set<String> worldModelProductBuildsInFlight = new HashSet<String>();
	private final ExecutorService sectorPreloadExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
		@Override
		public Thread newThread(Runnable runnable) {
			Thread thread = new Thread(runnable, "world-sector-preload");
			thread.setDaemon(true);
			return thread;
		}
	});
	private final boolean showInvisibleWalls = false;
	public int baseMediaSprite = 750;
	public final CastleTownSurfaces crossings = new CastleTownSurfaces();

	boolean isBridgeWater(int x, int z) {
		int raw = getTileDecorationID(x, z, 0);
		return raw == 2 || raw == 119 || raw == 250;
	}

	public int[][] collisionFlags = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
	public int[] faceTileX = new int[MODEL_BUFFER_CAPACITY];
	public int[] faceTileZ = new int[MODEL_BUFFER_CAPACITY];
	public byte[] landscapePack;
	public byte[] mapPack;
	public byte[] memberLandscapePack;
	public boolean playerAlive = false;
	public RSModel[][] modelWallGrid = new RSModel[4][MODEL_GRID_COUNT];
	public RSModel[][] modelRoofGrid = new RSModel[4][MODEL_GRID_COUNT];
	// private final byte[][] elevation = new byte[4][2304];
	// private final byte[][] terrainColour = new byte[4][2304];
	// private final byte[][] tileDecoration = new byte[4][2304];
	//
	//
	// private final int[][] wallsDiagonal = new int[4][2304];
	// private final byte[][] wallsEastWest = new byte[4][2304];
	// private final byte[][] wallsNorthSouth = new byte[4][2304];
	// private final byte[][] wallsRoof = new byte[4][2304];
	private GraphicsController minimapGraphics;
	private final boolean minimapEnabled;
	private Scene scene;
	private RSModel modelAccumulate;
	private RSModel[] modelLandscapeGrid = new RSModel[MODEL_GRID_COUNT];
	private Sector[] worldMapSector = new Sector[ACTIVE_SECTION_COUNT];
	private int mapPointX = 0;
	private int mapPointZ = 0;
	private ZipFile tileArchive;
	private Sector[] sectors;
	private final WorldStreamManager worldStreamManager = new WorldStreamManager();
	private volatile Renderer3DWorldChunkFrame renderer3DWorldChunkFrame =
		Renderer3DWorldChunkFrame.EMPTY;
	private volatile Renderer3DWorldChunkFrame
		predictiveRenderer3DWorldChunkFrame;
	private volatile String predictiveRenderer3DWorldScopeIdentity;
	private volatile Renderer3DWorldChunkFrame
		symmetricRenderer3DWorldChunkFrame;
	private volatile Renderer3DWorldChunkFrame
		symmetricOuterRenderer3DWorldChunkFrame;
	private volatile Renderer3DWorldChunkFrame
		symmetricRetainableRenderer3DWorldChunkFrame;
	private volatile String symmetricRenderer3DWorldScopeIdentity;
	private volatile int symmetricRenderer3DWorldCenterSectionX =
		Integer.MIN_VALUE;
	private volatile int symmetricRenderer3DWorldCenterSectionY =
		Integer.MIN_VALUE;
	private volatile NativeLayeredTerrainSnapshot
		symmetricNativeLayeredTerrainVisualSnapshot;
	private volatile String nativeLayeredTerrainHaloDebugSummary =
		"halo inactive";
	public String mapHash;
	// One immutable identity relation only; loaded sector heights remain live.
	// A stale reader can only miss or match this exact pair; final fields keep
	// each locally read receipt coherent without locking the sampling path.
	private PresentationHaloMatch presentationHaloMatch;
	private static final class PresentationHaloMatch {
		final NativeLayeredTerrainSnapshot active, visual;
		final boolean matches;
		PresentationHaloMatch(NativeLayeredTerrainSnapshot active,
			NativeLayeredTerrainSnapshot visual, boolean matches) {
			this.active = active;
			this.visual = visual;
			this.matches = matches;
		}
	}


    /** Frozen real native-authority publication. Partial cooks use the identical path. */
    public static final class PreparedActivation {
        public final int sectionX,sectionY;private final WholeRamData.Pool pool;private final int[] d;
        private PreparedActivation(WholeRamData.Pool pool,int[] d){if(d.length!=746||d[0]!=1)throw new IllegalStateException("Prepared activation schema");this.pool=pool;this.d=d;sectionX=d[1];sectionY=d[2];}
        public static PreparedActivation restore(WholeRamData.Pool pool,int id){return new PreparedActivation(pool,pool.ints(id));}
        public int descriptor(){return pool.intern(d);}
        private static int page(WholeRamData.Pool pool,int[][] source,int px,int pz){int[] a=new int[144];int i=0;for(int x=0;x<12;x++)for(int z=0;z<12;z++)a[i++]=source[px*12+x][pz*12+z];return pool.intern(a);}
        private static void copyPage(int[] source,int[][] target,int px,int pz){if(source.length!=144)throw new IllegalStateException("Prepared tile page");int i=0;for(int x=0;x<12;x++)System.arraycopy(source,(i=x*12),target[px*12+x],pz*12,12);}
        public static PreparedActivation capture(World w,int sx,int sy,WholeRamData.Pool pool){
            if(!w.nativeTerrainAuthorityOnlyActive||w.nativeLayeredTerrainSnapshot==null||w.nativeLayeredTerrainSnapshot.getLevel()!=0||!"global".equals(w.nativeLayeredTerrainSnapshot.getWorldSpace()))throw new IllegalStateException("Prepared capture requires real global L0 native authority");
            int[] d=new int[746];int at=0;d[at++]=1;d[at++]=sx;d[at++]=sy;d[at++]=Config.C_HIDE_ROOFS?1:0;d[at++]=w.nativeLayeredTerrainAppliedTiles;d[at++]=w.nativeLayeredTerrainNonVoidTiles;
            for(Sector sector:w.sectors){int[] values=new int[48*48*4];for(int i=0;i<2304;i++){Tile t=sector.getTile(i);values[i*4]=t.groundElevation;values[i*4+1]=t.diagonalWalls;values[i*4+2]=(t.groundTexture&255)|((t.groundOverlay&255)<<8)|((t.roofTexture&255)<<16)|((t.horizontalWall&255)<<24);values[i*4+3]=(t.verticalWall&255)|(t.editorPaintedOverlay?256:0);}d[at++]=pool.intern(values);}
            for(Sector sector:w.sectors)d[at++]=sector.isLoaded()?1:0;
            for(int x=0;x<12;x++)for(int z=0;z<12;z++)d[at++]=page(pool,w.collisionFlags,x,z);
            for(int x=0;x<12;x++)for(int z=0;z<12;z++)d[at++]=page(pool,w.tileElevationCache,x,z);
            com.openrsc.client.model.Sprite sprite=w.minimapGraphics.minimapSprite;int[] pixels=sprite.getPixels();if(sprite.getWidth()!=429||sprite.getHeight()!=429||pixels.length!=429*429)throw new IllegalStateException("Prepared minimap dimensions");
            for(int x=0;x<12;x++)for(int z=0;z<12;z++){int width=Math.min(36,429-x*36),height=Math.min(36,429-z*36);int[] page=new int[width*height];for(int y=0;y<height;y++)for(int xx=0;xx<width;xx++)page[y*width+xx]=pixels[(x*36+xx)*429+z*36+y];d[at++]=pool.intern(page);}
            for(RSModel model:w.modelWallGrid[0])d[at++]=RSModel.capturePreparedState(model,pool);
            for(RSModel model:w.modelRoofGrid[0])d[at++]=RSModel.capturePreparedState(model,pool);
            WorldModelProduct product=w.loadWorldModelProduct(0,sx,sy,true,!Config.C_HIDE_ROOFS,false);d[at++]=pool.intern(product.roofInput.roofCoverageBits);d[at++]=product.roofInput.roofCoveredTileCount;
            if(at!=d.length)throw new AssertionError(at);return new PreparedActivation(pool,pool.ints(pool.intern(d)));
        }
        public void validate(java.util.Set<Integer> models){
            if(d[3]<0||d[3]>1||d[4]<0||d[4]>20736||d[5]<0||d[5]>20736)throw new IllegalStateException("Prepared activation counters/options");
            for(int i=0;i<9;i++){if(pool.ints(d[6+i]).length!=9216||d[15+i]<0||d[15+i]>1)throw new IllegalStateException("Prepared sector/loaded flag");}
            int at=24;for(int i=0;i<288;i++)if(pool.ints(d[at++]).length!=144)throw new IllegalStateException("Prepared tile page dimensions");
            for(int x=0;x<12;x++)for(int z=0;z<12;z++)if(pool.ints(d[at++]).length!=Math.min(36,429-x*36)*Math.min(36,429-z*36))throw new IllegalStateException("Prepared minimap page dimensions");
            for(int i=0;i<288;i++){int id=d[at++];if(id>=0&&models.add(id))RSModel.instantiatePreparedState(id,pool);else if(id< -1)throw new IllegalStateException("Prepared model reference");}
            if(!RoofTileCoverage.validStorage(((long[])pool.get(d[at++])).length, 143*143)||d[at]<0||d[at]>143*143)throw new IllegalStateException("Prepared roof metadata");
        }
        public long activate(World w){WholeRamBasis basis=w.getWholeRamBasis();return activate(w,basis.carrierX(sectionX),basis.carrierZ(sectionY));}
        private long activate(World w,int carrierX,int carrierY){
            if((Config.C_HIDE_ROOFS?1:0)!=d[3])throw new IllegalStateException("Whole-RAM CPU roof option changed; recook prepared products");
            // Materialize all mutable model workspaces BEFORE changing active publication.
            RSModel[] walls=new RSModel[144],roofs=new RSModel[144];int modelStart=6+18+432;long[] modelBytes=new long[1];
            for(int i=0;i<144;i++){walls[i]=RSModel.instantiatePreparedState(d[modelStart+i],pool,modelBytes);roofs[i]=RSModel.instantiatePreparedState(d[modelStart+144+i],pool,modelBytes);}
            w.resetModels();int at=6;int[] loaded=new int[9];System.arraycopy(d,15,loaded,0,9);
            for(int n=0;n<9;n++){int[] data=pool.ints(d[at++]);if(data.length!=2304*4)throw new IllegalStateException("Prepared sector dimensions");Sector sector=w.sectors[n];boolean isLoaded=loaded[n]!=0;if(sector==null||sector.isLoaded()!=isLoaded)sector=isLoaded?Sector.blankLoaded():new Sector();for(int i=0;i<2304;i++){Tile t=sector.getTile(i);t.groundElevation=data[i*4];t.diagonalWalls=data[i*4+1];int a=data[i*4+2],b=data[i*4+3];t.groundTexture=(byte)a;t.groundOverlay=(byte)(a>>>8);t.roofTexture=(byte)(a>>>16);t.horizontalWall=(byte)(a>>>24);t.verticalWall=(byte)b;t.editorPaintedOverlay=(b&256)!=0;}w.sectors[n]=sector;}at+=9;
            for(int x=0;x<12;x++)for(int z=0;z<12;z++)copyPage(pool.ints(d[at++]),w.collisionFlags,x,z);
            for(int x=0;x<12;x++)for(int z=0;z<12;z++)copyPage(pool.ints(d[at++]),w.tileElevationCache,x,z);
            if (w.minimapEnabled) {
                int[] pixels = new int[NATIVE_MINIMAP_PIXEL_SIZE * NATIVE_MINIMAP_PIXEL_SIZE];
                for (int x = 0; x < 12; x++) {
                    for (int z = 0; z < 12; z++) {
                        int width = Math.min(36, NATIVE_MINIMAP_PIXEL_SIZE - x * 36);
                        int height = Math.min(36, NATIVE_MINIMAP_PIXEL_SIZE - z * 36);
                        int[] page = pool.ints(d[at++]);
                        if (page.length != width * height) throw new IllegalStateException("Prepared minimap page");
                        for (int y = 0; y < height; y++) {
                            System.arraycopy(page, y * width, pixels,
                                (z * 36 + y) * NATIVE_MINIMAP_PIXEL_SIZE + x * 36, width);
                        }
                    }
                }
                w.minimapGraphics.blackScreen(true);
                w.minimapGraphics.publishMinimapRaster(pixels, NATIVE_MINIMAP_PIXEL_SIZE, NATIVE_MINIMAP_PIXEL_SIZE);
            }
            w.modelWallGrid[0]=walls;w.modelRoofGrid[0]=roofs;for(RSModel model:walls)if(model!=null)w.scene.addModel(model);for(RSModel model:roofs)if(model!=null)w.scene.addModel(model);
            w.nativeTerrainAuthorityOnlyActive=true;w.nativeLayeredTerrainAppliedSectionX=carrierX;w.nativeLayeredTerrainAppliedSectionY=carrierY;w.nativeLayeredTerrainAppliedTiles=d[4];w.nativeLayeredTerrainNonVoidTiles=d[5];
            long minimapBytes = w.minimapEnabled ? (long) NATIVE_MINIMAP_PIXEL_SIZE * NATIVE_MINIMAP_PIXEL_SIZE * Integer.BYTES : 0L;
            return modelBytes[0]+9L*2304*16+144L*144*8+minimapBytes;
        }
        public long[] roofBits(){return (long[])pool.get(d[d.length-2]);}
        public int roofCount(){return d[d.length-1];}
    }
    /** Offline only: capture exactly the existing native-authority publication, without UI/login. */
    public PreparedActivation prepareWholeRamActivation(NativeLayeredTerrainSnapshot snapshot,WholeRamData.Pool pool){
        if(snapshot==null||snapshot.getLevel()!=0||!"global".equals(snapshot.getWorldSpace())||snapshot.getPresentationChunkSize()!=48)throw new IllegalArgumentException("Prepared activation source");
        nativeLayeredTerrainSnapshot=snapshot;syntheticDeepFixtureTerrain=true;syntheticDeepFixtureOffsetX=syntheticDeepFixtureOffsetZ=0;worldEditorTerrainRevision.incrementAndGet();nativeTerrainAuthorityOnlyActive=true;resetModels();
        if(!shouldUseNativeTerrainAuthorityOnly())throw new IllegalStateException("Baker must use browser native-authority settings");
        generateLandscapeModel(snapshot.getCurrentChunkX()*48,122,true,0,snapshot.getCurrentChunkY()*48);
        return PreparedActivation.capture(this,snapshot.getCurrentChunkX(),snapshot.getCurrentChunkY(),pool);
    }

	public World(Scene var1, GraphicsController var2) {
		this(var1, var2, true);
	}

	public World(Scene var1, GraphicsController var2, boolean minimapEnabled) {
		try {
			this.minimapEnabled = minimapEnabled;
			this.minimapGraphics = var2;
			this.scene = var1;

			int var3;
			for (var3 = 0; var3 < 64; ++var3)
				this.colorToResource[var3] = GenUtil.colorToResource(255 - var3 * 4,
					255 - (int) ((double) var3 * 1.75D), 255 - var3 * 4);

			for (var3 = 0; var3 < 64; ++var3)
				this.colorToResource[64 + var3] = GenUtil.colorToResource(var3 * 3, 144, 0);

			for (var3 = 0; var3 < 64; ++var3)
				this.colorToResource[128 + var3] = GenUtil.colorToResource(192 - (int) ((double) var3 * 1.5D),
					144 - (int) ((double) var3 * 1.5D), 0);

			for (var3 = 0; var3 < 64; ++var3)
				this.colorToResource[192 + var3] = GenUtil.colorToResource(96 - (int) ((double) var3 * 1.5D),
					(int) ((double) var3 * 1.5D) + 48, 0);

			sectors = new Sector[ACTIVE_SECTION_COUNT];

			if (WorldBuilderTerrainBootstrap.isNativeOnly()) {
				/*
				 * The signed layered package is the sole terrain authority. Do not
				 * resolve, probe, hash, or open a legacy landscape path here.
				 */
				tileArchive = null;
				mapHash = WorldBuilderTerrainBootstrap.mapIdentity();
			} else {
				try {
					String path;
					if (Config.S_WANT_CUSTOM_LANDSCAPE)
						path = Config.F_CACHE_DIR + File.separator + "video" + File.separator + "Custom_Landscape.orsc";
					else
						path = Config.F_CACHE_DIR + File.separator + "video" + File.separator + "Authentic_Landscape.orsc";
					requireLegacyLandscapeArchiveReadAllowed("archive-open");
					tileArchive = new ZipFile(new File(path));
					mapHash = generateMapHash(path);
				} catch (Exception e) {
					e.printStackTrace();
					System.exit(1);
				}
			}

		} catch (RuntimeException var4) {
			throw GenUtil.makeThrowable(var4,
				"k.<init>(" + (var1 != null ? "{...}" : "null") + ',' + (var2 != null ? "{...}" : "null") + ')');
		}
	}

    // The screen ray still intersects the active height grid over empty air.
    // Suppress fallback walk and cast targets only where the cutaway removed a face.
    public boolean isLowerViewOpening(int x, int z) {
        if (sectors == null || !isLocalFaceTile(x, z)) return false;
        for (Sector sector : sectors) {
            if (!(sector instanceof BuildingSkin.Page)) continue;
            BuildingSkin.Page page = (BuildingSkin.Page)sector;
            if (page.level == 0) return false;
            if (page.skin.general) {
                int overlay = getTileDecorationID(sectors,x,z);
                return activeLower != null && (overlay == 0 || overlay == 8);
            }
            int u = x - page.dx, v = z - page.dz;
            if (u >= 0 && u < SECTION_SIZE && v >= 0 && v < SECTION_SIZE)
                return page.holes[u * SECTION_SIZE + v];
            int overlay = getTileDecorationID(sectors, x, z);
            // Beyond the tower sector, the approach lies under blank upper pages.
            return overlay == 8 || (overlay == 0 && u >= 0 && u < BuildingSkin.WIDTH - 1
                && v >= -SECTION_SIZE && v < BuildingSkin.HEIGHT - SECTION_SIZE - 1);
        }
        return false;
    }

    public boolean hasLowerStreet(int level) {
        if (sectors == null) return false;
        for (Sector sector : sectors)
            if (sector instanceof BuildingSkin.Page && ((BuildingSkin.Page)sector).level == level) return true;
        return false;
    }

    public int lowerViewDepth(int level, int story, int x, int z) {
        for (Sector sector : sectors)
            if (sector instanceof BuildingSkin.Page && ((BuildingSkin.Page)sector).level == level) {
                BuildingSkin skin = ((BuildingSkin.Page)sector).skin;
                if (skin.general) {
                    if (activeLower == null) return 0;
                    skin = activeLower.skin;
                }
                return skin.datum(level) - skin.heightAt(story,x,z);
            }
        return 0;
    }

    public int lowerStreetDepth(int level) {
        for (Sector sector : sectors)
            if (sector instanceof BuildingSkin.Page && ((BuildingSkin.Page)sector).level == level) {
                BuildingSkin skin = ((BuildingSkin.Page)sector).skin;
                return level == 0 ? 0 : skin.datum(level) - skin.ground;
            }
        return 0;
    }

    public boolean isInsideBuildingExterior(int logicalX, int logicalZ) {
        return BuildingSkin.covers(nativeLayeredTerrainSnapshot, logicalX, logicalZ);
    }

    public static boolean isBuildingLanding(NativeLayeredTerrainSnapshot snapshot) {
        return BuildingSkin.ownsLanding(snapshot);
    }

    public NativeLayeredTerrainSnapshot getWholeOverworldSourceSnapshot(){return nativeLayeredTerrainSnapshot;}
    public long getWholeOverworldSourceRevision(){return worldEditorTerrainRevision.get();}
    public NativeLayeredTerrainSnapshot getSurfacePresentationTerrainBasis() { return symmetricNativeLayeredTerrainVisualSnapshot; }
    public boolean hasWholeOverworldTerrainPatches(){synchronized(worldEditorTerrainPatchLock){return !worldEditorTerrainPatches.isEmpty();}}

	public void setSyntheticDeepFixtureTerrain(
		final boolean enabled,
		final int worldOffsetX,
		final int worldOffsetZ) {
		setLayeredTerrainScope(enabled, null, worldOffsetX, worldOffsetZ, null);
	}

	public void setLayeredTerrainScope(
		final boolean syntheticDeepFixture,
		final NativeLayeredTerrainSnapshot nativeTerrainSnapshot,
		final int worldOffsetX,
		final int worldOffsetZ,
		final NativeLayeredTerrainHaloPrebuildResult preparedWalkingTerrain) {
		final boolean layeredTerrain =
			syntheticDeepFixture || nativeTerrainSnapshot != null;
		if (syntheticDeepFixtureTerrain != layeredTerrain
			|| !Objects.equals(
				nativeLayeredTerrainSnapshot, nativeTerrainSnapshot)
			|| layeredTerrain
				&& (syntheticDeepFixtureOffsetX != worldOffsetX
					|| syntheticDeepFixtureOffsetZ != worldOffsetZ)) {
			pendingLocalTerrain = null;
			installedDetachedTerrain = null;
			boolean installPrepared = canInstallPreparedWalkingTerrain(
				preparedWalkingTerrain, nativeTerrainSnapshot, worldOffsetX, worldOffsetZ);
			if (nativeTerrainSnapshot == null
				|| predictiveRenderer3DWorldScopeIdentity == null
				|| !predictiveRenderer3DWorldScopeIdentity.equals(
					nativeTerrainSnapshot.scopeIdentity())) {
				clearPredictiveRenderer3DWorldChunkFrame();
			}
				if (!installPrepared && (nativeTerrainSnapshot == null
					|| symmetricRenderer3DWorldScopeIdentity == null
					|| !symmetricRenderer3DWorldScopeIdentity.equals(
						nativeTerrainSnapshot.scopeIdentity()))) {
					transitionSymmetricRenderer3DWorldChunkFrame(
						nativeLayeredTerrainSnapshot,
						nativeTerrainSnapshot,
						worldOffsetX,
						worldOffsetZ);
				}
			stageStreetReturn(nativeTerrainSnapshot, worldOffsetX, worldOffsetZ);
			syntheticDeepFixtureTerrain = layeredTerrain;
			nativeLayeredTerrainSnapshot = nativeTerrainSnapshot;
			presentationHaloMatch = null;
			syntheticDeepFixtureOffsetX = worldOffsetX;
			syntheticDeepFixtureOffsetZ = worldOffsetZ;
			nativeLayeredTerrainActivationSummary = "";
			final long scopeRevision = worldEditorTerrainRevision.incrementAndGet();
			if (nativeTerrainSnapshot != null && !installPrepared) {
				NativeWorldModelPrebuild prebuild =
					prebuildNativeWorldModelProduct(
						nativeTerrainSnapshot,
						worldOffsetX,
						worldOffsetZ,
						scopeRevision,
						!Config.C_HIDE_ROOFS);
				System.out.println(
					"NATIVE_TERRAIN_CONTEXT_PRODUCT"
						+ " scope="
						+ nativeTerrainSnapshot.getWorldSpace()
						+ ":L" + nativeTerrainSnapshot.getLevel()
						+ " center="
						+ nativeTerrainSnapshot.getCurrentChunkX()
						+ ","
						+ nativeTerrainSnapshot.getCurrentChunkY()
						+ " product="
						+ (prebuild.productCacheHit
							? "hit" : "built")
						+ " elapsedMs="
						+ formatMillis(prebuild.elapsedNanos));
			}
		}
	}

	private boolean canInstallPreparedWalkingTerrain(NativeLayeredTerrainHaloPrebuildResult prepared,
		NativeLayeredTerrainSnapshot next, int worldOffsetX, int worldOffsetZ) {
		return prepared != null && prepared.localTerrain != null && next != null && nativeLayeredTerrainSnapshot != null
			&& prepared.activeScopeIdentity.equals(nativeLayeredTerrainSnapshot.scopeIdentity())
			&& prepared.localTerrain.scope.equals(next.scopeIdentity())
			&& prepared.sourceRevision == worldEditorTerrainRevision.get()
			&& prepared.worldOffsetX == worldOffsetX && prepared.worldOffsetZ == worldOffsetZ
			&& prepared.includeRoofGeometry == !Config.C_HIDE_ROOFS;
	}

	/**
	 * Builds the radius-two visual terrain field around the active radius-one
	 * gameplay window. The result owns only the sixteen outer storage sectors;
	 * the current authoritative frame remains the center nine sectors.
	 */
	public Future<NativeLayeredTerrainHaloPrebuildResult>
		preloadNativeLayeredTerrainHalo(
			final NativeLayeredTerrainSnapshot haloTerrain,
			final int worldOffsetX,
			final int worldOffsetZ) {
		if (haloTerrain == null
			|| (haloTerrain.getProtocolVersion()
					!= NativeLayeredTerrainSnapshot
						.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
				&& haloTerrain.getProtocolVersion()
					!= NativeLayeredTerrainSnapshot
						.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION)
			|| !NativeLayeredTerrainSnapshot.isSymmetricSourceRadius(
				haloTerrain.getChunkRadius(), haloTerrain.getWorldSpace(), haloTerrain.getLevel())) {
			throw new IllegalArgumentException(
				"Native terrain halo requires a symmetric snapshot");
		}
		final NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (!matchesActiveHalo(activeTerrain, haloTerrain)
			|| syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ) {
			throw new IllegalStateException(
				"Native terrain halo does not match the active scope");
		}
		final long sourceRevision = worldEditorTerrainRevision.get();
		final String activeScopeIdentity = activeTerrain.scopeIdentity();
		final boolean includeRoofGeometry = !Config.C_HIDE_ROOFS;
		final Renderer3DWorldChunkFrame reusableChunks =
			reusableNativeLayeredTerrainChunks(
				activeTerrain, worldOffsetX, worldOffsetZ);
		final NativeLayeredTerrainSnapshot renderTerrain;
		if (haloTerrain.getProtocolVersion()
				== NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			renderTerrain = NativeLayeredTerrainSnapshot.mergePresentation(
				symmetricNativeLayeredTerrainVisualSnapshot,
				haloTerrain);
		} else {
			renderTerrain = haloTerrain;
		}
		final boolean retainSurfaceHalo = REUSE_TRAVEL_TERRAIN
			&& renderTerrain.getLevel() == 0 && "global".equals(renderTerrain.getWorldSpace())
			&& reusableChunks.getChunkCount() == 0
			&& !WorldEditorBuildSettings.isEnabled() && !worldEditorTerrainWasEdited;
		final boolean visualOnly = haloTerrain.getProtocolVersion()
			== NativeLayeredTerrainSnapshot.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION;
		if (retainSurfaceHalo) {
			List<SurfaceHaloMeshes> retainedHalos = visualOnly
				? Collections.singletonList(retainedVisualSurfaceHalo) : retainedCompleteSurfaceHalos;
			for (SurfaceHaloMeshes retained : retainedHalos) {
				if (retained != null && retained.matches(activeScopeIdentity, renderTerrain, worldOffsetX, worldOffsetZ,
					includeRoofGeometry)) {
					if (!visualOnly) rememberCompleteSurfaceHalo(retained, sourceRevision);
					return CompletableFuture.completedFuture(retained.forStage(haloTerrain, sourceRevision));
				}
			}
		}
		return queueTerrainPreload(
			new Callable<NativeLayeredTerrainHaloPrebuildResult>() {
				@Override
				public NativeLayeredTerrainHaloPrebuildResult call() {
					NativeLayeredTerrainHaloPrebuildResult result = buildNativeLayeredTerrainHalo(
						activeTerrain,
						renderTerrain,
						haloTerrain.scopeIdentity(),
						haloTerrain.getProtocolVersion(),
						activeScopeIdentity,
						worldOffsetX,
						worldOffsetZ,
						sourceRevision,
						includeRoofGeometry,
						reusableChunks);
					// Retain only products assembled from the captured, unedited authority.
					if (retainSurfaceHalo && sourceRevision == worldEditorTerrainRevision.get()) {
						SurfaceHaloMeshes retained = new SurfaceHaloMeshes(renderTerrain.scopeIdentity(), result);
						if (visualOnly) retainedVisualSurfaceHalo = retained;
						else rememberCompleteSurfaceHalo(retained, sourceRevision);
					}
					return result;
				}
			});
	}

	// Limit the extra landing retained beyond the newest complete halo.
	private static final long EXTRA_SURFACE_HALO_BYTES = 64L * 1024 * 1024;

	private void rememberCompleteSurfaceHalo(SurfaceHaloMeshes halo, long revision) {
		synchronized (worldEditorTerrainPatchLock) {
			if (revision != worldEditorTerrainRevision.get() || worldEditorTerrainWasEdited) return;
			for (SurfaceHaloMeshes older : retainedCompleteSurfaceHalos) {
				if (!older.sourceIdentity.equals(halo.sourceIdentity) && older.estimatedBytes <= EXTRA_SURFACE_HALO_BYTES) {
					retainedCompleteSurfaceHalos = Arrays.asList(halo, older);
					return;
				}
			}
			retainedCompleteSurfaceHalos = Collections.singletonList(halo);
		}
	}

	/** A bounded return cache. Each receipt still binds to the current scene and wire stage. */
	private static final class SurfaceHaloMeshes {
		private final String sourceIdentity;
		private final NativeLayeredTerrainHaloPrebuildResult meshes;
		private final long estimatedBytes;

		private SurfaceHaloMeshes(String sourceIdentity, NativeLayeredTerrainHaloPrebuildResult meshes) {
			this.sourceIdentity = sourceIdentity;
			this.meshes = meshes;
			long bytes = estimateMeshBytes(meshes.retentionChunks);
			if (meshes.fixedDraw != null) bytes += estimateMeshBytes(meshes.fixedDraw.draws());
			estimatedBytes = bytes;
		}

		private static long estimateMeshBytes(List<Renderer3DWorldChunkFrame.ChunkMesh> chunks) {
			long bytes = 0L;
			for (Renderer3DWorldChunkFrame.ChunkMesh chunk : chunks) {
				bytes += 64L * chunk.getVertexCount() + 32L * chunk.getTriangleCount();
			}
			return bytes;
		}

		private boolean matches(String activeIdentity, NativeLayeredTerrainSnapshot source, int offsetX, int offsetZ,
			boolean includeRoofs) {
			return meshes.activeScopeIdentity.equals(activeIdentity) && sourceIdentity.equals(source.scopeIdentity())
				&& meshes.worldOffsetX == offsetX && meshes.worldOffsetZ == offsetZ
				&& meshes.includeRoofGeometry == includeRoofs;
		}

		private NativeLayeredTerrainHaloPrebuildResult forStage(NativeLayeredTerrainSnapshot stage, long revision) {
			return new NativeLayeredTerrainHaloPrebuildResult(meshes.activeScopeIdentity, stage.scopeIdentity(),
				stage.getProtocolVersion(), revision, meshes.worldOffsetX, meshes.worldOffsetZ, meshes.plane,
				meshes.sectionX, meshes.sectionY, meshes.includeRoofGeometry, meshes.outerChunks, meshes.retentionChunks,
				null, null, meshes.fixedDraw, meshes.triangleCount, true, meshes.reusedCells + meshes.builtCells, 0,
				meshes.compactDiagnosticSummary, meshes.cellDiagnostics, 0L);
		}
	}

	private <T> Future<T> queueTerrainPreload(Callable<T> work) {
		// World Streaming startup in the browser has failed inside the delegated
		// executor's Callable submission. Schedule the same future directly.
		FutureTask<T> task = new FutureTask<>(work);
		sectorPreloadExecutor.execute(task);
		return task;
	}

	public Future<NativeLayeredTerrainSnapshot> decodePredictedSurfaceTerrain(Callable<NativeLayeredTerrainSnapshot> decode) {
		return queueTerrainPreload(decode);
	}

	/**
	 * Prepares the complete radius-two visual field and exact radius-one world
	 * product for one adjacent, server-predicted center. Nothing in this method
	 * changes collision, interaction, or the currently presented scene.
	 */
	public Future<NativeLayeredTerrainHaloPrebuildResult>
		preloadPredictedNativeLayeredTerrainHalo(
			final NativeLayeredTerrainSnapshot haloTerrain,
			final int worldOffsetX,
			final int worldOffsetZ) {
		if (haloTerrain == null
			|| haloTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| !NativeLayeredTerrainSnapshot.isSymmetricSourceRadius(
				haloTerrain.getChunkRadius(), haloTerrain.getWorldSpace(), haloTerrain.getLevel())) {
			throw new IllegalArgumentException(
				"Predicted native terrain requires a symmetric visual snapshot");
		}
		final NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (!matchesPredictedHalo(activeTerrain, haloTerrain)
			|| syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ) {
			throw new IllegalStateException(
				"Predicted native terrain does not match the active scope");
		}
		final long sourceRevision = worldEditorTerrainRevision.get();
		final String activeScopeIdentity = activeTerrain.scopeIdentity();
		final boolean includeRoofGeometry = !Config.C_HIDE_ROOFS;
		final Renderer3DWorldChunkFrame reusableChunks =
			reusableNativeLayeredTerrainChunks(
				activeTerrain, worldOffsetX, worldOffsetZ);
		return queueTerrainPreload(
			new Callable<NativeLayeredTerrainHaloPrebuildResult>() {
				@Override
				public NativeLayeredTerrainHaloPrebuildResult call() {
					return buildNativeLayeredTerrainHalo(
						activeTerrain,
						haloTerrain,
						haloTerrain.scopeIdentity(),
						haloTerrain.getProtocolVersion(),
						activeScopeIdentity,
						worldOffsetX,
						worldOffsetZ,
						sourceRevision,
						includeRoofGeometry,
						reusableChunks);
				}
			});
	}

	/**
	 * Completes an adjacent prediction by merging its already-acknowledged
	 * visual field with the matching structural outer ring. The resulting
	 * terrain, wall, roof, and exact inner world products are prepared while
	 * the old center is still authoritative.
	 */
	public Future<NativeLayeredTerrainHaloPrebuildResult>
		preloadPredictedNativeLayeredTerrainStructure(
			final NativeLayeredTerrainSnapshot visualTerrain,
			final NativeLayeredTerrainSnapshot structuralTerrain,
			final int worldOffsetX,
			final int worldOffsetZ) {
		if (visualTerrain == null
			|| visualTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| structuralTerrain == null
			|| structuralTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			throw new IllegalArgumentException(
				"Complete prediction requires visual and structural snapshots");
		}
		final NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (!matchesPredictedHalo(activeTerrain, visualTerrain)
			|| !matchesPredictedHalo(activeTerrain, structuralTerrain)
			|| visualTerrain.getCurrentChunkX()
				!= structuralTerrain.getCurrentChunkX()
			|| visualTerrain.getCurrentChunkY()
				!= structuralTerrain.getCurrentChunkY()
			|| syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ) {
			throw new IllegalStateException(
				"Predicted structure does not match its visual field");
		}
		final long sourceRevision = worldEditorTerrainRevision.get();
		final String activeScopeIdentity = activeTerrain.scopeIdentity();
		final boolean includeRoofGeometry = !Config.C_HIDE_ROOFS;
		final Renderer3DWorldChunkFrame reusableChunks =
			reusableNativeLayeredTerrainChunks(
				activeTerrain, worldOffsetX, worldOffsetZ);
		final SurfaceDrawPreparation drawPreparation = LIVE_SURFACE_DRAW_PREPARATION
			&& "global".equals(structuralTerrain.getWorldSpace()) && structuralTerrain.getLevel() == 0
			? new SurfaceDrawPreparation(activeTerrain, visualTerrain, structuralTerrain, sourceRevision,
				worldOffsetX, worldOffsetZ, includeRoofGeometry) : null;
		preparedSurfaceDraw = drawPreparation;
		Callable<NativeLayeredTerrainHaloPrebuildResult> build = () -> {
			NativeLayeredTerrainSnapshot presentationTerrain =
				NativeLayeredTerrainSnapshot.mergePresentation(visualTerrain, structuralTerrain);
			NativeLayeredTerrainHaloPrebuildResult result = buildNativeLayeredTerrainHalo(
				activeTerrain, presentationTerrain, presentationTerrain.scopeIdentity(),
				presentationTerrain.getProtocolVersion(), activeScopeIdentity,
				worldOffsetX, worldOffsetZ, sourceRevision, includeRoofGeometry, reusableChunks, drawPreparation);
			result.predictedVisual = visualTerrain;
			result.predictedStructural = structuralTerrain;
			return result;
		};
		if (drawPreparation == null) return queueTerrainPreload(build);
		sectorPreloadExecutor.execute(() -> {
			try {
				if (drawPreparation.gameplay.isCancelled()) return;
				drawPreparation.finished = build.call();
				drawPreparation.gameplay.complete(drawPreparation.finished);
			} catch (CancellationException canceled) {
				drawPreparation.gameplay.cancel(false);
				drawPreparation.done = true;
			} catch (Exception failed) {
				if (!drawPreparation.gameplay.completeExceptionally(failed)) {
					System.err.println("Optional surface terrain preparation failed: " + failed);
				}
				drawPreparation.done = true;
			}
		});
		return drawPreparation.gameplay;
	}

	private Renderer3DWorldChunkFrame reusableNativeLayeredTerrainChunks(
		NativeLayeredTerrainSnapshot activeTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		Renderer3DWorldChunkFrame reusable =
			symmetricRetainableRenderer3DWorldChunkFrame;
		if (reusable == null
			|| symmetricRenderer3DWorldScopeIdentity == null
			|| !symmetricRenderer3DWorldScopeIdentity.equals(
				activeTerrain.scopeIdentity())) {
			return Renderer3DWorldChunkFrame.EMPTY;
		}
		int centerSectionX = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				activeTerrain.getCurrentChunkX(), SECTION_SIZE),
			worldOffsetX));
		int centerSectionY = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				activeTerrain.getCurrentChunkY(), SECTION_SIZE),
			worldOffsetZ));
		return centerSectionX == symmetricRenderer3DWorldCenterSectionX
				&& centerSectionY
					== symmetricRenderer3DWorldCenterSectionY
			? reusable
			: Renderer3DWorldChunkFrame.EMPTY;
	}

	/** Records the validated visual input for a covered landing's combined build. */
	public boolean stageNativeLayeredTerrainVisualSource(
		NativeLayeredTerrainSnapshot terrain, int worldOffsetX, int worldOffsetZ) {
		if (terrain.getProtocolVersion() != NativeLayeredTerrainSnapshot.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| !matchesActiveHalo(nativeLayeredTerrainSnapshot, terrain)
			|| syntheticDeepFixtureOffsetX != worldOffsetX || syntheticDeepFixtureOffsetZ != worldOffsetZ) {
			return false;
		}
		symmetricNativeLayeredTerrainVisualSnapshot = terrain;
		return true;
	}

	public boolean publishNativeLayeredTerrainHalo(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot haloTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (result == null
			|| !matchesActiveHalo(activeTerrain, haloTerrain)
			|| !result.activeScopeIdentity.equals(
				activeTerrain.scopeIdentity())
			|| !result.haloScopeIdentity.equals(
				haloTerrain.scopeIdentity())
			|| result.haloProtocolVersion
				!= haloTerrain.getProtocolVersion()
			|| result.sourceRevision != worldEditorTerrainRevision.get()
			|| result.worldOffsetX != worldOffsetX
			|| result.worldOffsetZ != worldOffsetZ
			|| syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ
			|| result.includeRoofGeometry != !Config.C_HIDE_ROOFS) {
			return false;
		}
		if (haloTerrain.getProtocolVersion()
				== NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION) {
			return publishNativeLayeredTerrainVisualHalo(
				result, haloTerrain, activeTerrain, worldOffsetX, worldOffsetZ);
		}
		return publishNativeLayeredTerrainCompleteHalo(
			result,
			symmetricNativeLayeredTerrainVisualSnapshot,
			activeTerrain,
			worldOffsetX,
			worldOffsetZ);
	}

	private boolean publishNativeLayeredTerrainCompleteHalo(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot visualTerrain,
		NativeLayeredTerrainSnapshot activeTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		symmetricNativeLayeredTerrainVisualSnapshot = visualTerrain;
		presentationHaloMatch = null;
		symmetricOuterRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(result.outerChunks);
		symmetricRetainableRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(result.retentionChunks);
		fixedSurfaceDraw = result.fixedDraw;
		symmetricRenderer3DWorldCenterSectionX =
			worldTileToSection(Math.addExact(
				Math.multiplyExact(
					activeTerrain.getCurrentChunkX(), SECTION_SIZE),
				worldOffsetX));
		symmetricRenderer3DWorldCenterSectionY =
			worldTileToSection(Math.addExact(
				Math.multiplyExact(
					activeTerrain.getCurrentChunkY(), SECTION_SIZE),
				worldOffsetZ));
		symmetricRenderer3DWorldScopeIdentity =
			activeTerrain.scopeIdentity();
		composeSymmetricRenderer3DWorldChunkFrame(
			symmetricRenderer3DWorldCenterSectionX,
			symmetricRenderer3DWorldCenterSectionY);
		nativeLayeredTerrainHaloDebugSummary =
			result.compactDiagnosticSummary;
		clearPredictiveRenderer3DWorldChunkFrame();
		return true;
	}

	/**
	 * Publishes an already acknowledged prediction only after the matching
	 * protocol-v8 context has installed that center as the active authority.
	 */
	public boolean publishPredictedNativeLayeredTerrainHalo(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot visualTerrain,
		NativeLayeredTerrainSnapshot structuralTerrain,
		int worldOffsetX,
		int worldOffsetZ,
		boolean ordinaryWalking) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (result == null
			|| visualTerrain == null
			|| visualTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| structuralTerrain == null
			|| structuralTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
			|| !matchesActiveHalo(activeTerrain, visualTerrain)
			|| !matchesActiveHalo(activeTerrain, structuralTerrain)
			|| visualTerrain.getCurrentChunkX()
				!= structuralTerrain.getCurrentChunkX()
			|| visualTerrain.getCurrentChunkY()
				!= structuralTerrain.getCurrentChunkY()
			|| result.sourceRevision + 1L
				!= worldEditorTerrainRevision.get()
			|| result.worldOffsetX != worldOffsetX
			|| result.worldOffsetZ != worldOffsetZ
			|| syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ
			|| result.includeRoofGeometry != !Config.C_HIDE_ROOFS) {
			return false;
		}
		if (result.predictedVisual != visualTerrain || result.predictedStructural != structuralTerrain
			|| result.haloProtocolVersion
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION) {
			return false;
		}
		if (result.deferredDraw != null) {
			NativeLayeredTerrainHaloPrebuildResult finished = result.deferredDraw.finished;
			if (finished != null) result = finished;
		}
		boolean published = publishNativeLayeredTerrainCompleteHalo(
			result,
			visualTerrain,
			activeTerrain,
			worldOffsetX,
			worldOffsetZ);
		if (published) {
			if (ordinaryWalking) pendingLocalTerrain = result.localTerrain;
			activeSurfaceDrawPreparation = result.deferredDraw;
		}
		return published;
	}

	public void publishPendingSurfaceDraw() {
		SurfaceDrawPreparation preparation = activeSurfaceDrawPreparation;
		if (preparation == null) return;
		NativeLayeredTerrainSnapshot terrain = nativeLayeredTerrainSnapshot;
		if (preparation.done || preparation.revision + 1L != worldEditorTerrainRevision.get()
			|| preparation.offsetX != syntheticDeepFixtureOffsetX || preparation.offsetZ != syntheticDeepFixtureOffsetZ
			|| preparation.withRoofs != !Config.C_HIDE_ROOFS || !matchesActiveHalo(terrain, preparation.visual)) {
			activeSurfaceDrawPreparation = null;
			return;
		}
		NativeLayeredTerrainHaloPrebuildResult finished = preparation.finished;
		if (finished != null) {
			activeSurfaceDrawPreparation = null;
			publishNativeLayeredTerrainCompleteHalo(finished, preparation.visual, terrain, preparation.offsetX, preparation.offsetZ);
			System.out.println("NATIVE_TERRAIN_SURFACE_FRINGE_READY center="
				+ terrain.getCurrentChunkX() + "," + terrain.getCurrentChunkY());
		} else if (preparation.visible != null) {
			fixedSurfaceDraw = preparation.visible;
		}
	}

	/** Immutable terrain buffers for a renderer's speculative cache. */
	public List<Renderer3DWorldChunkFrame.ChunkMesh> getPreparedTerrainMeshes(
		NativeLayeredTerrainHaloPrebuildResult result, boolean includeCenter) {
		NativeLayeredTerrainSnapshot active = nativeLayeredTerrainSnapshot;
		if (result == null || active == null
			|| !result.activeScopeIdentity.equals(active.scopeIdentity())
			|| result.sourceRevision != worldEditorTerrainRevision.get()
			|| result.worldOffsetX != syntheticDeepFixtureOffsetX
			|| result.worldOffsetZ != syntheticDeepFixtureOffsetZ
			|| result.includeRoofGeometry != !Config.C_HIDE_ROOFS) {
			return Collections.emptyList();
		}
		return includeCenter ? result.preparedDrawChunks : result.outerChunks;
	}

	/** Browser geometry is rooted in the same applied origin as the Java pick/query frame. */
	public List<Renderer3DWorldChunkFrame.ChunkMesh> getFixedSurfaceDraw(int sectionX, int sectionZ) {
		SurfaceTerrainDrawField field = fixedSurfaceDraw;
		if (field == null || hasWholeOverworldTerrainPatches() || sectionX != nativeLayeredTerrainAppliedSectionX
			|| sectionZ != nativeLayeredTerrainAppliedSectionY
			|| !field.matches(nativeLayeredTerrainSnapshot, sectionX, sectionZ, !Config.C_HIDE_ROOFS)) {
			return Collections.emptyList();
		}
		return field.draws();
	}

	public List<Renderer3DWorldChunkFrame.ChunkMesh> getPreparedFixedSurfaceDraw(NativeLayeredTerrainHaloPrebuildResult result) {
		NativeLayeredTerrainSnapshot active = nativeLayeredTerrainSnapshot;
		if (result == null || result.fixedDraw == null || active == null || hasWholeOverworldTerrainPatches()
			|| result.sourceRevision != worldEditorTerrainRevision.get()
			|| !result.activeScopeIdentity.equals(active.scopeIdentity())
			|| result.worldOffsetX != syntheticDeepFixtureOffsetX || result.worldOffsetZ != syntheticDeepFixtureOffsetZ
			|| result.includeRoofGeometry != !Config.C_HIDE_ROOFS) return Collections.emptyList();
		if (result.deferredDraw != null) {
			NativeLayeredTerrainHaloPrebuildResult finished = result.deferredDraw.finished;
			return finished == null ? result.deferredDraw.ready : finished.fixedDraw.draws();
		}
		return result.fixedDraw.draws();
	}

	public List<Renderer3DWorldChunkFrame.ChunkMesh> getIncomingSurfaceDraws() {
		SurfaceDrawPreparation preparation = preparedSurfaceDraw;
		if (preparation == null || preparation.active != nativeLayeredTerrainSnapshot
			|| preparation.revision != worldEditorTerrainRevision.get() || preparation.offsetX != syntheticDeepFixtureOffsetX
			|| preparation.offsetZ != syntheticDeepFixtureOffsetZ || preparation.withRoofs != !Config.C_HIDE_ROOFS) {
			return Collections.emptyList();
		}
		return preparation.ready;
	}

	public void invalidateIncomingSurfaceDraws() {
		preparedSurfaceDraw = null;
	}

	private static final class SurfaceDrawPreparation {
		private final NativeLayeredTerrainSnapshot active;
		private final NativeLayeredTerrainSnapshot visual, structural;
		private final long revision;
		private final int offsetX, offsetZ;
		private final boolean withRoofs;
		private volatile List<Renderer3DWorldChunkFrame.ChunkMesh> ready = Collections.emptyList();
		private final CompletableFuture<NativeLayeredTerrainHaloPrebuildResult> gameplay = new CompletableFuture<>();
		private volatile NativeLayeredTerrainHaloPrebuildResult finished;
		private volatile SurfaceTerrainDrawField visible;
		private volatile boolean done;

		private SurfaceDrawPreparation(NativeLayeredTerrainSnapshot active, NativeLayeredTerrainSnapshot visual,
			NativeLayeredTerrainSnapshot structural, long revision, int offsetX, int offsetZ, boolean withRoofs) {
			this.active = active;
			this.visual = visual;
			this.structural = structural;
			this.revision = revision;
			this.offsetX = offsetX;
			this.offsetZ = offsetZ;
			this.withRoofs = withRoofs;
		}

		private void add(Renderer3DWorldChunkFrame.ChunkMesh mesh) {
			List<Renderer3DWorldChunkFrame.ChunkMesh> next = new ArrayList<>(ready);
			next.add(mesh);
			ready = Collections.unmodifiableList(next);
		}

		private void publishGameplay(NativeLayeredTerrainHaloPrebuildResult result) {
			result.predictedVisual = visual;
			result.predictedStructural = structural;
			result.deferredDraw = this;
			gameplay.complete(result);
		}
	}

	public boolean canAcceptPredictedNativeLayeredTerrainStructure(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot visualTerrain,
		NativeLayeredTerrainSnapshot structuralTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (result == null
			|| visualTerrain == null
			|| visualTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION
			|| structuralTerrain == null
			|| structuralTerrain.getProtocolVersion()
				!= NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
			|| !matchesPredictedHalo(activeTerrain, visualTerrain)
			|| !matchesPredictedHalo(activeTerrain, structuralTerrain)
			|| visualTerrain.getCurrentChunkX()
				!= structuralTerrain.getCurrentChunkX()
			|| visualTerrain.getCurrentChunkY()
				!= structuralTerrain.getCurrentChunkY()) {
			return false;
		}
		return result.activeScopeIdentity.equals(activeTerrain.scopeIdentity())
			&& result.predictedVisual == visualTerrain
			&& result.predictedStructural == structuralTerrain
			&& result.haloProtocolVersion
				== NativeLayeredTerrainSnapshot
					.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
			&& result.sourceRevision == worldEditorTerrainRevision.get()
			&& result.worldOffsetX == worldOffsetX
			&& result.worldOffsetZ == worldOffsetZ
			&& syntheticDeepFixtureOffsetX == worldOffsetX
			&& syntheticDeepFixtureOffsetZ == worldOffsetZ
			&& result.includeRoofGeometry == !Config.C_HIDE_ROOFS;
	}

	public boolean canAcceptPredictedNativeLayeredTerrainHalo(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot haloTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		return result != null
			&& haloTerrain != null
			&& matchesPredictedHalo(activeTerrain, haloTerrain)
			&& result.activeScopeIdentity.equals(
				activeTerrain.scopeIdentity())
			&& result.haloScopeIdentity.equals(
				haloTerrain.scopeIdentity())
			&& result.haloProtocolVersion
				== haloTerrain.getProtocolVersion()
			&& result.sourceRevision == worldEditorTerrainRevision.get()
			&& result.worldOffsetX == worldOffsetX
			&& result.worldOffsetZ == worldOffsetZ
			&& syntheticDeepFixtureOffsetX == worldOffsetX
			&& syntheticDeepFixtureOffsetZ == worldOffsetZ
			&& result.includeRoofGeometry == !Config.C_HIDE_ROOFS;
	}

	private boolean publishNativeLayeredTerrainVisualHalo(
		NativeLayeredTerrainHaloPrebuildResult result,
		NativeLayeredTerrainSnapshot haloTerrain,
		NativeLayeredTerrainSnapshot activeTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		symmetricNativeLayeredTerrainVisualSnapshot = haloTerrain;
		presentationHaloMatch = null;
		/*
		 * The terrain-only halo is the first radius-two product available
		 * during an atomic region shift. Publish its complete outer ring before
		 * the activation cover lifts. Keep the retained structural set
		 * unchanged: the following structure stage must still rebuild newly
		 * entering cells with walls and roofs.
		 */
		symmetricOuterRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(result.outerChunks);
		symmetricRenderer3DWorldCenterSectionX =
			worldTileToSection(Math.addExact(
				Math.multiplyExact(
					activeTerrain.getCurrentChunkX(), SECTION_SIZE),
				worldOffsetX));
		symmetricRenderer3DWorldCenterSectionY =
			worldTileToSection(Math.addExact(
				Math.multiplyExact(
					activeTerrain.getCurrentChunkY(), SECTION_SIZE),
				worldOffsetZ));
		symmetricRenderer3DWorldScopeIdentity =
			activeTerrain.scopeIdentity();
		composeSymmetricRenderer3DWorldChunkFrame(
			symmetricRenderer3DWorldCenterSectionX,
			symmetricRenderer3DWorldCenterSectionY);
		nativeLayeredTerrainHaloDebugSummary =
			result.compactDiagnosticSummary;
		clearPredictiveRenderer3DWorldChunkFrame();
		return true;
	}

	public String getNativeLayeredTerrainHaloDebugSummary() {
		return nativeLayeredTerrainHaloDebugSummary;
	}

	public boolean hasNativeLayeredTerrain() {
		return nativeLayeredTerrainSnapshot != null;
	}

	public int getMinimapLocalCenterPixel() {
		return nativeLayeredTerrainSnapshot == null
			? LEGACY_MINIMAP_LOCAL_CENTER_PIXEL
			: NATIVE_MINIMAP_LOCAL_CENTER_PIXEL;
	}

	public boolean isNativeTerrainAuthorityOnlyActive() {
		return nativeTerrainAuthorityOnlyActive;
	}

	@FunctionalInterface
	public interface SurfaceMeshWorker {
		byte[] build(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs,
			boolean customSprites, boolean gameplay);
	}

	private static volatile SurfaceMeshWorker browserSurfaceMeshWorker;
	private static volatile SurfaceDrawWordWorker browserSurfaceDrawWordWorker;
	private static volatile SurfaceDrawWordWorker browserSurfaceCompatibilityWordWorker;
	private static volatile SurfaceGameplayWordWorker browserSurfaceGameplayWordWorker;
	private static final int SURFACE_GAMEPLAY_WORD_MAGIC = 0x52534701;
	private static final int SURFACE_GAMEPLAY_MAX_BYTES = 24 * 1024 * 1024;

	@FunctionalInterface
	public interface SurfaceDrawWordWorker {
		int[] build(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs, boolean customSprites);
	}

	@FunctionalInterface
	public interface SurfaceGameplayWordWorker {
		int[] build(byte[] source, int offsetX, int offsetZ, boolean includeRoofs, boolean customSprites);
	}

	public static void installSurfaceGameplayWordWorker(SurfaceGameplayWordWorker worker) {
		browserSurfaceGameplayWordWorker = worker;
	}

	public static void installSurfaceDrawWordWorker(SurfaceDrawWordWorker worker) { browserSurfaceDrawWordWorker = worker; }

	public static void installSurfaceCompatibilityWordWorker(SurfaceDrawWordWorker worker) {
		browserSurfaceCompatibilityWordWorker = worker;
	}

	public static void installSurfaceMeshWorker(SurfaceMeshWorker worker) {
		browserSurfaceMeshWorker = worker;
	}

	/** Entry point for the separate renderer VM. It has the same archive definitions and no game session. */
	public byte[] buildSurfaceMeshPacket(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs)
		throws IOException {
		return buildSurfaceMeshPacket(source, offsetX, offsetZ, dx, dz, includeRoofs, null);
	}

	public byte[] buildSurfaceMeshPacket(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs,
		java.util.function.Consumer<Renderer3DWorldChunkFrame.ChunkMesh> prepareDrawInputs) throws IOException {
		Renderer3DWorldChunkFrame.ChunkMesh[] meshes = buildSurfaceDrawProducts(source, offsetX, offsetZ, dx, dz, includeRoofs, true, prepareDrawInputs);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
			output.writeObject(meshes[0]);
			output.writeObject(meshes[1]);
		}
		return bytes.toByteArray();
	}

	public int[] buildSurfaceDrawWordPacket(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs,
		java.util.function.Consumer<Renderer3DWorldChunkFrame.ChunkMesh> prepareDrawInputs) throws IOException {
		return buildSurfaceDrawWordPacket(source, offsetX, offsetZ, dx, dz, includeRoofs, true, prepareDrawInputs);
	}

	public int[] buildSurfaceDrawWordPacket(byte[] source, int offsetX, int offsetZ, int dx, int dz, boolean includeRoofs,
		boolean includeFixed, java.util.function.Consumer<Renderer3DWorldChunkFrame.ChunkMesh> prepareDrawInputs) throws IOException {
		Renderer3DWorldChunkFrame.ChunkMesh[] meshes = buildSurfaceDrawProducts(source, offsetX, offsetZ, dx, dz, includeRoofs, includeFixed, prepareDrawInputs);
		int[] fixed = meshes[0] == null ? new int[0] : meshes[0].writeDetachedTerrainWords();
		int[] compatibility = meshes[1] == null ? new int[0] : meshes[1].writeDetachedTerrainWords();
		if ((meshes[0] != null && fixed.length == 0) || (meshes[1] != null && compatibility.length == 0)) return new int[0];
		int[] words = new int[2 + fixed.length + compatibility.length];
		words[0] = fixed.length;
		words[1] = compatibility.length;
		System.arraycopy(fixed, 0, words, 2, fixed.length);
		System.arraycopy(compatibility, 0, words, 2 + fixed.length, compatibility.length);
		return words;
	}

	private Renderer3DWorldChunkFrame.ChunkMesh[] buildSurfaceDrawProducts(byte[] source, int offsetX, int offsetZ, int dx,
		int dz, boolean includeRoofs, boolean includeFixed,
		java.util.function.Consumer<Renderer3DWorldChunkFrame.ChunkMesh> prepareDrawInputs) throws IOException {
		NativeLayeredTerrainSnapshot terrain = NativeLayeredTerrainSnapshot.readSurfaceWorkerSource(source);
		int x = worldTileToSection(Math.addExact(Math.multiplyExact(terrain.getCurrentChunkX(), SECTION_SIZE), offsetX));
		int z = worldTileToSection(Math.addExact(Math.multiplyExact(terrain.getCurrentChunkY(), SECTION_SIZE), offsetZ));
		WorldGpuChunkMesh geometry = buildPresentationGeometry(0, x, z, terrain, offsetX, offsetZ, includeRoofs, false, null);
		Renderer3DWorldChunkFrame.ChunkMesh fixed = includeFixed ? geometry.toRenderer3DFixedSurfaceCell() : null;
		if (fixed != null && prepareDrawInputs != null) prepareDrawInputs.accept(fixed);
		return new Renderer3DWorldChunkFrame.ChunkMesh[]{fixed, geometry.toRenderer3DWorldPresentationCell(dx, dz)};
	}

	static Renderer3DWorldChunkFrame.ChunkMesh[] readSurfaceDrawWords(int[] words, int x, int z) {
		if (words.length < 2 || words[0] < 0 || words[1] < 0 || words.length != 2L + words[0] + words[1]) {
			throw new IllegalStateException("Detached terrain draw packet lengths");
		}
		return new Renderer3DWorldChunkFrame.ChunkMesh[]{
			words[0] == 0 ? null : Renderer3DWorldChunkFrame.ChunkMesh.readDetachedTerrainWords(words, 2, words[0], x, z),
			words[1] == 0 ? null : Renderer3DWorldChunkFrame.ChunkMesh.readDetachedTerrainWords(words, 2 + words[0], words[1], x, z)
		};
	}

	/** The detached browser VM prepares the exact same collision, minimap and pick models as native play. */
	public byte[] buildSurfaceGameplayPacket(byte[] source, int offsetX, int offsetZ, boolean includeRoofs) throws IOException {
		NativeLayeredTerrainSnapshot terrain = NativeLayeredTerrainSnapshot.readSurfaceWorkerSource(source);
		NativeWorldModelPrebuild product = prebuildNativeWorldModelProduct(terrain, offsetX, offsetZ,
			0L, includeRoofs, null, true, null);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
			output.writeUTF(terrain.scopeIdentity());
			output.writeBoolean(includeRoofs);
			output.writeObject(product.drawMesh);
			product.localTerrain.writeProduct(output);
		}
		return bytes.toByteArray();
	}

	public int[] buildSurfaceGameplayWordPacket(byte[] source, int offsetX, int offsetZ, boolean includeRoofs) throws IOException {
		NativeLayeredTerrainSnapshot terrain = NativeLayeredTerrainSnapshot.readSurfaceWorkerSource(source);
		NativeWorldModelPrebuild product = prebuildNativeWorldModelProduct(terrain, offsetX, offsetZ,
			0L, includeRoofs, null, true, null);
		if (product.drawMesh == null || product.localTerrain == null) return new int[0];
		int[] mesh = product.drawMesh.writeDetachedTerrainWords();
		if (mesh.length == 0) return new int[0];
		int[] local = product.localTerrain.writeWordProduct();
		String scope = terrain.scopeIdentity();
		long size = 5L + scope.length() + mesh.length + local.length;
		if (size > SURFACE_GAMEPLAY_MAX_BYTES / Integer.BYTES) return new int[0];
		int[] words = new int[(int) size];
		words[0] = SURFACE_GAMEPLAY_WORD_MAGIC;
		words[1] = scope.length();
		words[2] = includeRoofs ? 1 : 0;
		words[3] = mesh.length;
		words[4] = local.length;
		for (int i = 0; i < scope.length(); i++) words[5 + i] = scope.charAt(i);
		int at = 5 + scope.length();
		System.arraycopy(mesh, 0, words, at, mesh.length);
		System.arraycopy(local, 0, words, at + mesh.length, local.length);
		return words;
	}

	static PreparedLocalTerrain readSurfaceGameplayWords(int[] words, String scope, long revision,
		int x, int z, boolean includeRoofs) throws IOException {
		return readSurfaceGameplayWords(words, scope, revision, x, z, includeRoofs, true);
	}

	private static PreparedLocalTerrain readSurfaceGameplayWords(int[] words, String scope, long revision,
		int x, int z, boolean includeRoofs, boolean includeMinimap) throws IOException {
		if (words.length < 5 || words.length > SURFACE_GAMEPLAY_MAX_BYTES / Integer.BYTES
			|| words[0] != SURFACE_GAMEPLAY_WORD_MAGIC || words[1] != scope.length() || words[2] != (includeRoofs ? 1 : 0)
			|| words[3] <= 0 || words[4] <= 0 || words.length != 5L + words[1] + words[3] + words[4]) {
			throw new IOException("Surface gameplay word envelope");
		}
		for (int i = 0; i < scope.length(); i++) {
			if (words[5 + i] != scope.charAt(i)) throw new IOException("Surface gameplay product source changed");
		}
		int meshStart = 5 + words[1];
		Renderer3DWorldChunkFrame.ChunkMesh mesh = Renderer3DWorldChunkFrame.ChunkMesh.readDetachedTerrainWords(
			words, meshStart, words[3], x, z);
		PreparedLocalTerrain ready = PreparedLocalTerrain.readWordProduct(words, meshStart + words[3], words.length,
			scope, revision, x, z, includeRoofs, includeMinimap);
		ready.detachedDrawMesh = mesh;
		return ready;
	}

	private NativeWorldModelPrebuild prepareDetachedSurfaceGameplay(NativeLayeredTerrainSnapshot terrain,
		int offsetX, int offsetZ, long revision, boolean includeRoofs, IncomingSurfaceCollision incoming) {
		SurfaceMeshWorker worker = browserSurfaceMeshWorker;
		if (worker == null) return null;
		boolean traceReply = SurfaceSceneryMeshPreparation.isTracing();
		long startedAt = traceReply ? System.currentTimeMillis() : 0L;
		long started = System.nanoTime();
		int logicalX = terrain.getCurrentChunkX(), logicalZ = terrain.getCurrentChunkY();
		int x = worldTileToSection(Math.addExact(Math.multiplyExact(logicalX, SECTION_SIZE), offsetX));
		int z = worldTileToSection(Math.addExact(Math.multiplyExact(logicalZ, SECTION_SIZE), offsetZ));
		try {
			byte[] source = terrain.surfaceWorkerSource(logicalX, logicalZ);
			SurfaceGameplayWordWorker wordWorker = browserSurfaceGameplayWordWorker;
			if (wordWorker != null) {
				int[] words = wordWorker.build(source, offsetX, offsetZ, includeRoofs, Config.S_WANT_CUSTOM_SPRITES);
				long receivedAt = traceReply ? System.nanoTime() : 0L;
				if (words != null && words.length != 0) {
					try {
						PreparedLocalTerrain ready = readSurfaceGameplayWords(words, terrain.scopeIdentity(), revision, x, z,
							includeRoofs, minimapEnabled);
						acceptedSurfaceGameplayWordReplies++;
						if (incoming != null) offerIncomingCollision(incoming, x, z, ready.collision);
						if (traceReply) SurfaceSceneryMeshPreparation.traceTerrainReply("terrain-gameplay-words", startedAt, x, z,
							words.length * Integer.BYTES, receivedAt - started, System.nanoTime() - receivedAt, false);
						return new NativeWorldModelPrebuild(false, System.nanoTime() - started, ready.detachedDrawMesh, ready);
					} catch (IOException | IllegalStateException invalid) {
						System.err.println("Could not accept detached surface gameplay words: " + invalid);
					}
				}
			}
			byte[] bytes = worker.build(source, offsetX, offsetZ, 0, 0, includeRoofs, Config.S_WANT_CUSTOM_SPRITES, true);
			long receivedAt = traceReply ? System.nanoTime() : 0L;
			if (bytes == null) return null;
			try (ObjectInputStream input = openSurfaceProduct(bytes, SURFACE_GAMEPLAY_MAX_BYTES)) {
				if (!terrain.scopeIdentity().equals(input.readUTF()) || includeRoofs != input.readBoolean()) {
					throw new IOException("Surface gameplay product source changed");
				}
				Renderer3DWorldChunkFrame.ChunkMesh mesh = readSurfaceMesh(input, x, z);
				if (mesh == null) throw new IOException("Surface gameplay product has no query geometry");
				PreparedLocalTerrain ready = PreparedLocalTerrain.readProduct(input, terrain.scopeIdentity(), revision, x, z,
					includeRoofs, minimapEnabled);
				if (input.read() != -1) throw new IOException("Trailing surface gameplay product");
				ready.detachedDrawMesh = mesh;
				if (incoming != null) offerIncomingCollision(incoming, x, z, ready.collision);
				if (traceReply) SurfaceSceneryMeshPreparation.traceTerrainReply("terrain-gameplay", startedAt, x, z,
					bytes.length, receivedAt - started, System.nanoTime() - receivedAt, false);
				return new NativeWorldModelPrebuild(false, System.nanoTime() - started, mesh, ready);
			}
		} catch (IOException | ClassNotFoundException | IllegalStateException invalid) {
			System.err.println("Could not accept detached surface gameplay product: " + invalid);
			return null;
		}
	}

	private static Renderer3DWorldChunkFrame.ChunkMesh[] readSurfaceMeshPacket(byte[] bytes, int x, int z) throws IOException {
		try (ObjectInputStream input = openSurfaceProduct(bytes, 8 * 1024 * 1024)) {
			return new Renderer3DWorldChunkFrame.ChunkMesh[]{readSurfaceMesh(input, x, z), readSurfaceMesh(input, x, z)};
		} catch (ClassNotFoundException invalid) {
			throw new IOException("Surface mesh type mismatch", invalid);
		}
	}

	static ObjectInputStream openSurfaceProduct(byte[] bytes, int limit) throws IOException {
		if (bytes.length > limit) throw new IOException("Surface product size " + bytes.length);
		return new ObjectInputStream(new ByteArrayInputStream(bytes)) {
			@Override protected Class<?> resolveClass(ObjectStreamClass descriptor)
				throws IOException, ClassNotFoundException {
				String type = descriptor.getName();
				if (type.equals(Renderer3DWorldChunkFrame.ChunkMesh.class.getName())
					|| type.equals("java.lang.Enum") || type.equals("[I") || type.equals("[J") || type.equals("[F") || type.equals("[B")
					|| type.equals("[L" + Renderer3DModelKind.class.getName() + ";") || type.equals(Renderer3DModelKind.class.getName())
					|| type.equals("[L" + Renderer3DMaterialFamily.class.getName() + ";") || type.equals(Renderer3DMaterialFamily.class.getName())
					|| type.equals(Renderer3DWorldChunkFrame.ShadowCaster.class.getName())
					|| type.equals(Renderer3DWorldChunkFrame.GlowEmitter.class.getName())
					|| type.equals("[L" + Renderer3DWorldChunkFrame.ShadowCaster.class.getName() + ";")
					|| type.equals("[L" + Renderer3DWorldChunkFrame.GlowEmitter.class.getName() + ";")) return super.resolveClass(descriptor);
				throw new IOException("Unexpected surface mesh type");
			}
		};
	}

	static Renderer3DWorldChunkFrame.ChunkMesh readSurfaceMesh(ObjectInputStream input, int x, int z)
		throws IOException, ClassNotFoundException {
		Renderer3DWorldChunkFrame.ChunkMesh mesh = (Renderer3DWorldChunkFrame.ChunkMesh) input.readObject();
		if (mesh != null && (mesh.getPlane() != 0 || mesh.getCenterSectionX() != x || mesh.getCenterSectionY() != z)) {
			throw new IOException("Surface mesh coordinate mismatch");
		}
		return mesh;
	}

	private WorldGpuChunkMesh buildPresentationGeometry(int plane, int x, int z, NativeLayeredTerrainSnapshot terrain,
		int offsetX, int offsetZ, boolean includeRoofs, boolean terrainOnly, TerrainPredictionSlice slice) {
		CpuSectionWindow window = buildNativeLayeredCpuSectionWindow(plane, x, z, terrain, offsetX, offsetZ);
		if (slice != null) slice.checkpoint();
		TerrainModelInput faces = buildTerrainModelInput(plane, x, z, window.sectors, slice);
		if (slice != null) slice.checkpoint();
		WallModelInput walls = new WallModelInput(new WallSegmentInput[0]);
		RoofModelInput roofs = null;
		if (!terrainOnly) {
			walls = buildWallModelInput(window.sectors);
			faces = applyWallEndpointShadows(faces, walls);
			roofs = buildRoofModelInput(window.sectors);
			if (slice != null) slice.checkpoint();
		}
		return buildWorldGpuChunkMesh(plane, x, z, faces, walls, roofs, includeRoofs && !terrainOnly, false, slice);
	}

	private NativeLayeredTerrainHaloPrebuildResult
		buildNativeLayeredTerrainHalo(
			NativeLayeredTerrainSnapshot activeTerrain,
			NativeLayeredTerrainSnapshot haloTerrain,
			String receivedHaloScopeIdentity,
			int receivedProtocolVersion,
			String activeScopeIdentity,
			int worldOffsetX,
			int worldOffsetZ,
			long sourceRevision,
			boolean includeRoofGeometry,
			Renderer3DWorldChunkFrame reusableChunks) {
		return buildNativeLayeredTerrainHalo(activeTerrain, haloTerrain, receivedHaloScopeIdentity,
			receivedProtocolVersion, activeScopeIdentity, worldOffsetX, worldOffsetZ, sourceRevision,
			includeRoofGeometry, reusableChunks, null);
	}

	private NativeLayeredTerrainHaloPrebuildResult
		buildNativeLayeredTerrainHalo(
			NativeLayeredTerrainSnapshot activeTerrain,
			NativeLayeredTerrainSnapshot haloTerrain,
			String receivedHaloScopeIdentity,
			int receivedProtocolVersion,
			String activeScopeIdentity,
			int worldOffsetX,
			int worldOffsetZ,
			long sourceRevision,
			boolean includeRoofGeometry,
			Renderer3DWorldChunkFrame reusableChunks, SurfaceDrawPreparation drawPreparation) {
		long buildStart = System.nanoTime();
        WholeOverworldRamRegistry.Provider ram=WholeOverworldRamRegistry.forCaptured(haloTerrain,worldOffsetX,worldOffsetZ,includeRoofGeometry);
        if(ram!=null){
            int sx=haloTerrain.getCurrentChunkX(),sy=haloTerrain.getCurrentChunkY();
            WholeRamBasis basis=new WholeRamBasis(worldOffsetX,worldOffsetZ);
            Renderer3DWorldChunkFrame query=ram.queryFrame(this,sx,sy,worldOffsetX,worldOffsetZ);List<Renderer3DWorldChunkFrame.ChunkMesh> cells=query.getChunks();ram.avoidedBuild();
            return new NativeLayeredTerrainHaloPrebuildResult(activeScopeIdentity,receivedHaloScopeIdentity,receivedProtocolVersion,sourceRevision,worldOffsetX,worldOffsetZ,0,basis.carrierX(sx),basis.carrierZ(sy),includeRoofGeometry,cells,cells,null,null,null,query.getTotalTriangleCount(),true,cells.size(),0,"whole-ram query-ready","whole-ram immutable query cells",System.nanoTime()-buildStart);
        }
		int logicalCenterX = Math.multiplyExact(
			haloTerrain.getCurrentChunkX(), SECTION_SIZE);
		int logicalCenterZ = Math.multiplyExact(
			haloTerrain.getCurrentChunkY(), SECTION_SIZE);
		int activeSectionX = worldTileToSection(
			Math.addExact(logicalCenterX, worldOffsetX));
		int activeSectionY = worldTileToSection(
			Math.addExact(logicalCenterZ, worldOffsetZ));
		int plane = nativeLayeredPresentationPlane(haloTerrain);
		boolean terrainOnly =
			receivedProtocolVersion
				== NativeLayeredTerrainSnapshot
					.SYMMETRIC_RESIDENCY_PROTOCOL_VERSION;
		boolean predicted =
			!matchesActiveHalo(activeTerrain, haloTerrain);
		SurfaceTerrainDrawField previousFixed = fixedSurfaceDraw;
		SurfaceTerrainDrawField fixedDraw = FIXED_SURFACE_DRAW && !terrainOnly && plane == 0
			&& haloTerrain.getLevel() == 0 && "global".equals(haloTerrain.getWorldSpace())
			&& haloTerrain.getPresentationChunkSize() == SECTION_SIZE && !WorldEditorBuildSettings.isEnabled()
			&& !hasWholeOverworldTerrainPatches()
			&& Math.floorMod(worldOffsetX, SECTION_SIZE) == 0 && Math.floorMod(worldOffsetZ, SECTION_SIZE) == 0
			? new SurfaceTerrainDrawField(haloTerrain, activeSectionX, activeSectionY, includeRoofGeometry) : null;
		// A cold floor return can still need a halo. Yield between build steps so that
		// the browser can render the authoritative floor and process its input while
		// the surrounding terrain is being prepared.
		boolean paceHalo = predicted || orsc.BrowserWorldStreaming.enabled();
		TerrainPredictionSlice slice = paceHalo && PACE_BROWSER_TERRAIN_PREDICTION ? new TerrainPredictionSlice() : null;
		int predictedRebaseX = predicted
			? Math.multiplyExact(
				activeTerrain.getCurrentChunkX()
					- haloTerrain.getCurrentChunkX(),
				SECTION_SIZE * 128)
			: 0;
		int predictedRebaseZ = predicted
			? Math.multiplyExact(
				activeTerrain.getCurrentChunkY()
					- haloTerrain.getCurrentChunkY(),
				SECTION_SIZE * 128)
			: 0;
		NativeLayeredTerrainSnapshot activeProductTerrain =
			predicted
				? haloTerrain.toAtomicActivationInnerWindow()
				: activeTerrain;
		IncomingSurfaceCollision incomingCollision = incomingSurfaceCollision != null && predicted && !terrainOnly
			&& plane == 0 && "global".equals(haloTerrain.getWorldSpace())
			? new IncomingSurfaceCollision(activeTerrain, sourceRevision, worldOffsetX, worldOffsetZ) : null;
		boolean prepareLocal = PREPARE_BROWSER_LOCAL_TERRAIN && predicted && !terrainOnly && plane == 0
			&& haloTerrain.getLevel() == 0 && "global".equals(haloTerrain.getWorldSpace());
		long preparationRevision = predicted ? Math.addExact(sourceRevision, 1L) : sourceRevision;
		NativeWorldModelPrebuild activePrebuild = prepareLocal && drawPreparation != null && fixedDraw != null
			? prepareDetachedSurfaceGameplay(activeProductTerrain, worldOffsetX, worldOffsetZ, preparationRevision,
				includeRoofGeometry, incomingCollision) : null;
		if (activePrebuild == null && (terrainOnly || predicted)) {
			activePrebuild = prebuildNativeWorldModelProduct(activeProductTerrain, worldOffsetX, worldOffsetZ,
				preparationRevision, includeRoofGeometry, slice, prepareLocal, incomingCollision);
		}
		int sourceOuterSectors = 0;
		StringBuilder cellDiagnostics = new StringBuilder();
		for (int deltaX = -2; deltaX <= 2; deltaX++) {
			for (int deltaY = -2; deltaY <= 2; deltaY++) {
				if (Math.max(Math.abs(deltaX), Math.abs(deltaY)) != 2) {
					continue;
				}
				boolean available = haloTerrain.isChunkAvailable(
					haloTerrain.getCurrentChunkX() + deltaX,
					haloTerrain.getCurrentChunkY() + deltaY);
				if (available) {
					sourceOuterSectors++;
				}
				cellDiagnostics.append(
					cellDiagnostics.length() == 0 ? "" : ";")
					.append(deltaX).append(',').append(deltaY)
					.append(":src=").append(available ? 1 : 0);
			}
		}
		List<Renderer3DWorldChunkFrame.ChunkMesh> outerChunks =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(16);
		List<Renderer3DWorldChunkFrame.ChunkMesh> retentionChunks =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(24);
		int triangles = 0;
		int terrainTriangles = 0;
		int wallTriangles = 0;
		int roofTriangles = 0;
		int zeroTerrainCells = 0;
		int reusedCells = 0;
		int builtCells = 0;
		StringBuilder meshDiagnostics = new StringBuilder();
		boolean splitDraw = drawPreparation != null && browserSurfaceMeshWorker != null && fixedDraw != null
			&& previousFixed != null && activePrebuild != null && activePrebuild.localTerrain != null;
		int oldCenterX = activeTerrain.getCurrentChunkX(), oldCenterZ = activeTerrain.getCurrentChunkY();
		for (int pass = 0; pass < (splitDraw ? 2 : 1); pass++) {
			for (int deltaX = -2; deltaX <= 2; deltaX++) {
				for (int deltaY = -2; deltaY <= 2; deltaY++) {
					int radius = Math.max(Math.abs(deltaX), Math.abs(deltaY));
					if (radius == 0 && fixedDraw == null) {
						continue;
					}
					int sectionX = Math.addExact(activeSectionX, deltaX);
					int sectionY = Math.addExact(activeSectionY, deltaY);
					boolean enteringDraw = Math.max(Math.abs(haloTerrain.getCurrentChunkX() + deltaX - oldCenterX),
						Math.abs(haloTerrain.getCurrentChunkY() + deltaY - oldCenterZ)) > 2;
					if (splitDraw && enteringDraw != (pass == 1)) continue;
					if (drawPreparation != null && drawPreparation.gameplay.isCancelled()) throw new CancellationException();
					String[] footprint = fixedDraw == null ? null : SurfaceTerrainDrawField.footprint(haloTerrain,
						haloTerrain.getCurrentChunkX() + deltaX, haloTerrain.getCurrentChunkY() + deltaY);
					SurfaceTerrainDrawField.Cell fixedCell = fixedDraw == null ? null
						: fixedDraw.reuse(previousFixed, sectionX, sectionY, footprint);
					Renderer3DWorldChunkFrame.ChunkMesh presentation =
						findReusableNativePresentationChunk(
							reusableChunks, plane, sectionX, sectionY);
					boolean reused = presentation != null;
					if (reused) {
						reusedCells++;
						if (predicted) {
							presentation = presentation.rebasePresentation(
								predictedRebaseX, predictedRebaseZ);
						}
					}
					if (!reused || fixedDraw != null && fixedCell == null) {
						Renderer3DWorldChunkFrame.ChunkMesh[] detached = null;
						SurfaceMeshWorker worker = browserSurfaceMeshWorker;
						boolean compatibilityOnly = fixedCell != null && radius != 0 && !reused;
						SurfaceDrawWordWorker drawWorker = compatibilityOnly
							? browserSurfaceCompatibilityWordWorker : browserSurfaceDrawWordWorker;
						// The structural halo uses the same immutable mesh inputs after a hard arrival.
						if (worker != null && fixedDraw != null
							&& (fixedCell == null || compatibilityOnly && drawWorker != null)) {
							try {
								boolean traceReply = SurfaceSceneryMeshPreparation.isTracing();
								long startedAt = traceReply ? System.currentTimeMillis() : 0L;
								long began = traceReply ? System.nanoTime() : 0L;
								byte[] source = haloTerrain.surfaceWorkerSource(haloTerrain.getCurrentChunkX() + deltaX,
									haloTerrain.getCurrentChunkY() + deltaY);
								boolean compatibility = radius != 0 && !reused;
								if (drawWorker != null) {
									int[] words = drawWorker.build(source, worldOffsetX, worldOffsetZ, compatibility ? deltaX : 0,
										compatibility ? deltaY : 0, includeRoofGeometry, Config.S_WANT_CUSTOM_SPRITES);
									if (words != null && words.length != 0 && (!compatibilityOnly || words[0] == 0)) {
										long receivedAt = traceReply ? System.nanoTime() : 0L;
										try {
											detached = readSurfaceDrawWords(words, sectionX, sectionY);
										} catch (IllegalStateException invalidWords) {
											detached = null;
										}
										if (detached != null) {
											acceptedSurfaceTerrainWordReplies++;
											if (compatibilityOnly) acceptedSurfaceCompatibilityReplies++;
										}
										if (traceReply) SurfaceSceneryMeshPreparation.traceTerrainReply("terrain-words", startedAt, sectionX,
											sectionY, words.length * 4, receivedAt - began, System.nanoTime() - receivedAt, compatibility);
									}
								}
								byte[] result = detached == null && !compatibilityOnly ? worker.build(source, worldOffsetX, worldOffsetZ, deltaX, deltaY,
									includeRoofGeometry, Config.S_WANT_CUSTOM_SPRITES, false) : null;
								if (result != null) {
									long receivedAt = traceReply ? System.nanoTime() : 0L;
									detached = readSurfaceMeshPacket(result, sectionX, sectionY);
									if (traceReply) SurfaceSceneryMeshPreparation.traceTerrainReply("terrain-draw", startedAt, sectionX,
										sectionY, result.length, receivedAt - began, System.nanoTime() - receivedAt, compatibility);
								}
							} catch (IOException invalid) {
								throw new IllegalStateException("Invalid detached surface mesh", invalid);
							}
						}
						WorldGpuChunkMesh mesh = detached == null
							? buildPresentationGeometry(plane, sectionX, sectionY, haloTerrain,
								worldOffsetX, worldOffsetZ, includeRoofGeometry, terrainOnly, slice) : null;
						if (radius != 0 && !reused) {
							if (compatibilityOnly && detached == null) localSurfaceCompatibilityBuilds++;
							presentation = detached == null ? mesh.toRenderer3DWorldPresentationCell(deltaX, deltaY) : detached[1];
							builtCells++;
						}
						if (fixedDraw != null && fixedCell == null) {
							fixedCell = new SurfaceTerrainDrawField.Cell(footprint, detached == null ? mesh.toRenderer3DFixedSurfaceCell() : detached[0]);
						}
						if (slice != null) slice.checkpoint();
					}
					if (fixedDraw != null) {
						Renderer3DWorldChunkFrame.ChunkMesh draw = fixedDraw.add(sectionX, sectionY, fixedCell);
						if (drawPreparation != null && draw != null && enteringDraw) {
							drawPreparation.add(draw);
							if (splitDraw) drawPreparation.visible = fixedDraw.snapshot(haloTerrain);
						}
					}
					if (radius == 0) continue;
					if (presentation != null) {
						retentionChunks.add(presentation);
					}
					if (radius != 2) {
						continue;
					}
					meshDiagnostics.append(
						meshDiagnostics.length() == 0 ? "" : ";")
						.append(deltaX).append(',').append(deltaY)
						.append(reused ? ":reuse=1" : ":build=1");
					if (presentation != null) {
						outerChunks.add(presentation);
						triangles += presentation.getTriangleCount();
						terrainTriangles +=
							presentation.getTerrainTriangles();
						wallTriangles += presentation.getWallTriangles();
						roofTriangles += presentation.getRoofTriangles();
						if (presentation.getTerrainTriangles() == 0) {
							zeroTerrainCells++;
						}
						meshDiagnostics.append(":mesh=1:t=")
							.append(presentation.getTerrainTriangles())
							.append(":w=")
							.append(presentation.getWallTriangles())
							.append(":r=")
							.append(presentation.getRoofTriangles());
					} else {
						zeroTerrainCells++;
						meshDiagnostics.append(":mesh=0:t=0:w=0:r=0");
					}
				}
			}
			if (splitDraw && pass == 0) {
				// Adjacent centers share all nine new gameplay cells with the old 5x5 draw field.
				// The cells outside that overlap have no effect on activation or input.
				drawPreparation.publishGameplay(new NativeLayeredTerrainHaloPrebuildResult(
					activeScopeIdentity, receivedHaloScopeIdentity, receivedProtocolVersion, sourceRevision,
					worldOffsetX, worldOffsetZ, plane, activeSectionX, activeSectionY, includeRoofGeometry,
					outerChunks, retentionChunks, activePrebuild.drawMesh, activePrebuild.localTerrain,
					fixedDraw.snapshot(haloTerrain), triangles, activePrebuild.productCacheHit, reusedCells, builtCells,
					"halo gameplay-ready; optional terrain pending", "", System.nanoTime() - buildStart));
			}
		}
		return new NativeLayeredTerrainHaloPrebuildResult(
			activeScopeIdentity,
			receivedHaloScopeIdentity,
			receivedProtocolVersion,
			sourceRevision,
			worldOffsetX,
			worldOffsetZ,
			plane,
			activeSectionX,
			activeSectionY,
			includeRoofGeometry,
			outerChunks,
			retentionChunks,
			activePrebuild == null ? null : activePrebuild.drawMesh,
			activePrebuild == null ? null : activePrebuild.localTerrain,
			fixedDraw,
			triangles,
			activePrebuild != null && activePrebuild.productCacheHit,
			reusedCells,
			builtCells,
			"halo detail=" + (terrainOnly ? "terrain-ready" : "structure")
				+ " src=" + sourceOuterSectors
				+ "/16 mesh=" + outerChunks.size() + "/16 zeroTerrain="
				+ zeroTerrainCells + " triangles=" + terrainTriangles
				+ "/" + wallTriangles + "/" + roofTriangles
				+ " cells=reused:" + reusedCells
				+ "/built:" + builtCells
				+ (activePrebuild != null
					? " activeProduct="
						+ (activePrebuild.productCacheHit
							? "hit" : "built")
						+ " activeProductMs="
						+ formatMillis(activePrebuild.elapsedNanos)
					: ""),
			cellDiagnostics.append('|').append(meshDiagnostics).toString(),
			System.nanoTime() - buildStart);
	}

	private static Renderer3DWorldChunkFrame.ChunkMesh
		findReusableNativePresentationChunk(
			Renderer3DWorldChunkFrame reusableChunks,
			int plane,
			int sectionX,
			int sectionY) {
		if (reusableChunks == null) {
			return null;
		}
		for (Renderer3DWorldChunkFrame.ChunkMesh chunk
				: reusableChunks.getChunks()) {
			if (chunk.getPlane() == plane
				&& chunk.getCenterSectionX() == sectionX
				&& chunk.getCenterSectionY() == sectionY) {
				return chunk;
			}
		}
		return null;
	}

	private NativeWorldModelPrebuild prebuildNativeWorldModelProduct(
		NativeLayeredTerrainSnapshot terrain,
		int worldOffsetX,
		int worldOffsetZ,
		long terrainRevision,
		boolean includeRoofGeometry) {
		return prebuildNativeWorldModelProduct(terrain, worldOffsetX, worldOffsetZ, terrainRevision, includeRoofGeometry, null, false, null);
	}

	private NativeWorldModelPrebuild prebuildNativeWorldModelProduct(
		NativeLayeredTerrainSnapshot terrain, int worldOffsetX, int worldOffsetZ,
		long terrainRevision, boolean includeRoofGeometry, TerrainPredictionSlice slice, boolean prepareLocal,
		IncomingSurfaceCollision incomingCollision) {
		long buildStart = System.nanoTime();
        WholeOverworldRamRegistry.Provider ram=WholeOverworldRamRegistry.forCaptured(terrain,worldOffsetX,worldOffsetZ,includeRoofGeometry);
        if(ram!=null){ram.avoidedBuild();return new NativeWorldModelPrebuild(true,System.nanoTime()-buildStart,null,null);}
		int sectionX = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				terrain.getCurrentChunkX(), SECTION_SIZE),
			worldOffsetX));
		int sectionY = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				terrain.getCurrentChunkY(), SECTION_SIZE),
			worldOffsetZ));
		int plane = nativeLayeredPresentationPlane(terrain);
		String windowKey = sectionWindowKey(
			plane,
			sectionX,
			sectionY,
			terrainRevision,
			terrain,
			worldOffsetX,
			worldOffsetZ);
		CpuSectionWindow window;
		synchronized (cpuSectionWindowCacheLock) {
			window = cpuSectionWindowCache.get(windowKey);
		}
		if (window == null) {
			window = buildNativeLayeredCpuSectionWindow(
				plane,
				sectionX,
				sectionY,
				terrain,
				worldOffsetX,
				worldOffsetZ);
			synchronized (cpuSectionWindowCacheLock) {
				CpuSectionWindow cached =
					cpuSectionWindowCache.get(windowKey);
				if (cached == null) {
					cpuSectionWindowCache.put(windowKey, window);
				} else {
					window = cached;
				}
			}
		}

		String productKey = worldModelProductKey(
			plane,
			sectionX,
			sectionY,
			includeRoofGeometry,
			terrainRevision,
			terrain,
			worldOffsetX,
			worldOffsetZ);
		WorldModelProduct product;
		boolean productCacheHit;
		synchronized (worldModelProductCacheLock) {
			product = worldModelProductCache.get(productKey);
		}
		productCacheHit = product != null
			&& product.hasTerrainIfNeeded(true);
		if (!productCacheHit) {
			if (slice != null) slice.checkpoint();
			TerrainModelInput terrainInput =
				buildTerrainModelInput(
					plane,
					sectionX,
					sectionY,
					window.sectors, slice);
			if (slice != null) slice.checkpoint();
			WallModelInput wallInput =
				buildWallModelInput(window.sectors);
			if (incomingCollision != null) offerIncomingCollision(incomingCollision, sectionX, sectionY, terrainInput, wallInput);
			terrainInput =
				applyWallEndpointShadows(terrainInput, wallInput);
			RoofModelInput roofInput =
				buildRoofModelInput(window.sectors);
			if (slice != null) slice.checkpoint();
			WorldModelProduct built = new WorldModelProduct(
				terrainInput,
				wallInput,
				roofInput,
				buildWorldGpuChunkMesh(
					plane,
					sectionX,
					sectionY,
					terrainInput,
					wallInput,
					roofInput,
					includeRoofGeometry, true, slice));
			synchronized (worldModelProductCacheLock) {
				WorldModelProduct cached =
					worldModelProductCache.get(productKey);
				if (cached == null
					|| !cached.hasTerrainIfNeeded(true)) {
					worldModelProductCache.put(productKey, built);
					product = built;
				} else {
					product = cached;
					productCacheHit = true;
				}
			}
		} else if (incomingCollision != null) {
			offerIncomingCollision(incomingCollision, sectionX, sectionY, product.terrainInput, product.wallInput);
		}
		if (slice != null) slice.checkpoint();
		Renderer3DWorldChunkFrame.ChunkMesh drawMesh = prepareRenderer3DWorldChunkMesh(product, true);
		PreparedLocalTerrain localTerrain = prepareLocal ? prepareLocalTerrain(terrain.scopeIdentity(), terrainRevision,
			sectionX, sectionY, includeRoofGeometry, window, product, slice) : null;
		return new NativeWorldModelPrebuild(
			productCacheHit,
			System.nanoTime() - buildStart,
			drawMesh,
			localTerrain);
	}

	private void offerIncomingCollision(IncomingSurfaceCollision incoming, int sectionX, int sectionZ,
		TerrainModelInput terrainInput, WallModelInput wallInput) {
		int[][] staticFlags = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
		for (TerrainTileFaceInput face : terrainInput.tileFaces) applyTerrainFaceCollision(staticFlags, face);
		for (WallSegmentInput segment : wallInput.segments) {
			if (Objects.requireNonNull(EntityHandler.getDoorDef(segment.wallID)).getDoorType() != 0) {
				applyWallSegmentCollision(staticFlags, segment);
			}
		}
		offerIncomingCollision(incoming, sectionX, sectionZ, staticFlags);
	}

	private void offerIncomingCollision(IncomingSurfaceCollision incoming, int sectionX, int sectionZ, int[][] staticFlags) {
		incoming.cells = SurfaceCollisionCells.prepare(sectionToLocalBaseTile(sectionX) - incoming.offsetX,
			sectionToLocalBaseTile(sectionZ) - incoming.offsetZ, staticFlags);
		incomingSurfaceCollision.set(incoming);
	}

	public void publishPendingSurfaceCollision(Future<?> geometry) {
		if (incomingSurfaceCollision == null || incomingSurfaceCollision.get() == null) return;
		IncomingSurfaceCollision incoming = incomingSurfaceCollision.getAndSet(null);
		if (incoming == null || incoming.source != nativeLayeredTerrainSnapshot
			|| incoming.revision != worldEditorTerrainRevision.get()
			|| incoming.offsetX != syntheticDeepFixtureOffsetX || incoming.offsetZ != syntheticDeepFixtureOffsetZ) return;
		String scope = surfaceCollisionScope();
		if (scope != null) {
			int before = surfaceCollision.incomingCells();
			surfaceCollision.stage(scope, incoming.cells);
			if (geometry != null && !geometry.isDone()) earlySurfaceCollisionCells += surfaceCollision.incomingCells() - before;
		}
	}

	private static final class IncomingSurfaceCollision {
		private final NativeLayeredTerrainSnapshot source;
		private final long revision;
		private final int offsetX, offsetZ;
		private SurfaceCollisionCells.Prepared cells;

		private IncomingSurfaceCollision(NativeLayeredTerrainSnapshot source, long revision, int offsetX, int offsetZ) {
			this.source = source;
			this.revision = revision;
			this.offsetX = offsetX;
			this.offsetZ = offsetZ;
		}
	}

	private PreparedLocalTerrain prepareLocalTerrain(String scope, long revision, int sectionX, int sectionY,
		boolean includeRoofs, CpuSectionWindow window, WorldModelProduct product, TerrainPredictionSlice slice) {
		Sector[] tiles = new Sector[ACTIVE_SECTION_COUNT];
		window.copyInto(tiles);
		int[][] collision = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
		NativeMinimapRaster minimap = minimapEnabled ? new NativeMinimapRaster(NATIVE_MINIMAP_FACE_TILE_COUNT) : null;
		// The worker rasterizes palette indices. The render owner resolves each distinct resource once.
		Map<Integer, Integer> colors = minimap != null ? new LinkedHashMap<>() : null;
		int work = 0;
		for (TerrainTileFaceInput face : product.terrainInput.tileFaces) {
			applyTerrainFaceCollision(collision, face);
			if (minimap != null) {
				paintMinimapTile(minimap, face.x, face.z, face.bridge00_11,
					minimapPaletteIndex(colors, face.colorResource), minimapPaletteIndex(colors, face.res01) + 1);
			}
			if (slice != null && (++work & 127) == 0) slice.checkpoint();
		}
		if (minimap != null) {
			for (TerrainOverlayFaceInput face : product.terrainInput.overlayFaces) {
				if (minimap.containsFace(face.x, face.z)) {
					int color = minimapPaletteIndex(colors, face.texture);
					paintMinimapTile(minimap, face.x, face.z, 0, color, color + 1);
				}
			}
		}
		if (slice != null) slice.checkpoint();
		RSModel model = new RSModel(MODEL_BUFFER_CAPACITY, MODEL_BUFFER_CAPACITY, true, true, false, false, true);
		for (WallSegmentInput segment : product.wallInput.segments) {
			emitWallSegmentModel(model, segment);
			if (Objects.requireNonNull(EntityHandler.getDoorDef(segment.wallID)).getDoorType() != 0) {
				applyWallSegmentCollision(collision, segment);
			}
			if (minimap != null) drawWallSegmentMinimap(minimap, segment, PreparedLocalTerrain.WALL_PIXEL);
			if (slice != null && (++work & 127) == 0) slice.checkpoint();
		}
		RSModel[] walls = splitWallModels(model);
		model.resetFaceVertHead(1);
		if (slice != null) slice.checkpoint();
		RSModel[] roofs = new RSModel[MODEL_GRID_COUNT];
		if (includeRoofs) {
			emitRoofFaceProduct(model, product.roofInput);
			roofs = splitRoofModels(model);
		}
		int[] resources = null;
		if (colors != null) {
			resources = new int[colors.size()];
			for (Map.Entry<Integer,Integer> color : colors.entrySet()) {
				resources[(color.getValue() - PreparedLocalTerrain.PALETTE_START) / 2] = color.getKey();
			}
		}
		return new PreparedLocalTerrain(scope, revision, sectionX, sectionY, includeRoofs, tiles, window,
			collision, product.roofInput, minimap == null ? null : minimap.pixels, resources, walls, roofs);
	}

	private static int minimapPaletteIndex(Map<Integer,Integer> colors, int resource) {
		return colors.computeIfAbsent(resource, key -> PreparedLocalTerrain.PALETTE_START + colors.size() * 2);
	}

	private String surfaceCollisionScope() {
		NativeLayeredTerrainSnapshot source = nativeLayeredTerrainSnapshot;
		if (surfaceCollision == null || source == null || source.getLevel() != 0
			|| !"global".equals(source.getWorldSpace()) || WorldEditorBuildSettings.isEnabled()
			|| Math.floorMod(syntheticDeepFixtureOffsetX, SECTION_SIZE) != 0
			|| Math.floorMod(syntheticDeepFixtureOffsetZ, SECTION_SIZE) != 0) return null;
		return source.packageIdentity();
	}

	public int getStagedSurfaceCollisionCells() { return surfaceCollision == null ? 0 : surfaceCollision.incomingCells(); }
	public int getEarlySurfaceCollisionCells() { return earlySurfaceCollisionCells; }

	public void clearIncomingSurfaceScenery() {
		if (surfaceCollision != null) surfaceCollision.clearIncomingScenery();
	}

	public void invalidateIncomingSurfaceScenery(int cellX, int cellZ) {
		if (surfaceCollision != null) surfaceCollision.invalidateIncomingScenery(cellX, cellZ);
	}

	public void publishIncomingSurfaceScenery(int cellX, int cellZ, int revision, List<SurfaceSceneryPlacement> records) {
		if (surfaceCollisionScope() != null) surfaceCollision.publishIncomingScenery(cellX, cellZ, revision, records);
	}

	public int getIncomingSurfaceSceneryRevision(int cellX, int cellZ) {
		return surfaceCollision == null ? 0 : surfaceCollision.incomingSceneryRevision(cellX, cellZ);
	}

	public int getIncomingSurfaceSceneryCount(int cellX, int cellZ) {
		return surfaceCollision == null ? -1 : surfaceCollision.incomingSceneryCount(cellX, cellZ);
	}

	public int getIncomingSurfaceSceneryObjectCount(int x, int z, int id) {
		return surfaceCollision == null ? -1 : surfaceCollision.incomingSceneryObjectCount(x, z, id);
	}

	public int getIncomingSurfaceCollisionFlags(int x, int z) {
		return surfaceCollision == null ? -1 : surfaceCollision.incomingFlags(x, z);
	}

	public static final class SurfaceSceneryPlacement {
		public final int id, x, z, direction, type;

		public SurfaceSceneryPlacement(int id, int x, int z, int direction, int type) {
			this.id = id;
			this.x = x;
			this.z = z;
			this.direction = direction;
			this.type = type;
		}
	}

	public void clearSurfaceCollision() {
		if (surfaceCollision != null) {
			surfaceCollision.clear();
			incomingSurfaceCollision.set(null);
			earlySurfaceCollisionCells = 0;
		}
	}

	private void installSurfaceCollisionView(int sectionX, int sectionZ) {
		if (surfaceCollision == null) return;
		String scope = surfaceCollisionScope();
		if (scope == null) clearSurfaceCollision();
		else surfaceCollision.install(scope, sectionToLocalBaseTile(sectionX) - syntheticDeepFixtureOffsetX,
			sectionToLocalBaseTile(sectionZ) - syntheticDeepFixtureOffsetZ, collisionFlags);
	}

	// A single, one-use street reconstruction. Only immutable CPU inputs cross
	// the floor boundary. Never retain the live collision grid or scene models.
	private volatile StreetReturn streetReturn;

	private static final class StreetReturn {
		final String scope;
		final int offsetX, offsetZ, x, z;
		final long revision;
		final boolean roofs;
		final CpuSectionWindow window;
		final WorldModelProduct product;
		boolean queued;
		volatile PreparedLocalTerrain ready;

		StreetReturn(String scope, int offsetX, int offsetZ, int x, int z, long revision,
				boolean roofs, CpuSectionWindow window, WorldModelProduct product) {
			this.scope = scope;
			this.offsetX = offsetX;
			this.offsetZ = offsetZ;
			this.x = x;
			this.z = z;
			this.revision = revision;
			this.roofs = roofs;
			this.window = window;
			this.product = product;
		}
	}

	private void stageStreetReturn(NativeLayeredTerrainSnapshot next, int offsetX, int offsetZ) {
		StreetReturn previous = streetReturn;
		streetReturn = null;
		NativeLayeredTerrainSnapshot current = nativeLayeredTerrainSnapshot;
		if (current == null || next == null || !orsc.BrowserWorldStreaming.enabled()
				|| !nativeTerrainAuthorityOnlyActive || worldEditorTerrainWasEdited || WorldEditorBuildSettings.isEnabled()
				|| hasWholeOverworldTerrainPatches() || !current.packageIdentity().equals(next.packageIdentity())
				|| !"global".equals(current.getWorldSpace()) || !"global".equals(next.getWorldSpace())) return;
		long revision = worldEditorTerrainRevision.get();
		if (previous != null && next.getLevel() == 0 && previous.scope.equals(next.scopeIdentity())
				&& previous.offsetX == offsetX && previous.offsetZ == offsetZ
				&& revision + 1 == previous.revision && previous.roofs == !Config.C_HIDE_ROOFS) {
			// installPreparedLocalTerrain independently validates the arriving
			// plane, section, scope, revision, minimap and roof setting.
			pendingLocalTerrain = previous.ready;
			return;
		}
		if (current.getLevel() != 0 || next.getLevel() != 1
				|| current.getCurrentChunkX() != next.getCurrentChunkX()
				|| current.getCurrentChunkY() != next.getCurrentChunkY()
				|| UpperWorld.INSTANCE == null || !UpperWorld.INSTANCE.revision.equals(current.getManifestSha256())) return;
		int x = nativeLayeredTerrainAppliedSectionX, z = nativeLayeredTerrainAppliedSectionY;
		boolean roofs = !Config.C_HIDE_ROOFS;
		CpuSectionWindow window;
		WorldModelProduct product;
		synchronized (cpuSectionWindowCacheLock) {
			window = cpuSectionWindowCache.get(sectionWindowKey(0, x, z));
		}
		synchronized (worldModelProductCacheLock) {
			product = worldModelProductCache.get(worldModelProductKey(0, x, z, roofs, false));
		}
		if (window == null || !window.hasNativeLayeredTerrain() || product == null
				|| product.terrainInput == null || product.wallInput == null || product.roofInput == null) return;
		// One scope change up and exactly one back. Any intermediate travel
		// discards this candidate, even if it eventually leads to this street.
		streetReturn = new StreetReturn(current.scopeIdentity(), syntheticDeepFixtureOffsetX,
			syntheticDeepFixtureOffsetZ, x, z, revision + 2, roofs, window, product);
	}

	public void prepareStreetReturn() {
		StreetReturn candidate = streetReturn;
		if (candidate == null || candidate.queued || activeLower == null) return;
		candidate.queued = true;
		sectorPreloadExecutor.execute(() -> {
			if (candidate != streetReturn) return;
			try {
				TerrainPredictionSlice slice = new TerrainPredictionSlice(() -> candidate != streetReturn);
				PreparedLocalTerrain ready = prepareLocalTerrain(candidate.scope, candidate.revision,
					candidate.x, candidate.z, candidate.roofs, candidate.window, candidate.product, slice);
				if (candidate == streetReturn) candidate.ready = ready;
			} catch (CancellationException superseded) {
				// A quick reversal uses the normal synchronous install.
			}
		});
	}

	private boolean installPreparedLocalTerrain(int plane, int sectionX, int sectionY) {
		PreparedLocalTerrain prepared = pendingLocalTerrain;
		pendingLocalTerrain = null;
		if (!matchesPreparedLocalTerrain(prepared, plane, sectionX, sectionY)) return false;
		installedDetachedTerrain = prepared.detachedDrawMesh == null ? null : prepared;
		if (installedDetachedTerrain != null) detachedSurfaceGameplayInstalls++;
		long started = RenderTelemetry.boundaryDiagnosticsNow();
		if (minimapEnabled) publishPreparedMinimap(prepared);
		System.arraycopy(prepared.tiles, 0, sectors, 0, sectors.length);
		collisionFlags = prepared.collision;
		prepared.roofInput.copyElevationsInto(tileElevationCache);
		modelWallGrid[plane] = prepared.walls;
		modelRoofGrid[plane] = prepared.roofs;
		for (RSModel model : prepared.walls) scene.addModel(model);
		if (prepared.includeRoofs) for (RSModel model : prepared.roofs) scene.addModel(model);
		nativeLayeredTerrainAppliedTiles = prepared.appliedTiles;
		nativeLayeredTerrainNonVoidTiles = prepared.nonVoidTiles;
		nativeLayeredTerrainAppliedSectionX = sectionX;
		nativeLayeredTerrainAppliedSectionY = sectionY;
		RenderTelemetry.recordBoundaryPhase("terrain", "prepared-install", started,
			started == 0L ? 0L : System.nanoTime() - started);
		return true;
	}

	private void publishPreparedMinimap(PreparedLocalTerrain prepared) {
		int[] palette = new int[PreparedLocalTerrain.PALETTE_START + prepared.resources.length * 2];
		palette[PreparedLocalTerrain.WALL_PIXEL] = 6316128;
		for (int i = 0; i < prepared.resources.length; i++) {
			int color = scene.resourceToColor(prepared.resources[i], true);
			int index = PreparedLocalTerrain.PALETTE_START + i * 2;
			palette[index] = (color >> 1) & 0x7F7F7F;
			palette[index + 1] = (0xFEFEFF & color) >> 1;
		}
		int[] pixels = prepared.minimap;
		for (int i = 0; i < pixels.length; i++) pixels[i] = palette[pixels[i]];
		minimapGraphics.publishMinimapRaster(pixels, NATIVE_MINIMAP_PIXEL_SIZE, NATIVE_MINIMAP_PIXEL_SIZE);
	}

	private boolean matchesPreparedLocalTerrain(PreparedLocalTerrain prepared, int plane, int sectionX, int sectionZ) {
		return prepared != null && (!minimapEnabled || prepared.minimap != null)
			&& plane == 0 && prepared.sectionX == sectionX && prepared.sectionY == sectionZ
			&& nativeLayeredTerrainSnapshot != null && prepared.scope.equals(nativeLayeredTerrainSnapshot.scopeIdentity())
			&& prepared.revision == worldEditorTerrainRevision.get() && prepared.includeRoofs == !Config.C_HIDE_ROOFS
			&& shouldUseNativeTerrainAuthorityOnly() && !shouldLoadUpperPlaneModels(plane);
	}

	public boolean canRollSurfaceWindow(int plane, int sectionX, int sectionZ) {
		return surfaceCollisionScope() != null && matchesPreparedLocalTerrain(pendingLocalTerrain, plane, sectionX, sectionZ)
			&& surfaceCollision.hasIncomingWindow(sectionToLocalBaseTile(sectionX) - syntheticDeepFixtureOffsetX,
				sectionToLocalBaseTile(sectionZ) - syntheticDeepFixtureOffsetZ)
			&& WholeOverworldRamRegistry.forWorld(this, nativeLayeredTerrainSnapshot) == null;
	}

	private static final class PreparedLocalTerrain {
		private static final int WALL_PIXEL = 1, PALETTE_START = 2;
		// The resource count announces an omitted raster without changing the standard packet layout.
		private static final int NO_MINIMAP = -1;
		private static final long MODEL_PRODUCT_BUDGET = 8L * 1024 * 1024;
		private static final int WORD_TILE_COUNT = ACTIVE_SECTION_COUNT * (1 + 4 * SECTION_SIZE * SECTION_SIZE);
		private static final int WORD_GRID_COUNT = LOCAL_TILE_COUNT * LOCAL_TILE_COUNT;
		private static final int WORD_MINIMAP_COUNT = NATIVE_MINIMAP_PIXEL_SIZE * NATIVE_MINIMAP_PIXEL_SIZE;
		private final String scope;
		private final long revision;
		private final int sectionX, sectionY;
		private final boolean includeRoofs;
		private final Sector[] tiles;
		private final int appliedTiles, nonVoidTiles;
		private final int[][] collision;
		private final RoofModelInput roofInput;
		private final int[] minimap, resources;
		private final RSModel[] walls, roofs;
		private Renderer3DWorldChunkFrame.ChunkMesh detachedDrawMesh;

		private PreparedLocalTerrain(String scope, long revision, int sectionX, int sectionY, boolean includeRoofs,
			Sector[] tiles, CpuSectionWindow window, int[][] collision, RoofModelInput roofInput,
			int[] minimap, int[] resources, RSModel[] walls, RSModel[] roofs) {
			this.scope = scope;
			this.revision = revision;
			this.sectionX = sectionX;
			this.sectionY = sectionY;
			this.includeRoofs = includeRoofs;
			this.tiles = tiles;
			this.appliedTiles = window.nativeLayeredTerrainAppliedTiles;
			this.nonVoidTiles = window.nativeLayeredTerrainNonVoidTiles;
			this.collision = collision;
			this.roofInput = roofInput;
			this.minimap = minimap;
			this.resources = resources;
			this.walls = walls;
			this.roofs = roofs;
		}

		private void writeProduct(DataOutput output) throws IOException {
			output.writeInt(appliedTiles);
			output.writeInt(nonVoidTiles);
			for (Sector sector : tiles) {
				output.writeBoolean(sector.isLoaded());
				for (int i = 0; i < SECTION_SIZE * SECTION_SIZE; i++) {
					Tile tile = sector.getTile(i);
					output.writeInt(tile.groundElevation);
					output.writeInt(tile.diagonalWalls);
					output.writeByte(tile.groundTexture);
					output.writeByte(tile.groundOverlay);
					output.writeByte(tile.roofTexture);
					output.writeByte(tile.horizontalWall);
					output.writeByte(tile.verticalWall);
				}
			}
			for (int[] row : collision) for (int value : row) output.writeInt(value);
			for (int[] row : roofInput.finalElevations) for (int value : row) output.writeInt(value);
			output.writeInt(resources == null ? NO_MINIMAP : resources.length);
			if (minimap != null) {
				for (int value : resources) output.writeInt(value);
				for (int value : minimap) output.writeInt(value);
			}
			WholeRamData.Pool pool = new WholeRamData.Pool(MODEL_PRODUCT_BUDGET);
			for (RSModel model : walls) output.writeInt(RSModel.capturePreparedState(model, pool));
			for (RSModel model : roofs) output.writeInt(RSModel.capturePreparedState(model, pool));
			pool.write(output);
		}

		private int[] writeWordProduct() {
			WholeRamData.Pool pool = new WholeRamData.Pool(MODEL_PRODUCT_BUDGET);
			int[] modelRefs = new int[MODEL_GRID_COUNT * 2];
			for (int i = 0; i < MODEL_GRID_COUNT; i++) {
				modelRefs[i] = RSModel.capturePreparedState(walls[i], pool);
				modelRefs[i + MODEL_GRID_COUNT] = RSModel.capturePreparedState(roofs[i], pool);
			}
			int poolSize = pool.wordCount();
			int minimapWords = minimap == null ? 0 : WORD_MINIMAP_COUNT + resources.length;
			int[] words = new int[4 + WORD_TILE_COUNT + 2 * WORD_GRID_COUNT + minimapWords + modelRefs.length + poolSize];
			words[0] = appliedTiles;
			words[1] = nonVoidTiles;
			words[2] = resources == null ? NO_MINIMAP : resources.length;
			words[3] = poolSize;
			int at = 4;
			for (Sector sector : tiles) {
				words[at++] = sector.isLoaded() ? 1 : 0;
				for (int i = 0; i < SECTION_SIZE * SECTION_SIZE; i++) {
					Tile tile = sector.getTile(i);
					words[at++] = tile.groundElevation;
					words[at++] = tile.diagonalWalls;
					words[at++] = (tile.groundTexture & 255) | ((tile.groundOverlay & 255) << 8)
						| ((tile.roofTexture & 255) << 16) | ((tile.horizontalWall & 255) << 24);
					words[at++] = tile.verticalWall & 255;
				}
			}
			for (int[][] grid : new int[][][]{collision, roofInput.finalElevations}) {
				for (int[] row : grid) {
					System.arraycopy(row, 0, words, at, row.length);
					at += row.length;
				}
			}
			if (minimap != null) {
				System.arraycopy(resources, 0, words, at, resources.length);
				at += resources.length;
				System.arraycopy(minimap, 0, words, at, minimap.length);
				at += minimap.length;
			}
			System.arraycopy(modelRefs, 0, words, at, modelRefs.length);
			at += modelRefs.length;
			pool.writeWords(words, at);
			return words;
		}

		private static PreparedLocalTerrain readWordProduct(int[] words, int start, int end, String scope, long revision,
			int sectionX, int sectionZ, boolean includeRoofs, boolean includeMinimap) throws IOException {
			if (start < 0 || end > words.length || end - start < 4) throw new IOException("Surface gameplay word bounds");
			int at = start;
			int applied = words[at++], nonVoid = words[at++], resourceCount = words[at++], poolSize = words[at++];
			long minimapWords = includeMinimap ? WORD_MINIMAP_COUNT + (long) resourceCount : 0L;
			long expected = 4L + WORD_TILE_COUNT + 2 * WORD_GRID_COUNT + minimapWords + 2 * MODEL_GRID_COUNT + poolSize;
			if (applied < 0 || applied > WORD_GRID_COUNT || nonVoid < 0 || nonVoid > applied
				|| !validMinimapResourceCount(resourceCount, includeMinimap) || poolSize <= 0 || expected != end - start) {
				throw new IOException("Surface gameplay word shape");
			}
			Sector[] tiles = new Sector[ACTIVE_SECTION_COUNT];
			for (int n = 0; n < tiles.length; n++) {
				int loaded = words[at++];
				if (loaded != 0 && loaded != 1) throw new IOException("Surface gameplay sector status");
				Sector sector = loaded != 0 ? Sector.blankLoaded() : new Sector();
				for (int i = 0; i < SECTION_SIZE * SECTION_SIZE; i++) {
					Tile tile = sector.getTile(i);
					tile.groundElevation = words[at++];
					tile.diagonalWalls = words[at++];
					int packed = words[at++];
					tile.groundTexture = (byte) packed;
					tile.groundOverlay = (byte) (packed >>> 8);
					tile.roofTexture = (byte) (packed >>> 16);
					tile.horizontalWall = (byte) (packed >>> 24);
					tile.verticalWall = (byte) words[at++];
				}
				tiles[n] = sector;
			}
			int[][] collision = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT], heights = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
			for (int[][] grid : new int[][][]{collision, heights}) {
				for (int[] row : grid) {
					System.arraycopy(words, at, row, 0, row.length);
					at += row.length;
				}
			}
			int[] resources = null, pixels = null;
			if (includeMinimap) {
				resources = Arrays.copyOfRange(words, at, at + resourceCount);
				at += resourceCount;
				pixels = Arrays.copyOfRange(words, at, at + WORD_MINIMAP_COUNT);
				at += WORD_MINIMAP_COUNT;
				for (int value : pixels) {
					if (value < 0 || value >= PALETTE_START + resourceCount * 2) throw new IOException("Surface gameplay minimap palette");
				}
			}
			int[] models = Arrays.copyOfRange(words, at, at + MODEL_GRID_COUNT * 2);
			at += models.length;
			WholeRamData.Pool pool = WholeRamData.Pool.readWords(words, at, end, MODEL_PRODUCT_BUDGET);
			return recreate(scope, revision, sectionX, sectionZ, includeRoofs, tiles, applied, nonVoid, collision, heights, pixels, resources, models, pool);
		}

		private static PreparedLocalTerrain readProduct(DataInput input, String scope, long revision,
			int sectionX, int sectionZ, boolean includeRoofs, boolean includeMinimap) throws IOException {
			int applied = input.readInt(), nonVoid = input.readInt();
			if (applied < 0 || applied > LOCAL_TILE_COUNT * LOCAL_TILE_COUNT || nonVoid < 0 || nonVoid > applied) {
				throw new IOException("Surface gameplay tile counts");
			}
			Sector[] tiles = new Sector[ACTIVE_SECTION_COUNT];
			for (int n = 0; n < tiles.length; n++) {
				Sector sector = input.readBoolean() ? Sector.blankLoaded() : new Sector();
				for (int i = 0; i < SECTION_SIZE * SECTION_SIZE; i++) {
					Tile tile = sector.getTile(i);
					tile.groundElevation = input.readInt();
					tile.diagonalWalls = input.readInt();
					tile.groundTexture = input.readByte();
					tile.groundOverlay = input.readByte();
					tile.roofTexture = input.readByte();
					tile.horizontalWall = input.readByte();
					tile.verticalWall = input.readByte();
				}
				tiles[n] = sector;
			}
			int[][] collision = readProductGrid(input), heights = readProductGrid(input);
			int resourceCount = input.readInt();
			if (!validMinimapResourceCount(resourceCount, includeMinimap)) {
				throw new IOException("Surface gameplay minimap resource count");
			}
			int[] resources = null, pixels = null;
			if (includeMinimap) {
				resources = new int[resourceCount];
				for (int i = 0; i < resources.length; i++) resources[i] = input.readInt();
				pixels = new int[WORD_MINIMAP_COUNT];
				for (int i = 0; i < pixels.length; i++) {
					int value = input.readInt();
					if (value < 0 || value >= PALETTE_START + resourceCount * 2) throw new IOException("Surface gameplay minimap palette");
					pixels[i] = value;
				}
			}
			int[] models = new int[MODEL_GRID_COUNT * 2];
			for (int i = 0; i < models.length; i++) models[i] = input.readInt();
			WholeRamData.Pool pool = WholeRamData.Pool.read(input);
			return recreate(scope, revision, sectionX, sectionZ, includeRoofs, tiles, applied, nonVoid, collision, heights, pixels, resources, models, pool);
		}

		private static boolean validMinimapResourceCount(int count, boolean includeMinimap) {
			return includeMinimap ? count >= 0 && count <= WORD_GRID_COUNT * 2 : count == NO_MINIMAP;
		}

		private static PreparedLocalTerrain recreate(String scope, long revision, int sectionX, int sectionZ, boolean includeRoofs,
			Sector[] tiles, int applied, int nonVoid, int[][] collision, int[][] heights, int[] pixels, int[] resources, int[] models,
			WholeRamData.Pool pool) {
			RSModel[] walls = new RSModel[MODEL_GRID_COUNT], roofs = new RSModel[MODEL_GRID_COUNT];
			for (int i = 0; i < MODEL_GRID_COUNT; i++) {
				walls[i] = RSModel.instantiatePreparedState(models[i], pool);
				roofs[i] = RSModel.instantiatePreparedState(models[i + MODEL_GRID_COUNT], pool);
			}
			return new PreparedLocalTerrain(scope, revision, sectionX, sectionZ, includeRoofs, tiles,
				new CpuSectionWindow(tiles, true, applied, nonVoid), collision,
				new RoofModelInput(new RoofFaceInput[0], heights, null, 0), pixels, resources, walls, roofs);
		}

		private static int[][] readProductGrid(DataInput input) throws IOException {
			int[][] grid = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
			for (int[] row : grid) for (int i = 0; i < row.length; i++) row[i] = input.readInt();
			return grid;
		}
	}

	private static String formatMillis(long nanos) {
		return String.format(
			java.util.Locale.ROOT,
			"%.3f",
			nanos / 1_000_000.0D);
	}

	private static boolean matchesActiveHalo(
		NativeLayeredTerrainSnapshot activeTerrain,
		NativeLayeredTerrainSnapshot haloTerrain) {
		return activeTerrain != null
			&& haloTerrain != null
			&& activeTerrain.packageIdentity().equals(
				haloTerrain.packageIdentity())
			&& activeTerrain.getWorldSpace().equals(
				haloTerrain.getWorldSpace())
			&& activeTerrain.getLevel() == haloTerrain.getLevel()
			&& activeTerrain.getCurrentChunkX()
				== haloTerrain.getCurrentChunkX()
				&& activeTerrain.getCurrentChunkY()
					== haloTerrain.getCurrentChunkY();
	}

	private static boolean matchesPredictedHalo(
		NativeLayeredTerrainSnapshot activeTerrain,
		NativeLayeredTerrainSnapshot haloTerrain) {
		if (activeTerrain == null
			|| haloTerrain == null
			|| !activeTerrain.packageIdentity().equals(
				haloTerrain.packageIdentity())
			|| !activeTerrain.getWorldSpace().equals(
				haloTerrain.getWorldSpace())
			|| activeTerrain.getLevel() != haloTerrain.getLevel()) {
			return false;
		}
		int deltaX =
			haloTerrain.getCurrentChunkX()
				- activeTerrain.getCurrentChunkX();
		int deltaY =
			haloTerrain.getCurrentChunkY()
				- activeTerrain.getCurrentChunkY();
		return (deltaX != 0 || deltaY != 0)
			&& Math.abs(deltaX) <= 1
			&& Math.abs(deltaY) <= 1;
	}

	/**
	 * Builds the exact server-predicted native terrain product without
	 * disturbing the currently presented world. The result is cached under the
	 * revision and scope identity that the next context receipt will install.
	 */
	public Future<NativeLayeredTerrainPrebuildResult>
		preloadNativeLayeredTerrainSnapshot(
			final NativeLayeredTerrainSnapshot stagedTerrain,
			final int worldOffsetX,
			final int worldOffsetZ) {
		if (stagedTerrain == null) {
			throw new IllegalArgumentException(
				"Native terrain prebuild requires a staged snapshot");
		}
		final NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (activeTerrain == null
			|| !activeTerrain.getWorldSpace().equals(
				stagedTerrain.getWorldSpace())
			|| activeTerrain.getLevel() != stagedTerrain.getLevel()) {
			throw new IllegalStateException(
				"Native terrain prebuild does not match the active scope");
		}
		if (syntheticDeepFixtureOffsetX != worldOffsetX
			|| syntheticDeepFixtureOffsetZ != worldOffsetZ) {
			throw new IllegalStateException(
				"Native terrain prebuild carrier offsets are stale");
		}
		final long sourceRevision = worldEditorTerrainRevision.get();
		final long targetRevision = Math.addExact(sourceRevision, 1L);
		final String activeScopeIdentity = activeTerrain.scopeIdentity();
		final boolean includeRoofGeometry = !Config.C_HIDE_ROOFS;
		return queueTerrainPreload(
			new Callable<NativeLayeredTerrainPrebuildResult>() {
				@Override
				public NativeLayeredTerrainPrebuildResult call() {
					return buildNativeLayeredTerrainPreload(
						stagedTerrain,
						activeScopeIdentity,
						worldOffsetX,
						worldOffsetZ,
						sourceRevision,
						targetRevision,
						includeRoofGeometry);
				}
			});
	}

	public boolean canActivateNativeLayeredTerrainPrebuild(
		NativeLayeredTerrainPrebuildResult result,
		NativeLayeredTerrainSnapshot stagedTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		return result != null
			&& stagedTerrain != null
			&& activeTerrain != null
			&& result.stagedScopeIdentity.equals(
				stagedTerrain.scopeIdentity())
			&& result.activeScopeIdentity.equals(
				activeTerrain.scopeIdentity())
			&& result.sourceRevision == worldEditorTerrainRevision.get()
			&& result.targetRevision
				== Math.addExact(worldEditorTerrainRevision.get(), 1L)
			&& result.worldOffsetX == worldOffsetX
			&& result.worldOffsetZ == worldOffsetZ
			&& syntheticDeepFixtureOffsetX == worldOffsetX
			&& syntheticDeepFixtureOffsetZ == worldOffsetZ
			&& result.includeRoofGeometry == !Config.C_HIDE_ROOFS;
	}

	private NativeLayeredTerrainPrebuildResult
		buildNativeLayeredTerrainPreload(
			NativeLayeredTerrainSnapshot stagedTerrain,
			String activeScopeIdentity,
			int worldOffsetX,
			int worldOffsetZ,
			long sourceRevision,
			long targetRevision,
			boolean includeRoofGeometry) {
		long buildStart = System.nanoTime();
		int logicalCenterX = Math.multiplyExact(
			stagedTerrain.getCurrentChunkX(), SECTION_SIZE);
		int logicalCenterZ = Math.multiplyExact(
			stagedTerrain.getCurrentChunkY(), SECTION_SIZE);
		int sectionX = worldTileToSection(
			Math.addExact(logicalCenterX, worldOffsetX));
		int sectionY = worldTileToSection(
			Math.addExact(logicalCenterZ, worldOffsetZ));
		int plane = nativeLayeredPresentationPlane(stagedTerrain);
		String windowKey = sectionWindowKey(
			plane,
			sectionX,
			sectionY,
			targetRevision,
			stagedTerrain,
			worldOffsetX,
			worldOffsetZ);
		CpuSectionWindow window;
		boolean cpuCacheHit;
		synchronized (cpuSectionWindowCacheLock) {
			window = cpuSectionWindowCache.get(windowKey);
		}
		cpuCacheHit = window != null;
		if (window == null) {
			window = buildNativeLayeredCpuSectionWindow(
				plane,
				sectionX,
				sectionY,
				stagedTerrain,
				worldOffsetX,
				worldOffsetZ);
			synchronized (cpuSectionWindowCacheLock) {
				CpuSectionWindow cached =
					cpuSectionWindowCache.get(windowKey);
				if (cached == null) {
					cpuSectionWindowCache.put(windowKey, window);
				} else {
					window = cached;
					cpuCacheHit = true;
				}
			}
		}

		String productKey = worldModelProductKey(
			plane,
			sectionX,
			sectionY,
			includeRoofGeometry,
			targetRevision,
			stagedTerrain,
			worldOffsetX,
			worldOffsetZ);
		WorldModelProduct product;
		boolean productCacheHit;
		synchronized (worldModelProductCacheLock) {
			product = worldModelProductCache.get(productKey);
		}
		productCacheHit = product != null
			&& product.hasTerrainIfNeeded(true);
		if (!productCacheHit) {
			TerrainModelInput terrainInput =
				buildTerrainModelInput(
					plane,
					sectionX,
					sectionY,
					window.sectors);
			WallModelInput wallInput =
				buildWallModelInput(window.sectors);
			terrainInput =
				applyWallEndpointShadows(terrainInput, wallInput);
			RoofModelInput roofInput =
				buildRoofModelInput(window.sectors);
			WorldModelProduct built = new WorldModelProduct(
				terrainInput,
				wallInput,
				roofInput,
				buildWorldGpuChunkMesh(
					plane,
					sectionX,
					sectionY,
					terrainInput,
					wallInput,
					roofInput,
					includeRoofGeometry));
			synchronized (worldModelProductCacheLock) {
				WorldModelProduct cached =
					worldModelProductCache.get(productKey);
				if (cached == null
					|| !cached.hasTerrainIfNeeded(true)) {
					worldModelProductCache.put(productKey, built);
					product = built;
				} else {
					product = cached;
					productCacheHit = true;
				}
			}
		}
		prepareRenderer3DWorldChunkMesh(product, true);
		long elapsedNanos = System.nanoTime() - buildStart;
		NativeLayeredTerrainPrebuildResult result =
			new NativeLayeredTerrainPrebuildResult(
				activeScopeIdentity,
				stagedTerrain.scopeIdentity(),
				sourceRevision,
				targetRevision,
				worldOffsetX,
				worldOffsetZ,
				plane,
				sectionX,
				sectionY,
				includeRoofGeometry,
				cpuCacheHit,
				productCacheHit,
				elapsedNanos);
		publishPredictiveRenderer3DWorldFringe(
			result,
			stagedTerrain,
			product);
		System.out.println(result.summary());
		return result;
	}

	private void publishPredictiveRenderer3DWorldFringe(
		NativeLayeredTerrainPrebuildResult result,
		NativeLayeredTerrainSnapshot stagedTerrain,
		WorldModelProduct product) {
		NativeLayeredTerrainSnapshot activeTerrain =
			nativeLayeredTerrainSnapshot;
		if (activeTerrain == null
			|| product == null
			|| product.gpuChunkMesh == null
			|| result.sourceRevision != worldEditorTerrainRevision.get()
			|| !result.activeScopeIdentity.equals(
				activeTerrain.scopeIdentity())
			|| syntheticDeepFixtureOffsetX != result.worldOffsetX
			|| syntheticDeepFixtureOffsetZ != result.worldOffsetZ) {
			return;
		}
		int activeSectionX = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				activeTerrain.getCurrentChunkX(), SECTION_SIZE),
			result.worldOffsetX));
		int activeSectionY = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				activeTerrain.getCurrentChunkY(), SECTION_SIZE),
			result.worldOffsetZ));
		int deltaX = result.sectionX - activeSectionX;
		int deltaY = result.sectionY - activeSectionY;
		if (deltaX < -1 || deltaX > 1
			|| deltaY < -1 || deltaY > 1
			|| deltaX == 0 && deltaY == 0) {
			return;
		}
		Renderer3DWorldChunkFrame.ChunkMesh fringe =
			product.gpuChunkMesh.toRenderer3DWorldChunkFringe(
				deltaX, deltaY);
		if (fringe == null) {
			return;
		}
		Renderer3DWorldChunkFrame activeFrame =
			renderer3DWorldChunkFrame;
		List<Renderer3DWorldChunkFrame.ChunkMesh> chunks =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(
				activeFrame.getChunkCount() + 1);
		chunks.addAll(activeFrame.getChunks());
		chunks.add(fringe);
		predictiveRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(chunks);
		predictiveRenderer3DWorldScopeIdentity =
			stagedTerrain.scopeIdentity();
		System.out.println(
			"NATIVE_TERRAIN_FRINGE"
				+ " active=" + activeSectionX + "," + activeSectionY
				+ " staged=" + result.sectionX + "," + result.sectionY
				+ " delta=" + deltaX + "," + deltaY
				+ " triangles=" + fringe.getTriangleCount());
	}

	private void clearPredictiveRenderer3DWorldChunkFrame() {
		predictiveRenderer3DWorldChunkFrame = null;
		predictiveRenderer3DWorldScopeIdentity = null;
	}

	private void transitionSymmetricRenderer3DWorldChunkFrame(
		NativeLayeredTerrainSnapshot previousActiveTerrain,
		NativeLayeredTerrainSnapshot expectedActiveTerrain,
		int expectedWorldOffsetX,
		int expectedWorldOffsetZ) {
        // The incoming scope has not been committed yet. Its terrain must be
        // paired with its captured offsets, never the previous layer's carrier.
        if (WholeOverworldRamRegistry.forCaptured(expectedActiveTerrain,
                expectedWorldOffsetX, expectedWorldOffsetZ, !Config.C_HIDE_ROOFS) != null) {
            clearSymmetricRenderer3DWorldChunkFrame(expectedActiveTerrain);
            return;
        }
		if (!canRetainSymmetricRenderer3DWorldChunkFrame(
				previousActiveTerrain,
				expectedActiveTerrain)) {
			clearSymmetricRenderer3DWorldChunkFrame(
				expectedActiveTerrain);
			return;
		}
		int nextCenterSectionX = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				expectedActiveTerrain.getCurrentChunkX(), SECTION_SIZE),
			expectedWorldOffsetX));
		int nextCenterSectionY = worldTileToSection(Math.addExact(
			Math.multiplyExact(
				expectedActiveTerrain.getCurrentChunkY(), SECTION_SIZE),
			expectedWorldOffsetZ));
		int deltaX = nextCenterSectionX
			- symmetricRenderer3DWorldCenterSectionX;
		int deltaY = nextCenterSectionY
			- symmetricRenderer3DWorldCenterSectionY;
		if ((deltaX == 0 && deltaY == 0)
			|| Math.abs(deltaX) > 1
			|| Math.abs(deltaY) > 1) {
			clearSymmetricRenderer3DWorldChunkFrame(
				expectedActiveTerrain);
			return;
		}
		int rebaseX = Math.multiplyExact(
			-deltaX, SECTION_SIZE * 128);
		int rebaseZ = Math.multiplyExact(
			-deltaY, SECTION_SIZE * 128);
		List<Renderer3DWorldChunkFrame.ChunkMesh> retainedOuter =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>();
		List<Renderer3DWorldChunkFrame.ChunkMesh> retainedAll =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>();
		for (Renderer3DWorldChunkFrame.ChunkMesh chunk
				: symmetricRetainableRenderer3DWorldChunkFrame
					.getChunks()) {
			int relativeX =
				chunk.getCenterSectionX() - nextCenterSectionX;
			int relativeY =
				chunk.getCenterSectionY() - nextCenterSectionY;
			int radius = Math.max(
				Math.abs(relativeX), Math.abs(relativeY));
			if (radius == 0
				|| radius
					> NativeLayeredTerrainSnapshot
						.SYMMETRIC_RESIDENCY_CHUNK_RADIUS) {
				continue;
			}
			Renderer3DWorldChunkFrame.ChunkMesh rebased =
				chunk.rebasePresentation(rebaseX, rebaseZ);
			retainedAll.add(rebased);
			if (radius
					== NativeLayeredTerrainSnapshot
						.SYMMETRIC_RESIDENCY_CHUNK_RADIUS) {
				retainedOuter.add(rebased);
			}
		}
		if (retainedOuter.isEmpty()) {
			clearSymmetricRenderer3DWorldChunkFrame(
				expectedActiveTerrain);
			return;
		}
		symmetricOuterRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(retainedOuter);
		symmetricRetainableRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(retainedAll);
		symmetricRenderer3DWorldChunkFrame = null;
		symmetricRenderer3DWorldCenterSectionX = nextCenterSectionX;
		symmetricRenderer3DWorldCenterSectionY = nextCenterSectionY;
		symmetricRenderer3DWorldScopeIdentity =
			expectedActiveTerrain.scopeIdentity();
		if (!matchesActiveHalo(
				expectedActiveTerrain,
				symmetricNativeLayeredTerrainVisualSnapshot)) {
			symmetricNativeLayeredTerrainVisualSnapshot = null;
			presentationHaloMatch = null;
		}
		nativeLayeredTerrainHaloDebugSummary =
			"halo retainedOuter=" + retainedOuter.size()
				+ "/16 retainedTotal=" + retainedAll.size()
				+ "/24 awaiting-complete";
		System.out.println(
			"NATIVE_TERRAIN_SYMMETRIC_RETAIN"
				+ " previous="
				+ (nextCenterSectionX - deltaX) + ","
				+ (nextCenterSectionY - deltaY)
				+ " next=" + nextCenterSectionX + ","
				+ nextCenterSectionY
				+ " delta=" + deltaX + "," + deltaY
				+ " retainedOuter=" + retainedOuter.size() + "/16"
				+ " retainedTotal=" + retainedAll.size() + "/24"
				+ " rebase=" + rebaseX + "," + rebaseZ);
	}

	private boolean canRetainSymmetricRenderer3DWorldChunkFrame(
		NativeLayeredTerrainSnapshot previousActiveTerrain,
		NativeLayeredTerrainSnapshot expectedActiveTerrain) {
		return previousActiveTerrain != null
			&& expectedActiveTerrain != null
			&& symmetricRetainableRenderer3DWorldChunkFrame != null
			&& symmetricRenderer3DWorldCenterSectionX
				!= Integer.MIN_VALUE
			&& symmetricRenderer3DWorldCenterSectionY
				!= Integer.MIN_VALUE
			&& previousActiveTerrain.packageIdentity().equals(
				expectedActiveTerrain.packageIdentity())
			&& previousActiveTerrain.getWorldSpace().equals(
				expectedActiveTerrain.getWorldSpace())
			&& previousActiveTerrain.getLevel()
				== expectedActiveTerrain.getLevel();
	}

	private void composeSymmetricRenderer3DWorldChunkFrame(
		int activeSectionX,
		int activeSectionY) {
        if(WholeOverworldRamRegistry.forWorld(this,nativeLayeredTerrainSnapshot)!=null){symmetricRenderer3DWorldChunkFrame=null;return;}
		Renderer3DWorldChunkFrame outerFrame =
			symmetricOuterRenderer3DWorldChunkFrame;
		if (outerFrame == null
			|| activeSectionX
				!= symmetricRenderer3DWorldCenterSectionX
			|| activeSectionY
				!= symmetricRenderer3DWorldCenterSectionY) {
			symmetricRenderer3DWorldChunkFrame = null;
			return;
		}
		Renderer3DWorldChunkFrame activeFrame =
			renderer3DWorldChunkFrame;
		List<Renderer3DWorldChunkFrame.ChunkMesh> chunks =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(
				activeFrame.getChunkCount() + outerFrame.getChunkCount());
		chunks.addAll(activeFrame.getChunks());
		chunks.addAll(outerFrame.getChunks());
		symmetricRenderer3DWorldChunkFrame =
			Renderer3DWorldChunkFrame.fromChunks(chunks);
	}

	private void clearSymmetricRenderer3DWorldChunkFrame(
		NativeLayeredTerrainSnapshot expectedActiveTerrain) {
		symmetricRenderer3DWorldChunkFrame = null;
		symmetricOuterRenderer3DWorldChunkFrame = null;
		symmetricRetainableRenderer3DWorldChunkFrame = null;
		symmetricRenderer3DWorldScopeIdentity = null;
		symmetricRenderer3DWorldCenterSectionX = Integer.MIN_VALUE;
		symmetricRenderer3DWorldCenterSectionY = Integer.MIN_VALUE;
		if (!matchesActiveHalo(
				expectedActiveTerrain,
				symmetricNativeLayeredTerrainVisualSnapshot)) {
			symmetricNativeLayeredTerrainVisualSnapshot = null;
			presentationHaloMatch = null;
			nativeLayeredTerrainHaloDebugSummary = "halo pending";
		}
	}

	private CpuSectionWindow buildNativeLayeredCpuSectionWindow(
		int height,
		int sectionX,
		int sectionY,
		NativeLayeredTerrainSnapshot snapshot,
		int worldOffsetX,
		int worldOffsetZ) {
		if (height != nativeLayeredPresentationPlane(snapshot)) {
			throw new IllegalArgumentException(
				"Native prebuild plane does not match its snapshot");
		}
		Sector[] window = new Sector[ACTIVE_SECTION_COUNT];
		for (int index = 0; index < window.length; index++) {
			window[index] = nativeLayeredVoidSector();
		}
		NativeLayeredTerrainApplyResult applyResult =
			applyNativeLayeredTerrain(
			window,
			sectionX,
			sectionY,
			snapshot,
			worldOffsetX,
			worldOffsetZ);
		int originX = sectionX - ACTIVE_SECTION_ORIGIN_OFFSET;
		int originY = sectionY - ACTIVE_SECTION_ORIGIN_OFFSET;
		for (int y = 0; y < ACTIVE_SECTION_GRID; y++) {
			for (int x = 0; x < ACTIVE_SECTION_GRID; x++) {
				applyWorldEditorTerrainPatches(
					window[y * ACTIVE_SECTION_GRID + x],
					snapshot.getLevel(),
					originX + x,
					originY + y);
			}
		}
		applyBridgeDecorations(window);
		return new CpuSectionWindow(
			window,
			true,
			applyResult.appliedTiles,
			applyResult.nonVoidTiles);
	}

	private static void tagRenderer3DModels(RSModel[] models, Renderer3DModelKind kind) {
		if (models == null) {
			return;
		}
		for (RSModel model : models) {
			if (model != null) {
				model.setRenderer3DModelKind(kind);
			}
		}
	}

	private String generateMapHash(String path) {
		requireLegacyLandscapeArchiveReadAllowed("archive-hash");
		try {
			return GenUtil.getMD5Checksum(path);
		} catch (Exception e) {
			return "failed-" + path;
		}
	}

	private static void requireLegacyLandscapeArchiveReadAllowed(
		String entryPoint) {
		if (WorldBuilderTerrainBootstrap.isNativeOnly()) {
			LEGACY_LANDSCAPE_READ_ATTEMPTS.incrementAndGet();
			throw new IllegalStateException(
				"Strict adaptive World Builder forbids legacy landscape archive read at "
					+ entryPoint);
		}
	}

	private static long legacyLandscapeReadAttemptCount() {
		return LEGACY_LANDSCAPE_READ_ATTEMPTS.get();
	}

	private static void resetLegacyLandscapeReadAttemptCount() {
		LEGACY_LANDSCAPE_READ_ATTEMPTS.set(0L);
	}

	public static int worldTileToSection(int worldTile) {
		return Math.floorDiv(SECTION_SIZE / 2 + worldTile, SECTION_SIZE);
	}

	public int activeSectionXForWorldTile(int worldTile) {
		NativeLayeredTerrainSnapshot snapshot =
			nativeLayeredTerrainSnapshot;
		return snapshot == null
			? worldTileToSection(worldTile)
			: nativeSnapshotRuntimeSection(
				snapshot.getCurrentChunkX(),
				syntheticDeepFixtureOffsetX);
	}

	public int activeSectionYForWorldTile(int worldTile) {
		NativeLayeredTerrainSnapshot snapshot =
			nativeLayeredTerrainSnapshot;
		return snapshot == null
			? worldTileToSection(worldTile)
			: nativeSnapshotRuntimeSection(
				snapshot.getCurrentChunkY(),
				syntheticDeepFixtureOffsetZ);
	}

	private static int nativeSnapshotRuntimeSection(
		int logicalSection,
		int worldOffset) {
		return Math.floorDiv(
			Math.addExact(
				Math.multiplyExact(logicalSection, SECTION_SIZE),
				worldOffset),
			SECTION_SIZE);
	}

	public static int sectionToLocalBaseTile(int section) {
		return (section - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
	}

	public static boolean isLocalTile(int tileX, int tileZ) {
		return tileX >= 0 && tileZ >= 0 && tileX < LOCAL_TILE_COUNT && tileZ < LOCAL_TILE_COUNT;
	}

	public static boolean isLocalFaceTile(int tileX, int tileZ) {
		return tileX >= 0 && tileZ >= 0 && tileX < LOCAL_FACE_TILE_COUNT && tileZ < LOCAL_FACE_TILE_COUNT;
	}

	public static int localTileKey(int tileX, int tileZ) {
		return tileZ * LOCAL_TILE_COUNT + tileX;
	}

	private static int sectorIndexForLocalTile(int tileX, int tileZ) {
		if (!isLocalTile(tileX, tileZ)) {
			return -1;
		}
		return tileZ / SECTION_SIZE * ACTIVE_SECTION_GRID + tileX / SECTION_SIZE;
	}

	private Sector sectorForLocalTile(int tileX, int tileZ) {
		int sectorIndex = sectorIndexForLocalTile(tileX, tileZ);
		return sectorIndex < 0 ? null : sectors[sectorIndex];
	}

	public boolean isTerrainLoadedAtLocalTile(int tileX, int tileZ) {
		Sector sector = sectorForLocalTile(tileX, tileZ);
		return sector != null && sector.isLoaded();
	}

	public boolean isTerrainLoadedAtLocalPixel(int pixelX, int pixelZ) {
		return isTerrainLoadedAtLocalTile(pixelX >> 7, pixelZ >> 7);
	}

	/**
	 * Returns whether the native radius-two presentation field owns a terrain
	 * face. This is deliberately broader than the radius-one gameplay window:
	 * it supplies picking geometry only, never collision or entity authority.
	 */
	public boolean isPresentationTerrainFaceTile(
		int tileX,
		int tileZ) {
		if (nativeLayeredTerrainSnapshot == null) {
			return isLocalFaceTile(tileX, tileZ)
				&& isTerrainLoadedAtLocalTile(tileX, tileZ);
		}
		NativeLayeredTerrainSnapshot active =
			nativeLayeredTerrainSnapshot;
		NativeLayeredTerrainSnapshot visual =
			symmetricNativeLayeredTerrainVisualSnapshot;
		return presentationVertexElevation(
				tileX, tileZ, active, visual)
					!= PRESENTATION_ELEVATION_UNAVAILABLE
			&& presentationVertexElevation(
				tileX + 1, tileZ, active, visual)
					!= PRESENTATION_ELEVATION_UNAVAILABLE
			&& presentationVertexElevation(
				tileX, tileZ + 1, active, visual)
					!= PRESENTATION_ELEVATION_UNAVAILABLE
			&& presentationVertexElevation(
				tileX + 1, tileZ + 1, active, visual)
					!= PRESENTATION_ELEVATION_UNAVAILABLE;
	}

    private WholeZoneElevationContext wholeZoneElevationContext;
    private static final class WholeZoneElevationContext {
        final NativeLayeredTerrainSnapshot active,visual;final long revision;
        final int sectionX,sectionY,offsetX,offsetZ;
        WholeZoneElevationContext(World world){active=world.nativeLayeredTerrainSnapshot;visual=world.symmetricNativeLayeredTerrainVisualSnapshot;revision=world.worldEditorTerrainRevision.get();sectionX=world.nativeLayeredTerrainAppliedSectionX;sectionY=world.nativeLayeredTerrainAppliedSectionY;offsetX=world.syntheticDeepFixtureOffsetX;offsetZ=world.syntheticDeepFixtureOffsetZ;}
        boolean matches(World world){return active==world.nativeLayeredTerrainSnapshot&&visual==world.symmetricNativeLayeredTerrainVisualSnapshot&&revision==world.worldEditorTerrainRevision.get()&&sectionX==world.nativeLayeredTerrainAppliedSectionX&&sectionY==world.nativeLayeredTerrainAppliedSectionY&&offsetX==world.syntheticDeepFixtureOffsetX&&offsetZ==world.syntheticDeepFixtureOffsetZ;}
    }
    /** Identity for immutable native halo heights only. Never certifies mutable loaded sectors. */
    public Object getWholeZoneImmutableElevationContext(){
        NativeLayeredTerrainSnapshot active=nativeLayeredTerrainSnapshot;
        if(getClass()!=World.class||!WholeOverworldZoneRegistry.isStaticSceneReuseEnabled()||active==null||active.getLevel()!=0||!"global".equals(active.getWorldSpace())||active.getProtocolVersion()<4||worldEditorTerrainRevision.get()<0||hasWholeOverworldTerrainPatches()){wholeZoneElevationContext=null;return null;}
        if(wholeZoneElevationContext==null||!wholeZoneElevationContext.matches(this))wholeZoneElevationContext=new WholeZoneElevationContext(this);
        return wholeZoneElevationContext;
    }
    /** Rechecked per lookup: a sector can become loaded without replacing its native source. */
    public boolean isWholeZoneImmutableElevationSample(int pixelX,int pixelZ){
        int x=pixelX>>7,z=pixelZ>>7;
        return !hasLoadedPresentationVertex(x,z)&&!hasLoadedPresentationVertex(x+1,z)&&!hasLoadedPresentationVertex(x,z+1)&&!hasLoadedPresentationVertex(x+1,z+1);
    }
    private boolean hasLoadedPresentationVertex(int x,int z){
        if(!isLocalTile(x,z))return false;Sector sector=sectorForLocalTile(x,z);return sector!=null&&sector.isLoaded();
    }

	/**
	 * Bilinearly samples the terrain mesh's native source height in current
	 * local pixel coordinates. The sentinel is returned outside the resident
	 * presentation field.
	 */
	public int getPresentationTerrainElevation(
		int pixelX,
		int pixelZ) {
		if (nativeLayeredTerrainSnapshot == null) {
			int tileX = pixelX >> 7;
			int tileZ = pixelZ >> 7;
			return isLocalFaceTile(tileX, tileZ)
				? getElevation(pixelX, pixelZ)
				: PRESENTATION_ELEVATION_UNAVAILABLE;
		}
		int tileX = pixelX >> 7;
		int tileZ = pixelZ >> 7;
		NativeLayeredTerrainSnapshot active =
			nativeLayeredTerrainSnapshot;
		NativeLayeredTerrainSnapshot visual =
			symmetricNativeLayeredTerrainVisualSnapshot;
		int southwest = presentationVertexElevation(
			tileX, tileZ, active, visual);
		int southeast = presentationVertexElevation(
			tileX + 1, tileZ, active, visual);
		int northwest = presentationVertexElevation(
			tileX, tileZ + 1, active, visual);
		int northeast = presentationVertexElevation(
			tileX + 1, tileZ + 1, active, visual);
		return interpolatePresentationElevation(pixelX, pixelZ, southwest, southeast, northwest, northeast);
	}

	/** Samples immutable predicted terrain in logical pixel coordinates. */
	public static int getPredictedPresentationElevation(NativeLayeredTerrainSnapshot terrain, int pixelX, int pixelZ) {
		int x = pixelX >> 7;
		int z = pixelZ >> 7;
		return interpolatePresentationElevation(pixelX, pixelZ,
			predictedPresentationVertex(terrain, x, z), predictedPresentationVertex(terrain, x + 1, z),
			predictedPresentationVertex(terrain, x, z + 1), predictedPresentationVertex(terrain, x + 1, z + 1));
	}

	// Exact corner sampling needs only this vertex, even at a streamed cell boundary.
	public int sceneryCorner(int x, int z) {
		if (nativeLayeredTerrainSnapshot == null) {
			return isLocalTile(x, z) ? getTileElevation(x, z) : PRESENTATION_ELEVATION_UNAVAILABLE;
		}
		return presentationVertexElevation(x, z, nativeLayeredTerrainSnapshot, symmetricNativeLayeredTerrainVisualSnapshot);
	}

	public static int predictedPresentationVertex(NativeLayeredTerrainSnapshot terrain, int x, int z) {
		return terrain.covers(terrain.getWorldSpace(), terrain.getLevel(), x, z)
			? terrain.getGroundElevation(x, z) * 3 : PRESENTATION_ELEVATION_UNAVAILABLE;
	}

	static int interpolatePresentationElevation(int pixelX, int pixelZ,
		int southwest, int southeast, int northwest, int northeast) {
		if (southwest == PRESENTATION_ELEVATION_UNAVAILABLE
			|| southeast == PRESENTATION_ELEVATION_UNAVAILABLE
			|| northwest == PRESENTATION_ELEVATION_UNAVAILABLE
			|| northeast == PRESENTATION_ELEVATION_UNAVAILABLE) {
			return PRESENTATION_ELEVATION_UNAVAILABLE;
		}
		int xLerp = pixelX & 127;
		int zLerp = pixelZ & 127;
		if (xLerp <= 128 - zLerp) {
			return southwest
				+ (southeast - southwest) * xLerp / 128
				+ (northwest - southwest) * zLerp / 128;
		}
		int reverseX = 128 - xLerp;
		int reverseZ = 128 - zLerp;
		return northeast
			+ (northwest - northeast) * reverseX / 128
			+ (southeast - northeast) * reverseZ / 128;
	}

	private boolean presentationHaloMatches(NativeLayeredTerrainSnapshot active,
		NativeLayeredTerrainSnapshot visual) {
		if (!PRESENTATION_HALO_MATCH_REUSE) return matchesActiveHalo(active, visual);
		PresentationHaloMatch cached = presentationHaloMatch;
		if (cached != null && cached.active == active && cached.visual == visual) {
			return cached.matches;
		}
		boolean matches = matchesActiveHalo(active, visual);
		presentationHaloMatch = new PresentationHaloMatch(active, visual, matches);
		return matches;
	}

	private int presentationVertexElevation(
		int localTileX,
		int localTileZ,
		NativeLayeredTerrainSnapshot active,
		NativeLayeredTerrainSnapshot visual) {
		/*
		 * Loaded gameplay sectors include acknowledged editor patches and are the
		 * surface rendered by the active terrain product. Scenery placement and
		 * mouse picking must sample those same live values. Immutable snapshots
		 * remain authoritative for the presentation halo outside this window.
		 */
		if (isLocalTile(localTileX, localTileZ)) {
			Sector loaded = sectorForLocalTile(localTileX, localTileZ);
			if (loaded != null && loaded.isLoaded()) {
				return loaded.getTile(
					tileInSector(localTileX),
					tileInSector(localTileZ)).groundElevation * 3;
			}
		}
		int worldTileX = Math.addExact(
			Math.multiplyExact(
				nativeLayeredTerrainAppliedSectionX
					- ACTIVE_SECTION_ORIGIN_OFFSET,
				SECTION_SIZE),
			localTileX);
		int worldTileZ = Math.addExact(
			Math.multiplyExact(
				nativeLayeredTerrainAppliedSectionY
					- ACTIVE_SECTION_ORIGIN_OFFSET,
				SECTION_SIZE),
			localTileZ);
		int logicalTileX = Math.subtractExact(
			worldTileX, syntheticDeepFixtureOffsetX);
		int logicalTileZ = Math.subtractExact(
			worldTileZ, syntheticDeepFixtureOffsetZ);
		NativeLayeredTerrainSnapshot source = null;
		if (presentationHaloMatches(active, visual)
			&& visual.covers(
				visual.getWorldSpace(),
				visual.getLevel(),
				logicalTileX,
				logicalTileZ)) {
			source = visual;
		} else if (active != null
			&& active.covers(
				active.getWorldSpace(),
				active.getLevel(),
				logicalTileX,
				logicalTileZ)) {
			source = active;
		}
		return source == null
			? PRESENTATION_ELEVATION_UNAVAILABLE
			: source.getGroundElevation(
				logicalTileX, logicalTileZ) * 3;
	}

	private static int tileInSector(int tile) {
		return tile % SECTION_SIZE;
	}

	private boolean loadSectionWindow(Sector[] target, int height, int sectionX, int sectionY) {
		CpuSectionWindow window = loadCpuSectionWindow(height, sectionX, sectionY);
		window.copyInto(target);
		if (height == nativeLayeredPresentationPlane()
			&& nativeLayeredTerrainSnapshot != null
			&& window.hasNativeLayeredTerrain()) {
			nativeLayeredTerrainAppliedTiles =
				window.nativeLayeredTerrainAppliedTiles;
			nativeLayeredTerrainNonVoidTiles =
				window.nativeLayeredTerrainNonVoidTiles;
			nativeLayeredTerrainAppliedSectionX = sectionX;
			nativeLayeredTerrainAppliedSectionY = sectionY;
		}
		return window.bridgeDecorationsApplied;
	}

	public final void addGameObject_UpdateCollisionMap(int xTile, int zTile, int objectID, boolean var3) {
		try {
			if (!var3) {

				if (isLocalFaceTile(xTile, zTile))
					if (Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getType() == 1
						|| Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getType() == 2) {
						int dir = this.getTileDirection((int) xTile, zTile);
						int xSize;
						int zSize;
						if (dir == 0 || dir == 4) {
							xSize = Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getWidth();
							zSize = Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getHeight();
						} else {
							xSize = Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getHeight();
							zSize = Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getWidth();
						}

							for (int x = Math.max(0, xTile);
								x < Math.min(
									LOCAL_TILE_COUNT, xSize + xTile);
								++x)
								for (int z = Math.max(0, zTile);
									z < Math.min(
										LOCAL_TILE_COUNT, zTile + zSize);
									++z)
								if (Objects.requireNonNull(EntityHandler.getObjectDef(objectID)).getType() == 1)
									this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
										CollisionFlag.FULL_BLOCK_C);
								else if (dir != 0) {
									if (dir == 2) {
										this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
											CollisionFlag.WALL_SOUTH);
										if (z < LOCAL_FACE_TILE_COUNT)
											this.collisionFlagBitwiseOr(x, (int) (1 + z), CollisionFlag.WALL_NORTH);
									} else if (dir != 4) {
										if (dir == 6) {
											this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
												CollisionFlag.WALL_NORTH);
											if (z > 0)
												this.collisionFlagBitwiseOr(x, (int) (z - 1), CollisionFlag.WALL_SOUTH);
										}
									} else {
										this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
											CollisionFlag.WALL_WEST);
										if (x < LOCAL_FACE_TILE_COUNT)
											this.collisionFlagBitwiseOr(x + 1, (int) z, CollisionFlag.WALL_EAST);
									}
								} else {
									this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
										CollisionFlag.WALL_EAST);
									if (x > 0)
										this.collisionFlagBitwiseOr(x - 1, (int) z, CollisionFlag.WALL_WEST);
								}

						this.setVertexLightArea(xTile, zTile, xSize, zSize);
					}
			}
		} catch (RuntimeException var10) {
			throw GenUtil.makeThrowable(var10, "k.CA(" + xTile + ',' + objectID + ',' + var3 + ',' + zTile + ')');
		}
	}

	public boolean updateSurfaceObjectCollision(int id, int x, int z, int direction, boolean add) {
		if (surfaceCollision == null || !surfaceCollision.active()) return false;
		if (!isLocalFaceTile(x, z)) return true;
		com.openrsc.client.entityhandling.defs.GameObjectDef definition = EntityHandler.getObjectDef(id);
		int type = definition.getType();
		if (type == 1 || type == 2) {
			boolean straight = direction == 0 || direction == 4;
			int width = straight ? definition.getWidth() : definition.getHeight();
			int height = straight ? definition.getHeight() : definition.getWidth();
			surfaceCollision.object(id, x, z, direction, width, height, type, add);
			setVertexLightArea(x, z, width, height);
		}
		return true;
	}

	public final void addLoginScreenModels(RSModel[] modelTable) {
		try {


			for (int x = 0; x < LOCAL_FACE_TILE_COUNT - 1; ++x)
				for (int z = 0; z < LOCAL_FACE_TILE_COUNT - 1; ++z)
					if (this.getWallDiagonal(x, z) > 48000 && this.getWallDiagonal(x, z) < 60000) {
						int diagWall = this.getWallDiagonal(x, z) - 48001;
						int dir = this.getTileDirection((int) x, z);
						int xSize;
						int zSize;
						if (dir == 0 || dir == 4) {
							zSize = Objects.requireNonNull(EntityHandler.getObjectDef(diagWall)).getHeight();
							xSize = Objects.requireNonNull(EntityHandler.getObjectDef(diagWall)).getWidth();
						} else {
							xSize = Objects.requireNonNull(EntityHandler.getObjectDef(diagWall)).getHeight();
							zSize = Objects.requireNonNull(EntityHandler.getObjectDef(diagWall)).getWidth();
						}

						this.addGameObject_UpdateCollisionMap(x, z, diagWall, false);
						RSModel copy = modelTable[Objects.requireNonNull(EntityHandler.getObjectDef(diagWall)).modelID].copyModel(false, -120,
							false, false, true);
						int xTranslate = (xSize + x + x) * 128 / 2;
						int zTranslate = (zSize + z + z) * 128 / 2;
						copy.translate2(xTranslate, -this.getElevation(xTranslate, zTranslate), zTranslate);
						copy.setRot256(0, this.getTileDirection(x, z) * 32, 0);
						this.scene.addModel(copy);
						copy.setDiffuseLight(48, 48, -10, -122, -50, -50);
						if (xSize > 1 || zSize > 1)
							for (int xi = x; x + xSize > xi; ++xi)
								for (int zi = z; zSize + z > zi; ++zi)
									if ((x < xi || z < zi) && diagWall == this.getWallDiagonal(xi, zi) - 48001) {
										int sectorIndex = sectorIndexForLocalTile(xi, zi);
										if (sectorIndex >= 0) {
											xTranslate = tileInSector(xi);
											zTranslate = tileInSector(zi);
											sectors[sectorIndex].getTile(xTranslate, zTranslate).diagonalWalls = 0;
										}
										// this.wallsDiagonal[var14][xTranslate
										// * 48 + zTranslate] = 0;
									}
					}
		} catch (RuntimeException var15) {
			throw GenUtil.makeThrowable(var15, "k.FA(" + (modelTable != null ? "{...}" : "null") + ',' + "dummy" + ')');
		}
	}

	public final void applyWallToCollisionFlags(int wallID, int x, int z, int dir) {
		try {
			if (updateSurfaceWallCollision(wallID, x, z, dir, true)) return;

			if (isLocalFaceTile(x, z))
				if (Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getDoorType() == 1) {
					if (dir == 0) {
						this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
							CollisionFlag.WALL_NORTH);
						if (z > 0)
							this.collisionFlagBitwiseOr(x, (int) (z - 1), CollisionFlag.WALL_SOUTH);
					} else if (dir == 1) {
						this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
							CollisionFlag.WALL_EAST);
						if (x > 0)
							this.collisionFlagBitwiseOr(x - 1, (int) z, CollisionFlag.WALL_WEST);
					} else if (dir != 2) {
						if (dir == 3)
							this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
								CollisionFlag.FULL_BLOCK_B);
					} else
						this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
							CollisionFlag.FULL_BLOCK_A);

					this.setVertexLightArea(x, z, 1, 1);
				}
		} catch (RuntimeException var7) {
			throw GenUtil.makeThrowable(var7, "k.W(" + z + ',' + wallID + ',' + dir + ',' + x + ',' + 11715 + ')');
		}
	}

	private boolean updateSurfaceWallCollision(int id, int x, int z, int direction, boolean add) {
		if (surfaceCollision == null || !surfaceCollision.active()) return false;
		if (isLocalFaceTile(x, z) && EntityHandler.getDoorDef(id).getDoorType() == 1) {
			surfaceCollision.wall(id, x, z, direction, add);
			setVertexLightArea(x, z, 1, 1);
		}
		return true;
	}

	private void applyWallToElevationCache(RoofElevationWorkspace elevations, int wallID, int x1, int z1, int x2, int z2) {
		try {

			int height = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getWallObjectHeight();

			if (elevations.get(x1, z1) < ROOF_ELEVATION_MARKER)
				elevations.set(x1, z1, elevations.get(x1, z1) + height + ROOF_ELEVATION_MARKER);

			if (elevations.get(x2, z2) < ROOF_ELEVATION_MARKER)
				elevations.set(x2, z2, elevations.get(x2, z2) + height + ROOF_ELEVATION_MARKER);

		} catch (RuntimeException var8) {
			throw GenUtil.makeThrowable(var8,
				"k.AA(" + wallID + ',' + x2 + ',' + z1 + ',' + z2 + ',' + "dummy" + ',' + x1 + ')');
		}
	}

	private void collisionFlagBitwiseOr(int x, int z, int val) {
		try {

			this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z], val);
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.O(" + val + ',' + z + ',' + "dummy" + ',' + x + ')');
		}
	}

	private void collisionFlagModify(int x, int z, int and, int or) {
		try {

			this.collisionFlags[x][z] = FastMath.bitwiseAnd(this.collisionFlags[x][z], and - or);
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.E(" + z + ',' + and + ',' + x + ',' + or + ')');
		}
	}

	private int collisionFlagSafe(int x, int z) {
		try {

			return isLocalTile(x, z) ? this.collisionFlags[x][z] : 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.JA(" + -38 + ',' + z + ',' + x + ')');
		}
	}

	private void drawMinimapTile(int tileX, int tileZ, int bridge00_11, int res01, int res10) {
		try {
			if (!isLegacyMinimapFaceTile(tileX, tileZ)) {
				return;
			}

			int mx = tileX * 3;
			int my = tileZ * 3;
			int a = this.scene.resourceToColor(res10, true);
			a = a >> 1 & 0x7F7F7F;
			int b = this.scene.resourceToColor(res01, true);
			b = (0xFEFEFF & b) >> 1;
			if (bridge00_11 == 0) {
				// AAA
				// AAB
				// ABB
				this.minimapGraphics.drawLineHoriz(mx, my, 3, a);
				this.minimapGraphics.drawLineHoriz(mx, 1 + my, 2, a);
				this.minimapGraphics.drawLineHoriz(mx, my + 2, 1, a);
				this.minimapGraphics.drawLineHoriz(2 + mx, my + 1, 1, b);
				this.minimapGraphics.drawLineHoriz(mx + 1, my + 2, 2, b);
			} else if (bridge00_11 == 1) {
				// BBB
				// ABB
				// AAB
				this.minimapGraphics.drawLineHoriz(mx, my, 3, b);
				this.minimapGraphics.drawLineHoriz(1 + mx, 1 + my, 2, b);
				this.minimapGraphics.drawLineHoriz(mx + 2, my + 2, 1, b);
				this.minimapGraphics.drawLineHoriz(mx, my + 1, 1, a);
				this.minimapGraphics.drawLineHoriz(mx, 2 + my, 2, a);
			}

		} catch (RuntimeException var12) {
			throw GenUtil.makeThrowable(var12,
				"k.C(" + bridge00_11 + ',' + "dummy" + ',' + res01 + ',' + tileX + ',' + tileZ + ',' + res10 + ')');
		}
	}

	private void drawMinimapTile(
		NativeMinimapRaster raster,
		TerrainTileFaceInput face) {
		drawMinimapTile(
			raster,
			face.x,
			face.z,
			face.bridge00_11,
			face.res01,
			face.colorResource);
	}

	private void drawMinimapTile(
		NativeMinimapRaster raster,
		int tileX,
		int tileZ,
		int bridge00_11,
		int res01,
		int res10) {
		if (!raster.containsFace(tileX, tileZ)) {
			return;
		}
		int colorA = this.scene.resourceToColor(res10, true);
		colorA = colorA >> 1 & 0x7F7F7F;
		int colorB = this.scene.resourceToColor(res01, true);
		colorB = (0xFEFEFF & colorB) >> 1;
		paintMinimapTile(raster, tileX, tileZ, bridge00_11, colorA, colorB);
	}

	private static void paintMinimapTile(NativeMinimapRaster raster, int tileX, int tileZ,
		int bridge00_11, int colorA, int colorB) {
		int mx = tileX * 3;
		int my = tileZ * 3;
		if (bridge00_11 == 0) {
			raster.drawLineHoriz(mx, my, 3, colorA);
			raster.drawLineHoriz(mx, my + 1, 2, colorA);
			raster.drawLineHoriz(mx, my + 2, 1, colorA);
			raster.drawLineHoriz(mx + 2, my + 1, 1, colorB);
			raster.drawLineHoriz(mx + 1, my + 2, 2, colorB);
		} else if (bridge00_11 == 1) {
			raster.drawLineHoriz(mx, my, 3, colorB);
			raster.drawLineHoriz(mx + 1, my + 1, 2, colorB);
			raster.drawLineHoriz(mx + 2, my + 2, 1, colorB);
			raster.drawLineHoriz(mx, my + 1, 1, colorA);
			raster.drawLineHoriz(mx, my + 2, 2, colorA);
		}
		raster.faceDraws++;
	}

	private static boolean isLegacyMinimapFaceTile(int tileX, int tileZ) {
		return tileX >= 0 && tileZ >= 0 && tileX < LEGACY_MINIMAP_FACE_TILE_COUNT
			&& tileZ < LEGACY_MINIMAP_FACE_TILE_COUNT;
	}

	/**
	 * @param pathX
	 * @param pathZ
	 * @param startX
	 * @param startZ
	 * @param xLow
	 * @param xHigh
	 * @param zLow
	 * @param zHigh
	 * @param reachBorder
	 * @return the number of nodes in the path
	 */
	public final int findPath(int[] pathX, int[] pathZ, int startX, int startZ, int xLow, int xHigh, int zLow,
							  int zHigh, boolean reachBorder) {
		// System.out.println("Find path: " + startX + "," + startZ + " -> [" +
		// xLow + "-" + xHigh + "," + zLow + "-"
		// + zHigh + "] Border good: " + reachBorder);
		try {
			int[][] routeFlags = crossings.route(collisionFlags, this);
			for (int x = 0; x < LOCAL_TILE_COUNT; ++x)
				for (int y = 0; y < LOCAL_TILE_COUNT; ++y)
					this.pathFindSource[x][y] = 0;


			byte var20 = 0;
			int openListRead = 0;
			int x = startX;
			int z = startZ;
			this.pathFindSource[startX][startZ] = 99;
			pathX[var20] = startX;
			pathZ[var20] = startZ;
			int openListWrite = var20 + 1;
			int openListSize = pathX.length;
			boolean complete = false;

			while (openListRead != openListWrite) {
				x = pathX[openListRead];
				z = pathZ[openListRead];
				openListRead = (1 + openListRead) % openListSize;
				if (x >= xLow && x <= xHigh && z >= zLow && z <= zHigh) {
					// System.out.println("complete");
					complete = true;
					break;
				}

				if (reachBorder) {
					if (x > 0 && xLow <= x - 1 && xHigh >= x - 1 && zLow <= z && zHigh >= z
						&& (routeFlags[x - 1][z] & CollisionFlag.WALL_WEST) == 0) {
						complete = true;
						break;
					}

					if (x < LOCAL_FACE_TILE_COUNT && 1 + x >= xLow && x + 1 <= xHigh && z >= zLow && zHigh >= z
						&& (CollisionFlag.WALL_EAST & routeFlags[x + 1][z]) == 0) {
						complete = true;
						break;
					}

					if (z > 0 && xLow <= x && xHigh >= x && z - 1 >= zLow && zHigh >= z - 1
						&& (CollisionFlag.WALL_SOUTH & routeFlags[x][z - 1]) == 0) {
						complete = true;
						break;
					}

					if (z < LOCAL_FACE_TILE_COUNT && xLow <= x && x <= xHigh && zLow <= z + 1 && zHigh >= z + 1
						&& (CollisionFlag.WALL_NORTH & routeFlags[x][z + 1]) == 0) {
						complete = true;
						break;
					}
				}

				if (x > 0 && this.pathFindSource[x - 1][z] == 0
					&& (routeFlags[x - 1][z] & CollisionFlag.WEST_BLOCKED) == 0) {
					pathX[openListWrite] = x - 1;
					pathZ[openListWrite] = z;
					this.pathFindSource[x - 1][z] = CollisionFlag.SOURCE_WEST;
					openListWrite = (openListWrite + 1) % openListSize;
				}

				if (x < LOCAL_FACE_TILE_COUNT && this.pathFindSource[1 + x][z] == 0
					&& (routeFlags[1 + x][z] & CollisionFlag.EAST_BLOCKED) == 0) {
					pathX[openListWrite] = 1 + x;
					pathZ[openListWrite] = z;
					this.pathFindSource[x + 1][z] = CollisionFlag.SOURCE_EAST;
					openListWrite = (1 + openListWrite) % openListSize;
				}

				if (z > 0 && this.pathFindSource[x][z - 1] == 0
					&& (CollisionFlag.SOUTH_BLOCKED & routeFlags[x][z - 1]) == 0) {
					pathX[openListWrite] = x;
					pathZ[openListWrite] = z - 1;
					this.pathFindSource[x][z - 1] = CollisionFlag.SOURCE_SOUTH;
					openListWrite = (openListWrite + 1) % openListSize;
				}

				if (z < LOCAL_FACE_TILE_COUNT && this.pathFindSource[x][1 + z] == 0
					&& (CollisionFlag.NORTH_BLOCKED & routeFlags[x][1 + z]) == 0) {
					pathX[openListWrite] = x;
					pathZ[openListWrite] = z + 1;
					this.pathFindSource[x][z + 1] = CollisionFlag.SOURCE_NORTH;
					openListWrite = (openListWrite + 1) % openListSize;
				}

				if (x > 0 && z > 0 && (CollisionFlag.SOUTH_BLOCKED & routeFlags[x][z - 1]) == 0
					&& (CollisionFlag.WEST_BLOCKED & routeFlags[x - 1][z]) == 0
					&& (CollisionFlag.SOUTH_WEST_BLOCKED & routeFlags[x - 1][z - 1]) == 0
					&& this.pathFindSource[x - 1][z - 1] == 0) {
					pathX[openListWrite] = x - 1;
					pathZ[openListWrite] = z - 1;
					this.pathFindSource[x - 1][z - 1] = CollisionFlag.SOURCE_SOUTH_WEST;
					openListWrite = (1 + openListWrite) % openListSize;
				}

				if (x < LOCAL_FACE_TILE_COUNT && z > 0 && (routeFlags[x][z - 1] & CollisionFlag.SOUTH_BLOCKED) == 0
					&& (routeFlags[1 + x][z] & CollisionFlag.EAST_BLOCKED) == 0
					&& (routeFlags[x + 1][z - 1] & CollisionFlag.SOUTH_EAST_BLOCKED) == 0
					&& this.pathFindSource[1 + x][z - 1] == 0) {
					pathX[openListWrite] = 1 + x;
					pathZ[openListWrite] = z - 1;
					this.pathFindSource[x + 1][z - 1] = CollisionFlag.SOURCE_SOUTH_EAST;
					openListWrite = (1 + openListWrite) % openListSize;
				}

				if (x > 0 && z < LOCAL_FACE_TILE_COUNT && (routeFlags[x][1 + z] & CollisionFlag.NORTH_BLOCKED) == 0
					&& (routeFlags[x - 1][z] & CollisionFlag.WEST_BLOCKED) == 0
					&& (routeFlags[x - 1][1 + z] & CollisionFlag.NORTH_WEST_BLOCKED) == 0
					&& this.pathFindSource[x - 1][1 + z] == 0) {
					pathX[openListWrite] = x - 1;
					pathZ[openListWrite] = 1 + z;
					openListWrite = (1 + openListWrite) % openListSize;
					this.pathFindSource[x - 1][z + 1] = CollisionFlag.SOURCE_NORTH_WEST;
				}

				if (x < LOCAL_FACE_TILE_COUNT && z < LOCAL_FACE_TILE_COUNT && (CollisionFlag.NORTH_BLOCKED & routeFlags[x][1 + z]) == 0
					&& (routeFlags[x + 1][z] & CollisionFlag.EAST_BLOCKED) == 0
					&& (CollisionFlag.NORTH_EAST_BLOCKED & routeFlags[x + 1][1 + z]) == 0
					&& this.pathFindSource[x + 1][1 + z] == 0) {
					pathX[openListWrite] = 1 + x;
					pathZ[openListWrite] = 1 + z;
					this.pathFindSource[1 + x][1 + z] = CollisionFlag.SOURCE_NORTH_EAST;
					openListWrite = (openListWrite + 1) % openListSize;
				}
			}

			if (!complete)
				return -1;
			else {
				pathX[0] = x;
				pathZ[0] = z;
				openListRead = 1;

				int prevSource;
				int source = prevSource = this.pathFindSource[x][z];
				while (x != startX || z != startZ) {
					if (prevSource != source) {
						prevSource = source;
						pathX[openListRead] = x;
						pathZ[openListRead++] = z;
					}

					if ((source & CollisionFlag.SOURCE_SOUTH) != 0)
						++z;
					else if ((CollisionFlag.SOURCE_NORTH & source) != 0)
						--z;

					if ((CollisionFlag.SOURCE_WEST & source) != 0)
						++x;
					else if ((source & CollisionFlag.SOURCE_EAST) != 0)
						--x;
					source = this.pathFindSource[x][z];
				}
				return openListRead;
			}
		} catch (RuntimeException var19) {
			throw GenUtil.makeThrowable(var19,
				"k.Q(" + (pathX != null ? "{...}" : "null") + ',' + xLow + ',' + "dummy" + ',' + zHigh + ','
					+ (pathZ != null ? "{...}" : "null") + ',' + startX + ',' + startZ + ',' + xHigh + ','
					+ zLow + ',' + reachBorder + ')');
		}
	}

	private void generateLandscapeModel(int var1, int var2, boolean showWallOnMinimap, int plane, int var5) {
		try {
			long transitionStartNanos = System.nanoTime();
			long phaseStartNanos = transitionStartNanos;
			int chunkX = activeSectionXForWorldTile(var1);
			int chunkZ = activeSectionYForWorldTile(var5);
			if (showWallOnMinimap && installPreparedLocalTerrain(plane, chunkX, chunkZ)) return;
			boolean bridgeDecorationsApplied = this.loadSectionWindow(sectors, plane, chunkX, chunkZ);
			long sectionWindowNanos =
				System.nanoTime() - phaseStartNanos;
			long productNanos = 0L;
			long terrainNanos = 0L;
			long wallNanos = 0L;
			long roofNanos = 0L;
			boolean nativeTerrainAuthorityOnly =
				this.shouldUseNativeTerrainAuthorityOnly();
			if (var2 >= 66) {
				if (!bridgeDecorationsApplied) {
					this.setTileDecorationOnBridge();
				}
				if (this.modelAccumulate == null)
					this.modelAccumulate = new RSModel(MODEL_BUFFER_CAPACITY, MODEL_BUFFER_CAPACITY, true, true, false, false, true);

				boolean includeRoofGeometry = !Config.C_HIDE_ROOFS;
				phaseStartNanos = System.nanoTime();
				WorldModelProduct worldProduct = this.loadWorldModelProduct(
					plane,
					chunkX,
					chunkZ,
					showWallOnMinimap,
					includeRoofGeometry,
					!showWallOnMinimap && plane > 0);
				productNanos = System.nanoTime() - phaseStartNanos;
				boolean buildMinimap = minimapEnabled && showWallOnMinimap;
				NativeMinimapRaster nativeMinimap =
					nativeTerrainAuthorityOnly && buildMinimap
						? new NativeMinimapRaster(
							NATIVE_MINIMAP_FACE_TILE_COUNT)
						: null;
				if (showWallOnMinimap) {
					phaseStartNanos = System.nanoTime();
					long detailPhaseStartedNanos =
						RenderTelemetry.boundaryDiagnosticsNow();
					if (buildMinimap) {
						this.minimapGraphics.blackScreen(true);
						RenderTelemetry.recordBoundaryPhase(
							"minimap",
							"clear",
							detailPhaseStartedNanos,
							detailPhaseStartedNanos == 0L
								? 0L
								: System.nanoTime()
									- detailPhaseStartedNanos);
					}

					detailPhaseStartedNanos =
						RenderTelemetry.boundaryDiagnosticsNow();
					for (int x = 0; x < LOCAL_TILE_COUNT; ++x)
						for (int z = 0; z < LOCAL_TILE_COUNT; ++z)
							this.collisionFlags[x][z] = 0;
					RenderTelemetry.recordBoundaryPhase(
						"terrain",
						"collision-clear",
						detailPhaseStartedNanos,
						detailPhaseStartedNanos == 0L
							? 0L
							: System.nanoTime()
								- detailPhaseStartedNanos);

					RSModel worldMod = this.modelAccumulate;
					worldMod.resetFaceVertHead((int) 1);

					detailPhaseStartedNanos =
						RenderTelemetry.boundaryDiagnosticsNow();
					if (nativeTerrainAuthorityOnly) {
						this.publishTerrainAuthorityProduct(
							worldProduct.terrainInput,
							nativeMinimap);
					} else {
						this.emitTerrainProduct(worldProduct.terrainInput, worldMod);
						this.publishTerrainProduct(worldMod);
					}
					RenderTelemetry.recordBoundaryPhase(
						"terrain",
						"publish",
						detailPhaseStartedNanos,
						detailPhaseStartedNanos == 0L
							? 0L
							: System.nanoTime()
								- detailPhaseStartedNanos);
					terrainNanos = System.nanoTime() - phaseStartNanos;
				}
				phaseStartNanos = System.nanoTime();
				this.modelAccumulate.resetFaceVertHead((int) 1);
				long wallDetailStartedNanos =
					RenderTelemetry.boundaryDiagnosticsNow();
				this.emitWallProduct(
					worldProduct.wallInput,
					showWallOnMinimap,
					nativeMinimap);
				RenderTelemetry.recordBoundaryPhase(
					"walls",
					"emit",
					wallDetailStartedNanos,
					wallDetailStartedNanos == 0L
						? 0L : System.nanoTime() - wallDetailStartedNanos);
				if (nativeMinimap != null) {
					long minimapPublishStartedNanos =
						RenderTelemetry.boundaryDiagnosticsNow();
					this.publishNativeMinimap(nativeMinimap, plane);
					RenderTelemetry.recordBoundaryPhase(
						"minimap",
						"publish",
						minimapPublishStartedNanos,
						minimapPublishStartedNanos == 0L
							? 0L
							: System.nanoTime()
								- minimapPublishStartedNanos);
				}
				wallDetailStartedNanos =
					RenderTelemetry.boundaryDiagnosticsNow();
				this.publishWallProduct(plane);
				RenderTelemetry.recordBoundaryPhase(
					"walls",
					"publish",
					wallDetailStartedNanos,
					wallDetailStartedNanos == 0L
						? 0L : System.nanoTime() - wallDetailStartedNanos);
				wallNanos = System.nanoTime() - phaseStartNanos;

				phaseStartNanos = System.nanoTime();
				if (includeRoofGeometry) {
					emitRoofFaceProduct(this.modelAccumulate, worldProduct.roofInput);
					this.publishRoofProduct(plane, worldProduct.roofInput);
				} else {
					this.publishHiddenRoofProduct(plane, worldProduct.roofInput);
				}
				roofNanos = System.nanoTime() - phaseStartNanos;
			}
			RenderTelemetry.recordWorldModelTransition(
				nativeTerrainAuthorityOnly
					? "native-authority-only"
					: nativeLayeredTerrainSnapshot == null
						? "legacy-model-rebuild"
						: "native-model-rebuild",
				plane,
				chunkX,
				chunkZ,
				showWallOnMinimap,
				System.nanoTime() - transitionStartNanos,
				sectionWindowNanos,
				productNanos,
				terrainNanos,
				wallNanos,
				roofNanos);
		} catch (RuntimeException var37) {
			throw GenUtil.makeThrowable(var37,
				"k.I(" + var1 + ',' + var2 + ',' + showWallOnMinimap + ',' + plane + ',' + var5 + ')');
		}
	}

	private WorldModelProduct loadWorldModelProduct(
		int plane,
		int sectionX,
		int sectionY,
		boolean includeTerrain,
		boolean includeRoofGeometry,
		boolean stackedUpperPlane) {
		String key = worldModelProductKey(
			plane, sectionX, sectionY, includeRoofGeometry, stackedUpperPlane);
		WorldModelProduct cached;
		long cacheLockStartedNanos =
			RenderTelemetry.boundaryDiagnosticsNow();
		long cacheLockWaitNanos = 0L;
		synchronized (worldModelProductCacheLock) {
			if (cacheLockStartedNanos != 0L) {
				cacheLockWaitNanos =
					System.nanoTime() - cacheLockStartedNanos;
			}
			cached = worldModelProductCache.get(key);
		}
		RenderTelemetry.recordBoundaryLockWait(
			"world-model-product-cache",
			cacheLockStartedNanos,
			cacheLockWaitNanos);
		if (cached != null && cached.hasTerrainIfNeeded(includeTerrain)) {
			this.worldStreamManager.markWorldProductCacheHit(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return cached;
		}

		TerrainModelInput terrainInput = cached == null ? null : cached.terrainInput;
		WallModelInput wallInput = cached == null ? null : cached.wallInput;
		RoofModelInput roofInput = cached == null ? null : cached.roofInput;
		CpuSectionWindow stackedWindow = null;
		int[][] structuralBaseElevations = null;
		if (stackedUpperPlane && (wallInput == null || roofInput == null)) {
			if (plane <= 0) {
				throw new IllegalArgumentException(
					"A stacked upper-floor product requires plane 1 or above");
			}
			stackedWindow = loadCpuSectionWindow(plane, sectionX, sectionY);
			/*
			 * Upper floors viewed from ground level must continue from the
			 * completed roof elevation below them. A floor-local product
			 * intentionally starts from its own terrain when that floor is the
			 * player's active plane. Keep those products distinct: sharing
			 * either the geometry or its cache key flattens upper stories onto
			 * the first story.
			 */
			structuralBaseElevations = this.loadStackedUpperFloorBase(
				plane, sectionX, sectionY, includeRoofGeometry);
		}
		if (includeTerrain && terrainInput == null) {
			terrainInput = this.loadTerrainModelInput(plane, sectionX, sectionY);
		}
		if (wallInput == null) {
			wallInput = stackedUpperPlane
				? buildWallModelInput(stackedWindow.sectors, structuralBaseElevations)
				: this.loadWallModelInput(plane, sectionX, sectionY);
		}
		if (terrainInput != null) {
			terrainInput = applyWallEndpointShadows(terrainInput, wallInput);
		}
		if (roofInput == null) {
			roofInput = stackedUpperPlane
				? buildRoofModelInput(stackedWindow.sectors, structuralBaseElevations)
				: this.loadRoofModelInput(plane, sectionX, sectionY);
		}

		WorldGpuChunkMesh gpuChunkMesh = buildWorldGpuChunkMesh(
			plane,
			sectionX,
			sectionY,
			terrainInput,
			wallInput,
			roofInput,
			includeRoofGeometry);
		WorldModelProduct built = new WorldModelProduct(terrainInput, wallInput, roofInput, gpuChunkMesh);
		if (!key.equals(worldModelProductKey(
				plane, sectionX, sectionY, includeRoofGeometry, stackedUpperPlane))) {
			return built;
		}
		boolean storedBuilt = false;
		cacheLockStartedNanos =
			RenderTelemetry.boundaryDiagnosticsNow();
		cacheLockWaitNanos = 0L;
		synchronized (worldModelProductCacheLock) {
			if (cacheLockStartedNanos != 0L) {
				cacheLockWaitNanos =
					System.nanoTime() - cacheLockStartedNanos;
			}
			cached = worldModelProductCache.get(key);
			if (cached == null || !cached.hasTerrainIfNeeded(includeTerrain)) {
				worldModelProductCache.put(key, built);
				storedBuilt = true;
			}
		}
		RenderTelemetry.recordBoundaryLockWait(
			"world-model-product-cache",
			cacheLockStartedNanos,
			cacheLockWaitNanos);
		if (storedBuilt) {
			this.worldStreamManager.markWorldProductBuilt(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			this.worldStreamManager.markGpuMeshProductBuilt(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET,
				built.gpuChunkMesh.getTriangleCount());
			return built;
		}
		this.worldStreamManager.markWorldProductCacheHit(
			plane,
			sectionX,
			sectionY,
			ACTIVE_SECTION_GRID,
			ACTIVE_SECTION_ORIGIN_OFFSET);
		return cached;
	}

	private int[][] loadStackedUpperFloorBase(
		int plane,
		int sectionX,
		int sectionY,
		boolean includeRoofGeometry) {
		if (plane == 1) {
			return this.loadRoofModelInput(0, sectionX, sectionY).finalElevations;
		}
		return this.loadWorldModelProduct(
			plane - 1,
			sectionX,
			sectionY,
			false,
			includeRoofGeometry,
			true).roofInput.finalElevations;
	}

	public Renderer3DWorldChunkFrame getRenderer3DWorldChunkFrame() {
		Renderer3DWorldChunkFrame symmetricFrame =
			symmetricRenderer3DWorldChunkFrame;
		if (symmetricFrame != null) {
			return symmetricFrame;
		}
		Renderer3DWorldChunkFrame predictiveFrame =
			predictiveRenderer3DWorldChunkFrame;
		return predictiveFrame == null
			? renderer3DWorldChunkFrame
			: predictiveFrame;
	}

	private Renderer3DWorldChunkFrame buildRenderer3DWorldChunkFrame(int plane, int sectionX, int sectionY) {
		boolean includeUpperPlanes =
			plane == 0 && !syntheticDeepFixtureTerrain;
		List<Renderer3DWorldChunkFrame.ChunkMesh> chunks =
			new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(
				includeUpperPlanes ? 3 : 1);
		addRenderer3DWorldChunkMesh(chunks, plane, sectionX, sectionY, true);
		if (includeUpperPlanes) {
			addRenderer3DWorldChunkMesh(chunks, 1, sectionX, sectionY, false);
			addRenderer3DWorldChunkMesh(chunks, 2, sectionX, sectionY, false);
		}
		return Renderer3DWorldChunkFrame.fromChunks(chunks);
	}

	private void addRenderer3DWorldChunkMesh(
		List<Renderer3DWorldChunkFrame.ChunkMesh> chunks,
		int plane,
		int sectionX,
		int sectionY,
		boolean requireTerrain) {
		PreparedLocalTerrain detached = installedDetachedTerrain;
		if (requireTerrain && matchesPreparedLocalTerrain(detached, plane, sectionX, sectionY)) {
			chunks.add(detached.detachedDrawMesh);
			return;
		}
		WorldModelProduct product;
		long cacheLockStartedNanos =
			RenderTelemetry.boundaryDiagnosticsNow();
		long cacheLockWaitNanos = 0L;
		synchronized (worldModelProductCacheLock) {
			if (cacheLockStartedNanos != 0L) {
				cacheLockWaitNanos =
					System.nanoTime() - cacheLockStartedNanos;
			}
			product = worldModelProductCache.get(worldModelProductKey(
				plane,
				sectionX,
				sectionY,
				!Config.C_HIDE_ROOFS,
				!requireTerrain && plane > 0));
		}
		RenderTelemetry.recordBoundaryLockWait(
			"world-model-product-cache",
			cacheLockStartedNanos,
			cacheLockWaitNanos);
		if (product == null || !product.hasTerrainIfNeeded(requireTerrain) || product.gpuChunkMesh == null) {
			return;
		}
		Renderer3DWorldChunkFrame.ChunkMesh chunk =
			prepareRenderer3DWorldChunkMesh(product, requireTerrain);
		if (chunk != null) {
			chunks.add(chunk);
			if (requireTerrain && product.wallInput != null && product.wallInput.lower != null && !product.wallInput.lower.skin.general) {
				chunks.add(lowerPresentation(product.wallInput.lower, plane));
			}
		}
	}

	// A single pilot sector can be present in nine overlapping prediction windows.
	// Own its cutaways here, independently of window products and gameplay state.
	private final Object lowerMeshLock = new Object();
    private int focusX, focusZ;
    private BuildingSkin.Page activeLower, regionPage;
    private Renderer3DWorldChunkFrame regionBase, regionOutput;

    private final BuildingExteriors exteriors = new BuildingExteriors();

    static Renderer3DWorldChunkFrame.ChunkMesh exteriorMesh(int sx, int sz, BuildingSkin.Face[] faces, boolean hideRoofs) {
        WorldGpuChunkMeshBuilder builder = new WorldGpuChunkMeshBuilder(0, sx + ACTIVE_SECTION_ORIGIN_OFFSET,
            sz + ACTIVE_SECTION_ORIGIN_OFFSET, sx*6144,sz*6144,false);
        for (BuildingSkin.Face face : faces) {
            if (hideRoofs && face.material == Renderer3DMaterialFamily.ROOF) continue;
            // The component cutaway is selected before submission. Do not let
            // the occupied room's global roof mask hide a neighboring building.
            builder.addFace(Renderer3DModelKind.WALL,face.material,face.front,face.back,
                face.xyz,null,null,null,0,face.start,face.scale);
        }
        return builder.build().toRenderer3DWorldChunkMesh();
    }

    private int viewOriginX, viewOriginZ, playerX, playerZ;
    public void lowerFocus(int x, int z, int localX, int localZ) {
        if (stoppedSince != 0 && (localX != stoppedX || localZ != stoppedZ)) {
            stoppedSince = 0;
            LowerForecast pending = forecast;
            if (pending != null && pending.ready == null) forecast = null;
        }
        playerX = localX;
        playerZ = localZ;
        viewOriginX = x - localX / 128;
        viewOriginZ = z - localZ / 128;
        lowerFocus(x,z);
    }

    void lowerFocus(int x, int z) {
        focusX = x;
        focusZ = z;
    }

    // Only the immutable, filtered landscape can be predicted. Live objects,
    // actors and page offsets always come from the arriving scene.
    private volatile LowerForecast forecast;
    private int stoppedX, stoppedZ;
    private long stoppedSince;
    private boolean checkedAscent;

    private static final class LowerForecast {
        final BuildingSkin skin;
        volatile Renderer3DWorldChunkFrame.ChunkMesh ready;

        LowerForecast(String revision, int sx, int sz, int height) {
            skin = new BuildingSkin(revision, sx, sz, 2);
            skin.general = true;
            skin.ground = height;
            skin.street = new int[144 * 144];
        }

        boolean matches(String revision, int sx, int sz, int height) {
            return skin.sectorX == sx && skin.sectorZ == sz && skin.ground == height
                && skin.revision.equals(revision);
        }
    }

    // Called only after the browser has finished the required visible uploads.
    public void predictLower(java.util.function.BooleanSupplier nearAscent) {
        UpperWorld atlas = UpperWorld.INSTANCE;
        if (atlas == null || !orsc.BrowserWorldStreaming.enabled() || worldEditorTerrainWasEdited
                || WorldEditorBuildSettings.isEnabled() || !nativeTerrainAuthorityOnlyActive) return;
        NativeLayeredTerrainSnapshot current = nativeLayeredTerrainSnapshot;
        if (current == null || current.getLevel() != 0 || !"global".equals(current.getWorldSpace())
                || !atlas.revision.equals(current.getManifestSha256())) return;
        considerAscent(atlas, nearAscent, System.nanoTime());
    }

    void considerAscent(UpperWorld atlas, java.util.function.BooleanSupplier nearAscent, long now) {
        int sx = focusX / 48, sz = focusZ / 48;
        int height = atlas.height(1, focusX, focusZ);
        LowerForecast last = forecast;
        if (last != null && !last.matches(atlas.revision, sx, sz, height)) {
            forecast = null;
            stoppedSince = 0;
        }
        if (height <= 0 || !atlas.isBuilding(1, focusX, focusZ) || hasWholeOverworldTerrainPatches()) {
            stoppedSince = 0;
            return;
        }
        if (playerX != stoppedX || playerZ != stoppedZ || stoppedSince == 0) {
            stoppedSince = now;
            checkedAscent = false;
            stoppedX = playerX;
            stoppedZ = playerZ;
            return;
        }
        if (checkedAscent || forecast != null || now - stoppedSince < 750_000_000L) return;
        checkedAscent = true;
        synchronized (lowerMeshLock) {
            if (retainedSkin != null && retainedSkin.general && retainedSkin.sectorX == sx
                    && retainedSkin.sectorZ == sz && retainedSkin.ground == height
                    && retainedSkin.revision.equals(atlas.revision) && lowerMeshes[1] != null) return;
        }
        if (!nearAscent.getAsBoolean()) return;
        LowerForecast next = new LowerForecast(atlas.revision, sx, sz, height);
        forecast = next;
        sectorPreloadExecutor.execute(() -> {
            if (forecast != next) return;
            TerrainPredictionSlice slice = new TerrainPredictionSlice(() -> forecast != next);
            try {
                addStory(next.skin, 0, 1, false, slice);
                slice.checkpoint();
                next.ready = buildLowerMesh(next.skin, 1, 1, null, slice);
            } catch (CancellationException superseded) {
                // An incomplete forecast is never published or waited on.
            }
        });
    }

    /** An idle renderer may pack this mesh. Only the arriving page can authorize a draw. */
    public Renderer3DWorldChunkFrame.ChunkMesh idleLowerMesh() {
        LowerForecast candidate = forecast;
        return candidate != null && stoppedSince != 0 && !worldEditorTerrainWasEdited
            && System.nanoTime() - stoppedSince >= 750_000_000L ? candidate.ready : null;
    }

    private void adoptForecast(String revision, int sx, int sz, int height, int level) {
        LowerForecast candidate = forecast;
        forecast = null;
        if (level != 1 || candidate == null || !candidate.matches(revision, sx, sz, height)
                || worldEditorTerrainWasEdited || hasWholeOverworldTerrainPatches()) return;
        Renderer3DWorldChunkFrame.ChunkMesh ready = candidate.ready;
        if (ready == null) return;
        synchronized (lowerMeshLock) {
            resetLowerMeshes(candidate.skin);
            lowerMeshes[1] = ready;
        }
    }

    // Logical floor height belongs to the connected landing, not the sector.
    // Neighboring structures can have different foundations in the same scene.
    private BuildingSkin.Page prepareLower(BuildingSkin.Page tag) {
        UpperWorld atlas = UpperWorld.INSTANCE;
        int height = atlas.height(tag.level,focusX,focusZ);
        if (height <= 0) return activeLower = null;
        int sx = focusX/48, sz = focusZ/48;
        BuildingSkin skin = activeLower == null ? null : activeLower.skin;
        // Keep the existing 3x3 landscape across nearby sector crossings.
        // Its apron must still contain the entire 72-tile scenery window.
        if (skin != null && Math.abs(focusX-skin.sectorX*48-24)<=30
                && Math.abs(focusZ-skin.sectorZ*48-24)<=30 && skin.ground==height && activeLower.level==tag.level) {
            sx = skin.sectorX;
            sz = skin.sectorZ;
        }
        adoptForecast(atlas.revision, sx, sz, height, tag.level);
        int dx = tag.dx + (sx-tag.skin.sectorX)*48;
        int dz = tag.dz + (sz-tag.skin.sectorZ)*48;
        if (skin == null || skin.sectorX != sx || skin.sectorZ != sz || activeLower.level != tag.level
                || skin.ground != height) {
            // A round trip to street level clears the active page. Reuse only
            // static geometry already retained by the mesh cache. The new
            // page supplies its own offsets, holes and live scenery snapshot.
            synchronized (lowerMeshLock) {
                skin = retainedSkin;
                if (skin == null || !skin.general || skin.sectorX != sx || skin.sectorZ != sz
                        || skin.ground != height || !atlas.revision.equals(skin.revision)
                        || lowerMeshes[tag.level] == null) skin = null;
            }
            if (skin == null) {
                skin = new BuildingSkin(atlas.revision,sx,sz,2);
                skin.general = true;
                skin.ground = height;
                skin.street = new int[144*144];
                for (int story=0; story<tag.level; story++) addStory(skin,story,tag.level,false);
            }
        } else if (activeLower.dx == dx && activeLower.dz == dz) return activeLower;
        return activeLower = new BuildingSkin.Page(tag,skin,tag.level,dx,dz,tag.holes);
    }

    // A diagonal wall slices a tile. Keep just the terrain skirt at the
    // footprint boundary. Actors and scenery use the strict column test.
    private static boolean touchesOpen(boolean[][] open, int x, int z) {
        for (int i = Math.max(0,x-1); i<=Math.min(143,x+1); i++)
            for (int j = Math.max(0,z-1); j<=Math.min(143,z+1); j++)
                if (open[i][j]) return true;
        return false;
    }

    // Same winding as addTerrainTileGpuFaces. Only trim when the missing
    // corner agrees with the wall diagonal. Interior partitions keep both halves.
    private static int[] upperFloorVertices(TerrainModelInputSource source, int x, int z, int y) {
        int a = (x-48)*128, b = (z-48)*128;
        int wall = source.wallDiagonal(x,z);
        if (wall > 0 && wall < 24000 && wall != 12000) {
            FloorCut cut = source.floorCut(x,z,source.tileType2(x,z));
            if (wall > 12000) {
                if (cut == FloorCut.OMIT_00) return new int[]{a,-y,b+128, a+128,-y,b+128, a+128,-y,b};
                if (cut == FloorCut.OMIT_11) return new int[]{a+128,-y,b, a,-y,b, a,-y,b+128};
            } else {
                if (cut == FloorCut.OMIT_10) return new int[]{a,-y,b+128, a+128,-y,b+128, a,-y,b};
                if (cut == FloorCut.OMIT_01) return new int[]{a+128,-y,b, a,-y,b, a+128,-y,b+128};
            }
        }
        return new int[]{a+128,-y,b, a,-y,b, a,-y,b+128, a+128,-y,b+128};
    }

    void addStory(BuildingSkin skin, int story, int level, boolean exterior) {
        addStory(skin, story, level, exterior, null);
    }

    private void addStory(BuildingSkin skin, int story, int level, boolean exterior, TerrainPredictionSlice slice) {
        UpperWorld atlas = UpperWorld.INSTANCE;
        int ox = (skin.sectorX-1)*48, oz = (skin.sectorZ-1)*48;
        Sector[] window = atlas.window(story,skin.sectorX,skin.sectorZ);
        if (story == 0) applyBridgeDecorations(window);
        TerrainModelInputSource source = new TerrainModelInputSource(window);
        int[][] base = story == 0 ? null : new int[144][144];
        boolean[][] open = new boolean[144][144];
        for (int x=0; x<144; x++) for (int z=0; z<144; z++) {
            // Exterior walls can sit on the empty side of the floor boundary.
            open[x][z] = story == 0 ? atlas.groundVisible(ox+x,oz+z,level)
                : exterior || atlas.height(2,ox+x,oz+z)==0;
            if (story == 0) {
                skin.street[z*144+x] = source.tileElevation(x,z);
                continue;
            }
            int y = atlas.height(story,ox+x,oz+z);
            if (y <= 0 || (exterior && !atlas.isBuilding(story,ox+x,oz+z))) continue;
            base[x][z] = y;
            if (x<143) base[x+1][z] = y;
            if (z<143) base[x][z+1] = y;
            if (x<143 && z<143) base[x+1][z+1] = y;
            if (!open[x][z]) continue;
            int overlay = source.tileDecorationID(x,z);
            if (overlay <= 0 || overlay == 250 || overlay == 8) continue;
            int color = EntityHandler.getTileDef(overlay-1).getColour();
            skin.faces.add(new BuildingSkin.Face(story,level,Renderer3DMaterialFamily.TERRAIN,Scene.TRANSPARENT,color,
                upperFloorVertices(source,x,z,y),0,1));
        }
        if (story == 0) {
            TerrainModelInput input = buildTerrainModelInput(0,skin.sectorX,skin.sectorZ,window,slice);
            WorldGpuChunkMeshBuilder sink = new WorldGpuChunkMeshBuilder(0,skin.sectorX,skin.sectorZ,0,0,false);
            sink.landscape = skin;
            sink.landscapeThrough = level;
            int tiles = 0;
            for (TerrainTileFaceInput tile : input.tileFaces) {
                if (slice != null && (++tiles & 127) == 0) slice.checkpoint();
                if (touchesOpen(open,tile.x,tile.z)) addTerrainTileGpuFaces(sink,input,tile,-6144,-6144);
            }
        }
        for (WallSegmentInput segment : buildWallModelInput(window,base).segments) {
            int[] v = segment.vertexCoords;
            int x = Math.min(v[0],v[6])/128, z = Math.min(v[2],v[8])/128;
            if (base != null && (base[v[0]/128][v[2]/128]<=0 || base[v[6]/128][v[8]/128]<=0)) continue;
            if (!open[x][z] && !(segment.kind >= WallSegmentInput.DIAGONAL_A && touchesOpen(open,x,z))
                    && !(v[0]==v[6] && x>0 && open[x-1][z])
                    && !(v[2]==v[8] && z>0 && open[x][z-1])) continue;
            skin.faces.add(new BuildingSkin.Face(story,level,Renderer3DMaterialFamily.WALL,
                segment.frontTexture,segment.backTexture,offsetCoords(-6144,-6144,v),
                WallTextureMapping.start(segment.textureBottom,segment.textureTop,segment.textureHeight),
                WallTextureMapping.scale(segment.textureBottom,segment.textureTop,segment.textureHeight)));
        }
        for (RoofFaceInput face : buildRoofModelInput(window,base).faces) {
            int[] v = face.vertexCoords;
            int x = 0, z = 0;
            for (int i=0;i<v.length;i+=3) { x += v[i]; z += v[i+2]; }
            x = x/(v.length/3)/128;
            z = z/(v.length/3)/128;
            if (x<0 || z<0 || x>=144 || z>=144 || !open[x][z]) continue;
            if (story == 0 || (exterior
                    ? base[x][z]>0 && atlas.height(story+1,ox+x,oz+z)<=0
                    : atlas.height(story,ox+x,oz+z)>0))
                skin.faces.add(new BuildingSkin.Face(story,level,Renderer3DMaterialFamily.ROOF,
                    face.texture,Scene.TRANSPARENT,offsetCoords(-6144,-6144,v),0,1));
        }
    }

    private BuildingSkin retainedSkin;
	private Renderer3DWorldChunkFrame.ChunkMesh[] lowerMeshes;
	private Renderer3DWorldChunkFrame.ChunkMesh[][] lowerScenery;
	private LowerScenery[] lowerLayouts;
	private LowerScenery lastLowerLayout;
	private Renderer3DWorldChunkFrame lastLowerInput, lastLowerOutput;

	// Render-only clones. These never enter gameplay object arrays, picking or collision.
	public Renderer3DWorldChunkFrame withLowerScenery(Renderer3DWorldChunkFrame frame, LowerScenery layout,
			java.util.function.IntFunction<RSModel> cloneModel) {
        if (frame == null || sectors == null) return frame;
        NativeLayeredTerrainSnapshot current = nativeLayeredTerrainSnapshot;
        BuildingSkin.Page page = null;
		for (Sector sector : sectors) {
			if (sector instanceof BuildingSkin.Page) {
				page = (BuildingSkin.Page)sector;
				break;
			}
		}
        if (scene != null && current != null && current.getLevel() == 0 && nativeTerrainAuthorityOnlyActive
                && "global".equals(current.getWorldSpace())
                && UpperWorld.INSTANCE != null && UpperWorld.INSTANCE.revision.equals(current.getManifestSha256())) {
            if (!orsc.GameInterfaceSettings.upperFloorsHidden()) {
                int ground = -getElevation(playerX,playerZ);
                exteriors.sightline(playerX,ground-64,playerZ,scene.viewX(),scene.viewY(),scene.viewZ(),
                    viewOriginX,viewOriginZ);
                frame = exteriors.append(frame,focusX,focusZ,viewOriginX,viewOriginZ,Config.C_HIDE_ROOFS,
                    page != null && page.level == 0 && !BuildingSkin.covers(current, focusX, focusZ) ? page.skin : null);
            } else {
                exteriors.clearView();
            }
        } else {
            stoppedSince = 0;
            if (current == null || current.getLevel() != 1 || !"global".equals(current.getWorldSpace())) forecast = null;
            exteriors.clearView();
        }
		if (page != null && page.skin.general && !frame.getChunks().isEmpty()) {
            page = prepareLower(page);
            if (page == null) return frame;
            if (frame != regionBase || page != regionPage) {
                List<Renderer3DWorldChunkFrame.ChunkMesh> chunks = new ArrayList<>(frame.getChunks());
                chunks.add(lowerPresentation(page,chunks.get(0).getPlane()));
                regionOutput = Renderer3DWorldChunkFrame.fromChunks(chunks);
                regionBase = frame;
                regionPage = page;
            }
            frame = regionOutput;
        } else {
            activeLower = regionPage = null;
            regionBase = regionOutput = null;
        }
        if (page == null || page.level == 0 || layout == null || layout.regional() != page.skin.general) {
			lastLowerInput = lastLowerOutput = null;
			return frame;
		}
		synchronized (lowerMeshLock) {
			if (retainedSkin != page.skin) return frame;
			int level = page.level;
			Renderer3DWorldChunkFrame.ChunkMesh anchor = lowerMeshes[level];
			if (anchor == null || !frame.getChunks().contains(anchor)) return frame;
			if (frame == lastLowerInput && layout == lastLowerLayout) return lastLowerOutput;
			List<Renderer3DWorldChunkFrame.ChunkMesh> chunks = new ArrayList<>(frame.getChunks());
			for (int cell = 0; cell < LowerScenery.CELLS; cell++) {
				Renderer3DWorldChunkFrame.ChunkMesh mesh = lowerScenery[level][cell];
				if (!layout.matches(lowerLayouts[level], cell) || (mesh != null && mesh.getPlane() != anchor.getPlane())) {
					mesh = layout.empty(cell) ? null : layout.build(cell, page, anchor, cloneModel);
					lowerScenery[level][cell] = mesh;
				}
				if (mesh == null) continue;
				int dx = anchor.getVertexOffsetX() + mesh.getOriginWorldX() - anchor.getOriginWorldX();
				int dz = anchor.getVertexOffsetZ() + mesh.getOriginWorldZ() - anchor.getOriginWorldZ();
				mesh = mesh.rebaseStaticObjectPresentation(anchor.getCenterSectionX(), anchor.getCenterSectionY(),
					dx - mesh.getVertexOffsetX(), dz - mesh.getVertexOffsetZ());
				lowerScenery[level][cell] = mesh;
				chunks.add(mesh);
			}
			lastLowerLayout = lowerLayouts[level] = layout;
			lastLowerInput = frame;
			lastLowerOutput = Renderer3DWorldChunkFrame.fromChunks(chunks);
			return lastLowerOutput;
		}
	}

	private void resetLowerMeshes(BuildingSkin skin) {
		lowerMeshes = new Renderer3DWorldChunkFrame.ChunkMesh[skin.top + 1];
		lowerScenery = new Renderer3DWorldChunkFrame.ChunkMesh[skin.top + 1][LowerScenery.CELLS];
		lowerLayouts = new LowerScenery[skin.top + 1];
		lastLowerInput = lastLowerOutput = null;
		retainedSkin = skin;
	}

	private Renderer3DWorldChunkFrame.ChunkMesh buildLowerMesh(BuildingSkin skin, int level,
			int plane, boolean[] holes, TerrainPredictionSlice slice) {
		WorldGpuChunkMeshBuilder builder = new WorldGpuChunkMeshBuilder(
			plane, skin.sectorX + ACTIVE_SECTION_ORIGIN_OFFSET, skin.sectorZ + ACTIVE_SECTION_ORIGIN_OFFSET,
			skin.sectorX * SECTION_SIZE * 128, skin.sectorZ * SECTION_SIZE * 128, false);
		int offset = skin.datum(level);
		int faces = 0;
		for (BuildingSkin.Face face : skin.faces) {
			if (slice != null && (++faces & 127) == 0) slice.checkpoint();
			if (face.story >= level || face.through < level) continue;
			int[] xyz = face.xyz.clone();
			for (int i = 1; i < xyz.length; i += 3) xyz[i] += offset;
			builder.addFace(Renderer3DModelKind.WALL, face.material, face.front, face.back,
				xyz, face.lights, face.blend, face.strength, face.variation, face.start, face.scale);
		}
		// Close oblique sight lines at the column boundary without adding
		// hidden rooms, collision or interactive scenery to this floor.
		int shade = GenUtil.colorToResource(56, 48, 40);
		if (!skin.general) BuildingSkin.openingEdges(holes, skin.rise, xyz ->
			builder.addFace(Renderer3DModelKind.WALL, Renderer3DMaterialFamily.WALL,
				Scene.TRANSPARENT, shade, xyz, null));
		if (slice != null) slice.checkpoint();
		WorldGpuChunkMesh built = builder.build();
		if (slice != null) slice.checkpoint();
		return built.toRenderer3DWorldChunkMesh();
	}

	Renderer3DWorldChunkFrame.ChunkMesh lowerPresentation(BuildingSkin.Page page, int plane) {
		synchronized (lowerMeshLock) {
			BuildingSkin skin = page.skin;
			if (retainedSkin != skin) resetLowerMeshes(skin);
			Renderer3DWorldChunkFrame.ChunkMesh mesh = lowerMeshes[page.level];
			if (mesh == null || mesh.getPlane() != plane) {
				mesh = buildLowerMesh(skin, page.level, plane, page.holes, null);
			}
			return lowerMeshes[page.level] = mesh.rebasePresentation(
				page.dx * 128 - mesh.getVertexOffsetX(), page.dz * 128 - mesh.getVertexOffsetZ());
		}
	}

	private Renderer3DWorldChunkFrame.ChunkMesh
		prepareRenderer3DWorldChunkMesh(
			WorldModelProduct product,
			boolean includeTerrainGrid) {
		if (product == null || product.gpuChunkMesh == null) {
			return null;
		}
		BuildingSkin.Page page = product.wallInput == null ? null : product.wallInput.lower;
		int lowerY = page == null ? Integer.MIN_VALUE : page.skin.general ? 4096 : page.skin.datum(page.level);
		PreparedRendererChunkKey key = new PreparedRendererChunkKey(
			product.gpuChunkMesh, lowerY,
			includeTerrainGrid);
		/*
		 * Keep construction inside the cache monitor. Prediction and activation
		 * may meet at a boundary; serializing the rare miss prevents both
		 * threads from cloning and normalizing the same large mesh at once.
		 * A hit only holds this private four-entry lock for one map lookup.
		 */
		long cacheLockStartedNanos =
			RenderTelemetry.boundaryDiagnosticsNow();
		long cacheLockAcquiredNanos = 0L;
		long cacheLockReleasedNanos = 0L;
		Renderer3DWorldChunkFrame.ChunkMesh chunk;
		synchronized (preparedRendererChunkCacheLock) {
			if (cacheLockStartedNanos != 0L) {
				cacheLockAcquiredNanos = System.nanoTime();
			}
			chunk = preparedRendererChunkCache.get(key);
			if (chunk == null) {
				chunk = product.gpuChunkMesh.toRenderer3DWorldChunkMesh();
				chunk.setLowerSurfaceY(lowerY);
				if (includeTerrainGrid && product.terrainInput != null) {
					chunk.setWorldEditorTerrainGrid(
						LOCAL_TILE_COUNT,
						worldEditorTerrainGridHeights(product.terrainInput));
				}
				preparedRendererChunkCache.put(key, chunk);
			}
			if (cacheLockAcquiredNanos != 0L) {
				cacheLockReleasedNanos = System.nanoTime();
			}
		}
		RenderTelemetry.recordBoundaryLockWait(
			"prepared-renderer-chunk-cache",
			cacheLockStartedNanos,
			cacheLockAcquiredNanos == 0L
				? 0L : cacheLockAcquiredNanos - cacheLockStartedNanos);
		RenderTelemetry.recordBoundaryPhase(
			"lock-hold",
			"prepared-renderer-chunk-cache",
			cacheLockAcquiredNanos,
			cacheLockReleasedNanos == 0L
				? 0L : cacheLockReleasedNanos - cacheLockAcquiredNanos);
		return chunk;
	}

	private static int[] worldEditorTerrainGridHeights(TerrainModelInput input) {
		int[] heights = new int[input.vertices.length];
		for (int index = 0; index < heights.length; index++) {
			TerrainVertexInput vertex = input.vertices[index];
			heights[index] = vertex == null ? 0 : vertex.y;
		}
		return heights;
	}

	private static WorldGpuChunkMesh buildWorldGpuChunkMesh(
		int plane,
		int sectionX,
		int sectionY,
		TerrainModelInput terrainInput,
		WallModelInput wallInput,
		RoofModelInput roofInput,
		boolean includeRoofGeometry) {
		return buildWorldGpuChunkMesh(
			plane,
			sectionX,
			sectionY,
			terrainInput,
			wallInput,
			roofInput,
			includeRoofGeometry,
			true);
	}

	private static WorldGpuChunkMesh buildWorldGpuChunkMesh(
		int plane,
		int sectionX,
		int sectionY,
		TerrainModelInput terrainInput,
		WallModelInput wallInput,
		RoofModelInput roofInput,
		boolean includeRoofGeometry,
		boolean includePresentationEffects) {
		return buildWorldGpuChunkMesh(plane, sectionX, sectionY, terrainInput, wallInput, roofInput,
			includeRoofGeometry, includePresentationEffects, null);
	}

	private static WorldGpuChunkMesh buildWorldGpuChunkMesh(
		int plane, int sectionX, int sectionY, TerrainModelInput terrainInput,
		WallModelInput wallInput, RoofModelInput roofInput, boolean includeRoofGeometry,
		boolean includePresentationEffects, TerrainPredictionSlice slice) {
		int originWorldX = (sectionX - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE * 128;
		int originWorldZ = (sectionY - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE * 128;
		WorldGpuChunkMeshBuilder builder = new WorldGpuChunkMeshBuilder(
			plane,
			sectionX,
			sectionY,
			originWorldX,
			originWorldZ,
			includePresentationEffects);
		if (roofInput != null) {
			builder.setRoofCoverage(
				roofInput.roofCoverageBits,
				LOCAL_FACE_TILE_COUNT,
				roofInput.roofCoveredTileCount);
		}
		// The current chunk frame is the active 3x3 landscape product. Keep draw
		// vertices in the same local coordinate space as Scene camera offsets.
		int drawOriginX = 0;
		int drawOriginZ = 0;
		if (terrainInput != null) {
			addTerrainGpuChunkMesh(builder, terrainInput, drawOriginX, drawOriginZ, slice, wallInput);
		}
		addWallGpuChunkMesh(builder, wallInput, drawOriginX, drawOriginZ);
		if (slice != null) slice.checkpoint();
		if (includeRoofGeometry) {
			addRoofGpuChunkMesh(builder, roofInput, drawOriginX, drawOriginZ);
		}
		return builder.build();
	}

	private static void addTerrainGpuChunkMesh(
		WorldGpuChunkMeshBuilder builder,
		TerrainModelInput input,
		int drawOriginX,
		int drawOriginZ,
		TerrainPredictionSlice slice, WallModelInput walls) {
		int tiles = 0;
		for (TerrainTileFaceInput face : input.tileFaces) {
			if (walls.lower != null) {
				if (walls.voidTiles.get(face.x * LOCAL_TILE_COUNT + face.z)) continue;
				int x = face.x - walls.x, z = face.z - walls.z;
				if (x >= 0 && x < SECTION_SIZE && z >= 0 && z < SECTION_SIZE) {
					if (walls.lower.holes[x * SECTION_SIZE + z]) continue;
				}
			}
			if (face.lavaGlowEmitter) {
				addTerrainTileGlowEmitter(builder, input, face, drawOriginX, drawOriginZ);
			}
			addTerrainTileGpuFaces(builder, input, face, drawOriginX, drawOriginZ);
			if (slice != null && (++tiles & 127) == 0) slice.checkpoint();
		}

		for (TerrainOverlayFaceInput overlay : input.overlayFaces) {
			builder.addFace(
				Renderer3DModelKind.TERRAIN,
				overlay.materialFamily,
				overlay.texture,
				Scene.TRANSPARENT,
				offsetCoords(drawOriginX, drawOriginZ, overlay.vertexCoords),
				null);
		}
	}

	/** CheerpJ can schedule another Java task while this background builder is asleep. */
	private static final class TerrainPredictionSlice {
		private final java.util.function.BooleanSupplier cancelled;
		private long lastYield = System.nanoTime();

		TerrainPredictionSlice() { this(null); }
		TerrainPredictionSlice(java.util.function.BooleanSupplier cancelled) { this.cancelled = cancelled; }

		private void checkpoint() {
			if (cancelled != null && cancelled.getAsBoolean()) throw new CancellationException();
			if (System.nanoTime() - lastYield < (cancelled == null ? 8_000_000L : 2_000_000L)) return;
			try {
				Thread.sleep(cancelled == null ? 1L : 10L);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				throw new CancellationException("Terrain preparation was superseded");
			}
			lastYield = System.nanoTime();
		}
	}

	private static void addTerrainTileGlowEmitter(
		WorldGpuChunkMeshBuilder builder,
		TerrainModelInput input,
		TerrainTileFaceInput face,
		int drawOriginX,
		int drawOriginZ) {
		int baseIndex = face.z + face.x * LOCAL_TILE_COUNT;
		TerrainVertexInput southwest = input.vertices[baseIndex];
		TerrainVertexInput southeast = input.vertices[baseIndex + LOCAL_TILE_COUNT];
		TerrainVertexInput northwest = input.vertices[baseIndex + 1];
		TerrainVertexInput northeast = input.vertices[baseIndex + LOCAL_TILE_COUNT + 1];
		int centerY = (southwest.y + southeast.y + northwest.y + northeast.y) / 4;
		builder.addGlowEmitter(
			Renderer3DModelKind.TERRAIN,
			drawOriginX + face.x * 128 + 64,
			centerY,
			drawOriginZ + face.z * 128 + 64,
			LAVA_GLOW_RADIUS,
			LAVA_GLOW_COLOR,
			builder.plane == 0 ? LAVA_GLOW_INTENSITY : LAVA_GLOW_NON_OVERWORLD_INTENSITY);
	}

	private static void addTerrainTileGpuFaces(
		WorldGpuChunkMeshBuilder builder,
		TerrainModelInput input,
		TerrainTileFaceInput face,
		int drawOriginX,
		int drawOriginZ) {
		int x0z0 = face.x * LOCAL_TILE_COUNT + face.z;
		int x1z0 = x0z0 + LOCAL_TILE_COUNT;
		int x0z1 = x0z0 + 1;
		int x1z1 = x1z0 + 1;
		if (face.colorResource == face.res01 && face.slope == 0) {
			if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				addTerrainQuadByVertexIndex(builder, input, face, drawOriginX, drawOriginZ,
					x1z0, x0z0, x0z1, x1z1);
			}
			return;
		}

		if (face.bridge00_11 == 0) {
			if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				addTerrainTriangleByVertexIndex(builder, input, face, face.colorResource, drawOriginX, drawOriginZ,
					x1z0, x0z0, x0z1);
			}

			if (face.res01 != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				addTerrainTriangleByVertexIndex(builder, input, face, face.res01, drawOriginX, drawOriginZ,
					x0z1, x1z1, x1z0);
			}
			return;
		}

		if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
			addTerrainTriangleByVertexIndex(builder, input, face, face.colorResource, drawOriginX, drawOriginZ,
				x0z1, x1z1, x0z0);
		}

		if (face.res01 != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
			addTerrainTriangleByVertexIndex(builder, input, face, face.res01, drawOriginX, drawOriginZ,
				x1z0, x0z0, x1z1);
		}
	}

	private static void addTerrainQuadByVertexIndex(
		WorldGpuChunkMeshBuilder builder,
		TerrainModelInput input,
		TerrainTileFaceInput face,
		int drawOriginX,
		int drawOriginZ,
		int a,
		int b,
		int c,
		int d) {
		TerrainVertexInput va = input.vertices[a];
		TerrainVertexInput vb = input.vertices[b];
		TerrainVertexInput vc = input.vertices[c];
		TerrainVertexInput vd = input.vertices[d];
		builder.addFace(
			Renderer3DModelKind.TERRAIN,
			face.materialFamily,
			Scene.TRANSPARENT,
			face.colorResource,
			new int[] {
				drawOriginX + va.x, va.y, drawOriginZ + va.z,
				drawOriginX + vb.x, vb.y, drawOriginZ + vb.z,
				drawOriginX + vc.x, vc.y, drawOriginZ + vc.z,
				drawOriginX + vd.x, vd.y, drawOriginZ + vd.z
			},
			new int[] {va.light, vb.light, vc.light, vd.light},
			new int[] {face.blendColor(va, 3), face.blendColor(vb, 2), face.blendColor(vc, 1), face.blendColor(vd, 0)},
			new int[] {face.blendStrength(va, 3), face.blendStrength(vb, 2), face.blendStrength(vc, 1), face.blendStrength(vd, 0)},
			face.variationMask());
	}

	private static void addTerrainTriangleByVertexIndex(
		WorldGpuChunkMeshBuilder builder,
		TerrainModelInput input,
		TerrainTileFaceInput face,
		int fallbackColor,
		int drawOriginX,
		int drawOriginZ,
		int a,
		int b,
		int c) {
		TerrainVertexInput va = input.vertices[a];
		TerrainVertexInput vb = input.vertices[b];
		TerrainVertexInput vc = input.vertices[c];
		int qa = va.quadrantForTile(face.x, face.z);
		int qb = vb.quadrantForTile(face.x, face.z);
		int qc = vc.quadrantForTile(face.x, face.z);
		builder.addFace(
			Renderer3DModelKind.TERRAIN,
			face.materialFamily,
			Scene.TRANSPARENT,
			fallbackColor,
			new int[] {
				drawOriginX + va.x, va.y, drawOriginZ + va.z,
				drawOriginX + vb.x, vb.y, drawOriginZ + vb.z,
				drawOriginX + vc.x, vc.y, drawOriginZ + vc.z
			},
			new int[] {va.light, vb.light, vc.light},
			new int[] {face.blendColor(va, qa), face.blendColor(vb, qb), face.blendColor(vc, qc)},
			new int[] {face.blendStrength(va, qa), face.blendStrength(vb, qb), face.blendStrength(vc, qc)},
			face.water != null && fallbackColor != EntityHandler.WATER_TEXTURE ? 0 : face.variationMask());
	}

	private static void addWallGpuChunkMesh(
		WorldGpuChunkMeshBuilder builder,
		WallModelInput input,
		int drawOriginX,
		int drawOriginZ) {
		for (WallSegmentInput segment : input.segments) {
			builder.addFace(
				Renderer3DModelKind.WALL,
                Renderer3DMaterialClassifier.fallbackFor(Renderer3DModelKind.WALL),
				segment.frontTexture,
				segment.backTexture,
				offsetCoords(drawOriginX, drawOriginZ, segment.vertexCoords),
                null, null, null, 0,
                WallTextureMapping.start(segment.textureBottom, segment.textureTop, segment.textureHeight),
                WallTextureMapping.scale(segment.textureBottom, segment.textureTop, segment.textureHeight));
		}
	}

	private static void addRoofGpuChunkMesh(
		WorldGpuChunkMeshBuilder builder,
		RoofModelInput input,
		int drawOriginX,
		int drawOriginZ) {
		for (RoofFaceInput face : input.faces) {
			builder.addFace(
				Renderer3DModelKind.ROOF,
				face.texture,
				Scene.TRANSPARENT,
				offsetCoords(drawOriginX, drawOriginZ, face.vertexCoords),
				null);
		}
	}

	private static int[] offsetCoords(int offsetX, int offsetZ, int[] localCoords) {
		int[] offsetCoords = localCoords == null ? new int[0] : localCoords.clone();
		for (int coord = 0; coord + 2 < offsetCoords.length; coord += 3) {
			offsetCoords[coord] += offsetX;
			offsetCoords[coord + 2] += offsetZ;
		}
		return offsetCoords;
	}

	private static TerrainModelInput applyWallEndpointShadows(
		TerrainModelInput input,
		WallModelInput wallInput) {
		if (input == null || wallInput == null || wallInput.segments.length == 0) {
			return input;
		}
		TerrainVertexInput[] vertices = input.vertices.clone();
		boolean changed = false;
		for (WallSegmentInput segment : wallInput.segments) {
			changed |= applyTerrainVertexLight(vertices, segment.vertexCoords[0] / 128, segment.vertexCoords[2] / 128, 40);
			changed |= applyTerrainVertexLight(vertices, segment.vertexCoords[9] / 128, segment.vertexCoords[11] / 128, 40);
		}
		return changed ? new TerrainModelInput(vertices, input.tileFaces, input.overlayFaces) : input;
	}

	private static boolean applyTerrainVertexLight(TerrainVertexInput[] vertices, int x, int z, int light) {
		if (!isLocalTile(x, z)) {
			return false;
		}
		int index = z + x * LOCAL_TILE_COUNT;
		if (index < 0 || index >= vertices.length) {
			return false;
		}
		TerrainVertexInput vertex = vertices[index];
		if (vertex == null || vertex.light == light) {
			return false;
		}
		vertices[index] = new TerrainVertexInput(
			vertex.x,
			vertex.y,
			vertex.z,
			light,
			vertex.terrainBlendColor,
			vertex.terrainBlendStrength,
			vertex.wallSideBlends);
		return true;
	}

	private TerrainModelInput buildTerrainModelInput(
		int plane,
		int sectionX,
		int sectionY,
		Sector[] sourceSectors) {
		return buildTerrainModelInput(plane, sectionX, sectionY, sourceSectors, null);
	}

	private TerrainModelInput buildTerrainModelInput(int plane, int sectionX, int sectionY,
		Sector[] sourceSectors, TerrainPredictionSlice slice) {
		TerrainModelInputSource source = new TerrainModelInputSource(sourceSectors);
		return new TerrainModelInput(
			collectTerrainVertexInputs(
				plane,
				sectionX,
				sectionY,
				source, slice),
			collectTerrainTileFaceInputs(plane, source, slice),
			collectTerrainOverlayFaceInputs(plane, source, slice));
	}

	private TerrainModelInput loadTerrainModelInput(int plane, int sectionX, int sectionY) {
		String key = terrainModelInputKey(plane, sectionX, sectionY);
		TerrainModelInput cached;
		synchronized (terrainModelInputCacheLock) {
			cached = terrainModelInputCache.get(key);
		}
		if (cached != null) {
			this.worldStreamManager.markTerrainInputCacheHit(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return cached;
		}

		CpuSectionWindow window = loadCpuSectionWindow(plane, sectionX, sectionY);
		TerrainModelInput built = buildTerrainModelInput(
			plane,
			sectionX,
			sectionY,
			window.sectors);
		if (!key.equals(terrainModelInputKey(plane, sectionX, sectionY))) {
			return built;
		}
		boolean storedBuilt = false;
		synchronized (terrainModelInputCacheLock) {
			cached = terrainModelInputCache.get(key);
			if (cached == null) {
				terrainModelInputCache.put(key, built);
				storedBuilt = true;
			}
		}
		if (storedBuilt) {
			this.worldStreamManager.markTerrainInputBuilt(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return built;
		}
		this.worldStreamManager.markTerrainInputCacheHit(
			plane,
			sectionX,
			sectionY,
			ACTIVE_SECTION_GRID,
			ACTIVE_SECTION_ORIGIN_OFFSET);
		return cached;
	}

	private TerrainVertexInput[] collectTerrainVertexInputs(
		int plane,
		int sectionX,
		int sectionY,
		TerrainModelInputSource source, TerrainPredictionSlice slice) {
		TerrainVertexInput[] vertices = new TerrainVertexInput[LOCAL_TILE_COUNT * LOCAL_TILE_COUNT];
		// Native upper floors have no base ground to blend.
		byte[] wallEdges = plane == 1 || plane == 2 ? null : collectTerrainBlendWallEdges(source, slice);
		int originTileX =
			(sectionX - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int originTileZ =
			(sectionY - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		for (int x = 0; x < LOCAL_TILE_COUNT; ++x) {
			if (slice != null) slice.checkpoint();
			for (int z = 0; z < LOCAL_TILE_COUNT; ++z) {
				int y = -source.tileElevation(x, z);
				if (source.tileDecorationID(x, z) > 0
					&& tileDecorationType(source.tileDecorationID(x, z)) == 4) {
					y = 0;
				}
				if (source.tileDecorationID(x - 1, z) > 0
					&& tileDecorationType(source.tileDecorationID(x - 1, z)) == 4) {
					y = 0;
				}

				if (source.tileDecorationID(x, z - 1) > 0
					&& tileDecorationType(source.tileDecorationID(x, z - 1)) == 4) {
					y = 0;
				}

				if (source.tileDecorationID(x - 1, z - 1) > 0
					&& tileDecorationType(source.tileDecorationID(x - 1, z - 1)) == 4) {
					y = 0;
				}

				int light = TerrainVertexLightVariation.forWorldVertex(
					plane,
					Math.addExact(originTileX, x),
					Math.addExact(originTileZ, z));
				TerrainVertexBlendInput blend = TerrainVertexBlendInput.NONE;
				TerrainVertexBlendInput[] wallSideBlends = null;
				int vertex = x * LOCAL_TILE_COUNT + z;
				if (wallEdges != null) {
					int edges = wallEdges[vertex];
					if (edges == 0) {
						blend = terrainVertexBlendInput(source, x, z, ALL_TERRAIN_BLEND_QUADRANTS);
					} else if (edges != ALL_TERRAIN_BLEND_QUADRANTS) {
						wallSideBlends = terrainWallSideBlends(source, x, z, edges);
					}
				}
				vertices[vertex] =
					new TerrainVertexInput(x * 128, y, z * 128, light,
						blend == TerrainVertexBlendInput.NONE ? -1 : blend.color, blend.strength, wallSideBlends);
			}
		}
		return vertices;
	}

	private static boolean isTerrainBlendWall(int packedWall) {
		if (packedWall <= 0) return false;
		DoorDef wall = EntityHandler.getDoorDef(packedWall - 1);
		return wall != null && wall.getUnknown() == 0 && wall.getWallObjectHeight() > 0;
	}

	// Bits mark the edges between consecutive quadrants around this vertex:
	// (-X,-Z), (+X,-Z), (+X,+Z), (-X,+Z).
	private static byte[] collectTerrainBlendWallEdges(TerrainModelInputSource source, TerrainPredictionSlice slice) {
		byte[] edges = new byte[LOCAL_TILE_COUNT * LOCAL_TILE_COUNT];
		for (int x = 0; x < LOCAL_FACE_TILE_COUNT; x++) {
			if (slice != null) slice.checkpoint();
			for (int z = 0; z < LOCAL_FACE_TILE_COUNT; z++) {
				Tile tile = source.tile(x, z);
				if (tile == null) continue;
				int vertex = x * LOCAL_TILE_COUNT + z;
				if (isTerrainBlendWall(tile.horizontalWall & 0xff)) {
					edges[vertex] |= 4;
					edges[vertex + 1] |= 1;
				}
				if (isTerrainBlendWall(tile.verticalWall & 0xff)) {
					edges[vertex] |= 2;
					edges[vertex + LOCAL_TILE_COUNT] |= 8;
				}
				// A diagonal crosses a tile corner's quadrant. Use the authored tile
				// colors at that endpoint so neither triangle samples across the wall.
				int diagonal = tile.diagonalWalls;
				if (diagonal > 0 && diagonal < 12000 && isTerrainBlendWall(diagonal)) {
					edges[vertex + LOCAL_TILE_COUNT] = ALL_TERRAIN_BLEND_QUADRANTS;
					edges[vertex + 1] = ALL_TERRAIN_BLEND_QUADRANTS;
				} else if (diagonal > 12000 && diagonal < 24000 && isTerrainBlendWall(diagonal - 12000)) {
					edges[vertex] = ALL_TERRAIN_BLEND_QUADRANTS;
					edges[vertex + LOCAL_TILE_COUNT + 1] = ALL_TERRAIN_BLEND_QUADRANTS;
				}
			}
		}
		return edges;
	}

	private TerrainVertexBlendInput[] terrainWallSideBlends(
		TerrainModelInputSource source, int x, int z, int wallEdges) {
		// At the end of a single wall, keep the two sides separate at this
		// vertex. Blending can resume at neighboring, unobstructed vertices.
		if (Integer.bitCount(wallEdges) == 1) {
			wallEdges |= (wallEdges << 2 | wallEdges >>> 2) & ALL_TERRAIN_BLEND_QUADRANTS;
		}
		TerrainVertexBlendInput[] blends = new TerrainVertexBlendInput[4];
		int quadrant = (Integer.numberOfTrailingZeros(wallEdges) + 1) & 3;
		int sampleMask = 0;
		for (int i = 0; i < 4; i++, quadrant = (quadrant + 1) & 3) {
			sampleMask |= 1 << quadrant;
			if ((wallEdges & 1 << quadrant) != 0) {
				TerrainVertexBlendInput blend = terrainVertexBlendInput(source, x, z, sampleMask);
				for (int samples = sampleMask; samples != 0; samples &= samples - 1) {
					blends[Integer.numberOfTrailingZeros(samples)] = blend;
				}
				sampleMask = 0;
			}
		}
		return blends;
	}

	private TerrainVertexBlendInput terrainVertexBlendInput(
		TerrainModelInputSource source,
		int vertexX,
		int vertexZ,
		int sampleMask) {
		int red = 0;
		int green = 0;
		int blue = 0;
		int count = 0;
		int firstColor = -1;
		boolean varied = false;
		for (int samples = sampleMask; samples != 0; samples &= samples - 1) {
			int quadrant = Integer.numberOfTrailingZeros(samples);
			int tileX = vertexX - 1 + ((quadrant + 1) & 2) / 2;
			int tileZ = vertexZ - 1 + quadrant / 2;
			if (!isLocalFaceTile(tileX, tileZ)) {
				continue;
			}
			int resource = blendableTerrainColor(source.tile(tileX, tileZ));
			if (resource == Scene.TRANSPARENT) {
				continue;
			}
			int color = resourceToRgb(resource) & 0xffffff;
			if (firstColor < 0) {
				firstColor = color;
			} else if (firstColor != color) {
				varied = true;
			}
			red += (color >> 16) & 0xff;
			green += (color >> 8) & 0xff;
			blue += color & 0xff;
			count++;
		}
		if (count <= 0 || firstColor < 0) {
			return TerrainVertexBlendInput.NONE;
		}
		if (!varied) {
			return new TerrainVertexBlendInput(firstColor, 0);
		}
		int blendedColor = ((red / count) << 16) | ((green / count) << 8) | (blue / count);
		return new TerrainVertexBlendInput(blendedColor, 255);
	}

	private int blendableTerrainColor(Tile tile) {
		int overlay = tile == null ? 0 : tile.groundOverlay & 0xff;
		if (WorldBuilderTerrainOverlay.usesBaseColor(overlay)) {
			return this.colorToResource[tile == null ? 0 : tile.groundTexture & 0xff];
		}
		TileDef definition = EntityHandler.getTileDef(overlay - 1);
		return definition != null && definition.isBlendedColour()
			? definition.getColour()
			: Scene.TRANSPARENT;
	}

	private TextureFeather textureFeather(TerrainModelInputSource source, int x, int z, TileDef surface) {
		int diagonal = source.wallDiagonal(x, z);
		if (diagonal > 0 && diagonal < 24000
			&& isTerrainBlendWall(diagonal < 12000 ? diagonal : diagonal - 12000)) {
			return TextureFeather.NONE;
		}

		int edges = 0, corners = 0, textureSlots = 0, red = 0, green = 0, blue = 0;
		// Bit order matches the shader distances: -X, +X, -Z, +Z.
		for (int direction = 0; direction < 4; direction++) {
			int nextX = x + (direction == 0 ? -1 : direction == 1 ? 1 : 0);
			int nextZ = z + (direction == 2 ? -1 : direction == 3 ? 1 : 0);
			if (!isLocalFaceTile(nextX, nextZ)) continue;
			Tile neighbor = source.tile(nextX, nextZ);
			if (neighbor == null || !isTerrainFeatherEdgeOpen(source, x, z, nextX, nextZ)) continue;
			int color = featherNeighborColor(neighbor, surface);
			if (color < 0) continue;
			edges |= 1 << direction;
			if (color == TEXTURE_NEIGHBOR) {
				textureSlots |= 1 << direction;
				color = surface.getFeatherNeighborRgb();
			}
			red += (color >> 16) & 255;
			green += (color >> 8) & 255;
			blue += color & 255;
		}
		// Where two connected path tiles meet at a bend, the exposed
		// diagonal rounds off the inside of the bend.
		for (int corner = 0; corner < 4; corner++) {
			int dx = corner == 1 || corner == 2 ? 1 : -1;
			int dz = corner >= 2 ? 1 : -1;
			int nextX = x + dx, nextZ = z + dz;
			if (!isLocalFaceTile(nextX, nextZ)) continue;
			if (!hasSameFeatherMaterial(source.tile(nextX, z), surface)
				|| !hasSameFeatherMaterial(source.tile(x, nextZ), surface)) continue;
			Tile neighbor = source.tile(nextX, nextZ);
			if (neighbor == null) continue;
			int color = featherNeighborColor(neighbor, surface);
			if (color < 0 || !isTerrainFeatherEdgeOpen(source, x, z, nextX, z)
				|| !isTerrainFeatherEdgeOpen(source, x, z, x, nextZ)
				|| !isTerrainFeatherEdgeOpen(source, nextX, z, nextX, nextZ)
				|| !isTerrainFeatherEdgeOpen(source, x, nextZ, nextX, nextZ)) continue;
			corners |= 1 << corner;
			if (color == TEXTURE_NEIGHBOR) {
				// A corner needs both adjacent tiles to match this surface. Its
				// outgoing side is therefore unused. Reuse that bit (-X,-Z,+X,+Z)
				// so the browser's compact blend attribute still fits in one byte.
				int slot = ((corner & 1) << 1) | (corner >> 1);
				textureSlots |= 1 << slot;
				color = surface.getFeatherNeighborRgb();
			}
			red += (color >> 16) & 255;
			green += (color >> 8) & 255;
			blue += color & 255;
		}
		int count = Integer.bitCount(edges) + Integer.bitCount(corners);
		if (count == 0) return TextureFeather.NONE;
		return new TextureFeather(edges, corners, textureSlots, ((red / count) << 16) | ((green / count) << 8) | (blue / count));
	}

	private static boolean isTerrainFeatherEdgeOpen(TerrainModelInputSource source, int x, int z, int nextX, int nextZ) {
		return !isTerrainBlendWall(x == nextX
			? source.verticalWall(x, Math.max(z, nextZ))
			: source.horizontalWall(Math.max(x, nextX), z));
	}

	private static boolean hasSameFeatherMaterial(Tile neighbor, TileDef surface) {
		if (neighbor == null) return false;
		TileDef definition = EntityHandler.getTileDef((neighbor.groundOverlay & 0xff) - 1);
		return definition != null && definition.isFeatheredTexture() && definition.getColour() == surface.getColour();
	}

	private static final int TEXTURE_NEIGHBOR = 1 << 24;

	private int featherNeighborColor(Tile neighbor, TileDef surface) {
		int resource = blendableTerrainColor(neighbor);
		if (resource != Scene.TRANSPARENT) return resourceToRgb(resource);
		int targetTexture = surface.getFeatherNeighborTexture();
		int targetRgb = surface.getFeatherNeighborRgb();
		if (targetTexture < 0 || targetRgb < 0 || targetRgb > 0xffffff) return -1;
		int overlay = neighbor.groundOverlay & 0xff;
		TileDef definition = EntityHandler.getTileDef(overlay - 1);
		return definition != null && definition.getColour() == targetTexture ? TEXTURE_NEIGHBOR : -1;
	}

	private static int tileDecorationType(int rawOverlay) {
		if (WorldBuilderTerrainOverlay.isBlockingBaseColor(rawOverlay)) {
			return 6;
		}
		return Objects.requireNonNull(
			EntityHandler.getTileDef(rawOverlay - 1)).getTileValue();
	}

	private static int resourceToRgb(int resource) {
		if (resource == Scene.TRANSPARENT) {
			return 0;
		}
		if (resource >= 0) {
			return resource;
		}

		int encoded = -(resource + 1);
		int red = (encoded & 0x7C00) >> 10;
		int green = (encoded & 0x3E0) >> 5;
		int blue = encoded & 0x1F;
		return (red << 19) + (green << 11) + (blue << 3);
	}

	private TerrainTileFaceInput[] collectTerrainTileFaceInputs(int plane, TerrainModelInputSource source,
		TerrainPredictionSlice slice) {
		TerrainTileFaceInput[] faces = new TerrainTileFaceInput[LOCAL_FACE_TILE_COUNT * LOCAL_FACE_TILE_COUNT];
		int count = 0;
		for (int x = 0; x < LOCAL_FACE_TILE_COUNT; ++x) {
			if (slice != null) slice.checkpoint();
			for (int z = 0; z < LOCAL_FACE_TILE_COUNT; ++z) {
				int colorResource = this.colorToResource[source.terrainColour(x, z)];
				int res01 = colorResource;
				int defaultVal = colorResource;
				if (plane == 1 || plane == 2) {
					colorResource = Scene.TRANSPARENT;
					res01 = Scene.TRANSPARENT;
					defaultVal = Scene.TRANSPARENT;
				}

				byte bridge00_11 = 0;
				boolean collisionFullBlock = false;
				boolean collisionObject = false;
				boolean waterLike = false;
				int decorID = source.tileDecorationID(x, z);
				boolean terrainVariationEligible = plane != 1 && plane != 2
					&& WorldBuilderTerrainOverlay.usesBaseColor(decorID);
				TextureFeather feather = null;
				int[] water = null;
				boolean lavaGlowEmitter = decorID == LAVA_GLOW_OVERLAY_ID;
				if (WorldBuilderTerrainOverlay.isBlockingBaseColor(decorID)) {
					collisionFullBlock = true;
				} else if (decorID > 0) {
					TileDef definition = Objects.requireNonNull(EntityHandler.getTileDef(decorID - 1));
					int decorType = definition.getTileValue();
					boolean blendedColour = definition.isBlendedColour();
					boolean featheredTexture = definition.isFeatheredTexture();
					if (definition.getMixTexture() == EntityHandler.SWAMP_TEXTURE) {
						water = waterCorners(source, x, z, definition.getMixAmount());
					}
					if (featheredTexture) {
						feather = plane == 1 || plane == 2 ? TextureFeather.NONE : textureFeather(source, x, z, definition);
					}
					terrainVariationEligible = blendedColour && plane != 1 && plane != 2;
					waterLike = decorType == 4;
					int decorType2 = source.tileType2(x, z);
					colorResource = res01 = definition.getColour();
					if (decorType == 4) {
						colorResource = 1;
						res01 = 1;
						if (decorID == 12) {
							colorResource = 31;
							res01 = 31;
						}
					}

					if (decorType == 5) {
						if (source.wallDiagonal(x, z) > 0 && source.wallDiagonal(x, z) < 24000) {
							if (source.tileDecorationCacheVal(x - 1, z, defaultVal, colorToResource) != Scene.TRANSPARENT
								&& source.tileDecorationCacheVal(x, z - 1, defaultVal, colorToResource) != Scene.TRANSPARENT) {
								bridge00_11 = 0;
								colorResource = source.tileDecorationCacheVal(x - 1, z, defaultVal, colorToResource);
							} else if (source.tileDecorationCacheVal(x + 1, z, defaultVal, colorToResource) != Scene.TRANSPARENT
								&& source.tileDecorationCacheVal(x, z + 1, defaultVal, colorToResource) != Scene.TRANSPARENT) {
								res01 = source.tileDecorationCacheVal(x + 1, z, defaultVal, colorToResource);
								bridge00_11 = 0;
							} else if (source.tileDecorationCacheVal(x + 1, z, defaultVal, colorToResource) != Scene.TRANSPARENT
								&& source.tileDecorationCacheVal(x, z - 1, defaultVal, colorToResource) != Scene.TRANSPARENT) {
								res01 = source.tileDecorationCacheVal(x + 1, z, defaultVal, colorToResource);
								bridge00_11 = 1;
							} else if (source.tileDecorationCacheVal(x - 1, z, defaultVal, colorToResource) != Scene.TRANSPARENT
								&& source.tileDecorationCacheVal(x, z + 1, defaultVal, colorToResource) != Scene.TRANSPARENT) {
								bridge00_11 = 1;
								colorResource = source.tileDecorationCacheVal(x - 1, z, defaultVal, colorToResource);
							}
						}
					} else if (!blendedColour && (!featheredTexture || decorType == 2) && (decorType != 2
						|| source.wallDiagonal(x, z) > 0 && source.wallDiagonal(x, z) < 24000)) {
						switch (source.floorCut(x, z, decorType2)) {
							case OMIT_00: colorResource = defaultVal; break;
							case OMIT_11: res01 = defaultVal; break;
							case OMIT_10: res01 = defaultVal; bridge00_11 = 1; break;
							case OMIT_01: colorResource = defaultVal; bridge00_11 = 1; break;
							case NONE: break;
						}
					}

					collisionFullBlock = definition.getObjectType() != 0;
					collisionObject = decorType == 2;
				}

				int slope = source.tileElevation(x + 1, z + 1) - source.tileElevation(x, z)
					+ source.tileElevation(x, z + 1) - source.tileElevation(x + 1, z);
				faces[count++] = new TerrainTileFaceInput(
					x,
					z,
					bridge00_11,
					res01,
					colorResource,
					slope,
					source.pickableInvisibleOverlay(x, z),
					terrainVariationEligible,
					feather, water,
					lavaGlowEmitter,
					Renderer3DMaterialClassifier.classifyTerrain(waterLike, lavaGlowEmitter),
					collisionFullBlock,
					collisionObject);
			}
		}
		return faces;
	}

	private TerrainOverlayFaceInput[] collectTerrainOverlayFaceInputs(int plane, TerrainModelInputSource source,
		TerrainPredictionSlice slice) {
		List<TerrainOverlayFaceInput> overlays = new ArrayList<TerrainOverlayFaceInput>();
		for (int x = 1; x < LOCAL_FACE_TILE_COUNT; ++x) {
			if (slice != null) slice.checkpoint();
			for (int z = 1; z < LOCAL_FACE_TILE_COUNT; ++z) {
				if (source.tileDecorationID(x, z) > 0
					&& tileDecorationType(source.tileDecorationID(x, z)) == 4) {

					int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(source.tileDecorationID(x, z) - 1))
						.getColour();
					addTerrainOverlayFace(overlays, x, z, tileDecor, source.tileDecorationID(x, z),
						x * 128, -source.tileElevation(x, z), z * 128,
						(x + 1) * 128, -source.tileElevation(x + 1, z), z * 128,
						(x + 1) * 128, -source.tileElevation(x + 1, z + 1), (z + 1) * 128,
						x * 128, -source.tileElevation(x, z + 1), 128 + z * 128);
				} else if (source.tileDecorationID(x, z) == 0
					|| tileDecorationType(source.tileDecorationID(x, z)) != 3) {
					if (source.tileDecorationID(x, z + 1) > 0 && !source.editorPaintedOverlay(x,z+1)
						&& tileDecorationType(source.tileDecorationID(x, z + 1)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler
							.getTileDef(source.tileDecorationID(x, z + 1) - 1))
							.getColour();
						addTerrainOverlayFace(overlays, x, z, tileDecor, source.tileDecorationID(x, z + 1),
							x * 128, -source.tileElevation(x, z), z * 128,
							(x + 1) * 128, -source.tileElevation(x + 1, z), z * 128,
							128 + x * 128, -source.tileElevation(x + 1, z + 1), (z + 1) * 128,
							x * 128, -source.tileElevation(x, z + 1), z * 128 + 128);
					}

					if (source.tileDecorationID(x, z - 1) > 0 && !source.editorPaintedOverlay(x,z-1)
						&& tileDecorationType(source.tileDecorationID(x, z - 1)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler
							.getTileDef(source.tileDecorationID(x, z - 1) - 1))
							.getColour();
						addTerrainOverlayFace(overlays, x, z, tileDecor, source.tileDecorationID(x, z - 1),
							x * 128, -source.tileElevation(x, z), z * 128,
							(x + 1) * 128, -source.tileElevation(x + 1, z), z * 128,
							(x + 1) * 128, -source.tileElevation(x + 1, z + 1), (z + 1) * 128,
							x * 128, -source.tileElevation(x, z + 1), 128 + z * 128);
					}

					if (source.tileDecorationID(x + 1, z) > 0 && !source.editorPaintedOverlay(x+1,z)
						&& tileDecorationType(source.tileDecorationID(x + 1, z)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler
							.getTileDef(source.tileDecorationID(x + 1, z) - 1))
							.getColour();
						addTerrainOverlayFace(overlays, x, z, tileDecor, source.tileDecorationID(x + 1, z),
							x * 128, -source.tileElevation(x, z), z * 128,
							128 + x * 128, -source.tileElevation(x + 1, z), z * 128,
							(x + 1) * 128, -source.tileElevation(x + 1, z + 1), z * 128 + 128,
							x * 128, -source.tileElevation(x, z + 1), (z + 1) * 128);
					}

					if (source.tileDecorationID(x - 1, z) > 0 && !source.editorPaintedOverlay(x-1,z)
						&& tileDecorationType(source.tileDecorationID(x - 1, z)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler
							.getTileDef(source.tileDecorationID(x - 1, z) - 1))
							.getColour();
						addTerrainOverlayFace(overlays, x, z, tileDecor, source.tileDecorationID(x - 1, z),
							x * 128, -source.tileElevation(x, z), z * 128,
							(x + 1) * 128, -source.tileElevation(x + 1, z), z * 128,
							128 + x * 128, -source.tileElevation(x + 1, z + 1), z * 128 + 128,
							x * 128, -source.tileElevation(x, z + 1), (z + 1) * 128);
					}
				}
			}
		}
		return overlays.toArray(new TerrainOverlayFaceInput[overlays.size()]);
	}

	private void addTerrainOverlayFace(
		List<TerrainOverlayFaceInput> overlays,
		int x,
		int z,
		int texture,
		int decorationId,
		int... vertexCoords) {
		overlays.add(new TerrainOverlayFaceInput(
			x,
			z,
			texture,
			Renderer3DMaterialClassifier.classifyTerrain(true, decorationId == LAVA_GLOW_OVERLAY_ID),
			vertexCoords));
	}

	private void emitTerrainProduct(TerrainModelInput input, RSModel worldMod) {
		publishTerrainAuthorityProduct(input, null);
		emitTerrainVertices(input, worldMod);
		emitTerrainFaceProduct(input, worldMod);
	}

	private void publishTerrainAuthorityProduct(
		TerrainModelInput input,
		NativeMinimapRaster nativeMinimap) {
		for (TerrainTileFaceInput face : input.tileFaces) {
			applyTerrainFaceCollision(this.collisionFlags, face);
			if (!minimapEnabled) continue;
			if (nativeMinimap == null) {
				this.drawMinimapTile(
					face.x,
					face.z,
					face.bridge00_11,
					face.res01,
					face.colorResource);
			} else {
				this.drawMinimapTile(nativeMinimap, face);
			}
		}
		if (minimapEnabled) {
			for (TerrainOverlayFaceInput overlay : input.overlayFaces) {
				if (nativeMinimap == null) {
					this.drawMinimapTile(
						overlay.x,
						overlay.z,
						0,
						overlay.texture,
						overlay.texture);
				} else {
					this.drawMinimapTile(
						nativeMinimap,
						overlay.x,
						overlay.z,
						0,
						overlay.texture,
						overlay.texture);
				}
			}
		}
		this.publishTerrainElevationProduct();
	}

	private static void applyTerrainFaceCollision(int[][] flags, TerrainTileFaceInput face) {
		if (face.collisionFullBlock) flags[face.x][face.z] |= CollisionFlag.FULL_BLOCK_C;
		if (face.collisionObject) flags[face.x][face.z] |= CollisionFlag.OBJECT;
	}

	private void emitTerrainVertices(TerrainModelInput input, RSModel worldMod) {
		for (TerrainVertexInput vertex : input.vertices) {
			int vID = worldMod.insertVertex(vertex.x, vertex.y, vertex.z);
			worldMod.setVertexLightOther(vID, vertex.light);
		}
	}

	private void emitTerrainFaceProduct(TerrainModelInput input, RSModel worldMod) {
		for (TerrainTileFaceInput face : input.tileFaces) {
			emitTerrainTileFace(worldMod, face);
		}

		for (TerrainOverlayFaceInput overlay : input.overlayFaces) {
			int[] indices = new int[4];
			for (int i = 0; i < 4; i++) {
				int offset = i * 3;
				indices[i] = worldMod.insertVertex(
					overlay.vertexCoords[offset],
					overlay.vertexCoords[offset + 1],
					overlay.vertexCoords[offset + 2]);
			}
			int faceID = worldMod.insertFace(4, indices, overlay.texture, Scene.TRANSPARENT, false);
			this.faceTileX[faceID] = overlay.x;
			this.faceTileZ[faceID] = overlay.z;
			worldMod.facePickIndex[faceID] = faceID + 200000;
		}
	}

	private void emitTerrainTileFace(RSModel worldMod, TerrainTileFaceInput face) {
		if (face.colorResource == face.res01 && face.slope == 0) {
			if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				int[] faceIndicies = new int[]{face.z - (-(face.x * LOCAL_TILE_COUNT) - LOCAL_TILE_COUNT),
					face.z + face.x * LOCAL_TILE_COUNT, 1 + face.x * LOCAL_TILE_COUNT + face.z,
					face.z - (-(face.x * LOCAL_TILE_COUNT) - LOCAL_TILE_COUNT) + 1};
				int faceID = worldMod.insertFace(4, faceIndicies, Scene.TRANSPARENT, face.colorResource, false);
				this.faceTileX[faceID] = face.x;
				this.faceTileZ[faceID] = face.z;
				worldMod.facePickIndex[faceID] = faceID + 200000;
			}
			return;
		}

		int[] faceIndicies = new int[3];
		int[] faceIndices2 = new int[3];
		if (face.bridge00_11 == 0) {
			if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				faceIndicies[1] = face.x * LOCAL_TILE_COUNT + face.z;
				faceIndicies[0] = LOCAL_TILE_COUNT + face.z + face.x * LOCAL_TILE_COUNT;
				faceIndicies[2] = 1 + face.z + face.x * LOCAL_TILE_COUNT;
				int faceID = worldMod.insertFace(3, faceIndicies, Scene.TRANSPARENT, face.colorResource, false);
				this.faceTileX[faceID] = face.x;
				this.faceTileZ[faceID] = face.z;
				worldMod.facePickIndex[faceID] = faceID + 200000;
			}

			if (face.res01 != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
				faceIndices2[2] = face.z + face.x * LOCAL_TILE_COUNT + LOCAL_TILE_COUNT;
				faceIndices2[1] = LOCAL_TILE_COUNT + 1 + face.x * LOCAL_TILE_COUNT + face.z;
				faceIndices2[0] = 1 + face.x * LOCAL_TILE_COUNT + face.z;
				int faceID = worldMod.insertFace(3, faceIndices2, Scene.TRANSPARENT, face.res01, false);
				this.faceTileX[faceID] = face.x;
				this.faceTileZ[faceID] = face.z;
				worldMod.facePickIndex[faceID] = faceID + 200000;
			}
			return;
		}

		if (face.colorResource != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
			faceIndicies[2] = face.z + face.x * LOCAL_TILE_COUNT;
			faceIndicies[1] = LOCAL_TILE_COUNT + face.x * LOCAL_TILE_COUNT + face.z + 1;
			faceIndicies[0] = 1 + face.x * LOCAL_TILE_COUNT + face.z;
			int faceID = worldMod.insertFace(3, faceIndicies, Scene.TRANSPARENT, face.colorResource, false);
			this.faceTileX[faceID] = face.x;
			this.faceTileZ[faceID] = face.z;
			worldMod.facePickIndex[faceID] = 200000 + faceID;
		}

		if (face.res01 != Scene.TRANSPARENT || face.pickableInvisibleOverlay) {
			faceIndices2[1] = face.z + face.x * LOCAL_TILE_COUNT;
			faceIndices2[2] = face.z - (-(face.x * LOCAL_TILE_COUNT) - (LOCAL_TILE_COUNT + 1));
			faceIndices2[0] = face.x * LOCAL_TILE_COUNT + face.z + LOCAL_TILE_COUNT;
			int faceID = worldMod.insertFace(3, faceIndices2, Scene.TRANSPARENT, face.res01, false);
			this.faceTileX[faceID] = face.x;
			this.faceTileZ[faceID] = face.z;
			worldMod.facePickIndex[faceID] = faceID + 200000;
		}
	}

	private void publishTerrainProduct(RSModel worldMod) {
		worldMod.setDiffuseLightAndColor(-50, -10, -50, 40, 48, true, 105);
		this.modelLandscapeGrid = this.modelAccumulate.divideModelByGrid(0, MODEL_GRID_AXIS,
			MODEL_GRID_WORLD_SIZE, 112, MODEL_GRID_COUNT, MODEL_SPLIT_VERTEX_LIMIT,
			MODEL_GRID_WORLD_SIZE, false, 0);
		tagRenderer3DModels(this.modelLandscapeGrid, Renderer3DModelKind.TERRAIN);

		for (int x = 0; x < MODEL_GRID_COUNT; ++x) {
			this.scene.addModel(this.modelLandscapeGrid[x]);
		}

		this.publishTerrainElevationProduct();
	}

	private void publishTerrainElevationProduct() {
		for (int x = 0; x < LOCAL_TILE_COUNT; ++x) {
			for (int z = 0; z < LOCAL_TILE_COUNT; ++z) {
				this.tileElevationCache[x][z] = this.getTileElevation(x, z);
			}
		}
	}

	private WallModelInput loadWallModelInput(int plane, int sectionX, int sectionY) {
		String key = wallModelInputKey(plane, sectionX, sectionY);
		WallModelInput cached;
		synchronized (wallModelInputCacheLock) {
			cached = wallModelInputCache.get(key);
		}
		if (cached != null) {
			this.worldStreamManager.markWallInputCacheHit(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return cached;
		}

		CpuSectionWindow window = loadCpuSectionWindow(plane, sectionX, sectionY);
		WallModelInput built = buildWallModelInput(window.sectors);
		if (!key.equals(wallModelInputKey(plane, sectionX, sectionY))) {
			return built;
		}
		boolean storedBuilt = false;
		synchronized (wallModelInputCacheLock) {
			cached = wallModelInputCache.get(key);
			if (cached == null) {
				wallModelInputCache.put(key, built);
				storedBuilt = true;
			}
		}
		if (storedBuilt) {
			this.worldStreamManager.markWallInputBuilt(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return built;
		}
		this.worldStreamManager.markWallInputCacheHit(
			plane,
			sectionX,
			sectionY,
			ACTIVE_SECTION_GRID,
			ACTIVE_SECTION_ORIGIN_OFFSET);
		return cached;
	}

	/**
	 * Compose an explicitly selected flat building in a common surface frame.
	 * Inputs are detached visual sectors, one per story, never collision pages.
	 * The active signed level is deliberately independent of the draw plane.
	 * This first path only accepts isolated single-sector buildings.
	 */
	BuildingExterior buildBuildingExterior(
		int sectionX, int sectionY, Sector[] stories, int supportWall, BuildingSkin skin) {
		if (stories.length == 0 || supportWall <= 0 || supportWall > EntityHandler.doorCount()) {
			throw new IllegalArgumentException("Missing building or support definition");
		}
		int rise = EntityHandler.getDoorDef(supportWall - 1).getWallObjectHeight();
		if (rise <= 0) throw new IllegalArgumentException("Invalid story height");
		Renderer3DWorldChunkFrame.ChunkMesh[] result =
			new Renderer3DWorldChunkFrame.ChunkMesh[stories.length];
		int[][] base = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
		Renderer3DWorldChunkFrame.ChunkMesh cap = null;
		int elevation = 0;
		for (int story = 0; story < stories.length; story++) {
			Sector floor = Objects.requireNonNull(stories[story]);
			int localHeight = floor.getTile(0).groundElevation;
			boolean supported = false;
			for (int i = 0; i < SECTION_SIZE * SECTION_SIZE; i++) {
				Tile tile = floor.getTile(i);
				if (tile.groundElevation != localHeight || (story > 0 && localHeight != 0)) {
					throw new IllegalArgumentException("Building requires a flat floor");
				}
				if (story + 1 < stories.length && tile.roofTexture != 0) {
					throw new IllegalArgumentException("Intermediate roof requires a separate section");
				}
				supported |= (tile.verticalWall & 255) == supportWall
					|| (tile.horizontalWall & 255) == supportWall
					|| tile.diagonalWalls == supportWall || tile.diagonalWalls == 12000 + supportWall;
			}
			if (!supported) throw new IllegalArgumentException("Missing story support");
			if (story == 0) elevation = Math.multiplyExact(localHeight, 3);
			for (int[] column : base) Arrays.fill(column, elevation);
			Sector[] window = new Sector[ACTIVE_SECTION_GRID * ACTIVE_SECTION_GRID];
			window[window.length / 2] = floor;
			WallModelInput walls = buildWallModelInput(window, base);
			if (story == 0) {
				skin.ground = elevation;
				skin.rise = rise;
			}
			int[] visibility = BuildingSkin.visibleThrough(stories, story);
			for (WallSegmentInput segment : walls.segments) {
				int[] xyz = offsetCoords(-SECTION_SIZE * 128, -SECTION_SIZE * 128, segment.vertexCoords);
				int through = BuildingSkin.wallThrough(visibility, xyz, skin.top);
				skin.faces.add(new BuildingSkin.Face(story, through, Renderer3DMaterialFamily.WALL,
					segment.frontTexture, segment.backTexture, xyz,
					WallTextureMapping.start(segment.textureBottom, segment.textureTop, segment.textureHeight),
					WallTextureMapping.scale(segment.textureBottom, segment.textureTop, segment.textureHeight)));
			}
			skin.addFloor(floor, elevation, story, colorToResource, visibility);
			result[story] = buildWorldGpuChunkMesh(0, sectionX, sectionY, null,
				walls, null, false).toRenderer3DWorldChunkMesh();
			if (story == stories.length - 1) {
				RoofModelInput roof = buildRoofModelInput(window, base);
				for (RoofFaceInput face : roof.faces) {
					skin.faces.add(new BuildingSkin.Face(story + 1, story + 1, Renderer3DMaterialFamily.ROOF,
						face.texture, Scene.TRANSPARENT,
						offsetCoords(-SECTION_SIZE * 128, -SECTION_SIZE * 128, face.vertexCoords), 0, 1));
				}
				for (int i = 0; i < skin.cover.length; i++) skin.cover[i] = floor.getTile(i).roofTexture != 0;
				if (roof.faces.length == 0) throw new IllegalArgumentException("Missing roof");
				cap = buildWorldGpuChunkMesh(0, sectionX, sectionY, null,
					new WallModelInput(new WallSegmentInput[0]), roof, true).toRenderer3DWorldChunkMesh();
			}
			elevation = Math.addExact(elevation, rise);
		}
		return new BuildingExterior(result, cap);
	}

	// Offline pilot bake. Reuse the native terrain triangulation, materials and
	// vertex shading. No ground-sector lookup or map decoding on stair changes.
	void bakeLowerLandscape(BuildingSkin skin, Sector[] window, int[] visibility) {
		applyBridgeDecorations(window);
		TerrainModelInput input = buildTerrainModelInput(0, skin.sectorX, skin.sectorZ, window);
		WorldGpuChunkMeshBuilder sink = new WorldGpuChunkMeshBuilder(0, skin.sectorX, skin.sectorZ, 0, 0, false);
		sink.landscape = skin;
		skin.faces.removeIf(f -> f.story == 0 && f.material == Renderer3DMaterialFamily.TERRAIN);
		for (TerrainTileFaceInput tile : input.tileFaces) {
			int x = tile.x - SECTION_SIZE, z = tile.z - SECTION_SIZE;
			if (x < 0 || z < -SECTION_SIZE || x >= BuildingSkin.WIDTH - 1 || z >= SECTION_SIZE * 2 - 1) continue;
			int through = skin.top;
			if (x < SECTION_SIZE && z >= 0 && z < SECTION_SIZE) {
				through = visibility[x * SECTION_SIZE + z];
				// Retain one ring under exposed edges, including the diagonal tower bases.
				for (int u = Math.max(0, x-1); u <= Math.min(SECTION_SIZE-1, x+1); u++)
					for (int v = Math.max(0, z-1); v <= Math.min(SECTION_SIZE-1, z+1); v++)
						through = Math.max(through, visibility[u * SECTION_SIZE + v]);
			}
			if (through == 0) continue;
			sink.landscapeThrough = through;
			addTerrainTileGpuFaces(sink, input, tile, -SECTION_SIZE * 128, -SECTION_SIZE * 128);
		}
	}

	private WallModelInput buildWallModelInput(Sector[] sourceSectors) {
		return buildWallModelInput(sourceSectors, null);
	}

	private WallModelInput buildWallModelInput(
		Sector[] sourceSectors,
		int[][] structuralBaseElevations) {
		TerrainModelInputSource source = new TerrainModelInputSource(sourceSectors);
		// The prepared ground view already owns these upper walls. Active floors
		// have no stacked base and must retain their interactive wall geometry.
		if (structuralBaseElevations != null) {
			for (int i = 0; i < sourceSectors.length; i++) {
				if (sourceSectors[i] instanceof BuildingSkin.Page && ((BuildingSkin.Page)sourceSectors[i]).level > 0) {
					Sector[] filtered = sourceSectors.clone();
					filtered[i] = null;
					source = new TerrainModelInputSource(filtered);
					break;
				}
			}
		}
		List<WallSegmentInput> segments = new ArrayList<WallSegmentInput>();
		for (int x = 0; x < LOCAL_FACE_TILE_COUNT; ++x) {
			for (int z = 0; z < LOCAL_FACE_TILE_COUNT; ++z) {
				addWallSegmentInput(segments, source, structuralBaseElevations,
					source.verticalWall(x, z), WallSegmentInput.VERTICAL, x, z,
					1 + x, z, x, z);
				addWallSegmentInput(segments, source, structuralBaseElevations,
					source.horizontalWall(x, z), WallSegmentInput.HORIZONTAL, x, z,
					x, z, x, 1 + z);

				int wall = source.wallDiagonal(x, z);
				if (wall > 0 && wall < 12000) {
					addWallSegmentInput(segments, source, structuralBaseElevations,
						wall, WallSegmentInput.DIAGONAL_A, x, z,
						x + 1, z, x, 1 + z);
				} else if (wall > 12000 && wall < 24000) {
					addWallSegmentInput(segments, source, structuralBaseElevations,
						wall - 12000, WallSegmentInput.DIAGONAL_B, x, z,
						x, z, x + 1, 1 + z);
				}
			}
		}
		WallModelInput result = new WallModelInput(segments.toArray(new WallSegmentInput[segments.size()]));
		if (structuralBaseElevations == null) {
			for (int i = 0; i < sourceSectors.length; i++) {
				if (!(sourceSectors[i] instanceof BuildingSkin.Page)) continue;
				BuildingSkin.Page page = (BuildingSkin.Page)sourceSectors[i];
				if (page.level <= 0) continue;
				result.lower = page;
				// A void tile on the camera side of the sector can occlude the entire lower street.
				result.voidTiles = new java.util.BitSet(LOCAL_TILE_COUNT * LOCAL_TILE_COUNT);
				for (int u = 0; u < LOCAL_FACE_TILE_COUNT; u++)
					for (int v = 0; v < LOCAL_FACE_TILE_COUNT; v++)
						if (source.tileDecorationID(u, v) == 8 || (page.skin.general && source.tileDecorationID(u,v)==0)) result.voidTiles.set(u * LOCAL_TILE_COUNT + v);
				result.x = page.dx;
				result.z = page.dz;
				break;
			}
		}
		return result;
	}

	private void addWallSegmentInput(
		List<WallSegmentInput> segments,
		TerrainModelInputSource source,
		int[][] structuralBaseElevations,
		int wall,
		int kind,
		int x,
		int z,
		int t2X,
		int t1Z,
		int t1X,
		int t2Z) {
		if (wall <= 0) {
			return;
		}
		int wallID = wall - 1;
		if (Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getUnknown() == 0 || this.showInvisibleWalls) {
			int height = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getWallObjectHeight();
			int frontTexture = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getModelVar2();
			int openingHeight = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getDoorOpeningHeight();
			int backTexture = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getModelVar3();
			int x1 = t1X * 128;
			int z1 = t1Z * 128;
			int x2 = t2X * 128;
			int z2 = t2Z * 128;
			int y1 = -structuralElevation(
				source, structuralBaseElevations, t1X, t1Z);
			int y2 = -structuralElevation(
				source, structuralBaseElevations, t2X, t2Z);
			int facePickIndex = Objects.requireNonNull(EntityHandler.getDoorDef(wallID)).getUnknown() == 5
				? 30000 + wallID
				: 0;
			int lowerHeight = EntityHandler.getDoorDef(wallID).getWallLowerHeight();
			for (int band = 0; band < (lowerHeight > 0 ? 2 : 1); band++) {
				int bottom = band == 0 ? openingHeight : lowerHeight;
				int top = band == 0 && lowerHeight > 0 ? lowerHeight : height;
				int front = band == 0 ? frontTexture : EntityHandler.getDoorDef(wallID).getWallUpperFront();
				int back = band == 0 ? backTexture : EntityHandler.getDoorDef(wallID).getWallUpperBack();
				segments.add(new WallSegmentInput(wallID, kind, x, z, front, back, facePickIndex,
					x1, y1 - bottom, z1,
					x1, y1 - top, z1,
					x2, y2 - top, z2,
					x2, y2 - bottom, z2));
                segments.get(segments.size() - 1).setTextureRange(bottom, top, height);
			}
		}
	}

	private static int structuralElevation(
		TerrainModelInputSource source,
		int[][] structuralBaseElevations,
		int x,
		int z) {
		return structuralBaseElevations == null
			? source.tileElevation(x, z)
			: structuralBaseElevations[x][z];
	}

	private void emitWallProduct(
		WallModelInput input,
		boolean showWallOnMinimap,
		NativeMinimapRaster nativeMinimap) {
		final int wallColor = 6316128;
		boolean drawMinimapWalls = minimapEnabled && showWallOnMinimap;
		for (WallSegmentInput segment : input.segments) {
			applyWallSegmentTerrainLight(segment);
			emitWallSegmentModel(this.modelAccumulate, segment);
			if (showWallOnMinimap && Objects.requireNonNull(EntityHandler.getDoorDef(segment.wallID)).getDoorType() != 0) {
				applyWallSegmentCollision(this.collisionFlags, segment);
			}
			if (drawMinimapWalls
				&& (nativeMinimap != null
					|| isLegacyMinimapFaceTile(segment.x, segment.z))) {
				if (nativeMinimap == null) {
					drawWallSegmentMinimap(segment, wallColor);
				} else {
					drawWallSegmentMinimap(
						nativeMinimap, segment, wallColor);
				}
			}
		}

		if (drawMinimapWalls && nativeMinimap == null) {
			this.minimapGraphics.copyPixelDataToSurface(GraphicsController.SPRITE_LAYER.MINIMAP, 0, 0,
				MINIMAP_PIXEL_SIZE, MINIMAP_PIXEL_SIZE);
		}
	}

	private static void emitWallSegmentModel(RSModel model, WallSegmentInput segment) {
		int[] indices = new int[4];
		for (int i = 0; i < indices.length; i++) {
			int offset = i * 3;
			indices[i] = model.insertVertex(segment.vertexCoords[offset], segment.vertexCoords[offset + 1], segment.vertexCoords[offset + 2]);
		}
		int face = model.insertFace(4, indices, segment.frontTexture, segment.backTexture, false);
		model.setFaceTextureURange(face, segment.textureBottom, segment.textureTop, segment.textureHeight);
		model.facePickIndex[face] = segment.facePickIndex;
	}

	private void applyWallSegmentTerrainLight(WallSegmentInput segment) {
		this.setVertexLightOther(segment.vertexCoords[0] / 128, segment.vertexCoords[2] / 128, 40);
		this.setVertexLightOther(segment.vertexCoords[9] / 128, segment.vertexCoords[11] / 128, 40);
	}

	private static void applyWallSegmentCollision(int[][] flags, WallSegmentInput segment) {
		if (segment.kind == WallSegmentInput.VERTICAL) {
			flags[segment.x][segment.z] |= CollisionFlag.WALL_NORTH;
			if (segment.z > 0) {
				flags[segment.x][segment.z - 1] |= CollisionFlag.WALL_SOUTH;
			}
		} else if (segment.kind == WallSegmentInput.HORIZONTAL) {
			flags[segment.x][segment.z] |= CollisionFlag.WALL_EAST;
			if (segment.x > 0) {
				flags[segment.x - 1][segment.z] |= CollisionFlag.WALL_WEST;
			}
		} else if (segment.kind == WallSegmentInput.DIAGONAL_A) {
			flags[segment.x][segment.z] |= CollisionFlag.FULL_BLOCK_B;
		} else if (segment.kind == WallSegmentInput.DIAGONAL_B) {
			flags[segment.x][segment.z] |= CollisionFlag.FULL_BLOCK_A;
		}
	}

	private void drawWallSegmentMinimap(WallSegmentInput segment, int wallColor) {
		if (segment.kind == WallSegmentInput.VERTICAL) {
			this.minimapGraphics.drawLineHoriz(segment.x * 3, segment.z * 3, 3, wallColor);
		} else if (segment.kind == WallSegmentInput.HORIZONTAL) {
			this.minimapGraphics.drawLineVert(segment.x * 3, segment.z * 3, wallColor, 3);
		} else if (segment.kind == WallSegmentInput.DIAGONAL_A) {
			this.minimapGraphics.setPixel(segment.x * 3, segment.z * 3, wallColor);
			this.minimapGraphics.setPixel(1 + segment.x * 3, 1 + segment.z * 3, wallColor);
			this.minimapGraphics.setPixel(segment.x * 3 + 2, 2 + segment.z * 3, wallColor);
		} else if (segment.kind == WallSegmentInput.DIAGONAL_B) {
			this.minimapGraphics.setPixel(2 + segment.x * 3, segment.z * 3, wallColor);
			this.minimapGraphics.setPixel(segment.x * 3 + 1, segment.z * 3 + 1, wallColor);
			this.minimapGraphics.setPixel(segment.x * 3, 2 + segment.z * 3, wallColor);
		}
	}

	private static void drawWallSegmentMinimap(
		NativeMinimapRaster raster,
		WallSegmentInput segment,
		int wallColor) {
		if (!raster.containsFace(segment.x, segment.z)) {
			return;
		}
		if (segment.kind == WallSegmentInput.VERTICAL) {
			raster.drawLineHoriz(
				segment.x * 3, segment.z * 3, 3, wallColor);
		} else if (segment.kind == WallSegmentInput.HORIZONTAL) {
			raster.drawLineVert(
				segment.x * 3, segment.z * 3, 3, wallColor);
		} else if (segment.kind == WallSegmentInput.DIAGONAL_A) {
			raster.setPixel(segment.x * 3, segment.z * 3, wallColor);
			raster.setPixel(
				segment.x * 3 + 1,
				segment.z * 3 + 1,
				wallColor);
			raster.setPixel(
				segment.x * 3 + 2,
				segment.z * 3 + 2,
				wallColor);
		} else if (segment.kind == WallSegmentInput.DIAGONAL_B) {
			raster.setPixel(
				segment.x * 3 + 2,
				segment.z * 3,
				wallColor);
			raster.setPixel(
				segment.x * 3 + 1,
				segment.z * 3 + 1,
				wallColor);
			raster.setPixel(
				segment.x * 3,
				segment.z * 3 + 2,
				wallColor);
		}
		raster.wallDraws++;
	}

	private void publishNativeMinimap(
		NativeMinimapRaster raster,
		int plane) {
		this.minimapGraphics.publishMinimapRaster(
			raster.pixels,
			NATIVE_MINIMAP_PIXEL_SIZE,
			NATIVE_MINIMAP_PIXEL_SIZE);
		System.out.println(
			"NATIVE_MINIMAP_RASTER"
				+ " plane=" + plane
				+ " faces=" + raster.faceDraws
				+ "/" + (NATIVE_MINIMAP_FACE_TILE_COUNT
					* NATIVE_MINIMAP_FACE_TILE_COUNT)
				+ " walls=" + raster.wallDraws
				+ " pixels=" + NATIVE_MINIMAP_PIXEL_SIZE
					+ "x" + NATIVE_MINIMAP_PIXEL_SIZE);
	}

	private void publishWallProduct(int plane) {
		this.modelWallGrid[plane] = splitWallModels(this.modelAccumulate);

		for (int x = 0; x < MODEL_GRID_COUNT; ++x) {
			this.scene.addModel(this.modelWallGrid[plane][x]);
		}
		this.modelAccumulate.resetFaceVertHead((int) 1);
	}

	private static RSModel[] splitWallModels(RSModel model) {
		model.setDiffuseLightAndColor(-50, -10, -50, 60, 24, false, 122);
		RSModel[] walls = model.divideModelByGrid(0, MODEL_GRID_AXIS,
			MODEL_GRID_WORLD_SIZE, -120, MODEL_GRID_COUNT, MODEL_SPLIT_VERTEX_LIMIT, MODEL_GRID_WORLD_SIZE, true, 0);
		tagRenderer3DModels(walls, Renderer3DModelKind.WALL);
		return walls;
	}

	private RoofModelInput loadRoofModelInput(int plane, int sectionX, int sectionY) {
		String key = roofModelInputKey(plane, sectionX, sectionY);
		RoofModelInput cached;
		synchronized (roofModelInputCacheLock) {
			cached = roofModelInputCache.get(key);
		}
		if (cached != null) {
			this.worldStreamManager.markRoofInputCacheHit(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return cached;
		}

		CpuSectionWindow window = loadCpuSectionWindow(plane, sectionX, sectionY);
		RoofModelInput built = buildRoofModelInput(window.sectors);
		if (!key.equals(roofModelInputKey(plane, sectionX, sectionY))) {
			return built;
		}
		boolean storedBuilt = false;
		synchronized (roofModelInputCacheLock) {
			cached = roofModelInputCache.get(key);
			if (cached == null) {
				roofModelInputCache.put(key, built);
				storedBuilt = true;
			}
		}
		if (storedBuilt) {
			this.worldStreamManager.markRoofInputBuilt(
				plane,
				sectionX,
				sectionY,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			return built;
		}
		this.worldStreamManager.markRoofInputCacheHit(
			plane,
			sectionX,
			sectionY,
			ACTIVE_SECTION_GRID,
			ACTIVE_SECTION_ORIGIN_OFFSET);
		return cached;
	}

	private RoofModelInput buildRoofModelInput(Sector[] sourceSectors) {
		return buildRoofModelInput(sourceSectors, null);
	}

	private RoofModelInput buildRoofModelInput(
		Sector[] sourceSectors,
		int[][] structuralBaseElevations) {
		TerrainModelInputSource source = new TerrainModelInputSource(sourceSectors);
		RoofElevationWorkspace elevations =
			this.prepareRoofElevationProduct(source, structuralBaseElevations);
		List<RoofFaceInput> faces = this.collectRoofFaceInputs(source, elevations);
		RoofCoverageTiles roofCoverage = collectRoofCoverageTiles(source);
		for (int i = 0; i < sourceSectors.length; i++) {
			if (!(sourceSectors[i] instanceof BuildingSkin.Page)) continue;
			BuildingSkin.Page page = (BuildingSkin.Page)sourceSectors[i];
			if (page.level != 0) continue;
			// Use normal diagonal-cut coverage without modifying the underlying map.
			Sector[] projected = sourceSectors.clone();
			projected[i] = page.copy();
			for (int j = 0; j < page.skin.cover.length; j++) {
				if (page.skin.cover[j]) projected[i].getTile(j).roofTexture = 1;
			}
			roofCoverage = collectRoofCoverageTiles(new TerrainModelInputSource(projected));
			break;
		}
		elevations.clearRoofMarkers();
		return new RoofModelInput(
			faces.toArray(new RoofFaceInput[faces.size()]),
			elevations.copyElevations(),
			roofCoverage.bits,
			roofCoverage.count);
	}

	private static RoofCoverageTiles collectRoofCoverageTiles(TerrainModelInputSource source) {
		int tiles = LOCAL_FACE_TILE_COUNT * LOCAL_FACE_TILE_COUNT;
		long[] bits = new long[RoofTileCoverage.presenceWords(tiles)];
		int count = 0;
		for (int x = 0; x < LOCAL_FACE_TILE_COUNT; x++) {
			for (int z = 0; z < LOCAL_FACE_TILE_COUNT; z++) {
				if (source.wallRoof(x, z) <= 0) {
					continue;
				}
				int bitIndex = z + x * LOCAL_FACE_TILE_COUNT;
				bits[bitIndex >>> 6] |= 1L << (bitIndex & 63);
				count++;
				int shape = roofCoverageShape(source, x, z);
				if (shape != RoofTileCoverage.FULL) {
					if (bits.length == RoofTileCoverage.presenceWords(tiles)) {
						bits = Arrays.copyOf(bits, RoofTileCoverage.shapedWords(tiles));
					}
					RoofTileCoverage.setHalf(bits, tiles, bitIndex, shape);
				}
			}
		}
		return new RoofCoverageTiles(bits, count);
	}

	private static int roofCoverageShape(TerrainModelInputSource source, int x, int z) {
		// Preserve the geometry's corner priority, including isolated diagonal roofs
		// whose two outside neighbours both lack roof tiles.
		int diagonal = source.wallDiagonal(x, z);
		if (diagonal > 0 && diagonal < 12000) {
			if (source.wallRoof(x + 1, z - 1) == 0) {
				return RoofTileCoverage.BELOW_DIAGONAL;
			}
			if (source.wallRoof(x - 1, z + 1) == 0) {
				return RoofTileCoverage.ABOVE_DIAGONAL;
			}
		} else if (diagonal > 12000 && diagonal < 24000) {
			if (source.wallRoof(x - 1, z - 1) == 0) {
				return RoofTileCoverage.ABOVE_ANTIDIAGONAL;
			}
			if (source.wallRoof(x + 1, z + 1) == 0) {
				return RoofTileCoverage.BELOW_ANTIDIAGONAL;
			}
		}
		return RoofTileCoverage.FULL;
	}

	private RoofElevationWorkspace prepareRoofElevationProduct(
		TerrainModelInputSource source,
		int[][] structuralBaseElevations) {
		RoofElevationWorkspace elevations =
			RoofElevationWorkspace.fromSource(source, structuralBaseElevations);
		for (int x = 0; x < LOCAL_FACE_TILE_COUNT; ++x) {
			for (int z = 0; z < LOCAL_FACE_TILE_COUNT; ++z) {
				int wall = source.verticalWall(x, z);
				if (wall > 0) {
					this.applyWallToElevationCache(elevations, wall - 1, x, z, x + 1, z);
				}

				wall = source.horizontalWall(x, z);
				if (wall > 0) {
					this.applyWallToElevationCache(elevations, wall - 1, x, z, x, z + 1);
				}

				wall = source.wallDiagonal(x, z);
				if (wall > 0 && wall < 12000) {
					this.applyWallToElevationCache(elevations, wall - 1, x, z, x + 1, z + 1);
				}

				if (wall > 12000 && wall < 24000) {
					this.applyWallToElevationCache(elevations, wall - 12001, x + 1, z, x, z + 1);
				}
			}
		}

		for (int x = 1; x < LOCAL_FACE_TILE_COUNT; ++x) {
			for (int z = 1; z < LOCAL_FACE_TILE_COUNT; ++z) {
				int roof = source.wallRoof(x, z);
				if (roof > 0) {
					int xp1 = x + 1;
					int xp12 = x + 1;
					int zp1 = z + 1;
					int zp12 = z + 1;
					int max = 0;
					int ec00 = elevations.get(x, z);
					int ec10 = elevations.get(xp1, z);
					int ec11 = elevations.get(xp12, zp1);
					int ec01 = elevations.get(x, zp12);

					if (ec00 > ROOF_ELEVATION_MARKER) {
						ec00 -= ROOF_ELEVATION_MARKER;
					}
					if (ec10 > ROOF_ELEVATION_MARKER) {
						ec10 -= ROOF_ELEVATION_MARKER;
					}
					if (ec11 > ROOF_ELEVATION_MARKER) {
						ec11 -= ROOF_ELEVATION_MARKER;
					}
					if (ec01 > ROOF_ELEVATION_MARKER) {
						ec01 -= ROOF_ELEVATION_MARKER;
					}

					if (ec00 > max) {
						max = ec00;
					}
					if (max < ec10) {
						max = ec10;
					}
					if (max < ec11) {
						max = ec11;
					}
					if (max < ec01) {
						max = ec01;
					}
					if (max >= ROOF_ELEVATION_MARKER) {
						max -= ROOF_ELEVATION_MARKER;
					}

					if (ec00 < ROOF_ELEVATION_MARKER) {
						elevations.set(x, z, max);
					} else {
						elevations.set(x, z, elevations.get(x, z) - ROOF_ELEVATION_MARKER);
					}

					if (ec10 < ROOF_ELEVATION_MARKER) {
						elevations.set(xp1, z, max);
					} else {
						elevations.set(xp1, z, elevations.get(xp1, z) - ROOF_ELEVATION_MARKER);
					}

					if (ec11 < ROOF_ELEVATION_MARKER) {
						elevations.set(xp12, zp1, max);
					} else {
						elevations.set(xp12, zp1, elevations.get(xp12, zp1) - ROOF_ELEVATION_MARKER);
					}

					if (ec01 < ROOF_ELEVATION_MARKER) {
						elevations.set(x, zp12, max);
					} else {
						elevations.set(x, zp12, elevations.get(x, zp12) - ROOF_ELEVATION_MARKER);
					}
				}
			}
		}
		return elevations;
	}

	private List<RoofFaceInput> collectRoofFaceInputs(TerrainModelInputSource source, RoofElevationWorkspace elevations) {
		List<RoofFaceInput> faces = new ArrayList<RoofFaceInput>();
		for (int x = 1; x < LOCAL_FACE_TILE_COUNT; ++x) {
			for (int z = 1; z < LOCAL_FACE_TILE_COUNT; ++z) {
				int roof = source.wallRoof(x, z);
				if (roof > 0) {
					int x10 = x + 1;
					int x11 = x + 1;
					int z11 = z + 1;
					int z01 = z + 1;
					int p00x = x * 128;
					int p00z = z * 128;

					int p10x = 128 + p00x;
					int p11z = 128 + p00z;
					int p01x = p00x;
					int p10z = p00z;
					int p11x = p10x;
					int p01z = p11z;

					int ec00 = elevations.get(x, z);
					int ec10 = elevations.get(x10, z);
					int ec11 = elevations.get(x11, z11);
					int ec01 = elevations.get(x, z01);
					int var32 = Objects.requireNonNull(EntityHandler.getElevationDef(roof - 1)).getUnknown1();
					if (source.hasRoofTile(x, z) && ec00 < ROOF_ELEVATION_MARKER) {
						ec00 += var32 + ROOF_ELEVATION_MARKER;
						elevations.set(x, z, ec00);
					}

					if (source.hasRoofTile(x10, z) && ec10 < ROOF_ELEVATION_MARKER) {
						ec10 += var32 + ROOF_ELEVATION_MARKER;
						elevations.set(x10, z, ec10);
					}

					if (source.hasRoofTile(x11, z11) && ec11 < ROOF_ELEVATION_MARKER) {
						ec11 += ROOF_ELEVATION_MARKER + var32;
						elevations.set(x11, z11, ec11);
					}

					if (ec10 >= ROOF_ELEVATION_MARKER) {
						ec10 -= ROOF_ELEVATION_MARKER;
					}

					if (ec11 >= ROOF_ELEVATION_MARKER) {
						ec11 -= ROOF_ELEVATION_MARKER;
					}

					if (source.hasRoofTile(x, z01) && ec01 < ROOF_ELEVATION_MARKER) {
						ec01 += var32 + ROOF_ELEVATION_MARKER;
						elevations.set(x, z01, ec01);
					}

					if (ec00 >= ROOF_ELEVATION_MARKER) {
						ec00 -= ROOF_ELEVATION_MARKER;
					}

					if (ec01 >= ROOF_ELEVATION_MARKER) {
						ec01 -= ROOF_ELEVATION_MARKER;
					}

					final byte eaveSize = 16;

					if (source.hasRoofStrut(x - 1, z)) {
						p00x -= eaveSize;
					}
					if (source.hasRoofStrut(x + 1, z)) {
						p00x += eaveSize;
					}
					if (source.hasRoofStrut(x, z - 1)) {
						p00z -= eaveSize;
					}
					if (source.hasRoofStrut(x, z + 1)) {
						p00z += eaveSize;
					}

					if (source.hasRoofStrut(x10 - 1, z)) {
						p10x -= eaveSize;
					}
					if (source.hasRoofStrut(x10 + 1, z)) {
						p10x += eaveSize;
					}
					if (source.hasRoofStrut(x10, z - 1)) {
						p10z -= eaveSize;
					}
					if (source.hasRoofStrut(x10, z + 1)) {
						p10z += eaveSize;
					}

					if (source.hasRoofStrut(x11 - 1, z11)) {
						p11x -= eaveSize;
					}
					if (source.hasRoofStrut(x11 + 1, z11)) {
						p11x += eaveSize;
					}
					if (source.hasRoofStrut(x11, z11 - 1)) {
						p11z -= eaveSize;
					}
					if (source.hasRoofStrut(x11, z11 + 1)) {
						p11z += eaveSize;
					}

					if (source.hasRoofStrut(x - 1, z01)) {
						p01x -= eaveSize;
					}
					if (source.hasRoofStrut(x + 1, z01)) {
						p01x += eaveSize;
					}
					if (source.hasRoofStrut(x, z01 - 1)) {
						p01z -= eaveSize;
					}
					if (source.hasRoofStrut(x, z01 + 1)) {
						p01z += eaveSize;
					}

					roof = Objects.requireNonNull(EntityHandler.getElevationDef(roof - 1)).getUnknown2();
					ec10 = -ec10;
					ec01 = -ec01;
					ec11 = -ec11;
					ec00 = -ec00;
					int coverage = roofCoverageShape(source, x, z);
					if (coverage == RoofTileCoverage.ABOVE_ANTIDIAGONAL) {
						addRoofFaceInput(faces, roof,
							p11x, ec11, p11z,
							p01x, ec01, p01z,
							p10x, ec10, p10z);
					} else if (coverage == RoofTileCoverage.BELOW_ANTIDIAGONAL) {
						addRoofFaceInput(faces, roof,
							p00x, ec00, p00z,
							p10x, ec10, p10z,
							p01x, ec01, p01z);
					} else if (coverage == RoofTileCoverage.BELOW_DIAGONAL) {
						addRoofFaceInput(faces, roof,
							p01x, ec01, p01z,
							p00x, ec00, p00z,
							p11x, ec11, p11z);
					} else if (coverage == RoofTileCoverage.ABOVE_DIAGONAL) {
						addRoofFaceInput(faces, roof,
							p10x, ec10, p10z,
							p11x, ec11, p11z,
							p00x, ec00, p00z);
					} else if (ec10 == ec00 && ec11 == ec01) {
						addRoofFaceInput(faces, roof,
							p00x, ec00, p00z,
							p10x, ec10, p10z,
							p11x, ec11, p11z,
							p01x, ec01, p01z);
					} else if (ec00 == ec01 && ec11 == ec10) {
						addRoofFaceInput(faces, roof,
							p01x, ec01, p01z,
							p00x, ec00, p00z,
							p10x, ec10, p10z,
							p11x, ec11, p11z);
					} else {
						boolean var34 = true;
						if (source.wallRoof(x - 1, z - 1) > 0) {
							var34 = false;
						}

						if (source.wallRoof(x + 1, z + 1) > 0) {
							var34 = false;
						}

						if (!var34) {
							addRoofFaceInput(faces, roof,
								p10x, ec10, p10z,
								p11x, ec11, p11z,
								p00x, ec00, p00z);

							addRoofFaceInput(faces, roof,
								p01x, ec01, p01z,
								p00x, ec00, p00z,
								p11x, ec11, p11z);
						} else {
							addRoofFaceInput(faces, roof,
								p00x, ec00, p00z,
								p10x, ec10, p10z,
								p01x, ec01, p01z);

							addRoofFaceInput(faces, roof,
								p11x, ec11, p11z,
								p01x, ec01, p01z,
								p10x, ec10, p10z);
						}
					}
				}
			}
		}
		return faces;
	}

	private void addRoofFaceInput(List<RoofFaceInput> faces, int texture, int... vertexCoords) {
		faces.add(new RoofFaceInput(texture, vertexCoords));
	}

	private static void emitRoofFaceProduct(RSModel model, RoofModelInput input) {
		for (RoofFaceInput face : input.faces) {
			int[] indices = new int[face.vertexCoords.length / 3];
			for (int i = 0; i < indices.length; i++) {
				int offset = i * 3;
				indices[i] = model.insertVertex(
					face.vertexCoords[offset],
					face.vertexCoords[offset + 1],
					face.vertexCoords[offset + 2]);
			}
			model.insertFace(indices.length, indices, face.texture, Scene.TRANSPARENT, false);
		}
	}

	private void publishRoofProduct(int plane, RoofModelInput input) {
		this.modelRoofGrid[plane] = splitRoofModels(this.modelAccumulate);

		for (int x = 0; x < MODEL_GRID_COUNT; ++x) {
			this.scene.addModel(this.modelRoofGrid[plane][x]);
		}

		if (this.modelRoofGrid[plane][0] == null) {
			throw new RuntimeException("null roof!");
		}
		input.copyElevationsInto(this.tileElevationCache);
	}

	private static RSModel[] splitRoofModels(RSModel model) {
		model.setDiffuseLightAndColor(-50, -10, -50, 50, 50, true, -98);
		RSModel[] roofs = model.divideModelByGrid(0, MODEL_GRID_AXIS,
			MODEL_GRID_WORLD_SIZE, -112, MODEL_GRID_COUNT, MODEL_SPLIT_VERTEX_LIMIT, MODEL_GRID_WORLD_SIZE, true, 0);
		tagRenderer3DModels(roofs, Renderer3DModelKind.ROOF);
		return roofs;
	}

	private void publishHiddenRoofProduct(int plane, RoofModelInput input) {
		this.modelRoofGrid[plane] = new RSModel[MODEL_GRID_COUNT];
		input.copyElevationsInto(this.tileElevationCache);
	}

	public void registerObjectDir(int x, int y, int dir) {
		if (!isLocalTile(x, y)) {
			return;
		}
		tileDirection[x][y] = (byte) dir;
	}

	private boolean shallowWater(int x, int z) {
		int overlay = getTileDecorationID(x, z, 0);
		TileDef tile = overlay == 0 ? null : EntityHandler.getTileDef(overlay - 1);
		return tile != null && tile.isShallowWater();
	}

	/** Sprite pixels below the waterline. Ease in over the outer quarter of a shore tile. */
	public int wadingDepth(int x, int z, int height) {
		int tx = x >> 7, tz = z >> 7;
		if (!shallowWater(tx, tz) || crossings.elevation(x, z, Integer.MIN_VALUE) != Integer.MIN_VALUE) {
			return 0;
		}
		int dx = x & 127, dz = z & 127;
		int depth = 32;
		if (dx < 32 && !shallowWater(tx - 1, tz)) depth = dx;
		if (dx > 96 && !shallowWater(tx + 1, tz)) depth = 128 - dx;
		if (dz < 32 && !shallowWater(tx, tz - 1)) depth = Math.min(depth, dz);
		if (dz > 96 && !shallowWater(tx, tz + 1)) depth = Math.min(depth, 128 - dz);
		return (height * depth + 160) / 320;
	}

	public final int getWalkingElevation(int x, int z) {
		return crossings.elevation(x, z, getElevation(x, z));
	}

	public final int getElevation(int x, int z) {
		try {

			int xTile = x >> 7;
			int zTile = z >> 7;
			int xLerp = 127 & x;
			int zLerp = 127 & z;
			if (isLocalFaceTile(xTile, zTile)) {
				int tileCorner;
				int dEX;
				int dEZ;
				if (xLerp <= 128 - zLerp) {
					tileCorner = this.getTileElevation(xTile, zTile);
					dEX = this.getTileElevation(1 + xTile, zTile) - tileCorner;
					dEZ = this.getTileElevation(xTile, 1 + zTile) - tileCorner;
				} else {
					tileCorner = this.getTileElevation(1 + xTile, zTile + 1);
					dEX = this.getTileElevation(xTile, zTile + 1) - tileCorner;
					dEZ = this.getTileElevation(1 + xTile, zTile) - tileCorner;
					xLerp = 128 - xLerp;
					zLerp = 128 - zLerp;
				}

				return dEZ * zLerp / 128 + tileCorner + dEX * xLerp / 128;
			} else
				return 0;
		} catch (RuntimeException var13) {
			throw GenUtil.makeThrowable(var13, "k.GA(" + x + ',' + z + ',' + "dummy" + ')');
		}
	}

	private int getTerrainColour(int tileX, int tileZ) {
		try {

			Sector sector = sectorForLocalTile(tileX, tileZ);
			if (sector != null) {
				return sector.getTile(tileInSector(tileX), tileInSector(tileZ)).groundTexture & 0xff;
			} else
				return 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.V(" + "dummy" + ',' + tileX + ',' + tileZ + ')');
		}
	}

	private int getTileDecorationCacheVal(int xTile, int zTile, int plane, int defaultVal) {
		try {

			int id = this.getTileDecorationID(xTile, zTile, plane);
			if (id == 0) {
				return defaultVal;
			}
			if (WorldBuilderTerrainOverlay.isBlockingBaseColor(id)) {
				return this.colorToResource[this.getTerrainColour(xTile, zTile)];
			}
			return Objects.requireNonNull(EntityHandler.getTileDef(id - 1)).getColour();
		} catch (RuntimeException var7) {
			throw GenUtil.makeThrowable(var7,
				"k.M(" + "dummy" + ',' + xTile + ',' + defaultVal + ',' + plane + ',' + zTile + ')');
		}
	}

	private boolean isPickableInvisibleOverlay(int xTile, int zTile, int plane) {
		return this.getTileDecorationID(xTile, zTile, plane) == 26;
	}

	private int getTileDecorationID(int xTile, int zTile, int plane) {
		try {

			Sector sector = sectorForLocalTile(xTile, zTile);
			if (sector != null) {
				return sector.getTile(tileInSector(xTile), tileInSector(zTile)).groundOverlay & 0xFF;
				// like this while adding stuff, objects etc.
				// return 255 & this.tileDecoration[chunk][xTile * 48 + zTile];
			} else
				return 0;
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.J(" + plane + ',' + xTile + ',' + 4 + ',' + zTile + ')');
		}
	}

	private int getTileDirection(int xTile, int zTile) {
		try {

			if (isLocalTile(xTile, zTile)) {
				return this.tileDirection[xTile][zTile];
			} else
				return 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.BA(" + xTile + ',' + zTile + ',' + "dummy" + ')');
		}
	}

	private int getTileElevation(int xTile, int zTile) {
		try {

			Sector sector = sectorForLocalTile(xTile, zTile);
			if (sector != null) {
				return sector.getTile(tileInSector(xTile), tileInSector(zTile)).groundElevation * 3;
				// return (255 & this.elevation[region][xTile * 48 + zTile]) *
				// 3;
			} else
				return 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.S(" + 2 + ',' + zTile + ',' + xTile + ')');
		}
	}

	private int getWallDiagonal(int tileX, int tileZ) {
		try {

			Sector sector = sectorForLocalTile(tileX, tileZ);
			if (sector != null) {
				return sector.getTile(tileInSector(tileX), tileInSector(tileZ)).diagonalWalls;
				// here.
			} else
				return 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.HA(" + tileX + ',' + tileZ + ',' + "dummy" + ')');
		}
	}

	private int getVerticalWall(int tileX, int tileZ) {
		try {

			Sector sector = sectorForLocalTile(tileX, tileZ);
			if (sector != null) {
				return sector.getTile(tileInSector(tileX), tileInSector(tileZ)).verticalWall & 0xff;
			} else
				return 0;
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.R(" + tileX + ',' + "dummy" + ',' + tileZ + ')');
		}
	}

	private int getHorizontalWall(int xTile, int zTile) {
		try {

			Sector sector = sectorForLocalTile(xTile, zTile);
			if (sector != null) {
				return sector.getTile(tileInSector(xTile), tileInSector(zTile)).horizontalWall & 0xFF;
			} else
				return 0;
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.LA(" + "dummy" + ',' + xTile + ',' + zTile + ')');
		}
	}

	private int getWallRoof(int tileX, int tileZ) {
		try {

			Sector sector = sectorForLocalTile(tileX, tileZ);
			if (sector != null) {
				return sector.getTile(tileInSector(tileX), tileInSector(tileZ)).roofTexture;
				// return this.wallsRoof[chunk][tileZ + tileX * 48];
			} else
				return 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.P(" + tileZ + ',' + tileX + ',' + "dummy" + ')');
		}
	}

	private boolean hasRoofStrut(int tileX, int tileZ) {
		try {

			return this.getWallRoof(tileX, tileZ) <= 0 && this.getWallRoof(tileX - 1, tileZ) <= 0
				&& this.getWallRoof(tileX - 1, tileZ - 1) <= 0 && this.getWallRoof(tileX, tileZ - 1) <= 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.DA(" + tileX + ',' + "dummy" + ',' + tileZ + ')');
		}
	}

	private boolean hasRoofTile(boolean var1, int tileX, int tileZ) {
		try {

			return this.getWallRoof(tileX, tileZ) > 0 && this.getWallRoof(tileX - 1, tileZ) > 0
				&& this.getWallRoof(tileX - 1, tileZ - 1) > 0 && this.getWallRoof(tileX, tileZ - 1) > 0;
		} catch (RuntimeException var5) {
			throw GenUtil.makeThrowable(var5, "k.EA(" + false + ',' + tileX + ',' + tileZ + ')');
		}
	}

	private void insertWallIntoModel(int var1, RSModel model, int t2X, int t1Z, int t1X, int var6, int t2Z) {
		try {

			this.setVertexLightOther(t1X, t1Z, 40);
			this.setVertexLightOther(t2X, t2Z, 40);
			int height = Objects.requireNonNull(EntityHandler.getDoorDef(var1)).getWallObjectHeight();// CacheValues.wallObjectHeight[var1];
			int openingHeight = Objects.requireNonNull(EntityHandler.getDoorDef(var1)).getDoorOpeningHeight();
			int frontTex = Objects.requireNonNull(EntityHandler.getDoorDef(var1)).getModelVar2();
			if (var6 != -14584)
				this.getTerrainColour((int) 104, -113);

			int backTex = Objects.requireNonNull(EntityHandler.getDoorDef(var1)).getModelVar3();
			int x1 = t1X * 128;
			int z1 = t1Z * 128;
			int x2 = t2X * 128;
			int z2 = t2Z * 128;
			int lowerHeight = EntityHandler.getDoorDef(var1).getWallLowerHeight();
			for (int band = 0; band < (lowerHeight > 0 ? 2 : 1); band++) {
				int bottom = band == 0 ? openingHeight : lowerHeight;
				int top = band == 0 && lowerHeight > 0 ? lowerHeight : height;
				int front = band == 0 ? frontTex : EntityHandler.getDoorDef(var1).getWallUpperFront();
				int back = band == 0 ? backTex : EntityHandler.getDoorDef(var1).getWallUpperBack();
				int v1 = model.insertVertex(x1, -this.tileElevationCache[t1X][t1Z] - bottom, z1);
				int v2 = model.insertVertex(x1, -this.tileElevationCache[t1X][t1Z] - top, z1);
				int v3 = model.insertVertex(x2, -top - this.tileElevationCache[t2X][t2Z], z2);
				int v4 = model.insertVertex(x2, -this.tileElevationCache[t2X][t2Z] - bottom, z2);
				int[] var19 = new int[]{v1, v2, v3, v4};
				int face = model.insertFace(4, var19, front, back, false);
                model.setFaceTextureURange(face, bottom, top, height);
				if (Objects.requireNonNull(EntityHandler.getDoorDef(var1)).getUnknown() == 5)
					model.facePickIndex[face] = 30000 + var1;
				else
					model.facePickIndex[face] = 0;
			}

		} catch (RuntimeException var21) {
			throw GenUtil.makeThrowable(var21, "k.F(" + var1 + ',' + (model != null ? "{...}" : "null") + ',' + t2X
				+ ',' + t1Z + ',' + t1X + ',' + var6 + ',' + t2Z + ')');
		}
	}

	private int isTileType2(int xTile, int zTile, int plane, int var3) {
		try {

			byte[] membersMapPack;
			if (var3 != 15282)
				membersMapPack = (byte[]) null;

			int id = this.getTileDecorationID(xTile, zTile, plane);
			if (id == 0)
				return -1;
			else if (WorldBuilderTerrainOverlay.isBlockingBaseColor(id))
				return 0;
			else {
				int type = tileDecorationType(id);
				return type != 2 ? 0 : 1;
			}
		} catch (RuntimeException var7) {
			throw GenUtil.makeThrowable(var7, "k.T(" + plane + ',' + zTile + ',' + var3 + ',' + xTile + ')');
		}
	}

	public final void loadSections(int worldX, int worldZ, int plane) {
		loadSections(worldX, worldZ, plane, false);
	}

	public void loadSections(int worldX, int worldZ, int plane, boolean retainScenery) {
		try {
			if (surfaceCollision != null) surfaceCollision.detachView();
            WholeOverworldRamRegistry.Provider ram=WholeOverworldRamRegistry.forWorld(this,nativeLayeredTerrainSnapshot);
            if(ram!=null&&ram.activate(this,plane,activeSectionXForWorldTile(worldX),activeSectionYForWorldTile(worldZ))){
                installSurfaceCollisionView(activeSectionXForWorldTile(worldX),activeSectionYForWorldTile(worldZ));
                return;
            }
			long loadStart = WorldStreamManager.now();
			long transitionStart = System.nanoTime();
			long phaseStart = System.nanoTime();
			if (retainScenery) this.retireTerrainModels();
			else this.resetModels();
			this.nativeTerrainAuthorityOnlyActive =
				this.shouldUseNativeTerrainAuthorityOnly();
			long resetNanos = System.nanoTime() - phaseStart;

			int x = activeSectionXForWorldTile(worldX);
			int z = activeSectionYForWorldTile(worldZ);

			phaseStart = System.nanoTime();
			this.generateLandscapeModel(worldX, 122, true, plane, worldZ);
			long activePlaneNanos = System.nanoTime() - phaseStart;
			long upperPlanesNanos = 0L;
			long bridgeNanos = 0L;
			if (shouldLoadUpperPlaneModels(plane)) {
				phaseStart = System.nanoTime();
				this.generateLandscapeModel(worldX, 112, false, 1, worldZ);
				this.generateLandscapeModel(worldX, 69, false, 2, worldZ);
				upperPlanesNanos = System.nanoTime() - phaseStart;
				phaseStart = System.nanoTime();
				boolean bridgeDecorationsApplied = this.loadSectionWindow(sectors, plane, x, z);
				if (!bridgeDecorationsApplied) {
					this.setTileDecorationOnBridge();
				}
				bridgeNanos = System.nanoTime() - phaseStart;
			}
			phaseStart = System.nanoTime();
			this.renderer3DWorldChunkFrame =
				this.buildRenderer3DWorldChunkFrame(plane, x, z);
			long activeChunkBuildNanos =
				System.nanoTime() - phaseStart;
			phaseStart = System.nanoTime();
			this.clearPredictiveRenderer3DWorldChunkFrame();
			long predictiveClearNanos =
				System.nanoTime() - phaseStart;
			phaseStart = System.nanoTime();
			this.composeSymmetricRenderer3DWorldChunkFrame(x, z);
			long symmetricComposeNanos =
				System.nanoTime() - phaseStart;
			long chunkFrameNanos =
				activeChunkBuildNanos
					+ predictiveClearNanos
					+ symmetricComposeNanos;
			phaseStart = System.nanoTime();
			this.preloadSections(worldX, worldZ, plane);
			long preloadNanos = System.nanoTime() - phaseStart;
			this.worldStreamManager.markActiveWindow(
				plane,
				x,
				z,
				ACTIVE_SECTION_GRID,
				ACTIVE_SECTION_ORIGIN_OFFSET);
			this.worldStreamManager.recordActiveWindowLoad(
				plane,
				x,
				z,
				WorldStreamManager.elapsedSince(loadStart));
			RenderTelemetry.recordWorldSectionTransition(
				nativeTerrainAuthorityOnlyActive
					? "native-authority-only"
					: nativeLayeredTerrainSnapshot == null
						? "legacy-model-rebuild"
						: "native-model-rebuild",
				plane,
				x,
				z,
				System.nanoTime() - transitionStart,
				resetNanos,
				activePlaneNanos,
				upperPlanesNanos,
				bridgeNanos,
				chunkFrameNanos,
				activeChunkBuildNanos,
				predictiveClearNanos,
				symmetricComposeNanos,
				preloadNanos);
			long logStart = RenderTelemetry.boundaryDiagnosticsNow();
			logNativeLayeredTerrainActivation(worldX, worldZ, plane, x, z);
			long collisionStart = logStart == 0L ? 0L : System.nanoTime();
			RenderTelemetry.recordBoundaryPhase("world-section", "activation-log", logStart,
				logStart == 0L ? 0L : collisionStart - logStart);
			installSurfaceCollisionView(x, z);
			RenderTelemetry.recordBoundaryPhase("world-section", "collision-view", collisionStart,
				collisionStart == 0L ? 0L : System.nanoTime() - collisionStart);

		} catch (RuntimeException var7) {
			throw GenUtil.makeThrowable(var7, "k.L(" + worldX + ',' + "dummy" + ',' + worldZ + ',' + plane + ')');
		}
	}

	private void retireTerrainModels() {
		RSModel[] retired = new RSModel[MODEL_GRID_COUNT * 9];
		System.arraycopy(modelLandscapeGrid, 0, retired, 0, MODEL_GRID_COUNT);
		int offset = MODEL_GRID_COUNT;
		for (int plane = 0; plane < 4; plane++) {
			System.arraycopy(modelWallGrid[plane], 0, retired, offset, MODEL_GRID_COUNT);
			offset += MODEL_GRID_COUNT;
			System.arraycopy(modelRoofGrid[plane], 0, retired, offset, MODEL_GRID_COUNT);
			offset += MODEL_GRID_COUNT;
		}
		scene.removeModels(retired, offset);
		clearTerrainModelGrids();
	}

    public boolean isWholeRamSourceBasisSupported(){return WorldBuilderTerrainBootstrap.isNativeOnly()&&shouldUseNativeTerrainAuthorityOnly()&&Math.floorMod(syntheticDeepFixtureOffsetX,48)==0&&Math.floorMod(syntheticDeepFixtureOffsetZ,48)==0;}
    public WholeRamBasis getWholeRamBasis(){return new WholeRamBasis(syntheticDeepFixtureOffsetX,syntheticDeepFixtureOffsetZ);}
    public long publishWholeRamActivation(PreparedActivation recipe,Renderer3DWorldChunkFrame query){
        WholeRamBasis basis=getWholeRamBasis();int carrierX=basis.carrierX(recipe.sectionX),carrierY=basis.carrierZ(recipe.sectionY);
        if(query.getChunkCount()==0||query.getChunks().get(0).getCenterSectionX()!=carrierX||query.getChunks().get(0).getCenterSectionY()!=carrierY||query.getChunks().get(0).getLogicalWorldOffsetX()!=Math.multiplyExact(Math.multiplyExact(carrierX-1,48),128)||query.getChunks().get(0).getLogicalWorldOffsetZ()!=Math.multiplyExact(Math.multiplyExact(carrierY-1,48),128))throw new IllegalStateException("Whole-RAM prepared query/carrier basis mismatch: carrier="+carrierX+","+carrierY+" logical="+recipe.sectionX+","+recipe.sectionY+" offsets="+basis.offsetTilesX+","+basis.offsetTilesZ);
        long start=WorldStreamManager.now();long copied=recipe.activate(this,carrierX,carrierY);renderer3DWorldChunkFrame=query;clearPredictiveRenderer3DWorldChunkFrame();
        symmetricRenderer3DWorldChunkFrame=null;symmetricOuterRenderer3DWorldChunkFrame=null;symmetricRetainableRenderer3DWorldChunkFrame=null;
        worldStreamManager.markActiveWindow(0,carrierX,carrierY,ACTIVE_SECTION_GRID,ACTIVE_SECTION_ORIGIN_OFFSET);
        worldStreamManager.recordActiveWindowLoad(0,carrierX,carrierY,WorldStreamManager.elapsedSince(start));
        logNativeLayeredTerrainActivation(Math.multiplyExact(carrierX,48),Math.multiplyExact(carrierY,48),0,carrierX,carrierY);return copied;
    }

	private boolean shouldUseNativeTerrainAuthorityOnly() {
		return nativeLayeredTerrainSnapshot != null
			&& Renderer3DSettings.canSkipProjectedWorldCapture()
			&& !WorldEditorBuildSettings.isEnabled();
	}

	public void preloadSections(int worldX, int worldZ, int plane) {
		/*
		 * Native package terrain arrives as one complete, server-authoritative
		 * presentation window. A speculative build cannot fetch the next
		 * package window, and letting it outlive a rapid window shift can pair
		 * terrain decoded from the new snapshot with the old snapshot's cache
		 * key. Build native windows only on the foreground receipt path.
		 */
		if (nativeLayeredTerrainSnapshot != null) {
			return;
		}
		int sectionX = worldTileToSection(worldX);
		int sectionY = worldTileToSection(worldZ);
		preloadSectionWindow(plane, sectionX, sectionY);
		queueCpuSectionWindowPreload(plane, sectionX, sectionY);
		queueWorldModelProductPreload(
			plane, sectionX, sectionY, true, !Config.C_HIDE_ROOFS, false);
		if (shouldLoadUpperPlaneModels(plane)) {
			preloadSectionWindow(1, sectionX, sectionY);
			preloadSectionWindow(2, sectionX, sectionY);
			queueCpuSectionWindowPreload(1, sectionX, sectionY);
			queueCpuSectionWindowPreload(2, sectionX, sectionY);
			queueWorldModelProductPreload(
				1, sectionX, sectionY, false, !Config.C_HIDE_ROOFS, true);
			queueWorldModelProductPreload(
				2, sectionX, sectionY, false, !Config.C_HIDE_ROOFS, true);
		}
	}

	private boolean shouldLoadUpperPlaneModels(int presentationPlane) {
		return presentationPlane == 0
			&& !WorldBuilderTerrainBootstrap.isNativeOnly()
			&& !syntheticDeepFixtureTerrain
			&& (nativeLayeredTerrainSnapshot == null
				|| nativeLayeredTerrainSnapshot.getLevel() == 0);
	}

	private void preloadSectionWindow(int height, int sectionX, int sectionY) {
		this.worldStreamManager.markWindowRequested(
			height,
			sectionX,
			sectionY,
			SECTOR_PRELOAD_LOW_OFFSET,
			SECTOR_PRELOAD_HIGH_OFFSET);
		for (int x = sectionX + SECTOR_PRELOAD_LOW_OFFSET; x <= sectionX + SECTOR_PRELOAD_HIGH_OFFSET; x++) {
			for (int y = sectionY + SECTOR_PRELOAD_LOW_OFFSET; y <= sectionY + SECTOR_PRELOAD_HIGH_OFFSET; y++) {
				queueSectorPreload(height, x, y);
			}
		}
	}

	private void queueSectorPreload(final int height, final int sectionX, final int sectionY) {
		final String filename = sectorFilename(height, sectionX, sectionY);
		synchronized (sectorCacheLock) {
			if (sectorTemplateCache.containsKey(filename) || sectorPreloadsInFlight.contains(filename)) {
				return;
			}
			sectorPreloadsInFlight.add(filename);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadSectorTemplate(height, sectionX, sectionY);
				} finally {
					synchronized (sectorCacheLock) {
						sectorPreloadsInFlight.remove(filename);
					}
				}
			}
		});
	}

	private void queueCpuSectionWindowPreload(final int height, final int sectionX, final int sectionY) {
		final String key = sectionWindowKey(height, sectionX, sectionY);
		synchronized (cpuSectionWindowCacheLock) {
			if (cpuSectionWindowCache.containsKey(key) || cpuSectionWindowBuildsInFlight.contains(key)) {
				return;
			}
			cpuSectionWindowBuildsInFlight.add(key);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadCpuSectionWindow(height, sectionX, sectionY);
				} finally {
					synchronized (cpuSectionWindowCacheLock) {
						cpuSectionWindowBuildsInFlight.remove(key);
					}
				}
			}
		});
	}

	private void queueWorldModelProductPreload(
		final int height,
		final int sectionX,
		final int sectionY,
		final boolean includeTerrain,
		final boolean includeRoofGeometry,
		final boolean stackedUpperPlane) {
		final String key = worldModelProductKey(
			height, sectionX, sectionY, includeRoofGeometry, stackedUpperPlane);
		final String preloadKey = key + (includeTerrain ? "-terrain" : "-surface");
		synchronized (worldModelProductCacheLock) {
			WorldModelProduct cached = worldModelProductCache.get(key);
			if (cached != null && cached.hasTerrainIfNeeded(includeTerrain)
				|| worldModelProductBuildsInFlight.contains(preloadKey)) {
				return;
			}
			worldModelProductBuildsInFlight.add(preloadKey);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadWorldModelProduct(
						height,
						sectionX,
						sectionY,
						includeTerrain,
						includeRoofGeometry,
						stackedUpperPlane);
				} finally {
					synchronized (worldModelProductCacheLock) {
						worldModelProductBuildsInFlight.remove(preloadKey);
					}
				}
			}
		});
	}

	private void queueTerrainModelInputPreload(final int height, final int sectionX, final int sectionY) {
		final String key = terrainModelInputKey(height, sectionX, sectionY);
		synchronized (terrainModelInputCacheLock) {
			if (terrainModelInputCache.containsKey(key) || terrainModelInputBuildsInFlight.contains(key)) {
				return;
			}
			terrainModelInputBuildsInFlight.add(key);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadTerrainModelInput(height, sectionX, sectionY);
				} finally {
					synchronized (terrainModelInputCacheLock) {
						terrainModelInputBuildsInFlight.remove(key);
					}
				}
			}
		});
	}

	private void queueWallModelInputPreload(final int height, final int sectionX, final int sectionY) {
		final String key = wallModelInputKey(height, sectionX, sectionY);
		synchronized (wallModelInputCacheLock) {
			if (wallModelInputCache.containsKey(key) || wallModelInputBuildsInFlight.contains(key)) {
				return;
			}
			wallModelInputBuildsInFlight.add(key);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadWallModelInput(height, sectionX, sectionY);
				} finally {
					synchronized (wallModelInputCacheLock) {
						wallModelInputBuildsInFlight.remove(key);
					}
				}
			}
		});
	}

	private void queueRoofModelInputPreload(final int height, final int sectionX, final int sectionY) {
		final String key = roofModelInputKey(height, sectionX, sectionY);
		synchronized (roofModelInputCacheLock) {
			if (roofModelInputCache.containsKey(key) || roofModelInputBuildsInFlight.contains(key)) {
				return;
			}
			roofModelInputBuildsInFlight.add(key);
		}

		sectorPreloadExecutor.submit(new Runnable() {
			@Override
			public void run() {
				try {
					loadRoofModelInput(height, sectionX, sectionY);
				} finally {
					synchronized (roofModelInputCacheLock) {
						roofModelInputBuildsInFlight.remove(key);
					}
				}
			}
		});
	}

	private CpuSectionWindow loadCpuSectionWindow(int height, int sectionX, int sectionY) {
		String key = sectionWindowKey(height, sectionX, sectionY);
		CpuSectionWindow cached;
		synchronized (cpuSectionWindowCacheLock) {
			cached = cpuSectionWindowCache.get(key);
			if (cached != null) {
				this.worldStreamManager.markCpuCacheHit(
					height,
					sectionX,
					sectionY,
					ACTIVE_SECTION_GRID,
					ACTIVE_SECTION_ORIGIN_OFFSET);
				return cached;
			}
		}

		long buildStart = WorldStreamManager.now();
		CpuSectionWindow built = buildCpuSectionWindow(height, sectionX, sectionY);
		this.worldStreamManager.markCpuBuilt(
			height,
			sectionX,
			sectionY,
			ACTIVE_SECTION_GRID,
			ACTIVE_SECTION_ORIGIN_OFFSET,
			WorldStreamManager.elapsedSince(buildStart));
		if (!key.equals(sectionWindowKey(height, sectionX, sectionY))) {
			/*
			 * A package receipt or editor revision changed while an async
			 * build was running. The caller may discard its detached result,
			 * but it must never poison the cache entry for the prior scope.
			 */
			return built;
		}
		synchronized (cpuSectionWindowCacheLock) {
			cached = cpuSectionWindowCache.get(key);
			if (cached != null) {
				this.worldStreamManager.markCpuCacheHit(
					height,
					sectionX,
					sectionY,
					ACTIVE_SECTION_GRID,
					ACTIVE_SECTION_ORIGIN_OFFSET);
				return cached;
			}
			cpuSectionWindowCache.put(key, built);
			return built;
		}
	}

	private CpuSectionWindow buildCpuSectionWindow(int height, int sectionX, int sectionY) {
		Sector[] window = new Sector[ACTIVE_SECTION_COUNT];
		int originX = sectionX - ACTIVE_SECTION_ORIGIN_OFFSET;
		int originY = sectionY - ACTIVE_SECTION_ORIGIN_OFFSET;
		int nativePresentationPlane = nativeLayeredPresentationPlane();
		for (int y = 0; y < ACTIVE_SECTION_GRID; y++) {
			for (int x = 0; x < ACTIVE_SECTION_GRID; x++) {
				int sectorX=originX+x,sectorY=originY+y;
				if (height == nativePresentationPlane
					&& nativeLayeredTerrainSnapshot != null) {
					window[y * ACTIVE_SECTION_GRID + x] =
						nativeLayeredVoidSector();
				} else {
					window[y * ACTIVE_SECTION_GRID + x] =
						loadSectorTemplate(height,sectorX,sectorY).copy();
					applyWorldEditorTerrainPatches(
						window[y * ACTIVE_SECTION_GRID + x],
						height,
						sectorX,
						sectorY);
				}
			}
		}
		NativeLayeredTerrainApplyResult nativeApplyResult = null;
		if (height == nativePresentationPlane
			&& nativeLayeredTerrainSnapshot != null) {
			nativeApplyResult =
				applyNativeLayeredTerrain(window, sectionX, sectionY);
			for (int y = 0; y < ACTIVE_SECTION_GRID; y++) {
				for (int x = 0; x < ACTIVE_SECTION_GRID; x++) {
					applyWorldEditorTerrainPatches(
						window[y * ACTIVE_SECTION_GRID + x],
						nativeLayeredTerrainSnapshot.getLevel(),
						originX + x,
						originY + y);
				}
			}
		} else if (height == 0 && syntheticDeepFixtureTerrain) {
			applySyntheticDeepFixtureTerrain(window, sectionX, sectionY);
		}
		applyBridgeDecorations(window);
		return nativeApplyResult == null
			? new CpuSectionWindow(window, true)
			: new CpuSectionWindow(
				window,
				true,
				nativeApplyResult.appliedTiles,
				nativeApplyResult.nonVoidTiles);
	}

	private int nativeLayeredPresentationPlane() {
		return nativeLayeredPresentationPlane(
			nativeLayeredTerrainSnapshot);
	}

	private static int nativeLayeredPresentationPlane(
		NativeLayeredTerrainSnapshot snapshot) {
		if (snapshot == null) {
			return -1;
		}
		switch (snapshot.getLevel()) {
			case 0:
				return 0;
			case 1:
				return 1;
			case 2:
				return 2;
			case -1:
				return 3;
			default:
				return 0;
		}
	}

	private static Sector nativeLayeredVoidSector() {
		Sector sector = Sector.blankLoaded();
		for (int localX = 0; localX < SECTION_SIZE; localX++) {
			for (int localZ = 0; localZ < SECTION_SIZE; localZ++) {
				Tile tile = sector.getTile(localX, localZ);
				tile.groundTexture = (byte) 1;
				tile.groundOverlay = (byte) 8;
				tile.editorPaintedOverlay = true;
			}
		}
		return sector;
	}

	private NativeLayeredTerrainApplyResult applyNativeLayeredTerrain(
		Sector[] window,
		int sectionX,
		int sectionY) {
		NativeLayeredTerrainSnapshot snapshot =
			nativeLayeredTerrainSnapshot;
		if (snapshot == null) {
			throw new IllegalStateException(
				"Native layered terrain scope lost its packet snapshot");
		}
		NativeLayeredTerrainApplyResult result =
			applyNativeLayeredTerrain(
				window,
				sectionX,
				sectionY,
				snapshot,
				syntheticDeepFixtureOffsetX,
				syntheticDeepFixtureOffsetZ);
		nativeLayeredTerrainAppliedTiles = result.appliedTiles;
		nativeLayeredTerrainNonVoidTiles = result.nonVoidTiles;
		nativeLayeredTerrainAppliedSectionX = sectionX;
		nativeLayeredTerrainAppliedSectionY = sectionY;
		return result;
	}

	private static NativeLayeredTerrainApplyResult
		applyNativeLayeredTerrain(
			Sector[] window,
			int sectionX,
			int sectionY,
			NativeLayeredTerrainSnapshot snapshot,
			int worldOffsetX,
			int worldOffsetZ) {
		int originX =
			(sectionX - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int originZ =
			(sectionY - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int appliedTiles = 0;
		int nonVoidTiles = 0;
		for (int localX = 0; localX < LOCAL_TILE_COUNT; localX++) {
			for (int localZ = 0; localZ < LOCAL_TILE_COUNT; localZ++) {
				int worldX = Math.addExact(originX, localX);
				int worldZ = Math.addExact(originZ, localZ);
				int logicalX = Math.subtractExact(
					worldX, worldOffsetX);
				int logicalZ = Math.subtractExact(
					worldZ, worldOffsetZ);
				if (!snapshot.covers(
						snapshot.getWorldSpace(),
						snapshot.getLevel(),
						logicalX,
						logicalZ)) {
					continue;
				}
				Sector sector = sectorForLocalTile(
					window, localX, localZ);
				if (sector == null) {
					throw new IllegalStateException(
						"Native layered tile escaped its active section window");
				}
				Tile tile = snapshot.createTile(logicalX, logicalZ);
				appliedTiles++;
				if ((tile.groundOverlay & 0xff) != 8) {
					nonVoidTiles++;
				}
				if (isBuilderCreatedLevel(snapshot.getLevel())
					&& (tile.groundOverlay & 0xff) == 8) {
					tile.editorPaintedOverlay = true;
				}
				sector.setTile(
					tileInSector(localX),
					tileInSector(localZ),
					tile);
			}
		}
		BuildingSkin.attach(window, snapshot, originX - worldOffsetX, originZ - worldOffsetZ);
		return new NativeLayeredTerrainApplyResult(
			appliedTiles, nonVoidTiles);
	}

	private void logNativeLayeredTerrainActivation(
		int worldX,
		int worldZ,
		int plane,
		int sectionX,
		int sectionY) {
		NativeLayeredTerrainSnapshot snapshot =
			nativeLayeredTerrainSnapshot;
		if (snapshot == null || plane != nativeLayeredPresentationPlane()) {
			return;
		}
		int logicalX = Math.subtractExact(
			worldX, syntheticDeepFixtureOffsetX);
		int logicalZ = Math.subtractExact(
			worldZ, syntheticDeepFixtureOffsetZ);
		int originX =
			(sectionX - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int originZ =
			(sectionY - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int localX = worldX - originX;
		int localZ = worldZ - originZ;
		Tile packetTile = snapshot.covers(
				snapshot.getWorldSpace(),
				snapshot.getLevel(),
				logicalX,
				logicalZ)
			? snapshot.createTile(logicalX, logicalZ)
			: null;
		Sector activeSector = sectorForLocalTile(localX, localZ);
		Tile activeTile = activeSector == null
			? null
			: activeSector.getTile(
				tileInSector(localX),
				tileInSector(localZ));
		int collision = isLocalTile(localX, localZ)
			? collisionFlags[localX][localZ]
			: -1;
		String summary =
			"NATIVE_TERRAIN_ACTIVATION"
				+ " protocol=" + snapshot.getProtocolVersion()
				+ " level=" + snapshot.getLevel()
				+ " plane=" + plane
				+ " world=" + worldX + "," + worldZ
				+ " logical=" + logicalX + "," + logicalZ
				+ " window=" + sectionX + "," + sectionY
				+ " appliedWindow="
					+ nativeLayeredTerrainAppliedSectionX + ","
					+ nativeLayeredTerrainAppliedSectionY
				+ " appliedTiles=" + nativeLayeredTerrainAppliedTiles
				+ " nonVoidTiles=" + nativeLayeredTerrainNonVoidTiles
				+ " local=" + localX + "," + localZ
				+ " packetTile=" + tileSummary(packetTile)
				+ " activeTile=" + tileSummary(activeTile)
				+ " collision=" + collision;
		if (summary.equals(nativeLayeredTerrainActivationSummary)) {
			return;
		}
		nativeLayeredTerrainActivationSummary = summary;
		System.out.println(summary);
	}

	private static String tileSummary(Tile tile) {
		if (tile == null) {
			return "missing";
		}
		return "e" + tile.groundElevation
			+ "/t" + (tile.groundTexture & 0xff)
			+ "/o" + (tile.groundOverlay & 0xff)
			+ "/r" + (tile.roofTexture & 0xff)
			+ "/v" + (tile.verticalWall & 0xff)
			+ "/h" + (tile.horizontalWall & 0xff)
			+ "/d" + tile.diagonalWalls;
	}

	private static boolean isBuilderCreatedLevel(int level) {
		return WorldBuilderClientProfile.current().isLayeredTerrainDraft()
			&& level != -1 && level != 0 && level != 1 && level != 2;
	}

	private void applySyntheticDeepFixtureTerrain(
		Sector[] window,
		int sectionX,
		int sectionY) {
		int originX =
			(sectionX - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int originZ =
			(sectionY - ACTIVE_SECTION_ORIGIN_OFFSET) * SECTION_SIZE;
		int roomMinX =
			Math.addExact(
				SYNTHETIC_DEEP_MIN_X,
				syntheticDeepFixtureOffsetX);
		int roomMaxX =
			Math.addExact(
				SYNTHETIC_DEEP_MAX_X,
				syntheticDeepFixtureOffsetX);
		int roomMinZ =
			Math.addExact(
				SYNTHETIC_DEEP_MIN_Z,
				syntheticDeepFixtureOffsetZ);
		int roomMaxZ =
			Math.addExact(
				SYNTHETIC_DEEP_MAX_Z,
				syntheticDeepFixtureOffsetZ);
		for (int worldX = roomMinX;
			worldX <= roomMaxX;
			worldX++) {
			for (int worldZ = roomMinZ;
				worldZ <= roomMaxZ;
				worldZ++) {
				int localX = worldX - originX;
				int localZ = worldZ - originZ;
				Sector sector = sectorForLocalTile(
					window, localX, localZ);
				if (sector == null) {
					continue;
				}
				Tile tile = new Tile();
				tile.groundOverlay = 0;
				tile.editorPaintedOverlay = true;
				sector.setTile(
					tileInSector(localX),
					tileInSector(localZ),
					tile);
			}
		}
		for (int worldX = roomMinX - 1;
			worldX <= roomMaxX + 1;
			worldX++) {
			for (int worldZ = roomMinZ - 1;
				worldZ <= roomMaxZ + 1;
				worldZ++) {
				if (worldX >= roomMinX
					&& worldX <= roomMaxX
					&& worldZ >= roomMinZ
					&& worldZ <= roomMaxZ) {
					continue;
				}
				int localX = worldX - originX;
				int localZ = worldZ - originZ;
				Sector sector = sectorForLocalTile(
					window, localX, localZ);
				if (sector != null) {
					sector.getTile(
						tileInSector(localX),
						tileInSector(localZ))
						.editorPaintedOverlay = true;
				}
			}
		}
	}

	private static void applyBridgeDecorations(Sector[] window) {
		for (int x = 0; x < LOCAL_TILE_COUNT; ++x) {
			for (int z = 0; z < LOCAL_TILE_COUNT; ++z) {
				if (getTileDecorationID(window, x, z) == 250) {
					if (x % SECTION_SIZE == SECTION_SIZE - 1
						&& getTileDecorationID(window, x + 1, z) != 250
						&& getTileDecorationID(window, x + 1, z) != 2) {
						setTileDecoration(window, x, z, 9);
					} else if (z % SECTION_SIZE == SECTION_SIZE - 1
						&& getTileDecorationID(window, x, z + 1) != 250
						&& getTileDecorationID(window, x, z + 1) != 2) {
						setTileDecoration(window, x, z, 9);
					} else {
						setTileDecoration(window, x, z, 2);
					}
				}
			}
		}
	}

	private static int getTileDecorationID(Sector[] window, int xTile, int zTile) {
		Sector sector = sectorForLocalTile(window, xTile, zTile);
		if (sector == null) {
			return 0;
		}
		return sector.getTile(tileInSector(xTile), tileInSector(zTile)).groundOverlay & 0xFF;
	}

	private static void setTileDecoration(Sector[] window, int xTile, int zTile, int val) {
		Sector sector = sectorForLocalTile(window, xTile, zTile);
		if (sector != null) {
			sector.getTile(tileInSector(xTile), tileInSector(zTile)).groundOverlay = (byte) val;
		}
	}

	private static Sector sectorForLocalTile(Sector[] window, int tileX, int tileZ) {
		int sectorIndex = sectorIndexForLocalTile(tileX, tileZ);
		return sectorIndex < 0 || sectorIndex >= window.length ? null : window[sectorIndex];
	}

	private String sectionWindowKey(int height, int sectionX, int sectionY) {
		NativeLayeredTerrainSnapshot terrain = nativeLayeredTerrainSnapshot;
		if (terrain != null) {
			return sectionWindowKey(height, sectionX, sectionY, worldEditorTerrainRevision.get(), terrain,
				syntheticDeepFixtureOffsetX, syntheticDeepFixtureOffsetZ);
		}
		return sectorFilename(height, sectionX, sectionY)
			+ "-editor-" + worldEditorTerrainRevision.get()
			+ (syntheticDeepFixtureTerrain ? "-synthetic-deep-room-v1" : "-legacy-terrain")
			+ "-window";
	}

	private String sectionWindowKey(
		int height,
		int sectionX,
		int sectionY,
		long terrainRevision,
		NativeLayeredTerrainSnapshot nativeTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		// A floor change advances the live scene revision. The decoded pages and
		// their coordinate basis are sufficient to identify unedited products.
		boolean reusableSource = REUSE_TRAVEL_TERRAIN
			&& !WorldEditorBuildSettings.isEnabled() && !worldEditorTerrainWasEdited;
		return sectorFilename(height, sectionX, sectionY)
			+ (reusableSource ? "-source-" + worldOffsetX + "," + worldOffsetZ : "-editor-" + terrainRevision)
			+ "-native-" + nativeTerrain.scopeIdentity()
			+ "-window";
	}

	private String terrainModelInputKey(int height, int sectionX, int sectionY) {
		return sectionWindowKey(height, sectionX, sectionY) + "-terrain-input";
	}

	private String wallModelInputKey(int height, int sectionX, int sectionY) {
		return sectionWindowKey(height, sectionX, sectionY) + "-wall-input";
	}

	private String roofModelInputKey(int height, int sectionX, int sectionY) {
		return sectionWindowKey(height, sectionX, sectionY) + "-roof-input";
	}

	private String worldModelProductKey(
		int height,
		int sectionX,
		int sectionY,
		boolean includeRoofGeometry,
		boolean stackedUpperPlane) {
		return sectionWindowKey(height, sectionX, sectionY)
			+ (includeRoofGeometry ? "-world-product-roofs" : "-world-product-no-roofs")
			+ (stackedUpperPlane ? "-stacked-upper" : "-floor-local");
	}

	private String worldModelProductKey(
		int height,
		int sectionX,
		int sectionY,
		boolean includeRoofGeometry,
		long terrainRevision,
		NativeLayeredTerrainSnapshot nativeTerrain,
		int worldOffsetX,
		int worldOffsetZ) {
		return sectionWindowKey(
			height,
			sectionX,
			sectionY,
			terrainRevision,
			nativeTerrain,
			worldOffsetX,
			worldOffsetZ)
			+ (includeRoofGeometry
				? "-world-product-roofs"
				: "-world-product-no-roofs")
			+ "-floor-local";
	}

	public final void removeGameObject_CollisonFlags(int id, int x, int z) {
		try {

			if (isLocalFaceTile(x, z))
				if (Objects.requireNonNull(EntityHandler.getObjectDef(id)).getType() == 1 || Objects.requireNonNull(EntityHandler.getObjectDef(id)).getType() == 2) {
					int var5 = this.getTileDirection((int) x, z);
					int var6;
					int var7;
					if (var5 != 0 && var5 != 4) {
						var7 = Objects.requireNonNull(EntityHandler.getObjectDef(id)).getWidth();
						var6 = Objects.requireNonNull(EntityHandler.getObjectDef(id)).getHeight();
					} else {
						var7 = Objects.requireNonNull(EntityHandler.getObjectDef(id)).getWidth();
						var6 = Objects.requireNonNull(EntityHandler.getObjectDef(id)).getHeight();
					}

						for (int var8 = Math.max(0, x);
							var8 < Math.min(
								LOCAL_TILE_COUNT, x + var6);
							++var8)
							for (int var9 = Math.max(0, z);
								var9 < Math.min(
									LOCAL_TILE_COUNT, z + var7);
								++var9)
							if (Objects.requireNonNull(EntityHandler.getObjectDef(id)).getType() != 1) {
								if (var5 == 0) {
									this.collisionFlags[var8][var9] = FastMath
										.bitwiseAnd(this.collisionFlags[var8][var9], ~CollisionFlag.WALL_EAST);
									if (var8 > 0)
										this.collisionFlagModify(var8 - 1, var9, 0xFFFF, CollisionFlag.WALL_WEST);
								} else if (var5 != 2) {
									if (var5 != 4) {
										if (var5 == 6) {
											this.collisionFlags[var8][var9] = FastMath.bitwiseAnd(
												this.collisionFlags[var8][var9], ~CollisionFlag.WALL_NORTH);
											if (var9 > 0)
												this.collisionFlagModify(var8, var9 - 1, 0xFFFF,
													CollisionFlag.WALL_SOUTH);
										}
									} else {
										this.collisionFlags[var8][var9] = FastMath
											.bitwiseAnd(this.collisionFlags[var8][var9], ~CollisionFlag.WALL_WEST);
										if (var8 < LOCAL_FACE_TILE_COUNT)
											this.collisionFlagModify(1 + var8, var9, 0xFFFF, CollisionFlag.WALL_EAST);
									}
								} else {
									this.collisionFlags[var8][var9] = FastMath
										.bitwiseAnd(this.collisionFlags[var8][var9], ~CollisionFlag.WALL_SOUTH);
									if (var9 < LOCAL_FACE_TILE_COUNT)
										this.collisionFlagModify(var8, var9 + 1, 0xFFFF, CollisionFlag.WALL_NORTH);
								}
							} else
								this.collisionFlags[var8][var9] = FastMath.bitwiseAnd(this.collisionFlags[var8][var9],
									~CollisionFlag.FULL_BLOCK_C);

					this.setVertexLightArea(x, z, var6, var7);
				}
		} catch (RuntimeException var10) {
			throw GenUtil.makeThrowable(var10, "k.D(" + id + ',' + x + ',' + z + ',' + 4081 + ')');
		}
	}

	public final void removeWallObject_CollisionFlags(boolean var1, int dir, int z, int x, int id) {
		try {
			if (updateSurfaceWallCollision(id, x, z, dir, false)) return;

			if (isLocalFaceTile(x, z))
				if (Objects.requireNonNull(EntityHandler.getDoorDef(id)).getDoorType() == 1) {
					if (dir == 0) {
						this.collisionFlags[x][z] = FastMath.bitwiseAnd(this.collisionFlags[x][z],
							~CollisionFlag.WALL_NORTH);
						if (z > 0)
							this.collisionFlagModify(x, z - 1, 0xFFFF, CollisionFlag.WALL_SOUTH);
					} else if (dir == 1) {
						this.collisionFlags[x][z] = FastMath.bitwiseAnd(this.collisionFlags[x][z],
							~CollisionFlag.WALL_EAST);
						if (x > 0)
							this.collisionFlagModify(x - 1, z, 0xFFFF, CollisionFlag.WALL_WEST);
					} else if (dir == 2)
						this.collisionFlags[x][z] = FastMath.bitwiseAnd(this.collisionFlags[x][z],
							~CollisionFlag.FULL_BLOCK_A);
					else if (dir == 3)
						this.collisionFlags[x][z] = FastMath.bitwiseAnd(this.collisionFlags[x][z],
							~CollisionFlag.FULL_BLOCK_B);

					this.setVertexLightArea(x, z, 1, 1);
				}
		} catch (RuntimeException var7) {
			throw GenUtil.makeThrowable(var7, "k.IA(" + true + ',' + dir + ',' + z + ',' + x + ',' + id + ')');
		}
	}

	private void resetModels() {
		try {
			this.scene.removeAllGameObjects(false);
			clearTerrainModelGrids();
		} catch (RuntimeException var4) {
			throw GenUtil.makeThrowable(var4, "k.G(" + -10185 + ')');
		}
	}

	private void clearTerrainModelGrids() {
		Arrays.fill(modelLandscapeGrid, null);
		for (int plane = 0; plane < 4; plane++) {
			Arrays.fill(modelWallGrid[plane], null);
			Arrays.fill(modelRoofGrid[plane], null);
		}
	}

	private void setTileDecoration(int xTile, int zTile, int val) {
		try {

			Sector sector = sectorForLocalTile(xTile, zTile);
			if (sector != null) {
				sector.getTile(tileInSector(xTile), tileInSector(zTile)).groundOverlay = (byte) val;
				// this.tileDecoration[chunk][zTile + xTile * 48] = (byte) val;
			}
		} catch (RuntimeException var6) {
			throw GenUtil.makeThrowable(var6, "k.KA(" + val + ',' + zTile + ',' + "dummy" + ',' + xTile + ')');
		}
	}

	private void setTileDecorationOnBridge() {
		try {


			for (int x = 0; x < LOCAL_TILE_COUNT; ++x)
				for (int z = 0; z < LOCAL_TILE_COUNT; ++z)
					if (this.getTileDecorationID((int) x, z, 0) == 250)
						if (x % SECTION_SIZE == SECTION_SIZE - 1 && this.getTileDecorationID((int) (x + 1), z, 0) != 250
							&& this.getTileDecorationID((int) (1 + x), z, 0) != 2)
							this.setTileDecoration(x, z, 9);
						else if (z % SECTION_SIZE == SECTION_SIZE - 1 && this.getTileDecorationID((int) x, z + 1, 0) != 250
							&& this.getTileDecorationID((int) x, 1 + z, 0) != 2)
							this.setTileDecoration(x, z, 9);
						else
							this.setTileDecoration(x, z, 2);

		} catch (RuntimeException var4) {
			throw GenUtil.makeThrowable(var4, "k.N(" + 0 + ')');
		}
	}

	private void setVertexLightArea(int tileX, int tileZ, int width, int height) {
		try {

			if (tileX >= 1 && tileZ >= 1 && width + tileX < LOCAL_TILE_COUNT && height + tileZ < LOCAL_TILE_COUNT)
				for (int x = tileX; x <= width + tileX; ++x)
					for (int z = tileZ; tileZ + height >= z; ++z) {
						final int flag00 = CollisionFlag.FULL_BLOCK_C | CollisionFlag.FULL_BLOCK_B
							| CollisionFlag.WALL_NORTH | CollisionFlag.WALL_EAST;
						final int flag10 = CollisionFlag.FULL_BLOCK_C | CollisionFlag.FULL_BLOCK_A
							| CollisionFlag.WALL_WEST | CollisionFlag.WALL_NORTH;
						final int flag01 = CollisionFlag.FULL_BLOCK_C | CollisionFlag.FULL_BLOCK_A
							| CollisionFlag.WALL_SOUTH | CollisionFlag.WALL_EAST;
						final int flag11 = CollisionFlag.FULL_BLOCK_C | CollisionFlag.FULL_BLOCK_B
							| CollisionFlag.WALL_WEST | CollisionFlag.WALL_SOUTH;

						if ((flag00 & this.collisionFlagSafe(x, z)) == 0
							&& (flag10 & this.collisionFlagSafe(x - 1, z)) == 0
							&& (this.collisionFlagSafe(x, z - 1) & flag01) == 0
							&& (this.collisionFlagSafe(x - 1, z - 1) & flag11) == 0)
							this.setVertexLightOther(x, z, 0);
						else
							this.setVertexLightOther(x, z, 35);
					}
		} catch (RuntimeException var9) {
			throw GenUtil.makeThrowable(var9,
				"k.B(" + width + ',' + height + ',' + "dummy" + ',' + tileX + ',' + tileZ + ')');
		}
	}

	private void setVertexLightOther(int x, int z, int light) {
		try {

			int chunkX = x / MODEL_GRID_TILE_SIZE;
			int chunkZ = z / MODEL_GRID_TILE_SIZE;
			int chunkXM1 = (x - 1) / MODEL_GRID_TILE_SIZE;
			int chunkZM1 = (z - 1) / MODEL_GRID_TILE_SIZE;

			this.setVertexLightOther((int) chunkX, chunkZ, x, z, (int) light);
			if (chunkX != chunkXM1)
				this.setVertexLightOther((int) chunkXM1, chunkZ, x, z, (int) light);
			if (chunkZM1 != chunkZ)
				this.setVertexLightOther((int) chunkX, chunkZM1, x, z, (int) light);
			if (chunkXM1 != chunkX && chunkZ != chunkZM1)
				this.setVertexLightOther((int) chunkXM1, chunkZM1, x, z, (int) light);
		} catch (RuntimeException var9) {
			throw GenUtil.makeThrowable(var9, "k.U(" + light + ',' + "dummy" + ',' + x + ',' + z + ')');
		}
	}

	private void setVertexLightOther(int chunkX, int chunkZ, int tileX, int tileZ, int light) {
		try {

			if (chunkX < 0 || chunkZ < 0 || chunkX >= MODEL_GRID_AXIS || chunkZ >= MODEL_GRID_AXIS) {
				return;
			}
			RSModel m = this.modelLandscapeGrid[chunkX + chunkZ * MODEL_GRID_AXIS];
			if (m == null) {
				return;
			}

			for (int id = 0; m.vertHead > id; ++id)
				if (m.vertX[id] == tileX * 128 && tileZ * 128 == m.vertZ[id]) {
					m.setVertexLightOther(id, light);
					return;
				}

		} catch (RuntimeException var9) {
			throw GenUtil.makeThrowable(var9,
				"k.A(" + tileZ + ',' + light + ',' + chunkZ + ',' + 2 + ',' + chunkX + ',' + tileX + ')');
		}
	}

	public void setWorldMapPoint(int offsetX, int offsetY) {
		mapPointX = offsetX;
		mapPointZ = offsetY;
		System.out.println(mapPointX + ", " + mapPointZ);
	}

	public void generateWorldMap() {
		int plane = 0;

		int chunkX = worldTileToSection(mapPointX);
		int chunkZ = worldTileToSection(mapPointZ);

		this.loadWorldmapSection(0, plane, chunkX - 1, chunkZ - 1);
		this.loadWorldmapSection(1, plane, chunkX, chunkZ - 1);
		this.loadWorldmapSection(2, plane, chunkX - 1, chunkZ);
		this.loadWorldmapSection(3, plane, chunkX, chunkZ);

		//this.minimapGraphics.blackScreen(true);
		for (int x = 0; x < LEGACY_MINIMAP_FACE_TILE_COUNT; ++x) {
			for (int z = 0; z < LEGACY_MINIMAP_FACE_TILE_COUNT; ++z) {
				int colorResource = this.colorToResource[this.getTerrainColour(x, z)];
				int res01 = colorResource;
				int defaultVal = colorResource;
				if (plane == 1 || plane == 2) {
					colorResource = Scene.TRANSPARENT;
					res01 = Scene.TRANSPARENT;
					defaultVal = Scene.TRANSPARENT;
				}
				byte bridge00_11 = 0;
				int decorID = this.getTileDecorationID((int) x, z, plane);
				if (WorldBuilderTerrainOverlay.isBlockingBaseColor(decorID)) {
					this.collisionFlags[x][z] = FastMath.bitwiseOr(
						this.collisionFlags[x][z], CollisionFlag.FULL_BLOCK_C);
				} else if (decorID > 0) {
					TileDef definition = Objects.requireNonNull(EntityHandler.getTileDef(decorID - 1));
					int decorType = definition.getTileValue();
					int decorType2 = this.isTileType2(x, z, plane, 15282);
					colorResource = res01 = definition.getColour();
					if (decorType == 4) {
						colorResource = 1;
						res01 = 1;
						if (decorID == 12) {
							colorResource = 31;
							res01 = 31;
						}
					}

					if (decorType == 5) {
						if (this.getWallDiagonal(x, z) > 0 && this.getWallDiagonal(x, z) < 24000)
							if (this.getTileDecorationCacheVal(x - 1, z, plane, defaultVal) != Scene.TRANSPARENT && this
								.getTileDecorationCacheVal(x, z - 1, plane, defaultVal) != Scene.TRANSPARENT) {
								bridge00_11 = 0;
								colorResource = this.getTileDecorationCacheVal(x - 1, z, plane, defaultVal);
							} else if (this.getTileDecorationCacheVal(1 + x, z, plane, defaultVal) != Scene.TRANSPARENT
								&& this.getTileDecorationCacheVal(x, 1 + z, plane,
								defaultVal) != Scene.TRANSPARENT) {
								res01 = this.getTileDecorationCacheVal(x + 1, z, plane, defaultVal);
								bridge00_11 = 0;
							} else if (this.getTileDecorationCacheVal(1 + x, z, plane, defaultVal) != Scene.TRANSPARENT
								&& this.getTileDecorationCacheVal(x, z - 1, plane,
								defaultVal) != Scene.TRANSPARENT) {
								res01 = this.getTileDecorationCacheVal(x + 1, z, plane, defaultVal);
								bridge00_11 = 1;
							} else if (this.getTileDecorationCacheVal(x - 1, z, plane, defaultVal) != Scene.TRANSPARENT
								&& this.getTileDecorationCacheVal(x, z + 1, plane,
								defaultVal) != Scene.TRANSPARENT) {
								bridge00_11 = 1;
								colorResource = this.getTileDecorationCacheVal(x - 1, z, plane, defaultVal);
							}
					} else if (!definition.isBlendedColour() && !definition.isFeatheredTexture()
						&& (decorType != 2 || this.getWallDiagonal(x, z) > 0 && this.getWallDiagonal(x, z) < 24000))
						if (decorType2 != this.isTileType2(x - 1, z, plane, 15282)
							&& this.isTileType2(x, z - 1, plane, 15282) != decorType2) {
							colorResource = defaultVal;
							bridge00_11 = 0;
						} else if (decorType2 != this.isTileType2(x + 1, z, plane, 15282)
							&& this.isTileType2(x, z + 1, plane, 15282) != decorType2) {
							bridge00_11 = 0;
							res01 = defaultVal;
						} else if (decorType2 != this.isTileType2(1 + x, z, plane, 15282)
							&& this.isTileType2(x, z - 1, plane, 15282) != decorType2) {
							res01 = defaultVal;
							bridge00_11 = 1;
						} else if (decorType2 != this.isTileType2(x - 1, z, plane, 15282)
							&& decorType2 != this.isTileType2(x, 1 + z, plane, 15282)) {
							colorResource = defaultVal;
							bridge00_11 = 1;
						}

					if (definition.getObjectType() != 0)
						this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z],
							CollisionFlag.FULL_BLOCK_C);

					if (decorType == 2)
						this.collisionFlags[x][z] = FastMath.bitwiseOr(this.collisionFlags[x][z], CollisionFlag.OBJECT);
				}
				this.drawMinimapTile(x, (int) z, bridge00_11, res01, colorResource);
			}
		}
		for (int x = 1; x < LEGACY_MINIMAP_FACE_TILE_COUNT; ++x) {
			for (int z = 1; z < LEGACY_MINIMAP_FACE_TILE_COUNT; ++z) {
				if (this.getTileDecorationID((int) x, z, plane) > 0
					&& tileDecorationType(this.getTileDecorationID((int) x, z, plane)) == 4) {
					int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(this.getTileDecorationID(x, z, plane) - 1)).getColour();
					this.drawMinimapTile(x, z, 0, tileDecor, tileDecor);
				} else if (this.getTileDecorationID((int) x, z, plane) == 0
					|| tileDecorationType(this.getTileDecorationID(x, z, plane)) != 3) {
					if (this.getTileDecorationID(x, z + 1, plane) > 0
						&& tileDecorationType(this.getTileDecorationID(x, 1 + z, plane)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(this.getTileDecorationID((int) x, z + 1, plane) - 1))
							.getColour();
						this.drawMinimapTile(x, (int) z, 0, tileDecor, tileDecor);
					}

					if (this.getTileDecorationID((int) x, z - 1, plane) > 0
						&& tileDecorationType(this.getTileDecorationID((int) x, z - 1, plane)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(this.getTileDecorationID((int) x, z - 1, plane) - 1))
							.getColour();
						this.drawMinimapTile(x, (int) z, 0, tileDecor, tileDecor);
					}

					if (this.getTileDecorationID((int) (x + 1), z, plane) > 0
						&& tileDecorationType(this.getTileDecorationID((int) (x + 1), z, plane)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(this.getTileDecorationID((int) (1 + x), z, plane) - 1))
							.getColour();
						this.drawMinimapTile(x, (int) z, 0, tileDecor, tileDecor);
					}

					if (this.getTileDecorationID((int) (x - 1), z, plane) > 0
						&& tileDecorationType(this.getTileDecorationID((int) (x - 1), z, plane)) == 4) {
						int tileDecor = Objects.requireNonNull(EntityHandler.getTileDef(this.getTileDecorationID((int) (x - 1), z, plane) - 1))
							.getColour();
						this.drawMinimapTile(x, (int) z, 0, tileDecor, tileDecor);
					}
				}
			}
		}

		final int wallColor = 6316128;
		for (int x = 0; x < LEGACY_MINIMAP_FACE_TILE_COUNT; ++x)
			for (int z = 0; z < LEGACY_MINIMAP_FACE_TILE_COUNT; ++z) {

				int wall = this.getVerticalWall(x, z);
				if (wall > 0 && (Objects.requireNonNull(EntityHandler.getDoorDef(wall - 1)).getUnknown() == 0 || this.showInvisibleWalls)) {
					this.minimapGraphics.drawLineHoriz(x * 3, z * 3, 3, wallColor);
				}
				wall = this.getHorizontalWall(x, z);
				if (wall > 0 && (Objects.requireNonNull(EntityHandler.getDoorDef(wall - 1)).getUnknown() == 0 || this.showInvisibleWalls)) {
					this.minimapGraphics.drawLineVert(x * 3, z * 3, wallColor, 3);
				}
				wall = this.getWallDiagonal(x, z);
				if (wall > 0 && wall < 12000
					&& (Objects.requireNonNull(EntityHandler.getDoorDef(wall - 1)).getUnknown() == 0 || this.showInvisibleWalls)) {
					this.minimapGraphics.setPixel(x * 3, z * 3, wallColor);
					this.minimapGraphics.setPixel(1 + x * 3, 1 + z * 3, wallColor);
					this.minimapGraphics.setPixel(x * 3 + 2, 2 + z * 3, wallColor);
				}
				if (wall > 12000 && wall < 24000
					&& (Objects.requireNonNull(EntityHandler.getDoorDef(wall - 12001)).getUnknown() == 0 || this.showInvisibleWalls)) {

					this.minimapGraphics.setPixel(2 + x * 3, z * 3, wallColor);
					this.minimapGraphics.setPixel(x * 3 + 1, z * 3 + 1, wallColor);
					this.minimapGraphics.setPixel(x * 3, 2 + z * 3, wallColor);
				}
			}
		this.minimapGraphics.copyPixelDataToSurface(GraphicsController.SPRITE_LAYER.WORLDMAP, 0, 0,
			MINIMAP_PIXEL_SIZE, MINIMAP_PIXEL_SIZE);
	}

	private void loadWorldmapSection(int sector, int height, int sectionX, int sectionY) {
		worldMapSector[sector] = loadSectorTemplate(height, sectionX, sectionY).copy();
		applyWorldEditorTerrainPatches(worldMapSector[sector],height,sectionX,sectionY);
	}

	private void loadSection(int sector, int height, int sectionX, int sectionY) {
		sectors[sector] = loadSectorTemplate(height, sectionX, sectionY).copy();
		applyWorldEditorTerrainPatches(sectors[sector],height,sectionX,sectionY);
	}

	public void applyWorldEditorTerrainPatch(int plane,int archiveX,int archiveZ,int elevation,int groundTexture,int groundOverlay,
		int roofTexture,int horizontalWall,int verticalWall,int diagonal,boolean overlayPainted){
		int sectionX=Math.floorDiv(archiveX,SECTION_SIZE),sectionY=Math.floorDiv(archiveZ,SECTION_SIZE);
		int localX=Math.floorMod(archiveX,SECTION_SIZE),localZ=Math.floorMod(archiveZ,SECTION_SIZE);
		String sector=sectorFilename(plane,sectionX,sectionY);
		synchronized(worldEditorTerrainPatchLock){
			worldEditorTerrainWasEdited = true;
			retainedVisualSurfaceHalo = null;
			retainedCompleteSurfaceHalos = Collections.emptyList();
			Map<Integer,TerrainPatch> patches=worldEditorTerrainPatches.get(sector);
			if(patches==null){patches=new HashMap<Integer,TerrainPatch>();worldEditorTerrainPatches.put(sector,patches);}
			int key=localX*SECTION_SIZE+localZ;TerrainPatch previous=patches.get(key);
			patches.put(key,new TerrainPatch(localX,localZ,elevation,groundTexture,groundOverlay,roofTexture,horizontalWall,verticalWall,diagonal,overlayPainted||(previous!=null&&previous.editorPaintedOverlay)));
			worldEditorTerrainRevision.incrementAndGet();
		}
	}
	/**
	 * Drops client-side edit echoes after the server has supplied a complete new
	 * authoritative terrain snapshot. Keeping them would replay pre-publication
	 * elevations over a live Region Cut/Paste reload.
	 */
	public void clearWorldEditorTerrainPatchesForAuthoritativeReload(){
		synchronized(worldEditorTerrainPatchLock){
			if(worldEditorTerrainPatches.isEmpty())return;
			worldEditorTerrainPatches.clear();
			worldEditorTerrainRevision.incrementAndGet();
		}
	}
	public int[] getWorldEditorTerrainTileState(int localX,int localZ){
		Sector sector=sectorForLocalTile(localX,localZ);if(sector==null)return null;
		com.openrsc.client.model.Tile tile=sector.getTile(tileInSector(localX),tileInSector(localZ));
		return new int[]{tile.groundElevation,tile.groundTexture&0xff,tile.groundOverlay&0xff,tile.roofTexture&0xff,
			tile.horizontalWall&0xff,tile.verticalWall&0xff,tile.diagonalWalls};
	}
	private void applyWorldEditorTerrainPatches(Sector sector,int plane,int sectionX,int sectionY){
		if(sector==null)return;Map<Integer,TerrainPatch> snapshot;
		synchronized(worldEditorTerrainPatchLock){Map<Integer,TerrainPatch> stored=worldEditorTerrainPatches.get(sectorFilename(plane,sectionX,sectionY));if(stored==null||stored.isEmpty())return;snapshot=new HashMap<Integer,TerrainPatch>(stored);}
		for(TerrainPatch patch:snapshot.values()){
			com.openrsc.client.model.Tile tile=sector.getTile(patch.localX,patch.localZ);
				tile.groundElevation=patch.elevation;tile.groundTexture=(byte)patch.groundTexture;tile.groundOverlay=(byte)patch.groundOverlay;
			tile.roofTexture=(byte)patch.roofTexture;tile.horizontalWall=(byte)patch.horizontalWall;tile.verticalWall=(byte)patch.verticalWall;tile.diagonalWalls=patch.diagonal;tile.editorPaintedOverlay=patch.editorPaintedOverlay;
		}
	}
	private static final class TerrainPatch{
		final int localX,localZ,elevation,groundTexture,groundOverlay,roofTexture,horizontalWall,verticalWall,diagonal;final boolean editorPaintedOverlay;
		TerrainPatch(int x,int z,int e,int t,int o,int r,int h,int v,int d,boolean painted){localX=x;localZ=z;elevation=e;groundTexture=t;groundOverlay=o;roofTexture=r;horizontalWall=h;verticalWall=v;diagonal=d;editorPaintedOverlay=painted;}
	}

	private Sector loadSectorTemplate(int height, int sectionX, int sectionY) {
		String filename = sectorFilename(height, sectionX, sectionY);
		this.worldStreamManager.markRequested(height, sectionX, sectionY);
		Sector cached;
		synchronized (sectorCacheLock) {
			cached = sectorTemplateCache.get(filename);
			if (cached != null) {
				this.worldStreamManager.markCacheHit(height, sectionX, sectionY);
				return cached;
			}
		}

		long decodeStart = WorldStreamManager.now();
		this.worldStreamManager.markDecoding(height, sectionX, sectionY);
		Sector sector = readSectorTemplate(filename, height);
		this.worldStreamManager.markDecoded(height, sectionX, sectionY, WorldStreamManager.elapsedSince(decodeStart));
		synchronized (sectorCacheLock) {
			cached = sectorTemplateCache.get(filename);
			if (cached != null) {
				this.worldStreamManager.markCacheHit(height, sectionX, sectionY);
				return cached;
			}
			sectorTemplateCache.put(filename, sector);
			return sector;
		}
	}

	private Sector readSectorTemplate(String filename, int height) {
		requireLegacyLandscapeArchiveReadAllowed("sector-entry-read");
		try {
			ZipEntry e;
			ByteBuffer data = null;
			long archiveLockStartedNanos =
				RenderTelemetry.boundaryDiagnosticsNow();
			long archiveLockWaitNanos = 0L;
			long archiveReadStartedNanos = 0L;
			long archiveReadNanos = 0L;
			synchronized (tileArchiveLock) {
				if (archiveLockStartedNanos != 0L) {
					long acquiredNanos = System.nanoTime();
					archiveLockWaitNanos =
						acquiredNanos - archiveLockStartedNanos;
					archiveReadStartedNanos = acquiredNanos;
				}
				e = tileArchive.getEntry(filename);
				if (e != null) {
					data = DataConversions
						.streamToBuffer(new BufferedInputStream(tileArchive.getInputStream(e)));
				}
				if (archiveReadStartedNanos != 0L) {
					archiveReadNanos =
						System.nanoTime() - archiveReadStartedNanos;
				}
			}
			RenderTelemetry.recordBoundaryLockWait(
				"tile-archive",
				archiveLockStartedNanos,
				archiveLockWaitNanos);
			RenderTelemetry.recordBoundaryDiskRead(
				"tile-archive",
				data == null ? 0L : data.remaining(),
				archiveReadStartedNanos,
				archiveReadNanos);
			if (e == null) {
				Sector sector = new Sector();
				if (height == 0 || height == 3) {
					for (int i = 0; i < 2304; i++) {
						sector.getTile(i).groundOverlay = (byte) (height == 0 ? -6 : 8);
					}
				}
				return sector;
			}
			return Sector.unpack(data);
		} catch (Exception e) {
			e.printStackTrace();
			System.exit(1);
		}
		return new Sector();
	}

	private String sectorFilename(int height, int sectionX, int sectionY) {
		return "h" + height + "x" + sectionX + "y" + sectionY;
	}

	public static final class NativeLayeredTerrainPrebuildResult {
		private final String activeScopeIdentity;
		private final String stagedScopeIdentity;
		private final long sourceRevision;
		private final long targetRevision;
		private final int worldOffsetX;
		private final int worldOffsetZ;
		private final int plane;
		private final int sectionX;
		private final int sectionY;
		private final boolean includeRoofGeometry;
		private final boolean cpuCacheHit;
		private final boolean productCacheHit;
		private final long elapsedNanos;

		private NativeLayeredTerrainPrebuildResult(
			String activeScopeIdentity,
			String stagedScopeIdentity,
			long sourceRevision,
			long targetRevision,
			int worldOffsetX,
			int worldOffsetZ,
			int plane,
			int sectionX,
			int sectionY,
			boolean includeRoofGeometry,
			boolean cpuCacheHit,
			boolean productCacheHit,
			long elapsedNanos) {
			this.activeScopeIdentity = activeScopeIdentity;
			this.stagedScopeIdentity = stagedScopeIdentity;
			this.sourceRevision = sourceRevision;
			this.targetRevision = targetRevision;
			this.worldOffsetX = worldOffsetX;
			this.worldOffsetZ = worldOffsetZ;
			this.plane = plane;
			this.sectionX = sectionX;
			this.sectionY = sectionY;
			this.includeRoofGeometry = includeRoofGeometry;
			this.cpuCacheHit = cpuCacheHit;
			this.productCacheHit = productCacheHit;
			this.elapsedNanos = elapsedNanos;
		}

		public String summary() {
			return "NATIVE_TERRAIN_PREBUILD"
				+ " plane=" + plane
				+ " window=" + sectionX + "," + sectionY
				+ " sourceRevision=" + sourceRevision
				+ " targetRevision=" + targetRevision
				+ " cpu=" + (cpuCacheHit ? "hit" : "built")
				+ " product="
					+ (productCacheHit ? "hit" : "built")
				+ " elapsedMs="
					+ String.format(
						java.util.Locale.ROOT,
						"%.3f",
						elapsedNanos / 1_000_000.0D);
		}
	}

	private static final class NativeWorldModelPrebuild {
		private final boolean productCacheHit;
		private final long elapsedNanos;
		private final Renderer3DWorldChunkFrame.ChunkMesh drawMesh;
		private final PreparedLocalTerrain localTerrain;

		private NativeWorldModelPrebuild(
			boolean productCacheHit,
			long elapsedNanos,
			Renderer3DWorldChunkFrame.ChunkMesh drawMesh, PreparedLocalTerrain localTerrain) {
			this.productCacheHit = productCacheHit;
			this.elapsedNanos = elapsedNanos;
			this.drawMesh = drawMesh;
			this.localTerrain = localTerrain;
		}
	}

	public static final class NativeLayeredTerrainHaloPrebuildResult {
		private final String activeScopeIdentity;
		private final String haloScopeIdentity;
		private final int haloProtocolVersion;
		private final long sourceRevision;
		private final int worldOffsetX;
		private final int worldOffsetZ;
		private final int plane;
		private final int sectionX;
		private final int sectionY;
		private final boolean includeRoofGeometry;
		private final List<Renderer3DWorldChunkFrame.ChunkMesh> outerChunks;
		private final List<Renderer3DWorldChunkFrame.ChunkMesh> preparedDrawChunks;
		private final PreparedLocalTerrain localTerrain;
		private final SurfaceTerrainDrawField fixedDraw;
		private final List<Renderer3DWorldChunkFrame.ChunkMesh>
			retentionChunks;
		private final int triangleCount;
		private final boolean activeProductCacheHit;
		private final int reusedCells;
		private final int builtCells;
		private final String compactDiagnosticSummary;
		private final String cellDiagnostics;
		// Assigned on the preparation thread before handing off the completed immutable source pair.
		private NativeLayeredTerrainSnapshot predictedVisual, predictedStructural;
		private SurfaceDrawPreparation deferredDraw;
		private final long elapsedNanos;

		private NativeLayeredTerrainHaloPrebuildResult(
			String activeScopeIdentity,
			String haloScopeIdentity,
			int haloProtocolVersion,
			long sourceRevision,
			int worldOffsetX,
			int worldOffsetZ,
			int plane,
			int sectionX,
			int sectionY,
			boolean includeRoofGeometry,
			List<Renderer3DWorldChunkFrame.ChunkMesh> outerChunks,
			List<Renderer3DWorldChunkFrame.ChunkMesh> retentionChunks,
			Renderer3DWorldChunkFrame.ChunkMesh center,
			PreparedLocalTerrain localTerrain,
			SurfaceTerrainDrawField fixedDraw,
			int triangleCount,
			boolean activeProductCacheHit,
			int reusedCells,
			int builtCells,
			String compactDiagnosticSummary,
			String cellDiagnostics,
			long elapsedNanos) {
			this.activeScopeIdentity = activeScopeIdentity;
			this.haloScopeIdentity = haloScopeIdentity;
			this.haloProtocolVersion = haloProtocolVersion;
			this.sourceRevision = sourceRevision;
			this.worldOffsetX = worldOffsetX;
			this.worldOffsetZ = worldOffsetZ;
			this.plane = plane;
			this.sectionX = sectionX;
			this.sectionY = sectionY;
			this.includeRoofGeometry = includeRoofGeometry;
			this.localTerrain = localTerrain;
			this.fixedDraw = fixedDraw;
			this.outerChunks = Collections.unmodifiableList(
				new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(
					outerChunks));
			if (center == null) {
				this.preparedDrawChunks = this.outerChunks;
			} else {
				List<Renderer3DWorldChunkFrame.ChunkMesh> drawMeshes = new ArrayList<>(outerChunks.size() + 1);
				drawMeshes.add(center);
				drawMeshes.addAll(outerChunks);
				this.preparedDrawChunks = Collections.unmodifiableList(drawMeshes);
			}
			this.retentionChunks = Collections.unmodifiableList(
				new ArrayList<Renderer3DWorldChunkFrame.ChunkMesh>(
					retentionChunks));
			this.triangleCount = triangleCount;
			this.activeProductCacheHit = activeProductCacheHit;
			this.reusedCells = reusedCells;
			this.builtCells = builtCells;
			this.compactDiagnosticSummary = compactDiagnosticSummary;
			this.cellDiagnostics = cellDiagnostics;
			this.elapsedNanos = elapsedNanos;
		}

		public long getDiagnosticBuildNanos() {
			return elapsedNanos;
		}

		public int getDiagnosticTriangleCount() {
			return triangleCount;
		}

		public boolean isDiagnosticActiveProductCacheHit() {
			return activeProductCacheHit;
		}

		public int getDiagnosticReusedCells() {
			return reusedCells;
		}

		public int getDiagnosticBuiltCells() {
			return builtCells;
		}

		public String summary() {
			return "NATIVE_TERRAIN_SYMMETRIC_FIELD"
				+ " detail="
					+ (haloProtocolVersion
							== NativeLayeredTerrainSnapshot
								.SYMMETRIC_STRUCTURE_PROTOCOL_VERSION
						? "structure"
						: "terrain")
				+ " plane=" + plane
				+ " center=" + sectionX + "," + sectionY
				+ " radius=2"
				+ " outerSectors=" + outerChunks.size() + "/16"
				+ " triangles=" + triangleCount
				+ " coverage={" + compactDiagnosticSummary + "}"
				+ " cells={" + cellDiagnostics + "}"
				+ " sourceRevision=" + sourceRevision
				+ " elapsedMs="
					+ String.format(
						java.util.Locale.ROOT,
						"%.3f",
						elapsedNanos / 1_000_000.0D);
		}
	}

	private static final class NativeLayeredTerrainApplyResult {
		private final int appliedTiles;
		private final int nonVoidTiles;

		private NativeLayeredTerrainApplyResult(
			int appliedTiles,
			int nonVoidTiles) {
			this.appliedTiles = appliedTiles;
			this.nonVoidTiles = nonVoidTiles;
		}
	}

	private static final class WorldModelProduct {
		private final TerrainModelInput terrainInput;
		private final WallModelInput wallInput;
		private final RoofModelInput roofInput;
		private final WorldGpuChunkMesh gpuChunkMesh;

		private WorldModelProduct(
			TerrainModelInput terrainInput,
			WallModelInput wallInput,
			RoofModelInput roofInput,
			WorldGpuChunkMesh gpuChunkMesh) {
			this.terrainInput = terrainInput;
			this.wallInput = wallInput;
			this.roofInput = roofInput;
			this.gpuChunkMesh = gpuChunkMesh;
		}

		private boolean hasTerrainIfNeeded(boolean includeTerrain) {
			return !includeTerrain || terrainInput != null;
		}
	}

	private static final class PreparedRendererChunkKey {
		private final int plane;
		private final int centerSectionX;
		private final int centerSectionY;
		private final int originWorldX;
		private final int originWorldZ;
		private final long storageSignature;
		private final boolean terrainGrid;
		private final int lowerY;

		private PreparedRendererChunkKey(
			WorldGpuChunkMesh mesh, int lowerY,
			boolean terrainGrid) {
			this.lowerY = lowerY;
			this.plane = mesh.plane;
			this.centerSectionX = mesh.centerSectionX;
			this.centerSectionY = mesh.centerSectionY;
			this.originWorldX = mesh.originWorldX;
			this.originWorldZ = mesh.originWorldZ;
			this.storageSignature = mesh.signature;
			this.terrainGrid = terrainGrid;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof PreparedRendererChunkKey)) {
				return false;
			}
			PreparedRendererChunkKey key =
				(PreparedRendererChunkKey) other;
			return plane == key.plane
				&& centerSectionX == key.centerSectionX
				&& centerSectionY == key.centerSectionY
				&& originWorldX == key.originWorldX
				&& originWorldZ == key.originWorldZ
				&& storageSignature == key.storageSignature
				&& lowerY == key.lowerY
				&& terrainGrid == key.terrainGrid;
		}

		@Override
		public int hashCode() {
			int result = plane;
			result = 31 * result + centerSectionX;
			result = 31 * result + centerSectionY;
			result = 31 * result + originWorldX;
			result = 31 * result + originWorldZ;
			result = 31 * result
				+ (int) (storageSignature ^ storageSignature >>> 32);
			result = 31 * result + lowerY;
			return 31 * result + (terrainGrid ? 1 : 0);
		}
	}

	private static final class WorldGpuChunkMesh {
		private final int plane;
		private final int centerSectionX;
		private final int centerSectionY;
		private final int originWorldX;
		private final int originWorldZ;
		private final int[] vertexCoords;
		private final float[] vertexTextureU;
		private final float[] vertexTextureV;
		private final int[] vertexLights;
		private final int[] vertexTerrainBlendColors;
		private final int[] vertexTerrainBlendStrengths;
		private final int[] indices;
		private final int[] triangleTextures;
		private final int[] triangleFallbackColors;
		private final Renderer3DModelKind[] triangleModelKinds;
		private final Renderer3DMaterialFamily[] triangleMaterialFamilies;
		private final int[] triangleTerrainVariationMasks;
		private final Renderer3DWorldChunkFrame.ShadowCaster[] shadowCasters;
		private final Renderer3DWorldChunkFrame.GlowEmitter[] glowEmitters;
		private final long[] roofCoverageBits;
		private final int roofCoverageAxis;
		private final int roofCoveredTileCount;
		private final int terrainTriangles;
		private final int wallTriangles;
		private final int roofTriangles;
		private final long signature;

		private WorldGpuChunkMesh(
			int plane,
			int centerSectionX,
			int centerSectionY,
			int originWorldX,
			int originWorldZ,
			int[] vertexCoords,
			float[] vertexTextureU,
			float[] vertexTextureV,
			int[] vertexLights,
			int[] vertexTerrainBlendColors,
			int[] vertexTerrainBlendStrengths,
			int[] indices,
			int[] triangleTextures,
			int[] triangleFallbackColors,
			Renderer3DModelKind[] triangleModelKinds,
			Renderer3DMaterialFamily[] triangleMaterialFamilies,
			int[] triangleTerrainVariationMasks,
			Renderer3DWorldChunkFrame.ShadowCaster[] shadowCasters,
			Renderer3DWorldChunkFrame.GlowEmitter[] glowEmitters,
			long[] roofCoverageBits,
			int roofCoverageAxis,
			int roofCoveredTileCount,
			int terrainTriangles,
			int wallTriangles,
			int roofTriangles,
			long signature) {
			this.plane = plane;
			this.centerSectionX = centerSectionX;
			this.centerSectionY = centerSectionY;
			this.originWorldX = originWorldX;
			this.originWorldZ = originWorldZ;
			this.vertexCoords = vertexCoords;
			this.vertexTextureU = vertexTextureU;
			this.vertexTextureV = vertexTextureV;
			this.vertexLights = vertexLights;
			this.vertexTerrainBlendColors = vertexTerrainBlendColors;
			this.vertexTerrainBlendStrengths = vertexTerrainBlendStrengths;
			this.indices = indices;
			this.triangleTextures = triangleTextures;
			this.triangleFallbackColors = triangleFallbackColors;
			this.triangleModelKinds = triangleModelKinds;
			this.triangleMaterialFamilies = triangleMaterialFamilies;
			this.triangleTerrainVariationMasks = triangleTerrainVariationMasks;
			this.shadowCasters = shadowCasters;
			this.glowEmitters = glowEmitters;
			this.roofCoverageBits = roofCoverageBits;
			this.roofCoverageAxis = roofCoverageAxis;
			this.roofCoveredTileCount = roofCoveredTileCount;
			this.terrainTriangles = terrainTriangles;
			this.wallTriangles = wallTriangles;
			this.roofTriangles = roofTriangles;
			this.signature = signature;
		}

		private int getTriangleCount() {
			return triangleTextures.length;
		}

		private Renderer3DWorldChunkFrame.ChunkMesh toRenderer3DWorldChunkMesh() {
			return new Renderer3DWorldChunkFrame.ChunkMesh(
				plane,
				centerSectionX,
				centerSectionY,
				originWorldX,
				originWorldZ,
				vertexCoords,
				vertexTextureU,
				vertexTextureV,
				vertexLights,
				vertexTerrainBlendColors,
				vertexTerrainBlendStrengths,
				indices,
				triangleTextures,
				triangleFallbackColors,
				triangleModelKinds,
				triangleMaterialFamilies,
				shadowCasters,
				glowEmitters,
				triangleTerrainVariationMasks,
				roofCoverageBits,
				roofCoverageAxis,
				roofCoveredTileCount,
				terrainTriangles,
				wallTriangles,
				roofTriangles,
				false,
				Renderer3DWorldChunkFrame.CHUNK_ROLE_WORLD,
				signature);
		}

		private Renderer3DWorldChunkFrame.ChunkMesh
			toRenderer3DWorldChunkFringe(int deltaX, int deltaY) {
			if (deltaX < -1 || deltaX > 1
				|| deltaY < -1 || deltaY > 1
				|| deltaX == 0 && deltaY == 0
				|| indices.length != triangleTextures.length * 3) {
				return null;
			}
			boolean[] included =
				new boolean[triangleTextures.length];
			int includedTriangles = 0;
			int lowEdge = SECTION_SIZE * 128;
			int highEdge =
				SECTION_SIZE * (ACTIVE_SECTION_GRID - 1) * 128;
			for (int triangle = 0;
					triangle < triangleTextures.length;
					triangle++) {
				int minX = Integer.MAX_VALUE;
				int maxX = Integer.MIN_VALUE;
				int minZ = Integer.MAX_VALUE;
				int maxZ = Integer.MIN_VALUE;
				for (int corner = 0; corner < 3; corner++) {
					int vertex = indices[triangle * 3 + corner];
					int coord = vertex * 3;
					if (coord < 0
						|| coord + 2 >= vertexCoords.length) {
						return null;
					}
					int x = vertexCoords[coord];
					int z = vertexCoords[coord + 2];
					minX = Math.min(minX, x);
					maxX = Math.max(maxX, x);
					minZ = Math.min(minZ, z);
					maxZ = Math.max(maxZ, z);
				}
				boolean incomingX = deltaX < 0
					? minX <= lowEdge
					: deltaX > 0 && maxX >= highEdge;
				boolean incomingZ = deltaY < 0
					? minZ <= lowEdge
					: deltaY > 0 && maxZ >= highEdge;
				if (incomingX || incomingZ) {
					included[triangle] = true;
					includedTriangles++;
				}
			}
			if (includedTriangles == 0) {
				return null;
			}

			int shiftX = deltaX * SECTION_SIZE * 128;
			int shiftZ = deltaY * SECTION_SIZE * 128;
			int fringeVertexCount = includedTriangles * 3;
			int[] fringeVertexCoords =
				new int[fringeVertexCount * 3];
			float[] fringeTextureU =
				new float[fringeVertexCount];
			float[] fringeTextureV =
				new float[fringeVertexCount];
			int[] fringeLights =
				new int[fringeVertexCount];
			int[] fringeBlendColors =
				new int[fringeVertexCount];
			int[] fringeBlendStrengths =
				new int[fringeVertexCount];
			int[] fringeIndices =
				new int[includedTriangles * 3];
			int[] fringeTextures =
				new int[includedTriangles];
			int[] fringeFallbackColors =
				new int[includedTriangles];
			Renderer3DModelKind[] fringeKinds =
				new Renderer3DModelKind[includedTriangles];
			Renderer3DMaterialFamily[] fringeFamilies =
				new Renderer3DMaterialFamily[includedTriangles];
			int[] fringeVariationMasks =
				new int[includedTriangles];
			int targetTriangle = 0;
			int terrainCount = 0;
			int wallCount = 0;
			int roofCount = 0;
			for (int triangle = 0;
					triangle < included.length;
					triangle++) {
				if (!included[triangle]) {
					continue;
				}
				for (int corner = 0; corner < 3; corner++) {
					int sourceVertex =
						indices[triangle * 3 + corner];
					int targetVertex =
						targetTriangle * 3 + corner;
					int sourceCoord = sourceVertex * 3;
					int targetCoord = targetVertex * 3;
					fringeVertexCoords[targetCoord] =
						Math.addExact(
							vertexCoords[sourceCoord],
							shiftX);
					fringeVertexCoords[targetCoord + 1] =
						vertexCoords[sourceCoord + 1];
					fringeVertexCoords[targetCoord + 2] =
						Math.addExact(
							vertexCoords[sourceCoord + 2],
							shiftZ);
					fringeTextureU[targetVertex] =
						vertexTextureU[sourceVertex];
					fringeTextureV[targetVertex] =
						vertexTextureV[sourceVertex];
					fringeLights[targetVertex] =
						vertexLights[sourceVertex];
					fringeBlendColors[targetVertex] =
						vertexTerrainBlendColors[sourceVertex];
					fringeBlendStrengths[targetVertex] =
						vertexTerrainBlendStrengths[sourceVertex];
					fringeIndices[targetVertex] = targetVertex;
				}
				fringeTextures[targetTriangle] =
					triangleTextures[triangle];
				fringeFallbackColors[targetTriangle] =
					triangleFallbackColors[triangle];
				Renderer3DModelKind kind =
					triangleModelKinds[triangle];
				fringeKinds[targetTriangle] = kind;
				fringeFamilies[targetTriangle] =
					triangleMaterialFamilies[triangle];
				fringeVariationMasks[targetTriangle] =
					triangleTerrainVariationMasks[triangle];
				if (kind == Renderer3DModelKind.TERRAIN) {
					terrainCount++;
				} else if (kind == Renderer3DModelKind.WALL) {
					wallCount++;
				} else if (kind == Renderer3DModelKind.ROOF) {
					roofCount++;
				}
				targetTriangle++;
			}
			long fringeSignature = signature;
			fringeSignature =
				(fringeSignature ^ deltaX) * 1099511628211L;
			fringeSignature =
				(fringeSignature ^ deltaY) * 1099511628211L;
			fringeSignature =
				(fringeSignature ^ includedTriangles)
					* 1099511628211L;
			return new Renderer3DWorldChunkFrame.ChunkMesh(
				plane,
				centerSectionX,
				centerSectionY,
				originWorldX,
				originWorldZ,
				fringeVertexCoords,
				fringeTextureU,
				fringeTextureV,
				fringeLights,
				fringeBlendColors,
				fringeBlendStrengths,
				fringeIndices,
				fringeTextures,
				fringeFallbackColors,
				fringeKinds,
				fringeFamilies,
				null,
				null,
				fringeVariationMasks,
				new long[0],
				0,
				0,
				terrainCount,
				wallCount,
				roofCount,
				false,
				Renderer3DWorldChunkFrame.CHUNK_ROLE_WORLD,
				fringeSignature);
		}

		private Renderer3DWorldChunkFrame.ChunkMesh
			toRenderer3DWorldPresentationCell(
				int relativeSectionX,
				int relativeSectionY) {
			int radius = Math.max(
				Math.abs(relativeSectionX),
				Math.abs(relativeSectionY));
			if (radius < 1 || radius > 2) return null;
			return cropPresentationCell(relativeSectionX, relativeSectionY, false);
		}

		private Renderer3DWorldChunkFrame.ChunkMesh toRenderer3DFixedSurfaceCell() {
			return cropPresentationCell(0, 0, true);
		}

		private Renderer3DWorldChunkFrame.ChunkMesh cropPresentationCell(
			int relativeSectionX, int relativeSectionY, boolean fixed) {
			if (indices.length != triangleTextures.length * 3) return null;
			/*
			 * The legacy active 3x3 mesh has 144 tile vertices but 143 face
			 * rows. Its positive edges therefore end at face 142, while an
			 * ordinary outer-sector crop starts at tile 144. Include the
			 * preceding source row for positive outer cells to stitch that
			 * otherwise empty one-tile strip. Negative joins already meet at
			 * tile zero and need no overlap.
			 */
			final int lowEdgeX =
				(relativeSectionX > 0
					? SECTION_SIZE - 1
					: SECTION_SIZE) * 128;
			final int lowEdgeZ =
				(relativeSectionY > 0
					? SECTION_SIZE - 1
					: SECTION_SIZE) * 128;
			final int highEdge = SECTION_SIZE * 2 * 128;
			boolean[] included =
				new boolean[triangleTextures.length];
			int includedTriangles = 0;
			for (int triangle = 0;
					triangle < triangleTextures.length;
					triangle++) {
				long sumX = 0L;
				long sumZ = 0L;
				for (int corner = 0; corner < 3; corner++) {
					int vertex = indices[triangle * 3 + corner];
					int coord = vertex * 3;
					if (coord < 0
						|| coord + 2 >= vertexCoords.length) {
						return null;
					}
					sumX += vertexCoords[coord];
					sumZ += vertexCoords[coord + 2];
				}
				if (sumX >= (long)lowEdgeX * 3L
					&& sumX < (long)highEdge * 3L
					&& sumZ >= (long)lowEdgeZ * 3L
					&& sumZ < (long)highEdge * 3L) {
					included[triangle] = true;
					includedTriangles++;
				}
			}
			if (includedTriangles == 0) {
				return null;
			}

			int shiftX =
				relativeSectionX * SECTION_SIZE * 128;
			int shiftZ =
				relativeSectionY * SECTION_SIZE * 128;
			int vertexCount = includedTriangles * 3;
			int[] sectorVertexCoords =
				new int[vertexCount * 3];
			float[] sectorTextureU = new float[vertexCount];
			float[] sectorTextureV = new float[vertexCount];
			int[] sectorLights = new int[vertexCount];
			int[] sectorBlendColors = new int[vertexCount];
			int[] sectorBlendStrengths = new int[vertexCount];
			int[] sectorIndices =
				new int[includedTriangles * 3];
			int[] sectorTextures =
				new int[includedTriangles];
			int[] sectorFallbackColors =
				new int[includedTriangles];
			Renderer3DModelKind[] sectorKinds =
				new Renderer3DModelKind[includedTriangles];
			Renderer3DMaterialFamily[] sectorFamilies =
				new Renderer3DMaterialFamily[includedTriangles];
			int[] sectorVariationMasks =
				new int[includedTriangles];
			int targetTriangle = 0;
			int terrainCount = 0;
			int wallCount = 0;
			int roofCount = 0;
			for (int triangle = 0;
					triangle < included.length;
					triangle++) {
				if (!included[triangle]) {
					continue;
				}
				for (int corner = 0; corner < 3; corner++) {
					int sourceVertex =
						indices[triangle * 3 + corner];
					int targetVertex =
						targetTriangle * 3 + corner;
					int sourceCoord = sourceVertex * 3;
					int targetCoord = targetVertex * 3;
					sectorVertexCoords[targetCoord] =
						Math.addExact(
							vertexCoords[sourceCoord],
							shiftX);
					sectorVertexCoords[targetCoord + 1] =
						vertexCoords[sourceCoord + 1];
					sectorVertexCoords[targetCoord + 2] =
						Math.addExact(
							vertexCoords[sourceCoord + 2],
							shiftZ);
					sectorTextureU[targetVertex] =
						vertexTextureU[sourceVertex];
					sectorTextureV[targetVertex] =
						vertexTextureV[sourceVertex];
					sectorLights[targetVertex] =
						vertexLights[sourceVertex];
					sectorBlendColors[targetVertex] =
						vertexTerrainBlendColors[sourceVertex];
					sectorBlendStrengths[targetVertex] =
						vertexTerrainBlendStrengths[sourceVertex];
					sectorIndices[targetVertex] = targetVertex;
				}
				sectorTextures[targetTriangle] =
					triangleTextures[triangle];
				sectorFallbackColors[targetTriangle] =
					triangleFallbackColors[triangle];
				Renderer3DModelKind kind =
					triangleModelKinds[triangle];
				sectorKinds[targetTriangle] = kind;
				sectorFamilies[targetTriangle] =
					triangleMaterialFamilies[triangle];
				sectorVariationMasks[targetTriangle] =
					triangleTerrainVariationMasks[triangle];
				if (kind == Renderer3DModelKind.TERRAIN) {
					terrainCount++;
				} else if (kind == Renderer3DModelKind.WALL) {
					wallCount++;
				} else if (kind == Renderer3DModelKind.ROOF) {
					roofCount++;
				}
				targetTriangle++;
			}
			long sectorSignature = signature;
			if (fixed) sectorSignature = (sectorSignature ^ 0x719cbef09d4f83c5L) * 1099511628211L;
			sectorSignature =
				(sectorSignature ^ relativeSectionX)
					* 1099511628211L;
			sectorSignature =
				(sectorSignature ^ relativeSectionY)
					* 1099511628211L;
			sectorSignature =
				(sectorSignature ^ includedTriangles)
					* 1099511628211L;
			Renderer3DWorldChunkFrame.ChunkMesh mesh = new Renderer3DWorldChunkFrame.ChunkMesh(
				plane,
				centerSectionX,
				centerSectionY,
				originWorldX,
				originWorldZ,
				sectorVertexCoords,
				sectorTextureU,
				sectorTextureV,
				sectorLights,
				sectorBlendColors,
				sectorBlendStrengths,
				sectorIndices,
				sectorTextures,
				sectorFallbackColors,
				sectorKinds,
				sectorFamilies,
				null,
				null,
				sectorVariationMasks,
				new long[0],
				0,
				0,
				terrainCount,
				wallCount,
				roofCount,
				false,
				Renderer3DWorldChunkFrame.CHUNK_ROLE_WORLD,
				sectorSignature);
			if (fixed) mesh.setSurfaceOcclusion(buildSurfaceOcclusion());
			return mesh;
		}

		private byte[] buildSurfaceOcclusion() {
			// Store the fixed cell. Sample a four-tile margin before taking the interior.
			int margin = 4, axis = SECTION_SIZE + 2 * margin, paddingOrigin = SECTION_SIZE - margin;
			int[] heights = new int[axis * axis];
			Arrays.fill(heights, TerrainOcclusion.UNKNOWN);
			for (int triangle = 0; triangle < triangleModelKinds.length; triangle++) {
				if (triangleModelKinds[triangle] != Renderer3DModelKind.TERRAIN) continue;
				for (int corner = 0; corner < 3; corner++) {
					int coord = indices[triangle * 3 + corner] * 3;
					int x = vertexCoords[coord], z = vertexCoords[coord + 2];
					if (x % 128 != 0 || z % 128 != 0) continue;
					x = x / 128 - paddingOrigin;
					z = z / 128 - paddingOrigin;
					if (x < 0 || x >= axis || z < 0 || z >= axis) continue;
					int at = z * axis + x, y = vertexCoords[coord + 1];
					heights[at] = heights[at] == TerrainOcclusion.UNKNOWN ? y : Math.min(heights[at], y);
				}
			}
			byte[] padded = TerrainOcclusion.build(heights, axis, axis);
			byte[] cell = new byte[SECTION_SIZE * SECTION_SIZE * 4];
			for (int row = 0; row < SECTION_SIZE; row++) {
				System.arraycopy(padded, ((row + margin) * axis + margin) * 4, cell, row * SECTION_SIZE * 4, SECTION_SIZE * 4);
			}
			return cell;
		}
	}

	private static final class WorldGpuChunkMeshBuilder {
		private BuildingSkin landscape;
		private int landscapeThrough;
		private static final long FNV_OFFSET_BASIS = -3750763034362895579L;
		private static final long FNV_PRIME = 1099511628211L;

		private final int plane;
		private final int centerSectionX;
		private final int centerSectionY;
		private final int originWorldX;
		private final int originWorldZ;
		private final boolean includePresentationEffects;
		private final List<Integer> vertexCoords = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues vertexCoordsPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Float> vertexTextureU = new ArrayList<Float>();
        private final BrowserRegionBuild.FloatValues vertexTextureUPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.FloatValues() : null;
		private final List<Float> vertexTextureV = new ArrayList<Float>();
        private final BrowserRegionBuild.FloatValues vertexTextureVPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.FloatValues() : null;
		private final List<Integer> vertexLights = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues vertexLightsPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Integer> vertexTerrainBlendColors = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues vertexTerrainBlendColorsPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Integer> vertexTerrainBlendStrengths = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues vertexTerrainBlendStrengthsPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Integer> indices = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues indicesPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Integer> triangleTextures = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues triangleTexturesPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Integer> triangleFallbackColors = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues triangleFallbackColorsPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Renderer3DModelKind> triangleModelKinds = new ArrayList<Renderer3DModelKind>();
		private final List<Renderer3DMaterialFamily> triangleMaterialFamilies =
			new ArrayList<Renderer3DMaterialFamily>();
		private final List<Integer> triangleTerrainVariationMasks = new ArrayList<Integer>();
        private final BrowserRegionBuild.IntValues triangleTerrainVariationMasksPrimitive = BrowserRegionBuild.isEnabled() ? new BrowserRegionBuild.IntValues() : null;
		private final List<Renderer3DWorldChunkFrame.ShadowCaster> shadowCasters =
			new ArrayList<Renderer3DWorldChunkFrame.ShadowCaster>();
		private final List<Renderer3DWorldChunkFrame.GlowEmitter> glowEmitters =
			new ArrayList<Renderer3DWorldChunkFrame.GlowEmitter>();
		private long[] roofCoverageBits = new long[0];
		private int roofCoverageAxis;
		private int roofCoveredTileCount;
		private int terrainTriangles;
		private int wallTriangles;
		private int roofTriangles;

		private WorldGpuChunkMeshBuilder(
			int plane,
			int centerSectionX,
			int centerSectionY,
			int originWorldX,
			int originWorldZ,
			boolean includePresentationEffects) {
			this.plane = plane;
			this.centerSectionX = centerSectionX;
			this.centerSectionY = centerSectionY;
			this.originWorldX = originWorldX;
			this.originWorldZ = originWorldZ;
			this.includePresentationEffects = includePresentationEffects;
		}

		private void setRoofCoverage(long[] bits, int axis, int coveredTileCount) {
			this.roofCoverageBits = bits == null ? new long[0] : bits.clone();
			this.roofCoverageAxis = axis <= 0 ? 0 : axis;
			this.roofCoveredTileCount = Math.max(0, coveredTileCount);
		}

		private void addFace(
			Renderer3DModelKind kind,
			int texture,
			int fallbackColor,
			int[] faceVertexCoords,
			int[] faceVertexLights) {
			addFace(
				kind,
				Renderer3DMaterialClassifier.fallbackFor(kind),
				texture,
				fallbackColor,
				faceVertexCoords,
				faceVertexLights,
				null,
				null,
				0);
		}

		private void addFace(
			Renderer3DModelKind kind,
			Renderer3DMaterialFamily family,
			int texture,
			int fallbackColor,
			int[] faceVertexCoords,
			int[] faceVertexLights) {
			addFace(
				kind,
				family,
				texture,
				fallbackColor,
				faceVertexCoords,
				faceVertexLights,
				null,
				null,
				0);
		}

		private void addFace(
			Renderer3DModelKind kind,
			Renderer3DMaterialFamily family,
			int texture,
			int fallbackColor,
			int[] faceVertexCoords,
			int[] faceVertexLights,
			int[] faceVertexTerrainBlendColors,
			int[] faceVertexTerrainBlendStrengths,
			int terrainVariationMask) {
            addFace(kind, family, texture, fallbackColor, faceVertexCoords, faceVertexLights,
                faceVertexTerrainBlendColors, faceVertexTerrainBlendStrengths, terrainVariationMask, 0.0f, 1.0f);
        }

        private void addFace(Renderer3DModelKind kind, Renderer3DMaterialFamily family,
            int texture, int fallbackColor, int[] faceVertexCoords, int[] faceVertexLights,
            int[] faceVertexTerrainBlendColors, int[] faceVertexTerrainBlendStrengths,
            int terrainVariationMask, float textureUStart, float textureUScale) {
			int vertexCount = faceVertexCoords == null ? 0 : faceVertexCoords.length / 3;
			if (vertexCount < 3) {
				return;
			}

			if (landscape != null) {
				BuildingSkin.Face terrain = new BuildingSkin.Face(0, landscapeThrough, family,
					texture, fallbackColor, faceVertexCoords, textureUStart, textureUScale);
				terrain.shading(faceVertexLights, faceVertexTerrainBlendColors,
					faceVertexTerrainBlendStrengths, terrainVariationMask);
				landscape.faces.add(terrain);
				return;
			}
			addWallShadowCaster(kind, faceVertexCoords);
			float[] textureU = new float[vertexCount];
			float[] textureV = new float[vertexCount];
			// Directional floor borders use map axes even on split triangles.
			int terrainTexture = texture == Scene.TRANSPARENT ? fallbackColor : texture;
			if (terrainVariationMask >= TextureFeather.FLAG
				|| ((kind == Renderer3DModelKind.TERRAIN || family == Renderer3DMaterialFamily.TERRAIN)
					&& EntityHandler.hasFixedTerrainAxes(terrainTexture))) {
				int baseX = Integer.MAX_VALUE, baseZ = Integer.MAX_VALUE;
				for (int i = 0; i < vertexCount; i++) {
					baseX = Math.min(baseX, faceVertexCoords[i * 3]);
					baseZ = Math.min(baseZ, faceVertexCoords[i * 3 + 2]);
				}
				for (int i = 0; i < vertexCount; i++) {
					textureU[i] = (faceVertexCoords[i * 3] - baseX) / 128.0f;
					textureV[i] = (faceVertexCoords[i * 3 + 2] - baseZ) / 128.0f;
				}
			} else {
				populateTextureCoordinates(texture, faceVertexCoords, textureU, textureV);
			}
            WallTextureMapping.apply(textureU, textureUStart, textureUScale);
			if ((kind == Renderer3DModelKind.TERRAIN || family == Renderer3DMaterialFamily.TERRAIN)
				&& EntityHandler.isTriplanarTerrainTexture(terrainTexture)) {
				terrainVariationMask |= Renderer3DWorldChunkFrame.TRIPLANAR_TERRAIN_FLAG;
			}
			for (int vertex = 1; vertex < vertexCount - 1; vertex++) {
				addTriangle(
					kind,
					family,
					texture,
					fallbackColor,
					faceVertexCoords,
					faceVertexLights,
					faceVertexTerrainBlendColors,
					faceVertexTerrainBlendStrengths,
					textureU,
					textureV,
					terrainVariationMask,
					0,
					vertex,
					vertex + 1);
			}
		}

		private void addTriangle(
			Renderer3DModelKind kind,
			Renderer3DMaterialFamily family,
			int texture,
			int fallbackColor,
			int[] faceVertexCoords,
			int[] faceVertexLights,
			int[] faceVertexTerrainBlendColors,
			int[] faceVertexTerrainBlendStrengths,
			float[] textureU,
			float[] textureV,
			int terrainVariationMask,
			int a,
			int b,
			int c) {
			int baseVertex = (vertexCoordsPrimitive == null ? vertexCoords.size() : vertexCoordsPrimitive.size()) / 3;
			addVertex(faceVertexCoords, faceVertexLights, faceVertexTerrainBlendColors, faceVertexTerrainBlendStrengths, textureU, textureV, a);
			addVertex(faceVertexCoords, faceVertexLights, faceVertexTerrainBlendColors, faceVertexTerrainBlendStrengths, textureU, textureV, b);
			addVertex(faceVertexCoords, faceVertexLights, faceVertexTerrainBlendColors, faceVertexTerrainBlendStrengths, textureU, textureV, c);
			if (indicesPrimitive != null) indicesPrimitive.add(baseVertex); else indices.add(Integer.valueOf(baseVertex));
			if (indicesPrimitive != null) indicesPrimitive.add(baseVertex + 1); else indices.add(Integer.valueOf(baseVertex + 1));
			if (indicesPrimitive != null) indicesPrimitive.add(baseVertex + 2); else indices.add(Integer.valueOf(baseVertex + 2));
			if (triangleTexturesPrimitive != null) triangleTexturesPrimitive.add(texture); else triangleTextures.add(Integer.valueOf(texture));
			if (triangleFallbackColorsPrimitive != null) triangleFallbackColorsPrimitive.add(resolveFallbackColor(texture, fallbackColor)); else triangleFallbackColors.add(Integer.valueOf(resolveFallbackColor(texture, fallbackColor)));
			triangleModelKinds.add(kind);
			triangleMaterialFamilies.add(family == null
				? Renderer3DMaterialClassifier.fallbackFor(kind)
				: family);
			if (triangleTerrainVariationMasksPrimitive != null) triangleTerrainVariationMasksPrimitive.add(terrainVariationMask); else triangleTerrainVariationMasks.add(Integer.valueOf(terrainVariationMask));
			if (kind == Renderer3DModelKind.TERRAIN) {
				terrainTriangles++;
			} else if (kind == Renderer3DModelKind.WALL) {
				wallTriangles++;
			} else if (kind == Renderer3DModelKind.ROOF) {
				roofTriangles++;
			}
		}

		private int resolveFallbackColor(int texture, int fallbackColor) {
			if (texture == Scene.TRANSPARENT && fallbackColor != Scene.TRANSPARENT) {
				return resourceToRgb(fallbackColor);
			}
			return fallbackColor;
		}

		private void addWallShadowCaster(Renderer3DModelKind kind, int[] faceVertexCoords) {
			if (!includePresentationEffects
				|| kind != Renderer3DModelKind.WALL
				|| faceVertexCoords == null
				|| faceVertexCoords.length < 9) {
				return;
			}
			int vertexCount = faceVertexCoords.length / 3;
			int minY = Integer.MAX_VALUE;
			int maxY = Integer.MIN_VALUE;
			int bestA = 0;
			int bestB = 0;
			long bestDistance = 0L;
			for (int vertex = 0; vertex < vertexCount; vertex++) {
				int coord = vertex * 3;
				int y = faceVertexCoords[coord + 1];
				minY = Math.min(minY, y);
				maxY = Math.max(maxY, y);
				for (int other = vertex + 1; other < vertexCount; other++) {
					int otherCoord = other * 3;
					long dx = faceVertexCoords[otherCoord] - faceVertexCoords[coord];
					long dz = faceVertexCoords[otherCoord + 2] - faceVertexCoords[coord + 2];
					long distance = dx * dx + dz * dz;
					if (distance > bestDistance) {
						bestDistance = distance;
						bestA = vertex;
						bestB = other;
					}
				}
			}
			if (bestDistance <= 0L || minY == Integer.MAX_VALUE || maxY == Integer.MIN_VALUE) {
				return;
			}
			int firstCoord = bestA * 3;
			int secondCoord = bestB * 3;
			int width = Math.max(1, (int) Math.sqrt(bestDistance));
			if (width > RENDERER_3D_WALL_SHADOW_MAX_FOOTPRINT) {
				return;
			}
			shadowCasters.add(new Renderer3DWorldChunkFrame.ShadowCaster(
				kind,
				faceVertexCoords[firstCoord],
				minY,
				faceVertexCoords[firstCoord + 2],
				faceVertexCoords[secondCoord],
				faceVertexCoords[secondCoord + 2],
				maxY - minY,
				width,
				192,
				true));
		}

		private void addGlowEmitter(
			Renderer3DModelKind kind,
			int centerX,
			int centerY,
			int centerZ,
			int radius,
			int color,
			int intensity) {
			if (!includePresentationEffects) {
				return;
			}
			glowEmitters.add(new Renderer3DWorldChunkFrame.GlowEmitter(
				kind,
				centerX,
				centerY,
				centerZ,
				radius,
				color,
				intensity));
		}

		private int resourceToRgb(int resource) {
			if (resource == Scene.TRANSPARENT) {
				return 0;
			}
			if (resource >= 0) {
				return resource;
			}

			int encoded = -(resource + 1);
			int red = (encoded & 0x7C00) >> 10;
			int green = (encoded & 0x3E0) >> 5;
			int blue = encoded & 0x1F;
			return (red << 19) + (green << 11) + (blue << 3);
		}

		private void addVertex(
			int[] faceVertexCoords,
			int[] faceVertexLights,
			int[] faceVertexTerrainBlendColors,
			int[] faceVertexTerrainBlendStrengths,
			float[] textureU,
			float[] textureV,
			int vertex) {
			int coord = vertex * 3;
			int x = faceVertexCoords[coord];
			int y = faceVertexCoords[coord + 1];
			int z = faceVertexCoords[coord + 2];
			if (vertexCoordsPrimitive != null) vertexCoordsPrimitive.add(x); else vertexCoords.add(Integer.valueOf(x));
			if (vertexCoordsPrimitive != null) vertexCoordsPrimitive.add(y); else vertexCoords.add(Integer.valueOf(y));
			if (vertexCoordsPrimitive != null) vertexCoordsPrimitive.add(z); else vertexCoords.add(Integer.valueOf(z));
			if (vertexTextureUPrimitive != null) vertexTextureUPrimitive.add(textureU[vertex]); else vertexTextureU.add(Float.valueOf(textureU[vertex]));
			if (vertexTextureVPrimitive != null) vertexTextureVPrimitive.add(textureV[vertex]); else vertexTextureV.add(Float.valueOf(textureV[vertex]));
			if (vertexLightsPrimitive != null) vertexLightsPrimitive.add(vertexLight(faceVertexLights, vertex)); else vertexLights.add(Integer.valueOf(vertexLight(faceVertexLights, vertex)));
			if (vertexTerrainBlendColorsPrimitive != null) vertexTerrainBlendColorsPrimitive.add(vertexTerrainBlendColor(faceVertexTerrainBlendColors, vertex)); else vertexTerrainBlendColors.add(Integer.valueOf(vertexTerrainBlendColor(faceVertexTerrainBlendColors, vertex)));
			if (vertexTerrainBlendStrengthsPrimitive != null) vertexTerrainBlendStrengthsPrimitive.add(vertexTerrainBlendStrength(faceVertexTerrainBlendStrengths, vertex)); else vertexTerrainBlendStrengths.add(Integer.valueOf(vertexTerrainBlendStrength(faceVertexTerrainBlendStrengths, vertex)));
		}

		private int vertexLight(int[] faceVertexLights, int vertex) {
			return faceVertexLights == null || vertex < 0 || vertex >= faceVertexLights.length
				? 0
				: faceVertexLights[vertex];
		}

		private int vertexTerrainBlendColor(int[] faceVertexTerrainBlendColors, int vertex) {
			return faceVertexTerrainBlendColors == null || vertex < 0 || vertex >= faceVertexTerrainBlendColors.length
				? 0
				: faceVertexTerrainBlendColors[vertex];
		}

		private int vertexTerrainBlendStrength(int[] faceVertexTerrainBlendStrengths, int vertex) {
			return faceVertexTerrainBlendStrengths == null || vertex < 0 || vertex >= faceVertexTerrainBlendStrengths.length
				? 0
				: faceVertexTerrainBlendStrengths[vertex];
		}

		private void populateTextureCoordinates(
			int texture,
			int[] faceVertexCoords,
			float[] textureU,
			float[] textureV) {
			if (texture < 0 || faceVertexCoords.length < 9) {
				return;
			}

			int last = faceVertexCoords.length / 3 - 1;
			double ux = faceVertexCoords[3] - faceVertexCoords[0];
			double uy = faceVertexCoords[4] - faceVertexCoords[1];
			double uz = faceVertexCoords[5] - faceVertexCoords[2];
			double vx = faceVertexCoords[last * 3] - faceVertexCoords[0];
			double vy = faceVertexCoords[last * 3 + 1] - faceVertexCoords[1];
			double vz = faceVertexCoords[last * 3 + 2] - faceVertexCoords[2];
			double uu = dot(ux, uy, uz, ux, uy, uz);
			double uv = dot(ux, uy, uz, vx, vy, vz);
			double vv = dot(vx, vy, vz, vx, vy, vz);
			double determinant = uu * vv - uv * uv;
			if (Math.abs(determinant) < 0.000001) {
				return;
			}

			for (int vertex = 0; vertex < textureU.length; vertex++) {
				int coord = vertex * 3;
				double px = faceVertexCoords[coord] - faceVertexCoords[0];
				double py = faceVertexCoords[coord + 1] - faceVertexCoords[1];
				double pz = faceVertexCoords[coord + 2] - faceVertexCoords[2];
				double pu = dot(px, py, pz, ux, uy, uz);
				double pv = dot(px, py, pz, vx, vy, vz);
				textureU[vertex] = (float) ((pu * vv - pv * uv) / determinant);
				textureV[vertex] = (float) ((pv * uu - pu * uv) / determinant);
			}
		}

		private static double dot(
			double leftX,
			double leftY,
			double leftZ,
			double rightX,
			double rightY,
			double rightZ) {
			return leftX * rightX + leftY * rightY + leftZ * rightZ;
		}

		private WorldGpuChunkMesh build() {
			int[] vertexArray = vertexCoordsPrimitive == null ? toIntArray(vertexCoords) : vertexCoordsPrimitive.array();
			float[] textureUArray = vertexTextureUPrimitive == null ? toFloatArray(vertexTextureU) : vertexTextureUPrimitive.array();
			float[] textureVArray = vertexTextureVPrimitive == null ? toFloatArray(vertexTextureV) : vertexTextureVPrimitive.array();
			int[] lightArray = vertexLightsPrimitive == null ? toIntArray(vertexLights) : vertexLightsPrimitive.array();
			int[] terrainBlendColorArray = vertexTerrainBlendColorsPrimitive == null ? toIntArray(vertexTerrainBlendColors) : vertexTerrainBlendColorsPrimitive.array();
			int[] terrainBlendStrengthArray = vertexTerrainBlendStrengthsPrimitive == null ? toIntArray(vertexTerrainBlendStrengths) : vertexTerrainBlendStrengthsPrimitive.array();
			int[] indexArray = indicesPrimitive == null ? toIntArray(indices) : indicesPrimitive.array();
			int[] textureArray = triangleTexturesPrimitive == null ? toIntArray(triangleTextures) : triangleTexturesPrimitive.array();
			int[] fallbackArray = triangleFallbackColorsPrimitive == null ? toIntArray(triangleFallbackColors) : triangleFallbackColorsPrimitive.array();
			int[] terrainVariationMaskArray = triangleTerrainVariationMasksPrimitive == null ? toIntArray(triangleTerrainVariationMasks) : triangleTerrainVariationMasksPrimitive.array();
			Renderer3DModelKind[] kindArray =
				triangleModelKinds.toArray(new Renderer3DModelKind[triangleModelKinds.size()]);
			Renderer3DMaterialFamily[] familyArray = triangleMaterialFamilies.toArray(
				new Renderer3DMaterialFamily[triangleMaterialFamilies.size()]);
			Renderer3DWorldChunkFrame.ShadowCaster[] shadowCasterArray =
				shadowCasters.toArray(new Renderer3DWorldChunkFrame.ShadowCaster[shadowCasters.size()]);
			Renderer3DWorldChunkFrame.GlowEmitter[] glowEmitterArray =
				glowEmitters.toArray(new Renderer3DWorldChunkFrame.GlowEmitter[glowEmitters.size()]);
			long signature = signature(
				vertexArray,
				textureUArray,
				textureVArray,
				lightArray,
				terrainBlendColorArray,
				terrainBlendStrengthArray,
				indexArray,
				textureArray,
				fallbackArray,
				terrainVariationMaskArray,
				kindArray,
				familyArray,
				shadowCasterArray,
				glowEmitterArray,
				roofCoverageBits,
				roofCoverageAxis,
				roofCoveredTileCount);
			return new WorldGpuChunkMesh(
				plane,
				centerSectionX,
				centerSectionY,
				originWorldX,
				originWorldZ,
				vertexArray,
				textureUArray,
				textureVArray,
				lightArray,
				terrainBlendColorArray,
				terrainBlendStrengthArray,
				indexArray,
				textureArray,
				fallbackArray,
				kindArray,
				familyArray,
				terrainVariationMaskArray,
				shadowCasterArray,
				glowEmitterArray,
				roofCoverageBits.clone(),
				roofCoverageAxis,
				roofCoveredTileCount,
				terrainTriangles,
				wallTriangles,
				roofTriangles,
				signature);
		}

		private static int[] toIntArray(List<Integer> values) {
			int[] array = new int[values.size()];
			for (int i = 0; i < values.size(); i++) {
				array[i] = values.get(i).intValue();
			}
			return array;
		}

		private static float[] toFloatArray(List<Float> values) {
			float[] array = new float[values.size()];
			for (int i = 0; i < values.size(); i++) {
				array[i] = values.get(i).floatValue();
			}
			return array;
		}

		private long signature(
			int[] vertexArray,
			float[] textureUArray,
			float[] textureVArray,
			int[] lightArray,
			int[] terrainBlendColorArray,
			int[] terrainBlendStrengthArray,
			int[] indexArray,
			int[] textureArray,
			int[] fallbackArray,
			int[] terrainVariationMaskArray,
			Renderer3DModelKind[] kindArray,
			Renderer3DMaterialFamily[] familyArray,
			Renderer3DWorldChunkFrame.ShadowCaster[] shadowCasterArray,
			Renderer3DWorldChunkFrame.GlowEmitter[] glowEmitterArray,
			long[] roofCoverageBits,
			int roofCoverageAxis,
			int roofCoveredTileCount) {
			if (BrowserRegionBuild.isEnabled()) return signaturePrimitive(vertexArray, textureUArray, textureVArray, lightArray, terrainBlendColorArray, terrainBlendStrengthArray, indexArray, textureArray, fallbackArray, terrainVariationMaskArray, kindArray, familyArray, shadowCasterArray, glowEmitterArray, roofCoverageBits, roofCoverageAxis, roofCoveredTileCount);
			long hash = FNV_OFFSET_BASIS;
			hash = mix(hash, plane);
			hash = mix(hash, centerSectionX);
			hash = mix(hash, centerSectionY);
			hash = mix(hash, originWorldX);
			hash = mix(hash, originWorldZ);
			for (int value : vertexArray) {
				hash = mix(hash, value);
			}
			for (float value : textureUArray) {
				hash = mix(hash, Float.floatToIntBits(value));
			}
			for (float value : textureVArray) {
				hash = mix(hash, Float.floatToIntBits(value));
			}
			for (int value : lightArray) {
				hash = mix(hash, value);
			}
			for (int value : terrainBlendColorArray) {
				hash = mix(hash, value);
			}
			for (int value : terrainBlendStrengthArray) {
				hash = mix(hash, value);
			}
			for (int value : indexArray) {
				hash = mix(hash, value);
			}
			for (int value : textureArray) {
				hash = mix(hash, value);
			}
			for (int value : fallbackArray) {
				hash = mix(hash, value);
			}
			for (int value : terrainVariationMaskArray) {
				hash = mix(hash, value);
			}
			for (Renderer3DModelKind kind : kindArray) {
				hash = mix(hash, kind.ordinal());
			}
			for (Renderer3DMaterialFamily family : familyArray) {
				hash = mix(hash, family.getShaderId());
			}
			for (Renderer3DWorldChunkFrame.ShadowCaster caster : shadowCasterArray) {
				hash = mix(hash, caster.getModelKind().ordinal());
				hash = mix(hash, caster.getBaseX0());
				hash = mix(hash, caster.getBaseY());
				hash = mix(hash, caster.getBaseZ0());
				hash = mix(hash, caster.getBaseX1());
				hash = mix(hash, caster.getBaseZ1());
				hash = mix(hash, caster.getHeight());
				hash = mix(hash, caster.getWidth());
				hash = mix(hash, caster.getOpacity());
				hash = mix(hash, caster.isOutdoorOnly() ? 1 : 0);
			}
			for (Renderer3DWorldChunkFrame.GlowEmitter emitter : glowEmitterArray) {
				hash = mix(hash, emitter.getModelKind().ordinal());
				hash = mix(hash, emitter.getCenterX());
				hash = mix(hash, emitter.getCenterY());
				hash = mix(hash, emitter.getCenterZ());
				hash = mix(hash, emitter.getRadius());
				hash = mix(hash, emitter.getColor());
				hash = mix(hash, emitter.getIntensity());
			}
			hash = mix(hash, roofCoverageAxis);
			hash = mix(hash, roofCoveredTileCount);
			for (long value : roofCoverageBits) {
				hash = mix(hash, (int) value);
				hash = mix(hash, (int) (value >>> 32));
			}
			return hash;
		}

		private long signaturePrimitive(
			int[] vertexArray,
			float[] textureUArray,
			float[] textureVArray,
			int[] lightArray,
			int[] terrainBlendColorArray,
			int[] terrainBlendStrengthArray,
			int[] indexArray,
			int[] textureArray,
			int[] fallbackArray,
			int[] terrainVariationMaskArray,
			Renderer3DModelKind[] kindArray,
			Renderer3DMaterialFamily[] familyArray,
			Renderer3DWorldChunkFrame.ShadowCaster[] shadowCasterArray,
			Renderer3DWorldChunkFrame.GlowEmitter[] glowEmitterArray,
			long[] roofCoverageBits,
			int roofCoverageAxis,
			int roofCoveredTileCount) {
			BrowserRegionBuild.Fnv64 hash = new BrowserRegionBuild.Fnv64(FNV_OFFSET_BASIS);
			hash.add(plane);
			hash.add(centerSectionX);
			hash.add(centerSectionY);
			hash.add(originWorldX);
			hash.add(originWorldZ);
			for (int value : vertexArray) {
				hash.add(value);
			}
			for (float value : textureUArray) {
				hash.add(Float.floatToIntBits(value));
			}
			for (float value : textureVArray) {
				hash.add(Float.floatToIntBits(value));
			}
			for (int value : lightArray) {
				hash.add(value);
			}
			for (int value : terrainBlendColorArray) {
				hash.add(value);
			}
			for (int value : terrainBlendStrengthArray) {
				hash.add(value);
			}
			for (int value : indexArray) {
				hash.add(value);
			}
			for (int value : textureArray) {
				hash.add(value);
			}
			for (int value : fallbackArray) {
				hash.add(value);
			}
			for (int value : terrainVariationMaskArray) {
				hash.add(value);
			}
			for (Renderer3DModelKind kind : kindArray) {
				hash.add(kind.ordinal());
			}
			for (Renderer3DMaterialFamily family : familyArray) {
				hash.add(family.getShaderId());
			}
			for (Renderer3DWorldChunkFrame.ShadowCaster caster : shadowCasterArray) {
				hash.add(caster.getModelKind().ordinal());
				hash.add(caster.getBaseX0());
				hash.add(caster.getBaseY());
				hash.add(caster.getBaseZ0());
				hash.add(caster.getBaseX1());
				hash.add(caster.getBaseZ1());
				hash.add(caster.getHeight());
				hash.add(caster.getWidth());
				hash.add(caster.getOpacity());
				hash.add(caster.isOutdoorOnly() ? 1 : 0);
			}
			for (Renderer3DWorldChunkFrame.GlowEmitter emitter : glowEmitterArray) {
				hash.add(emitter.getModelKind().ordinal());
				hash.add(emitter.getCenterX());
				hash.add(emitter.getCenterY());
				hash.add(emitter.getCenterZ());
				hash.add(emitter.getRadius());
				hash.add(emitter.getColor());
				hash.add(emitter.getIntensity());
			}
			hash.add(roofCoverageAxis);
			hash.add(roofCoveredTileCount);
			for (long value : roofCoverageBits) {
				hash.add((int) value);
				hash.add((int) (value >>> 32));
			}
			return hash.value();
		}

		private static long mix(long hash, int value) {
			hash ^= value & 0xffffffffL;
			return hash * FNV_PRIME;
		}
	}

	private static final class NativeMinimapRaster {
		private final int faceTileCount;
		private final int pixelSize;
		private final int[] pixels;
		private int faceDraws;
		private int wallDraws;

		private NativeMinimapRaster(int faceTileCount) {
			if (faceTileCount <= 0) {
				throw new IllegalArgumentException(
					"Minimap face count must be positive");
			}
			this.faceTileCount = faceTileCount;
			this.pixelSize = Math.multiplyExact(faceTileCount, 3);
			this.pixels = new int[Math.multiplyExact(pixelSize, pixelSize)];
		}

		private boolean containsFace(int tileX, int tileZ) {
			return tileX >= 0
				&& tileZ >= 0
				&& tileX < faceTileCount
				&& tileZ < faceTileCount;
		}

		private void drawLineHoriz(
			int x,
			int y,
			int width,
			int color) {
			if (y < 0 || y >= pixelSize || width <= 0) {
				return;
			}
			int startX = Math.max(0, x);
			int endX = Math.min(pixelSize, x + width);
			for (int drawX = startX; drawX < endX; drawX++) {
				pixels[drawX + y * pixelSize] = color;
			}
		}

		private void drawLineVert(
			int x,
			int y,
			int height,
			int color) {
			if (x < 0 || x >= pixelSize || height <= 0) {
				return;
			}
			int startY = Math.max(0, y);
			int endY = Math.min(pixelSize, y + height);
			for (int drawY = startY; drawY < endY; drawY++) {
				pixels[x + drawY * pixelSize] = color;
			}
		}

		private void setPixel(int x, int y, int color) {
			if (x >= 0 && y >= 0 && x < pixelSize && y < pixelSize) {
				pixels[x + y * pixelSize] = color;
			}
		}
	}

	private static final class TerrainModelInput {
		private final TerrainVertexInput[] vertices;
		private final TerrainTileFaceInput[] tileFaces;
		private final TerrainOverlayFaceInput[] overlayFaces;

		private TerrainModelInput(
			TerrainVertexInput[] vertices,
			TerrainTileFaceInput[] tileFaces,
			TerrainOverlayFaceInput[] overlayFaces) {
			this.vertices = vertices;
			this.tileFaces = tileFaces;
			this.overlayFaces = overlayFaces;
		}
	}

	// Corner suffixes are local x,z offsets. Preserve terrain's tie order.
	private enum FloorCut { NONE, OMIT_00, OMIT_11, OMIT_10, OMIT_01 }

	private static final class TerrainModelInputSource {
		private final Sector[] sectors;

		private TerrainModelInputSource(Sector[] sectors) {
			this.sectors = sectors;
		}

		private Tile tile(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? null : sector.getTile(tileInSector(tileX), tileInSector(tileZ));
		}

		private int terrainColour(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).groundTexture & 0xff;
		}

		private int tileDecorationID(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).groundOverlay & 0xff;
		}
		private boolean editorPaintedOverlay(int tileX,int tileZ){
			Sector sector=sectorForLocalTile(sectors,tileX,tileZ);
			return sector!=null&&sector.getTile(tileInSector(tileX),tileInSector(tileZ)).editorPaintedOverlay;
		}

		private int tileDecorationCacheVal(int tileX, int tileZ, int defaultVal,
			int[] colorToResource) {
			int id = tileDecorationID(tileX, tileZ);
			if (id == 0) {
				return defaultVal;
			}
			if (WorldBuilderTerrainOverlay.isBlockingBaseColor(id)) {
				return colorToResource[terrainColour(tileX, tileZ)];
			}
			return Objects.requireNonNull(EntityHandler.getTileDef(id - 1)).getColour();
		}

		private int tileElevation(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null
				? 0
				: sector.getTile(tileInSector(tileX), tileInSector(tileZ)).groundElevation * 3;
		}

		private FloorCut floorCut(int x, int z, int type) {
			if (type != tileType2(x - 1, z) && type != tileType2(x, z - 1)) return FloorCut.OMIT_00;
			if (type != tileType2(x + 1, z) && type != tileType2(x, z + 1)) return FloorCut.OMIT_11;
			if (type != tileType2(x + 1, z) && type != tileType2(x, z - 1)) return FloorCut.OMIT_10;
			if (type != tileType2(x - 1, z) && type != tileType2(x, z + 1)) return FloorCut.OMIT_01;
			return FloorCut.NONE;
		}

		private int tileType2(int tileX, int tileZ) {
			int id = tileDecorationID(tileX, tileZ);
			if (id == 0) {
				return -1;
			}
			return tileDecorationType(id) == 2 ? 1 : 0;
		}

		private boolean pickableInvisibleOverlay(int tileX, int tileZ) {
			return tileDecorationID(tileX, tileZ) == 26;
		}

		private int wallDiagonal(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).diagonalWalls;
		}

		private int verticalWall(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).verticalWall & 0xff;
		}

		private int horizontalWall(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).horizontalWall & 0xff;
		}

		private int wallRoof(int tileX, int tileZ) {
			Sector sector = sectorForLocalTile(sectors, tileX, tileZ);
			return sector == null ? 0 : sector.getTile(tileInSector(tileX), tileInSector(tileZ)).roofTexture;
		}

		private boolean hasRoofStrut(int tileX, int tileZ) {
			return wallRoof(tileX, tileZ) <= 0
				&& wallRoof(tileX - 1, tileZ) <= 0
				&& wallRoof(tileX - 1, tileZ - 1) <= 0
				&& wallRoof(tileX, tileZ - 1) <= 0;
		}

		private boolean hasRoofTile(int tileX, int tileZ) {
			return wallRoof(tileX, tileZ) > 0
				&& wallRoof(tileX - 1, tileZ) > 0
				&& wallRoof(tileX - 1, tileZ - 1) > 0
				&& wallRoof(tileX, tileZ - 1) > 0;
		}
	}

	private static final class WallModelInput {
		private final WallSegmentInput[] segments;
		private BuildingSkin.Page lower;
		private java.util.BitSet voidTiles;
		private int x, z;

		private WallModelInput(WallSegmentInput[] segments) {
			this.segments = segments;
		}
	}

	private static final class WallSegmentInput {
		private static final int VERTICAL = 0;
		private static final int HORIZONTAL = 1;
		private static final int DIAGONAL_A = 2;
		private static final int DIAGONAL_B = 3;

		private final int wallID;
		private final int kind;
		private final int x;
		private final int z;
		private final int frontTexture;
		private final int backTexture;
		private final int facePickIndex;
		private final int[] vertexCoords;
        private int textureBottom;
        private int textureTop = 1;
        private int textureHeight = 1;

        private void setTextureRange(int bottom, int top, int height) {
            WallTextureMapping.start(bottom, top, height);
            textureBottom = bottom;
            textureTop = top;
            textureHeight = height;
        }

		private WallSegmentInput(
			int wallID,
			int kind,
			int x,
			int z,
			int frontTexture,
			int backTexture,
			int facePickIndex,
			int... vertexCoords) {
			this.wallID = wallID;
			this.kind = kind;
			this.x = x;
			this.z = z;
			this.frontTexture = frontTexture;
			this.backTexture = backTexture;
			this.facePickIndex = facePickIndex;
			this.vertexCoords = vertexCoords.clone();
		}
	}

	private static final class RoofElevationWorkspace {
		private final int[][] elevations;

		private RoofElevationWorkspace(int[][] elevations) {
			this.elevations = elevations;
		}

		private static RoofElevationWorkspace fromSource(
			TerrainModelInputSource source,
			int[][] structuralBaseElevations) {
			int[][] elevations = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
			for (int x = 0; x < LOCAL_TILE_COUNT; x++) {
				for (int z = 0; z < LOCAL_TILE_COUNT; z++) {
					elevations[x][z] = structuralElevation(
						source, structuralBaseElevations, x, z);
				}
			}
			return new RoofElevationWorkspace(elevations);
		}

		private int get(int x, int z) {
			return elevations[x][z];
		}

		private void set(int x, int z, int value) {
			elevations[x][z] = value;
		}

		private void clearRoofMarkers() {
			for (int x = 0; x < LOCAL_TILE_COUNT; x++) {
				for (int z = 0; z < LOCAL_TILE_COUNT; z++) {
					if (elevations[x][z] >= ROOF_ELEVATION_MARKER) {
						elevations[x][z] -= ROOF_ELEVATION_MARKER;
					}
				}
			}
		}

		private int[][] copyElevations() {
			int[][] copy = new int[LOCAL_TILE_COUNT][LOCAL_TILE_COUNT];
			for (int x = 0; x < LOCAL_TILE_COUNT; x++) {
				System.arraycopy(elevations[x], 0, copy[x], 0, LOCAL_TILE_COUNT);
			}
			return copy;
		}
	}

	private static final class RoofModelInput {
		private final RoofFaceInput[] faces;
		private final int[][] finalElevations;
		private final long[] roofCoverageBits;
		private final int roofCoveredTileCount;

		private RoofModelInput(RoofFaceInput[] faces, int[][] finalElevations,
				long[] roofCoverageBits, int roofCoveredTileCount) {
			this.faces = faces;
			this.finalElevations = finalElevations;
			this.roofCoverageBits = roofCoverageBits == null ? new long[0] : roofCoverageBits.clone();
			this.roofCoveredTileCount = Math.max(0, roofCoveredTileCount);
		}

		private void copyElevationsInto(int[][] target) {
			for (int x = 0; x < LOCAL_TILE_COUNT; x++) {
				System.arraycopy(finalElevations[x], 0, target[x], 0, LOCAL_TILE_COUNT);
			}
		}
	}

	private static final class RoofCoverageTiles {
		private final long[] bits;
		private final int count;

		private RoofCoverageTiles(long[] bits, int count) {
			this.bits = bits == null ? new long[0] : bits;
			this.count = Math.max(0, count);
		}
	}

	private static final class RoofFaceInput {
		private final int texture;
		private final int[] vertexCoords;

		private RoofFaceInput(int texture, int[] vertexCoords) {
			this.texture = texture;
			this.vertexCoords = vertexCoords.clone();
		}
	}

	private static final class TerrainVertexInput {
		private final int x;
		private final int y;
		private final int z;
		private final int light;
		private final int terrainBlendColor;
		private final int terrainBlendStrength;
		private final TerrainVertexBlendInput[] wallSideBlends;

		private TerrainVertexInput(
			int x,
			int y,
			int z,
			int light,
			int terrainBlendColor,
			int terrainBlendStrength,
			TerrainVertexBlendInput[] wallSideBlends) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.light = light;
			this.terrainBlendColor = terrainBlendColor;
			this.terrainBlendStrength = terrainBlendStrength;
			this.wallSideBlends = wallSideBlends;
		}

		private int quadrantForTile(int tileX, int tileZ) {
			if (tileZ * 128 == z) return tileX * 128 == x ? 2 : 3;
			return tileX * 128 == x ? 1 : 0;
		}

		private boolean hasBlendColor(int quadrant) {
			return wallSideBlends == null ? terrainBlendColor >= 0 : wallSideBlends[quadrant] != TerrainVertexBlendInput.NONE;
		}

		private int blendColor(int quadrant) {
			return wallSideBlends == null ? Math.max(0, terrainBlendColor) : wallSideBlends[quadrant].color;
		}

		private int blendStrength(int quadrant) {
			return wallSideBlends == null ? terrainBlendStrength : wallSideBlends[quadrant].strength;
		}
	}

	/** Each corner is shared only by members of this palette. No land tint, and no
	 * dependence on whether the painter selected the deep or wadeable swatch. */
	private static int waterAmount(TerrainModelInputSource source, int x, int z) {
		int id = source.tileDecorationID(x, z);
		TileDef def = id == 0 ? null : EntityHandler.getTileDef(id - 1);
		return def != null && def.getMixTexture() == EntityHandler.SWAMP_TEXTURE ? def.getMixAmount() : -1;
	}

	private static int[] waterCorners(TerrainModelInputSource source, int x, int z, int center) {
		int[] colors = new int[4];
		for (int q = 0; q < 4; q++) {
			// Quadrants describe where the tile is relative to this vertex.
			int nx = x + (q == 0 || q == 3 ? 1 : -1);
			int nz = z + (q < 2 ? 1 : -1);
			int sum = center, count = 1;
			int sideX = waterAmount(source, nx, z), sideZ = waterAmount(source, x, nz);
			boolean openX = sideX >= 0 && isTerrainFeatherEdgeOpen(source, x, z, nx, z);
			boolean openZ = sideZ >= 0 && isTerrainFeatherEdgeOpen(source, x, z, x, nz);
			if (openX) { sum += sideX; count++; }
			if (openZ) { sum += sideZ; count++; }
			int diagonal = waterAmount(source, nx, nz);
			if (diagonal >= 0 && ((openX && isTerrainFeatherEdgeOpen(source, nx, z, nx, nz))
				|| (openZ && isTerrainFeatherEdgeOpen(source, x, nz, nx, nz)))) {
				sum += diagonal;
				count++;
			}
			colors[q] = ((sum + count / 2) / count << 16) | (center << 8);
		}
		return colors;
	}

	private static final class TextureFeather {
		private static final int FLAG = Renderer3DWorldChunkFrame.TERRAIN_FEATHER_FLAG;
		private static final TextureFeather NONE = new TextureFeather(0, 0, 0, 0);
		private final int edges;
		private final int corners;
		private final int fallbackColor;

		private final int packedMasks;

		private TextureFeather(int edges, int corners, int textureSlots, int fallbackColor) {
			this.packedMasks = corners | (textureSlots << 4);
			this.edges = edges;
			this.corners = corners;
			this.fallbackColor = fallbackColor;
		}
	}

	private static final class TerrainVertexBlendInput {
		private static final TerrainVertexBlendInput NONE = new TerrainVertexBlendInput(0, 0);

		private final int color;
		private final int strength;

		private TerrainVertexBlendInput(int color, int strength) {
			this.color = color;
			this.strength = strength;
		}
	}

	private static final class TerrainTileFaceInput {
		private final int x;
		private final int z;
		private final byte bridge00_11;
		private final int res01;
		private final int colorResource;
		private final int slope;
		private final boolean pickableInvisibleOverlay;
		private final boolean terrainVariationEligible;
		private final TextureFeather feather;
		private final int[] water;
		private final boolean lavaGlowEmitter;
		private final Renderer3DMaterialFamily materialFamily;
		private final boolean collisionFullBlock;
		private final boolean collisionObject;

		private TerrainTileFaceInput(
			int x,
			int z,
			byte bridge00_11,
			int res01,
			int colorResource,
			int slope,
			boolean pickableInvisibleOverlay,
			boolean terrainVariationEligible,
			TextureFeather feather, int[] water,
			boolean lavaGlowEmitter,
			Renderer3DMaterialFamily materialFamily,
			boolean collisionFullBlock,
			boolean collisionObject) {
			this.x = x;
			this.z = z;
			this.bridge00_11 = bridge00_11;
			this.res01 = res01;
			this.colorResource = colorResource;
			this.slope = slope;
			this.pickableInvisibleOverlay = pickableInvisibleOverlay;
			this.terrainVariationEligible = terrainVariationEligible;
			this.feather = feather;
			this.water = water;
			this.lavaGlowEmitter = lavaGlowEmitter;
			this.materialFamily = materialFamily == null
				? Renderer3DMaterialFamily.TERRAIN
				: materialFamily;
			this.collisionFullBlock = collisionFullBlock;
			this.collisionObject = collisionObject;
		}

		private int variationMask() {
			if (water != null) return Renderer3DWorldChunkFrame.TERRAIN_WATER_MIX;
			// 0/1 remain the ordinary material flags. Texture edges use bits 2–5.
			return feather != null
				? TextureFeather.FLAG | (feather.edges << 2)
					| (feather.corners == 0 ? 0 : Renderer3DWorldChunkFrame.TERRAIN_FEATHER_CORNERS_FLAG)
				: terrainVariationEligible ? 1 : 0;
		}

		private int blendColor(TerrainVertexInput vertex, int quadrant) {
			if (water != null) return water[quadrant];
			return feather != null && !vertex.hasBlendColor(quadrant) ? feather.fallbackColor : vertex.blendColor(quadrant);
		}

		private int blendStrength(TerrainVertexInput vertex, int quadrant) {
			return feather != null ? feather.packedMasks : vertex.blendStrength(quadrant);
		}
	}

	private static final class TerrainOverlayFaceInput {
		private final int x;
		private final int z;
		private final int texture;
		private final Renderer3DMaterialFamily materialFamily;
		private final int[] vertexCoords;

		private TerrainOverlayFaceInput(
			int x,
			int z,
			int texture,
			Renderer3DMaterialFamily materialFamily,
			int[] vertexCoords) {
			this.x = x;
			this.z = z;
			this.texture = texture;
			this.materialFamily = materialFamily == null
				? Renderer3DMaterialFamily.WATER
				: materialFamily;
			this.vertexCoords = vertexCoords.clone();
		}
	}

	private static final class CpuSectionWindow {
		private final Sector[] sectors;
		private final boolean bridgeDecorationsApplied;
		private final int nativeLayeredTerrainAppliedTiles;
		private final int nativeLayeredTerrainNonVoidTiles;

		private CpuSectionWindow(Sector[] sectors, boolean bridgeDecorationsApplied) {
			this(sectors, bridgeDecorationsApplied, -1, -1);
		}

		private CpuSectionWindow(
			Sector[] sectors,
			boolean bridgeDecorationsApplied,
			int nativeLayeredTerrainAppliedTiles,
			int nativeLayeredTerrainNonVoidTiles) {
			this.sectors = sectors;
			this.bridgeDecorationsApplied = bridgeDecorationsApplied;
			this.nativeLayeredTerrainAppliedTiles =
				nativeLayeredTerrainAppliedTiles;
			this.nativeLayeredTerrainNonVoidTiles =
				nativeLayeredTerrainNonVoidTiles;
		}

		private boolean hasNativeLayeredTerrain() {
			return nativeLayeredTerrainAppliedTiles >= 0
				&& nativeLayeredTerrainNonVoidTiles >= 0;
		}

		private void copyInto(Sector[] target) {
			for (int i = 0; i < sectors.length; i++) {
				target[i] = sectors[i].copy();
			}
		}
	}

	public int getWorldMapX() {
		return mapPointX;
	}

	public int getWorldMapZ() {
		return mapPointZ;
	}

}
