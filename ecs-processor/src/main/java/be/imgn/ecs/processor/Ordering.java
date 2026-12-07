package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Placements.SystemRef;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import org.jspecify.annotations.Nullable;

/// The ordering graph the compilation can see, gathered across rounds by name, so that its cycles are found once the
/// rounds are over: the phases (of this compilation, and those its systems and phases name), and the systems of the
/// hosts of this compilation and of the classes their constraints name, transitively.
///
/// The graph is the runtime's, without keys: each phase has an entry and an exit node, its systems between them; a
/// phase before another, or after it, links the exit of the first to the entry of the second; a constraint links two
/// systems, and so does a provider and each consumer of its value in its group. A cycle made of phases only is
/// reported by the phase step; one with a system, on the first system of the cycle in this compilation.
final class Ordering {

    private final Map<String, PhaseNode> phases = new LinkedHashMap<>();
    private final Map<String, List<SystemNode>> hosts = new LinkedHashMap<>();

    /// Records a phase annotation and the phases its entries name, if not recorded yet.
    void addPhase(ProcessingContext context, TypeElement phase) {
        var name = binaryName(context, phase);
        if (phases.containsKey(name) || !Placements.isPhase(phase)) {
            return;
        }
        var declaration = context.annotation(phase, Names.PHASE_ANNOTATION).orElseThrow();
        var group = Placements.typeOf(declaration, "group");
        var before = Placements.typesOf(declaration, "before");
        var after = Placements.typesOf(declaration, "after");
        if (group == null || before == null || after == null) {
            return;
        }
        phases.put(
                name,
                new PhaseNode(
                        name,
                        phase.getQualifiedName().toString(),
                        context.isFromSource(phase),
                        binaryName(context, group),
                        names(context, before),
                        names(context, after)));
        before.forEach(entry -> addPhase(context, entry));
        after.forEach(entry -> addPhase(context, entry));
    }

    /// Records the systems of a host of this compilation, and those of the classes their constraints name.
    void addHost(ProcessingContext context, TypeElement host) {
        var pending = new ArrayList<TypeElement>();
        pending.add(host);
        var placements = new Placements(context);
        while (!pending.isEmpty()) {
            var type = pending.removeLast();
            var name = binaryName(context, type);
            if (hosts.containsKey(name)) {
                continue;
            }
            var systems = new ArrayList<SystemNode>();
            var refs = placements.systemsOf(type);
            for (var system : refs) {
                var placement = system.placement();
                // A standalone system has no group and no edges.
                if (placement == null) {
                    continue;
                }
                var constraints = constraints(context, type, system, pending);
                addPhase(context, placement.phase());
                systems.add(new SystemNode(
                        name,
                        type.getQualifiedName().toString(),
                        system.index(),
                        system.name(),
                        binaryName(context, placement.group()),
                        binaryName(context, placement.phase()),
                        context.isFromSource(type),
                        constraints,
                        providedValue(context, system.method()),
                        consumedValues(context, system.method())));
            }
            hosts.put(name, systems);
        }
    }

    // The binary name of the value a system provides, or null if it provides none, or several, which the host step
    // reports.
    private static @Nullable String providedValue(ProcessingContext context, ExecutableElement method) {
        var annotations = context.annotationsAnnotatedWith(method, Names.VALUE_ANNOTATION);
        return annotations.size() == 1 ? valueName(context, annotations.getFirst()) : null;
    }

    // The binary names of the values a system consumes, through its parameters.
    private static List<String> consumedValues(ProcessingContext context, ExecutableElement method) {
        return method.getParameters().stream()
                .flatMap(parameter -> context.annotationsAnnotatedWith(parameter, Names.VALUE_ANNOTATION).stream())
                .map(reader -> valueName(context, reader))
                .distinct()
                .toList();
    }

    private static String valueName(ProcessingContext context, AnnotationReader reader) {
        return binaryName(
                context, MoreElements.asType(reader.mirror().getAnnotationType().asElement()));
    }

    // The constraints of a system as written, adding the classes they name to the pending ones.
    private static List<Constraint> constraints(
            ProcessingContext context, TypeElement host, SystemRef system, List<TypeElement> pending) {
        var constraints = new ArrayList<Constraint>();
        for (var before : List.of(true, false)) {
            for (var reader : context.annotations(system.method(), before ? Names.BEFORE : Names.AFTER)) {
                if (!(reader.raw("value").getValue() instanceof TypeMirror value)) {
                    continue;
                }
                TypeElement target;
                if (value.getKind() == TypeKind.VOID) {
                    target = host;
                } else if (value instanceof DeclaredType declared) {
                    target = MoreElements.asType(declared.asElement());
                } else {
                    continue;
                }
                pending.add(target);
                constraints.add(new Constraint(before, binaryName(context, target), reader.string("method")));
            }
        }
        return constraints;
    }

    /// Returns the cycles made of phases only, each with the phase of this compilation to report it on.
    List<Cycle> phaseCycles() {
        var nodes = new ArrayList<String>();
        var groups = new LinkedHashSet<String>();
        for (var phase : phases.values()) {
            nodes.add(phase.name());
            groups.add(phase.group());
        }
        nodes.addAll(groups);
        var cycles = new ArrayList<Cycle>();
        for (var cycle : Cycles.find(
                nodes,
                this::phaseSuccessors,
                component -> component.stream()
                        .map(phases::get)
                        .filter(Objects::nonNull)
                        .filter(PhaseNode::fromSource)
                        .map(PhaseNode::name)
                        .min(Comparator.naturalOrder())
                        .orElse(null))) {
            var start = Objects.requireNonNull(phases.get(cycle.getFirst()));
            cycles.add(new Cycle(
                    start.qualifiedName(),
                    null,
                    "The phases of @" + simpleName(start.group()) + " form a cycle: "
                            + cycle.stream()
                                    .map(phase -> "@" + simpleName(phase))
                                    .collect(Collectors.joining(" -> "))));
        }
        return cycles;
    }

    // A phase's successors: the phases it runs before, and those that run after it; a group's, the phases that run
    // after it. Entries naming a phase of another group are ignored: the phase step reports them.
    private Collection<String> phaseSuccessors(String node) {
        var successors = new ArrayList<String>();
        var phase = phases.get(node);
        var group = phase == null ? node : phase.group();
        if (phase != null) {
            phase.before().stream().filter(entry -> inGroup(entry, group)).forEach(successors::add);
        }
        for (var other : phases.values()) {
            if (other.group().equals(group) && other.after().contains(node)) {
                successors.add(other.name());
            }
        }
        return successors;
    }

    private boolean inGroup(String entry, String group) {
        var phase = phases.get(entry);
        return phase == null ? entry.equals(group) : phase.group().equals(group);
    }

    /// Returns the cycles with a system, each with the system of this compilation to report it on. A group whose
    /// phases form a cycle is skipped: that cycle is the phase step's.
    List<Cycle> systemCycles() {
        var cyclicGroups = new LinkedHashSet<String>();
        for (var cycle : Cycles.find(phaseNodes(), this::phaseSuccessors, component -> component.getFirst())) {
            var phase = phases.get(cycle.getFirst());
            cyclicGroups.add(phase == null ? cycle.getFirst() : phase.group());
        }
        var systems = hosts.values().stream()
                .flatMap(List::stream)
                .filter(system -> !cyclicGroups.contains(system.group()))
                .toList();
        var nodes = new ArrayList<Node>();
        for (var phase : phases.values()) {
            if (!cyclicGroups.contains(phase.group())) {
                nodes.add(new Boundary(phase.name(), true));
                nodes.add(new Boundary(phase.name(), false));
            }
        }
        for (var group : systems.stream().map(SystemNode::group).distinct().toList()) {
            nodes.add(new Boundary(group, true));
            nodes.add(new Boundary(group, false));
        }
        nodes.addAll(systems);
        var graph = new SystemGraph(systems);
        var order = Comparator.comparing(SystemNode::host).thenComparingInt(SystemNode::index);
        var cycles = new ArrayList<Cycle>();
        for (var cycle : Cycles.find(
                nodes,
                graph::successors,
                component -> component.stream()
                        .filter(SystemNode.class::isInstance)
                        .map(SystemNode.class::cast)
                        .filter(SystemNode::fromSource)
                        .min(order)
                        .orElse(null))) {
            var start = (SystemNode) cycle.getFirst();
            cycles.add(new Cycle(
                    start.qualifiedHost(),
                    start.method(),
                    "The systems of @" + simpleName(start.group()) + " form an ordering cycle: "
                            + describe(cycle, graph)
                            + hint(cycle, graph)));
        }
        return cycles;
    }

    private List<String> phaseNodes() {
        var nodes = new ArrayList<>(phases.keySet());
        phases.values().stream().map(PhaseNode::group).distinct().forEach(nodes::add);
        return nodes;
    }
    // The systems a constraint names: the precise one, of the same group, or those of the host in the same group and
    // phase. A target class without such a system names none: the host step reports it.
    private List<SystemNode> targets(SystemNode system, Constraint constraint) {
        return hosts.getOrDefault(constraint.host(), List.of()).stream()
                .filter(target -> !target.equals(system))
                .filter(target -> constraint.method().isEmpty()
                        ? target.phase().equals(system.phase())
                        : target.method().equals(constraint.method())
                                && target.group().equals(system.group()))
                .toList();
    }

    // The nodes of a cycle in order, an entry and the exit after it as their phase, and a lone one as the start or
    // end of its phase; a provider edge names its value.
    private static String describe(List<Node> cycle, SystemGraph graph) {
        var text = new StringBuilder();
        Node previous = null;
        int index = 0;
        while (index < cycle.size()) {
            var node = cycle.get(index);
            if (previous != null) {
                var value = previous instanceof SystemNode from && node instanceof SystemNode to
                        ? graph.provided(from, to)
                        : null;
                text.append(value == null ? " -> " : " -(provides @" + simpleName(value) + ")-> ");
            }
            previous = node;
            switch (node) {
                case SystemNode system -> text.append(system.host()).append('.').append(system.method());
                case Boundary boundary -> {
                    var phase = "@" + simpleName(boundary.phase());
                    if (boundary.entry()
                            && index + 1 < cycle.size()
                            && cycle.get(index + 1).equals(new Boundary(boundary.phase(), false))) {
                        text.append(phase);
                        index++;
                        previous = cycle.get(index);
                    } else {
                        text.append(boundary.entry() ? "the start of " : "the end of ")
                                .append(phase);
                    }
                }
            }
            index++;
        }
        return text.toString();
    }

    // What closes a cycle, from its edges between systems (the cycle repeats its start last): a provider edge is fixed
    // by moving a consumer or a provider to another phase, any other by changing a @Before or @After.
    private static String hint(List<Node> cycle, SystemGraph graph) {
        var provided = false;
        var constrained = false;
        for (int index = 0; index + 1 < cycle.size(); index++) {
            if (cycle.get(index) instanceof SystemNode from && cycle.get(index + 1) instanceof SystemNode to) {
                if (graph.provided(from, to) == null) {
                    constrained = true;
                } else {
                    provided = true;
                }
            }
        }
        if (!provided) {
            return ": remove or change one of the @Before or @After that close it";
        }
        return constrained
                ? ": remove or change one of the @Before or @After that close it, or move a consumer to a phase that"
                        + " runs after its provider's"
                : ": move the consumer to a phase that runs after its provider's, or the provider to an earlier one";
    }

    // The simple name of a binary name, nested classes included: a.B$C is B.C.
    private static String simpleName(String binaryName) {
        return binaryName.substring(binaryName.lastIndexOf('.') + 1).replace('$', '.');
    }

    private static String binaryName(ProcessingContext context, TypeElement type) {
        return context.elements().getBinaryName(type).toString();
    }

    private static List<String> names(ProcessingContext context, List<TypeElement> types) {
        return types.stream().map(type -> binaryName(context, type)).toList();
    }

    // The edges among systems and phase boundaries, with each system's successors computed once: an @After edge
    // runs from its target to the constrained system, so it is found from the constrained side; a provider edge runs
    // from a provider to each consumer of its value in its group.
    private final class SystemGraph {

        private final Map<String, List<SystemNode>> byPhase = new LinkedHashMap<>();
        private final Map<SystemNode, List<Node>> next = new LinkedHashMap<>();
        private final Map<SystemNode, Map<SystemNode, String>> provided = new LinkedHashMap<>();

        SystemGraph(List<SystemNode> systems) {
            for (var system : systems) {
                byPhase.computeIfAbsent(system.phase(), phase -> new ArrayList<>())
                        .add(system);
                next.computeIfAbsent(system, key -> new ArrayList<>()).add(new Boundary(system.phase(), false));
            }
            for (var system : systems) {
                for (var constraint : system.constraints()) {
                    for (var target : targets(system, constraint)) {
                        if (constraint.before()) {
                            next.computeIfAbsent(system, key -> new ArrayList<>())
                                    .add(target);
                        } else {
                            next.computeIfAbsent(target, key -> new ArrayList<>())
                                    .add(system);
                        }
                    }
                }
            }
            addProviderEdges(systems);
        }

        // A provider runs before the consumers of its value in its group, whatever their phases.
        private void addProviderEdges(List<SystemNode> systems) {
            for (var provider : systems) {
                var value = provider.provides();
                if (value == null) {
                    continue;
                }
                for (var consumer : systems) {
                    if (!consumer.equals(provider)
                            && consumer.group().equals(provider.group())
                            && consumer.consumes().contains(value)) {
                        next.computeIfAbsent(provider, key -> new ArrayList<>()).add(consumer);
                        provided.computeIfAbsent(provider, key -> new LinkedHashMap<>())
                                .put(consumer, value);
                    }
                }
            }
        }

        /// Returns the value a provider edge from a system to another carries, or `null` if there is none.
        @Nullable
        String provided(SystemNode from, SystemNode to) {
            var values = provided.get(from);
            return values == null ? null : values.get(to);
        }

        Collection<Node> successors(Node node) {
            return switch (node) {
                case Boundary boundary
                when boundary.entry() -> {
                    var successors = new ArrayList<Node>();
                    successors.add(new Boundary(boundary.phase(), false));
                    successors.addAll(byPhase.getOrDefault(boundary.phase(), List.of()));
                    yield successors;
                }
                case Boundary boundary ->
                    phaseSuccessors(boundary.phase()).stream()
                            .<Node>map(phase -> new Boundary(phase, true))
                            .toList();
                case SystemNode system -> next.getOrDefault(system, List.of());
            };
        }
    }

    /// A cycle to report.
    ///
    /// @param type the qualified name of the class to report it on: the phase, or the host
    /// @param method the system to report it on, or `null` for a phase
    /// @param message the message, naming the cycle in order
    record Cycle(String type, @Nullable String method, String message) {}

    /// A node of the ordering graph.
    private sealed interface Node permits Boundary, SystemNode {}

    /// The entry or the exit of a phase, or of a group's main phase.
    ///
    /// @param phase the binary name of the phase or the group
    /// @param entry whether this is the entry, else the exit
    private record Boundary(String phase, boolean entry) implements Node {}

    /// A system.
    ///
    /// @param host the binary name of its host
    /// @param qualifiedHost the qualified name of its host, to find it again
    /// @param index its declaration index among the host's systems
    /// @param method its name
    /// @param group the binary name of its group
    /// @param phase the binary name of its phase, the group for the main phase
    /// @param fromSource whether its host is of this compilation
    /// @param constraints its constraints as written
    /// @param provides the binary name of the value it provides, or `null`
    /// @param consumes the binary names of the values it consumes
    private record SystemNode(
            String host,
            String qualifiedHost,
            int index,
            String method,
            String group,
            String phase,
            boolean fromSource,
            List<Constraint> constraints,
            @Nullable String provides,
            List<String> consumes)
            implements Node {}

    /// A constraint as written.
    ///
    /// @param before whether the system runs before the target
    /// @param host the binary name of the target's class
    /// @param method the target system, or empty for every system of the host in the group and phase
    private record Constraint(boolean before, String host, String method) {}

    /// A phase.
    ///
    /// @param name its binary name
    /// @param qualifiedName its qualified name, to find it again
    /// @param fromSource whether it is of this compilation
    /// @param group the binary name of its group
    /// @param before the binary names of its `before` entries
    /// @param after the binary names of its `after` entries
    private record PhaseNode(
            String name,
            String qualifiedName,
            boolean fromSource,
            String group,
            List<String> before,
            List<String> after) {}
}
