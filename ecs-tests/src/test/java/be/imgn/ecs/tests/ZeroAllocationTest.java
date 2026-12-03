package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.ShieldReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Simulation;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Stamina;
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
    private static final int RECHARGED = 1_000;

    // Runs a step through the warm-up, then returns the bytes this thread allocates over the measured runs.
    private static long allocatedBytes(Runnable step) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertThat(threads.isThreadAllocatedMemorySupported()).isTrue();
        assertThat(threads.isThreadAllocatedMemoryEnabled()).isTrue();
        var first = threads.getCurrentThreadAllocatedBytes();
        var second = threads.getCurrentThreadAllocatedBytes();
        assertThat(second - first).as("allocation between two readings").isZero();
        for (var i = 0; i < WARM_UP; i++) {
            step.run();
        }
        var before = threads.getCurrentThreadAllocatedBytes();
        for (var i = 0; i < MEASURED; i++) {
            step.run();
        }
        return threads.getCurrentThreadAllocatedBytes() - before;
    }

    @Test
    void ticksAndChurnAllocateNothing() {
        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);
            var simulation = engine.systems(Simulation.class);
            var churn = new Churn(engine.world());

            var allocated = allocatedBytes(() -> {
                simulation.tick(DELTA);
                churn.run();
            });

            assertThat(allocated).isZero();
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

    // Systems loading and storing a field through a VarHandle, and adds copying values through a VarHandle and
    // MethodHandles.
    @Test
    void handlesAllocateNothing() {
        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var recharge = engine.systems(Recharge.class);
            var stamina = world.newValue(Stamina.class);
            stamina.train(5);
            stamina.current = 0;
            var shield = world.newValue(Shield.class);
            var entities = new long[RECHARGED];
            for (var i = 0; i < RECHARGED; i++) {
                entities[i] = world.create();
                world.add(entities[i], stamina);
                world.add(entities[i], shield);
            }
            // The first entity is never churned, so it shows what the ticks did.
            var next = new int[] {1};

            var allocated = allocatedBytes(() -> {
                recharge.tick(DELTA);
                var entity = entities[next[0]];
                world.remove(entity, Stamina.class);
                world.remove(entity, Shield.class);
                world.add(entity, stamina);
                world.add(entity, shield);
                next[0] = next[0] % (RECHARGED - 1) + 1;
            });

            assertThat(allocated).isZero();
            // Not vacuous: the trained maximum came through the handles, and the shield charged.
            engine.systems(Inspect.class).tick(0);
            var readings = injector.getInstance(Readings.class);
            assertThat(readings.get(entities[0], StaminaReading.class))
                    .isEqualTo(new StaminaReading(Stamina.START + 5, Stamina.START + 5));
            assertThat(readings.get(entities[0], ShieldReading.class).level()).isPositive();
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
