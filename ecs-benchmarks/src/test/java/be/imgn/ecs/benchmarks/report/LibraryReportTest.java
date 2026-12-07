package be.imgn.ecs.benchmarks.report;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.activation.ActivationBenchmark;
import be.imgn.ecs.benchmarks.activation.OwnTickBenchmark;
import be.imgn.ecs.benchmarks.aspectfilter.AspectFilterBenchmark;
import be.imgn.ecs.benchmarks.build.EngineBuildBenchmark;
import be.imgn.ecs.benchmarks.changes.ChangeDetectionBenchmark;
import be.imgn.ecs.benchmarks.churn.WorldChurnBenchmark;
import be.imgn.ecs.benchmarks.commands.CommandsBenchmark;
import be.imgn.ecs.benchmarks.cursorscan.CursorScanBenchmark;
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
import be.imgn.ecs.benchmarks.query.QueryBenchmark;
import be.imgn.ecs.benchmarks.querylookup.QueryLookupBenchmark;
import be.imgn.ecs.benchmarks.relations.RelationshipBenchmark;
import be.imgn.ecs.benchmarks.report.LibraryReport.Outcome;
import be.imgn.ecs.benchmarks.storeaccess.StoreAccessBenchmark;
import be.imgn.ecs.benchmarks.templates.TemplateBenchmark;
import be.imgn.ecs.benchmarks.values.ProvidedValueBenchmark;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LibraryReportTest {

    private static final Machine AARCH64 =
            new Machine("JVM 25", "Apple silicon", 10, "Linux 7 aarch64", "OrbStack Linux VM", "NEON (128-bit)");

    private static final Cell ITERATION_10K = new Cell(IterationBenchmark.class.getName(), "", 10_000);
    private static final Cell ITERATION_100K = new Cell(IterationBenchmark.class.getName(), "", 100_000);
    private static final Cell MIXED = new Cell(FieldKindsBenchmark.class.getName(), "MIXED", 100_000);
    private static final Cell COMMANDS_1 = new Cell(CommandsBenchmark.class.getName(), "ONE_PERCENT", 100_000);
    private static final Cell COMMANDS_10 = new Cell(CommandsBenchmark.class.getName(), "TEN_PERCENT", 100_000);
    private static final Cell EMPTY_COMMANDS = new Cell(EmptyCommandsBenchmark.class.getName(), "", 100);
    private static final Cell CHURN = new Cell(WorldChurnBenchmark.class.getName(), "", 100_000);
    private static final Cell QUERY_SCAN = new Cell(QueryBenchmark.class.getName(), "SCAN", 1_000);
    private static final Cell QUERY_PAIRS = new Cell(QueryBenchmark.class.getName(), "PAIRS", 1_000);

    @Test
    void thresholdsFollowTheMilestone() {
        assertThat(LibraryReport.threshold(ITERATION_10K)).isEqualTo(0.90);
        assertThat(LibraryReport.threshold(ITERATION_100K)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(new Cell(FragmentationBenchmark.class.getName(), "", 1_000_000)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(new Cell(GroupOverheadBenchmark.class.getName(), "", 100)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.milestoneThreshold(MIXED)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(MIXED)).isEqualTo(0.95);
        var provided = new Cell(ProvidedValueBenchmark.class.getName(), "", 1_000_000);
        assertThat(LibraryReport.milestoneThreshold(provided)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(provided)).isEqualTo(0.86);
    }

    @Test
    void aMissSmallerThanTheErrorCallsForARerun() {
        assertThat(LibraryReport.outcome(new Ratio(0.95, 0.01), 0.95)).isEqualTo(Outcome.MET);
        assertThat(LibraryReport.outcome(new Ratio(0.94, 0.02), 0.95)).isEqualTo(Outcome.WITHIN_ERROR);
        assertThat(LibraryReport.outcome(new Ratio(0.94, 0.01), 0.95)).isEqualTo(Outcome.MISSED);
        assertThat(LibraryReport.outcome(new Ratio(0.94, Double.NaN), 0.95)).isEqualTo(Outcome.MISSED);
    }

    @Test
    void rerunsOnlyTheCellsWithinError() {
        // Met; accessor 0.94 ± 0.0133 against 0.95, within error; field 0.80, missed.
        var cells = Map.of(
                ITERATION_10K, cell(100, 100, 100, 100),
                ITERATION_100K, cell(94, 100, 100, 100),
                MIXED, cell(100, 100, 80, 100));

        assertThat(LibraryReport.toRerun(cells)).containsExactly(ITERATION_100K);
    }

    @Test
    void theRerunDecides() {
        var first = Map.of(ITERATION_100K, cell(94, 100, 100, 100), MIXED, cell(100, 100, 94, 100));
        var reruns = Map.of(ITERATION_100K, cell(96, 100, 100, 100), MIXED, cell(100, 100, 90, 100));

        var report = LibraryReport.render(1, first, reruns, AARCH64);

        assertThat(report)
                .contains("- Gated ratios met: 3 of 4.")
                .contains("| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9400 ± 0.0133 | ≥ 0.95 "
                        + "| 0.9600 ± 0.0136 | met on rerun |")
                .contains("| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 0.9400 ± 0.0133 | ≥ 0.95 "
                        + "| 0.9000 ± 0.0127 | **missed on rerun** |")
                .contains("- Not met: FieldKindsBenchmark MIXED at 100,000, field / fieldBaseline.")
                .contains("| IterationBenchmark | – | 100,000 | 0.9400 ± 0.0133 | 1.0000 ± 0.0141 | 0.9400 ± 0.0133 |")
                .contains("the thresholds gate on the aarch64 development machine")
                .contains("The x86-64 case (AVX2 or wider) is unmeasured by this report.");
    }

    @Test
    void ungatedBenchmarksAreReportedAsMeasured() {
        var report = LibraryReport.render(
                1,
                Map.of(
                        new Cell(WorldChurnBenchmark.class.getName(), "", 100_000),
                        Map.of("generic", new Measurement(2_000_000, 20_000, Double.NaN)),
                        new Cell(EngineBuildBenchmark.class.getName(), "", 0),
                        Map.of(
                                "createInjector", new Measurement(40, 4, Double.NaN),
                                "buildEngine", new Measurement(12, 1, Double.NaN))),
                Map.of(),
                AARCH64);

        assertThat(report)
                .contains("- Gated ratios met: 0 of 0.")
                .contains("| 100,000 | 2,000,000.0 ± 20,000.0 |")
                .contains("| buildEngine | 12.000 ± 1.000 |\n| createInjector | 40.000 ± 4.000 |");
    }

    @Test
    void milestoneTwoThresholdsFollowTheMilestone() {
        assertThat(LibraryReport.threshold(COMMANDS_1)).isEqualTo(0.45);
        assertThat(LibraryReport.threshold(COMMANDS_10)).isEqualTo(0.35);
        assertThat(LibraryReport.threshold(new Cell(StoreAccessBenchmark.class.getName(), "", 1_000_000)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.milestoneThreshold(EMPTY_COMMANDS)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(EMPTY_COMMANDS)).isEqualTo(0.86);
        assertThat(LibraryReport.threshold(CHURN)).isEqualTo(0.95);
    }

    @Test
    void milestoneTwoGatesItsOwnRatios() {
        var commands1 = Map.of(
                "library", measurement(44.5), "shapeBaseline", measurement(100), "idiomaticBaseline", measurement(200));
        var first = Map.of(
                COMMANDS_1,
                commands1,
                COMMANDS_10,
                Map.of(
                        "library", measurement(36),
                        "shapeBaseline", measurement(100),
                        "idiomaticBaseline", measurement(200)),
                EMPTY_COMMANDS,
                Map.of(
                        "accessor (with)", measurement(96),
                        "accessorBaseline (with)", measurement(100),
                        "idiomaticBaseline (with)", measurement(120),
                        "accessor (without)", measurement(100),
                        "accessorBaseline (without)", measurement(100),
                        "idiomaticBaseline (without)", measurement(120)),
                CHURN,
                Map.of("generic", measurement(100), "typed", measurement(90)));

        assertThat(LibraryReport.toRerun(first)).containsExactly(COMMANDS_1);

        var report = LibraryReport.render(2, first, Map.of(COMMANDS_1, commands1), AARCH64);

        assertThat(report)
                .startsWith("# Milestone 2: library benchmarks")
                .contains("- Gated ratios met: 2 of 4.")
                .contains("| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.4450 ± 0.0063 "
                        + "| ≥ 0.45 | 0.4450 ± 0.0063 | **missed on rerun** |")
                .contains("| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.3600 ± 0.0051 "
                        + "| ≥ 0.35 | – | met |")
                .contains("| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | "
                        + "0.9600 ± 0.0136 | ≥ 0.95 | – | met |")
                .contains("| WorldChurnBenchmark | – | 100,000 | typed / generic | 0.9000 ± 0.0127 | ≥ 0.95 | – "
                        + "| **missed** |")
                .contains("| TEN_PERCENT | 100,000 | 36.0 ± 0.4 | 100.0 ± 1.0 | 200.0 ± 2.0 | 0.1800 ± 0.0025 |")
                .contains("| with | 100 | 96.0 ± 1.0 | 100.0 ± 1.0 | 120.0 ± 1.2 | 0.9600 ± 0.0136 "
                        + "| 0.8000 ± 0.0113 |")
                .contains("| without | 100 | 100.0 ± 1.0 | 100.0 ± 1.0 | 120.0 ± 1.2 | 1.0000 ± 0.0141 "
                        + "| 0.8333 ± 0.0118 |")
                .contains("| 100,000 | 100.0 ± 1.0 | 90.0 ± 0.9 | 0.9000 ± 0.0127 |")
                .doesNotContain("| EmptyCommandsBenchmark | – | 100 | accessor / accessorBaseline");
    }

    @Test
    void milestoneThreeThresholdsFollowTheMilestone() {
        assertThat(LibraryReport.threshold(new Cell(AspectFilterBenchmark.class.getName(), "", 10_000)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(new Cell(AspectFilterBenchmark.class.getName(), "", 100_000)))
                .isEqualTo(0.95);
        assertThat(LibraryReport.threshold(new Cell(OptionalComponentBenchmark.class.getName(), "", 1_000_000)))
                .isEqualTo(0.95);
        assertThat(LibraryReport.threshold(QUERY_SCAN)).isEqualTo(0.10);
        assertThat(LibraryReport.threshold(new Cell(QueryLookupBenchmark.class.getName(), "CONTAINS, WORLD", 100_000)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(new Cell(CursorScanBenchmark.class.getName(), "", 100_000)))
                .isEqualTo(0.20);
    }

    @Test
    void pairsAreReportedWithoutAGateAndRaisedBelowTheFlag() {
        var first = Map.of(QUERY_SCAN, cell(70, 100, 71, 100), QUERY_PAIRS, cell(45, 100, 60, 100));

        assertThat(LibraryReport.gated(QUERY_PAIRS)).isEmpty();
        assertThat(LibraryReport.toRerun(first)).isEmpty();
        assertThat(LibraryReport.render(3, first, Map.of(), AARCH64))
                .startsWith("# Milestone 3: library benchmarks")
                .contains("- Gated ratios met: 2 of 2.")
                .contains("- Raised at the code review: QueryBenchmark PAIRS, accessor / accessorBaseline is below "
                        + "0.50; a per-cursor cache is the proposed fix.")
                .doesNotContain("QueryBenchmark PAIRS, field / fieldBaseline is below")
                .contains("| 1,000 | accessor / accessorBaseline | 0.4500 ± 0.0064 | **yes** |")
                .contains("| 1,000 | field / fieldBaseline | 0.6000 ± 0.0085 | no |");
    }

    @Test
    void milestoneFourGatesItsBenchmarks() {
        var noEntity = new Cell(NoEntitySystemBenchmark.class.getName(), "", 0);
        var interval = new Cell(IntervalSystemBenchmark.class.getName(), "", 10_000);
        var phased = new Cell(PhasedGroupBenchmark.class.getName(), "", 100_000);
        var phasedIteration = new Cell(IterationBenchmark.class.getName(), "true", 10_000);
        var order = new Cell(OrderBenchmark.class.getName(), "", 10_000);
        var smallOrder = new Cell(OrderBenchmark.class.getName(), "", 1_000);

        assertThat(LibraryReport.threshold(noEntity)).isEqualTo(0.90);
        assertThat(LibraryReport.threshold(interval)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(phased)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(phasedIteration)).isEqualTo(0.90);
        assertThat(LibraryReport.gated(phased)).extracting(Object::toString).containsExactly("library / shapeBaseline");
        assertThat(LibraryReport.gated(order)).isEmpty();
        assertThat(phasedIteration.workloadParameters(Set.of("entities", "phased")))
                .isEqualTo(Map.of("phased", "true"));

        var first = Map.of(
                noEntity,
                Map.of(
                        "accessor", measurement(1.0e7),
                        "accessorBaseline", measurement(1.0e7),
                        "idiomaticBaseline", measurement(2.0e7)),
                phased,
                Map.of(
                        "library", measurement(96),
                        "shapeBaseline", measurement(100),
                        "idiomaticBaseline", measurement(120)),
                order,
                Map.of("order", measurement(4.5)),
                smallOrder,
                Map.of("order", measurement(0.5)));

        assertThat(LibraryReport.render(4, first, Map.of(), AARCH64))
                .startsWith("# Milestone 4: library benchmarks")
                .contains("- Gated ratios met: 2 of 2.")
                .contains("- OrderBenchmark at 10,000 systems: 4.500 ms, met (gate: under 10 ms).")
                .contains("| 1.56 | 1.56 | 0.78 |")
                .contains("| 100,000 | 96.0 ± 1.0 | 100.0 ± 1.0 | 120.0 ± 1.2 | 0.8000 ± 0.0113 |")
                .contains("| 10,000 | 4.500 ± 0.045 | met |")
                .contains("| 1,000 | 0.500 ± 0.005 | – |");
    }

    @Test
    void milestonesFiveToTenGateTheirBenchmarks() {
        var activation = new Cell(ActivationBenchmark.class.getName(), "16", 10_000);
        var inactive = new Cell(ActivationBenchmark.class.getName(), "32", 10_000);
        var value = new Cell(ProvidedValueBenchmark.class.getName(), "", 10_000);
        var none = new Cell(ChangeDetectionBenchmark.class.getName(), "CHANGED_NONE", 0);
        var store = new Cell(ChangeDetectionBenchmark.class.getName(), "STORE_WRITE_TRACKED", 0);
        var tracked = new Cell(ChangeDetectionBenchmark.class.getName(), "WRITE_TRACKED_1M", 0);
        var untracked = new Cell(ChangeDetectionBenchmark.class.getName(), "WRITE_UNTRACKED_1M", 0);
        var unobserved = new Cell(ObserverBenchmark.class.getName(), "CHURN_UNOBSERVED", 0);
        var cascade = new Cell(ObserverBenchmark.class.getName(), "CASCADE", 0);
        var walk = new Cell(RelationshipBenchmark.class.getName(), "WALK_1M", 0);
        var spawn = new Cell(TemplateBenchmark.class.getName(), "SPAWN_COMMANDS", 0);
        var adds = new Cell(TemplateBenchmark.class.getName(), "SPAWN_VERSUS_ADDS", 0);
        var own = new Cell(OwnTickBenchmark.class.getName(), "", 0);

        assertThat(LibraryReport.threshold(activation)).isEqualTo(0.84);
        assertThat(LibraryReport.threshold(value)).isEqualTo(0.90);
        assertThat(LibraryReport.threshold(none)).isEqualTo(50.0);
        assertThat(LibraryReport.threshold(store)).isEqualTo(0.37);
        assertThat(LibraryReport.threshold(new Cell(ChangeDetectionBenchmark.class.getName(), "CHANGED_SPARSE", 0)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(unobserved)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(cascade)).isEqualTo(0.19);
        assertThat(LibraryReport.threshold(walk)).isEqualTo(0.33);
        assertThat(LibraryReport.threshold(new Cell(RelationshipBenchmark.class.getName(), "ITERATE_1M", 0)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(spawn)).isEqualTo(0.28);
        assertThat(LibraryReport.gated(inactive)).isEmpty();
        assertThat(LibraryReport.gated(untracked)).isEmpty();
        assertThat(LibraryReport.gated(adds)).isEmpty();
        assertThat(LibraryReport.gated(own)).extracting(Object::toString).containsExactly("ownTick / groupTick");

        var first = Map.of(
                inactive,
                Map.of("accessor", measurement(1.0e7), "emptyGroup", measurement(2.0e7)),
                tracked,
                Map.of("accessor", measurement(85), "field", measurement(10)),
                untracked,
                Map.of("accessor", measurement(100), "field", measurement(100)),
                spawn,
                Map.of("accessor", measurement(300), "field", measurement(300)),
                adds,
                Map.of("accessor", measurement(100), "field", measurement(400)));

        assertThat(LibraryReport.render(10, first, Map.of(), AARCH64))
                .startsWith("# Milestone 10: library benchmarks")
                .contains("| ActivationBenchmark at 10,000, ns per inactive system | 1.5625 | ≤ 2.00 | met |")
                .contains("| ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, accessor "
                        + "| 0.8500 | ≥ 0.18 | met |")
                .contains("- Not met: ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, field.")
                .contains("| TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, accessor | 3.0000 | ≥ 1.00 | met |")
                .contains("- Not met: TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, field.")
                .contains("| ActivationBenchmark | 32 | 10,000 | emptyGroup | 20,000,000.0 ± 200,000.0 |");
    }

    @Test
    void aCellKeepsEachWorkloadParameterForItsRerun() {
        assertThat(new Cell(QueryLookupBenchmark.class.getName(), "CONTAINS, WORLD", 100_000)
                        .workloadParameters(Set.of("operation", "setting", "entities")))
                .isEqualTo(Map.of("operation", "CONTAINS", "setting", "WORLD"));
        assertThat(COMMANDS_1.workloadParameters(Set.of("workload", "entities")))
                .isEqualTo(Map.of("workload", "ONE_PERCENT"));
        assertThat(ITERATION_10K.workloadParameters(Set.of("entities"))).isEmpty();
    }

    /// A cell's measurements, each with a 1 % error.
    private static Map<String, Measurement> cell(
            double accessor, double accessorBaseline, double field, double fieldBaseline) {
        return Map.of(
                "accessor", measurement(accessor),
                "accessorBaseline", measurement(accessorBaseline),
                "field", measurement(field),
                "fieldBaseline", measurement(fieldBaseline),
                "idiomaticBaseline", measurement(100));
    }

    private static Measurement measurement(double score) {
        return new Measurement(score, score / 100, Double.NaN);
    }
}
