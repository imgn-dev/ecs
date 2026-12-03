package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system that adds and removes tags through `Commands`.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Warding {}
