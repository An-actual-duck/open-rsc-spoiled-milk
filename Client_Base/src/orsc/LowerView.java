package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import orsc.graphics.three.LowerScenery;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.ORSCharacterDirection;

/** Private Slayer Tower pilot. Draw slots are deliberately separate from all gameplay rosters. */
final class LowerView {
    static final boolean ENABLED = Boolean.getBoolean("spoiledmilk.lowerViewPilot");
    static final int BASE = 500;
    static final int VISUAL_ITEM = -2;
    private static final int LIMIT = 32;
    static final int PLAYER = 0, NPC = 1, DROP = 2;
    private static final class Actor {
        final ORSCharacter sprite = new ORSCharacter();
        int key, x, z, fromX, fromZ, phase, kind, item, story;
    }
    private Actor[] actors = new Actor[3 * LIMIT];
    private Actor[] scratch = new Actor[3 * LIMIT];
    private int count, context, tick, period, level;
    private long received;
    private LowerScenery scenery;

    LowerScenery scenery(LayeredSceneContextState scene) {
        return scene.hasContext() && scene.getSequence() == context && scene.getLogicalLevel() == level
            ? scenery : null;
    }

    void reset() {
        count = 0;
        period = 0;
        scenery = null;
    }

    void read(RSBuffer_Bits wire, int end, LayeredSceneContextState scene) {
        if (!ENABLED || !scene.hasContext() || end - wire.packetEnd < 16 || wire.getUnsignedByte() != 4) return;
        int sequence = wire.get32(), time = wire.get32(), duration = wire.getShort();
        int floor = wire.getUnsignedByte(), players = wire.getUnsignedByte();
        int npcs = wire.getUnsignedByte(), drops = wire.getUnsignedByte();
        int objects = wire.getUnsignedByte();
        if (objects != 255 && objects > LowerScenery.LIMIT) return;
        int size = players + npcs + drops;
        if (sequence != scene.getSequence() || floor != scene.getLogicalLevel()
                || !"global".equals(scene.getWorldSpace()) || floor < 1 || floor > 5
                || players > LIMIT || npcs > LIMIT || drops > LIMIT
                || end - wire.packetEnd != players * 38 + npcs * 12 + drops * 7 + (objects == 255 ? 0 : objects * 4)
                || duration <= 0 || duration > 2000) return;
        if (context != sequence || level != floor) reset();
        if (period != 0 && ((time - tick) & Integer.MAX_VALUE) >= 0x40000000) return;
        for (int i = 0; i < size; i++) {
            if (scratch[i] == null) scratch[i] = new Actor();
            Actor next = scratch[i];
            next.sprite.hasSceneScreenAnchor = false;
            next.sprite.npcId = 0;
            next.kind = i < players ? PLAYER : i < players + npcs ? NPC : DROP;
            next.key = next.kind == DROP ? 0 : wire.get32();
            int x = wire.getShort(), z = wire.getShort();
            next.story = wire.getUnsignedByte();
            if (next.story >= floor || x >= 48 || z < 432 || z > 494) return;
            if (z >= 475 && (next.story != 0 || x < 1 || x > 46
                    || (z < 477 && (x < 11 || x > 33)))) return;
            if (next.kind == DROP) {
                next.item = wire.getShort();
                if (next.item == 65535) next.item = -1;
                else if (next.item >= EntityHandler.itemCount() || next.item >= 10000) return;
                next.fromX = next.x = x * 128 + 64;
                next.fromZ = next.z = z * 128 + 64;
                continue;
            }
            int direction = wire.getUnsignedByte();
            if (direction > 15 || next.key <= 0) return;
            for (int j = 0; j < i; j++) if (scratch[j].key == next.key) return;
            ORSCharacter sprite = next.sprite;
            sprite.direction = ORSCharacterDirection.lookup(direction);
            if (next.kind == NPC) {
                sprite.npcId = wire.getShort();
                if (sprite.npcId >= EntityHandler.npcCount() || EntityHandler.getNpcDef(sprite.npcId) == null) return;
            } else {
                sprite.colourHair = wire.getUnsignedByte();
                sprite.colourTop = wire.getUnsignedByte();
                sprite.colourBottom = wire.getUnsignedByte();
                sprite.colourSkin = wire.getUnsignedByte();
                for (int j = 0; j < 12; j++) {
                    int layer = wire.getShort();
                    if (layer > EntityHandler.animationCount()) return;
                    sprite.layerAnimation[j] = layer;
                }
            }
            next.fromX = next.x = x * 128 + 64;
            next.fromZ = next.z = z * 128 + 64;
            next.phase = 0;
            for (int j = 0; j < count; j++) {
                Actor old = actors[j];
                if (old.story != next.story || old.kind != next.kind || old.key != next.key || old.sprite.npcId != next.sprite.npcId || ((time - tick) & Integer.MAX_VALUE) != 1
                        || Math.abs(old.x - next.x) > 128 || Math.abs(old.z - next.z) > 128) continue;
                next.fromX = old.x;
                next.fromZ = old.z;
                next.phase = (old.phase + distance(old) / 16) % 24;
            }
        }
        if (objects != 255) {
            int[] words = new int[objects];
            for (int i = 0; i < objects; i++) words[i] = wire.get32();
            LowerScenery next = LowerScenery.decode(words, floor);
            if (next == null) return;
            scenery = next;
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
            a.sprite.waypointIndexNext = distance(a) == 0 ? 1 : 0;
            a.sprite.stepFrame = distance(a) == 0 ? 0 : a.phase + distance(a) * elapsed / period / 16;
        }
        return count;
    }

    int kind(int slot) { return actors[slot].kind; }
    int story(int slot) { return actors[slot].story; }
    int item(int slot) { return actors[slot].item; }

    ORSCharacter get(int slot) {
        return slot < 0 || slot >= count ? null : actors[slot].sprite;
    }
}
