package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import be.imgn.gaia.processing.testing.TestCompiler;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class SystemGenerationTest {

    private static Compilation compileHost(String text) {
        var compilation = compile(with(source("example.Movement", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void accessorComponentsAreNeitherLoadedNorStored() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Delta;
                import be.imgn.ecs.Read;

                public final class Movement {
                    @Simulation
                    void move(Position position, @Read Velocity velocity, @Delta float delta) {
                        position.x(position.x() + velocity.dx() * delta);
                    }
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$move$$System")
                .isEqualTo("""
                package example;

                import be.imgn.ecs.spi.GeneratedSystem;
                import be.imgn.ecs.spi.SystemInfo;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                final class $Movement$$move$$System extends GeneratedSystem {
                    private final Movement host;
                    private final int id0;
                    private final $Position$$Impl c0 = new $Position$$Impl();
                    private final int id1;
                    private final $Velocity$$Impl c1 = new $Velocity$$Impl();

                    $Movement$$move$$System(SystemInfo info, Movement host, int id0, int id1) {
                        super(info);
                        this.host = host;
                        this.id0 = id0;
                        this.id1 = id1;
                    }

                    @Override
                    public void run(float delta) {
                        for (int t = 0, count = tableCount; t < count; t++) {
                            var table = tables[t];
                            int n = table.size();
                            if (n == 0) {
                                continue;
                            }
                            c0.$attach(table, table.column(id0));
                            c1.$attach(table, table.column(id1));
                            for (int row = 0; row < n; row++) {
                                c0.$row(row);
                                c1.$row(row);
                                host.move(c0, c1, delta);
                            }
                        }
                    }
                }
                """);
    }

    @Test
    void fieldComponentsAreLoadedAndStored() {
        var compilation = compileHost("""
                package example;

                public final class Movement {
                    @Simulation
                    void heal(Position position, Health health) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$heal$$System")
                .contains("""
                            for (int row = 0; row < n; row++) {
                                c0.$row(row);
                                c1.$row(row);
                                c1.$load();
                                host.heal(c0, c1);
                                c1.$store();
                            }
                """);
    }

    @Test
    void readFieldComponentsAreLoadedButNotStored() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Read;

                public final class Movement {
                    @Simulation
                    void look(@Read Health health) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$look$$System")
                .contains("c0.$load();\n                host.look(c0);\n")
                .doesNotContain("$store");
    }

    @Test
    void entityIdAndWorld() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.World;

                public final class Movement {
                    @Simulation
                    void forget(@EntityId long self, Position position, World world) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$forget$$System")
                .contains("private final World world;")
                .contains("$Movement$$forget$$System(SystemInfo info, Movement host, World world, int id0) {")
                .contains("long[] entities = table.entities();")
                .contains("host.forget(entities[row], c0, world);");
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("var world = context.world();")
                .contains("host, world, id0)");
    }

    @Test
    void noEntitiesColumnWithoutEntityId() {
        var compilation = compileHost("""
                package example;

                public final class Movement {
                    @Simulation
                    void move(Position position) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$move$$System")
                .doesNotContain("entities");
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .doesNotContain("world");
    }

    @Test
    void contributionCreatesEverySystemOfItsHost() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Delta;

                public final class Movement {
                    @Simulation
                    void move(Position position, Velocity velocity, @Delta float delta) {}

                    void notASystem() {}

                    @Render
                    void draw(Position position) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .isEqualTo("""
                package example;

                import be.imgn.ecs.spi.EngineContext;
                import be.imgn.ecs.spi.GeneratedSystem;
                import be.imgn.ecs.spi.SystemContribution;
                import be.imgn.ecs.spi.SystemInfo;
                import be.imgn.inject.Inject;
                import be.imgn.inject.IntoSet;
                import be.imgn.inject.Provider;
                import javax.annotation.processing.Generated;

                @IntoSet(SystemContribution.class)
                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Movement$$Systems extends SystemContribution {
                    private final Provider<Movement> provider;

                    @Inject
                    public $Movement$$Systems(Provider<Movement> provider) {
                        this.provider = provider;
                    }

                    @Override
                    public GeneratedSystem[] create(EngineContext context) {
                        var host = provider.get();
                        int id0 = context.componentId("example.Position");
                        int id1 = context.componentId("example.Velocity");
                        return new GeneratedSystem[] {
                            new $Movement$$move$$System(new SystemInfo("example.Movement", "move", 0, \
                "example.Simulation", "example.Position", "example.Velocity"), host, id0, id1),
                            new $Movement$$draw$$System(new SystemInfo("example.Movement", "draw", 1, \
                "example.Render", "example.Position"), host, id0),
                        };
                    }
                }
                """);
    }

    @Test
    void staticNestedHost() {
        var compilation = compile(with(source("example.Outer", """
                package example;

                public final class Outer {
                    static final class Host {
                        @Simulation
                        void move(Position position) {}
                    }
                }
                """)));

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Outer$Host$$move$$System")
                .contains("private final Outer.Host host;");
        assertThat(compilation)
                .generatedSourceFile("example.$Outer$Host$$Systems")
                .contains("Provider<Outer.Host> provider")
                .contains("new SystemInfo(\"example.Outer$Host\", \"move\", 0,");
    }

    @Test
    void hostWaitsForAComponentHeldBackForAGeneratedType() {
        var stubs = Fixtures.stubs().toArray(JavaFileObject[]::new);
        var sources = new ArrayList<>(List.of(stubs));
        sources.addAll(List.of(with(source("example.Holder", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Holder {
                            public Later later;
                        }
                        """), source("example.Movement", """
                        package example;

                        public final class Movement {
                            @Simulation
                            void hold(Holder holder) {}
                        }
                        """))));
        var compilation = TestCompiler.javac()
                .withProcessors(new EcsProcessor(), new LaterProcessor())
                .withOptions(Fixtures.OPTIONS.toArray(String[]::new))
                .compile(sources);

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$hold$$System")
                .contains("c0.$load();\n                host.hold(c0);\n                c0.$store();");
    }

    /// Generates `example.Later` in the first round, as another processor would generate a type a component uses.
    @SupportedAnnotationTypes("*")
    static final class LaterProcessor extends AbstractProcessor {

        private boolean generated;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            if (!generated) {
                generated = true;
                try (var writer = processingEnv
                        .getFiler()
                        .createSourceFile("example.Later")
                        .openWriter()) {
                    writer.write("package example;\n\npublic final class Later {}\n");
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return false;
        }
    }
}
