package be.imgn.ecs.benchmarks.templates;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Place;
import be.imgn.ecs.benchmarks.components.PlaceFields;
import be.imgn.ecs.benchmarks.components.Stake;
import be.imgn.ecs.benchmarks.components.StakeFields;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// The baselines make the same changes as the engine: after a few ticks, every live entity has the same handle and
/// position in the engine and in the baselines' storage.
class TemplateEquivalenceTest {

    private static final int ENTITIES = 10_000;
    private static final int TICKS = 3;

    @ParameterizedTest
    @EnumSource(value = Case.class, names = "SPAWN_VERSUS_ADDS", mode = EnumSource.Mode.EXCLUDE)
    void baselinesMakeTheSameChanges(Case workload) {
        var observed = workload == Case.SPAWN_OBSERVED_TRACKED;
        var accessor = after(workload, TemplateBenchmark::accessor, benchmark -> engine(benchmark, observed, false));
        var field = after(workload, TemplateBenchmark::field, benchmark -> engine(benchmark, observed, true));

        assertThat(accessor).hasSizeGreaterThanOrEqualTo(ENTITIES);
        assertThat(after(workload, TemplateBenchmark::accessorBaseline, benchmark -> benchmark.handDigest(0)))
                .containsExactlyElementsOf(accessor);
        assertThat(after(workload, TemplateBenchmark::idiomaticBaseline, benchmark -> benchmark.handDigest(2)))
                .containsExactlyElementsOf(accessor);
        assertThat(after(workload, TemplateBenchmark::fieldBaseline, benchmark -> benchmark.handDigest(1)))
                .containsExactlyElementsOf(field);
    }

    @ParameterizedTest
    @EnumSource(value = Case.class, names = "SPAWN_VERSUS_ADDS")
    void createAndAddsMakeTheSpawnedEntities(Case workload) {
        var adds = after(workload, TemplateBenchmark::accessor, benchmark -> engine(benchmark, false, false));

        assertThat(adds)
                .containsExactlyElementsOf(after(
                        Case.SPAWN_COMMANDS,
                        TemplateBenchmark::accessor,
                        benchmark -> engine(benchmark, false, false)));
    }

    private static List<String> after(
            Case workload, Consumer<TemplateBenchmark> method, Function<TemplateBenchmark, List<String>> digest) {
        var benchmark = new TemplateBenchmark();
        benchmark.setUp(workload, ENTITIES);
        try {
            for (var tick = 0; tick < TICKS; tick++) {
                method.accept(benchmark);
            }
            return digest.apply(benchmark);
        } finally {
            benchmark.tearDown();
        }
    }

    // The engine's digest in one shape, as Spawner.digest() makes it.
    private static List<String> engine(TemplateBenchmark benchmark, boolean observed, boolean fields) {
        var world = benchmark.world();
        var lines = new ArrayList<String>();
        Class<?> type = observed ? fields ? StakeFields.class : Stake.class : fields ? PlaceFields.class : Place.class;
        try (var cursor = world.query(Aspect.with(type)).cursor()) {
            while (cursor.next()) {
                lines.add(position(world, cursor.entity(), observed, fields));
            }
        }
        lines.sort(null);
        return lines;
    }

    private static String position(World world, long entity, boolean observed, boolean fields) {
        if (observed && fields) {
            var value = new StakeFields();
            world.store(StakeFields.class).read(entity, value);
            return Spawner.line(entity, value.x, value.y);
        } else if (observed) {
            var value = world.newValue(Stake.class);
            world.store(Stake.class).read(entity, value);
            return Spawner.line(entity, value.x(), value.y());
        } else if (fields) {
            var value = new PlaceFields();
            world.store(PlaceFields.class).read(entity, value);
            return Spawner.line(entity, value.x, value.y);
        }
        var value = world.newValue(Place.class);
        world.store(Place.class).read(entity, value);
        return Spawner.line(entity, value.x(), value.y());
    }
}
