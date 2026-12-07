package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.tests.ordering.Recorder;
import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// The engine-build checks of ordering constraints and phases, on modules compiled separately and then recompiled,
/// absent, or duplicated: what one compilation cannot see, engine build checks again.
class EngineBuildChecksTest {

    private static final JavaFileObject ARENA = group("Arena");
    private static final JavaFileObject STAGE = group("Stage");
    private static final JavaFileObject ARENA_LATE = TestCompiler.source("fixture.ArenaLate", """
            package fixture;

            import be.imgn.ecs.PhaseAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @PhaseAnnotation(group = Arena.class, after = Arena.class)
            @Target(ElementType.METHOD)
            public @interface ArenaLate {}
            """);

    @TempDir
    private Path directory;

    // The groups and a phase every fixture compiles against.
    private Path base() {
        return compile("base", List.of(), ARENA, STAGE, ARENA_LATE);
    }

    @Test
    void aConstraintNamingAnAbsentHostHasNoEffect() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena
                @After(fixture.target.Target.class)
                void act() {
                    recorder.add("User.act");
                }

                @Arena
                @Before(value = fixture.target.Target.class, method = "fire")
                void react() {
                    recorder.add("User.react");
                }
                """));

        assertThat(tick(List.of(base, user), "fixture.Arena")).containsExactly("User.act", "User.react");
    }

    @Test
    void aMethodTargetRenamedInARecompiledModuleFails() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena @After(value = fixture.target.Target.class, method = "fire") void act() {}
                """));
        var recompiled = compile("recompiled", List.of(base), target("@Arena void shoot() {}"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act's @After(fixture.target.Target, method = \"fire\") names no system of"
                        + " fixture.target.Target");
    }

    @Test
    void aMethodTargetRecompiledIntoAnotherGroupFails() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena @Before(value = fixture.target.Target.class, method = "fire") void act() {}
                """));
        var recompiled = compile("recompiled", List.of(base), target("@Stage void fire() {}"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act is in group fixture.Arena, but its @Before(fixture.target.Target,"
                        + " method = \"fire\") names fixture.target.Target#fire, which is in group fixture.Stage: a"
                        + " constraint orders systems of one group");
    }

    @Test
    void aHostLevelTargetRecompiledWithNoSystemLeftInThePhaseFails() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena @After(fixture.target.Target.class) void act() {}
                """));
        var recompiled = compile("recompiled", List.of(base), target("@ArenaLate void fire() {}"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act's @After(fixture.target.Target) names no system of"
                        + " fixture.target.Target in group fixture.Arena and phase fixture.Arena: name a system of"
                        + " another phase with method = \"...\"");
    }

    @Test
    void aMethodTargetRecompiledAsStandaloneFails() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena @Before(value = fixture.target.Target.class, method = "fire") void act() {}
                """));
        var recompiled = compile("recompiled", List.of(base), target("@be.imgn.ecs.Standalone void fire() {}"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act's @Before(fixture.target.Target, method = \"fire\") names"
                        + " fixture.target.Target#fire, which is @Standalone: standalone systems are not ordering"
                        + " targets");
    }

    @Test
    void aHostLevelTargetRecompiledWithOnlyStandaloneSystemsFails() {
        var base = base();
        var target = compile("target", List.of(base), target("@Arena void fire() {}"));
        var user = compile("user", List.of(base, target), user("""
                @Arena @After(fixture.target.Target.class) void act() {}
                """));
        var recompiled = compile(
                "recompiled",
                List.of(base),
                target("@be.imgn.ecs.Standalone void fire() {} @be.imgn.ecs.Standalone void aim() {}"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act's @After(fixture.target.Target) names no system of"
                        + " fixture.target.Target in group fixture.Arena and phase fixture.Arena: name a host with"
                        + " systems in group fixture.Arena");
    }

    @Test
    void aPhaseRecompiledWithoutTheProcessorFails() {
        var base = base();
        var phase = compile("phase", List.of(base), warmup("group = Arena.class, before = Arena.class"));
        var user = compile("user", List.of(base, phase), user("""
                @fixture.phase.Warmup void act() {}
                """));
        var recompiled = write(
                "recompiled",
                IsolatedFixture.compileWithoutEcsProcessor(
                        List.of(base), warmup("group = Arena.class, before = Arena.class")));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act is in phase fixture.phase.Warmup, which has no descriptor: compile it"
                        + " with ecs-processor");
    }

    @Test
    void aPhaseRecompiledIntoAnotherGroupFails() {
        var base = base();
        var phase = compile("phase", List.of(base), warmup("group = Arena.class, before = Arena.class"));
        var user = compile("user", List.of(base, phase), user("""
                @fixture.phase.Warmup void act() {}
                """));
        var recompiled = compile("recompiled", List.of(base), warmup("group = Stage.class, before = Stage.class"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act records group fixture.Arena for phase fixture.phase.Warmup, whose"
                        + " descriptor names group fixture.Stage: recompile fixture.user.User");
    }

    @Test
    void aGroupRecompiledIntoAPhaseFails() {
        var base = base();
        var intro = compile("intro", List.of(base), intro("@GroupingAnnotation"));
        var user = compile("user", List.of(base, intro), user("""
                @fixture.intro.Intro void act() {}
                """));
        var recompiled = compile(
                "recompiled", List.of(base), intro("@PhaseAnnotation(group = Arena.class, before = Arena.class)"));

        assertFailsEngineBuild(
                List.of(base, user, recompiled),
                "System fixture.user.User#act records group fixture.intro.Intro, which is now a phase of group"
                        + " fixture.Arena: recompile fixture.user.User");
    }

    // Warmup runs after Intro, a phase of the same group when Warmup was compiled; Intro is then recompiled into
    // another group.
    @Test
    void aPhaseEntryRecompiledToNameAnotherGroupsPhaseFails() {
        var base = base();
        var intro =
                compile("intro", List.of(base), intro("@PhaseAnnotation(group = Arena.class, before = Arena.class)"));
        var phase = compile(
                "phase", List.of(base, intro), warmup("group = Arena.class, after = fixture.intro.Intro.class"));
        var recompiled = compile(
                "recompiled", List.of(base), intro("@PhaseAnnotation(group = Stage.class, before = Stage.class)"));

        assertFailsEngineBuild(
                List.of(base, phase, recompiled),
                "Phase fixture.phase.Warmup of group fixture.Arena runs after phase fixture.intro.Intro, which belongs"
                        + " to group fixture.Stage: a phase is ordered within its own group only");
    }

    // Intro is recompiled into a group of its own: Warmup's entry then names another group's key, which fails while a
    // system of that group is present, and has no effect otherwise.
    @Test
    void aPhaseEntryRecompiledToNameAnotherGroupsKeyFailsOnlyWhileThatGroupIsPresent() {
        var base = base();
        var intro =
                compile("intro", List.of(base), intro("@PhaseAnnotation(group = Arena.class, before = Arena.class)"));
        var phase = compile(
                "phase", List.of(base, intro), warmup("group = Arena.class, after = fixture.intro.Intro.class"));
        var recompiled = compile("recompiled", List.of(base), intro("@GroupingAnnotation"));
        var introducer =
                compile("introducer", List.of(base, recompiled), TestCompiler.source("fixture.show.Show", """
                package fixture.show;

                import fixture.intro.Intro;

                public final class Show {
                    @Intro void open() {}
                }
                """));

        assertFailsEngineBuild(
                List.of(base, phase, recompiled, introducer),
                "Phase fixture.phase.Warmup of group fixture.Arena runs after group fixture.intro.Intro: a phase is"
                        + " ordered within its own group only");
        assertThat(tick(List.of(base, phase, recompiled), "fixture.Arena")).isEmpty();
    }

    @Test
    void aPhaseEntryNamingAPhaseOfAnAbsentModuleHasNoEffect() {
        var base = base();
        var intro =
                compile("intro", List.of(base), intro("@PhaseAnnotation(group = Arena.class, before = Arena.class)"));
        var phase = compile(
                "phase", List.of(base, intro), warmup("group = Arena.class, after = fixture.intro.Intro.class"));
        var user = compile("user", List.of(base, phase), user("""
                @fixture.phase.Warmup
                void act() {
                    recorder.add("User.act");
                }
                """));

        assertThat(tick(List.of(base, phase, user), "fixture.Arena")).containsExactly("User.act");
    }

    @Test
    void aHandWrittenDescriptorBesideTheGeneratedOneFails() {
        var base = base();
        var phase = compile("phase", List.of(base), warmup("group = Arena.class, before = Arena.class"));
        var duplicate = compile("duplicate", List.of(base, phase), TestCompiler.source("fixture.extra.Duplicate", """
                package fixture.extra;

                import be.imgn.ecs.spi.PhaseDescriptor;
                import be.imgn.inject.Inject;
                import be.imgn.inject.IntoSet;
                import java.util.List;

                @IntoSet(PhaseDescriptor.class)
                public final class Duplicate extends PhaseDescriptor {
                    @Inject
                    public Duplicate() {
                        super("fixture.phase.Warmup", "fixture.Arena", List.of("fixture.Arena"), List.of());
                    }
                }
                """));

        assertFailsEngineBuild(
                List.of(base, phase, duplicate),
                "Phase fixture.phase.Warmup has two descriptors, fixture.extra.Duplicate and"
                        + " fixture.phase.$Warmup$$Phase: remove the one not generated by ecs-processor");
    }

    // Each host is recompiled against the other's first version, which has no constraint, so neither compilation sees
    // the cycle.
    @Test
    void aCrossModuleOrderingCycleFails() {
        var base = base();
        var alpha = compile("alpha", List.of(base), alpha(""));
        var beta = compile("beta", List.of(base), beta(""));
        var alpha2 = compile("alpha2", List.of(base, beta), alpha("@Before(fixture.b.Beta.class)"));
        var beta2 = compile("beta2", List.of(base, alpha), beta("@Before(fixture.a.Alpha.class)"));

        assertFailsEngineBuild(
                List.of(base, alpha2, beta2),
                "Ordering cycle in group fixture.Arena: fixture.a.Alpha#first -> fixture.b.Beta#second ->"
                        + " fixture.a.Alpha#first");
    }

    // Early runs after Late, compiled while Late ran before Arena; Late is then recompiled to run after Arena, while
    // Early runs before it.
    @Test
    void aCrossModulePhaseCycleFails() {
        var base = base();
        var late = compile("late", List.of(base), late("before = Arena.class"));
        var early = compile("early", List.of(base, late), TestCompiler.source("fixture.e.Early", """
                package fixture.e;

                import be.imgn.ecs.PhaseAnnotation;
                import fixture.Arena;
                import fixture.l.Late;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @PhaseAnnotation(group = Arena.class, before = Arena.class, after = Late.class)
                @Target(ElementType.METHOD)
                public @interface Early {}
                """));
        var late2 = compile("late2", List.of(base), late("after = Arena.class"));

        assertThatThrownBy(() -> tick(List.of(base, early, late2), "fixture.Arena"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Ordering cycle in group fixture.Arena: exit of fixture.Arena -> entry of fixture.l.Late"
                        + " -> exit of fixture.l.Late -> entry of fixture.e.Early -> exit of fixture.e.Early"
                        + " -> entry of fixture.Arena -> exit of fixture.Arena");
    }

    private Path compile(String name, List<Path> classPath, JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(classPath, sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return write(name, compilation);
    }

    private Path write(String name, Compilation compilation) {
        assertThat(compilation).succeeded();
        return IsolatedFixture.write(compilation, directory.resolve(name));
    }

    private static void assertFailsEngineBuild(List<Path> classes, String message) {
        IsolatedFixture.run(
                classes,
                injector -> assertThatThrownBy(() -> injector.getInstance(Engine.class))
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage(message));
    }

    // Builds an engine over the fixtures, ticks a group of theirs, and returns what its systems recorded.
    private static List<String> tick(List<Path> classes, String group) {
        var entries = new ArrayList<String>();
        IsolatedFixture.run(classes, injector -> {
            var engine = injector.getInstance(Engine.class);
            engine.systems(IsolatedFixture.load(group).asSubclass(Annotation.class))
                    .tick(1);
            entries.addAll(injector.getInstance(Recorder.class).entries());
        });
        return entries;
    }

    private static JavaFileObject target(String systems) {
        return TestCompiler.source("fixture.target.Target", """
                package fixture.target;

                import fixture.Arena;
                import fixture.ArenaLate;
                import fixture.Stage;

                public final class Target {
                    %s
                }
                """.formatted(systems));
    }

    private static JavaFileObject user(String systems) {
        return TestCompiler.source("fixture.user.User", """
                package fixture.user;

                import be.imgn.ecs.After;
                import be.imgn.ecs.Before;
                import be.imgn.ecs.tests.ordering.Recorder;
                import be.imgn.inject.Inject;
                import fixture.Arena;

                public final class User {
                    private final Recorder recorder;

                    @Inject
                    public User(Recorder recorder) {
                        this.recorder = recorder;
                    }

                    %s
                }
                """.formatted(systems));
    }

    private static JavaFileObject warmup(String elements) {
        return TestCompiler.source("fixture.phase.Warmup", """
                package fixture.phase;

                import be.imgn.ecs.PhaseAnnotation;
                import fixture.Arena;
                import fixture.Stage;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @PhaseAnnotation(%s)
                @Target(ElementType.METHOD)
                public @interface Warmup {}
                """.formatted(elements));
    }

    private static JavaFileObject intro(String annotation) {
        return TestCompiler.source("fixture.intro.Intro", """
                package fixture.intro;

                import be.imgn.ecs.GroupingAnnotation;
                import be.imgn.ecs.PhaseAnnotation;
                import fixture.Arena;
                import fixture.Stage;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                %s
                @Target(ElementType.METHOD)
                public @interface Intro {}
                """.formatted(annotation));
    }

    private static JavaFileObject late(String elements) {
        return TestCompiler.source("fixture.l.Late", """
                package fixture.l;

                import be.imgn.ecs.PhaseAnnotation;
                import fixture.Arena;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @PhaseAnnotation(group = Arena.class, %s)
                @Target(ElementType.METHOD)
                public @interface Late {}
                """.formatted(elements));
    }

    private static JavaFileObject alpha(String constraint) {
        return TestCompiler.source("fixture.a.Alpha", """
                package fixture.a;

                import be.imgn.ecs.Before;
                import fixture.Arena;

                public final class Alpha {
                    @Arena
                    %s
                    void first() {}
                }
                """.formatted(constraint));
    }

    private static JavaFileObject beta(String constraint) {
        return TestCompiler.source("fixture.b.Beta", """
                package fixture.b;

                import be.imgn.ecs.Before;
                import fixture.Arena;

                public final class Beta {
                    @Arena
                    %s
                    void second() {}
                }
                """.formatted(constraint));
    }

    private static JavaFileObject group(String name) {
        return TestCompiler.source("fixture." + name, """
                package fixture;

                import be.imgn.ecs.GroupingAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @GroupingAnnotation
                @Target(ElementType.METHOD)
                public @interface %s {}
                """.formatted(name));
    }
}
