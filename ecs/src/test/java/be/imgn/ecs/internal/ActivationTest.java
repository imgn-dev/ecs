package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.components.PositionStore;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.ScriptedSystem;
import be.imgn.ecs.systems.Simulation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/// Handles, activation and a system's own tick, over hand-written systems.
class ActivationTest {

    private static final String SIMULATION = Simulation.class.getName();
    private static final String OTHER = Other.class.getName();
    private static final String ALPHA = Alpha.class.getName();
    private static final String BETA = Beta.class.getName();
    private static final String TOGGLE_IN_TICK =
            "Systems cannot be activated or deactivated during a tick: record it through Commands";

    private final WorldImpl world = Fixtures.world();
    private final List<String> log = new ArrayList<>();
    private final List<Member> members = new ArrayList<>();
    private final Alpha alpha = new Alpha();
    private final Beta beta = new Beta();

    private static Spec spec(String host, String method, String group) {
        return new Spec(host, method, group, false);
    }

    private static Spec flushing(String host, String method) {
        return new Spec(host, method, SIMULATION, true);
    }

    private static Spec standalone(String host, String method) {
        return new Spec(host, method, null, false);
    }

    private EngineImpl engine(Spec... specs) {
        return engine(world, specs);
    }

    private EngineImpl engine(WorldImpl world, Spec... specs) {
        var infos = new ArrayList<SystemInfo>();
        for (var i = 0; i < specs.length; i++) {
            var spec = specs[i];
            infos.add(new SystemInfo(spec.host(), spec.method(), i, spec.group(), spec.flush()));
        }
        var contribution = new Contribution(infos, context -> {
            for (var info : infos) {
                var host = info.host().equals(ALPHA) ? alpha : info.host().equals(BETA) ? beta : new Object();
                members.add(new Member(new ScriptedSystem(info, host, log), context.commands(info)));
            }
            return members.stream().map(Member::system).toArray(GeneratedSystem[]::new);
        });
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());
    }

    private Member member(String method) {
        return members.stream()
                .filter(member -> member.system().info().method().equals(method))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void handlesOfOneSystemAreEqualAndTypedByTheirHost() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), spec(ALPHA, "b", SIMULATION), standalone(BETA, "s"));

        var a = engine.system(Alpha.class, "a");
        var again = engine.system(Alpha.class, "a");
        var b = engine.system(Alpha.class, "b");

        assertThat(a).isEqualTo(again).hasSameHashCodeAs(again).isNotEqualTo(b);
        assertThat(a.bean()).isSameAs(alpha);
        assertThat(a.group()).containsSame(engine.systems(Simulation.class));
        assertThat(a.group()).isSameAs(a.group());
        assertThat(engine.system(Beta.class, "s").group()).isEmpty();
        assertThat(engine.hasSystem(Alpha.class, "a")).isTrue();
        assertThat(engine.hasSystem(Beta.class, "s")).isTrue();
        assertThat(engine.hasSystem(Alpha.class, "s")).isFalse();
        assertThatThrownBy(() -> engine.system(Alpha.class, "s"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No system " + ALPHA + "#s");
        assertThatThrownBy(() -> engine.system(SubAlpha.class, "a")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsNull() {
        var engine = engine(spec(ALPHA, "a", SIMULATION));
        var commands = member("a").commands();

        assertThatThrownBy(() -> engine.system(null, "a")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engine.system(Alpha.class, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engine.hasSystem(null, "a")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> engine.systems(Simulation.class).host(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> commands.activate(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> commands.deactivate(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void aBeanThatIsNotAnInstanceOfTheClassFailsTheLookup() {
        // The system records Alpha as its host but holds a Beta, as a class of another loader would look.
        var contribution = Contribution.of(new ScriptedSystem(new SystemInfo(ALPHA, "a", 0, SIMULATION), beta, log));
        var engine = new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), Set.of(), Set.of(), EngineConfig.defaults());

        assertThatThrownBy(() -> engine.system(Alpha.class, "a"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has no host instance of " + Alpha.class);
        assertThatThrownBy(() -> engine.systems(Simulation.class).host(Alpha.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hostHandlesToggleTheHostsSystemsInTheirGroupOnly() {
        var engine = engine(
                spec(ALPHA, "a", SIMULATION),
                spec(ALPHA, "b", SIMULATION),
                spec(ALPHA, "c", OTHER),
                spec(BETA, "d", SIMULATION));
        var group = engine.systems(Simulation.class);
        var host = group.host(Alpha.class);

        assertThat(host).isEqualTo(group.host(Alpha.class)).hasSameHashCodeAs(group.host(Alpha.class));
        assertThat(host).isNotEqualTo(engine.systems(Other.class).host(Alpha.class));
        assertThat(host.bean()).isSameAs(alpha);
        assertThat(host.isActive()).isTrue();
        engine.system(Alpha.class, "a").deactivate();
        assertThat(host.isActive()).isFalse();
        host.deactivate();
        group.tick(1f);
        engine.systems(Other.class).tick(1f);
        assertThat(log).containsExactly(BETA + "#d", ALPHA + "#c");
        host.activate();
        assertThat(engine.system(Alpha.class, "a").isActive()).isTrue();
        assertThatThrownBy(() -> group.host(Other.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(Other.class.getName() + " has no system in group " + SIMULATION);
    }

    @Test
    void handlesCannotToggleDuringATick() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), standalone(BETA, "s"));
        var a = engine.system(Alpha.class, "a");
        var host = engine.systems(Simulation.class).host(Alpha.class);
        var thrown = new ArrayList<Throwable>();
        member("a").system().step(() -> {
            thrown.add(catchThrowable(a::deactivate));
            thrown.add(catchThrowable(host::activate));
        });
        member("s").system().step(() -> thrown.add(catchThrowable(a::activate)));

        engine.systems(Simulation.class).tick(1f);
        engine.system(Beta.class, "s").tick(1f);

        assertThat(thrown)
                .hasSize(3)
                .allSatisfy(throwable -> assertThat(throwable)
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage(TOGGLE_IN_TICK));
        assertThat(a.isActive()).isTrue();
    }

    @Test
    void activationOperationsApplyInRecordOrderAtTheFlush() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), spec(BETA, "b", SIMULATION), spec(BETA, "c", OTHER));
        var b = engine.system(Beta.class, "b");
        var c = engine.system(Beta.class, "c");
        var host = engine.systems(Other.class).host(Beta.class);
        var commands = member("a").commands();
        member("a").system().step(() -> {
            commands.deactivate(b);
            commands.activate(b);
            commands.deactivate(c);
            commands.activate(host);
            commands.deactivate(host);
        });

        engine.systems(Simulation.class).tick(1f);

        assertThat(b.isActive()).isTrue();
        assertThat(c.isActive()).isFalse();
        assertThat(log).containsExactly(ALPHA + "#a", BETA + "#b");
    }

    @Test
    void aDeactivationAppliesAtTheEndOfTheTickOrAtAnEarlierFlush() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), spec(BETA, "b", SIMULATION));
        var b = engine.system(Beta.class, "b");
        member("a").system().step(() -> member("a").commands().deactivate(b));

        engine.systems(Simulation.class).tick(1f);
        assertThat(log).containsExactly(ALPHA + "#a", BETA + "#b");
        log.clear();
        engine.systems(Simulation.class).tick(1f);
        assertThat(log).containsExactly(ALPHA + "#a");
    }

    @Test
    void anInactiveFlushSystemStillFlushes() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), flushing(BETA, "f"), spec(BETA, "z", SIMULATION));
        var roots = new ArrayList<Integer>();
        member("a").system().step(() -> member("a").commands().create());
        member("z").system().step(() -> roots.add(world.tables().root().size()));
        engine.system(Beta.class, "f").deactivate();

        engine.systems(Simulation.class).tick(1f);

        assertThat(log).containsExactly(ALPHA + "#a", BETA + "#z");
        assertThat(roots).containsExactly(1);
    }

    @Test
    void anInactiveSystemIsSkippedAndTheOthersKeepTheDefinedOrder() {
        var engine = engine(
                spec(ALPHA, "a", SIMULATION),
                spec(ALPHA, "b", SIMULATION),
                spec(BETA, "c", SIMULATION),
                spec(BETA, "d", SIMULATION));
        engine.system(Alpha.class, "b").deactivate();
        engine.system(Beta.class, "d").deactivate();

        engine.systems(Simulation.class).tick(1f);

        assertThat(log).containsExactly(ALPHA + "#a", BETA + "#c");
    }

    @Test
    void aHandleOfAnotherEngineIsRejectedAtRecordTime() {
        var engine = engine(spec(ALPHA, "a", SIMULATION));
        var other = new ActivationTest().engine(spec(BETA, "b", SIMULATION));
        var foreign = other.system(Beta.class, "b");
        var thrown = new ArrayList<Throwable>();
        member("a")
                .system()
                .step(() ->
                        thrown.add(catchThrowable(() -> member("a").commands().deactivate(foreign))));

        engine.systems(Simulation.class).tick(1f);

        assertThat(thrown).singleElement().isInstanceOf(IllegalArgumentException.class);
        assertThat(foreign.isActive()).isTrue();
    }

    @Test
    void recordingAnActivationChecksRecordingBeforeTheEngine() {
        var engine = engine(spec(ALPHA, "a", SIMULATION));
        var foreign = new ActivationTest().engine(spec(BETA, "b", SIMULATION)).system(Beta.class, "b");
        var commands = member("a").commands();

        assertThatThrownBy(() -> commands.deactivate(foreign)).isInstanceOf(IllegalStateException.class);
        assertThat(engine.system(Alpha.class, "a").isActive()).isTrue();
    }

    @Test
    void anActivationOperationSplitsARunOfOneEntity() {
        var engine = engine(spec(ALPHA, "a", SIMULATION));
        var a = engine.system(Alpha.class, "a");
        var entity = world.create();
        var buffer = CommandBuffer.newBuffer(world);
        var positions =
                new PositionStore(world.support(), Fixtures.id(world, Position.class), false, buffer.commands());
        buffer.recording(true);
        buffer.recordActivation(a, false);
        positions.add(buffer.commands(), entity, Fixtures.position(world, 1, 2));
        buffer.recordActivation(a, true);
        buffer.recordActivation(a, false);
        positions.remove(buffer.commands(), entity);
        positions.add(buffer.commands(), entity, Fixtures.position(world, 3, 4));
        buffer.recording(false);

        world.flusher().flush(new CommandBuffer[] {buffer}, 0, 1);

        assertThat(a.isActive()).isFalse();
        assertThat(Fixtures.x(world, entity)).isEqualTo(3f);
        assertThat(buffer.size()).isZero();
    }

    @Test
    void aThrowingSystemDiscardsItsActivationOperations() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), spec(BETA, "b", SIMULATION));
        var b = engine.system(Beta.class, "b");
        member("a").system().step(() -> {
            member("a").commands().deactivate(b);
            throw new IllegalStateException("boom");
        });

        assertThatThrownBy(() -> engine.systems(Simulation.class).tick(1f)).hasMessage("boom");
        member("a").system().step(() -> {});
        engine.systems(Simulation.class).tick(1f);

        assertThat(b.isActive()).isTrue();
    }

    @Test
    void theWorldsBufferAppliesActivationsAtTheLastCursorClose() {
        var engine = engine(spec(ALPHA, "a", SIMULATION));
        var a = engine.system(Alpha.class, "a");
        world.add(world.create(), Fixtures.position(world, 0, 0));
        var query = world.query(Aspect.with(Position.class));

        try (var cursor = query.cursor()) {
            a.deactivate();
            a.activate();
            assertThat(cursor.next()).isTrue();
            world.commands().deactivate(a);
            assertThat(a.isActive()).isTrue();
        }

        assertThat(a.isActive()).isFalse();
    }

    @Test
    void ticksCheckTheDeltaThenARunningTickThenAnOpenCursor() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), standalone(BETA, "s"));
        var group = engine.systems(Simulation.class);
        var s = engine.system(Beta.class, "s");
        var thrown = new ArrayList<Throwable>();
        member("a").system().step(() -> {
            thrown.add(catchThrowable(() -> group.tick(-1f)));
            thrown.add(catchThrowable(() -> s.tick(Float.NaN)));
            thrown.add(catchThrowable(() -> s.tick(1f)));
        });
        group.tick(1f);
        assertThat(thrown)
                .extracting(throwable -> (Object) throwable.getClass())
                .containsExactly(
                        IllegalArgumentException.class, IllegalArgumentException.class, IllegalStateException.class);

        world.add(world.create(), Fixtures.position(world, 0, 0));
        try (var cursor = world.query(Aspect.with(Position.class)).cursor()) {
            assertThat(cursor.next()).isTrue();
            assertThatThrownBy(() -> group.tick(Float.POSITIVE_INFINITY)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> s.tick(-0.5f)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> s.tick(1f))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("A cursor opened between ticks is open: close it before ticking");
        }

        s.deactivate();
        assertThatThrownBy(() -> s.tick(-1f)).isInstanceOf(IllegalArgumentException.class);
        log.clear();
        s.tick(1f);
        assertThat(log).isEmpty();
    }

    @Test
    void aSystemsOwnTickRunsItOnceThenAppliesItsCommands() {
        var engine = engine(spec(ALPHA, "a", SIMULATION), spec(BETA, "b", SIMULATION), standalone(BETA, "s"));
        var roots = new ArrayList<Integer>();
        member("a").system().step(() -> {
            roots.add(world.tables().root().size());
            member("a").commands().create();
        });

        engine.system(Alpha.class, "a").tick(1f);
        engine.system(Beta.class, "s").tick(1f);

        assertThat(log).containsExactly(ALPHA + "#a", BETA + "#s");
        assertThat(roots).containsExactly(0);
        assertThat(world.tables().root().size()).isEqualTo(1);
    }

    @Test
    void aFailedOwnTickDiscardsItsBufferAndTheNextTickRunsNormally() {
        var engine = engine(standalone(ALPHA, "s"));
        var s = engine.system(Alpha.class, "s");
        member("s").system().step(() -> {
            member("s").commands().create();
            throw new IllegalStateException("boom");
        });

        assertThatThrownBy(() -> s.tick(1f)).hasMessage("boom");
        assertThat(world.tables().root().size()).isZero();
        assertThat(world.ticking()).isFalse();
        member("s").system().step(() -> member("s").commands().create());
        s.tick(1f);

        assertThat(world.tables().root().size()).isEqualTo(1);
    }

    @Test
    void standaloneSystemsFormNoGroupButMatchTables() {
        var engine = engine(standalone(ALPHA, "s"));

        assertThatThrownBy(() -> engine.systems(Standalone.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Standalone systems form no group: tick each one through engine.system(host, method)");
        engine.systems(Simulation.class).tick(1f);
        assertThat(log).isEmpty();
    }

    @Test
    void aPreciseConstraintNamingAStandaloneSystemFailsEngineBuild() {
        var standalone = new SystemInfo(BETA, "s", 0, null);
        var constrained =
                new SystemInfo(ALPHA, "a", 0, SIMULATION).withConstraints(new OrderingConstraint(true, BETA, "s"));

        assertThatThrownBy(() -> new Schedule(List.of(constrained, standalone), List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System " + ALPHA + "#a's @Before(" + BETA + ", method = \"s\") names " + BETA
                        + "#s, which is @Standalone: standalone systems are not ordering targets");
    }

    @Test
    void aHostLevelConstraintCountsOnlyGroupedSystems() {
        var standalone = new SystemInfo(BETA, "s", 0, null);
        var constrained =
                new SystemInfo(ALPHA, "a", 0, SIMULATION).withConstraints(new OrderingConstraint(false, BETA, ""));

        assertThatThrownBy(() -> new Schedule(List.of(constrained, standalone), List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System " + ALPHA + "#a's @After(" + BETA + ") names no system of " + BETA + " in group "
                        + SIMULATION + " and phase " + SIMULATION + ": name a host with systems in group "
                        + SIMULATION);

        var grouped = new SystemInfo(BETA, "g", 1, SIMULATION);
        var schedule = new Schedule(List.of(constrained, standalone, grouped), List.of());
        assertThat(schedule.order(SIMULATION)).containsExactly(2, 0);
        assertThat(schedule.groups()).containsExactly(SIMULATION);
    }

    /// A second group.
    @Target(ElementType.METHOD)
    @interface Other {}

    /// A host.
    static class Alpha {}

    /// Another host.
    static final class Beta {}

    /// A subclass of a host, which declares no system itself.
    static final class SubAlpha extends Alpha {}

    /// A system's place in a test engine; a `null` group makes it standalone.
    record Spec(String host, String method, @Nullable String group, boolean flush) {}

    /// A scripted system with its buffer.
    record Member(ScriptedSystem system, Commands commands) {}
}
