package be.imgn.ecs.benchmarks.report;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.results.RunResult;

/**
 * The spike's report: every cell, r = accessor / flyweight with its interval, the weighted geometric mean G, the W1
 * check, the allocation rule and the ratios to the idiomatic loop, with the verdict of the decision rule for the
 * machine measured (milestone 1, *Decision rule*).
 */
final class SpikeReport {

    /** The allocation per operation at or above which a shape must be fixed or is disqualified. */
    static final double ALLOCATION_LIMIT = 0.01;

    private static final List<String> WORKLOADS = List.of("W1", "W2", "W3", "W4");
    /** The weight of W1, the common case; W2, W3 and W4 share the rest equally. */
    private static final double W1_WEIGHT = 0.4;

    private static final double OTHER_WEIGHT = 0.2;

    private static final String FLYWEIGHT = "flyweight";
    private static final String ACCESSOR = "accessor";
    private static final String IDIOMATIC = "idiomatic";
    private static final String X86_UNMEASURED = "(AVX2 or wider) is unmeasured by this report.\n\n";

    private final Map<String, Measurement> cells = new HashMap<>();
    private final TreeSet<Integer> sizes = new TreeSet<>();
    private final Machine machine;

    private SpikeReport(Collection<RunResult> results, Machine machine) {
        for (var result : results) {
            var params = result.getParams();
            var benchmark = params.getBenchmark();
            var method = benchmark.substring(benchmark.lastIndexOf('.') + 1);
            var size = Integer.parseInt(params.getParam("entities"));
            sizes.add(size);
            cells.put(key(params.getParam("workload"), size, method), Measurement.of(result));
        }
        this.machine = machine;
    }

    static String render(Collection<RunResult> results, Machine machine) {
        return new SpikeReport(results, machine).render();
    }

    private String render() {
        var ratios = new ArrayList<Ratio>();
        var weights = new ArrayList<Double>();
        var w1 = new ArrayList<Ratio>();
        for (var workload : WORKLOADS) {
            for (var size : sizes) {
                var ratio = ratio(workload, size, ACCESSOR, FLYWEIGHT);
                if (ratio != null) {
                    ratios.add(ratio);
                    weights.add((workload.equals("W1") ? W1_WEIGHT : OTHER_WEIGHT) / sizes.size());
                    if (workload.equals("W1")) {
                        w1.add(ratio);
                    }
                }
            }
        }
        var out = new StringBuilder();
        out.append("# Milestone 1: component-model spike\n\n");
        machine(out);
        verdict(out, ratios.isEmpty() ? null : Ratio.weightedGeometricMean(ratios, weights), w1);
        cellTable(out);
        idiomaticTable(out);
        method(out);
        return out.toString();
    }

    private void machine(StringBuilder out) {
        out.append("## Machine\n\n")
                .append("- JVM: ")
                .append(machine.jvm())
                .append('\n')
                .append("- CPU: ")
                .append(machine.cpu())
                .append(", SIMD: ")
                .append(machine.vectorWidth())
                .append('\n')
                .append("- Cores: ")
                .append(machine.cores())
                .append('\n')
                .append("- OS: ")
                .append(machine.os())
                .append('\n')
                .append("- Virtualization: ")
                .append(machine.virtualization())
                .append("\n\n");
    }

    private void verdict(StringBuilder out, @Nullable Ratio g, List<Ratio> w1) {
        out.append("## Verdict on this machine\n\n");
        if (g == null) {
            out.append("No complete cell: no verdict.\n\n");
            return;
        }
        out.append(String.format(
                Locale.ROOT,
                "- G = %.4f, interval [%.4f, %.4f] (relative error %.4f).%n",
                g.value(),
                g.low(),
                g.high(),
                g.relativeError()));
        var winner = winner(out, g, w1);
        out.append(String.format(
                        Locale.ROOT,
                        "- Allocation: `-prof gc` counts every thread, JMH's own included; the idiomatic loop, which "
                                + "allocates nothing, shows up to %,.0f B/s, so slow cells exceed %s B/op whatever "
                                + "the shape. The rule (fix or disqualify a shape at %s B/op or more) is applied by "
                                + "`SpikeAllocationTest`, which counts the benchmark thread alone, exactly.%n",
                        noiseFloor(),
                        ALLOCATION_LIMIT,
                        ALLOCATION_LIMIT))
                .append("- **Result for this machine: ")
                .append(winner)
                .append(".**\n- ")
                .append(machine.isX86WithAvx2() ? "This is the x86-64 case (AVX2 or wider)" : "The x86-64 case ")
                .append(machine.isX86WithAvx2() ? "; the aarch64 case is reported separately.\n\n" : X86_UNMEASURED);
    }

    /** Applies G's interval and the W1 check; returns the winner ("flyweights", "accessors") or "inconclusive". */
    private static String winner(StringBuilder out, Ratio g, List<Ratio> w1) {
        if (!g.above(1) && !g.below(1)) {
            out.append("- G alone: inconclusive (its interval contains 1).\n- W1 check: not applicable.\n");
            return "inconclusive";
        }
        var accessorsWin = g.above(1);
        var winner = accessorsWin ? ACCESSOR : FLYWEIGHT;
        var loser = accessorsWin ? FLYWEIGHT : ACCESSOR;
        var w1AgainstWinner = w1.stream().anyMatch(r -> accessorsWin ? r.below(1) : r.above(1));
        out.append("- G alone: ").append(winner).append("s win.\n- W1 check: ");
        if (w1AgainstWinner) {
            out.append("a W1 cell favours ").append(loser).append("s beyond its interval: inconclusive.\n");
            return "inconclusive";
        }
        out.append("no W1 cell favours ").append(loser).append("s beyond its interval.\n");
        return winner + "s";
    }

    private void cellTable(StringBuilder out) {
        out.append("## Cells (ticks/s, ± JMH's 99.9 % error; r = accessor / flyweight)\n\n")
                .append("| Workload | Entities | flyweight | accessor | idiomatic | r | r interval ")
                .append("| alloc F / A / I (B/op) |\n")
                .append("|---|---:|---:|---:|---:|---:|---|---|\n");
        for (var workload : WORKLOADS) {
            for (var size : sizes) {
                var f = cells.get(key(workload, size, FLYWEIGHT));
                var a = cells.get(key(workload, size, ACCESSOR));
                var i = cells.get(key(workload, size, IDIOMATIC));
                if (f == null && a == null && i == null) {
                    continue;
                }
                var r = ratio(workload, size, ACCESSOR, FLYWEIGHT);
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %,d | %s | %s | %s | %s | %s | %s / %s / %s |%n",
                        workload,
                        size,
                        score(f),
                        score(a),
                        score(i),
                        r == null ? "–" : String.format(Locale.ROOT, "%.4f", r.value()),
                        r == null ? "–" : String.format(Locale.ROOT, "[%.4f, %.4f]", r.low(), r.high()),
                        allocation(f),
                        allocation(a),
                        allocation(i)));
            }
        }
        out.append('\n');
    }

    private void idiomaticTable(StringBuilder out) {
        out.append("## Ratios to the idiomatic loop\n\n")
                .append("| Workload | Entities | flyweight / idiomatic | accessor / idiomatic |\n")
                .append("|---|---:|---:|---:|\n");
        for (var workload : WORKLOADS) {
            for (var size : sizes) {
                if (cells.get(key(workload, size, IDIOMATIC)) == null) {
                    continue;
                }
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %,d | %s | %s |%n",
                        workload,
                        size,
                        ratioText(ratio(workload, size, FLYWEIGHT, IDIOMATIC)),
                        ratioText(ratio(workload, size, ACCESSOR, IDIOMATIC))));
            }
        }
        out.append('\n');
    }

    private static void method(StringBuilder out) {
        out.append("## Method\n\n")
                .append("- r's relative error is √((e_a/s_a)² + (e_f/s_f)²); its interval is r·(1 ± error).\n")
                .append("- G is the geometric mean of the cells' r weighted W1 0.4, W2 0.2, W3 0.2, W4 0.2, the sizes ")
                .append("of a workload sharing its weight equally; its relative error is √(Σ (wᵢ·εᵢ)²).\n")
                .append("- Accessors win if G's interval lies above 1, flyweights if it lies below 1; otherwise, or ")
                .append("if any W1 cell's interval lies wholly on the side of the shape that loses G, the result is ")
                .append("inconclusive.\n\n");
    }

    /** The highest allocation rate, in bytes per second, of an idiomatic cell: what JMH itself allocates. */
    private double noiseFloor() {
        return cells.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith("/" + IDIOMATIC))
                .mapToDouble(entry ->
                        entry.getValue().allocation() * entry.getValue().score())
                .max()
                .orElse(Double.NaN);
    }

    private @Nullable Ratio ratio(String workload, int size, String numerator, String denominator) {
        var n = cells.get(key(workload, size, numerator));
        var d = cells.get(key(workload, size, denominator));
        return n == null || d == null ? null : Ratio.of(n, d);
    }

    private static String key(String workload, int size, String method) {
        return workload + "/" + size + "/" + method;
    }

    private static String score(@Nullable Measurement measurement) {
        return measurement == null
                ? "–"
                : String.format(Locale.ROOT, "%,.1f ± %,.1f", measurement.score(), measurement.error());
    }

    private static String allocation(@Nullable Measurement measurement) {
        return measurement == null ? "–" : String.format(Locale.ROOT, "%.4f", measurement.allocation());
    }

    private static String ratioText(@Nullable Ratio ratio) {
        return ratio == null
                ? "–"
                : String.format(Locale.ROOT, "%.4f ± %.4f", ratio.value(), ratio.value() * ratio.relativeError());
    }
}
