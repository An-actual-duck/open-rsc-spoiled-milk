package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.NPCDef;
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

/** Offline outfit fitting. Uses real appearance slots with temporary, process-local animation IDs. */
public final class TempleFitting {
    static final String[] PARTS = {"cap", "robe", "hakama", "sleeves", "shoes"};
    static final Frame.LAYER[] LAYERS = {Frame.LAYER.HEAD_WITH_SKIN, Frame.LAYER.BODY_WITH_SKIN,
        Frame.LAYER.LEGS_WITH_SKIN, Frame.LAYER.GLOVES, Frame.LAYER.BOOTS};
    static final int BG = 0x010203;
    static final int W = 64, H = 102;
    static final int MARGIN = 48;
    static final int ATTACK_W=84, STAGE_W=96;
    static final int STRIDE = W+2*MARGIN;
    final MudClientGraphics surface;
    final mudclient client;
    final ORSCharacter actor = new ORSCharacter();
    final ClientExternalAssetLoader loader;
    final List<AnimationDef> defs;
    final int[] gear = new int[5];

    @SuppressWarnings("unchecked")
    TempleFitting(Path root) throws Exception {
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
        loader = new ClientExternalAssetLoader(root,TempleFitting.class);
        field(mudclient.class,"externalAssetLoader").set(client,loader);
        Method load = mudclient.class.getDeclaredMethod("loadExternalEquipmentSprites");
        load.setAccessible(true);
        load.invoke(client);
        defs = (List<AnimationDef>) field(EntityHandler.class,"animations").get(null);
        field(mudclient.class,"players").set(client,new ORSCharacter[]{actor});
        field(mudclient.class,"npcs").set(client,new ORSCharacter[]{actor});
        actor.npcId=EntityHandler.npcs.size();
        EntityHandler.npcs.add(null);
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
    void register(Path dir,int silk) {
        for(int i=0;i<PARTS.length;i++) {
            String key="temple"+PARTS[i];
            Path folder=dir.resolve(PARTS[i]);
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,LAYERS[i],18);
            for(int n=0;n<entry.getFrames().length;n++) {
                int width=n>=15&&n<18?ATTACK_W:W;
                Frame frame=loader.loadExternalEquipmentFrame(folder.resolve(String.format(Locale.ROOT,"%02d.png",n)).toFile(),0,0);
                if(frame==null||frame.getWidth()!=width||frame.getHeight()!=H) throw new IllegalStateException(key);
                frame.changeBoundWidth(width);
                frame.getSprite().setSomething(width,H);
                entry.getFrames()[n]=frame;
            }
            surface.spriteTree.get("equipment").put(key,entry);
            defs.add(new AnimationDef(key,"equipment",silk,0,0,true,false,0));
            gear[i]=defs.size();
        }
    }
    BufferedImage render() { return capture(W); }
    BufferedImage capture(int width) { return capture(width,false); }
    BufferedImage capture(int width,boolean npc) {
        Arrays.fill(surface.pixelData,BG);
        if(npc) {
            int[] sprites=new int[12];
            for(int i=0;i<12;i++)sprites[i]=actor.layerAnimation[i]-1;
            EntityHandler.npcs.set(actor.npcId,new NPCDef("Temple caster","","",1,1,1,1,true,sprites,
                0x593722,0x008955,0x885522,client.getPlayerSkinColors()[actor.colourSkin],W,H,6,6,5,actor.npcId));
            client.drawNPC(0,MARGIN,MARGIN,W,H,0,20,100);
        } else client.drawPlayer(0,MARGIN,MARGIN,W,H,0,20,Config.S_WANT_CUSTOM_LANDSCAPE?100:0);
        BufferedImage image=new BufferedImage(width,H,BufferedImage.TYPE_INT_ARGB);
        int count=0;
        for(int y=0;y<H;y++) for(int x=0;x<width;x++) {
            int rgb=surface.pixelData[(y+MARGIN)*STRIDE+x+MARGIN-(width-W)/2];
            if(rgb!=BG) {image.setRGB(x,y,0xff000000|rgb); count++;}
        }
        if(count==0) throw new IllegalStateException("Empty player render");
        return image;
    }
    void dress(int body, int skin, int mask) {
        actor.layerAnimation[0]=appearance(body==0 ? "head1":"fhead1");
        actor.layerAnimation[1]=appearance(body==0 ? "body1":"fbody1");
        actor.layerAnimation[2]=appearance("legs1");
        actor.colourSkin=skin;
        actor.layerAnimation[4]=0;
        for(int i=0;i<gear.length;i++) actor.layerAnimation[5+i]=(mask&(1<<i))==0 ? 0 : gear[i];
    }
    static boolean identical(BufferedImage a, BufferedImage b) {
        for(int y=0;y<H;y++) for(int x=0;x<a.getWidth();x++) if(a.getRGB(x,y)!=b.getRGB(x,y)) return false;
        return true;
    }

    void bases(Path dest) throws Exception {
        for(int phase=0;phase<3;phase++){
            actor.stepFrame=6*phase;
            references(phase==0 ? dest : dest.resolve("step"+phase),false);
        }
        // Measure unanchored native combat layers before the world pivot shift.
        Config.S_WANT_CUSTOM_LANDSCAPE=false;
        references(dest.resolve("attack"),true);
        Config.S_WANT_CUSTOM_LANDSCAPE=true;
    }
    void combatPose(int phase,boolean mirror) throws Exception {
        actor.direction=mirror?ORSCharacterDirection.COMBAT_EAST:ORSCharacterDirection.COMBAT_WEST;
        // Freeze the standard combat index so render time cannot advance a sample.
        field(mudclient.class,"frameCounter").setInt(client,mirror?(phase+4)*6:phase*5);
    }
    void references(Path dest,boolean combat) throws Exception {
        Files.createDirectories(dest);
        int width=combat?ATTACK_W:W;
        for(int d=0;d<(combat?3:8);d++) {
            if(combat)combatPose(d,false);
            else actor.direction=ORSCharacterDirection.values()[d];
            for(int body=0;body<2;body++) {
                dress(body,1,0);
                ImageIO.write(capture(width),"png",dest.resolve(d+"-"+body+".png").toFile());
                for(int part=0;part<3;part++) {
                    dress(body,1,0);
                    for(int other=0;other<3;other++) if(other!=part) actor.layerAnimation[other]=0;
                    BufferedImage frame=capture(width);
                    ImageIO.write(frame,"png",dest.resolve(d+"-"+body+"-"+part+".png").toFile());
                    StringBuilder coverage=new StringBuilder();
                    for(int y=0;y<H;y++) {
                        for(int x=0;x<width;x++){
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

    void combatReview(Path out) throws Exception {
        register(out,0x8865ce);
        for(int side=0;side<2;side++) for(int phase=0;phase<3;phase++){
            combatPose(phase,side==1);
            // NPC, player, base hands, and isolated sleeves.
            for(int v=0;v<4;v++){
                dress(v==1?1:0,1,v==3?8:v==2?0:31);
                ImageIO.write(capture(STAGE_W,v==0),"png",out.resolve("combat-"+side+"-"+phase+"-"+v+".png").toFile());
            }
        }
    }
    void run(Path out) throws Exception {
        if(Boolean.getBoolean("bases")){ bases(out.resolve("ref")); return; }
        combatReview(out);
        if(Boolean.getBoolean("combat"))return;
        int[] masks={31,31,31,0,0,23,8}; // Full outfits, bases, then without and with sleeves alone.
        for(int variant=0;variant<masks.length;variant++) {
          for(int phase=0;phase<3;phase++) {
            actor.stepFrame=phase*6;
            register(out,variant==2?0x279f95:0x8865ce);
            BufferedImage lineup=new BufferedImage(8*64,H,BufferedImage.TYPE_INT_ARGB);
            for(int d=0;d<8;d++) {
                actor.direction=ORSCharacterDirection.values()[d];
                dress(variant==1||variant==4?1:0,1,masks[variant]);
                BufferedImage image=capture(W,variant==0);
                lineup.getRaster().setRect(d*64,0,image.getRaster());
            }
            ImageIO.write(lineup,"png",out.resolve("line"+variant+"-"+phase+".png").toFile());
          }
        }
        if(Boolean.getBoolean("review")) return;
        // A second render tags silk pixels that survive the native layer ordering.
        // This lets the fitting page tint only visible clothing without tinting skin or hair.
        register(out,0x8865ce);
        int[] neutral=gear.clone();
        register(out,0xff0000);
        int[] tagged=gear.clone();
        StringJoiner images=new StringJoiner(",","[","]");
        for(int d=0;d<8;d++) {
            actor.direction=ORSCharacterDirection.values()[d];
            for(int phase=0;phase<3;phase++) {
                actor.stepFrame=phase*6;
                images.add(sheet(out,d,phase,neutral,tagged));
            }
        }
        for(int side=0;side<2;side++) for(int phase=0;phase<3;phase++){
            combatPose(phase,side==1);
            images.add(sheet(out,8+side,phase,neutral,tagged));
        }
        String html=new String(Files.readAllBytes(Paths.get("dev/myworld/assets/authoring/equipment/temple-caster/preview.html")),
                               java.nio.charset.StandardCharsets.UTF_8);
        StringJoiner tones=new StringJoiner(",","{","}");
        palette.forEach((rgb,values)->{
            if(Arrays.stream(values).anyMatch(v->v!=rgb)) tones.add("\""+rgb+"\":"+Arrays.toString(values));
        });
        Files.write(out.resolve("index.html"),html.replace("@TONES@",tones.toString()).replace("@SHEETS@",images.toString()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        System.out.println("Verified 14400 idle, walking and combat fits, unequip restores and dye masks.");
    }
    // Check all five actual skin renders, but store only one set of pixels.
    // This keeps the decoded preview small without approximating skin shades.
    final Map<Integer,int[]> palette=new TreeMap<>();
    void checkTone(BufferedImage atlas,int left,int top,BufferedImage pose,int skin) {
        int last=-1;
        int[] colors=null;
        for(int y=0;y<H;y++) for(int x=0;x<pose.getWidth();x++) {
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
        boolean combat=d>=8;
        int width=combat?STAGE_W:96;
        BufferedImage atlas = new BufferedImage(16*width,3*2*H,BufferedImage.TYPE_INT_ARGB);
        BufferedImage tags = new BufferedImage(atlas.getWidth(),3*2*H,BufferedImage.TYPE_INT_ARGB);
        for(int body=0;body<3;body++) for(int skin=0;skin<5;skin++) {
            boolean npc=body==2;
            BufferedImage[] poses=new BufferedImage[32];
            for(int mask=0;mask<32;mask++) {
                System.arraycopy(neutral,0,gear,0,5);
                dress(body%2,skin,mask);
                int left=mask%16*width, top=(body*2+mask/16)*H;
                BufferedImage pose=poses[mask]=capture(width,npc);
                if(mask==31 && skin==1 && npc)
                    ImageIO.write(pose,"png",out.resolve("npc-"+d+"-"+phase+".png").toFile());
                if(mask==31 && skin==1)
                    ImageIO.write(pose,"png",out.resolve("fit-"+d+"-"+phase+"-"+body+".png").toFile());
                for(int bit=1;bit<=16;bit*=2) {
                    if((mask&bit)!=0 && identical(pose,poses[mask^bit]))
                        throw new AssertionError("Invisible slot "+bit+" in "+mask);
                }
                if(mask==31) {
                    int right=44+(width-ATTACK_W)/2+new int[]{0,5,11}[phase];
                    int[] eye = {28,32,34,-1,-1,-1,29,31,right,width-1-right};
                    if(!combat && eye[d]>=0)eye[d]+=(width-W)/2;
                    int[] eyeY = {17,17,16,0,0,0,16,17,16,16};
                    if(eye[d]>=0 && pose.getRGB(eye[d],eyeY[d])!=poses[0].getRGB(eye[d],eyeY[d]))
                        throw new AssertionError("Hidden eye in "+d);
                    // Changing the base clothing must leave the
                    // equipped outfit unchanged. Only face and fingertips may
                    // vary when the skin tone changes.
                    actor.colourTop=0;
                    actor.colourBottom=0;

                    BufferedImage baseCheck=capture(width,npc);
                    actor.colourTop=6;
                    actor.colourBottom=13;
                    actor.colourHair=3;
                    actor.colourSkin=(skin+1)%5;
                    BufferedImage skinCheck=capture(width,npc);
                    boolean handsVisible=false;
                    for(int y=0;y<H;y++) for(int x=0;x<width;x++) {
                        int rgb=pose.getRGB(x,y);
                        boolean face = y<=26;
                        boolean fingers = combat ? y>=32&&y<=51 : (d<=2||d>=6)&&y>=45&&y<=56;
                        if(fingers && rgb!=skinCheck.getRGB(x,y)) handsVisible=true;
                        if(rgb!=baseCheck.getRGB(x,y) || (!face&&!fingers&&rgb!=skinCheck.getRGB(x,y)))
                            throw new AssertionError("Base leaking in "+d+" phase "+phase+" body "+body+" at "+x+","+y);
                    }
                    if(handsVisible!=(d<=2||d>=6))
                        throw new AssertionError("Unexpected hand visibility in "+d+" phase "+phase+" body "+body);
                }
                if(skin==0) atlas.getRaster().setRect(left,top,pose.getRaster());
                else checkTone(atlas,left,top,pose,skin);
                // The tint stencil is independent of skin and underlying clothes.
                if(skin!=0) continue;
                System.arraycopy(tagged,0,gear,0,5);
                dress(body%2,skin,mask);
                BufferedImage coded=capture(width,npc);
                for(int y=0;y<H;y++) for(int x=0;x<width;x++) {
                    int rgb=pose.getRGB(x,y), code=coded.getRGB(x,y);
                    if(code!=rgb) tags.setRGB(left+x,top+y,code);
                }
            }
            dress(body%2,skin,0);
            if(!identical(poses[0],capture(width,npc))) throw new AssertionError("Unequip changed base");
        }
        return "["+png(atlas)+","+png(tags)+"]";
    }
    public static void main(String[] args) {
        try {
            new TempleFitting(Paths.get("").toAbsolutePath()).run(Paths.get(args[0]));
            System.exit(0);
        } catch(Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
