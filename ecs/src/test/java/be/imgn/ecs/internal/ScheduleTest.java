package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/// The defined order and the engine-build checks, on synthetic metadata and descriptors.
class ScheduleTest {

    private static final String UPDATE = "g.Update";
    private static final String PRE = "g.PreUpdate";
    private static final String POST = "g.PostUpdate";
    private static final String RENDER = "g.Render";

    private final List<SystemInfo> systems = new ArrayList<>();
    private final List<PhaseDescriptor> phases = new ArrayList<>();

    private static OrderingConstraint before(String host, String method) {
        return new OrderingConstraint(true, host, method);
    }

    private static OrderingConstraint after(String host, String method) {
        return new OrderingConstraint(false, host, method);
    }

    private SystemInfo system(String host, String method, int index, String phase, OrderingConstraint... constraints) {
        var group = phase.equals(PRE) || phase.equals(POST) ? UPDATE : phase;
        for (var descriptor : phases) {
            if (descriptor.phase().equals(phase)) {
                group = descriptor.group();
            }
        }
        var info = new SystemInfo(host, method, index, group).withPhase(phase).withConstraints(constraints);
        systems.add(info);
        return info;
    }

    private SystemInfo flushing(String host, String method, int index, String group) {
        var info = new SystemInfo(host, method, index, group, true);
        systems.add(info);
        return info;
    }

    private void phase(String phase, String group, List<String> before, List<String> after) {
        phases.add(new Phase(phase, group, before, after));
    }

    private void lifecycle() {
        phase(PRE, UPDATE, List.of(UPDATE), List.of());
        phase(POST, UPDATE, List.of(), List.of(UPDATE));
    }

    private Schedule schedule() {
        return new Schedule(systems, phases);
    }

    private List<String> order(String group) {
        return names(schedule(), group);
    }

    private List<String> names(Schedule schedule, String group) {
        return Arrays.stream(schedule.order(group))
                .mapToObj(index -> systems.get(index).toString())
                .toList();
    }

    @Test
    void theTieBreakIsTheHostsBinaryNameThenTheDeclarationIndex() {
        system("b.B", "y", 1, UPDATE);
        system("a.A", "z", 3, UPDATE);
        system("b.B", "x", 0, UPDATE);
        system("a.A", "w", 2, UPDATE);
        system("a.A$Inner", "v", 0, UPDATE);

        assertThat(order(UPDATE)).containsExactly("a.A#w", "a.A#z", "a.A$Inner#v", "b.B#x", "b.B#y");
    }

    @Test
    void constraintsOverrideTheDeclarationOrder() {
        system("a.A", "first", 0, UPDATE, after("a.A", "second"));
        system("a.A", "second", 1, UPDATE);

        assertThat(order(UPDATE)).containsExactly("a.A#second", "a.A#first");
    }

    @Test
    void twoClassesInterleave() {
        // aim before collide; collide after every Movement system; explode after collide.
        system("game.Combat", "collide", 0, UPDATE, after("game.Movement", ""), before("game.Effects", "explode"));
        system("game.Combat", "aim", 1, UPDATE, before("game.Combat", "collide"));
        system("game.Movement", "move", 0, UPDATE);
        system("game.Movement", "turn", 1, UPDATE);
        system("game.Effects", "explode", 0, UPDATE);

        assertThat(order(UPDATE))
                .containsExactly(
                        "game.Combat#aim",
                        "game.Movement#move",
                        "game.Movement#turn",
                        "game.Combat#collide",
                        "game.Effects#explode");
    }

    @Test
    void theOrderDoesNotDependOnTheInputOrder() {
        lifecycle();
        system("game.Combat", "collide", 0, UPDATE, after("game.Movement", ""));
        system("game.Movement", "move", 0, UPDATE);
        system("z.Z", "early", 0, PRE);
        system("a.A", "late", 0, POST);
        system("game.Combat", "aim", 1, UPDATE, before("game.Combat", "collide"));
        var expected = order(UPDATE);

        Collections.reverse(systems);
        Collections.reverse(phases);

        assertThat(order(UPDATE)).isEqualTo(expected);
        assertThat(expected)
                .containsExactly(
                        "z.Z#early", "game.Combat#aim", "game.Movement#move", "game.Combat#collide", "a.A#late");
    }

    @Test
    void keylessNodesAreReleasedAsSoonAsTheyAreReady() {
        lifecycle();
        // a.A is in PostUpdate; without its phase it would run first. z.Z's PreUpdate exit releases the main phase
        // before any later system is picked.
        system("a.A", "post", 0, POST);
        system("m.M", "main", 0, UPDATE);
        system("z.Z", "pre", 0, PRE);

        assertThat(order(UPDATE)).containsExactly("z.Z#pre", "m.M#main", "a.A#post");
    }

    @Test
    void anEmptyPhaseStillOrdersItsNeighbours() {
        phase("g.Early", UPDATE, List.of("g.Middle"), List.of());
        phase("g.Middle", UPDATE, List.of(UPDATE), List.of());
        system("z.Z", "early", 0, "g.Early");
        system("a.A", "main", 0, UPDATE);

        assertThat(order(UPDATE)).containsExactly("z.Z#early", "a.A#main");
    }

    @Test
    void twoPhasesBeforeTheMainPhaseImposeNothingBetweenTheirSystems() {
        phase("g.One", UPDATE, List.of(UPDATE), List.of());
        phase("g.Two", UPDATE, List.of(UPDATE), List.of());
        system("b.B", "one", 0, "g.One");
        system("d.D", "one", 0, "g.One");
        system("a.A", "two", 0, "g.Two");
        system("c.C", "two", 0, "g.Two");
        system("a.A", "main", 1, UPDATE);

        assertThat(order(UPDATE)).containsExactly("a.A#two", "b.B#one", "c.C#two", "d.D#one", "a.A#main");
    }

    @Test
    void anUnconstrainedFlushSystemKeepsItsTieBreakPositionAndGetsBarrierEdges() {
        system("c.C", "late", 0, UPDATE);
        system("a.A", "early", 0, UPDATE);
        var flush = flushing("b.B", "spawn", 0, UPDATE);

        var schedule = schedule();

        assertThat(names(schedule, UPDATE)).containsExactly("a.A#early", "b.B#spawn", "c.C#late");
        assertThat(schedule.flushes(UPDATE)).containsExactly(1);
        var spawn = systems.indexOf(flush);
        assertThat(schedule.barriers(UPDATE)).containsExactly(new Schedule.Edge(1, spawn), new Schedule.Edge(spawn, 0));
    }

    @Test
    void eachGroupHasItsOwnOrder() {
        system("b.B", "update", 0, UPDATE);
        system("a.A", "render", 0, RENDER);
        system("a.A", "update", 1, UPDATE);

        var schedule = schedule();

        assertThat(schedule.groups()).containsExactly(RENDER, UPDATE);
        assertThat(names(schedule, UPDATE)).containsExactly("a.A#update", "b.B#update");
        assertThat(names(schedule, RENDER)).containsExactly("a.A#render");
        assertThat(schedule.order("g.Unknown")).isEmpty();
    }

    @Test
    void aGroupKnownOnlyFromAPhaseHasAnEmptyOrder() {
        phase(PRE, UPDATE, List.of(UPDATE), List.of());

        var schedule = schedule();

        assertThat(schedule.groups()).containsExactly(UPDATE);
        assertThat(schedule.order(UPDATE)).isEmpty();
        assertThat(schedule.groupOf(PRE)).isEqualTo(UPDATE);
        assertThat(schedule.groupOf(UPDATE)).isNull();
    }

    @Test
    void aCycleOfTwoSystemsIsNamedInOrder() {
        system("b.B", "y", 0, UPDATE, before("a.A", "x"));
        system("a.A", "x", 0, UPDATE, before("b.B", "y"));

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ordering cycle in group g.Update: a.A#x -> b.B#y -> a.A#x");
    }

    @Test
    void aCycleThroughAHostLevelConstraintNamesEverySystem() {
        system("a.A", "x", 0, UPDATE, after("b.B", ""));
        system("b.B", "y", 0, UPDATE);
        system("b.B", "z", 1, UPDATE, after("c.C", "w"));
        system("c.C", "w", 0, UPDATE, after("a.A", "x"));

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ordering cycle in group g.Update: a.A#x -> c.C#w -> b.B#z -> a.A#x");
    }

    @Test
    void aConstraintContradictingThePhaseOrderNamesThePhaseNodes() {
        lifecycle();
        system("a.A", "pre", 0, PRE, after("b.B", "post"));
        system("b.B", "post", 0, POST);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ordering cycle in group g.Update: a.A#pre -> exit of g.PreUpdate -> entry of g.Update"
                        + " -> exit of g.Update -> entry of g.PostUpdate -> b.B#post -> a.A#pre");
    }

    @Test
    void aCycleOfPhasesAloneIsNamed() {
        phase("g.One", UPDATE, List.of("g.Two"), List.of());
        phase("g.Two", UPDATE, List.of("g.One"), List.of());

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Ordering cycle in group g.Update: ")
                .hasMessageContaining("exit of g.One -> entry of g.Two")
                .hasMessageContaining("exit of g.Two -> entry of g.One");
    }

    // Engine-build checks, one per row of the milestone's table.

    @Test
    void aConstraintNamingAnAbsentHostHasNoEffect() {
        system("b.B", "x", 0, UPDATE, before("absent.Host", ""), after("absent.Host", "run"));
        system("a.A", "y", 0, UPDATE);

        assertThat(order(UPDATE)).containsExactly("a.A#y", "b.B#x");
    }

    @Test
    void aMethodNamingNoSystemOfAPresentHostFails() {
        system("a.A", "x", 0, UPDATE, before("b.B", "renamed"));
        system("b.B", "y", 0, UPDATE);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x's @Before(b.B, method = \"renamed\") names no system of b.B");
    }

    @Test
    void aPreciseTargetInAnotherGroupFails() {
        system("a.A", "x", 0, UPDATE, after("b.B", "y"));
        system("b.B", "y", 0, RENDER);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x is in group g.Update, but its @After(b.B, method = \"y\") names b.B#y, which"
                        + " is in group g.Render: a constraint orders systems of one group");
    }

    @Test
    void aPreciseTargetInAnotherPhaseOfTheGroupIsOrdered() {
        lifecycle();
        system("a.A", "x", 0, POST, after("b.B", "y"));
        system("b.B", "y", 0, POST);
        system("c.C", "z", 0, UPDATE, before("a.A", "x"));

        assertThat(order(UPDATE)).containsExactly("c.C#z", "b.B#y", "a.A#x");
    }

    @Test
    void aHostLevelTargetWithNoSystemInTheGroupAndPhaseFails() {
        lifecycle();
        system("a.A", "x", 0, UPDATE, after("b.B", ""));
        system("b.B", "y", 0, POST);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x's @After(b.B) names no system of b.B in group g.Update and phase g.Update:"
                        + " name a system of another phase with method = \"...\"");
    }

    @Test
    void aHostLevelTargetWithNoSystemInTheGroupFails() {
        system("a.A", "x", 0, UPDATE, after("b.B", ""));
        system("b.B", "y", 0, RENDER);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x's @After(b.B) names no system of b.B in group g.Update and phase g.Update:"
                        + " name a host with systems in group g.Update");
    }

    @Test
    void aSystemWhoseGroupIsNowAPhaseFails() {
        lifecycle();
        systems.add(new SystemInfo("a.A", "x", 0, PRE));

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x records group g.PreUpdate, which is now a phase of group g.Update: recompile"
                        + " a.A");
    }

    @Test
    void aPhaseWhoseGroupIsNowAPhaseFails() {
        lifecycle();
        phase("g.Early", PRE, List.of(PRE), List.of());

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Phase g.Early names group g.PreUpdate, which is now a phase of group g.Update: recompile"
                        + " g.Early");
    }

    @Test
    void aSystemInAPhaseWithoutDescriptorFails() {
        system("a.A", "x", 0, PRE);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x is in phase g.PreUpdate, which has no descriptor: compile it with"
                        + " ecs-processor");
    }

    @Test
    void aSystemWhoseGroupDiffersFromItsPhasesDescriptorFails() {
        phase(PRE, RENDER, List.of(RENDER), List.of());
        systems.add(new SystemInfo("a.A", "x", 0, UPDATE).withPhase(PRE));

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#x records group g.Update for phase g.PreUpdate, whose descriptor names group"
                        + " g.Render: recompile a.A");
    }

    @Test
    void aPhaseEntryNamingAnotherGroupsPhaseFails() {
        phase("g.PreRender", RENDER, List.of(RENDER), List.of());
        phase(PRE, UPDATE, List.of("g.PreRender"), List.of());

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Phase g.PreUpdate of group g.Update runs before phase g.PreRender, which belongs to group"
                        + " g.Render: a phase is ordered within its own group only");
    }

    @Test
    void aPhaseEntryNamingAnotherKnownGroupFails() {
        phase(POST, UPDATE, List.of(), List.of(RENDER));
        system("a.A", "draw", 0, RENDER);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Phase g.PostUpdate of group g.Update runs after group g.Render: a phase is ordered within"
                        + " its own group only");
    }

    @Test
    void aPhaseEntryNamingAnUnknownNameHasNoEffect() {
        phase(POST, UPDATE, List.of("absent.Phase"), List.of(UPDATE, RENDER));
        system("a.A", "post", 0, POST);
        system("b.B", "main", 0, UPDATE);

        // RENDER is unknown here: no system or descriptor names it as its group.
        assertThat(order(UPDATE)).containsExactly("b.B#main", "a.A#post");
    }

    @Test
    void twoDescriptorsForOnePhaseFail() {
        phase(PRE, UPDATE, List.of(UPDATE), List.of());
        phases.add(new Fallback(PRE, UPDATE, List.of(UPDATE), List.of()));

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Phase g.PreUpdate has two descriptors, " + Fallback.class.getName() + " and "
                        + Phase.class.getName() + ": remove the one not generated by ecs-processor");
    }

    @Test
    void aCycleAcrossSystemsAndPhasesFails() {
        lifecycle();
        system("a.A", "main", 0, UPDATE, before("b.B", "pre"));
        system("b.B", "pre", 0, PRE);

        assertThatThrownBy(this::schedule)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ordering cycle in group g.Update: a.A#main -> b.B#pre -> exit of g.PreUpdate"
                        + " -> entry of g.Update -> a.A#main");
    }

    @Test
    void tenThousandSystemsAreOrdered() {
        lifecycle();
        for (var i = 0; i < 10_000; i++) {
            var phase = i / 10 % 3 == 0 ? PRE : i / 10 % 3 == 1 ? UPDATE : POST;
            var host = "h.H" + (i / 10);
            if (i % 10 == 0) {
                system(host, "m" + i, i % 10, phase);
            } else {
                system(host, "m" + i, i % 10, phase, after(host, "m" + (i - (i % 10))));
            }
        }

        var schedule = schedule();

        assertThat(schedule.order(UPDATE)).hasSize(10_000);
    }

    @Test
    void systemsKnownButNotBuiltMakeTheirHostPresentButOrderNothing() {
        var move = system("a.A", "move", 0, UPDATE, after("b.B", "late"), after("b.B", ""));
        var late = system("b.B", "late", 0, UPDATE);

        var schedule = new Schedule(List.of(move), List.of(move, late), phases, List.of());

        assertThat(schedule.order(UPDATE)).containsExactly(0);
        assertThatThrownBy(() -> new Schedule(
                        List.of(move), List.of(move, system("b.B", "other", 1, UPDATE)), phases, List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System a.A#move's @After(b.B, method = \"late\") names no system of b.B");
        assertThatThrownBy(() -> new Schedule(List.of(move, late), List.of(move), phases, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("systems must be distinct instances, each of them in known");
    }

    @Test
    void thePhaseChecksRunAlone() {
        systems.add(new SystemInfo("a.A", "draw", 0, UPDATE).withPhase("g.Gone"));

        assertThatThrownBy(() -> Schedule.checkPhases(systems, phases))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "System a.A#draw is in phase g.Gone, which has no descriptor: compile it with ecs-processor");
    }

    /// A hand-written phase descriptor, as ecs-processor generates them.
    static final class Phase extends PhaseDescriptor {
        Phase(String phase, String group, List<String> before, List<String> after) {
            super(phase, group, before, after);
        }
    }

    /// A second class of descriptor, as a hand-written fallback beside a generated one.
    static final class Fallback extends PhaseDescriptor {
        Fallback(String phase, String group, List<String> before, List<String> after) {
            super(phase, group, before, after);
        }
    }
}
