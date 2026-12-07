package be.imgn.ecs.benchmarks.engines;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `SeveralEnginesBenchmark`'s field-shape system.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface SeveralField {}
