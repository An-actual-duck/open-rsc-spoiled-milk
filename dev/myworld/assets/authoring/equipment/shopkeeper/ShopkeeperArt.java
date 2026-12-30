package orsc;

import java.awt.image.BufferedImage;

/** Classic clothing inks. The sole variable channel on each piece is its grey ramp. */
final class ShopkeeperArt {
    static final String[] PIECES={"headband","jacket","apron","sandals"};
    // Head towel, jacket, apron, shoes. Use shared fixed cloth and rope details.
    static final int[][] DYES={
        {0xfff1c8,0x6ba6be,0x344886,0xffffff},
        {0xffe3b4,0xcd714c,0x4a3635,0xffffff},
        {0xffefcb,0x83a861,0x265951,0xffffff},
        {0xf8dda9,0xe5be85,0x943d3b,0xffffff}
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
    static final String INK="0123456789abcdeghijklmnpqst";
    static final int[] RGB={
        0x1b1b1b,0x343434,0x4b4b4b,0x626262,0x7d7d7d,0x949494,0xacacac,0xc9c9c9,0xe2e2e2,0xf8f8f8,
        0x36201c,0x845536,0xc58849,0xeeb867,0xffdaa1, // rope
        0x514439,0x8e7961,0xbba98d,0xe1d4b5,0xfaf1d8, // undyed linen
        0x191925,0x282733,0x393641,0x504b51,0x655d5b, // trousers
        0x952e1d,0xd44e2d
    };
    ShopkeeperArt(Fit fit,int d,int phase,boolean reverse){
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
    private void headband(){
        int x=byView(32,30,30,30,32,beat(15,20,26));
        int l=x-8, r=x+byView(7,7,6,6,7,6);
        // Leave eyes and eyebrows visible. A dark fold tucks under the pale band.
        band(l+2,12,r-1,"36788888754");
        band(l+1,13,r,"689999998765");
        band(l,14,r,"578887777654");
        band(l,15,r,"234566665432");
        if(d==0||d==1){
            int center=x+(d==1?4:0);
            stamp(center-1,13,".s.","sts",".s.");
        }
        if(d==0)return;
        // The tails of the knot sit behind the skull in front views.
        int knot=d==4?x-2:d==3?x-6:l-1;
        stamp(knot,14,".55.","4783","2632",".32.");
        int delta=beat(-1,0,1);
        if(d==1) {
            stamp(knot-1,16,"46","63","2.");
        } else if(d==4||d==3) {
            edge(knot,17,knot-3+delta,22,"574");
            edge(knot+2,17,knot+4+delta,20,"463");
            stamp(knot-3+delta,23,"43","2.");
        } else {
            edge(knot,17,knot-4,20+delta,"573");
            edge(knot+1,17,knot-1,23,"462");
            stamp(knot-1,24,"32");
        }
    }

    private void jacket(){
        int start=byView(25,25,24,24,25,24);
        int l=byView(21,22,23,20,21,beat(8,12,16));
        int r=byView(42,42,37,41,42,beat(22,25,29));
        // Slightly loose through the shoulders, tucked in at the waist.
        for(int y=start;y<=60;y++){
            int left=l,right=r;
            if(y<36){
                left=byView(22,23,26,22,22,beat(11,16,22));
                right=byView(41,38,34,36,41,beat(18,23,29));
                left=tween(left,l,y-start,36-start);
                right=tween(right,r,y-start,36-start);
            }
            band(left,y,right,"123456788887766554321");
            for(int x=0;x<w;x++)if(fit.shirt[y*w+x] && (x<left||x>right))
                put(x,y,x<left?'3':'2');
        }
        if(d<=1){
            int neck=d==0?32:33;
            for(int t=0;t<10;t++){
                int a=neck-6+t/2, b=neck+5-t/2;
                band(a,25+t,b,"hijjjkih");
            }
            for(int i=0;i<2;i++){
                boolean left=reverse?i==1:i==0;
                int x=left?neck-10:neck+(d==1?4:5);
                int end=i==0?neck-2:left?r-5:l;
                edge(x,25,end,i==0?36:48,left?"13552":"25631");
            }
            edge(l+1,41,l+6,48,"345");
            edge(r-3,43,r-8,48,"54");
        } else if(d==2||d==5){
            stamp(r-4,start+1,"hiij","36ij","353i2",".3532","..3531","...342");
            edge(r-1,34,r-5,46,"42");
            edge(l+1,39,l+4,47,"345");
        } else {
            int mid=d==4?32:28;
            stamp(mid-7,start,"23456666555432",".134444444431","...12333321",".....1111");
            edge(mid-1,29,mid-2,47,"57");
            edge(l,38,l+6,47,"345");
            edge(r-3,39,r-10,47,"654");
        }

        // Broad folded hem under the waist cord.
        band(l,49,r,"23455665443321");
        for(int y=50;y<=60;y++)band(l,y,r,"1245677765554321");
        band(l,50,r,"013444433221");
        band(l,52,r,"abccddddccba");
        band(l,53,r,"bcdeeddddcb");
        band(l,54,r,"abbcccccbba");
        band(l,55,r,"abbbbbbbaa");
        band(l,56,r,"01233322211");
        for(int y=57;y<=60;y++)band(l,y,r,"1245665543321");
        band(l,60,r,"0123333332210");
        if(d==0||d==1) {
            int knot=d==0?26:reverse?37:28;
            stamp(knot-2,52,".bcb.","cddeb","bcdcb",".aba.",".d.b","bc.c","b..a");
        }
        if(d==4){
            stamp(27,52,".bbccbccbb.","bddecceddcb","bcbbddabbcb",".aabcbaaaa.","..cb..cb.","..db...bc",".cb.....b",".b");
        }
        sleeves();
        if(d==2){
            for(int y=33;y<=42;y++) {
                int x=y<36?39:y<41?38:37;
                band(x-1,y,x,"21");
            }
        }
        // Cutouts let the original forearms pass in front of the apron.
        for(int y=32;y<=62;y++)for(int x=0;x<w;x++){
            int i=y*w+x;
            if(fit.skin[i]&&!fit.shirt[i]){
                if(arm(x,y))put(x,y,'_');
                else if(d==2&&y<43&&x>=36)put(x,y,'2');
            }
        }
    }
    private boolean arm(int x,int y){
        if(d==5)return y>=beat(33,36,36)&&y<54&&(x<beat(22,26,30)||y>=beat(43,39,36));
        if(y<41)return false;
        if(d==2)return (x>=25&&x<=beat(33,35,37)&&y<52)||(x>=beat(26,30,32)&&y<56)||
            (x>=beat(26,31,35)&&y<=60);
        if(d==1)return (x<=beat(24,26,29)||x>=43);
        if(d==3)return x<=20||x>=42;
        return x<=20||x>=43;
    }
    private void rolled(int ax,int ay,int bx,int by,int width,boolean shadow) {
        for(int y=ay;y<=by;y++){
            int x=tween(ax,bx,y-ay,by-ay);
            int len=Math.min(width,4+(y-ay)*2);
            String ink=shadow?"1234554321":"13578876531";
            if(y==by-4)ink="123444321";
            if(y==by-3)ink=shadow?"ghiihg":"hijjkkjih";
            if(y==by-2)ink=shadow?"hiijig":"hijkjjih";
            if(y==by-1)ink=shadow?"ghhhg":"ghiihhg";
            if(y==by)ink="1233221";
            band(x,y,x+len-1,ink);
        }
    }
    private void sleeves(){
        switch(d){
        case 0: case 4:
            rolled(19,27,11,40,10,false);
            rolled(41,27,43,40,10,true);
            // Follow the outside shoulder slope rather than widening at the neck.
            for(int y=27;y<33;y++)for(int x=45+(y-27);x<=52;x++)
                if(!fit.shirt[y*w+x])put(x,y,'_');
            break;
        case 1:
            rolled(19,27,13,40,11,false);
            rolled(39,28,40,40,6,true);
            if(!reverse)edge(37,29,34,35,"42");
            break;
        case 2:
            rolled(24,26,beat(23,23,24),40,10,false);
            break;
        case 3:
            rolled(17,27,15,40,7,true);
            band(15,34,17,"234");
            rolled(37,27,39,40,10,false);
            break;
        case 5:
            rolled(beat(10,14,20),26,beat(7,13,18),beat(35,37,37),10,false);
            break;
        }
    }

    private void trouserLeg(int left,int right,int y,int knee){
        // Keep both edges of the lighting ramp even on a foreshortened leg.
        if(y>=80){
            while(left<=right&&!fit.legs[y*w+left])left++;
            while(right>=left&&!fit.legs[y*w+right])right--;
        }
        int row=y-knee;
        String ramp=row<0?"lnppqqqppnnml":row<2?"mnpppnnml":row==2?"lmnnmll":
            row<7?"mppppnnml":"mppppppnml";
        for(int x=left;x<=right;x++){
            int shade=tween(0,ramp.length()-1,x-left,Math.max(1,right-left));
            put(x,y,ramp.charAt(shade));
        }
    }
    private void trousers(){
        for(int y=56;y<91;y++){
            int l=0,r=w-1;
            while(l<w&&!fit.legs[y*w+l])l++;
            if(l==w)continue;
            while(!fit.legs[y*w+r])r--;
            if(y<=60){
                band(l,y,r,"lmnml");
                continue;
            }
            // Start flush under the jacket, ease out over the thigh and
            // tuck back in at the knee. Preserve the fitted ankle outline.
            if(d==2||d==5){
                if(y<80){
                    int hip=d==2?23:beat(8,12,16);
                    int knee=d==2?beat(21,23,24):hip-2;
                    l=Math.min(l,tween(hip,knee,Math.max(0,y-66),12));
                }
                // In profile the two knees overlap. Separate the calves
                // only where the stride exposes space between them.
                int end=l;
                while(end<r&&(y<80||fit.legs[y*w+end+1]))end++;
                trouserLeg(l,end,y,77);
                if(end<r)trouserLeg(end+1,r,y,77);
                continue;
            }
            // The native silhouette can be continuous down to the ankles.
            // Trace both folds from the hip even before a gap opens up.
            int split,gap=0;
            if(d==0||d==4){
                if(y<80){
                    int t=Math.min(y-61,13);
                    int tuck=y>=78?1:0;
                    l=Math.min(l,tween(21,beat(19,19,20),t,13)+tuck);
                    r=Math.max(r,tween(42,beat(43,44,44),t,13)-tuck);
                }
                gap=y<71?0:y<75?1:y<79?2:beat(3,4,3);
                split=beat(30,30,31);
            }else if(d==3){
                if(y<78)l=Math.min(l,beat(y<70?20:19,20,y<68?20:21));
                split=tween(30,beat(30,30,28),Math.min(y-61,16),16);
                if(phase==0)gap=y<73?0:y<78?1:2;
            }else{
                if(y<78)l=Math.min(l,beat(y<69?22:23,22,21));
                split=tween(32,beat(34,32,31),Math.min(y-61,16),16);
                if(phase==2)gap=y<72?0:y<78?1:3;
            }
            int end=split-(gap+1)/2,start=end+1+gap;
            while(end<split&&fit.legs[y*w+end+1])end++;
            while(start>split+1&&fit.legs[y*w+start-1])start--;
            // Stagger the bindings in the rear diagonal as the legs pass.
            trouserLeg(l,end,y,d==3?beat(77,76,78):77);
            trouserLeg(start,r,y,d==3?beat(77,78,76):77);
        }
    }
    private void apron(){
        trousers();
        // Slot 7 draws above boots. The lower leg stops at the exact top
        // of each fitted sandal, including when the rear foot lifts.
        BufferedImage shoe=d==5?new ShopkeeperArt(fit,d,phase,false).paint(3):walkingSandals();
        for(int y=78;y<102;y++)for(int x=0;x<w;x++){
            if(shoe.getRGB(x,y)!=0)put(x,y,'_');
            else if(fit.legs[y*w+x]&&img.getRGB(x,y)==0)
                put(x,y,fit.legs[y*w+x+1]?'p':'m');
        }
        // Half apron. Side seams end at the hips, leaving just the knot and
        // cords on the back. The cloth follows the leading knee as it lifts.
        if(d==4)return;
        int left=byView(22,25,32,40,0,beat(16,20,24));
        int right=byView(41,42,37,41,0,beat(22,25,29));
        int hemL=byView(beat(19,21,23),beat(25,24,24),beat(34,31,32),beat(42,39,37),0,beat(23,24,25));
        int hemR=byView(beat(40,42,44),beat(43,44,46),beat(43,39,40),beat(44,42,40),0,beat(31,32,33));
        int end=byView(81,80,79,77,0,78);
        int rake=byView(beat(-3,0,3),beat(-2,-2,-3),-1,0,0,-2);
        for(int y=56;y<=end+3;y++){
            int t=Math.min(end-60,Math.max(0,y-60));
            int a=tween(left,hemL,t,end-60),b=tween(right,hemR,t,end-60);
            for(int x=a;x<=b;x++){
                int u=x-a,n=b-a;
                int bottom=end+tween(-rake,rake,u,n)/2;
                if(y>bottom)continue;
                char c="245678888877776665432".charAt(u*21/(n+1));
                if(d==3)c="345".charAt(u%3);
                if(y<61)c='2';
                if(y==bottom-3)c=u<=1||u==n?'h':'j';
                if(y==bottom-1)c=u<=1||u==n?'g':'i';
                if(y==bottom)c='1';
                put(x,y,c);
            }
        }
        if(d==0){
            stamp(beat(26,27,28),64,"....jj....","...jkkj...","..jk..kj..",".jk.jj.kj.",
                  "jk.jkkj.kj","ij.jkkj.ji",".ij.jj.ji.","..ij..ji..","...ijji...","....ii....");
        }else if(d==1){
            stamp(beat(32,32,33),64,"...jj..","..jkkj.",".ij..j.",".j.jj.j","j.jkj.j","j.jkj.j",
                  ".j.jj.j",".ij..j.","..ijji.","...ii..");
        }else if(d==2||d==5){
            edge(right-1,65,hemR-2,72,"ih");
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
        return donor.pixels;
    }
    BufferedImage paint(int piece) {
        if(piece==0)headband();
        if(piece==1)jacket();
        if(piece==2)apron();
        if(piece==3){
            if(d==5)combatSandals();
            else return walkingSandals();
        }
        return img;
    }
}
