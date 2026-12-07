package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.generated;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.gaia.processing.testing.Compilation;
import java.util.Locale;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class SerializationGenerationTest {

    private static final JavaFileObject FACING = source("example.Facing", """
            package example;

            public enum Facing {
                NORTH,
                SOUTH
            }
            """);

    private static final JavaFileObject TEXTURE = source("example.Texture", """
            package example;

            public class Texture {}
            """);

    private static Compilation compileCleanly(JavaFileObject... sources) {
        var compilation = compile(sources);
        assertThat(compilation).succeeded().hadNoWarnings();
        return compilation;
    }

    private static String descriptor(Compilation compilation, String component) {
        return generated(compilation, "example.$" + component + "$$Component");
    }

    @Test
    void aFieldComponentListsItsSerializedColumnsWithoutTransientFieldsAndCodesThem() {
        var compilation = compileCleanly(FACING, TEXTURE, source("example.Sprite", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public class Sprite {
                    public String atlas;
                    public Facing facing;
                    public float scale;
                    public transient Texture texture;
                    @EntityRef
                    public long owner;
                }
                """));

        assertThat(descriptor(compilation, "Sprite"))
                .contains("""
                            private static final List<SerializedField> SERIALIZED = List.of(
                                    new SerializedField("atlas", FieldKind.STRING, 0, null),
                                    new SerializedField("facing", FieldKind.ENUM, 1, "example.Facing"),
                                    new SerializedField("owner", FieldKind.ENTITY_REF, 2, null),
                                    new SerializedField("scale", FieldKind.FLOAT, 3, null));
                        """)
                .contains("""
                            @Override
                            public boolean serialized() {
                                return true;
                            }
                        """)
                .contains("""
                            @Override
                            public Enum<?>[] enumConstants(int column) {
                                return switch (column) {
                                    case 1 -> Facing.values();
                                    default -> throw new IllegalArgumentException("Not an enum column: " + column);
                                };
                            }
                        """)
                .contains("""
                                String[] c0 = (String[]) table.references(first);
                                for (int row = from; row < to; row++) {
                                    Snapshots.writeString(out, c0[row]);
                                }
                                Facing[] c1 = (Facing[]) table.references(first + 1);
                                for (int row = from; row < to; row++) {
                                    Snapshots.writeEnum(out, c1[row]);
                                }
                                long[] c2 = table.longs(first + 2);
                                for (int row = from; row < to; row++) {
                                    out.writeLong(c2[row]);
                                }
                                float[] c3 = table.floats(first + 3);
                                for (int row = from; row < to; row++) {
                                    out.writeFloat(c3[row]);
                                }
                            }
                        """)
                .contains("""
                                DataInput data = in.data();
                                String[] c0 = (String[]) table.references(first);
                                for (int row = from; row < to; row++) {
                                    c0[row] = in.readString();
                                }
                                Facing[] c1 = (Facing[]) table.references(first + 1);
                                for (int row = from; row < to; row++) {
                                    c1[row] = (Facing) in.readEnum(1);
                                }
                                long[] c2 = table.longs(first + 2);
                                for (int row = from; row < to; row++) {
                                    c2[row] = data.readLong();
                                }
                                float[] c3 = table.floats(first + 3);
                                for (int row = from; row < to; row++) {
                                    c3[row] = data.readFloat();
                                }
                            }
                        """)
                .doesNotContain("SerializedField(\"texture\"")
                .doesNotContain("c4");
    }

    @Test
    void anAccessorComponentNamesEachPairAfterItsAccessorsAndAlwaysSerializesIt() {
        var compilation = compileCleanly(FACING, source("example.Badge", """
                package example;

                import be.imgn.ecs.Component;
                import be.imgn.ecs.EntityRef;

                @Component
                public interface Badge {
                    String label();

                    void label(String label);

                    @EntityRef
                    long holder();

                    void holder(long holder);

                    Facing facing();

                    void facing(Facing facing);
                }
                """));

        assertThat(descriptor(compilation, "Badge"))
                .contains("""
                            private static final List<SerializedField> SERIALIZED = List.of(
                                    new SerializedField("facing", FieldKind.ENUM, 0, "example.Facing"),
                                    new SerializedField("holder", FieldKind.ENTITY_REF, 1, null),
                                    new SerializedField("label", FieldKind.STRING, 2, null));
                        """)
                .contains("case 0 -> Facing.values();")
                .contains("out.writeLong(c1[row]);")
                .contains("c1[row] = data.readLong();")
                .contains("Snapshots.writeString(out, c2[row]);")
                .contains("c2[row] = in.readString();");
    }

    @Test
    void aMixedComponentSerializesItsFieldsAndItsPairsInLayoutOrder() {
        var compilation = compileCleanly(TEXTURE, source("example.Mob", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Mob {
                    public int hp;
                    public transient Texture texture;

                    public abstract float speed();

                    public abstract void speed(float speed);
                }
                """));

        assertThat(descriptor(compilation, "Mob"))
                .contains("""
                            private static final List<SerializedField> SERIALIZED = List.of(
                                    new SerializedField("hp", FieldKind.INT, 0, null),
                                    new SerializedField("speed", FieldKind.FLOAT, 2, null));
                        """)
                .contains("float[] c2 = table.floats(first + 2);")
                .doesNotContain("c1")
                .doesNotContain("enumConstants");
    }

    @Test
    void everyKindIsWrittenAndReadWithItsOwnMethod() {
        var compilation = compileCleanly(FACING, source("example.Kinds", """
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
                }
                """));

        var text = descriptor(compilation, "Kinds");
        for (var kind : new String[] {"Boolean", "Byte", "Char", "Double", "Float", "Int", "Long", "Short"}) {
            assertThat(text)
                    .contains("FieldKind." + kind.toUpperCase(Locale.ROOT) + ",")
                    .contains("out.write" + kind + "(")
                    .contains("data.read" + kind + "()");
        }
        assertThat(text)
                .contains("boolean[] c0 = table.booleans(first);")
                .contains("short[] c7 = table.shorts(first + 7);");
    }

    @Test
    void aNestedEnumIsNamedByItsBinaryName() {
        var compilation = compileCleanly(source("example.Holder", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Holder {
                    public Mode mode;

                    public enum Mode {
                        ON,
                        OFF
                    }
                }
                """));

        assertThat(descriptor(compilation, "Holder"))
                .contains("new SerializedField(\"mode\", FieldKind.ENUM, 0, \"example.Holder$Mode\")")
                .contains("case 0 -> Holder.Mode.values();")
                .contains("c0[row] = (Holder.Mode) in.readEnum(0);");
    }

    @Test
    void aSerializedTagHasACatalogueEntryAndNoCodec() {
        var compilation = compileCleanly(source("example.Frozen", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Frozen {}
                """));

        assertThat(descriptor(compilation, "Frozen"))
                .contains("private static final List<SerializedField> SERIALIZED = List.of();")
                .contains("public boolean serialized() {")
                .doesNotContain("writeColumns")
                .doesNotContain("readColumns")
                .doesNotContain("enumConstants");
    }

    @Test
    void aComponentWhoseFieldsAreAllTransientHasNoCodec() {
        var compilation = compileCleanly(TEXTURE, source("example.Cache", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Cache {
                    public transient Texture texture;
                }
                """));

        assertThat(descriptor(compilation, "Cache"))
                .contains("private static final List<SerializedField> SERIALIZED = List.of();")
                .contains("public boolean serialized() {")
                .doesNotContain("writeColumns");
    }

    @Test
    void anUnserializedComponentKeepsTheDefaults() {
        var compilation = compileCleanly(source("example.Scratch", """
                package example;

                import be.imgn.ecs.Component;

                @Component(serialized = false)
                public class Scratch {
                    public float x;
                }
                """));

        assertThat(descriptor(compilation, "Scratch"))
                .doesNotContain("serialized")
                .doesNotContain("SerializedField")
                .doesNotContain("writeColumns");
    }

    @Test
    void serializationChangesNoOtherGeneratedClass() {
        var serialized = compileCleanly(componentAndHost("@Component"));
        var unserialized = compileCleanly(componentAndHost("@Component(serialized = false)"));

        for (var name : new String[] {
            "example.$Dial$$Impl", "example.$Dial$$Store", "example.$Turner$$turn$$System", "example.$Turner$$Systems"
        }) {
            assertThat(generated(serialized, name)).isEqualTo(generated(unserialized, name));
        }
    }

    private static JavaFileObject[] componentAndHost(String annotation) {
        return SystemFixtures.with(source("example.Dial", """
                        package example;

                        import be.imgn.ecs.Component;

                        %s
                        public class Dial {
                            public float dx;
                            public String label;
                        }
                        """.formatted(annotation)), source("example.Turner", """
                        package example;

                        public final class Turner {
                            @Simulation
                            void turn(Dial dial) {}
                        }
                        """));
    }
}
