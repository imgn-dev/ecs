package be.imgn.ecs.spi;

public final class EventBatch {
    private final long[] entities = new long[0];
    private final Table[] sources = new Table[0];
    private final Table[] tables = new Table[0];
    private final int[] rows = new int[0];
    private final int[] tableIds = new int[0];
    private int size;

    public int size() {
        return size;
    }

    public long entity(int i) {
        return entities[i];
    }

    public int tableId(int i) {
        return tableIds[i];
    }

    public Table source(int i) {
        return sources[i];
    }

    public Table table(int i) {
        return tables[i];
    }

    public int row(int i) {
        return rows[i];
    }
}
