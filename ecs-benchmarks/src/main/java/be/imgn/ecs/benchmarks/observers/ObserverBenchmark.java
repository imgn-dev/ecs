package be.imgn.ecs.benchmarks.observers;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.$Speck$$Component;
import be.imgn.ecs.benchmarks.components.$SpeckFields$$Component;
import be.imgn.ecs.benchmarks.components.$Vigor$$Component;
import be.imgn.ecs.benchmarks.components.$VigorFields$$Component;
import be.imgn.ecs.benchmarks.components.Life;
import be.imgn.ecs.benchmarks.components.LifeFields;
import be.imgn.ecs.benchmarks.components.Mote;
import be.imgn.ecs.benchmarks.components.MoteFields;
import be.imgn.ecs.benchmarks.components.Partner;
import be.imgn.ecs.benchmarks.components.PartnerFields;
import be.imgn.ecs.benchmarks.components.Speck;
import be.imgn.ecs.benchmarks.components.SpeckFields;
import be.imgn.ecs.benchmarks.components.Vigor;
import be.imgn.ecs.benchmarks.components.VigorFields;
import be.imgn.ecs.internal.EngineImpl;
import be.imgn.ecs.internal.WorldImpl;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Injector;
import java.util.Set;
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

/// Observers (milestone 8, `ObserverBenchmark`), one cell per [Case], each shape over its own entities. The
/// baselines apply the same operations by hand to the engine's own kind of tables, capture removed values into a side
/// table, and call the same user methods in batched loops ([Hand]). `CHURN_UNOBSERVED` compares the churn over
/// components no observer observes (`accessor`, `field`) with the same churn in an engine built from its host's
/// contribution alone, without observers (`accessorBaseline`, `fieldBaseline`). Gates: `accessor` /
/// `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.80, `CHURN_UNOBSERVED` ≥ 0.95.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class ObserverBenchmark {

    /// The entities of the churning cases.
    static final int ENTITIES = 100_000;

    /// The entities created and destroyed per iteration of `BETWEEN_TICKS`.
    static final int LOOP = 1_000;

    @Param({"CHURN_OBSERVED", "CHURN_UNOBSERVED", "BETWEEN_TICKS", "CASCADE"})
    private Case workload = Case.CHURN_OBSERVED;

    private @Nullable Injector injector;
    private @Nullable ObserverHost host;
    private @Nullable QuietHost quiet;
    private @Nullable QuietHost bare;
    private @Nullable World world;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private SystemGroup bareAccessor = Harness.NO_GROUP;
    private SystemGroup bareField = Harness.NO_GROUP;
    private @Nullable Hand accessorHand;
    private @Nullable Hand fieldHand;
    private @Nullable Hand idiomaticHand;
    private @Nullable Speck speck;
    private @Nullable SpeckFields speckFields;
    private final long[] loop = new long[LOOP];

    /// Creates the benchmark; called by JMH.
    public ObserverBenchmark() {}

    /// Builds the engine, the case's entities in it and in the baselines' storage.
    @Setup
    public void setUp() {
        setUp(workload, ENTITIES);
    }

    void setUp(Case workload, int entities) {
        this.workload = workload;
        var injector = Injector.create();
        this.injector = injector;
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        this.world = world;
        var host = injector.getInstance(ObserverHost.class);
        this.host = host;
        accessorHand = new AccessorHand(host, LOOP);
        fieldHand = new FieldHand(host, LOOP);
        idiomaticHand = new IdiomaticHand(host, LOOP);
        speck = world.newValue(Speck.class);
        speckFields = world.newValue(SpeckFields.class);
        switch (workload) {
            case CHURN_OBSERVED -> {
                populate(world, entities, false);
                accessor = engine.systems(Groups.ObservedAccessor.class);
                field = engine.systems(Groups.ObservedField.class);
                hand(accessorHand).populate(entities);
                hand(fieldHand).skip(entities);
                hand(fieldHand).populate(entities);
                hand(idiomaticHand).populate(entities);
            }
            case CASCADE -> {
                populate(world, entities, true);
                accessor = engine.systems(Groups.CascadeAccessor.class);
                field = engine.systems(Groups.CascadeField.class);
                hand(accessorHand).populateLinked(entities);
                hand(fieldHand).skip(2 * entities);
                hand(fieldHand).populateLinked(entities);
                hand(idiomaticHand).populateLinked(entities);
            }
            case CHURN_UNOBSERVED -> {
                quiet = injector.getInstance(QuietHost.class);
                accessor = engine.systems(Groups.QuietAccessor.class);
                field = engine.systems(Groups.QuietField.class);
                quiet(world, entities);
                bare(entities);
            }
            default -> {
                // BETWEEN_TICKS creates its entities in its loop.
            }
        }
    }

    // The entities in the engine, the accessor shape's first: each a position and a lifetime, and, linked, after a
    // companion with a position only.
    private static void populate(World world, int n, boolean linked) {
        var mote = world.newValue(Mote.class);
        var life = world.newValue(Life.class);
        var partner = world.newValue(Partner.class);
        for (var i = 0; i < n; i++) {
            mote.x(i);
            mote.y(-i);
            life.expires(i % ObserverHost.LIFETIME + 1);
            life.scale(1);
            if (linked) {
                var companion = world.create();
                world.add(companion, mote);
                partner.other(companion);
            }
            var entity = world.create();
            world.add(entity, mote);
            world.add(entity, life);
            if (linked) {
                world.add(entity, partner);
            }
        }
        var moteFields = new MoteFields();
        var lifeFields = new LifeFields();
        var partnerFields = new PartnerFields();
        for (var i = 0; i < n; i++) {
            moteFields.x = i;
            moteFields.y = -i;
            lifeFields.expires = i % ObserverHost.LIFETIME + 1;
            lifeFields.scale = 1;
            if (linked) {
                var companion = world.create();
                world.add(companion, moteFields);
                partnerFields.other = companion;
            }
            var entity = world.create();
            world.add(entity, moteFields);
            world.add(entity, lifeFields);
            if (linked) {
                world.add(entity, partnerFields);
            }
        }
    }

    // The churn's entities over components no observer observes, in a world.
    private static void quiet(World world, int n) {
        var speck = world.newValue(Speck.class);
        var vigor = world.newValue(Vigor.class);
        var speckFields = world.newValue(SpeckFields.class);
        var vigorFields = world.newValue(VigorFields.class);
        for (var i = 0; i < n; i++) {
            speck.x(i);
            speck.y(-i);
            vigor.expires(i % ObserverHost.LIFETIME + 1);
            vigor.scale(1);
            var entity = world.create();
            world.add(entity, speck);
            world.add(entity, vigor);
        }
        for (var i = 0; i < n; i++) {
            speckFields.x = i;
            speckFields.y = -i;
            vigorFields.expires = i % ObserverHost.LIFETIME + 1;
            vigorFields.scale = 1;
            var entity = world.create();
            world.add(entity, speckFields);
            world.add(entity, vigorFields);
        }
    }

    // The same churn in an engine built from QuietHost's contribution alone: no observer at all.
    private void bare(int n) {
        var config = EngineConfig.defaults();
        Set<ComponentDescriptor> components = Set.of(
                new $Speck$$Component(),
                new $Vigor$$Component(),
                new $SpeckFields$$Component(),
                new $VigorFields$$Component());
        var world = new WorldImpl(components, config);
        var bare = new QuietHost(world);
        this.bare = bare;
        Set<SystemContribution> contributions = Set.of(new $QuietHost$$Systems(() -> bare));
        var engine = new EngineImpl(world, contributions, Set.of(), Set.of(), config);
        quiet(world, n);
        bareAccessor = engine.systems(Groups.QuietAccessor.class);
        bareField = engine.systems(Groups.QuietField.class);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    private static <T> T state(@Nullable T state) {
        if (state == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return state;
    }

    private static Hand hand(@Nullable Hand hand) {
        return state(hand);
    }

    double sum() {
        return state(host).sum();
    }

    int born() {
        return state(host).bornCount();
    }

    /// One tick of the case's accessor-shape system, or one iteration of the loop between ticks.
    @Benchmark
    public void accessor() {
        switch (workload) {
            case BETWEEN_TICKS -> loop(state(speck));
            case CHURN_UNOBSERVED -> {
                state(quiet).advance();
                accessor.tick(DELTA);
            }
            default -> {
                state(host).advance();
                accessor.tick(DELTA);
            }
        }
    }

    /// The same by hand, or, for `CHURN_UNOBSERVED`, the same churn without observers.
    @Benchmark
    public void accessorBaseline() {
        baseline(accessorHand, bareAccessor);
    }

    /// One tick of the case's field-shape system, or one iteration of the loop between ticks.
    @Benchmark
    public void field() {
        switch (workload) {
            case BETWEEN_TICKS -> loopFields(state(speckFields));
            case CHURN_UNOBSERVED -> {
                state(quiet).advance();
                field.tick(DELTA);
            }
            default -> {
                state(host).advance();
                field.tick(DELTA);
            }
        }
    }

    /// The same by hand, or, for `CHURN_UNOBSERVED`, the same churn without observers.
    @Benchmark
    public void fieldBaseline() {
        baseline(fieldHand, bareField);
    }

    /// The same by hand over the accessor shape's layout, indexing the columns directly, or, for
    /// `CHURN_UNOBSERVED`, the accessor-shape churn without observers.
    @Benchmark
    public void idiomaticBaseline() {
        baseline(idiomaticHand, bareAccessor);
    }

    private void baseline(@Nullable Hand hand, SystemGroup bareGroup) {
        switch (workload) {
            case BETWEEN_TICKS -> hand(hand).betweenTicks();
            case CHURN_UNOBSERVED -> {
                state(bare).advance();
                bareGroup.tick(DELTA);
            }
            case CASCADE -> {
                state(host).advance();
                hand(hand).cascade();
            }
            default -> {
                state(host).advance();
                hand(hand).churn();
            }
        }
    }

    private void loop(Speck speck) {
        var world = state(this.world);
        var specks = world.store(Speck.class);
        for (var i = 0; i < LOOP; i++) {
            var entity = world.create();
            speck.x(i);
            speck.y(-i);
            specks.add(entity, speck);
            loop[i] = entity;
        }
        for (var entity : loop) {
            world.destroy(entity);
        }
    }

    private void loopFields(SpeckFields speck) {
        var world = state(this.world);
        var specks = world.store(SpeckFields.class);
        for (var i = 0; i < LOOP; i++) {
            var entity = world.create();
            speck.x = i;
            speck.y = -i;
            specks.add(entity, speck);
            loop[i] = entity;
        }
        for (var entity : loop) {
            world.destroy(entity);
        }
    }
}
