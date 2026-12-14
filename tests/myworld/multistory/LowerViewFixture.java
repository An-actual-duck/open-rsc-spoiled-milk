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
        return ByteBuffer.allocate(256).put((byte)5).putInt(1).putInt(tick).putShort((short)600)
            .put((byte)1).put((byte)players).put((byte)npcs).put((byte)drops).put((byte)255);
    }

    private static void send(LowerView view, LayeredSceneContextState scene, ByteBuffer sample) {
        RSBuffer_Bits wire = new RSBuffer_Bits(sample.position());
        System.arraycopy(sample.array(), 0, wire.dataBuffer, 0, sample.position());
        view.read(wire, sample.position(), scene);
    }

    private static ByteBuffer npc(ByteBuffer sample, int key) {
        return sample.putInt(key).putShort((short)23).putShort((short)475).put((byte)0).put((byte)2).putInt(0).putShort((short)1);
    }

    private static ByteBuffer drop(ByteBuffer sample, int x) {
        return sample.putShort((short)x).putShort((short)475).put((byte)0).putShort((short)10);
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
        ByteBuffer mixed = header(101, 1, 1, 1);
        mixed.putInt(1).putShort((short)20).putShort((short)479).put((byte)0).put((byte)1).putInt(0).put(new byte[28]);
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
        send(view, scene, header(105, 0, 0, 0).put(15, (byte)1).putInt(24 << 25 | 55 << 19));
        Object tree = view.scenery(scene);
        check(tree != null, "missing scenery");
        send(view, scene, header(106, 0, 0, 0));
        check(tree == view.scenery(scene), "unchanged scenery discarded");
        send(view, scene, header(107, 0, 0, 0).put(15, (byte)1).putInt(48 << 25));
        check(tree == view.scenery(scene), "out-of-window scenery accepted");
        send(view, scene, header(108, 0, 0, 0).put(15, (byte)0));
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
        fight.put(25, (byte)0x32).put(44, (byte)1).put(45, (byte)13);
        send(view, scene, fight);
        check(view.prepare(scene) == 2 && view.get(0).attackFrame(System.currentTimeMillis()) > 0
            && view.source(1) == 0 && view.get(1).projectileRange == 40, "attack and projectile");
        view.tickCombat();
        send(view, scene, fight);
        check(view.get(1).projectileRange == 39, "duplicate tick replayed projectile");
        send(view, scene, npc(npc(header(103, 0, 2, 0), 4), 3));
        check(view.source(0) == 1 && view.get(0).projectileRange == 39, "roster reorder");
        send(view, scene, npc(header(104, 0, 1, 0), 4).put(28, (byte)2));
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
        System.out.println("Mixed street samples, rejection, removal and scene change passed");
    }
}
