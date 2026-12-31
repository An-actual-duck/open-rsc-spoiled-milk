package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.NPCDef;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import orsc.enumerations.ORSCharacterDirection;

/** Preserve the hand-drawn player layers. Only the sash takes the NPC dye. */
public final class NinjaRanks {
    static void export(Path out, boolean install) throws Exception {
        for (String part : NinjaFitting.PARTS) {
            Path src = (part.equals("hood") ? out.resolve("npc") : out).resolve(part);
            Path dst = Paths.get("dev/myworld/assets/runtime/sprites/equipment/ninja-" + part, "numbered");
            if (install) Files.createDirectories(dst);
            boolean tunic = part.equals("tunic");
            for (int i=0; i<(tunic ? 27 : 18); i++) {
                String name = String.format(Locale.ROOT, "%02d.png", i);
                BufferedImage layer = ImageIO.read(src.resolve(name).toFile());
                int w = layer.getWidth();
                if (layer.getHeight()!=102 || w!=(i>=15 && i<=17 ? 84 : 64)) throw new AssertionError(name);
                int belt=0;
                for (int y=0; tunic && y<102; y++) for (int x=0; x<w; x++) {
                    int c=layer.getRGB(x,y);
                    if (c==0) continue;
                    int r=c>>16&255, g=c>>8&255, b=c&255;
                    if (r==g && b==255) {
                        // The player artist keyed the sash in blue. Make it the only grey mask.
                        int v=Math.min(255, r*4/3);
                        layer.setRGB(x,y,0xff000000 | v*0x010101);
                        belt++;
                    } else if (r==g && g==b) {
                        // Bake the original neutral tint into the tunic and avoid the grey key.
                        layer.setRGB(x,y,0xff000000 | ((r-1)*0x010101 + 1));
                    }
                }
                if (tunic && belt==0) throw new AssertionError("No belt " + name);
                Path file=dst.resolve(name);
                if (install) {
                    if (tunic) ImageIO.write(layer,"png",file.toFile());
                    else Files.copy(src.resolve(name), file, StandardCopyOption.REPLACE_EXISTING);
                }
                BufferedImage saved=ImageIO.read(file.toFile());
                if (!NinjaFitting.identical(layer,saved)) throw new AssertionError(file);
            }
        }
    }

    static BufferedImage pose(NinjaFitting f, int direction, int phase) throws Exception {
        if (direction>=8) f.combatPose(phase,direction==9);
        else {
            f.actor.direction=ORSCharacterDirection.values()[direction];
            f.actor.stepFrame=phase*6;
        }
        Arrays.fill(f.surface.pixelData,NinjaFitting.BG);
        int m=NinjaFitting.MARGIN;
        f.client.drawNPC(0,m,m,64,102,0,20,100);
        BufferedImage frame=new BufferedImage(144,102,BufferedImage.TYPE_INT_ARGB);
        int count=0;
        for(int y=0;y<102;y++) for(int x=0;x<144;x++) {
            int pixel=f.surface.pixelData[(y+m)*NinjaFitting.STRIDE+x+m-40];
            if(pixel==NinjaFitting.BG) continue;
            frame.setRGB(x,y,0xff000000|pixel);
            count++;
        }
        if(count<700) throw new AssertionError("Incomplete pose "+direction+"/"+phase);
        return frame;
    }

    static void review(Path out) throws Exception {
        NinjaFitting f=new NinjaFitting(Paths.get("").toAbsolutePath());
        String[] held={"heldthrowingdart","heldthrowingknife","heldshuriken"};
        String json=new String(Files.readAllBytes(Paths.get("server/conf/server/defs/NinjaNpcDefs.json")), java.nio.charset.StandardCharsets.UTF_8);
        org.json.JSONArray rows=new org.json.JSONObject(json).getJSONArray("npcs");
        BufferedImage poses=new BufferedImage(3*144,30*102,BufferedImage.TYPE_INT_ARGB);
        BufferedImage front=new BufferedImage(3*80,102,BufferedImage.TYPE_INT_ARGB);
        for(int rank=0;rank<3;rank++) {
            org.json.JSONObject row=rows.getJSONObject(rank);
            f.actor.npcId=930+rank;
            NPCDef def=EntityHandler.getNpcDef(f.actor.npcId);
            if(!def.isAttackable() || def.id!=row.getInt("id") || !def.getName().equals(row.getString("name"))
                || !def.getDescription().equals(row.getString("description"))
                || def.getAtt()+def.getStr()+def.getDef()+def.getHits()!=4*row.getInt("combatlvl")
                || def.getSkinColour()!=row.getInt("skinColour") || def.getHits()!=row.getInt("hits"))
                throw new AssertionError("Client/server mismatch for "+f.actor.npcId);
            for(int slot=0;slot<12;slot++) {
                int id=def.getSprite(slot);
                if(id!=row.getInt("sprites"+(slot+1))) throw new AssertionError("Layer "+slot);
                if(slot<4 || slot>9) continue;
                String key=slot==4?held[rank]:"ninja"+NinjaFitting.PARTS[slot-5];
                if(!key.equals(f.defs.get(id).getName()) || !f.defs.get(id).hasA()
                    || !f.surface.spriteTree.get("equipment").containsKey(key))
                    throw new AssertionError("Missing "+key);
            }
            for(int d=0;d<10;d++) for(int phase=0;phase<3;phase++) {
                BufferedImage frame=pose(f,d,phase);
                poses.getRaster().setRect(rank*144,(d*3+phase)*102,frame.getRaster());
                if(d==0 && phase==0)
                    front.getRaster().setRect(rank*80,0,frame.getSubimage(32,0,80,102).getRaster());
            }
        }
        ImageIO.write(poses,"png",out.resolve("poses.png").toFile());
        ImageIO.write(front,"png",out.resolve("front.png").toFile());

        NPCDef raider=EntityHandler.getNpcDef(931);
        BufferedImage masters=new BufferedImage(2*144,8*3*102,BufferedImage.TYPE_INT_ARGB);
        BufferedImage store=new BufferedImage(3*144,8*102,BufferedImage.TYPE_INT_ARGB);
        for(int i=0;i<3;i++) {
            org.json.JSONObject row=rows.getJSONObject(3+i);
            f.actor.npcId=933+i;
            NPCDef def=EntityHandler.getNpcDef(f.actor.npcId);
            String command=i==0?"Trade":"";
            int tunic=i==0?raider.getSprite(6):1464;
            if(def.id!=row.getInt("id") || !def.getName().equals(row.getString("name"))
                || !def.getDescription().equals(row.getString("description"))
                || !def.getCommand1().equals(command) || !row.getString("command").equals(command)
                || def.isAttackable() || row.getInt("attackable")!=0 || row.getInt("combatlvl")!=0
                || def.getHairColour()!=row.getInt("hairColour") || def.getSkinColour()!=row.getInt("skinColour")
                || def.getSprite(4)!=-1 || def.getSprite(5)!=-1 || def.getSprite(6)!=tunic
                || !"ninjatunic".equals(f.defs.get(tunic).getName()))
                throw new AssertionError("Named Ninja "+def.id);
            for(int slot=0;slot<12;slot++) {
                if(def.getSprite(slot)!=row.getInt("sprites"+(slot+1))
                    || (slot>6 && def.getSprite(slot)!=raider.getSprite(slot)))
                    throw new AssertionError("Named Ninja layer "+def.id+"/"+slot);
            }
            for(int d=0;d<8;d++) for(int phase=0;phase<3;phase++) {
                BufferedImage frame=pose(f,d,phase);
                if(i==0) store.getRaster().setRect(phase*144,d*102,frame.getRaster());
                else masters.getRaster().setRect((i-1)*144,(d*3+phase)*102,frame.getRaster());
                if(d==0 && phase==0) ImageIO.write(frame,"png",out.resolve(def.id+".png").toFile());
            }
        }
        ImageIO.write(store,"png",out.resolve("ren.png").toFile());
        ImageIO.write(masters,"png",out.resolve("masters.png").toFile());
        System.out.println("PASS client/server definitions, 90 combatant poses and 72 named Ninja poses");
    }

    private static void run(String[] args) throws Exception {
        Path out=Paths.get(args[0]);
        export(out, args.length>1 && args[1].equals("--install"));
        System.out.println("Verified 99 Ninja equipment frames");
        review(out);
    }

    // The offline client starts background threads that normally live until logout.
    public static void main(String[] args) {
        try {
            run(args);
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
