package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Link0;
import be.imgn.ecs.benchmarks.components.Link1;
import be.imgn.ecs.benchmarks.components.Link2;
import be.imgn.ecs.benchmarks.components.Link3;
import be.imgn.ecs.benchmarks.components.Load0;
import be.imgn.ecs.benchmarks.components.Load1;
import be.imgn.ecs.benchmarks.components.Load10;
import be.imgn.ecs.benchmarks.components.Load11;
import be.imgn.ecs.benchmarks.components.Load12;
import be.imgn.ecs.benchmarks.components.Load13;
import be.imgn.ecs.benchmarks.components.Load14;
import be.imgn.ecs.benchmarks.components.Load15;
import be.imgn.ecs.benchmarks.components.Load2;
import be.imgn.ecs.benchmarks.components.Load3;
import be.imgn.ecs.benchmarks.components.Load4;
import be.imgn.ecs.benchmarks.components.Load5;
import be.imgn.ecs.benchmarks.components.Load6;
import be.imgn.ecs.benchmarks.components.Load7;
import be.imgn.ecs.benchmarks.components.Load8;
import be.imgn.ecs.benchmarks.components.Load9;
import be.imgn.ecs.benchmarks.components.LoadFields0;
import be.imgn.ecs.benchmarks.components.LoadFields1;
import be.imgn.ecs.benchmarks.components.LoadFields10;
import be.imgn.ecs.benchmarks.components.LoadFields11;
import be.imgn.ecs.benchmarks.components.LoadFields12;
import be.imgn.ecs.benchmarks.components.LoadFields13;
import be.imgn.ecs.benchmarks.components.LoadFields14;
import be.imgn.ecs.benchmarks.components.LoadFields15;
import be.imgn.ecs.benchmarks.components.LoadFields2;
import be.imgn.ecs.benchmarks.components.LoadFields3;
import be.imgn.ecs.benchmarks.components.LoadFields4;
import be.imgn.ecs.benchmarks.components.LoadFields5;
import be.imgn.ecs.benchmarks.components.LoadFields6;
import be.imgn.ecs.benchmarks.components.LoadFields7;
import be.imgn.ecs.benchmarks.components.LoadFields8;
import be.imgn.ecs.benchmarks.components.LoadFields9;
import java.util.List;

/// The entities of the workloads over `Load`, `LoadFields` and `Link` components: one table per set, every entity
/// spawned from one template of default values.
final class Loads {

    /// The sixteen accessor-shape `Load` components, by index.
    static final List<Class<?>> LOADS = List.of(
            Load0.class,
            Load1.class,
            Load2.class,
            Load3.class,
            Load4.class,
            Load5.class,
            Load6.class,
            Load7.class,
            Load8.class,
            Load9.class,
            Load10.class,
            Load11.class,
            Load12.class,
            Load13.class,
            Load14.class,
            Load15.class);

    /// The sixteen field-shape `LoadFields` components, by index.
    static final List<Class<?>> LOAD_FIELDS = List.of(
            LoadFields0.class,
            LoadFields1.class,
            LoadFields2.class,
            LoadFields3.class,
            LoadFields4.class,
            LoadFields5.class,
            LoadFields6.class,
            LoadFields7.class,
            LoadFields8.class,
            LoadFields9.class,
            LoadFields10.class,
            LoadFields11.class,
            LoadFields12.class,
            LoadFields13.class,
            LoadFields14.class,
            LoadFields15.class);

    /// The four `Link` components of `chains`, by chain.
    static final List<Class<?>> LINKS = List.of(Link0.class, Link1.class, Link2.class, Link3.class);

    private Loads() {}

    /// Spawns entities holding a set of components at their default values.
    ///
    /// @param world the world
    /// @param components the components of every entity
    /// @param entities how many
    static void spawn(World world, List<Class<?>> components, int entities) {
        var builder = world.template();
        for (var component : components) {
            builder.with(world.newValue(component));
        }
        var template = builder.build();
        for (var i = 0; i < entities; i++) {
            world.spawn(template);
        }
    }

    /// Creates the baselines' columns: `count` columns of `entities` zeros, the components' default values.
    ///
    /// @param count the columns
    /// @param entities the rows
    /// @return the columns
    static float[][] columns(int count, int entities) {
        return new float[count][entities];
    }
}
