package be.imgn.ecs.internal;

import static be.imgn.gaia.core.base.Preconditions.checkState;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.Table;
import be.imgn.inject.ExposeAs;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/// The engine: creates the systems of every contribution, groups and orders them, and matches tables against them.
///
/// It depends on the world, so a component constructor that throws fails engine build before any system exists.
@Singleton
@ExposeAs(Engine.class)
public final class EngineImpl implements Engine {

    // Within a group, systems run by host binary name, then declaration index.
    private static final Comparator<GeneratedSystem> ORDER = Comparator.<GeneratedSystem, String>comparing(
                    system -> system.info().host())
            .thenComparingInt(system -> system.info().declarationIndex());

    private final WorldImpl world;
    private final GeneratedSystem[] systems;
    private final AspectMasks[] masks;
    private final Map<String, SystemGroupImpl> groups = new HashMap<>();
    private final Context context;

    /// Builds the engine.
    ///
    /// @param world the world
    /// @param contributions the systems of every host
    /// @param config the engine configuration
    /// @throws IllegalStateException if a system uses a component the world has no descriptor for
    @Inject
    public EngineImpl(WorldImpl world, Set<SystemContribution> contributions, EngineConfig config) {
        requireNonNull(config, "config");
        this.world = world;
        context = new Context(world);
        var created = new ArrayList<GeneratedSystem>();
        for (var contribution : contributions) {
            created.addAll(List.of(contribution.create(context)));
        }
        context.built();
        created.sort(ORDER);
        systems = created.toArray(GeneratedSystem[]::new);
        masks = new AspectMasks[systems.length];
        var byGroup = new LinkedHashMap<String, List<GeneratedSystem>>();
        for (var i = 0; i < systems.length; i++) {
            masks[i] = mask(systems[i]);
            byGroup.computeIfAbsent(systems[i].info().group(), group -> new ArrayList<>())
                    .add(systems[i]);
        }
        byGroup.forEach((group, members) -> groups.put(group, group(members)));
        world.listen(this::match);
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public SystemGroup systems(Class<? extends Annotation> group) {
        requireNonNull(group, "group");
        return groups.computeIfAbsent(group.getName(), name -> group(List.of()));
    }

    private SystemGroupImpl group(List<GeneratedSystem> members) {
        var systems = members.toArray(GeneratedSystem[]::new);
        @Nullable CommandBuffer[] buffers = new CommandBuffer[systems.length];
        var flush = new boolean[systems.length];
        for (var i = 0; i < systems.length; i++) {
            buffers[i] = context.buffer(systems[i].info());
            flush[i] = systems[i].info().flush();
        }
        return new SystemGroupImpl(world, systems, buffers, flush);
    }

    private AspectMasks mask(GeneratedSystem system) {
        var info = system.info();
        // A @Nullable component parameter is not in the aspect, but its generated loop needs the component's id.
        for (var component : info.components()) {
            if (world.componentId(component) < 0) {
                throw noDescriptor(info, component);
            }
        }
        return world.masks(info.host() + "#" + info.method(), info.all(), info.none(), info.any(), false);
    }

    private static IllegalStateException noDescriptor(MemberInfo member, String component) {
        return new IllegalStateException("System " + member.host() + "#" + member.method() + " uses component "
                + component + ", which has no descriptor: compile it with ecs-processor");
    }

    private void match(Table table) {
        for (var i = 0; i < systems.length; i++) {
            if (masks[i].matches(table)) {
                systems[i].addTable(table);
            }
        }
    }

    // Buffers are keyed by host and declaration index, which identify a member whichever MemberInfo instance names it.
    private record MemberKey(String host, int declarationIndex) {}

    private static final class Context implements EngineContext {
        private final WorldImpl world;
        private final Map<MemberKey, CommandBuffer> buffers = new HashMap<>();
        private boolean built;

        Context(WorldImpl world) {
            this.world = world;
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
        public Query query(MemberInfo member, String[] all, String[] none, String[] any) {
            requireNonNull(member, "member");
            checkState(!built, "Queries are created only while the engine is built");
            var masks =
                    world.masks(member.host() + "#" + member.method(), List.of(all), List.of(none), List.of(any), true);
            var state = new QueryState(world, masks, true, world.cursorPoolDepth());
            world.listen(state);
            return state.query();
        }

        @Override
        public Commands commands(MemberInfo member) {
            requireNonNull(member, "member");
            checkState(!built, "Buffers are created only while the engine is built");
            return buffers.computeIfAbsent(
                            new MemberKey(member.host(), member.declarationIndex()), key -> new CommandBuffer(world))
                    .commands();
        }

        void built() {
            built = true;
        }

        @Nullable
        CommandBuffer buffer(MemberInfo member) {
            return buffers.get(new MemberKey(member.host(), member.declarationIndex()));
        }
    }
}
