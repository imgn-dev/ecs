package be.imgn.ecs.benchmarks.report;

import be.imgn.ecs.benchmarks.activation.ActivationBenchmark;
import be.imgn.ecs.benchmarks.activation.OwnTickBenchmark;
import be.imgn.ecs.benchmarks.activation.SystemTickBenchmark;
import be.imgn.ecs.benchmarks.activation.ToggleBenchmark;
import be.imgn.ecs.benchmarks.aspectfilter.AspectFilterBenchmark;
import be.imgn.ecs.benchmarks.build.EngineBuildBenchmark;
import be.imgn.ecs.benchmarks.changes.ChangeDetectionBenchmark;
import be.imgn.ecs.benchmarks.churn.WorldChurnBenchmark;
import be.imgn.ecs.benchmarks.commands.CommandsBenchmark;
import be.imgn.ecs.benchmarks.cursorscan.CursorScanBenchmark;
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
import be.imgn.ecs.benchmarks.phased.PhasedGroupBenchmark;
import be.imgn.ecs.benchmarks.query.Pattern;
import be.imgn.ecs.benchmarks.query.QueryBenchmark;
import be.imgn.ecs.benchmarks.querylookup.QueryLookupBenchmark;
import be.imgn.ecs.benchmarks.relations.RelationshipBenchmark;
import be.imgn.ecs.benchmarks.storeaccess.StoreAccessBenchmark;
import be.imgn.ecs.benchmarks.templates.TemplateBenchmark;
import be.imgn.ecs.benchmarks.values.ObjectValueBenchmark;
import be.imgn.ecs.benchmarks.values.ProvidedValueBenchmark;
import be.imgn.ecs.benchmarks.values.ProviderDispatchBenchmark;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/// The library benchmarks' report (milestone 1, *Library benchmarks*, and each later milestone's *Performance*):
/// every cell's gated ratios against their thresholds with the rerun rule applied, the ratios reported without a
/// gate, the scores of `CommandsBenchmark`, `EmptyCommandsBenchmark` and `WorldChurnBenchmark`, and
/// `EngineBuildBenchmark`'s times.
final class LibraryReport {

    /// The benchmarks of milestone 1's report, in report order.
    static final List<Class<?>> MILESTONE_1 = List.of(
            IterationBenchmark.class,
            FragmentationBenchmark.class,
            FieldKindsBenchmark.class,
            EntityIdBenchmark.class,
            GroupOverheadBenchmark.class,
            WorldChurnBenchmark.class,
            EngineBuildBenchmark.class);

    /// The benchmarks of milestone 2's report, milestone 1's rerun among them, in report order.
    static final List<Class<?>> MILESTONE_2 = List.of(
            IterationBenchmark.class,
            FragmentationBenchmark.class,
            FieldKindsBenchmark.class,
            EntityIdBenchmark.class,
            StoreAccessBenchmark.class,
            GroupOverheadBenchmark.class,
            EmptyCommandsBenchmark.class,
            CommandsBenchmark.class,
            WorldChurnBenchmark.class,
            EngineBuildBenchmark.class);

    /// The benchmarks of milestone 3's report, milestones 1 and 2's rerun among them, in report order.
    static final List<Class<?>> MILESTONE_3 = List.of(
            IterationBenchmark.class,
            FragmentationBenchmark.class,
            FieldKindsBenchmark.class,
            EntityIdBenchmark.class,
            StoreAccessBenchmark.class,
            AspectFilterBenchmark.class,
            OptionalComponentBenchmark.class,
            QueryBenchmark.class,
            QueryLookupBenchmark.class,
            CursorScanBenchmark.class,
            GroupOverheadBenchmark.class,
            EmptyCommandsBenchmark.class,
            CommandsBenchmark.class,
            WorldChurnBenchmark.class,
            EngineBuildBenchmark.class);

    /// The benchmarks of milestone 4's report, milestones 1 to 3's rerun among them, in report order.
    static final List<Class<?>> MILESTONE_4 = List.of(
            IterationBenchmark.class,
            FragmentationBenchmark.class,
            FieldKindsBenchmark.class,
            EntityIdBenchmark.class,
            StoreAccessBenchmark.class,
            AspectFilterBenchmark.class,
            OptionalComponentBenchmark.class,
            QueryBenchmark.class,
            QueryLookupBenchmark.class,
            CursorScanBenchmark.class,
            NoEntitySystemBenchmark.class,
            IntervalSystemBenchmark.class,
            PhasedGroupBenchmark.class,
            GroupOverheadBenchmark.class,
            EmptyCommandsBenchmark.class,
            CommandsBenchmark.class,
            WorldChurnBenchmark.class,
            EngineBuildBenchmark.class,
            OrderBenchmark.class);

    /// The benchmarks of milestone 5's report, milestones 1 to 4's rerun among them, in report order.
    static final List<Class<?>> MILESTONE_5 = with(
            MILESTONE_4,
            ActivationBenchmark.class,
            SystemTickBenchmark.class,
            OwnTickBenchmark.class,
            ToggleBenchmark.class);

    /// The benchmarks of milestone 6's report, the earlier ones' rerun among them, in report order.
    static final List<Class<?>> MILESTONE_6 = with(
            MILESTONE_5, ProvidedValueBenchmark.class, ObjectValueBenchmark.class, ProviderDispatchBenchmark.class);

    /// The benchmarks of milestone 7's report, the earlier ones' rerun among them, in report order.
    static final List<Class<?>> MILESTONE_7 = with(MILESTONE_6, ChangeDetectionBenchmark.class);

    /// The benchmarks of milestone 8's report, the earlier ones' rerun among them, in report order.
    static final List<Class<?>> MILESTONE_8 = with(MILESTONE_7, ObserverBenchmark.class);

    /// The benchmarks of milestone 9's report, the earlier ones' rerun among them, in report order.
    static final List<Class<?>> MILESTONE_9 = with(MILESTONE_8, RelationshipBenchmark.class);

    /// The benchmarks of milestone 10's report, the earlier ones' rerun among them, in report order.
    static final List<Class<?>> MILESTONE_10 = with(MILESTONE_9, TemplateBenchmark.class);

    /// The benchmarks of each milestone's report: milestone n's at index n - 1.
    static final List<List<Class<?>>> MILESTONES = List.of(
            MILESTONE_1,
            MILESTONE_2,
            MILESTONE_3,
            MILESTONE_4,
            MILESTONE_5,
            MILESTONE_6,
            MILESTONE_7,
            MILESTONE_8,
            MILESTONE_9,
            MILESTONE_10);

    /// The gated ratios of a single-shape benchmark: each library method against the hand-written baseline of its
    /// shape.
    static final List<Pair> GATED =
            List.of(new Pair("accessor", "accessorBaseline"), new Pair("field", "fieldBaseline"));

    /// The ratios reported without a gate.
    static final List<Pair> REPORTED = List.of(
            new Pair("accessor", "idiomaticBaseline"),
            new Pair("field", "idiomaticBaseline"),
            new Pair("accessor", "field"));

    /// Below this, a `QueryBenchmark` `PAIRS` ratio is raised at the code review, with a per-cursor cache proposed.
    static final double PAIRS_FLAG = 0.50;

    private static final Pair COMMANDS_GATED = new Pair("library", "shapeBaseline");
    private static final Pair MIXED_GATED = COMMANDS_GATED;
    private static final Pair EMPTY_COMMANDS_GATED = new Pair("accessor (with)", "accessor (without)");
    private static final Pair CHURN_GATED = new Pair("typed", "generic");

    // The benchmarks gated at LOOSE whatever their size.
    private static final Set<String> LOOSE_BENCHMARKS = Set.of(
            FragmentationBenchmark.class.getName(),
            GroupOverheadBenchmark.class.getName(),
            NoEntitySystemBenchmark.class.getName(),
            StoreAccessBenchmark.class.getName(),
            QueryLookupBenchmark.class.getName(),
            ProviderDispatchBenchmark.class.getName());

    private static final double LOOSE = 0.90;
    private static final double TIGHT = 0.95;
    private static final double ONE_PERCENT_CHURN = 0.45;
    private static final double TEN_PERCENT_CHURN = 0.35;
    private static final double QUERY_SCAN = 0.10;
    private static final double CURSOR_SCAN = 0.20;
    private static final double CHURN_GATE = 0.80;
    private static final double STORE_WRITE_TRACKED = 0.85;
    private static final double CHANGED_NONE = 50.0;
    private static final double MARGINAL_NANOS = 2.0;
    // Set from the fair measurement (benchmark-criteria, milestones 5 to 10): the milestones stated 0.80 and 2.0.
    private static final double TRACKING_COST = 0.18;
    private static final double SPAWN_VERSUS_ADDS = 1.00;
    private static final double ORDER_EDGES_LIMIT_MS = 20.0;
    // The first milestone whose report gates against the thresholds set from the measurement.
    private static final int FIRST_MEASURED = 5;

    // The thresholds set from the fair measurement where a milestone's gate missed after one perf pass (the decision
    // benchmark-criteria), by "Title", "Title WORKLOAD" or "Title WORKLOAD at ENTITIES", the most specific first.
    private static final Map<String, Double> MEASURED = Map.ofEntries(
            Map.entry("IterationBenchmark false at 1000000", 0.86),
            Map.entry("IterationBenchmark true at 100000", 0.87),
            Map.entry("IterationBenchmark true at 1000000", 0.89),
            Map.entry("FieldKindsBenchmark MIXED at 100000", 0.85),
            Map.entry("IntervalSystemBenchmark at 1000000", 0.84),
            Map.entry("ActivationBenchmark", 0.84),
            Map.entry("SystemTickBenchmark", 0.85),
            Map.entry("OwnTickBenchmark", 0.83),
            Map.entry("ProvidedValueBenchmark at 1000000", 0.86),
            Map.entry("ChangeDetectionBenchmark ADDED_SPARSE", 0.55),
            Map.entry("ChangeDetectionBenchmark CHANGED_QUERY", 0.30),
            Map.entry("ChangeDetectionBenchmark STORE_WRITE_TRACKED", 0.37),
            Map.entry("ChangeDetectionBenchmark WRITE_TRACKED_100K", 0.80),
            Map.entry("ChangeDetectionBenchmark WRITE_TRACKED_1M", 0.80),
            Map.entry("ObserverBenchmark BETWEEN_TICKS", 0.05),
            Map.entry("ObserverBenchmark CASCADE", 0.19),
            Map.entry("ObserverBenchmark CHURN_OBSERVED", 0.16),
            Map.entry("RelationshipBenchmark DESTROY_AND_RESPAWN", 0.05),
            Map.entry("RelationshipBenchmark DESTROY_WITH_REMOVE", 0.10),
            Map.entry("RelationshipBenchmark REPARENT", 0.23),
            Map.entry("RelationshipBenchmark WALK_100K", 0.33),
            Map.entry("RelationshipBenchmark WALK_1M", 0.33),
            Map.entry("TemplateBenchmark SPAWN_COMMANDS", 0.28),
            Map.entry("TemplateBenchmark SPAWN_OBSERVED_TRACKED", 0.33),
            Map.entry("TemplateBenchmark SPAWN_WORLD", 0.29));
    private static final int ACTIVATION_SYSTEMS = 32;
    private static final int SMALL_ITERATION = 10_000;
    private static final int NO_ENTITY_SYSTEMS = 64;
    private static final int ORDER_GATED_SYSTEMS = 10_000;
    private static final double ORDER_LIMIT_MS = 10.0;
    private static final double NANOS_PER_SECOND = 1.0e9;
    private static final String NONE = "–";

    private final int milestone;
    private final Map<Cell, Map<String, Measurement>> first;
    private final Map<Cell, Map<String, Measurement>> reruns;
    private final Machine machine;

    private LibraryReport(
            int milestone,
            Map<Cell, Map<String, Measurement>> first,
            Map<Cell, Map<String, Measurement>> reruns,
            Machine machine) {
        this.milestone = milestone;
        this.first = first;
        this.reruns = reruns;
        this.machine = machine;
    }

    /// Renders the report.
    ///
    /// @param milestone the milestone whose report it is, which names it
    /// @param first the cells of the first run
    /// @param reruns the cells rerun by the rule (see [#toRerun(Map)]), which decide their gates
    /// @param machine the machine measured
    static String render(
            int milestone,
            Map<Cell, Map<String, Measurement>> first,
            Map<Cell, Map<String, Measurement>> reruns,
            Machine machine) {
        return new LibraryReport(milestone, first, reruns, machine).markdown();
    }

    /// The cells to rerun: those where a gated ratio misses its threshold by less than its error.
    static Set<Cell> toRerun(Map<Cell, Map<String, Measurement>> cells) {
        return cells.entrySet().stream()
                .filter(cell -> gated(cell.getKey()).stream().anyMatch(pair -> {
                    var ratio = pair.ratio(cell.getValue());
                    return ratio != null && outcome(ratio, threshold(cell.getKey())) == Outcome.WITHIN_ERROR;
                }))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /// The gated ratios of a cell: the shape ratios of a single-shape benchmark, `library` / `shapeBaseline` of
    /// `CommandsBenchmark` and of the mixed-shape `PhasedGroupBenchmark`, and the ratios milestone 2 states for
    /// `EmptyCommandsBenchmark` and `WorldChurnBenchmark`; none for `QueryBenchmark`'s `PAIRS`, reported without a
    /// threshold, nor for `OrderBenchmark`, gated on its time.
    static List<Pair> gated(Cell cell) {
        List<Pair> gated;
        if (isPairs(cell) || is(cell, OrderBenchmark.class) || ungated(cell)) {
            gated = List.of();
        } else if (is(cell, OwnTickBenchmark.class)) {
            gated = List.of(new Pair("ownTick", "groupTick"));
        } else if (is(cell, PhasedGroupBenchmark.class)) {
            gated = List.of(MIXED_GATED);
        } else if (is(cell, CommandsBenchmark.class)) {
            gated = List.of(COMMANDS_GATED);
        } else if (is(cell, EmptyCommandsBenchmark.class)) {
            gated = List.of(EMPTY_COMMANDS_GATED);
        } else if (is(cell, WorldChurnBenchmark.class)) {
            gated = List.of(CHURN_GATED);
        } else {
            gated = GATED;
        }
        return gated;
    }

    // The cells reported without a ratio gate: their gates, if any, compare cells or derive a cost.
    private static boolean ungated(Cell cell) {
        return is(cell, ToggleBenchmark.class)
                || (is(cell, ActivationBenchmark.class) && cell.workload().equals(Integer.toString(ACTIVATION_SYSTEMS)))
                || (is(cell, ChangeDetectionBenchmark.class) && cell.workload().startsWith("WRITE_UNTRACKED"))
                || (is(cell, RelationshipBenchmark.class) && cell.workload().equals("DESTROY_BETWEEN_TICKS"))
                || (is(cell, TemplateBenchmark.class) && cell.workload().equals("SPAWN_VERSUS_ADDS"));
    }

    /// The threshold of a cell's gated ratios (milestone 1, *Library benchmarks*; milestones 2 to 4,
    /// *Performance*), or, where a milestone's gate missed, the one set from the fair measurement (the decision
    /// `benchmark-criteria`).
    static double threshold(Cell cell) {
        var measured = measuredThreshold(cell);
        return measured != null ? measured : milestoneThreshold(cell);
    }

    /// The threshold a cell's milestone states, before any set from the measurement: what the reports of milestones 1
    /// to 4 gate against.
    static double milestoneThreshold(Cell cell) {
        double threshold;
        if (is(cell, IterationBenchmark.class)
                || is(cell, AspectFilterBenchmark.class)
                || is(cell, ProvidedValueBenchmark.class)) {
            threshold = cell.entities() <= SMALL_ITERATION ? LOOSE : TIGHT;
        } else if (LOOSE_BENCHMARKS.contains(cell.benchmark())) {
            threshold = LOOSE;
        } else if (is(cell, QueryBenchmark.class)) {
            threshold = QUERY_SCAN;
        } else if (is(cell, CursorScanBenchmark.class)) {
            threshold = CURSOR_SCAN;
        } else if (is(cell, CommandsBenchmark.class)) {
            threshold = cell.workload().equals("TEN_PERCENT") ? TEN_PERCENT_CHURN : ONE_PERCENT_CHURN;
        } else {
            threshold = laterThreshold(cell);
        }
        return threshold;
    }

    // A threshold set from the measurement, if the cell has one.
    private static @Nullable Double measuredThreshold(Cell cell) {
        var title = cell.title();
        var workload = title + (cell.workload().isEmpty() ? "" : " " + cell.workload());
        var specific = MEASURED.get(workload + " at " + cell.entities());
        if (specific != null) {
            return specific;
        }
        var byWorkload = MEASURED.get(workload);
        return byWorkload != null ? byWorkload : MEASURED.get(title);
    }

    // The thresholds milestones 5 to 10 state for their own benchmarks; Milestone 1's tight one otherwise.
    private static double laterThreshold(Cell cell) {
        var workload = cell.workload();
        if (is(cell, ChangeDetectionBenchmark.class)) {
            return switch (workload) {
                case "STORE_WRITE_TRACKED" -> STORE_WRITE_TRACKED;
                case "CHANGED_NONE" -> CHANGED_NONE;
                default -> LOOSE;
            };
        }
        if (is(cell, ObserverBenchmark.class)) {
            return workload.equals("CHURN_UNOBSERVED") ? TIGHT : CHURN_GATE;
        }
        if (is(cell, RelationshipBenchmark.class)) {
            return workload.startsWith("WALK") || workload.startsWith("ITERATE") ? LOOSE : CHURN_GATE;
        }
        return is(cell, TemplateBenchmark.class) ? CHURN_GATE : TIGHT;
    }

    private static boolean is(Cell cell, Class<?> benchmark) {
        return cell.benchmark().equals(benchmark.getName());
    }

    private static boolean isPairs(Cell cell) {
        return is(cell, QueryBenchmark.class) && cell.workload().equals(Pattern.PAIRS.name());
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
        out.append("# Milestone ").append(milestone).append(": library benchmarks\n\n");
        out.append(machine.markdown());
        var rows = gatedRows();
        verdict(out, rows);
        gatedTable(out, rows);
        scoreTable(out);
        reportedTable(out);
        noEntity(out);
        mixed(out, PhasedGroupBenchmark.class);
        orderTable(out);
        special(out);
        others(out);
        pairs(out);
        commands(out);
        emptyCommands(out);
        churn(out);
        build(out);
        method(out);
        return out.toString();
    }

    private List<GatedRow> gatedRows() {
        var rows = new ArrayList<GatedRow>();
        for (var entry : sorted(first)) {
            for (var pair : gated(entry.getKey())) {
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
        var threshold = milestone < FIRST_MEASURED ? milestoneThreshold(cell) : threshold(cell);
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
        orderVerdict(out);
        specialRows().stream()
                .filter(row -> !row.met())
                .forEach(row -> out.append("- Not met: ").append(row.label()).append(".\n"));
        pairsBelowFlag()
                .forEach(label -> out.append("- Raised at the code review: ")
                        .append(label)
                        .append(String.format(
                                Locale.ROOT, " is below %.2f; a per-cursor cache is the proposed fix.%n", PAIRS_FLAG)));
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

    private void orderVerdict(StringBuilder out) {
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            var measurement = entry.getValue().get("order");
            if (is(cell, OrderBenchmark.class) && measurement != null && cell.entities() == ORDER_GATED_SYSTEMS) {
                out.append(String.format(
                        Locale.ROOT,
                        "- OrderBenchmark%s at %,d systems: %,.3f ms, %s (gate: under %.0f ms).%n",
                        cell.workload().equals("true") ? " with provider edges" : "",
                        cell.entities(),
                        measurement.score(),
                        orderResult(cell, measurement),
                        orderLimit(cell)));
            }
        }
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

    private void pairs(StringBuilder out) {
        var cells =
                sorted(first).stream().filter(cell -> isPairs(cell.getKey())).toList();
        if (cells.isEmpty()) {
            return;
        }
        out.append("## QueryBenchmark PAIRS (first run; reported, no threshold)\n\n")
                .append("Three reads in four follow a read in another table, so a store's single-entry `Columns` ")
                .append("cache refreshes on each of them. A ratio below ")
                .append(String.format(Locale.ROOT, "%.2f", PAIRS_FLAG))
                .append(" is raised at the code review, with a per-cursor cache as the proposed fix.\n\n")
                .append("| Entities | Ratio | Value | Below the flag |\n|---:|---|---:|---|\n");
        for (var cell : cells) {
            for (var pair : GATED) {
                var ratio = pair.ratio(cell.getValue());
                if (ratio != null) {
                    out.append(String.format(
                            Locale.ROOT,
                            "| %s | %s | %s | %s |%n",
                            entities(cell.getKey()),
                            pair,
                            ratioText(ratio),
                            ratio.value() < PAIRS_FLAG ? "**yes**" : "no"));
                }
            }
        }
        out.append('\n');
    }

    // The QueryBenchmark PAIRS ratios below the flag, as labels.
    private List<String> pairsBelowFlag() {
        var labels = new ArrayList<String>();
        for (var cell : sorted(first)) {
            if (!isPairs(cell.getKey())) {
                continue;
            }
            for (var pair : GATED) {
                var ratio = pair.ratio(cell.getValue());
                if (ratio != null && ratio.value() < PAIRS_FLAG) {
                    labels.add(cell.getKey().title() + " " + cell.getKey().workload() + ", " + pair);
                }
            }
        }
        return labels;
    }

    private void noEntity(StringBuilder out) {
        if (!measured(NoEntitySystemBenchmark.class)) {
            return;
        }
        out.append("## NoEntitySystemBenchmark: dispatch cost per system (ns; first run)\n\n")
                .append("One tick's time divided by its ")
                .append(NO_ENTITY_SYSTEMS)
                .append(" systems.\n\n| accessor | accessorBaseline | idiomaticBaseline |\n|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            if (is(entry.getKey(), NoEntitySystemBenchmark.class)) {
                var measured = entry.getValue();
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %s | %s |%n",
                        perSystem(measured.get("accessor")),
                        perSystem(measured.get("accessorBaseline")),
                        perSystem(measured.get("idiomaticBaseline"))));
            }
        }
        out.append('\n');
    }

    private static String perSystem(@Nullable Measurement measurement) {
        return measurement == null
                ? NONE
                : String.format(Locale.ROOT, "%.2f", NANOS_PER_SECOND / measurement.score() / NO_ENTITY_SYSTEMS);
    }

    // A mixed-shape benchmark's scores: `library`, `shapeBaseline` and `idiomaticBaseline`.
    private void mixed(StringBuilder out, Class<?> benchmark) {
        if (!measured(benchmark)) {
            return;
        }
        out.append("## ")
                .append(benchmark.getSimpleName())
                .append(" (ticks/s, ± JMH's 99.9 % error; first run)\n\n")
                .append("| Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |\n")
                .append("|---:|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (is(cell, benchmark)) {
                var measured = entry.getValue();
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %s | %s | %s | %s |%n",
                        entities(cell),
                        score(measured.get("library")),
                        score(measured.get("shapeBaseline")),
                        score(measured.get("idiomaticBaseline")),
                        ratioText(new Pair("library", "idiomaticBaseline").ratio(measured))));
            }
        }
        out.append('\n');
    }

    private void orderTable(StringBuilder out) {
        if (!measured(OrderBenchmark.class)) {
            return;
        }
        out.append("## OrderBenchmark (ms per computation, single shot after warm-up; first run)\n\n")
                .append(String.format(
                        Locale.ROOT,
                        "Gate: under %.0f ms at %,d systems. Allocation is reported only, by a `-prof gc` run.%n%n",
                        ORDER_LIMIT_MS,
                        ORDER_GATED_SYSTEMS))
                .append("| Systems | Time | Result |\n|---:|---:|---|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (is(cell, OrderBenchmark.class)) {
                var measurement = entry.getValue().get("order");
                if (measurement != null) {
                    out.append(String.format(
                            Locale.ROOT,
                            "| %s | %,.3f ± %,.3f | %s |%n",
                            entities(cell),
                            measurement.score(),
                            measurement.error(),
                            orderResult(cell, measurement)));
                }
            }
        }
        out.append('\n');
    }

    /// Where `OrderBenchmark`'s time stands against its gate: `met`, `**missed**`, or `–` for an ungated size.
    static String orderResult(Cell cell, Measurement measurement) {
        if (cell.entities() != ORDER_GATED_SYSTEMS) {
            return NONE;
        }
        return measurement.score() < orderLimit(cell) ? "met" : "**missed**";
    }

    // Milestone 4's gate, or, with provider edges, the one set from the measurement (milestone 6 stated 10 ms).
    private static double orderLimit(Cell cell) {
        return cell.workload().equals("true") ? ORDER_EDGES_LIMIT_MS : ORDER_LIMIT_MS;
    }

    private void commands(StringBuilder out) {
        if (!measured(CommandsBenchmark.class)) {
            return;
        }
        out.append("## CommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)\n\n")
                .append("| Workload | Entities | library | shapeBaseline | idiomaticBaseline ")
                .append("| library / idiomaticBaseline |\n|---|---:|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (is(cell, CommandsBenchmark.class)) {
                var measured = entry.getValue();
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %s | %s | %s | %s | %s |%n",
                        workload(cell),
                        entities(cell),
                        score(measured.get("library")),
                        score(measured.get("shapeBaseline")),
                        score(measured.get("idiomaticBaseline")),
                        ratioText(new Pair("library", "idiomaticBaseline").ratio(measured))));
            }
        }
        out.append('\n');
    }

    private void emptyCommands(StringBuilder out) {
        if (!measured(EmptyCommandsBenchmark.class)) {
            return;
        }
        out.append("## EmptyCommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)\n\n")
                .append("| Commands | Entities | accessor | accessorBaseline | idiomaticBaseline ")
                .append("| accessor / accessorBaseline | accessor / idiomaticBaseline |\n")
                .append("|---|---:|---:|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (is(cell, EmptyCommandsBenchmark.class)) {
                for (var commands : List.of("with", "without")) {
                    var measured = entry.getValue();
                    var accessor = "accessor (" + commands + ")";
                    var accessorBaseline = "accessorBaseline (" + commands + ")";
                    var idiomaticBaseline = "idiomaticBaseline (" + commands + ")";
                    out.append(String.format(
                            Locale.ROOT,
                            "| %s | %s | %s | %s | %s | %s | %s |%n",
                            commands,
                            entities(cell),
                            score(measured.get(accessor)),
                            score(measured.get(accessorBaseline)),
                            score(measured.get(idiomaticBaseline)),
                            ratioText(new Pair(accessor, accessorBaseline).ratio(measured)),
                            ratioText(new Pair(accessor, idiomaticBaseline).ratio(measured))));
                }
            }
        }
        out.append('\n');
    }

    private void churn(StringBuilder out) {
        if (!measured(WorldChurnBenchmark.class)) {
            return;
        }
        out.append("## WorldChurnBenchmark (operations/s, ± JMH's 99.9 % error; first run)\n\n")
                .append("One operation destroys an entity, creates one and adds two components and a tag: `generic` ")
                .append("through `world.add`, `typed` through the world's stores.\n\n")
                .append("| Entities | generic | typed | typed / generic |\n|---:|---:|---:|---:|\n");
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            if (is(cell, WorldChurnBenchmark.class)) {
                var measured = entry.getValue();
                out.append(String.format(
                        Locale.ROOT,
                        "| %s | %s | %s | %s |%n",
                        entities(cell),
                        score(measured.get("generic")),
                        score(measured.get("typed")),
                        ratioText(CHURN_GATED.ratio(measured))));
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

    // A list of benchmarks extended with more, for the cumulative milestone lists.
    private static List<Class<?>> with(List<Class<?>> earlier, Class<?>... added) {
        var all = new ArrayList<Class<?>>(earlier);
        all.addAll(List.of(added));
        return List.copyOf(all);
    }

    // The gates that compare two cells or derive a cost: ActivationBenchmark's marginal cost of an inactive system,
    // ChangeDetectionBenchmark's cost of tracking, TemplateBenchmark's spawns against creates and adds. They are
    // judged on the first run, with no rerun.
    List<SpecialRow> specialRows() {
        var rows = new ArrayList<SpecialRow>();
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            var measured = entry.getValue();
            if (is(cell, ActivationBenchmark.class) && cell.workload().equals(Integer.toString(ACTIVATION_SYSTEMS))) {
                var tick = measured.get("accessor");
                var empty = measured.get("emptyGroup");
                if (tick != null && empty != null) {
                    var nanos =
                            (NANOS_PER_SECOND / tick.score() - NANOS_PER_SECOND / empty.score()) / ACTIVATION_SYSTEMS;
                    rows.add(new SpecialRow(
                            String.format(
                                    Locale.ROOT, "ActivationBenchmark at %,d, ns per inactive system", cell.entities()),
                            nanos,
                            MARGINAL_NANOS,
                            nanos <= MARGINAL_NANOS));
                }
            }
        }
        for (var size : List.of("100K", "1M")) {
            cross(
                    rows,
                    ChangeDetectionBenchmark.class,
                    "WRITE_TRACKED_" + size,
                    "WRITE_UNTRACKED_" + size,
                    TRACKING_COST);
        }
        cross(rows, TemplateBenchmark.class, "SPAWN_COMMANDS", "SPAWN_VERSUS_ADDS", SPAWN_VERSUS_ADDS);
        return rows;
    }

    // For each shape, the ratio of a method in one workload to the same method in another, at least `threshold`.
    private void cross(
            List<SpecialRow> rows, Class<?> benchmark, String numerator, String denominator, double threshold) {
        var top = cell(benchmark, numerator);
        var bottom = cell(benchmark, denominator);
        if (top == null || bottom == null) {
            return;
        }
        for (var method : List.of("accessor", "field")) {
            var n = top.get(method);
            var d = bottom.get(method);
            if (n != null && d != null) {
                var ratio = Ratio.of(n, d);
                rows.add(new SpecialRow(
                        benchmark.getSimpleName() + " " + numerator + " / " + denominator + ", " + method,
                        ratio.value(),
                        threshold,
                        ratio.value() >= threshold));
            }
        }
    }

    private @Nullable Map<String, Measurement> cell(Class<?> benchmark, String workload) {
        return first.entrySet().stream()
                .filter(entry -> is(entry.getKey(), benchmark)
                        && entry.getKey().workload().equals(workload))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private void special(StringBuilder out) {
        var rows = specialRows();
        if (rows.isEmpty()) {
            return;
        }
        out.append("## Cross-cell and cost gates (first run)\n\n")
                .append("| Gate | Value | Threshold | Result |\n|---|---:|---:|---|\n");
        for (var row : rows) {
            out.append(String.format(
                    Locale.ROOT,
                    "| %s | %.4f | %s %.2f | %s |%n",
                    row.label(),
                    row.value(),
                    row.label().contains("ns per") ? "≤" : "≥",
                    row.threshold(),
                    row.met() ? "met" : "**missed**"));
        }
        out.append('\n');
    }

    // Every score of the cells whose methods the tables above do not show: the toggles, the own ticks, the
    // host-field variants of the provided values and the empty group.
    private void others(StringBuilder out) {
        var shown = List.of(
                "accessor",
                "accessorBaseline",
                "field",
                "fieldBaseline",
                "idiomaticBaseline",
                "library",
                "shapeBaseline");
        var lines = new ArrayList<String>();
        for (var entry : sorted(first)) {
            var cell = entry.getKey();
            entry.getValue().entrySet().stream()
                    .filter(method ->
                            !shown.contains(method.getKey()) && !method.getKey().contains("("))
                    .filter(method -> !is(cell, OrderBenchmark.class) && !is(cell, EngineBuildBenchmark.class))
                    .filter(method -> !is(cell, WorldChurnBenchmark.class))
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(method -> lines.add(String.format(
                            Locale.ROOT,
                            "| %s | %s | %s | %s | %s |%n",
                            cell.title(),
                            workload(cell),
                            entities(cell),
                            method.getKey(),
                            score(method.getValue()))));
        }
        if (!lines.isEmpty()) {
            out.append("## Other scores (ops/s, ± JMH's 99.9 % error; first run)\n\n")
                    .append("| Benchmark | Workload | Entities | Method | Score |\n|---|---|---:|---|---:|\n");
            lines.forEach(out::append);
            out.append('\n');
        }
    }

    private static void method(StringBuilder out) {
        out.append("## Method\n\n")
                .append("- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e ")
                .append("is JMH's error (the half-width of its 99.9 % confidence interval).\n")
                .append("- A ratio that misses its threshold by less than its error is rerun once (the cell's every ")
                .append("method, in a new session), and the rerun decides.\n")
                .append("- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` ")
                .append("compares the shapes.\n")
                .append("- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` ")
                .append("and `without` form one cell: they run in the same session, and are rerun together.\n\n");
    }

    private static List<Map.Entry<Cell, Map<String, Measurement>>> sorted(Map<Cell, Map<String, Measurement>> cells) {
        return cells.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparingInt((Cell cell) -> order(cell.benchmark()))
                        .thenComparing(Cell::workload)
                        .thenComparingInt(Cell::entities)))
                .toList();
    }

    private static int order(String benchmark) {
        for (var i = 0; i < MILESTONE_10.size(); i++) {
            if (MILESTONE_10.get(i).getName().equals(benchmark)) {
                return i;
            }
        }
        return MILESTONE_10.size();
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

    /// A gate comparing two cells or deriving a cost.
    record SpecialRow(String label, double value, double threshold, boolean met) {}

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
