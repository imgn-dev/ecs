package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.$PostRender$$Phase;
import be.imgn.ecs.$PostUpdate$$Phase;
import be.imgn.ecs.$PreRender$$Phase;
import be.imgn.ecs.$PreUpdate$$Phase;
import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Query;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.components.Enemy;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemAccess;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.ParallelHost;
import be.imgn.ecs.systems.ParallelSystem;
import be.imgn.ecs.systems.ScriptedSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// An engine with workers: `@Parallel` systems split into chunks, their buffers and queries, worker counts, failed
/// builds, group declarations and the closed engine.
class EngineParallelTest {

    private static final String UPDATE = Update.class.getName();
    private static final String POSITION = Position.class.getName();
    private static final String HOST = ParallelHost.class.getName();
    private static final Set<PhaseDescriptor> SHIPPED = Set.of(
            new $PreUpdate$$Phase(), new $PostUpdate$$Phase(), new $PreRender$$Phase(), new $PostRender$$Phase());

    private final WorldImpl world = Fixtures.world();
    private final ParallelHost host = new ParallelHost();
    private final RecordingFactory factory = new RecordingFactory();
    private final List<EngineImpl> engines = new ArrayList<>();

    @AfterEach
    void closeEngines() {
        engines.forEach(EngineImpl::close);
    }

    private EngineImpl engine(EngineConfig config, GeneratedSystem... systems) {
        return engine(config, Contribution.of(systems));
    }

    private EngineImpl engine(
            EngineConfig config, List<SystemInfo> infos, Function<EngineContext, GeneratedSystem[]> systems) {
        return engine(config, new Contribution(infos, systems));
    }

    private EngineImpl engine(EngineConfig config, Contribution contribution) {
        var engine = new EngineImpl(world, Set.of(contribution), SHIPPED, Set.of(), config);
        engines.add(engine);
        return engine;
    }

    private EngineImpl parallelEngine(int workers, @Nullable String group) {
        var info = parallel(new SystemInfo(HOST, "step", 0, group, POSITION));
        return engine(EngineConfig.defaults().workers(factory, workers), List.of(info), context ->
                new GeneratedSystem[] {ParallelSystem.create(info, host, context)});
    }

    private static SystemInfo parallel(SystemInfo info) {
        return info.withAccess(new SystemAccess(List.of(), List.of(POSITION), false, true, true));
    }

    // Entities with a Position, spread over three tables.
    private long[] populate(int count) {
        var entities = new long[count];
        for (var i = 0; i < count; i++) {
            var entity = world.create();
            world.add(entity, Fixtures.position(world, 0f, 0f));
            if (i % 3 == 1) {
                world.add(entity, Enemy.class);
            } else if (i % 3 == 2) {
                world.add(entity, Frozen.class);
            }
            entities[i] = entity;
        }
        return entities;
    }

    @Test
    void aParallelSystemVisitsEveryRowOnceAcrossThreads() {
        var engine = parallelEngine(3, UPDATE);
        var entities = populate(20_000);
        var threads = ConcurrentHashMap.<Thread>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> {
            position.x(position.x() + 1f);
            threads.add(Thread.currentThread());
        });
        var update = engine.systems(Update.class);
        for (var tick = 0; tick < 50; tick++) {
            update.tick(1f);
        }
        for (var entity : entities) {
            assertThat(Fixtures.x(world, entity)).isEqualTo(50f);
        }
        assertThat(threads).contains(Thread.currentThread()).hasSizeGreaterThan(1);
        assertThat(host.opened()).isEqualTo(50);
        assertThat(host.prepared()).isEqualTo(150);
    }

    @Test
    void chunksNeverCrossATableCoverEveryRowOnceAndStayFixedForARowCount() {
        var engine = parallelEngine(3, UPDATE);
        populate(30_001);
        var update = engine.systems(Update.class);
        update.tick(1f);
        var parallelNode = requireNode(engine);
        var first = parallelNode.plan();
        var covered = new HashMap<Integer, Integer>();
        for (var chunk : first) {
            assertThat(chunk[2] - chunk[1]).isBetween(1, Math.max(ParallelNode.MIN_CHUNK_ROWS, (30_001 + 15) / 16));
            assertThat(chunk[1]).isEqualTo(covered.getOrDefault(chunk[0], 0));
            covered.put(chunk[0], chunk[2]);
        }
        for (var entry : covered.entrySet()) {
            assertThat(entry.getValue())
                    .isEqualTo(world.tables().get(entry.getKey()).size());
        }
        assertThat(first.length).isLessThanOrEqualTo(4 * 4 + 3);
        update.tick(1f);
        assertThat(parallelNode.plan()).isDeepEqualTo(first);
    }

    @Test
    void noRowOpensTheNodeOnceAndPreparesNoWorkerInstance() {
        var engine = parallelEngine(3, UPDATE);
        var update = engine.systems(Update.class);
        update.tick(1f);
        assertThat(host.opened()).isOne();
        assertThat(host.prepared()).isZero();
        var entity = world.create();
        world.add(entity, Fixtures.position(world, 0f, 0f));
        world.destroy(entity);
        update.tick(1f);
        assertThat(host.opened()).isEqualTo(2);
        assertThat(host.prepared()).isZero();
        assertThat(requireNode(engine).plan()).isEmpty();
    }

    @Test
    void aNodeThatDoesNotFireOpensOnceAndRunsNoChunk() {
        var engine = parallelEngine(3, UPDATE);
        populate(5_000);
        var rows = new AtomicInteger();
        host.row((position, entity, delta, commands, positions, query) -> rows.incrementAndGet());
        host.fires(false);
        engine.systems(Update.class).tick(1f);
        assertThat(host.opened()).isOne();
        assertThat(rows).hasValue(0);
    }

    @Test
    void aChunkBufferRecordsOnlyWhileItsChunkRuns() {
        var engine = parallelEngine(3, UPDATE);
        populate(10_000);
        var kept = new AtomicReference<@Nullable Commands>();
        host.row((position, entity, delta, commands, positions, query) -> {
            commands.create();
            kept.compareAndSet(null, commands);
        });
        var update = engine.systems(Update.class);
        var before = world.entityCount();
        update.tick(1f);
        assertThat(world.entityCount()).isEqualTo(before + 10_000);
        var commands = requireNonNull(kept.get());
        assertThatThrownBy(commands::create)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Commands record only while their chunk runs");
        host.row((position, entity, delta, chunk, positions, query) -> {
            throw new IllegalStateException("chunk failed");
        });
        assertThatThrownBy(() -> update.tick(1f)).hasMessage("chunk failed");
        assertThatThrownBy(commands::create).hasMessage("Commands record only while their chunk runs");
    }

    @Test
    void aWorkerStoreReadsButRefusesWrites() {
        var engine = parallelEngine(3, UPDATE);
        populate(10_000);
        var reads = new AtomicInteger();
        var refused = new AtomicInteger();
        var stores = ConcurrentHashMap.<PositionStore>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> {
            var value = world.newValue(Position.class);
            if (positions.has(entity)) {
                positions.read(entity, value);
                reads.incrementAndGet();
            }
            try {
                positions.write(entity, value);
            } catch (IllegalStateException e) {
                refused.incrementAndGet();
            }
            stores.add(positions);
        });
        engine.systems(Update.class).tick(1f);
        assertThat(reads).hasValue(10_000);
        assertThat(refused).hasValue(10_000);
        for (var store : stores) {
            assertThatThrownBy(() -> store.write(1L, world.newValue(Position.class)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void everyBegunQueryEndsWhenTheNodeCompletesAndAfterAChunkThrew() {
        var engine = parallelEngine(3, UPDATE);
        populate(20_000);
        var queries = ConcurrentHashMap.<Query>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> {
            assertThat(query.count()).isEqualTo(20_000);
            queries.add(query);
        });
        var update = engine.systems(Update.class);
        for (var tick = 0; tick < 20; tick++) {
            update.tick(1f);
        }
        assertThat(queries).hasSizeGreaterThan(1);
        for (var query : queries) {
            assertThatThrownBy(query::count).hasMessage("A Query parameter is usable only while its system runs");
        }
        var rows = new AtomicInteger();
        host.row((position, entity, delta, commands, positions, query) -> {
            queries.add(query);
            if (rows.incrementAndGet() == 15_000) {
                throw new IllegalStateException("chunk failed");
            }
        });
        assertThatThrownBy(() -> update.tick(1f)).hasMessage("chunk failed");
        for (var query : queries) {
            assertThatThrownBy(query::count).hasMessage("A Query parameter is usable only while its system runs");
        }
    }

    @Test
    void afterWarmUpATickAllocatesNothingOnAnyParticipantUnderShiftingChurn() {
        var engine = parallelEngine(3, UPDATE);
        populate(20_000);
        var ticks = new AtomicInteger();
        // A constant volume of recordings per tick, from the first rows of each table on even ticks and the last
        // ones on odd ticks: the recording rows move from the first chunks to the last ones and back.
        host.row((position, entity, delta, commands, positions, query) -> {
            var index = (int) (entity & 0xFFFF_FFFFL);
            if (ticks.get() % 2 == 0 ? index < 2_000 : index >= 18_000) {
                commands.destroy(commands.create());
            }
        });
        var update = engine.systems(Update.class);
        for (var tick = 0; tick < 3_000; tick++) {
            ticks.incrementAndGet();
            update.tick(1f);
        }
        var clocks = new ThreadClocks();
        var participants = new ArrayList<Thread>(Arrays.asList(engine.workerThreads()));
        participants.add(Thread.currentThread());
        var empty = allocated(clocks, participants, () -> {});
        // The JVM's per-thread count is not exact under load, so a window that reads a non-zero sum is measured
        // again, up to three windows in a row, and the window with the smallest sum is kept: a tick that allocates
        // on every run allocates in every window and still fails.
        var kept = new long[participants.size()];
        var smallest = Long.MAX_VALUE;
        for (var attempt = 0; attempt < 3 && smallest != 0; attempt++) {
            var measured = allocated(clocks, participants, () -> {
                for (var tick = 0; tick < 1_000; tick++) {
                    ticks.incrementAndGet();
                    update.tick(1f);
                }
            });
            var sum = 0L;
            for (var i = 0; i < measured.length; i++) {
                measured[i] -= empty[i];
                sum += measured[i];
            }
            if (sum < smallest) {
                smallest = sum;
                kept = measured;
            }
        }
        for (var i = 0; i < participants.size(); i++) {
            assertThat(kept[i]).as("bytes allocated by %s", participants.get(i)).isZero();
        }
    }

    private static long[] allocated(ThreadClocks clocks, List<Thread> threads, Runnable work) {
        var before = new long[threads.size()];
        for (var i = 0; i < before.length; i++) {
            before[i] = clocks.allocated(threads.get(i));
        }
        work.run();
        var bytes = new long[threads.size()];
        for (var i = 0; i < bytes.length; i++) {
            bytes[i] = clocks.allocated(threads.get(i)) - before[i];
        }
        return bytes;
    }

    @Test
    void aSequentialGroupRunsItsParallelSystemOnTheWorkersAndOthersOnTheLoopThread() {
        var info = parallel(new SystemInfo(HOST, "step", 0, UPDATE, POSITION));
        var log = new ArrayList<String>();
        var plain = new SystemInfo("b.Plain", "plain", 0, UPDATE);
        var engine = engine(
                EngineConfig.defaults().workers(factory, 3).parallel(Update.class, false),
                List.of(info, plain),
                context -> new GeneratedSystem[] {
                    ParallelSystem.create(info, host, context), new ScriptedSystem(plain, log)
                });
        populate(20_000);
        var threads = ConcurrentHashMap.<Thread>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> threads.add(Thread.currentThread()));
        var update = engine.systems(Update.class);
        for (var tick = 0; tick < 50; tick++) {
            update.tick(1f);
        }
        assertThat(threads).hasSizeGreaterThan(1);
        assertThat(log).hasSize(50);
    }

    @Test
    void aParallelFlushAppliesEveryChunkBufferBeforeTheNextSystemInAParallelGroup() {
        flushBeforeTheNextSystem(EngineConfig.defaults().workers(factory, 3));
    }

    @Test
    void aParallelFlushAppliesEveryChunkBufferBeforeTheNextSystemInASequentialGroup() {
        flushBeforeTheNextSystem(EngineConfig.defaults().workers(factory, 3).parallel(Update.class, false));
    }

    private void flushBeforeTheNextSystem(EngineConfig config) {
        var info = parallel(new SystemInfo(HOST, "step", 0, UPDATE, true, POSITION));
        var seen = new ArrayList<Integer>();
        var after = new ScriptedSystem(
                new SystemInfo("z.Z", "after", 0, UPDATE).withConstraints(new OrderingConstraint(false, HOST, "step")),
                new ArrayList<>());
        after.step(() -> seen.add(world.entityCount()));
        var engine = engine(config, List.of(info, after.info()), context ->
                new GeneratedSystem[] {ParallelSystem.create(info, host, context), after});
        populate(10_000);
        host.row((position, entity, delta, commands, positions, query) -> commands.create());
        var update = engine.systems(Update.class);
        update.tick(1f);
        update.tick(1f);
        assertThat(seen).containsExactly(20_000, 30_000);
    }

    @Test
    void chunkBuffersRecordSpawnsAndGrowTheirSpawnsToTheSystemsVolume() {
        var info = parallel(new SystemInfo(HOST, "step", 0, UPDATE, POSITION));
        var engine = engine(EngineConfig.defaults().workers(factory, 3), List.of(info), context ->
                new GeneratedSystem[] {ParallelSystem.create(info, host, context)});
        populate(10_000);
        var template = world.template().with(Fixtures.health(30, 0, "")).build();
        var spawned = world.query(Aspect.with(Health.class));
        var threads = ConcurrentHashMap.<Thread>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> {
            commands.spawn(template);
            threads.add(Thread.currentThread());
        });
        var update = engine.systems(Update.class);

        update.tick(1f);
        assertThat(spawned.count()).isEqualTo(10_000);
        update.tick(1f);

        assertThat(spawned.count()).isEqualTo(20_000);
        assertThat(threads).hasSizeGreaterThan(1);
        try (var cursor = spawned.cursor()) {
            while (cursor.next()) {
                assertThat(Fixtures.points(world, cursor.entity())).isEqualTo(30);
            }
        }
    }

    @Test
    void chunkArraysAndBuffersGrowOnlyWhenTheMatchingTableCountGrows() {
        var engine = parallelEngine(3, UPDATE);
        populate(9_000);
        host.row((position, entity, delta, commands, positions, query) -> {});
        var update = engine.systems(Update.class);
        update.tick(1f);
        var node = requireNode(engine);
        var buffers = node.buffers();
        // More rows in the matching tables, and a table the system does not match: nothing grows.
        populate(9_000);
        world.add(world.create(), Enemy.class);
        update.tick(1f);
        assertThat(node.buffers()).isSameAs(buffers);
        // A new matching table: one more chunk slot, the existing buffers kept.
        var entity = world.create();
        world.add(entity, Fixtures.position(world, 0f, 0f));
        world.add(entity, Fixtures.health(1, 0, ""));
        update.tick(1f);
        assertThat(node.buffers()).hasSize(buffers.length + 1).startsWith(buffers);
    }

    @Test
    void aSequentialGroupWithoutParallelSystemsWakesNoWorker() {
        var log = new ArrayList<String>();
        var engine = engine(
                EngineConfig.defaults().workers(factory, 3).parallel(Update.class, false),
                new ScriptedSystem(new SystemInfo("b.Plain", "plain", 0, UPDATE), log));
        var tick = requireNonNull(engine.parallelTick());
        var update = engine.systems(Update.class);
        var before = tick.unparks();
        for (var i = 0; i < 100; i++) {
            update.tick(1f);
        }
        assertThat(tick.unparks()).isEqualTo(before);
        assertThat(log).hasSize(100);
    }

    @Test
    void aStandaloneParallelSystemTicksOnTheWorkers() {
        var engine = parallelEngine(3, null);
        populate(20_000);
        var threads = ConcurrentHashMap.<Thread>newKeySet();
        host.row((position, entity, delta, commands, positions, query) -> {
            position.x(position.x() + 1f);
            threads.add(Thread.currentThread());
        });
        var handle = engine.system(ParallelHost.class, "step");
        for (var tick = 0; tick < 50; tick++) {
            handle.tick(1f);
        }
        assertThat(threads).hasSizeGreaterThan(1);
    }

    @Test
    void aWorkerCountOfZeroNeverCallsTheFactory() {
        var info = parallel(new SystemInfo(HOST, "step", 0, UPDATE, POSITION));
        var engine = engine(EngineConfig.defaults().workers(factory, 0), List.of(info), context ->
                new GeneratedSystem[] {ParallelSystem.create(info, host, context)});
        assertThat(factory.threads).isEmpty();
        assertThat(engine.workerThreads()).isEmpty();
        populate(10);
        var rows = new AtomicInteger();
        host.row((position, entity, delta, commands, positions, query) -> rows.incrementAndGet());
        engine.systems(Update.class).tick(1f);
        assertThat(rows).hasValue(10);
    }

    @Test
    void theComputedCountIsOneLessThanTheAvailableProcessors() {
        var engine = engine(EngineConfig.defaults().workers(factory));
        var expected = Math.max(0, Runtime.getRuntime().availableProcessors() - 1);
        assertThat(engine.workerThreads()).hasSize(expected);
        assertThat(factory.threads).hasSize(expected);
    }

    @Test
    void aNegativeCountIsRejected() {
        assertThatThrownBy(() -> EngineConfig.defaults().workers(factory, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("count must not be negative: -1");
    }

    @Test
    void aFactoryReturningNullFailsEngineBuildAndJoinsTheStartedWorkers() {
        assertFailedBuild(new BadFactory(0, BadFactory.NULL), "returned null for worker 0");
        assertFailedBuild(new BadFactory(2, BadFactory.NULL), "returned null for worker 2");
    }

    @Test
    void aFactoryReturningAVirtualThreadFailsEngineBuild() {
        assertFailedBuild(new BadFactory(0, BadFactory.VIRTUAL), "returned a virtual thread for worker 0");
        assertFailedBuild(new BadFactory(1, BadFactory.VIRTUAL), "returned a virtual thread for worker 1");
    }

    @Test
    void aFactoryReturningAStartedThreadFailsEngineBuild() {
        assertFailedBuild(new BadFactory(0, BadFactory.STARTED), "returned a started thread for worker 0");
        assertFailedBuild(new BadFactory(2, BadFactory.STARTED), "returned a started thread for worker 2");
    }

    @Test
    void aWorkerInstanceThatCannotBeCreatedFailsEngineBuild() {
        var info = parallel(new SystemInfo(HOST, "step", 0, UPDATE, POSITION));
        var bad = new BadFactory(-1, BadFactory.NULL);
        host.failAt(2);
        assertThatThrownBy(() -> new EngineImpl(
                        world,
                        Set.of(new Contribution(
                                info, context -> new GeneratedSystem[] {ParallelSystem.create(info, host, context)})),
                        SHIPPED,
                        Set.of(),
                        EngineConfig.defaults().workers(bad, 3)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Worker 1 failed to create its instances");
        assertThat(bad.created)
                .hasSize(2)
                .allSatisfy(thread -> assertThat(thread.isAlive()).isFalse());
    }

    private void assertFailedBuild(BadFactory bad, String message) {
        assertThatThrownBy(() -> new EngineImpl(
                        world,
                        Set.of(Contribution.of()),
                        SHIPPED,
                        Set.of(),
                        EngineConfig.defaults().workers(bad, 3)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(message);
        assertThat(bad.created)
                .allSatisfy(thread -> assertThat(thread.isAlive()).isFalse());
    }

    @Test
    void systemsOfOneGroupDisagreeingOnItsDeclarationFailEngineBuild() {
        var log = new ArrayList<String>();
        var sequential = new SystemInfo("b.B", "b", 0, UPDATE)
                .withAccess(new SystemAccess(List.of(), List.of(), false, false, false));
        assertThatThrownBy(() -> engine(
                        EngineConfig.defaults(),
                        new ScriptedSystem(new SystemInfo("a.A", "a", 0, UPDATE), log),
                        new ScriptedSystem(sequential, log)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Group be.imgn.ecs.Update is declared parallel = ")
                .hasMessageContaining("a.A#a")
                .hasMessageContaining("b.B#b");
    }

    @Test
    void parallelGivenAPhaseFailsAndGivenAnUnusedAnnotationHasNoEffect() {
        var log = new ArrayList<String>();
        assertThatThrownBy(() -> engine(
                        EngineConfig.defaults().parallel(PreUpdate.class, true),
                        new ScriptedSystem(new SystemInfo("a.A", "a", 0, UPDATE), log)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("EngineConfig.parallel names be.imgn.ecs.PreUpdate, a phase of group be.imgn.ecs.Update:"
                        + " override the group's parallelism instead");
        var engine = engine(
                EngineConfig.defaults().workers(factory, 2).parallel(Test.class, false),
                new ScriptedSystem(new SystemInfo("a.A", "a", 0, UPDATE), log));
        engine.systems(Update.class).tick(1f);
        engine.systems(Render.class).tick(1f);
        assertThat(log).containsExactly("a.A#a");
    }

    @Test
    void aClosedEngineRefusesTicksAndToggles() {
        var log = new ArrayList<String>();
        var info = new SystemInfo(Object.class.getName(), "a", 0, UPDATE);
        var engine = engine(EngineConfig.defaults().workers(factory, 2), new ScriptedSystem(info, log));
        var update = engine.systems(Update.class);
        var handle = engine.system(Object.class, "a");
        update.tick(1f);
        var workers = engine.workerThreads();
        engine.close();
        engine.close();
        for (var worker : workers) {
            assertThat(worker.isAlive()).isFalse();
        }
        assertThatThrownBy(() -> update.tick(-1f)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> update.tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The engine is closed");
        assertThatThrownBy(() -> handle.tick(1f)).hasMessage("The engine is closed");
        assertThatThrownBy(handle::deactivate)
                .hasMessage("The engine is closed: its systems are no longer activated or deactivated");
        var query = world.query(Aspect.with(Position.class));
        var entity = world.create();
        world.add(entity, Fixtures.position(world, 0f, 0f));
        try (var cursor = query.cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> world.commands().deactivate(handle))
                    .hasMessage("The engine is closed: its systems are no longer activated or deactivated");
        }
        assertThat(log).containsExactly("java.lang.Object#a");
    }

    @Test
    void closingDuringATickFails() {
        var log = new ArrayList<String>();
        var holder = new AtomicReference<@Nullable EngineImpl>();
        var system = new ScriptedSystem(new SystemInfo("a.A", "a", 0, UPDATE), log);
        system.step(() -> requireNonNull(holder.get()).close());
        var engine = engine(EngineConfig.defaults().workers(factory, 2), system);
        holder.set(engine);
        assertThatThrownBy(() -> engine.systems(Update.class).tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The engine cannot be closed during a tick");
    }

    private static ParallelNode requireNode(EngineImpl engine) {
        return requireNonNull(engine.node(ParallelHost.class, "step"));
    }

    private static <T> T requireNonNull(@Nullable T value) {
        return Objects.requireNonNull(value);
    }

    /// A factory of daemon platform threads, recording them.
    private static final class RecordingFactory implements ThreadFactory {
        private final List<Thread> threads = new ArrayList<>();

        @Override
        public synchronized Thread newThread(Runnable task) {
            var thread = Thread.ofPlatform().daemon().unstarted(task);
            threads.add(thread);
            return thread;
        }
    }

    /// A factory that misbehaves at one call: `null`, a virtual thread, or a started thread.
    private static final class BadFactory implements ThreadFactory {
        static final int NULL = 0;
        static final int VIRTUAL = 1;
        static final int STARTED = 2;

        private final int at;
        private final int fault;
        private final List<Thread> created = new ArrayList<>();
        private int calls;

        BadFactory(int at, int fault) {
            this.at = at;
            this.fault = fault;
        }

        @Override
        public synchronized @Nullable Thread newThread(Runnable task) {
            if (calls++ == at) {
                return switch (fault) {
                    case NULL -> null;
                    case VIRTUAL -> Thread.ofVirtual().unstarted(task);
                    default -> Thread.ofPlatform().daemon().start(() -> {});
                };
            }
            var thread = Thread.ofPlatform().daemon().unstarted(task);
            created.add(thread);
            return thread;
        }
    }
}
