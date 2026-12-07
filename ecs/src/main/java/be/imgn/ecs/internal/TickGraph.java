package be.imgn.ecs.internal;

import org.jspecify.annotations.Nullable;

/// A graph the [ParallelTick] runs: its nodes, their successors in compressed rows, the initial predecessor counts,
/// its chunked nodes (the scheduler's registry), and the nodes whose completion applies a flush. Immutable once
/// built; a group's graph is built once, at engine build.
final class TickGraph {

    private final TickNode[] nodes;
    private final int[] successorStart;
    private final int[] successors;
    private final int[] predecessors;
    private final int[] roots;
    private final ChunkedNode[] registry;
    private final int[] registryNodes;
    private final boolean[] flushes;
    private final @Nullable Flush flush;

    /// Builds a graph.
    ///
    /// @param nodes the nodes
    /// @param successorStart the start of each node's successors in `successors`, with one more element at the end
    /// @param successors the successors of every node, by node
    /// @param flushes which nodes apply a flush when they complete
    /// @param flush the flush they apply, `null` if no node does
    TickGraph(TickNode[] nodes, int[] successorStart, int[] successors, boolean[] flushes, @Nullable Flush flush) {
        this.nodes = nodes;
        this.successorStart = successorStart;
        this.successors = successors;
        this.flushes = flushes;
        this.flush = flush;
        predecessors = new int[nodes.length];
        for (var successor : successors) {
            predecessors[successor]++;
        }
        var rootCount = 0;
        var chunked = 0;
        for (var node = 0; node < nodes.length; node++) {
            if (predecessors[node] == 0) {
                rootCount++;
            }
            if (nodes[node].kind() == TickNode.CHUNKED) {
                chunked++;
            }
        }
        roots = new int[rootCount];
        registry = new ChunkedNode[chunked];
        registryNodes = new int[chunked];
        rootCount = 0;
        chunked = 0;
        for (var node = 0; node < nodes.length; node++) {
            if (predecessors[node] == 0) {
                roots[rootCount++] = node;
            }
            if (nodes[node] instanceof ChunkedNode chunkedNode) {
                registry[chunked] = chunkedNode;
                registryNodes[chunked++] = node;
            }
        }
    }

    /// A graph of one node, for a `@Parallel` system ticked outside a parallel group: no flush, which its caller
    /// applies.
    static TickGraph single(TickNode node) {
        return new TickGraph(new TickNode[] {node}, new int[] {0, 0}, new int[0], new boolean[1], null);
    }

    int size() {
        return nodes.length;
    }

    // The arrays, shared and never copied: the scheduler reads them on every tick.

    TickNode[] nodes() {
        return nodes;
    }

    int[] successorStart() {
        return successorStart;
    }

    int[] successors() {
        return successors;
    }

    int[] predecessors() {
        return predecessors;
    }

    int[] roots() {
        return roots;
    }

    ChunkedNode[] registry() {
        return registry;
    }

    int[] registryNodes() {
        return registryNodes;
    }

    boolean[] flushes() {
        return flushes;
    }

    @Nullable
    Flush flush() {
        return flush;
    }

    /// The flush a node of the graph applies when it completes, on the thread completing it, with nothing else
    /// running.
    @FunctionalInterface
    interface Flush {

        /// Applies the flush of a node.
        ///
        /// @param node the node, by its index in the graph
        void flush(int node);
    }
}
