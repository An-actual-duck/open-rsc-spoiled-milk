package orsc;

import com.openrsc.client.entityhandling.SlayerMovementPreview;
import com.openrsc.client.model.Sprite;
import orsc.graphics.two.GraphicsController;

/** Cosmetic layers share the actor's scene anchor, depth ordering and zoom.
 * All masks are generated once. No particle state survives the actor. */
final class NpcAtmosphere {
    private static final class Frost {
        static final NpcAtmosphere INSTANCE = new NpcAtmosphere(0x85c6ee, 0xe0f9ff);
    }

    static NpcAtmosphere forNpc(SlayerMovementPreview npc) {
        return npc == SlayerMovementPreview.MYSTIC_BLUE_DRAGON ? Frost.INSTANCE : null;
    }

    private final Sprite[] clouds = new Sprite[3];
    private final Sprite glint;
    private NpcAtmosphere(int blue, int white) {
        for (int i=0; i<clouds.length; i++) {
            int[] pixels = new int[48*14];
            for (int x=0; x<48; x++) {
                double u = (x-23.5)/24;
                double crest = 6.8 + 1.8*Math.sin(x*.24+i*2) + .8*Math.cos(x*.49-i);
                double span = (1-u*u)*(4.1+1.3*Math.cos(x*.34+i)+.7*Math.sin(x*.73));
                for (int y=0; y<14; y++) {
                    double depth = span-Math.abs(y-crest);
                    if (depth<=0 || (depth<1.25 && (x+y)%2==0)) continue;
                    pixels[y*48+x] = y<crest ? white : blue;
                }
            }
            clouds[i] = mask(pixels,48,14);
        }
        int[] star = new int[81];
        for (int i=1; i<8; i++) {
            star[36+i] = star[i*9+4] = Math.abs(i-4)<2 ? 0xffffff : white;
        }
        star[30]=star[32]=star[48]=star[50]=blue;
        star[4]=star[76]=blue;
        glint = mask(star,9,9);
    }

    private static Sprite mask(int[] pixels, int w, int h) {
        Sprite sprite = new Sprite(pixels,w,h);
        sprite.setSomething(w,h);
        return sprite;
    }

    void behind(GraphicsController g, int id, long time, int x, int y, int w, int h) {
        mist(g,id,time - time%50,x,y,w,h,true);
    }

    void inFront(GraphicsController g, int id, long time, int x, int y, int w, int h) {
        // Limit changing composite textures to 20 poses per second.
        time -= time%50;
        mist(g,id,time,x,y,w,h,false);
        if (h<48) return;
        // Stagger six brief glints. Their vertical paths leave the face clear.
        for (int i=0; i<6; i++) {
            long tick = time + id*397L + i*503L;
            int age = (int)(tick%3000);
            if (age>=1250) continue;
            int seed = (int)(tick/3000)*37 + id*13 + i*71;
            double t = age/1250.0, pulse = Math.sin(t*Math.PI);
            double across = .17 + Math.floorMod(seed,19)*.011 + .025*Math.sin(t*4+i);
            double up = .13 + Math.floorMod(seed,47)*.009 + t*.19;
            if (pulse < .015) continue;
            int size = Math.max(3,(int)(h*(.013+.032*pulse)));
            int cx = x+w/2+(int)(w*across)*(i%2==0 ? 1 : -1);
            int cy = y+h-(int)(h*up);
            g.drawSprite(glint,cx-size/2,cy-size/2,size,size,5924,(int)(255*pulse));
        }
    }

    private void mist(GraphicsController g, int id, long time, int x, int y, int w, int h, boolean rear) {
        if (h<24 || w<4) return;
        for (int i=0; i<4; i++) {
            double t = ((time + id*337L + i*1050L + (rear ? 475 : 0))%4200)/4200.0;
            double fade = Math.sin(Math.PI*t);
            if (fade < .02) continue;
            int width = (int)(w*(.29+.24*t));
            int height = Math.max(2,(int)(h*(rear ? .21 : .135)*(.7+t*.7)));
            // The GPU projects the union of all layers. Keep even transparent mask
            // margins inside the pose so drifting mist cannot change its perspective.
            int travel = (w-width)/2;
            int dx = (int)(travel*(.10+.88*t))*(i%2==0 ? 1 : -1);
            int rise = (int)(h*(rear ? .01+.105*t*t : .01*t*t));
            g.drawSprite(clouds[(i+(rear ? 1 : 0))%3],x+travel+dx,y+h-height-rise,
                width,height,5924,(int)((rear ? 97 : 72)*fade));
        }
    }
}
