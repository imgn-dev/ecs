package be.imgn.ecs.tests.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// An interval system fed by its group's tick and its own.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Counted {}
