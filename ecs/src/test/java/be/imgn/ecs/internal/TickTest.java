package be.imgn.ecs.internal;

import static be.imgn.ecs.internal.Fixtures.described;
import static be.imgn.ecs.internal.Fixtures.health;
import static be.imgn.ecs.internal.Fixtures.id;
import static be.imgn.ecs.internal.Fixtures.points;
import static be.imgn.ecs.internal.Fixtures.position;
import static be.imgn.ecs.internal.Fixtures.x;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Store;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.FrozenStore;
import be.imgn.ecs.components.Health;
import be.imgn.ecs.components.HealthStore;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.ScriptedSystem;
import be.imgn.ecs.systems.Simulation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// Buffers and stores handed to systems, through ticks: recording flags, flushes, the frozen structure and the
/// failure semantics.
class TickTest {

    private static final String SIMULATION = Simulation.class.getName();
    private static final String OTHER = Other.class.getName();

    private final WorldImpl world = Fixtures.world();
    private final List<String> log = new ArrayList<>();
    private final List<Member> members = new ArrayList<>();

    /// A second group.
    @Target(ElementType.METHOD)
    @interface Other {}

    private static Spec simulation(String host) {
        return new Spec(host, SIMULATION, false);
    }

    private static Spec flushing(String host) {
        return new Spec(host, SIMULATION, true);
    }

    private static Spec other(String host) {
        return new Spec(host, OTHER, false);
    }

    /// Builds an engine of scripted systems; [#members] lists them in the order of the specs.
    private EngineImpl engine(Spec... specs) {
        var infos = Arrays.stream(specs).map(TickTest::info).toList();
        var contribution = new Contribution(infos, context -> {
            for (var info : infos) {
                members.add(member(context, info));
            }
            return members.stream().map(Member::system).toArray(GeneratedSystem[]::new);
        });
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    // Requiring Position gives the system tables, which the trim test follows; its run ignores them.
    private static SystemInfo info(Spec spec) {
        return new SystemInfo(spec.host(), "run", 0, spec.group(), spec.flush())
                .withAspect(new String[] {Position.class.getName()}, new String[0], new String[0]);
    }

    private Member member(EngineContext context, SystemInfo info) {
        var commands = context.commands(info);
        var stores = context.stores();
        var position = context.componentId(Position.class.getName());
        return new Member(
                new ScriptedSystem(info, log),
                commands,
                new PositionStore(stores, position, false, commands),
                new PositionStore(stores, position, true, commands),
                new HealthStore(stores, context.componentId(Health.class.getName()), false, commands),
                new FrozenStore(stores, context.componentId(Frozen.class.getName()), false, commands));
    }

    private Table positionTable() {
        return world.tables().get(world.tables().root().addTarget(id(world, Position.class)));
    }

    private static CommandBuffer buffer(Member member) {
        return ApiAccess.commands().buffer(member.commands());
    }

    // Every recording call on a member's buffer, each caught.
    private List<Throwable> record(Member owner, long entity) {
        var commands = owner.commands();
        return List.of(
                catchThrowable(commands::create),
                catchThrowable(() -> commands.destroy(entity)),
                catchThrowable(() -> owner.positions().add(commands, entity, position(world, 1, 1))),
                catchThrowable(() -> owner.positions().add(commands, entity)),
                catchThrowable(() -> owner.positions().remove(commands, entity)),
                catchThrowable(() -> owner.healths().add(commands, entity, new Health())),
                catchThrowable(() -> owner.frozen().add(commands, entity)),
                catchThrowable(() -> owner.frozen().add(commands, entity, new Frozen())),
                catchThrowable(() -> owner.frozen().remove(commands, entity)));
    }

    @Test
    void appliesBuffersInSystemOrderThenRecordOrder() {
        var group = engine(simulation("b.B"), simulation("a.A")).systems(Simulation.class);
        var b = members.get(0);
        var a = members.get(1);
        var entity = world.create();
        a.step(() -> {
            a.healths().add(a.commands(), entity, health(1, 0, ""));
            a.healths().add(a.commands(), entity, health(2, 0, ""));
            a.positions().add(a.commands(), a.commands().create(), position(world, 1, 0));
        });
        b.step(() -> {
            b.healths().add(b.commands(), entity, health(3, 0, ""));
            b.positions().add(b.commands(), b.commands().create(), position(world, 2, 0));
        });

        group.tick(1f);

        assertThat(log).containsExactly("a.A#run", "b.B#run");
        assertThat(points(world, entity)).isEqualTo(3);
        var table = positionTable();
        assertThat(table.floats(table.column(id(world, Position.class)))).startsWith(1f, 2f);
        assertThat(EntityRecords.index(table.entities()[0])).isLessThan(EntityRecords.index(table.entities()[1]));
    }

    @Test
    void aProvisionalHandleCreatedInOneBufferIsUsedInALaterOne() {
        var group = engine(simulation("a.A"), simulation("b.B")).systems(Simulation.class);
        var a = members.get(0);
        var b = members.get(1);
        var created = new long[1];
        a.step(() -> created[0] = a.commands().create());
        b.step(() -> b.positions().add(b.commands(), created[0], position(world, 7, 0)));

        group.tick(1f);

        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(positionTable().size()).isEqualTo(1);
        assertThat(x(world, positionTable().entities()[0])).isEqualTo(7f);
    }

    @Test
    void aProvisionalHandleOfABufferNotAppliedYetFailsTheFlushAndTheRestIsDiscarded() {
        var group = engine(simulation("a.A"), simulation("b.B")).systems(Simulation.class);
        var a = members.get(0);
        var b = members.get(1);
        // Slot 0 of A's resolution array holds this entity's real handle after the first tick.
        a.step(() -> a.positions().add(a.commands(), a.commands().create(), position(world, 1, 0)));
        group.tick(1f);
        var kept = positionTable().entities()[0];
        var target = world.create();
        var count = world.entityCount();
        var created = new long[1];
        a.step(() -> created[0] = a.commands().create());
        b.step(() -> {
            b.healths().add(b.commands(), target, health(5, 0, "applied"));
            b.commands().destroy(created[0]);
            b.healths().add(b.commands(), target, health(6, 0, "dropped"));
            b.positions().add(b.commands(), target, position(world, 9, 9));
        });
        world.flusher().reversed(true);

        assertThatThrownBy(() -> group.tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("before the buffer that created it is applied");

        assertThat(world.isAlive(kept)).isTrue();
        assertThat(x(world, kept)).isEqualTo(1f);
        assertThat(points(world, target)).isEqualTo(5);
        assertThat(described(world, target)).isEqualTo("applied:0");
        assertThat(world.has(target, Position.class)).isFalse();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(buffer(a).size()).isZero();
        assertThat(buffer(b).size()).isZero();
        assertThat(buffer(b).table(id(world, Health.class)).references(2)).containsOnlyNulls();
        assertThat(world.ticking()).isFalse();

        var stale = created[0];
        var staleUses = new ArrayList<Throwable>();
        a.step(() -> {
            staleUses.add(catchThrowable(() -> a.commands().destroy(stale)));
            staleUses.add(catchThrowable(() -> a.positions().add(a.commands(), stale)));
            created[0] = a.commands().create();
        });
        b.step(() -> b.commands().destroy(created[0]));

        assertThatThrownBy(() -> group.tick(1f)).isInstanceOf(IllegalStateException.class);

        assertThat(staleUses)
                .hasSize(2)
                .allSatisfy(failure -> assertThat(failure)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("stale"));
        assertThat(world.isAlive(kept)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);

        world.flusher().reversed(false);
        group.tick(1f);

        assertThat(world.isAlive(kept)).isTrue();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(buffer(a).size()).isZero();
    }

    @Test
    void aRetainedBufferIsRefusedOutsideItsSystemsRun() {
        var engine = engine(simulation("a.A"), simulation("b.B"), other("c.C"));
        var simulation = engine.systems(Simulation.class);
        var a = members.get(0);
        var entity = world.create();
        var refusals = new ArrayList<Throwable>();
        members.get(1).step(() -> refusals.addAll(record(a, entity)));
        members.get(2).step(() -> refusals.addAll(record(a, entity)));

        simulation.tick(1f);
        engine.systems(Other.class).tick(1f);
        refusals.addAll(record(a, entity));

        assertThat(refusals)
                .hasSize(27)
                .allSatisfy(failure -> assertThat(failure).isInstanceOf(IllegalStateException.class));
        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());
        assertThat(buffer(a).size()).isZero();

        var failure = new AssertionError("boom");
        a.step(() -> {
            a.frozen().add(a.commands(), entity);
            throw failure;
        });
        assertThat(catchThrowable(() -> simulation.tick(1f))).isSameAs(failure);
        assertThat(world.has(entity, Frozen.class)).isFalse();
        assertThat(record(a, entity))
                .allSatisfy(refused -> assertThat(refused).isInstanceOf(IllegalStateException.class));

        a.step(() -> {
            a.positions().add(a.commands(), entity, position(world, 4, 0));
            a.frozen().add(a.commands(), entity);
            a.commands().destroy(a.commands().create());
        });
        simulation.tick(1f);

        assertThat(x(world, entity)).isEqualTo(4f);
        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void structuralWorldCallsAndWorldStoresThrowDuringATickAndWorkAfterIt() {
        var group = engine(simulation("a.A")).systems(Simulation.class);
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var positions = world.store(Position.class);
        var frozen = world.store(Frozen.class);
        var into = world.newValue(Position.class);
        var failures = new ArrayList<Throwable>();
        var allowed = new ArrayList<Object>();
        members.getFirst().step(() -> {
            failures.add(catchThrowable(world::create));
            failures.add(catchThrowable(() -> world.destroy(entity)));
            failures.add(catchThrowable(() -> world.add(entity, new Health())));
            failures.add(catchThrowable(() -> world.add(entity, Health.class)));
            failures.add(catchThrowable(() -> world.remove(entity, Position.class)));
            failures.add(catchThrowable(() -> world.store(Health.class)));
            failures.add(catchThrowable(world::trim));
            failures.add(catchThrowable(() -> positions.read(entity, into)));
            failures.add(catchThrowable(() -> positions.write(entity, into)));
            failures.add(catchThrowable(() -> positions.has(entity)));
            failures.add(catchThrowable(() -> positions.add(entity, into)));
            failures.add(catchThrowable(() -> positions.add(entity)));
            failures.add(catchThrowable(() -> positions.remove(entity)));
            failures.add(catchThrowable(() -> frozen.add(entity)));
            var commands = members.getFirst().commands();
            failures.add(catchThrowable(() -> positions.add(commands, entity, into)));
            failures.add(catchThrowable(() -> positions.add(commands, entity)));
            failures.add(catchThrowable(() -> positions.remove(commands, entity)));
            allowed.add(world.has(entity, Position.class));
            allowed.add(world.isAlive(entity));
            allowed.add(world.entityCount());
            allowed.add(world.newValue(Health.class).points);
        });

        group.tick(1f);

        assertThat(failures)
                .hasSize(17)
                .allSatisfy(failure -> assertThat(failure).isInstanceOf(IllegalStateException.class));
        assertThat(allowed).containsExactly(true, true, 1, 100);
        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(world.tableOf(entity)).isSameAs(positionTable());
        assertThat(x(world, entity)).isEqualTo(1f);

        var other = world.create();
        world.add(other, new Health());
        world.add(other, Position.class);
        world.remove(other, Health.class);
        assertThat(world.store(Health.class)).isSameAs(world.store(Health.class));
        world.trim();
        positions.read(entity, into);
        into.x(3);
        positions.write(entity, into);
        positions.add(other, into);
        positions.remove(other);
        positions.add(other);
        frozen.add(entity);
        world.destroy(other);

        assertThat(positions.has(entity)).isTrue();
        assertThat(x(world, entity)).isEqualTo(3f);
        assertThat(world.has(entity, Frozen.class)).isTrue();
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void aRetainedStoreWritesOnlyDuringItsSystemsRunAndReadsAnywhere() {
        var engine = engine(simulation("a.A"), simulation("b.B"), other("c.C"));
        var simulation = engine.systems(Simulation.class);
        var a = members.get(0);
        var entity = world.create();
        world.add(entity, position(world, 1, 2));
        var refusals = new ArrayList<Throwable>();
        var reads = new ArrayList<Object>();
        ScriptedSystem.Step misuse = () -> {
            refusals.add(catchThrowable(() -> a.positions().write(entity, position(world, 9, 9))));
            var into = new WorldImplTest.OwnPosition();
            a.positions().read(entity, into);
            reads.add(into.y());
            reads.add(a.positions().has(entity));
        };
        members.get(1).step(misuse);
        members.get(2).step(misuse);

        simulation.tick(1f);
        engine.systems(Other.class).tick(1f);
        misuse.run();

        assertThat(refusals)
                .hasSize(3)
                .allSatisfy(failure -> assertThat(failure)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("only while its system runs"));
        assertThat(reads).containsExactly(2f, true, 2f, true, 2f, true);
        assertThat(x(world, entity)).isEqualTo(1f);

        var failure = new AssertionError("boom");
        a.step(() -> {
            a.positions().write(entity, position(world, 5, 0));
            throw failure;
        });
        assertThat(catchThrowable(() -> simulation.tick(1f))).isSameAs(failure);
        assertThat(x(world, entity)).isEqualTo(5f);
        assertThat(catchThrowable(() -> a.positions().write(entity, position(world, 9, 9))))
                .isInstanceOf(IllegalStateException.class);

        a.step(() -> a.positions().write(entity, position(world, 6, 0)));
        simulation.tick(1f);

        assertThat(x(world, entity)).isEqualTo(6f);
    }

    @Test
    void immediateCallsOnAParameterStoreThrowDuringATickAndWorkBetweenTicks() {
        var group = engine(simulation("a.A")).systems(Simulation.class);
        var a = members.getFirst();
        var entity = world.create();
        var failures = new ArrayList<Throwable>();
        a.step(() -> {
            failures.add(catchThrowable(() -> a.positions().add(entity, position(world, 1, 0))));
            failures.add(catchThrowable(() -> a.positions().add(entity)));
            failures.add(catchThrowable(() -> a.positions().remove(entity)));
            failures.add(catchThrowable(() -> a.frozen().add(entity)));
        });

        group.tick(1f);

        assertThat(failures)
                .hasSize(4)
                .allSatisfy(failure -> assertThat(failure)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("frozen during a tick"));
        assertThat(world.tableOf(entity)).isSameAs(world.tables().root());

        a.positions().add(entity, position(world, 3, 0));
        assertThat(x(world, entity)).isEqualTo(3f);
        a.positions().add(entity);
        assertThat(x(world, entity)).isZero();
        a.frozen().add(entity);
        a.positions().remove(entity);
        assertThat(world.has(entity, Position.class)).isFalse();
        assertThat(world.has(entity, Frozen.class)).isTrue();
    }

    @Test
    void aFlushSystemMakesWhatWasRecordedVisibleToLaterSystems() {
        var group =
                engine(simulation("a.A"), flushing("b.B"), simulation("c.C")).systems(Simulation.class);
        var a = members.get(0);
        var c = members.get(2);
        var seen = new ArrayList<Object>();
        a.step(() -> a.positions().add(a.commands(), a.commands().create(), position(world, 1, 0)));
        members.get(1).step(() -> seen.add(world.entityCount()));
        c.step(() -> {
            seen.add(world.entityCount());
            var real = positionTable().entities()[0];
            seen.add(c.readPositions().has(real));
            c.healths().add(c.commands(), real, health(4, 0, ""));
        });

        group.tick(1f);

        assertThat(seen).containsExactly(0, 1, true);
        assertThat(points(world, positionTable().entities()[0])).isEqualTo(4);
    }

    @Test
    void withoutAFlushRecordedChangesAppearAfterTheTick() {
        var group = engine(simulation("a.A"), simulation("b.B")).systems(Simulation.class);
        var a = members.get(0);
        var seen = new ArrayList<Object>();
        a.step(() -> a.positions().add(a.commands(), a.commands().create(), position(world, 1, 0)));
        members.get(1).step(() -> seen.add(world.entityCount()));

        group.tick(1f);

        assertThat(seen).containsExactly(0);
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void aThrowingSystemDiscardsTheBuffersSinceTheLastFlushAndTheNextTickRunsNormally() {
        var group = engine(flushing("a.A"), simulation("b.B"), simulation("c.C"), simulation("d.D"))
                .systems(Simulation.class);
        var a = members.get(0);
        var b = members.get(1);
        var c = members.get(2);
        var failure = new IllegalStateException("boom");
        var created = new long[1];
        a.step(() -> a.positions().add(a.commands(), a.commands().create(), position(world, 1, 0)));
        b.step(() -> {
            created[0] = b.commands().create();
            b.positions().add(b.commands(), created[0], position(world, 2, 0));
        });
        c.step(() -> {
            c.commands().create();
            throw failure;
        });

        assertThat(catchThrowable(() -> group.tick(1f))).isSameAs(failure);

        assertThat(log).containsExactly("a.A#run", "b.B#run", "c.C#run");
        assertThat(world.entityCount()).isEqualTo(1);
        assertThat(positionTable().size()).isEqualTo(1);
        assertThat(x(world, positionTable().entities()[0])).isEqualTo(1f);
        assertThat(world.ticking()).isFalse();
        assertThat(buffer(b).size()).isZero();
        assertThat(buffer(c).size()).isZero();
        assertThat(record(b, positionTable().entities()[0]))
                .allSatisfy(refused -> assertThat(refused).isInstanceOf(IllegalStateException.class));

        var stale = new ArrayList<Throwable>();
        b.step(() -> stale.add(catchThrowable(() -> b.commands().destroy(created[0]))));
        c.step(() -> {});
        group.tick(1f);

        assertThat(stale).singleElement().isInstanceOf(IllegalArgumentException.class);
        assertThat(log).endsWith("a.A#run", "b.B#run", "c.C#run", "d.D#run");
        assertThat(world.entityCount()).isEqualTo(2);
    }

    @Test
    void aFlushThatThrowsAtAFlushSystemStopsTheTickAndTheNextTickRunsNormally() {
        var group =
                engine(simulation("a.A"), flushing("b.B"), simulation("c.C")).systems(Simulation.class);
        var a = members.get(0);
        var b = members.get(1);
        var c = members.get(2);
        var target = world.create();
        var count = world.entityCount();
        var created = new long[1];
        a.step(() -> {
            created[0] = a.commands().create();
            a.positions().add(a.commands(), created[0], position(world, 1, 0));
        });
        b.step(() -> {
            b.healths().add(b.commands(), target, health(5, 0, "applied"));
            b.commands().destroy(created[0]);
            b.healths().add(b.commands(), target, health(6, 0, "dropped"));
            b.positions().add(b.commands(), target, position(world, 9, 9));
        });
        c.step(() -> c.commands().create());
        // B's buffer is applied before A's, so B's destroy of A's provisional handle fails B's flush.
        world.flusher().reversed(true);

        assertThatThrownBy(() -> group.tick(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("before the buffer that created it is applied");

        assertThat(log).containsExactly("a.A#run", "b.B#run");
        assertThat(points(world, target)).isEqualTo(5);
        assertThat(described(world, target)).isEqualTo("applied:0");
        assertThat(world.has(target, Position.class)).isFalse();
        assertThat(world.entityCount()).isEqualTo(count);
        assertThat(world.ticking()).isFalse();
        for (var member : members) {
            assertThat(buffer(member).size()).isZero();
            assertThat(record(member, target))
                    .allSatisfy(refused -> assertThat(refused).isInstanceOf(IllegalStateException.class));
        }

        world.flusher().reversed(false);
        var seen = new ArrayList<Object>();
        b.step(() -> seen.add(world.entityCount()));
        c.step(() -> seen.add(world.entityCount()));
        group.tick(1f);

        assertThat(log).endsWith("a.A#run", "b.B#run", "c.C#run");
        assertThat(seen).containsExactly(count, count + 1);
        assertThat(x(world, positionTable().entities()[0])).isEqualTo(1f);
        assertThat(world.entityCount()).isEqualTo(count + 1);
    }

    @Test
    void aProvisionalHandleKeptFromAnEarlierTickIsStale() {
        var group = engine(simulation("a.A")).systems(Simulation.class);
        var a = members.getFirst();
        var created = new long[1];
        a.step(() -> created[0] = a.commands().create());
        group.tick(1f);
        var stale = new ArrayList<Throwable>();
        a.step(() -> {
            stale.add(catchThrowable(() -> a.commands().destroy(created[0])));
            stale.add(catchThrowable(() -> a.positions().add(a.commands(), created[0])));
            stale.add(catchThrowable(() -> a.positions().remove(a.commands(), created[0])));
            stale.add(catchThrowable(() -> a.readPositions().has(created[0])));
        });

        group.tick(1f);

        assertThat(stale)
                .hasSize(4)
                .allSatisfy(failure -> assertThat(failure).isInstanceOf(IllegalArgumentException.class));
        assertThat(world.entityCount()).isEqualTo(1);
    }

    @Test
    void theContextGivesOneBufferPerMemberWhileTheEngineIsBuilt() {
        var contexts = new ArrayList<EngineContext>();
        var info = new SystemInfo("a.A", "run", 0, SIMULATION, true);
        var commands = new ArrayList<Commands>();
        new EngineImpl(
                world,
                new LinkedHashSet<>(List.of(new Contribution(info, context -> {
                    contexts.add(context);
                    commands.add(context.commands(info));
                    commands.add(context.commands(info));
                    commands.add(context.commands(new SystemInfo("a.A", "run", 0, SIMULATION)));
                    commands.add(context.commands(new SystemInfo("a.A", "other", 1, SIMULATION)));
                    return new GeneratedSystem[] {new ScriptedSystem(info, log)};
                }))),
                Set.of(),
                Set.of(),
                EngineConfig.defaults());

        assertThat(commands.get(1)).isSameAs(commands.get(0));
        assertThat(commands.get(2)).isSameAs(commands.get(0));
        assertThat(commands.get(3)).isNotSameAs(commands.get(0));
        var context = contexts.getFirst();
        assertThat(context.stores()).isSameAs(world.support());
        assertThat(info.flush()).isTrue();
        assertThatThrownBy(() -> context.commands(info))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("built");
    }

    @Test
    void aStoreOfAComponentWithoutDescriptorFailsEngineBuild() {
        var info = new SystemInfo("a.A", "run", 0, SIMULATION);
        var contribution = new Contribution(info, context -> {
            context.commands(info);
            // As the generated contribution looks up a store parameter's component, before creating the store.
            context.storeComponentId(info, "a.Missing");
            return new GeneratedSystem[] {new ScriptedSystem(info, log)};
        });

        assertThatThrownBy(() -> new EngineImpl(
                        world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#run uses component a.Missing, which has no descriptor: compile it with"
                        + " ecs-processor");
    }

    @Test
    void exhaustedBufferIdsFailEngineBuild() {
        world.bufferIds().next(Integer.MAX_VALUE);

        assertThatThrownBy(() -> engine(simulation("a.A"), simulation("b.B")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");
    }

    @Test
    void trimKeepsTheSystemsMatches() {
        var group = engine(simulation("a.A")).systems(Simulation.class);
        var system = members.getFirst().system();
        Store<Position> positions = world.store(Position.class);
        var entity = world.create();
        positions.add(entity, position(world, 1, 0));
        world.add(entity, Frozen.class);
        var tables = system.tableCount();

        world.trim();
        group.tick(1f);

        assertThat(system.tableCount()).isEqualTo(tables);
        // The root table has no Position.
        assertThat(world.tables().count()).isEqualTo(tables + 1);
        for (var i = 0; i < 20; i++) {
            positions.add(world.create(), position(world, i, 0));
        }
        group.tick(1f);
        assertThat(system.tableCount()).isEqualTo(tables);
        assertThat(x(world, entity)).isEqualTo(1f);
    }

    /// A system's place in a test engine.
    record Spec(String host, String group, boolean flush) {}

    /// A scripted system with its buffer and stores, created as a generated contribution creates them.
    record Member(
            ScriptedSystem system,
            Commands commands,
            PositionStore positions,
            PositionStore readPositions,
            HealthStore healths,
            FrozenStore frozen) {
        void step(ScriptedSystem.Step step) {
            system.step(step);
        }
    }
}
