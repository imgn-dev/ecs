package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaFileObject;

/// The lifecycle the ordering and phase tests share, beside the aspect and system fixtures: the group `@Update`
/// with its phases `@PreUpdate` and `@PostUpdate`.
final class PhaseFixtures {

    static final JavaFileObject UPDATE = SystemFixtures.group("Update");

    static final JavaFileObject PRE_UPDATE = phase("PreUpdate", "group = Update.class, before = Update.class");

    static final JavaFileObject POST_UPDATE = phase("PostUpdate", "group = Update.class, after = Update.class");

    private PhaseFixtures() {}

    /// Returns a phase annotation of the `example` package, with the elements of its `@PhaseAnnotation`.
    static JavaFileObject phase(String name, String elements) {
        return source("example." + name, phaseText(name, elements));
    }

    /// Returns the text of a phase annotation of the `example` package.
    static String phaseText(String name, String elements) {
        return """
                package example;

                import be.imgn.ecs.PhaseAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @PhaseAnnotation(%s)
                @Target(ElementType.METHOD)
                public @interface %s {}
                """.formatted(elements, name);
    }

    /// Returns the aspect and system fixtures, the lifecycle, then other sources.
    static JavaFileObject[] with(JavaFileObject... sources) {
        var all = new ArrayList<>(List.of(UPDATE, PRE_UPDATE, POST_UPDATE));
        all.addAll(Arrays.asList(sources));
        return AspectFixtures.with(all.toArray(JavaFileObject[]::new));
    }
}
