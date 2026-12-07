package be.imgn.ecs.internal;

import org.jspecify.annotations.Nullable;

/// The buffers of a group in flush order, when it has `@Parallel` systems with workers: the systems in their defined
/// order, each `@Parallel` system's place expanded to its chunk buffers in chunk order. A flush through a position
/// applies the buffers of every system up to it.
///
/// The list is rebuilt when a `@Parallel` system's buffers grew in number (a new matching table, at a flush or between
/// ticks), on the thread that flushes next, with nothing else running.
final class FlushList {

    private final @Nullable CommandBuffer[] own;
    private final @Nullable ParallelNode[] nodes;
    private @Nullable CommandBuffer[] buffers = new CommandBuffer[0];
    // The end, in buffers, of each position's buffers, exclusive.
    private final int[] end;

    /// Creates the list of a group.
    ///
    /// @param own the buffer of each position, `null` for a system without one
    /// @param nodes the node of each position that is a `@Parallel` system, else `null`
    FlushList(@Nullable CommandBuffer[] own, @Nullable ParallelNode[] nodes) {
        this.own = own;
        this.nodes = nodes;
        end = new int[own.length];
        rebuild();
    }

    /// Applies the buffers of the positions from `from` (inclusive) to `to` (exclusive), through the world's flusher.
    void flush(Flusher flusher, int from, int to) {
        var stale = false;
        for (var node : nodes) {
            stale |= node != null && node.takeGrown();
        }
        if (stale) {
            rebuild();
        }
        var start = from == 0 ? 0 : end[from - 1];
        flusher.flush(buffers, start, to == 0 ? 0 : end[to - 1]);
    }

    /// Discards every buffer, after a failed tick.
    void discard() {
        SystemGroupImpl.discard(buffers);
        for (var node : nodes) {
            if (node != null) {
                SystemGroupImpl.discard(node.buffers());
            }
        }
    }

    private void rebuild() {
        var count = 0;
        for (var position = 0; position < own.length; position++) {
            var node = nodes[position];
            count += node == null ? 1 : node.buffers().length;
        }
        var list = new CommandBuffer[count];
        var at = 0;
        for (var position = 0; position < own.length; position++) {
            var node = nodes[position];
            if (node == null) {
                list[at++] = own[position];
            } else {
                for (var buffer : node.buffers()) {
                    list[at++] = buffer;
                }
            }
            end[position] = at;
        }
        buffers = list;
    }
}
