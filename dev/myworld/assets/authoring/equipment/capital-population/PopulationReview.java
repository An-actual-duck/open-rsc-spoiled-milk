package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.NPCDef;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import orsc.graphics.two.SpriteArchive.Entry;
import orsc.graphics.two.SpriteArchive.Frame;

public final class PopulationReview {
    private static final int[] SLOTS={6,7,9};
    private static final int[] REDS={0xff7766,0xdb3024,0x880f22};
    private static final int W=144;
    private static final int H=102;

    private static int[] register(ShopkeeperFitting f,Path dir,int dye,boolean guard,int[] shared) {
        int[] ids=shared==null?new int[guard?5:3]:shared.clone();
        for(int i=0;i<ids.length;i++){
            String key=guard?"redguard"+SamuraiFitting.PARTS[i]+dye:"commoner"+CitizenArt.PIECES[i]+dye;
            String folder=guard?SamuraiFitting.PARTS[i]:i==0?"kosode-"+CitizenArt.NAMES[dye]:CitizenArt.PIECES[i];
            if(shared!=null){
                if(i!=0)continue;
                key+="female";
                folder="female/"+folder;
            }
            boolean reverse=!guard&&i!=2;
            Entry entry=new Entry(key,Entry.TYPE.PLAYER_EQUIPPABLE_HASCOMBAT,
                guard?SamuraiFitting.LAYERS[i]:ShopkeeperFitting.LAYERS[i+1],reverse?27:18);
            for(int n=0;n<entry.getFrames().length;n++){
                int width=n>=15&&n<=17?84:64;
                Path path=dir.resolve(folder).resolve(String.format(Locale.ROOT,"%02d.png",n));
                Frame frame=f.loader.loadExternalEquipmentFrame(path.toFile(),0,0);
                if(frame==null||frame.getWidth()!=width||frame.getHeight()!=H)throw new IllegalStateException(path.toString());
                frame.changeBoundWidth(width);
                frame.getSprite().setSomething(width,H);
                entry.getFrames()[n]=frame;
            }
            f.surface.spriteTree.get("equipment").put(key,entry);
            f.defs.add(new AnimationDef(key,"equipment",guard?REDS[dye]:CitizenArt.CLOTH[dye],0,0,true,reverse,0));
            ids[i]=f.defs.size();
        }
        return ids;
    }

    private static void verify(ShopkeeperFitting f,int[][] gear,int width,String tag)throws Exception{
        for(int body=0;body<2;body++)for(int skin=0;skin<5;skin++){
            int[] ids=gear[body];
            f.base(body,skin);
            BufferedImage[] poses=new BufferedImage[8];
            for(int mask=0;mask<8;mask++){
                for(int j=0;j<3;j++)f.actor.layerAnimation[SLOTS[j]]=(mask&(1<<j))==0?0:ids[j];
                BufferedImage a=poses[mask]=f.capture(false,width);
                ShopkeeperFitting.compare(a,f.capture(true,width),"NPC mismatch "+tag);
                for(int bit=1;bit<8;bit*=2)
                    if((mask&bit)!=0&&ShopkeeperFitting.same(a,poses[mask^bit]))
                        throw new AssertionError("Invisible slot "+bit+" "+tag);
            }
            f.actor.colourTop=10;
            f.actor.colourBottom=2;
            ShopkeeperFitting.compare(poses[7],f.capture(false,width),"Base clothing "+tag+" body "+body);
            f.actor.layerAnimation[2]=0;
            ShopkeeperFitting.compare(poses[7],f.capture(false,width),"Legs "+tag+" body "+body);
            f.base(body,skin);
            ShopkeeperFitting.compare(poses[0],f.capture(false,width),"Restore "+tag);
        }
    }

    // Render the actual registered NPCs, including their own hair, skin and clothing palette.
    private static void reviewCourt(ShopkeeperFitting f,Path out)throws Exception{
        BufferedImage court=new BufferedImage(4*80,2*110,BufferedImage.TYPE_INT_ARGB);
        for(int i=0;i<8;i++){
            int id=922+i;
            NPCDef member=EntityHandler.getNpcDef(id);
            if(member.isAttackable()||!member.getCommand1().isEmpty())
                throw new AssertionError("Unexpected court action "+id);
            String family=i<3?"courtroyal":"courtformal";
            String head=i==7?"katsurokabuto":family+"ornament";
            String top=i==7?"samuraicuirass":family+(member.getSprite(1)==4?"fitted":"top");
            if(!head.equals(f.defs.get(member.getSprite(5)).getName())
                ||!top.equals(f.defs.get(member.getSprite(6)).getName())
                ||member.getSprite(4)!=(i==7?281:-1))
                throw new AssertionError("Court outfit "+id);
            f.actor.npcId=id;
            for(int d=0;d<8;d++)for(int phase=0;phase<4;phase++){
                f.pose(d,phase);
                java.util.Arrays.fill(f.surface.pixelData,ShopkeeperFitting.BG);
                int m=ShopkeeperFitting.MARGIN;
                f.client.drawNPC(0,m,m,64,H,0,20,100);
                int visible=0;
                for(int y=0;y<H;y++)for(int x=0;x<64;x++){
                    int pixel=f.surface.pixelData[(y+m)*ShopkeeperFitting.STRIDE+x+m];
                    if(pixel==ShopkeeperFitting.BG)continue;
                    visible++;
                    if(d==0&&phase==0)court.setRGB(80*(i%4)+x+8,110*(i/4)+y+4,0xff000000|pixel);
                }
                if(visible<700)throw new AssertionError("Incomplete court pose "+id+"/"+d+"/"+phase);
            }
        }
        ShopkeeperFitting.save(court,out,"court",3);
        System.out.println("PASS 256 registered imperial court views");
    }

    private static void run(Path out)throws Exception{
        Path root=Paths.get("").toAbsolutePath(), clothes=out.resolve("commoner");
        ShopkeeperFitting f=new ShopkeeperFitting(root);
        CommonerCombat.export(f,clothes);
        // Each strip holds eight headings and the two combat sides, three frames per group.
        BufferedImage npc=new BufferedImage(30*W,11*H,BufferedImage.TYPE_INT_ARGB);
        for(int dye=0;dye<4;dye++){
            Path top=clothes.resolve("kosode-"+CitizenArt.NAMES[dye]);
            ClothFit.export(top,clothes.resolve("female").resolve(top.getFileName()),0);
            int[] standard=register(f,clothes,dye,false,null);
            int[][] ids={standard,register(f,clothes,dye,false,standard)};
            for(int d=0;d<10;d++)for(int phase=0;phase<3;phase++){
                f.pose(d,phase);
                for(int body=0;body<2;body++){
                    f.base(body,new int[]{1,0,3,2}[dye]);
                    NPCDef resident=EntityHandler.getNpcDef(914+2*dye+body);
                    if(!resident.isAttackable() || resident.getSprite(1)!=(body==0?1:4))
                        throw new AssertionError("Commoner body "+dye+"/"+body);
                    f.actor.layerAnimation[0]=resident.getSprite(0)+1;
                    f.actor.colourHair=new int[]{3,2,1,5}[dye];
                    for(int j=0;j<3;j++)f.actor.layerAnimation[SLOTS[j]]=ids[body][j];
                    BufferedImage expected=f.capture(true,W);
                    for(int p=0;p<12;p++)f.actor.layerAnimation[p]=resident.getSprite(p)+1;
                    BufferedImage actual=f.capture(true,W);
                    ShopkeeperFitting.compare(expected,actual,"Commoner runtime fit "+dye+"/"+body+"/"+d+"/"+phase);
                    npc.getRaster().setRect((3*d+phase)*W,(dye*2+body)*H,actual.getRaster());
                }
                if(!Boolean.getBoolean("quick"))
                    verify(f,ids,d<8?64:W,"heading "+d+" phase "+phase+" dye "+dye);
            }
        }
        int sword=281;
        if(!"2hander".equals(f.defs.get(sword).getName()))throw new AssertionError("Steel sword moved");
        for(int rank=0;rank<3;rank++){
            int[] gear=register(f,out.resolve("guard"),rank,true,null);
            NPCDef samurai=EntityHandler.getNpcDef(911+rank);
            if(!samurai.isAttackable()||samurai.getSprite(4)!=sword||
                samurai.getAtt()+samurai.getStr()+samurai.getHits()+samurai.getDef()!=4*new int[]{60,75,87}[rank])
                throw new AssertionError("Samurai combat definition "+rank);
            for(int p=0;p<5;p++){
                AnimationDef armor=f.defs.get(samurai.getSprite(5+p));
                if(!armor.getName().equals("samurai"+SamuraiFitting.PARTS[p])||armor.getCharColour()!=REDS[rank])
                    throw new AssertionError("Samurai armor "+rank+" slot "+p);
            }
            for(int d=0;d<10;d++)for(int phase=0;phase<3;phase++){
                f.pose(d,phase);
                f.base(0,1);
                f.actor.layerAnimation[4]=sword+1;
                System.arraycopy(gear,0,f.actor.layerAnimation,5,gear.length);
                BufferedImage image=f.capture(true,W);
                if(d>=8)ShopkeeperFitting.compare(image,f.capture(false,W),"Samurai attack fit");
                // Match the registered game pieces against the approved masters.
                for(int p=0;p<12;p++)f.actor.layerAnimation[p]=samurai.getSprite(p)+1;
                ShopkeeperFitting.compare(image,f.capture(true,W),"Samurai runtime fit "+rank+"/"+d+"/"+phase);
                npc.getRaster().setRect((3*d+phase)*W,(8+rank)*H,image.getRaster());
            }
        }
        ImageIO.write(npc,"png",out.resolve("poses.png").toFile());
        BufferedImage sample=new BufferedImage(4*W,H*3,BufferedImage.TYPE_INT_ARGB);
        for(int row=0;row<3;row++){
            int y=new int[]{0,3,9}[row]*H;
            for(int col=0;col<4;col++){
                int x=(col==0?6:23+col)*W;
                sample.getRaster().setRect(col*W,row*H,npc.getSubimage(x,y,W,H).getRaster());
            }
        }
        ShopkeeperFitting.save(sample,out,"combat",2);
        reviewCourt(f,out);
        if(!Boolean.getBoolean("quick"))System.out.println("PASS 9600 Commoner player/NPC pairs, 240 registered Commoner poses and 90 registered samurai poses");
    }
    public static void main(String[] args){
        try{run(Paths.get(args[0]));}
        catch(Throwable t){t.printStackTrace();System.exit(1);}
        System.exit(0);
    }
}
