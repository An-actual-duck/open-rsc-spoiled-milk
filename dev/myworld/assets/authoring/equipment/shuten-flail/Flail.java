import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Hand-registered weapons on native canvases. No transforms of existing sprites. */
class Flail {
    // Fist exit, upper eye, weight centre. Registration from the greatsword.
    static final int[][] poses = {
        {19,55,18,39,10,65}, {19,55,24,39,11,63}, {18,53,25,38,14,62},
        hang(23,57,34,45), hang(25,57,35,44), hang(28,56,37,42),
        hang(34,56,45,44), hang(37,55,47,42), hang(39,55,48,41),
        {46,55,51,39,53,66}, {51,52,51,35,53,62}, {51,50,46,34,53,60},
        {46,56,39,41,51,65}, {46,55,41,39,52,63}, {45,51,45,34,53,60},
        {17,32,11,17,10,43}, {37,35,46,20,37,10}, {47,41,59,35,74,25}
    };
    // Keep the weight directly below the eye during the side and front-diagonal carry.
    static int[] hang(int x, int y, int eyeX, int eyeY) {
        return new int[]{x, y, eyeX, eyeY, eyeX, eyeY + 27};
    }
    final BufferedImage image;
    final Graphics2D g;
    static final int DARK=0x211c29, IRON=0x454255, LIT=0x7d8092, EDGE=0xbabecd,
        GOLD=0xd99127, LIGHT=0xffd468, RED=0x943322;
    Flail(int w,int h) {
        image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
    }
    void line(int c,int x,int y,int X,int Y,int width) {
        g.setColor(new Color(c));
        g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawLine(x,y,X,Y);
    }
    void oval(int c,int x,int y,int r) {
        g.setColor(new Color(c));g.fillOval(x-r,y-r,2*r+1,2*r+1);
    }
    static int px(double x){return (int)round(x);}
    void head(int x,int y,int radius) {
        oval(DARK,x,y,radius-2);
        oval(IRON,x,y-1,radius-3);
        oval(LIT,x-1,y-2,radius-5);
        oval(IRON,x+1,y,radius-5);
        for(int i=0;i<8;i++) {
            double a=PI*i/4,dx=cos(a),dy=sin(a);
            int u=x+px(dx*radius),v=y+px(dy*radius);
            int bx=x+px(dx*(radius-4)),by=y+px(dy*(radius-4));
            int m=px(1.6*dy),n=px(1.6*dx);
            g.setColor(new Color(DARK));
            g.fillPolygon(new int[]{bx+m,u,bx-m},new int[]{by-n,v,by+n},3);
            line(DARK,bx,by,u,v,1);
            line(i>3||i==0?EDGE:LIT,bx-1,by-1,u-px(dx),v-px(dy),1);
        }
        oval(DARK,x,y,2);oval(LIT,x,y,1);
        line(EDGE,x-1,y-1,x,y-1,1);
    }
    void chain(int x,int y,int u,int v,int count,double sag) {
        int a=x,b=y;
        for(int i=1;i<=count;i++){
            double t=(double)i/count;
            int c=px(x+(u-x)*t),d=px(y+(v-y)*t+sag*4*t*(1-t));
            line(DARK,a,b,c,d,i%2==0?2:4);
            line(i%2==0?LIT:EDGE,a-1,b,c-1,d,1);
            if(i%2!=0) line(IRON,a+1,b,c+1,d,1);
            a=c;b=d;
        }
    }
    void draw(int[] p,boolean icon){
        int x=p[0],y=p[1],a=p[2],b=p[3],u=p[4],v=p[5];
        double len=hypot(x-a,y-b),dx=(x-a)/len,dy=(y-b)/len;
        int endX=x+px(dx*13),endY=y+px(dy*13);
        int startX=x+px(dx*6),startY=y+px(dy*6);
        if(!icon){
            line(DARK,startX,startY,endX,endY,4);
            line(RED,startX,startY,endX,endY,2);
            oval(GOLD,endX,endY,2);
            line(LIGHT,endX-1,endY-1,endX,endY-1,1);
        }
        line(DARK,x,y,a,b,5);line(RED,x,y,a,b,3);
        line(0xd25b2e,x-1,y,a-1,b,1);
        for(int k:new int[]{0,3,px(len)-2}){
            int i=x-px(dx*k),j=y-px(dy*k);
            line(GOLD,i-px(dy*2),j+px(dx*2),i+px(dy*2),j-px(dx*2),2);
            line(LIGHT,i-1,j,i,j,1);
        }
        oval(DARK,a,b,3);oval(GOLD,a,b,2);oval(DARK,a,b,1);
        chain(a,b,u,v,icon?4:hypot(u-a,v-b)<20?5:7,icon?1:u<a-20?2:0);
        head(u,v,icon?7:9);
    }
    void save(File file)throws Exception{g.dispose();ImageIO.write(image,"png",file);}
    public static void main(String[] args)throws Exception{
        File out=new File(args[0]),gear=new File(out,"numbered");
        gear.mkdirs();
        for(int i=0;i<18;i++){
            Flail f=new Flail(i<15?64:84,102);
            f.draw(poses[i],false);f.save(new File(gear,String.format("%02d.png",i)));
        }
        Flail icon=new Flail(48,32);icon.draw(new int[]{6,25,22,8,35,17},true);
        icon.save(new File(out,"shuten-flail.png"));
    }
}
