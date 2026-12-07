package be.imgn.ecs.benchmarks.templates;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of `TemplateBenchmark`, one per case and shape; [Untick] is never ticked.
final class Groups {

    private Groups() {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface Untick {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface SpawnAccessor {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface SpawnField {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddsAccessor {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddsField {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ObservedAccessor {}

    /// A group of `TemplateBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ObservedField {}
}
