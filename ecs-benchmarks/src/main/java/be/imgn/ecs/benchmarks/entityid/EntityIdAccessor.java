package be.imgn.ecs.benchmarks.entityid;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `EntityIdBenchmark`'s accessor-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface EntityIdAccessor {}
