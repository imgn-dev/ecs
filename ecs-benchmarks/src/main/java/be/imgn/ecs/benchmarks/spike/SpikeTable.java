package be.imgn.ecs.benchmarks.spike;

/** An archetype table reduced to what the spike needs, with the accessors of the runtime's {@code Table}. */
final class SpikeTable {
    private final long[] entities;
    private final Object[] columns;
    private final int[] changed;
    private final boolean tracked;
    private int latestStamp;

    SpikeTable(int size, int columnCount, boolean tracked) {
        this.entities = new long[size];
        this.columns = new Object[columnCount];
        for (var column = 0; column < columnCount; column++) {
            columns[column] = new float[size];
        }
        this.changed = new int[tracked ? size : 0];
        this.tracked = tracked;
    }

    int size() {
        return entities.length;
    }

    long[] entities() {
        return entities;
    }

    float[] floats(int column) {
        return (float[]) columns[column];
    }

    int columnCount() {
        return columns.length;
    }

    boolean tracked() {
        return tracked;
    }

    /** The {@code changed} stamp column of the tracked component; empty when untracked. */
    int[] changed() {
        return changed;
    }

    int latestStamp() {
        return latestStamp;
    }

    void raiseLatestStamp(int stamp) {
        latestStamp = Math.max(latestStamp, stamp);
    }
}
