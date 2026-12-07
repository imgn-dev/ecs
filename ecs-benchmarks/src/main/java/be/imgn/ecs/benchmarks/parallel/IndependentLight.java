package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `independentLight` in the accessor shape: sixteen systems, one member write per entity.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface IndependentLight {}
