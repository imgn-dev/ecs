package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class StoreGenerationTest {

    private static Compilation compileCleanly(JavaFileObject... sources) {
        var compilation = compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    @Test
    void accessorComponent() {
        var compilation = compileCleanly(SystemFixtures.POSITION);

        assertThat(compilation).generatedSourceFile("example.$Position$$Store").isEqualTo("""
                package example;

                import static java.util.Objects.requireNonNull;

                import be.imgn.ecs.Commands;
                import be.imgn.ecs.Cursor;
                import be.imgn.ecs.Store;
                import be.imgn.ecs.spi.Columns;
                import be.imgn.ecs.spi.Cursors;
                import be.imgn.ecs.spi.StoreSupport;
                import javax.annotation.processing.Generated;
                import org.jspecify.annotations.Nullable;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Position$$Store extends Store<Position> {
                    @Nullable
                    private Columns cursorColumns;
                    private int stamp;
                    private final $Position$$Impl cursorView = new $Position$$Impl();

                    public $Position$$Store(StoreSupport support, int componentId, boolean readOnly, \
                @Nullable Commands owner) {
                        super(support, componentId, readOnly, owner);
                    }

                    @Override
                    public void read(long entity, Position into) {
                        requireNonNull(into, "into");
                        checkAccess();
                        long location = support().locate(entity);
                        var table = support().table((int) (location >>> 32));
                        int column = table.column(componentId());
                        if (column < 0) {
                            throw support().missing(entity, componentId());
                        }
                        $Position$$Impl.$copyOut(table, column, (int) location, into);
                    }

                    @Override
                    public void read(Cursor cursor, Position into) {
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
                    public void write(long entity, Position from) {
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
                            $Position$$Impl.$copyIn(from, table, column, row);
                        } else if ($Position$$Impl.$copyInChanged(from, table, column, row)) {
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
                    public void add(Commands commands, long entity, Position value) {
                        requireNonNull(commands, "commands");
                        requireNonNull(value, "value");
                        checkWritable();
                        checkAccess();
                        var buffer = support().record(commands, entity, componentId());
                        var copied = false;
                        try {
                            $Position$$Impl.$copyIn(value, buffer, 0, buffer.size() - 1);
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
                        var buffer = support().record(commands, entity, componentId());
                        $Position$$Impl.$copyIn(($Position$$Impl) support().defaults(componentId()), buffer, 0, \
                buffer.size() - 1);
                    }

                    @Override
                    public void remove(Commands commands, long entity) {
                        requireNonNull(commands, "commands");
                        checkWritable();
                        checkAccess();
                        support().recordRemove(commands, entity, componentId());
                    }

                    @Override
                    public void add(long entity, Position value) {
                        requireNonNull(value, "value");
                        checkWritable();
                        checkStructural();
                        support().addValue(entity, componentId(), value);
                    }

                    @Override
                    public void add(long entity) {
                        checkWritable();
                        checkStructural();
                        support().addDefault(entity, componentId());
                    }

                    @Override
                    public void remove(long entity) {
                        checkWritable();
                        checkStructural();
                        support().remove(entity, componentId());
                    }
                }
                """);
        assertThat(compilation).generatedSourceFile("example.$Position$$Impl").contains("""
                    static void $copyOut(Table table, int first, int row, Position into) {
                        into.x(table.floats(first)[row]);
                        into.y(table.floats(first + 1)[row]);
                    }
                """);
    }

    @Test
    void fieldComponent() {
        var compilation = compileCleanly(SystemFixtures.HEALTH);

        assertThat(compilation)
                .generatedSourceFile("example.$Health$$Store")
                .contains("public final class $Health$$Store extends Store<Health> {")
                .contains("$Health$$Impl.$copyOut(table, column, (int) location, into);")
                .contains("$Health$$Impl.$copyIn(from, table, column, row);")
                .contains("} else if ($Health$$Impl.$copyInChanged(from, table, column, row)) {")
                .contains("$Health$$Impl.$copyIn(value, buffer, 0, buffer.size() - 1);")
                .contains("$Health$$Impl.$copyIn(($Health$$Impl) support().defaults(componentId()),");
        assertThat(compilation).generatedSourceFile("example.$Health$$Impl").contains("""
                    static void $copyOut(Table table, int first, int row, Health into) {
                        into.points = table.ints(first)[row];
                    }
                """);
    }

    @Test
    void componentMixingFieldsAndAccessors() {
        var compilation = compileCleanly(source("example.Body", """
                        package example;

                        public abstract class Body {
                            private int armor;
                        }
                        """), source("example.Mob", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public abstract class Mob extends Body {
                            public String name;

                            public abstract float x();

                            public abstract void x(float x);
                        }
                        """));

        assertThat(compilation)
                .generatedSourceFile("example.$Mob$$Store")
                .contains("public final class $Mob$$Store extends Store<Mob> {")
                .contains("public void read(long entity, Mob into) {")
                .contains("$Mob$$Impl.$copyOut(table, column, (int) location, into);");
        assertThat(compilation).generatedSourceFile("example.$Mob$$Impl").contains("""
                    static void $copyOut(Table table, int first, int row, Mob into) {
                        $h0.set((Body) into, table.ints(first)[row]);
                        into.name = (String) table.references(first + 1)[row];
                        into.x(table.floats(first + 2)[row]);
                    }
                """);
    }

    @Test
    void componentWithEveryColumnKind() {
        var compilation = compileCleanly(source("example.Layer", """
                package example;

                public enum Layer {
                    WORLD,
                    UI
                }
                """), source("example.Kinds", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Kinds {
                    public boolean a;
                    public byte b;
                    public char c;
                    public double d;
                    public float f;
                    public int i;
                    public long j;
                    public short s;
                    public Layer layer;
                    public transient Object thing;

                    public abstract String text();

                    public abstract void text(String text);
                }
                """));

        assertThat(compilation)
                .generatedSourceFile("example.$Kinds$$Store")
                .contains("$Kinds$$Impl.$copyOut(table, column, (int) location, into);");
        assertThat(compilation).generatedSourceFile("example.$Kinds$$Impl").contains("""
                    static void $copyOut(Table table, int first, int row, Kinds into) {
                        into.a = table.booleans(first)[row];
                        into.b = table.bytes(first + 1)[row];
                        into.c = table.chars(first + 2)[row];
                        into.d = table.doubles(first + 3)[row];
                        into.f = table.floats(first + 4)[row];
                        into.i = table.ints(first + 5)[row];
                        into.j = table.longs(first + 6)[row];
                        into.layer = (Layer) table.references(first + 7)[row];
                        into.s = table.shorts(first + 8)[row];
                        into.thing = table.references(first + 9)[row];
                        into.text((String) table.references(first + 10)[row]);
                    }
                """);
    }

    @Test
    void interfaceTag() {
        var compilation = compileCleanly(SystemFixtures.ENEMY);

        assertThat(compilation).generatedSourceFile("example.$Enemy$$Impl").isEqualTo("""
                package example;

                import be.imgn.ecs.spi.Columns;
                import be.imgn.ecs.spi.Table;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Enemy$$Impl implements Enemy {
                    public $Enemy$$Impl() {
                        super();
                    }

                    public void $attach(Table table, int first) {
                    }

                    public void $attach(Columns columns, int first) {
                    }

                    public void $row(int row) {
                    }

                    public void $load() {
                    }

                    public void $store() {
                    }

                    static void $copyIn(Enemy value, Table table, int first, int row) {
                    }

                    static void $copyOut(Table table, int first, int row, Enemy into) {
                    }

                    public void $copyTo(Enemy into) {
                    }
                }
                """);
        assertThat(compilation)
                .generatedSourceFile("example.$Enemy$$Component")
                .contains("public static final String LAYOUT = \"\";")
                .contains("super(Enemy.class);")
                .contains("return new $Enemy$$Store(support, componentId, false, null);");
        assertThat(compilation)
                .generatedSourceFile("example.$Enemy$$Store")
                .contains("""
                            public void read(long entity, Enemy into) {
                                requireNonNull(into, "into");
                                checkAccess();
                                long location = support().locate(entity);
                                var table = support().table((int) (location >>> 32));
                                int column = table.column(componentId());
                                if (column < 0) {
                                    throw support().missing(entity, componentId());
                                }
                            }
                        """)
                .contains("""
                                checkAccess();
                                long location = support().locate(entity);
                                var table = support().table((int) (location >>> 32));
                                int column = table.column(componentId());
                                if (column < 0) {
                                    throw support().missing(entity, componentId());
                                }
                            }

                            public void stamp(int start) {
                            }

                            @Override
                            public boolean has(long entity) {
                        """)
                .contains("""
                            public void add(Commands commands, long entity, Enemy value) {
                                requireNonNull(commands, "commands");
                                requireNonNull(value, "value");
                                checkWritable();
                                checkAccess();
                                support().record(commands, entity, componentId());
                            }

                            @Override
                            public void add(Commands commands, long entity) {
                                requireNonNull(commands, "commands");
                                checkWritable();
                                checkAccess();
                                support().record(commands, entity, componentId());
                            }
                        """)
                .contains("support().addValue(entity, componentId(), value);")
                .contains("support().addDefault(entity, componentId());")
                .doesNotContain("$copy")
                .doesNotContain("defaults");
    }

    @Test
    void classTag() {
        var compilation = compileCleanly(source("example.Frozen", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Frozen {
                    static final int LIMIT = 3;
                }
                """));

        assertThat(compilation)
                .generatedSourceFile("example.$Frozen$$Impl")
                .contains("public final class $Frozen$$Impl extends Frozen {")
                .contains("""
                            public void $row(int row) {
                            }
                        """)
                .doesNotContain("$row;")
                .doesNotContain("$c0");
        assertThat(compilation)
                .generatedSourceFile("example.$Frozen$$Store")
                .contains("public final class $Frozen$$Store extends Store<Frozen> {")
                .doesNotContain("$copy");
    }

    @Test
    void abstractClassTag() {
        var compilation = compileCleanly(source("example.Marked", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Marked {
                    protected Marked() {}

                    public String describe() {
                        return "marked";
                    }
                }
                """));

        assertThat(compilation)
                .generatedSourceFile("example.$Marked$$Impl")
                .contains("public final class $Marked$$Impl extends Marked {");
        assertThat(compilation)
                .generatedSourceFile("example.$Marked$$Component")
                .contains("super(Marked.class);");
        assertThat(compilation)
                .generatedSourceFile("example.$Marked$$Store")
                .contains("public final class $Marked$$Store extends Store<Marked> {");
    }
}
