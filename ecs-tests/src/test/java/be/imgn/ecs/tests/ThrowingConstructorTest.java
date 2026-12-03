package be.imgn.ecs.tests;

import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.nio.file.Path;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// A component constructor that rejects the zero values it is given fails engine build, whether or not a system
/// uses the component: the world creates every component's default value when it is built.
class ThrowingConstructorTest {

    private static final JavaFileObject FRAGILE = TestCompiler.source("fixture.Fragile", """
            package fixture;

            import be.imgn.ecs.Component;

            @Component
            public class Fragile {
                public int size;

                Fragile(int size) {
                    if (size <= 0) {
                        throw new IllegalArgumentException("size must be positive");
                    }
                    this.size = size;
                }
            }
            """);

    private static final JavaFileObject HOST = TestCompiler.source("fixture.Breaker", """
            package fixture;

            import be.imgn.ecs.tests.components.Simulation;

            public final class Breaker {
                @Simulation
                void crack(Fragile fragile) {}
            }
            """);

    private static final String MESSAGE = "Component fixture.Fragile: its constructor threw"
            + " java.lang.IllegalArgumentException: size must be positive on the zero values (0, false, null)"
            + " $Fragile$$Impl passes it; add a non-private (for example protected) no-argument constructor that sets"
            + " valid defaults";

    @Test
    void failsEngineBuildForAComponentASystemUses(@TempDir Path classes) {
        assertFailsEngineBuild(classes, FRAGILE, HOST);
    }

    @Test
    void failsEngineBuildForAComponentNoSystemUses(@TempDir Path classes) {
        assertFailsEngineBuild(classes, FRAGILE);
    }

    private static void assertFailsEngineBuild(Path classes, JavaFileObject... sources) {
        var compilation = IsolatedFixture.compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        IsolatedFixture.write(compilation, classes);

        IsolatedFixture.run(
                classes,
                injector -> assertThatThrownBy(() -> injector.getInstance(Engine.class))
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage(MESSAGE)
                        .cause()
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessage("size must be positive"));
    }
}
