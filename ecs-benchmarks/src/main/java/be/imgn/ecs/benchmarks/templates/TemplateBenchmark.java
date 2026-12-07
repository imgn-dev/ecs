package be.imgn.ecs.benchmarks.templates;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.components.Place;
import be.imgn.ecs.benchmarks.components.PlaceFields;
import be.imgn.ecs.benchmarks.components.Stake;
import be.imgn.ecs.benchmarks.components.StakeFields;
import be.imgn.inject.Injector;
import java.util.List;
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

/// Templates (milestone 10, `TemplateBenchmark`), one cell per [Case], each shape over its own steady population of
/// 100k entities, the accessor shape's created first. The baselines ([Spawner]) insert the same rows by hand.
/// Gates: `accessor` / `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.80 for `SPAWN_COMMANDS`, `SPAWN_WORLD`
/// and `SPAWN_OBSERVED_TRACKED`; `SPAWN_COMMANDS` at least 2 times as fast as `SPAWN_VERSUS_ADDS` in each shape.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class TemplateBenchmark {

    /// The population of each shape.
    static final int ENTITIES = 100_000;

    @Param({"SPAWN_COMMANDS", "SPAWN_WORLD", "SPAWN_VERSUS_ADDS", "SPAWN_OBSERVED_TRACKED"})
    private Case workload = Case.SPAWN_COMMANDS;

    private @Nullable Injector injector;
    private @Nullable TemplateHost host;
    private @Nullable World world;
    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private @Nullable Spawner accessorSpawner;
    private @Nullable Spawner fieldSpawner;
    private @Nullable Spawner idiomaticSpawner;
    private long[] accessorRing = new long[0];
    private long[] fieldRing = new long[0];
    private long[] accessorHandRing = new long[0];
    private long[] fieldHandRing = new long[0];
    private long[] idiomaticHandRing = new long[0];
    private int next;
    private int handNext;
    private @Nullable Place place;
    private @Nullable PlaceFields placeFields;
    private @Nullable Store<Place> places;
    private @Nullable Store<PlaceFields> placeFieldsStore;

    /// Creates the benchmark; called by JMH.
    public TemplateBenchmark() {}

    /// Builds the engine, the population of both shapes in it and in the baselines' storage.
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
        var host = injector.getInstance(TemplateHost.class);
        this.host = host;
        var observed = workload == Case.SPAWN_OBSERVED_TRACKED;
        accessorRing = populate(world, host, entities, observed, false);
        fieldRing = populate(world, host, entities, observed, true);
        var accessorSpawner = new Spawners.Accessor(host, observed);
        var fieldSpawner = new Spawners.Field(host, observed);
        var idiomaticSpawner = new Spawners.Idiomatic(observed);
        accessorHandRing = accessorSpawner.populate(entities);
        accessorSpawner.skip(entities);
        fieldSpawner.skip(entities);
        fieldHandRing = fieldSpawner.populate(entities);
        idiomaticHandRing = idiomaticSpawner.populate(entities);
        idiomaticSpawner.skip(entities);
        this.accessorSpawner = accessorSpawner;
        this.fieldSpawner = fieldSpawner;
        this.idiomaticSpawner = idiomaticSpawner;
        place = world.newValue(Place.class);
        placeFields = new PlaceFields();
        places = world.store(Place.class);
        placeFieldsStore = world.store(PlaceFields.class);
        switch (workload) {
            case SPAWN_VERSUS_ADDS -> {
                accessor = engine.systems(Groups.AddsAccessor.class);
                field = engine.systems(Groups.AddsField.class);
            }
            case SPAWN_OBSERVED_TRACKED -> {
                accessor = engine.systems(Groups.ObservedAccessor.class);
                field = engine.systems(Groups.ObservedField.class);
            }
            default -> {
                accessor = engine.systems(Groups.SpawnAccessor.class);
                field = engine.systems(Groups.SpawnField.class);
            }
        }
    }

    // The population of one shape, spawned through the world: entity i born at tick i % 100 - 99.
    private static long[] populate(World world, TemplateHost host, int n, boolean observed, boolean fields) {
        var template = host.template(observed, fields);
        var entities = new long[n];
        for (var i = 0; i < n; i++) {
            entities[i] = world.spawn(template);
            write(world, entities[i], observed, fields, i, i % TemplateHost.LIFETIME - (TemplateHost.LIFETIME - 1));
        }
        return entities;
    }

    // Writes an entity's position through the world's store of its shape.
    private static void write(World world, long entity, boolean observed, boolean fields, float x, float y) {
        if (observed && fields) {
            var value = new StakeFields();
            value.x = x;
            value.y = y;
            world.store(StakeFields.class).write(entity, value);
        } else if (observed) {
            var value = world.newValue(Stake.class);
            value.x(x);
            value.y(y);
            world.store(Stake.class).write(entity, value);
        } else if (fields) {
            var value = new PlaceFields();
            value.x = x;
            value.y = y;
            world.store(PlaceFields.class).write(entity, value);
        } else {
            var value = world.newValue(Place.class);
            value.x(x);
            value.y(y);
            world.store(Place.class).write(entity, value);
        }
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

    World world() {
        return state(world);
    }

    /// A baseline's digest: 0 the accessor shape's, 1 the field shape's, 2 the idiomatic one's.
    List<String> handDigest(int baseline) {
        return state(baseline == 0 ? accessorSpawner : baseline == 1 ? fieldSpawner : idiomaticSpawner)
                .digest();
    }

    /// One tick of the case's accessor-shape systems, or, for `SPAWN_WORLD`, the same spawns between ticks.
    @Benchmark
    public void accessor() {
        library(accessor, accessorRing, false);
    }

    /// The same by hand.
    @Benchmark
    public void accessorBaseline() {
        baseline(state(accessorSpawner), accessorHandRing);
    }

    /// One tick of the case's field-shape systems, or, for `SPAWN_WORLD`, the same spawns between ticks.
    @Benchmark
    public void field() {
        library(field, fieldRing, true);
    }

    /// The same by hand.
    @Benchmark
    public void fieldBaseline() {
        baseline(state(fieldSpawner), fieldHandRing);
    }

    /// The same by hand over the accessor shape's layout, indexing the columns directly.
    @Benchmark
    public void idiomaticBaseline() {
        baseline(state(idiomaticSpawner), idiomaticHandRing);
    }

    private void library(SystemGroup group, long[] ring, boolean fields) {
        var host = state(this.host);
        host.advance();
        if (workload != Case.SPAWN_WORLD) {
            group.tick(DELTA);
            return;
        }
        var world = state(this.world);
        var template = host.template(false, fields);
        for (var k = 0; k < TemplateHost.SPAWNS; k++) {
            world.destroy(ring[next + k]);
        }
        for (var k = 0; k < TemplateHost.SPAWNS; k++) {
            var entity = world.spawn(template);
            ring[next + k] = entity;
            if (fields) {
                var value = state(placeFields);
                value.x = k;
                value.y = host.tick();
                state(placeFieldsStore).write(entity, value);
            } else {
                var value = state(place);
                value.x(k);
                value.y(host.tick());
                state(places).write(entity, value);
            }
        }
        next = (next + TemplateHost.SPAWNS) % ring.length;
    }

    private void baseline(Spawner spawner, long[] ring) {
        var host = state(this.host);
        host.advance();
        if (workload == Case.SPAWN_WORLD) {
            handNext = spawner.spawnWorld(host.tick(), ring, handNext);
        } else {
            spawner.spawnCommands(host.tick());
        }
    }
}
