package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;

public abstract class StoreSupport {
    protected StoreSupport() {}

    public abstract long locate(long entity);

    public abstract Table table(int tableId);

    public abstract IllegalArgumentException missing(long entity, int componentId);

    public abstract boolean has(long entity, int componentId);

    public abstract Table record(Commands commands, long entity, int componentId);

    public abstract void unrecord(Commands commands);

    public abstract void recordRemove(Commands commands, long entity, int componentId);

    public abstract Object defaults(int componentId);

    public abstract void addValue(long entity, int componentId, Object value);

    public abstract void addDefault(long entity, int componentId);

    public abstract void remove(long entity, int componentId);

    public abstract boolean ticking();

    public abstract void checkReference(Commands commands, long handle);

    public abstract long firstSource(int componentId, long target);

    public abstract long nextSource(int componentId, long source);

    public final int counter() {
        return 0;
    }
}
