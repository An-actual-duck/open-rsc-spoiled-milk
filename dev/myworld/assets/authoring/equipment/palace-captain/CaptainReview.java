package orsc;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import orsc.enumerations.ORSCharacterDirection;

/** Fit the independent slot-5 layer with the existing armor and standard sword. */
public final class CaptainReview {
    static final int LACQUER = 0x94acbe;
    static final int[] VIEWS = {0,1,2,3,4,8};
    static void pose(SamuraiFitting f, int d, int step) throws Exception {
        if (d >= 8) f.combatPose(step, d == 9);
        else {
            f.actor.direction = ORSCharacterDirection.values()[d];
            f.actor.stepFrame = step*6;
        }
    }
    static void validate(SamuraiFitting f, Path folder) throws Exception {
        f.combatReview(folder);
        f.register(folder,LACQUER);
        int[] actual = f.gear.clone();
        f.register(folder,0xff0000);
        int[] tagged = f.gear.clone();
        for(int d=0;d<10;d++) for(int step=0;step<3;step++) {
            pose(f,d,step);
            f.sheet(folder,d,step,actual,tagged);
        }
        System.out.println("PASS eye position, body coverage, lacing, removable pieces and combat on both sides");
    }
    static void run(Path out) throws Exception {
        SamuraiFitting f = new SamuraiFitting(java.nio.file.Paths.get("").toAbsolutePath());
        if (!Boolean.getBoolean("quick")) validate(f,out.resolve("captain"));
        BufferedImage board = new BufferedImage((5*72+144)*3,2*110*3,BufferedImage.TYPE_INT_RGB);
        for(int outfit=0;outfit<2;outfit++) {
            Path dir = out.resolve(outfit==0?"standard":"captain");
            f.register(dir,LACQUER);
            for(int d=0;d<10;d++) for(int step=0;step<3;step++) {
                pose(f,d,step);
                f.dress(0,1,1,31);
                BufferedImage actor = f.capture(d<8?96:144,true);
                ImageIO.write(actor,"png",dir.resolve("view-"+d+"-"+step+".png").toFile());
                int col = Arrays.binarySearch(VIEWS,d);
                if(col<0 || step!=(d==8?2:0)) continue;
                int w = actor.getWidth(), cell = d == 8 ? 144 : 72;
                for(int y=0;y<110;y++) for(int x=0;x<cell;x++) {
                    int rgba = y<4 || y>=106 ? 0 : actor.getRGB(x+(w-cell)/2,y-4);
                    int color = (rgba>>>24)==0 ? ((col+outfit)%2==0?0x778275:0x868e7f) : rgba;
                    for(int u=0;u<3;u++) for(int v=0;v<3;v++)
                        board.setRGB((col*72+x)*3+u,(outfit*110+y)*3+v,color);
                }
            }
        }
        ImageIO.write(board,"png",out.resolve("comparison.png").toFile());
    }
    public static void main(String[] args) {
        try { run(java.nio.file.Paths.get(args[0])); }
        catch(Throwable error) { error.printStackTrace(); System.exit(1); }
        System.exit(0);
    }
}
