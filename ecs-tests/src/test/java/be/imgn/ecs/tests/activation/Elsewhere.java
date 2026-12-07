package be.imgn.ecs.tests.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Another group, which a host handle of [Switched] leaves alone.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Elsewhere {}
