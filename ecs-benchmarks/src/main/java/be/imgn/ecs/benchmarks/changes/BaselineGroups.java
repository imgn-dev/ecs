package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The groups of `ChangeDetectionBenchmark`'s hand-written loops, one each: a loop ticks in its group, so the
/// engine's counter advances around it as around a system, and its window and stamps follow the same rules.
final class BaselineGroups {

    private BaselineGroups() {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface TrackedAccessor {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface TrackedField {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface TrackedIdiomatic {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface UntrackedAccessor {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface UntrackedField {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface UntrackedIdiomatic {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ChangedAccessor {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ChangedField {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface ChangedIdiomatic {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddedAccessor {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddedField {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface AddedIdiomatic {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface StoreAccessor {}

    /// The group of a hand-written loop of `ChangeDetectionBenchmark`.
    @GroupingAnnotation
    @Target(ElementType.METHOD)
    @interface StoreField {}
}
