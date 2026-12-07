package be.imgn.ecs.tests.activation;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group whose systems are toggled between ticks, with a phase before it.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Switched {}
