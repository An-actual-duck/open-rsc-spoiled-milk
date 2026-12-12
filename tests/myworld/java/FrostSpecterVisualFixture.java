package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.SlayerMovementPreview;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Load the shipped client JAR in isolation, without the author's asset library. */
public final class FrostSpecterVisualFixture {
	private static void check(boolean ok, String msg) {
		if (!ok) throw new AssertionError(msg);
	}

	public static void main(String[] args) throws Exception {
		Config.S_WANT_CUSTOM_SPRITES = Boolean.parseBoolean(args[0]);
		Config.F_CACHE_DIR = Paths.get(mudclient.class.getProtectionDomain().getCodeSource().getLocation().toURI())
			.getParent().resolve("Cache").toString();
		EntityHandler.load(true);
		SlayerMovementPreview specter = SlayerMovementPreview.forNpc(894);
		EntityHandler.activateSlayerPreviewVisual(specter);
		check(EntityHandler.getNpcDef(894).getName().equals("Frost Specter"), "definition");
		check(EntityHandler.getNpcDef(894).sprites[0] == EntityHandler.getSlayerPreviewAnimationId(specter), "sprite index");
		ClientExternalAssetLoader loader = new ClientExternalAssetLoader(Files.createTempDirectory("specter-packaged-"), mudclient.class);
		File sheet = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/slayer-monsters"}, "frost-specter.png");
		check(loader.loadExternalNpcDirectionSheet(sheet, specter.animationName(), specter.columnWidths(), 3)
			.getFrames().length == 24 && specter.loadedFrameCount() == 23, "one padding frame");
		ORSCharacter npc = new ORSCharacter();
		npc.npcId = 894;
		npc.startAttackPose(0, 1000);
		for (int i = 0; i < 3; i++) {
			long time = 1000 + 120 * i;
			check(npc.attackFrame(time) == i && npc.attackDirection(time).rsDir == 8, "swing " + i);
		}
		check(!npc.specterSwingActive(1360), "swing complete");
		for (int i = 0; i < 5; i++) check(specter.projectileAttackFrame(i * 120) == 18 + i, "cast " + i);
		SpellAnimationCatalog catalog = new SpellAnimationCatalog(false);
		SpellAnimationFrames frames = new SpellAnimationFrames();
		frames.load(catalog, loader);
		SpellAnimation seq = catalog.projectiles.get(48);
		check(EntityHandler.getProjectileDef(48).id == 48 && frames.containsSequence(seq), "packaged spell");
		check(seq.steps.size() == 2, "fall and hit");
		SpellAnimation.Playback playback = new SpellAnimation.Playback(seq, npc, 40);
		int ticks = 0;
		do {
			SpellAnimation.Step step = playback.step();
			check(step == seq.steps.get(ticks < 40 ? 0 : 1), "order");
			check(step.type == SpellAnimation.Type.ON_ENTITY && step.start == SpellAnimation.Anchor.TARGET_TOP, "anchor");
			check(playback.frame() == (ticks < 40 ? ticks * 21 / 40 : (ticks - 40) / 2), "frame " + ticks);
			ticks++;
		} while (playback.advance());
		check(ticks == 92, "full playback");
		System.out.println("PASS packaged Frost Specter swing, cast and ice sequence, custom sprites " + args[0]);
	}
}
