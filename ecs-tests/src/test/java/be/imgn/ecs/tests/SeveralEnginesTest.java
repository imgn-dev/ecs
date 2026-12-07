package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.ecs.testing.TestEngine;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.modules.Stepper;
import be.imgn.ecs.tests.modules.Stepping;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;

/// Several engines in one process, one injector each, ticked from their own loop threads with their own workers,
/// share no state.
class SeveralEnginesTest {

    private static final int ENTITIES = 1_000;
    private static final int TICKS = 10_000;
    private static final int MORE = 100;
    private static final float DELTA = 1f / 64;
    private static final int WORKERS = 2;

    private static TestEngine engine(EngineConfig config) {
        return TestEngine.builder().config(config).hosts(Stepper.class).build();
    }

    private static long[] populate(World world) {
        var entities = new long[ENTITIES];
        var position = world.newValue(Position.class);
        var velocity = world.newValue(Velocity.class);
        for (var i = 0; i < ENTITIES; i++) {
            entities[i] = world.create();
            position.x(i);
            position.y(-i);
            velocity.dx(i % 7 - 3);
            velocity.dy(i % 5 - 2);
            world.add(entities[i], position);
            world.add(entities[i], velocity);
        }
        return entities;
    }

    private static float[] positions(World world, long[] entities) {
        var store = world.store(Position.class);
        var read = world.newValue(Position.class);
        var positions = new float[entities.length * 2];
        for (var i = 0; i < entities.length; i++) {
            store.read(entities[i], read);
            positions[2 * i] = read.x();
            positions[2 * i + 1] = read.y();
        }
        return positions;
    }

    // The positions one engine alone, without workers, reaches after some ticks.
    private static float[] alone(int ticks) {
        try (var test = engine(EngineConfig.defaults())) {
            var entities = populate(test.world());
            for (var i = 0; i < ticks; i++) {
                test.tick(Stepping.class, DELTA);
            }
            return positions(test.world(), entities);
        }
    }

    private static Thread loop(String name, TestEngine test, Queue<Throwable> failures) {
        return Thread.ofPlatform()
                .name(name)
                .uncaughtExceptionHandler((thread, failure) -> failures.add(failure))
                .start(() -> {
                    for (var i = 0; i < TICKS; i++) {
                        test.tick(Stepping.class, DELTA);
                    }
                });
    }

    @Test
    void twoEnginesTickedConcurrentlyEachEqualOneEngineAloneAndCloseIndependently() throws InterruptedException {
        var expected = alone(TICKS);
        var expectedLater = alone(TICKS + MORE);
        var firstWorkers = new RecordingFactory();
        var secondWorkers = new RecordingFactory();
        var first = engine(EngineConfig.defaults().workers(firstWorkers, WORKERS));
        try (var second = engine(EngineConfig.defaults().workers(secondWorkers, WORKERS))) {
            var firstEntities = populate(first.world());
            var secondEntities = populate(second.world());
            var failures = new ConcurrentLinkedQueue<Throwable>();

            var firstLoop = loop("room-0", first, failures);
            var secondLoop = loop("room-1", second, failures);
            firstLoop.join();
            secondLoop.join();

            assertThat(failures).isEmpty();
            assertThat(positions(first.world(), firstEntities)).containsExactly(expected);
            assertThat(positions(second.world(), secondEntities)).containsExactly(expected);
            assertThat(firstWorkers.threads()).hasSize(WORKERS).doesNotContainAnyElementsOf(secondWorkers.threads());
            assertThat(secondWorkers.threads()).hasSize(WORKERS);

            first.close();
            for (var thread : firstWorkers.threads()) {
                thread.join(10_000);
                assertThat(thread.isAlive()).as(thread.getName()).isFalse();
            }
            assertThatThrownBy(() -> first.tick(Stepping.class, DELTA)).isInstanceOf(IllegalStateException.class);
            for (var i = 0; i < MORE; i++) {
                second.tick(Stepping.class, DELTA);
            }

            assertThat(positions(second.world(), secondEntities)).containsExactly(expectedLater);
            assertThat(secondWorkers.threads()).allMatch(Thread::isAlive);
        } finally {
            first.close();
        }
    }
}
