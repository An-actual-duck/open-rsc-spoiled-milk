package orsc;

import com.openrsc.client.entityhandling.defs.SpriteDef;
import orsc.graphics.three.Scene;
import orsc.graphics.three.World;
import orsc.graphics.two.MudClientGraphics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;

import static orsc.SpellAnimation.*;
import static orsc.SpellAnimation.Anchor.*;
import static orsc.SpellAnimationCatalog.*;

/** Run from an empty directory against the packaged client, so a checkout cannot satisfy PNG reads. */
public final class SpellSequenceFixture {
	static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}

	static void field(Object owner, String name, Object value) throws Exception {
		Field field = owner.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(owner, value);
	}

	static Method method(String name, Class<?>... args) throws Exception {
		Method method = mudclient.class.getDeclaredMethod(name, args);
		method.setAccessible(true);
		return method;
	}

	static int paintedCenter(MudClientGraphics surface) {
		long sum = 0;
		int count = 0;
		for (int i = 0; i < surface.pixelData.length; i++) {
			if (surface.pixelData[i] != 0) {
				sum += i % 640;
				count++;
			}
		}
		check(count > 0, "expected visible spell pixels");
		return (int)(sum / count);
	}

	public static void main(String[] args) throws Exception {
		check(new Step(ACID_DROP_SHEET, Type.PROJECTILE, CASTER_MIDDLE, TARGET_TOP, 0).percent == 100, "default flight size");
		check(Step.attached(ACID_ENDING, TARGET_TOP, 12).percent == 100, "default attachment size");
		for (MatchedSpellArt.Role role : new MatchedSpellArt.Role[]{MatchedSpellArt.Role.PROJECTILE, MatchedSpellArt.Role.IMPACT}) {
			check(MatchedSpellArt.displaySize(role, 17, 64) == 48, "Icicle Shot at 75%");
			check(MatchedSpellArt.displaySize(role, 36, 64) == 64, "shared ice art at normal size");
		}
		SpellAnimationCatalog catalog = new SpellAnimationCatalog(true);
		check(new SpellAnimationCatalog(false).projectiles.get(18) == null, "legacy acid is default");
		catalog.effects.put(1, new SpellAnimation(Step.attached(ACID_DROP_SHEET, TARGET_MIDDLE, 30, 3)));
		catalog.projectiles.put(99, new SpellAnimation(new Step(ACID_ENDING, Type.BEAM, CASTER_MIDDLE, TARGET_MIDDLE, 12, 4)));
		SpellAnimationFrames frames = new SpellAnimationFrames();
		frames.load(catalog, new ClientExternalAssetLoader(Paths.get(".").toAbsolutePath(), mudclient.class));
		check(frames.containsSequence(catalog.projectiles.get(18)), "packaged sheets decoded");
		check(frames.frame(ACID_ENDING, 5).getHeight() == 32, "native sheet geometry");
		Field unsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafe.setAccessible(true);
		mudclient client = (mudclient)((sun.misc.Unsafe)unsafe.get(null)).allocateInstance(mudclient.class);
		MudClientGraphics surface = new MudClientGraphics(640, 640, 5000);
		client.setSurface(surface);
		Scene scene = new Scene(surface, 16, 32, 128);
		field(scene, "m_Zb", 320);
		field(scene, "m_Nb", 320);
		field(scene, "rot1024_vp_src", 9);
		for (String name : new String[]{"cameraProjX","cameraProjY","cameraProjZ","rot1024_off_x","rot1024_off_y","rot1024_off_z"})
			field(scene, name, 0);
		field(client, "scene", scene);
		Config.F_CACHE_DIR = Paths.get(mudclient.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent().resolve("Cache").toString();
		field(client, "world", new World(scene, surface, false));
		field(client, "spellCatalog", catalog);
		field(client, "spellFrames", frames);
		field(client, "scaledStaticProjectileSprites", new HashMap<>());
		for (String name : new String[]{"boltCasterProjection","boltVictimProjection","boltTravelProjection"})
			field(client, name, new int[3]);

		ORSCharacter caster = new ORSCharacter(), target = new ORSCharacter();
		caster.currentZ = target.currentZ = 512;
		caster.currentX = 40;
		target.currentX = 180;
		field(client, "playerServer", new ORSCharacter[]{caster});
		field(client, "npcsServer", new ORSCharacter[1]);
		target.attackingNpcServerIndex = -1;
		target.attackingPlayerServerIndex = 0;
		target.incomingProjectileSprite = new SpriteDef("acid", 0, "", 18);
		target.projectileRange = 40;
		client.startAssignedProjectile(target);
		check(target.ownsProjectileVisual, "received projectile uses assignment");
		Method draw = method("drawAssignedSpells", ORSCharacter.class);
		Method tick = method("tickProjectileVisual", ORSCharacter.class);
		draw.invoke(client, target);
		int initial = paintedCenter(surface);
		for (int i = 0; i < 39; i++) tick.invoke(client, target);
		check(target.assignedProjectile.frame() == 9 && target.projectileRange == 1, "last flight frame");
		Arrays.fill(surface.pixelData, 0);
		draw.invoke(client, target);
		check(paintedCenter(surface) > initial + 110, "shot travels across scene");
		tick.invoke(client, target);
		check(target.assignedProjectile.step().sheet == ACID_ENDING && target.assignedProjectile.frame() == 0, "arrival starts burst");
		Arrays.fill(surface.pixelData, 0);
		draw.invoke(client, target);
		int arrival = paintedCenter(surface);
		target.currentX -= 64;
		Arrays.fill(surface.pixelData, 0);
		draw.invoke(client, target);
		check(Math.abs(paintedCenter(surface) - arrival + 64) <= 1, "burst follows moving target");
		for (int i = 0; i < 12; i++) tick.invoke(client, target);
		check(target.assignedProjectile == null, "sequence ends");
		target.incomingProjectileSprite = new SpriteDef("beam", 0, "", 99);
		client.startAssignedProjectile(target);
		Arrays.fill(surface.pixelData, 0);
		draw.invoke(client, target);
		paintedCenter(surface);
		method("startCombatEffect", ORSCharacter.class, int.class).invoke(client, target, 1);
		target.assignedProjectile = null;
		Arrays.fill(surface.pixelData, 0);
		draw.invoke(client, target);
		paintedCenter(surface);
		target.clearTransientVisualState();
		check(target.assignedEffect == null && !target.ownsProjectileVisual, "actor reuse clears visual ownership");
		System.out.println("Passed packaged projectile, arrival, attached effect, beam, and actor cleanup checks.");
	}
}
