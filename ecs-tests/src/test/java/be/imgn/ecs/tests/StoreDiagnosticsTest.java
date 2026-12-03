package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import org.junit.jupiter.api.Test;

/// The milestone's compile note and errors on a host using the module's components, compiled separately with both
/// processors against the runtime itself: the processor learns from the compiled components which are tags, which
/// have fields, and that they have their stores.
class StoreDiagnosticsTest {

    @Test
    void writableStoreBesideAWritableAccessorComponent() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.Store;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Simulation;

                public final class Doubtful {
                    @Simulation
                    void a(Position p, Store<Position> positions) {}
                }
                """));

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .hadNoteContaining("The store positions and p both write Position: store writes to the current"
                        + " entity mix with the writes through p; make one of them @Read if it only reads")
                .onLine(9);
    }

    @Test
    void writableStoreBesideAWritableFieldComponent() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.Store;
                import be.imgn.ecs.tests.components.Health;
                import be.imgn.ecs.tests.components.Simulation;

                public final class Doubtful {
                    @Simulation
                    void a(Health health, Store<Health> healths) {}
                }
                """));

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .hadNoteContaining("The store healths and health both write Health: a store write to the current"
                        + " entity is overwritten when health is written back after the call")
                .onLine(9);
    }

    @Test
    void tagAsAComponentParameter() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.tests.components.Enemy;
                import be.imgn.ecs.tests.components.Simulation;

                public final class Doubtful {
                    @Simulation
                    void b(Enemy enemy) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining("Enemy is a tag, which has no value to pass to a system: use Store<Enemy> to test,"
                        + " add or remove it")
                .onLine(8);
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void storeOfANonComponent() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Doubtful", """
                package fixture;

                import be.imgn.ecs.Store;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.components.Simulation;

                public final class Doubtful {
                    @Simulation
                    void c(Position p, Store<String> s) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining("A Store holds a component, and java.lang.String is not a component")
                .onLine(9);
        assertThat(compilation).hadErrorCount(1);
    }
}
