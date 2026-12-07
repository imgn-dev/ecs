package be.imgn.ecs.benchmarks.engines;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.benchmarks.components.PositionBaseline;
import be.imgn.ecs.benchmarks.components.PositionFieldsBaseline;
import be.imgn.ecs.benchmarks.components.VelocityBaseline;
import be.imgn.ecs.benchmarks.components.VelocityFieldsBaseline;
import be.imgn.inject.Injector;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// `SeveralEnginesBenchmark` (milestone 13): each benchmark thread ticks an engine of its own (its own injector), 100k
/// entities in one table running milestone 1's `move`, against the same loops over arrays of its own; [OneThread]
/// runs one thread, [TwoThreads] two. A per-thread score is JMH's aggregate score divided by the thread count. Gates,
/// in each shape: (library per-thread 2T / library 1T) ≥ 0.95 × (baseline per-thread 2T / baseline 1T), which
/// isolates state the engines share from what the hardware shares; and library / baseline at two threads meets
/// `IterationBenchmark`'s 100k threshold.
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public abstract class SeveralEnginesBenchmark {

    /// The entities of each engine.
    static final int ENTITIES = 100_000;

    /// Creates the benchmark; called by JMH through a subclass.
    protected SeveralEnginesBenchmark() {}

    /// One tick of the thread's engine's accessor-shape system.
    ///
    /// @param engine the thread's engine
    @Benchmark
    public void accessor(Loop engine) {
        engine.accessor.tick(DELTA);
    }

    /// The hand-written accessor-shape loop over the thread's arrays.
    ///
    /// @param engine the thread's engine and arrays
    @Benchmark
    public void accessorBaseline(Loop engine) {
        engine.accessorBaseline();
    }

    /// One tick of the thread's engine's field-shape system.
    ///
    /// @param engine the thread's engine
    @Benchmark
    public void field(Loop engine) {
        engine.field.tick(DELTA);
    }

    /// The hand-written field-shape loop over the thread's arrays.
    ///
    /// @param engine the thread's engine and arrays
    @Benchmark
    public void fieldBaseline(Loop engine) {
        engine.fieldBaseline();
    }

    /// The idiomatic loop over the thread's accessor-shape arrays.
    ///
    /// @param engine the thread's engine and arrays
    @Benchmark
    public void idiomaticBaseline(Loop engine) {
        engine.idiomaticBaseline();
    }

    /// One benchmark thread's engine, entities and arrays.
    @State(Scope.Thread)
    public static class Loop {
        private static final int STILL_EVERY = 4;
        private static final float SLOW = 0.5f;

        private @Nullable Injector injector;
        private SystemGroup accessor = Harness.NO_GROUP;
        private SystemGroup field = Harness.NO_GROUP;
        private final PositionBaseline position = new PositionBaseline();
        private final VelocityBaseline velocity = new VelocityBaseline();
        private final PositionFieldsBaseline positionFields = new PositionFieldsBaseline();
        private final VelocityFieldsBaseline velocityFields = new VelocityFieldsBaseline();
        private float[] x = new float[0];
        private float[] y = new float[0];
        private float[] dx = new float[0];
        private float[] dy = new float[0];

        /// Creates the state; called by JMH.
        public Loop() {}

        /// Builds the thread's engine and entities, and its arrays, one thread after the other: the setup is not
        /// measured, and a test-only contribution on the smoke test's class path keeps state per build.
        @Setup
        public void setUp() {
            synchronized (Loop.class) {
                setUp(ENTITIES);
            }
        }

        void setUp(int entities) {
            var injector = Injector.create();
            this.injector = injector;
            var engine = injector.getInstance(Engine.class);
            var movers = new Movers(engine.world());
            x = new float[entities];
            y = new float[entities];
            dx = new float[entities];
            dy = new float[entities];
            for (var i = 0; i < entities; i++) {
                movers.accessor(i);
                movers.field(i);
                var moving = i % STILL_EVERY != 0;
                x[i] = i;
                y[i] = -i;
                dx[i] = moving ? 1 : 0;
                dy[i] = moving ? SLOW : 0;
            }
            accessor = engine.systems(SeveralAccessor.class);
            field = engine.systems(SeveralField.class);
            position.attach(x, y);
            velocity.attach(dx, dy);
            positionFields.attach(x.clone(), y.clone());
            velocityFields.attach(dx, dy);
        }

        /// Closes the engine.
        @TearDown
        public void tearDown() {
            if (injector != null) {
                injector.close();
                injector = null;
            }
        }

        void accessorBaseline() {
            for (int row = 0, n = x.length; row < n; row++) {
                position.row(row);
                velocity.row(row);
                position.x(position.x() + velocity.dx() * DELTA);
                position.y(position.y() + velocity.dy() * DELTA);
            }
        }

        void fieldBaseline() {
            for (int row = 0, n = x.length; row < n; row++) {
                positionFields.row(row);
                velocityFields.row(row);
                positionFields.load();
                velocityFields.load();
                positionFields.x += velocityFields.dx * DELTA;
                positionFields.y += velocityFields.dy * DELTA;
                positionFields.store();
            }
        }

        void idiomaticBaseline() {
            for (int row = 0, n = x.length; row < n; row++) {
                x[row] += dx[row] * DELTA;
                y[row] += dy[row] * DELTA;
            }
        }

        float[] y() {
            return y;
        }
    }
}
