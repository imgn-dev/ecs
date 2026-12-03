package be.imgn.ecs.benchmarks.groupoverhead;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `GroupOverheadBenchmark`'s 64 accessor-shape systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface GroupOverheadAccessor {}
