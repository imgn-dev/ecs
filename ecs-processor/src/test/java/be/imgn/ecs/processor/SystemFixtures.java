package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaFileObject;

/// Components and group annotations the system tests share.
final class SystemFixtures {

    static final JavaFileObject POSITION = source("example.Position", """
            package example;

            import be.imgn.ecs.Component;

            @Component
            public interface Position {
                float x();

                void x(float x);

                float y();

                void y(float y);
            }
            """);

    static final JavaFileObject VELOCITY = source("example.Velocity", """
            package example;

            import be.imgn.ecs.Component;

            @Component
            public interface Velocity {
                float dx();

                void dx(float dx);
            }
            """);

    static final JavaFileObject HEALTH = source("example.Health", """
            package example;

            import be.imgn.ecs.Component;

            @Component
            public class Health {
                public int points = 100;
            }
            """);

    static final JavaFileObject ENEMY = source("example.Enemy", """
            package example;

            import be.imgn.ecs.Component;

            @Component
            public interface Enemy {}
            """);

    static final JavaFileObject SIMULATION = group("Simulation");

    static final JavaFileObject RENDER = group("Render");

    static final JavaFileObject TIMED = source("example.Timed", """
            package example;

            import be.imgn.inject.InterceptingAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Retention;
            import java.lang.annotation.RetentionPolicy;
            import java.lang.annotation.Target;

            @InterceptingAnnotation
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE, ElementType.METHOD})
            public @interface Timed {}
            """);

    private SystemFixtures() {}

    /// Returns a group annotation of the `example` package.
    static JavaFileObject group(String name) {
        return source("example." + name, """
                package example;

                import be.imgn.ecs.GroupingAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @GroupingAnnotation
                @Target(ElementType.METHOD)
                public @interface %s {}
                """.formatted(name));
    }

    /// Returns the shared fixtures followed by other sources.
    static JavaFileObject[] with(JavaFileObject... sources) {
        var all = new ArrayList<>(List.of(POSITION, VELOCITY, HEALTH, ENEMY, SIMULATION, RENDER, TIMED));
        all.addAll(Arrays.asList(sources));
        return all.toArray(JavaFileObject[]::new);
    }
}
