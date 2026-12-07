package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.AspectFixtures.with;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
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
import org.junit.jupiter.api.Test;

class AspectGenerationTest {

    private static Compilation compileHost(String members) {
        var text = """
            package example;

            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.WithAny;
            import be.imgn.ecs.Without;
            import org.jspecify.annotations.Nullable;

            public final class Hazards {
                %s
            }
            """.formatted(members);
        var compilation = compile(with(source("example.Hazards", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void methodAnnotationsMakeTheAspect() {
        var compilation = compileHost("""
                @Simulation
                    @With(Enemy.class)
                    @Without(Frozen.class)
                    @WithAny({Burning.class, Poisoned.class})
                    void hurt(Health health) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("info0 = new SystemInfo(\"example.Hazards\", \"hurt\", 0,"
                        + " \"example.Simulation\", false, \"example.Health\")"
                        + ".withGroupType(Simulation.class)"
                        + ".withAspect(new String[]"
                        + " {\"example.Health\", \"example.Enemy\"}, new String[] {\"example.Frozen\"}, new String[]"
                        + " {\"example.Burning\", \"example.Poisoned\"})"
                        + ".withAccess(new SystemAccess(List.of(\"example.Enemy\", \"example.Burning\","
                        + " \"example.Poisoned\"), List.of(\"example.Health\"), false, true, false));")
                .contains("systems.add(new $Hazards$$hurt$$System(info0, host(), id0));");
        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$hurt$$System")
                .contains("""
                                c0.$attach(table, table.column(id0));
                                for (int row = 0; row < n; row++) {
                                    c0.$row(row);
                                    c0.$load();
                                    host.hurt(c0);
                                    c0.$store();
                                }
                        """)
                .doesNotContain("Queries");
    }

    @Test
    void reusableAspectFromSource() {
        var compilation = compileHost("""
                @Simulation
                    @ActiveEnemy
                    void think(Health health, @Read Position position) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("\"example.Health\", \"example.Position\").withGroupType(Simulation.class)"
                        + ".withAspect(new String[]"
                        + " {\"example.Health\", \"example.Position\", \"example.Enemy\"}, new String[]"
                        + " {\"example.Frozen\", \"example.Dead\"}, new String[] {})");
    }

    @Test
    void severalSourcesOfOneKindAreUnited() {
        var compilation = compileHost("""
                @Simulation
                    @ActiveEnemy
                    @With({Burning.class, Enemy.class})
                    @Without(Poisoned.class)
                    void think(Health health) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("new String[] {\"example.Health\", \"example.Burning\", \"example.Enemy\"}, new String[]"
                        + " {\"example.Poisoned\", \"example.Frozen\", \"example.Dead\"}, new String[] {})");
    }

    @Test
    void aWithOfAComponentParameterKeepsThePlainInfo() {
        var compilation = compileHost("""
                @Simulation
                    @With(Health.class)
                    void heal(Health health) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("new SystemInfo(\"example.Hazards\", \"heal\", 0, \"example.Simulation\", false,"
                        + " \"example.Health\")");
    }

    @Test
    void anAspectMakesASystemWithoutComponentParametersPerEntity() {
        var compilation = compileHost("""
                @Simulation
                    @With(Dead.class)
                    void bury(@EntityId long entity, Commands commands) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$bury$$System")
                .contains("""
                            @Override
                            public void run(float delta) {
                                for (int t = 0, count = tableCount; t < count; t++) {
                                    var table = tables[t];
                                    int n = table.size();
                                    if (n == 0) {
                                        continue;
                                    }
                                    long[] entities = table.entities();
                                    for (int row = 0; row < n; row++) {
                                        host.bury(entities[row], commands);
                                    }
                                }
                            }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("info0 = new SystemInfo(\"example.Hazards\", \"bury\", 0, \"example.Simulation\", false)"
                        + ".withGroupType(Simulation.class)"
                        + ".withAspect(new String[] {\"example.Dead\"}, new String[] {}, new String[] {})"
                        + ".withAccess(new SystemAccess(List.of(\"example.Dead\"), List.of(), false, true, false));");
    }

    @Test
    void aWithAnyMakesASystemWithoutComponentParametersPerEntity() {
        compileHost("""
                @Simulation
                    @WithAny({Burning.class, Poisoned.class})
                    void smoke(@EntityId long entity) {}
                """);
    }

    @Test
    void nullableComponentsHavePresenceLocals() {
        var compilation = compileHost("""
                @Simulation
                    void drift(Position position, @Nullable @Read Velocity velocity, @Nullable Health health,
                            @Delta float delta) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$drift$$System")
                .contains("""
                            private void runPlain(Table table, float delta) {
                                int n = table.size();
                                c0.$attach(table, table.column(id0));
                                int f1 = table.column(id1);
                                boolean p1 = f1 >= 0;
                                if (p1) {
                                    c1.$attach(table, f1);
                                }
                                int f2 = table.column(id2);
                                boolean p2 = f2 >= 0;
                                if (p2) {
                                    c2.$attach(table, f2);
                                }
                                for (int row = 0; row < n; row++) {
                                    c0.$row(row);
                                    if (p1) {
                                        c1.$row(row);
                                    }
                                    if (p2) {
                                        c2.$row(row);
                                    }
                                    if (p2) {
                                        c2.$load();
                                    }
                                    host.drift(c0, p1 ? c1 : null, p2 ? c2 : null, delta);
                                    if (p2) {
                                        c2.$store();
                                    }
                                }
                            }
                        """)
                .contains("if (table.changedStamps(id0) == null && table.changedStamps(id2) == null) {")
                .contains("""
                                        if (p2) {
                                            if (changed2 == null) {
                                                c2.$store();
                                            } else if (c2.$storeChanged()) {
                                                changed2[row] = start;
                                                touched2 = true;
                                            }
                                        }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("new SystemInfo(\"example.Hazards\", \"drift\", 0, \"example.Simulation\", false,"
                        + " \"example.Position\", \"example.Velocity\", \"example.Health\")"
                        + ".withGroupType(Simulation.class)"
                        + ".withAspect(new String[]"
                        + " {\"example.Position\"}, new String[] {}, new String[] {})");
    }

    @Test
    void aNullableComponentMayBeAnAlternative() {
        var compilation = compileHost("""
                @Simulation
                    @WithAny({Velocity.class, Burning.class})
                    void a(@Nullable Velocity velocity) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("\"example.Velocity\").withGroupType(Simulation.class)"
                        + ".withAspect(new String[] {}, new String[] {},"
                        + " new String[] {\"example.Velocity\", \"example.Burning\"})");
    }

    @Test
    void queryParametersAreUsableDuringTheRunOnly() {
        var compilation = compileHost("""
                @Simulation
                    void collide(@Read Position position,
                            @ActiveEnemy @With({Position.class, Health.class}) Query enemies,
                            @Read Store<Position> positions, Store<Health> healths,
                            @WithAny({Burning.class, Poisoned.class}) Query hazards) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$collide$$System")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.Query;
                        import be.imgn.ecs.spi.GeneratedSystem;
                        import be.imgn.ecs.spi.Queries;
                        import be.imgn.ecs.spi.SystemInfo;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Hazards$$collide$$System extends GeneratedSystem {
                            private final Hazards host;
                            private final int id0;
                            private final $Position$$Impl c0 = new $Position$$Impl();
                            private final $Position$$Store s0;
                            private final $Health$$Store s1;
                            private final Query q0;
                            private final Query q1;

                            $Hazards$$collide$$System(SystemInfo info, Hazards host, int id0, $Position$$Store s0, \
                        $Health$$Store s1, Query q0, Query q1) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.s0 = s0;
                                this.s1 = s1;
                                this.q0 = q0;
                                this.q1 = q1;
                            }

                            @Override
                            public void run(float delta) {
                                int start = begin();
                                s1.stamp(start);
                                Queries.begin(q0);
                                Queries.begin(q1);
                                try {
                                    for (int t = 0, count = tableCount; t < count; t++) {
                                        var table = tables[t];
                                        int n = table.size();
                                        if (n == 0) {
                                            continue;
                                        }
                                        c0.$attach(table, table.column(id0));
                                        for (int row = 0; row < n; row++) {
                                            c0.$row(row);
                                            host.collide(c0, q0, s0, s1, q1);
                                            Queries.reset(q0);
                                            Queries.reset(q1);
                                        }
                                    }
                                } finally {
                                    Queries.end(q0);
                                    Queries.end(q1);
                                }
                            }
                        }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("info0 = new SystemInfo(\"example.Hazards\", \"collide\", 0, \"example.Simulation\","
                        + " false, \"example.Position\").withGroupType(Simulation.class)"
                        + ".withAccess(new SystemAccess(List.of(\"example.Position\", \"example.Enemy\","
                        + " \"example.Burning\","
                        + " \"example.Poisoned\"), List.of(\"example.Health\"), false, true, false));")
                .contains("var commands = context.commands(info0);")
                .contains("context.query(info0, new String[] {\"example.Position\", \"example.Health\","
                        + " \"example.Enemy\"}, new String[] {\"example.Frozen\", \"example.Dead\"}, new String[] {}),"
                        + " context.query(info0, new String[] {}, new String[] {}, new String[] {\"example.Burning\","
                        + " \"example.Poisoned\"})));");
    }

    @Test
    void aQueryAloneNamesTheInfo() {
        var compilation = compileHost("""
                @Simulation
                    void count(Position position, @With(Enemy.class) Query enemies) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("info0 = new SystemInfo(")
                .contains("new $Hazards$$count$$System(info0, host(), id0, context.query(info0, new String[]"
                        + " {\"example.Enemy\"}, new String[] {}, new String[] {})));")
                .doesNotContain("context.commands");
    }

    @Test
    void tagStoreReadsThroughACursorWithoutCopying() {
        var compilation = compileHost("""
                @Simulation
                    void a(Position position) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Enemy$$Store")
                .contains("""
                            @Override
                            public void read(Cursor cursor, Enemy into) {
                                requireNonNull(into, "into");
                                checkAccess();
                                var columns = Cursors.columns(cursor);
                                if (columns != cursorColumns) {
                                    attachCursor(cursor, columns);
                                }
                            }

                            private void attachCursor(Cursor cursor, Columns columns) {
                                int column = Cursors.table(cursor).column(componentId());
                                if (column < 0) {
                                    throw support().missing(cursor.entity(), componentId());
                                }
                                cursorColumns = columns;
                            }
                        """)
                .doesNotContain("cursorView");
    }

    @Test
    void fieldStoreReadsThroughACursorView() {
        var compilation = compileHost("""
                @Simulation
                    void a(Position position) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Health$$Store")
                .contains("private final $Health$$Impl cursorView = new $Health$$Impl();")
                .contains("cursorView.$row(Cursors.row(cursor));\n        cursorView.$copyTo(into);");
        assertThat(compilation)
                .generatedSourceFile("example.$Health$$Impl")
                .contains("""
                            public void $attach(Columns columns, int first) {
                                $c0 = columns.ints(first);
                            }
                        """)
                .contains("""
                            public void $copyTo(Health into) {
                                into.points = $c0[$row];
                            }
                        """);
    }

    @Test
    void aReusableAspectWaitsForAComponentGeneratedInALaterRound() {
        var sources = new ArrayList<>(Fixtures.stubs());
        sources.addAll(List.of(with(source("example.Calm", """
                        package example;

                        import be.imgn.ecs.AspectAnnotation;
                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @AspectAnnotation(without = Later.class)
                        @Target(ElementType.METHOD)
                        public @interface Calm {}
                        """), source("example.Hazards", """
                        package example;

                        public final class Hazards {
                            @Simulation
                            @Calm
                            void rest(Position position) {}
                        }
                        """))));

        var compilation = TestCompiler.javac()
                .withProcessors(new EcsProcessor(), new LaterComponentProcessor())
                .withOptions(Fixtures.OPTIONS.toArray(String[]::new))
                .compile(sources);

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(compilation)
                .generatedSourceFile("example.$Hazards$$Systems")
                .contains("\"example.Position\").withGroupType(Simulation.class)"
                        + ".withAspect(new String[] {\"example.Position\"}, new String[]"
                        + " {\"example.Later\"}, new String[] {})");
    }

    /// Generates the tag `example.Later` in the first round, as another processor would generate a component.
    @SupportedAnnotationTypes("*")
    static final class LaterComponentProcessor extends AbstractProcessor {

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
                    writer.write("""
                            package example;

                            import be.imgn.ecs.Component;

                            @Component
                            public interface Later {}
                            """);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return false;
        }
    }
}
