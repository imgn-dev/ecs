package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaFileObject;

/// The tags and reusable aspects the aspect and query tests share, beside the system fixtures.
final class AspectFixtures {

    static final JavaFileObject FROZEN = tag("Frozen");

    static final JavaFileObject DEAD = tag("Dead");

    static final JavaFileObject BURNING = tag("Burning");

    static final JavaFileObject POISONED = tag("Poisoned");

    static final JavaFileObject ACTIVE_ENEMY = source("example.ActiveEnemy", """
            package example;

            import be.imgn.ecs.AspectAnnotation;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            @AspectAnnotation(with = Enemy.class, without = {Frozen.class, Dead.class})
            @Target({ElementType.METHOD, ElementType.PARAMETER})
            public @interface ActiveEnemy {}
            """);

    private AspectFixtures() {}

    /// Returns a tag of the `example` package.
    static JavaFileObject tag(String name) {
        return source("example." + name, """
                package example;

                import be.imgn.ecs.Component;

                @Component
                public interface %s {}
                """.formatted(name));
    }

    /// Returns the system fixtures, these, then other sources.
    static JavaFileObject[] with(JavaFileObject... sources) {
        var all = new ArrayList<>(List.of(FROZEN, DEAD, BURNING, POISONED, ACTIVE_ENEMY));
        all.addAll(Arrays.asList(sources));
        return SystemFixtures.with(all.toArray(JavaFileObject[]::new));
    }
}
