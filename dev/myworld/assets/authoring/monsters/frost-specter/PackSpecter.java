import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Pack approved RGBA frame exports at native scale. No interpolation or palette changes. */
public class PackSpecter {
    public static void main(String[] args) throws Exception {
        String[] directions = {"front","front-right","right","rear-right","back"};
        BufferedImage sheet = new BufferedImage(736, 390, BufferedImage.TYPE_INT_ARGB);
        for (int i=0; i<24; i++) {
            int row = i%3, col = i/3;
            String name = i<15 ? directions[col]+"-"+row : i<18 ? "swing-"+(row+1) : "cast-"+Math.min(5,i-17);
            BufferedImage frame = ImageIO.read(new File(args[0],name+".png"));
            int x = i<15 ? col*72 : i<18 ? 360 : 536+100*(col-6);
            int y = row*130 + (i<15 ? 28 : i<18 ? 0 : 26);
            int w = frame.getWidth(), h = frame.getHeight();
            if (w != (i<15 ? 72 : i<18 ? 176 : 100) || h != (i<15 ? 96 : i<18 ? 130 : 100))
                throw new IllegalArgumentException(name);
            sheet.setRGB(x,y,w,h,frame.getRGB(0,0,w,h,null,0,w),0,w);
        }
        ImageIO.write(sheet,"png",new File(args[1]));
    }
}
