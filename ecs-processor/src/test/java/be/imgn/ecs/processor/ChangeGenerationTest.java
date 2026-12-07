package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.ValueFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class ChangeGenerationTest {

    private static final JavaFileObject HEALTH_BAR = source("example.HealthBar", """
            package example;

            import be.imgn.ecs.Component;

            @Component
            public class HealthBar {
                public float width;
            }
            """);

    private static Compilation compileHost(String members) {
        var text = """
                package example;

                import be.imgn.ecs.Added;
                import be.imgn.ecs.Changed;
                import be.imgn.ecs.Delta;
                import be.imgn.ecs.Interval;
                import be.imgn.ecs.Query;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;
                import be.imgn.ecs.With;

                public final class Hud {
                    %s
                }
                """.formatted(members);
        var compilation = compile(with(HEALTH_BAR, source("example.Hud", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void aReadOnlySystemWithoutChangeFiltersKeepsTheLoopOfASystemThatOnlyReads() {
        var compilation = compileHost("""
                @Simulation
                    void look(@Read Health health, @Read Position position, @Read Store<Velocity> velocities) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$look$$System")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.spi.GeneratedSystem;
                        import be.imgn.ecs.spi.SystemInfo;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Hud$$look$$System extends GeneratedSystem {
                            private final Hud host;
                            private final int id0;
                            private final $Health$$Impl c0 = new $Health$$Impl();
                            private final int id1;
                            private final $Position$$Impl c1 = new $Position$$Impl();
                            private final $Velocity$$Store s0;

                            $Hud$$look$$System(SystemInfo info, Hud host, int id0, int id1, $Velocity$$Store s0) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.id1 = id1;
                                this.s0 = s0;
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
                                        c0.$load();
                                        host.look(c0, c1, s0);
                                    }
                                }
                            }
                        }
                        """);
    }

    @Test
    void aChangedSystemHasTheStampingBodyOnly() {
        var compilation = compileHost("""
                @Simulation
                    @Changed(Health.class)
                    void refresh(@Read Health health, HealthBar bar) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$refresh$$System")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.spi.GeneratedSystem;
                        import be.imgn.ecs.spi.Stamps;
                        import be.imgn.ecs.spi.SystemInfo;
                        import be.imgn.ecs.spi.Table;
                        import java.util.Objects;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Hud$$refresh$$System extends GeneratedSystem {
                            private final Hud host;
                            private final int id0;
                            private final $Health$$Impl c0 = new $Health$$Impl();
                            private final int id1;
                            private final $HealthBar$$Impl c1 = new $HealthBar$$Impl();

                            $Hud$$refresh$$System(SystemInfo info, Hud host, int id0, int id1) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.id1 = id1;
                            }

                            @Override
                            public void run(float delta) {
                                int start = begin();
                                int since = since();
                                for (int t = 0, count = tableCount; t < count; t++) {
                                    var table = tables[t];
                                    if (table.size() == 0) {
                                        continue;
                                    }
                                    if (!(Stamps.newer(table.latestStamp(id0), since))) {
                                        continue;
                                    }
                                    runStamping(table, start, since);
                                }
                            }

                            private void runStamping(Table table, int start, int since) {
                                int n = table.size();
                                c0.$attach(table, table.column(id0));
                                c1.$attach(table, table.column(id1));
                                int[] changed1 = table.changedStamps(id1);
                                int[] changedFilter0 = Objects.requireNonNull(table.changedStamps(id0));
                                boolean touched1 = false;
                                int row = 0;
                                try {
                                    for (; row < n; row++) {
                                        if (!(Stamps.within(changedFilter0[row], since, start))) {
                                            continue;
                                        }
                                        c0.$row(row);
                                        c1.$row(row);
                                        c0.$load();
                                        c1.$load();
                                        host.refresh(c0, c1);
                                        if (changed1 == null) {
                                            c1.$store();
                                        } else if (c1.$storeChanged()) {
                                            changed1[row] = start;
                                            touched1 = true;
                                        }
                                    }
                                } finally {
                                    if (touched1) {
                                        table.raiseLatestStamp(id1, start);
                                    }
                                }
                            }
                        }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$Systems")
                .contains("info0 = new SystemInfo(\"example.Hud\", \"refresh\", 0,"
                        + " \"example.Simulation\", false, \"example.Health\", \"example.HealthBar\")"
                        + ".withGroupType(Simulation.class).withChanges(new"
                        + " String[] {\"example.Health\"}, new String[] {})"
                        + ".withAccess(new SystemAccess(List.of(\"example.Health\"), List.of(\"example.HealthBar\"),"
                        + " false,"
                        + " true, false));")
                .contains("systems.add(new $Hud$$refresh$$System(info0, host(), id0, id1));");
    }

    @Test
    void aFilterComponentThatIsNotAParameterGetsAnIdAfterTheParameters() {
        var compilation = compileHost("""
                @Simulation
                    @Changed({Health.class, Position.class})
                    @Added(Enemy.class)
                    void refresh(HealthBar bar) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$refresh$$System")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.spi.GeneratedSystem;
                        import be.imgn.ecs.spi.Stamps;
                        import be.imgn.ecs.spi.SystemInfo;
                        import be.imgn.ecs.spi.Table;
                        import java.util.Objects;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Hud$$refresh$$System extends GeneratedSystem {
                            private final Hud host;
                            private final int id0;
                            private final $HealthBar$$Impl c0 = new $HealthBar$$Impl();
                            private final int id1;
                            private final int id2;
                            private final int id3;

                            $Hud$$refresh$$System(SystemInfo info, Hud host, int id0, int id1, int id2, int id3) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.id1 = id1;
                                this.id2 = id2;
                                this.id3 = id3;
                            }

                            @Override
                            public void run(float delta) {
                                int start = begin();
                                int since = since();
                                for (int t = 0, count = tableCount; t < count; t++) {
                                    var table = tables[t];
                                    if (table.size() == 0) {
                                        continue;
                                    }
                                    if (!(Stamps.newer(table.latestStamp(id1), since) || \
                        Stamps.newer(table.latestStamp(id2), since))) {
                                        continue;
                                    }
                                    if (!(Stamps.newer(table.latestStamp(id3), since))) {
                                        continue;
                                    }
                                    runStamping(table, start, since);
                                }
                            }

                            private void runStamping(Table table, int start, int since) {
                                int n = table.size();
                                c0.$attach(table, table.column(id0));
                                int[] changed0 = table.changedStamps(id0);
                                int[] changedFilter0 = Objects.requireNonNull(table.changedStamps(id1));
                                int[] changedFilter1 = Objects.requireNonNull(table.changedStamps(id2));
                                int[] addedFilter0 = Objects.requireNonNull(table.addedStamps(id3));
                                boolean touched0 = false;
                                int row = 0;
                                try {
                                    for (; row < n; row++) {
                                        if (!(Stamps.within(changedFilter0[row], since, start) || \
                        Stamps.within(changedFilter1[row], since, start))) {
                                            continue;
                                        }
                                        if (!(Stamps.within(addedFilter0[row], since, start))) {
                                            continue;
                                        }
                                        c0.$row(row);
                                        c0.$load();
                                        host.refresh(c0);
                                        if (changed0 == null) {
                                            c0.$store();
                                        } else if (c0.$storeChanged()) {
                                            changed0[row] = start;
                                            touched0 = true;
                                        }
                                    }
                                } finally {
                                    if (touched0) {
                                        table.raiseLatestStamp(id0, start);
                                    }
                                }
                            }
                        }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$Systems")
                .contains("""
                                    int id0 = context.componentId("example.HealthBar");
                                    int id1 = context.componentId("example.Health");
                                    int id2 = context.componentId("example.Position");
                                    int id3 = context.componentId("example.Enemy");
                        """)
                .contains("new SystemInfo(\"example.Hud\", \"refresh\", 0, \"example.Simulation\", false,"
                        + " \"example.HealthBar\")"
                        + ".withGroupType(Simulation.class)"
                        + ".withAspect(new String[] {\"example.HealthBar\","
                        + " \"example.Health\","
                        + " \"example.Position\", \"example.Enemy\"}, new String[] {}, new String[] {})"
                        + ".withChanges(new String[] {\"example.Health\", \"example.Position\"}, new String[]"
                        + " {\"example.Enemy\"})"
                        + ".withAccess(new SystemAccess(List.of(\"example.Health\", \"example.Position\","
                        + " \"example.Enemy\"),"
                        + " List.of(\"example.HealthBar\"), false, true, false));")
                .contains("systems.add(new $Hud$$refresh$$System(info0, host(), id0, id1, id2, id3));");
    }

    @Test
    void aChangeFilteredQueryUsesTheSystemsWindowInASystemThatWritesNothing() {
        var compilation = compileHost("""
                @Simulation
                    void hunt(@Read Position position,
                            @With(Enemy.class) @Changed(Position.class) @Added(Health.class) Query moved) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$hunt$$System")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.Query;
                        import be.imgn.ecs.spi.GeneratedSystem;
                        import be.imgn.ecs.spi.Queries;
                        import be.imgn.ecs.spi.SystemInfo;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Hud$$hunt$$System extends GeneratedSystem {
                            private final Hud host;
                            private final int id0;
                            private final $Position$$Impl c0 = new $Position$$Impl();
                            private final Query q0;

                            $Hud$$hunt$$System(SystemInfo info, Hud host, int id0, Query q0) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.q0 = q0;
                            }

                            @Override
                            public void run(float delta) {
                                int start = begin();
                                int since = since();
                                Queries.begin(q0, since, start);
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
                                            host.hunt(c0, q0);
                                            Queries.reset(q0);
                                        }
                                    }
                                } finally {
                                    Queries.end(q0);
                                }
                            }
                        }
                        """);
        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$Systems")
                .contains("context.query(info0, new String[] {\"example.Enemy\", \"example.Position\","
                        + " \"example.Health\"}, new String[] {}, new String[] {}, new String[]"
                        + " {\"example.Position\"}, new String[] {\"example.Health\"})");
    }

    @Test
    void aNoEntitySystemWritingThroughAStoreBeginsAndStampsItsStore() {
        var compilation = compileHost("""
                @Simulation
                    @Interval(0.5f)
                    void spread(Store<Health> healths, @Read Store<Position> positions, @Delta float delta) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$spread$$System")
                .contains("""
                                accumulator -= 0.5f;
                                float delta = 0.5f;
                                int start = begin();
                                s0.stamp(start);
                                host.spread(s0, s1, delta);
                        """)
                .doesNotContain("s1.stamp");
    }

    @Test
    void aSystemWhoseOnlyStoresAreReadOnlyNeitherBeginsNorStamps() {
        var compilation = compileHost("""
                @Simulation
                    void watch(@Read Store<Health> healths) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$watch$$System")
                .doesNotContain("begin()")
                .doesNotContain("stamp");
    }

    @Test
    void anAddedFilterOnATagUsesItsAddedStamps() {
        var compilation = compileHost("""
                @Simulation
                    @Added(Enemy.class)
                    void greet(@Read Position position) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Hud$$greet$$System")
                .contains("int[] addedFilter0 = Objects.requireNonNull(table.addedStamps(id1));")
                .contains("if (!(Stamps.newer(table.latestStamp(id1), since))) {")
                .contains("if (!(Stamps.within(addedFilter0[row], since, start))) {")
                .doesNotContain("changedStamps");
    }
}
