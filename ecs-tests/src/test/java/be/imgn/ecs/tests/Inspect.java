package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The systems that read component values out of the world, for the tests to check.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Inspect {}
