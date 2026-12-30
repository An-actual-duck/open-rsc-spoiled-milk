package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Native combat poses on the Classic 84-wide equipment canvas. */
final class CommonerCombat extends CitizenArt {
    private final ShopkeeperArt.Fit fit;
    private final int step;

    CommonerCombat(ShopkeeperArt.Fit fit, int step, int sash) {
        super(sash);
        this.fit = fit;
        this.step = step;
    }
    private int at(int a,int b,int c) { return step==0?a:step==1?b:c; }

    private void top(){
        int l=at(8,12,16), r=at(22,25,29), shoulder=at(15,20,26);
        panel("013456777666554321",24,shoulder-4,shoulder+3,28,l,r,37,l-1,r+1,46,l,r,56,l,r,59,l+1,r);
        for(int y=22;y<=60;y++)for(int x=0;x<64;x++)
            if(fit.shirt[y*84+x]&&pixels.getRGB(x,y)==0)dot(x,y,x<l?'3':'2');
        stamp(shoulder+1,25,"vww","3vw","33v2",".332",".4332","..432","..3321","...432");
        panel("3321",33,r-1,r+1,38,r,r+1,43,r-3,r,47,r-5,r-2);
        stamp(l+2,42,"54",".54","..54","...54");
        belt(l,r);
        row(59,l,r,"12333322210");
        // Wide sleeves bend with the upper arm. The hand is always the underlying actor.
        if(step==0){
            panel("135787665421",26,10,14,30,6,16,34,5,16,38,6,14,42,8,12);
            stamp(8,32,"....43","..6543",".54","54");
            stamp(9,33,"......321","....5421","..4321",".331","321","21","1");
        }else{
            int a=step==1?11:16;
            panel("135787665421",26,a+5,a+9,30,a+1,a+11,34,a-1,a+11,
                  37,a,a+10,40,a+1,a+8,42,a+3,a+5);
            stamp(a+2,33,"....54","...54","..54",".54");
            stamp(a+3,35,"......432","....54321","..65332","23222","1345",".12");
        }
        for(int y=32;y<=54;y++)for(int x=0;x<64;x++){
            int i=y*84+x;
            if(fit.skin[i]&&!fit.shirt[i]&&y>=at(33,36,36)&&(x<r||y>=at(43,39,36)))
                pixels.setRGB(x,y,0);
        }
    }

    private void lower(){
        int l=at(8,12,16), r=at(22,25,29), rear=at(4,7,11);
        for(int y=54;y<=91;y++)for(int x=0;x<64;x++)
            if(fit.legs[y*84+x])dot(x,y,x<18?'p':'n');
        panel("nppppnnkk",77,rear+3,rear+12,85,rear-1,rear+8,89,rear-3,rear+6);
        panel("knppppnnkk",77,19,28,84,20,29,90,21,29);
        panel("12345667887665543210",55,l,r,62,l,r+1,70,l-1,r+2,77,rear+2,29,84,rear-1,30);
        panel("123",59,l+1,l+2,69,l+1,l+4,81,rear+2,rear+5);
        panel("457",63,l+7,l+7,74,21,23,82,24,26);
        for(int x=rear-1;x<=30;x++){
            int y=x<rear+5?81:x<16?82:x<26?84:83;
            for(int j=y+1;j<=84;j++)
                pixels.setRGB(x,j,fit.legs[j*84+x]?0xff34313b:0);
            if(pixels.getRGB(x,y)!=0){dot(x,y-1,'3');dot(x,y,'1');}
        }
    }

    private void sandals(){
        for(int y=84;y<=100;y++)for(int x=0;x<48;x++)
            if(fit.legs[84*y+x])dot(x,y,y<88?'n':y<93?'u':y<96?'a':'k');
        // Rear heel comes forward on the punch. Front toes stay planted.
        stamp(at(0,3,7),88,".kuvvvvuk","auvvvvuuk","abvvvvuakk","abcvvvvuabkk","kabcvvvvvaabk",
            "kkabvvvvaaabbk","kkkabbvvaaabbk",".kkaccccccccbk","..kabbbaaaaakk","...kkkkkkkkkk");
        stamp(20,88,".npppppnnkk",".uvwwwvvvuk",".uvwwwvvvuk",".uvwwwvvvuk","kuvwwwvvvak",
            "kwwwwvvvaabck","kwwwwvvvaabcbk","kwwwwwwwvabcbk","kaccccccccccbk",".abbbbbbbbbak",
            "..kkkkkkkkkkkk","...kkkkkkkkkk");
    }

    private BufferedImage layer(int part){
        if(part==0)top();else if(part==1)lower();else sandals();
        BufferedImage full=new BufferedImage(84,102,BufferedImage.TYPE_INT_ARGB);
        full.getRaster().setRect(pixels.getRaster());
        return full;
    }
    static void export(ShopkeeperFitting f,Path folder)throws Exception{
        CitizenArt.export(folder);
        Config.S_WANT_CUSTOM_LANDSCAPE=false;
        try {
            for(int phase=0;phase<3;phase++){
                ShopkeeperArt.Fit fit=f.measure(5,phase);
                String file=(15+phase)+".png";
                for(int c=0;c<NAMES.length;c++)
                    ImageIO.write(new CommonerCombat(fit,phase,OBI[c]).layer(0),"png",
                        folder.resolve("kosode-"+NAMES[c]).resolve(file).toFile());
                ImageIO.write(new CommonerCombat(fit,phase,0).layer(1),"png",folder.resolve("wrap").resolve(file).toFile());
                ImageIO.write(new CommonerCombat(fit,phase,0).layer(2),"png",folder.resolve("sandals").resolve(file).toFile());
            }
        } finally { Config.S_WANT_CUSTOM_LANDSCAPE=true; }
    }
}
