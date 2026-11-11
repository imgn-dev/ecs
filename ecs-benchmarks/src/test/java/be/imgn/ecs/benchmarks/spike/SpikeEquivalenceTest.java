package be.imgn.ecs.benchmarks.spike;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Function;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SpikeEquivalenceTest {

    private static final int ENTITIES = 1_000;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(Workload.class)
    void flyweightShapeMatchesIdiomaticLoopBitForBit(Workload workload) {
        assertSameTables(run(workload, SpikeWorld::flyweight), run(workload, SpikeWorld::idiomatic));
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void accessorShapeMatchesIdiomaticLoopBitForBit(Workload workload) {
        assertSameTables(run(workload, SpikeWorld::accessor), run(workload, SpikeWorld::idiomatic));
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void ticksChangeTheWrittenColumn(Workload workload) {
        var written = workload == Workload.W2 ? Layout.VALUE : Layout.X;
        var before = SpikeWorld.create(workload, ENTITIES).tables()[0].floats(written);
        var after = run(workload, SpikeWorld::idiomatic)[0].floats(written);

        assertThat(bits(after)).isNotEqualTo(bits(before));
    }

    @ParameterizedTest
    @EnumSource(Workload.class)
    void onlyTheTrackedTableOfW3IsStamped(Workload workload) {
        var tables = run(workload, SpikeWorld::idiomatic);

        if (workload == Workload.W3) {
            assertThat(tables).hasSize(2);
            assertThat(tables[0].latestStamp()).isZero();
            assertThat(tables[1].latestStamp()).isEqualTo(TICKS);
            assertThat(tables[1].changed()).contains(0, TICKS);
        } else {
            assertThat(tables)
                    .allSatisfy(table -> assertThat(table.latestStamp()).isZero());
        }
    }

    private static SpikeTable[] run(Workload workload, Function<SpikeWorld, SpikeSystem> shape) {
        Implementors.load();
        var world = SpikeWorld.create(workload, ENTITIES);
        var system = shape.apply(world);
        for (var tick = 0; tick < TICKS; tick++) {
            system.run(ComponentModelSpike.DELTA);
        }
        return world.tables();
    }

    private static void assertSameTables(SpikeTable[] actual, SpikeTable[] expected) {
        assertThat(actual).hasSameSizeAs(expected);
        for (var t = 0; t < expected.length; t++) {
            assertThat(actual[t].entities()).isEqualTo(expected[t].entities());
            assertThat(actual[t].columnCount()).isEqualTo(expected[t].columnCount());
            for (var column = 0; column < expected[t].columnCount(); column++) {
                assertThat(bits(actual[t].floats(column)))
                        .as("table %d, column %d", t, column)
                        .isEqualTo(bits(expected[t].floats(column)));
            }
            assertThat(actual[t].changed()).isEqualTo(expected[t].changed());
            assertThat(actual[t].latestStamp()).isEqualTo(expected[t].latestStamp());
        }
    }

    private static int[] bits(float[] values) {
        var bits = new int[values.length];
        for (var i = 0; i < values.length; i++) {
            bits[i] = Float.floatToRawIntBits(values[i]);
        }
        return bits;
    }
}
