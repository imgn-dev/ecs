package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Health`'s descriptor, hand-written in the generated shape.
public final class HealthDescriptor extends ComponentDescriptor {
    public static final long LAYOUT_HASH = 0x77a0c1d2e3f40516L;

    public HealthDescriptor() {
        super(Health.class, ColumnKind.INT, ColumnKind.INT, ColumnKind.REFERENCE);
    }

    @Override
    public long layoutHash() {
        return LAYOUT_HASH;
    }

    @Override
    public Object newValue() {
        return new HealthImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        HealthImpl.$copyIn((Health) value, table, column, row);
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        HealthImpl.$copyOut(table, column, row, (Health) into);
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new HealthStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        if (column == 2) {
            return new String[capacity];
        }
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
