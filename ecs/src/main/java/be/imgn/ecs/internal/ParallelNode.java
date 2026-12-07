package be.imgn.ecs.internal;

import be.imgn.ecs.Query;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Queries;
import be.imgn.ecs.spi.Table;
import java.util.Arrays;

/// A `@Parallel` system, with workers: its rows split into chunks fixed per tick, run by every participant with an
/// instance of its own (the primary instance, from its contribution, for the thread that ticks; worker `w`'s for
/// participant `w + 1`), each chunk recording into a buffer of its own, which the flush applies in chunk order.
///
/// **Chunks.** When the node starts, the primary instance's [GeneratedSystem#openNode(float)] runs the interval check,
/// begins the run and the queries; then the rows `R` of the matching tables, frozen during the tick, are cut into
/// ranges that never cross a table, of `max(MIN_CHUNK_ROWS, ceil(R / (4 * P)))` rows, and every worker instance copies
/// the tick's state from the primary. A node has at most `4 * P` chunks plus one per matching table; its arrays and
/// buffers are sized for that, and grow only when its matching table count grows.
///
/// **Buffers.** Each chunk index has its buffer, whatever participant claims it, recording only while its chunk runs.
/// When the node completes, the volume its buffers held is summed; when it is the largest so far, every buffer grows to
/// hold it, so once the volume stops rising no buffer grows, wherever churn moves the recording rows.
///
/// **Queries.** The queries of every instance the tick began end when the node completes, or when a failed tick
/// abandons it.
final class ParallelNode extends ChunkedNode {

    /// The fewest rows of a chunk: below it, splitting costs more than it gains.
    static final int MIN_CHUNK_ROWS = 1024;
    private static final int CHUNKS_PER_PARTICIPANT = 4;

    private final WorldImpl world;
    private final GeneratedSystem[] instances;
    private final Query[][] queries;
    private final boolean[] begun;
    private final boolean[] active;
    private final int index;
    private final ChunkVolume largest;
    private final ChunkVolume total;
    private CommandBuffer[] buffers = new CommandBuffer[0];
    private Table[] chunkTables = new Table[0];
    private int[] chunkFrom = new int[0];
    private int[] chunkTo = new int[0];
    private boolean grown;

    /// Creates the node of a system.
    ///
    /// @param instances the system's instances, by participant: the primary first
    /// @param queries the `Query` parameters of each instance, by participant
    /// @param active the system's active flags, shared with its group or its handle
    /// @param index the system's flag in `active`
    ParallelNode(WorldImpl world, GeneratedSystem[] instances, Query[][] queries, boolean[] active, int index) {
        this.world = world;
        this.instances = instances;
        this.queries = queries;
        this.active = active;
        this.index = index;
        begun = new boolean[instances.length];
        largest = new ChunkVolume(world.componentCount());
        total = new ChunkVolume(world.componentCount());
        tablesChanged();
    }

    /// Returns the primary instance.
    GeneratedSystem primary() {
        return instances[0];
    }

    /// Returns the chunk buffers, in chunk order; shared, replaced when they grow in number.
    CommandBuffer[] buffers() {
        return buffers;
    }

    /// Tells whether the buffers grew in number since the last call, so a flush list must be rebuilt.
    boolean takeGrown() {
        var result = grown;
        grown = false;
        return result;
    }

    /// Grows the chunk arrays and buffers when the system's matching table count grew; at table creation, with
    /// nothing else running.
    void tablesChanged() {
        var capacity = CHUNKS_PER_PARTICIPANT * instances.length + instances[0].tableCount();
        if (capacity <= buffers.length) {
            return;
        }
        var count = buffers.length;
        buffers = Arrays.copyOf(buffers, capacity);
        for (var chunk = count; chunk < capacity; chunk++) {
            var buffer = CommandBuffer.newChunkBuffer(world, largest);
            buffer.ensureCapacity(largest);
            buffers[chunk] = buffer;
        }
        chunkTables = Arrays.copyOf(chunkTables, capacity);
        chunkFrom = Arrays.copyOf(chunkFrom, capacity);
        chunkTo = Arrays.copyOf(chunkTo, capacity);
        grown = true;
    }

    @Override
    int open(int participant, float delta) {
        if (!active[index]) {
            return 0;
        }
        var opened = false;
        try {
            var chunks = cut(delta);
            opened = true;
            return chunks;
        } finally {
            if (!opened) {
                endQueries();
            }
        }
    }

    // Opens the primary instance, cuts the rows into chunks and prepares every worker instance.
    private int cut(float delta) {
        var primary = instances[0];
        if (!primary.openNode(delta)) {
            return 0;
        }
        begun[0] = true;
        var tableCount = primary.tableCount();
        var rows = 0L;
        for (var table = 0; table < tableCount; table++) {
            rows += primary.table(table).size();
        }
        if (rows == 0) {
            return 0;
        }
        var pieces = (long) CHUNKS_PER_PARTICIPANT * instances.length;
        var chunkRows = (int) Math.max(MIN_CHUNK_ROWS, (rows + pieces - 1) / pieces);
        var chunks = 0;
        for (var t = 0; t < tableCount; t++) {
            var table = primary.table(t);
            var size = table.size();
            for (var from = 0; from < size; from += chunkRows) {
                chunkTables[chunks] = table;
                chunkFrom[chunks] = from;
                chunkTo[chunks] = Math.min(size, from + chunkRows);
                chunks++;
            }
        }
        for (var worker = 1; worker < instances.length; worker++) {
            instances[worker].prepareChunks(primary);
            begun[worker] = true;
        }
        return chunks;
    }

    @Override
    void runChunk(int participant, int chunk) {
        var buffer = buffers[chunk];
        buffer.recording(true);
        try {
            instances[participant].run(chunkTables[chunk], chunkFrom[chunk], chunkTo[chunk], buffer.commands());
        } finally {
            buffer.recording(false);
        }
    }

    @Override
    public void completed(int participant) {
        endQueries();
        total.clear();
        for (var chunk = 0; chunk < chunks(); chunk++) {
            buffers[chunk].addTo(total);
        }
        if (largest.raise(total)) {
            for (var buffer : buffers) {
                buffer.ensureCapacity(largest);
            }
        }
    }

    @Override
    void abandon() {
        endQueries();
    }

    /// Returns the chunk plan of the last tick, as `{table id, from, to}` triples; for tests.
    int[][] plan() {
        var plan = new int[chunks()][];
        for (var chunk = 0; chunk < chunks(); chunk++) {
            plan[chunk] = new int[] {chunkTables[chunk].id(), chunkFrom[chunk], chunkTo[chunk]};
        }
        return plan;
    }

    private void endQueries() {
        for (var participant = 0; participant < begun.length; participant++) {
            if (begun[participant]) {
                begun[participant] = false;
                for (var query : queries[participant]) {
                    Queries.end(query);
                }
            }
        }
    }
}
