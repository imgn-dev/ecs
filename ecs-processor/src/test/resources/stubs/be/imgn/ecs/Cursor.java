package be.imgn.ecs;

public final class Cursor implements AutoCloseable {
    public boolean next() {
        return false;
    }

    public long entity() {
        return 0L;
    }

    @Override
    public void close() {}
}
