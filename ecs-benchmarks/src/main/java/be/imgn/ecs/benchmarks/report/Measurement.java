package be.imgn.ecs.benchmarks.report;

import org.openjdk.jmh.results.RunResult;

/**
 * One benchmark cell's result: its score, JMH's error (the half-width of the 99.9 % confidence interval, {@code NaN}
 * with fewer than two iterations) and the allocation per operation under {@code -prof gc} ({@code NaN} without it).
 *
 * @param score the mean score
 * @param error the score's error
 * @param allocation {@code gc.alloc.rate.norm}, in bytes per operation
 */
record Measurement(double score, double error, double allocation) {

    private static final String ALLOCATION = "gc.alloc.rate.norm";

    static Measurement of(RunResult result) {
        var secondary = result.getSecondaryResults();
        var allocation = Double.NaN;
        for (var label : secondary.keySet()) {
            if (label.endsWith(ALLOCATION)) {
                allocation = secondary.get(label).getScore();
            }
        }
        return new Measurement(
                result.getPrimaryResult().getScore(), result.getPrimaryResult().getScoreError(), allocation);
    }

    double relativeError() {
        return error / score;
    }
}
