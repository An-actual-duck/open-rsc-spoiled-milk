package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.model.Sprite;
import orsc.multiclient.ClientPort;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Base64;

/** Compare two packaged client versions from an empty working directory with the same cache. */
public final class SpellArtSnapshot {
	public static void main(String[] args) throws Exception {
		ClientPort port = (ClientPort) Proxy.newProxyInstance(SpellArtSnapshot.class.getClassLoader(),
			new Class<?>[]{ClientPort.class}, (proxy, method, params) ->
				method.getName().equals("getCacheLocation") ? args[0] : null);
		mudclient client = new mudclient(port);
		Config.F_CACHE_DIR = args[0];
		EntityHandler.load(true);
		for (String name : new String[]{"loadExternalCombatEffectSprites", "loadExternalProjectileEffectSprites"}) {
			Method load = mudclient.class.getDeclaredMethod(name);
			load.setAccessible(true);
			load.invoke(client);
		}
		for (String channel : new String[]{"combatEffectSprites", "projectileEffectSprites", "projectileImpactSprites"}) {
			Field field = mudclient.class.getDeclaredField(channel);
			field.setAccessible(true);
			Sprite[][] sprites = (Sprite[][]) field.get(client);
			for (int i = 0; i < sprites.length; i++) {
				MessageDigest hash = MessageDigest.getInstance("SHA-256");
				int count = 0;
				for (Sprite sprite : sprites[i]) {
					if (sprite == null) continue;
					count++;
					ByteBuffer data = ByteBuffer.allocate(4 * (7 + sprite.getPixels().length));
					data.putInt(sprite.getWidth()).putInt(sprite.getHeight())
						.putInt(sprite.getXShift()).putInt(sprite.getYShift()).putInt(sprite.getSomething1())
						.putInt(sprite.getSomething2()).putInt(sprite.requiresShift() ? 1 : 0);
					for (int pixel : sprite.getPixels()) data.putInt(pixel);
					hash.update(data.array());
				}
				System.out.println("DIGEST\t" + channel + "\t" + i + "\t" + count + "\t"
					+ Base64.getEncoder().encodeToString(hash.digest()));
			}
		}
		System.exit(0); // The client constructor starts background threads.
	}
}
