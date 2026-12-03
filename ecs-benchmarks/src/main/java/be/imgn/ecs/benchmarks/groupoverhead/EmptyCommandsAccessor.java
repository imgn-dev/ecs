package be.imgn.ecs.benchmarks.groupoverhead;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `EmptyCommandsBenchmark`'s 64 accessor-shape systems taking a buffer and a store.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface EmptyCommandsAccessor {}
