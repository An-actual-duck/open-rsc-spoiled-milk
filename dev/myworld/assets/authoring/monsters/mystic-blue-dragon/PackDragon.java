import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Pack native RGBA exports. The runtime expects idle first, then the two contacts. */
public class PackDragon {
    public static void main(String[] args) throws Exception {
        String[] names = {"front", "front-diagonal", "side", "rear-diagonal", "back", "attack", "cast"};
        int[] walk = {1, 0, 2};
        BufferedImage sheet = new BufferedImage(5*226 + 2*335, 3*163, BufferedImage.TYPE_INT_ARGB);
        int x = 0;
        for (int column = 0; column < names.length; column++) {
            int width = column < 5 ? 226 : 335;
            for (int row = 0; row < 3; row++) {
                int frame = column < 5 ? walk[row] : column == 5 ? row : row + 1;
                File file = new File(args[0], names[column] + "-" + frame + ".png");
                BufferedImage source = ImageIO.read(file);
                if (source.getWidth() != width || source.getHeight() != 163) throw new IllegalArgumentException(file.toString());
                sheet.setRGB(x, row*163, width, 163, source.getRGB(0,0,width,163,null,0,width), 0, width);
            }
            x += width;
        }
        ImageIO.write(sheet, "png", new File(args[1]));
    }
}
