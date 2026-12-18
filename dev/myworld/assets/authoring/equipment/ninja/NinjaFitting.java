package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import orsc.enumerations.ORSCharacterDirection;
import orsc.graphics.two.MudClientGraphics;
import orsc.graphics.two.SpriteArchive.Entry;
import orsc.graphics.two.SpriteArchive.Frame;
import orsc.multiclient.ClientPort;

/** Offline front-pose fitting. Uses real appearance slots with temporary, process-local animation IDs. */
public final class NinjaFitting {
    static final String[] PARTS = {"hood", "tunic", "trousers", "wraps", "boots"};
    static final Frame.LAYER[] LAYERS = {Frame.LAYER.HEAD_WITH_SKIN, Frame.LAYER.BODY_WITH_SKIN,
        Frame.LAYER.LEGS_WITH_SKIN, Frame.LAYER.GLOVES, Frame.LAYER.BOOTS};
    static final int BG = 0x010203;
    static final int W = 64, H = 102;
    static final int MARGIN = 16;
    static final int STRIDE = W+2*MARGIN;
    final MudClientGraphics surface;
    final mudclient client;
    final ORSCharacter actor = new ORSCharacter();
    final ClientExternalAssetLoader loader;
    final List<AnimationDef> defs;
    final int[] gear = new int[5];

    @SuppressWarnings("unchecked")
    NinjaFitting(Path root) throws Exception {
        ClientPort port = (ClientPort) Proxy.newProxyInstance(ClientPort.class.getClassLoader(),
            new Class<?>[]{ClientPort.class}, (p,m,a) -> {
                if(m.getName().equals("getCacheLocation")) return root.resolve("Client_Base/Cache").toString();
                if(m.getReturnType()==boolean.class) return false;
                if(m.getReturnType()==int.class) return 0;
                return null;
            });
        osConfig.F_ANDROID_BUILD = true; // No desktop settings or login in an offline art fixture.
        client = new mudclient(port);
        Config.S_WANT_CUSTOM_SPRITES = true;
        Config.S_WANT_CUSTOM_LANDSCAPE = true;
        Config.S_SHOW_FLOATING_NAMETAGS = false;
        EntityHandler.load(true);
        surface = new MudClientGraphics(STRIDE,H+2*MARGIN,5000);
        client.setSurface(surface);
        if(!surface.fillSpriteTree()) throw new IllegalStateException("Missing sprite archive");
        loader = new ClientExternalAssetLoader(root,NinjaFitting.class);
        field(mudclient.class,"externalAssetLoader").set(client,loader);
        Method load = mudclient.class.getDeclaredMethod("loadExternalEquipmentSprites");
        load.setAccessible(true);
        load.invoke(client);
        defs = (List<AnimationDef>) field(EntityHandler.class,"animations").get(null);
        field(mudclient.class,"players").set(client,new ORSCharacter[]{actor});
        client.cameraRotation=0;
        actor.direction=ORSCharacterDirection.NORTH;
        actor.colourSkin=0;
        actor.colourHair=3;
        actor.colourTop=6;
        actor.colourBottom=13;
    }
    static Field field(Class<?> source, String key) throws Exception {
        Field f = source.getDeclaredField(key);
        f.setAccessible(true);
        return f;
    }
    int appearance(String name) {
        for(int i=0;i<defs.size();i++)
            if(name.equals(defs.get(i).getName())) return i+1;
        throw new IllegalArgumentException(name);
    }
    void register(Path dir, int cloth, int trim) {
        for(int i=0;i<PARTS.length;i++) {
            String key="ninja"+PARTS[i];
            Frame frame = loader.loadExternalEquipmentFrame(dir.resolve(PARTS[i]+"/00.png").toFile(),0,0);
            if(frame==null || frame.getWidth()!=W || frame.getHeight()!=H)
                throw new IllegalStateException(key);
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,LAYERS[i],1);
            entry.getFrames()[0]=frame;
            surface.spriteTree.get("equipment").put(key,entry);
            defs.add(new AnimationDef(key,"equipment",cloth,trim,0,false,false,0));
            gear[i]=defs.size();
        }
    }
    BufferedImage render() {
        Arrays.fill(surface.pixelData,BG);
        client.drawPlayer(0,MARGIN,MARGIN,W,H,0,20,100);
        BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
        int count=0;
        for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
            int rgb=surface.pixelData[(y+MARGIN)*STRIDE+x+MARGIN];
            if(rgb!=BG) {image.setRGB(x,y,0xff000000|rgb); count++;}
        }
        if(count==0) throw new IllegalStateException("Empty player render");
        return image;
    }
    void dress(int body, int skin, int weapon, int mask) {
        actor.layerAnimation[0]=appearance(body==0 ? "head1":"fhead1");
        actor.layerAnimation[1]=appearance(body==0 ? "body1":"fbody1");
        actor.layerAnimation[2]=appearance("legs1");
        actor.colourSkin=skin;
        actor.layerAnimation[4]=weapon==0 ? 0 : appearance(weapon==1 ? "heldshuriken":"heldthrowingdart");
        for(int i=0;i<gear.length;i++) actor.layerAnimation[5+i]=(mask&(1<<i))==0 ? 0 : gear[i];
    }
    static boolean identical(BufferedImage a, BufferedImage b) {
        for(int y=0;y<H;y++) for(int x=0;x<W;x++) if(a.getRGB(x,y)!=b.getRGB(x,y)) return false;
        return true;
    }

    void run(Path out) throws Exception {
        // A second render tags tunic and sash pixels that survive the native layer ordering.
        // This lets the fitting page tint only visible clothing without tinting player or weapon.
        register(out,0xfefefe,0xfefefe);
        int[] neutral=gear.clone();
        register(out,0xff0000,0x0000ff);
        int[] tagged=gear.clone();
        BufferedImage atlas = new BufferedImage(32*W,2*5*3*H,BufferedImage.TYPE_INT_ARGB);
        BufferedImage tags = new BufferedImage(atlas.getWidth(),atlas.getHeight(),BufferedImage.TYPE_INT_ARGB);
        for(int body=0;body<2;body++) for(int skin=0;skin<5;skin++) for(int hand=0;hand<3;hand++) {
            int row=(body*5+skin)*3+hand;
            BufferedImage[] poses=new BufferedImage[32];
            for(int mask=0;mask<32;mask++) {
                System.arraycopy(neutral,0,gear,0,5);
                dress(body,skin,hand,mask);
                BufferedImage pose=poses[mask]=render();
                if(mask==31 && skin==1 && hand==0)
                    ImageIO.write(pose,"png",out.resolve("front-"+body+".png").toFile());
                for(int bit=1;bit<=16;bit*=2) {
                    if((mask&bit)!=0 && identical(pose,poses[mask^bit]))
                        throw new AssertionError("Invisible slot "+bit+" in "+mask);
                }
                if(mask==31) {
                    for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
                        int rgb=pose.getRGB(x,y);
                        if(hand==0 && (y<16 || y>=20 && y<57 || y>62) &&
                           Math.abs(((rgb>>16)&255)-((rgb>>8)&255))>3)
                            throw new AssertionError("Base leaking at "+x+","+y);
                    }
                    for(int x:new int[]{28,34})
                        if(pose.getRGB(x,17)!=poses[0].getRGB(x,17)) throw new AssertionError("Hidden player eye");
                }
                System.arraycopy(tagged,0,gear,0,5);
                dress(body,skin,hand,mask);
                BufferedImage coded=render();
                for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
                    int rgb=pose.getRGB(x,y), code=coded.getRGB(x,y);
                    atlas.setRGB(mask*W+x,row*H+y,rgb);
                    if(code!=rgb) tags.setRGB(mask*W+x,row*H+y,code);
                }
            }
            dress(body,skin,hand,0);
            if(!identical(poses[0],render())) throw new AssertionError("Unequip changed base");
        }
        String html=new String(Files.readAllBytes(Paths.get("dev/myworld/assets/authoring/equipment/ninja/preview.html")),
                               java.nio.charset.StandardCharsets.UTF_8);
        for(BufferedImage sheet : new BufferedImage[]{atlas,tags}) {
            java.io.ByteArrayOutputStream stream=new java.io.ByteArrayOutputStream();
            ImageIO.write(sheet,"png",stream);
            html=html.replace(sheet==atlas?"@PLAYER@":"@MASK@",Base64.getEncoder().encodeToString(stream.toByteArray()));
        }
        Files.write(out.resolve("index.html"),html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        System.out.println("Verified 960 player fits and unequip restores, plus secondary dye masks.");
    }
    public static void main(String[] args) {
        try {
            new NinjaFitting(Paths.get("").toAbsolutePath()).run(Paths.get(args[0]));
            System.exit(0);
        } catch(Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
