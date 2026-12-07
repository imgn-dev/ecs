package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Frozen`'s descriptor, hand-written in the generated shape of a tag: no columns.
public final class FrozenDescriptor extends ComponentDescriptor {
    public FrozenDescriptor() {
        super(Frozen.class);
    }

    @Override
    public long layoutHash() {
        return 0x5eed000000000002L;
    }

    @Override
    public Object newValue() {
        return new FrozenImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {}

    @Override
    public void copyOut(Table table, int column, int row, Object into) {}

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new FrozenStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
