package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.SlayerMovementPreview;
import com.openrsc.client.model.Sprite;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Load the shipped client JAR in isolation, without the author's asset library. */
public final class IceFiendVisualFixture {
	private static void check(boolean ok, String msg) {
		if (!ok) throw new AssertionError(msg);
	}

	public static void main(String[] args) throws Exception {
		Config.S_WANT_CUSTOM_SPRITES = Boolean.parseBoolean(args[0]);
		Config.F_CACHE_DIR = Paths.get(mudclient.class.getProtectionDomain().getCodeSource().getLocation().toURI())
			.getParent().resolve("Cache").toString();
		EntityHandler.load(true);
		SlayerMovementPreview fiend = SlayerMovementPreview.forNpc(893);
		EntityHandler.activateSlayerPreviewVisual(fiend);
		check(EntityHandler.getNpcDef(893).getName().equals("Ice Fiend"), "definition");
		check(EntityHandler.getNpcDef(893).sprites[0] == EntityHandler.getSlayerPreviewAnimationId(fiend), "sprite index");
		ClientExternalAssetLoader loader = new ClientExternalAssetLoader(Files.createTempDirectory("fiend-packaged-"), mudclient.class);
		for (int id=3476; id<=3479; id++) {
			Sprite item = loader.getExternalItemSprite(EntityHandler.getItemDef(id));
			check(item != null && item.getWidth() == 48 && item.getHeight() == 32, "inventory icon " + id);
		}
		File sheet = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/slayer-monsters"}, "ice-fiend.png");
		check(loader.loadExternalNpcDirectionSheet(sheet, fiend.animationName(), fiend.columnWidths(), 3)
			.getFrames().length == 21, "direction sheet");
		check(fiend.projectileAttackFrame(0) == 18 && fiend.projectileAttackFrame(599) == 20, "casting");
		ORSCharacter npc = new ORSCharacter();
		npc.npcId = 893;
		npc.startAttackPose(0, 1000);
		check(npc.attackFrame(1000) == 1 && npc.attackFrame(1200) == 2 && npc.attackFrame(1320) == 2
			&& npc.attackFrame(1360) == 0, "claw follows through without reversing");
		PacketHandler decoder = new PacketHandler(null);
		java.lang.reflect.Method resolve = PacketHandler.class.getDeclaredMethod("getProjectileDefForUpdate",
			int.class, String.class, int.class, int.class);
		resolve.setAccessible(true);
		check(resolve.invoke(decoder, 46, "player", 0, 1) == EntityHandler.getProjectileDef(13), "shortbow");
		check(resolve.invoke(decoder, 47, "player", 0, 1) == EntityHandler.getProjectileDef(47)
			&& EntityHandler.getProjectileDef(47).id == 47, "ice projectile");
		check(MatchedSpellArt.load(MatchedSpellArt.Role.PROJECTILE, 47, loader, new Sprite[64]) == 9, "flight");
		check(MatchedSpellArt.load(MatchedSpellArt.Role.IMPACT, 47, loader, new Sprite[36]) == 26, "impact");
		System.out.println("PASS packaged Ice Fiend, custom sprites " + args[0]);
	}
}
