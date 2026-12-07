package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.Chunks;
import be.imgn.ecs.tests.parallel.Handoff;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Shard;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/// Provisional handles passed through shared state between the chunks of a `@Parallel` node and between two systems
/// with no edge (Milestone 11): a handle created in a buffer applied later and used in one applied earlier fails the
/// flush without touching the live entity a stale slot would name; the reverse reaches the created entity. Runs with
/// 3 workers: the receiving side waits for the handle with a timeout, and a tick where it timed out is run again.
class ProvisionalHandlesTest {

    private static final int ROWS = 10;
    private static final int ATTEMPTS = 50;
    private static final long WAIT_MILLIS = 200;

    private final Injector injector = Injector.builder()
            .bind(EngineConfig.class, EngineConfig.defaults().workers(new RecordingFactory(), 3))
            .build();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Handoff handoff = injector.getInstance(Handoff.class);
    private final SystemGroup chunks = engine.systems(Chunks.class);
    private final BlockingQueue<Long> exchange = new LinkedBlockingQueue<>();
    private final AtomicBoolean handed = new AtomicBoolean();
    private final AtomicBoolean tried = new AtomicBoolean();
    private final AtomicBoolean used = new AtomicBoolean();
    private final List<Long> entities = new ArrayList<>();

    @BeforeEach
    void populate() {
        // Grain 0 rows in a first table, the earlier chunk; grain 1 rows with a shard in a second, the later chunk.
        var grain = world.newValue(Grain.class);
        for (var i = 0; i < 2 * ROWS; i++) {
            var entity = world.create();
            grain.value(i < ROWS ? 0 : 1);
            world.add(entity, grain);
            if (i >= ROWS) {
                world.add(entity, Shard.class);
            }
            entities.add(entity);
        }
    }

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aHandleCreatedInALaterChunkAndUsedInAnEarlierOneFailsTheFlushAndTouchesNoLiveEntity() {
        var stale = staleEntityFromALaterChunk();
        handoff.rows((grain, commands) -> {
            if (grain == 1 && handed.compareAndSet(false, true)) {
                exchange.add(commands.create());
            } else if (grain == 0 && tried.compareAndSet(false, true)) {
                destroyHanded(commands);
            }
        });
        var count = world.entityCount();
        assertThat(failedOnHandoff()).isTrue();
        assertThat(world.isAlive(stale)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(entities).allMatch(world::isAlive);
    }

    @Test
    void aHandleCreatedInAnEarlierChunkAndUsedInALaterOneReachesTheCreatedEntity() {
        var stale = staleEntityFromALaterChunk();
        handoff.rows((grain, commands) -> {
            if (grain == 0 && handed.compareAndSet(false, true)) {
                exchange.add(commands.create());
            } else if (grain == 1 && tried.compareAndSet(false, true)) {
                destroyHanded(commands);
            }
        });
        var count = world.entityCount();
        assertThat(failedOnHandoff()).isFalse();
        assertThat(world.isAlive(stale)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(entities).allMatch(world::isAlive);
    }

    @Test
    void aHandleCreatedByALaterSystemAndUsedByAnEarlierOneFailsTheFlushAndTouchesNoLiveEntity() {
        var stale = staleEntityFromBeta();
        handoff.systems(this::destroyHanded, commands -> exchange.add(commands.create()));
        var count = world.entityCount();
        assertThat(failedOnHandoff()).isTrue();
        assertThat(world.isAlive(stale)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);
    }

    @Test
    void aHandleCreatedByAnEarlierSystemAndUsedByALaterOneReachesTheCreatedEntity() {
        var stale = staleEntityFromBeta();
        handoff.systems(commands -> exchange.add(commands.create()), this::destroyHanded);
        var count = world.entityCount();
        assertThat(failedOnHandoff()).isFalse();
        assertThat(world.isAlive(stale)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);
    }

    // A tick where the later chunk creates an entity: its buffer's first slot then names a live entity.
    private long staleEntityFromALaterChunk() {
        var created = new AtomicBoolean();
        handoff.rows((grain, commands) -> {
            if (grain == 1 && created.compareAndSet(false, true)) {
                commands.create();
            }
        });
        return createdBy(() -> chunks.tick(1f));
    }

    // A tick where beta, later in the defined order, creates an entity: its buffer's first slot then names a live one.
    private long staleEntityFromBeta() {
        handoff.systems(null, Commands::create);
        var stale = createdBy(() -> chunks.tick(1f));
        handoff.systems(null, null);
        return stale;
    }

    private long createdBy(Runnable tick) {
        var before = new ArrayList<Long>();
        try (var cursor = world.query(Aspect.with(Grain.class)).cursor()) {
            while (cursor.next()) {
                before.add(cursor.entity());
            }
        }
        var count = world.entityCount();
        tick.run();
        assertThat(world.entityCount()).isEqualTo(count + 1);
        // The created entity holds no component: it is the one live entity no grain query sees.
        // A handle is the generation in the high half and the index in the low one; nothing was destroyed yet.
        var created = 0L;
        for (var index = 0; index < count + 2 && created == 0; index++) {
            for (var generation = 1; generation < 4; generation++) {
                var handle = ((long) generation << 32) | index;
                if (world.isAlive(handle) && !before.contains(handle)) {
                    created = handle;
                }
            }
        }
        assertThat(created).isNotZero();
        return created;
    }

    private void destroyHanded(Commands commands) {
        try {
            var handle = exchange.poll(WAIT_MILLIS, TimeUnit.MILLISECONDS);
            if (handle != null) {
                commands.destroy(handle);
                used.set(true);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Ticks until the receiving side got the handle; returns whether that tick failed at its flush.
    private boolean failedOnHandoff() {
        for (var attempt = 0; attempt < ATTEMPTS; attempt++) {
            handed.set(false);
            tried.set(false);
            used.set(false);
            exchange.clear();
            var failed = false;
            try {
                chunks.tick(1f);
            } catch (IllegalStateException e) {
                failed = true;
            }
            if (used.get()) {
                return failed;
            }
            assertThat(failed).as("a tick whose hand-off timed out").isFalse();
        }
        throw new AssertionError("the handle never reached the other side");
    }
}
