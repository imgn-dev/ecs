package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.SystemFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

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
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class SystemGenerationTest {

    private static Compilation compileHost(String text) {
        var compilation = compile(with(source("example.Movement", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void accessorComponentsAreNeitherLoadedNorStoredButComparedWhereTracked() {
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
                import be.imgn.ecs.spi.Table;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                final class $Movement$$move$$System extends GeneratedSystem {
                    private final Movement host;
                    private final int id0;
                    private final $Position$$Impl c0 = new $Position$$Impl();
                    private final int id1;
                    private final $Velocity$$Impl c1 = new $Velocity$$Impl();

                    $Movement$$move$$System(SystemInfo info, Movement host, int id0, int id1) {
                        super(info, host);
                        this.host = host;
                        this.id0 = id0;
                        this.id1 = id1;
                    }

                    @Override
                    public void run(float delta) {
                        int start = begin();
                        for (int t = 0, count = tableCount; t < count; t++) {
                            var table = tables[t];
                            if (table.size() == 0) {
                                continue;
                            }
                            if (table.changedStamps(id0) == null) {
                                runPlain(table, delta);
                            } else {
                                runStamping(table, delta, start);
                            }
                        }
                    }

                    private void runPlain(Table table, float delta) {
                        int n = table.size();
                        c0.$attach(table, table.column(id0));
                        c1.$attach(table, table.column(id1));
                        for (int row = 0; row < n; row++) {
                            c0.$row(row);
                            c1.$row(row);
                            host.move(c0, c1, delta);
                        }
                    }

                    private void runStamping(Table table, float delta, int start) {
                        int n = table.size();
                        c0.$attach(table, table.column(id0));
                        c1.$attach(table, table.column(id1));
                        int[] changed0 = table.changedStamps(id0);
                        boolean touched0 = false;
                        int row = 0;
                        try {
                            for (; row < n; row++) {
                                c0.$row(row);
                                c1.$row(row);
                                if (changed0 != null) {
                                    c0.$snapshot();
                                }
                                host.move(c0, c1, delta);
                                if (changed0 != null && c0.$storeChanged()) {
                                    changed0[row] = start;
                                    touched0 = true;
                                }
                            }
                        } catch (Throwable failure) {
                            if (changed0 != null && c0.$accessorsChanged()) {
                                changed0[row] = start;
                                touched0 = true;
                            }
                            throw failure;
                        } finally {
                            if (touched0) {
                                table.raiseLatestStamp(id0, start);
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
                """)
                .contains("""
                                host.heal(c0, c1);
                                if (changed0 != null && c0.$storeChanged()) {
                                    changed0[row] = start;
                                    touched0 = true;
                                }
                                if (changed1 == null) {
                                    c1.$store();
                                } else if (c1.$storeChanged()) {
                                    changed1[row] = start;
                                    touched1 = true;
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
                .contains("host(), world, id0)");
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
                import be.imgn.ecs.spi.LayoutUse;
                import be.imgn.ecs.spi.MemberInfo;
                import be.imgn.ecs.spi.SystemAccess;
                import be.imgn.ecs.spi.SystemContribution;
                import be.imgn.ecs.spi.SystemInfo;
                import be.imgn.inject.Inject;
                import be.imgn.inject.IntoSet;
                import be.imgn.inject.Provider;
                import java.util.ArrayList;
                import java.util.List;
                import javax.annotation.processing.Generated;
                import org.jspecify.annotations.Nullable;

                @IntoSet(SystemContribution.class)
                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Movement$$Systems extends SystemContribution {
                    private final Provider<Movement> provider;
                    private final List<MemberInfo> members;
                    private final SystemInfo info0;
                    private final SystemInfo info1;
                    private @Nullable Movement instance;

                    @Inject
                    public $Movement$$Systems(Provider<Movement> provider) {
                        this.provider = provider;
                        info0 = new SystemInfo("example.Movement", "move", 0, "example.Simulation", false, \
                "example.Position", "example.Velocity").withGroupType(Simulation.class).withAccess(new \
                SystemAccess(List.of(), List.of("example.Position", "example.Velocity"), false, true, false));
                        info1 = new SystemInfo("example.Movement", "draw", 1, "example.Render", false, \
                "example.Position").withGroupType(Render.class).withAccess(new SystemAccess(List.of(), \
                List.of("example.Position"), false, true, false));
                        members = List.of(info0, info1);
                    }

                    @Override
                    public Class<?> hostType() {
                        return Movement.class;
                    }

                    @Override
                    public List<MemberInfo> members() {
                        return members;
                    }

                    @Override
                    public List<LayoutUse> layouts() {
                        return List.of(
                            new LayoutUse("move", "example.Position", 0x6dff08f3842783dfL),
                            new LayoutUse("move", "example.Velocity", 0xa39a0e2c1b704f77L),
                            new LayoutUse("draw", "example.Position", 0x6dff08f3842783dfL));
                    }

                    private Movement host() {
                        var host = instance;
                        if (host == null) {
                            host = provider.get();
                            instance = host;
                        }
                        return host;
                    }

                    @Override
                    public GeneratedSystem[] create(EngineContext context) {
                        var systems = new ArrayList<GeneratedSystem>(2);
                        if (context.builds(info0)) {
                            int id0 = context.componentId("example.Position");
                            int id1 = context.componentId("example.Velocity");
                            systems.add(new $Movement$$move$$System(info0, host(), id0, id1));
                        }
                        if (context.builds(info1)) {
                            int id0 = context.componentId("example.Position");
                            systems.add(new $Movement$$draw$$System(info1, host(), id0));
                        }
                        return systems.toArray(new GeneratedSystem[0]);
                    }
                }
                """);
    }

    @Test
    void commandsAndStores() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;

                public final class Movement {
                    @Simulation
                    void respawn(@Read Health current, @EntityId long entity, Commands commands,
                            Store<Position> positions, Store<Health> healths, Store<Enemy> enemies) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$respawn$$System")
                .isEqualTo("""
                package example;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.spi.GeneratedSystem;
                import be.imgn.ecs.spi.SystemInfo;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                final class $Movement$$respawn$$System extends GeneratedSystem {
                    private final Movement host;
                    private final int id0;
                    private final $Health$$Impl c0 = new $Health$$Impl();
                    private final Commands commands;
                    private final $Position$$Store s0;
                    private final $Health$$Store s1;
                    private final $Enemy$$Store s2;

                    $Movement$$respawn$$System(SystemInfo info, Movement host, int id0, Commands commands, \
                $Position$$Store s0, $Health$$Store s1, $Enemy$$Store s2) {
                        super(info, host);
                        this.host = host;
                        this.id0 = id0;
                        this.commands = commands;
                        this.s0 = s0;
                        this.s1 = s1;
                        this.s2 = s2;
                    }

                    @Override
                    public void run(float delta) {
                        int start = begin();
                        s0.stamp(start);
                        s1.stamp(start);
                        s2.stamp(start);
                        for (int t = 0, count = tableCount; t < count; t++) {
                            var table = tables[t];
                            int n = table.size();
                            if (n == 0) {
                                continue;
                            }
                            c0.$attach(table, table.column(id0));
                            long[] entities = table.entities();
                            for (int row = 0; row < n; row++) {
                                c0.$row(row);
                                c0.$load();
                                host.respawn(c0, entities[row], commands, s0, s1, s2);
                            }
                        }
                    }
                }
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("""
                        info0 = new SystemInfo("example.Movement", "respawn", 0, "example.Simulation", false, \
                "example.Health").withGroupType(Simulation.class).withAccess(new SystemAccess(List.of(), \
                List.of("example.Position", "example.Health", "example.Enemy"), false, true, false));
                """)
                .contains("""
                        if (context.builds(info0)) {
                            int id0 = context.componentId("example.Health");
                            var commands = context.commands(info0);
                            systems.add(new $Movement$$respawn$$System(info0, host(), id0, commands, \
                new $Position$$Store(context.stores(), context.storeComponentId(info0, "example.Position"), false, \
                commands), \
                new $Health$$Store(context.stores(), context.storeComponentId(info0, "example.Health"), false, \
                commands), \
                new $Enemy$$Store(context.stores(), context.storeComponentId(info0, "example.Enemy"), false, \
                commands)));
                        }
                """);
    }

    @Test
    void readStoreWithoutCommands() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;

                public final class Movement {
                    @Simulation
                    void chase(Velocity velocity, @Read Store<Position> positions) {}

                    @Simulation
                    void move(Velocity velocity) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$chase$$System")
                .contains("$Movement$$chase$$System(SystemInfo info, Movement host, int id0, $Position$$Store s0) {")
                .contains("host.chase(c0, s0);")
                .doesNotContain("Commands");
        // The store's buffer is the system's, even when the system does not take it: a store is never world-owned.
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("""
                        if (context.builds(info0)) {
                            int id0 = context.componentId("example.Velocity");
                            var commands = context.commands(info0);
                            systems.add(new $Movement$$chase$$System(info0, host(), id0, \
                new $Position$$Store(context.stores(), context.storeComponentId(info0, "example.Position"), true, \
                commands)));
                        }
                        if (context.builds(info1)) {
                            int id0 = context.componentId("example.Velocity");
                            systems.add(new $Movement$$move$$System(info1, host(), id0));
                        }
                """);
    }

    @Test
    void flushIsRecordedInTheSystemInfo() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.Flush;

                public final class Movement {
                    @Simulation
                    @Flush
                    void arrive(Position position, Commands commands) {}

                    @Simulation
                    @Flush
                    void plain(Position position) {}
                }
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("info0 = new SystemInfo(\"example.Movement\", \"arrive\", 0, \"example.Simulation\","
                        + " true, \"example.Position\").withGroupType(Simulation.class)"
                        + ".withAccess(new SystemAccess(List.of(),"
                        + " List.of(\"example.Position\"), false, true, false));")
                .contains("systems.add(new $Movement$$arrive$$System(info0, host(), id0, commands));")
                .contains("info1 = new SystemInfo(\"example.Movement\", \"plain\", 1,"
                        + " \"example.Simulation\", true, \"example.Position\").withGroupType(Simulation.class)"
                        + ".withAccess(new SystemAccess(List.of(),"
                        + " List.of(\"example.Position\"), false, true, false));")
                .contains("systems.add(new $Movement$$plain$$System(info1, host(), id0));");
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$arrive$$System")
                .contains("host.arrive(c0, commands);");
    }

    @Test
    void noteForAWritableStoreBesideAWritableAccessorComponent() {
        var text = """
                package example;

                import be.imgn.ecs.Store;

                public final class Movement {
                    @Simulation
                    void a(Position p,
                            Store<Position> positions) {}
                }
                """;
        var compilation = compileHost(text);

        assertThat(compilation)
                .hadNoteContaining("The store positions and p both write Position: store writes to the current"
                        + " entity mix with the writes through p; make one of them @Read if it only reads")
                .onLine(Fixtures.lineOf(text, "Store<Position> positions"));
    }

    @Test
    void noteForAWritableStoreBesideAWritableFieldComponent() {
        var text = """
                package example;

                import be.imgn.ecs.Store;

                public final class Movement {
                    @Simulation
                    void a(Health health,
                            Store<Health> healths) {}
                }
                """;
        var compilation = compileHost(text);

        assertThat(compilation)
                .hadNoteContaining("The store healths and health both write Health: a store write to the current"
                        + " entity is overwritten when health is written back after the call")
                .onLine(Fixtures.lineOf(text, "Store<Health> healths"));
    }

    @Test
    void noNoteWithARead() {
        var compilation = compileHost("""
                package example;

                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;

                public final class Movement {
                    @Simulation
                    void readStore(Health health, @Read Store<Health> healths) {}

                    @Simulation
                    void readComponent(@Read Health health, Store<Health> healths) {}

                    @Simulation
                    void otherComponent(Health health, Store<Position> positions) {}
                }
                """);

        assertThat(compilation.diagnostics(Diagnostic.Kind.NOTE)).isEmpty();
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
                            public transient Later later;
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
                .contains("c0.$load();\n            host.hold(c0);\n            c0.$store();");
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
