package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaFileObject;

/// The values the value tests share, beside the lifecycle and the aspect and system fixtures: `@RenderAlpha`, a
/// `float`, and `@ActiveCamera`, a `Camera`.
final class ValueFixtures {

    static final JavaFileObject CAMERA = source("example.Camera", """
            package example;

            public class Camera {}
            """);

    static final JavaFileObject RENDER_ALPHA = value("RenderAlpha", "float.class");

    static final JavaFileObject ACTIVE_CAMERA = value("ActiveCamera", "Camera.class");

    private ValueFixtures() {}

    /// Returns a value annotation of the `example` package, for methods and parameters.
    static JavaFileObject value(String name, String type) {
        return source("example." + name, valueText(name, type));
    }

    /// Returns the text of a value annotation of the `example` package, for methods and parameters.
    static String valueText(String name, String type) {
        return """
                package example;

                import be.imgn.ecs.ValueAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @ValueAnnotation(%s)
                @Target({ElementType.METHOD, ElementType.PARAMETER})
                public @interface %s {}
                """.formatted(type, name);
    }

    /// Returns the lifecycle, the aspect and system fixtures and the shared values, then other sources.
    static JavaFileObject[] with(JavaFileObject... sources) {
        var all = new ArrayList<>(List.of(CAMERA, RENDER_ALPHA, ACTIVE_CAMERA));
        all.addAll(Arrays.asList(sources));
        return PhaseFixtures.with(all.toArray(JavaFileObject[]::new));
    }
}
