package be.imgn.ecs;

public final class Query {
    public int count() {
        return 0;
    }

    public boolean contains(long entity) {
        return false;
    }

    public Cursor cursor() {
        return new Cursor();
    }

    public Cursor newCursor() {
        return new Cursor();
    }
}
