package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A parallel group of systems, chunks and an observer that throw on demand.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Faults {}
