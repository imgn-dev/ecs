package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// A `@Parallel` system of `@Fanout` recording each row it visits and the thread it ran on, and creating an entity
/// per row when asked.
@Singleton
public final class Visits {

    private final List<Long> visited = Collections.synchronizedList(new ArrayList<>());
    private final Set<Thread> threads = ConcurrentHashMap.newKeySet();
    private volatile boolean recording;
    private volatile boolean creating;

    /// Creates the host.
    @Inject
    public Visits() {}

    /// Makes the system record its rows and threads.
    ///
    /// @param creating whether it also creates an entity per row
    public void record(boolean creating) {
        this.creating = creating;
        recording = true;
    }

    /// Returns the entities visited, in visiting order.
    ///
    /// @return a copy of the visited entities
    public List<Long> visited() {
        synchronized (visited) {
            return List.copyOf(visited);
        }
    }

    /// Returns the threads the system ran on.
    ///
    /// @return the threads
    public Set<Thread> threads() {
        return threads;
    }

    @Fanout
    @Parallel
    void visit(@Read Grain grain, @EntityId long entity, Commands commands) {
        if (recording) {
            visited.add(entity);
            threads.add(Thread.currentThread());
            if (creating) {
                commands.create();
            }
        }
    }
}
