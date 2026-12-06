package be.imgn.ecs.spi;

import be.imgn.ecs.Cursor;

public final class Cursors {
    private Cursors() {}

    public static Table table(Cursor cursor) {
        return new Table();
    }

    public static Columns columns(Cursor cursor) {
        return new Columns();
    }

    public static int row(Cursor cursor) {
        return 0;
    }
}
