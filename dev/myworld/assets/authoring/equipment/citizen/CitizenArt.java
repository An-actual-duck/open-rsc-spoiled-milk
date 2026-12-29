package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Directional idle and walk art. Native size. Grey is the Classic equipment dye, other inks are fixed. */
class CitizenArt {
    static final String[] PIECES = {"kosode", "wrap", "sandals"};
    static final String[] NAMES = {"Indigo", "Madder", "Willow", "Walnut"};
    static final int[] CLOTH = {0x5988ae, 0xb25b49, 0x6e9877, 0xa47e5e};
    // The NPC compositor only supports one equipment dye. Bake the obi into the top.
    static final int[] OBI = {0xc18b47, 0x547778, 0xa45940, 0x506687};
    private static final String INK = "0123456789knpabcdeuvwxz";
    private static final int[] RGB = {
        0x212121, 0x353535, 0x494949, 0x646464, 0x808080,
        0x9c9c9c, 0xb3b3b3, 0xcecece, 0xe6e6e6, 0xfafafa,
        0x1e1b20,0x34313b,0x484551, 0x4a2b1b,0x82502f,0xb87c3f,0xdba658,0xedca8a,
        0x685f57,0x9f9480,0xd0c4a9,0xf7ebce,0x5a1003
    };
    final BufferedImage pixels = new BufferedImage(64,102,BufferedImage.TYPE_INT_ARGB);
    private final int obi;

    CitizenArt(int obi) { this.obi=obi; }

    void dot(int x,int y,char c) {
        if(c=='.') return;
        int i="ABCDE".indexOf(c);
        int rgb=i<0?RGB[INK.indexOf(c)]:shade(obi,new int[]{75,120,166,213,255}[i]);
        pixels.setRGB(x,y,0xff000000|rgb);
    }
    private static int shade(int rgb,int lum) {
        return ((rgb>>16)*lum/255<<16) | (((rgb>>8)&255)*lum/255<<8) | ((rgb&255)*lum/255);
    }
    void stamp(int x,int y,String... rows) {
        for(String line:rows){
            for(int i=0;i<line.length();i++)dot(x+i,y,line.charAt(i));
            y++;
        }
    }
    void row(int y,int l,int r,String ink) {
        for(int x=l;x<=r;x++)dot(x,y,ink.charAt((x-l)*ink.length()/(r-l+1)));
    }
    // Scanlines with key points at changes in the cut of the fabric.
    void panel(String shades,int... key) {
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
        stamp(16,93,"....avwwabck","...bwawabcak","..bwwbaackak",".bwwvabvwakz",".cwvabwwuak",".accccccbaz",".kbbbbbbak","..kkkkkkk");
        stamp(33,82,".nppppnnkk",".nppppnnkk",".nppppnnkk",".nppppnnkk",".nppppnnk",
             ".uwwwwvuk",".avwwwvak",".vawwwabk",".vvaawabk",".vvwabawka",".uwwaavwak",
             ".bwaavvwak",".bcccccbak","..abbbbak","...kkkkk");
    }

    // The sash is on the wearer's left, slightly forward of the hip.
    // Paint asymmetric details before Classic flips the reverse sheets.
    void belt(int l,int r) {
        row(48,l,r,"1234666665555444332100");
        row(49,l,r,"AABCCCCCCCCCCCCCCCBAAA");
        row(50,l,r,"ACDEEEEEEEEEEEDDDDCCBA");
        row(51,l,r,"ACDDDDDDDDDDDDCCCCCBBA");
        row(52,l,r,"ABCCCCCCCCCCCCCCBBBBAA");
        row(53,l,r,"AABBBBBBBBBBBBBBBBAAAA");
        row(54,l,r,"0011111111111111111000");
    }

    private void frontQuarter(boolean reverse) {
        // Distant forearm angles out behind the torso.
        panel("01234433210",28,40,42,32,40,45,42,40,45,49,42,50);
        stamp(42,46,".1221","012332","0112232","001112221",".01233221","..111");
        panel("01345678888776654321",25,23,38,26,21,40,28,17,42,32,15,44,36,17,43,
            42,20,42,47,22,41,53,22,42,56,23,42,60,23,42);
        panel("345655443",37,30,32,41,33,41,43,34,41,48,31,40);
        panel("3456",42,21,23,46,22,26,48,22,23);
        stamp(33,42,".....54","....54","..554","445","33");
        stamp(26,25,"..vwwxxxxw","...wwxxxw","....wwxxx",".....wwx","......w");
        // The far end of the neckline is foreshortened.
        for(int pass=0;pass<2;pass++){
            boolean fromRight = reverse ? pass==0 : pass==1;
            for(int y=25;y<=(pass==0?35:48);y++) {
                int t=y-25;
                int x=fromRight ? 38-(t*13+10)/23 : 26+(t*16+7)/23;
                if(fromRight)row(y,x-1,Math.min(42,x+1),"263");
                else row(y,x-2,x+2,"25642");
            }
        }
        panel("134667777665544321",53,22,42,60,23,42);
        panel("2356",55,reverse?36:27,reverse?39:30,60,reverse?37:28,reverse?40:31);
        belt(22,42);
        if(reverse) stamp(26,49,".BB.BBA","CEDBCDDB","CCBDEDBC","CBDCDBC",".ABBCBA",".CB.BD","BA..BD","A...AC",".....A");
        else stamp(39,49,".BBA","BDCBA","BCDEB","BDCCA","ABCB",".DBA",".CB",".BA",".A");

        // Near sleeve and cutout for the actual knuckles, in front of the wrap.
        panel("135788766531",27,19,23,30,15,24,34,13,24,39,13,22,46,13,22,50,14,22);
        stamp(17,36,"......2",".....32","....43","...54","..54",".54","54");
        stamp(14,46,".......31",".....4311","...532110","333222111","234565431","...223311","......11");
        for(int y=53;y<=60;y++){
            int end=y<=53?21:y==54?23:y<=56?24:22;
            for(int x=21;x<=end;x++)pixels.setRGB(x,y,0);
        }
    }

    private void profile(boolean reverse) {
        // Cuff behind the abdomen, knuckles extend beyond the front edge.
        panel("0123321",39,35,37,45,36,40,48,37,43);
        stamp(37,46,".1221","012332","0011221","012221","011");
        panel("013456777666554321",24,26,34,25,24,35,28,22,37,31,21,39,39,22,39,
            44,23,37,50,23,37,55,23,38,60,24,37);
        stamp(33,25,"vww","3vw","33v2",".332",".4332","..432","..3321","...432");
        panel("3321",34,38,39,38,38,39,43,35,37,47,reverse?36:32,37);
        if(!reverse) stamp(32,41,"...443","..663",".663","663","63","3");
        stamp(32,43,".54","..54","...54","....4");
        belt(23,37);
        if(reverse) stamp(34,49,".BBBA","ACDDEB","BDCDDA","CDBBCA",".ABCA","..CBA","..BD","..AB","...A");
        panel("135787665421",26,24,28,30,21,31,35,21,32,42,23,32,48,24,33);
        stamp(26,36,"....43","....42","...43","..54",".54","54");
        stamp(24,45,"......432","....54321","..6533221","2322222110","1345654321",".112333211",".....1111");
        for(int y=51;y<=60;y++) {
            int end=y<=52?31:y==53?33:y==54?34:y==55?33:y<=58?31:32;
            for(int x=26;x<=end;x++)pixels.setRGB(x,y,0);
        }
        pixels.setRGB(38,53,0);
        // No top fabric below the palm on the far edge.
        row(56,36,37,"21"); row(57,36,37,"21"); row(58,36,37,"21");
    }

    private void backQuarter(boolean reverse) {
        panel("124554321",27,17,23,32,14,22,39,15,21,47,18,23);
        stamp(17,44,"..331","..3210",".22111",".34321","..1111","...11");
        panel("01345666777766543210",24,22,36,25,20,39,26,18,41,27,17,43,31,15,46,34,16,47,
            38,18,42,43,19,40,49,20,40,54,20,41,59,21,41);
        // Back collar and center seam pass toward the far shoulder.
        stamp(22,24,"12344444454321",".24456665431","..123444321","....11111");
        panel("456",28,27,29,39,27,29,47,26,28);
        panel("3456",34,19,19,37,20,22,41,21,24);
        panel("6543",35,37,39,40,34,39,46,32,37,48,31,34);
        stamp(26,42,".....5667","....566","..566","456","34");
        panel("124567766655543321",54,20,41,59,20,41);
        belt(20,41);
        if(reverse)stamp(38,49,"..BBA",".BDDB","BDCCB",".BCB","..BA","..CB","..BA","..A");
        panel("135677765321",27,37,43,31,37,47,36,38,48,42,40,48,49,40,48);
        stamp(38,36,".45",".456","..45","..456","...45","...456","....45");
        stamp(40,45,"134","12345","1123455","112223333","134565431","11333221",".11");
    }

    private void back() {
        panel("01246788888777766543210",25,22,41,29,17,46,35,14,49,39,16,47,41,20,43,
                48,21,42,53,20,43,56,21,42,59,23,40);
        panel("2345678888777665543210",30,21,42,40,21,42,48,21,42);
        stamp(24,25,"2334455555544332",".12344444444321","...1223333221",".....111111");
        panel("57",29,31,32,47,31,32);
        panel("3456",36,20,21,40,21,24,45,21,28,48,21,24);
        panel("6543",36,42,43,42,37,42,46,34,42,48,37,42);
        stamp(27,43,".......44","......44","....444","...44",".344","34");
        panel("0123567777766555443210",52,21,42,59,23,40);
        belt(21,42);
        panel("135788765531",27,19,22,31,15,21,35,12,20,41,11,20,48,11,19);
        panel("013566555421",27,41,44,31,42,48,35,43,51,41,43,52,48,44,52);
        stamp(11,37,"..67...4","..6...4",".....54","....54","...54");
        stamp(43,37,"...34","....34",".....3","......3");
        stamp(11,45,"......431","....54321","..5432110","233221110","133456421","..1123210",".....110");
        stamp(44,45,"134......","12344....","012344...","011122221","123444321","123321...","..10.....");
    }

    private void turnedWrap(int d, boolean reverse) {
        // Gaiters under the cloth. Keep the original stagger and foot contacts.
        switch(d){
        case 1:
            panel("nppppnnknnnkk",77,25,40,85,26,38,90,27,38,92,28,37);
            panel("1345666777666555443210",56,22,42,62,21,43,72,21,43,83,20,44);
            panel("456778",58,23,26,70,22,25,82,21,25);
            panel("567",61,34,34,69,33,36,79,34,34);
            panel("1345",57,reverse?36:28,reverse?39:31,71,reverse?38:30,reverse?41:33,
                  82,reverse?39:31,reverse?42:34);
            break;
        case 2:
            panel("nnnnnnkkk",78,21,30,83,18,28,87,17,26,90,16,23);
            panel("nppppnnnkk",78,31,40,90,31,40,91,32,40);
            panel("12345667887665543210",57,23,37,65,23,38,73,22,40,80,19,42,84,18,42);
            panel("123",59,24,24,69,25,27,82,21,25);
            panel("457",64,30,30,75,34,36,82,36,39);
            break;
        case 3:
            panel("nppppnnnkk",78,19,29,84,19,28,87,18,27,90,20,27);
            panel("knnnpppnnkk",78,32,42,85,33,43,90,34,43);
            panel("12455677776665554433210",55,21,41,60,20,42,70,19,43,84,17,45);
            panel("345",58,25,28,71,24,26,81,24,26);
            panel("5678",62,31,31,73,29,32,82,28,32);
            panel("2345",62,37,37,71,37,40,83,38,42);
            break;
        case 4:
            panel("npppppnnkk",77,19,29,85,19,28,88,19,28,92,20,27);
            panel("npppnnnkk",77,33,42,86,33,42,89,35,41);
            panel("12345677777666554433210",56,22,41,63,20,43,76,18,44,84,17,46);
            panel("3456",57,26,28,73,24,28,83,24,27);
            panel("5677",60,32,33,73,30,33,81,29,31);
            panel("345",58,37,38,72,38,40,82,39,42);
            break;
        default: throw new IllegalArgumentException();
        }
        // Hem turns with the pose. Clip the cloth just below the last dark thread.
        for(int x=16;x<=46;x++){
            int y=d==1?(x<26?82:x<33?83:x<39?82:80):
                  d==2?(x<24?81:x<29?82:x<36?84:83):
                  d==3?(x<24?81:x<31?82:x<40?84:83):
                       (x<21?83:x<28?84:x<38?83:81);
            for(int j=y+1;j<=84;j++){
                int rgb=pixels.getRGB(x,j);
                if(rgb==0)continue;
                // Restore the dark stocking where a raised hem crosses a shin.
                boolean shin=d==1?x>=25&&x<=39:
                    d==2?(x>=18&&x<=28||x>=31&&x<=40):
                    (x>=19&&x<=28||x>=33&&x<=(d==3?43:42));
                if(shin)dot(x,j,x<29?'p':'n');
                else pixels.setRGB(x,j,0);
            }
            if(pixels.getRGB(x,y)!=0){dot(x,y-1,'3'); dot(x,y,'1');}
        }
    }

    private void turnedSandals(int d) {
        switch(d) {
        case 1:
            // The far sandal shows beyond the toe of the nearer one.
            stamp(33,85,"nnnnkk","nnnnkk","nnnnkk","uvvvak","uvvabk","uvabbbk","uvabbcak",
                  "uuubbcck","vvvaaccck","aabbbccck","abbbbbbak","kkkkkkkk");
            stamp(26,86,"nppppnnkk",".ppppnnkk",".uwwwvvuk",".vwwwvvuk",".vwwwwvuk",".uwwwwvak",
                  "..vwwwabvak",".auvwwbabvbk",".ubvxabvabbk",".acbabwwvabk",".accccccbbak",
                  ".abbbbbbbak",".kkkkkkkkk","..kkkkk");
            break;
        case 2:
            stamp(15,84,"...nnnnnnnnkk","..nnnnnnnnnkk","..nnnnnnnnkk","..nnnnnnnkk","..uvvvvukk","..uvvvvuk",
                  ".avvvvuak","abvvvvaakk","abcuvvvabkk","kabcuvvaabbk","kkabccccbbbk",".kkabbbbbbak","..kkkaaaaakk","....kkkkkkk");
            stamp(31,85,"npppppnnkk","npppppnnkk","npppppnnkk","uvwwwvvvuk","uvwwwvvvuk",".vwwwvvvvk",
                  ".uvwxxvvabck","..vwwwwvaabck","...vwwwwvabcbk","..awwwwwwvabck","..accccccccbbk","..abbbbbbbbbak",
                  "..kkkkkkkkkkk","..kkkkkkkk","...kkkk");
            break;
        case 3:
            stamp(18,84,".npppppnnkk","npppppnnnkk","npppppnnkk","npppppnnkk",".vwwwwvuk",".uvwwvvvuk",
                  "..vwwwvvak",".avwwwvvaak",".bvwwwwvabck",".buvwwwvabbk",".bcvvvvbvabk",".acccccccbbk",".kbbbbbbbbak","..kkkaaaaakk","......kkkkk");
            stamp(33,85,"npppppnnnkk","npppppnnnkk",".npppppnnkk",".uwwwwvvvuk",".uvwwwvvuk",
                  ".uvwwwvvuk","..vwwwwvvak",".avwwwwwvbak",".avwwwwwvabk",".buvwwwvaabk",".bcvvvvbvabk",".accccccbbk",".kbbbbbbak",".kkkkkkk","..kkk");
            break;
        case 4:
            stamp(19,85,"npppppnnkk","npppppnnkk","npppppnnkk","npppppnnkk",".uwwwwvvuk",".uvwwwvvk",".uvwwwvvk",
                  "..vwwwvak","..vwwvvak",".avwwvvak","abvwwwvak","abcuvvvak","accccccbk","abbbbbak",".kkkkkk","..kkkk");
            stamp(34,83,"nppppnnkk","nppppnnkk","nppppnnkk","nppppnnkk",".uvwwwvk",".uvwwwvk","..vwwwvak",
                  ".avwwwvvak",".avwwwwvabk",".auvwwwvvak",".acccccccbk",".abbbbbbbk","..kkkkkkk","...kkk");
            break;
        default: throw new IllegalArgumentException();
        }
    }

    static final int[] BASE = {0,3,6,9,12,24,21,18};

    void draw(int frame, int part) {
        int d=frame>=18?(frame-15)/3:frame/3;
        boolean reverse=frame>=18;
        if(d==0){
            if(part==0)kosode();
            else if(part==1)wrap();
            else sandals();
        } else if(part==2)turnedSandals(d);
        else if(part==1)turnedWrap(d,reverse);
        else if(d==1)frontQuarter(reverse);
        else if(d==2)profile(reverse);
        else if(d==3)backQuarter(reverse);
        else back();
    }

    static void export(Path out) throws Exception {
        for(int c=0;c<NAMES.length;c++) for(int p=0;p<3;p++){
            if(c>0 && p>0)continue;
            Path folder=out.resolve(p==0?"kosode-"+NAMES[c]:PIECES[p]);
            Files.createDirectories(folder);
            for(int base:BASE)for(int phase=0;phase<3;phase++){
                int frame=base+phase;
                if(frame>=18 && p==2)continue;
                CitizenArt art=phase==0 ? new CitizenArt(OBI[c]) : new CitizenWalk(OBI[c]);
                art.draw(frame,p);
                ImageIO.write(art.pixels,"png",folder.resolve(String.format(java.util.Locale.ROOT,"%02d.png",frame)).toFile());
            }
        }
    }
}
