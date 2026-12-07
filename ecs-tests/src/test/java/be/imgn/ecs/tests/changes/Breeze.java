package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Weathervane]: a provided value next to a `@Changed` reader.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Breeze {}
