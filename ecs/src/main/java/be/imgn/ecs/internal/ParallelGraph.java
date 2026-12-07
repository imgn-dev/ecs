package be.imgn.ecs.internal;

import java.util.Arrays;
import java.util.BitSet;

/// The graph a parallel group runs on its workers: its [Schedule.GroupGraph], plus a conflict edge from each system
/// to every later system it conflicts with (later in the defined order, so a conflict never reorders systems), the
/// whole reduced transitively. Built once, at engine build.
///
/// The nodes stay in release order, a topological order of every edge. The reduction keeps an edge only when its
/// target is not reachable through another successor: it walks the nodes backwards, each node's successors in
/// ascending order, and accumulates what each node reaches.
public final class ParallelGraph {

    private final int[] nodes;
    private final int[] successorStart;
    private final int[] successors;

    /// Builds the reduced graph of a group.
    ///
    /// @param graph the group's graph, from its schedule
    /// @param access the access of the systems the schedule was built from
    public ParallelGraph(Schedule.GroupGraph graph, Access access) {
        nodes = graph.nodes();
        var count = nodes.length;
        var kept = reduce(adjacency(graph, access));
        var edges = 0;
        for (var row : kept) {
            edges += row.cardinality();
        }
        successorStart = new int[count + 1];
        successors = new int[edges];
        var at = 0;
        for (var node = 0; node < count; node++) {
            successorStart[node] = at;
            var row = kept[node];
            for (var successor = row.nextSetBit(0); successor >= 0; successor = row.nextSetBit(successor + 1)) {
                successors[at++] = successor;
            }
        }
        successorStart[count] = at;
    }

    // The schedule's edges and a conflict edge from each system to every later system it conflicts with.
    private BitSet[] adjacency(Schedule.GroupGraph graph, Access access) {
        var count = nodes.length;
        var start = graph.successorStart();
        var successors = graph.successors();
        var adjacency = new BitSet[count];
        for (var node = 0; node < count; node++) {
            adjacency[node] = new BitSet(count);
            for (var i = start[node]; i < start[node + 1]; i++) {
                adjacency[node].set(successors[i]);
            }
        }
        for (var a = 0; a < count; a++) {
            if (nodes[a] < 0) {
                continue;
            }
            for (var b = a + 1; b < count; b++) {
                if (nodes[b] >= 0 && access.conflict(nodes[a], nodes[b])) {
                    adjacency[a].set(b);
                }
            }
        }
        return adjacency;
    }

    // Keeps an edge only when its target is not reachable through an earlier successor.
    private static BitSet[] reduce(BitSet[] adjacency) {
        var count = adjacency.length;
        var reach = new BitSet[count];
        var kept = new BitSet[count];
        for (var node = count - 1; node >= 0; node--) {
            reach[node] = new BitSet(count);
            kept[node] = new BitSet(count);
            var row = adjacency[node];
            for (var successor = row.nextSetBit(0); successor >= 0; successor = row.nextSetBit(successor + 1)) {
                if (!reach[node].get(successor)) {
                    kept[node].set(successor);
                    reach[node].set(successor);
                    reach[node].or(reach[successor]);
                }
            }
        }
        return kept;
    }

    /// Returns the nodes: a system's index into the list of systems, or `-1` for a keyless phase node.
    ///
    /// @return the nodes in release order; a copy
    public int[] nodes() {
        return nodes.clone();
    }

    /// Returns the start of each node's successors in [#successors()], with one more element at the end.
    ///
    /// @return the starts; a copy
    public int[] successorStart() {
        return successorStart.clone();
    }

    /// Returns the successors of every node, by node, after the reduction.
    ///
    /// @return the successors; a copy
    public int[] successors() {
        return successors.clone();
    }

    /// Returns the number of edges after the reduction.
    ///
    /// @return the number of edges
    public int edgeCount() {
        return successors.length;
    }

    @Override
    public String toString() {
        return "ParallelGraph" + Arrays.toString(nodes);
    }
}
