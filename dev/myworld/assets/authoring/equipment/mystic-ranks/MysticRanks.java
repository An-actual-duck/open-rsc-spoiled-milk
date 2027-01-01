package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.defs.NPCDef;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Render registered NPCs with the same walk and committed strike used by the client. */
public final class MysticRanks {
    static void review(Path out) throws Exception {
        NinjaFitting f = new NinjaFitting(Paths.get("").toAbsolutePath());
        String[] parts = {"cap","robe","hakama","sleeves","shoes"};
        String json = new String(Files.readAllBytes(Paths.get("server/conf/server/defs/MysticNpcDefs.json")),
            java.nio.charset.StandardCharsets.UTF_8);
        org.json.JSONArray rows = new org.json.JSONObject(json).getJSONArray("npcs");
        BufferedImage poses = new BufferedImage(4*144,30*102,BufferedImage.TYPE_INT_ARGB);
        BufferedImage casts = new BufferedImage(3*144,4*102,BufferedImage.TYPE_INT_ARGB);
        for (int rank=0; rank<4; rank++) {
            org.json.JSONObject row = rows.getJSONObject(rank);
            f.actor.npcId = 936+rank;
            NPCDef def = EntityHandler.getNpcDef(f.actor.npcId);
            boolean leader = rank==3;
            if (def.isAttackable()!=(row.getInt("attackable")==1) || def.isAttackable()==leader || def.id!=row.getInt("id") || !def.getName().equals(row.getString("name"))
                    || !def.getDescription().equals(row.getString("description"))
                    || def.getAtt()!=row.getInt("attack") || def.getStr()!=row.getInt("strength")
                    || def.getDef()!=row.getInt("defense")
                    || (!leader && def.getAtt()+def.getStr()+def.getDef()+def.getHits()!=4*row.getInt("combatlvl"))
                    || def.getSkinColour()!=row.getInt("skinColour") || def.getHits()!=row.getInt("hits")
                    || def.getSprite(4)!=-1)
                throw new AssertionError("Client/server mismatch for "+f.actor.npcId);
            for (int slot=0; slot<12; slot++) {
                int id = def.getSprite(slot);
                if (id!=row.getInt("sprites"+(slot+1))) throw new AssertionError("Layer "+slot);
                if (slot<5 || slot>9 || (leader && slot==5)) continue;
                String key="temple"+parts[slot-5];
                if (!key.equals(f.defs.get(id).getName()) || !f.defs.get(id).hasA()
                        || !f.surface.spriteTree.get("equipment").containsKey(key))
                    throw new AssertionError("Missing "+key);
            }
            for (int d=0;d<(leader?8:10);d++) for (int phase=0;phase<3;phase++) {
                BufferedImage frame=NinjaRanks.pose(f,d,phase);
                poses.getRaster().setRect(rank*144,(d*3+phase)*102,frame.getRaster());
                if (!leader && (d==0 && phase==0 || d==8))
                    casts.getRaster().setRect(rank*144,d==0?0:(phase+1)*102,frame.getRaster());
            }
        }
        ImageIO.write(poses,"png",out.resolve("poses.png").toFile());
        ImageIO.write(casts,"png",out.resolve("casts.png").toFile());
        System.out.println("PASS Mystic definitions, 90 combatant frames and 24 noncombat headmistress frames");
    }
    public static void main(String[] args) {
        try { review(Paths.get(args[0])); System.exit(0); }
        catch (Throwable t) { t.printStackTrace(); System.exit(1); }
    }
}
