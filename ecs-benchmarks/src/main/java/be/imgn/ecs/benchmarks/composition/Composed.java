package be.imgn.ecs.benchmarks.composition;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `CompositionBenchmark`'s hosts.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Composed {}
