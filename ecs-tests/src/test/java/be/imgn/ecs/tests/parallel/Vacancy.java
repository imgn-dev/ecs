package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Interval;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.components.Ghost;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/// `@Parallel` nodes with no rows between systems that create an entity and systems that count them, in the parallel
/// `@Empty` and the sequential `@Hollow`: a plain node, a `@Flush` node, and a `@Flush` node whose interval never
/// fires. A test deactivates the `@Flush` node through its handle to see an inactive one.
@Singleton
public final class Vacancy {

    private final List<String> runs = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean armed;

    /// Creates the host.
    @Inject
    public Vacancy() {}

    /// Makes the creating systems create and the counting ones record.
    public void arm() {
        armed = true;
    }

    /// Returns what the counting systems recorded: their name and the entity count they saw.
    ///
    /// @return a copy of the records
    public List<String> runs() {
        synchronized (runs) {
            return List.copyOf(runs);
        }
    }

    /// Forgets the records.
    public void clear() {
        runs.clear();
    }

    @Empty
    void early(Commands commands) {
        create(commands);
    }

    @Empty
    @Parallel
    @With(Ghost.class)
    void none(@EntityId long entity) {}

    @Empty
    @Parallel
    @Flush
    @With(Ghost.class)
    void gate(@EntityId long entity) {}

    @Empty
    void after(World world) {
        count("after", world);
    }

    @Empty
    void later(Commands commands) {
        create(commands);
    }

    @Empty
    @Parallel
    @Interval(1_000f)
    @Flush
    @With(Ghost.class)
    void rare(@EntityId long entity) {}

    @Empty
    void last(World world) {
        count("last", world);
    }

    @Hollow
    void hollowEarly(Commands commands) {
        create(commands);
    }

    @Hollow
    @Parallel
    @With(Ghost.class)
    void hollowNone(@EntityId long entity) {}

    @Hollow
    @Parallel
    @Flush
    @With(Ghost.class)
    void hollowGate(@EntityId long entity) {}

    @Hollow
    void hollowAfter(World world) {
        count("after", world);
    }

    @Hollow
    void hollowLater(Commands commands) {
        create(commands);
    }

    @Hollow
    @Parallel
    @Interval(1_000f)
    @Flush
    @With(Ghost.class)
    void hollowRare(@EntityId long entity) {}

    @Hollow
    void hollowLast(World world) {
        count("last", world);
    }

    private void create(Commands commands) {
        if (armed) {
            commands.create();
        }
    }

    private void count(String name, World world) {
        if (armed) {
            runs.add(name + " " + world.entityCount());
        }
    }
}
