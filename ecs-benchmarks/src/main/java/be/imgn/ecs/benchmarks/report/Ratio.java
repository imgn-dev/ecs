package be.imgn.ecs.benchmarks.report;

import java.util.List;

/**
 * A ratio of mean scores with its relative error, √((e₁/s₁)² + (e₂/s₂)²), as the milestone's harness rules define it.
 *
 * @param value the ratio
 * @param relativeError its relative error ({@code NaN} when a score has no error)
 */
record Ratio(double value, double relativeError) {

    static Ratio of(Measurement numerator, Measurement denominator) {
        return new Ratio(
                numerator.score() / denominator.score(),
                Math.hypot(numerator.relativeError(), denominator.relativeError()));
    }

    /**
     * The weighted geometric mean of ratios, with the relative error √(Σ (wᵢ·εᵢ)²); the weights are normalized to sum
     * to 1.
     */
    static Ratio weightedGeometricMean(List<Ratio> ratios, List<Double> weights) {
        var total = weights.stream().mapToDouble(Double::doubleValue).sum();
        var logarithm = 0.0;
        var squaredError = 0.0;
        for (var i = 0; i < ratios.size(); i++) {
            var weight = weights.get(i) / total;
            logarithm += weight * Math.log(ratios.get(i).value());
            squaredError += Math.pow(weight * ratios.get(i).relativeError(), 2);
        }
        return new Ratio(Math.exp(logarithm), Math.sqrt(squaredError));
    }

    double low() {
        return value * (1 - relativeError);
    }

    double high() {
        return value * (1 + relativeError);
    }

    /** Whether the whole interval lies above {@code bound}. */
    boolean above(double bound) {
        return low() > bound;
    }

    /** Whether the whole interval lies below {@code bound}. */
    boolean below(double bound) {
        return high() < bound;
    }
}
