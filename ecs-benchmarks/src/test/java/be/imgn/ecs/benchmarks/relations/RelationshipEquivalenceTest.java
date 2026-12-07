package be.imgn.ecs.benchmarks.relations;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.benchmarks.components.Global;
import be.imgn.ecs.benchmarks.components.GlobalFields;
import be.imgn.ecs.benchmarks.components.Local;
import be.imgn.ecs.benchmarks.components.LocalFields;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines make the same changes as the engine: after a few ticks, every live entity has the same handle and
/// the same local and global positions in the engine and in the baselines' storage.
class RelationshipEquivalenceTest {

    private static final int DIVISOR = 100;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(Case.class)
    void baselinesMakeTheSameChanges(Case workload) {
        var accessor = after(workload, RelationshipBenchmark::accessor, benchmark -> engine(benchmark, false));
        var field = after(workload, RelationshipBenchmark::field, benchmark -> engine(benchmark, true));

        assertThat(accessor).isNotEmpty();
        assertThat(after(workload, RelationshipBenchmark::accessorBaseline, benchmark -> benchmark.handDigest(0)))
                .containsExactlyElementsOf(accessor);
        assertThat(after(workload, RelationshipBenchmark::idiomaticBaseline, benchmark -> benchmark.handDigest(2)))
                .containsExactlyElementsOf(accessor);
        assertThat(after(workload, RelationshipBenchmark::fieldBaseline, benchmark -> benchmark.handDigest(1)))
                .containsExactlyElementsOf(field);
    }

    private static List<String> after(
            Case workload,
            Consumer<RelationshipBenchmark> method,
            Function<RelationshipBenchmark, List<String>> digest) {
        var benchmark = new RelationshipBenchmark();
        benchmark.setUp(workload, workload.entities() >= 1_000_000 ? DIVISOR * 10 : DIVISOR);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return digest.apply(benchmark);
        } finally {
            benchmark.tearDown();
        }
    }

    // The engine's digest in one shape, as Forest.digest() makes it.
    private static List<String> engine(RelationshipBenchmark benchmark, boolean fields) {
        var world = benchmark.world();
        var lines = new ArrayList<String>();
        if (fields) {
            var locals = world.store(LocalFields.class);
            var globals = world.store(GlobalFields.class);
            var local = new LocalFields();
            var global = new GlobalFields();
            try (var cursor = world.query(Aspect.with(LocalFields.class)).cursor()) {
                while (cursor.next()) {
                    locals.read(cursor, local);
                    globals.read(cursor.entity(), global);
                    lines.add(Forest.line(cursor.entity(), local.x, local.y, global.x, global.y));
                }
            }
        } else {
            var locals = world.store(Local.class);
            var globals = world.store(Global.class);
            var local = world.newValue(Local.class);
            var global = world.newValue(Global.class);
            try (var cursor = world.query(Aspect.with(Local.class)).cursor()) {
                while (cursor.next()) {
                    locals.read(cursor, local);
                    globals.read(cursor.entity(), global);
                    lines.add(Forest.line(cursor.entity(), local.x(), local.y(), global.x(), global.y()));
                }
            }
        }
        lines.sort(null);
        return lines;
    }
}
