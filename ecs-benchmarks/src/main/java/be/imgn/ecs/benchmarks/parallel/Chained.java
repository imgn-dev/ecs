package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `chains`: four independent chains of four systems each.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Chained {}
