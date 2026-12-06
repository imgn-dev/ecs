package be.imgn.ecs.components;

import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;

/// `Position`'s implementation, hand-written in the generated shape: accessors on the columns, no fields to copy.
public final class PositionImpl implements Position {
    private float[] c0;
    private float[] c1;
    private int row;

    public PositionImpl() {
        c0 = new float[1];
        c1 = new float[1];
        super();
    }

    public void $attach(Table table, int first) {
        c0 = table.floats(first);
        c1 = table.floats(first + 1);
    }

    public void $attach(Columns columns, int first) {
        c0 = columns.floats(first);
        c1 = columns.floats(first + 1);
    }

    public void $copyTo(Position into) {
        into.x(c0[row]);
        into.y(c1[row]);
    }

    public void $row(int row) {
        this.row = row;
    }

    @Override
    public float x() {
        return c0[row];
    }

    @Override
    public void x(float x) {
        c0[row] = x;
    }

    @Override
    public float y() {
        return c1[row];
    }

    @Override
    public void y(float y) {
        c1[row] = y;
    }

    public void $load() {}

    public void $store() {}

    static void $copyIn(Position value, Table table, int first, int row) {
        table.floats(first)[row] = value.x();
        table.floats(first + 1)[row] = value.y();
    }

    static void $copyOut(Table table, int first, int row, Position into) {
        into.x(table.floats(first)[row]);
        into.y(table.floats(first + 1)[row]);
    }
}
