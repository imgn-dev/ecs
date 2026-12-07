package be.imgn.ecs.tests.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Reads `Gauges`' values in the same phase and in a later phase of its group. Its name sorts before `Gauges`, so
/// the tie-break alone would run it first.
@Singleton
public final class Dials {

    private final Reading same = new Reading();
    private final Reading later = new Reading();

    /// Creates the host.
    @Inject
    public Dials() {}

    /// Returns what the systems of the main phase read.
    ///
    /// @return the reading
    public Reading same() {
        return same;
    }

    /// Returns what the systems of the later phase read.
    ///
    /// @return the reading
    public Reading later() {
        return later;
    }

    @Measure
    void readNumbers(@Tiny byte tiny, @Small short small, @Count int count, @Big long big, @Ratio double ratio) {
        same.numbers(tiny, small, count, big, ratio);
    }

    @Measure
    void readOthers(@Flag boolean flag, @Letter char letter, @Forecast Weather weather) {
        same.others(flag, letter, weather);
    }

    @PostMeasure
    void rereadNumbers(@Tiny byte tiny, @Small short small, @Count int count, @Big long big, @Ratio double ratio) {
        later.numbers(tiny, small, count, big, ratio);
    }

    @PostMeasure
    void rereadOthers(@Flag boolean flag, @Letter char letter, @Forecast Weather weather) {
        later.others(flag, letter, weather);
    }
}
