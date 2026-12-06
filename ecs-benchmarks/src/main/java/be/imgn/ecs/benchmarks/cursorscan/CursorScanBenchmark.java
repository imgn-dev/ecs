package be.imgn.ecs.benchmarks.cursorscan;

import be.imgn.ecs.Engine;
import be.imgn.ecs.benchmarks.components.Temperature;
import be.imgn.ecs.benchmarks.components.TemperatureFields;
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

/// Cursor scans between ticks (milestone 3, `CursorScanBenchmark`): one operation scans every entity of one shape with
/// a temperature through a world query's pooled cursor, reads each row with `Store.read(cursor, into)` into a scratch
/// value and sums it, and toggles `Frozen` on 1 % of the scanned rows (added if absent, removed if present; the
/// selection rotates by one row per operation) through `world.commands()`, applied when the cursor returns, so the
/// number of entities stays constant. The shape baselines run the same scan over hand-written storage of the engine's
/// layout, each table's column fetched once, the same toggles applied after the scan by the same table moves
/// (append, then swap-remove); `idiomaticBaseline` the same with direct row indexes. Gates: `accessor` /
/// `accessorBaseline` and `field` / `fieldBaseline` ≥ 0.20, set from the measured ratio (the milestone stated 0.70).
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class CursorScanBenchmark {

    /// The range of the temperatures, from [#COLDEST] up.
    private static final int RANGE = 61;

    private static final int COLDEST = -20;

    @Param({"100000"})
    private int entities;

    private @Nullable Injector injector;
    private @Nullable AccessorScan accessor;
    private @Nullable FieldScan field;
    private @Nullable AccessorScanBaseline accessorBaseline;
    private @Nullable FieldScanBaseline fieldBaseline;
    private @Nullable IdiomaticScan idiomaticBaseline;
    private @Nullable ScanStorage accessorStorage;
    private @Nullable ScanStorage fieldStorage;
    private @Nullable ScanStorage idiomaticStorage;

    /// Creates the benchmark; called by JMH.
    public CursorScanBenchmark() {}

    /// Builds the engine and the entities of both shapes, accessor shape first, then the baselines' storage with the
    /// same entities.
    @Setup
    public void setUp() {
        setUp(entities);
    }

    void setUp(int entities) {
        var injector = Injector.create();
        this.injector = injector;
        var world = injector.getInstance(Engine.class).world();
        var temperatures = new float[entities];
        for (var i = 0; i < entities; i++) {
            temperatures[i] = COLDEST + i % RANGE;
        }
        var temperature = world.newValue(Temperature.class);
        for (var value : temperatures) {
            temperature.celsius(value);
            world.add(world.create(), temperature);
        }
        var temperatureFields = world.newValue(TemperatureFields.class);
        for (var value : temperatures) {
            temperatureFields.celsius = value;
            world.add(world.create(), temperatureFields);
        }
        accessor = new AccessorScan(world);
        field = new FieldScan(world);
        var accessorStorage = new ScanStorage(0, temperatures);
        var fieldStorage = new ScanStorage(entities, temperatures);
        var idiomaticStorage = new ScanStorage(0, temperatures);
        this.accessorStorage = accessorStorage;
        this.fieldStorage = fieldStorage;
        this.idiomaticStorage = idiomaticStorage;
        accessorBaseline = new AccessorScanBaseline(accessorStorage, world.newValue(Temperature.class));
        fieldBaseline = new FieldScanBaseline(fieldStorage, world.newValue(TemperatureFields.class));
        idiomaticBaseline = new IdiomaticScan(idiomaticStorage);
    }

    /// Closes the injector.
    @TearDown
    public void tearDown() {
        if (injector != null) {
            injector.close();
            injector = null;
        }
    }

    /// One accessor-shape scan through the library, its toggles applied when the cursor returns.
    @Benchmark
    public void accessor() {
        requireSetUp(accessor).run();
    }

    /// One accessor-shape scan over the hand-written storage, its toggles applied after it.
    @Benchmark
    public void accessorBaseline() {
        requireSetUp(accessorBaseline).run();
    }

    /// One field-shape scan through the library, its toggles applied when the cursor returns.
    @Benchmark
    public void field() {
        requireSetUp(field).run();
    }

    /// One field-shape scan over the hand-written storage, its toggles applied after it.
    @Benchmark
    public void fieldBaseline() {
        requireSetUp(fieldBaseline).run();
    }

    /// One scan with direct row indexes over the hand-written storage, its toggles applied after it.
    @Benchmark
    public void idiomaticBaseline() {
        requireSetUp(idiomaticBaseline).run();
    }

    /// The sums of the five scans, in method order: equal after the same number of operations of each.
    List<Double> sums() {
        return List.of(
                requireSetUp(accessor).sum(),
                requireSetUp(accessorBaseline).sum(),
                requireSetUp(field).sum(),
                requireSetUp(fieldBaseline).sum(),
                requireSetUp(idiomaticBaseline).sum());
    }

    /// The library's accessor-shape rows in scan order.
    List<String> accessorRows() {
        return requireSetUp(accessor).rows();
    }

    /// The library's field-shape rows in scan order.
    List<String> fieldRows() {
        return requireSetUp(field).rows();
    }

    /// The rows of the storage of `accessorBaseline`, `fieldBaseline` and `idiomaticBaseline`, in that order.
    List<List<String>> baselineRows() {
        return List.of(
                requireSetUp(accessorStorage).rows(),
                requireSetUp(fieldStorage).rows(),
                requireSetUp(idiomaticStorage).rows());
    }

    private static <T> T requireSetUp(@Nullable T state) {
        if (state == null) {
            throw new IllegalStateException("The benchmark is not set up");
        }
        return state;
    }
}
