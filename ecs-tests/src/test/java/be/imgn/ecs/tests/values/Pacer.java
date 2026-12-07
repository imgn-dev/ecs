package be.imgn.ecs.tests.values;

import be.imgn.ecs.Interval;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// An interval provider, storing its value only on the ticks it runs, and a consumer reading it every tick.
@Singleton
public final class Pacer {

    private int beats;
    private int heard;
    private int listened;

    /// Creates the host.
    @Inject
    public Pacer() {}

    /// Returns what the consumer read on its last run.
    ///
    /// @return the value
    public int heard() {
        return heard;
    }

    /// Returns how many times the consumer ran.
    ///
    /// @return the count
    public int listened() {
        return listened;
    }

    @Tempo
    @Interval(0.5f)
    @Pace
    int beat() {
        return ++beats;
    }

    @Tempo
    void listen(@Pace int pace) {
        heard = pace;
        listened++;
    }
}
