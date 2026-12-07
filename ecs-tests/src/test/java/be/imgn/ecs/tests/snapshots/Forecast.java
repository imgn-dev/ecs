package be.imgn.ecs.tests.snapshots;

import be.imgn.inject.Inject;

/// Provides the weather.
public final class Forecast {

    /// The weather the forecast provides.
    public static final String WEATHER = "fog over the snapshot marshes";

    /// Creates the host.
    @Inject
    public Forecast() {}

    @Forecasting
    @Weather
    String weather() {
        return WEATHER;
    }
}
