package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.ValueFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import org.junit.jupiter.api.Test;

/// Generated observers and the contributions that create them.
class ObserverGenerationTest {

    private static Compilation compileHost(String members) {
        var text = """
                package example;

                import be.imgn.ecs.Added;
                import be.imgn.ecs.Changed;
                import be.imgn.ecs.Commands;
                import be.imgn.ecs.EntityId;
                import be.imgn.ecs.OnAdd;
                import be.imgn.ecs.OnCreate;
                import be.imgn.ecs.OnDestroy;
                import be.imgn.ecs.OnRemove;
                import be.imgn.ecs.Query;
                import be.imgn.ecs.Read;
                import be.imgn.ecs.Store;
                import be.imgn.ecs.With;
                import be.imgn.ecs.Without;
                import be.imgn.ecs.World;
                import org.jspecify.annotations.Nullable;

                public final class Rules {
                    %s
                }
                """.formatted(members);
        var compilation = compile(with(source("example.Rules", text)));
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void anAdditionObserverWritingAFieldComponentStampsPerRowAndRaisesPerTableRun() {
        var compilation = compileHost("@OnAdd\n    void scale(Health health) {}");

        assertThat(compilation)
                .generatedSourceFile("example.$Rules$$scale$$Observer")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.spi.EventBatch;
                        import be.imgn.ecs.spi.GeneratedObserver;
                        import be.imgn.ecs.spi.ObserverInfo;
                        import be.imgn.ecs.spi.Table;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Rules$$scale$$Observer extends GeneratedObserver {
                            private final Rules host;
                            private final int id0;
                            private final $Health$$Impl c0 = new $Health$$Impl();

                            $Rules$$scale$$Observer(ObserverInfo info, Rules host, int id0) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                            }

                            @Override
                            public void dispatch(EventBatch batch) {
                                int start = begin();
                                var matches = matches();
                                Table current = null;
                                int[] changed0 = null;
                                boolean touched0 = false;
                                try {
                                    for (int i = 0, n = batch.size(); i < n; i++) {
                                        if (!matches[batch.tableId(i)]) {
                                            continue;
                                        }
                                        var table = batch.table(i);
                                        if (table != current) {
                                            if (touched0 && current != null) {
                                                current.raiseLatestStamp(id0, start);
                                                touched0 = false;
                                            }
                                            current = table;
                                            c0.$attach(table, table.column(id0));
                                            changed0 = table.changedStamps(id0);
                                        }
                                        int row = batch.row(i);
                                        c0.$row(row);
                                        c0.$load();
                                        host.scale(c0);
                                        if (changed0 == null) {
                                            c0.$store();
                                        } else if (c0.$storeChanged()) {
                                            changed0[row] = start;
                                            touched0 = true;
                                        }
                                    }
                                } finally {
                                    if (touched0 && current != null) {
                                        current.raiseLatestStamp(id0, start);
                                    }
                                    end();
                                }
                            }
                        }
                        """);
    }

    @Test
    void aRemovalObserverReadsNullableComponentsByTheTableEachEntityWasCapturedFrom() {
        var compilation = compileHost("""
                @OnRemove
                    void lost(@Read Health health, @Nullable @Read Velocity velocity, @EntityId long entity) {}
                """);

        assertThat(compilation)
                .generatedSourceFile("example.$Rules$$lost$$Observer")
                .isEqualTo("""
                        package example;

                        import be.imgn.ecs.spi.EventBatch;
                        import be.imgn.ecs.spi.GeneratedObserver;
                        import be.imgn.ecs.spi.ObserverInfo;
                        import be.imgn.ecs.spi.Table;
                        import javax.annotation.processing.Generated;

                        @Generated("be.imgn.ecs.processor.EcsProcessor")
                        final class $Rules$$lost$$Observer extends GeneratedObserver {
                            private final Rules host;
                            private final int id0;
                            private final $Health$$Impl c0 = new $Health$$Impl();
                            private final int id1;
                            private final $Velocity$$Impl c1 = new $Velocity$$Impl();

                            $Rules$$lost$$Observer(ObserverInfo info, Rules host, int id0, int id1) {
                                super(info, host);
                                this.host = host;
                                this.id0 = id0;
                                this.id1 = id1;
                            }

                            @Override
                            public void dispatch(EventBatch batch) {
                                var matches = matches();
                                Table current = null;
                                Table currentSource = null;
                                boolean p1 = false;
                                for (int i = 0, n = batch.size(); i < n; i++) {
                                    if (!matches[batch.tableId(i)]) {
                                        continue;
                                    }
                                    var table = batch.table(i);
                                    if (table != current) {
                                        current = table;
                                        c0.$attach(table, table.column(id0));
                                        int f1 = table.column(id1);
                                        if (f1 >= 0) {
                                            c1.$attach(table, f1);
                                        }
                                    }
                                    var source = batch.source(i);
                                    if (source != currentSource) {
                                        currentSource = source;
                                        p1 = source.column(id1) >= 0;
                                    }
                                    int row = batch.row(i);
                                    c0.$row(row);
                                    if (p1) {
                                        c1.$row(row);
                                    }
                                    c0.$load();
                                    host.lost(c0, p1 ? c1 : null, batch.entity(i));
                                }
                            }
                        }
                        """);
    }

    @Test
    void anObserverWritingAnAccessorComponentSnapshotsAndStampsTheCurrentRowWhenItThrows() {
        var source = generated(
                compileHost("@OnAdd\n    void placed(Position position) {}"), "example.$Rules$$placed$$Observer");

        assertThat(source)
                .containsIgnoringWhitespaces("""
                                if (changed0 != null) {
                                    c0.$snapshot();
                                }
                                host.placed(c0);
                                if (changed0 != null && c0.$storeChanged()) {
                        """)
                .containsIgnoringWhitespaces("""
                            } catch (Throwable failure) {
                                if (changed0 != null && c0.$accessorsChanged()) {
                                    changed0[row] = start;
                                    touched0 = true;
                                }
                                throw failure;
                            } finally {
                        """)
                .contains("        int row = 0;\n")
                .contains("                row = batch.row(i);\n")
                .doesNotContain("$load");
    }

    @Test
    void theFinallyOfABegunBatchEndsItsQueriesThenItsStart() {
        var source = generated(
                compileHost("@OnAdd\n    void spawned(Position position, @With(Velocity.class) Query nearby) {}"),
                "example.$Rules$$spawned$$Observer");

        assertThat(source)
                .containsIgnoringWhitespaces("""
                                int start = begin();
                                Queries.begin(q0);
                                var matches = matches();
                        """)
                .containsIgnoringWhitespaces("""
                                    host.spawned(c0, q0);
                                    Queries.reset(q0);
                        """)
                .containsIgnoringWhitespaces("""
                            } finally {
                                if (touched0 && current != null) {
                                    current.raiseLatestStamp(id0, start);
                                }
                                Queries.end(q0);
                                end();
                            }
                        """);
    }

    @Test
    void anObserverThatNeitherWritesNorFiltersTakesNoStart() {
        var source = generated(
                compileHost("@OnCreate\n    void created(@EntityId long entity, Commands commands, World world) {}"),
                "example.$Rules$$created$$Observer");

        assertThat(source)
                .doesNotContain("begin()")
                .doesNotContain("end()")
                .doesNotContain("Table")
                .contains("host.created(batch.entity(i), commands, world);");
    }

    @Test
    void aChangeFilterTestsTheRowsStampsInTheWindowAndItsComponentGetsAnId() {
        var source = generated(
                compileHost("@OnDestroy\n    @Changed(Health.class)\n    void gone(@EntityId long entity) {}"),
                "example.$Rules$$gone$$Observer");

        assertThat(source)
                .contains("int start = begin();\n        int since = since();")
                .contains("changedFilter0 = table.changedStamps(id0);")
                .contains("if (!(changedFilter0 != null && Stamps.within(changedFilter0[row], since, start))) {")
                .contains("$Rules$$gone$$Observer(ObserverInfo info, Rules host, int id0)");
    }

    @Test
    void aChangeFilterOnAQueryOnlyTakesAStartAndAWindow() {
        var source = generated(
                compileHost("@OnCreate\n    void seen(@With(Health.class) @Changed(Health.class) Query changed) {}"),
                "example.$Rules$$seen$$Observer");

        assertThat(source).containsIgnoringWhitespaces("""
                        int start = begin();
                        int since = since();
                        Queries.begin(q0, since, start);
                """);
    }

    @Test
    void aWritableStoreIsStampedWithTheBatchStart() {
        var source = generated(
                compileHost("@OnAdd(Enemy.class)\n    void enlisted(@EntityId long entity, Store<Health> healths) {}"),
                "example.$Rules$$enlisted$$Observer");

        assertThat(source).contains("int start = begin();\n        s0.stamp(start);");
    }

    @Test
    void valuesAreReadAndCheckedBeforeTheBatchStarts() {
        var source = generated(
                compileHost("@OnAdd\n    void aimed(Health health, @ActiveCamera Camera camera) {}"),
                "example.$Rules$$aimed$$Observer");

        // A value's null check throws before begin(), so a batch that fails it never leaves its start open.
        assertThat(source.indexOf("var value0 = v0.get();"))
                .isNotNegative()
                .isLessThan(source.indexOf("int start = begin();"));
        assertThat(source.indexOf("throw new IllegalStateException"))
                .isNotNegative()
                .isLessThan(source.indexOf("int start = begin();"));
    }

    @Test
    void aHostWithOnlyObserversGetsAContributionOverridingObservers() {
        var source = generated(compileHost("""
                        @OnAdd
                            void added(Health health) {}

                            @OnRemove
                            @Without(Frozen.class)
                            void removed(@Read Health health, @Nullable @Read Position position) {}

                            @OnCreate
                            void created(Commands commands) {}

                            @OnDestroy
                            @Added(Velocity.class)
                            void destroyed(@EntityId long entity) {}
                        """), "example.$Rules$$Systems");

        assertThat(source)
                .containsIgnoringWhitespaces("""
                            @Override
                            public GeneratedSystem[] create(EngineContext context) {
                                return new GeneratedSystem[0];
                            }
                        """)
                .containsIgnoringWhitespaces("""
                            private Rules host() {
                                var host = instance;
                                if (host == null) {
                                    host = provider.get();
                                    instance = host;
                                }
                                return host;
                            }
                        """)
                .contains("info0 = new ObserverInfo(\"example.Rules\", \"added\", 0, ObserverEvent.ADD,"
                        + " \"example.Health\", \"example.Health\");")
                .contains("info1 = new ObserverInfo(\"example.Rules\", \"removed\", 1, ObserverEvent.REMOVE,"
                        + " \"example.Health\", \"example.Health\", \"example.Position\").withAspect(new String[]"
                        + " {\"example.Health\"}, new String[] {\"example.Frozen\"}, new String[] {})"
                        + ".withCaptured(new String[] {\"example.Health\", \"example.Position\"});")
                .contains(
                        "info2 = new ObserverInfo(\"example.Rules\", \"created\", 2, ObserverEvent.CREATE," + " null);")
                .contains("info3 = new ObserverInfo(\"example.Rules\", \"destroyed\", 3, ObserverEvent.DESTROY,"
                        + " null).withAspect(new String[] {\"example.Velocity\"}, new String[] {}, new String[] {})"
                        + ".withChanges(new String[] {}, new String[] {\"example.Velocity\"})"
                        + ".withCaptured(new String[] {\"example.Velocity\"});")
                .contains("""
                                if (context.builds(info2)) {
                                    var commands = context.commands(info2);
                                    observers.add(new $Rules$$created$$Observer(info2, host(), commands));
                                }
                        """)
                .contains("observers.add(new $Rules$$destroyed$$Observer(info3, host(), id0));");
    }

    @Test
    void systemsAndObserversShareOneHostAndAreNumberedInDeclarationOrder() {
        var source = generated(compileHost("""
                        @OnAdd
                            void added(Health health) {}

                            @Update
                            void move(Position position) {}

                            @OnRemove
                            void removed(@Read Health health) {}
                        """), "example.$Rules$$Systems");

        assertThat(source)
                .containsOnlyOnce("provider.get()")
                .contains("systems.add(new $Rules$$move$$System(info1, host(), id0));")
                .contains("new SystemInfo(\"example.Rules\", \"move\", 1, ")
                .contains("new ObserverInfo(\"example.Rules\", \"added\", 0, ")
                .contains("new ObserverInfo(\"example.Rules\", \"removed\", 2, ")
                .contains("observers.add(new $Rules$$added$$Observer(info0, host(), id0));");
    }

    @Test
    void observersValueUsesJoinTheContributionsValues() {
        var source = generated(compileHost("""
                        @RenderAlpha
                            @Update
                            float alpha() {
                                return 1f;
                            }

                            @OnAdd
                            void added(
                                    Health health, @RenderAlpha float alpha, @ActiveCamera @Nullable Camera camera) {}
                        """), "example.$Rules$$Systems");

        assertThat(source)
                .contains("new ValueUse(\"example.Rules\", \"alpha\", \"example.RenderAlpha\", ColumnKind.FLOAT,"
                        + " \"float\", true, false),")
                .contains("new ValueUse(\"example.Rules\", \"added\", \"example.RenderAlpha\", ColumnKind.FLOAT,"
                        + " \"float\", false, false),")
                .contains("new ValueUse(\"example.Rules\", \"added\", \"example.ActiveCamera\", ColumnKind.REFERENCE,"
                        + " \"example.Camera\", false, true)")
                .contains("observers.add(new $Rules$$added$$Observer(info1, host(), id0, value0(context).slot(),"
                        + " value1(context).slot()));");
    }

    @Test
    void everyEventAndParameterKindCompilesWithoutWarnings() {
        compileHost("""
                @OnAdd
                    void scale(
                            Health health, @Nullable Position position, @Read Velocity velocity, @EntityId long entity,
                            World world, Commands commands, Store<Health> healths, @Read Store<Position> positions,
                            @With(Velocity.class) Query query, @RenderAlpha float alpha) {}

                    @OnRemove(Enemy.class)
                    void lost(@Read Health health, @Nullable @Read Velocity velocity, World world, Commands commands) {}

                    @OnCreate
                    @With(Position.class)
                    void created(Position position, @EntityId long entity, @With(Health.class) Query query) {}

                    @OnDestroy
                    @Changed(Health.class)
                    void destroyed(
                            @EntityId long entity, Store<Health> healths, @ActiveCamera @Nullable Camera camera) {}
                """);
    }
}
