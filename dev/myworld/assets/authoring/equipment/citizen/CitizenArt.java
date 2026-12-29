package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Front idle. Native size. Grey is the Classic equipment dye, other inks are fixed. */
final class CitizenArt {
    static final String[] PIECES = {"kosode", "wrap", "sandals"};
    static final String[] NAMES = {"Indigo", "Madder", "Willow", "Walnut"};
    static final int[] CLOTH = {0x5988ae, 0xb25b49, 0x6e9877, 0xa47e5e};
    // The NPC compositor only supports one equipment dye. Bake the obi into the top.
    static final int[] OBI = {0xc18b47, 0x547778, 0xa45940, 0x506687};
    private static final String INK = "0123456789knpabcdeuvwx";
    private static final int[] RGB = {
        0x212121, 0x353535, 0x494949, 0x646464, 0x808080,
        0x9c9c9c, 0xb3b3b3, 0xcecece, 0xe6e6e6, 0xfafafa,
        0x1e1b20,0x34313b,0x484551, 0x4a2b1b,0x82502f,0xb87c3f,0xdba658,0xedca8a,
        0x685f57,0x9f9480,0xd0c4a9,0xf7ebce
    };
    private final BufferedImage pixels = new BufferedImage(64,102,BufferedImage.TYPE_INT_ARGB);
    private final int obi;

    CitizenArt(int obi) { this.obi=obi; }

    private void dot(int x,int y,char c) {
        if(c=='.') return;
        int i="ABCDE".indexOf(c);
        int rgb=i<0?RGB[INK.indexOf(c)]:shade(obi,new int[]{75,120,166,213,255}[i]);
        pixels.setRGB(x,y,0xff000000|rgb);
    }
    private static int shade(int rgb,int lum) {
        return ((rgb>>16)*lum/255<<16) | (((rgb>>8)&255)*lum/255<<8) | ((rgb&255)*lum/255);
    }
    private void stamp(int x,int y,String... rows) {
        for(String line:rows){
            for(int i=0;i<line.length();i++)dot(x+i,y,line.charAt(i));
            y++;
        }
    }
    private void row(int y,int l,int r,String ink) {
        for(int x=l;x<=r;x++)dot(x,y,ink.charAt((x-l)*ink.length()/(r-l+1)));
    }
    // Scanlines with key points at changes in the cut of the fabric.
    private void panel(String shades,int... key) {
        for(int i=3;i<key.length;i+=3){
            int h=key[i]-key[i-3];
            for(int j=0;j<=h;j++){
                int l=key[i-2]+Math.round((key[i+1]-key[i-2])*(float)j/h);
                int r=key[i-1]+Math.round((key[i+2]-key[i-1])*(float)j/h);
                row(key[i-3]+j,l,r,shades);
            }
        }
    }

    private void kosode() {
        // Cover either stock shirt. The face, hair, wrists and hands are the wearer's.
        panel("01246788888777766543210",25,22,41,29,17,46,35,14,49,39,16,47,41,20,43,
                48,21,42,52,20,43,55,21,42,57,22,41,60,26,37);
        panel("2345678887777665543210",30,21,42,40,21,42,51,21,42);
        panel("34567",38,21,21,43,21,24,47,21,22);
        panel("456",38,39,39,39,37,40,41,36,36);
        // Loose sleeve, rolling down on its inside with the arm relaxed.
        panel("135788765531",27,19,22,31,15,21,35,12,20,41,11,20,48,11,19);
        panel("013566555421",27,41,43,31,42,48,35,43,51,41,43,52,48,44,52);
        stamp(11,38,"..67...4","..6...4",".....54","....54","...54");
        stamp(43,38,"...34","....34",".....3","......3");
        stamp(11,45,"......431","....54321","..5432110","233221110","133456421","...123210","......10");
        stamp(44,45,"134......","12344....","012344...","011122221","123444321","123321...","..10.....");
        // Undercollar, then the wearer's left lapel passes over the right.
        for(int y=25;y<=36;y++){
            int l=24+(y-25), r=39-(y-25);
            if(l<=r) row(y,l,r,"vwwxxxxwwv");
            int at=23+(y-25)*9/11;
            row(y,at-1,at+3,"25642");
            if(y<32) dot(at+4,y,'x');
        }
        for(int y=25;y<=48;y++) {
            int x=39-Math.round((y-25)*0.73f);
            row(y,x-2,x+2,"14752");
            if(y<32)dot(x-3,y,'w');
        }
        stamp(21,43,"....55","..44","345","23","1");
        stamp(36,42,"....34","...34","..34",".34","345");
        // Plain narrow obi and a short knotted end.
        panel("0123567777666555443210",52,21,42,59,22,41,60,24,39);
        for(int y=55;y<=60;y++) {
            row(y,22,27,"456763");
            row(y,28,39,"135666665443");
            row(y,40,41,"23");
        }
        stamp(21,48,"1234666665555444332100","AABCCCCCCCCCCCCCCCBAAA",
              "ACDEEEEEEEEEEEDDDDCCBA","ACDDDDDDDDDDDDCCCCCBBA",
              "ABCCCCCCCCCCCCCCBBBBAA","AABBBBBBBBBBBBBBBBAAAA","0011111111111111111000");
        stamp(35,49,"..BBBB..","ACDDBEDBA","BDEDBDBBC","BCDBCDCBA",".AABBCBA","..CDABC","..DB.BC","..BA..A","..A");
    }

    private void wrap() {
        // Dark gaiters between the lower hem and the tabi.
        panel("nppppnnkk",78,19,29,86,19,28,89,20,28,91,21,27);
        panel("npppnnnkk",78,33,42,85,33,42,89,34,41);
        panel("013456788765433222344443210",55,22,41,61,20,43,70,19,44,80,17,45,83,17,45);
        for(int y=57;y<=83;y++){
            int dy=y-57;
            int l=22-(dy+2)/6;
            int edge=26+dy/10;
            row(y,l,edge,"24577653");
            row(y,edge+1,edge+2,"13");
            row(y,edge+3,36+dy/7,"566666555443");
            row(y,37+dy/7,40+dy/7,"2344");
        }
        panel("56788",61,23,23,71,21,24,79,21,22);
        panel("6677",62,31,31,69,31,33,78,34,34);
        for(int x=17;x<=45;x++){
            int y=x<21?83:x<28?84:x<39?82:81;
            for(int j=y+1;j<=84;j++)pixels.setRGB(x,j,0);
            dot(x,y-1,'3'); dot(x,y,'1');
        }
        row(83,28,37,"nk...npppp");
        row(84,19,37,"npppppnnkk....npppn");
        row(84,38,42,"ppnnk");
        row(83,38,42,"ppnnk");
        row(82,39,42,"pnnk");
        stamp(27,82,"31","31","21");
    }

    private void sandals() {
        // The standard front foot is slightly closer to camera on screen left.
        stamp(19,85,"npppppnnkk","npppppnnkk","npppppnnkk","npppppnnkk",
             ".vwwxxwvuk",".vwwwwvvuk","..vwwwvuk","..uvwwvuk","..auwwvak");
        stamp(16,93,"....avwwabck","...bwawabcak","..bwwbaackak",".bwwvabvwak",".cwvabwwuak",".accccccba",".kbbbbbbak","..kkkkkkk");
        stamp(33,82,".nppppnnkk",".nppppnnkk",".nppppnnkk",".nppppnnkk",".nppppnnk",
             ".uwwwwvuk",".avwwwvak",".vawwwabk",".vvaawabk",".vvwabawka",".uwwaavwak",
             ".bwaavvwak",".bcccccbak","..abbbbak","...kkkkk");
    }

    static void export(Path out) throws Exception {
        for(int c=0;c<NAMES.length;c++) for(int p=0;p<3;p++){
            if(c>0 && p>0)continue;
            CitizenArt art=new CitizenArt(OBI[c]);
            if(p==0) art.kosode();
            else if(p==1) art.wrap();
            else art.sandals();
            Path folder=out.resolve(p==0?"kosode-"+NAMES[c]:PIECES[p]);
            Files.createDirectories(folder);
            ImageIO.write(art.pixels,"png",folder.resolve("00.png").toFile());
        }
    }
}
