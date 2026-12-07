package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import org.junit.jupiter.api.Test;

/// Value errors on the runtime's own types, its shipped groups and phases, and the module's components and value
/// annotations read from their class files.
class ValueDiagnosticsTest {

    @Test
    void valueTypesTheEngineOwns() {
        var compilation = IsolatedFixture.compile(
                TestCompiler.source("fixture.Spot", """
                        package fixture;

                        import be.imgn.ecs.ValueAnnotation;
                        import be.imgn.ecs.tests.components.Position;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @ValueAnnotation(Position.class)
                        @Target({ElementType.METHOD, ElementType.PARAMETER})
                        public @interface Spot {}
                        """),
                TestCompiler.source("fixture.Here", """
                        package fixture;

                        import be.imgn.ecs.ValueAnnotation;
                        import be.imgn.ecs.World;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @ValueAnnotation(World.class)
                        @Target({ElementType.METHOD, ElementType.PARAMETER})
                        public @interface Here {}
                        """),
                TestCompiler.source("fixture.Orders", """
                        package fixture;

                        import be.imgn.ecs.Commands;
                        import be.imgn.ecs.ValueAnnotation;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @ValueAnnotation(Commands.class)
                        @Target({ElementType.METHOD, ElementType.PARAMETER})
                        public @interface Orders {}
                        """));

        assertThat(compilation)
                .hadErrorContaining("The value of @Spot, be.imgn.ecs.tests.components.Position, is a component, which"
                        + " systems take as a parameter of their own: name another type")
                .onLine(8);
        assertThat(compilation)
                .hadErrorContaining("The value of @Here, be.imgn.ecs.World, is an ecs type, which systems take as a"
                        + " parameter of their own: name another type")
                .onLine(8);
        assertThat(compilation)
                .hadErrorContaining("The value of @Orders, be.imgn.ecs.Commands, is an ecs type, which systems take as"
                        + " a parameter of their own: name another type")
                .onLine(8);
        assertThat(compilation).hadErrorCount(3);
    }

    @Test
    void misusesOfTheModulesValueAnnotations() {
        var compilation = IsolatedFixture.compile(TestCompiler.source("fixture.Misuses", """
                package fixture;

                import be.imgn.ecs.Read;
                import be.imgn.ecs.Update;
                import be.imgn.ecs.tests.components.Position;
                import be.imgn.ecs.tests.values.ActiveCamera;
                import be.imgn.ecs.tests.values.Camera;
                import be.imgn.ecs.tests.values.RenderAlpha;
                import org.jspecify.annotations.Nullable;

                public final class Misuses {
                    @Update @RenderAlpha float perEntity(Position position) { return 0; }
                    @Update void widened(@RenderAlpha double alpha) {}
                    @Update void read(Position position, @Read @RenderAlpha float alpha) {}
                    @Update @ActiveCamera Object supertype() { return new Object(); }
                    @Update void primitive(@ActiveCamera Camera camera, @RenderAlpha @Nullable float a) {}
                }
                """));

        assertThat(compilation)
                .hadErrorContaining(
                        "perEntity provides @RenderAlpha, and a provider runs once per tick, with no entity,"
                                + " while perEntity requires components and runs per entity")
                .onLine(12);
        assertThat(compilation)
                .hadErrorContaining(
                        "alpha consumes @RenderAlpha, whose value is a float, and is a double: declare it" + " float")
                .onLine(13);
        assertThat(compilation)
                .hadErrorContaining(
                        "@RenderAlpha and @Read both annotate alpha, which takes the value only: remove" + " @Read")
                .onLine(14);
        assertThat(compilation)
                .hadErrorContaining(
                        "supertype provides @ActiveCamera, whose value is a be.imgn.ecs.tests.values.Camera,"
                                + " and returns java.lang.Object: return exactly be.imgn.ecs.tests.values.Camera")
                .onLine(15);
        assertThat(compilation)
                .hadErrorContaining("@Nullable applies to a reference value, and @RenderAlpha's is a float, which is"
                        + " never null: remove @Nullable")
                .onLine(16);
        assertThat(compilation).hadErrorCount(5);
    }

    @Test
    void aConsumerInAnEarlierPhaseThanItsProvider() {
        var compilation = IsolatedFixture.compile(
                TestCompiler.source("fixture.Level", """
                        package fixture;

                        import be.imgn.ecs.ValueAnnotation;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @ValueAnnotation(int.class)
                        @Target({ElementType.METHOD, ElementType.PARAMETER})
                        public @interface Level {}
                        """), TestCompiler.source("fixture.Early", """
                        package fixture;

                        import be.imgn.ecs.PreUpdate;
                        import be.imgn.ecs.Update;

                        public final class Early {
                            @Update @Level int level() { return 1; }
                            @PreUpdate void use(@Level int level) {}
                        }
                        """));

        assertThat(compilation)
                .hadErrorContaining("The systems of @Update form an ordering cycle: fixture.Early.level -(provides"
                        + " @Level)-> fixture.Early.use")
                .onLine(7);
        assertThat(compilation).hadErrorCount(1);
    }
}
