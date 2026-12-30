package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import orsc.graphics.two.SpriteArchive.Frame;

/** Offline fitting on the unmodified Classic player compositor. */
public final class Look {
    private static final int[] HATS={0,72,15,1403};
    private static final int[] SAMPLES={2,0,5,2,3,1,2,0};
    private final int[] heads=new int[8];
    private final ShopkeeperFitting fit;
    private final Path out;

    Look(Path output)throws Exception{
        fit=new ShopkeeperFitting(Paths.get("").toAbsolutePath());
        out=output;
        Files.createDirectories(out.resolve("atlas"));
        Frame[] bare=fit.surface.spriteTree.get("player").get("head4").getFrames();
        for(int i=0;i<heads.length;i++){
            heads[i]=Hair.register(fit,i);
            Frame[] frames=fit.surface.spriteTree.get("player").get("hairtest"+i).getFrames();
            String slug=Hair.STYLES[i].toLowerCase(Locale.ROOT).replace(' ','-');
            Path dest=Files.createDirectories(out.resolve("heads/"+slug+"/numbered"));
            for(int n=0;n<18;n++){
                Frame ref=bare[n],frame=frames[n];
                int w=n<15?64:84;
                if(frame.getWidth()!=w || frame.getHeight()!=102)throw new AssertionError("Canvas");
                for(int y=0;y<ref.getHeight();y++)for(int x=0;x<ref.getWidth();x++){
                    int ink=ref.getPixels()[y*ref.getWidth()+x];
                    if(ink!=0x291818 && ink!=0x844e44)continue;
                    if(frame.getPixels()[(y+ref.getOffsetY())*w+x+ref.getOffsetX()]!=ink)
                        throw new AssertionError(slug+" face changed in "+n+" at "+(x+ref.getOffsetX())+","+(y+ref.getOffsetY()));
                }
                BufferedImage img=new BufferedImage(w,102,BufferedImage.TYPE_INT_ARGB);
                for(int p=0;p<w*102;p++){
                    int c=frame.getPixels()[p];
                    if(c!=0)img.setRGB(p%w,p/w,c|0xff000000);
                }
                ImageIO.write(img,"png",dest.resolve(String.format("%02d.png",n)).toFile());
            }
        }
    }
    private BufferedImage pose(int row,int body,int skin,int dye,int hat,int d,int k)throws Exception{
        fit.pose(d,k);
        fit.base(body,skin);
        fit.actor.colourHair=dye;
        if(row<heads.length)fit.actor.layerAnimation[0]=heads[row];
        fit.actor.layerAnimation[5]=HATS[hat];
        return fit.capture(false,d<8?64:144);
    }
    private void proofs()throws Exception{
        BufferedImage cover=new BufferedImage(4*32*3,2*38,2);
        for(int hat=0;hat<4;hat++){
            BufferedImage sheet=new BufferedImage(32*5,40*8,2);
            for(int j=0;j<8;j++)for(int d=0;d<5;d++){
                BufferedImage a=pose(j,j<4?1:0,0,0,hat,d,0);
                sheet.getRaster().setRect(d*32,j*40,a.getSubimage(16,0,32,40).getRaster());
                if(hat==0 && (d==0||d==2||d==4)){
                    a=pose(j,j<4?1:0,0,SAMPLES[j],0,d,0);
                    cover.getRaster().setRect((j%4*3+d/2)*32,j/4*38,a.getSubimage(16,0,32,38).getRaster());
                }
            }
            ShopkeeperFitting.save(sheet,out,"hair"+hat,4);
            ShopkeeperFitting.save(sheet,out,"small"+hat,1);
        }
        ShopkeeperFitting.save(cover,out,"lineup",4);
        for(int d:new int[]{0,1,2,3,4,8}){
            int w=d==8?144:64;
            BufferedImage strip=new BufferedImage(2*w*4,102*9,2);
            for(int j=0;j<9;j++)for(int group=0;group<2;group++)for(int step=0;step<4;step++){
                int k=step==3?1:step;
                BufferedImage a=pose(j,j<4?1:0,0,1,group,d,k);
                strip.getRaster().setRect((group*4+step)*w,j*102,a.getRaster());
            }
            ShopkeeperFitting.save(strip,out,"sequence"+d,1);
        }
    }
    private void atlases()throws Exception{
        // Native walk and both combat facings. Row nine is the unmodified player.
        for(int body=0;body<2;body++)for(int skin=0;skin<5;skin++)
            for(int dye=0;dye<10;dye++)for(int hat=0;hat<4;hat++){
                if(((body*5+skin)*10+dye)*4+hat<Integer.getInteger("firstAtlas",0))continue;
                BufferedImage sheet=new BufferedImage(64*24+144*6,102*9,2);
                for(int j=0;j<9;j++)for(int d=0;d<10;d++)for(int k=0;k<3;k++){
                    BufferedImage a=pose(j,body,skin,dye,hat,d,k);
                    int x=d<8?(3*d+k)*64:24*64+((d-8)*3+k)*144;
                    sheet.getRaster().setRect(x,j*102,a.getRaster());
                }
                String key=body+"-"+skin+"-"+dye+"-"+hat;
                ImageIO.write(sheet,"png",out.resolve("atlas/"+key+".png").toFile());
            }
    }
    public static void main(String[] args){
        try{
            Look app=new Look(Paths.get(args[0]));
            app.proofs();
            System.out.println("144 heads passed face and canvas checks. Proof sheets written.");
            app.atlases();
            System.out.println("400 fitting sheets complete.");
            System.exit(0);
        }catch(Throwable t){t.printStackTrace();System.exit(1);}
    }
}
