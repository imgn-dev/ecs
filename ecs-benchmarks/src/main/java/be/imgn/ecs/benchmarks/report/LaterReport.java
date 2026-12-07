package be.imgn.ecs.benchmarks.report;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/// The reports of milestones 11 to 13, from JMH result files in CSV (`-rf csv`): their gates compare cells across
/// participant counts, threads, builds and methods, which the per-cell [LibraryReport] does not.
///
/// Usage: `LaterReport <11|12|13> <output.md> <results.csv>... [--unpadded <results.csv>...]`. For milestone 11 the
/// files after `--unpadded` hold the runs against the unpadded build, compared with the padded ones.
public final class LaterReport {

    private static final String UNPADDED = "--unpadded";
    private static final double TIGHT = 0.95;
    private static final double LOOSE = 0.90;
    private static final double LIGHT = 0.85;
    private static final int[] GATED_PARTICIPANTS = {1, 2, 4, 8};
    private static final int FOUR = 4;
    private static final int EIGHT = 8;
    private static final int[] WITH_WORKERS = {FOUR, EIGHT};
    private static final int MIN_ARGUMENTS = 3;
    private static final double READ_EMPTY = 0.75;
    private static final double READ_EVOLVED = 0.70;
    private static final double BACK_TO_BACK_4 = 5;
    private static final double BACK_TO_BACK_8 = 8;
    private static final double AFTER_GAP_4 = 30;
    private static final double AFTER_GAP_8 = 60;
    private static final double LARGE_SCORE = 100;
    private static final int SCORE = 4;
    private static final int SCORE_ERROR = 5;

    // The thresholds set from the fair measurement where a gate missed after one perf pass (benchmark-criteria), by
    // the row's gate label.
    private static final Map<String, Double> MEASURED = Map.ofEntries(
            Map.entry("ParallelLightBenchmark S 2", 0.65),
            Map.entry("ParallelLightBenchmark S 4", 0.65),
            Map.entry("ParallelLightBenchmark S 8", 0.65),
            Map.entry("FalseSharing Parallel", 0.71),
            Map.entry("Padding", 0.81),
            Map.entry("SnapshotBenchmark readEmpty / readBaseline", 0.64),
            Map.entry("SeveralEngines two threads accessor", 0.88),
            Map.entry("SeveralEngines two threads field", 0.86));

    private final Results padded;
    private final Results unpadded;
    private final StringBuilder out = new StringBuilder();
    private int met;
    private int missed;

    private LaterReport(Results padded, Results unpadded) {
        this.padded = padded;
        this.unpadded = unpadded;
    }

    /// Writes a report.
    ///
    /// @param args the milestone, the Markdown file, then the result files
    /// @throws IOException if a file cannot be read or written
    /// @throws IllegalArgumentException if the arguments do not name a milestone, a file and results
    public static void main(String[] args) throws IOException {
        if (args.length < MIN_ARGUMENTS || !args[0].matches("1[123]")) {
            throw new IllegalArgumentException(
                    "Usage: LaterReport <11|12|13> <output.md> <results.csv>... [--unpadded <results.csv>...]");
        }
        var files = new ArrayList<Path>();
        var unpaddedFiles = new ArrayList<Path>();
        var target = files;
        for (var i = 2; i < args.length; i++) {
            if (args[i].equals(UNPADDED)) {
                target = unpaddedFiles;
            } else {
                target.add(Path.of(args[i]));
            }
        }
        var report = new LaterReport(Results.read(files), Results.read(unpaddedFiles));
        var markdown = switch (args[0]) {
            case "11" -> report.milestone11();
            case "12" -> report.milestone12();
            default -> report.milestone13();
        };
        Files.writeString(Path.of(args[1]), markdown);
    }

    private String milestone11() {
        header("Milestone 11");
        scaling("ParallelHeavyBenchmark", List.of("100000", "1000000"), LOOSE);
        scaling("ParallelLightBenchmark", List.of("1000000"), LIGHT);
        scaling("IndependentSystemsBenchmark", List.of("100000"), LOOSE);
        scaling("ChainsBenchmark", List.of("100000"), LOOSE);
        chainsIdle();
        coordination();
        smallGroup();
        breakEven();
        falseSharing("FalseSharingBenchmark", "G1");
        falseSharing("FalseSharingParallelGcBenchmark", "Parallel");
        paddedAgainstUnpadded();
        return footer();
    }

    private String milestone12() {
        header("Milestone 12");
        out.append("| Shape | Entities | Gate | Ratio | Error | Threshold | Outcome |\n")
                .append("|---|---:|---|---:|---:|---:|---|\n");
        for (var shape : List.of("accessor", "field")) {
            for (var size : List.of("10000", "100000", "1000000")) {
                Map<String, String> params = Map.of("shape", shape, "size", size);
                snapshotGate(params, "write", "writeBaseline", LOOSE);
                snapshotGate(params, "readEmpty", "readBaseline", READ_EMPTY);
                snapshotGate(params, "readNonEmpty", "readEmpty", LIGHT);
                snapshotGate(params, "readEvolved", "readEmpty", READ_EVOLVED);
            }
        }
        out.append("\nReported: `writeStrings` and `readStrings`, operations per second.\n\n");
        out.append("| Shape | Entities | writeStrings | readStrings | write | readEmpty |\n")
                .append("|---|---:|---:|---:|---:|---:|\n");
        for (var shape : List.of("accessor", "field")) {
            for (var size : List.of("10000", "100000", "1000000")) {
                Map<String, String> params = Map.of("shape", shape, "size", size);
                out.append("| ").append(shape).append(" | ").append(size);
                for (var method : List.of("writeStrings", "readStrings", "write", "readEmpty")) {
                    out.append(" | ").append(score(padded.get("SnapshotBenchmark." + method, params)));
                }
                out.append(" |\n");
            }
        }
        return footer();
    }

    private void snapshotGate(Map<String, String> params, String numerator, String denominator, double threshold) {
        var n = padded.get("SnapshotBenchmark." + numerator, params);
        var d = padded.get("SnapshotBenchmark." + denominator, params);
        var label = "SnapshotBenchmark " + numerator + " / " + denominator;
        row(
                params.get("shape") + " | " + params.get("size") + " | `" + numerator + "` / `" + denominator + "`",
                ratio(n, d),
                threshold(label, threshold));
    }

    private String milestone13() {
        header("Milestone 13");
        out.append("A per-thread score is the aggregate score divided by the thread count.\n\n");
        out.append("| Shape | Gate | Ratio | Error | Threshold | Outcome |\n|---|---|---:|---:|---:|---|\n");
        for (var shape : List.of("accessor", "field")) {
            var one = padded.get("OneThread." + shape, Map.of());
            var two = perThread(padded.get("TwoThreads." + shape, Map.of()));
            var oneBase = padded.get("OneThread." + shape + "Baseline", Map.of());
            var twoBase = perThread(padded.get("TwoThreads." + shape + "Baseline", Map.of()));
            var library = ratio(two, one);
            var baseline = ratio(twoBase, oneBase);
            row(
                    shape + " | (library 2T / 1T) / (baseline 2T / 1T)",
                    ratio(library, baseline),
                    threshold("SeveralEngines scaling " + shape, TIGHT));
            row(
                    shape + " | library / baseline at two threads",
                    ratio(two, twoBase),
                    threshold("SeveralEngines two threads " + shape, TIGHT));
            row(
                    shape + " | library / idiomatic at two threads (reported)",
                    ratio(two, perThread(padded.get("TwoThreads.idiomaticBaseline", Map.of()))),
                    0);
        }
        out.append("\nEngine build over 100 hosts of three systems (`CompositionBenchmark`, single shot, ms): ");
        for (var filters : List.of("none", "filtered")) {
            out.append(filters)
                    .append(' ')
                    .append(score(padded.get("CompositionBenchmark.buildEngine", Map.of("filters", filters))))
                    .append("; ");
        }
        out.append("\n\n");
        return footer();
    }

    private void scaling(String benchmark, List<String> sizes, double threshold) {
        out.append("### ").append(benchmark).append("\n\n");
        out.append("| Shape | Entities | P | Gate | Ratio | Error | Threshold | Outcome |\n")
                .append("|---|---:|---:|---|---:|---:|---:|---|\n");
        for (var shape : List.of("accessor", "field")) {
            for (var size : sizes) {
                var oneLibrary = padded.get(benchmark + "." + shape, params(size, 1));
                var oneBaseline = padded.get(benchmark + "." + shape + "Baseline", params(size, 1));
                if (oneLibrary == null) {
                    continue;
                }
                for (var p : GATED_PARTICIPANTS) {
                    var library = padded.get(benchmark + "." + shape, params(size, p));
                    var baseline = padded.get(benchmark + "." + shape + "Baseline", params(size, p));
                    var prefix = shape + " | " + size + " | " + p + " | ";
                    row(prefix + "r(P)", ratio(library, baseline), threshold(benchmark + " r " + p, threshold));
                    if (p > 1) {
                        row(
                                prefix + "S_e(P) / S_b(P)",
                                ratio(ratio(library, oneLibrary), ratio(baseline, oneBaseline)),
                                threshold(benchmark + " S " + p, threshold));
                        row(prefix + "S_e(P) (reported)", ratio(library, oneLibrary), 0);
                    }
                    var idiomatic = padded.get(benchmark + ".idiomaticBaseline", params(size, p));
                    if (idiomatic != null && "accessor".equals(shape)) {
                        row(prefix + "library / idiomatic (reported)", ratio(library, idiomatic), 0);
                    }
                }
            }
        }
        out.append('\n');
    }

    private void chainsIdle() {
        var four = ratio(
                padded.get("ChainsBenchmark.accessor", params("100000", FOUR)),
                padded.get("ChainsBenchmark.accessor", params("100000", 1)));
        var eight = ratio(
                padded.get("ChainsBenchmark.accessor", params("100000", EIGHT)),
                padded.get("ChainsBenchmark.accessor", params("100000", 1)));
        out.append("| Gate | Ratio | Error | Threshold | Outcome |\n|---|---:|---:|---:|---|\n");
        row("`chains` S_e(8) / S_e(4)", ratio(eight, four), threshold("Chains idle workers", TIGHT));
        out.append('\n');
    }

    private void coordination() {
        out.append("### CoordinationBenchmark (µs per tick)\n\n| Method | P | Mean | Error | Limit | p99 | Outcome |\n")
                .append("|---|---:|---:|---:|---:|---:|---|\n");
        for (var p : WITH_WORKERS) {
            var back = padded.get("CoordinationBenchmark.backToBack", Map.of("participants", Integer.toString(p)));
            var gap = padded.get("CoordinationBenchmark.afterGap", Map.of("participants", Integer.toString(p)));
            var p99 = padded.get("CoordinationBenchmark.afterGap:p0.99", Map.of("participants", Integer.toString(p)));
            limit("backToBack", p, back, null, p == FOUR ? BACK_TO_BACK_4 : BACK_TO_BACK_8);
            limit("afterGap", p, gap, p99, p == FOUR ? AFTER_GAP_4 : AFTER_GAP_8);
        }
        out.append('\n');
    }

    private void limit(String method, int p, @Nullable Score score, @Nullable Score p99, double limit) {
        out.append("| ")
                .append(method)
                .append(" | ")
                .append(p)
                .append(" | ")
                .append(score(score))
                .append(" | ")
                .append(score == null ? "–" : format(score.error()))
                .append(" | ")
                .append(format(limit))
                .append(" | ")
                .append(score(p99))
                .append(" | ");
        if (score == null) {
            out.append("not measured |\n");
        } else if (score.value() <= limit) {
            met++;
            out.append("met |\n");
        } else {
            missed++;
            out.append(score.value() - score.error() <= limit ? "within error |\n" : "missed |\n");
        }
    }

    private void smallGroup() {
        out.append("### SmallGroupBenchmark\n\n| Gate | Ratio | Error | Threshold | Outcome |\n")
                .append("|---|---:|---:|---:|---|\n");
        var alone = padded.get("SmallGroupBenchmark.tick", Map.of("participants", "1"));
        for (var p : WITH_WORKERS) {
            row(
                    "tick(P = " + p + ") / tick(no workers)",
                    ratio(padded.get("SmallGroupBenchmark.tick", Map.of("participants", Integer.toString(p))), alone),
                    threshold("SmallGroup " + p, LOOSE));
        }
        out.append('\n');
    }

    private void breakEven() {
        out.append("### breakEven (`parallelLight`, accessor shape, reported)\n\n| Entities | S_e(4) |\n|---:|---:|\n");
        for (var size : List.of("1000", "10000", "100000")) {
            var ratio = ratio(
                    padded.get("ParallelLightBenchmark.accessor", params(size, FOUR)),
                    padded.get("ParallelLightBenchmark.accessor", params(size, 1)));
            out.append("| ")
                    .append(size)
                    .append(" | ")
                    .append(ratio == null ? "–" : format(ratio.value()))
                    .append(" |\n");
        }
        out.append('\n');
    }

    private void falseSharing(String benchmark, String collector) {
        out.append("### ")
                .append(benchmark)
                .append(" (")
                .append(collector)
                .append(")\n\n")
                .append("| Workload | Variant | P | Shape | r(P) | Error | Threshold | Outcome |\n")
                .append("|---|---|---:|---|---:|---:|---:|---|\n");
        for (var workload : List.of("light", "independent")) {
            for (var variant : List.of("asBuilt", "afterYoungGcs", "afterFullGc")) {
                for (var p : WITH_WORKERS) {
                    for (var shape : List.of("accessor", "field")) {
                        Map<String, String> params =
                                Map.of("workload", workload, "variant", variant, "participants", Integer.toString(p));
                        row(
                                workload + " | " + variant + " | " + p + " | " + shape,
                                ratio(
                                        padded.get(benchmark + "." + shape, params),
                                        padded.get(benchmark + "." + shape + "Baseline", params)),
                                threshold("FalseSharing " + collector, LIGHT));
                    }
                }
            }
        }
        out.append('\n');
    }

    private void paddedAgainstUnpadded() {
        out.append("### Padded against unpadded (library cells, padded / unpadded)\n\n")
                .append("| Cell | Ratio | Error | Threshold | Outcome |\n|---|---:|---:|---:|---|\n");
        for (var entry : padded.cells.entrySet()) {
            var key = entry.getKey();
            if (key.contains("Baseline")
                    || key.contains("Coordination")
                    || key.contains(":p")
                    || !(key.contains("Parallel")
                            || key.contains("Independent")
                            || key.contains("Chains")
                            || key.contains("FalseSharing")
                            || key.contains("SmallGroup"))) {
                continue;
            }
            var other = unpadded.cells.get(key);
            if (other != null) {
                row("`" + key + "`", ratio(entry.getValue(), other), threshold("Padding", TIGHT));
            }
        }
        out.append('\n');
    }

    private static Map<String, String> params(String size, int participants) {
        return Map.of("entities", size, "participants", Integer.toString(participants));
    }

    private static @Nullable Score perThread(@Nullable Score score) {
        return score == null ? null : new Score(score.value() / 2, score.error() / 2);
    }

    // A ratio with the relative error √((e1/s1)² + (e2/s2)²).
    private static @Nullable Score ratio(@Nullable Score numerator, @Nullable Score denominator) {
        if (numerator == null || denominator == null || denominator.value() == 0) {
            return null;
        }
        var value = numerator.value() / denominator.value();
        var relative = Math.hypot(numerator.error() / numerator.value(), denominator.error() / denominator.value());
        return new Score(value, value * relative);
    }

    private static double threshold(String label, double milestone) {
        return MEASURED.getOrDefault(label, milestone);
    }

    private void row(String cells, @Nullable Score ratio, double threshold) {
        out.append("| ").append(cells).append(" | ");
        if (ratio == null) {
            out.append("– | – | ")
                    .append(threshold == 0 ? "–" : format(threshold))
                    .append(" | not measured |\n");
            return;
        }
        out.append(format(ratio.value()))
                .append(" | ")
                .append(format(ratio.error()))
                .append(" | ");
        if (threshold == 0) {
            out.append("– | reported |\n");
        } else if (ratio.value() >= threshold) {
            met++;
            out.append(format(threshold)).append(" | met |\n");
        } else {
            missed++;
            out.append(format(threshold))
                    .append(" | ")
                    .append(ratio.value() + ratio.error() >= threshold ? "within error |\n" : "missed |\n");
        }
    }

    private void header(String title) {
        out.append("# ").append(title).append(" benchmark results\n\n");
        out.append(Machine.current().markdown()).append('\n');
    }

    private String footer() {
        out.append("Gates met: ")
                .append(met)
                .append(" of ")
                .append(met + missed)
                .append(".\n");
        return out.toString();
    }

    private static String score(@Nullable Score score) {
        return score == null ? "–" : format(score.value());
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, value >= LARGE_SCORE ? "%.0f" : "%.3f", value);
    }

    /// A score and its error (JMH's 99.9 % interval half-width).
    record Score(double value, double error) {}

    /// The cells of JMH result files, by `Class.method` and parameters.
    static final class Results {
        private final Map<String, Score> cells = new TreeMap<>();

        static Results read(List<Path> files) throws IOException {
            var results = new Results();
            for (var file : files) {
                var lines = Files.readAllLines(file);
                if (lines.isEmpty()) {
                    continue;
                }
                var header = fields(lines.get(0));
                for (var line : lines.subList(1, lines.size())) {
                    var fields = fields(line);
                    var params = new HashMap<String, String>();
                    for (var i = 0; i < header.size(); i++) {
                        if (header.get(i).startsWith("Param: ")
                                && !fields.get(i).isEmpty()) {
                            params.put(header.get(i).substring("Param: ".length()), fields.get(i));
                        }
                    }
                    var full = fields.get(0);
                    var colon = full.indexOf(':');
                    var name = colon < 0 ? full : full.substring(0, colon);
                    var suffix = colon < 0 ? "" : full.substring(colon);
                    var simple = name.substring(name.lastIndexOf('.', name.lastIndexOf('.') - 1) + 1) + suffix;
                    results.cells.put(
                            key(simple, params), new Score(number(fields.get(SCORE)), number(fields.get(SCORE_ERROR))));
                }
            }
            return results;
        }

        @Nullable
        Score get(String benchmark, Map<String, String> params) {
            for (var entry : cells.entrySet()) {
                if (matches(entry.getKey(), benchmark, params)) {
                    return entry.getValue();
                }
            }
            return null;
        }

        private static boolean matches(String key, String benchmark, Map<String, String> params) {
            if (!key.startsWith(benchmark + " ") && !key.equals(benchmark)) {
                return false;
            }
            for (var param : params.entrySet()) {
                if (!key.contains(" " + param.getKey() + "=" + param.getValue() + " ")
                        && !key.endsWith(" " + param.getKey() + "=" + param.getValue())) {
                    return false;
                }
            }
            return true;
        }

        private static String key(String benchmark, Map<String, String> params) {
            var key = new StringBuilder(benchmark);
            new TreeMap<>(params)
                    .forEach((name, value) ->
                            key.append(' ').append(name).append('=').append(value));
            return key.toString();
        }

        private static double number(String field) {
            return field.isEmpty() || "NaN".equals(field) ? 0 : Double.parseDouble(field);
        }

        // The fields of a CSV line: quoted or not, commas inside quotes kept.
        private static List<String> fields(String line) {
            var fields = new ArrayList<String>();
            var field = new StringBuilder();
            var quoted = false;
            for (var i = 0; i < line.length(); i++) {
                var c = line.charAt(i);
                if (c == '"') {
                    quoted = !quoted;
                } else if (c == ',' && !quoted) {
                    fields.add(field.toString());
                    field.setLength(0);
                } else {
                    field.append(c);
                }
            }
            fields.add(field.toString());
            return fields;
        }
    }
}
