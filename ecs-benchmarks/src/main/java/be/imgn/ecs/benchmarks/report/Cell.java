package be.imgn.ecs.benchmarks.report;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.results.RunResult;

/// One parameter combination of a benchmark class, whose methods are measured over the same workload.
///
/// @param benchmark the benchmark class's name
/// @param workload the values of the class's workload parameters ([#WORKLOAD_PARAMETERS]) it has, in that order,
/// joined by [#SEPARATOR]; empty when it has none
/// @param entities the `entities` parameter, or 0 when the class has none
record Cell(String benchmark, String workload, int entities) {

    /// The parameters that select a workload, in the order their values join into [#workload()]: `CommandsBenchmark`'s
    /// `workload`, `QueryBenchmark`'s `pattern`, `QueryLookupBenchmark`'s `operation` and `setting`,
    /// `IterationBenchmark`'s `phased`.
    static final List<String> WORKLOAD_PARAMETERS = List.of(
            "workload",
            "pattern",
            "operation",
            "setting",
            "phased",
            "inactive",
            "standalone",
            "nullable",
            "providerEdges");

    /// What joins the values of several workload parameters.
    static final String SEPARATOR = ", ";

    private static final String ENTITIES = "entities";

    /// Groups results by cell, then by benchmark method. A parameter that neither selects a workload nor is
    /// `entities` (such as `EmptyCommandsBenchmark`'s `commands`) is part of the method's key, `accessor (with)`,
    /// so its values compare within one cell.
    static Map<Cell, Map<String, Measurement>> of(Collection<RunResult> results) {
        var cells = new HashMap<Cell, Map<String, Measurement>>();
        for (var result : results) {
            var params = result.getParams();
            var name = params.getBenchmark();
            var method = new StringBuilder(name.substring(name.lastIndexOf('.') + 1));
            for (var key : new TreeSet<>(params.getParamsKeys())) {
                if (!WORKLOAD_PARAMETERS.contains(key) && !key.equals(ENTITIES)) {
                    method.append(" (").append(params.getParam(key)).append(')');
                }
            }
            var workload = new ArrayList<String>();
            for (var key : WORKLOAD_PARAMETERS) {
                var value = params.getParam(key);
                if (value != null) {
                    workload.add(value);
                }
            }
            var cell = new Cell(
                    name.substring(0, name.lastIndexOf('.')),
                    String.join(SEPARATOR, workload),
                    parse(params.getParam(ENTITIES)));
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

    /// The workload parameters of the cell, by name: each of [#WORKLOAD_PARAMETERS] its class declares, with its
    /// value in the cell, so a rerun selects the same workload.
    ///
    /// @param declared the parameters the benchmark class declares
    Map<String, String> workloadParameters(Collection<String> declared) {
        var values = workload.isEmpty() ? List.<String>of() : List.of(workload.split(SEPARATOR, -1));
        var parameters = new HashMap<String, String>();
        var next = 0;
        for (var key : WORKLOAD_PARAMETERS) {
            if (declared.contains(key) && next < values.size()) {
                parameters.put(key, values.get(next++));
            }
        }
        return parameters;
    }
}
