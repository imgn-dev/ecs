package be.imgn.ecs.internal;

import java.util.Arrays;

/// What the chunk buffers of a `@Parallel` system hold: operations, activations, spawns, and recorded values per
/// component. A system keeps two: the largest total of one tick, to which every chunk buffer of the system grows, and
/// the total of the tick just run, summed when its node completes.
///
/// Sizing every chunk buffer to the largest total, never to a chunk's own high-water mark, makes capacity depend on
/// the system's volume only: churn moves recording rows between chunks from tick to tick, and any chunk can hold the
/// whole tick, so once the total stops rising no buffer grows, wherever the rows fall.
final class ChunkVolume {

    private int operations;
    private int switches;
    private int spawns;
    private final int[] rows;

    ChunkVolume(int componentCount) {
        rows = new int[componentCount];
    }

    int operations() {
        return operations;
    }

    int switches() {
        return switches;
    }

    int spawns() {
        return spawns;
    }

    /// Returns the recorded values per component; shared, never copied.
    int[] rows() {
        return rows;
    }

    void add(int operations, int switches, int spawns) {
        this.operations += operations;
        this.switches += switches;
        this.spawns += spawns;
    }

    void addRows(int component, int rows) {
        this.rows[component] += rows;
    }

    void clear() {
        operations = 0;
        switches = 0;
        spawns = 0;
        Arrays.fill(rows, 0);
    }

    /// Raises this volume, a largest total, to another one where that one is larger.
    ///
    /// @return whether any part rose
    boolean raise(ChunkVolume total) {
        var rose = false;
        if (total.operations > operations) {
            operations = total.operations;
            rose = true;
        }
        if (total.switches > switches) {
            switches = total.switches;
            rose = true;
        }
        if (total.spawns > spawns) {
            spawns = total.spawns;
            rose = true;
        }
        for (var component = 0; component < rows.length; component++) {
            if (total.rows[component] > rows[component]) {
                rows[component] = total.rows[component];
                rose = true;
            }
        }
        return rose;
    }
}
