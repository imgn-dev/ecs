package be.imgn.ecs.benchmarks.query;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `QueryBenchmark`'s system for its workload: scan, field shape.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface QueryScanField {}
