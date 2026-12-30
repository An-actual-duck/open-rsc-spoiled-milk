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
public final class CityFitting {
    static final int[] SLOTS = {5,6,7,9};
    static final Frame.LAYER[] LAYERS = {Frame.LAYER.HEAD_WITH_SKIN,Frame.LAYER.BODY_WITH_SKIN,
        Frame.LAYER.LEGS_WITH_SKIN, Frame.LAYER.BOOTS};
    static final int BG = 0x010203;
    static final int W = 64, H = 102;
    static final int MARGIN = 64;
    static final int STRIDE = W+2*MARGIN;
    final MudClientGraphics surface;
    final mudclient client;
    final ORSCharacter actor = new ORSCharacter();
    final ClientExternalAssetLoader loader;
    final List<AnimationDef> defs;

    @SuppressWarnings("unchecked")
    CityFitting(Path root) throws Exception {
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
        loader = new ClientExternalAssetLoader(root,CityFitting.class);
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
    BufferedImage capture(boolean npc, int width) throws Exception {

        Arrays.fill(surface.pixelData,BG);
        if(npc) {
            int[] sprites=new int[12];
            for(int i=0;i<12;i++)sprites[i]=actor.layerAnimation[i]-1;
            EntityHandler.npcs.set(actor.npcId,new NPCDef("City resident","","",1,1,1,1,true,sprites,
                color("getPlayerHairColors",actor.colourHair),color("getPlayerClothingColors",actor.colourTop),color("getPlayerClothingColors",actor.colourBottom),client.getPlayerSkinColors()[actor.colourSkin],W,H,6,6,5,actor.npcId));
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
    int color(String method,int index) throws Exception {
        Method m=mudclient.class.getDeclaredMethod(method);
        m.setAccessible(true);
        return ((int[])m.invoke(client))[index];
    }
    void pose(int direction,int phase) throws Exception {
        if(direction<8){
            actor.direction=ORSCharacterDirection.values()[direction];
            actor.stepFrame=phase*6;
        }else{
            boolean reflected=direction==9;
            actor.direction=reflected?ORSCharacterDirection.COMBAT_EAST:ORSCharacterDirection.COMBAT_WEST;
            field(mudclient.class,"frameCounter").setInt(client,reflected?(phase+4)*6:phase*5);
        }
    }

    void base(int body,int skin) {
        Arrays.fill(actor.layerAnimation,0);
        actor.layerAnimation[0]=appearance(body==0?"head1":"fhead1");
        actor.layerAnimation[1]=appearance(body==0?"body1":"fbody1");
        actor.layerAnimation[2]=appearance("legs1");
        actor.colourSkin=skin;
        actor.colourHair=3;
        actor.colourTop=6;
        actor.colourBottom=13;
    }

    // Measure coverage with each native body and a second skin dye. Only use
    // silhouette and limb locations as guides. Never export a composed body.
    CityArt.Fit measure(int d,int phase) throws Exception {
        pose(d==5?8:d,phase);
        int width=d==5?84:64;
        CityArt.Fit fit=new CityArt.Fit(width);
        for(int body=0;body<2;body++) {
            base(body,0);
            actor.layerAnimation[0]=actor.layerAnimation[2]=0;
            BufferedImage a=capture(false,width);
            actor.colourSkin=3;
            BufferedImage b=capture(false,width);
            base(body,0);
            actor.layerAnimation[0]=actor.layerAnimation[1]=0;
            BufferedImage legs=capture(false,width);
            for(int y=0;y<H;y++)for(int x=0;x<width;x++){
                int i=y*width+x;
                if(legs.getRGB(x,y)!=0)fit.legs[i]=true;
                if(a.getRGB(x,y)!=0) {
                    if(a.getRGB(x,y)==b.getRGB(x,y))fit.shirt[i]=true;
                    else fit.skin[i]=true;
                }
            }
        }
        return fit;
    }
    void export(Path dest) throws Exception {
        Config.S_WANT_CUSTOM_LANDSCAPE=false;
        for(int d=0;d<6;d++)for(int phase=0;phase<3;phase++) {
            CityArt.Fit fit=measure(d,phase);
            int slot=3*d+phase;
            for(int p=0;p<4;p++){
                for(int variant=0;variant<=((p==1||p==2)&&d>=1&&d<=3?1:0);variant++){
                    int index=slot+variant*15;
                    CityArt art=new CityArt(fit,d,phase,variant==1);
                    Path dir=dest.resolve(CityArt.PIECES[p]);
                    Files.createDirectories(dir);
                    BufferedImage image=art.paint(p);
                    ImageIO.write(image,"png",dir.resolve(String.format(Locale.ROOT,"%02d.png",index)).toFile());
                }
            }
        }
        Config.S_WANT_CUSTOM_LANDSCAPE=true;
    }

    final int[][] palettes=new int[CityArt.DYES.length][4];
    void register(Path dest) {
        for(int p=0;p<4;p++){
            String key="city"+CityArt.PIECES[p];
            boolean reverse=p==1||p==2;
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,LAYERS[p],reverse?27:18);
            for(int n=0;n<entry.getFrames().length;n++) {
                int w=n>=15&&n<=17?84:64;
                Path file=dest.resolve(CityArt.PIECES[p]).resolve(String.format(Locale.ROOT,"%02d.png",n));
                Frame frame=loader.loadExternalEquipmentFrame(file.toFile(),0,0);
                if(frame==null||frame.getWidth()!=w||frame.getHeight()!=H)throw new IllegalStateException(file.toString());
                frame.changeBoundWidth(w);
                frame.getSprite().setSomething(w,H);
                entry.getFrames()[n]=frame;
            }
            surface.spriteTree.get("equipment").put(key,entry);
            for(int c=0;c<palettes.length;c++){
                defs.add(new AnimationDef(key,"equipment",CityArt.DYES[c][p],0,0,true,reverse,0));
                palettes[c][p]=defs.size();
            }
        }
    }

    void dress(int mask,int c) {
        for(int p=0;p<SLOTS.length;p++)actor.layerAnimation[SLOTS[p]]=(mask&(1<<p))==0?0:palettes[c][p];
    }
    static boolean same(BufferedImage a,BufferedImage b) {
        for(int y=0;y<H;y++)for(int x=0;x<a.getWidth();x++)
            if(a.getRGB(x,y)!=b.getRGB(x,y))return false;
        return true;
    }
    static void compare(BufferedImage a,BufferedImage b,String message){
        if(same(a,b))return;
        StringBuilder mismatch=new StringBuilder(message);
        for(int y=0;y<H;y++)for(int x=0;x<a.getWidth();x++)
            if(a.getRGB(x,y)!=b.getRGB(x,y)&&mismatch.length()<185)mismatch.append(" "+x+","+y);
        throw new AssertionError(mismatch.toString());
    }
    static void save(BufferedImage img,Path dir,String name,int zoom) throws Exception{
        BufferedImage result=new BufferedImage(img.getWidth()*zoom,img.getHeight()*zoom,BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g=result.createGraphics();
        g.setColor(new java.awt.Color(0x495750));
        g.fillRect(0,0,result.getWidth(),result.getHeight());
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(img,0,0,result.getWidth(),result.getHeight(),null);
        g.dispose();
        ImageIO.write(result,"png",dir.resolve(name+".png").toFile());
    }
    void run(Path dest)throws Exception{
        export(dest);
        register(dest);
        BufferedImage preview=new BufferedImage(5*W,H*3,BufferedImage.TYPE_INT_ARGB);
        BufferedImage battle=new BufferedImage(3*124,H*2,BufferedImage.TYPE_INT_ARGB);
        BufferedImage colors=new BufferedImage(4*W,H,BufferedImage.TYPE_INT_ARGB);
        for(int d=0;d<10;d++)for(int phase=0;phase<3;phase++){
            pose(d,phase);
            for(int c=0;c<palettes.length;c++){
                base(c%2,new int[]{1,0,3,2}[c]);
                dress(15,c);
                BufferedImage image=capture(false,d<8?W:124);
                if(c==0&&d<5)preview.getRaster().setRect(d*W,phase*H,image.getRaster());
                if(c==0&&d>=8)battle.getRaster().setRect(phase*124,(d-8)*H,image.getRaster());
                if(d==0&&phase==0)colors.getRaster().setRect(c*W,0,image.getRaster());
            }
        }
        save(preview,dest,"native",1); save(preview,dest,"steps",3); save(battle,dest,"combat",3); save(colors,dest,"colors",4);
        if(!Boolean.getBoolean("quick"))verify(dest);
    }
    private static final int BATTLE=124;
    private int verifyPose(int d,int phase,int c,BufferedImage atlas) throws Exception {
        pose(d,phase);
        int count=0;
        boolean combat=d>=8;
        int width=combat?BATTLE:W;
        String tag="d="+d+", phase="+phase+", dye="+c;
        int cx=combat?(d-8)*3+phase:d;
        for(int body=0;body<2;body++)for(int skin=0;skin<5;skin++){
            base(body,skin);
            BufferedImage[] fits=new BufferedImage[16];
            for(int mask=0;mask<16;mask++){
                dress(mask,c);
                BufferedImage image=fits[mask]=capture(false,width);
                compare(image,capture(true,width),"NPC "+tag+" mask="+mask);
                for(int bit=1;bit<=8;bit<<=1)
                    if((mask&bit)!=0&&same(image,fits[mask^bit]))
                        throw new AssertionError("Hidden equipment "+bit+" "+tag);
                int column=cx*4+mask%4;
                int row=(5*body+skin)*4+mask/4;
                atlas.getRaster().setRect(column*width,row*H,image.getRaster());
                count++;
            }
            actor.colourTop=10;
            actor.colourBottom=2;
            compare(fits[15],capture(false,width),"Shirt/trousers "+tag+" body="+body);
            actor.layerAnimation[2]=0;
            compare(fits[15],capture(false,width),"Boot "+tag);
            base(body,skin);
            compare(fits[0],capture(false,width),"Restore "+tag);

            // Arms and faces stay the original player's. Visible skin
            // between a cuff and the hand must not change under the clothes.
            actor.colourSkin=(skin+1)%5;
            BufferedImage otherSkin=capture(false,width);
            base(1-body,skin);
            BufferedImage alternateBody=capture(false,width);
            actor.colourSkin=(skin+1)%5;
            BufferedImage alternateSkin=capture(false,width);
            int dir=combat?5:Math.min(d,8-d);
            // The anchor correction is measured on the 124px combat
            // stage. Check the wrist inside its original 84px sprite.
            int offset=0;
            if(combat){
                Method anchor=mudclient.class.getDeclaredMethod("getPlayerCombatAnchorScreenOffset",ORSCharacter.class,int.class,boolean.class);
                anchor.setAccessible(true);
                offset=(width-84)/2+(d==9?-1:1)*(int)anchor.invoke(client,actor,W,d==9);
            }
            for(int y=0;y<H;y++)for(int x=0;x<width;x++){
                int u=(d>4&&d<8 || d==9)?width-1-x:x;
                boolean face=y>=17 && y<=21 && (dir==0?u>=26&&u<=37:
                        dir==1?u>=30:dir==2?u>=29:dir==5&&u>=width/2-26+phase*5);
                int local=u-offset;
                boolean wrist=combat?(y>=32&&y<54&&(phase==0?(local>=19&&y<41||local>=22&&y>=43):local>=(phase==1?31:38))):
                    (y>=53&&y<=63&&(dir==2?u>=35:
                      dir==1?(u<=21||u>=44||u<=29&&y>=59):u<=19||u>=44));
                // At a handful of arm edges one base has a shirt pixel in
                // place of the other's skin. Shared cloth must cover it.
                if((face||wrist)&&alternateBody.getRGB(x,y)!=alternateSkin.getRGB(x,y)
                    &&fits[0].getRGB(x,y)!=otherSkin.getRGB(x,y)
                    &&fits[0].getRGB(x,y)!=fits[15].getRGB(x,y))
                    throw new AssertionError("Skin covered "+tag+" body="+body+" x="+u+" y="+y);
            }
        }
        return count;
    }

    void verify(Path dest)throws Exception {
        int count=0;
        boolean quick=Boolean.getBoolean("probe");
        for(int c=0;c<(quick?1:palettes.length);c++){
            for(int phase=0;phase<4;phase++){
                boolean combat=phase==3;
                BufferedImage atlas=new BufferedImage(combat?6*4*BATTLE:8*4*W,40*H,BufferedImage.TYPE_INT_ARGB);
                for(int d=combat?8:0;d<(combat?10:8);d++){
                    for(int f=0;f<(combat?3:1);f++){
                        try {
                            count+=verifyPose(d,combat?f:phase,c,atlas);
                        }catch(AssertionError e){
                            if(!quick)throw e;
                            System.out.println(e.getMessage());
                        }
                    }
                }
                if(!quick)ImageIO.write(atlas,"png",dest.resolve("fits-"+c+"-"+phase+".png").toFile());
            }
        }
        if(!quick)System.out.println("Verified "+count+" player/NPC pairs.");
    }

    public static void main(String[] args) {
        try {
            new CityFitting(Paths.get("").toAbsolutePath()).run(Paths.get(args[0]));
            System.exit(0);
        } catch(Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
