package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.concurrent.atomic.AtomicInteger;

/// The readers of [Beat]: one in `@Fanout`, after the provider and after [Adagio], checking it reads the beat just
/// provided and counting when it runs on another thread than the provider; and one in `@Concurrent`, reading the
/// beat of the last `@Fanout` tick.
@Singleton
public final class Coda {

    private final Beats beats;
    private final AtomicInteger stale = new AtomicInteger();
    private final AtomicInteger acrossThreads = new AtomicInteger();
    private volatile int echoed;

    /// Creates the host.
    ///
    /// @param beats the provider
    @Inject
    public Coda(Beats beats) {
        this.beats = beats;
    }

    /// Returns how many times the `@Fanout` reader saw another value than the last one provided.
    ///
    /// @return the count
    public int stale() {
        return stale.get();
    }

    /// Returns how many times the `@Fanout` reader ran on another thread than the provider.
    ///
    /// @return the count
    public int acrossThreads() {
        return acrossThreads.get();
    }

    /// Returns the beat the `@Concurrent` reader read last.
    ///
    /// @return the beat
    public int echoed() {
        return echoed;
    }

    @Fanout
    @Reads(Adagio.class)
    void listen(@Beat int beat) {
        if (beats.beating()) {
            if (beat != beats.provided()) {
                stale.incrementAndGet();
            }
            if (beats.provider() != Thread.currentThread()) {
                acrossThreads.incrementAndGet();
            }
        }
    }

    @Concurrent
    @Reads({})
    void echo(@Beat int beat) {
        echoed = beat;
    }
}
