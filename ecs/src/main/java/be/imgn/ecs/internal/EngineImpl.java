package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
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
    private final long[][] masks;
    private final Map<String, SystemGroupImpl> groups = new HashMap<>();
    private boolean ticking;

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
        var context = new Context(world);
        var created = new ArrayList<GeneratedSystem>();
        for (var contribution : contributions) {
            created.addAll(List.of(contribution.create(context)));
        }
        created.sort(ORDER);
        systems = created.toArray(GeneratedSystem[]::new);
        masks = new long[systems.length][];
        var byGroup = new LinkedHashMap<String, List<GeneratedSystem>>();
        for (var i = 0; i < systems.length; i++) {
            masks[i] = mask(systems[i]);
            byGroup.computeIfAbsent(systems[i].info().group(), group -> new ArrayList<>())
                    .add(systems[i]);
        }
        byGroup.forEach((group, members) ->
                groups.put(group, new SystemGroupImpl(this, members.toArray(GeneratedSystem[]::new))));
        world.tableListener(this::match);
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public SystemGroup systems(Class<? extends Annotation> group) {
        requireNonNull(group, "group");
        return groups.computeIfAbsent(group.getName(), name -> new SystemGroupImpl(this, new GeneratedSystem[0]));
    }

    boolean ticking() {
        return ticking;
    }

    void ticking(boolean ticking) {
        this.ticking = ticking;
    }

    private long[] mask(GeneratedSystem system) {
        var mask = new long[(world.componentCount() + Long.SIZE - 1) / Long.SIZE];
        for (var component : system.info().components()) {
            var id = world.componentId(component);
            if (id < 0) {
                throw new IllegalStateException(
                        "System " + system.info().host() + "#" + system.info().method()
                                + " uses component " + component
                                + ", which has no descriptor: compile it with ecs-processor");
            }
            mask[id / Long.SIZE] |= 1L << id;
        }
        return mask;
    }

    private void match(Table table) {
        for (var i = 0; i < systems.length; i++) {
            if (table.containsAll(masks[i])) {
                systems[i].addTable(table);
            }
        }
    }

    private record Context(WorldImpl world) implements EngineContext {
        @Override
        public int componentId(String binaryName) {
            return world.componentId(binaryName);
        }
    }
}
