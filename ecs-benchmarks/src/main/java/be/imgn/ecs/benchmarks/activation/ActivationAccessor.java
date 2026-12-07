package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of ActivationBenchmark's 32 accessor-shape systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface ActivationAccessor {}
