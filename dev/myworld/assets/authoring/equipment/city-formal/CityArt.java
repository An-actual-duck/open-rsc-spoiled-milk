package orsc;

import java.awt.image.BufferedImage;

/** Pixel masters on the Classic equipment grids. No actor pixels are exported. */
final class CityArt {
    static final boolean ROYAL=Boolean.getBoolean("royal");
    static final String[] PIECES={"ornament","top","wrap","sandals"};
    static final int[][] DYES=ROYAL?new int[][]{
        {0xffde85,0xffbc46,0xe5932c,0x8a4146},
        {0xffdc8b,0xd74748,0xbb333a,0x633046},
        {0xffdc8b,0x7861c7,0x6646ad,0x582447},
        {0xffdc8b,0x5081ad,0x355987,0x4f2845}
    }:new int[][]{
        {0xb3e8d9,0xcd79a3,0xbc6393,0x91574b},
        {0xffcf98,0x57b79e,0x42a08e,0x804447},
        {0xffcee0,0x758bd6,0x6374b8,0x734454},
        {0xffdeaf,0xb55d48,0x9e443a,0x783639}
    };
    static final String INK="0123456789abcdeghijklmnpqstuvw";
    static final int[] RGB={
        0x1b1b1b,0x363636,0x505050,0x686868,0x828282,0x9a9a9a,0xb5b5b5,0xcecece,0xe6e6e6,0xfcfcfc,
        0x532c1c,0x985122,0xd88a2d,0xffc754,0xffeb95, // gold
        0x53404a,0x9b786d,0xc4b096,0xe9d9bb,0xfff4dc, // ivory
        0x15101f,0x292237,0x3e3752,0x5e5572,0x85738a, // lacquer
        0x441622,0x7d1d30,0xaf2635,0xdd4534,0xff8059
    };
    static final class Fit {
        final int w;
        final boolean[] shirt,skin,legs;
        Fit(int width){
            w=width;
            shirt=new boolean[w*102]; skin=new boolean[w*102]; legs=new boolean[w*102];
        }
    }
    final Fit fit;
    final int d,phase,w;
    final boolean reverse;
    final BufferedImage img;
    CityArt(Fit fit,int d,int phase,boolean reverse){
        this.fit=fit;this.d=d;this.phase=phase;this.reverse=reverse;w=fit.w;
        img=new BufferedImage(w,102,BufferedImage.TYPE_INT_ARGB);
    }
    private int byView(int a,int b,int c,int e,int f,int g){
        return new int[]{a,b,c,e,f,g}[d];
    }
    private int beat(int a,int b,int c){return phase==0?a:phase==1?b:c;}
    private int tween(int a,int b,int t,int length){return a+Math.round((b-a)*(float)t/length);}
    private void put(int x,int y,char c){
        if(c=='.')return;
        img.setRGB(x,y, c=='_' ? 0 : 0xff000000|RGB[INK.indexOf(c)]);
    }
    private void stamp(int x,int y,String... rows){
        for(String row:rows){
            for(int i=0;i<row.length();i++)put(x+i,y,row.charAt(i));
            y++;
        }
    }
    private void band(int x,int y,int right,String shades){
        for(int u=x;u<=right;u++)put(u,y,shades.charAt((u-x)*shades.length()/(right-x+1)));
    }
    private void edge(int x,int y,int end,int bottom,String colors) {
        for(int v=y;v<=bottom;v++){
            int left=tween(x,end,v-y,bottom-y);
            band(left,v,left+colors.length()-1,colors);
        }
    }
    private void head(){
        int x=byView(32,30,30,30,32,beat(15,20,26));
        if(!ROYAL){
            // The comb sits in a knot high on the back of the head.
            int k=x+byView(0,-3,-5,-4,0,-5);
            stamp(k-5,5,"...lllll...","..lnppnml..",".lnpnmnmml.","lmpnnmmnmml",
                "lnnnmmnnmml",".mmnnmmnml.","..llmmlll..");
            int width=byView(8,7,3,7,8,3);
            band(k-width,9,k+width,"adecbcddddddca");
            band(k-width+1,10,k+width-1,"abbbaaaa");
            stamp(k-width-1,7,".a..","a87a","a962",".42a","..a.");
            if(d==3||d==4)stamp(k-3,9,".2aaa2.","277d672","135d531",".abca..");
            return;
        }
        // Lacquer base. The crest is mounted on the front of the cap.
        band(x-6,6,x+5,"lmnpqpnmml");
        for(int y=7;y<=11;y++)band(x-7,y,x+6,"lmnpnpnmnmml");
        band(x-8,12,x+7,"acdeedddccba");
        band(x-8,13,x+7,"abbcccbba");
        band(x-7,14,x+6,"lsstsll");
        if(d==0||d==1){
            int m=x+(d==1?4:0);
            stamp(m-6,2,"....acdda....","..acdeeedca..",".adecdedceda.",
                "adcddcdcdccda","cdabddeddcbac","adbcaababbcda",".cdbaavaabdc.",
                "..adawvwada..","...cdavaec...","....cdddc....",".....aba.....");
        }else if(d==2||d==5){
            stamp(x+3,2,".ba.",".cda",".cda","acda","bdda","bcda","bcda",".cda",".dca",".bca");
            stamp(x-3,8,".aba.","adeda",".aca.");
        }else{
            if(d==3)stamp(x+2,2,"..aba..",".bdcba.","acbcdda","bccbcca","abcacbb","..cbba.","...ba..");
            else stamp(x-5,2,"...abba...","..bcdccb..",".bcbdbdcb.","acbcbcbcca","acbcbcbcca");
            stamp(x-5,7,"ba......ab","cdbbaabbdc",".abccccba.","...baab...");
        }
    }
    private int hipL(){return byView(21,21,23,20,21,beat(8,12,16));}
    private int hipR(){return byView(42,42,37,41,42,beat(22,25,29));}
    private void crest(int x,int y){
        stamp(x-3,y-3,"..aca..",".addda.","bdceccd","cebdbec","bcdedcb",".bcdcb.","..aba..");
    }
    private void blossom(int x,int y){
        stamp(x-2,y-2,"..k..","jkijj",".idj.","jkjik","..i..");
    }
    private void torso(){
        int l=hipL(),r=hipR(),n=byView(32,33,33,28,32,beat(18,22,28));
        int nl=byView(22,23,26,22,22,beat(11,16,22));
        int nr=byView(41,38,34,36,41,beat(18,23,29));
        for(int y=24;y<=60;y++){
            int t=Math.min(y-24,9);
            int a=tween(nl,l,t,9),b=tween(nr,r,t,9);
            band(a,y,b,"1234567888877766544321");
            for(int x=0;x<w;x++)if(fit.shirt[y*w+x]&&(x<a||x>b))put(x,y,x<a?'4':'2');
        }
        if(d<=1){
            // Cross the near lapel last. Reverse cuts preserve the overlap.
            for(int i=0;i<10;i++)band(n-6+i/2,25+i,n+5-i/2,"hijjjkkji");
            for(int pass=0;pass<2;pass++){
                boolean left=reverse?pass==1:pass==0;
                int a=left?nl+1:nr-3;
                int b=pass==0?n-1:left?r-5:l+1;
                edge(a-1,25,b-1,pass==0?36:47,ROYAL?
                    (left?"1duuk":"kuud1"):(left?"26ji":"ij62"));
            }
        }else if(d==3||d==4){
            for(int y=24;y<29;y++){
                int a=nl+y-24,b=nr-y+24;
                band(a,y,b,y==24?"hikkkjh":ROYAL?y==28?"bcddcb":"stuuts":"234432");
            }
            edge(n-1,29,n-2,45,"56");
            if(ROYAL)crest(n,36);
            else {blossom(n-1,35);stamp(n-2,38,".d.",".c.","a..");}
        }else{
            edge(n,24,r-2,32,ROYAL?"dui":"4ij");
            edge(r-2,33,r-4,45,ROYAL?"ud2":"352");
        }
        // A folded sash and narrow contrasting tie, with a rear bow.
        for(int y=46;y<=59;y++){
            String ink=ROYAL?"stuvvvuuuts":"lmnnpppnnml";
            if(y==46||y==58)ink="11122211";
            if(y==47||y==56)ink=ROYAL?"bcdeedcb":"ghijjihg";
            if(y==51)ink="bcdedddccba";
            if(y==52)ink="abbccba";
            if(y==59)ink="12456777665421";
            band(l,y,r,ink);
        }
        if(d==0||d==1) {
            if(ROYAL)crest(n,51);
            else stamp(n-2,49,"..b..",".c8d.","b999d",".c6c.","..b..");
        }else if(d==3||d==4){
            stamp(n-7,47,".abbba...abbba.","acdddcaaacdddca","adccbccdcbcccda",
                "abccbcdedcbccba","acdbbcdedcbbdca","abddccdddccddba",".acbcbababcbca.",
                "..baaabbbaaaab.","....dc...cd....","...cdb...bdc...","...cb.....bc...",
                "..dc.......cd..","..b.........b..");
        }else if(d==2||d==5){
            stamp(l-3,47,".ba.","bdda","bdcb","accb","bccb",".cdb",".bcc","..ba");
        }
    }
    private void sleeve(int x0,int x1,int start,int end,int width,boolean far){
        int extra=ROYAL?2:0;
        for(int y=start;y<=end;y++){
            int t=y-start;
            int wide=Math.min(width+extra,4+2*t);
            int x=tween(x0,x1,t,end-start)-extra/2;
            int left=Math.max(0,x-wide/2),right=x+(wide-1)/2;
            String ink=far?"12345554321":"13567887765321";
            if(y>=end-5)ink=ROYAL?"stuvvvuuts":"1234454321";
            if(y==end-5||y==end-2)ink=ROYAL?"bcdeedcb":"gijjjiih";
            if(y==end-1)ink=ROYAL?"ghiijihg":"34455332";
            if(y==end)ink="01222110";
            band(left,y,right,ink);
            if(t>9&&t<14&&y<end-5)band(left+2,y,left+14-t,"345");
        }
        if(ROYAL&&(!far||d==0||d==4))crest(tween(x0,x1,9,end-start)-1,start+9);
    }
    private void top(){
        torso();
        switch(d){
            case 0:case 4:
                sleeve(22,d==4?beat(17,15,15):beat(15,15,17),26,52,12,false);
                sleeve(42,d==4?beat(48,48,47):beat(47,48,48),26,52,12,true);
                break;
            case 1:
                sleeve(40,beat(45,44,43),27,49,7,true);
                sleeve(21,beat(18,20,21),26,52,12,false);
                break;
            case 2:
                sleeve(27,beat(29,31,32),26,beat(52,51,49),13,false);
                break;
            case 3:
                sleeve(18,20,27,46,8,true);
                sleeve(40,beat(44,45,44),26,51,12,false);
                break;
            case 5:
                fightingSleeve();
        }
        // Catch the last pixel of the native elbow on both body types.
        for(int y=32;y<48;y++)for(int x=0;x<w;x++){
            if(d!=5&&fit.skin[y*w+x]&&img.getRGB(x,y)==0&&
                    (d!=2||x<=37))put(x,y,'2');
        }
        // Clear the original hands in front of the sash.
        for(int y=32;y<=63;y++)for(int x=0;x<w;x++){
            int i=y*w+x;
            if(fit.skin[i]&&!fit.shirt[i]&&hand(x,y))put(x,y,'_');
        }
    }
    private void fightingSleeve(){
        int ax=beat(12,16,22),bx=beat(12,20,25);
        for(int y=26;y<=44;y++){
            int x=tween(ax,bx,y-26,18);
            int wide=Math.min(6,3+y-26);
            band(x-wide,y,x+wide,"1357887765321");
        }
        if(ROYAL)crest(ax,32);
        // At rest the forearm folds up across the chest. On extension
        // the cuff follows the wrist, leaving the original fist outside.
        if(phase==0){
            for(int y=37;y<=46;y++){
                int x=18-(y-37)/2;
                band(x-5,y,x,y==37?"hijjig":"356754");
                if(y<43)band(x,y,x+1,ROYAL?"dc":"ih");
            }
        }else{
            for(int y=38;y<=46;y++){
                int tip=beat(0,30,37)-Math.abs(42-y)/2;
                band(bx-1,y,tip,y==46?"234321":y<42?"678775":"567654");
                band(tip-3,y,tip,ROYAL?"dutc":"2ji1");
            }
        }
    }
    private boolean hand(int x,int y){
        if(d==5)return y>=32&&y<54&&(phase==0?(x>=19&&y<41||x>=22&&y>=43):
                x>=beat(0,31,38)||y>=49&&x>=beat(22,26,30));
        if(y<53)return d==1&&x>42&&y>=50||d==3&&x>=42&&y>=52||
            d==2&&y>=beat(53,52,50)&&x>=beat(26,30,32);
        if(d==2)return x>=beat(26,30,32);
        if(d==1)return (x<=beat(24,26,29)||x>=43);
        if(d==3)return x<=20||x>=42;
        return x<=20||x>=43;
    }
    private void wrap(){
        BufferedImage shoes=new CityArt(fit,d,phase,false).paint(3);
        for(int y=56;y<102;y++)for(int x=0;x<w;x++)
            if(fit.legs[y*w+x]&&shoes.getRGB(x,y)==0)put(x,y,'m');
        int l=hipL(),r=hipR();
        int left=byView(beat(16,17,18),beat(20,19,17),beat(15,21,17),beat(16,17,20),beat(16,17,18),beat(1,5,9));
        int right=byView(beat(45,46,47),beat(44,45,47),beat(43,40,41),beat(46,44,42),beat(45,46,47),beat(32,32,32));
        int rise=byView(beat(-2,0,2),beat(-2,0,2),beat(-2,0,2),beat(2,0,-2),beat(-2,0,2),-2);
        int length=ROYAL?89:87;
        for(int y=56;y<=length+3;y++){
            int t=Math.max(0,y-60);
            int a=tween(l,left,t,length-60),b=tween(r,right,t,length-60);
            int seam=tween(l+5,beat(left+7,left+9,left+10),t,length-60);
            int mid=tween((l+r)/2,beat(left+10,(left+right)/2,right-10),t,length-60);
            for(int x=a;x<=b;x++){
                int u=x-a,width=b-a;
                int end=length+tween(-rise,rise,u,width);
                if(y>end)continue;
                String ramp="1234567776554435678876544321";
                int shade=u*(ramp.length()-1)/width;
                char c=ramp.charAt(shade);
                int fold=x-mid;
                if(fold>=-2&&fold<=1)c="4325".charAt(fold+2);
                if(d<=1){
                    int edge=reverse?a+b-seam:seam;
                    if(x==edge||x==edge+1)c=x==edge?'2':'7';
                }
                if(ROYAL){
                    // Paired outer panels leave a wedge of the underrobe exposed.
                    int center=byView(32,36,0,0,0,0);
                    int opening=beat((left+right)/2-3,(left+right)/2,(left+right)/2+3)+(d==1?5:0);
                    int t0=Math.max(y-59,0);
                    int dl=tween(center,opening-8,t0,length-59);
                    int dr=tween(center,opening+8,t0,length-59);
                    int inset=Math.max(dl-x,x-dr);
                    if(d<=1&&inset<=2)c=inset==2?'b':inset==1?'d':inset==0?'u':inset==-1?'t':'m';
                    else if((d==2||d==5)&&x>=b-2)c="dut".charAt(b-x);
                    if(end-y<=6)c=end-y==6?'c':end-y==5?'e':end-y<2?'g':(u%6==2?'c':'t');
                    if(end==y)c='l';
                }else{
                    if(end-y==3)c='2';
                    if(end-y==2)c='i';
                    if(end-y==1)c='h';
                    if(end==y)c='1';
                }
                put(x,y,c);
            }
        }
        if(!ROYAL)embroidery(left,r,right,rise,length);
    }

    // Only the front of the wearer's right panel is embroidered. Keep
    // the far panel plain when the left profile turns towards the camera.
    private void embroidery(int left,int hip,int right,int rise,int length){
        if(d==3||d==4)return;
        if(d==0||(d==1&&!reverse)){
            int flower=left+(d==0?6:9),h=78-rise;
            for(int k=0;k<9;k++)put(flower+k/2,h-k,'c');
            blossom(flower,h);
            blossom(flower+4,h-8);
            stamp(flower+1,h-5,".k.","ijj",".i.");
            return;
        }

        // The lower blossom turns around the front edge. Draw only the
        // exposed petals inside the moving silhouette, one row at a time.
        // Both combat facings share a single mirrored sheet. Show just
        // the tips at the front fold, as in the far-side walking profile.
        String[] petals;
        if(d==5||reverse&&d==2){
            petals=new String[]{".","i","j",".",".",".","i",".",".","j","k","i","."};
        }else if(d==1){
            petals=new String[]{
                "....k.","..jki.","...id.","..jkj.","...i..","....c.",
                "....k.","...jij","....i.","....c.",".....k","....ji",
                ".....d","....jk",".....i"
            };
        }else{
            petals=new String[]{
                "...i","..jk","...d","..ij","...c","..jk","...i","..c.",
                "..k.",".jki","..id",".jkj","..i."
            };
        }
        int top=68+rise;
        for(int i=0;i<petals.length;i++){
            int y=top+i;
            int edge=tween(hip,right,y-60,length-60);
            String row=petals[i];
            stamp(edge-row.length(),y,row);
        }
    }
    private void combatSandals() {
        int x=beat(0,3,7);
        for(int y=84;y<=100;y++)for(int u=0;u<w;u++)if(fit.legs[y*w+u])
            put(u,y,y<88?'m':y<93?'h':y<96?'b':'a');
        stamp(x,88,".nhiiihhg","hiiijhhgg","bjjiijhhga","bcjjjiihhgba","abjjjjibbiiha",
              "aacjjibbiijhba","aabcjbbiihijba",".aacccccccccba","..aabbbbbbbbaa","...aaaaaaaaaa");
        stamp(20,88,".lmmpppnnml",".hiijjjihg",".hiijjjihg",".hiijjjihg","aiiijjjihba",
              "ajjjjjihbbcca","ajjjjjibbihhba","ajjjjibbjjjiba","acccccccccccba",".abbbbbbbbbbaa",
              "..aaaaaaaaaaaa","...aaaaaaaaaa");
    }
    private BufferedImage walkingSandals(){
        CitizenArt donor=phase==0?new CitizenArt(0):new CitizenWalk(0);
        donor.draw(3*d+phase,2);
        // The exposed edges of the rear passing ankle belong to the
        // footwear, including when the long wrap is worn on its own.
        if(d==4&&phase==1){
            donor.pixels.setRGB(21,90,0xff000000|RGB[INK.indexOf('m')]);
            donor.pixels.setRGB(42,90,0xff000000|RGB[INK.indexOf('m')]);
        }
        return donor.pixels;
    }
    BufferedImage paint(int piece){
        if(piece==0)head();
        if(piece==1)top();
        if(piece==2)wrap();
        if(piece==3){
            if(d==5)combatSandals();
            BufferedImage shoe=d==5?img:walkingSandals();
            for(int y=0;y<102;y++)for(int x=0;x<w;x++){
                int rgb=shoe.getRGB(x,y);
                if(rgb==0)continue;
                int red=(rgb>>16)&255,green=(rgb>>8)&255,blue=rgb&255;
                if(red>green&&green>blue&&blue<100)
                    put(x,y,red>166?'9':red>104?'6':'3');
                else img.setRGB(x,y,rgb);
            }
        }
        return img;
    }
}
