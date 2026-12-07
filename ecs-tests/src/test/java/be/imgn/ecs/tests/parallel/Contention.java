package be.imgn.ecs.tests.parallel;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.concurrent.atomic.AtomicInteger;

/// The state [Left] and [Right] share: when their independent heavy systems ran, and whether their systems
/// conflicting through this key ever ran at the same time.
@Singleton
public final class Contention {

    private static final long SPIN_NANOS = 500_000;

    private final AtomicInteger inside = new AtomicInteger();
    private final AtomicInteger overlaps = new AtomicInteger();
    private final AtomicInteger exclusive = new AtomicInteger();
    private volatile boolean heavy;
    private volatile long leftStart;
    private volatile long leftEnd;
    private volatile long rightStart;
    private volatile long rightEnd;

    /// Creates the state.
    @Inject
    public Contention() {}

    /// Makes the independent systems spin, or return at once.
    ///
    /// @param heavy whether they spin
    public void heavy(boolean heavy) {
        this.heavy = heavy;
    }

    /// Returns whether the independent systems overlapped in time on their last runs.
    ///
    /// @return whether they overlapped
    public boolean overlapped() {
        return leftStart < rightEnd && rightStart < leftEnd;
    }

    /// Returns how many times a conflicting system found the other one running.
    ///
    /// @return the count
    public int overlaps() {
        return overlaps.get();
    }

    /// Returns how many times the conflicting systems ran.
    ///
    /// @return the count
    public int exclusive() {
        return exclusive.get();
    }

    void left() {
        if (heavy) {
            leftStart = System.nanoTime();
            Spin.nanos(SPIN_NANOS);
            leftEnd = System.nanoTime();
        }
    }

    void right() {
        if (heavy) {
            rightStart = System.nanoTime();
            Spin.nanos(SPIN_NANOS);
            rightEnd = System.nanoTime();
        }
    }

    void enter() {
        if (inside.incrementAndGet() != 1) {
            overlaps.incrementAndGet();
        }
        exclusive.incrementAndGet();
        Thread.onSpinWait();
        inside.decrementAndGet();
    }
}
