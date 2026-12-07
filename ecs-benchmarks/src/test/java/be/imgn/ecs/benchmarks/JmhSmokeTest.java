package be.imgn.ecs.benchmarks;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.activation.ActivationBenchmark;
import be.imgn.ecs.benchmarks.activation.OwnTickBenchmark;
import be.imgn.ecs.benchmarks.activation.SystemTickBenchmark;
import be.imgn.ecs.benchmarks.activation.ToggleBenchmark;
import be.imgn.ecs.benchmarks.aspectfilter.AspectFilterBenchmark;
import be.imgn.ecs.benchmarks.build.EngineBuildBenchmark;
import be.imgn.ecs.benchmarks.changes.ChangeDetectionBenchmark;
import be.imgn.ecs.benchmarks.churn.WorldChurnBenchmark;
import be.imgn.ecs.benchmarks.commands.CommandsBenchmark;
import be.imgn.ecs.benchmarks.composition.CompositionBenchmark;
import be.imgn.ecs.benchmarks.cursorscan.CursorScanBenchmark;
import be.imgn.ecs.benchmarks.engines.OneThread;
import be.imgn.ecs.benchmarks.engines.TwoThreads;
import be.imgn.ecs.benchmarks.entityid.EntityIdBenchmark;
import be.imgn.ecs.benchmarks.fieldkinds.FieldKindsBenchmark;
import be.imgn.ecs.benchmarks.fragmentation.FragmentationBenchmark;
import be.imgn.ecs.benchmarks.groupoverhead.EmptyCommandsBenchmark;
import be.imgn.ecs.benchmarks.groupoverhead.GroupOverheadBenchmark;
import be.imgn.ecs.benchmarks.interval.IntervalSystemBenchmark;
import be.imgn.ecs.benchmarks.iteration.IterationBenchmark;
import be.imgn.ecs.benchmarks.noentity.NoEntitySystemBenchmark;
import be.imgn.ecs.benchmarks.observers.ObserverBenchmark;
import be.imgn.ecs.benchmarks.optional.OptionalComponentBenchmark;
import be.imgn.ecs.benchmarks.order.OrderBenchmark;
import be.imgn.ecs.benchmarks.parallel.ChainsBenchmark;
import be.imgn.ecs.benchmarks.parallel.CoordinationBenchmark;
import be.imgn.ecs.benchmarks.parallel.FalseSharingBenchmark;
import be.imgn.ecs.benchmarks.parallel.IndependentSystemsBenchmark;
import be.imgn.ecs.benchmarks.parallel.ParallelHeavyBenchmark;
import be.imgn.ecs.benchmarks.parallel.ParallelLightBenchmark;
import be.imgn.ecs.benchmarks.parallel.SmallGroupBenchmark;
import be.imgn.ecs.benchmarks.phased.PhasedGroupBenchmark;
import be.imgn.ecs.benchmarks.query.QueryBenchmark;
import be.imgn.ecs.benchmarks.querylookup.QueryLookupBenchmark;
import be.imgn.ecs.benchmarks.relations.RelationshipBenchmark;
import be.imgn.ecs.benchmarks.snapshot.SnapshotBenchmark;
import be.imgn.ecs.benchmarks.spike.ComponentModelSpike;
import be.imgn.ecs.benchmarks.storeaccess.StoreAccessBenchmark;
import be.imgn.ecs.benchmarks.templates.TemplateBenchmark;
import be.imgn.ecs.benchmarks.values.ObjectValueBenchmark;
import be.imgn.ecs.benchmarks.values.ProvidedValueBenchmark;
import be.imgn.ecs.benchmarks.values.ProviderDispatchBenchmark;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;
import org.openjdk.jmh.runner.options.VerboseMode;

/// Runs every benchmark of the module through JMH's `Runner`, in this JVM (no fork), one 100 ms iteration at its
/// smallest entity count, and fails on any benchmark error: the harness's smoke check, part of `./mvnw verify`.
class JmhSmokeTest {

    private static final String ENTITIES = "entities";

    // The one workload smoke-run of the benchmarks whose larger workloads would make the check slow.
    private static final Map<Class<?>, String> SMOKE_WORKLOADS = Map.of(
            ChangeDetectionBenchmark.class, "WRITE_TRACKED_100K",
            RelationshipBenchmark.class, "WALK_100K",
            ObserverBenchmark.class, "CHURN_OBSERVED",
            TemplateBenchmark.class, "SPAWN_COMMANDS");

    // Further parameters of the benchmarks whose full parameters would make the smoke run long.
    private static final Map<Class<?>, Map<String, String>> SMOKE_PARAMETERS = Map.of(
            ParallelHeavyBenchmark.class, Map.of("participants", "2"),
            ParallelLightBenchmark.class, Map.of("participants", "2", ENTITIES, "10000"),
            IndependentSystemsBenchmark.class, Map.of("participants", "2", ENTITIES, "10000"),
            ChainsBenchmark.class, Map.of("participants", "2", ENTITIES, "10000"),
            CoordinationBenchmark.class, Map.of("participants", "4"),
            SmallGroupBenchmark.class, Map.of("participants", "4"),
            FalseSharingBenchmark.class,
                    Map.of("participants", "4", "workload", "independent", "variant", "afterFullGc"),
            SnapshotBenchmark.class, Map.of("shape", "field", "size", "10000"));

    static Stream<Class<?>> benchmarks() {
        return Stream.of(
                IterationBenchmark.class,
                NoEntitySystemBenchmark.class,
                IntervalSystemBenchmark.class,
                PhasedGroupBenchmark.class,
                OrderBenchmark.class,
                FragmentationBenchmark.class,
                FieldKindsBenchmark.class,
                EntityIdBenchmark.class,
                GroupOverheadBenchmark.class,
                WorldChurnBenchmark.class,
                CommandsBenchmark.class,
                StoreAccessBenchmark.class,
                AspectFilterBenchmark.class,
                OptionalComponentBenchmark.class,
                QueryBenchmark.class,
                QueryLookupBenchmark.class,
                CursorScanBenchmark.class,
                EmptyCommandsBenchmark.class,
                EngineBuildBenchmark.class,
                ActivationBenchmark.class,
                SystemTickBenchmark.class,
                OwnTickBenchmark.class,
                ToggleBenchmark.class,
                ProvidedValueBenchmark.class,
                ObjectValueBenchmark.class,
                ProviderDispatchBenchmark.class,
                ChangeDetectionBenchmark.class,
                ObserverBenchmark.class,
                RelationshipBenchmark.class,
                TemplateBenchmark.class,
                ParallelHeavyBenchmark.class,
                ParallelLightBenchmark.class,
                IndependentSystemsBenchmark.class,
                ChainsBenchmark.class,
                CoordinationBenchmark.class,
                SmallGroupBenchmark.class,
                FalseSharingBenchmark.class,
                SnapshotBenchmark.class,
                OneThread.class,
                TwoThreads.class,
                CompositionBenchmark.class,
                ComponentModelSpike.class);
    }

    @ParameterizedTest
    @MethodSource("benchmarks")
    void runs(Class<?> benchmark) throws RunnerException, NoSuchFieldException {
        var options = new OptionsBuilder()
                .include("^" + Pattern.quote(benchmark.getName()) + "\\.")
                .forks(0)
                .warmupIterations(0)
                .measurementIterations(1)
                .measurementTime(TimeValue.milliseconds(100))
                .shouldFailOnError(true)
                .verbosity(VerboseMode.SILENT);
        if (Arrays.stream(benchmark.getDeclaredFields())
                .anyMatch(field -> field.getName().equals(ENTITIES))) {
            options.param(ENTITIES, smallest(benchmark));
        }

        var workload = SMOKE_WORKLOADS.get(benchmark);
        if (workload != null) {
            options.param("workload", workload);
        }
        SMOKE_PARAMETERS.getOrDefault(benchmark, Map.of()).forEach(options::param);

        var results = new Runner(options.build()).run();

        assertThat(results)
                .extracting(result -> result.getParams().getBenchmark())
                .map(name -> name.substring(name.lastIndexOf('.') + 1))
                .containsAll(Arrays.stream(benchmark.getMethods())
                        .filter(method -> method.isAnnotationPresent(Benchmark.class))
                        .map(Method::getName)
                        .toList());
        assertThat(results)
                .allSatisfy(result ->
                        assertThat(result.getPrimaryResult().getScore()).isPositive());
    }

    private static String smallest(Class<?> benchmark) throws NoSuchFieldException {
        return Arrays.stream(benchmark
                        .getDeclaredField(ENTITIES)
                        .getAnnotation(Param.class)
                        .value())
                .min((a, b) -> Integer.compare(Integer.parseInt(a), Integer.parseInt(b)))
                .orElseThrow();
    }
}
