package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `smallGroup`: milestone 1's `move` alone.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Lone {}
