package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.parallel.Beats;
import be.imgn.ecs.tests.parallel.Coda;
import be.imgn.ecs.tests.parallel.Concurrent;
import be.imgn.ecs.tests.parallel.Contention;
import be.imgn.ecs.tests.parallel.Empty;
import be.imgn.ecs.tests.parallel.Fanout;
import be.imgn.ecs.tests.parallel.Hollow;
import be.imgn.ecs.tests.parallel.Placement;
import be.imgn.ecs.tests.parallel.Serial;
import be.imgn.ecs.tests.parallel.Sowing;
import be.imgn.ecs.tests.parallel.Switchboard;
import be.imgn.ecs.tests.parallel.Vacancy;
import be.imgn.ecs.tests.parallel.Visits;
import be.imgn.ecs.tests.parallel.components.Ghost;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.ecs.tests.parallel.components.Shard;
import be.imgn.ecs.tests.parallel.components.Sprout;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Systems on workers (Milestone 11): concurrency observed, the group switch, no factory, `@Parallel` with
/// `@Flush`, empty, inactive and non-firing nodes, observers on workers, visibility of provided values, and handles.
/// Each test builds its own engine with 3 workers from a recording factory unless stated, so it runs the same in both
/// modes of the suite.
class ParallelSystemsTest {

    private static final int WORKERS = 3;
    private static final int MANY_ROWS = 8_192;
    private static final int SHARDS = 2_100;

    private final RecordingFactory factory = new RecordingFactory();
    private final List<Injector> injectors = new ArrayList<>();

    @AfterEach
    void close() {
        injectors.forEach(Injector::close);
    }

    private Injector injector(EngineConfig config) {
        var injector = Injector.builder().bind(EngineConfig.class, config).build();
        injectors.add(injector);
        return injector;
    }

    private Injector withWorkers() {
        return injector(EngineConfig.defaults().workers(factory, WORKERS));
    }

    static List<Long> grains(World world, int count, Class<?>... tags) {
        var grain = world.newValue(Grain.class);
        var entities = new ArrayList<Long>();
        for (var i = 0; i < count; i++) {
            var entity = world.create();
            grain.value(i);
            world.add(entity, grain);
            for (var tag : tags) {
                world.add(entity, tag);
            }
            entities.add(entity);
        }
        return entities;
    }

    @Test
    void independentSystemsOverlapAndConflictingOnesNever() {
        var injector = withWorkers();
        var group = injector.getInstance(Engine.class).systems(Concurrent.class);
        var contention = injector.getInstance(Contention.class);
        contention.heavy(true);
        var overlapped = false;
        for (var tick = 0; tick < 500 && !overlapped; tick++) {
            group.tick(1f);
            overlapped = contention.overlapped();
        }
        assertThat(overlapped).as("the independent systems overlapped in time").isTrue();

        contention.heavy(false);
        var before = contention.exclusive();
        for (var tick = 0; tick < 10_000; tick++) {
            group.tick(1f);
        }
        assertThat(contention.exclusive() - before).isEqualTo(20_000);
        assertThat(contention.overlaps()).isZero();
    }

    @Test
    void renderStaysOnTheLoopThreadUnlessSwitchedToParallel() {
        var sequential = withWorkers();
        var placement = sequential.getInstance(Placement.class);
        placement.enable();
        var render = sequential.getInstance(Engine.class).systems(Render.class);
        for (var tick = 0; tick < 200; tick++) {
            render.tick(1f);
        }
        assertThat(placement.render()).containsExactly(Thread.currentThread());

        var switched =
                injector(EngineConfig.defaults().workers(factory, WORKERS).parallel(Render.class, true));
        var elsewhere = switched.getInstance(Placement.class);
        elsewhere.enable();
        var parallelRender = switched.getInstance(Engine.class).systems(Render.class);
        for (var tick = 0; tick < 2_000 && elsewhere.render().size() < 2; tick++) {
            parallelRender.tick(1f);
        }
        assertThat(elsewhere.render()).as("render threads").hasSizeGreaterThan(1);
    }

    @Test
    void aSequentialUpdateKeepsItsSystemsOnTheLoopThreadWhileItsParallelSystemUsesTheWorkers() {
        var injector =
                injector(EngineConfig.defaults().workers(factory, WORKERS).parallel(Update.class, false));
        var engine = injector.getInstance(Engine.class);
        grains(engine.world(), MANY_ROWS);
        var placement = injector.getInstance(Placement.class);
        placement.enable();
        var update = engine.systems(Update.class);
        for (var tick = 0; tick < 500 && !onAWorker(placement.spreadThreads()); tick++) {
            update.tick(1f);
        }
        assertThat(placement.update()).containsExactly(Thread.currentThread());
        assertThat(onAWorker(placement.spreadThreads()))
                .as("the @Parallel system ran on a worker")
                .isTrue();
    }

    @Test
    void withoutAFactoryNoThreadIsStartedAndAParallelSystemRunsInRowOrderOnTheLoopThread() {
        var injector = injector(EngineConfig.defaults());
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        grains(world, 50);
        grains(world, 50, Shard.class);
        grains(world, 50, Ghost.class);
        var fanout = engine.systems(Fanout.class);
        for (var tick = 0; tick < 100; tick++) {
            fanout.tick(1f);
        }
        assertThat(threadsRunningTheEngine()).isEmpty();

        var expected = new ArrayList<Long>();
        try (var cursor = world.query(Aspect.with(Grain.class)).cursor()) {
            while (cursor.next()) {
                expected.add(cursor.entity());
            }
        }
        var visits = injector.getInstance(Visits.class);
        visits.record(true);
        var before = world.entityCount();
        fanout.tick(1f);
        assertThat(visits.visited()).containsExactlyElementsOf(expected);
        assertThat(visits.threads()).containsExactly(Thread.currentThread());
        assertThat(world.entityCount()).isEqualTo(before + expected.size());
    }

    // Threads other than this one with a frame of the library (not of the tests) on their stack.
    private static List<Thread> threadsRunningTheEngine() {
        var running = new ArrayList<Thread>();
        Thread.getAllStackTraces().forEach((thread, frames) -> {
            if (thread != Thread.currentThread()
                    && Arrays.stream(frames)
                            .anyMatch(frame -> frame.getClassName().startsWith("be.imgn.ecs.")
                                    && !frame.getClassName().startsWith("be.imgn.ecs.tests."))) {
                running.add(thread);
            }
        });
        return running;
    }

    @Test
    void aParallelFlushAppliesEveryChunkBufferBeforeTheNextSystemInAParallelGroup() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        grains(world, 3_000, Shard.class);
        var sowing = injector.getInstance(Sowing.class);
        sowing.start(world.template().tag(Sprout.class).build());
        var before = world.entityCount();

        engine.systems(Fanout.class).tick(1f);

        assertThat(sowing.reaped()).containsExactly(before + 3_000);
        assertThat(sowing.sprouts()).isEqualTo(3_000);
    }

    @Test
    void aParallelFlushAppliesEveryChunkBufferBeforeTheNextSystemInASequentialGroupWithObserversOnTheLoopThread() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        grains(world, 3_000, Shard.class);
        var sowing = injector.getInstance(Sowing.class);
        sowing.start(world.template().tag(Sprout.class).build());
        var before = world.entityCount();

        engine.systems(Serial.class).tick(1f);

        assertThat(sowing.reaped()).containsExactly(before + 3_000);
        assertThat(sowing.sprouts()).isEqualTo(3_000);
        assertThat(sowing.observerThreads()).containsExactly(Thread.currentThread());
    }

    @Test
    void observersAtAFlushOfAParallelGroupRunOnWorkersAndNeverBesideASystemOrAnotherObserver() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        // Three chunks: the thread finishing the last one releases the flush and runs its observers.
        grains(world, SHARDS, Shard.class);
        var sowing = injector.getInstance(Sowing.class);
        sowing.start(world.template().tag(Sprout.class).build());
        var fanout = engine.systems(Fanout.class);
        var ticks = 0;
        while (ticks < 300 && !onAWorker(sowing.observerThreads())) {
            fanout.tick(1f);
            ticks++;
        }
        assertThat(sowing.sprouts()).isEqualTo(ticks * SHARDS);
        assertThat(onAWorker(sowing.observerThreads()))
                .as("an observer ran on a worker")
                .isTrue();
        assertThat(sowing.clashes()).isZero();
    }

    @Test
    void emptyInactiveAndNonFiringParallelNodesReleaseTheirSuccessorsAndKeepTheirFlushesInAParallelGroup() {
        emptyNodes(withWorkers(), Empty.class, "gate");
    }

    @Test
    void emptyInactiveAndNonFiringParallelNodesReleaseTheirSuccessorsAndKeepTheirFlushesInASequentialGroup() {
        emptyNodes(withWorkers(), Hollow.class, "hollowGate");
    }

    private static void emptyNodes(
            Injector injector, Class<? extends java.lang.annotation.Annotation> group, String gate) {
        var engine = injector.getInstance(Engine.class);
        var world = engine.world();
        var vacancy = injector.getInstance(Vacancy.class);
        vacancy.arm();
        var systems = engine.systems(group);
        var base = world.entityCount();

        // No table holds a ghost yet.
        systems.tick(1f);
        assertThat(vacancy.runs()).containsExactly("after " + (base + 1), "last " + (base + 2));

        // Emptied tables: ghosts created, then destroyed.
        var ghosts = new ArrayList<Long>();
        for (var i = 0; i < 10; i++) {
            var ghost = world.create();
            world.add(ghost, Ghost.class);
            ghosts.add(ghost);
        }
        ghosts.forEach(world::destroy);
        vacancy.clear();
        systems.tick(1f);
        assertThat(vacancy.runs()).containsExactly("after " + (base + 3), "last " + (base + 4));

        // An inactive @Flush node still applies the buffers before it.
        engine.system(Vacancy.class, gate).deactivate();
        vacancy.clear();
        systems.tick(1f);
        assertThat(vacancy.runs()).containsExactly("after " + (base + 5), "last " + (base + 6));
    }

    @Test
    void aValueProvidedOnOneThreadIsReadOnAnotherInTheSameTickAndInTheNextGroup() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        injector.getInstance(Beats.class).start();
        var coda = injector.getInstance(Coda.class);
        var fanout = engine.systems(Fanout.class);
        var concurrent = engine.systems(Concurrent.class);
        for (var tick = 1; tick <= 2_000; tick++) {
            fanout.tick(1f);
            concurrent.tick(1f);
            assertThat(coda.echoed()).isEqualTo(tick);
        }
        assertThat(coda.stale()).isZero();
        assertThat(coda.acrossThreads())
                .as("the reader ran on another thread than the provider")
                .isPositive();
    }

    @Test
    void aStandaloneParallelSystemTickedThroughItsHandleUsesTheWorkers() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        grains(engine.world(), MANY_ROWS);
        var switchboard = injector.getInstance(Switchboard.class);
        var solo = engine.system(Switchboard.class, "solo");
        for (var tick = 0; tick < 500 && !onAWorker(switchboard.lone()); tick++) {
            solo.tick(1f);
        }
        assertThat(onAWorker(switchboard.lone()))
                .as("the standalone system ran on a worker")
                .isTrue();
    }

    @Test
    void activationToggledThroughCommandsInAParallelGroupAppliesAtTheFlush() {
        var injector = withWorkers();
        var engine = injector.getInstance(Engine.class);
        var switchboard = injector.getInstance(Switchboard.class);
        var fanout = engine.systems(Fanout.class);
        var victim = engine.system(Switchboard.class, "victim");
        fanout.tick(1f);
        assertThat(switchboard.victims()).isEqualTo(1);

        switchboard.deactivate(victim);
        fanout.tick(1f);
        assertThat(switchboard.victims()).isEqualTo(1);
        assertThat(victim.isActive()).isFalse();
    }

    private static boolean onAWorker(Set<Thread> threads) {
        return threads.stream().anyMatch(thread -> thread != Thread.currentThread());
    }
}
