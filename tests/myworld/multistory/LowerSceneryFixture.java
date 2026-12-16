package com.openrsc.server.model.world.region;

import com.openrsc.server.model.world.coordinate.WorldCoordinate;
import com.openrsc.server.net.rsc.struct.outgoing.LowerViewStruct;
import java.lang.reflect.Method;
import java.util.Arrays;

public final class LowerSceneryFixture {
    private static Method method(Class<?> cls, String name, Class<?>... params) throws Exception {
        Method m = cls.getDeclaredMethod(name, params);
        m.setAccessible(true);
        return m;
    }

    public static void main(String[] args) throws Exception {
        String hash = "4eca54c1b03ce1b8816814d9e3556f8135ffedec178a9828e2dd3c5e4712e15c";
        UpperFloors atlas = UpperFloors.INSTANCE;
        if (!atlas.supports(new WorldCoordinate(685,508,2),hash)
                || atlas.supports(new WorldCoordinate(685,508,2),"unrelated")
                || atlas.supports(new WorldCoordinate(75,697,1),hash)
                || atlas.supports(new WorldCoordinate(126,686,10),hash)
                || atlas.exposed(1,new WorldCoordinate(653,696,0)))
            throw new AssertionError("unsupported realm or covered actor");

        Class<?> cls = Class.forName("com.openrsc.server.GameStateUpdater$LowerState");
        java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object state = ctor.newInstance();
        Method begin = method(cls,"begin",int.class,int.class);
        Method offer = method(cls,"offerRegional",int.class);
        Method finish = method(cls,"prepareScenery",LowerViewStruct.class);
        for (int pass=0;pass<3;pass++) {
            begin.invoke(state,653,696);
            int size = pass==2 ? 15 : 2*72*72;
            long[] reference = new long[size];
            for (int i=0;i<size;i++) {
                int address = pass==1 ? size-1-i : i;
                int x=2*(address%72)-71, y=2*(address/72%72)-71;
                int word=address<<16 | 21;
                reference[i]=((long)(x*x+y*y)<<32) | word;
                offer.invoke(state,word);
            }
            Arrays.sort(reference);
            int[] expected = new int[Math.min(size+1,LowerViewStruct.MAX_SCENERY)];
            expected[0] = Integer.MIN_VALUE | 616<<15 | 664;
            for (int i=1;i<expected.length;i++) expected[i]=(int)reference[i-1];
            Arrays.sort(expected);
            LowerViewStruct sample = new LowerViewStruct();
            finish.invoke(state,sample);
            if (!Arrays.equals(expected,sample.scenery)) throw new AssertionError("scenery pass "+pass);
        }
        System.out.println("Realm exclusions, visibility, nearest scenery, ordering and reset passed");
    }
}
