package be.imgn.ecs.benchmarks.snapshot;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.Movers;
import be.imgn.ecs.benchmarks.components.Caption;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.HealthPoints;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Resident;
import be.imgn.inject.Injector;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/// `SnapshotBenchmark` (milestone 12): one operation is one whole snapshot of `size` entities in two tables,
/// `Position` + `Velocity` and `Position` + `Velocity` + `Health` + `Enemy`, half each, in the accessor or the field
/// shape (`shape`), against [HandCodec], which writes the same bytes with the same calls and reads them into
/// preallocated arrays. Gates, in each shape: `write` ≥ 0.90 × `writeBaseline`; `readEmpty` ≥ 0.75 × `readBaseline`;
/// `readNonEmpty` ≥ 0.85 × `readEmpty`; `readEvolved` ≥ 0.70 × `readEmpty`. `writeStrings` and `readStrings`, over
/// entities holding a 16-character string, are reported. Per-invocation setup empties the worlds by destroying the
/// loaded entities, collected through a query built at trial setup into a preallocated array, and allocates nothing.
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(
        value = 3,
        jvmArgsAppend = {"-Xms4g", "-Xmx4g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
public class SnapshotBenchmark {

    private static final int BUFFER = 64 * 1024;
    private static final int RESIDENTS = 10_000;
    private static final int HIT_POINTS = 100;
    private static final String CAPTION = "sixteen chars ok";

    @Param({"accessor", "field"})
    private String shape = "accessor";

    @Param({"10000", "100000", "1000000"})
    private int size;

    private final List<Injector> injectors = new ArrayList<>();
    private World source = Worlds.NONE;
    private World strings = Worlds.NONE;
    private HandCodec codec = Worlds.NO_CODEC;
    private HandCodec stringCodec = Worlds.NO_CODEC;
    private DataOutputStream out = new DataOutputStream(OutputStream.nullOutputStream());
    private Input snapshot = Input.NONE;
    private Input evolved = Input.NONE;
    private Input stringSnapshot = Input.NONE;

    /// Creates the benchmark; called by JMH.
    public SnapshotBenchmark() {}

    /// Builds the source world, writes its snapshot, and takes the codecs' arrays from it.
    ///
    /// @throws IOException never: the streams are in memory
    @Setup
    public void setUp() throws IOException {
        setUp(shape, size);
    }

    void setUp(String shape, int size) throws IOException {
        this.shape = shape;
        this.size = size;
        var accessor = "accessor".equals(shape);
        source = newWorld();
        populate(source, accessor, size);
        var bytes = bytes(source);
        codec = HandCodec.of(bytes);
        snapshot = new Input(bytes);
        var evolvedCodec = HandCodec.of(bytes);
        evolvedCodec.rename((accessor ? HealthPoints.class : Health.class).getName(), "points", "armor");
        var evolvedBytes = new ByteArrayOutputStream();
        evolvedCodec.write(new DataOutputStream(evolvedBytes));
        evolved = new Input(evolvedBytes.toByteArray());
        strings = newWorld();
        var caption = strings.newValue(Caption.class);
        caption.text(CAPTION);
        var template = strings.template().with(caption).build();
        for (var i = 0; i < size; i++) {
            strings.spawn(template);
        }
        var stringBytes = bytes(strings);
        stringCodec = HandCodec.of(stringBytes);
        stringSnapshot = new Input(stringBytes);
        out = new DataOutputStream(new BufferedOutputStream(OutputStream.nullOutputStream(), BUFFER));
    }

    World newWorld() {
        var injector = Injector.create();
        injectors.add(injector);
        return injector.getInstance(Engine.class).world();
    }

    static void populate(World world, boolean accessor, int size) {
        var movers = new Movers(world);
        var health = world.newValue(HealthPoints.class);
        health.points(HIT_POINTS);
        var healthFields = world.newValue(Health.class);
        healthFields.points = HIT_POINTS;
        for (var i = 0; i < size; i++) {
            var entity = accessor ? movers.accessor(i) : movers.field(i);
            if (i % 2 == 1) {
                if (accessor) {
                    world.add(entity, health);
                } else {
                    world.add(entity, healthFields);
                }
                world.add(entity, Enemy.class);
            }
        }
    }

    static byte[] bytes(World world) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var data = new DataOutputStream(bytes);
        world.writeSnapshot(data);
        data.flush();
        return bytes.toByteArray();
    }

    /// Closes the engines.
    @TearDown
    public void tearDown() {
        injectors.forEach(Injector::close);
        injectors.clear();
    }

    /// Writes the source world's snapshot.
    ///
    /// @throws IOException never: the stream discards the bytes
    @Benchmark
    public void write() throws IOException {
        source.writeSnapshot(out);
        out.flush();
    }

    /// Writes the same bytes with the same calls from the codec's arrays.
    ///
    /// @throws IOException never: the stream discards the bytes
    @Benchmark
    public void writeBaseline() throws IOException {
        codec.write(out);
        out.flush();
    }

    /// Loads the snapshot into an emptied world.
    ///
    /// @param target the emptied world
    /// @throws IOException never: the stream is in memory
    @Benchmark
    public void readEmpty(Target target) throws IOException {
        target.world.readSnapshot(snapshot.rewound());
    }

    /// Reads the snapshot into the codec's arrays.
    ///
    /// @throws IOException never: the stream is in memory
    @Benchmark
    public void readBaseline() throws IOException {
        codec.read(snapshot.rewound());
    }

    /// Loads the snapshot into a world holding 10k resident entities.
    ///
    /// @param residents the world, reset to its residents
    /// @throws IOException never: the stream is in memory
    @Benchmark
    public void readNonEmpty(Residents residents) throws IOException {
        residents.world.readSnapshot(snapshot.rewound());
    }

    /// Loads a snapshot whose `Health` has one column the component no longer has and lacks the one it has.
    ///
    /// @param target the emptied world
    /// @throws IOException never: the stream is in memory
    @Benchmark
    public void readEvolved(Target target) throws IOException {
        target.world.readSnapshot(evolved.rewound());
    }

    /// Writes the snapshot of entities holding a 16-character string.
    ///
    /// @throws IOException never: the stream discards the bytes
    @Benchmark
    public void writeStrings() throws IOException {
        strings.writeSnapshot(out);
        out.flush();
    }

    /// Loads the snapshot of entities holding a 16-character string into an emptied world.
    ///
    /// @param target the emptied world
    /// @throws IOException never: the stream is in memory
    @Benchmark
    public void readStrings(StringTarget target) throws IOException {
        target.world.readSnapshot(stringSnapshot.rewound());
    }

    HandCodec codec() {
        return codec;
    }

    HandCodec stringCodec() {
        return stringCodec;
    }

    World source() {
        return source;
    }

    Input snapshot() {
        return snapshot;
    }

    Input evolved() {
        return evolved;
    }

    Input stringSnapshot() {
        return stringSnapshot;
    }

    boolean accessor() {
        return "accessor".equals(shape);
    }

    /// A snapshot in memory, read again from its start by each operation.
    static final class Input {
        static final Input NONE = new Input(new byte[0]);

        private final ByteArrayInputStream bytes;
        private final DataInputStream data;

        Input(byte[] bytes) {
            this.bytes = new ByteArrayInputStream(bytes);
            data = new DataInputStream(this.bytes);
        }

        DataInputStream rewound() {
            bytes.reset();
            return data;
        }
    }

    /// An emptied world, `readEmpty`'s and `readEvolved`'s target: its loaded entities destroyed before each call.
    @State(Scope.Benchmark)
    public static class Target {
        private World world = Worlds.NONE;
        private Emptier emptier = Emptier.NONE;

        /// Creates the state; called by JMH.
        public Target() {}

        /// Builds the world.
        ///
        /// @param benchmark the benchmark, which owns the engines
        @Setup
        public void setUp(SnapshotBenchmark benchmark) {
            world = benchmark.newWorld();
            emptier = new Emptier(world, Aspect.with(benchmark.accessor() ? Position.class : PositionFields.class));
        }

        /// Destroys the entities the previous call loaded.
        @Setup(Level.Invocation)
        public void empty() {
            emptier.empty();
        }

        World world() {
            return world;
        }
    }

    /// The world of `readNonEmpty`: 10k entities tagged `Resident`, and the loaded entities destroyed before each
    /// call.
    @State(Scope.Benchmark)
    public static class Residents {
        private World world = Worlds.NONE;
        private Emptier emptier = Emptier.NONE;

        /// Creates the state; called by JMH.
        public Residents() {}

        /// Builds the world and its residents.
        ///
        /// @param benchmark the benchmark, which owns the engines
        @Setup
        public void setUp(SnapshotBenchmark benchmark) {
            world = benchmark.newWorld();
            for (var i = 0; i < RESIDENTS; i++) {
                world.add(world.create(), Resident.class);
            }
            emptier = new Emptier(world, Aspect.with(benchmark.accessor() ? Position.class : PositionFields.class));
        }

        /// Destroys the entities the previous call loaded.
        @Setup(Level.Invocation)
        public void empty() {
            emptier.empty();
        }

        World world() {
            return world;
        }
    }

    /// The emptied world of `readStrings`.
    @State(Scope.Benchmark)
    public static class StringTarget {
        private World world = Worlds.NONE;
        private Emptier emptier = Emptier.NONE;

        /// Creates the state; called by JMH.
        public StringTarget() {}

        /// Builds the world.
        ///
        /// @param benchmark the benchmark, which owns the engines
        @Setup
        public void setUp(SnapshotBenchmark benchmark) {
            world = benchmark.newWorld();
            emptier = new Emptier(world, Aspect.with(Caption.class));
        }

        /// Destroys the entities the previous call loaded.
        @Setup(Level.Invocation)
        public void empty() {
            emptier.empty();
        }

        World world() {
            return world;
        }
    }

    /// Destroys the entities a query matches, collected first into a preallocated array.
    static final class Emptier {
        static final Emptier NONE = new Emptier();

        private final World world;
        private final Query query;
        private long[] entities = new long[0];

        private Emptier() {
            world = Worlds.NONE;
            query = Worlds.NO_QUERY;
        }

        Emptier(World world, Aspect aspect) {
            this.world = world;
            query = world.query(aspect);
        }

        void empty() {
            var count = query.count();
            if (count > entities.length) {
                entities = new long[count];
            }
            var n = 0;
            try (var cursor = query.cursor()) {
                while (cursor.next()) {
                    entities[n++] = cursor.entity();
                }
            }
            for (var i = 0; i < n; i++) {
                world.destroy(entities[i]);
            }
        }
    }

    // The placeholders before setup.
    static final class Worlds {
        static final World NONE;
        static final Query NO_QUERY;
        static final HandCodec NO_CODEC;

        static {
            var injector = Injector.create();
            NONE = injector.getInstance(Engine.class).world();
            NO_QUERY = NONE.query(Aspect.with(Resident.class));
            try {
                var bytes = new ByteArrayOutputStream();
                NONE.writeSnapshot(new DataOutputStream(bytes));
                NO_CODEC = HandCodec.of(bytes.toByteArray());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private Worlds() {}
    }
}
