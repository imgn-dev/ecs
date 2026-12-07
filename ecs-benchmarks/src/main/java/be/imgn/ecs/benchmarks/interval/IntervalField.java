package be.imgn.ecs.benchmarks.interval;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `IntervalSystemBenchmark`'s field-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface IntervalField {}
