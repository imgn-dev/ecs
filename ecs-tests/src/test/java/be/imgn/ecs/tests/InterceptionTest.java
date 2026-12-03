package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.TestCompiler;
import org.junit.jupiter.api.Test;

/// Interception allocates on every call, so an intercepting annotation of inject on a system method is a compile
/// error.
class InterceptionTest {

    @Test
    void interceptingAnnotationOnASystem() {
        var compilation = IsolatedFixture.compile(
                TestCompiler.source("fixture.Logged", """
                        package fixture;

                        import be.imgn.inject.InterceptingAnnotation;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Retention;
                        import java.lang.annotation.RetentionPolicy;
                        import java.lang.annotation.Target;

                        @InterceptingAnnotation
                        @Retention(RetentionPolicy.RUNTIME)
                        @Target({ElementType.METHOD, ElementType.TYPE})
                        public @interface Logged {}
                        """), TestCompiler.source("fixture.Walker", """
                        package fixture;

                        import be.imgn.ecs.tests.components.Position;
                        import be.imgn.ecs.tests.components.Simulation;

                        public final class Walker {
                            @Simulation
                            @Logged
                            void walk(Position position) {}
                        }
                        """));

        assertThat(compilation)
                .hadErrorContaining("The intercepting annotation @fixture.Logged would intercept the system walk,"
                        + " and interception allocates on every call: remove it")
                .onLine(9);
    }
}
