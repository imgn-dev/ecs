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
import be.imgn.inject.Singleton;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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

    /// Builds the engine.
    ///
    /// @param world the world
    /// @param contributions the systems of every host
    /// @param phases the descriptors of every phase
    /// @param values the descriptors of every provided value
    /// @param config the engine configuration
    /// @throws IllegalStateException if a check of the provided values fails (before any contribution creates its
    /// systems), if a system uses a component the world has no descriptor for, if an engine-build check of the
    /// systems' phases and ordering constraints fails, or if they form a cycle
    @Inject
    public EngineImpl(
            WorldImpl world,
            Set<SystemContribution> contributions,
            Set<PhaseDescriptor> phases,
            Set<ValueDescriptor> values,
            EngineConfig config) {
        requireNonNull(config, "config");
        this.world = world;
        var uses = new ArrayList<ValueUse>();
        for (var contribution : contributions) {
            uses.addAll(contribution.values());
        }
        var provided = new Values(values, uses);
        context = new Context(world, provided);
        var created = new ArrayList<GeneratedSystem>();
        var observed = new ArrayList<GeneratedObserver>();
        for (var contribution : contributions) {
            created.addAll(List.of(contribution.create(context)));
            observed.addAll(List.of(contribution.observers(context)));
        }
        context.built();
        systems = created.toArray(GeneratedSystem[]::new);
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
        schedule = new Schedule(infos, phases, provided.edges(infos, observerNames));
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
        world.listen(this::match);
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

    private static IllegalStateException noDescriptor(MemberInfo member, String component) {
        return new IllegalStateException(
                (member instanceof ObserverInfo ? "Observer " : "System ") + member.host() + "#" + member.method()
                        + " uses component " + component + ", which has no descriptor: compile it with ecs-processor");
    }

    private void match(Table table) {
        for (var i = 0; i < systems.length; i++) {
            var mask = masks[i];
            if (mask != null && mask.matches(table)) {
                systems[i].addTable(table);
            }
        }
    }

    // Buffers are keyed by host and declaration index, which identify a member whichever MemberInfo instance names it.
    private record MemberKey(String host, int declarationIndex, boolean observer) {}

    private static final class Context implements EngineContext {
        private final WorldImpl world;
        private final Values values;
        private final Map<MemberKey, CommandBuffer> buffers = new HashMap<>();
        // The components the filtered Query parameters track once every system is created.
        private final List<Integer> tracked = new ArrayList<>();
        private boolean built;

        Context(WorldImpl world, Values values) {
            this.world = world;
            this.values = values;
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
            var state = new QueryState(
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
            return state.query();
        }

        @Override
        public Query query(MemberInfo member, String[] all, String[] none, String[] any) {
            requireNonNull(member, "member");
            checkState(!built, "Queries are created only while the engine is built");
            var masks =
                    world.masks(member.host() + "#" + member.method(), List.of(all), List.of(none), List.of(any), true);
            var state = new QueryState(world, masks, true, world.cursorPoolDepth());
            world.listen(state);
            return state.query();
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
                            key -> new CommandBuffer(world))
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
