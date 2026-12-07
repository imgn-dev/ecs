package be.imgn.ecs.benchmarks.relations;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of `RelationshipBenchmark`, one per case and shape.
final class Groups {

    private Groups() {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WalkAccessor {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WalkField {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface IterateAccessor {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface IterateField {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ReparentAccessor {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ReparentField {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CycleAccessor {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface CycleField {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface RemoveAccessor {}

    /// A group of `RelationshipBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface RemoveField {}
}
