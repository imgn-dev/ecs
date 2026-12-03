package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Target;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.inject.Injector;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

/// Ticks and between-tick churn allocate nothing once warmed up, counted exactly on this thread.
class ZeroAllocationTest {

    private static final int ENTITIES = 10_000;
    private static final int CHURN = 100;
    private static final int WARM_UP = 20_000;
    private static final int MEASURED = 2_000;
    private static final float DELTA = 1f / 60;

    @Test
    void ticksAndChurnAllocateNothing() {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var first = threads.getCurrentThreadAllocatedBytes();
        var second = threads.getCurrentThreadAllocatedBytes();
        assertThat(second - first).as("allocation between two readings").isZero();

        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);
            var simulation = engine.systems(Simulation.class);
            var churn = new Churn(engine.world());
            for (var i = 0; i < WARM_UP; i++) {
                simulation.tick(DELTA);
                churn.run();
            }

            var before = threads.getCurrentThreadAllocatedBytes();
            for (var i = 0; i < MEASURED; i++) {
                simulation.tick(DELTA);
                churn.run();
            }
            var after = threads.getCurrentThreadAllocatedBytes();

            assertThat(after - before).isZero();
            assertThat(engine.world().entityCount()).isEqualTo(ENTITIES);
            // Not vacuous: an entity created before the last tick has moved from where it was spawned.
            var slot = churn.movedSlot();
            engine.systems(Inspect.class).tick(0);
            assertThat(injector.getInstance(Readings.class)
                            .get(churn.entity(slot), PositionReading.class)
                            .x())
                    .isGreaterThan(slot);
        }
    }

    /// Entities over four tables, `move`'s and `forget`'s, and the churn between ticks: each run destroys 100
    /// entities and creates 100 in their place (recycling their indices), then moves one entity out of a table and
    /// back, all on transitions the warm-up already took.
    private static final class Churn {

        // Slot i holds an entity of kind i % 4: {Position, Velocity}, {Position, Velocity, Target}, {Target} and
        // {Position, Velocity, Sprite}, so every table keeps its size.
        private static final int KINDS = 4;
        private static final int TARGETING = 1;

        private final World world;
        private final long[] entities = new long[ENTITIES];
        private final Position position;
        private final Velocity velocity;
        private final Target target;
        private final Sprite sprite;
        private int next;

        Churn(World world) {
            this.world = world;
            position = world.newValue(Position.class);
            velocity = world.newValue(Velocity.class);
            target = world.newValue(Target.class);
            sprite = world.newValue(Sprite.class);
            velocity.dx(1);
            velocity.dy(-1);
            for (var slot = 0; slot < ENTITIES; slot++) {
                entities[slot] = spawn(slot);
            }
        }

        // The first {Position, Velocity} slot from the oldest entity on: it was spawned at x = slot before a tick.
        int movedSlot() {
            return (next + KINDS - 1) / KINDS * KINDS % ENTITIES;
        }

        long entity(int slot) {
            return entities[slot];
        }

        void run() {
            for (var i = 0; i < CHURN; i++) {
                world.destroy(entities[next]);
                entities[next] = spawn(next);
                next = (next + 1) % ENTITIES;
            }
            var moved = entities[(next / KINDS) * KINDS + TARGETING];
            world.remove(moved, Target.class);
            world.add(moved, target);
        }

        private long spawn(int slot) {
            var entity = world.create();
            // Targets point a few slots ahead: some of those entities are destroyed by later runs, which forget sees.
            target.entity = entities[(slot + KINDS + 1) % ENTITIES];
            position.x(slot);
            switch (slot % KINDS) {
                case 0 -> add(entity, position, velocity);
                case TARGETING -> {
                    add(entity, position, velocity);
                    world.add(entity, target);
                }
                case 2 -> world.add(entity, target);
                default -> {
                    add(entity, position, velocity);
                    world.add(entity, sprite);
                }
            }
            return entity;
        }

        private void add(long entity, Position position, Velocity velocity) {
            world.add(entity, position);
            world.add(entity, velocity);
        }
    }
}
