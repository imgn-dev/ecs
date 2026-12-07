package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Activatable;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.tests.parallel.components.Ghost;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/// Systems of `@Fanout` for handles and lifecycle: a system toggling a target through its buffer, a `@Flush`, a
/// victim after it, a hook running a script during the tick, a standalone `@Parallel` system, and an observer of
/// ghosts running a script with its buffer.
@Singleton
public final class Switchboard {

    private final AtomicInteger victims = new AtomicInteger();
    private final Set<Thread> lone = ConcurrentHashMap.newKeySet();
    private volatile @Nullable Activatable target;
    private volatile @Nullable Runnable hook;
    private volatile @Nullable Consumer<Commands> haunt;

    /// Creates the host.
    @Inject
    public Switchboard() {}

    /// Makes the toggling system deactivate a target through its buffer on its next run.
    ///
    /// @param target the system or host to deactivate
    public void deactivate(Activatable target) {
        this.target = target;
    }

    /// Sets what the hook system runs during a tick.
    ///
    /// @param hook the script, or `null`
    public void hook(@Nullable Runnable hook) {
        this.hook = hook;
    }

    /// Sets what the ghost observer runs with its buffer.
    ///
    /// @param haunt the script, or `null`
    public void haunt(@Nullable Consumer<Commands> haunt) {
        this.haunt = haunt;
    }

    /// Returns how many times the victim ran.
    ///
    /// @return the count
    public int victims() {
        return victims.get();
    }

    /// Returns the threads the standalone `@Parallel` system ran on.
    ///
    /// @return the threads
    public Set<Thread> lone() {
        return lone;
    }

    @Fanout
    void toggler(Commands commands) {
        var activatable = target;
        if (activatable != null) {
            commands.deactivate(activatable);
            target = null;
        }
    }

    @Fanout
    @Flush
    void fence() {}

    @Fanout
    void victim() {
        victims.incrementAndGet();
    }

    @Fanout
    void hooked() {
        var script = hook;
        if (script != null) {
            script.run();
        }
    }

    @Standalone
    @Parallel
    void solo(@Read Grain grain) {
        lone.add(Thread.currentThread());
    }

    @OnAdd(Ghost.class)
    void haunted(@EntityId long entity, Commands commands) {
        var script = haunt;
        if (script != null) {
            script.accept(commands);
        }
    }
}
