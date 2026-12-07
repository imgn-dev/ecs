package be.imgn.ecs.benchmarks.noentity;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `NoEntitySystemBenchmark`'s 64 no-entity systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface NoEntityGroup {}
