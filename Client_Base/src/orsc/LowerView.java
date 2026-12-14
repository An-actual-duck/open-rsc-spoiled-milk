package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES;
import orsc.graphics.three.LowerScenery;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.ORSCharacterDirection;

/** Private Slayer Tower pilot. Draw slots are deliberately separate from all gameplay rosters. */
final class LowerView {
    static final boolean ENABLED = Boolean.getBoolean("spoiledmilk.lowerViewPilot");
    static final int BASE = 500;
    static final int VISUAL_ITEM = -2;
    private static final int LIMIT = 32;
    static final int COMBAT_SLOTS = 2 * LIMIT;
    private final mudclient client;

    LowerView(mudclient client) {
        this.client = client;
    }

    static final int PLAYER = 0, NPC = 1, DROP = 2;
    private static final class Actor {
        final ORSCharacter sprite = new ORSCharacter();
        int sourceKey, sourceSlot, projectile;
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
        if (!ENABLED || !scene.hasContext() || end - wire.packetEnd < 16 || wire.getUnsignedByte() != 5) return;
        int sequence = wire.get32(), time = wire.get32(), duration = wire.getShort();
        int floor = wire.getUnsignedByte(), players = wire.getUnsignedByte();
        int npcs = wire.getUnsignedByte(), drops = wire.getUnsignedByte();
        int objects = wire.getUnsignedByte();
        if (objects != 255 && objects > LowerScenery.LIMIT) return;
        int size = players + npcs + drops;
        if (sequence != scene.getSequence() || floor != scene.getLogicalLevel()
                || !"global".equals(scene.getWorldSpace()) || floor < 1 || floor > 5
                || players > LIMIT || npcs > LIMIT || drops > LIMIT
                || end - wire.packetEnd != players * 42 + npcs * 16 + drops * 7 + (objects == 255 ? 0 : objects * 4)
                || duration <= 0 || duration > 2000) return;
        if (context != sequence || level != floor) reset();
        if (period != 0 && ((time - tick) & Integer.MAX_VALUE) >= 0x40000000) return;
        if (period != 0 && time == tick) return;
        long now = System.currentTimeMillis();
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
            int flags = wire.getUnsignedByte(), direction = flags & 15, attack = flags >>> 4;
            int held = wire.getShort();
            next.sourceSlot = wire.getUnsignedByte() - 1;
            next.projectile = wire.getUnsignedByte();
            if (next.key <= 0 || attack > 8 || (held != 0 && (attack == 0 || next.kind != PLAYER
                    || (held >>> 12) >= 12 || (held & 4095) > EntityHandler.animationCount()))) return;
            if (next.sourceSlot >= players + npcs || (next.sourceSlot < 0 ? next.projectile != 0
                    : next.projectile >= EntityHandler.projectiles.size())) return;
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
            next.sourceKey = 0;
            sprite.projectileRange = 0;
            sprite.assignedProjectile = null;
            sprite.ownsProjectileVisual = false;
            sprite.projectileImpactTime = 0;
            sprite.projectileImpactId = -1;
            sprite.projectileMirrored = false;
            sprite.inheritLowerPose(null);
            sprite.currentX = next.x;
            sprite.currentZ = next.z;
            for (int j = 0; j < count; j++) {
                Actor old = actors[j];
                if (old.story != next.story || old.kind != next.kind || old.key != next.key || old.sprite.npcId != next.sprite.npcId || ((time - tick) & Integer.MAX_VALUE) != 1
                        || Math.abs(old.x - next.x) > 128 || Math.abs(old.z - next.z) > 128) continue;
                sprite.inheritLowerPose(old.sprite);
                next.sourceKey = old.sourceKey;
                sprite.incomingProjectileSprite = old.sprite.incomingProjectileSprite;
                sprite.incomingBowArrow = old.sprite.incomingBowArrow;
                sprite.projectileRange = old.sprite.projectileRange;
                sprite.assignedProjectile = old.sprite.assignedProjectile;
                sprite.ownsProjectileVisual = old.sprite.ownsProjectileVisual;
                sprite.projectileImpactTime = old.sprite.projectileImpactTime;
                sprite.projectileImpactId = old.sprite.projectileImpactId;
                sprite.projectileMirrored = old.sprite.projectileMirrored;
                next.fromX = old.x;
                next.fromZ = old.z;
                next.phase = (old.phase + distance(old) / 16) % 24;
            }
            if (attack != 0) sprite.startThrowPose(attack - 1, now, held);
        }
        for (int i = 0; i < players + npcs; i++) {
            Actor victim = scratch[i];
            if (victim.sourceSlot < 0) continue;
            Actor caster = scratch[victim.sourceSlot];
            if (caster.story != victim.story) return;
            victim.sourceKey = caster.key;
            ORSCharacter target = victim.sprite;
            target.incomingProjectileSprite = EntityHandler.projectiles.get(victim.projectile);
            target.projectileRange = mudclient.PROJECTILE_TICKS;
            target.incomingBowArrow = false;
            target.projectileMirrored = false;
            client.startLowerSpell(target);
            if (caster.kind == NPC) {
                caster.sprite.npcProjectileAttackStartedMillis = now;
            } else if (target.incomingProjectileSprite != null && mudclient.isBowProjectile(target.incomingProjectileSprite.id)) {
                target.incomingBowArrow = true;
                caster.sprite.shortbowShot = victim.projectile == PROJECTILE_TYPES.SHORTBOW_ARROW.id();
                caster.sprite.startBowShot(target);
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
        for (int i = 0; i < players + npcs; i++) {
            Actor victim = actors[i];
            if (victim.sprite.projectileRange <= 0 && victim.sprite.assignedProjectile == null) continue;
            victim.sourceSlot = -1;
            for (int j = 0; j < players + npcs; j++) {
                if (actors[j].key == victim.sourceKey && actors[j].story == victim.story) victim.sourceSlot = j;
            }
            if (victim.sourceSlot < 0) {
                victim.sprite.projectileRange = 0;
                victim.sprite.assignedProjectile = null;
                victim.sprite.ownsProjectileVisual = false;
            }
        }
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

    void tickCombat() {
        for (int i = 0; i < count; i++) {
            if (actors[i].kind == DROP) continue;
            ORSCharacter actor = actors[i].sprite;
            actor.tickBowShot();
            client.tickProjectileVisual(actor);
        }
    }

    int source(int slot) { return actors[slot].sourceSlot; }
    int kind(int slot) { return actors[slot].kind; }
    int story(int slot) { return actors[slot].story; }
    int item(int slot) { return actors[slot].item; }

    ORSCharacter get(int slot) {
        return slot < 0 || slot >= count ? null : actors[slot].sprite;
    }
}
