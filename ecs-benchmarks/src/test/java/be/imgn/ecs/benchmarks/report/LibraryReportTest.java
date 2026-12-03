package be.imgn.ecs.benchmarks.report;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.benchmarks.build.EngineBuildBenchmark;
import be.imgn.ecs.benchmarks.churn.WorldChurnBenchmark;
import be.imgn.ecs.benchmarks.fieldkinds.FieldKindsBenchmark;
import be.imgn.ecs.benchmarks.fragmentation.FragmentationBenchmark;
import be.imgn.ecs.benchmarks.groupoverhead.GroupOverheadBenchmark;
import be.imgn.ecs.benchmarks.iteration.IterationBenchmark;
import be.imgn.ecs.benchmarks.report.LibraryReport.Outcome;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LibraryReportTest {

    private static final Machine AARCH64 =
            new Machine("JVM 25", "Apple silicon", 10, "Linux 7 aarch64", "OrbStack Linux VM", "NEON (128-bit)");

    private static final Cell ITERATION_10K = new Cell(IterationBenchmark.class.getName(), "", 10_000);
    private static final Cell ITERATION_100K = new Cell(IterationBenchmark.class.getName(), "", 100_000);
    private static final Cell MIXED = new Cell(FieldKindsBenchmark.class.getName(), "MIXED", 100_000);

    @Test
    void thresholdsFollowTheMilestone() {
        assertThat(LibraryReport.threshold(ITERATION_10K)).isEqualTo(0.90);
        assertThat(LibraryReport.threshold(ITERATION_100K)).isEqualTo(0.95);
        assertThat(LibraryReport.threshold(new Cell(FragmentationBenchmark.class.getName(), "", 1_000_000)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(new Cell(GroupOverheadBenchmark.class.getName(), "", 100)))
                .isEqualTo(0.90);
        assertThat(LibraryReport.threshold(MIXED)).isEqualTo(0.95);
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

        var report = LibraryReport.render(first, reruns, AARCH64);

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
