package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Template;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.components.Shard;
import be.imgn.ecs.tests.parallel.components.Sprout;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;

/// `@Parallel` systems with a `@Flush`, in the parallel `@Fanout` and the sequential `@Serial`, spawning a sprout per
/// shard row through their chunk buffers; a later system of each group counting the entities, a bystander, and an
/// observer of the sprouts recording its threads and whether anything ran beside it.
@Singleton
public final class Sowing {

    private static final long BYSTANDING_NANOS = 20_000;

    private final AtomicInteger systems = new AtomicInteger();
    private final AtomicInteger observers = new AtomicInteger();
    private final AtomicInteger clashes = new AtomicInteger();
    private final AtomicInteger sprouts = new AtomicInteger();
    private final Set<Thread> observerThreads = ConcurrentHashMap.newKeySet();
    private final List<Integer> reaped = Collections.synchronizedList(new ArrayList<>());
    private volatile @Nullable Template sprout;

    /// Creates the host.
    @Inject
    public Sowing() {}

    /// Makes the sowing systems spawn the template once per shard row, and the others record.
    ///
    /// @param sprout a template holding `Sprout`
    public void start(Template sprout) {
        this.sprout = sprout;
    }

    /// Returns the entity counts the reaping systems saw, one per run.
    ///
    /// @return a copy of the counts
    public List<Integer> reaped() {
        synchronized (reaped) {
            return List.copyOf(reaped);
        }
    }

    /// Returns the threads the sprout observer ran on.
    ///
    /// @return the threads
    public Set<Thread> observerThreads() {
        return observerThreads;
    }

    /// Returns how many sprouts the observer saw.
    ///
    /// @return the count
    public int sprouts() {
        return sprouts.get();
    }

    /// Returns how many times the observer ran beside a system of the group or another observer.
    ///
    /// @return the count
    public int clashes() {
        return clashes.get();
    }

    @Fanout
    @Parallel
    @Flush
    @With(Shard.class)
    void sow(@EntityId long entity, Commands commands) {
        spawn(commands);
    }

    @Fanout
    void reap(World world) {
        count(world);
    }

    @Fanout
    void bystander() {
        if (sprout != null) {
            systems.incrementAndGet();
            Spin.nanos(BYSTANDING_NANOS);
            systems.decrementAndGet();
        }
    }

    @Serial
    @Parallel
    @Flush
    @With(Shard.class)
    void sowSerially(@EntityId long entity, Commands commands) {
        spawn(commands);
    }

    @Serial
    void reapSerially(World world) {
        count(world);
    }

    @OnAdd(Sprout.class)
    void sprouted(@EntityId long entity) {
        if (observers.incrementAndGet() != 1 || systems.get() != 0) {
            clashes.incrementAndGet();
        }
        observerThreads.add(Thread.currentThread());
        sprouts.incrementAndGet();
        observers.decrementAndGet();
    }

    private void spawn(Commands commands) {
        var template = sprout;
        if (template != null) {
            systems.incrementAndGet();
            commands.spawn(template);
            systems.decrementAndGet();
        }
    }

    private void count(World world) {
        if (sprout != null) {
            systems.incrementAndGet();
            reaped.add(world.entityCount());
            systems.decrementAndGet();
        }
    }
}
