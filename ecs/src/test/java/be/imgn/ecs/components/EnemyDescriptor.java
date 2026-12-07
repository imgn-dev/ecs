package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Enemy`'s descriptor, hand-written in the generated shape of a tag: no columns.
public final class EnemyDescriptor extends ComponentDescriptor {
    public EnemyDescriptor() {
        super(Enemy.class);
    }

    @Override
    public long layoutHash() {
        return 0x5eed000000000001L;
    }

    @Override
    public Object newValue() {
        return new EnemyImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {}

    @Override
    public void copyOut(Table table, int column, int row, Object into) {}

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new EnemyStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
