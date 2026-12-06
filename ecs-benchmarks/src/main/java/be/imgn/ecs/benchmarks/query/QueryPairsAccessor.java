package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `QueryBenchmark`'s system for its workload: pairs, accessor shape.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface QueryPairsAccessor {}
