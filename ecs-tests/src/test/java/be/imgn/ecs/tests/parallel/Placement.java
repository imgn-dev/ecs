package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// Systems of the shipped groups recording the threads they run on, for the group switch: two independent `@Render`
/// systems, an `@Update` system and a `@Parallel` one of `@Update`. They do nothing until a test enables them.
@Singleton
public final class Placement {

    private static final long SPIN_NANOS = 50_000;

    private final Set<Thread> render = ConcurrentHashMap.newKeySet();
    private final Set<Thread> update = ConcurrentHashMap.newKeySet();
    private final Set<Thread> spread = ConcurrentHashMap.newKeySet();
    private volatile boolean enabled;

    /// Creates the host.
    @Inject
    public Placement() {}

    /// Makes the systems record their threads.
    public void enable() {
        enabled = true;
    }

    /// Returns the threads the `@Render` systems ran on.
    ///
    /// @return the threads
    public Set<Thread> render() {
        return render;
    }

    /// Returns the threads the plain `@Update` system ran on.
    ///
    /// @return the threads
    public Set<Thread> update() {
        return update;
    }

    /// Returns the threads the `@Parallel` `@Update` system ran on.
    ///
    /// @return the threads
    public Set<Thread> spreadThreads() {
        return spread;
    }

    @Render
    void paint() {
        if (enabled) {
            render.add(Thread.currentThread());
            Spin.nanos(SPIN_NANOS);
        }
    }

    @Render
    void shade() {
        if (enabled) {
            render.add(Thread.currentThread());
            Spin.nanos(SPIN_NANOS);
        }
    }

    @Update
    void steady() {
        if (enabled) {
            update.add(Thread.currentThread());
        }
    }

    @Update
    @Parallel
    void spread(@Read Grain grain) {
        if (enabled) {
            spread.add(Thread.currentThread());
        }
    }
}
