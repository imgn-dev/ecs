package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Arrivals through portals, applied by a `@Flush` right after the system that records them.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Arrival {}
