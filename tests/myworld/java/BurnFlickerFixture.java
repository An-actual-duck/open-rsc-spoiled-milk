package orsc;

import com.openrsc.client.model.Sprite;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Run at the checkout root with the player asset loader. */
public final class BurnFlickerFixture {
    public static void main(String[] args) {
        Sprite[] frames = new Sprite[64];
        int count = MatchedSpellArt.load(MatchedSpellArt.Role.ON_ENTITY,
            mudclient.COMBAT_EFFECT_BURN_PULSE, new ClientExternalAssetLoader(), frames);
        if (count != 8) throw new AssertionError("Expected eight flame frames, got " + count);
        Set<Integer> hashes = new HashSet<>();
        for (int i=0; i<count; i++) {
            int[] pixels = frames[i].getPixels();
            long painted = Arrays.stream(pixels).filter(p -> p != 0).count();
            if (painted == 0 || painted > 16*16 || !hashes.add(Arrays.hashCode(pixels)))
                throw new AssertionError("Invalid Burn frame " + i + " coverage " + painted);
        }
        System.out.println("PASS eight distinct compact Burn frames");
    }
}
