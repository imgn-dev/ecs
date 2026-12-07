package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import org.junit.jupiter.api.Test;

/// The milestone's ordering and phase errors on the runtime's own annotations, its shipped groups and phases, and a
/// host of the module read from its class file.
class OrderingDiagnosticsTest {

    @Test
    void theMilestonesMisplacedPhase() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.MisplacedPhase", """
                package fixture;

                import be.imgn.ecs.PhaseAnnotation;
                import be.imgn.ecs.Render;
                import be.imgn.ecs.Update;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Retention;
                import java.lang.annotation.RetentionPolicy;
                import java.lang.annotation.Target;

                @PhaseAnnotation(group = Update.class, after = Render.class)
                @Retention(RetentionPolicy.SOURCE)
                @Target(ElementType.METHOD)
                public @interface MisplacedPhase {}
                """));

        assertThat(compilation)
                .hadErrorContaining("@MisplacedPhase has @Render in its after, another group: name its group @Update or"
                        + " one of its phases")
                .onLine(11);
        assertThat(compilation)
                .hadErrorContaining(
                        "@MisplacedPhase has SOURCE retention, so other modules cannot see it on their class"
                                + " path: remove @Retention(SOURCE), or use CLASS")
                .onLine(12);
        assertThat(compilation).hadErrorCount(2);
    }

    @Test
    void theMilestonesMistakes() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Mistakes", """
                package fixture;

                import be.imgn.ecs.After;
                import be.imgn.ecs.Before;
                import be.imgn.ecs.Delta;
                import be.imgn.ecs.Interval;
                import be.imgn.ecs.PostUpdate;
                import be.imgn.ecs.Update;
                import be.imgn.ecs.Without;
                import be.imgn.ecs.tests.components.Frozen;
                import be.imgn.ecs.tests.ordering.Movement;

                public final class Mistakes {
                    @Update void tick() {}
                    @PostUpdate void tick(@Delta float delta) {}
                    @PostUpdate @After(Movement.class) void b() {}
                    @Update @Before(method = "c") void c() {}
                    @Interval(1f) void d() {}
                    @Update @Without(Frozen.class) void e() {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining("A class has one system per name, and Mistakes already has a system named tick")
                .onLine(15);
        assertThat(compilation)
                .hadErrorContaining("Movement has no @PostUpdate system for @After(Movement.class) to order b against:"
                        + " name one of its systems with method = \"...\"")
                .onLine(16);
        assertThat(compilation)
                .hadErrorContaining("The system c names itself in @Before: name another system")
                .onLine(17);
        assertThat(compilation)
                .hadErrorContaining("@Interval applies to systems, and d has no group, phase or @Standalone annotation")
                .onLine(18);
        assertThat(compilation)
                .hadErrorContaining(
                        "The aspect of e requires nothing and only excludes, so e would be a no-entity system")
                .onLine(19);
        assertThat(compilation).hadErrorCount(5);
    }
}
