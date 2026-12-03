package be.imgn.ecs.benchmarks.fragmentation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `FragmentationBenchmark`'s accessor-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface FragmentationAccessor {}
