package be.imgn.ecs.systems;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import java.util.concurrent.atomic.AtomicInteger;

/// The host of a hand-written `@Parallel` system: what it does per entity, set by tests, and counters of its node's
/// openings and its worker instances' preparations.
public final class ParallelHost {
    private final AtomicInteger opened = new AtomicInteger();
    private final AtomicInteger prepared = new AtomicInteger();
    private final AtomicInteger instances = new AtomicInteger();
    private volatile int failAt = -1;
    private volatile boolean fires = true;
    private volatile Row row = (position, entity, delta, commands, positions, query) -> {};

    public void row(Row row) {
        this.row = row;
    }

    /// Makes the creation of the `n`th worker instance throw.
    public void failAt(int n) {
        failAt = n;
    }

    public void fires(boolean fires) {
        this.fires = fires;
    }

    public int opened() {
        return opened.get();
    }

    public int prepared() {
        return prepared.get();
    }

    void instanceCreated() {
        if (instances.incrementAndGet() == failAt) {
            throw new IllegalStateException("cannot create");
        }
    }

    boolean open() {
        opened.incrementAndGet();
        return fires;
    }

    void prepare() {
        prepared.incrementAndGet();
    }

    void step(Position position, long entity, float delta, Commands commands, PositionStore positions, Query query) {
        row.run(position, entity, delta, commands, positions, query);
    }

    /// What the system's method does for one entity.
    @FunctionalInterface
    public interface Row {
        void run(Position position, long entity, float delta, Commands commands, PositionStore positions, Query query);
    }
}
