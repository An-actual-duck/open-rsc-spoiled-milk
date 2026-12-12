import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Native inventory art. Run from Core with the inventory-ground directory as argument. */
public class FiendItems {
    static final int[] ice = {0x11182b,0x132e47,0x174566,0x216f91,0x32a9c1,0x75dced,0xc0f7ff,0xf4ffff};
    static BufferedImage image;
    static Graphics2D g;
    static void start() {
        image = new BufferedImage(48,32,BufferedImage.TYPE_INT_ARGB);
        g = image.createGraphics();
    }
    static void color(int c) {g.setColor(new Color(c < 8 ? ice[c] : c));}
    static void p(int c, int... xy) {
        color(c);
        Polygon shape = new Polygon();
        for(int i=0;i<xy.length;i+=2) shape.addPoint(xy[i],xy[i+1]);
        g.fillPolygon(shape); g.drawPolygon(shape);
    }
    static void r(int c,int x,int y,int w,int h){color(c);g.fillRect(x,y,w,h);}
    static void save(String root,String name) throws Exception {
        g.dispose();
        ImageIO.write(image,"png",new File(root,name+".png"));
    }
    public static void main(String[] args) throws Exception {
        String root=args[0];
        start();
        // A hook of glacial horn with a ridged root.
        p(0,7,26,10,17,16,10,24,6,33,5,38,7,40,12,38,17,34,19,28,17,21,17,14,21);
        p(3,9,23,12,16,18,10,27,7,33,7,29,13,31,16,22,15,15,19);
        p(5,10,21,14,14,21,9,29,7,26,11,19,13);
        p(7,12,18,17,12,25,8,19,12);
        p(4,14,20,22,14,27,13,25,15,21,15);
        p(1,34,7,38,9,39,13,35,17,31,15,30,12);
        p(4,34,7,37,8,34,10,31,14,31,11);
        p(2,38,11,38,14,35,16,33,15);
        r(6,33,8,2,1);r(7,26,8,2,1);
        save(root,"resources/fiend-talon");
        start();
        // Same items:69 mask and tint calculation as slayer-items/recolor-hide-leathers.cjs.
        BufferedImage hide = ImageIO.read(new File(
            "dev/myworld/assets/authoring/slayer-items/hide-leather-bases/hide-leather.png"));
        int tint = ice[5];
        for (int y = 0; y < 32; y++) for (int x = 0; x < 48; x++) {
            int pixel = hide.getRGB(x, y);
            int value = pixel & 255;
            if ((pixel >>> 24) != 0 && (pixel & 0xffffff) == value * 0x010101) {
                pixel &= 0xff000000;
                for (int shift = 0; shift <= 16; shift += 8)
                    pixel |= (value * ((tint >>> shift) & 255) >> 8) << shift;
            }
            image.setRGB(x, y, pixel);
        }
        save(root,"resources/ice-fiend-hide");
        start();
        // Ceramic mug, cocoa, two marshmallows and wisps of steam.
        p(0x49252b,30,14,35,13,38,15,38,20,35,24,30,25);
        p(0xdf6331,31,15,35,14,37,16,37,20,34,23,30,24);
        g.setComposite(AlphaComposite.Clear);
        p(0,31,17,35,16,35,20,32,22);
        g.setComposite(AlphaComposite.SrcOver);
        p(0x402235,10,13,13,11,28,11,32,13,31,25,28,29,14,29,11,25);
        p(0xa63b28,11,14,31,14,30,24,27,28,15,28,12,24);
        p(0xe96832,12,15,26,15,25,27,16,27,13,24);
        r(0xff9951,14,16,4,9);r(0xffcf78,14,16,1,7);
        p(0xffdc93,11,13,15,11,27,11,31,13,27,16,15,16);
        p(0x532631,13,13,17,12,27,12,29,13,26,15,16,15);
        r(0x904226,17,14,8,1);r(0xfff5d0,16,12,4,2);r(0xfff5d0,23,13,3,2);
        r(0xffdb93,19,21,5,1);r(0xffdb93,21,19,1,5);
        for(int x:new int[]{16,22,27}){
            int y=x==22?1:4;
            p(6,x,10,x+1,8,x-1,6,x-1,y+1,x+1,y,x,5,x+2,8);
        }
        save(root,"resources/hot-cocoa");
        start();
        // A single open-backed gauntlet, four raking fingers and a short thumb.
        p(0,4,19,10,17,16,10,23,9,34,17,34,21,26,25,17,26,13,30);
        p(2,6,20,13,17,17,12,23,11,32,18,32,21,24,24,15,24,13,28);
        p(3,9,19,18,12,23,11,26,14,19,21,13,22);
        p(4,13,18,19,12,24,11,20,14,17,18);
        p(1,5,19,10,16,19,25,13,29);
        p(4,6,19,10,17,15,22,12,25);
        p(6,7,19,10,17,13,20,10,19);
        r(5,13,26,2,1);
        for(int i=0;i<4;i++){
            int x=18+i*4,y=9+i*3;
            int reach=i==3?11:i==0?12:14;
            p(0,x-1,y+3,x+2,y-1,x+reach-4,y-6,x+reach,y-6,x+reach-6,y,x+3,y+5);
            p(3,x,y+3,x+3,y,x+reach-4,y-5,x+reach-2,y-5,x+reach-7,y,x+3,y+4);
            p(5,x+2,y+1,x+reach-5,y-4,x+reach-2,y-5,x+6,y);
            p(7,x+4,y-1,x+reach-4,y-5,x+reach-3,y-5);
            r(1,x+1,y+2,3,1);r(5,x+1,y+1,2,1);
        }
        p(0,18,23,24,19,29,21,39,19,35,24,23,27);
        p(3,20,23,24,20,30,22,36,21,32,24,24,25);
        p(6,25,22,30,22,37,20,30,23);
        save(root,"armor/ice-fiend-claw");
    }
}
