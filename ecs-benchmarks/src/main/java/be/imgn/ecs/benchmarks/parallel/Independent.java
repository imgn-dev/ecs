package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of `independentSystems`: sixteen systems writing a component each, with no edge between them.
@GroupingAnnotation
@Target(ElementType.METHOD)
@interface Independent {}
