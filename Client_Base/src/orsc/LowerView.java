package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import com.openrsc.client.entityhandling.EntityHandler.PROJECTILE_TYPES;
import orsc.graphics.three.LowerScenery;
import orsc.buffers.RSBuffer_Bits;
import orsc.enumerations.ORSCharacterDirection;

/** Private Slayer Tower pilot. Draw slots are deliberately separate from all gameplay rosters. */
final class LowerView {
    static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("spoiledmilk.lowerViewPilot", "true"));
    static final int BASE = 500;
    static final int VISUAL_ITEM = -2;
    private static final int LIMIT = 32;
    static final int COMBAT_SLOTS = 2 * LIMIT;
    private final mudclient client;

    LowerView(mudclient client) {
        this.client = client;
    }

    static final int PLAYER = 0, NPC = 1, DROP = 2;
    // A multiple of the 24-frame player cycle and common four-pose NPC cycles.
    private static final int PHASE_WRAP = 100800;
    private static final class Actor {
        final ORSCharacter sprite = new ORSCharacter();
        int sourceKey, sourceSlot, projectile;
        int key, x, z, fromX, fromZ, phase, kind, item, story;
        int walkMillis, stride;
        long started;

        int elapsed(long now) {
            return (int)Math.min(walkMillis, Math.max(0, (now - started) / 1000000L));
        }

        void position(long now) {
            int t = elapsed(now);
            sprite.currentX = fromX + (x - fromX) * t / walkMillis;
            sprite.currentZ = fromZ + (z - fromZ) * t / walkMillis;
            sprite.waypointIndexNext = stride != 0 && t < walkMillis ? 0 : 1;
            sprite.stepFrame = phase + stride * t / walkMillis;
        }

        // Only interpolate a confirmed adjacent step. A roster refresh can arrive mid-stride.
        void moveFrom(Actor old, int destX, int destZ, int millis, long now) {
            int dx = Math.abs(old.x - destX), dz = Math.abs(old.z - destZ);
            if (dx == 0 && dz == 0) {
                fromX = old.fromX;
                fromZ = old.fromZ;
                phase = old.phase;
                stride = old.stride;
                started = old.started;
                walkMillis = old.walkMillis;
            } else if (dx <= 128 && dz <= 128) {
                int t = old.elapsed(now);
                fromX = old.fromX + (old.x - old.fromX) * t / old.walkMillis;
                fromZ = old.fromZ + (old.z - old.fromZ) * t / old.walkMillis;
                phase = (old.phase + old.stride * t / old.walkMillis) % PHASE_WRAP;
                // Street actors advance one walk frame per axis per 60 Hz update.
                stride = Math.max(1, millis * 60 / 1000) * (dx != 0 && dz != 0 ? 2 : 1);
                started = now;
                walkMillis = millis;
            } else {
                fromX = destX;
                fromZ = destZ;
                phase = stride = 0;
                walkMillis = millis;
            }
            x = destX;
            z = destZ;
            position(now);
        }
    }
    private Actor[] actors = new Actor[3 * LIMIT];
    private Actor[] scratch = new Actor[3 * LIMIT];
    private int count, context, tick, period, level, moveSequence;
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
        read(wire, end, scene, System.nanoTime());
    }

    void read(RSBuffer_Bits wire, int end, LayeredSceneContextState scene, long nanos) {
        if (!ENABLED || !scene.hasContext() || end - wire.packetEnd < 16 || wire.getUnsignedByte() != 8) return;
        int sequence = wire.get32(), time = wire.get32(), duration = wire.getShort();
        int floor = wire.getUnsignedByte();
        if (duration == 0) {
            if (floor == level && level == scene.getLogicalLevel() && context == sequence
                    && sequence == scene.getSequence() && "global".equals(scene.getWorldSpace())
                    && time == tick && period != 0) readSteps(wire, end, nanos, scene);
            return;
        }
        if (end - wire.packetEnd < 5) return;
        int players = wire.getUnsignedByte();
        int npcs = wire.getUnsignedByte(), drops = wire.getUnsignedByte();
        int objects = wire.getShort();
        if (objects != 65535 && objects > LowerScenery.LIMIT) return;
        int size = players + npcs + drops;
        if (sequence != scene.getSequence() || floor != scene.getLogicalLevel()
                || !"global".equals(scene.getWorldSpace()) || floor < 1 || floor > 5
                || players > LIMIT || npcs > LIMIT || drops > LIMIT
                || end - wire.packetEnd != players * 44 + npcs * 18 + drops * 7 + (objects == 65535 ? 0 : objects * 4)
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
            if (!validTile(scene, x, z, next.story, floor)) return;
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
            next.walkMillis = wire.getShort();
            if (next.walkMillis < 1 || next.walkMillis > 2000) return;
            if (next.key <= 0 || attack > 8 || (held != 0 && (attack == 0 || (next.kind == PLAYER
                    && ((held >>> 12) >= 12 || (held & 4095) > EntityHandler.animationCount()))))) return;
            if (next.sourceSlot >= players + npcs || (next.sourceSlot < 0 ? next.projectile != 0
                    : next.projectile >= EntityHandler.projectiles.size())) return;
            for (int j = 0; j < i; j++) if (scratch[j].key == next.key) return;
            ORSCharacter sprite = next.sprite;
            sprite.direction = ORSCharacterDirection.lookup(direction);
            if (next.kind == NPC) {
                sprite.npcId = wire.getShort();
                if (held != 0 && (sprite.npcId != com.openrsc.client.entityhandling.SlayerMovementPreview.SHUTEN_DOJI.npcId
                        || held < 1 || held > 2)) return;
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
            next.phase = next.stride = 0;
            next.started = nanos;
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
                next.moveFrom(old, next.x, next.z, next.walkMillis, nanos);
            }
            if (attack != 0) {
                if (next.kind == NPC && held != 0) sprite.startShutenPose(attack - 1, now, held);
                else sprite.startThrowPose(attack - 1, now, held);
            }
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
        if (objects != 65535) {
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
        received = nanos;
        moveSequence = 0;
        count = size;
        bindSources();
    }

    private void bindSources() {
        for (int i = 0; i < count && actors[i].kind != DROP; i++) {
            Actor victim = actors[i];
            if (victim.sprite.projectileRange <= 0 && victim.sprite.assignedProjectile == null) continue;
            victim.sourceSlot = -1;
            for (int j = 0; j < count && actors[j].kind != DROP; j++) {
                if (actors[j].key == victim.sourceKey && actors[j].story == victim.story) victim.sourceSlot = j;
            }
            if (victim.sourceSlot < 0) {
                victim.sprite.projectileRange = 0;
                victim.sprite.assignedProjectile = null;
                victim.sprite.ownsProjectileVisual = false;
            }
        }
    }

    interface Opening {
        boolean visible(int tileX, int tileZ);
    }

    // Walk the grid at the exact boundary crossings. Sampling at fixed intervals
    // can miss a covered corner when either actor is partway through a step.
    static boolean exposedSpan(int x, int z, int endX, int endZ, Opening opening) {
        int u = x >> 7, v = z >> 7;
        int sx = Integer.compare(endX, x), sz = Integer.compare(endZ, z);
        long dx = Math.abs((long)endX - x), dz = Math.abs((long)endZ - z);
        long nextX = sx > 0 ? 128 - (x & 127) : x & 127;
        long nextZ = sz > 0 ? 128 - (z & 127) : z & 127;
        while (opening.visible(u, v)) {
            boolean moreX = u != (endX >> 7), moreZ = v != (endZ >> 7);
            if (!moreX && !moreZ) return true;
            int first = !moreX ? 1 : !moreZ ? -1 : Long.compare(nextX * dz, nextZ * dx);
            if (first == 0 && (!opening.visible(u + sx, v) || !opening.visible(u, v + sz))) return false;
            if (first <= 0) { u += sx; nextX += 128; }
            if (first >= 0) { v += sz; nextZ += 128; }
        }
        return false;
    }

    private static boolean validTile(LayeredSceneContextState scene, int x, int z, int story, int floor) {
        // Use the observer's projection, matching RegionManager. The general
        // atlas treats the dedicated tower as empty and vice versa.
        if (scene.getLogicalX() < 2 || scene.getLogicalX() > 42
                || scene.getLogicalY() < 432 || scene.getLogicalY() > 476)
            return orsc.graphics.three.UpperWorld.valid(x, z, story, floor);
        if (story >= floor || x >= 95 || z < 384 || z >= 527) return false;
        if (x >= 48 || z < 432 || z >= 477) return story == 0;
        return z < 475 || (story == 0 && x >= 11 && x <= 33);
    }

    private void readSteps(RSBuffer_Bits wire, int end, long now, LayeredSceneContextState scene) {
        int serial = wire.getShort(), size = wire.getUnsignedByte();
        if (serial <= moveSequence || size < 1 || size > COMBAT_SLOTS || end - wire.packetEnd != size * 12) return;
        // Validate the entire batch before touching a live actor.
        for (int i = 0; i < size; i++) {
            if (scratch[i] == null) scratch[i] = new Actor();
            Actor step = scratch[i];
            step.key = wire.get32();
            step.x = wire.getShort();
            step.z = wire.getShort();
            step.story = wire.getUnsignedByte();
            int direction = wire.getUnsignedByte();
            step.walkMillis = wire.getShort();
            if (step.key <= 0 || direction > 15 || step.walkMillis > 2000
                    || (step.walkMillis != 0 && !validTile(scene, step.x, step.z, step.story, level))) return;
            for (int j = 0; j < i; j++) if (scratch[j].key == step.key) return;
            step.sprite.direction = ORSCharacterDirection.lookup(direction);
        }
        moveSequence = serial;
        boolean removed = false;
        for (int i = 0; i < size; i++) {
            Actor step = scratch[i];
            for (int j = 0; j < count && actors[j].kind != DROP; j++) {
                Actor actor = actors[j];
                if (actor.key != step.key) continue;
                if (step.walkMillis == 0 || actor.story != step.story) {
                    count--;
                    System.arraycopy(actors, j + 1, actors, j, count - j);
                    actors[count] = actor;
                    removed = true;
                } else {
                    actor.sprite.direction = step.sprite.direction;
                    actor.moveFrom(actor, step.x * 128 + 64, step.z * 128 + 64, step.walkMillis, now);
                }
                break;
            }
        }
        if (removed) bindSources();
    }

    int prepare(LayeredSceneContextState scene) {
        return prepare(scene, System.nanoTime());
    }

    int prepare(LayeredSceneContextState scene, long now) {
        if (count == 0) return 0;
        long age = (now - received) / 1000000L;
        if (!scene.hasContext() || scene.getSequence() != context || level != scene.getLogicalLevel()
                || age > Math.max(2000, period * 3)) {
            reset();
            return 0;
        }
        for (int i = 0; i < count; i++) {
            Actor a = actors[i];
            if (a.kind == DROP) {
                a.sprite.currentX = a.x;
                a.sprite.currentZ = a.z;
            } else a.position(now);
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
