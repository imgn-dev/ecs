package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of SystemTickBenchmark's grouped systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface TickGroup {}
