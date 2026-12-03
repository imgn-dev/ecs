package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.lineOf;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SeparateCompilationTest {

    private static final String HOST = """
            package app;

            import example.Health;
            import example.Position;

            public final class Host {
                @Simulation
                void heal(Position position, Health health) {}
            }
            """;

    private static final JavaFileObject SIMULATION = source("app.Simulation", """
            package app;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation
            @Target(ElementType.METHOD)
            public @interface Simulation {}
            """);

    @Test
    void layoutReadFromTheDescriptor(@TempDir Path classes) {
        var components = compile(SystemFixtures.POSITION, SystemFixtures.HEALTH);
        assertThat(components).succeeded();

        var compilation = compile(classPathOf(components, classes), source("app.Host", HOST), SIMULATION);

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("app.$Host$$heal$$System")
                .contains("import example.$Health$$Impl;")
                .contains("import example.$Position$$Impl;")
                .contains("""
                                for (int row = 0; row < n; row++) {
                                    c0.$row(row);
                                    c1.$row(row);
                                    c1.$load();
                                    host.heal(c0, c1);
                                    c1.$store();
                                }
                    """);
        assertThat(compilation.generatedSourceFile("example.$Health$$Impl")).isEmpty();
    }

    @Test
    void componentWithoutDescriptor(@TempDir Path classes) {
        var components = Fixtures.compileWithoutProcessor(SystemFixtures.POSITION, SystemFixtures.HEALTH);
        assertThat(components).succeeded();

        var compilation = compile(classPathOf(components, classes), source("app.Host", HOST), SIMULATION);

        assertThat(compilation)
                .hadErrorContaining("The component example.Position has no descriptor with its layout,"
                        + " $Position$$Component: compile it with ecs-processor")
                .onLine(lineOf(HOST, "Position position"));
        assertThat(compilation)
                .hadErrorContaining("The component example.Health has no descriptor")
                .onLine(lineOf(HOST, "Health health"));
        assertThat(compilation).hadErrorCount(2);
    }

    @Test
    void fieldOfASupertypeInAnotherModule(@TempDir Path modules) {
        var component = """
                package app;

                import be.imgn.ecs.Component;

                @Component
                public class Armor extends base.Base {
                    public int own;
                }
                """;
        var compilation = compileInModule(modules, base("""
                package base;

                public class Base {
                    public int value;

                    public Base() {}
                }
                """), source("app.Armor", component));

        assertThat(compilation)
                .hadErrorContaining("The field Base.value is declared in another module")
                .onLine(lineOf(component, "class Armor"));
        assertThat(compilation).hadErrorCount(1);
    }

    @Test
    void protectedAccessorPairOfASupertypeInAnotherModule(@TempDir Path modules) {
        var component = """
                package app;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Armor extends base.Base {
                    public int own;
                }
                """;
        var compilation = compileInModule(modules, base("""
                package base;

                public abstract class Base {
                    protected Base() {}

                    protected abstract float strength();

                    protected abstract void strength(float strength);
                }
                """), source("app.Armor", component));

        assertThat(compilation)
                .hadErrorContaining("The protected accessor Base.strength() is declared in another module")
                .onLine(lineOf(component, "class Armor"));
        assertThat(compilation).hadErrorCount(1);
    }

    // The module base, exporting the package base, compiled first.
    private static Compilation base(String text) {
        var compilation = TestCompiler.javac()
                .withOptions(Fixtures.OPTIONS.toArray(String[]::new))
                .compile(source("module-info", "module base {\n    exports base;\n}\n"), source("base.Base", text));
        assertThat(compilation).succeeded();
        return compilation;
    }

    // The module app, with the stubs and a component, on the module path of base.
    private static Compilation compileInModule(Path modules, Compilation base, JavaFileObject component) {
        var options = new ArrayList<>(Fixtures.OPTIONS);
        options.add("--module-path");
        options.add(Fixtures.write(base, modules).toString());
        var sources =
                new ArrayList<>(List.of(source("module-info", "module app {\n    requires base;\n}\n"), component));
        return Fixtures.compile(options, sources.toArray(JavaFileObject[]::new));
    }
}
