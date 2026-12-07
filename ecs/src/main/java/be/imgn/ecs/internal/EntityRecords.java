package be.imgn.ecs.internal;

import java.util.Arrays;

/// The records of a world's entities, indexed by entity index: generation, table and row.
///
/// A handle is `(long) generation << 32 | index`. Generations run from 1 to 2^31 − 1, so `0L` is never issued and
/// bit 63 is never set. Destroying an entity increments its index's generation and recycles the index; an index
/// whose generation is already 2^31 − 1 is retired instead, never reused.
final class EntityRecords {

    static final int MAX_GENERATION = Integer.MAX_VALUE;

    private static final int FREE = -1;
    private static final int RETIRED = -2;
    private static final int INITIAL_CAPACITY = 16;

    private int[] generations = new int[INITIAL_CAPACITY];
    private int[] tables = new int[INITIAL_CAPACITY];
    private int[] rows = new int[INITIAL_CAPACITY];
    private int[] free = new int[INITIAL_CAPACITY];
    private int freeCount;
    private int issued;
    private int alive;

    /// Returns the index of a handle.
    static int index(long entity) {
        return (int) entity;
    }

    /// Issues a handle, recycling a free index first; the caller places it at once.
    long allocate() {
        int index;
        if (freeCount > 0) {
            index = free[--freeCount];
        } else {
            if (issued == generations.length) {
                grow();
            }
            index = issued++;
            generations[index] = 1;
        }
        alive++;
        return (long) generations[index] << Integer.SIZE | index;
    }

    /// Records where an entity's row is.
    void place(int index, int table, int row) {
        tables[index] = table;
        rows[index] = row;
    }

    /// Records an entity's new row in the same table.
    void moveTo(int index, int row) {
        rows[index] = row;
    }

    int table(int index) {
        return tables[index];
    }

    int row(int index) {
        return rows[index];
    }

    /// Tells whether a handle is alive: its index is in use and carries the handle's generation.
    boolean isAlive(long entity) {
        var index = index(entity);
        return index >= 0
                && index < issued
                && tables[index] >= 0
                && generations[index] == (int) (entity >>> Integer.SIZE);
    }

    /// Frees a live entity's index: recycled with the next generation, or retired after the last one.
    void free(int index) {
        alive--;
        if (generations[index] == MAX_GENERATION) {
            tables[index] = RETIRED;
            return;
        }
        generations[index]++;
        tables[index] = FREE;
        free[freeCount++] = index;
    }

    /// Returns the capacity of the records, the bound of every entity index issued so far.
    int capacity() {
        return generations.length;
    }

    /// Returns the handle of the live entity at an index.
    long handle(int index) {
        return (long) generations[index] << Integer.SIZE | index;
    }

    /// Returns the number of live entities.
    int alive() {
        return alive;
    }

    /// Sets an index's generation; for tests of retirement, which would otherwise take 2^31 recycles.
    void setGeneration(int index, int generation) {
        generations[index] = generation;
    }

    private void grow() {
        var capacity = generations.length * 2;
        generations = Arrays.copyOf(generations, capacity);
        tables = Arrays.copyOf(tables, capacity);
        rows = Arrays.copyOf(rows, capacity);
        free = Arrays.copyOf(free, capacity);
    }
}
