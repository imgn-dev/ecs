package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `OptionalComponentBenchmark`'s accessor-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface OptionalAccessor {}
