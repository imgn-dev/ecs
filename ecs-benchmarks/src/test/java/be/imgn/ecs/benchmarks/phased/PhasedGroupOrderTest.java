package be.imgn.ecs.benchmarks.phased;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.spi.GeneratedSystem;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/// The group's defined order is the one the baselines run: per phase, the two shapes' systems alternate, as the
/// constraints interleave them, and the counters and the flush point sit where their keys and constraints put them.
class PhasedGroupOrderTest {

    @Test
    void theGroupRunsInTheBaselinesOrder() throws ReflectiveOperationException {
        var benchmark = new PhasedGroupBenchmark();
        benchmark.setUp(1);
        try {
            var group = benchmark.group();
            // The runner's flat array, read the way the engine's own tests do, through its package-private accessor.
            var accessor = group.getClass().getDeclaredMethod("systems");
            accessor.setAccessible(true);
            var names = new ArrayList<String>();
            for (var system : (GeneratedSystem[]) accessor.invoke(group)) {
                names.add(system.getClass().getSimpleName());
            }

            var expected = new ArrayList<String>();
            expected.addAll(phase("Pre"));
            expected.add("$Ticks$$countPre$$System");
            expected.add("$Ticks$$countUpdate$$System");
            expected.addAll(phase("Update"));
            expected.add("$Ticks$$flush$$System");
            expected.addAll(phase("Post"));
            expected.add("$Ticks$$countPost$$System");
            assertThat(names).containsExactlyElementsOf(expected);
        } finally {
            benchmark.tearDown();
        }
    }

    private static List<String> phase(String phase) {
        var names = new ArrayList<String>();
        for (var method : List.of("move", "weigh", "aim", "damp")) {
            names.add("$" + phase + "Accessor$$" + method + "$$System");
            names.add("$" + phase + "Field$$" + method + "$$System");
        }
        return names;
    }
}
