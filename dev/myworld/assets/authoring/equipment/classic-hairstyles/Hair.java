package orsc;

import orsc.graphics.two.SpriteArchive.Frame;
import orsc.graphics.two.SpriteArchive.Entry;
import com.openrsc.client.entityhandling.defs.extras.AnimationDef;

/** Native pixel recipes. All coordinates are on the original walk canvas.
 * The recorded skull offsets carry the side pose through all combat keys. */
final class Hair {
    static final String[] STYLES={"Bob","Twin braids","Waves","Low tie","Crop","Curls","Side part","Trimmed beard"};
    private static final int[] INK={0x525252,0x737373,0x999999,0xbdbdbd,0xdedede};
    // Bottom row of each lock across the forehead and temples, left to right.
    private static final int[][] FRONT={
        {23,24,23,15,14,14,15,15,15,15,14,15,15,23,24,23},
        {21,19,16,14,13,13,12,11,11,12,13,13,14,16,19,21},
        {23,25,19,16,15,14,14,13,12,11,12,13,15,18,24,23},
        {17,16,14,13,12,12,13,14,14,15,15,16,15,15,16,17},
        {15,14,13,12,12,12,12,12,12,12,12,12,12,13,14,15},
        {18,17,14,14,15,14,13,15,15,13,14,14,15,14,17,18},
        {19,16,14,13,12,13,14,15,15,16,15,14,13,14,16,19},
        {18,15,13,12,11,11,12,13,13,12,11,11,12,13,15,18}
    };
    private static final int[][] DIAGONAL={
        {23,24,24,24,24,24,22,16,15,14,15,15,15,14,14,15,18},
        {23,22,21,20,19,17,15,14,14,13,12,11,11,12,13,14,16},
        {23,24,26,24,24,23,19,16,15,14,14,13,12,11,12,14,16},
        {21,21,20,19,18,16,15,14,13,12,12,13,14,15,16,15,15},
        {18,18,17,16,15,14,13,13,12,12,12,12,12,12,12,13,14},
        {19,21,19,18,18,17,14,15,14,14,15,14,13,15,15,14,15},
        {20,20,19,18,18,16,15,14,13,12,13,14,15,16,15,14,13},
        {18,18,17,16,15,13,12,12,11,11,12,12,13,12,12,12,13}
    };
    private static final int[][] SIDE={
        {23,24,24,24,24,24,24,23,22,15,15,15,14,15},
        {22,22,21,20,19,19,18,17,15,14,13,13,12,12},
        {25,25,26,27,26,26,24,22,20,16,15,14,13,12},
        {22,22,21,20,18,17,16,14,14,13,13,13,14,14},
        {18,18,17,16,15,14,14,13,13,13,12,12,12,12},
        {20,21,20,18,19,17,17,18,15,14,14,15,14,14},
        {21,20,19,18,16,15,16,16,14,13,13,13,14,14},
        {18,17,16,15,14,14,14,14,14,13,12,12,12,12}
    };
    final int style,dir,shift;
    final Frame result;
    Hair(Frame base,int index,int type) {
        style=type;
        dir=index>=15?2:index/3;
        shift=index>=15?base.getOffsetX()-23:0;
        result=new Frame(base.getBoundWidth(),base.getBoundHeight(),false,0,0,base.getBoundWidth(),base.getBoundHeight());
        for(int y=0;y<base.getHeight();y++)for(int x=0;x<base.getWidth();x++){
            int color=base.getPixels()[y*base.getWidth()+x];
            if(color==0)continue;
            int u=x+base.getOffsetX()-shift,v=y+base.getOffsetY();
            put(u,v,v<=bottom(u)?tone(u,v):color);
        }
        if(style==0)bob();
        if(style==1)braids();
        if(style==2)waves();
        if(style==3)tail();
        if(style==7)beard();
    }
    private int bottom(int x){
        if(dir==0)return FRONT[style][x-24];
        if(dir==1)return DIAGONAL[style][x-22];
        if(dir==2)return x>=37?0:SIDE[style][x-23];
        int u=dir==4?x-25:x-23;
        if(dir==3 && u>=12)return u==12?SIDE[style][5]:u==13?14:0;
        int row=new int[]{24,22,28,22,19,21,21,18}[style];
        if(style==5)return row-new int[]{3,1,1,2,0,0,1,1,2,1,0,1,2,3}[u];
        return row-(u==0||u>=13?2:u<3||u>10?1:0);
    }
    private void put(int x,int y,int color){result.getPixels()[y*result.getWidth()+x+shift]=color;}
    private void ink(int x,int y,int n){put(x,y,INK[n]);}
    private int tone(int x,int y){
        int v=y-9;
        int u=x-(dir==0||dir==4?32:30);
        int z=2;
        switch(style){
            case 0: // straight, broken horizontal sheen
                z=(x%4==0?1:2)+(y==12||y==13&&x%3!=0?1:0);
                if(y>16)z+=x%5==2?1:0;
                break;
            case 1: // comb down and away from a central part
                int center=dir==1?33:dir==3?27:31;
                int a=Math.abs(x-center);
                z=(a+y*2)%7<2?1:2;
                if(x==center&&v<7&&dir!=2)z=0;
                else if(a>1&&a<6&&v<6&&z==2)z=3;
                break;
            case 2: // locks change course part way down
                z=waveShade(x,y);
                break;
            case 3: // swept to the nape
                int line=dir==4?Math.abs(u)+2*v:dir==3?Math.abs(u+4)+v*2:u+2*v;
                z=Math.floorMod(line,7)<2?1:2;
                if(z==2&&v<5&&Math.abs(u)<5)z=3;
                break;
            case 4: // cropped close at the sides
                z=v<3?3:v<5?2:1;
                if((x+3*v)%5==1)z--;
                break;
            case 5: // dark, staggered pockets between curls
                String[] curls={
                    "1232132212321123","2122012122113212","1023311133211210",
                    "3212213122112331","2110132211031221","1232111023210112",
                    "1321123312111332","2103122311232211","1222111012132102",
                    "2111233112111232","2311221033221211","1213012112110112",
                    "0122111121121210"};
                z=curls[Math.min(12,v)].charAt((x-22)%16)-'0';
                break;
            case 6: // off-centre part
                z=Math.floorMod(u-v*2,8)<2?1:2;
                if(v<5&&Math.abs(u)<4&&z==2)z=3;
                if((dir==0||dir==1)&&v<4&&x==(dir==0?28:30)+v/3)z=0;
                break;
            case 7:
                z=Math.floorMod(x+v,4)==0?2:3;
                if(v>3)z--;
        }
        if(style!=5 && y>=11 && style!=0 && (x*7+y*13+x*y)%9<2)z+=z<2?1:-1;
        if(Math.abs(u)>5||y>=20)z--;
        if(y==bottom(x)&&style!=4)z--;
        return INK[Math.max(0,z)];
    }
    private int waveShade(int x,int y){
        int s=new int[]{0,1,1,0,-1,-1}[y%6];
        return new int[]{1,2,3,3,2}[Math.floorMod(x+s,5)];
    }
    private void bob(){
        for(int y=16;y<=24;y++){
            int end=y>=23?1:0;
            if(dir==0){
                for(int x=24;x<=26-end;x++){
                    if(y==24&&x==24)continue;
                    int tone=y==23?0:x==25?2:1;
                    ink(x,y,tone);ink(63-x,y,tone);
                }
            }else{
                int left=new int[]{0,22,23,23,25}[dir],right=new int[]{0,28,31,35,38}[dir];
                for(int x=left;x<=right;x++)if(y>18||dir==4){
                    if(y==24&&(x==left||x==right))continue;
                    ink(x,y,x==left||x==right||y==24?0:x%4==1?2:1);
                }
            }
        }
    }
    // A diagonal stitch, a narrow binding and a short loose brush at each end.
    private void braid(int x,int y,int side,int length){
        for(int j=0;j<length;j++){
            int xx=x+(j>=3?side:0)+(j%4==2?1:0);
            int[] row=new int[][]{{1,3,2,0},{0,2,3,1},{1,3,2,0},{2,2,1,0}}[j%4];
            for(int i=0;i<4;i++)ink(xx+i,y+j,row[i]);
        }
        x+=side;y+=length;
        for(int i=0;i<4;i++)put(x+i,y,i==1?0xfac767:0xb66c26);
        for(int j=1;j<4;j++)for(int i=0;i<4;i++)if(j<3||i==1||i==2)ink(x+i,y+j,i==1?2:1);
    }
    private void braids(){
        switch(dir){
            case 0:braid(24,20,-1,10);braid(36,20,1,10);break;
            case 1:braid(23,20,-1,10);break;
            case 2:braid(24,20,-1,10);break;
            case 3:braid(23,20,0,10);braid(33,21,0,9);break;
            case 4:braid(25,20,0,10);braid(35,20,0,10);break;
        }
    }
    private void waves(){
        for(int y=18;y<=30;y++){
            int k=y-18, drift=new int[]{0,0,0,0,0,0,1,1,1,1,2,1,0}[k];
            int left=new int[]{24,22,23,23,25}[dir]-drift;
            int right=new int[]{26,27,29,35,38}[dir]+(dir>=3?drift:0);
            if(dir==2)right-=k/4;
            if(dir==1)right-=k/5;
            for(int x=left;x<=right;x++){
                if(k>9 && k+Math.floorMod(x,4)>13)continue;
                int v=waveShade(x,y)-(x==left||x==right||k>9?1:0);
                ink(x,y,v);
                if(dir==0)ink(63-x,y,v);
            }
        }
    }
    private void tail(){
        if(dir==0)return;
        int x=new int[]{0,24,24,26,32}[dir];
        int y=21;
        for(int i=-2;i<=2;i++)put(x+i,y,i==0?0xe9894a:0x9f3722);
        for(int j=1;j<14;j++){
            int w=j<=2?2:j<=8?3:j<=11?2:1;
            int mid=x-(dir==4?0:j/4)+(j==13?1:0);
            for(int i=-w;i<=w;i++)ink(mid+i,y+j,i==-w||i==w?0:i==-1?3:i==1?1:2);
        }
    }
    private void beard(){
        if(dir>=3)return;
        // The Classic mouth sits at y=23 in front, but y=21 in profile.
        String[][] jaw={
            {"1............1","21..........12","12..........21",
             "121........121",".22........21.",".1211....1121.",
             "..231....132..","...222112221..","....132231....",".....1111....."},
            {"11............","12............","121...........",
             ".22...........",".121..........","..2311......12",
             "...22221....12","....122221221.","......122321..","........111..."},
            {"11...........","121..........","122..........",
             ".221.........",".1321........","..2221111....",
             "...1322222112","....11222221.",".......1111.."}
        };
        int x0=dir==0?25:24;
        int y0=dir==2?16:18;
        int maxX=dir==0?39:dir==1?38:36;
        String[] rows=jaw[dir];
        for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++){
            char c=rows[j].charAt(i);
            if(c!='.'&&x0+i<=maxX)ink(x0+i,y0+j,c-'0');
        }
    }
    static int register(ShopkeeperFitting fit,int style){
        Entry base=fit.surface.spriteTree.get("player").get("head4");
        String key="hairtest"+style;
        Entry e=new Entry(key,base.getType(),base.getLayer(),18);
        for(int i=0;i<18;i++)e.getFrames()[i]=new Hair(base.getFrames()[i],i,style).result;
        fit.surface.spriteTree.get("player").put(key,e);
        fit.defs.add(new AnimationDef(key,"player",1,13,true,false,0));
        return fit.defs.size();
    }
}
