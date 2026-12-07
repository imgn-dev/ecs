package be.imgn.ecs.processor;

import static java.util.Objects.requireNonNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;

/// Finds the cycles of a directed graph: one per strongly connected component that has one, starting from a chosen
/// node of the component and taking the fewest edges back to it.
final class Cycles {

    private Cycles() {}

    /// Returns a cycle per strongly connected component that has one, as the nodes from its start back to it, the
    /// start repeated last.
    ///
    /// @param nodes the nodes, in a fixed order, so that the result is the same on every run
    /// @param successors the successors of a node; a successor that is not among the nodes is ignored
    /// @param start picks the start of a component's cycle among its nodes, given in the order of `nodes`, or
    /// returns `null` to skip the component
    static <N> List<List<N>> find(List<N> nodes, Function<N, Collection<N>> successors, Function<List<N>, N> start) {
        var ids = new HashMap<N, Integer>();
        for (int id = 0; id < nodes.size(); id++) {
            ids.put(nodes.get(id), id);
        }
        var edges = new int[nodes.size()][];
        for (int id = 0; id < nodes.size(); id++) {
            edges[id] = successors.apply(nodes.get(id)).stream()
                    .filter(ids::containsKey)
                    .mapToInt(node -> requireNonNull(ids.get(node)))
                    .toArray();
        }
        var cycles = new ArrayList<List<N>>();
        for (var component : components(edges)) {
            int only = component[0];
            boolean cyclic = component.length > 1 || Arrays.stream(edges[only]).anyMatch(next -> next == only);
            if (!cyclic) {
                continue;
            }
            var members = Arrays.stream(component).mapToObj(nodes::get).toList();
            var first = start.apply(members);
            if (first == null) {
                continue;
            }
            var inComponent = new boolean[nodes.size()];
            for (int id : component) {
                inComponent[id] = true;
            }
            cycles.add(Arrays.stream(cycle(requireNonNull(ids.get(first)), inComponent, edges))
                    .mapToObj(nodes::get)
                    .toList());
        }
        return cycles;
    }

    // The shortest path from a node back to itself within its component, by breadth-first search.
    private static int[] cycle(int start, boolean[] inComponent, int[][] edges) {
        var previous = new int[edges.length];
        Arrays.fill(previous, -1);
        var queue = new ArrayDeque<Integer>();
        queue.add(start);
        int last = -1;
        while (!queue.isEmpty() && last < 0) {
            int node = queue.remove();
            for (int next : edges[node]) {
                if (!inComponent[next]) {
                    continue;
                }
                if (next == start) {
                    last = node;
                    break;
                }
                if (previous[next] < 0) {
                    previous[next] = node;
                    queue.add(next);
                }
            }
        }
        var path = new ArrayDeque<Integer>();
        path.add(start);
        for (int node = last; node != start; node = previous[node]) {
            path.addFirst(node);
        }
        path.addFirst(start);
        return path.stream().mapToInt(Integer::intValue).toArray();
    }

    // Tarjan's algorithm, iteratively: the strongly connected components, each sorted.
    private static List<int[]> components(int[][] edges) {
        int count = edges.length;
        var index = new int[count];
        var low = new int[count];
        var onStack = new boolean[count];
        Arrays.fill(index, -1);
        var stack = new ArrayDeque<Integer>();
        var components = new ArrayList<int[]>();
        int next = 0;
        for (int root = 0; root < count; root++) {
            if (index[root] >= 0) {
                continue;
            }
            // Each frame is a node and the index of its next edge.
            var work = new ArrayDeque<int[]>();
            work.push(new int[] {root, 0});
            index[root] = low[root] = next++;
            stack.push(root);
            onStack[root] = true;
            while (!work.isEmpty()) {
                var frame = work.peek();
                int node = frame[0];
                if (frame[1] < edges[node].length) {
                    int successor = edges[node][frame[1]++];
                    if (index[successor] < 0) {
                        index[successor] = low[successor] = next++;
                        stack.push(successor);
                        onStack[successor] = true;
                        work.push(new int[] {successor, 0});
                    } else if (onStack[successor]) {
                        low[node] = Math.min(low[node], index[successor]);
                    }
                    continue;
                }
                work.pop();
                var parent = work.peek();
                if (parent != null) {
                    low[parent[0]] = Math.min(low[parent[0]], low[node]);
                }
                if (low[node] == index[node]) {
                    var component = new ArrayList<Integer>();
                    int member;
                    do {
                        member = stack.pop();
                        onStack[member] = false;
                        component.add(member);
                    } while (member != node);
                    components.add(component.stream()
                            .mapToInt(Integer::intValue)
                            .sorted()
                            .toArray());
                }
            }
        }
        return components;
    }
}
