package be.imgn.ecs;

import be.imgn.ecs.spi.StoreSupport;

public abstract class RelationStore<C> extends Store<C> {
    protected RelationStore(StoreSupport support, int componentId, boolean readOnly, Commands owner) {
        super(support, componentId, readOnly, owner);
    }

    public final long firstSource(long target) {
        checkAccess();
        return support().firstSource(componentId(), target);
    }

    public final long nextSource(long source) {
        checkAccess();
        return support().nextSource(componentId(), source);
    }
}
