package be.imgn.ecs.benchmarks.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.benchmarks.components.Resident;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The hand-written codec writes the bytes the engine writes and reads them as the engine loads them.
class SnapshotEquivalenceTest {

    private static final int SIZE = 2_000;

    @ParameterizedTest
    @ValueSource(strings = {"accessor", "field"})
    void theBaselinesWriteAndReadTheEnginesBytes(String shape) throws IOException {
        var benchmark = new SnapshotBenchmark();
        benchmark.setUp(shape, SIZE);
        try {
            var engine = SnapshotBenchmark.bytes(benchmark.source());
            assertThat(write(benchmark.codec())).isEqualTo(engine);
            var digest = benchmark.codec().digest();
            benchmark.readBaseline();
            assertThat(benchmark.codec().digest()).isEqualTo(digest);

            var target = new SnapshotBenchmark.Target();
            target.setUp(benchmark);
            target.empty();
            benchmark.readEmpty(target);
            assertThat(SnapshotBenchmark.bytes(target.world())).isEqualTo(engine);
            target.empty();
            benchmark.readEmpty(target);
            assertThat(SnapshotBenchmark.bytes(target.world())).isEqualTo(engine);

            var residents = new SnapshotBenchmark.Residents();
            residents.setUp(benchmark);
            benchmark.readNonEmpty(residents);
            residents.empty();
            benchmark.readNonEmpty(residents);
            assertThat(residents.world().query(Aspect.with(Resident.class)).count())
                    .isEqualTo(10_000);

            target.empty();
            benchmark.readEvolved(target);
            assertThat(SnapshotBenchmark.bytes(target.world())).isNotEqualTo(engine);

            var strings = new SnapshotBenchmark.StringTarget();
            strings.setUp(benchmark);
            strings.empty();
            benchmark.readStrings(strings);
            assertThat(write(benchmark.stringCodec())).isEqualTo(SnapshotBenchmark.bytes(strings.world()));
        } finally {
            benchmark.tearDown();
        }
    }

    private static byte[] write(HandCodec codec) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        codec.write(out);
        out.flush();
        return bytes.toByteArray();
    }
}
