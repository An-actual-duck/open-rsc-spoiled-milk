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
public final class CitizenFitting {
    static final int[] SLOTS = {6,7,9};
    static final Frame.LAYER[] LAYERS = {Frame.LAYER.BODY_WITH_SKIN,
        Frame.LAYER.LEGS_WITH_SKIN, Frame.LAYER.BOOTS};
    static final int BG = 0x010203;
    static final int W = 64, H = 102;
    static final int MARGIN = 48;
    static final int STRIDE = W+2*MARGIN;
    final MudClientGraphics surface;
    final mudclient client;
    final ORSCharacter actor = new ORSCharacter();
    final ClientExternalAssetLoader loader;
    final List<AnimationDef> defs;
    final int[] gear = new int[3];

    @SuppressWarnings("unchecked")
    CitizenFitting(Path root) throws Exception {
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
        loader = new ClientExternalAssetLoader(root,CitizenFitting.class);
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
    BufferedImage capture(boolean npc) throws Exception {

        Arrays.fill(surface.pixelData,BG);
        if(npc) {
            int[] sprites=new int[12];
            for(int i=0;i<12;i++)sprites[i]=actor.layerAnimation[i]-1;
            EntityHandler.npcs.set(actor.npcId,new NPCDef("Citizen","","",1,1,1,1,true,sprites,
                color("getPlayerHairColors",actor.colourHair),color("getPlayerClothingColors",actor.colourTop),color("getPlayerClothingColors",actor.colourBottom),client.getPlayerSkinColors()[actor.colourSkin],W,H,6,6,5,actor.npcId));
            client.drawNPC(0,MARGIN,MARGIN,W,H,0,20,100);
        } else client.drawPlayer(0,MARGIN,MARGIN,W,H,0,20,Config.S_WANT_CUSTOM_LANDSCAPE?100:0);
        BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
        int count=0;
        for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
            int rgb=surface.pixelData[(y+MARGIN)*STRIDE+x+MARGIN];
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
    void register(Path dir,int dye) {
        for(int i=0;i<gear.length;i++){
            String key="citizen"+CitizenArt.PIECES[i]+dye;
            String folder=i==0?"kosode-"+CitizenArt.NAMES[dye]:CitizenArt.PIECES[i];
            boolean reverse=i!=2;
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,LAYERS[i],reverse?27:18);
            for(int base:CitizenArt.BASE)for(int phase=0;phase<3;phase++){
                int n=base+phase;
                if(!reverse && n>=18)continue;
                Path path=dir.resolve(folder).resolve(String.format(Locale.ROOT,"%02d.png",n));
                Frame frame=loader.loadExternalEquipmentFrame(path.toFile(),0,0);
                if(frame==null||frame.getWidth()!=W||frame.getHeight()!=H)throw new IllegalStateException(key);
                frame.changeBoundWidth(W);
                frame.getSprite().setSomething(W,H);
                entry.getFrames()[n]=frame;
            }
            surface.spriteTree.get("equipment").put(key,entry);
            defs.add(new AnimationDef(key,"equipment",CitizenArt.CLOTH[dye],0,0,false,reverse,0));
            gear[i]=defs.size();
        }
    }
    void dress(int mask) {
        for(int i=0;i<gear.length;i++)actor.layerAnimation[SLOTS[i]]=(mask&(1<<i))==0?0:gear[i];
    }
    static int[] pixels(BufferedImage b) {return b.getRGB(0,0,W,H,null,0,W);}
    static boolean same(BufferedImage a,BufferedImage b) {return Arrays.equals(pixels(a),pixels(b));}
    void run(Path dest) throws Exception {
        CitizenArt.export(dest);
        int total=0;
        for(int dye=0;dye<CitizenArt.NAMES.length;dye++) {
            register(dest,dye);
            System.arraycopy(gear,0,palettes[dye],0,gear.length);
        }
        for(int phase=0;phase<3;phase++)total+=fit(dest,phase);
        // Verify the engine returns through the passing pose on the fourth beat.
        for(int d=0;d<8;d++){
            actor.direction=ORSCharacterDirection.values()[d];
            dress(7);
            actor.stepFrame=6;
            BufferedImage passing=capture(false);
            actor.stepFrame=18;
            if(!same(passing,capture(false))||!same(passing,capture(true)))
                throw new AssertionError("Walk cadence changed in direction "+d);
        }
        System.out.println("Verified "+total+" player/NPC pairs, piece visibility, coverage and unequip.");
    }

    final int[][] palettes=new int[CitizenArt.NAMES.length][3];

    int fit(Path dest,int phase) throws Exception {
        actor.stepFrame=phase*6;
        int cases=0;
        BufferedImage atlas=new BufferedImage(8*8*W,4*2*5*H,BufferedImage.TYPE_INT_ARGB);
        BufferedImage lineup=new BufferedImage(W*8,H*4,BufferedImage.TYPE_INT_ARGB);
        for(int dye=0;dye<CitizenArt.NAMES.length;dye++) {
            System.arraycopy(palettes[dye],0,gear,0,gear.length);
            for(int d=0;d<8;d++) {
                actor.direction=ORSCharacterDirection.values()[d];
                for(int body=0;body<2;body++)for(int skin=0;skin<5;skin++){
                    actor.layerAnimation[0]=appearance(body==0?"head1":"fhead1");
                    actor.layerAnimation[1]=appearance(body==0?"body1":"fbody1");
                    actor.layerAnimation[2]=appearance("legs1");
                    actor.colourSkin=skin;
                    actor.colourHair=3;
                    actor.colourTop=6;
                    actor.colourBottom=13;
                    BufferedImage[] fits=new BufferedImage[8];
                    for(int mask=0;mask<8;mask++) {
                        dress(mask);
                        BufferedImage player=fits[mask]=capture(false);
                        if(!same(player,capture(true))) throw new AssertionError("NPC mismatch "+body+"/"+mask+"/"+skin);
                        for(int bit=1;bit<=4;bit*=2)
                            if((mask&bit)!=0&&same(player,fits[mask^bit]))throw new AssertionError("Hidden piece "+bit);
                        atlas.getRaster().setRect((8*d+mask)*W,((dye*2+body)*5+skin)*H,player.getRaster());
                        if(mask==7 && skin==new int[]{1,0,3,2}[dye] && body==dye%2)
                            lineup.getRaster().setRect(d*W,dye*H,player.getRaster());
                        cases++;
                    }
                    // A skin change isolates exposed fingers from the trousers and belt.
                    dress(0);
                    actor.colourSkin=(skin+1)%5;
                    BufferedImage otherSkin=capture(false);
                    actor.colourSkin=skin;
                    dress(7);
                    int dir=Math.min(d,8-d);
                    for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                        int u=d>4?W-1-x:x;
                        boolean arm=dir==0||dir==4 ? (phase==0 ? u<=19||u>=44 : u<=20||u>=43) :
                            dir==1 ? u<=22||u>=43||y>=60&&u<29 :
                            dir==2 ? (phase==0 ? u>=27&&u<=31 :
                                 phase==1 ? u>=32&&u<=37 : u>=35&&u<=39) :
                            u>=45||u<=19;
                        boolean hand=y>=53 && y<=63 && arm && fits[0].getRGB(x,y)!=otherSkin.getRGB(x,y);
                        if((y<24 || hand) && fits[0].getRGB(x,y)!=0 && fits[0].getRGB(x,y)!=fits[7].getRGB(x,y))
                            throw new AssertionError("Covered head or hand "+phase+"/"+d+"/"+body+" at "+u+","+y);
                    }
                    int legs=actor.layerAnimation[2];
                    actor.layerAnimation[2]=0;
                    BufferedImage noPants=capture(false);
                    actor.layerAnimation[2]=legs;
                    if(!same(fits[7],noPants)) {
                        StringBuilder msg=new StringBuilder();
                        for(int y=0;y<H;y++)for(int x=0;x<W;x++)if(noPants.getRGB(x,y)!=fits[7].getRGB(x,y))msg.append(" "+x+","+y);
                        throw new AssertionError("Boot visible "+phase+"/"+d+" body "+body+msg);
                    }
                    actor.colourTop=10;
                    actor.colourBottom=2;
                    BufferedImage changed=capture(false);
                    if(!same(fits[7],changed)){
                        StringBuilder msg=new StringBuilder();
                        for(int y=0;y<H;y++)for(int x=0;x<W;x++)if(changed.getRGB(x,y)!=fits[7].getRGB(x,y))msg.append(" "+x+","+y);
                        throw new AssertionError("Base visible "+phase+"/"+d+" body "+body+msg);
                    }
                    actor.colourTop=6;
                    actor.colourBottom=13;
                    dress(0);
                    if(!same(fits[0],capture(false)))throw new AssertionError("Did not restore player");
                }
            }
        }
        String prefix=phase==0?"":"step"+phase+"-";
        ImageIO.write(atlas,"png",dest.resolve(prefix+"direction-fits.png").toFile());
        ImageIO.write(lineup,"png",dest.resolve(prefix+"directions.png").toFile());
        BufferedImage enlarged=new BufferedImage(8*W*3,H*12,BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g=enlarged.createGraphics();
        g.setColor(new java.awt.Color(0x495750));
        g.fillRect(0,0,enlarged.getWidth(),enlarged.getHeight());
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(lineup,0,0,8*W*3,H*12,null);
        g.dispose();
        ImageIO.write(enlarged,"png",dest.resolve(prefix+"directions-3x.png").toFile());
        return cases;
    }
    public static void main(String[] args) {
        try {
            new CitizenFitting(Paths.get("").toAbsolutePath()).run(Paths.get(args[0]));
            System.exit(0);
        } catch(Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
