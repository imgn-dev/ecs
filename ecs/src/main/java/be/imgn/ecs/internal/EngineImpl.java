package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.SystemHandle;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedObserver;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.ObserverInfo;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.spi.ValueDescriptor;
import be.imgn.ecs.spi.ValueUse;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.PreDestroy;
import be.imgn.inject.Singleton;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ThreadFactory;
import org.jspecify.annotations.Nullable;

/// The engine: creates the systems of every contribution, groups and orders them, and matches tables against them.
///
/// It depends on the world, so a component constructor that throws fails engine build before any system exists.
@Singleton
@ExposeAs(Engine.class)
public final class EngineImpl implements Engine {

    private static final Comparator<GeneratedObserver> OBSERVER_ORDER = Comparator.<GeneratedObserver, String>comparing(
                    observer -> observer.info().host())
            .thenComparingInt(observer -> observer.info().declarationIndex());

    private final WorldImpl world;
    private final GeneratedSystem[] systems;
    private final @Nullable AspectMasks[] masks;
    private final Map<String, SystemGroupImpl> groups = new HashMap<>();
    // Every system, grouped or standalone, by host binary name and method name.
    private final Map<String, SystemEntry> entries = new HashMap<>();
    private final Schedule schedule;
    private final Context context;
    // With workers: the scheduler, the workers, and the node of each @Parallel system, by index in systems.
    private final @Nullable ParallelTick parallel;
    private final @Nullable Workers workers;
    private final @Nullable ParallelNode[] nodes;
    private boolean closed;

    /// Builds the engine, in this order: the contributions sorted by host name and the host filter applied; the
    /// checks of phases over every system of an included host; the members built decided by the group filter; the
    /// layouts and provided values of the built members checked; the ordering checks; the members created; the
    /// order computed; the required groups checked.
    ///
    /// @param world the world
    /// @param contributions the systems of every host
    /// @param phases the descriptors of every phase
    /// @param values the descriptors of every provided value
    /// @param config the engine configuration
    /// @throws IllegalStateException if a member uses a component whose layout differs from the one it was compiled
    /// against, or has no descriptor, or if a check of the provided values fails (both before any contribution
    /// creates a member); if a contribution creates a member engine build did not decide to build, or misses one;
    /// if a required group has no system built, or is a phase; if a system uses a component the world has no
    /// descriptor for, if an engine-build check of the systems' phases and ordering constraints fails, or if they
    /// form a cycle; if systems of one group disagree on its parallel declaration, or if the configuration
    /// overrides the parallelism of a phase; with workers, if the thread factory returns `null`, a virtual thread
    /// or a started thread, or if a worker cannot create its instance of a `@Parallel` system, every started
    /// worker being joined first
    @Inject
    public EngineImpl(
            WorldImpl world,
            Set<SystemContribution> contributions,
            Set<PhaseDescriptor> phases,
            Set<ValueDescriptor> values,
            EngineConfig config) {
        requireNonNull(config, "config");
        this.world = world;
        var configs = ApiAccess.configs();
        // 1. Order and host filter; 2. phase checks over every system of an included host; 3. the built set.
        var composition = new Composition(contributions, configs.hostFilter(config));
        Schedule.checkPhases(composition.known(), phases);
        composition.decide(configs.groupFilter(config));
        // 4. Layouts, before any generated class is instantiated; 5. values of the built members.
        composition.checkLayouts(world);
        var uses = composition.valueUses();
        var provided = new Values(values, uses);
        // 7, checks first: without legacy contributions, every system built is known before creation.
        var built = composition.builtSystems();
        var ordered = composition.hasLegacy()
                ? null
                : new Schedule(built, composition.known(), phases, provided.edges(built, composition.builtObservers()));
        // 8. Required groups, before creation when the built systems are known.
        var required = configs.requiredGroups(config);
        if (ordered != null) {
            requireGroups(ordered, built, required);
        }
        // 6. Creation.
        context = new Context(world, provided, composition);
        var observed = new ArrayList<GeneratedObserver>();
        var created = create(composition, observed);
        context.built();
        systems = ordered == null ? created.toArray(GeneratedSystem[]::new) : inOrder(created, composition);
        observed.sort(OBSERVER_ORDER);
        var observers = observed.toArray(GeneratedObserver[]::new);
        attach(observers);
        world.systems(systems);
        var observerNames = observe(observers);
        masks = new AspectMasks[systems.length];
        var infos = new ArrayList<SystemInfo>(systems.length);
        for (var i = 0; i < systems.length; i++) {
            masks[i] = mask(systems[i]);
            infos.add(systems[i].info());
        }
        schedule = ordered != null
                ? ordered
                : new Schedule(infos, known(composition, infos), phases, provided.edges(infos, observerNames));
        if (ordered == null) {
            requireGroups(schedule, infos, required);
        }
        index();
        nodes = new ParallelNode[systems.length];
        checkGroups(config);
        world.listen(this::match);
        var factory = configs.threadFactory(config);
        var count = configs.workerCount(config);
        if (count < 0) {
            count = Math.max(0, Runtime.getRuntime().availableProcessors() - 1);
        }
        if (factory == null || count == 0) {
            parallel = null;
            workers = null;
            return;
        }
        world.support().concurrent();
        parallel = new ParallelTick(count);
        var started = startWorkers(parallel, factory, provided);
        workers = started;
        started.buildOrStop(() -> parallelize(infos, uses, configs.parallel(config)));
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public SystemGroup systems(Class<? extends Annotation> group) {
        requireNonNull(group, "group");
        checkArgument(
                group != Standalone.class,
                "Standalone systems form no group: tick each one through engine.system(host, method)");
        var name = group.getName();
        var owner = schedule.groupOf(name);
        if (owner != null) {
            throw new IllegalArgumentException(
                    name + " is a phase of group " + owner + ": tick the group, which runs every phase of it");
        }
        return groups.computeIfAbsent(name, key -> group(key, new int[0], new int[0]));
    }

    @Override
    public <H> SystemHandle<H> system(Class<H> host, String method) {
        requireNonNull(host, "host");
        requireNonNull(method, "method");
        var entry = entries.get(host.getName() + "#" + method);
        if (entry == null) {
            throw new IllegalArgumentException("No system " + host.getName() + "#" + method);
        }
        return new SystemView<>(entry, SystemEntry.bean(host, entry.system()));
    }

    @Override
    public boolean hasSystem(Class<?> host, String method) {
        requireNonNull(host, "host");
        requireNonNull(method, "method");
        return entries.containsKey(host.getName() + "#" + method);
    }

    @PreDestroy
    @Override
    public void close() {
        checkState(!world.observing(), "The engine cannot be closed from an observer");
        checkState(!world.ticking(), "The engine cannot be closed during a tick");
        if (closed) {
            return;
        }
        closed = true;
        world.markClosed();
        var workers = this.workers;
        if (workers != null) {
            workers.stop();
        }
    }

    // Asks every contribution for its members, checking that each created only members engine build decided to build.
    private List<GeneratedSystem> create(Composition composition, List<GeneratedObserver> observed) {
        var created = new ArrayList<GeneratedSystem>();
        for (var contribution : composition.contributions()) {
            for (var system : contribution.create(context)) {
                composition.checkCreated(contribution, system.info());
                created.add(system);
            }
            for (var observer : contribution.observers(context)) {
                composition.checkCreated(contribution, observer.info());
                observed.add(observer);
            }
        }
        checkObserversCreated(composition, observed);
        return created;
    }

    // Every system of the included hosts, and those legacy contributions created.
    private static List<SystemInfo> known(Composition composition, List<SystemInfo> created) {
        var known = new ArrayList<SystemInfo>(composition.known());
        var listed = Collections.newSetFromMap(new IdentityHashMap<SystemInfo, Boolean>());
        listed.addAll(known);
        for (var info : created) {
            if (!listed.contains(info)) {
                known.add(info);
            }
        }
        return known;
    }

    // The created systems in the order of the built systems, which the schedule computed before creation indexes.
    private static GeneratedSystem[] inOrder(List<GeneratedSystem> created, Composition composition) {
        var built = composition.builtSystems();
        var positions = new IdentityHashMap<SystemInfo, Integer>();
        for (var i = 0; i < built.size(); i++) {
            positions.put(built.get(i), i);
        }
        var ordered = new GeneratedSystem[built.size()];
        for (var system : created) {
            var position = requireNonNull(positions.get(system.info()), "position");
            checkState(ordered[position] == null, "System %s was created twice", system.info());
            ordered[position] = system;
        }
        for (var i = 0; i < ordered.length; i++) {
            checkState(
                    ordered[i] != null,
                    "System %s was not created by its contribution, though engine build decided to build it",
                    built.get(i));
        }
        return ordered;
    }

    // Every observer engine build decided to build was created by its contribution.
    private static void checkObserversCreated(Composition composition, List<GeneratedObserver> created) {
        var missing = new TreeSet<String>(composition.builtObservers());
        for (var observer : created) {
            var info = observer.info();
            missing.remove(info.host() + "#" + info.method());
        }
        checkState(
                missing.isEmpty(),
                "Observers %s were not created by their contribution, though engine build decided to build them",
                missing);
    }

    // A required group must have a built system, in it or in its phases, active or not; a phase is no group.
    private static void requireGroups(
            Schedule schedule, List<SystemInfo> systems, Set<Class<? extends Annotation>> required) {
        var names = new TreeSet<String>();
        for (var group : required) {
            names.add(group.getName());
        }
        for (var name : names) {
            var owner = schedule.groupOf(name);
            if (owner != null) {
                throw new IllegalStateException(name + " is a phase of group " + owner + ": require " + owner);
            }
        }
        for (var system : systems) {
            var group = system.group();
            if (group != null) {
                names.remove(group);
            }
        }
        if (!names.isEmpty()) {
            throw new IllegalStateException("Required groups have no system built: " + String.join(", ", names)
                    + ". A group filter or a host filter may exclude their systems, an inject condition may remove"
                    + " their hosts, their module may be absent, or the annotation may be no group of any system");
        }
    }

    // Creates the groups and indexes every system, grouped or standalone, for its handle.
    private void index() {
        for (var group : schedule.groups()) {
            var impl = group(group, schedule.order(group), schedule.flushes(group));
            groups.put(group, impl);
            var optional = Optional.<SystemGroup>of(impl);
            for (var position = 0; position < impl.size(); position++) {
                var system = impl.system(position);
                entries.put(
                        key(system),
                        new SystemEntry(world, system, impl.buffer(position), impl.active(), position, optional));
            }
        }
        // A standalone system belongs to no group: its flag is its own.
        for (var system : systems) {
            if (system.info().group() == null) {
                entries.put(
                        key(system),
                        new SystemEntry(
                                world,
                                system,
                                context.buffer(system.info()),
                                new boolean[] {true},
                                0,
                                Optional.empty()));
            }
        }
    }

    /// Returns the worker threads, empty without workers; for tests.
    Thread[] workerThreads() {
        var workers = this.workers;
        return workers == null ? new Thread[0] : workers.threads();
    }

    /// Returns the scheduler, `null` without workers; for tests.
    @Nullable
    ParallelTick parallelTick() {
        return parallel;
    }

    /// Returns the node of a `@Parallel` system, `null` without workers; for tests.
    @Nullable
    ParallelNode node(Class<?> host, String method) {
        for (var i = 0; i < systems.length; i++) {
            var info = systems[i].info();
            if (info.host().equals(host.getName()) && info.method().equals(method)) {
                return nodes[i];
            }
        }
        return null;
    }

    // Systems of one group must agree on its parallel declaration; EngineConfig.parallel takes groups, not phases.
    private void checkGroups(EngineConfig config) {
        var declared = new HashMap<String, SystemInfo>();
        for (var system : systems) {
            var info = system.info();
            var group = info.group();
            if (group == null) {
                continue;
            }
            var other = declared.putIfAbsent(group, info);
            if (other != null && other.access().groupParallel() != info.access().groupParallel()) {
                throw new IllegalStateException("Group " + group + " is declared parallel = "
                        + other.access().groupParallel() + " by " + other + " and parallel = "
                        + info.access().groupParallel() + " by " + info
                        + ": recompile them against one version of " + group);
            }
        }
        for (var group : ApiAccess.configs().parallel(config).keySet()) {
            var owner = schedule.groupOf(group);
            if (owner != null) {
                throw new IllegalStateException("EngineConfig.parallel names " + group + ", a phase of group " + owner
                        + ": override the group's parallelism instead");
            }
        }
    }

    // Starts the workers; each creates its instance of every @Parallel system, whose node it then gets.
    private Workers startWorkers(ParallelTick parallel, ThreadFactory factory, Values provided) {
        var indices = new ArrayList<Integer>();
        for (var i = 0; i < systems.length; i++) {
            if (systems[i].info().access().parallel()) {
                indices.add(i);
            }
        }
        var participants = parallel.participants();
        var instances = new GeneratedSystem[indices.size()][participants];
        var queries = new Query[indices.size()][participants][];
        for (var k = 0; k < indices.size(); k++) {
            var system = systems[indices.get(k)];
            instances[k][0] = system;
            queries[k][0] = context.queries(system.info());
        }
        var inert = CommandBuffer.newBuffer(
                world, "A worker's instance never records: a @Parallel system records through its chunk's Commands");
        var started = Workers.start(parallel, factory, worker -> {
            for (var k = 0; k < instances.length; k++) {
                var workerContext = new WorkerContext(world, inert, provided::descriptor, instances[k][0].info());
                var instance = instances[k][0].newWorkerInstance(workerContext);
                instance.attach(world.support());
                instances[k][worker + 1] = instance;
                queries[k][worker + 1] = workerContext.close();
            }
        });
        started.buildOrStop(() -> {
            for (var k = 0; k < indices.size(); k++) {
                var index = indices.get(k);
                var entry = requireNonNull(entries.get(key(systems[index])));
                var node = new ParallelNode(world, instances[k], queries[k], entry.flags(), entry.index());
                nodes[index] = node;
                entry.parallel(parallel, node);
            }
        });
        return started;
    }

    // Gives each group that runs in parallel, or holds @Parallel systems, its runner.
    private void parallelize(List<SystemInfo> infos, List<ValueUse> uses, Map<String, Boolean> overrides) {
        var parallel = requireNonNull(this.parallel);
        var access = new Access(infos, uses);
        for (var name : schedule.groups()) {
            var group = groups.get(name);
            if (group == null || group.size() == 0) {
                continue;
            }
            var order = schedule.order(name);
            var positions = new int[systems.length];
            Arrays.fill(positions, -1);
            @Nullable ParallelNode[] groupNodes = new ParallelNode[order.length];
            var any = false;
            for (var position = 0; position < order.length; position++) {
                positions[order[position]] = position;
                groupNodes[position] = nodes[order[position]];
                any |= groupNodes[position] != null;
            }
            var override = overrides.get(name);
            var declared = group.system(0).info().access().groupParallel();
            if (override != null ? override : declared) {
                var graph = new ParallelGraph(schedule.graph(name), access);
                var graphNodes = graph.nodes();
                for (var node = 0; node < graphNodes.length; node++) {
                    if (graphNodes[node] >= 0) {
                        graphNodes[node] = positions[graphNodes[node]];
                    }
                }
                group.runner(GroupRunner.parallel(
                        world, parallel, group, graphNodes, graph.successorStart(), graph.successors(), groupNodes));
            } else if (any) {
                group.runner(GroupRunner.sequential(world, parallel, group, groupNodes));
            }
        }
    }

    // Tracking starts once every host exists, so tables a host populated at construction get stamp columns too.
    private void attach(GeneratedObserver[] observers) {
        for (var system : systems) {
            system.attach(world.support());
            var info = system.info();
            track(info, info.changed());
            track(info, info.added());
        }
        for (var observer : observers) {
            observer.attach(world.support());
            var info = observer.info();
            track(info, info.changed());
            track(info, info.added());
        }
        for (var component : context.tracked()) {
            world.track(component);
        }
    }

    // Hands the world the observers with their buffers, once every component they track is tracked; returns their
    // names, as `host#method`.
    private Set<String> observe(GeneratedObserver[] observers) {
        var names = new HashSet<String>();
        if (observers.length != 0) {
            @Nullable CommandBuffer[] buffers = new CommandBuffer[observers.length];
            for (var i = 0; i < observers.length; i++) {
                buffers[i] = context.buffer(observers[i].info());
                names.add(observers[i].info().toString());
            }
            world.observers(new Observers(world, observers, buffers));
        }
        return names;
    }

    private void track(MemberInfo info, List<String> components) {
        for (var component : components) {
            var id = world.componentId(component);
            if (id < 0) {
                throw noDescriptor(info, component);
            }
            world.track(id);
        }
    }

    private static String key(GeneratedSystem system) {
        return system.info().host() + "#" + system.info().method();
    }

    private SystemGroupImpl group(String name, int[] order, int[] flushes) {
        var members = new GeneratedSystem[order.length];
        @Nullable CommandBuffer[] buffers = new CommandBuffer[order.length];
        for (var i = 0; i < order.length; i++) {
            members[i] = systems[order[i]];
            buffers[i] = context.buffer(members[i].info());
        }
        return new SystemGroupImpl(name, world, members, buffers, flushes);
    }

    // A no-entity system gets no masks, so no table: it runs once per tick, with no entity.
    private @Nullable AspectMasks mask(GeneratedSystem system) {
        var info = system.info();
        // A @Nullable component parameter is not in the aspect, but its generated loop needs the component's id.
        for (var component : info.components()) {
            if (world.componentId(component) < 0) {
                throw noDescriptor(info, component);
            }
        }
        if (info.components().isEmpty() && info.all().isEmpty() && info.any().isEmpty()) {
            return null;
        }
        return world.masks(info.host() + "#" + info.method(), info.all(), info.none(), info.any(), false);
    }

    static IllegalStateException noDescriptor(MemberInfo member, String component) {
        return new IllegalStateException(
                (member instanceof ObserverInfo ? "Observer " : "System ") + member.host() + "#" + member.method()
                        + " uses component " + component + ", which has no descriptor: compile it with ecs-processor");
    }

    private void match(Table table) {
        for (var i = 0; i < systems.length; i++) {
            var mask = masks[i];
            if (mask != null && mask.matches(table)) {
                systems[i].addTable(table);
                var node = nodes[i];
                if (node != null) {
                    node.tablesChanged();
                }
            }
        }
    }

    // Buffers are keyed by host and declaration index, which identify a member whichever MemberInfo instance names it.
    private record MemberKey(String host, int declarationIndex, boolean observer) {}

    private static final class Context implements EngineContext {
        private final WorldImpl world;
        private final Values values;
        private final Composition composition;
        private final Map<MemberKey, CommandBuffer> buffers = new HashMap<>();
        // The components the filtered Query parameters track once every system is created.
        private final List<Integer> tracked = new ArrayList<>();
        // The Query parameters handed to each member, for the engine to end a @Parallel system's queries.
        private final Map<MemberKey, List<Query>> queries = new HashMap<>();
        private boolean built;

        Context(WorldImpl world, Values values, Composition composition) {
            this.world = world;
            this.values = values;
            this.composition = composition;
        }

        @Override
        public boolean builds(MemberInfo member) {
            checkState(!built, "Members are created only while the engine is built");
            return composition.builds(member);
        }

        @Override
        public int componentId(String binaryName) {
            return world.componentId(binaryName);
        }

        @Override
        public World world() {
            return world;
        }

        @Override
        public StoreSupport stores() {
            return world.support();
        }

        @Override
        public int storeComponentId(MemberInfo member, String binaryName) {
            requireNonNull(member, "member");
            var id = world.componentId(requireNonNull(binaryName, "binaryName"));
            if (id < 0) {
                throw noDescriptor(member, binaryName);
            }
            return id;
        }

        @Override
        public Query query(
                MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added) {
            requireNonNull(member, "member");
            checkState(!built, "Queries are created only while the engine is built");
            var name = member.host() + "#" + member.method();
            var masks = world.masks(name, List.of(all), List.of(none), List.of(any), true);
            var changedIds = ids(member, changed);
            var addedIds = ids(member, added);
            var state = QueryState.create(
                    world,
                    masks,
                    true,
                    world.cursorPoolDepth(),
                    changedIds.length == 0 ? new int[0][] : new int[][] {changedIds},
                    addedIds.length == 0 ? new int[0][] : new int[][] {addedIds});
            for (var id : changedIds) {
                tracked.add(id);
            }
            for (var id : addedIds) {
                tracked.add(id);
            }
            world.listen(state);
            return recorded(member, state.query());
        }

        @Override
        public Query query(MemberInfo member, String[] all, String[] none, String[] any) {
            requireNonNull(member, "member");
            checkState(!built, "Queries are created only while the engine is built");
            var masks =
                    world.masks(member.host() + "#" + member.method(), List.of(all), List.of(none), List.of(any), true);
            var state = QueryState.create(world, masks, true, world.cursorPoolDepth());
            world.listen(state);
            return recorded(member, state.query());
        }

        private Query recorded(MemberInfo member, Query query) {
            queries.computeIfAbsent(key(member), key -> new ArrayList<>()).add(query);
            return query;
        }

        /// Returns the `Query` parameters handed to a member, in creation order.
        Query[] queries(MemberInfo member) {
            return queries.getOrDefault(key(member), List.of()).toArray(Query[]::new);
        }

        private static MemberKey key(MemberInfo member) {
            return new MemberKey(member.host(), member.declarationIndex(), member instanceof ObserverInfo);
        }

        private int[] ids(MemberInfo member, String[] components) {
            var ids = new int[components.length];
            for (var i = 0; i < ids.length; i++) {
                ids[i] = world.componentId(requireNonNull(components[i], "components contains null"));
                if (ids[i] < 0) {
                    throw noDescriptor(member, components[i]);
                }
            }
            return ids;
        }

        @Override
        public Commands commands(MemberInfo member) {
            requireNonNull(member, "member");
            checkState(!built, "Buffers are created only while the engine is built");
            return buffers.computeIfAbsent(
                            new MemberKey(member.host(), member.declarationIndex(), member instanceof ObserverInfo),
                            key -> CommandBuffer.newBuffer(world))
                    .commands();
        }

        @Override
        public ValueDescriptor value(String binaryName) {
            requireNonNull(binaryName, "binaryName");
            checkState(!built, "Values are looked up only while the engine is built");
            var descriptor = values.descriptor(binaryName);
            if (descriptor == null) {
                throw new IllegalArgumentException("Value " + binaryName + " has no descriptor");
            }
            return descriptor;
        }

        void built() {
            built = true;
        }

        List<Integer> tracked() {
            return tracked;
        }

        @Nullable
        CommandBuffer buffer(MemberInfo member) {
            return buffers.get(new MemberKey(member.host(), member.declarationIndex(), member instanceof ObserverInfo));
        }
    }
}
