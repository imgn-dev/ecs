package be.imgn.ecs.benchmarks.report;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.results.RunResult;

/// One parameter combination of a benchmark class, whose methods are measured over the same workload.
///
/// @param benchmark the benchmark class's name
/// @param workload the `workload` parameter, or empty when the class has none
/// @param entities the `entities` parameter, or 0 when the class has none
record Cell(String benchmark, String workload, int entities) {

    private static final Set<String> CELL_PARAMETERS = Set.of("workload", "entities");

    /// Groups results by cell, then by benchmark method. A parameter other than `workload` and `entities` (such as
    /// `EmptyCommandsBenchmark`'s `commands`) is part of the method's key, `accessor (with)`, so its values compare
    /// within one cell.
    static Map<Cell, Map<String, Measurement>> of(Collection<RunResult> results) {
        var cells = new HashMap<Cell, Map<String, Measurement>>();
        for (var result : results) {
            var params = result.getParams();
            var name = params.getBenchmark();
            var method = new StringBuilder(name.substring(name.lastIndexOf('.') + 1));
            for (var key : new TreeSet<>(params.getParamsKeys())) {
                if (!CELL_PARAMETERS.contains(key)) {
                    method.append(" (").append(params.getParam(key)).append(')');
                }
            }
            var entities = params.getParam("entities");
            var cell = new Cell(
                    name.substring(0, name.lastIndexOf('.')),
                    Objects.requireNonNullElse(params.getParam("workload"), ""),
                    parse(entities));
            cells.computeIfAbsent(cell, key -> new HashMap<>()).put(method.toString(), Measurement.of(result));
        }
        return cells;
    }

    private static int parse(@Nullable String entities) {
        return entities == null ? 0 : Integer.parseInt(entities);
    }

    /// The benchmark class's simple name.
    String title() {
        return benchmark.substring(benchmark.lastIndexOf('.') + 1);
    }
}
