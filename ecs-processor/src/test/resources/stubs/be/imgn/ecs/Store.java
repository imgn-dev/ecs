package be.imgn.ecs;

import be.imgn.ecs.spi.StoreSupport;

public abstract class Store<C> {
    private final StoreSupport support;
    private final int componentId;
    private final boolean readOnly;
    private final Commands owner;

    protected Store(StoreSupport support, int componentId, boolean readOnly, Commands owner) {
        this.support = support;
        this.componentId = componentId;
        this.readOnly = readOnly;
        this.owner = owner;
    }

    protected final StoreSupport support() {
        return support;
    }

    protected final int componentId() {
        return componentId;
    }

    protected final void checkAccess() {
        if (owner == null && support.ticking()) {
            throw new IllegalStateException("World-owned store used during a tick");
        }
    }

    protected final void checkWritable() {
        if (readOnly) {
            throw new IllegalStateException("Read-only store");
        }
    }

    protected final void checkOwnerRunning() {
        if (owner != null && support.ticking()) {
            throw new IllegalStateException("Owner not running");
        }
    }

    protected final boolean owned() {
        return owner != null;
    }

    protected final void checkStructural() {
        if (support.ticking()) {
            throw new IllegalStateException("Structural call during a tick");
        }
    }

    public abstract void read(long entity, C into);

    public abstract void read(Cursor cursor, C into);

    public abstract void write(long entity, C from);

    public abstract boolean has(long entity);

    public abstract void add(Commands commands, long entity, C value);

    public abstract void add(Commands commands, long entity);

    public abstract void remove(Commands commands, long entity);

    public abstract void add(long entity, C value);

    public abstract void add(long entity);

    public abstract void remove(long entity);
}
