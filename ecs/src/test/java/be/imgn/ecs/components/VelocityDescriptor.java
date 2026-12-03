package be.imgn.ecs.components;

import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.Table;

/// `Velocity`'s descriptor, hand-written in the generated shape.
public final class VelocityDescriptor extends ComponentDescriptor {
    public VelocityDescriptor() {
        super(Velocity.class, ColumnKind.FLOAT, ColumnKind.FLOAT);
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
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
