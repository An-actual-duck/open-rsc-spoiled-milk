package orsc;

import com.openrsc.client.entityhandling.EntityHandler;
import orsc.graphics.three.RSModel;

/** One detached street of static models. Never restores collision, ordering or membership. */
final class StreetModels {
    private static final long BUDGET = 48L << 20;
    private Entry[] entries;
    private String scope;
    private boolean returning;

    void clear() {
        scope = null;
        entries = null;
        returning = false;
    }

    void save(mudclient client, String source) {
        clear();
        int n = client.getGameObjectInstanceCount();
        if (n == 0 || n > 4096) return;
        scope = source;
        entries = new Entry[n];
        long left = BUDGET;
        for (int i=0; i<n; i++) {
            int id = client.getGameObjectInstanceID(i);
            RSModel model = client.getGameObjectInstanceModel(i);
            int dir = client.getGameObjectInstanceDir(i);
            if (model == null || !client.isGameObjectInstanceMaterialized(i)
                    || !client.isBrowserBaselineStaticObject(id) || !model.isBrowserBaselineRotation(dir)
                    || model.streetModelBudgetBytes() > left) continue;
            int sourceId = EntityHandler.getObjectDef(id).modelID;
            if (sourceId < 0) continue;
            RSModel original = client.getModelCacheItem(sourceId);
            if (original == null) continue;
            entries[i] = new Entry(model,original,id,dir,client.getGameObjectInstanceX(i),client.getGameObjectInstanceZ(i));
            left -= model.streetModelBudgetBytes();
        }
    }

    void enter(NativeLayeredTerrainSnapshot next, boolean changed) {
        if (entries == null) return;
        if (next == null || !"global".equals(next.getWorldSpace())) { clear(); return; }
        enter(next.getLevel(), next.scopeIdentity(), changed);
    }

    void finishReturn() {
        if (returning) clear();
    }

    void enter(int level, String identity, boolean changed) {
        if (entries == null || (level > 0 && level <= 2 && !returning)) return;
        if (changed && level == 0 && scope.equals(identity)) returning = true;
        else clear();
    }

    RSModel take(mudclient client,int index,int id,int x,int z,int dir) {
        if (!returning || index < 0 || index >= entries.length) return null;
        Entry e = entries[index];
        entries[index] = null;
        if (e == null || e.id != id || e.x != x || e.z != z || e.dir != dir
                || !client.isBrowserBaselineStaticObject(id) || !e.model.isBrowserBaselineRotation(dir)
                || e.model.getRenderer3DTransformVersion() != e.version
                || EntityHandler.getObjectDef(id).modelID < 0
                || e.source != client.getModelCacheItem(EntityHandler.getObjectDef(id).modelID)
                || e.source.getRenderer3DTransformVersion() != e.sourceVersion) return null;
        return e.model;
    }

    private static final class Entry {
        final RSModel model, source;
        final int id, dir, x, z, version, sourceVersion;
        Entry(RSModel model, RSModel source, int id, int dir, int x, int z) {
            this.model=model;
            this.source=source;
            this.id=id;
            this.dir=dir;
            this.x=x;
            this.z=z;
            version=model.getRenderer3DTransformVersion();
            sourceVersion=source.getRenderer3DTransformVersion();
        }
    }
}
