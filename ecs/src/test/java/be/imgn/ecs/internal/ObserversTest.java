package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.position;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthStore;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.EventBatch;
import be.imgn.ecs.spi.GeneratedObserver;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.LayoutUse;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.ObserverEvent;
import be.imgn.ecs.spi.ObserverInfo;
import be.imgn.ecs.spi.Stamps;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.spi.ValueDescriptor;
import be.imgn.ecs.spi.ValueUse;
import be.imgn.ecs.systems.Simulation;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/// Observers: rounds, event order, capture, deduplication, passes, the guard, failures and change detection, with
/// hand-written observers in the generated shape.
class ObserversTest {

    private static final String HOST = Host.class.getName();
    private static final String HEALTH = Health.class.getName();
    private static final String POSITION = Position.class.getName();
    private static final String SIMULATION = Simulation.class.getName();
    private static final int CLAMP_PERIOD = 1 << 30;
    private static final int CLAMP_AGE = 1 << 29;
    // Health is the fixture world's third descriptor.
    private static final int HEALTH_ID = 2;

    private final WorldImpl world = Fixtures.world();
    private final int healthId = id(world, Health.class);
    private final int positionId = id(world, Position.class);
    private final List<String> log = new ArrayList<>();
    private final List<Recorder> recorders = new ArrayList<>();
    private @Nullable Driver driver;
    private int nextIndex;

    // --- Fixtures ---

    private ObserverInfo info(String method, ObserverEvent event, @Nullable String observed, String... components) {
        return new ObserverInfo(HOST, method, nextIndex++, event, observed, components);
    }

    private Recorder recorder(ObserverInfo info) {
        var recorder = new Recorder(info, log);
        recorders.add(recorder);
        return recorder;
    }

    /// Builds an engine of observers, and of a driver system whose run gets its Commands and stores.
    private EngineImpl engine(List<ObserverInfo> observed, Function<EngineContext, GeneratedObserver[]> observers) {
        var info = new SystemInfo(HOST, "drive", nextIndex++, SIMULATION);
        var members = new ArrayList<MemberInfo>(observed);
        members.add(info);
        var contribution = new Hosted(
                members,
                context -> {
                    var commands = context.commands(info);
                    var created = new Driver(info, commands, context, healthId, positionId);
                    driver = created;
                    return new GeneratedSystem[] {created};
                },
                observers);
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    private EngineImpl engine(ObserverInfo... infos) {
        return engine(List.of(infos), context -> {
            var created = new GeneratedObserver[infos.length];
            for (var i = 0; i < infos.length; i++) {
                created[i] = recorder(infos[i]);
            }
            return created;
        });
    }

    private Driver driver() {
        return requireNonNull(driver);
    }

    /// Ticks the driver once, running a step with its Commands; its buffer is flushed at the end of the tick.
    private void tick(EngineImpl engine, Step step) {
        driver().step(step);
        engine.systems(Simulation.class).tick(1f);
    }

    private long withHealth(int points) {
        var entity = world.create();
        world.add(entity, health(points, 0, ""));
        return entity;
    }

    private long withBoth(int points) {
        var entity = withHealth(points);
        world.add(entity, position(world, 1f, 2f));
        return entity;
    }

    // --- Rounds between ticks ---

    @Test
    void anAddBetweenTicksDispatchesBeforeTheCallReturnsWithTheCurrentValues() {
        engine(info("added", ObserverEvent.ADD, HEALTH, HEALTH));
        var entity = world.create();

        world.add(entity, health(7, 0, ""));

        assertThat(log).containsExactly("added:" + entity);
        assertThat(recorders.getFirst().points()).containsExactly(7);
    }

    @Test
    void anOverwriteAndAValueWriteFireNothing() {
        engine(info("added", ObserverEvent.ADD, HEALTH, HEALTH));
        var entity = withHealth(1);
        log.clear();

        world.add(entity, health(2, 0, ""));
        world.store(Health.class).write(entity, health(3, 0, ""));

        assertThat(log).isEmpty();
    }

    @Test
    void immediateStoreCallsAreRoundsOfTheirOwn() {
        engine(info("added", ObserverEvent.ADD, HEALTH, HEALTH), info("lost", ObserverEvent.REMOVE, HEALTH));
        var entity = world.create();
        var store = world.store(Health.class);

        store.add(entity, health(4, 0, ""));
        assertThat(log).containsExactly("added:" + entity);
        store.remove(entity);

        assertThat(log).containsExactly("added:" + entity, "lost:" + entity);
    }

    @Test
    void changesBeforeEngineBuildFireNothing() {
        var entity = withHealth(1);

        engine(info("added", ObserverEvent.ADD, HEALTH, HEALTH), info("created", ObserverEvent.CREATE, null));

        assertThat(log).isEmpty();
        world.remove(entity, Health.class);
        assertThat(log).isEmpty();
    }

    // --- Removal capture ---

    @Test
    void aRemovalObserverSeesTheCapturedValuesInASideTable() {
        engine(info("lost", ObserverEvent.REMOVE, HEALTH, HEALTH).withCaptured(new String[] {HEALTH}));
        var entity = withBoth(9);
        var source = world.tableOf(entity);

        world.remove(entity, Health.class);

        var recorder = recorders.getFirst();
        assertThat(recorder.points()).containsExactly(9);
        assertThat(recorder.sources()).containsExactly(source);
        assertThat(recorder.tables().getFirst()).isNotSameAs(source);
        assertThat(world.has(entity, Health.class)).isFalse();
    }

    @Test
    void aCaptureCopiesExactlyTheCapturedComponents() {
        var engine = engine(info("lost", ObserverEvent.REMOVE, HEALTH, HEALTH).withCaptured(new String[] {HEALTH}));
        withBoth(1);

        var side = requireNonNull(requireNonNull(world.observers()).sideTable(healthId));

        assertThat(side.contains(healthId)).isTrue();
        assertThat(side.contains(positionId)).isFalse();
        assertThat(engine).isNotNull();
    }

    @Test
    void sideTablesGrowByDoublingAndKeepTheirCapacity() {
        var engine = engine(info("died", ObserverEvent.DESTROY, null, HEALTH).withCaptured(new String[] {HEALTH}));
        var entities = new long[40];
        for (var i = 0; i < entities.length; i++) {
            entities[i] = withHealth(i);
        }

        tick(engine, (commands, health, position) -> {
            for (var entity : entities) {
                commands.destroy(entity);
            }
        });

        var side = requireNonNull(requireNonNull(world.observers()).sideTable(-1));
        assertThat(recorders.getFirst().points())
                .hasSize(40)
                .startsWith(0, 1, 2)
                .endsWith(39);
        assertThat(side.size()).isZero();
        assertThat(side.capacity()).isEqualTo(64);
    }

    @Test
    void aCaptureCopiesTheStampsOfTrackedComponents() {
        engine(info("lost", ObserverEvent.REMOVE, HEALTH, HEALTH)
                .withChanges(new String[] {HEALTH}, new String[0])
                .withCaptured(new String[] {HEALTH}));
        var entity = withHealth(1);
        var source = world.tableOf(entity);
        var stamp = requireNonNull(source.changedStamps(healthId))[world.rowOf(entity)];

        world.remove(entity, Health.class);

        var recorder = recorders.getFirst();
        var side = recorder.tables().getFirst();
        assertThat(requireNonNull(side.changedStamps(healthId))[recorder.rows().getFirst()])
                .isEqualTo(stamp);
    }

    @Test
    void aRemovalBatchMixesEntitiesCapturedFromSeveralTables() {
        var engine = engine(info("died", ObserverEvent.DESTROY, null, HEALTH).withCaptured(new String[] {HEALTH}));
        var a = withHealth(1);
        var b = withBoth(2);

        tick(engine, (commands, health, position) -> {
            commands.destroy(a);
            commands.destroy(b);
        });

        var recorder = recorders.getFirst();
        assertThat(recorder.points()).containsExactly(1, 2);
        assertThat(recorder.sources().get(0)).isNotSameAs(recorder.sources().get(1));
        assertThat(recorder.tables().get(0)).isSameAs(recorder.tables().get(1));
    }

    // --- Event order and deduplication ---

    @Test
    void aDestroyFiresTheRemovalOfEachObservedComponentThenTheDestruction() {
        engine(
                info("lostHealth", ObserverEvent.REMOVE, HEALTH),
                info("lostPosition", ObserverEvent.REMOVE, POSITION),
                info("died", ObserverEvent.DESTROY, null));
        var entity = withBoth(1);
        recorders.forEach(recorder ->
                recorder.action((observer, batch, i, start) -> log.add("alive:" + world.isAlive(batch.entity(i)))));

        world.destroy(entity);

        assertThat(log)
                .containsExactly(
                        "lostHealth:" + entity,
                        "alive:false",
                        "lostPosition:" + entity,
                        "alive:false",
                        "died:" + entity,
                        "alive:false");
    }

    @Test
    void aRoundDispatchesRemovalsDestructionsCreationsThenAdditions() {
        var engine = engine(
                info("added", ObserverEvent.ADD, HEALTH),
                info("created", ObserverEvent.CREATE, null),
                info("died", ObserverEvent.DESTROY, null),
                info("lost", ObserverEvent.REMOVE, POSITION));
        var losing = withBoth(1);
        var dying = world.create();
        var gaining = world.create();
        log.clear();

        tick(engine, (commands, health, position) -> {
            var created = commands.create();
            health.add(commands, gaining, health(1, 0, ""));
            commands.destroy(dying);
            position.remove(commands, losing);
            log.add("recorded:" + created);
        });

        assertThat(log).hasSize(5);
        assertThat(log.get(1)).isEqualTo("lost:" + losing);
        assertThat(log.get(2)).isEqualTo("died:" + dying);
        assertThat(log.get(3)).startsWith("created:");
        assertThat(log.get(4)).isEqualTo("added:" + gaining);
    }

    @Test
    void addThenRemoveInOneRoundFiresOnlyTheRemovalWithTheValueAtThatRemoval() {
        var engine = engine(
                info("added", ObserverEvent.ADD, HEALTH, HEALTH),
                info("lost", ObserverEvent.REMOVE, HEALTH, HEALTH).withCaptured(new String[] {HEALTH}));
        var entity = world.create();

        tick(engine, (commands, health, position) -> {
            health.add(commands, entity, health(5, 0, ""));
            health.remove(commands, entity);
        });

        assertThat(log).containsExactly("lost:" + entity);
        assertThat(recorders.get(1).points()).containsExactly(5);
    }

    @Test
    void removeThenAddFiresBothRemovalFirst() {
        var engine = engine(
                info("added", ObserverEvent.ADD, HEALTH, HEALTH),
                info("lost", ObserverEvent.REMOVE, HEALTH, HEALTH).withCaptured(new String[] {HEALTH}));
        var entity = withHealth(1);
        log.clear();

        tick(engine, (commands, health, position) -> {
            health.remove(commands, entity);
            health.add(commands, entity, health(2, 0, ""));
        });

        assertThat(log).containsExactly("lost:" + entity, "added:" + entity);
        assertThat(recorders.get(1).points()).containsExactly(1);
        assertThat(recorders.get(0).points()).containsExactly(1, 2);
    }

    @Test
    void additionsAreDeduplicatedPerEntityComponentAndRound() {
        var engine = engine(info("health", ObserverEvent.ADD, HEALTH), info("position", ObserverEvent.ADD, POSITION));
        var entity = world.create();

        tick(engine, (commands, health, position) -> {
            health.add(commands, entity, health(1, 0, ""));
            health.remove(commands, entity);
            health.add(commands, entity, health(2, 0, ""));
            position.add(commands, entity, position(world, 0f, 0f));
        });

        assertThat(log).containsExactly("health:" + entity, "position:" + entity);
    }

    @Test
    void aReusedEntityIndexWithinARoundIsAnotherEntity() {
        var engine = engine(info("health", ObserverEvent.ADD, HEALTH));
        var first = world.create();
        var created = new ArrayList<Long>();

        tick(engine, (commands, health, position) -> {
            health.add(commands, first, health(1, 0, ""));
            commands.destroy(first);
            var second = commands.create();
            health.add(commands, second, health(2, 0, ""));
            created.add(second);
        });

        // The destroyed entity is skipped; its index's next entity is not taken for it.
        assertThat(log).hasSize(1).first().asString().startsWith("health:").doesNotEndWith(":" + first);
        assertThat(created).hasSize(1);
    }

    @Test
    void creationsAreDispatchedOnceWithEveryCreatedEntityAndFilterByTheRound() {
        var engine = engine(
                info("created", ObserverEvent.CREATE, null),
                info("createdWithHealth", ObserverEvent.CREATE, null, HEALTH));

        tick(engine, (commands, health, position) -> {
            var a = commands.create();
            commands.create();
            health.add(commands, a, health(1, 0, ""));
        });
        world.create();

        assertThat(recorders.get(0).dispatches()).isEqualTo(2);
        assertThat(recorders.get(0).entities()).hasSize(3);
        assertThat(recorders.get(1).entities()).hasSize(1);
    }

    @Test
    void anEntityDestroyedInItsRoundIsSkippedByAdditionsAndCreations() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH), info("created", ObserverEvent.CREATE, null));

        tick(engine, (commands, health, position) -> {
            var entity = commands.create();
            health.add(commands, entity, health(1, 0, ""));
            commands.destroy(entity);
        });

        assertThat(log).isEmpty();
        assertThat(recorders)
                .allSatisfy(recorder -> assertThat(recorder.dispatches()).isZero());
    }

    @Test
    void oneDispatchPerObserverPerRoundWhateverTheEntityCount() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH));
        var entities = new long[100];
        for (var i = 0; i < entities.length; i++) {
            entities[i] = world.create();
        }

        tick(engine, (commands, health, position) -> {
            for (var entity : entities) {
                health.add(commands, entity, health(1, 0, ""));
            }
        });

        assertThat(recorders.getFirst().dispatches()).isEqualTo(1);
        assertThat(recorders.getFirst().entities()).hasSize(100);
    }

    @Test
    void anObserverMatchesTablesByItsAspect() {
        engine(info("enemies", ObserverEvent.ADD, HEALTH)
                .withAspect(new String[] {HEALTH, POSITION}, new String[0], new String[0]));
        var plain = world.create();
        var placed = world.create();
        world.add(placed, position(world, 0f, 0f));

        world.add(plain, health(1, 0, ""));
        world.add(placed, health(1, 0, ""));

        assertThat(log).containsExactly("enemies:" + placed);
        assertThat(recorders.getFirst().dispatches()).isEqualTo(2);
    }

    // --- Passes ---

    @Test
    void observerBuffersApplyInPassesBeforeTheCallReturns() {
        var commands = new ArrayList<Commands>();
        var info = info("spawn", ObserverEvent.CREATE, null);
        engine(List.of(info), context -> {
            commands.add(context.commands(info));
            var recorder = recorder(info);
            recorder.action((observer, batch, i, start) -> {
                if (recorder.entities().size() < 3) {
                    commands.getFirst().create();
                }
            });
            return new GeneratedObserver[] {recorder};
        });

        world.create();

        assertThat(world.entityCount()).isEqualTo(3);
        assertThat(recorders.getFirst().dispatches()).isEqualTo(3);
    }

    @Test
    void moreThanAThousandPassesThrowNamingTheObserversAndLeaveTheWorldUsable() {
        var commands = new ArrayList<Commands>();
        var info = info("forever", ObserverEvent.CREATE, null);
        engine(List.of(info), context -> {
            commands.add(context.commands(info));
            var recorder = recorder(info);
            recorder.action((observer, batch, i, start) -> commands.getFirst().create());
            return new GeneratedObserver[] {recorder};
        });

        assertThatThrownBy(world::create)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1000 passes")
                .hasMessageContaining(HOST + "#forever");

        assertThat(world.observing()).isFalse();
        recorders.getFirst().action((observer, batch, i, start) -> {});
        var count = world.entityCount();
        world.create();
        assertThat(world.entityCount()).isEqualTo(count + 1);
    }

    @Test
    void aHandleAnObserverCreatedStillResolvesInALaterPassOfTheFlush() {
        var commands = new ArrayList<Commands>();
        var handles = new ArrayList<Long>();
        var info = info("chain", ObserverEvent.CREATE, null);
        engine(List.of(info), context -> {
            commands.add(context.commands(info));
            var recorder = recorder(info);
            recorder.action((observer, batch, i, start) -> {
                var own = commands.getFirst();
                if (recorder.dispatches() == 1) {
                    handles.add(own.create());
                } else if (recorder.dispatches() == 2) {
                    own.create();
                    own.destroy(handles.getFirst());
                }
            });
            return new GeneratedObserver[] {recorder};
        });

        var root = world.create();

        // root, the first create (destroyed in the second pass by its provisional handle), the second create.
        var entities = recorders.getFirst().entities();
        assertThat(entities).hasSize(3).first().isEqualTo(root);
        assertThat(world.isAlive(entities.get(1))).isFalse();
        assertThat(world.isAlive(entities.get(2))).isTrue();
    }

    @Test
    void drainEmptiesABufferButKeepsItsRange() {
        var buffer = CommandBuffer.newBuffer(world);
        buffer.recording(true);
        var first = buffer.create();
        buffer.apply();
        buffer.drain();
        assertThat(buffer.size()).isZero();

        buffer.destroy(first);
        buffer.create();
        buffer.apply();
        buffer.reset();

        assertThat(world.entityCount()).isEqualTo(1);
    }

    // --- Recording flags, the guard and failures ---

    @Test
    void anObserverBufferRecordsOnlyDuringItsDispatch() {
        var commands = new ArrayList<Commands>();
        var info = info("added", ObserverEvent.ADD, HEALTH);
        engine(List.of(info), context -> {
            commands.add(context.commands(info));
            return new GeneratedObserver[] {recorder(info)};
        });
        recorders.getFirst().action =
                (observer, batch, i, start) -> commands.getFirst().create();

        withHealth(1);

        assertThat(world.entityCount()).isEqualTo(2);
        assertThatThrownBy(() -> commands.getFirst().create()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theGuardRefusesStructuralAndSetupCallsFromAnObserver() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH));
        var group = engine.systems(Simulation.class);
        var store = world.store(Health.class);
        var other = world.create();
        var handle = engine.system(Host.class, "drive");
        var thrown = new ArrayList<Throwable>();
        recorders.getFirst().action((observer, batch, i, start) -> {
            List<Runnable> calls = List.of(
                    world::create,
                    () -> world.destroy(other),
                    () -> world.add(other, health(1, 0, "")),
                    () -> world.add(other, Health.class),
                    () -> world.remove(other, Health.class),
                    () -> store.add(other),
                    () -> store.remove(other),
                    world::commands,
                    () -> world.query(Aspect.with(Health.class)),
                    () -> world.store(Health.class),
                    world::trim,
                    () -> group.tick(1f),
                    () -> handle.tick(1f),
                    handle::deactivate,
                    handle::activate);
            for (var call : calls) {
                thrown.add(catchThrowable(call::run));
            }
        });

        withHealth(1);

        assertThat(thrown)
                .hasSize(15)
                .allSatisfy(throwable -> assertThat(throwable)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("observer"));
        assertThat(world.entityCount()).isEqualTo(2);
    }

    @Test
    void aTickFromAnObserverChecksTheDeltaFirst() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH));
        var group = engine.systems(Simulation.class);
        var thrown = new ArrayList<Throwable>();
        recorders.getFirst().action((observer, batch, i, start) -> thrown.add(catchThrowable(() -> group.tick(-1f))));

        withHealth(1);

        assertThat(thrown).singleElement().isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theObserverCheckComesAfterTheRunningTickAndBeforeTheOpenCursor() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH));
        var group = engine.systems(Simulation.class);
        withHealth(1);
        var query = world.query(Aspect.with(Health.class));

        try (var cursor = query.cursor()) {
            world.observerDepth(1);
            assertThatThrownBy(() -> group.tick(1f))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("observer");
            world.observerDepth(0);
            assertThat(cursor).isNotNull();
        }
        world.ticking(true);
        world.observerDepth(1);
        try {
            assertThatThrownBy(() -> group.tick(1f))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("A tick of this engine is running");
        } finally {
            world.observerDepth(0);
            world.ticking(false);
        }
    }

    @Test
    void anObserverThrowingBetweenTicksRethrowsAndLeavesTheWorldUsable() {
        var commands = new ArrayList<Commands>();
        var info = info("added", ObserverEvent.ADD, HEALTH);
        engine(List.of(info), context -> {
            commands.add(context.commands(info));
            return new GeneratedObserver[] {recorder(info)};
        });
        var failure = new IllegalStateException("boom");
        recorders.getFirst().action((observer, batch, i, start) -> {
            commands.getFirst().create();
            throw failure;
        });
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, health(1, 0, ""))).isSameAs(failure);

        assertThat(world.has(entity, Health.class)).isTrue();
        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(world.observing()).isFalse();
        recorders.getFirst().action((observer, batch, i, start) -> {});
        withHealth(2);
        assertThat(recorders.getFirst().dispatches()).isEqualTo(2);
    }

    @Test
    void anObserverThrowingInATickFailsTheTickAndDiscardsItsRound() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH), info("created", ObserverEvent.CREATE, null));
        var failure = new IllegalStateException("boom");
        recorders.getFirst().action((observer, batch, i, start) -> {
            throw failure;
        });
        var entity = world.create();

        assertThatThrownBy(() -> tick(engine, (commands, health, position) -> {
                    commands.create();
                    health.add(commands, entity, health(1, 0, ""));
                }))
                .isSameAs(failure);

        // The round was applied before its observers ran; creations, dispatched before additions, ran.
        assertThat(world.has(entity, Health.class)).isTrue();
        assertThat(recorders.get(1).dispatches()).isEqualTo(2);
        assertThat(requireNonNull(world.observers()).pending()).isFalse();
        recorders.getFirst().action((observer, batch, i, start) -> {});
        tick(engine, (commands, health, position) -> commands.create());
        assertThat(recorders.get(1).dispatches()).isEqualTo(3);
    }

    // --- Handles, values and change detection ---

    @Test
    void observersHaveNoHandle() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH));

        assertThat(engine.hasSystem(Host.class, "added")).isFalse();
        assertThatThrownBy(() -> engine.system(Host.class, "added")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anObserverConsumingAValueGetsNoScheduleEdge() {
        var provider = new SystemInfo(HOST, "provide", 0, SIMULATION);
        var values = new Values(
                List.of(new FloatSlot()),
                List.of(
                        new ValueUse(HOST, "provide", "v.Alpha", ColumnKind.FLOAT, "float", true, false),
                        new ValueUse(HOST, "consume", "v.Alpha", ColumnKind.FLOAT, "float", false, false)));

        assertThat(values.edges(List.of(provider), Set.of(HOST + "#consume"))).isEmpty();
        assertThatThrownBy(() -> values.edges(List.of(provider)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("did not create");
    }

    @Test
    void aNonWritingObserverNeitherBeginsNorEnds() {
        engine(info("added", ObserverEvent.ADD, HEALTH));
        var entity = world.create();
        var before = world.counter();

        world.add(entity, health(1, 0, ""));

        assertThat(world.counter()).isEqualTo(before);
    }

    @Test
    void aWritingObserverAdvancesTheCounterAfterItsBatchAlsoWhenItThrows() {
        engine(info("added", ObserverEvent.ADD, HEALTH));
        var recorder = recorders.getFirst();
        recorder.writes(true);
        var entity = world.create();
        var before = world.counter();

        world.add(entity, health(1, 0, ""));

        assertThat(recorder.starts()).containsExactly(before + 1);
        assertThat(world.counter()).isEqualTo(before + 2);
        recorder.action((observer, batch, i, start) -> {
            throw new IllegalStateException("boom");
        });
        var other = world.create();
        assertThatThrownBy(() -> world.add(other, health(1, 0, ""))).isInstanceOf(IllegalStateException.class);
        assertThat(world.counter()).isEqualTo(before + 4);
    }

    @Test
    void aChangeAfterAWritingBatchIsSeenByTheNextBatchNeverItsOwnWrites() {
        engine(info("added", ObserverEvent.ADD, HEALTH).withChanges(new String[0], new String[] {HEALTH}));
        var recorder = recorders.getFirst();
        recorder.writes(true);
        var first = world.create();

        world.add(first, health(1, 0, ""));
        var firstStart = recorder.starts().getLast();
        var second = world.create();
        world.add(second, health(1, 0, ""));

        var table = world.tableOf(second);
        var stamp = requireNonNull(table.addedStamps(healthId))[world.rowOf(second)];
        assertThat(recorder.sinces().getLast()).isEqualTo(firstStart);
        assertThat(Stamps.within(
                        stamp, recorder.sinces().getLast(), recorder.starts().getLast()))
                .isTrue();
    }

    @Test
    void theClampRunsAtTheStartOfARoundBetweenTicksAndCoversObservers() {
        engine(info("writer", ObserverEvent.ADD, HEALTH), info("idle", ObserverEvent.ADD, POSITION));
        recorders.forEach(recorder -> recorder.writes(true));
        withHealth(1);
        var counter = world.counter() + CLAMP_PERIOD;
        world.seedCounter(counter, world.counter());

        withHealth(2);

        var writer = recorders.get(0);
        assertThat(writer.sinces().getLast()).isEqualTo(counter - CLAMP_AGE - 1);
        var idle = recorders.get(1);
        assertThat(idle.starts()).isEmpty();
        var entity = world.create();
        world.add(entity, position(world, 0f, 0f));
        assertThat(idle.sinces().getLast()).isEqualTo(idle.starts().getLast() - Integer.MAX_VALUE);
    }

    @Test
    void theClampRaisesAnIdleObserversLastStart() {
        engine(info("writer", ObserverEvent.ADD, HEALTH), info("idle", ObserverEvent.ADD, POSITION));
        recorders.forEach(recorder -> recorder.writes(true));
        var entity = withHealth(1);
        world.add(entity, position(world, 0f, 0f));
        var counter = world.counter() + CLAMP_PERIOD;
        world.seedCounter(counter, world.counter());

        withHealth(2);
        var other = world.create();
        world.add(other, position(world, 0f, 0f));

        assertThat(recorders.get(1).sinces().getLast()).isEqualTo(counter - CLAMP_AGE - 1);
    }

    @Test
    void aTickRejectedFromAnObserverPastTheClampThresholdLeavesStampsAndTheNextAcceptedTickClamps() {
        var engine = engine(info("added", ObserverEvent.ADD, HEALTH).withChanges(new String[0], new String[] {HEALTH}));
        var group = engine.systems(Simulation.class);
        var old = withHealth(1);
        var stamp = requireNonNull(world.tableOf(old).addedStamps(healthId))[world.rowOf(old)];
        var thrown = new ArrayList<Throwable>();
        recorders.getFirst().action((observer, batch, i, start) -> {
            if (thrown.isEmpty()) {
                // Past the threshold only now, after the round's own clamp check.
                world.seedCounter(world.counter() + CLAMP_PERIOD, world.counter());
                thrown.add(catchThrowable(() -> group.tick(1f)));
            }
        });

        withHealth(2);

        assertThat(thrown).singleElement().isInstanceOf(IllegalStateException.class);
        assertThat(requireNonNull(world.tableOf(old).addedStamps(healthId))[world.rowOf(old)])
                .isEqualTo(stamp);
        group.tick(1f);
        assertThat(Stamps.newer(requireNonNull(world.tableOf(old).addedStamps(healthId))[world.rowOf(old)], stamp))
                .isTrue();
    }

    @Test
    void theWorldCommandsFlushAtTheLastCursorCloseIsARound() {
        engine(info("added", ObserverEvent.ADD, HEALTH));
        var entity = withHealth(1);
        var other = world.create();
        log.clear();
        var query = world.query(Aspect.with(Health.class));

        try (var cursor = query.cursor()) {
            world.store(Health.class).add(world.commands(), other, health(2, 0, ""));
            assertThat(cursor.next()).isTrue();
            assertThat(log).isEmpty();
        }

        assertThat(log).containsExactly("added:" + other);
        assertThat(world.isAlive(entity)).isTrue();
    }

    @Test
    void observerInfoDefaultsToTheObservedComponentAndTheParameters() {
        var added = new ObserverInfo(HOST, "added", 0, ObserverEvent.ADD, HEALTH, POSITION, HEALTH);

        assertThat(added.all()).containsExactly(HEALTH, POSITION);
        assertThat(added.components()).containsExactly(POSITION, HEALTH);
        assertThat(added.none()).isEmpty();
        assertThat(added.captured()).isEmpty();
        assertThat(added.toString()).isEqualTo(HOST + "#added");
        assertThatThrownBy(() -> new ObserverInfo(HOST, "a", 0, ObserverEvent.ADD, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ObserverInfo(HOST, "c", 0, ObserverEvent.CREATE, HEALTH))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> added.withCaptured(new String[] {HEALTH})).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void observerInfoCopiesKeepEachOther() {
        var info = new ObserverInfo(HOST, "lost", 3, ObserverEvent.REMOVE, HEALTH)
                .withCaptured(new String[] {HEALTH})
                .withChanges(new String[] {HEALTH}, new String[0])
                .withAspect(new String[] {HEALTH}, new String[] {POSITION}, new String[0]);

        assertThat(info.captured()).containsExactly(HEALTH);
        assertThat(info.changed()).containsExactly(HEALTH);
        assertThat(info.none()).containsExactly(POSITION);
        assertThat(info.declarationIndex()).isEqualTo(3);
        assertThat(info.observed()).isEqualTo(HEALTH);
        assertThat(info.event()).isEqualTo(ObserverEvent.REMOVE);
    }

    @Test
    void matchGrowsTheArrayToCoverATable() {
        var observer = new Recorder(info("added", ObserverEvent.ADD, HEALTH), log);

        observer.match(40, true);

        assertThat(observer.flags()).hasSizeGreaterThan(40);
        assertThat(observer.flags()[40]).isTrue();
        assertThatThrownBy(() -> observer.match(-1, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void eventBatchesGrowByDoublingAndKeepTheirCapacity() {
        var batch = new EventBatch();
        var table = world.tableOf(world.create());
        for (var i = 0; i < 20; i++) {
            batch.add(i, table, table, i);
        }

        batch.clear();

        assertThat(batch.size()).isZero();
        assertThat(batch.capacity()).isEqualTo(32);
    }

    // --- Test doubles ---

    static final class Host {}

    /// What an observer does for each matching entity, after logging it.
    @FunctionalInterface
    interface Action {
        void run(Recorder observer, EventBatch batch, int i, int start);
    }

    /// What the driver system does in its run.
    @FunctionalInterface
    interface Step {
        void run(Commands commands, HealthStore health, PositionStore position);
    }

    /// An observer in the generated shape: it reads its match flags once, begins and ends when it writes, and logs
    /// each matching entity with the values it reads.
    static final class Recorder extends GeneratedObserver {
        private final List<String> log;
        private final List<Long> entities = new ArrayList<>();
        private final List<Integer> points = new ArrayList<>();
        private final List<Table> sources = new ArrayList<>();
        private final List<Table> tables = new ArrayList<>();
        private final List<Integer> rows = new ArrayList<>();
        private final List<Integer> starts = new ArrayList<>();
        private final List<Integer> sinces = new ArrayList<>();
        private int dispatches;
        private boolean writes;
        private Action action = (observer, batch, i, start) -> {};

        Recorder(ObserverInfo info, List<String> log) {
            super(info, new Object());
            this.log = log;
        }

        boolean[] flags() {
            return matches();
        }

        List<Long> entities() {
            return entities;
        }

        List<Integer> points() {
            return points;
        }

        List<Table> sources() {
            return sources;
        }

        List<Table> tables() {
            return tables;
        }

        List<Integer> rows() {
            return rows;
        }

        List<Integer> starts() {
            return starts;
        }

        List<Integer> sinces() {
            return sinces;
        }

        int dispatches() {
            return dispatches;
        }

        void writes(boolean writes) {
            this.writes = writes;
        }

        void action(Action action) {
            this.action = action;
        }

        @Override
        public void dispatch(EventBatch batch) {
            dispatches++;
            var matches = matches();
            var start = 0;
            if (writes) {
                start = begin();
                starts.add(start);
                sinces.add(since());
            }
            try {
                for (var i = 0; i < batch.size(); i++) {
                    if (!matches[batch.tableId(i)]) {
                        continue;
                    }
                    var entity = batch.entity(i);
                    entities.add(entity);
                    log.add(info().method() + ":" + entity);
                    var table = batch.table(i);
                    sources.add(batch.source(i));
                    tables.add(table);
                    rows.add(batch.row(i));
                    var column = table.column(HEALTH_ID);
                    if (column >= 0 && batch.source(i).contains(HEALTH_ID)) {
                        points.add(table.ints(column + 1)[batch.row(i)]);
                    }
                    action.run(this, batch, i, start);
                }
            } finally {
                if (writes) {
                    end();
                }
            }
        }
    }

    /// A value descriptor of a float value.
    static final class FloatSlot extends ValueDescriptor {
        FloatSlot() {
            super("v.Alpha", ColumnKind.FLOAT, "float");
        }
    }

    /// A no-entity system running a test's step with its Commands and stores owned by its buffer.
    static final class Driver extends GeneratedSystem {
        private final Commands commands;
        private final HealthStore health;
        private final PositionStore position;
        private Step step = (commands, health, position) -> {};

        Driver(SystemInfo info, Commands commands, EngineContext context, int healthId, int positionId) {
            super(info, new Host());
            this.commands = commands;
            health = new HealthStore(context.stores(), healthId, false, commands);
            position = new PositionStore(context.stores(), positionId, false, commands);
        }

        void step(Step step) {
            this.step = step;
        }

        @Override
        public void run(float delta) {
            step.run(commands, health, position);
        }
    }

    /// A contribution creating whatever systems and observers a test gives it.
    static class Hosted extends SystemContribution {
        private final List<MemberInfo> members;
        private final Function<EngineContext, GeneratedSystem[]> systems;
        private final Function<EngineContext, GeneratedObserver[]> observers;

        Hosted(
                List<? extends MemberInfo> members,
                Function<EngineContext, GeneratedSystem[]> systems,
                Function<EngineContext, GeneratedObserver[]> observers) {
            this.members = List.copyOf(members);
            this.systems = systems;
            this.observers = observers;
        }

        @Override
        public Class<?> hostType() {
            return Hosted.class;
        }

        @Override
        public List<MemberInfo> members() {
            return members;
        }

        @Override
        public List<LayoutUse> layouts() {
            return List.of();
        }

        @Override
        public GeneratedSystem[] create(EngineContext context) {
            return systems.apply(context);
        }

        @Override
        public GeneratedObserver[] observers(EngineContext context) {
            return observers.apply(context);
        }
    }
}
