package be.imgn.ecs.internal;

import java.util.Arrays;

/// The records of a world's entities, indexed by entity index: generation, table and row.
///
/// A handle is `(long) generation << 32 | index`. Generations run from 1 to 2^31 − 1, so `0L` is never issued and
/// bit 63 is never set. Destroying an entity increments its index's generation and recycles the index; an index
/// whose generation is already 2^31 − 1 is retired instead, never reused.
///
/// A snapshot loaded into an empty world is read into a spare set of arrays, swapped with the live ones once the load
/// commits; both sets keep their capacity until [#trimSpare()].
final class EntityRecords {

    static final int MAX_GENERATION = Integer.MAX_VALUE;

    /// The table of a free index.
    static final int FREE = -1;
    /// The table of a retired index.
    static final int RETIRED = -2;
    /// The table of a spare index not yet accounted for by the load in progress.
    static final int UNSET = -3;

    private static final int INITIAL_CAPACITY = 16;
    private static final int[] EMPTY = {};

    private int[] generations = new int[INITIAL_CAPACITY];
    private int[] tables = new int[INITIAL_CAPACITY];
    private int[] rows = new int[INITIAL_CAPACITY];
    private int[] free = new int[INITIAL_CAPACITY];
    private int freeCount;
    private int issued;
    private int alive;

    // The spare set, filled by a load into an empty world.
    private int[] spareGenerations = EMPTY;
    private int[] spareTables = EMPTY;
    private int[] spareRows = EMPTY;
    private int[] spareFree = EMPTY;
    private int spareFreeCount;
    private int spareIssued;
    private int spareAlive;

    // The mark of a load into a non-empty world.
    private int markFreeCount;
    private int markIssued;
    private int markAlive;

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

    /// Returns the index high-water mark: every index issued so far is below it.
    int issued() {
        return issued;
    }

    /// Returns the generation of an index below the high-water mark.
    int generation(int index) {
        return generations[index];
    }

    /// Returns the number of free indices.
    int freeCount() {
        return freeCount;
    }

    /// Returns a free index, `0` being the bottom of the stack.
    int freeAt(int position) {
        return free[position];
    }

    /// Tells whether an index below the high-water mark is retired.
    boolean retired(int index) {
        return tables[index] == RETIRED;
    }

    /// Sets an index's generation; for tests of retirement, which would otherwise take 2^31 recycles.
    void setGeneration(int index, int generation) {
        generations[index] = generation;
    }

    /// Takes a mark before a load into a non-empty world, which issues handles only through [#allocate()].
    void mark() {
        markFreeCount = freeCount;
        markIssued = issued;
        markAlive = alive;
    }

    /// Returns to the mark: the free indices popped since are free again, in place on the stack, and the indices
    /// issued past the old high-water mark are dropped; no generation changes.
    void rollback() {
        for (var position = freeCount; position < markFreeCount; position++) {
            tables[free[position]] = FREE;
        }
        freeCount = markFreeCount;
        issued = markIssued;
        alive = markAlive;
    }

    /// Starts filling the spare set with a snapshot's records: a high-water mark of zero, every index unset.
    void beginSpare() {
        spareFreeCount = 0;
        spareIssued = 0;
        spareAlive = 0;
    }

    /// Makes room in the spare set for a number of indices at once, so that a load of a known size allocates the
    /// arrays once rather than doubling them; the spare set must be empty.
    void reserveSpare(int capacity) {
        if (spareGenerations.length < capacity) {
            spareGenerations = new int[capacity];
            spareTables = new int[capacity];
            spareRows = new int[capacity];
            spareFree = new int[capacity];
        }
    }

    /// Appends the next index of the spare set with its generation, unset; grows the spare arrays by doubling.
    void spareIndex(int generation) {
        if (spareIssued == spareGenerations.length) {
            var capacity = Math.max(INITIAL_CAPACITY, spareGenerations.length * 2);
            spareGenerations = Arrays.copyOf(spareGenerations, capacity);
            spareTables = Arrays.copyOf(spareTables, capacity);
            spareRows = Arrays.copyOf(spareRows, capacity);
            spareFree = Arrays.copyOf(spareFree, capacity);
        }
        spareGenerations[spareIssued] = generation;
        spareTables[spareIssued] = UNSET;
        spareIssued++;
    }

    /// Returns the spare set's high-water mark.
    int spareIssued() {
        return spareIssued;
    }

    /// Returns the generation of a spare index.
    int spareGeneration(int index) {
        return spareGenerations[index];
    }

    /// Returns the table of a spare index: a table id, [#FREE], [#RETIRED] or [#UNSET].
    int spareTable(int index) {
        return spareTables[index];
    }

    /// Pushes a spare index onto the spare free stack.
    void spareFree(int index) {
        spareTables[index] = FREE;
        spareFree[spareFreeCount++] = index;
    }

    /// Retires a spare index.
    void spareRetire(int index) {
        spareTables[index] = RETIRED;
    }

    /// Places a live entity of the spare set.
    void sparePlace(int index, int table, int row) {
        spareTables[index] = table;
        spareRows[index] = row;
        spareAlive++;
    }

    /// Makes the spare set the live one, and the live one the spare; the world must have no live entity.
    void swapWithSpare() {
        var swapped = generations;
        generations = spareGenerations;
        spareGenerations = swapped;
        swapped = tables;
        tables = spareTables;
        spareTables = swapped;
        swapped = rows;
        rows = spareRows;
        spareRows = swapped;
        swapped = free;
        free = spareFree;
        spareFree = swapped;
        var count = freeCount;
        freeCount = spareFreeCount;
        spareFreeCount = count;
        count = issued;
        issued = spareIssued;
        spareIssued = count;
        count = alive;
        alive = spareAlive;
        spareAlive = count;
        if (generations.length == 0) {
            grow();
        }
    }

    /// Releases the spare set's arrays.
    void trimSpare() {
        spareGenerations = EMPTY;
        spareTables = EMPTY;
        spareRows = EMPTY;
        spareFree = EMPTY;
        spareFreeCount = 0;
        spareIssued = 0;
        spareAlive = 0;
    }

    /// Returns the length of the spare arrays; for tests.
    int spareCapacity() {
        return spareGenerations.length;
    }

    private void grow() {
        var capacity = Math.max(INITIAL_CAPACITY, generations.length * 2);
        generations = Arrays.copyOf(generations, capacity);
        tables = Arrays.copyOf(tables, capacity);
        rows = Arrays.copyOf(rows, capacity);
        free = Arrays.copyOf(free, capacity);
    }
}
