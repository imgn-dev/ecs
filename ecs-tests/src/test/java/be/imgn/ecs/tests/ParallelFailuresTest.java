package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.Audit;
import be.imgn.ecs.tests.parallel.Faulting;
import be.imgn.ecs.tests.parallel.Faults;
import be.imgn.ecs.tests.parallel.components.Fuse;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Heat;
import be.imgn.ecs.tests.parallel.components.Speed;
import be.imgn.inject.Injector;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Failures on workers (Milestone 11): a system, a chunk, two systems at once, an `Error` and an observer released at
/// a `@Flush` each fail the tick within a second, discard the buffers since the last flush, and leave the next tick
/// normal; Milestone 7's failed-tick cases hold in a parallel group. With 3 workers.
class ParallelFailuresTest {

    private static final long SECOND_NANOS = 1_000_000_000L;
    private static final int ATTEMPTS = 50;
    private static final long WAIT_MILLIS = 200;

    private final Injector injector = Injector.builder()
            .bind(EngineConfig.class, EngineConfig.defaults().workers(new RecordingFactory(), 3))
            .build();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Faulting faulting = injector.getInstance(Faulting.class);
    private final SystemGroup faults = engine.systems(Faults.class);
    private final Set<Thread> throwers = ConcurrentHashMap.newKeySet();

    @AfterEach
    void close() {
        injector.close();
    }

    private void grains(int count) {
        var grain = world.newValue(Grain.class);
        for (var i = 0; i < count; i++) {
            grain.value(i);
            world.add(world.create(), grain);
        }
    }

    // Ticks and returns what it threw, checking it took under a second and that the creator's entity was discarded.
    private Throwable failedTick() {
        var count = world.entityCount();
        var start = System.nanoTime();
        var thrown = catchThrowable(() -> faults.tick(1f));
        assertThat(System.nanoTime() - start).as("nanoseconds to fail").isLessThan(SECOND_NANOS);
        assertThat(thrown).as("the tick's failure").isNotNull();
        assertThat(world.entityCount()).as("entities after the failed tick").isEqualTo(count);
        return thrown;
    }

    private void normalTick() {
        var count = world.entityCount();
        faults.tick(1f);
        assertThat(world.entityCount()).as("entities after a normal tick").isEqualTo(count + 1);
    }

    private RuntimeException fail(String message, CountDownLatch started) {
        started.countDown();
        try {
            started.await(WAIT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return fail(message);
    }

    private RuntimeException fail(String message) {
        throwers.add(Thread.currentThread());
        return new IllegalStateException(message);
    }

    @Test
    void aThrowingSystemFailsTheTickAndItsSuccessorNeverStarts() {
        faulting.create(null, null);
        faulting.systems(
                () -> {
                    throw fail("first");
                },
                null);
        assertThat(failedTick()).hasMessage("first");
        assertThat(faulting.log()).doesNotContain("successor");
        faulting.systems(null, null);
        normalTick();
    }

    @Test
    void aThrowingChunkFailsTheTick() {
        grains(5_000);
        faulting.create(null, null);
        faulting.rows(value -> {
            if (value == 4_000) {
                throw fail("chunk");
            }
        });
        assertThat(failedTick()).hasMessage("chunk");
        faulting.rows(null);
        normalTick();
    }

    @Test
    void twoSystemsThrowingInOneTickRethrowOneAndSuppressTheOther() {
        faulting.create(null, null);
        // Each waits for the other to have started before throwing, so both fail in the tick; a tick where they did
        // not meet is run again.
        for (var attempt = 0; ; attempt++) {
            assertThat(attempt).as("attempts").isLessThan(ATTEMPTS);
            var started = new CountDownLatch(2);
            faulting.systems(
                    () -> {
                        throw fail("first", started);
                    },
                    () -> {
                        throw fail("second", started);
                    });
            var thrown = failedTick();
            if (started.getCount() == 0 && thrown.getSuppressed().length == 1) {
                var messages = new HashSet<String>();
                messages.add(thrown.getMessage());
                messages.add(thrown.getSuppressed()[0].getMessage());
                assertThat(messages).containsExactlyInAnyOrder("first", "second");
                break;
            }
        }
        assertThat(faulting.log()).doesNotContain("successor");
        faulting.systems(null, null);
        normalTick();
    }

    @Test
    void anErrorFailsTheTick() {
        faulting.create(null, null);
        faulting.systems(
                () -> {
                    throw new Fault();
                },
                null);
        assertThat(failedTick()).isInstanceOf(Fault.class);
        faulting.systems(null, null);
        normalTick();
    }

    @Test
    void anObserverThrowingAtAFlushFailsTheTick() {
        var fuse = world.template().tag(Fuse.class).build();
        faulting.create(fuse, () -> {
            throw fail("blown");
        });
        var thrown = catchThrowable(() -> faults.tick(1f));
        assertThat(thrown).hasMessage("blown");
        assertThat(faulting.log()).contains("blown");
        faulting.create(fuse, null);
        faults.tick(1f);
    }

    @Test
    void aThousandTicksWithAFailureEveryTenthOneEachReturnsAndTheOthersRunNormally() {
        grains(5_000);
        faulting.create(null, null);
        for (var tick = 1; tick <= 1_000; tick++) {
            if (tick % 10 == 0) {
                switch (tick / 10 % 3) {
                    case 0 ->
                        faulting.systems(
                                () -> {
                                    throw fail("system");
                                },
                                null);
                    case 1 ->
                        faulting.rows(value -> {
                            if (value == 3_000) {
                                throw fail("chunk");
                            }
                        });
                    default ->
                        faulting.systems(
                                () -> {
                                    throw new Fault();
                                },
                                null);
                }
                failedTick();
                faulting.systems(null, null);
                faulting.rows(null);
            } else {
                normalTick();
            }
        }
        assertThat(throwers)
                .as("a failure was thrown on a worker")
                .anyMatch(thread -> thread != Thread.currentThread());
    }

    // Milestone 7: a throwing @Added system, then a @Changed reader after it, in a parallel group. The change made
    // between ticks is seen exactly once, on the tick after the failed one.
    @Test
    void aChangeBetweenTicksIsSeenExactlyOnceAfterAFailedTick() {
        var entity = world.create();
        var speed = world.newValue(Speed.class);
        world.add(entity, speed);
        faults.tick(1f);
        var seen = faulting.changed().size();

        speed.speed(2f);
        world.store(Speed.class).write(entity, speed);
        world.add(entity, world.newValue(Heat.class));
        faulting.added(() -> {
            throw fail("added");
        });
        assertThat(catchThrowable(() -> faults.tick(1f))).hasMessage("added");
        faulting.added(null);
        faults.tick(1f);
        faults.tick(1f);

        assertThat(faulting.changed().subList(seen, faulting.changed().size())).containsExactly(entity);
    }

    // Milestone 7: a @Parallel writer of heat whose chunk throws after raising some rows. A @Changed reader ticked
    // afterwards does not skip the table and sees exactly the rows whose heat changed.
    @Test
    void aReaderAfterAThrowingParallelWriterSeesExactlyTheChangedRows() {
        var heat = world.newValue(Heat.class);
        for (var i = 0; i < 5_000; i++) {
            world.add(world.create(), heat);
        }
        var audit = engine.systems(Audit.class);
        audit.tick(1f);
        faulting.scorched().clear();

        faulting.heats(index -> {
            if (index == 2_500) {
                throw fail("scorch");
            }
        });
        assertThat(catchThrowable(() -> faults.tick(1f))).hasMessage("scorch");
        faulting.heats(null);
        audit.tick(1f);

        var changed = new HashSet<Long>();
        var store = world.store(Heat.class);
        try (var cursor = world.query(Aspect.with(Heat.class)).cursor()) {
            while (cursor.next()) {
                store.read(cursor, heat);
                if (heat.heat() != 0) {
                    changed.add(cursor.entity());
                }
            }
        }
        assertThat(changed).isNotEmpty();
        assertThat(faulting.scorched()).isEqualTo(changed);
    }

    /// An `Error` a system throws.
    private static final class Fault extends Error {
        private static final long serialVersionUID = 1L;

        Fault() {
            super("fault");
        }
    }
}
