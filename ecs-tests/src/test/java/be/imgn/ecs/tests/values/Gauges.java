package be.imgn.ecs.tests.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Provides a value of every primitive kind but `float`, and a reference, from what the tests set. Its name sorts after
/// `Dials`, so only provider edges run it first.
@Singleton
public final class Gauges {

    /// The default weather.
    public static final Weather CLEAR = new Weather("clear");

    private final Reading values = new Reading();
    private Weather weather = CLEAR;

    /// Creates the host.
    @Inject
    public Gauges() {}

    /// Returns the primitive values to provide, for the tests to set.
    ///
    /// @return the values
    public Reading values() {
        return values;
    }

    /// Sets the weather to provide.
    ///
    /// @param weather the weather; `null` only to break the provider's contract
    public void weather(Weather weather) {
        this.weather = weather;
    }

    @Measure
    @Flag
    boolean flag() {
        return values.flag();
    }

    @Measure
    @Tiny
    byte tiny() {
        return values.tiny();
    }

    @Measure
    @Small
    short small() {
        return values.small();
    }

    @Measure
    @Letter
    char letter() {
        return values.letter();
    }

    @Measure
    @Count
    int count() {
        return values.count();
    }

    @Measure
    @Big
    long big() {
        return values.big();
    }

    @Measure
    @Ratio
    double ratio() {
        return values.ratio();
    }

    @Measure
    @Forecast
    Weather forecast() {
        return weather;
    }
}
