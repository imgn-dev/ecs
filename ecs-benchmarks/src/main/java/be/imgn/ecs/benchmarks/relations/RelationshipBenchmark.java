package be.imgn.ecs.benchmarks.relations;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Bound;
import be.imgn.ecs.benchmarks.components.Doom;
import be.imgn.ecs.benchmarks.components.DoomFields;
import be.imgn.ecs.benchmarks.components.Global;
import be.imgn.ecs.benchmarks.components.GlobalFields;
import be.imgn.ecs.benchmarks.components.Local;
import be.imgn.ecs.benchmarks.components.LocalFields;
import be.imgn.inject.Injector;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// Relationships (milestone 9, `RelationshipBenchmark`), one cell per [Case], each shape over its own entities: the
/// accessor shape's created first. The baselines ([Forest]) make the same operations by hand on the engine's own kind
/// of tables, with the reverse indices kept by hand. Gates: `accessor` / `accessorBaseline` and `field` /
/// `fieldBaseline` ≥ 0.90 for the walks and iterations, ≥ 0.80 for re-targeting and destruction; destruction between
/// ticks is reported.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class RelationshipBenchmark {

    /// The children of each node of the forests.
    static final int FAN_OUT = 8;

    @Param({
        "WALK_100K",
        "WALK_1M",
        "ITERATE_100K",
        "ITERATE_1M",
        "REPARENT",
        "DESTROY_AND_RESPAWN",
        "DESTROY_WITH_REMOVE",
        "DESTROY_BETWEEN_TICKS"
    })
    private Case workload = Case.WALK_100K;

    private @Nullable Injector injector;
    private @Nullable RelationHost host;
    private @Nullable World world;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private @Nullable Forest accessorForest;
    private @Nullable Forest fieldForest;
    private @Nullable Forest idiomaticForest;
    private long[] accessorStems = new long[0];
    private long[] fieldStems = new long[0];
    private long[] accessorHandStems = new long[0];
    private long[] fieldHandStems = new long[0];
    private int next;
    private @Nullable Values values;

    /// Creates the benchmark; called by JMH.
    public RelationshipBenchmark() {}

    /// Builds the engine, the case's entities in it and in the baselines' storage.
    @Setup
    public void setUp() {
        setUp(workload, 1);
    }

    /// Sets up a case over its number of entities divided by `divisor`, which the tests use to stay small.
    void setUp(Case workload, int divisor) {
        this.workload = workload;
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        this.world = world;
        var host = injector.getInstance(RelationHost.class);
        this.host = host;
        var accessorForest = new Forests.Accessor();
        var fieldForest = new Forests.Field();
        var idiomaticForest = new Forests.Idiomatic();
        this.accessorForest = accessorForest;
        this.fieldForest = fieldForest;
        this.idiomaticForest = idiomaticForest;
        var n = workload.entities() / divisor;
        var values = new Values(world);
        this.values = values;
        switch (workload) {
            case WALK_100K, WALK_1M, ITERATE_100K, ITERATE_1M, REPARENT -> {
                var roots = Math.max(1, workload.roots() / divisor);
                accessorStems = forest(values, world, n, roots, false);
                fieldStems = forest(values, world, n, roots, true);
                host.roots(accessorStems, fieldStems);
                hands(accessorForest, fieldForest, idiomaticForest, n, forest -> forest.populateForest(n, roots));
                var walking = workload == Case.WALK_100K || workload == Case.WALK_1M;
                var iterating = workload == Case.ITERATE_100K || workload == Case.ITERATE_1M;
                accessor = engine.systems(
                        walking
                                ? Groups.WalkAccessor.class
                                : iterating ? Groups.IterateAccessor.class : Groups.ReparentAccessor.class);
                field = engine.systems(
                        walking
                                ? Groups.WalkField.class
                                : iterating ? Groups.IterateField.class : Groups.ReparentField.class);
            }
            default -> {
                var removing = workload == Case.DESTROY_WITH_REMOVE;
                var doomed = workload != Case.DESTROY_BETWEEN_TICKS;
                var count = n / RelationHost.SUBTREE;
                accessorStems = subtrees(values, world, count, false, removing, doomed);
                fieldStems = subtrees(values, world, count, true, removing, doomed);
                hands(
                        accessorForest,
                        fieldForest,
                        idiomaticForest,
                        n,
                        forest -> forest.populateSubtrees(count, removing, doomed));
                accessor = engine.systems(removing ? Groups.RemoveAccessor.class : Groups.CycleAccessor.class);
                field = engine.systems(removing ? Groups.RemoveField.class : Groups.CycleField.class);
            }
        }
    }

    // The baselines' entities: each storage issues the other shape's indices too, the accessor shape's first, so it
    // creates the engine's handles.
    private void hands(Forest accessor, Forest field, Forest idiomatic, int n, Function<Forest, long[]> populate) {
        accessorHandStems = populate.apply(accessor);
        accessor.skip(n);
        field.skip(n);
        fieldHandStems = populate.apply(field);
        var _ = populate.apply(idiomatic);
        idiomatic.skip(n);
    }

    // A forest in the engine, in one shape: `roots` roots, then each node in creation order given 8 children.
    private static long[] forest(Values values, World world, int n, int roots, boolean fields) {
        var nodes = new long[n];
        var childOf = new ChildOf();
        for (var i = 0; i < n; i++) {
            var entity = world.create();
            values.node(world, entity, i, fields, -1);
            if (i >= roots) {
                childOf.parent = nodes[(i - roots) / FAN_OUT];
                world.add(entity, childOf);
            }
            nodes[i] = entity;
        }
        var stems = new long[roots];
        System.arraycopy(nodes, 0, stems, 0, roots);
        return stems;
    }

    // Subtrees in the engine, in one shape: each a root (expiring at its tick when doomed) and 99 children.
    private static long[] subtrees(
            Values values, World world, int count, boolean fields, boolean removing, boolean doomed) {
        var stems = new long[count];
        for (var k = 0; k < count; k++) {
            stems[k] = values.subtree(world, k, fields, removing, doomed ? k % RelationHost.LIFETIME + 1 : -1);
        }
        return stems;
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// A baseline's digest: 0 the accessor shape's, 1 the field shape's, 2 the idiomatic one's.
    List<String> handDigest(int baseline) {
        return state(baseline == 0 ? accessorForest : baseline == 1 ? fieldForest : idiomaticForest)
                .digest();
    }

    World world() {
        return state(world);
    }

    private static <T> T state(@Nullable T state) {
        if (state == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return state;
    }

    /// One tick of the case's accessor-shape system, or one destruction and respawn between ticks.
    @Benchmark
    public void accessor() {
        library(accessor, false);
    }

    /// The same by hand.
    @Benchmark
    public void accessorBaseline() {
        baseline(state(accessorForest), accessorHandStems);
    }

    /// One tick of the case's field-shape system, or one destruction and respawn between ticks.
    @Benchmark
    public void field() {
        library(field, true);
    }

    /// The same by hand.
    @Benchmark
    public void fieldBaseline() {
        baseline(state(fieldForest), fieldHandStems);
    }

    /// The same by hand over the accessor shape's layout, indexing the columns directly.
    @Benchmark
    public void idiomaticBaseline() {
        baseline(state(idiomaticForest), accessorHandStems);
    }

    private void library(SystemGroup group, boolean fields) {
        var host = state(this.host);
        switch (workload) {
            case WALK_100K, WALK_1M, ITERATE_100K, ITERATE_1M -> group.tick(DELTA);
            case DESTROY_BETWEEN_TICKS -> {
                host.advance();
                var ring = fields ? fieldStems : accessorStems;
                var world = state(this.world);
                world.destroy(ring[next]);
                ring[next] = state(values).subtree(world, host.tick(), fields, false, -1);
                next = (next + 1) % ring.length;
            }
            default -> {
                host.advance();
                group.tick(DELTA);
            }
        }
    }

    private void baseline(Forest forest, long[] ring) {
        var host = state(this.host);
        switch (workload) {
            case WALK_100K, WALK_1M -> forest.walk();
            case ITERATE_100K, ITERATE_1M -> forest.iterate(DELTA);
            case REPARENT -> {
                host.advance();
                forest.reparent(host.tick(), ring);
            }
            case DESTROY_AND_RESPAWN -> {
                host.advance();
                forest.cycle(host.tick());
            }
            case DESTROY_WITH_REMOVE -> {
                host.advance();
                forest.remove(host.tick());
            }
            default -> {
                host.advance();
                ring[next] = forest.destroyBetweenTicks(ring[next], host.tick());
                next = (next + 1) % ring.length;
            }
        }
    }

    // The values the population and the loop between ticks copy into the world, made once.
    private static final class Values {
        private final Local local;
        private final Global global;
        private final Doom doom;
        private final LocalFields localFields = new LocalFields();
        private final GlobalFields globalFields = new GlobalFields();
        private final DoomFields doomFields = new DoomFields();
        private final ChildOf childOf = new ChildOf();
        private final Bound bound = new Bound();

        Values(World world) {
            local = world.newValue(Local.class);
            global = world.newValue(Global.class);
            doom = world.newValue(Doom.class);
        }

        // A root and its 99 children, created through the world.
        long subtree(World world, int offset, boolean fields, boolean removing, int expires) {
            var root = world.create();
            node(world, root, offset, fields, expires);
            childOf.parent = root;
            bound.target = root;
            for (var i = 1; i < RelationHost.SUBTREE; i++) {
                var child = world.create();
                node(world, child, offset, fields, expires < 0 ? -1 : 0);
                if (removing) {
                    world.add(child, bound);
                } else {
                    world.add(child, childOf);
                }
            }
            return root;
        }

        // A node's local position, its global position at the origin and, unless `expires` is negative, its Doom.
        void node(World world, long entity, int i, boolean fields, int expires) {
            if (fields) {
                localFields.x = RelationHost.offsetX(i);
                localFields.y = RelationHost.offsetY(i);
                world.add(entity, localFields);
                world.add(entity, globalFields);
                if (expires >= 0) {
                    doomFields.expires = expires;
                    world.add(entity, doomFields);
                }
            } else {
                local.x(RelationHost.offsetX(i));
                local.y(RelationHost.offsetY(i));
                world.add(entity, local);
                world.add(entity, global);
                if (expires >= 0) {
                    doom.expires(expires);
                    world.add(entity, doom);
                }
            }
        }
    }
}
