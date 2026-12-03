package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.source;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;

class ComponentErrorsTest {

    private static void assertComponentError(String message, String marker, String text, JavaFileObject... others) {
        var sources = new JavaFileObject[others.length + 1];
        sources[0] = source("example.Broken", text);
        System.arraycopy(others, 0, sources, 1, others.length);
        assertOneError(message, text, marker, sources);
    }

    // A raw supertype is what leaves a type variable unresolved; javac warns about it.
    private static void assertRawError(String message, String marker, String text) {
        assertOneError(
                List.of("-Xlint:all,-processing,-rawtypes", "-Werror"),
                message,
                text,
                marker,
                source("example.Broken", text));
    }

    @Test
    void finalClass() {
        assertComponentError("A component cannot be final", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public final class Broken {
                    public float kg;
                }
                """);
    }

    @Test
    void record() {
        assertComponentError("the record Broken is implicitly final", "record Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public record Broken(float amount) {}
                """);
    }

    @Test
    void enumType() {
        assertComponentError("the enum Broken is implicitly final", "enum Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public enum Broken {
                    A
                }
                """);
    }

    @Test
    void annotationType() {
        assertComponentError("An annotation type cannot be a component", "@interface Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public @interface Broken {}
                """);
    }

    @Test
    void genericType() {
        assertComponentError("A component cannot be generic", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken<T> {
                    public T value;
                }
                """);
    }

    @Test
    void innerClass() {
        assertComponentError("A component cannot be an inner class", "class Inner", """
                package example;

                import be.imgn.ecs.Component;

                public class Broken {
                    @Component
                    public class Inner {
                        public int value;
                    }
                }
                """);
    }

    @Test
    void sealedType() {
        assertComponentError("A component cannot be sealed", "interface Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public sealed interface Broken permits Broken.Only {
                    int value();

                    void value(int value);

                    final class Only implements Broken {
                        @Override
                        public int value() {
                            return 0;
                        }

                        @Override
                        public void value(int value) {}
                    }
                }
                """);
    }

    @Test
    void privateType() {
        assertComponentError("A component cannot be private", "class Hidden", """
                package example;

                import be.imgn.ecs.Component;

                public class Broken {
                    @Component
                    private static class Hidden {
                        public int value;
                    }
                }
                """);
    }

    @Test
    void extendsComponent() {
        assertComponentError("A component cannot extend or implement another component", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken extends Middle {
                    public int own;
                }

                class Middle extends Base {}

                @Component
                class Base {
                    public int value;
                }
                """);
    }

    @Test
    void implementsComponent() {
        assertComponentError("and Broken is a subtype of example.Positioned", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Broken implements Positioned {}

                @Component
                interface Positioned {
                    float x();

                    void x(float x);
                }
                """);
    }

    @Test
    void abstractMethodThatIsNotAnAccessor() {
        assertComponentError("is not an accessor", "void move", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    float x();

                    void x(float x);

                    void move(float dx, float dy);
                }
                """);
    }

    @Test
    void genericAbstractMethod() {
        assertComponentError("The generic abstract method", "<T> T x()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    <T> T x();
                }
                """);
    }

    @Test
    void getterWithoutSetter() {
        assertComponentError("The getter Broken.value() has no setter", "float value()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    float value();
                }
                """);
    }

    @Test
    void setterWithoutGetter() {
        assertComponentError("has no getter", "void value(float", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    void value(float value);
                }
                """);
    }

    @Test
    void rawAccessorType() {
        assertRawError("uses a raw type", "List items()", """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component
                public interface Broken {
                    List items();

                    void items(List items);
                }
                """);
    }

    @Test
    void accessorDeclaringCheckedExceptions() {
        assertComponentError("declares checked exceptions", "float value()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {
                    float value() throws Exception;

                    void value(float value);
                }
                """);
    }

    @Test
    void finalInstanceField() {
        assertComponentError("A component cannot have a final instance field", "int max", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public final int max = 6;
                    public int count;
                }
                """);
    }

    @Test
    void fieldNamedWithDollar() {
        assertComponentError("starts with $", "$count", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public int $count;
                }
                """);
    }

    @Test
    void inheritedMethodNamedWithDollar() {
        assertComponentError("The name of Base.$reset() starts with $", "$reset", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken extends Base {
                    public int count;
                }

                class Base {
                    public void $reset() {}
                }
                """);
    }

    @Test
    void twoStoredMembersWithTheSameName() {
        assertComponentError("Two stored members of Broken are named x", "float x()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Broken extends Base {
                    public abstract float x();

                    public abstract void x(float x);
                }

                abstract class Base {
                    public float x;
                }
                """);
    }

    @Test
    void unresolvedTypeVariable() {
        assertRawError("has a type variable the component does not resolve", "T value", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken extends Box {}

                class Box<T> {
                    public T value;
                }
                """);
    }

    @Test
    void unresolvedTypeVariableOfAnAccessor() {
        assertRawError("has a type variable the component does not resolve", "abstract T value()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Broken extends Box {}

                abstract class Box<T> {
                    public abstract T value();

                    public abstract void value(T value);
                }
                """);
    }

    @Test
    void severalConstructorsWithoutOneWithoutParameters() {
        assertComponentError("needs one without parameters", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public int value;

                    public Broken(int value) {
                        this.value = value;
                    }

                    public Broken(long value) {
                        this.value = (int) value;
                    }
                }
                """);
    }

    @Test
    void onlyPrivateConstructors() {
        assertComponentError("A component needs a constructor that is not private", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public int value;

                    private Broken() {}
                }
                """);
    }

    @Test
    void constructorDeclaringCheckedExceptions() {
        assertComponentError("cannot declare checked exceptions", "public Broken()", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public int value;

                    public Broken() throws java.io.IOException {}
                }
                """);
    }

    @Test
    void constructorParameterTypedByATypeVariable() {
        assertComponentError(
                "The type T of the constructor parameter seed has a type variable, which $Broken$$Impl cannot name",
                "T seed",
                """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                    public int value;

                    <T> Broken(T seed) {}
                }
                """);
    }

    @Test
    void constructorParameterOfATypeThePackageCannotName() {
        assertComponentError(
                "The type example.Broken.Secret of the constructor parameter secret is not accessible from package"
                        + " example, where $Broken$$Impl is",
                "List<Secret> secret",
                """
                package example;

                import be.imgn.ecs.Component;
                import java.util.List;

                @Component
                public class Broken {
                    public int value;

                    Broken(List<Secret> secret) {}

                    private static final class Secret {}
                }
                """);
    }

    @Test
    void noStoredMember() {
        assertComponentError("A component must store at least one member", "interface Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface Broken {}
                """);
    }

    @Test
    void memberTypeNotAccessible() {
        assertComponentError("The type example.Broken.Secret of Value.secret is not accessible", "Secret secret", """
                package example;

                import be.imgn.ecs.Component;

                public class Broken {
                    private static class Secret {}

                    @Component
                    public static class Value {
                        Secret secret;
                    }
                }
                """);
    }

    @Test
    void varHandleFieldOfAClassThatCannotBeNamed() {
        var base = """
                package other;

                class Base {
                    private int hidden;
                }
                """;
        assertOneError(
                "needs a VarHandle, and its class other.Base cannot be named",
                base,
                "int hidden",
                source("example.Broken", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public class Broken extends other.Middle {
                            public int own;
                        }
                        """),
                source("other.Base", base),
                source("other.Middle", """
                        package other;

                        public class Middle extends Base {}
                        """));
    }

    @Test
    void methodHandleAccessorOfAClassThatCannotBeNamed() {
        var base = """
                package other;

                abstract class Base {
                    protected abstract float strength();

                    protected abstract void strength(float strength);
                }
                """;
        assertOneError(
                "The accessor Base.strength() needs a MethodHandle, and its class other.Base cannot be named",
                base,
                "float strength()",
                source("example.Broken", """
                        package example;

                        import be.imgn.ecs.Component;

                        @Component
                        public abstract class Broken extends other.Middle {}
                        """),
                source("other.Base", base),
                source("other.Middle", """
                        package other;

                        public abstract class Middle extends Base {
                            protected Middle() {}
                        }
                        """));
    }

    @Test
    void packagePrivateAbstractMethodOfAnotherPackage() {
        var broken = """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public abstract class Broken extends other.Base {
                    public int own;
                }
                """;
        assertOneError(
                "cannot implement the package-private abstract method Base.x()",
                broken,
                "class Broken",
                source("example.Broken", broken),
                source("other.Base", """
                        package other;

                        public abstract class Base {
                            abstract float x();
                        }
                        """));
    }

    @Test
    void layoutLongerThanAClassFileConstant() {
        var fields = IntStream.range(0, 400)
                .mapToObj(index -> "    public int f" + index + "x".repeat(200) + ";")
                .collect(Collectors.joining("\n"));
        assertComponentError(
                "longer than the 65,535 bytes of a class-file constant", "class Broken", """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public class Broken {
                %s
                }
                """.formatted(fields));
    }
}
