package be.imgn.ecs.benchmarks.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

class RatioTest {

    @Test
    void ratioOfScoresCombinesRelativeErrorsInQuadrature() {
        var ratio = Ratio.of(new Measurement(200, 6, 0), new Measurement(100, 4, 0));

        assertThat(ratio.value()).isEqualTo(2.0);
        assertThat(ratio.relativeError()).isCloseTo(0.05, within(1e-12));
        assertThat(ratio.low()).isCloseTo(1.9, within(1e-12));
        assertThat(ratio.high()).isCloseTo(2.1, within(1e-12));
    }

    @Test
    void weightedGeometricMeanNormalizesWeights() {
        var mean = Ratio.weightedGeometricMean(List.of(new Ratio(2, 0.1), new Ratio(0.5, 0.2)), List.of(3.0, 1.0));

        assertThat(mean.value()).isCloseTo(Math.pow(2, 0.75) * Math.pow(0.5, 0.25), within(1e-12));
        assertThat(mean.relativeError()).isCloseTo(Math.hypot(0.75 * 0.1, 0.25 * 0.2), within(1e-12));
    }

    @Test
    void intervalSidesOfOne() {
        assertThat(new Ratio(1.1, 0.05).above(1)).isTrue();
        assertThat(new Ratio(1.04, 0.05).above(1)).isFalse();
        assertThat(new Ratio(1.04, 0.05).below(1)).isFalse();
        assertThat(new Ratio(0.9, 0.05).below(1)).isTrue();
    }
}
