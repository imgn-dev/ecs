package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComponentGenerationTest {

    private static final JavaFileObject LAYER = source("example.Layer", """
            package example;

            public enum Layer {
                WORLD,
                UI
            }
            """);

    private static final JavaFileObject ITEM = source("example.Item", """
            package example;

            public final class Item {}
            """);

    private static Compilation compileCleanly(JavaFileObject... sources) {
        var compilation = compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    private static String layout(Compilation compilation, String component) {
        var descriptor = generated(compilation, "example.$" + component + "$$Component");
        var matcher = Pattern.compile("LAYOUT = (\"[^;]*\");").matcher(descriptor);
        assertThat(matcher.find()).as("LAYOUT in %s", descriptor).isTrue();
        // The constant is split over several literals: join them back.
        return matcher.group(1)
                .replaceAll("\"\\s*\\+\\s*\"", "")
                .replace("\\n", "\n")
                .replace("\"", "");
    }

    private static int count(String text, String fragment) {
        return text.split(Pattern.quote(fragment), -1).length - 1;
    }

    @Test
    void mixedAbstractClass() {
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

        assertThat(compilation).generatedSourceFile("example.$Mob$$Impl").isEqualTo("""
                package example;

                import be.imgn.ecs.spi.Columns;
                import be.imgn.ecs.spi.Table;
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.VarHandle;
                import javax.annotation.processing.Generated;

                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Mob$$Impl extends Mob {
                    private static final VarHandle $h0;
                    private int[] $c0;
                    private String[] $c1;
                    private float[] $c2;
                    private float $s2;
                    private int $row;

                    static {
                        try {
                            $h0 = MethodHandles.privateLookupIn(Body.class, MethodHandles.lookup()).findVarHandle(\
                Body.class, "armor", int.class);
                        } catch (ReflectiveOperationException e) {
                            throw new ExceptionInInitializerError(e);
                        }
                    }

                    public $Mob$$Impl() {
                        $c0 = new int[1];
                        $c1 = new String[1];
                        $c2 = new float[1];
                        super();
                    }

                    public void $attach(Table table, int first) {
                        $c0 = table.ints(first);
                        $c1 = (String[]) table.references(first + 1);
                        $c2 = table.floats(first + 2);
                    }

                    public void $attach(Columns columns, int first) {
                        $c0 = columns.ints(first);
                        $c1 = (String[]) columns.references(first + 1);
                        $c2 = columns.floats(first + 2);
                    }

                    public void $row(int row) {
                        $row = row;
                    }

                    @Override
                    public float x() {
                        return $c2[$row];
                    }

                    @Override
                    public void x(float x) {
                        $c2[$row] = x;
                    }

                    public void $load() {
                        $h0.set((Body) this, $c0[$row]);
                        name = $c1[$row];
                    }

                    public void $store() {
                        $c0[$row] = (int) $h0.get((Body) this);
                        String $v1 = name;
                        if ($c1[$row] != $v1) {
                            $c1[$row] = $v1;
                        }
                    }

                    public void $snapshot() {
                        $s2 = $c2[$row];
                    }

                    public boolean $storeChanged() {
                        var $changed = false;
                        int $v0 = (int) $h0.get((Body) this);
                        if ($c0[$row] != $v0) {
                            $c0[$row] = $v0;
                            $changed = true;
                        }
                        String $v1 = name;
                        if ($c1[$row] != $v1) {
                            $c1[$row] = $v1;
                            $changed = true;
                        }
                        if (Float.floatToRawIntBits($c2[$row]) != Float.floatToRawIntBits($s2)) {
                            $changed = true;
                        }
                        return $changed;
                    }

                    public boolean $accessorsChanged() {
                        return Float.floatToRawIntBits($c2[$row]) != Float.floatToRawIntBits($s2);
                    }

                    static void $copyIn(Mob value, Table table, int first, int row) {
                        table.ints(first)[row] = (int) $h0.get((Body) value);
                        table.references(first + 1)[row] = value.name;
                        table.floats(first + 2)[row] = value.x();
                    }

                    static boolean $copyInChanged(Mob value, Table table, int first, int row) {
                        var $changed = false;
                        var $v0 = (int) $h0.get((Body) value);
                        var $v1 = value.name;
                        var $v2 = value.x();
                        var $c0 = table.ints(first);
                        if ($c0[row] != $v0) {
                            $c0[row] = $v0;
                            $changed = true;
                        }
                        var $c1 = table.references(first + 1);
                        if ($c1[row] != $v1) {
                            $c1[row] = $v1;
                            $changed = true;
                        }
                        var $c2 = table.floats(first + 2);
                        if (Float.floatToRawIntBits($c2[row]) != Float.floatToRawIntBits($v2)) {
                            $c2[row] = $v2;
                            $changed = true;
                        }
                        return $changed;
                    }

                    static void $copyOut(Table table, int first, int row, Mob into) {
                        $h0.set((Body) into, table.ints(first)[row]);
                        into.name = (String) table.references(first + 1)[row];
                        into.x(table.floats(first + 2)[row]);
                    }

                    public void $copyTo(Mob into) {
                        $h0.set((Body) into, $c0[$row]);
                        into.name = $c1[$row];
                        into.x($c2[$row]);
                    }
                }
                """);
        assertThat(compilation).generatedSourceFile("example.$Mob$$Component").isEqualTo("""
                package example;

                import be.imgn.ecs.Store;
                import be.imgn.ecs.spi.ColumnKind;
                import be.imgn.ecs.spi.ComponentDescriptor;
                import be.imgn.ecs.spi.FieldKind;
                import be.imgn.ecs.spi.SerializedField;
                import be.imgn.ecs.spi.SnapshotInput;
                import be.imgn.ecs.spi.Snapshots;
                import be.imgn.ecs.spi.StoreSupport;
                import be.imgn.ecs.spi.Table;
                import be.imgn.inject.Inject;
                import be.imgn.inject.IntoSet;
                import java.io.DataInput;
                import java.io.DataOutput;
                import java.io.IOException;
                import java.util.List;
                import javax.annotation.processing.Generated;

                @IntoSet(ComponentDescriptor.class)
                @Generated("be.imgn.ecs.processor.EcsProcessor")
                public final class $Mob$$Component extends ComponentDescriptor {
                    public static final String LAYOUT = "F armor INT int\\n"
                            + "F name REFERENCE java.lang.String\\n"
                            + "A x FLOAT float";
                    public static final long LAYOUT_HASH = 0xaffa96dbee2be921L;
                    private static final List<SerializedField> SERIALIZED = List.of(
                            new SerializedField("armor", FieldKind.INT, 0, null),
                            new SerializedField("name", FieldKind.STRING, 1, null),
                            new SerializedField("x", FieldKind.FLOAT, 2, null));

                    @Inject
                    public $Mob$$Component() {
                        super(Mob.class, ColumnKind.INT, ColumnKind.REFERENCE, ColumnKind.FLOAT);
                    }

                    @Override
                    public Object newValue() {
                        return new $Mob$$Impl();
                    }

                    @Override
                    public void copyIn(Object value, Table table, int column, int row) {
                        $Mob$$Impl.$copyIn((Mob) value, table, column, row);
                    }

                    @Override
                    public void copyOut(Table table, int column, int row, Object into) {
                        $Mob$$Impl.$copyOut(table, column, row, (Mob) into);
                    }

                    @Override
                    public Object[] newReferenceColumn(int column, int capacity) {
                        return switch (column) {
                            case 1 -> new String[capacity];
                            default -> throw new IllegalArgumentException("Not a reference column: " + column);
                        };
                    }

                    @Override
                    public Store<?> newStore(StoreSupport support, int componentId) {
                        return new $Mob$$Store(support, componentId, false, null);
                    }

                    @Override
                    public long layoutHash() {
                        return LAYOUT_HASH;
                    }

                    @Override
                    public boolean serialized() {
                        return true;
                    }

                    @Override
                    public List<SerializedField> serializedFields() {
                        return SERIALIZED;
                    }

                    @Override
                    public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws \
                IOException {
                        int[] c0 = table.ints(first);
                        for (int row = from; row < to; row++) {
                            out.writeInt(c0[row]);
                        }
                        String[] c1 = (String[]) table.references(first + 1);
                        for (int row = from; row < to; row++) {
                            Snapshots.writeString(out, c1[row]);
                        }
                        float[] c2 = table.floats(first + 2);
                        for (int row = from; row < to; row++) {
                            out.writeFloat(c2[row]);
                        }
                    }

                    @Override
                    public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws \
                IOException {
                        DataInput data = in.data();
                        int[] c0 = table.ints(first);
                        for (int row = from; row < to; row++) {
                            c0[row] = data.readInt();
                        }
                        String[] c1 = (String[]) table.references(first + 1);
                        for (int row = from; row < to; row++) {
                            c1[row] = in.readString();
                        }
                        float[] c2 = table.floats(first + 2);
                        for (int row = from; row < to; row++) {
                            c2[row] = data.readFloat();
                        }
                    }
                }
                """);
    }

    @Test
    void everyColumnKindAsAField() {
        var compilation = compileCleanly(LAYER, source("example.Kinds", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Kinds {
                    public boolean a;
                    public byte b;
                    public char c;
                    public double d;
                    public float f;
                    public int i;
                    public long j;
                    public short s;
                    public Layer layer;
                    public String text;
                    public transient Object thing;
                }
                """));

        assertThat(layout(compilation, "Kinds")).isEqualTo("""
                F a BOOLEAN boolean
                F b BYTE byte
                F c CHAR char
                F d DOUBLE double
                F f FLOAT float
                F i INT int
                F j LONG long
                F layer REFERENCE example.Layer
                F s SHORT short
                F text REFERENCE java.lang.String
                F thing REFERENCE java.lang.Object""");
        assertThat(compilation)
                .generatedSourceFile("example.$Kinds$$Impl")
                .contains("""
                            $c0 = table.booleans(first);
                            $c1 = table.bytes(first + 1);
                            $c2 = table.chars(first + 2);
                            $c3 = table.doubles(first + 3);
                            $c4 = table.floats(first + 4);
                            $c5 = table.ints(first + 5);
                            $c6 = table.longs(first + 6);
                            $c7 = (Layer[]) table.references(first + 7);
                            $c8 = table.shorts(first + 8);
                            $c9 = (String[]) table.references(first + 9);
                            $c10 = table.references(first + 10);
                    """)
                .contains("""
                            a = $c0[$row];
                    """)
                .contains("""
                            $c0[$row] = a;
                    """)
                .contains("""
                            Layer $v7 = layer;
                            if ($c7[$row] != $v7) {
                                $c7[$row] = $v7;
                            }
                    """)
                .contains("table.booleans(first)[row] = value.a;")
                .contains("table.references(first + 10)[row] = value.thing;")
                // The change comparisons: each field with its cell, stored only when it differs, floating-point kinds
                // by their raw bits, references and enums by identity; no snapshot without accessor members.
                .contains("""
                            double $v3 = d;
                            if (Double.doubleToRawLongBits($c3[$row]) != Double.doubleToRawLongBits($v3)) {
                                $c3[$row] = $v3;
                                $changed = true;
                            }
                            float $v4 = f;
                            if (Float.floatToRawIntBits($c4[$row]) != Float.floatToRawIntBits($v4)) {
                                $c4[$row] = $v4;
                                $changed = true;
                            }
                            int $v5 = i;
                            if ($c5[$row] != $v5) {
                    """)
                .contains("""
                            Layer $v7 = layer;
                            if ($c7[$row] != $v7) {
                                $c7[$row] = $v7;
                                $changed = true;
                            }
                    """)
                .contains("""
                        public void $snapshot() {
                        }
                    """)
                .contains("""
                        public boolean $accessorsChanged() {
                            return false;
                        }
                    """)
                .contains("""
                            var $v10 = value.thing;
                            var $c0 = table.booleans(first);
                    """)
                .contains("""
                            var $c10 = table.references(first + 10);
                            if ($c10[row] != $v10) {
                                $c10[row] = $v10;
                                $changed = true;
                            }
                    """)
                .contains("if (Double.doubleToRawLongBits($c3[row]) != Double.doubleToRawLongBits($v3)) {");
        assertThat(compilation).generatedSourceFile("example.$Kinds$$Component").contains("""
                            case 7 -> new Layer[capacity];
                            case 9 -> new String[capacity];
                            case 10 -> new Object[capacity];
                """);
    }

    @Test
    void everyColumnKindAsAnAccessorPair() {
        var compilation = compileCleanly(LAYER, source("example.Kinds", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Kinds {
                    boolean a();
                    void a(boolean a);
                    byte b();
                    void b(byte b);
                    char c();
                    void c(char c);
                    double d();
                    void d(double d);
                    float f();
                    void f(float f);
                    int i();
                    void i(int i);
                    long j();
                    void j(long j);
                    short s();
                    void s(short s);
                    Layer layer();
                    void layer(Layer layer);
                    String text();
                    void text(String text);
                }
                """));

        assertThat(layout(compilation, "Kinds")).isEqualTo("""
                A a BOOLEAN boolean
                A b BYTE byte
                A c CHAR char
                A d DOUBLE double
                A f FLOAT float
                A i INT int
                A j LONG long
                A layer REFERENCE example.Layer
                A s SHORT short
                A text REFERENCE java.lang.String""");
        var impl = generated(compilation, "example.$Kinds$$Impl");
        assertThat(impl)
                .contains("public final class $Kinds$$Impl implements Kinds {")
                .contains("""
                        @Override
                        public String text() {
                            return $c9[$row];
                        }

                        @Override
                        public void text(String text) {
                            $c9[$row] = text;
                        }
                    """)
                .contains("""
                        public void $load() {
                        }

                        public void $store() {
                        }
                    """)
                .contains("table.chars(first + 2)[row] = value.c();")
                .contains("table.references(first + 9)[row] = value.text();")
                .doesNotContain("VarHandle")
                .doesNotContain("MethodHandle");
        // An accessor setter stores without comparing, whatever its type: only the change comparisons compare, with the
        // snapshot, floating-point kinds by their raw bits.
        assertThat(impl)
                .contains("""
                        @Override
                        public void f(float f) {
                            $c4[$row] = f;
                        }
                    """)
                .contains("if ($c0[$row] != $s0) {")
                .contains("if (Double.doubleToRawLongBits($c3[$row]) != Double.doubleToRawLongBits($s3)) {")
                .contains("if (Float.floatToRawIntBits($c4[$row]) != Float.floatToRawIntBits($s4)) {")
                .contains("if ($c9[$row] != $s9) {");
        // A reference accessor may return null: its saved value is nullable, a primitive's is not.
        assertThat(impl)
                .contains("private @Nullable Layer $s7;")
                .contains("private @Nullable String $s9;")
                .contains("private int $s5;");
    }

    @Test
    void nonComponentSuperclassWithFields() {
        var compilation = compileCleanly(source("example.Body", """
                        package example;

                        public abstract class Body {
                            int mass;
                            protected float speed;
                        }
                        """), source("example.Ship", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Ship extends Body {
                            public int crew;
                        }
                        """));

        assertThat(layout(compilation, "Ship")).isEqualTo("""
                F mass INT int
                F speed FLOAT float
                F crew INT int""");
        assertThat(compilation)
                .generatedSourceFile("example.$Ship$$Impl")
                .contains("""
                            mass = $c0[$row];
                            speed = $c1[$row];
                            crew = $c2[$row];
                    """)
                .doesNotContain("VarHandle");
    }

    @Test
    void fieldsOfASupertypeInAnotherPackage() {
        var compilation = compileCleanly(source("other.Base", """
                        package other;

                        public abstract class Base {
                            private int secret;
                            int internal;
                            protected int guarded;
                            public int open;

                            protected int sum() {
                                return secret + internal;
                            }
                        }
                        """), source("example.Holder", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Holder extends other.Base {
                            private long own;

                            long own() {
                                return own;
                            }
                        }
                        """));

        var impl = generated(compilation, "example.$Holder$$Impl");
        assertThat(impl).contains("""
                            $h0 = MethodHandles.privateLookupIn(Base.class, MethodHandles.lookup()).findVarHandle(\
                Base.class, "guarded", int.class);
                            $h1 = MethodHandles.privateLookupIn(Base.class, MethodHandles.lookup()).findVarHandle(\
                Base.class, "internal", int.class);
                            $h3 = MethodHandles.privateLookupIn(Base.class, MethodHandles.lookup()).findVarHandle(\
                Base.class, "secret", int.class);
                            $h4 = MethodHandles.privateLookupIn(Holder.class, MethodHandles.lookup()).findVarHandle(\
                Holder.class, "own", long.class);
                """).contains("""
                            $h0.set((Base) this, $c0[$row]);
                            $h1.set((Base) this, $c1[$row]);
                            open = $c2[$row];
                            $h3.set((Base) this, $c3[$row]);
                            $h4.set((Holder) this, $c4[$row]);
                    """).contains("""
                            table.ints(first)[row] = (int) $h0.get((Base) value);
                            table.ints(first + 1)[row] = (int) $h1.get((Base) value);
                            table.ints(first + 2)[row] = value.open;
                            table.ints(first + 3)[row] = (int) $h3.get((Base) value);
                            table.longs(first + 4)[row] = (long) $h4.get(value);
                    """).contains("""
                            $h0.set((Base) into, table.ints(first)[row]);
                            $h1.set((Base) into, table.ints(first + 1)[row]);
                            into.open = table.ints(first + 2)[row];
                            $h3.set((Base) into, table.ints(first + 3)[row]);
                            $h4.set(into, table.longs(first + 4)[row]);
                    """);
        assertThat(count(impl, "privateLookupIn")).isEqualTo(4);
        assertThat(impl)
                .doesNotContain("getDeclaredField")
                .doesNotContain("setAccessible")
                .doesNotContain("forName")
                .doesNotContain("java.lang.reflect");
    }

    @Test
    void publicMembersOfAPackagePrivateSuperclassInAnotherPackage() {
        var compilation =
                compileCleanly(source("other.Base", """
                        package other;

                        abstract class Base {
                            public int open;

                            public abstract float x();

                            public abstract void x(float x);
                        }
                        """), source("other.Middle", """
                        package other;

                        public abstract class Middle extends Base {}
                        """), source("example.Holder", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public abstract class Holder extends other.Middle {}
                        """));

        assertThat(layout(compilation, "Holder")).isEqualTo("""
                F open INT int
                A x FLOAT float""");
        assertThat(compilation)
                .generatedSourceFile("example.$Holder$$Impl")
                .contains("""
                            table.ints(first)[row] = value.open;
                            table.floats(first + 1)[row] = value.x();
                    """)
                .doesNotContain("Handle");
    }

    @Test
    void protectedAccessorPairOfASupertypeInAnotherPackage() {
        var compilation = compileCleanly(source("other.ShieldBase", """
                        package other;

                        public abstract class ShieldBase {
                            protected abstract float strength();

                            protected abstract void strength(float strength);
                        }
                        """), source("example.Shield", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public abstract class Shield extends other.ShieldBase {
                            public int level;
                        }
                        """));

        assertThat(compilation)
                .generatedSourceFile("example.$Shield$$Impl")
                .contains("private static final MethodHandle $get0;")
                .contains("private static final MethodHandle $set0;")
                .contains("""
                            $get0 = MethodHandles.privateLookupIn(ShieldBase.class, MethodHandles.lookup())\
                .findVirtual(ShieldBase.class, "strength", MethodType.methodType(float.class));
                            $set0 = MethodHandles.privateLookupIn(ShieldBase.class, MethodHandles.lookup())\
                .findVirtual(ShieldBase.class, "strength", MethodType.methodType(void.class, float.class));
                """)
                .contains("""
                        @Override
                        protected float strength() {
                            return $c0[$row];
                        }

                        @Override
                        protected void strength(float strength) {
                            $c0[$row] = strength;
                        }
                    """)
                .contains("""
                        static void $copyIn(Shield value, Table table, int first, int row) {
                            try {
                                table.floats(first)[row] = (float) $get0.invokeExact((ShieldBase) value);
                                table.ints(first + 1)[row] = value.level;
                            } catch (RuntimeException | Error e) {
                                throw e;
                            } catch (Throwable e) {
                                throw new UndeclaredThrowableException(e);
                            }
                        }
                    """)
                .contains("""
                        static void $copyOut(Table table, int first, int row, Shield into) {
                            try {
                                $set0.invokeExact((ShieldBase) into, table.floats(first)[row]);
                                into.level = table.ints(first + 1)[row];
                            } catch (RuntimeException | Error e) {
                                throw e;
                            } catch (Throwable e) {
                                throw new UndeclaredThrowableException(e);
                            }
                        }
                    """);
    }

    @Test
    void transientAndStaticFields() {
        var compilation = compileCleanly(source("example.Cached", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Cached {
                    public static int instances;
                    public transient int cache;
                    public int value;
                }
                """));

        assertThat(layout(compilation, "Cached")).isEqualTo("""
                F cache INT int
                F value INT int""");
    }

    @Test
    void storedFieldHiddenByAStaticField() {
        var compilation = compileCleanly(
                source("example.Body", """
                        package example;

                        public abstract class Body {
                            public int armor;
                        }
                        """),
                source("example.Limits", """
                        package example;

                        public interface Limits {
                            int speed = 10;
                        }
                        """),
                source("example.Car", """
                        package example;

                        public abstract class Car extends Body {
                            public float speed;
                        }
                        """),
                source("example.Mob", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Mob extends Car implements Limits {
                            static int armor;
                        }
                        """));

        assertThat(layout(compilation, "Mob")).isEqualTo("""
                F armor INT int
                F speed FLOAT float""");
        assertThat(compilation)
                .generatedSourceFile("example.$Mob$$Impl")
                .contains("findVarHandle(Body.class, \"armor\", int.class);")
                .contains("findVarHandle(Car.class, \"speed\", float.class);")
                .contains("""
                            $h0.set((Body) this, $c0[$row]);
                            $h1.set((Car) this, $c1[$row]);
                    """)
                .contains("""
                            table.ints(first)[row] = (int) $h0.get((Body) value);
                            table.floats(first + 1)[row] = (float) $h1.get((Car) value);
                    """);
    }

    @Test
    void nestedTypesNamedLikeTheTypesOfGeneratedCode() {
        var compilation = compileCleanly(source("example.Body", """
                        package example;

                        public abstract class Body {
                            private int armor;

                            public interface VarHandle {}

                            public static final class String {}
                        }
                        """), source("example.Mob", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Mob extends Body {
                            public java.lang.String name;
                            public transient String tag;

                            public static final class Table {}
                        }
                        """));

        assertThat(compilation)
                .generatedSourceFile("example.$Mob$$Impl")
                .contains("private static final java.lang.invoke.VarHandle $h0;")
                .contains("private java.lang.String[] $c1;")
                .contains("public void $attach(be.imgn.ecs.spi.Table table, int first) {");
    }

    @Test
    void fieldsTypedByATypeVariableOfAGenericSupertype() {
        var compilation = compileCleanly(source("example.Box", """
                        package example;

                        public abstract class Box<T> {
                            public T value;
                            private T hidden;

                            T hidden() {
                                return hidden;
                            }
                        }
                        """), source("example.Named", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Named extends Box<String> {}
                        """));

        assertThat(layout(compilation, "Named")).isEqualTo("""
                F hidden REFERENCE java.lang.String
                F value REFERENCE java.lang.String""");
        assertThat(compilation)
                .generatedSourceFile("example.$Named$$Impl")
                .contains("findVarHandle(Box.class, \"hidden\", Object.class);")
                .contains("""
                            $h0.set((Box<?>) this, (Object) $c0[$row]);
                            value = $c1[$row];
                    """)
                .contains("""
                            String $v0 = (String) (Object) $h0.get((Box<?>) this);
                    """)
                .contains("""
                            table.references(first)[row] = (Object) $h0.get((Box<?>) value);
                            table.references(first + 1)[row] = value.value;
                    """)
                .contains("""
                            $h0.set((Box<?>) into, table.references(first)[row]);
                            into.value = (String) table.references(first + 1)[row];
                    """);
    }

    @Test
    void constructorCalledWithZeroValues() {
        var compilation = compileCleanly(source("example.Stamina", """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component
                public class Stamina {
                    public int max;

                    Stamina(int max, String name, boolean on, long l, float f, double d, byte b, short s, char c,
                            List<String> names, int... more) {
                        this.max = max;
                    }
                }
                """));

        assertThat(compilation)
                .generatedSourceFile("example.$Stamina$$Impl")
                .contains(
                        "super(0, (String) null, false, 0L, 0f, 0d, (byte) 0, (short) 0, (char) 0, (List<String>) null,"
                                + " (int[]) null);");
        assertThat(compilation)
                .generatedSourceFile("example.$Stamina$$Component")
                .contains("""
                    @Override
                    public Object newValue() {
                        try {
                            return new $Stamina$$Impl();
                        } catch (RuntimeException e) {
                            throw new IllegalStateException(\
                "Component " + Stamina.class.getName() + ": its constructor threw " + e + \
                " on the zero values (0, false, null) $Stamina$$Impl passes it; \
                add a non-private (for example protected) no-argument constructor that sets valid defaults", e);
                        }
                    }
                """);
    }

    @Test
    void staticConstantUsedByTheConstructor() {
        var compilation = compileCleanly(source("example.Charge", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Charge {
                    static final int DEFAULT_VALUE = 3;
                    public int value;

                    public Charge(int value) {
                        this.value = value;
                    }

                    public Charge() {
                        this(DEFAULT_VALUE);
                    }
                }
                """));

        assertThat(layout(compilation, "Charge")).isEqualTo("F value INT int");
        assertThat(compilation)
                .generatedSourceFile("example.$Charge$$Impl")
                .contains("""
                        public $Charge$$Impl() {
                            $c0 = new int[1];
                            super();
                        }
                    """)
                .doesNotContain("DEFAULT_VALUE");
    }

    @Test
    void constructorCallingASetter() {
        var compilation = compileCleanly(source("example.Spawn", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Spawn {
                    Spawn() {
                        x(5f);
                    }

                    public abstract float x();

                    public abstract void x(float x);
                }
                """));

        assertThat(compilation).generatedSourceFile("example.$Spawn$$Impl").contains("""
                            $c0 = new float[1];
                            super();
                    """);
    }

    @Test
    void rawAndWildcardMemberTypes(@TempDir Path classes) {
        // The raw field is declared in a class compiled before, so that only the generated code is linted here.
        var base = Fixtures.compile(
                List.of("-Xlint:all,-processing,-rawtypes", "-Werror"), source("example.RawBase", """
                        package example;

                        import java.util.List;

                        public abstract class RawBase {
                            public List raw;
                            public List[] raws;
                        }
                        """));
        assertThat(base).succeeded();
        var compilation = Fixtures.compile(Fixtures.classPathOf(base, classes), source("example.Bag", """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component(serialized = false)
                public class Bag extends RawBase {
                    public List<?> any;
                }
                """));

        assertThat(compilation).succeeded().hadNoWarnings();
        assertThat(layout(compilation, "Bag")).isEqualTo("""
                F raw REFERENCE java.util.List
                F raws REFERENCE java.util.List[]
                F any REFERENCE java.util.List<?>""");
        assertThat(compilation)
                .generatedSourceFile("example.$Bag$$Impl")
                .contains("""
                        private List<?>[] $c0;
                        private List<?>[][] $c1;
                        private List<?>[] $c2;
                    """)
                .contains("$c1 = new List<?>[1][];")
                .contains("$c1 = (List<?>[][]) table.references(first + 1);")
                .doesNotContain("SuppressWarnings");
        assertThat(compilation)
                .generatedSourceFile("example.$Bag$$Component")
                .contains("case 1 -> new List<?>[capacity][];");
    }

    @Test
    void typesThatAreNotReifiable() {
        var compilation = compileCleanly(ITEM, source("example.Bag", """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component(serialized = false)
                public abstract class Bag {
                    public List<Item> items;
                    public List<? extends Item> bounded;
                    public List<Item>[] arrays;
                    private List<Item> secret;

                    public abstract List<Item> list();

                    public abstract void list(List<Item> list);

                    List<Item> secret() {
                        return secret;
                    }
                }
                """));

        assertThat(layout(compilation, "Bag")).isEqualTo("""
                F arrays REFERENCE java.util.List<example.Item>[]
                F bounded REFERENCE java.util.List<? extends example.Item>
                F items REFERENCE java.util.List<example.Item>
                F secret REFERENCE java.util.List<example.Item>
                A list REFERENCE java.util.List<example.Item>""");
        var impl = generated(compilation, "example.$Bag$$Impl");
        assertThat(impl)
                .contains("""
                        private List<Item>[][] $c0;
                        private List<? extends Item>[] $c1;
                        private List<Item>[] $c2;
                        private List<?>[] $c3;
                        private List<Item>[] $c4;
                    """)
                .contains("""
                            $c0 = $view0(new List<?>[1][]);
                            $c1 = $view1(new List<?>[1]);
                            $c2 = $view2(new List<?>[1]);
                            $c3 = new List<?>[1];
                            $c4 = $view4(new List<?>[1]);
                    """)
                .contains("$c0 = $view0(table.references(first));")
                .contains("$c3 = (List<?>[]) table.references(first + 3);")
                .contains("""
                        @SuppressWarnings("unchecked")
                        private static List<Item>[][] $view0(Object[] column) {
                            return (List<Item>[][]) column;
                        }
                    """)
                .contains("""
                            List<?> $v3 = (List<?>) $h3.get((Bag) this);
                    """)
                .contains("$h3.set((Bag) this, $c3[$row]);")
                .contains("table.references(first + 3)[row] = (List<?>) $h3.get(value);")
                .contains("""
                            into.arrays = $view0(table.references(first))[row];
                            into.bounded = $view1(table.references(first + 1))[row];
                            into.items = $view2(table.references(first + 2))[row];
                            $h3.set(into, (List<?>) table.references(first + 3)[row]);
                            into.list($view4(table.references(first + 4))[row]);
                    """);
        // One view helper per column whose type is not reifiable and that generated code reads with its type.
        assertThat(count(impl, "@SuppressWarnings")).isEqualTo(4);
        assertThat(count(impl, "@SuppressWarnings(\"unchecked\")\n    private static"))
                .isEqualTo(4);
        assertThat(compilation.generatedSourceFiles())
                .filteredOn(file -> !file.getName().endsWith("$Bag$$Impl.java"))
                .allSatisfy(file -> assertThat(text(file)).doesNotContain("SuppressWarnings"));
    }

    @Test
    void layoutOrder() {
        var compilation = compileCleanly(source("example.Thing", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Thing extends Middle implements Tagged {
                    public int own;

                    public abstract int count();

                    public abstract void count(int count);
                }

                abstract class Top implements Named {
                    public int zeta;
                    public int alpha;
                }

                abstract class Middle extends Top implements Sized {
                    public int beta;

                    public abstract float mass();

                    public abstract void mass(float mass);
                }

                interface Labelled {
                    String label();

                    void label(String label);
                }

                interface Named extends Labelled {
                    String name();

                    void name(String name);
                }

                interface Sized extends Labelled {
                    int size();

                    void size(int size);
                }

                interface Tagged {
                    long tag();

                    void tag(long tag);
                }
                """));

        assertThat(layout(compilation, "Thing")).isEqualTo("""
                F alpha INT int
                F zeta INT int
                F beta INT int
                A mass FLOAT float
                A label REFERENCE java.lang.String
                A name REFERENCE java.lang.String
                A size INT int
                A tag LONG long
                F own INT int
                A count INT int""");
    }

    private static String text(JavaFileObject file) {
        try {
            return file.getCharContent(true).toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
