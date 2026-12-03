package be.imgn.ecs.benchmarks.report;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.openjdk.jmh.results.RunResult;

/// One parameter combination of a benchmark class, whose methods are measured over the same workload.
///
/// @param benchmark the benchmark class's name
/// @param workload the `workload` parameter, or empty when the class has none
/// @param entities the `entities` parameter, or 0 when the class has none
record Cell(String benchmark, String workload, int entities) {

    /// Groups results by cell, then by benchmark method.
    static Map<Cell, Map<String, Measurement>> of(Collection<RunResult> results) {
        var cells = new HashMap<Cell, Map<String, Measurement>>();
        for (var result : results) {
            var params = result.getParams();
            var name = params.getBenchmark();
            var method = name.substring(name.lastIndexOf('.') + 1);
            var entities = params.getParam("entities");
            var cell = new Cell(
                    name.substring(0, name.lastIndexOf('.')),
                    Objects.requireNonNullElse(params.getParam("workload"), ""),
                    entities == null ? 0 : Integer.parseInt(entities));
            cells.computeIfAbsent(cell, key -> new HashMap<>()).put(method, Measurement.of(result));
        }
        return cells;
    }

    /// The benchmark class's simple name.
    String title() {
        return benchmark.substring(benchmark.lastIndexOf('.') + 1);
    }
}
