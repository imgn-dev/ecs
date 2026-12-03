package be.imgn.ecs.tests;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.Readings.HealthReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.ShieldReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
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
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/// Ticks and between-tick churn allocate nothing once warmed up, counted exactly on this thread.
class ZeroAllocationTest {

    private static final int ENTITIES = 10_000;
    private static final int CHURN = 100;
    private static final int WARM_UP = 20_000;
    private static final int MEASURED = 2_000;
    private static final float DELTA = 1f / 60;
    private static final int RECHARGED = 1_000;
    private static final int DECAYING = 10_000;
    private static final int BEACONS = 100;
    private static final int CHASERS = 1_000;
    private static final int TRIMMED_AFTER = 100;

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

    // Decay and Respawn destroy and recreate 1 % of the decaying entities per tick through Commands and stores, Chase
    // reads its targets through a @Read store, and Reinforcements' @Flush applies the group's buffers mid-tick; between
    // ticks, every beacon goes through the typed-store and world adds and removes.
    @Test
    void commandsStoresAndTagsAllocateNothing() {
        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);
            var world = engine.world();
            var simulation = engine.systems(Simulation.class);
            var population = new Population(world);
            Runnable step = () -> {
                simulation.tick(DELTA);
                population.reshape();
            };
            // Trimming after a few runs shrinks tables the workload grew, which the warm-up then grows again.
            for (var i = 0; i < TRIMMED_AFTER; i++) {
                step.run();
            }
            world.trim();

            var allocated = allocatedBytes(step);

            assertThat(allocated).isZero();
            assertThat(world.entityCount()).isEqualTo(DECAYING + BEACONS + CHASERS);
            population.assertWorked(engine, injector.getInstance(Readings.class));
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

    /// The entities of the commands workload: decaying enemies with health spread over 1–100, so 1 % of them
    /// respawn per tick; beacons with a position only, which every run reshapes between ticks; and chasers, each
    /// targeting a beacon.
    private static final class Population {

        private static final int SPREAD = 100;
        private static final float BEACON_X = 50;

        private final World world;
        private final Store<Position> positions;
        private final Store<Enemy> enemies;
        private final Store<Velocity> velocities;
        private final Position position;
        private final long[] decaying = new long[DECAYING];
        private final long[] beacons = new long[BEACONS];
        private final long[] chasers = new long[CHASERS];

        Population(World world) {
            this.world = world;
            positions = world.store(Position.class);
            enemies = world.store(Enemy.class);
            velocities = world.store(Velocity.class);
            position = world.newValue(Position.class);
            var healths = world.store(Health.class);
            var health = new Health();
            for (var i = 0; i < DECAYING; i++) {
                decaying[i] = world.create();
                health.points = 1 + i % SPREAD;
                healths.add(decaying[i], health);
                positions.add(decaying[i], position);
                enemies.add(decaying[i]);
            }
            for (var i = 0; i < BEACONS; i++) {
                beacons[i] = world.create();
                positions.add(beacons[i], place(i));
            }
            var target = new Target();
            position.x(0);
            position.y(0);
            for (var i = 0; i < CHASERS; i++) {
                chasers[i] = world.create();
                target.entity = beacons[i % BEACONS];
                positions.add(chasers[i], position);
                world.add(chasers[i], target);
            }
        }

        void reshape() {
            for (var i = 0; i < BEACONS; i++) {
                var beacon = beacons[i];
                positions.remove(beacon);
                positions.add(beacon, place(i));
                positions.add(beacon, position);
                world.add(beacon, Enemy.class);
                enemies.remove(beacon);
                velocities.add(beacon);
                velocities.remove(beacon);
                world.add(beacon, Velocity.class);
                world.remove(beacon, Velocity.class);
            }
        }

        // Not vacuous: every decaying entity was respawned as an enemy at the origin, their health is spread as it
        // started, the chasers reached their beacons, and the beacons are back to a position only.
        void assertWorked(Engine engine, Readings readings) {
            assertThat(LongStream.of(decaying)).noneMatch(world::isAlive);
            readings.clear();
            engine.systems(Inspect.class).tick(0);
            var healths = readings.all(HealthReading.class);
            assertThat(healths).hasSize(DECAYING);
            assertThat(healths.values().stream().collect(groupingBy(HealthReading::points, counting())))
                    .hasSize(SPREAD)
                    .allSatisfy((points, count) -> assertThat(count).isEqualTo(DECAYING / SPREAD));
            assertThat(healths.keySet())
                    .allMatch(entity -> world.has(entity, Enemy.class))
                    .allMatch(entity ->
                            readings.get(entity, PositionReading.class).equals(new PositionReading(0, 0)));
            for (var i = 0; i < CHASERS; i++) {
                var chaser = readings.get(chasers[i], PositionReading.class);
                assertThat(chaser.x()).isCloseTo(BEACON_X, within(0.01f));
                assertThat(chaser.y()).isCloseTo(i % BEACONS, within(0.01f));
            }
            assertThat(LongStream.of(beacons))
                    .allMatch(positions::has)
                    .noneMatch(enemies::has)
                    .noneMatch(velocities::has);
        }

        // The place of a beacon; the position value is left there, so the overwriting add writes the same values.
        private Position place(int beacon) {
            position.x(BEACON_X);
            position.y(beacon);
            return position;
        }
    }
}
