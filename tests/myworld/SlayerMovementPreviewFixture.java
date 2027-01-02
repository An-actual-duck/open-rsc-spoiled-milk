package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.SlayerMovementPreview;
import com.openrsc.client.entityhandling.defs.NPCDef;
import orsc.graphics.two.SpriteArchive.Entry;
import java.awt.image.BufferedImage;
import java.nio.file.Paths;
import java.io.File;

/** Runs real client decoding from disk and packaged resources without login. */
public final class SlayerMovementPreviewFixture {
	private static void require(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
	public static void main(String[] args) throws Exception {
		Config.S_WANT_CUSTOM_SPRITES = true;
		EntityHandler.load(true);
		ORSCharacter ghost=new ORSCharacter();
		require(ghost.specterGlideFrame(1000,10)==0,"stationary spawn");
		for(int t=0;t<2000;t+=20) {
			if (t%640<600) ghost.recordSpecterMove(1000+t);
			int last=t%640>=600 ? t-t%640+580 : t;
			require(ghost.specterGlideFrame(1000+t,10)==1+last/200%2,"glide across empty waypoint queue");
		}
		require(ghost.specterGlideFrame(3200,10)==0,"settle after stopping");
		ghost.recordSpecterMove(3300);
		require(ghost.specterGlideFrame(3300,10)==1,"restart");
		ghost.clearTransientVisualState();
		require(ghost.specterGlideFrame(3310,10)==0,"recycled NPC");
		require(EntityHandler.getNpcDef(870).getHits()==250, "Abyssal client health");
		ORSCharacter demon=new ORSCharacter(); demon.npcId=870;
		require(AbyssalDemonPose.apply(demon,82,1000), "spikes accepted");
		require(AbyssalDemonPose.frame(demon,1000)==18 && AbyssalDemonPose.frame(demon,1080)==19, "brief anticipation, immediate spike display");
		require(AbyssalDemonPose.frame(demon,2279)==19, "extended spikes held");
		AbyssalDemonPose.apply(demon,83,2280);
		require(AbyssalDemonPose.frame(demon,2280)==20, "rising frame");
		AbyssalDemonPose.apply(demon,84,3560);
		require(AbyssalDemonPose.frame(demon,3560)==-1, "recovery ends");
		for(int tick=0;tick<4;tick++) {
			long start=4000+640*tick;
			AbyssalDemonPose.apply(demon,85,start);
			require(AbyssalDemonPose.frame(demon,start)==15 && AbyssalDemonPose.frame(demon,start+80)==16
				&& AbyssalDemonPose.frame(demon,start+240)==17, "each stab uses windup, thrust, retract");
		}
		demon.npcId=869; require(!AbyssalDemonPose.apply(demon,82,8000), "pose isolated");
		require(EntityHandler.getNpcDef(869).getHits()==200,"Dark beast client health matches server tuning");
		// Exercise real rendering-size methods without starting the app/window.
		java.lang.reflect.Field unsafeField=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafeField.setAccessible(true);
		mudclient client=(mudclient)((sun.misc.Unsafe)unsafeField.get(null)).allocateInstance(mudclient.class);
		java.lang.reflect.Method sceneSize=mudclient.class.getDeclaredMethod("getCombatEffectSceneSize",int.class);
		java.lang.reflect.Method screenSize=mudclient.class.getDeclaredMethod("getCombatEffectScreenSize",int.class,int.class);
		sceneSize.setAccessible(true); screenSize.setAccessible(true);
		require((Integer)sceneSize.invoke(client,34)==280,"thunder-3 world scale increased 25%");
		require((Integer)screenSize.invoke(client,34,64)==80,"thunder-3 screen scale increased 25%");
		require((Integer)sceneSize.invoke(client,35)==224 && (Integer)screenSize.invoke(client,35,64)==64,"other effects unchanged");
		ORSCharacter beast=new ORSCharacter(); beast.npcId=869;
		for(int tick=0;tick<10;tick++) {
			require(DarkBeastChargePose.apply(beast,78+tick%2,1000+tick*640),"server pulse accepted");
			require(beast.darkBeastPose==tick%2 && beast.darkBeastPoseExpiresMillis>1000+(tick+1)*640,"ten tick alternating pulses");
		}
		DarkBeastChargePose.apply(beast,80,7400);
		require(beast.darkBeastPose==2 && beast.darkBeastPoseExpiresMillis==8040,"discharge holds one tick");
		DarkBeastChargePose.apply(beast,81,7500);
		require(beast.darkBeastPoseExpiresMillis==0,"cancel restores normal animation immediately");
		beast.npcId=868; require(!DarkBeastChargePose.apply(beast,78,8000),"other NPCs unaffected");
		require(EntityHandler.projectiles.get(41).id == EntityHandler.PROJECTILE_TYPES.NAGA_SCIMITAR.id(), "scimitar wire visual registered");
		int[] iconPixels = new int[]{0, 0, 0x888888, 0, 0xabcdef, 0};
		com.openrsc.client.model.Sprite icon = new com.openrsc.client.model.Sprite(iconPixels.clone(), 3, 2);
		com.openrsc.client.model.Sprite[] spin = new com.openrsc.client.model.Sprite[32];
		require(orsc.graphics.two.SpinningItemProjectile.fill(icon,
			orsc.graphics.RendererSpriteTransform.IDENTITY, spin) == 16, "sixteen rotation frames");
		require(java.util.Arrays.equals(icon.getPixels(), iconPixels), "item artwork unchanged");
		require(!java.util.Arrays.equals(spin[0].getPixels(), spin[2].getPixels()), "visible projectile rotation");
		for (int i = 0; i < 16; i++) {
			require(spin[i].getWidth() == spin[0].getWidth(), "rotation canvas stable");
			for (int pixel : spin[i].getPixels()) require(pixel == 0 || pixel == 0x888888 || pixel == 0xabcdef, "rotation preserves palette and transparency");
		}
		require("Protects against Slimy Spit and Sticky Flesh.".equals(EntityHandler.getItemDef(3318).getDescription()),
			"Slime Solvent client examine matches approved flavor text");
		for (int dose = 3; dose >= 1; dose--) {
			require(("Static discharge wipe (" + dose + ")").equals(EntityHandler.getItemDef(3333-dose).getName()), "wipe uses");
			require(java.util.Arrays.asList(EntityHandler.getItemDef(3333-dose).getCommand()).contains("Wipe"), "wipe action");
			require(("Dog Treats (" + dose + ")").equals(EntityHandler.getItemDef(3330 - dose).getName()), "treat uses");
			require("Prevents Feeding Frenzy for 10 minutes.".equals(EntityHandler.getItemDef(3330 - dose).getDescription()), "treat examine");
			require(java.util.Arrays.asList(EntityHandler.getItemDef(3330 - dose).getCommand()).contains("Scatter"), "treat action");
			require(("Wax earplugs (" + dose + ")").equals(EntityHandler.getItemDef(3327 - dose).getName()), "wax uses");
			require("Blocks Banshee Wail for 10 minutes.".equals(EntityHandler.getItemDef(3327 - dose).getDescription()), "wax flavor text");
			require(("Eye Drops (" + dose + ")").equals(EntityHandler.getItemDef(3324 - dose).getName()), "eye drop dose labels");
			require(("Slime Solvent (" + dose + ")").equals(EntityHandler.getItemDef(3321 - dose).getName()),
				"solvent dose labels");
			require("Protects against Slimy Spit and Sticky Flesh.".equals(EntityHandler.getItemDef(3321 - dose).getDescription()),
				"partial solvent examine");
		}
		ClientExternalAssetLoader loader = new ClientExternalAssetLoader(Paths.get(args[0]), SlayerMovementPreviewFixture.class);
		require(EntityHandler.getItemDef(3652).isWieldable()
			&& loader.getExternalItemSprite(EntityHandler.getItemDef(3652)) != null, "Shuten flail item icon");
		require("shutenflail".equals(EntityHandler.getAnimationDef(1488).getName()), "Shuten flail appearance");
		for (int frame=0; frame<18; frame++) {
			File source = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/equipment/shuten-flail/numbered"},
				String.format(java.util.Locale.ROOT, "%02d.png", frame));
			BufferedImage image = loader.readAssetImage(source);
			require(image != null && image.getWidth()==(frame<15 ? 64 : 84) && image.getHeight()==102
				&& loader.loadExternalEquipmentFrame(source, 0, 0)!=null, "Shuten flail frame " + frame);
		}
		ORSCharacter dragon = new ORSCharacter();
		dragon.npcId = SlayerMovementPreview.MYSTIC_BLUE_DRAGON.npcId;
		NPCDef boss = EntityHandler.getNpcDef(dragon.npcId);
		require(boss.getCamera1()==1187 && boss.getCamera2()==855,"150% Mystic dragon bounds");
		NpcAtmosphere frost = NpcAtmosphere.forNpc(SlayerMovementPreview.MYSTIC_BLUE_DRAGON);
		require(frost != null && NpcAtmosphere.forNpc(null)==null,"atmosphere assignment");
		for (SlayerMovementPreview other : SlayerMovementPreview.values())
			if (other.npcId != dragon.npcId) require(NpcAtmosphere.forNpc(other)==null,"unrelated NPC mist");
		orsc.graphics.two.MudClientGraphics surface = new orsc.graphics.two.MudClientGraphics(520,320,1);
		surface.setClip(0,520,320,0);
		int previous = 0;
		for (int ms=0; ms<4200; ms+=50) {
			java.util.Arrays.fill(surface.pixelData,0);
			frost.behind(surface,42,ms,90,30,339,244);
			int rear = java.util.Arrays.hashCode(surface.pixelData);
			frost.inFront(surface,42,ms,90,30,339,244);
			int both = java.util.Arrays.hashCode(surface.pixelData);
			for (int i=0; i<surface.pixelData.length; i++) {
				if (surface.pixelData[i]==0) continue;
				int x=i%520, y=i/520;
				require(x>=90 && x<429 && y>=30 && y<274, "frost extended the projected dragon frame");
			}
			require(rear!=both && both!=previous,"animated mist and glints");
			previous = both;
		}
		require(EntityHandler.getItemDef(3486).getSpriteID() == EntityHandler.getItemDef(1821).getSpriteID()
			&& EntityHandler.getItemDef(3486).getPictureMask() == 0x61b9ec
			&& !EntityHandler.getItemDef(3486).isStackable(), "Mystic hide uses the classic hide");
		require(EntityHandler.getItemDef(3487).getSpriteID() == 146 && EntityHandler.getItemDef(3487).isStackable()
			&& EntityHandler.getItemDef(3487).getName().equals("Frozen scale"), "Frozen scale stack");
		for (int id = 3488; id <= 3493; id++) {
			require(EntityHandler.getItemDef(id).getPictureMask() == 0x61b9ec, "Mystic leather icon " + id);
			if (id > 3488 && Config.S_WANT_CUSTOM_SPRITES)
				require(EntityHandler.getAnimationDef(1254 + id - 3489).getCharColour() == 0x61b9ec, "Mystic leather worn " + id);
		}
		java.lang.reflect.Method menuLevel = mudclient.class.getDeclaredMethod("getNpcMenuCombatLevel", int.class);
		menuLevel.setAccessible(true);
		require((Integer) menuLevel.invoke(client, dragon.npcId) == 260, "Mystic Blue Dragon menu level");
		dragon.startAttackPose(0, 1000);
		for (int i = 0; i < 3; i++) {
			require(dragon.dragonBreathFrame(1000 + i * 200) == 15 + i, "frost breath pose");
			require(SlayerMovementPreview.MYSTIC_BLUE_DRAGON.projectileAttackFrame(i * 200) == 18 + i, "overhead cast");
		}
		require(dragon.dragonBreathFrame(1600) == -1, "breath releases");
		SpellAnimationCatalog catalog = new SpellAnimationCatalog(false);
		SpellAnimationFrames frames = new SpellAnimationFrames();
		frames.load(catalog, loader);
		SpellAnimation acid = catalog.projectiles.get(50);
		require(EntityHandler.getProjectileDef(50).id == 50 && frames.containsSequence(acid), "packaged KBD acid");
		SpellAnimation.Step splash = acid.steps.get(0);
		require(splash.type == SpellAnimation.Type.ON_ENTITY && splash.start == SpellAnimation.Anchor.TARGET_MIDDLE
			&& splash.end == splash.start && splash.sheet.count == 21 && splash.sheet.path.endsWith("Acid VFX 08(48x48).png"),
			"acid follows the target center");
		SpellAnimation ice = catalog.projectiles.get(49);
		require(EntityHandler.getProjectileDef(49).id == 49 && frames.containsSequence(ice), "packaged dragon ice");
		SpellAnimation.Step step = ice.steps.get(0);
		require(step.type == SpellAnimation.Type.ON_ENTITY && step.start == SpellAnimation.Anchor.TARGET_BOTTOM
			&& step.end == step.start && step.sheet.count == 20 && step.sheet.path.endsWith("Ice VFX 6(48x32).png"),
			"ground ice follows the player");
		int count = 0;
		for (SlayerMovementPreview preview : SlayerMovementPreview.values()) {
			NPCDef npc = EntityHandler.getNpcDef(preview.npcId);
			require(npc.id == preview.npcId && npc.getName().equals(preview.displayName), "NPC identity");
			require(npc.isAttackable() == preview.combatEnabled() && npc.getCamera1() == preview.cameraWidth()
				&& npc.getCamera2() == preview.cameraHeight(), "NPC presentation and harmlessness");
			File source = loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/slayer-monsters"}, preview.assetName + ".png");
			BufferedImage image = loader.readAssetImage(source);
			Entry entry = loader.loadExternalNpcDirectionSheet(source, preview.animationName(), preview.columnWidths(), 3);
			require(entry != null && image != null, "Missing " + preview.assetName);
			entry = preview.withCombatFrames(entry);
			if (preview == SlayerMovementPreview.SHUTEN_DOJI) {
				require(npc.getCamera1() == 813 && npc.getCamera2() == 651, "150% Shuten-doji bounds");
				require((Integer) menuLevel.invoke(client, 943) == 210 && entry.getFrames().length == 24
					&& preview.loadedFrameCount() == 24, "Shuten-doji definition and frames");
				ORSCharacter shuten = new ORSCharacter();
				shuten.npcId = 943;
				for (int action=0; action<3; action++) {
					int base = new int[]{120,138,146}[action];
					for (int facing=0; facing<8; facing++) {
						require(client.receiveAttackPose(shuten, base+facing), "Shuten wire pose");
						require(shuten.attackDirection(System.currentTimeMillis()) == orsc.enumerations.ORSCharacterDirection.lookup(8+facing),
							"Shuten pose heading");
					}
					require(shuten.shutenFrame(System.currentTimeMillis()) == 15+action*3, "action column");
					shuten.startShutenPose(3,1000,action);
					int[] ends = new int[][]{{120,240,360},{240,380,560,700},{200,380,620}}[action];
					for(int k=0;k<ends.length;k++) {
						int expected=15+3*action+(k==3?1:k);
						require(shuten.shutenFrame(999+ends[k])==expected, "Shuten frame timing");
						require(java.util.Arrays.stream(entry.getFrames()[expected].getPixels()).anyMatch(px->px!=0),"empty pose");
					}
					require(shuten.shutenFrame(1000+ends[ends.length-1])==-1,"Shuten attack ends");
				}
			}
			if (preview.npcId >= 940 && preview.npcId <= 942) {
				int expectedLevel = new int[]{72, 84, 94}[preview.npcId - 940];
				require((Integer) menuLevel.invoke(client, preview.npcId) == expectedLevel, "cavern combat level");
				require(preview.loadedFrameCount() == 21 && entry.getFrames().length == 21, "both attack columns");
				for (int i = 18; i < 21; i++) {
					require(java.util.Arrays.stream(entry.getFrames()[i].getPixels()).anyMatch(pixel -> pixel != 0), "empty special");
				}
			}
			if (preview == SlayerMovementPreview.ABYSSAL_DEMON) {
				require(preview.loadedFrameCount()==21 && preview.frameHeight()==112, "both Abyssal attacks loaded");
				BufferedImage base=loader.readAssetImage(loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/abyssal-spikes"},"approved-base.png"));
				BufferedImage strip=loader.readAssetImage(loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/abyssal-spikes"},"approved-spikes-strip.png"));
				for(int row=0;row<3;row++) {
					for(int y=0;y<100;y++) for(int x=0;x<612;x++)
						require(base.getRGB(x,row*100+y)==image.getRGB(x,row*112+6+y),"approved base pixels preserved");
					for(int y=0;y<112;y++) for(int x=0;x<144;x++) {
						int argb=strip.getRGB(row*144+x,y);
						require(argb==image.getRGB(612+x,row*112+y),"approved spikes preserved");
						int expected=(argb>>>24)<64?0:argb&0xffffff;
						if(expected==0 && (argb>>>24)>=64) expected=0x010101;
						require(entry.getFrames()[18+row].getPixels()[y*144+x]==expected,"spike decoding");
					}
				}
			}
			if (preview == SlayerMovementPreview.DARK_BEAST) {
				require(preview.loadedFrameCount()==21 && preview.frameHeight()==110,"Dark beast two attack columns");
				BufferedImage base=loader.readAssetImage(loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/dark-beast-lightning"},"approved-base.png"));
				BufferedImage strip=loader.readAssetImage(loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/dark-beast-lightning"},"approved-charge-strip.png"));
				for(int y=0;y<330;y++) for(int x=0;x<720;x++) require(base.getRGB(x,y)==image.getRGB(x,y),"approved normalized base untouched");
				for(int row=0;row<3;row++) for(int y=0;y<110;y++) for(int x=0;x<120;x++) {
					int sx=(int)Math.floor((x+0.5)*7), sy=(int)Math.floor((y-8+0.5)*7);
					int expected=sx<724 && sy>=0 && sy<724 ? strip.getRGB(row*724+sx,sy) : 0;
					require(image.getRGB(720+x,row*110+y)==expected,"fixed charge scale, anchor and source pixels");
				}
			}
			if (preview == SlayerMovementPreview.BLOODVELD) {
				require(preview.loadedFrameCount() == 21, "Bloodveld retains bite and tongue");
				BufferedImage base = loader.readAssetImage(loader.findFirstFile(new String[]{"dev/myworld/assets/runtime/sprites/npcs/bloodveld-tongue"}, "approved-base.png"));
				for (int y=0;y<330;y++) for(int x=0;x<720;x++) require(base.getRGB(x,y)==image.getRGB(x,y), "approved base unchanged");
				for (int row=0;row<3;row++) {
					require(preview.projectileAttackFrame(row*200)==18+row, "tongue sequence");
					int[] pixels=entry.getFrames()[18+row].getPixels();
					for(int y=0;y<110;y++) for(int x=0;x<220;x++) {
						int argb=image.getRGB(720+x,row*110+y);
						int expected=(argb>>>24)<64?0:argb&0xffffff;
						if(expected==0 && (argb>>>24)>=64) expected=0x010101;
						require(pixels[y*220+x]==expected,"tongue pixels and wider canvas");
					}
				}
			}
			if (preview == SlayerMovementPreview.NAGA) {
				require(preview.loadedFrameCount() == 21, "Naga retains both attack columns");
				for (int row = 0; row < 3; row++) {
					require(preview.projectileAttackFrame(row * 200) == 18 + row, "throw uses second attack column");
					int[] pixels = entry.getFrames()[18 + row].getPixels();
					for (int y = 0; y < 100; y++) for (int x = 0; x < 128; x++) {
						int argb = image.getRGB(600 + x, row * 100 + y);
						int expected = (argb >>> 24) < 64 ? 0 : argb & 0xffffff;
						if (expected == 0 && (argb >>> 24) >= 64) expected = 0x010101;
						require(pixels[y * 128 + x] == expected, "approved throwing pixels");
					}
				}
			}
			EntityHandler.activateSlayerPreviewVisual(preview);
			require(npc.sprites[0] == EntityHandler.getSlayerPreviewAnimationId(preview), "activation");
			require(EntityHandler.getAnimationDef(npc.sprites[0]).hasA() == preview.combatEnabled(), "approved combat enabled");
			if (preview.combatEnabled()) {
				for (int row = 0; row < 3; row++) {
					int[] pixels = entry.getFrames()[15 + row].getPixels();
					int sourceColumn = preview == SlayerMovementPreview.BANSHEE ? 2 : 5;
					int sourceWidth = preview.columnWidths()[sourceColumn];
					for (int y = 0; y < preview.frameHeight(); y++) for (int x = 0; x < sourceWidth; x++) {
						int argb = image.getRGB(sourceColumn * preview.columnWidths()[0] + x, row * preview.frameHeight() + y);
						int expected = (argb >>> 24) < 64 ? 0 : argb & 0xffffff;
						if (expected == 0 && (argb >>> 24) >= 64) expected = 0x010101;
						require(pixels[y * sourceWidth + x] == expected, "approved attack pixels");
					}
				}
			}
			int nativeWidth = preview.columnWidths()[0];
			for (int direction = 0; direction < 8; direction++) {
				int column = NpcDirectionalAnimationMapping.sourceDirection(direction);
				require(column == new int[]{0,1,2,3,4,3,2,1}[direction], "direction mapping");
				require(NpcDirectionalAnimationMapping.mirrors(direction) == (direction >= 5), "mirroring");
				for (int row = 0; row < 3; row++) {
					int[] pixels = entry.getFrames()[column * 3 + row].getPixels();
					int visible = 0;
					for (int y = 0; y < preview.frameHeight(); y++) {
						for (int x = 0; x < nativeWidth; x++) {
							int argb = image.getRGB(column * nativeWidth + x, row * preview.frameHeight() + y);
							int expected = (argb >>> 24) < 64 ? 0 : argb & 0xffffff;
							if (expected == 0 && (argb >>> 24) >= 64) expected = 0x010101;
							require(pixels[y * nativeWidth + x] == expected, "pixel mismatch " + preview.assetName);
							if (expected != 0) visible++;
						}
					}
					require(visible > 0, "empty movement frame");
				}
			}
			if (preview.placementOnly()) {
				require(entry.getFrames().length == preview.loadedFrameCount(), "island frame count");
				if (preview == SlayerMovementPreview.KITSUNE) {
					for (int col=0; col<5; col++) {
						int[] stride = {3*col+1, 15+col, 3*col+2, 15+col, 3*col+1};
						for (int beat=0; beat<stride.length; beat++) {
							int frame = preview.kitsuneFrame(col, beat*10, 10, true);
							require(frame == stride[beat] && preview.kitsuneFrame(col, beat*10, 10, false) == 3*col, "fox stride");
							require(java.util.Arrays.stream(entry.getFrames()[frame].getPixels()).anyMatch(px->px!=0), "fox motion");
						}
					}
					count++;
					continue;
				}
			}
			int[] sequence = preview == SlayerMovementPreview.FROST_SPECTER ? new int[]{1,2,1,2,1,2}
				: preview == SlayerMovementPreview.GIANT_FROG ? new int[]{0,1,2,0,1,2} : new int[]{0,1,0,2,0,1};
			for (int phase = 0; phase < sequence.length; phase++) {
				require(preview.movementFrame(phase * 10, 10, true) == sequence[phase], "cadence");
				require(preview.movementFrame(phase * 10, 10, false) == 0, "idle reset");
			}
			count++;
		}
		require(count == 24 && SlayerMovementPreview.forNpc(862) == null, "scope");
		System.out.println("PASS 24 previews: definitions, approved source frames, all directions, pixel fidelity, cadence and idle");
	}
}
