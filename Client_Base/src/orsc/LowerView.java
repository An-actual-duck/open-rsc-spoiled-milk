package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.ORSCharacterDirection;

/** Private Slayer Tower pilot. Draw slots are deliberately separate from all gameplay rosters. */
final class LowerView {
    static final boolean ENABLED = Boolean.getBoolean("spoiledmilk.lowerViewPilot");
    static final int BASE = 500;
    private static final int LIMIT = 32;
    private static final class Actor {
        final ORSCharacter sprite = new ORSCharacter();
        int key, x, z, fromX, fromZ, phase;
    }
    private Actor[] actors = new Actor[LIMIT];
    private Actor[] scratch = new Actor[LIMIT];
    private int count, context, tick, period, level;
    private long received;

    void reset() {
        count = 0;
        period = 0;
    }

    void read(RSBuffer_Bits wire, int end, LayeredSceneContextState scene) {
        if (!ENABLED || !scene.hasContext() || end - wire.packetEnd < 13 || wire.getUnsignedByte() != 1) return;
        int sequence = wire.get32(), time = wire.get32(), duration = wire.getShort();
        int floor = wire.getUnsignedByte(), size = wire.getUnsignedByte();
        if (sequence != scene.getSequence() || floor != scene.getLogicalLevel()
                || !"global".equals(scene.getWorldSpace()) || floor < 1 || floor > 5
                || size > LIMIT || end - wire.packetEnd != size * 37 || duration <= 0 || duration > 2000) return;
        if (context != sequence || level != floor) reset();
        if (period != 0 && ((time - tick) & Integer.MAX_VALUE) >= 0x40000000) return;
        for (int i = 0; i < size; i++) {
            if (scratch[i] == null) scratch[i] = new Actor();
            Actor next = scratch[i];
            next.key = wire.get32();
            int x = wire.getShort(), z = wire.getShort(), direction = wire.getUnsignedByte();
            if (x < 1 || x > 46 || z < 477 || z > 479 || direction > 15 || next.key <= 0) return;
            for (int j = 0; j < i; j++) if (scratch[j].key == next.key) return;
            ORSCharacter sprite = next.sprite;
            sprite.direction = ORSCharacterDirection.lookup(direction);
            sprite.colourHair = wire.getUnsignedByte();
            sprite.colourTop = wire.getUnsignedByte();
            sprite.colourBottom = wire.getUnsignedByte();
            sprite.colourSkin = wire.getUnsignedByte();
            for (int j = 0; j < 12; j++) {
                int layer = wire.getShort();
                if (layer > EntityHandler.animationCount()) return;
                sprite.layerAnimation[j] = layer;
            }
            next.fromX = next.x = x * 128 + 64;
            next.fromZ = next.z = z * 128 + 64;
            next.phase = 0;
            for (int j = 0; j < count; j++) {
                Actor old = actors[j];
                if (old.key != next.key || ((time - tick) & Integer.MAX_VALUE) != 1
                        || Math.abs(old.x - next.x) > 128 || Math.abs(old.z - next.z) > 128) continue;
                next.fromX = old.x;
                next.fromZ = old.z;
                next.phase = (old.phase + distance(old) / 16) % 24;
            }
        }
        Actor[] old = actors;
        actors = scratch;
        scratch = old;
        context = sequence;
        tick = time;
        period = duration;
        level = floor;
        received = System.nanoTime();
        count = size;
    }

    private static int distance(Actor a) {
        return Math.max(Math.abs(a.x - a.fromX), Math.abs(a.z - a.fromZ));
    }

    int prepare(LayeredSceneContextState scene) {
        if (count == 0) return 0;
        long age = (System.nanoTime() - received) / 1000000L;
        if (!scene.hasContext() || scene.getSequence() != context || level != scene.getLogicalLevel()
                || age > Math.max(2000, period * 3)) {
            reset();
            return 0;
        }
        int elapsed = (int)Math.min(period, age);
        for (int i = 0; i < count; i++) {
            Actor a = actors[i];
            a.sprite.currentX = a.fromX + (a.x - a.fromX) * elapsed / period;
            a.sprite.currentZ = a.fromZ + (a.z - a.fromZ) * elapsed / period;
            a.sprite.stepFrame = distance(a) == 0 ? 0 : a.phase + distance(a) * elapsed / period / 16;
        }
        return count;
    }

    ORSCharacter get(int slot) {
        return slot < 0 || slot >= count ? null : actors[slot].sprite;
    }
}
