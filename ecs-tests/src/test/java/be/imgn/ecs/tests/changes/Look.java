package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Lookers]: readers of the changes [Paint] makes, ticked after it.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Look {}
