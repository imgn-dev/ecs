package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A group no system declares: `ActivationBenchmark.emptyGroup` ticks it.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface EmptyGroup {}
