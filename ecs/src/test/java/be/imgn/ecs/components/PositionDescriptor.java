package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Position`'s descriptor, hand-written in the generated shape.
public final class PositionDescriptor extends ComponentDescriptor {
    public static final long LAYOUT_HASH = 0x3c1f6a2be8d0947fL;

    public PositionDescriptor() {
        super(Position.class, ColumnKind.FLOAT, ColumnKind.FLOAT);
    }

    @Override
    public long layoutHash() {
        return LAYOUT_HASH;
    }

    @Override
    public Object newValue() {
        return new PositionImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        PositionImpl.$copyIn((Position) value, table, column, row);
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        PositionImpl.$copyOut(table, column, row, (Position) into);
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new PositionStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
