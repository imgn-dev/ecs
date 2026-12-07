package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Arrivals]: adds applied at a `@Flush` and at the end of the tick.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Arrive {}
