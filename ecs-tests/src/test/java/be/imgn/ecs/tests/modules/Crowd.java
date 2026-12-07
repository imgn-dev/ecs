package be.imgn.ecs.tests.modules;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Inject;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// [Stepper]'s movement as a `@Parallel` system in a group of its own, recording the threads that ran its chunks, so a
/// test can tell that an engine's workers took part.
public final class Crowd {

    private final Set<Thread> threads = ConcurrentHashMap.newKeySet();

    /// Creates the host.
    @Inject
    public Crowd() {}

    @Crowding
    @Parallel
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        threads.add(Thread.currentThread());
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    /// Returns the threads that ran this system's chunks so far.
    ///
    /// @return a copy of those threads
    public Set<Thread> threads() {
        return Set.copyOf(threads);
    }
}
