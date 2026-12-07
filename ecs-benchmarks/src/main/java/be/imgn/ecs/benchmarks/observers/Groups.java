package be.imgn.ecs.benchmarks.observers;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of `ObserverBenchmark`, one per case and shape.
final class Groups {

    private Groups() {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ObservedAccessor {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ObservedField {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface QuietAccessor {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface QuietField {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CascadeAccessor {}

    /// A group of `ObserverBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CascadeField {}
}
