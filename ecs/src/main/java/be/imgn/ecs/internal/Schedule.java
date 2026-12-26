package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

/// The defined order of every group, computed once when the engine is built from the systems' metadata and the
/// phase descriptors, after the engine-build checks.
///
/// Each group is a graph: a system per node, keyed by its host's binary name and its declaration index, and per
/// phase of the group (its main phase, keyed by the group's name, included) a keyless entry node and a keyless exit
/// node, which enclose the phase's systems. Phase orders link exit nodes to entry nodes; ordering constraints and
/// provided values (a provider before each consumer of its group) link systems. The order releases ready keyless
/// nodes first, then the ready system with the lowest key, so it depends only on binary names, declaration indices
/// and edges, never on the order of the inputs, hash codes or identity.
///
/// Public so that the benchmarks, which run on the class path, can time it; the package is not exported.
public final class Schedule {

    private static final Comparator<SystemInfo> KEY =
            Comparator.comparing(SystemInfo::host).thenComparingInt(SystemInfo::declarationIndex);

    private final List<SystemInfo> systems;
    private final Map<String, String> phases = new HashMap<>();
    private final Map<String, int[]> orders = new TreeMap<>();
    // The whole graph of every group, kept for the parallel groups: the release order of every node (systems by
    // index, then each phase's entry and exit nodes), the edges, and the phase of each keyless node.
    private int[] release = new int[0];
    private @Nullable Graph graph;
    private List<String> nodePhases = List.of();

    /// Checks the systems and phases and computes the defined order of every group.
    ///
    /// @param systems the systems' metadata; the order computed does not depend on the list's order
    /// @param descriptors the phase descriptors present
    /// @throws IllegalStateException if an engine-build check fails, naming both systems or the system and the
    /// phase, or if a group's constraints and phases form a cycle, naming the cycle in order
    public Schedule(List<SystemInfo> systems, Collection<? extends PhaseDescriptor> descriptors) {
        this(systems, descriptors, List.of());
    }

    /// Checks the systems and phases and computes the defined order of every group, with provider-before-consumer
    /// edges beside the ordering constraints.
    ///
    /// @param systems the systems' metadata; the order computed does not depend on the list's order
    /// @param descriptors the phase descriptors present
    /// @param values the provider-before-consumer edges, as indices into `systems`, each within one group
    /// @throws IllegalStateException if an engine-build check fails, naming both systems or the system and the
    /// phase, or if a group's constraints, phases and provided values form a cycle, naming the cycle in order (and
    /// the value of each provider edge in it)
    public Schedule(
            List<SystemInfo> systems, Collection<? extends PhaseDescriptor> descriptors, Collection<ValueEdge> values) {
        this(systems, systems, descriptors, values);
    }

    /// Checks the systems and phases and computes the defined order of the systems an engine builds, which may be
    /// fewer than those its hosts declare: the others, which filters excluded, still make their hosts present and
    /// are seen by the checks of ordering constraints, but are no nodes, so a constraint naming one has no effect.
    ///
    /// @param systems the metadata of the systems built, the graph's nodes; the order computed does not depend on
    /// the list's order
    /// @param known the metadata of every system of the hosts present, every element of `systems` included (by
    /// identity)
    /// @param descriptors the phase descriptors present
    /// @param values the provider-before-consumer edges, as indices into `systems`, each within one group
    /// @throws IllegalStateException if an engine-build check fails, naming both systems or the system and the
    /// phase, or if a group's constraints, phases and provided values form a cycle, naming the cycle in order
    /// @throws IllegalArgumentException if `systems` holds an instance twice, or one absent from `known`
    public Schedule(
            List<SystemInfo> systems,
            List<SystemInfo> known,
            Collection<? extends PhaseDescriptor> descriptors,
            Collection<ValueEdge> values) {
        this.systems = List.copyOf(systems);
        new Builder(this.systems, List.copyOf(known), descriptors, values).build(this);
    }

    /// Runs the engine-build checks of phases alone: two descriptors for one phase; a system in a phase with
    /// no descriptor, or recording a group that differs from its phase descriptor's or that is now a phase;
    /// a descriptor whose group is now a phase; a phase ordered against another group's phase or group.
    ///
    /// @param systems the metadata of every system of the hosts present
    /// @param descriptors the phase descriptors present
    /// @throws IllegalStateException if a check fails, naming the system and the phase
    public static void checkPhases(List<SystemInfo> systems, Collection<? extends PhaseDescriptor> descriptors) {
        var all = List.copyOf(systems);
        new Builder(all, all, descriptors, List.of()).check(null);
    }

    /// Returns the groups known to the engine: those a system or a phase descriptor names.
    ///
    /// @return the groups' binary names, sorted
    public Set<String> groups() {
        return orders.keySet();
    }

    /// Returns the group of a phase.
    ///
    /// @param phase a phase annotation's binary name
    /// @return the binary name of its group, or `null` if no descriptor names that phase
    public @Nullable String groupOf(String phase) {
        return phases.get(phase);
    }

    /// Returns a group's systems in their defined order.
    ///
    /// @param group the group's binary name
    /// @return indices into the list of systems this schedule was built from; empty for an unknown group
    public int[] order(String group) {
        var order = orders.get(group);
        return order == null ? new int[0] : order.clone();
    }

    /// Returns a group's flush points: the positions, in its defined order, of its `@Flush` systems.
    ///
    /// @param group the group's binary name
    /// @return positions into [#order(String)], ascending
    public int[] flushes(String group) {
        var order = order(group);
        var positions = new int[order.length];
        var count = 0;
        for (var position = 0; position < order.length; position++) {
            if (systems.get(order[position]).flush()) {
                positions[count++] = position;
            }
        }
        return Arrays.copyOf(positions, count);
    }

    /// Returns the barrier edges of a group's `@Flush` systems: from every system before a flush point to it, and
    /// from it to every system after it. They are derived from the defined order and never change it.
    ///
    /// @param group the group's binary name
    /// @return the edges, as indices into the list of systems this schedule was built from, by flush point then
    /// position
    public List<Edge> barriers(String group) {
        var order = order(group);
        var edges = new ArrayList<Edge>();
        for (var flush : flushes(group)) {
            for (var position = 0; position < order.length; position++) {
                if (position < flush) {
                    edges.add(new Edge(order[position], order[flush]));
                } else if (position > flush) {
                    edges.add(new Edge(order[flush], order[position]));
                }
            }
        }
        return edges;
    }

    /// Returns the whole graph of a group, for running it on workers: its systems and its phases' keyless entry and
    /// exit nodes, in release order, which is a topological order and restricted to systems the defined order; and
    /// its ordering, phase, provided-value and `@Flush` barrier edges.
    ///
    /// @param group the group's binary name
    /// @return the graph; empty for an unknown group
    public GroupGraph graph(String group) {
        var graph = this.graph;
        var systemCount = systems.size();
        var local = new int[release.length];
        Arrays.fill(local, -1);
        var nodes = new int[release.length];
        var count = 0;
        for (var node : release) {
            if (group.equals(groupOfNode(node, systemCount))) {
                local[node] = count;
                nodes[count++] = node < systemCount ? node : -1;
            }
        }
        var edges = new IntPairs();
        if (graph != null) {
            for (var node : release) {
                if (local[node] >= 0) {
                    for (var successor : graph.successors(node)) {
                        if (local[successor] >= 0) {
                            edges.add(local[node], local[successor]);
                        }
                    }
                }
            }
        }
        for (var edge : barriers(group)) {
            edges.add(local[edge.from()], local[edge.to()]);
        }
        var successors = edges.toGraph(count);
        var start = new int[count + 1];
        var flat = new int[successors.successors.length];
        var at = 0;
        for (var node = 0; node < count; node++) {
            start[node] = at;
            for (var successor : successors.successors(node)) {
                flat[at++] = successor;
            }
        }
        start[count] = at;
        return new GroupGraph(Arrays.copyOf(nodes, count), start, flat);
    }

    private @Nullable String groupOfNode(int node, int systemCount) {
        if (node < systemCount) {
            return systems.get(node).group();
        }
        var phase = nodePhases.get(node - systemCount);
        var owner = phases.get(phase);
        return owner == null ? phase : owner;
    }

    /// A group's whole graph: its nodes in release order, each a system's index into the list of systems the
    /// schedule was built from, or `-1` for a keyless phase entry or exit node; and their successors, as
    /// indices into the nodes, in compressed rows.
    public static final class GroupGraph {
        private final int[] nodes;
        private final int[] successorStart;
        private final int[] successors;

        GroupGraph(int[] nodes, int[] successorStart, int[] successors) {
            this.nodes = nodes;
            this.successorStart = successorStart;
            this.successors = successors;
        }

        /// Returns the nodes in release order.
        ///
        /// @return the nodes; a copy
        public int[] nodes() {
            return nodes.clone();
        }

        /// Returns the start of each node's successors in [#successors()], with one more element at the end.
        ///
        /// @return the starts; a copy
        public int[] successorStart() {
            return successorStart.clone();
        }

        /// Returns the successors of every node, by node.
        ///
        /// @return the successors; a copy
        public int[] successors() {
            return successors.clone();
        }
    }

    /// An edge between two systems.
    ///
    /// @param from the index of the system that runs first
    /// @param to the index of the system that runs after it
    public record Edge(int from, int to) {}

    /// A provider-before-consumer edge: a value's provider runs before its consumer in their group.
    ///
    /// @param provider the index of the providing system
    /// @param consumer the index of the consuming system
    /// @param value the value annotation's binary name, named by a cycle's message
    public record ValueEdge(int provider, int consumer, String value) {}

    // Builds the graph of every group at once: no edge crosses groups, so the global order, restricted to a group,
    // is that group's own.
    private static final class Builder {

        private final List<SystemInfo> systems;
        // Every system of the hosts present, and the node of each: -1 for one that is not built.
        private final List<SystemInfo> known;
        private final int[] nodeOf;
        private final Map<String, PhaseDescriptor> descriptors = new TreeMap<>();
        private final Set<String> groups = new TreeSet<>();
        // The entry node of each phase, main phases included; its exit node is the next one.
        private final Map<String, Integer> entries = new HashMap<>();
        private final List<String> phaseNames = new ArrayList<>();
        private final List<String> nodePhases = new ArrayList<>();
        private final Map<String, List<Integer>> byHost = new HashMap<>();
        private final IntPairs edges = new IntPairs();
        private final Collection<ValueEdge> values;
        // The value of each provider edge, by provider and consumer, for cycle messages.
        private final Map<Long, String> valueLabels = new HashMap<>();

        Builder(
                List<SystemInfo> systems,
                List<SystemInfo> known,
                Collection<? extends PhaseDescriptor> descriptors,
                Collection<ValueEdge> values) {
            this.systems = systems;
            this.known = known;
            this.values = values;
            var nodes = new IdentityHashMap<SystemInfo, Integer>();
            for (var i = 0; i < systems.size(); i++) {
                nodes.put(systems.get(i), i);
            }
            nodeOf = new int[known.size()];
            var found = 0;
            for (var i = 0; i < nodeOf.length; i++) {
                nodeOf[i] = nodes.getOrDefault(known.get(i), -1);
                if (nodeOf[i] >= 0) {
                    found++;
                }
            }
            checkArgument(
                    nodes.size() == systems.size() && found == systems.size(),
                    "systems must be distinct instances, each of them in known");
            for (var descriptor : descriptors) {
                requireNonNull(descriptor, "descriptor");
                var other = this.descriptors.putIfAbsent(descriptor.phase(), descriptor);
                if (other != null) {
                    var names = new String[] {
                        other.getClass().getName(), descriptor.getClass().getName()
                    };
                    Arrays.sort(names);
                    throw new IllegalStateException("Phase " + descriptor.phase() + " has two descriptors, " + names[0]
                            + " and " + names[1] + ": remove the one not generated by ecs-processor");
                }
            }
        }

        // Collects the known groups (those a system or a phase descriptor names) and runs the checks of phases.
        void check(@Nullable Schedule schedule) {
            for (var info : known) {
                var group = info.group();
                if (group != null) {
                    groups.add(group);
                }
            }
            for (var descriptor : descriptors.values()) {
                groups.add(descriptor.group());
                if (schedule != null) {
                    schedule.phases.put(descriptor.phase(), descriptor.group());
                }
            }
            checkSystemPhases();
            checkPhaseGroups();
            checkPhaseEntries();
        }

        void build(Schedule schedule) {
            check(schedule);
            var sorted = sortedSystems();
            var sortedKnown = new Integer[known.size()];
            for (var i = 0; i < sortedKnown.length; i++) {
                sortedKnown[i] = i;
            }
            Arrays.sort(sortedKnown, (a, b) -> KEY.compare(known.get(a), known.get(b)));
            for (var index : sortedKnown) {
                byHost.computeIfAbsent(known.get(index).host(), host -> new ArrayList<>())
                        .add(index);
            }
            var n = systems.size();
            for (var group : groups) {
                addPhase(group, n);
            }
            for (var descriptor : descriptors.values()) {
                addPhase(descriptor.phase(), n);
            }
            // A standalone system is a node without edges: it belongs to no group's order.
            for (var index : sorted) {
                var phase = systems.get(index).phase();
                if (phase != null) {
                    var entry = entry(phase);
                    edges.add(entry, index);
                    edges.add(index, entry + 1);
                }
            }
            addPhaseEdges();
            addConstraintEdges(sorted);
            addValueEdges();
            order(schedule, n + phaseNames.size());
        }

        private void addPhaseEdges() {
            for (var descriptor : descriptors.values()) {
                var entry = entry(descriptor.phase());
                for (var name : descriptor.before()) {
                    var other = sibling(descriptor, name);
                    if (other >= 0) {
                        edges.add(entry + 1, other);
                    }
                }
                for (var name : descriptor.after()) {
                    var other = sibling(descriptor, name);
                    if (other >= 0) {
                        edges.add(other + 1, entry);
                    }
                }
            }
        }

        private void addConstraintEdges(int[] sorted) {
            for (var index : sorted) {
                for (var constraint : systems.get(index).constraints()) {
                    for (var target : targets(index, constraint)) {
                        if (constraint.before()) {
                            edges.add(index, target);
                        } else {
                            edges.add(target, index);
                        }
                    }
                }
            }
        }

        private void addValueEdges() {
            for (var edge : values) {
                edges.add(edge.provider(), edge.consumer());
                valueLabels.putIfAbsent(pair(edge.provider(), edge.consumer()), edge.value());
            }
        }

        private static long pair(int from, int to) {
            return ((long) from << Integer.SIZE) | Integer.toUnsignedLong(to);
        }

        private int[] sortedSystems() {
            var sorted = new Integer[systems.size()];
            for (var i = 0; i < sorted.length; i++) {
                sorted[i] = i;
            }
            Arrays.sort(sorted, (a, b) -> KEY.compare(systems.get(a), systems.get(b)));
            return Arrays.stream(sorted).mapToInt(Integer::intValue).toArray();
        }

        private int entry(String phase) {
            return requireNonNull(entries.get(phase), phase);
        }

        private void addPhase(String phase, int systemCount) {
            var entry = systemCount + phaseNames.size();
            entries.put(phase, entry);
            phaseNames.add("entry of " + phase);
            phaseNames.add("exit of " + phase);
            nodePhases.add(phase);
            nodePhases.add(phase);
            edges.add(entry, entry + 1);
        }

        private void checkSystemPhases() {
            for (var info : known) {
                var group = info.group();
                var phase = info.phase();
                if (group == null || phase == null) {
                    continue;
                }
                if (phase.equals(group)) {
                    var descriptor = descriptors.get(group);
                    if (descriptor != null) {
                        throw new IllegalStateException(
                                "System " + info + " records group " + group + ", which is now a phase of group "
                                        + descriptor.group() + ": recompile " + info.host());
                    }
                    continue;
                }
                var descriptor = descriptors.get(phase);
                if (descriptor == null) {
                    throw new IllegalStateException("System " + info + " is in phase " + phase
                            + ", which has no descriptor: compile it with ecs-processor");
                }
                if (!descriptor.group().equals(group)) {
                    throw new IllegalStateException("System " + info + " records group " + group + " for phase "
                            + phase + ", whose descriptor names group " + descriptor.group() + ": recompile "
                            + info.host());
                }
            }
        }

        // A descriptor whose group is itself a phase: that group was recompiled into a phase.
        private void checkPhaseGroups() {
            for (var descriptor : descriptors.values()) {
                var group = descriptors.get(descriptor.group());
                if (group != null) {
                    throw new IllegalStateException("Phase " + descriptor.phase() + " names group " + descriptor.group()
                            + ", which is now a phase of group " + group.group() + ": recompile "
                            + descriptor.phase());
                }
            }
        }

        private void checkPhaseEntries() {
            for (var descriptor : descriptors.values()) {
                checkPhaseEntries(descriptor, "before", descriptor.before());
                checkPhaseEntries(descriptor, "after", descriptor.after());
            }
        }

        private void checkPhaseEntries(PhaseDescriptor descriptor, String side, List<String> names) {
            for (var name : names) {
                if (name.equals(descriptor.group())) {
                    continue;
                }
                var other = descriptors.get(name);
                if (other != null) {
                    if (!other.group().equals(descriptor.group())) {
                        throw new IllegalStateException("Phase " + descriptor.phase() + " of group "
                                + descriptor.group() + " runs " + side + " phase " + name + ", which belongs to group "
                                + other.group() + ": a phase is ordered within its own group only");
                    }
                } else if (groups.contains(name)) {
                    throw new IllegalStateException("Phase " + descriptor.phase() + " of group " + descriptor.group()
                            + " runs " + side + " group " + name + ": a phase is ordered within its own group only");
                }
            }
        }

        // The entry node of a phase entry of a descriptor, or -1 when it names no known phase (no effect).
        private int sibling(PhaseDescriptor descriptor, String name) {
            if (name.equals(descriptor.group()) || descriptors.containsKey(name)) {
                return entry(name);
            }
            return -1;
        }

        private List<Integer> targets(int index, OrderingConstraint constraint) {
            var info = systems.get(index);
            var hosted = byHost.get(constraint.host());
            if (hosted == null) {
                return List.of();
            }
            var form = (constraint.before() ? "@Before(" : "@After(") + constraint.host();
            if (!constraint.method().isEmpty()) {
                var node = nodeOf[precise(info, constraint, hosted, form)];
                return node < 0 ? List.of() : List.of(node);
            }
            var targets = new ArrayList<Integer>();
            var matched = false;
            for (var target : hosted) {
                var other = known.get(target);
                if (Objects.equals(other.group(), info.group()) && Objects.equals(other.phase(), info.phase())) {
                    matched = true;
                    // A system no filter let through is absent: it orders nothing.
                    if (nodeOf[target] >= 0) {
                        targets.add(nodeOf[target]);
                    }
                }
            }
            if (!matched) {
                var inGroup = hosted.stream()
                        .anyMatch(target -> Objects.equals(known.get(target).group(), info.group()));
                throw new IllegalStateException("System " + info + "'s " + form + ") names no system of "
                        + constraint.host() + " in group " + info.group() + " and phase " + info.phase()
                        + (inGroup
                                ? ": name a system of another phase with method = \"...\""
                                : ": name a host with systems in group " + info.group()));
            }
            return List.copyOf(targets);
        }

        // The precise target of a constraint naming a method, which must be a system of the constraining system's
        // group; its index in known.
        private int precise(SystemInfo info, OrderingConstraint constraint, List<Integer> hosted, String form) {
            var named = form + ", method = \"" + constraint.method() + "\")";
            for (var target : hosted) {
                var other = known.get(target);
                if (other.method().equals(constraint.method())) {
                    if (other.group() == null) {
                        throw new IllegalStateException("System " + info + "'s " + named + " names " + other
                                + ", which is @Standalone: standalone systems are not ordering targets");
                    }
                    if (!Objects.equals(other.group(), info.group())) {
                        throw new IllegalStateException("System " + info + " is in group " + info.group() + ", but its "
                                + named + " names " + other + ", which is in group " + other.group()
                                + ": a constraint orders systems of one group");
                    }
                    return target;
                }
            }
            throw new IllegalStateException(
                    "System " + info + "'s " + named + " names no system of " + constraint.host());
        }

        private void order(Schedule schedule, int nodeCount) {
            var graph = edges.toGraph(nodeCount);
            var pending = new int[nodeCount];
            var ready = new Ready(nodeCount);
            for (var node = 0; node < nodeCount; node++) {
                pending[node] = graph.predecessorCount(node);
                if (pending[node] == 0) {
                    ready.add(node);
                }
            }
            var byGroup = new HashMap<String, IntPairs>();
            var released = 0;
            var release = new int[nodeCount];
            while (!ready.isEmpty()) {
                var node = ready.next();
                release[released] = node;
                var group = node < systems.size() ? systems.get(node).group() : null;
                if (group != null) {
                    byGroup.computeIfAbsent(group, key -> new IntPairs()).add(node, 0);
                }
                released++;
                for (var successor : graph.successors(node)) {
                    if (--pending[successor] == 0) {
                        ready.add(successor);
                    }
                }
            }
            if (released < nodeCount) {
                throw new IllegalStateException(cycle(graph, pending));
            }
            for (var group : groups) {
                var members = byGroup.get(group);
                schedule.orders.put(group, members == null ? new int[0] : members.firsts());
            }
            schedule.release = release;
            schedule.graph = graph;
            schedule.nodePhases = List.copyOf(nodePhases);
        }

        // Whether node a comes before node b in a cycle's message: systems by key, before every keyless node.
        private boolean lower(int a, int b) {
            var n = systems.size();
            return a < n && (b >= n || KEY.compare(systems.get(a), systems.get(b)) < 0);
        }

        // Walks predecessors among the unreleased nodes, each of which has one, until a node repeats.
        private String cycle(Graph graph, int[] pending) {
            var start = -1;
            for (var node = 0; node < pending.length; node++) {
                if (pending[node] > 0 && (start < 0 || lower(node, start))) {
                    start = node;
                }
            }
            var position = new int[pending.length];
            Arrays.fill(position, -1);
            var path = new ArrayList<Integer>();
            var node = start;
            while (position[node] < 0) {
                position[node] = path.size();
                path.add(node);
                node = unreleasedPredecessor(graph, pending, node);
            }
            var cycle = new ArrayList<Integer>();
            for (var i = path.size() - 1; i >= position[node]; i--) {
                cycle.add(path.get(i));
            }
            // Start at the cycle's lowest system, so the message does not depend on where the walk began.
            var first = 0;
            for (var i = 1; i < cycle.size(); i++) {
                if (lower(cycle.get(i), cycle.get(first))) {
                    first = i;
                }
            }
            var message = new StringBuilder("Ordering cycle in group ")
                    .append(group(cycle.get(first)))
                    .append(": ")
                    .append(name(cycle.get(first)));
            for (var i = 1; i <= cycle.size(); i++) {
                var from = cycle.get((first + i - 1) % cycle.size());
                var to = cycle.get((first + i) % cycle.size());
                var value = valueLabels.get(pair(from, to));
                message.append(value == null ? " -> " : " -(provides " + value + ")-> ")
                        .append(name(to));
            }
            return message.toString();
        }

        private static int unreleasedPredecessor(Graph graph, int[] pending, int node) {
            for (var predecessor : graph.predecessors(node)) {
                if (pending[predecessor] > 0) {
                    return predecessor;
                }
            }
            throw new IllegalStateException("An unreleased node has no unreleased predecessor");
        }

        private String name(int node) {
            var n = systems.size();
            return node < n ? systems.get(node).toString() : phaseNames.get(node - n);
        }

        private String group(int node) {
            var n = systems.size();
            if (node < n) {
                // A node of a cycle has edges, so it is a grouped system.
                return requireNonNull(systems.get(node).group(), "group");
            }
            var phase = nodePhases.get(node - n);
            var descriptor = descriptors.get(phase);
            return descriptor == null ? phase : descriptor.group();
        }

        // The ready nodes: keyless ones first, in any order, then systems by lowest key.
        private final class Ready {
            private final int[] keyless;
            private int keylessCount;
            private final PriorityQueue<Integer> keyed =
                    new PriorityQueue<>((a, b) -> KEY.compare(systems.get(a), systems.get(b)));

            Ready(int nodeCount) {
                keyless = new int[nodeCount];
            }

            void add(int node) {
                if (node < systems.size()) {
                    keyed.add(node);
                } else {
                    keyless[keylessCount++] = node;
                }
            }

            boolean isEmpty() {
                return keylessCount == 0 && keyed.isEmpty();
            }

            int next() {
                return keylessCount > 0 ? keyless[--keylessCount] : keyed.remove();
            }
        }
    }

    // A growable list of int pairs.
    private static final class IntPairs {
        private static final int INITIAL = 16;
        private int[] firsts = new int[INITIAL];
        private int[] seconds = new int[INITIAL];
        private int size;

        void add(int first, int second) {
            if (size == firsts.length) {
                firsts = Arrays.copyOf(firsts, size * 2);
                seconds = Arrays.copyOf(seconds, size * 2);
            }
            firsts[size] = first;
            seconds[size] = second;
            size++;
        }

        int[] firsts() {
            return Arrays.copyOf(firsts, size);
        }

        Graph toGraph(int nodeCount) {
            return new Graph(nodeCount, Arrays.copyOf(firsts, size), Arrays.copyOf(seconds, size));
        }
    }

    // Adjacency in both directions, in compressed rows; neighbours keep the order their edges were added in.
    private static final class Graph {
        private final int[] successorStart;
        private final int[] successors;
        private final int[] predecessorStart;
        private final int[] predecessors;

        Graph(int nodeCount, int[] from, int[] to) {
            successorStart = new int[nodeCount + 1];
            predecessorStart = new int[nodeCount + 1];
            successors = new int[from.length];
            predecessors = new int[from.length];
            fill(nodeCount, from, to, successorStart, successors);
            fill(nodeCount, to, from, predecessorStart, predecessors);
        }

        private static void fill(int nodeCount, int[] keys, int[] values, int[] start, int[] out) {
            for (var key : keys) {
                start[key + 1]++;
            }
            for (var node = 0; node < nodeCount; node++) {
                start[node + 1] += start[node];
            }
            var next = Arrays.copyOf(start, nodeCount);
            for (var i = 0; i < keys.length; i++) {
                out[next[keys[i]]++] = values[i];
            }
        }

        int predecessorCount(int node) {
            return predecessorStart[node + 1] - predecessorStart[node];
        }

        int[] successors(int node) {
            return Arrays.copyOfRange(successors, successorStart[node], successorStart[node + 1]);
        }

        int[] predecessors(int node) {
            return Arrays.copyOfRange(predecessors, predecessorStart[node], predecessorStart[node + 1]);
        }
    }
}
