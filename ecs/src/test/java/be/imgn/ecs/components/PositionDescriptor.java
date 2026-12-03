package be.imgn.ecs.components;

import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;

/// `Position`'s descriptor, hand-written in the generated shape.
public final class PositionDescriptor extends ComponentDescriptor {
    public PositionDescriptor() {
        super(Position.class, ColumnKind.FLOAT, ColumnKind.FLOAT);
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
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
