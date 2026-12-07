package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import org.junit.jupiter.api.Test;

/// The milestone's aspect errors on hosts using the module's components and its reusable aspect, compiled separately
/// with both processors against the runtime itself: the processor reads the compiled components, tags among them,
/// and the compiled aspect annotation.
class AspectDiagnosticsTest {

    @Test
    void theMilestonesImpossibleSystems() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Impossible", """
                package fixture;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.Query;
                import be.imgn.ecs.With;
                import be.imgn.ecs.Without;
                import be.imgn.ecs.tests.components.Dead;
                import be.imgn.ecs.tests.components.Frozen;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Simulation;
                import be.imgn.ecs.tests.components.Velocity;
                import org.jspecify.annotations.Nullable;

                public final class Impossible {
                    @Simulation @With(Frozen.class) @Without(Frozen.class)
                    void a(Position p) {}
                    @Simulation @Without(Velocity.class)
                    void b(Position p, Velocity v) {}
                    @Simulation
                    void c(@Nullable Position p) {}
                    @Simulation
                    void d(Position p, Query all) {}
                    @Simulation @Without(Dead.class)
                    void e(@EntityId long entity, Commands commands) {}
                    @Simulation @With(Velocity.class)
                    void f(Position p, @Nullable Velocity v) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining(
                        "The aspect of the system a both requires and excludes Frozen, so it can never match")
                .onLine(17);
        assertThat(compilation)
                .hadErrorContaining("v takes Velocity, which the aspect excludes")
                .onLine(19);
        assertThat(compilation)
                .hadErrorContaining("Every component parameter of c is @Nullable, and its aspect requires nothing")
                .onLine(21);
        assertThat(compilation)
                .hadErrorContaining("The Query all needs an aspect that requires a component")
                .onLine(23);
        assertThat(compilation)
                .hadErrorContaining(
                        "The aspect of e requires nothing and only excludes, so e would be a no-entity system")
                .onLine(25);
        assertThat(compilation)
                .hadErrorContaining("Velocity is required by the aspect, so v is never null: remove @Nullable")
                .onLine(27);
        assertThat(compilation).hadErrorCount(6);
    }

    @Test
    void theCompiledReusableAspectExcludesWhatTheMethodRequires() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.With;
                import be.imgn.ecs.tests.ActiveEnemy;
                import be.imgn.ecs.tests.components.Dead;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Simulation;

                public final class Doubtful {
                    @Simulation
                    @ActiveEnemy
                    @With(Dead.class)
                    void a(Position p) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining("The aspect of the system a both requires and excludes Dead")
                .onLine(13);
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void anOptionalCompiledTag() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.tests.components.Enemy;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Simulation;
                import org.jspecify.annotations.Nullable;

                public final class Doubtful {
                    @Simulation
                    void a(Position p, @Nullable Enemy enemy) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining("Enemy is a tag, which has no value to pass to a system: use Store<Enemy> to test,"
                        + " add or remove it")
                .onLine(10);
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void aspectsOverCompiledComponentsCompileWithoutWarnings() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Fine", """
                package fixture;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.Query;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.With;
                import be.imgn.ecs.WithAny;
                import be.imgn.ecs.tests.ActiveEnemy;
                import be.imgn.ecs.tests.components.Burning;
                import be.imgn.ecs.tests.components.Dead;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Poisoned;
                import be.imgn.ecs.tests.components.Simulation;
                import be.imgn.ecs.tests.components.Velocity;
                import org.jspecify.annotations.Nullable;

                public final class Fine {
                    @Simulation
                    @With(Dead.class)
                    void bury(@EntityId long entity, Commands commands) {}

                    @Simulation
                    @WithAny({Burning.class, Poisoned.class})
                    void drift(@Nullable Position p, @Nullable @Read Velocity v, @ActiveEnemy Query enemies) {}
                }
                """));

        assertThat(compilation).succeeded().hadNoWarnings();
    }
}
