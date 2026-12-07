package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of OwnTickBenchmark's group of one no-entity system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface OwnTickGroup {}
