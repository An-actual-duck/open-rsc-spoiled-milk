package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Native slot 6 masters. Only the main fabric ramp is shaped around fbody1.
 * Fixed trim, dye keys, cuffs and every hole for skin remain part of the source pattern. */
final class ClothFit {
    private static final int[][] INKS={
        {33,53,73,100,128,156,179,206,230,250},
        {27,52,75,98,125,148,172,201,226},
        {27,54,80,104,130,154,181,206,230,252},
        {27,54,80,104,130,154,181,206,230,252},
        {26,40,57,75,98,128},
        {28,45,66,92,121,152,181,209,234}
    };

    // Stepped folds in Classic pixels. Light falls from the left. A single
    // continuous fold turns under the chest, then fades into the waist.
    // + and * turn towards the light, - and = turn away.
    private static final String[] FRONT={
        "   ++++        ",
        "  ++++++   ++  ",
        " +++++++   +++ ",
        " ++++++    +++ ",
        "  +++       +  ",
        "              -",
        "-            --",
        "--          ---",
        "----     ----- ",
        " -===----==--  ",
        "   --====--    ",
        "      --       "
    };
    private static final String[] OBLIQUE={
        "     ++++     ",
        "    ++++++    ",
        "   ++++++++   ",
        "  +++**++++  +",
        "  ++**++++   +",
        "  +++++++     ",
        "   ++++      -",
        "-           --",
        "---       ----",
        " ---   ---==- ",
        "  --=====--   ",
        "    ----      "
    };
    private static final String[] PROFILE={
        "  ++     ",
        " ++++    ",
        " +++++   ",
        " ++**++  ",
        " ++**++  ",
        " +++++   ",
        "   +    -",
        "      ---",
        "    -----",
        "  --===- ",
        " ---=-   ",
        " --      "
    };

    private final BufferedImage image;
    private final int[] ramp;
    private final int style;
    private ClothFit(BufferedImage image,int style){
        this.image=image;
        this.style=style;
        this.ramp=INKS[style];
    }

    private int ink(int x,int y){
        int argb=image.getRGB(x,y);
        for(int i=0;i<ramp.length;i++)if(argb==(0xff000000|ramp[i]*0x010101))return i;
        return -1;
    }

    private void fold(int x,int y,String[] shape,int maxY){
        for(int row=0;row<shape.length&&y+row<=maxY;row++){
            for(int col=0;col<shape[row].length();col++){
                int i=ink(x+col,y+row);
                if(i<2&&!(style==4&&i==1))continue;
                char c=shape[row].charAt(col);
                int step=c=='+'?1:c=='*'?2:c=='-'?-1:c=='='?-2:0;
                if(step==0)continue;
                if(style==5)step=Integer.signum(step);
                int shade=ramp[Math.max(1,Math.min(ramp.length-1,i+step))];
                image.setRGB(x+col,y+row,0xff000000|shade*0x010101);
            }
        }
    }

    // Carry the profile one or two pixels beyond the base shirt. Follow the
    // outer ink back in below the bust. Don't continue over a hand or a cuff.
    private void profile(int edge,int top,int bottom){
        for(int y=top;y<=bottom;y++){
            int x=edge;
            while(x>edge-3&&image.getRGB(x,y)>>>24==0)x--;
            if(x<=edge-3||ink(x,y)<0||ink(x-1,y)<0||image.getRGB(x+1,y)>>>24!=0)continue;
            int end=edge+(y==top||y==bottom?0:1);
            for(int p=end;p>x;p--)image.setRGB(p,y,image.getRGB(x,y));
            for(int p=x;p<end;p++)image.setRGB(p,y,image.getRGB(x-1,y));
        }
    }

    private void closeEdge(int x,int y){
        if((image.getRGB(x,y)>>>24)==0)image.setRGB(x,y,0xff000000|ramp[1]*0x010101);
    }

    // Formal silk in profile. Ease the collar into the high point at rows
    // 35-39. Keep the highlight inside the outline and turn it under the fold.
    private void formalProfile(){
        String[] edge={"432","542","5432","5432","4432","4332","3322","322"};
        for(int row=0;row<edge.length;row++){
            for(int col=0;col<edge[row].length();col++){
                int dye=ramp[edge[row].charAt(col)-'0'];
                image.setRGB(37+col,33+row,0xff000000|dye*0x010101);
            }
        }
    }

    private void render(int index){
        int frame=index>=18?index-15:index;
        int phase=frame%3;
        switch(frame/3){
            case 0: fold(24,34,FRONT,45);break;
            case 1: fold(28,34,OBLIQUE,45);break;
            case 2:
                // The court collars stop just short of the female base in profile.
                if(style==2||style==3){
                    closeEdge(38,33);
                    for(int y=34;y<=35;y++){
                        closeEdge(38,y);
                        closeEdge(39,y);
                    }
                }
                if(style!=5)profile(39,36,40);
                fold(32,34,PROFILE,45);
                if(style==2)formalProfile();
                break;
            case 5:
                if(style==4&&phase==0){
                    // Two exposed shirt pixels between the raised wrist and jacket.
                    image.setRGB(23,37,image.getRGB(24,37));
                    image.setRGB(22,38,image.getRGB(24,38));
                }
                // Native 84px attack poses advance four pixels per key.
                // The raised forearm masks the inside of the wrap. During
                // the punch its sleeve crosses the whole lower chest.
                if(phase==1){
                    closeEdge(27,34);
                    for(int y=33;y<=35;y++)closeEdge(28,y);
                }
                if(phase==2)for(int y=32;y<=34;y++)closeEdge(32,y);
                if(style!=5)profile(24+4*phase,36,phase==0?40:38);
                fold(17+4*phase,33,PROFILE,phase==0?44:38);
                break;
            default: break; // Both rear headings retain the approved back.
        }
    }

    static Path frame(Path folder,int i){
        return folder.resolve(String.format(Locale.ROOT,"%02d.png",i));
    }

    static void export(Path source,Path dest,int style)throws Exception{
        Files.createDirectories(dest);
        int count=style==5?18:27;
        for(int n=0;n<count;n++){
            BufferedImage original=ImageIO.read(frame(source,n).toFile());
            BufferedImage layer=new BufferedImage(original.getWidth(),102,BufferedImage.TYPE_INT_ARGB);
            layer.setRGB(0,0,layer.getWidth(),102,original.getRGB(0,0,layer.getWidth(),102,null,0,layer.getWidth()),0,layer.getWidth());
            ClothFit fit=new ClothFit(layer,style);
            fit.render(n);
            int changes=0;
            for(int y=0;y<102;y++)for(int x=0;x<layer.getWidth();x++){
                int before=original.getRGB(x,y),after=layer.getRGB(x,y);
                if(before==after)continue;
                changes++;
                if(y<32||y>45||fit.ink(x,y)<0||((before>>>24)!=0&&(before&0xffffff)%0x010101!=0))
                    throw new AssertionError("Trim or coverage changed "+source+" "+n);
            }
            if((n<9||n>=15&&n<24)!=(changes>0))
                throw new AssertionError("Unexpected fit coverage "+source+" "+n);
            ImageIO.write(layer,"png",frame(dest,n).toFile());
        }
    }
}
