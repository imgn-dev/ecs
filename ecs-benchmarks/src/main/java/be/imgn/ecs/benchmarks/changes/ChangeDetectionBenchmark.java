package be.imgn.ecs.benchmarks.changes;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Drift;
import be.imgn.ecs.benchmarks.components.DriftFields;
import be.imgn.ecs.benchmarks.components.Glide;
import be.imgn.ecs.benchmarks.components.GlideFields;
import be.imgn.ecs.benchmarks.components.Shade0;
import be.imgn.ecs.benchmarks.components.Shade1;
import be.imgn.ecs.benchmarks.components.Shade2;
import be.imgn.ecs.benchmarks.components.Shade3;
import be.imgn.ecs.benchmarks.components.Shade4;
import be.imgn.ecs.benchmarks.components.Shade5;
import be.imgn.ecs.benchmarks.components.Spot;
import be.imgn.ecs.benchmarks.components.SpotFields;
import be.imgn.ecs.benchmarks.components.Vitality;
import be.imgn.ecs.benchmarks.components.VitalityFields;
import be.imgn.inject.Injector;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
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

/// Change detection (milestone 7, `ChangeDetectionBenchmark`), one cell per [Case], each shape over its own entities.
/// The writes and tag moves the reading cases need are made before each tick through the world's stores and calls,
/// the same in the library and baseline methods; the baselines hand-write the systems: the comparisons, stamps and
/// filters, over the generated component views of each shape or indexing the columns directly. `CHANGED_NONE`
/// compares the `@Changed` reader (`accessor`, `field`) with the unfiltered reader of the same entities
/// (`accessorBaseline`, `fieldBaseline`). Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.90,
/// `STORE_WRITE_TRACKED` ≥ 0.85, `CHANGED_NONE` ≥ 50; `WRITE_TRACKED` ≥ 0.80 of `WRITE_UNTRACKED` at each size.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms3g", "-Xmx3g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ChangeDetectionBenchmark {

    private static final int TABLES = 64;
    private static final int SPREAD = 100;
    private static final int CLUSTER_TABLES = 2;
    private static final long SEED = 20_261_207L;
    private static final float SLOW = 0.5f;

    @Param({
        "WRITE_TRACKED_100K",
        "WRITE_TRACKED_1M",
        "WRITE_UNTRACKED_100K",
        "WRITE_UNTRACKED_1M",
        "CHANGED_SPARSE",
        "ADDED_SPARSE",
        "CHANGED_CLUSTERED",
        "CHANGED_QUERY",
        "STORE_WRITE_TRACKED",
        "CHANGED_NONE"
    })
    private Case workload = Case.WRITE_TRACKED_100K;

    private @Nullable Injector injector;
    private @Nullable ChangeHost host;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private SystemGroup accessorBaseline = Harness.NO_GROUP;
    private SystemGroup fieldBaseline = Harness.NO_GROUP;
    private SystemGroup idiomaticBaseline = Harness.NO_GROUP;
    private Feed accessorFeed = Feed.NONE;
    private Feed fieldFeed = Feed.NONE;
    private int divisor = 1;

    /// Creates the benchmark; called by JMH.
    public ChangeDetectionBenchmark() {}

    /// Builds the engine, the case's entities of both shapes and the writes made before each tick.
    @Setup
    public void setUp() {
        setUp(workload, 1);
    }

    /// Sets up a case over its number of entities divided by `divisor`, which the tests use to stay small.
    void setUp(Case workload, int divisor) {
        this.workload = workload;
        this.divisor = divisor;
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var host = injector.getInstance(ChangeHost.class);
        this.host = host;
        host.values(
                world.newValue(Spot.class),
                world.newValue(SpotFields.class),
                world.newValue(Vitality.class),
                world.newValue(VitalityFields.class));
        assemble(engine, world, host);
    }

    // The case's entities, systems, baselines and writes.
    private void assemble(Engine engine, World world, ChangeHost host) {
        var n = workload.entities() / divisor;
        switch (workload) {
            case WRITE_TRACKED_100K, WRITE_TRACKED_1M -> {
                movers(world, n, Spot.class, SpotFields.class);
                groups(engine, Groups.WriteTrackedAccessor.class, Groups.WriteTrackedField.class);
                baselines(engine, "tracked");
            }
            case WRITE_UNTRACKED_100K, WRITE_UNTRACKED_1M -> {
                movers(world, n, Glide.class, GlideFields.class);
                groups(engine, Groups.WriteUntrackedAccessor.class, Groups.WriteUntrackedField.class);
                baselines(engine, "untracked");
            }
            case CHANGED_SPARSE, CHANGED_CLUSTERED -> {
                var spots = spots(world, n);
                groups(engine, Groups.ChangedAccessor.class, Groups.ChangedField.class);
                baselines(engine, "changed");
                feeds(world, spots, workload == Case.CHANGED_CLUSTERED);
            }
            case CHANGED_QUERY -> {
                var spots = spots(world, n);
                groups(engine, Groups.QueryAccessor.class, Groups.QueryField.class);
                baselines(engine, "changed");
                feeds(world, spots, false);
            }
            case ADDED_SPARSE -> {
                var spots = spots(world, n);
                groups(engine, Groups.AddedAccessor.class, Groups.AddedField.class);
                baselines(engine, "added");
                accessorFeed = new Feed.Tags(world, every(spots.get(0)));
                fieldFeed = new Feed.Tags(world, every(spots.get(1)));
            }
            case STORE_WRITE_TRACKED -> {
                host.writes(vitalities(world, n, false), vitalities(world, n, true));
                groups(engine, Groups.StoreWriteAccessor.class, Groups.StoreWriteField.class);
                accessorBaseline = engine.systems(BaselineGroups.StoreAccessor.class);
                fieldBaseline = engine.systems(BaselineGroups.StoreField.class);
            }
            default -> {
                spots(world, n);
                groups(engine, Groups.ChangedAccessor.class, Groups.ChangedField.class);
                accessorBaseline = engine.systems(Groups.UnfilteredAccessor.class);
                fieldBaseline = engine.systems(Groups.UnfilteredField.class);
                idiomaticBaseline = engine.systems(BaselineGroups.ChangedIdiomatic.class);
            }
        }
    }

    private void groups(Engine engine, Class<? extends Annotation> accessor, Class<? extends Annotation> field) {
        this.accessor = engine.systems(accessor);
        this.field = engine.systems(field);
    }

    // The groups of a kind of hand-written loops: each loop ticks in a group of its own.
    private void baselines(Engine engine, String kind) {
        var groups = switch (kind) {
            case "tracked" ->
                List.of(
                        BaselineGroups.TrackedAccessor.class,
                        BaselineGroups.TrackedField.class,
                        BaselineGroups.TrackedIdiomatic.class);
            case "untracked" ->
                List.of(
                        BaselineGroups.UntrackedAccessor.class,
                        BaselineGroups.UntrackedField.class,
                        BaselineGroups.UntrackedIdiomatic.class);
            case "changed" ->
                List.of(
                        BaselineGroups.ChangedAccessor.class,
                        BaselineGroups.ChangedField.class,
                        BaselineGroups.ChangedIdiomatic.class);
            default ->
                List.of(
                        BaselineGroups.AddedAccessor.class,
                        BaselineGroups.AddedField.class,
                        BaselineGroups.AddedIdiomatic.class);
        };
        accessorBaseline = engine.systems(groups.get(0));
        fieldBaseline = engine.systems(groups.get(1));
        idiomaticBaseline = engine.systems(groups.get(2));
    }

    // W1's movers with a position of the given type in each shape.
    private static void movers(World world, int n, Class<?> accessorPosition, Class<?> fieldPosition) {
        var position = world.newValue(accessorPosition);
        var positionFields = world.newValue(fieldPosition);
        var drift = world.newValue(Drift.class);
        var driftFields = world.newValue(DriftFields.class);
        drift.dx(1);
        drift.dy(SLOW);
        driftFields.dx = 1;
        driftFields.dy = SLOW;
        for (var i = 0; i < n; i++) {
            var entity = world.create();
            world.add(entity, position);
            world.add(entity, drift);
            var fields = world.create();
            world.add(fields, positionFields);
            world.add(fields, driftFields);
        }
    }

    // n entities with Spot in each shape, spread over 64 tables by six tags: the accessor shape's entities, then the
    // field shape's, in creation order.
    private static List<long[]> spots(World world, int n) {
        var tags = List.of(Shade0.class, Shade1.class, Shade2.class, Shade3.class, Shade4.class, Shade5.class);
        var spot = world.newValue(Spot.class);
        var spotFields = world.newValue(SpotFields.class);
        var accessors = new long[n];
        var fields = new long[n];
        for (var i = 0; i < n; i++) {
            spot.x(i);
            spotFields.x = i;
            accessors[i] = world.create();
            world.add(accessors[i], spot);
            fields[i] = world.create();
            world.add(fields[i], spotFields);
            for (var tag = 0; tag < tags.size(); tag++) {
                if ((i % TABLES >>> tag & 1) != 0) {
                    world.add(accessors[i], tags.get(tag));
                    world.add(fields[i], tags.get(tag));
                }
            }
        }
        return List.of(accessors, fields);
    }

    // The writes before each tick: 1 % of the entities, every hundredth or, clustered, the first ones of two tables.
    private void feeds(World world, List<long[]> spots, boolean clustered) {
        var accessorTargets = clustered ? clustered(spots.get(0)) : every(spots.get(0));
        var fieldTargets = clustered ? clustered(spots.get(1)) : every(spots.get(1));
        accessorFeed = new Feed.Writes(world.store(Spot.class), world.newValue(Spot.class), accessorTargets);
        fieldFeed = new Feed.FieldWrites(world.store(SpotFields.class), world.newValue(SpotFields.class), fieldTargets);
    }

    private static long[] every(long[] entities) {
        var targets = new long[entities.length / SPREAD];
        for (var i = 0; i < targets.length; i++) {
            targets[i] = entities[i * SPREAD];
        }
        return targets;
    }

    // The first 1 % of the entities in the tables of the first two tag combinations.
    private static long[] clustered(long[] entities) {
        var targets = new ArrayList<Long>();
        for (var i = 0; i < entities.length && targets.size() < entities.length / SPREAD; i++) {
            if (i % TABLES < CLUSTER_TABLES) {
                targets.add(entities[i]);
            }
        }
        return targets.stream().mapToLong(Long::longValue).toArray();
    }

    // n entities with Vitality in a shape, in the random order the store writers write them.
    private static long[] vitalities(World world, int n, boolean fields) {
        Object value = fields ? world.newValue(VitalityFields.class) : world.newValue(Vitality.class);
        var entities = new long[n];
        for (var i = 0; i < n; i++) {
            entities[i] = world.create();
            world.add(entities[i], value);
        }
        var random = new Random(SEED);
        for (var i = entities.length - 1; i > 0; i--) {
            var j = random.nextInt(i + 1);
            var swap = entities[i];
            entities[i] = entities[j];
            entities[j] = swap;
        }
        return entities;
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// The sum the readers keep, which the equivalence test compares.
    double sum() {
        if (host == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return host.sum();
    }

    /// The accessor shape's writes, then one tick of its system.
    @Benchmark
    public void accessor() {
        accessorFeed.feed();
        accessor.tick(DELTA);
    }

    /// The accessor shape's writes, then one run of its hand-written loop.
    @Benchmark
    public void accessorBaseline() {
        accessorFeed.feed();
        accessorBaseline.tick(DELTA);
    }

    /// The field shape's writes, then one tick of its system.
    @Benchmark
    public void field() {
        fieldFeed.feed();
        field.tick(DELTA);
    }

    /// The field shape's writes, then one run of its hand-written loop.
    @Benchmark
    public void fieldBaseline() {
        fieldFeed.feed();
        fieldBaseline.tick(DELTA);
    }

    /// The accessor shape's writes, then one run of the idiomatic loop over its columns.
    @Benchmark
    public void idiomaticBaseline() {
        accessorFeed.feed();
        idiomaticBaseline.tick(DELTA);
    }
}
