package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `IterationBenchmark`'s phased field-shape systems, with the phases [FieldPreUpdate] and
/// [FieldPostUpdate], shaped like the shipped `Update`, which `PhasedGroupBenchmark` uses.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface FieldUpdate {}
