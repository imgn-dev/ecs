package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `AspectFilterBenchmark`'s accessor-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface AspectFilterAccessor {}
