package orsc.graphics.three;

import orsc.graphics.Renderer2DFrame;
import orsc.graphics.two.MudClientGraphics;

/** Check all eight placement rotations against the native scene's sprite submissions. */
public final class SnowMachineFixture {
    private static void check(boolean pass, String why) {
        if (!pass) throw new AssertionError(why);
    }

    public static void main(String[] args) {
        System.setProperty("spoiledmilk.renderer3DGeometryCapture", "true");
        System.setProperty("spoiledmilk.openglWorldSpritesVisible", "true");
        MudClientGraphics graphics = new MudClientGraphics(640, 640, 1);
        Scene scene = new Scene(graphics, 8, 256, 48);
        scene.setMidpoints(320, true, 640, 320, 320, 9, 320);
        scene.fogEntityDistance = 4000;
        scene.setCamera(0, -140, 0, 960, 160, 0, 940);
        check(!SnowMachine.isSnow(51151) && !SnowMachine.isSnow(51200), "Reserved sprite range");
        int previous = 0;
        for (int n = 0; n < 120; n++) {
            int[] east = new int[26], north = new int[26];
            for (int dir = 0; dir < 8; dir++) {
                graphics.beginRenderer2DFrame();
                graphics.setRenderer2DPhase(Renderer2DFrame.Phase.SCENE);
                scene.reduceSprites((byte) 67, previous);
                check(scene.m_T.faceHead == 0, "Particles leaked from previous frame");
                previous = SnowMachine.draw(scene, 10000 + 20*n, 440, 440, dir, 0, 0, 0, 26);
                check(previous >= 22 && previous <= 26, "Unexpected plume density");
                scene.forceLegacyWorldRasterOnce();
                scene.endScene(0);
                Renderer3DFrame frame = scene.getRenderer3DFrame();
                check(frame.getWorldSpriteSnapshotCount() == previous, "Missing snow sprites");
                for (Renderer3DFrame.WorldSpriteSnapshot snapshot : frame.getWorldSpriteSnapshots()) {
                    check(!snapshot.isPickable() && snapshot.getLayerCount() == 1, "Snow interception or missing layer");
                }
                double a = dir * Math.PI / 4;
                int i = 0;
                for (Renderer3DFrame.SpriteSubmission drop : frame.getSpriteSubmissions()) {
                    check(SnowMachine.isSnow(drop.getSpriteId()), "Invalid mask");
                    if (dir == 0) {
                        east[i] = drop.getWorldX();
                        north[i] = drop.getWorldZ();
                    }
                    double x = east[i]*Math.cos(a) + north[i]*Math.sin(a);
                    double z = north[i]*Math.cos(a) - east[i]*Math.sin(a);
                    check(Math.abs(drop.getWorldX()-x) < 1.1 && Math.abs(drop.getWorldZ()-z) < 1.1, "Nozzle drift");
                    i++;
                }
            }
        }
        scene.reduceSprites((byte) 67, previous);
        check(SnowMachine.draw(scene, 1400, 4, 7, 1, 0, 0, 0, 3) == 3, "Frame budget");
        check(SnowMachine.draw(scene, 1600, 4, 7, 1, 0, 0, 0, 0) == 0, "Exhausted budget");
        System.out.println("PASS snow plume rotation, sprite capture, non-pickable layers, cleanup and budget");
    }
}
