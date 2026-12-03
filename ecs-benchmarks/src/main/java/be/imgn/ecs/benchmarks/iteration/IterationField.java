package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `IterationBenchmark`'s field-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface IterationField {}
