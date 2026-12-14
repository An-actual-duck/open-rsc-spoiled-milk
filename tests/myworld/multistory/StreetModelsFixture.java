package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import orsc.graphics.three.RSModel;
import orsc.multiclient.ClientPort;

/** Server order and identity always win over a detached street model. */
public final class StreetModelsFixture {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected street model");
    }

    public static void main(String[] args) {
        // The client starts a non-daemon timer.
        try {
            run();
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run() throws Exception {
        for (String name : new String[]{"loadGameObjectDefinitionsA","loadGameObjectDefinitionsB"}) {
            Method method = EntityHandler.class.getDeclaredMethod(name);
            method.setAccessible(true);
            method.invoke(null);
        }
        ClientPort port = (ClientPort)Proxy.newProxyInstance(StreetModelsFixture.class.getClassLoader(),
            new Class<?>[]{ClientPort.class}, (proxy,method,params) ->
                method.getName().equals("getCacheLocation") ? "Client_Base/Cache/" : null);
        mudclient client = new mudclient(port);
        Field field = mudclient.class.getDeclaredField("modelCache");
        field.setAccessible(true);
        RSModel[] sources = (RSModel[])field.get(client);
        int modelId = EntityHandler.getObjectDef(5).modelID;
        sources[modelId] = new RSModel(3,1);
        RSModel model = new RSModel(3,1);
        client.setGameObjectInstanceCount(1);
        client.setGameObjectInstanceX(0,49);
        client.setGameObjectInstanceZ(0,52);
        client.setGameObjectInstanceID(0,5);
        client.setGameObjectInstanceDir(0,0);
        client.setGameObjectInstanceModel(0,model);
        client.setGameObjectInstanceMaterialized(0,true);
        StreetModels cache = new StreetModels();
        for (int test=0;test<10;test++) {
            cache.save(client,"street");
            cache.enter(1,"upper",true);
            cache.finishReturn();
            check(cache.take(client,0,5,49,52,0)==null);
            cache.enter(0,test==1 ? "other" : "street",test!=2);
            if (test==3) cache.finishReturn();
            if (test==4) model.setTranslate(1,2,3);
            if (test==5) sources[modelId] = new RSModel(3,1);
            RSModel value = cache.take(client,0,test==6?6:5,test==7?50:49,test==8?53:52,test==9?4:0);
            check(test==0 ? value==model : value==null);
            check(cache.take(client,0,5,49,52,0)==null);
        }
        System.out.println("Street model scope, placement, source, mutation and single-use checks passed");
    }
}
