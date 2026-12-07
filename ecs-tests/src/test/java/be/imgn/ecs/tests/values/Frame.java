package be.imgn.ecs.tests.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The render-like group of the vision's interpolation and culling example, with a phase before it.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Frame {}
