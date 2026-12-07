package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

/// A slow system of `@Fanout`, independent of the [Beat] provider and before [Coda]'s reader, so that reader may be
/// released on another thread than the provider's.
public final class Adagio {

    private static final long SLOW_NANOS = 60_000;

    private final Beats beats;

    /// Creates the host.
    ///
    /// @param beats the provider, telling when the test runs
    @Inject
    public Adagio(Beats beats) {
        this.beats = beats;
    }

    @Fanout
    @Writes(Adagio.class)
    void slow() {
        if (beats.beating()) {
            Spin.nanos(SLOW_NANOS);
        }
    }
}
