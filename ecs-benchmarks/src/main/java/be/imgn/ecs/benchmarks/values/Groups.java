package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of the milestone 6 benchmarks; each holds a value's provider and its consumer, which the value's edge
/// orders, so one tick of a group runs both.
final class Groups {

    private Groups() {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AlphaAccessor {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AlphaField {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AlphaHostAccessor {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AlphaHostField {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CameraAccessor {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CameraField {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface NullableCameraAccessor {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface NullableCameraField {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CameraHostAccessor {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CameraHostField {}

    /// A group of the milestone 6 benchmarks.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface Dispatch {}
}
