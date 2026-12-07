package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of `ChangeDetectionBenchmark`, one per case and shape; [Untick] is never ticked.
final class Groups {

    private Groups() {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface Untick {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WriteTrackedAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WriteTrackedField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WriteUntrackedAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface WriteUntrackedField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ChangedAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ChangedField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddedAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddedField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface QueryAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface QueryField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface StoreWriteAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface StoreWriteField {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface UnfilteredAccessor {}

    /// A group of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface UnfilteredField {}
}
