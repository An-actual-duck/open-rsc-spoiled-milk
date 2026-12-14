package orsc;

import orsc.multiclient.ClientPort;
import java.lang.reflect.Proxy;

import com.openrsc.client.entityhandling.EntityHandler;
import orsc.buffers.RSBuffer_Bits;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

/** Bounded, visual-only street samples across roster and context changes. */
public final class LowerViewFixture {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static ByteBuffer header(int tick, int players, int npcs, int drops) {
        return ByteBuffer.allocate(4096).put((byte)7).putInt(1).putInt(tick).putShort((short)600)
            .put((byte)1).put((byte)players).put((byte)npcs).put((byte)drops).putShort((short)65535);
    }

    private static void send(LowerView view, LayeredSceneContextState scene, ByteBuffer sample) {
        send(view, scene, sample, System.nanoTime());
    }

    private static void send(LowerView view, LayeredSceneContextState scene, ByteBuffer sample, long nanos) {
        RSBuffer_Bits wire = new RSBuffer_Bits(sample.position());
        System.arraycopy(sample.array(), 0, wire.dataBuffer, 0, sample.position());
        view.read(wire, sample.position(), scene, nanos);
    }

    private static ByteBuffer npc(ByteBuffer sample, int key) {
        return sample.putInt(key).putShort((short)23).putShort((short)475).put((byte)0).put((byte)2).putInt(0).putShort((short)430).putShort((short)1);
    }

    private static ByteBuffer drop(ByteBuffer sample, int x) {
        return sample.putShort((short)x).putShort((short)475).put((byte)0).putShort((short)10);
    }

    private static ByteBuffer step(int tick, int serial, int x, int z, int millis) {
        return ByteBuffer.allocate(64).put((byte)7).putInt(1).putInt(tick).putShort((short)0)
            .put((byte)1).putShort((short)serial).put((byte)1)
            .putInt(3).putShort((short)x).putShort((short)z).put((byte)0).put((byte)2).putShort((short)millis);
    }

    private static void walk(LowerView view, LayeredSceneContextState scene) {
        long t = 10000000000L;
        view.reset();
        send(view, scene, npc(header(201, 0, 1, 0), 3), t);
        send(view, scene, step(201, 1, 24, 475, 430), t);
        view.prepare(scene, t + 215000000L);
        check(view.get(0).currentX == 24 * 128 && view.get(0).stepFrame == 12, "walk midpoint");
        send(view, scene, step(201, 2, 25, 475, 430), t + 430000000L);
        send(view, scene, step(201, 1, 23, 475, 430), t + 450000000L);
        send(view, scene, npc(header(202, 0, 1, 0), 3).putShort(21, (short)25), t + 600000000L);
        send(view, scene, step(201, 3, 23, 475, 430), t + 620000000L);
        view.prepare(scene, t + 645000000L);
        check(view.get(0).currentX == 25 * 128 && view.get(0).stepFrame == 37, "refresh restarted stride");
        send(view, scene, step(202, 1, 25, 476, 344), t + 860000000L);
        view.prepare(scene, t + 1032000000L);
        check(view.get(0).currentX == 25 * 128 + 64 && view.get(0).currentZ == 476 * 128,
            "corner or accelerated step");
        send(view, scene, step(202, 2, 96, 476, 430), t + 1040000000L);
        view.prepare(scene, t + 1204000000L);
        check(view.get(0).currentZ == 476 * 128 + 64 && view.get(0).stepFrame == 70, "invalid step or stop");
        send(view, scene, step(202, 2, 0, 0, 0), t + 1210000000L);
        check(view.prepare(scene, t + 1210000000L) == 0, "covered actor retained");
        send(view, scene, step(202, 3, 25, 475, 430), t + 1250000000L);
        check(view.get(0) == null, "delta created an actor");

        // A blocked output channel skips samples. The first full snapshot after
        // recovery and the empty withdrawal may both keep the old scene ID.
        long recovered = t + 5000000000L;
        send(view, scene, npc(header(203, 0, 1, 0), 3), t + 1400000000L);
        check(view.prepare(scene, recovered) == 0, "expired actor survived congestion");
        send(view, scene, npc(header(211, 0, 1, 0), 9).putShort(21, (short)28)
            .putShort(15, (short)1).putInt((103 * 96 + 24) << 16), recovered);
        Object restored = view.scenery(scene);
        check(view.prepare(scene, recovered) == 1 && view.get(0).currentX == 28 * 128 + 64
            && restored != null, "snapshot did not restore current state");
        send(view, scene, header(212, 0, 0, 0).putShort(15, (short)0), recovered);
        send(view, scene, step(211, 1, 27, 475, 430), recovered);
        check(view.prepare(scene, recovered) == 0 && restored != view.scenery(scene),
            "withdrawal failed inside the same scene");
    }

    public static void main(String[] args) {
        // Client initialization starts background threads, including on assertion failure.
        try {
            verify();
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void verify() throws Exception {
        LowerView.Opening gap = (x, z) -> x != 1 || z != 0;
        check(LowerView.exposedSpan(32, 192, 292, 192, gap), "open beam rejected");
        check(LowerView.exposedSpan(128, 255, 128, 128, gap), "single tile beam");
        check(!LowerView.exposedSpan(64, 64, 340, 64, gap), "horizontal cover");
        check(!LowerView.exposedSpan(320, 320, 64, 64, gap), "diagonal corner");
        check(!LowerView.exposedSpan(127, 126, 130, 130, gap), "partial step corner");
        check(!LowerView.exposedSpan(128, 128, 128, 127, gap), "negative boundary");
        for (String name : new String[]{"loadProjectiles", "loadNpcDefinitions1", "loadItemDefinitions", "loadGameObjectDefinitionsA"}) {
            Method load = EntityHandler.class.getDeclaredMethod(name);
            load.setAccessible(true);
            load.invoke(null);
        }
        ClientPort port = (ClientPort) Proxy.newProxyInstance(LowerViewFixture.class.getClassLoader(),
            new Class<?>[]{ClientPort.class}, (proxy, method, params) ->
                method.getName().equals("getCacheLocation") ? "Client_Base/Cache/" : null);
        LowerView view = new LowerView(new mudclient(port));
        LayeredSceneContextState scene = new LayeredSceneContextState();
        scene.accept(1, 1, 100, "global", 22, 472, 1, 22, 1416);
        // More than one byte of scenery, including distant cells and a negative
        // sector-relative row. Reject both a truncated list and an upper address.
        ByteBuffer large = header(90, 0, 0, 0).putShort(15, (short)401);
        for (int i = 0; i < 401; i++)
            large.putInt(((i / 40 + 120) * 96 + i % 40) << 16);
        send(view, scene, large);
        Object wide = view.scenery(scene);
        check(wide != null, "wide scenery missing");
        send(view, scene, header(91, 0, 0, 0).putShort(15, (short)401).putInt(0));
        send(view, scene, header(92, 0, 0, 0).putShort(15, (short)1).putInt(96 * 144 << 16));
        check(view.scenery(scene) == wide, "invalid scenery replaced good cells");
        send(view, scene, header(93, 0, 0, 0).putShort(15, (short)1).putInt(53 << 16));
        check(view.scenery(scene) != wide, "northern scenery missing");
        view.reset();
        ByteBuffer mixed = header(101, 1, 1, 1);
        mixed.putInt(1).putShort((short)20).putShort((short)479).put((byte)0).put((byte)1).putInt(0).putShort((short)430).put(new byte[28]);
        send(view, scene, drop(npc(mixed, 2), 21));
        check(view.prepare(scene) == 3 && view.kind(0) == LowerView.PLAYER
            && view.kind(1) == LowerView.NPC && view.get(1).npcId == 1
            && view.kind(2) == LowerView.DROP && view.item(2) == 10, "mixed sample");
        send(view, scene, header(102, 0, 0, 1));
        send(view, scene, drop(header(102, 0, 0, 1), 6));
        send(view, scene, npc(npc(header(102, 0, 2, 0), 2), 2));
        send(view, scene, header(99, 0, 0, 0));
        check(view.prepare(scene) == 3 && view.item(2) == 10, "invalid update replaced display");
        send(view, scene, npc(header(102, 0, 1, 0), 2));
        check(view.prepare(scene) == 1 && view.kind(0) == LowerView.NPC && view.get(1) == null, "slot change");
        send(view, scene, header(103, 0, 0, 0));
        check(view.prepare(scene) == 0, "empty sample retained actors");
        send(view, scene, drop(header(104, 0, 0, 1), 22));
        check(view.prepare(scene) == 1 && view.kind(0) == LowerView.DROP, "drop only");
        send(view, scene, header(105, 0, 0, 0).putShort(15, (short)1).putInt((103 * 96 + 24) << 16));
        Object tree = view.scenery(scene);
        check(tree != null, "missing scenery");
        send(view, scene, header(106, 0, 0, 0));
        check(tree == view.scenery(scene), "unchanged scenery discarded");
        send(view, scene, header(107, 0, 0, 0).putShort(15, (short)1).putInt(95 << 16));
        check(tree == view.scenery(scene), "out-of-window scenery accepted");
        send(view, scene, header(108, 0, 0, 0).putShort(15, (short)0));
        check(tree != view.scenery(scene), "empty scenery ignored");
        scene.accept(1, 2, 109, "global", 22, 472, 0, 22, 472);
        check(view.prepare(scene) == 0 && view.get(0) == null && view.scenery(scene) == null, "old scene leaked");
        LayeredSceneContextState upper = new LayeredSceneContextState();
        upper.accept(1, 1, 100, "global", 37, 471, 2, 37, 2359);
        for (int story : new int[]{1, 2, 3}) {
            send(view, upper, header(100 + story, 0, 0, 1).put(11, (byte)2)
                .putShort((short)38).putShort((short)473).put((byte)story).putShort((short)10));
            check(view.prepare(upper) == 1 && view.story(0) == 1, "intermediate story validation");
        }
        scene = new LayeredSceneContextState();
        scene.accept(1, 1, 100, "global", 22, 472, 1, 22, 1416);
        ByteBuffer fight = npc(npc(header(102, 0, 2, 0), 3), 4);
        // First actor attacks, second receives an arrow from visual slot one.
        fight.put(26, (byte)0x32).put(47, (byte)1).put(48, (byte)13);
        send(view, scene, fight);
        check(view.prepare(scene) == 2 && view.get(0).attackFrame(System.currentTimeMillis()) > 0
            && view.source(1) == 0 && view.get(1).projectileRange == 40, "attack and projectile");
        view.tickCombat();
        send(view, scene, fight);
        check(view.get(1).projectileRange == 39, "duplicate tick replayed projectile");
        send(view, scene, npc(npc(header(103, 0, 2, 0), 4), 3));
        check(view.source(0) == 1 && view.get(0).projectileRange == 39, "roster reorder");
        send(view, scene, npc(header(104, 0, 1, 0), 4).put(29, (byte)2));
        check(view.get(1) != null, "invalid source replaced roster");
        ORSCharacter hit = view.get(0);
        hit.projectileRange = 40;
        hit.assignedProjectile = new SpellAnimation.Playback(new SpellAnimationCatalog(false)
            .projectiles.get(48), null, 40);
        hit.ownsProjectileVisual = true;
        for (int i = 0; i < 40; i++) view.tickCombat();
        check(hit.projectileRange == 0 && hit.assignedProjectile.step().sheet.path.contains("Hit"),
            "multi-stage playback stopped before impact");
        hit.projectileImpactTime = 9;
        hit.projectileImpactId = 18;
        send(view, scene, npc(npc(header(104, 0, 2, 0), 3), 4));
        check(view.source(1) == 0 && view.get(1).assignedProjectile == hit.assignedProjectile
            && view.get(1).projectileImpactTime == 9, "arrival lost after reorder");
        send(view, scene, npc(header(105, 0, 1, 0), 4));
        check(view.get(0).assignedProjectile == null, "hidden source retained assignment");
        check(view.get(0).projectileRange == 0, "hidden projectile source");
        send(view, scene, npc(header(106, 0, 1, 0), 8));
        check(view.get(0).attackFrame(System.currentTimeMillis()) == 0, "replacement inherited attack");
        check(view.get(0).projectileImpactTime == 0, "replacement inherited impact");
        walk(view, scene);
        System.out.println("Street motion, combat, rejection, removal and scene change passed");
    }
}
