package be.imgn.ecs.components;

import be.imgn.ecs.spi.Table;

/// `Velocity`'s implementation, hand-written in the generated shape: accessors on the columns, no fields to copy.
public final class VelocityImpl implements Velocity {
    private float[] c0;
    private float[] c1;
    private int row;

    public VelocityImpl() {
        c0 = new float[1];
        c1 = new float[1];
        super();
    }

    public void $attach(Table table, int first) {
        c0 = table.floats(first);
        c1 = table.floats(first + 1);
    }

    public void $row(int row) {
        this.row = row;
    }

    @Override
    public float dx() {
        return c0[row];
    }

    @Override
    public void dx(float dx) {
        c0[row] = dx;
    }

    @Override
    public float dy() {
        return c1[row];
    }

    @Override
    public void dy(float dy) {
        c1[row] = dy;
    }

    public void $load() {}

    public void $store() {}

    static void $copyIn(Velocity value, Table table, int first, int row) {
        table.floats(first)[row] = value.dx();
        table.floats(first + 1)[row] = value.dy();
    }

    static void $copyOut(Table table, int first, int row, Velocity into) {
        into.dx(table.floats(first)[row]);
        into.dy(table.floats(first + 1)[row]);
    }
}
