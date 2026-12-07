package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.classPathOf;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import java.nio.file.Path;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/// The access every system records, and the entry points of a `@Parallel` system's class.
class ParallelGenerationTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.Changed;
            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.Parallel;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Reads;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.WithAny;
            import be.imgn.ecs.Without;
            import be.imgn.ecs.World;
            import be.imgn.ecs.Writes;
            import org.jspecify.annotations.Nullable;

            public final class Jobs {
                %s
            }
            """;

    // A group whose systems run one at a time, on the loop thread.
    private static final JavaFileObject SERIAL = source("example.Serial", """
            package example;

            import be.imgn.ecs.GroupingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @GroupingAnnotation(parallel = false)
            @Target(ElementType.METHOD)
            public @interface Serial {}
            """);

    private static final JavaFileObject PRE_SERIAL =
            PhaseFixtures.phase("PreSerial", "group = Serial.class, before = Serial.class");

    private static Compilation compileHost(String members) {
        var compilation =
                compile(ValueFixtures.with(SERIAL, PRE_SERIAL, source("example.Jobs", HOST.formatted(members))));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    private static String access(String reads, String writes, boolean declared, boolean group, boolean parallel) {
        return ".withAccess(new SystemAccess(List.of(" + reads + "), List.of(" + writes + "), " + declared + ", "
                + group + ", " + parallel + "))";
    }

    @Test
    void everyParameterKindAndAnnotationMakesTheAccess() {
        var compilation = compileHost("""
                @Update
                    @With(Enemy.class)
                    @WithAny({Dead.class, Burning.class})
                    @Without(Frozen.class)
                    @Reads(String.class)
                    @Writes({Integer.class, Health.class})
                    void a(Position position, @Read Velocity velocity, @Nullable Health health,
                            @EntityId long entity, Commands commands, World world,
                            @Read Store<Poisoned> poisoned, Store<Velocity> velocities,
                            @With(Dead.class) @Without(Enemy.class) Query dead) {}

                    @Update
                    void b(@Read Position position) {}

                    @Update
                    void c(Commands commands) {}

                    @Update
                    @Reads({})
                    void d() {}
                """);
        var contribution = generated(compilation, "example.$Jobs$$Systems");
        assertThat(contribution)
                .contains(access(
                        "\"example.Enemy\", \"example.Dead\", \"example.Burning\", \"example.Poisoned\","
                                + " \"java.lang.String\"",
                        "\"example.Position\", \"example.Health\", \"example.Velocity\", \"java.lang.Integer\"",
                        true,
                        true,
                        false))
                .contains(access("\"example.Position\"", "", false, true, false) + ";")
                .contains("\"c\", 2, \"example.Update\", false).withGroupType(Update.class)"
                        + access("", "", false, true, false))
                .contains("\"d\", 3, \"example.Update\", false).withGroupType(Update.class)"
                        + access("", "", true, true, false));
    }

    @Test
    void theGroupsDeclarationGivesGroupParallel() {
        var compilation = compileHost("""
                @Serial
                    void a(Position position) {}

                    @PreSerial
                    void b(Position position) {}

                    @Standalone
                    void c(Position position) {}

                    @Update
                    @Parallel
                    void d(Position position) {}
                """);
        assertThat(generated(compilation, "example.$Jobs$$Systems"))
                .contains("\"a\", 0, \"example.Serial\", false, \"example.Position\").withGroupType(Serial.class)"
                        + access("", "\"example.Position\"", false, false, false))
                .contains(".withPhase(\"example.PreSerial\")" + access("", "\"example.Position\"", false, false, false))
                .contains("\"c\", 2, null, \"example.Position\")"
                        + access("", "\"example.Position\"", false, true, false))
                .contains("\"d\", 3, \"example.Update\", false, \"example.Position\").withGroupType(Update.class)"
                        + access("", "\"example.Position\"", false, true, true));
    }

    @Test
    void theGroupsDeclarationIsReadFromAClassFile(@TempDir Path directory) {
        var library = compile(ValueFixtures.with(SERIAL, PRE_SERIAL));
        assertThat(library).succeeded();
        var compilation = compile(
                classPathOf(library, directory),
                source("example.Jobs", HOST.formatted("@Serial\n    void a(@Read Position position) {}")));
        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "example.$Jobs$$Systems"))
                .contains(access("\"example.Position\"", "", false, false, false));
    }

    @Test
    void onlyAParallelSystemGetsTheEntryPoints() {
        var compilation = compileHost("""
                @Update
                    void a(Position position) {}

                    @Update
                    @Parallel
                    void b(Position position) {}
                """);
        assertThat(generated(compilation, "example.$Jobs$$a$$System"))
                .doesNotContain("openNode")
                .doesNotContain("prepareChunks")
                .doesNotContain("newWorkerInstance")
                .doesNotContain("fromRow")
                .doesNotContain("tableCount()")
                .doesNotContain("table(int");
        assertThat(generated(compilation, "example.$Jobs$$b$$System"))
                .contains("public boolean openNode(float delta)")
                .contains("public void prepareChunks(GeneratedSystem primary)")
                .contains("public void run(Table table, int fromRow, int toRow, Commands commands)")
                .contains("public GeneratedSystem newWorkerInstance(EngineContext context)")
                .doesNotContain("tableCount()")
                .doesNotContain("Table table(int");
    }

    @Test
    void aReadOnlyParallelSystemRunsItsLoopOverTheChunk() {
        var compilation = compileHost("""
                @Update
                    @Parallel
                    void a(@Read Position position, @Nullable @Read Health health, @EntityId long entity,
                            @Delta float delta, Commands commands) {}
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Jobs$$a$$System")
                .contains("""
                            private float nodeDelta;

                        """)
                .contains("""
                            @Override
                            public boolean openNode(float delta) {
                                nodeDelta = delta;
                                return true;
                            }

                            @Override
                            public void prepareChunks(GeneratedSystem primary) {
                                var node = ($Jobs$$a$$System) primary;
                                nodeDelta = node.nodeDelta;
                            }

                            @Override
                            public void run(Table table, int fromRow, int toRow, Commands commands) {
                                float delta = nodeDelta;
                                c0.$attach(table, table.column(id0));
                                int f1 = table.column(id1);
                                boolean p1 = f1 >= 0;
                                if (p1) {
                                    c1.$attach(table, f1);
                                }
                                long[] entities = table.entities();
                                for (int row = fromRow; row < toRow; row++) {
                                    c0.$row(row);
                                    if (p1) {
                                        c1.$row(row);
                                    }
                                    if (p1) {
                                        c1.$load();
                                    }
                                    host.a(c0, p1 ? c1 : null, entities[row], delta, commands);
                                }
                            }

                            @Override
                            public GeneratedSystem newWorkerInstance(EngineContext context) {
                                var commands = context.commands(info());
                                return new $Jobs$$a$$System(info(), host, id0, id1, commands);
                            }
                        """);
    }

    @Test
    void aParallelSystemWithQueriesBeginsThemPerInstanceAndResetsThemAfterEachCall() {
        var compilation = compileHost("""
                @Update
                    @Parallel
                    void a(@Read Position position, @With(Enemy.class) Query enemies,
                            @Changed(Health.class) Query hurt, @Read Store<Health> healths) {}
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Jobs$$a$$System")
                .contains("""
                            @Override
                            public boolean openNode(float delta) {
                                nodeStart = begin();
                                nodeSince = since();
                                Queries.begin(q0);
                                Queries.begin(q1, nodeSince, nodeStart);
                                return true;
                            }

                            @Override
                            public void prepareChunks(GeneratedSystem primary) {
                                var node = ($Jobs$$a$$System) primary;
                                nodeStart = node.nodeStart;
                                nodeSince = node.nodeSince;
                                Queries.begin(q0);
                                Queries.begin(q1, nodeSince, nodeStart);
                            }
                        """)
                .contains("""
                                    host.a(c0, q0, q1, s0);
                                    Queries.reset(q0);
                                    Queries.reset(q1);
                        """)
                .contains("""
                            @Override
                            public GeneratedSystem newWorkerInstance(EngineContext context) {
                                var commands = context.commands(info());
                                return new $Jobs$$a$$System(info(), host, id0, \
                        new $Health$$Store(context.stores(), context.storeComponentId(info(), "example.Health"), true, \
                        commands), context.query(info(), new String[] {"example.Enemy"}, new String[] {}, \
                        new String[] {}), context.query(info(), new String[] {"example.Health"}, new String[] {}, \
                        new String[] {}, new String[] {"example.Health"}, new String[] {}));
                            }
                        """);
        // The engine ends every begun instance's queries; only the path without workers ends its own.
        var source = generated(compilation, "example.$Jobs$$a$$System");
        assertThat(source.substring(source.indexOf("public boolean openNode"))).doesNotContain("Queries.end");
    }

    @Test
    void aParallelWriterStampsPerChunkAndRaisesLatestStampsInTheChunksFinally() {
        var compilation = compileHost("""
                @Update
                    @Parallel
                    @Interval(0.5f)
                    void a(Health health, @Delta float delta, @RenderAlpha float alpha,
                            @ActiveCamera Camera camera) {}
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Jobs$$a$$System")
                .contains("""
                            @Override
                            public boolean openNode(float tickDelta) {
                                accumulator = Math.min(accumulator + tickDelta, 2.0 * 0.5f);
                                if (accumulator < 0.5f) {
                                    return false;
                                }
                                accumulator -= 0.5f;
                                float delta = 0.5f;
                                nodeDelta = delta;
                                nodeStart = begin();
                                var value0 = v0.get();
                                var value1 = v1.get();
                                if (value1 == null) {
                        """)
                .contains("""
                                nodeValue0 = value0;
                                nodeValue1 = value1;
                                return true;
                            }
                        """)
                .contains("""
                            public void run(Table table, int fromRow, int toRow, Commands commands) {
                                float delta = nodeDelta;
                                int start = nodeStart;
                                var value0 = nodeValue0;
                                var value1 = Objects.requireNonNull(nodeValue1);
                                if (table.changedStamps(id0) == null) {
                                    c0.$attach(table, table.column(id0));
                                    for (int row = fromRow; row < toRow; row++) {
                        """)
                .contains("""
                                } else {
                                    c0.$attach(table, table.column(id0));
                                    int[] changed0 = table.changedStamps(id0);
                                    boolean touched0 = false;
                                    int row = fromRow;
                                    try {
                                        for (; row < toRow; row++) {
                        """)
                .contains("""
                                    } finally {
                                        if (touched0) {
                                            table.raiseLatestStamp(id0, start);
                                        }
                                    }
                                }
                            }
                        """)
                .contains("return new $Jobs$$a$$System(info(), host, id0, v0, v1);");
    }

    @Test
    void aChangeFilteredParallelSystemSkipsAChunkOfATableWithNoNewerStamp() {
        var compilation = compileHost("""
                @Update
                    @Parallel
                    @Changed(Health.class)
                    void a(Position position) {}
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Jobs$$a$$System")
                .contains("""
                            public void run(Table table, int fromRow, int toRow, Commands commands) {
                                int start = nodeStart;
                                int since = nodeSince;
                                if (!(Stamps.newer(table.latestStamp(id1), since))) {
                                    return;
                                }
                                c0.$attach(table, table.column(id0));
                        """)
                .contains("for (; row < toRow; row++) {")
                .contains("return new $Jobs$$a$$System(info(), host, id0, id1);");
    }
}
