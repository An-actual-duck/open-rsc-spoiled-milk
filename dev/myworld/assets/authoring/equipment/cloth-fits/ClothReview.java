package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.NPCDef;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import orsc.graphics.two.SpriteArchive.Entry;
import orsc.graphics.two.SpriteArchive.Frame;

/** Load each interchangeable piece through both Classic equipment compositors. */
public final class ClothReview {
    static final int W=144,H=102;
    static final String[] NAMES={"commoner","merchant","formal","royal","ninja","temple"};
    static final int[][] COLORS={
        {0,0x5988ae,0x5988ae,0,0x5988ae},
        {0xfff1c8,0x6ba6be,0x344886,0,0xffffff},
        {0xb3e8d9,0xcd79a3,0xbc6393,0,0x91574b},
        {0xffde85,0xffbc46,0xe5932c,0,0x8a4146},
        {0xfefefe,0xfefefe,0xfefefe,0xfefefe,0xfefefe},
        {0x8865ce,0x8865ce,0x8865ce,0x8865ce,0x8865ce}
    };
    final Path out;
    final ShopkeeperFitting f;
    ClothReview(Path out,ShopkeeperFitting f){this.out=out;this.f=f;}

    int register(Path folder,int part,int dye){
        String key="clothfit"+f.defs.size();
        boolean reverse=Files.isRegularFile(ClothFit.frame(folder,26));
        Entry e=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,NinjaFitting.LAYERS[part],reverse?27:18);
        for(int n=0;n<e.getFrames().length;n++){
            int width=n>=15&&n<=17?84:64;
            Path path=ClothFit.frame(folder,n);
            Frame frame=f.loader.loadExternalEquipmentFrame(path.toFile(),0,0);
            if(frame==null||frame.getWidth()!=width||frame.getHeight()!=H)throw new AssertionError(path);
            frame.changeBoundWidth(width);
            frame.getSprite().setSomething(width,H);
            e.getFrames()[n]=frame;
        }
        f.surface.spriteTree.get("equipment").put(key,e);
        f.defs.add(new AnimationDef(key,"equipment",dye,0,0,true,reverse,0));
        return f.defs.size();
    }

    void outfit(int style,int variant,BufferedImage sheet)throws Exception{
        String[] pieces={
            null,"kosode-"+CitizenArt.NAMES[variant],"wrap",null,"sandals"
        };
        if(style==1)pieces=new String[]{"headband","jacket","apron",null,"sandals"};
        if(style==2||style==3)pieces=new String[]{"ornament","top","wrap",null,"sandals"};
        if(style==4)pieces=new String[]{"npc/hood","npc/tunic","trousers","wraps","boots"};
        if(style==5)pieces=TempleFitting.PARTS;
        Path dir=out.resolve(NAMES[style]);
        Path fitted=dir.resolve("female").resolve(pieces[1]);
        ClothFit.export(dir.resolve(pieces[1]),fitted,style);
        if(style==4)ClothFit.export(dir.resolve("tunic"),dir.resolve("female/tunic"),style);
        int[] gear=new int[5];
        int[] dyes=COLORS[style].clone();
        if(style==0)dyes[1]=dyes[2]=dyes[4]=CitizenArt.CLOTH[variant];
        if(style==1){
            int[] colors=ShopkeeperArt.DYES[variant];
            dyes=new int[]{colors[0],colors[1],colors[2],0,colors[3]};
        }
        for(int p=0;p<5;p++)if(pieces[p]!=null)gear[p]=register(dir.resolve(pieces[p]),p,dyes[p]);
        int top=register(fitted,1,dyes[1]);
        for(int d=0;d<10;d++)for(int phase=0;phase<3;phase++){
            f.pose(d,phase);
            int x=(d*3+phase)*W;
            for(int row=0;row<4;row++){
                int body=row==3?0:1;
                f.base(body,1);
                if(row!=0)System.arraycopy(gear,0,f.actor.layerAnimation,5,5);
                if(row==2)f.actor.layerAnimation[6]=top;
                BufferedImage image=f.capture(true,W);
                String tag=NAMES[style]+" pose "+d+"/"+phase+" view "+row;
                ShopkeeperFitting.compare(image,f.capture(false,W),tag);
                if(row==2){
                    f.actor.colourTop=10;
                    ShopkeeperFitting.compare(image,f.capture(false,W),"Shirt leak "+tag);
                    f.actor.layerAnimation[6]=0;
                    if(ShopkeeperFitting.same(image,f.capture(false,W)))throw new AssertionError("No top "+tag);
                }
                if(variant==0)sheet.getRaster().setRect(x,(4*style+row)*H,image.getRaster());
            }
        }
    }

    // The ten registered merchants use the real loaded jacket keys, not the
    // temporary appearance ids used for the unregistered clothes.
    void verifyMerchants()throws Exception{
        int[] jackets={1381,1387,1384,1387,1396,1390,1393,1395,1394,1381};
        for(int i=0;i<jackets.length;i++){
            NPCDef npc=EntityHandler.npcs.get(901+i);
            boolean female=npc.getSprite(1)==4;
            int jacket=npc.getSprite(6);
            AnimationDef def=f.defs.get(jacket);
            if(jacket!=jackets[i]||!def.getName().equals(female?"merchantjacketfemale":"merchantjacket")
                    ||def.getCharColour()!=f.defs.get(npc.getSprite(5)+1).getCharColour())
                throw new AssertionError("Bad merchant outfit "+(901+i));
            if(!female)continue;
            for(int direction=0;direction<10;direction++)for(int phase=0;phase<3;phase++){
                f.pose(direction,phase);
                f.base(1,1);
                for(int slot=5;slot<=9;slot++)f.actor.layerAnimation[slot]=npc.getSprite(slot)+1;
                BufferedImage dressed=f.capture(true,W);
                ShopkeeperFitting.compare(dressed,f.capture(false,W),"Merchant "+i);
                f.actor.layerAnimation[6]=0;
                if(ShopkeeperFitting.same(dressed,f.capture(true,W)))throw new AssertionError("Missing jacket "+i);
            }
        }
    }

    void render()throws Exception{
        verifyMerchants();
        BufferedImage sheet=new BufferedImage(30*W,24*H,BufferedImage.TYPE_INT_ARGB);
        for(int style=0;style<6;style++){
            for(int variant=0;variant<(style<2?4:1);variant++)outfit(style,variant,sheet);
            System.out.println("Verified "+NAMES[style]);
        }
        ImageIO.write(sheet,"png",out.resolve("poses.png").toFile());
        BufferedImage compare=new BufferedImage(6*56,6*60,BufferedImage.TYPE_INT_ARGB);
        for(int style=0;style<6;style++)for(int i=0;i<6;i++){
            int x=(i/2)*3*W+W/2-28,y=(4*style+1+i%2)*H+8;
            compare.getRaster().setRect(i*56,style*60,sheet.getSubimage(x,y,56,60).getRaster());
        }
        ShopkeeperFitting.save(compare,out,"comparison",4);
    }

    public static void main(String[] args){
        try{
            Path root=Paths.get("").toAbsolutePath(),out=Paths.get(args[0]);
            if(args[1].equals("common")){
                ShopkeeperFitting f=new ShopkeeperFitting(root);
                CommonerCombat.export(f,out.resolve("commoner"));
                f.export(out.resolve("merchant"));
            }else if(args[1].equals("review")){
                new ClothReview(out,new ShopkeeperFitting(root)).render();
            }else{
                new CityFitting(root).export(out.resolve(args[1]));
            }
            System.exit(0);
        }catch(Throwable e){
            e.printStackTrace();
            System.exit(1);
        }
    }
}
