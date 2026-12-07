package be.imgn.ecs.tests.values;

import be.imgn.ecs.Interval;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// Reads values provided in other groups or by a standalone system; one system requires the reference value outright,
/// and one does so on an interval.
@Singleton
public final class Probes {

    private final Reading reading = new Reading();
    private int intervalRuns;

    /// Creates the host.
    @Inject
    public Probes() {}

    /// Returns what the systems read.
    ///
    /// @return the reading
    public Reading reading() {
        return reading;
    }

    /// Returns how many times the interval system ran.
    ///
    /// @return the count
    public int intervalRuns() {
        return intervalRuns;
    }

    @Probe
    void sampleNumbers(@Tiny byte tiny, @Small short small, @Count int count, @Big long big, @Ratio double ratio) {
        reading.numbers(tiny, small, count, big, ratio);
    }

    @Probe
    void sampleOthers(
            @Flag boolean flag,
            @Letter char letter,
            @Forecast @Nullable Weather weather,
            @ActiveCamera @Nullable Camera camera,
            @RenderAlpha float alpha) {
        reading.others(flag, letter, weather);
        reading.view(alpha, camera);
    }

    @Insist
    void insist(@Forecast Weather weather) {
        reading.weatherAlone(weather);
    }

    @Rarely
    @Interval(1f)
    void sometimes(@Forecast Weather weather) {
        reading.weatherAlone(weather);
        intervalRuns++;
    }
}
