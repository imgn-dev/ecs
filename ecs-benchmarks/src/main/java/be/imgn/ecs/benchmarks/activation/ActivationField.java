package be.imgn.ecs.benchmarks.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of ActivationBenchmark's 32 field-shape systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface ActivationField {}
