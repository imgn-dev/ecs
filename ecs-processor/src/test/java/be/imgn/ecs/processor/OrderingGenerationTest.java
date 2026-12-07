package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

/// Generated phase descriptors, no-entity and interval systems, and the ordering metadata of contributions: each
/// compiles without a warning under `-Xlint:all -Werror`.
class OrderingGenerationTest {

    private static final JavaFileObject EFFECTS = source("example.Effects", """
            package example;

            public final class Effects {
                @Update
                void explode() {}

                public static final class Nested {
                    @Update
                    void spark() {}
                }
            }
            """);

    private static Compilation compileHost(String members) {
        var text = """
            package example;

            import be.imgn.ecs.After;
            import be.imgn.ecs.Before;
            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.World;

            public final class Movement {
                %s
            }
            """.formatted(members);
        var compilation = compile(PhaseFixtures.with(EFFECTS, source("example.Movement", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void phaseDescriptor() {
        var compilation = compileHost("@PreUpdate\n    void prepare() {}");

        assertThat(compilation)
                .generatedSourceFile("example.$PreUpdate$$Phase")
                .contains("@IntoSet(PhaseDescriptor.class)")
                .contains("""
                public final class $PreUpdate$$Phase extends PhaseDescriptor {
                    @Inject
                    public $PreUpdate$$Phase() {
                        super("example.PreUpdate", "example.Update", List.of("example.Update"), List.of());
                    }
                }
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$PostUpdate$$Phase")
                .contains("super(\"example.PostUpdate\", \"example.Update\", List.of(), List.of(\"example.Update\"));");
    }

    @Test
    void phaseOfANestedAnnotation() {
        var outer = source("example.Outer", """
                package example;

                import be.imgn.ecs.PhaseAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                public final class Outer {
                    @PhaseAnnotation(group = Update.class, after = {Update.class, PostUpdate.class})
                    @Target(ElementType.METHOD)
                    public @interface Late {}
                }
                """);
        var compilation = compile(PhaseFixtures.with(outer));
        assertThat(compilation).succeeded().hadNoWarnings();

        assertThat(compilation)
                .generatedSourceFile("example.$Outer$Late$$Phase")
                .contains("super(\"example.Outer$Late\", \"example.Update\", List.of(),"
                        + " List.of(\"example.Update\", \"example.PostUpdate\"));");
    }

    @Test
    void noEntitySystem() {
        var compilation = compileHost("@Update\n    void countFrames() {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$countFrames$$System")
                .contains("""
                    @Override
                    public void run(float delta) {
                        host.countFrames();
                    }
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("info0 = new SystemInfo(\"example.Movement\", \"countFrames\", 0,"
                        + " \"example.Update\", false).withGroupType(Update.class)"
                        + ".withAccess(new SystemAccess(List.of(), List.of(), false, true, false));")
                .contains("systems.add(new $Movement$$countFrames$$System(info0, host()));");
    }

    @Test
    void noEntitySystemWithEveryParameter() {
        var compilation = compileHost("""
                @Update
                    void spawn(@Delta float delta, World world, Commands commands, @Read Store<Position> positions,
                            @With(Enemy.class) Query enemies) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$spawn$$System")
                .contains("""
                    @Override
                    public void run(float delta) {
                        Queries.begin(q0);
                        try {
                            host.spawn(delta, world, commands, s0, q0);
                        } finally {
                            Queries.end(q0);
                        }
                    }
                """);
    }

    @Test
    void noEntityIntervalSystem() {
        var compilation = compileHost("@Update\n    @Interval(0.5f)\n    void autosave(@Delta float delta) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$autosave$$System")
                .contains("""
                    private double accumulator;
                """)
                .contains("""
                    @Override
                    public void run(float tickDelta) {
                        accumulator = Math.min(accumulator + tickDelta, 2.0 * 0.5f);
                        if (accumulator < 0.5f) {
                            return;
                        }
                        accumulator -= 0.5f;
                        float delta = 0.5f;
                        host.autosave(delta);
                    }
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("new SystemInfo(\"example.Movement\", \"autosave\", 0, \"example.Update\", false)"
                        + ".withGroupType(Update.class).withInterval(0.5f)");
    }

    @Test
    void perEntityIntervalSystemWithoutDeltaBeginsAfterItsAccumulatorCheck() {
        var compilation = compileHost("@Update\n    @Interval(0.375f)\n    void move(Position position) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$move$$System")
                .contains("""
                            accumulator -= 0.375f;
                            int start = begin();
                            for (int t = 0, count = tableCount; t < count; t++) {
                    """)
                .doesNotContain("float delta");
    }

    @Test
    void phaseIntervalAndConstraints() {
        var compilation = compileHost("""
                @PostUpdate
                    @Interval(2f)
                    @With(Enemy.class)
                    @After(value = Effects.class, method = "explode")
                    @After(value = Effects.Nested.class, method = "spark")
                    @After(method = "prepare")
                    void collide(Position position) {}

                    @PreUpdate
                    void prepare() {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("new SystemInfo(\"example.Movement\", \"collide\", 0, \"example.Update\", false,"
                        + " \"example.Position\").withGroupType(Update.class)"
                        + ".withAspect(new String[] {\"example.Position\", \"example.Enemy\"},"
                        + " new String[] {}, new String[] {}).withPhase(\"example.PostUpdate\").withInterval(2.0f)"
                        + ".withConstraints(");
    }

    @Test
    void constraintsAreRecordedByBinaryName() {
        var compilation = compileHost("""
                @Update
                    @With(Enemy.class)
                    @Interval(2f)
                    @Before(value = Effects.Nested.class, method = "spark")
                    @After(Effects.class)
                    @After(method = "prepare")
                    void collide(Position position) {}

                    @PreUpdate
                    void prepare() {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Movement$$Systems")
                .contains("new SystemInfo(\"example.Movement\", \"collide\", 0, \"example.Update\", false,"
                        + " \"example.Position\").withGroupType(Update.class)"
                        + ".withAspect(new String[] {\"example.Position\", \"example.Enemy\"},"
                        + " new String[] {}, new String[] {}).withInterval(2.0f).withConstraints(new"
                        + " OrderingConstraint(true, \"example.Effects$Nested\", \"spark\"), new"
                        + " OrderingConstraint(false, \"example.Effects\", \"\"), new OrderingConstraint(false,"
                        + " \"example.Movement\", \"prepare\"))")
                .contains("new SystemInfo(\"example.Movement\", \"prepare\", 1, \"example.Update\", false)"
                        + ".withGroupType(Update.class).withPhase(\"example.PreUpdate\")");
    }
}
