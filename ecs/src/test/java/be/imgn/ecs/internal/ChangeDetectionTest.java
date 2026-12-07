package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.position;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Query;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthImpl;
import be.imgn.ecs.components.HealthStore;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.Queries;
import be.imgn.ecs.spi.Stamps;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.Simulation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// The change counter, stamps, tracking, the clamp, change-filtered queries and the stamping rules, with
/// hand-written systems in the generated shape.
class ChangeDetectionTest {

    private static final String SIMULATION = Simulation.class.getName();
    private static final String OTHER = Other.class.getName();
    private static final String HEALTH = Health.class.getName();
    private static final String[] NONE = {};
    private static final int CLAMP_PERIOD = 1 << 30;
    private static final int CLAMP_AGE = 1 << 29;

    private final WorldImpl world = Fixtures.world();
    private final int healthId = id(world, Health.class);
    private final int positionId = id(world, Position.class);
    private final List<Probe> probes = new ArrayList<>();

    private int nextIndex;

    private SystemInfo info(String group, String method, String... changed) {
        return new SystemInfo(Host.class.getName(), method, nextIndex++, group, HEALTH)
                .withAspect(new String[] {HEALTH}, NONE, NONE)
                .withChanges(changed, NONE);
    }

    /// Builds an engine of probes, in the order of their infos.
    private EngineImpl engine(SystemInfo... infos) {
        var contribution = new Contribution(List.of(infos), context -> {
            for (var info : infos) {
                probes.add(new Probe(info));
            }
            return probes.toArray(GeneratedSystem[]::new);
        });
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    private Table tableOf(long entity) {
        return world.tableOf(entity);
    }

    private int changedStamp(long entity, int componentId) {
        return requireNonNull(tableOf(entity).changedStamps(componentId))[world.rowOf(entity)];
    }

    private int addedStamp(long entity, int componentId) {
        return requireNonNull(tableOf(entity).addedStamps(componentId))[world.rowOf(entity)];
    }

    private long withHealth(int points) {
        var entity = world.create();
        world.add(entity, health(points, 0, ""));
        return entity;
    }

    @Test
    void beginAdvancesTheCounterAndGivesTheFirstRunThreshold() {
        var group = engine(info(SIMULATION, "a")).systems(Simulation.class);
        var probe = probes.getFirst();
        var before = world.counter();

        group.tick(1f);

        assertThat(probe.lastStart()).isEqualTo(before + 1);
        assertThat(probe.lastSince()).isEqualTo(probe.lastStart() - Integer.MAX_VALUE);
        var first = probe.lastStart();

        group.tick(1f);

        assertThat(probe.lastSince()).isEqualTo(first);
    }

    @Test
    void aTickAdvancesAtEachStartItsFlushesAndItsEnd() {
        var group = engine(info(SIMULATION, "a"), info(SIMULATION, "b")).systems(Simulation.class);
        var before = world.counter();

        group.tick(1f);

        // a's start, b's start, the final flush, the end of the tick.
        assertThat(probes.get(0).lastStart()).isEqualTo(before + 1);
        assertThat(probes.get(1).lastStart()).isEqualTo(before + 2);
        assertThat(world.counter()).isEqualTo(before + 4);
    }

    @Test
    void aFlushAdvancesBeforeItsFirstOperation() {
        world.track(healthId);
        var entity = world.create();
        var info = info(SIMULATION, "a");
        var contribution = new Contribution(info, context -> {
            var commands = context.commands(info);
            var healths = new HealthStore(context.stores(), healthId, false, commands);
            var probe = new Probe(info);
            probe.step((p, start) -> healths.add(commands, entity, health(5, 0, "")));
            probes.add(probe);
            return new GeneratedSystem[] {probe};
        });
        var engine = new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());

        engine.systems(Simulation.class).tick(1f);

        var start = probes.getFirst().lastStart();
        assertThat(addedStamp(entity, healthId)).isEqualTo(start + 1);
        assertThat(changedStamp(entity, healthId)).isEqualTo(start + 1);
        assertThat(tableOf(entity).latestStamp(healthId)).isEqualTo(start + 1);
        assertThat(world.counter()).isEqualTo(start + 2);
    }

    @Test
    void aFailedTickAdvancesOnceBeforeTheThrowableReachesTheCaller() {
        var group = engine(info(SIMULATION, "a")).systems(Simulation.class);
        var probe = probes.getFirst();
        probe.step((p, start) -> {
            throw new IllegalStateException("boom");
        });

        var thrown = catchThrowable(() -> group.tick(1f));

        assertThat(thrown).hasMessage("boom");
        assertThat(world.counter()).isEqualTo(probe.lastStart() + 1);
    }

    @Test
    void anInactiveOwnTickChangesNothingEvenPastTheClampThreshold() {
        var engine = engine(info(SIMULATION, "a"));
        var entity = withHealth(1);
        world.track(healthId);
        engine.systems(Simulation.class).tick(1f);
        var handle = engine.system(Host.class, "a");
        handle.deactivate();
        world.seedCounter(CLAMP_PERIOD + 10, 0);
        var stamp = changedStamp(entity, healthId);

        handle.tick(1f);

        assertThat(world.counter()).isEqualTo(CLAMP_PERIOD + 10);
        assertThat(changedStamp(entity, healthId)).isEqualTo(stamp);
        assertThat(probes.getFirst().windows()).hasSize(1);
    }

    @Test
    void anOwnTickAdvancesAtItsStartItsFlushAndItsEnd() {
        var engine = engine(info(SIMULATION, "a"));
        var before = world.counter();

        engine.system(Host.class, "a").tick(1f);

        assertThat(probes.getFirst().lastStart()).isEqualTo(before + 1);
        assertThat(world.counter()).isEqualTo(before + 3);
    }

    @Test
    void trackingStartsAtBuildInTablesPopulatedBefore() {
        var entity = withHealth(1);
        assertThat(tableOf(entity).tracks(healthId)).isFalse();

        engine(info(SIMULATION, "a", HEALTH));

        assertThat(tableOf(entity).tracks(healthId)).isTrue();
        assertThat(changedStamp(entity, healthId)).isEqualTo(world.counter());
        var later = world.create();
        world.add(later, health(2, 0, ""));
        world.add(later, position(world, 0, 0));
        assertThat(tableOf(later).tracks(healthId)).as("a later table").isTrue();
        assertThat(tableOf(later).tracks(positionId)).isFalse();
    }

    @Test
    void aChangedReaderSeesWritesOrderedBeforeItOnceAndNeverItsOwn() {
        var group = engine(info(SIMULATION, "a", HEALTH), info(SIMULATION, "b")).systems(Simulation.class);
        var reader = probes.get(0);
        var writer = probes.get(1);
        withHealth(1);
        withHealth(2);
        var seen = new ArrayList<Integer>();
        reader.step((probe, start) -> seen.add(probe.changedRows(healthId)));
        writer.step(
                (probe, start) -> probe.writePoints(healthId, start, (row, points) -> row == 0 ? points + 1 : points));

        group.tick(1f);
        group.tick(1f);
        group.tick(1f);

        assertThat(seen)
                .as("first run: every row; then the writer's one change per tick")
                .containsExactly(2, 1, 1);
    }

    @Test
    void anUnchangedWriteBackDoesNotStamp() {
        var group = engine(info(SIMULATION, "w")).systems(Simulation.class);
        var entity = withHealth(1);
        world.track(healthId);
        var stamp = changedStamp(entity, healthId);
        probes.getFirst().step((probe, start) -> probe.writePoints(healthId, start, (row, points) -> points));

        group.tick(1f);

        assertThat(changedStamp(entity, healthId)).isEqualTo(stamp);
    }

    @Test
    void aStampingLoopThatThrowsRaisesTheLatestStampForTheRowsItWrote() {
        var group = engine(info(SIMULATION, "w")).systems(Simulation.class);
        var entities = new long[] {withHealth(1), withHealth(2), withHealth(3)};
        world.track(healthId);
        var table = tableOf(entities[0]);
        var before = table.latestStamp(healthId);
        var writer = probes.getFirst();
        writer.step((probe, start) -> probe.writePoints(healthId, start, (row, points) -> {
            if (row == 2) {
                throw new IllegalStateException("boom");
            }
            return points + 10;
        }));

        assertThatThrownBy(() -> group.tick(1f)).hasMessage("boom");

        var start = writer.lastStart();
        assertThat(changedStamp(entities[0], healthId)).isEqualTo(start);
        assertThat(changedStamp(entities[1], healthId)).isEqualTo(start);
        assertThat(changedStamp(entities[2], healthId)).isEqualTo(before);
        assertThat(table.latestStamp(healthId)).isEqualTo(start);
    }

    @Test
    void addsStampAddedAndChangedAndOverwritesChangedOnly() {
        world.track(healthId);
        world.track(id(world, Frozen.class));
        var entity = world.create();

        world.add(entity, health(1, 0, ""));
        var added = world.counter();
        assertThat(addedStamp(entity, healthId)).isEqualTo(added);
        assertThat(changedStamp(entity, healthId)).isEqualTo(added);

        world.seedCounter(added + 5, 0);
        world.add(entity, health(2, 0, ""));
        assertThat(addedStamp(entity, healthId)).as("an overwrite").isEqualTo(added);
        assertThat(changedStamp(entity, healthId)).isEqualTo(added + 5);
        assertThat(tableOf(entity).latestStamp(healthId)).isEqualTo(added + 5);

        var frozenId = id(world, Frozen.class);
        world.add(entity, Frozen.class);
        var tagged = addedStamp(entity, frozenId);
        assertThat(tableOf(entity).changedStamps(frozenId))
                .as("a tag has no changed column")
                .isNull();
        world.seedCounter(added + 9, 0);
        world.add(entity, Frozen.class);
        assertThat(addedStamp(entity, frozenId))
                .as("re-adding a tag stamps nothing")
                .isEqualTo(tagged);
    }

    @Test
    void aBufferedRunStampsAsItsOperationsAppliedOneByOneWould() {
        world.track(healthId);
        var overwritten = withHealth(1);
        var readded = withHealth(1);
        var buffer = CommandBuffer.newBuffer(world);
        buffer.recording(true);
        var healths = new HealthStore(world.support(), healthId, false, buffer.commands());
        var addedBefore = addedStamp(overwritten, healthId);
        healths.add(buffer.commands(), overwritten, health(2, 0, ""));
        healths.remove(buffer.commands(), readded);
        healths.add(buffer.commands(), readded, health(3, 0, ""));
        var provisional = buffer.commands().create();
        healths.add(buffer.commands(), provisional, health(4, 0, ""));
        healths.add(buffer.commands(), provisional, health(5, 0, ""));
        buffer.recording(false);
        world.seedCounter(1000, 0);

        world.flusher().flush(new CommandBuffer[] {buffer}, 0, 1);
        var flush = 1001;
        var table = tableOf(overwritten);
        var created = table.entities()[0] != overwritten && table.entities()[0] != readded
                ? table.entities()[0]
                : table.entities()[1] != overwritten && table.entities()[1] != readded
                        ? table.entities()[1]
                        : table.entities()[2];

        assertThat(addedStamp(overwritten, healthId)).as("an overwrite").isEqualTo(addedBefore);
        assertThat(changedStamp(overwritten, healthId)).isEqualTo(flush);
        assertThat(addedStamp(readded, healthId))
                .as("removed then re-added: a fresh add")
                .isEqualTo(flush);
        assertThat(changedStamp(readded, healthId)).isEqualTo(flush);
        assertThat(addedStamp(created, healthId)).isEqualTo(flush);
        assertThat(changedStamp(created, healthId)).isEqualTo(flush);
    }

    @Test
    void aWorldStoreWriteComparesBitsAndStampsTheCounter() {
        world.track(healthId);
        world.track(positionId);
        var entity = world.create();
        world.add(entity, health(1, 0, "ab"));
        world.add(entity, position(world, 0f, Float.NaN));
        var healths = world.store(Health.class);
        var positions = world.store(Position.class);
        var stamp = changedStamp(entity, healthId);

        world.seedCounter(500, 0);
        healths.write(entity, health(1, 0, "ab"));
        assertThat(changedStamp(entity, healthId)).as("same bits").isEqualTo(stamp);

        world.seedCounter(501, 0);
        healths.write(entity, health(1, 0, String.join("", "a", "b")));
        assertThat(changedStamp(entity, healthId))
                .as("an equal but distinct reference")
                .isEqualTo(501);

        world.seedCounter(502, 0);
        positions.write(entity, position(world, -0f, Float.NaN));
        assertThat(changedStamp(entity, positionId)).as("-0.0f over 0.0f").isEqualTo(502);

        world.seedCounter(503, 0);
        positions.write(entity, position(world, -0f, Float.intBitsToFloat(0x7fc00001)));
        assertThat(changedStamp(entity, positionId)).as("another NaN payload").isEqualTo(503);
        assertThat(tableOf(entity).latestStamp(positionId)).isEqualTo(503);

        world.seedCounter(504, 0);
        positions.write(entity, position(world, -0f, Float.intBitsToFloat(0x7fc00001)));
        assertThat(changedStamp(entity, positionId)).as("unchanged").isEqualTo(503);
    }

    @Test
    void theClampRaisesOldStampsAndStartsAndLeavesNeverRunSystemsAlone() {
        var engine = engine(info(SIMULATION, "a"), info(OTHER, "b"));
        var entity = withHealth(1);
        world.track(healthId);
        var simulation = engine.systems(Simulation.class);
        simulation.tick(1f);
        var a = probes.get(0);
        var counter = CLAMP_PERIOD + 1000;
        world.seedCounter(counter, 0);
        var floor = counter - CLAMP_AGE;

        simulation.tick(1f);

        assertThat(changedStamp(entity, healthId)).isEqualTo(floor);
        assertThat(addedStamp(entity, healthId)).isEqualTo(floor);
        assertThat(tableOf(entity).latestStamp(healthId)).isEqualTo(floor);
        assertThat(a.lastSince()).isEqualTo(floor - 1);

        engine.systems(Other.class).tick(1f);

        var b = probes.get(1);
        assertThat(b.lastSince()).as("never run: left alone").isEqualTo(b.lastStart() - Integer.MAX_VALUE);
    }

    @Test
    void anIdleSystemNeverMissesAChangeAcrossTheClampAndSeesAnOlderOneOnceMore() {
        var group = engine(info(SIMULATION, "a", HEALTH)).systems(Simulation.class);
        var older = withHealth(1);
        var newer = withHealth(2);
        group.tick(1f);
        var reader = probes.getFirst();
        var seen = new ArrayList<Integer>();
        reader.step((probe, start) -> seen.add(probe.changedRows(healthId)));
        var lastStart = reader.lastStart();
        requireNonNull(tableOf(older).changedStamps(healthId))[world.rowOf(older)] = lastStart - 3;
        requireNonNull(tableOf(newer).changedStamps(healthId))[world.rowOf(newer)] = lastStart + 5;
        world.seedCounter(lastStart + CLAMP_PERIOD + 10, lastStart);

        group.tick(1f);
        group.tick(1f);

        assertThat(seen).containsExactly(2, 0);
    }

    @Test
    void theClampAllocatesNothing() throws ReflectiveOperationException {
        engine(info(SIMULATION, "a")).systems(Simulation.class).tick(1f);
        for (var i = 0; i < 100; i++) {
            withHealth(i);
        }
        world.track(healthId);
        var allocations = new Allocations();
        for (var i = 0; i < 1000; i++) {
            world.seedCounter(CLAMP_PERIOD + i, 0);
            world.clampIfDue();
        }
        world.seedCounter(CLAMP_PERIOD + CLAMP_AGE, 0);

        var idle = allocations.read();
        idle = allocations.read() - idle;
        var before = allocations.read();
        world.clampIfDue();
        var allocated = allocations.read() - before - idle;

        assertThat(allocated).isZero();
        var healthTable = world.tables().get(world.tables().root().addTarget(healthId));
        assertThat(healthTable.latestStamp(healthId)).isEqualTo(CLAMP_PERIOD);
    }

    @Test
    void aRejectedTickLeavesStampsAndStartsAsTheyAreAndTheNextOneClamps() {
        var group = engine(info(SIMULATION, "a")).systems(Simulation.class);
        var entity = withHealth(1);
        world.track(healthId);
        group.tick(1f);
        var counter = CLAMP_PERIOD + 50;
        world.seedCounter(counter, 0);
        var stamp = changedStamp(entity, healthId);
        var unfiltered = world.query(Aspect.with(Health.class));

        try (var cursor = unfiltered.cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> group.tick(1f)).isInstanceOf(IllegalStateException.class);
            assertThat(changedStamp(entity, healthId)).isEqualTo(stamp);
        }
        var since = probes.getFirst().lastSince();
        assertThat(world.counter()).isEqualTo(counter);

        group.tick(1f);

        assertThat(changedStamp(entity, healthId)).isEqualTo(counter - CLAMP_AGE);
        assertThat(probes.getFirst().lastSince()).isNotEqualTo(since).isEqualTo(counter - CLAMP_AGE - 1);
    }

    @Test
    void aWorldDrivenOnlyByQueryPassesAndStoreWritesClamps() {
        var entity = withHealth(1);
        var query = world.query(Aspect.with().changed(Health.class));
        var counter = CLAMP_PERIOD + 7;
        world.seedCounter(counter, 0);

        try (var cursor = query.cursor()) {
            cursor.next();
        }

        assertThat(changedStamp(entity, healthId)).isEqualTo(counter - CLAMP_AGE);
    }

    @Test
    void theClampRaisesAWorldQuerysLastStart() {
        var query = world.query(Aspect.with().changed(Health.class));
        var state = ApiAccess.queries().state(query);
        var counter = CLAMP_PERIOD + 1000;
        world.seedCounter(counter, 0);

        world.clampIfDue();

        assertThat(state.lastStart()).isEqualTo(counter - CLAMP_AGE - 1);
    }

    @Test
    void anIdleQueryNeverMissesAChangeAcrossTheClampAndSeesAnOlderOneOnceMore() {
        var older = withHealth(1);
        var newer = withHealth(2);
        var query = world.query(Aspect.with().changed(Health.class));
        var built = world.counter();
        world.seedCounter(built + CLAMP_PERIOD + 10, built);
        world.store(Health.class).write(newer, health(5, 0, ""));

        assertThat(pass(query)).containsExactlyInAnyOrder(older, newer);
        assertThat(pass(query)).isEmpty();
    }

    @Test
    void buildingAFilteredWorldQueryClampsBeforeItAdvances() {
        var entity = withHealth(1);
        world.track(healthId);
        var counter = CLAMP_PERIOD + 20;
        world.seedCounter(counter, 0);

        world.query(Aspect.with().changed(Health.class));

        assertThat(changedStamp(entity, healthId)).isEqualTo(counter - CLAMP_AGE);
        assertThat(world.counter()).isEqualTo(counter + 1);
    }

    @Test
    void theLastCursorCloseClampsThenAppliesWorldCommandsAtANewCounter() {
        var entity = withHealth(1);
        world.track(healthId);
        var commands = world.commands();
        var query = world.query(Aspect.with(Health.class));
        var counter = CLAMP_PERIOD + 30;
        world.seedCounter(counter, 0);
        var positioned = world.create();

        try (var cursor = query.cursor()) {
            assertThat(cursor.next()).isTrue();
            world.store(Health.class).add(commands, positioned, health(3, 0, ""));
            assertThat(world.counter()).as("recorded, not applied").isEqualTo(counter);
        }

        assertThat(world.counter()).isEqualTo(counter + 1);
        assertThat(changedStamp(entity, healthId)).as("clamped").isEqualTo(counter - CLAMP_AGE);
        assertThat(addedStamp(positioned, healthId)).as("stamped by the flush").isEqualTo(counter + 1);
    }

    @Test
    void aMidGroupFlushAdvancesBetweenItsSystemAndTheNext() {
        world.track(healthId);
        var entity = world.create();
        var flushing = new SystemInfo(Host.class.getName(), "a", nextIndex++, SIMULATION, true, HEALTH)
                .withAspect(new String[] {HEALTH}, NONE, NONE);
        var next = info(SIMULATION, "b");
        var contribution = new Contribution(List.of(flushing, next), context -> {
            var commands = context.commands(flushing);
            var healths = new HealthStore(context.stores(), healthId, false, commands);
            var a = new Probe(flushing);
            a.step((p, start) -> healths.add(commands, entity, health(5, 0, "")));
            probes.add(a);
            probes.add(new Probe(next));
            return probes.toArray(GeneratedSystem[]::new);
        });
        var engine = new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());

        engine.systems(Simulation.class).tick(1f);

        var start = probes.get(0).lastStart();
        assertThat(addedStamp(entity, healthId)).isEqualTo(start + 1);
        assertThat(probes.get(1).lastStart()).isEqualTo(start + 2);
    }

    @Test
    void aTickRejectedFromARunningSystemLeavesStampsAndCounterAsTheyAre() {
        var group = engine(info(SIMULATION, "a")).systems(Simulation.class);
        var entity = withHealth(1);
        world.track(healthId);
        group.tick(1f);
        var rejected = new ArrayList<Throwable>();
        var during = new int[3];
        probes.getFirst().step((probe, start) -> {
            world.seedCounter(start + CLAMP_PERIOD + 50, start);
            during[0] = changedStamp(entity, healthId);
            var counter = world.counter();
            rejected.add(catchThrowable(() -> group.tick(1f)));
            during[1] = changedStamp(entity, healthId);
            during[2] = world.counter() - counter;
        });

        group.tick(1f);

        assertThat(rejected).singleElement().isInstanceOf(IllegalStateException.class);
        assertThat(during[1]).as("not clamped").isEqualTo(during[0]);
        assertThat(during[2]).as("not advanced").isZero();
        probes.getFirst().step((probe, start) -> {});
        var counter = world.counter();

        group.tick(1f);

        assertThat(changedStamp(entity, healthId)).isEqualTo(counter - CLAMP_AGE);
    }

    @Test
    void aWorldQueryPassSeesTheChangesSinceThePreviousPassOnce() {
        var entity = withHealth(1);
        var other = withHealth(2);
        var query = world.query(Aspect.with().changed(Health.class));
        var healths = world.store(Health.class);
        assertThat(query.count()).as("built: only later changes").isZero();
        assertThat(world.counter()).as("built: one advance").isEqualTo(1);

        healths.write(entity, health(5, 0, ""));

        assertThat(query.count()).isEqualTo(1);
        assertThat(query.contains(entity)).isTrue();
        assertThat(query.contains(other)).isFalse();
        assertThat(pass(query)).containsExactly(entity);
        assertThat(pass(query)).isEmpty();
        assertThat(query.count()).isZero();
    }

    @Test
    void aWriteDuringAPassIsSeenByTheNextPassOnly() {
        var entity = withHealth(1);
        var other = withHealth(2);
        var query = world.query(Aspect.with().changed(Health.class));
        var healths = world.store(Health.class);
        healths.write(entity, health(5, 0, ""));
        var seen = new ArrayList<Long>();

        try (var cursor = query.cursor()) {
            while (cursor.next()) {
                seen.add(cursor.entity());
                healths.write(other, health(9, 0, ""));
                assertThat(query.count()).as("within the pass").isEqualTo(1);
                assertThat(query.contains(other)).isFalse();
            }
        }

        assertThat(seen).containsExactly(entity);
        assertThat(pass(query)).containsExactly(other);
    }

    @Test
    void aDedicatedCursorRunsAPass() {
        var entity = withHealth(1);
        var query = world.query(Aspect.with().changed(Health.class));
        world.store(Health.class).write(entity, health(5, 0, ""));
        var cursor = query.newCursor();
        var seen = new ArrayList<Long>();

        while (cursor.next()) {
            seen.add(cursor.entity());
        }
        while (cursor.next()) {
            seen.add(cursor.entity());
        }

        assertThat(seen).containsExactly(entity);
    }

    @Test
    void groupsAreAndedAcrossCallsAndOredWithin() {
        var both = withHealth(1);
        world.add(both, position(world, 0, 0));
        var healthOnly = withHealth(1);
        world.add(healthOnly, position(world, 0, 0));
        var all = world.query(Aspect.with().changed(Health.class).changed(Position.class));
        var either = world.query(Aspect.with().changed(Health.class, Position.class));
        var healths = world.store(Health.class);
        var positions = world.store(Position.class);

        healths.write(both, health(2, 0, ""));
        positions.write(both, position(world, 1, 1));
        healths.write(healthOnly, health(2, 0, ""));

        assertThat(pass(all)).containsExactly(both);
        assertThat(pass(either)).containsExactlyInAnyOrder(both, healthOnly);
    }

    @Test
    void addedGroupsSeeAdditionsNotOverwrites() {
        var query = world.query(Aspect.with().added(Health.class));
        var entity = world.create();
        world.add(entity, health(1, 0, ""));

        assertThat(pass(query)).containsExactly(entity);

        world.add(entity, health(2, 0, ""));
        assertThat(pass(query)).isEmpty();
    }

    @Test
    void aChangeFilterRequiresItsComponents() {
        withHealth(1);
        var positioned = world.create();
        world.add(positioned, position(world, 0, 0));
        var query = world.query(Aspect.with().changed(Health.class));

        world.store(Position.class).write(positioned, position(world, 3, 3));

        assertThat(pass(query)).isEmpty();
        assertThat(query.contains(positioned)).isFalse();
    }

    @Test
    void aspectsCompareTheirGroups() {
        var health = Aspect.with().changed(Health.class);

        assertThat(health)
                .isEqualTo(Aspect.with().changed(Health.class))
                .hasSameHashCodeAs(Aspect.with().changed(Health.class));
        assertThat(health).isNotEqualTo(Aspect.with().added(Health.class));
        assertThat(health.changed(Position.class)).isNotEqualTo(Aspect.with().changed(Health.class, Position.class));
        assertThat(health.changed(Position.class).changedGroups())
                .containsExactly(Set.of(Health.class), Set.of(Position.class));
        assertThat(health.required())
                .as("the implied with is resolved by the world")
                .isEmpty();
        assertThat(health.toString()).contains("changed=[[" + Health.class.getName() + "]]");
    }

    @Test
    void worldQueryRejectsTagsInChangedNonComponentsAndImpossibleFilters() {
        assertThatThrownBy(() -> Aspect.with().changed()).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Aspect.with().added()).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.query(Aspect.with().changed(Frozen.class)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Frozen.class.getName());
        assertThatThrownBy(() -> world.query(Aspect.with().changed(String.class)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.query(Aspect.with().changed(Health.class).without(Health.class)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> world.query(Aspect.with().added(Health.class).without(Health.class)))
                .isInstanceOf(IllegalArgumentException.class);

        world.query(Aspect.with().added(Frozen.class));
        assertThat(world.tracked(id(world, Frozen.class))).isTrue();
    }

    @Test
    void anEngineRunsAcrossTheIntWrap() {
        var group = engine(info(SIMULATION, "a", HEALTH), info(SIMULATION, "b")).systems(Simulation.class);
        var entity = withHealth(1);
        withHealth(2);
        world.seedCounter(Integer.MAX_VALUE - 6, Integer.MAX_VALUE - 6);
        var reader = probes.get(0);
        var writer = probes.get(1);
        var seen = new ArrayList<Integer>();
        reader.step((probe, start) -> seen.add(probe.changedRows(healthId)));
        writer.step(
                (probe, start) -> probe.writePoints(healthId, start, (row, points) -> row == 0 ? points + 1 : points));

        for (var i = 0; i < 6; i++) {
            group.tick(1f);
        }

        assertThat(world.counter()).isNegative();
        assertThat(seen).containsExactly(2, 1, 1, 1, 1, 1);
        assertThat(world.isAlive(entity)).isTrue();
    }

    @Test
    void aFilteredQueryParameterUsesItsSystemsWindow() {
        var entity = withHealth(1);
        var other = withHealth(2);
        var info = info(SIMULATION, "a");
        var counts = new ArrayList<Integer>();
        var contribution = new Contribution(info, context -> {
            var query = context.query(info, new String[] {HEALTH}, NONE, NONE, new String[] {HEALTH}, NONE);
            var probe = new Probe(info);
            probe.step((p, start) -> {
                Queries.begin(query, p.lastSince(), start);
                try {
                    counts.add(query.count());
                    var seen = 0;
                    for (var cursor = query.cursor(); cursor.next(); ) {
                        assertThat(query.contains(cursor.entity())).isTrue();
                        seen++;
                    }
                    counts.add(seen);
                } finally {
                    Queries.end(query);
                }
            });
            probes.add(probe);
            return new GeneratedSystem[] {probe};
        });
        var group = new EngineImpl(
                        world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults())
                .systems(Simulation.class);
        assertThat(tableOf(entity).tracks(healthId)).isTrue();

        group.tick(1f);
        world.store(Health.class).write(other, health(7, 0, ""));
        group.tick(1f);
        group.tick(1f);

        assertThat(counts).containsExactly(2, 2, 1, 1, 0, 0);
    }

    private static List<Long> pass(Query query) {
        var entities = new ArrayList<Long>();
        try (var cursor = query.cursor()) {
            while (cursor.next()) {
                entities.add(cursor.entity());
            }
        }
        return entities;
    }

    /// A second group.
    @Target(ElementType.METHOD)
    @interface Other {}

    /// The host of every probe, so handles find them.
    static final class Host {}

    /// What a probe does in its run, after `begin()`.
    @FunctionalInterface
    interface Step {
        void run(Probe probe, int start);
    }

    /// A system in the generated shape: it begins, records its window, then runs its step.
    static final class Probe extends GeneratedSystem {
        private final List<int[]> windows = new ArrayList<>();
        private Step step = (probe, start) -> {};

        Probe(SystemInfo info) {
            super(info, new Host());
        }

        void step(Step step) {
            this.step = step;
        }

        List<int[]> windows() {
            return windows;
        }

        @Override
        public void run(float delta) {
            var start = begin();
            windows.add(new int[] {since(), start});
            step.run(this, start);
        }

        int lastSince() {
            return windows.getLast()[0];
        }

        int lastStart() {
            return windows.getLast()[1];
        }

        /// The rows of the matched tables whose `changed` stamp of a component is in this run's window,
        /// skipping tables by latest stamp, as a generated `@Changed` loop does.
        int changedRows(int componentId) {
            var since = lastSince();
            var start = lastStart();
            var count = 0;
            for (var t = 0; t < tableCount; t++) {
                var table = tables[t];
                if (!Stamps.newer(table.latestStamp(componentId), since)) {
                    continue;
                }
                var stamps = requireNonNull(table.changedStamps(componentId));
                for (var row = 0; row < table.size(); row++) {
                    if (Stamps.within(stamps[row], since, start)) {
                        count++;
                    }
                }
            }
            return count;
        }

        /// Writes `Health.points` of every matched row through a stamping loop: the row's write-back compares
        /// and stamps the start, the latest stamp is raised in a `finally`; `points` gives the new value of a
        /// row, and throws to stop the loop.
        void writePoints(int healthId, int start, RowWriter points) {
            var view = new HealthImpl();
            for (var t = 0; t < tableCount; t++) {
                var table = tables[t];
                var changed = table.changedStamps(healthId);
                view.$attach(table, table.column(healthId));
                var touched = false;
                try {
                    for (var row = 0; row < table.size(); row++) {
                        view.$row(row);
                        view.$load();
                        view.points = points.value(row, view.points);
                        if (changed == null) {
                            view.$store();
                        } else if (view.$storeChanged()) {
                            changed[row] = start;
                            touched = true;
                        }
                    }
                } finally {
                    if (touched) {
                        table.raiseLatestStamp(healthId, start);
                    }
                }
            }
        }
    }

    /// The current thread's allocated bytes, read reflectively: the module does not read the management modules,
    /// so it adds them at run time. A read allocates the same every time, so differences of reads cancel it out.
    static final class Allocations {
        private final Object bean;
        private final Method allocated;
        private final long thread;

        Allocations() throws ReflectiveOperationException {
            var module = Allocations.class.getModule();
            ModuleLayer.boot().findModule("java.management").ifPresent(module::addReads);
            ModuleLayer.boot().findModule("jdk.management").ifPresent(module::addReads);
            bean = Class.forName("java.lang.management.ManagementFactory")
                    .getMethod("getThreadMXBean")
                    .invoke(null);
            allocated =
                    Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", long.class);
            thread = Thread.currentThread().threadId();
        }

        long read() throws ReflectiveOperationException {
            return (long) allocated.invoke(bean, thread);
        }
    }

    @FunctionalInterface
    interface RowWriter {
        int value(int row, int points);
    }
}
