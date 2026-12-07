package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Velocity`'s descriptor, hand-written in the generated shape.
public final class VelocityDescriptor extends ComponentDescriptor {
    public static final long LAYOUT_HASH = 0x5b2e7c4d1a0f9e83L;

    public VelocityDescriptor() {
        super(Velocity.class, ColumnKind.FLOAT, ColumnKind.FLOAT);
    }

    @Override
    public long layoutHash() {
        return LAYOUT_HASH;
    }

    @Override
    public Object newValue() {
        return new VelocityImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        VelocityImpl.$copyIn((Velocity) value, table, column, row);
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        VelocityImpl.$copyOut(table, column, row, (Velocity) into);
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new VelocityStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
