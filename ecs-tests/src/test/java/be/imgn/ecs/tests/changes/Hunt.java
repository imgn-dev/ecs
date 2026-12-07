package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Hunting]: the milestone's change-filtered `Query` parameter.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Hunt {}
