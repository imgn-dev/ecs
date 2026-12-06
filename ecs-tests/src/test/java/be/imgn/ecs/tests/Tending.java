package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system writing optional components.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Tending {}
