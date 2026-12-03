package be.imgn.ecs.components;

import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;

/// `Health`'s descriptor, hand-written in the generated shape.
public final class HealthDescriptor extends ComponentDescriptor {
    public HealthDescriptor() {
        super(Health.class, ColumnKind.INT, ColumnKind.INT, ColumnKind.REFERENCE);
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
    public Object[] newReferenceColumn(int column, int capacity) {
        if (column == 2) {
            return new String[capacity];
        }
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
