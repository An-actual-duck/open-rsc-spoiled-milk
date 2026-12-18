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

/** Offline idle and walk fitting. Uses real appearance slots with temporary, process-local animation IDs. */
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
    void register(Path dir,int cloth,int trim) {
        for(int i=0;i<PARTS.length;i++) {
            String key="ninja"+PARTS[i];
            boolean sided = PARTS[i].equals("tunic");
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,LAYERS[i],sided?27:18);
            for(int n=0;n<entry.getFrames().length;n++) {
                if(n>=15&&n<18) continue;
                Frame frame=loader.loadExternalEquipmentFrame(dir.resolve(PARTS[i]+"/"+String.format(Locale.ROOT,"%02d.png",n)).toFile(),0,0);
                if(frame==null||frame.getWidth()!=W||frame.getHeight()!=H) throw new IllegalStateException(key);
                entry.getFrames()[n]=frame;
            }
            surface.spriteTree.get("equipment").put(key,entry);
            defs.add(new AnimationDef(key,"equipment",cloth,trim,0,false,sided,0));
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

    void bases(Path dest) throws Exception {
        for(int phase=0;phase<3;phase++){
            actor.stepFrame=6*phase;
            references(phase==0 ? dest : dest.resolve("step"+phase));
        }
    }
    void references(Path dest) throws Exception {
        Files.createDirectories(dest);
        for (int d=0;d<8;d++) {
            actor.direction=ORSCharacterDirection.values()[d];
            for(int body=0;body<2;body++) {
                dress(body,1,0,0);
                ImageIO.write(render(),"png",dest.resolve(d+"-"+body+".png").toFile());
                for(int part=0;part<3;part++) {
                    dress(body,1,0,0);
                    for(int other=0;other<3;other++) if(other!=part) actor.layerAnimation[other]=0;
                    BufferedImage frame=render();
                    ImageIO.write(frame,"png",dest.resolve(d+"-"+body+"-"+part+".png").toFile());
                    StringBuilder coverage=new StringBuilder();
                    for(int y=0;y<H;y++) {
                        for(int x=0;x<W;x++){
                            int rgb=frame.getRGB(x,y);
                            int r=rgb>>16&255, g=rgb>>8&255, b=rgb&255;
                            char c=rgb==0 ? '.' : part==0 ? r>85 ? 's':'h' :
                              part==1 ? r>92 ? 's' : g>r ? 'b':'w' :
                              g<30 ? 'z':g<50 ? (b==0?'a':'y') : g<60?'b':g<70?'c':'d';
                            coverage.append(c);
                        }
                        coverage.append('\n');
                    }
                    Files.write(dest.resolve(d+"-"+body+"-"+part+".txt"),coverage.toString().getBytes());
                }
            }
        }
    }
    static String png(BufferedImage sheet) throws Exception {
        java.io.ByteArrayOutputStream stream=new java.io.ByteArrayOutputStream();
        ImageIO.write(sheet,"png",stream);
        return "\""+Base64.getEncoder().encodeToString(stream.toByteArray())+"\"";
    }

    void run(Path out) throws Exception {
        if(Boolean.getBoolean("bases")){ bases(out.resolve("ref")); return; }
        for(int variant=0;variant<5;variant++) {
          for(int phase=0;phase<3;phase++) {
            actor.stepFrame=phase*6;
            register(out,variant==2?0x628edd:0xfefefe,variant==2?0xf8472d:0xfefefe);
            BufferedImage lineup=new BufferedImage(8*64,H,BufferedImage.TYPE_INT_ARGB);
            for(int d=0;d<8;d++) {
                actor.direction=ORSCharacterDirection.values()[d];
                dress(variant%2,1,variant>2?variant-2:variant,variant>2?0:31);
                BufferedImage image=render();
                lineup.getRaster().setRect(d*64,0,image.getRaster());
            }
            ImageIO.write(lineup,"png",out.resolve("line"+variant+"-"+phase+".png").toFile());
          }
        }
        if(Boolean.getBoolean("review")) return;
        // A second render tags tunic and sash pixels that survive the native layer ordering.
        // This lets the fitting page tint only visible clothing without tinting player or weapon.
        register(out,0xfefefe,0xfefefe);
        int[] neutral=gear.clone();
        register(out,0xff0000,0x0000ff);
        int[] tagged=gear.clone();
        StringJoiner images=new StringJoiner(",","[","]");
        for(int d=0;d<8;d++) {
            actor.direction=ORSCharacterDirection.values()[d];
            for(int phase=0;phase<3;phase++) {
                actor.stepFrame=phase*6;
                images.add(sheet(out,d,phase,neutral,tagged));
            }
        }
        String html=new String(Files.readAllBytes(Paths.get("dev/myworld/assets/authoring/equipment/ninja/preview.html")),
                               java.nio.charset.StandardCharsets.UTF_8);
        StringJoiner tones=new StringJoiner(",","{","}");
        palette.forEach((rgb,values)->{
            if(Arrays.stream(values).anyMatch(v->v!=rgb)) tones.add("\""+rgb+"\":"+Arrays.toString(values));
        });
        Files.write(out.resolve("index.html"),html.replace("@TONES@",tones.toString()).replace("@SHEETS@",images.toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        System.out.println("Verified 23040 idle and walking player fits, unequip restores and dye masks.");
    }
    // Check all five actual skin renders, but store only one set of pixels.
    // This keeps the decoded preview small without approximating skin shades.
    final Map<Integer,int[]> palette=new TreeMap<>();
    void checkTone(BufferedImage atlas,int left,int top,BufferedImage pose,int skin) {
        int last=-1;
        int[] colors=null;
        for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
            int from=atlas.getRGB(left+x,top+y);
            if((from==0)!=(pose.getRGB(x,y)==0)) throw new AssertionError("Skin changed coverage");
            if(from==0) continue;
            from&=0xffffff;
            if(last!=from) {
                last=from;
                colors=palette.computeIfAbsent(from,k->new int[]{k,-1,-1,-1,-1});
            }
            int to=pose.getRGB(x,y)&0xffffff;
            if(colors[skin]!=-1 && colors[skin]!=to) throw new AssertionError("Ambiguous tone "+from);
            colors[skin]=to;
        }
    }
    String sheet(Path out,int d,int phase,int[] neutral,int[] tagged) throws Exception {
        BufferedImage atlas = new BufferedImage(32*W,2*3*H,BufferedImage.TYPE_INT_ARGB);
        BufferedImage tags = new BufferedImage(atlas.getWidth(),3*H,BufferedImage.TYPE_INT_ARGB);
        for(int body=0;body<2;body++) for(int skin=0;skin<5;skin++) for(int hand=0;hand<3;hand++) {
            int row=body*3+hand;
            BufferedImage[] poses=new BufferedImage[32];
            for(int mask=0;mask<32;mask++) {
                System.arraycopy(neutral,0,gear,0,5);
                dress(body,skin,hand,mask);
                BufferedImage pose=poses[mask]=render();
                if(mask==31 && skin==1 && hand==0)
                    ImageIO.write(pose,"png",out.resolve("fit-"+d+"-"+phase+"-"+body+".png").toFile());
                for(int bit=1;bit<=16;bit*=2) {
                    if((mask&bit)!=0 && identical(pose,poses[mask^bit]))
                        throw new AssertionError("Invisible slot "+bit+" in "+mask);
                }
                if(mask==31 && hand==0) {
                    int[] eye = {28,32,34,-1,-1,-1,29,31};
                    int[] eyeY = {17,17,16,0,0,0,16,17};
                    if(eye[d]>=0 && pose.getRGB(eye[d],eyeY[d])!=poses[0].getRGB(eye[d],eyeY[d]))
                        throw new AssertionError("Hidden eye in "+d);
                    for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
                        int rgb=pose.getRGB(x,y);
                        boolean face = eye[d]>=0 && y>=16 && y<=19;
                        boolean fingers = y>=((d>=2&&d<=6&&d!=4)?51:57) && y<=63;
                        if(!face&&!fingers&&Math.abs(((rgb>>16)&255)-((rgb>>8)&255))>3)
                            throw new AssertionError("Base leaking in "+d+" phase "+phase+" body "+body+" at "+x+","+y);
                    }
                }
                if(skin==0) atlas.getRaster().setRect(mask*W,row*H,pose.getRaster());
                else checkTone(atlas,mask*W,row*H,pose,skin);
                // The tint stencil is independent of skin and underlying clothes.
                if(body!=0 || skin!=0) continue;
                System.arraycopy(tagged,0,gear,0,5);
                dress(body,skin,hand,mask);
                BufferedImage coded=render();
                for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
                    int rgb=pose.getRGB(x,y), code=coded.getRGB(x,y);
                    if(code!=rgb) tags.setRGB(mask*W+x,row*H+y,code);
                }
            }
            dress(body,skin,hand,0);
            if(!identical(poses[0],render())) throw new AssertionError("Unequip changed base");
        }
        return "["+png(atlas)+","+png(tags)+"]";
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
