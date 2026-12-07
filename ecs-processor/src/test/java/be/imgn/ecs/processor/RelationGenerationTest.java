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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RelationGenerationTest {

    private static Compilation compileCleanly(JavaFileObject... sources) {
        var compilation = compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void relationshipImplementationLeavesTheTargetToAdds() {
        var compilation = compileCleanly(RelationFixtures.TARGETS);

        assertThat(compilation).generatedSourceFile("example.$Targets$$Impl").isEqualTo("""
                package example;

                import be.imgn.ecs.spi.Columns;
                import be.imgn.ecs.spi.Table;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Targets$$Impl extends Targets {
                    private float[] $c0;
                    private long[] $c1;
                    private int $row;

                    public $Targets$$Impl() {
                        $c0 = new float[1];
                        $c1 = new long[1];
                        super();
                    }

                    public void $attach(Table table, int first) {
                        $c0 = table.floats(first);
                        $c1 = table.longs(first + 1);
                    }

                    public void $attach(Columns columns, int first) {
                        $c0 = columns.floats(first);
                        $c1 = columns.longs(first + 1);
                    }

                    public void $row(int row) {
                        $row = row;
                    }

                    public void $load() {
                        lockedFor = $c0[$row];
                        target = $c1[$row];
                    }

                    public void $store() {
                        $c0[$row] = lockedFor;
                    }

                    public void $snapshot() {
                    }

                    public boolean $storeChanged() {
                        var $changed = false;
                        float $v0 = lockedFor;
                        if (Float.floatToRawIntBits($c0[$row]) != Float.floatToRawIntBits($v0)) {
                            $c0[$row] = $v0;
                            $changed = true;
                        }
                        return $changed;
                    }

                    public boolean $accessorsChanged() {
                        return false;
                    }

                    static void $copyIn(Targets value, Table table, int first, int row) {
                        table.floats(first)[row] = value.lockedFor;
                        table.longs(first + 1)[row] = value.target;
                    }

                    static void $copyInBack(Targets value, Table table, int first, int row) {
                        table.floats(first)[row] = value.lockedFor;
                    }

                    static boolean $copyInChanged(Targets value, Table table, int first, int row) {
                        var $changed = false;
                        var $v0 = value.lockedFor;
                        var $c0 = table.floats(first);
                        if (Float.floatToRawIntBits($c0[row]) != Float.floatToRawIntBits($v0)) {
                            $c0[row] = $v0;
                            $changed = true;
                        }
                        return $changed;
                    }

                    static void $copyOut(Table table, int first, int row, Targets into) {
                        into.lockedFor = table.floats(first)[row];
                        into.target = table.longs(first + 1)[row];
                    }

                    public void $copyTo(Targets into) {
                        into.lockedFor = $c0[$row];
                        into.target = $c1[$row];
                    }
                }
                """);
    }

    @Test
    void relationshipDescriptorRecordsItsTargetAndPolicy() {
        var compilation = compileCleanly(RelationFixtures.TARGETS);

        assertThat(generated(compilation, "example.$Targets$$Component"))
                .contains("public static final String LAYOUT = \"F lockedFor FLOAT float\\n\"\n"
                        + "            + \"F target LONG long ref\";")
                .contains("super(Targets.class, new ColumnKind[] {ColumnKind.FLOAT, ColumnKind.LONG},"
                        + " new boolean[] {false, true}, 1, OnTargetDestroyed.REMOVE);")
                .contains("$Targets$$Impl.$copyIn((Targets) value, table, column, row);");
    }

    @Test
    void relationshipStore() {
        var compilation = compileCleanly(RelationFixtures.TARGETS);

        assertThat(compilation).generatedSourceFile("example.$Targets$$Store").isEqualTo("""
                package example;

                import static java.util.Objects.requireNonNull;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.Cursor;
                import be.imgn.ecs.RelationStore;
                import be.imgn.ecs.spi.Columns;
                import be.imgn.ecs.spi.Cursors;
                import be.imgn.ecs.spi.StoreSupport;
                import javax.annotation.processing.Generated;
                import org.jspecify.annotations.Nullable;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Targets$$Store extends RelationStore<Targets> {
                    @Nullable
                    private Columns cursorColumns;
                    private int stamp;
                    private final $Targets$$Impl cursorView = new $Targets$$Impl();

                    public $Targets$$Store(StoreSupport support, int componentId, boolean readOnly, \
                @Nullable Commands owner) {
                        super(support, componentId, readOnly, owner);
                    }

                    @Override
                    public void read(long entity, Targets into) {
                        requireNonNull(into, "into");
                        checkAccess();
                        long location = support().locate(entity);
                        var table = support().table((int) (location >>> 32));
                        int column = table.column(componentId());
                        if (column < 0) {
                            throw support().missing(entity, componentId());
                        }
                        $Targets$$Impl.$copyOut(table, column, (int) location, into);
                    }

                    @Override
                    public void read(Cursor cursor, Targets into) {
                        requireNonNull(into, "into");
                        checkAccess();
                        var columns = Cursors.columns(cursor);
                        if (columns != cursorColumns) {
                            attachCursor(cursor, columns);
                        }
                        cursorView.$row(Cursors.row(cursor));
                        cursorView.$copyTo(into);
                    }

                    private void attachCursor(Cursor cursor, Columns columns) {
                        int column = Cursors.table(cursor).column(componentId());
                        if (column < 0) {
                            throw support().missing(cursor.entity(), componentId());
                        }
                        cursorView.$attach(columns, column);
                        cursorColumns = columns;
                    }

                    @Override
                    public void write(long entity, Targets from) {
                        requireNonNull(from, "from");
                        checkWritable();
                        checkOwnerRunning();
                        checkAccess();
                        long location = support().locate(entity);
                        var table = support().table((int) (location >>> 32));
                        int column = table.column(componentId());
                        if (column < 0) {
                            throw support().missing(entity, componentId());
                        }
                        int row = (int) location;
                        int[] changed = table.changedStamps(componentId());
                        if (changed == null) {
                            $Targets$$Impl.$copyInBack(from, table, column, row);
                        } else if ($Targets$$Impl.$copyInChanged(from, table, column, row)) {
                            int stamp = owned() ? this.stamp : support().counter();
                            changed[row] = stamp;
                            table.raiseLatestStamp(componentId(), stamp);
                        }
                    }

                    public void stamp(int start) {
                        this.stamp = start;
                    }

                    @Override
                    public boolean has(long entity) {
                        checkAccess();
                        return support().has(entity, componentId());
                    }

                    @Override
                    public void add(Commands commands, long entity, Targets value) {
                        requireNonNull(commands, "commands");
                        requireNonNull(value, "value");
                        checkWritable();
                        checkAccess();
                        var buffer = support().record(commands, entity, componentId());
                        var copied = false;
                        try {
                            int row = buffer.size() - 1;
                            $Targets$$Impl.$copyIn(value, buffer, 0, row);
                            long r1 = buffer.longs(1)[row];
                            if (r1 < 0L) {
                                support().checkReference(commands, r1);
                            }
                            copied = true;
                        } finally {
                            if (!copied) {
                                support().unrecord(commands);
                            }
                        }
                    }

                    @Override
                    public void add(Commands commands, long entity) {
                        requireNonNull(commands, "commands");
                        checkWritable();
                        checkAccess();
                        throw new IllegalArgumentException("A relationship is added with a value: " \
                + Targets.class.getName());
                    }

                    @Override
                    public void remove(Commands commands, long entity) {
                        requireNonNull(commands, "commands");
                        checkWritable();
                        checkAccess();
                        support().recordRemove(commands, entity, componentId());
                    }

                    @Override
                    public void add(long entity, Targets value) {
                        requireNonNull(value, "value");
                        checkWritable();
                        checkStructural();
                        support().addValue(entity, componentId(), value);
                    }

                    @Override
                    public void add(long entity) {
                        checkWritable();
                        checkStructural();
                        throw new IllegalArgumentException("A relationship is added with a value: " \
                + Targets.class.getName());
                    }

                    @Override
                    public void remove(long entity) {
                        checkWritable();
                        checkStructural();
                        support().remove(entity, componentId());
                    }
                }
                """);
    }

    @Test
    void relationshipWithAnAccessorDataMember() {
        var compilation = compileCleanly(RelationFixtures.TETHER);

        var impl = generated(compilation, "example.$Tether$$Impl");
        assertThat(impl).contains("""
                            public void $store() {
                            }
                        """).contains("""
                            public boolean $storeChanged() {
                                var $changed = false;
                                if (Float.floatToRawIntBits($c1[$row]) != Float.floatToRawIntBits($s1)) {
                                    $changed = true;
                                }
                                return $changed;
                            }
                        """).contains("""
                            static void $copyIn(Tether value, Table table, int first, int row) {
                                table.longs(first)[row] = value.anchor;
                                table.floats(first + 1)[row] = value.length();
                            }
                        """).contains("""
                            static void $copyInBack(Tether value, Table table, int first, int row) {
                                table.floats(first + 1)[row] = value.length();
                            }
                        """).contains("""
                            static boolean $copyInChanged(Tether value, Table table, int first, int row) {
                                var $changed = false;
                                var $v1 = value.length();
                                var $c1 = table.floats(first + 1);
                        """);
        assertThat(generated(compilation, "example.$Tether$$Component"))
                .contains("\"F anchor LONG long ref\\n\"")
                .contains("new boolean[] {true, false}, 0, OnTargetDestroyed.DESTROY_SOURCE);");
        assertThat(generated(compilation, "example.$Tether$$Store"))
                .contains("extends RelationStore<Tether>")
                .contains("$Tether$$Impl.$copyInBack(from, table, column, row);")
                .contains("long r0 = buffer.longs(0)[row];");
    }

    @ParameterizedTest
    @ValueSource(strings = {"REMOVE", "DESTROY_SOURCE", "NONE"})
    void eachPolicyReachesTheDescriptor(String policy) {
        var compilation = compileCleanly(source("example.Link", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;
                import be.imgn.ecs.OnTargetDestroyed;
                import be.imgn.ecs.Relation;

                @Component
                @Relation(onTargetDestroyed = OnTargetDestroyed.%s)
                public class Link {
                    @EntityRef
                    public long to;
                }
                """.formatted(policy)));

        assertThat(generated(compilation, "example.$Link$$Component"))
                .contains("super(Link.class, new ColumnKind[] {ColumnKind.LONG}, new boolean[] {true}, 0,"
                        + " OnTargetDestroyed." + policy + ");");
    }

    @Test
    void plainFieldReferenceIsCheckedButNotARelationship() {
        var compilation = compileCleanly(RelationFixtures.OWNER);

        assertThat(generated(compilation, "example.$Owner$$Component"))
                .contains("LAYOUT = \"F owner LONG long ref\";")
                .contains("super(Owner.class, new ColumnKind[] {ColumnKind.LONG}, new boolean[] {true}, -1, null);");
        var impl = generated(compilation, "example.$Owner$$Impl");
        assertThat(impl).contains("$c0[$row] = owner;").doesNotContain("$copyInBack");
        assertThat(generated(compilation, "example.$Owner$$Store"))
                .contains("extends Store<Owner>")
                .contains("""
                                try {
                                    int row = buffer.size() - 1;
                                    $Owner$$Impl.$copyIn(value, buffer, 0, row);
                                    long r0 = buffer.longs(0)[row];
                                    if (r0 < 0L) {
                                        support().checkReference(commands, r0);
                                    }
                                    copied = true;
                                } finally {
                        """)
                .contains("$Owner$$Impl.$copyIn(from, table, column, row);")
                .contains("support().addDefault(entity, componentId());");
    }

    @Test
    void accessorReferenceIsChecked() {
        var compilation = compileCleanly(RelationFixtures.HOLDER);

        assertThat(generated(compilation, "example.$Holder$$Component"))
                .contains("LAYOUT = \"A holder LONG long ref\";")
                .contains("super(Holder.class, new ColumnKind[] {ColumnKind.LONG}, new boolean[] {true}, -1, null);");
        assertThat(generated(compilation, "example.$Holder$$Store"))
                .contains("extends Store<Holder>")
                .contains("long r0 = buffer.longs(0)[row];")
                .contains("support().checkReference(commands, r0);");
    }

    @Test
    void componentWithoutReferencesKeepsTheFirstConstructor() {
        var compilation = compileCleanly(SystemFixtures.POSITION);

        assertThat(generated(compilation, "example.$Position$$Component"))
                .contains("super(Position.class, ColumnKind.FLOAT, ColumnKind.FLOAT);")
                .doesNotContain("float ref");
        assertThat(generated(compilation, "example.$Position$$Store"))
                .doesNotContain("checkReference")
                .contains("$Position$$Impl.$copyIn(value, buffer, 0, buffer.size() - 1);");
    }

    @Test
    void relationshipFromAClassFile(@TempDir Path classes) {
        var library = compileCleanly(RelationFixtures.TARGETS, SystemFixtures.POSITION, SystemFixtures.SIMULATION);

        var compilation = compile(classPathOf(library, classes), source("app.Host", """
                package app;

                import be.imgn.ecs.RelationStore;
                import example.Position;
                import example.Simulation;
                import example.Targets;

                public final class Host {
                    @Simulation
                    void a(Position position, RelationStore<Targets> targets) {}
                }
                """));

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(generated(compilation, "app.$Host$$Systems")).contains("new $Targets$$Store(");
    }

    @Test
    void relationStoreParametersAreStores() {
        var compilation = compileCleanly(
                RelationFixtures.TARGETS,
                RelationFixtures.LAST_ATTACKER,
                SystemFixtures.POSITION,
                SystemFixtures.SIMULATION,
                source("example.Hunting", """
                        package example;

                        import be.imgn.ecs.OnRemove;
                        import be.imgn.ecs.Read;
                        import be.imgn.ecs.RelationStore;

                        public final class Hunting {
                            @Simulation
                            void hunt(Position position, RelationStore<Targets> targets,
                                    @Read RelationStore<LastAttacker> attackers) {}

                            @OnRemove
                            void lost(@Read Targets targets, RelationStore<LastAttacker> attackers) {}
                        }
                        """));

        assertThat(generated(compilation, "example.$Hunting$$Systems"))
                .contains("new $Targets$$Store(context.stores(), context.storeComponentId(info0, \"example.Targets\"),"
                        + " false, commands0)")
                .contains("new $LastAttacker$$Store(context.stores(),"
                        + " context.storeComponentId(info0, \"example.LastAttacker\"), true, commands0)");
        assertThat(generated(compilation, "example.$Hunting$$hunt$$System"))
                .contains("private final $Targets$$Store s0;")
                .contains("host.hunt(");
        assertThat(generated(compilation, "example.$Hunting$$lost$$Observer")).contains("$LastAttacker$$Store");
    }
}
