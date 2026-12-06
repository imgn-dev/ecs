package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `QueryLookupBenchmark`'s system calling `contains(entity)` in the `PARAMETER` setting.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface LookupContains {}
