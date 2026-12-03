package be.imgn.ecs.benchmarks.report;

import be.imgn.ecs.benchmarks.build.EngineBuildBenchmark;
import be.imgn.ecs.benchmarks.churn.WorldChurnBenchmark;
import be.imgn.ecs.benchmarks.entityid.EntityIdBenchmark;
import be.imgn.ecs.benchmarks.fieldkinds.FieldKindsBenchmark;
import be.imgn.ecs.benchmarks.fragmentation.FragmentationBenchmark;
import be.imgn.ecs.benchmarks.groupoverhead.GroupOverheadBenchmark;
import be.imgn.ecs.benchmarks.iteration.IterationBenchmark;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/// The library benchmarks' report (milestone 1, *Library benchmarks*): every cell's gated ratios against their
/// thresholds with the rerun rule applied, the ratios reported without a gate, `WorldChurnBenchmark`'s throughput
/// and `EngineBuildBenchmark`'s times.
final class LibraryReport {

    /// The benchmarks of the report, in report order.
    static final List<Class<?>> BENCHMARKS = List.of(
            IterationBenchmark.class,
            FragmentationBenchmark.class,
            FieldKindsBenchmark.class,
            EntityIdBenchmark.class,
            GroupOverheadBenchmark.class,
            WorldChurnBenchmark.class,
            EngineBuildBenchmark.class);

    /// The gated ratios: each library method against the hand-written baseline of its shape.
    static final List<Pair> GATED =
            List.of(new Pair("accessor", "accessorBaseline"), new Pair("field", "fieldBaseline"));

    /// The ratios reported without a gate.
    static final List<Pair> REPORTED = List.of(
            new Pair("accessor", "idiomaticBaseline"),
            new Pair("field", "idiomaticBaseline"),
            new Pair("accessor", "field"));

    private static final double LOOSE = 0.90;
    private static final double TIGHT = 0.95;
    private static final int SMALL_ITERATION = 10_000;
    private static final String NONE = "–";

    private final Map<Cell, Map<String, Measurement>> first;
    private final Map<Cell, Map<String, Measurement>> reruns;
    private final Machine machine;

    private LibraryReport(
            Map<Cell, Map<String, Measurement>> first, Map<Cell, Map<String, Measurement>> reruns, Machine machine) {
        this.first = first;
        this.reruns = reruns;
        this.machine = machine;
    }

    /// Renders the report.
    ///
    /// @param first the cells of the first run
    /// @param reruns the cells rerun by the rule (see [#toRerun(Map)]), which decide their gates
    /// @param machine the machine measured
    static String render(
            Map<Cell, Map<String, Measurement>> first, Map<Cell, Map<String, Measurement>> reruns, Machine machine) {
        return new LibraryReport(first, reruns, machine).markdown();
    }

    /// The cells to rerun: those where a gated ratio misses its threshold by less than its error.
    static Set<Cell> toRerun(Map<Cell, Map<String, Measurement>> cells) {
        return cells.entrySet().stream()
                .filter(cell -> GATED.stream().anyMatch(pair -> {
                    var ratio = pair.ratio(cell.getValue());
                    return ratio != null && outcome(ratio, threshold(cell.getKey())) == Outcome.WITHIN_ERROR;
                }))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /// The threshold of a cell's gated ratios (milestone 1, *Library benchmarks*).
    static double threshold(Cell cell) {
        if (cell.benchmark().equals(IterationBenchmark.class.getName())) {
            return cell.entities() <= SMALL_ITERATION ? LOOSE : TIGHT;
        }
        if (cell.benchmark().equals(FragmentationBenchmark.class.getName())
                || cell.benchmark().equals(GroupOverheadBenchmark.class.getName())) {
            return LOOSE;
        }
        return TIGHT;
    }

    /// Where a ratio stands against its threshold.
    static Outcome outcome(Ratio ratio, double threshold) {
        if (ratio.value() >= threshold) {
            return Outcome.MET;
        }
        // A missing error (NaN) compares false: the miss is then final.
        return threshold - ratio.value() < ratio.value() * ratio.relativeError()
                ? Outcome.WITHIN_ERROR
                : Outcome.MISSED;
    }

    private String markdown() {
        var out = new StringBuilder();
        out.append("# Milestone 1: library benchmarks\n\n");
        out.append(machine.markdown());
        var rows = gatedRows();
        verdict(out, rows);
        gatedTable(out, rows);
        scoreTable(out);
        reportedTable(out);
        churn(out);
        build(out);
        method(out);
        return out.toString();
    }

    private List<GatedRow> gatedRows() {
        var rows = new ArrayList<GatedRow>();
        for (var entry : sorted(first)) {
            for (var pair : GATED) {
                var row = gatedRow(entry.getKey(), entry.getValue(), pair);
                if (row != null) {
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    private @Nullable GatedRow gatedRow(Cell cell, Map<String, Measurement> measured, Pair pair) {
        var ratio = pair.ratio(measured);
        if (ratio == null) {
            return null;
        }
        var threshold = threshold(cell);
        var outcome = outcome(ratio, threshold);
        var rerunCell = reruns.get(cell);
        var rerun = outcome == Outcome.WITHIN_ERROR && rerunCell != null ? pair.ratio(rerunCell) : null;
        return new GatedRow(cell, pair, threshold, ratio, outcome, rerun);
    }

    private void verdict(StringBuilder out, List<GatedRow> rows) {
        var met = rows.stream().filter(GatedRow::met).count();
        out.append("## Verdict on this machine\n\n")
                .append(String.format(Locale.ROOT, "- Gated ratios met: %d of %d.%n", met, rows.size()));
        rows.stream()
                .filter(row -> !row.met())
                .forEach(row -> out.append("- Not met: ")
                        .append(row.label())
                        .append(", ")
                        .append(row.pair())
                        .append(
                                row.rerun() == null && row.outcome() == Outcome.WITHIN_ERROR
                                        ? " (within its error, not rerun)"
                                        : "")
                        .append(".\n"));
        out.append(
                        machine.isAarch64()
                                ? "- An aarch64 machine: the thresholds gate on the aarch64 development machine.\n"
                                : "- Not an aarch64 machine: the ratios are reported without a gate.\n")
                .append(
                        machine.isX86WithAvx2()
                                ? "- The x86-64 case (AVX2 or wider); the aarch64 case is reported separately.\n"
                                : "- The x86-64 case (AVX2 or wider) is unmeasured by this report.\n")
                .append("- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) ")
                .append("count the benchmark thread's bytes exactly; this report does not run them.\n\n");
    }

    private static void gatedTable(StringBuilder out, List<GatedRow> rows) {
        out.append("## Gated ratios\n\n")
                .append("| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |\n")
                .append("|---|---|---:|---|---:|---:|---:|---|\n");
        for (var row : rows) {
            out.append(String.format(
                    Locale.ROOT,
                    "| %s | %s | %s | %s | %s | ≥ %.2f | %s | %s |%n",
                    row.cell().title(),
                    workload(row.cell()),
                    entities(row.cell()),
                    row.pair(),
                    ratioText(row.ratio()),
                    row.threshold(),
                    row.rerun() == null ? NONE : ratioText(row.rerun()),
                    row.result()));
        }
        out.append('\n');
    }

    private void scoreTable(StringBuilder out) {
        var methods = List.of("accessor", "accessorBaseline", "field", "fieldBaseline", "idiomaticBaseline");
        out.append("## Scores (ticks/s, ± JMH's 99.9 % error; first run)\n\n")
                .append("| Benchmark | Workload | Entities | ")
                .append(String.join(" | ", methods))
                .append(" |\n|---|---|---:|---:|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            var measured = entry.getValue();
            if (GATED.stream().noneMatch(pair -> pair.ratio(measured) != null)) {
                continue;
            }
            out.append(String.format(Locale.ROOT, "| %s | %s | %s |", cell.title(), workload(cell), entities(cell)));
            for (var method : methods) {
                out.append(' ').append(score(measured.get(method))).append(" |");
            }
            out.append('\n');
        }
        out.append('\n');
    }

    private void reportedTable(StringBuilder out) {
        out.append("## Reported ratios (first run)\n\n| Benchmark | Workload | Entities | ")
                .append(REPORTED.stream().map(Pair::toString).collect(Collectors.joining(" | ")))
                .append(" |\n|---|---|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            var measured = entry.getValue();
            if (REPORTED.stream().noneMatch(pair -> pair.ratio(measured) != null)) {
                continue;
            }
            out.append(String.format(Locale.ROOT, "| %s | %s | %s |", cell.title(), workload(cell), entities(cell)));
            for (var pair : REPORTED) {
                out.append(' ').append(ratioText(pair.ratio(measured))).append(" |");
            }
            out.append('\n');
        }
        out.append('\n');
    }

    private void churn(StringBuilder out) {
        if (!measured(WorldChurnBenchmark.class)) {
            return;
        }
        out.append("## WorldChurnBenchmark (operations/s; no ratio)\n\n")
                .append("One operation destroys an entity, creates one and adds two components.\n\n")
                .append("| Entities | generic |\n|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (cell.benchmark().equals(WorldChurnBenchmark.class.getName())) {
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %s |%n",
                        entities(cell),
                        score(entry.getValue().get("generic"))));
            }
        }
        out.append('\n');
    }

    private void build(StringBuilder out) {
        if (!measured(EngineBuildBenchmark.class)) {
            return;
        }
        out.append("## EngineBuildBenchmark (ms, one cold call per fork; no gate)\n\n")
                .append("| Method | Time |\n|---|---:|\n");
        for (var entry : sorted(first)) {
            if (entry.getKey().benchmark().equals(EngineBuildBenchmark.class.getName())) {
                entry.getValue().entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEach(method -> out.append(String.format(
                                Locale.ROOT,
                                "| %s | %,.3f ± %,.3f |%n",
                                method.getKey(),
                                method.getValue().score(),
                                method.getValue().error())));
            }
        }
        out.append('\n');
    }

    private boolean measured(Class<?> benchmark) {
        return first.keySet().stream().anyMatch(cell -> cell.benchmark().equals(benchmark.getName()));
    }

    private static void method(StringBuilder out) {
        out.append("## Method\n\n")
                .append("- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e ")
                .append("is JMH's error (the half-width of its 99.9 % confidence interval).\n")
                .append("- A ratio that misses its threshold by less than its error is rerun once (the cell's every ")
                .append("method, in a new session), and the rerun decides.\n")
                .append("- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` ")
                .append("compares the shapes.\n\n");
    }

    private static List<Map.Entry<Cell, Map<String, Measurement>>> sorted(Map<Cell, Map<String, Measurement>> cells) {
        return cells.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparingInt((Cell cell) -> order(cell.benchmark()))
                        .thenComparing(Cell::workload)
                        .thenComparingInt(Cell::entities)))
                .toList();
    }

    private static int order(String benchmark) {
        for (var i = 0; i < BENCHMARKS.size(); i++) {
            if (BENCHMARKS.get(i).getName().equals(benchmark)) {
                return i;
            }
        }
        return BENCHMARKS.size();
    }

    private static String workload(Cell cell) {
        return cell.workload().isEmpty() ? NONE : cell.workload();
    }

    private static String entities(Cell cell) {
        return cell.entities() == 0 ? NONE : String.format(Locale.ROOT, "%,d", cell.entities());
    }

    private static String score(@Nullable Measurement measurement) {
        return measurement == null
                ? NONE
                : String.format(Locale.ROOT, "%,.1f ± %,.1f", measurement.score(), measurement.error());
    }

    private static String ratioText(@Nullable Ratio ratio) {
        return ratio == null
                ? NONE
                : String.format(Locale.ROOT, "%.4f ± %.4f", ratio.value(), ratio.value() * ratio.relativeError());
    }

    /// Where a gated ratio stands against its threshold.
    enum Outcome {
        /// At or above the threshold.
        MET,
        /// Below the threshold by less than the ratio's error: the rule reruns the cell.
        WITHIN_ERROR,
        /// Below the threshold by its error or more.
        MISSED
    }

    /// A ratio of two benchmark methods of the same cell.
    ///
    /// @param numerator the method whose score is divided
    /// @param denominator the method whose score divides
    record Pair(String numerator, String denominator) {

        /// The ratio in a cell, or `null` when the cell lacks either method.
        @Nullable
        Ratio ratio(Map<String, Measurement> cell) {
            var n = cell.get(numerator);
            var d = cell.get(denominator);
            return n == null || d == null ? null : Ratio.of(n, d);
        }

        @Override
        public String toString() {
            return numerator + " / " + denominator;
        }
    }

    /// One gated ratio of a cell, with its rerun if the rule ran one.
    private record GatedRow(
            Cell cell,
            Pair pair,
            double threshold,
            Ratio ratio,
            Outcome outcome,
            @Nullable Ratio rerun) {

        boolean met() {
            return outcome == Outcome.MET || (rerun != null && rerun.value() >= threshold);
        }

        String label() {
            return cell.title()
                    + (cell.workload().isEmpty() ? "" : " " + cell.workload())
                    + (cell.entities() == 0 ? "" : String.format(Locale.ROOT, " at %,d", cell.entities()));
        }

        String result() {
            return switch (outcome) {
                case MET -> "met";
                case MISSED -> "**missed**";
                case WITHIN_ERROR -> {
                    if (rerun == null) {
                        yield "**within error, not rerun**";
                    }
                    yield met() ? "met on rerun" : "**missed on rerun**";
                }
            };
        }
    }
}
