package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Ward]: a writer of `Health` between two readers of its changes.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Clinic {}
