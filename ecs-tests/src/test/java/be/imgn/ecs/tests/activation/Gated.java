package be.imgn.ecs.tests.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system deactivating a later one of the same tick, with a flush point between them.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Gated {}
