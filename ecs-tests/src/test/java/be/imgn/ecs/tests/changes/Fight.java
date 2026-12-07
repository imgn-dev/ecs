package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Injuries]: a writer of `Health`, ticked at its own rate.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Fight {}
