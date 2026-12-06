package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The drift system, in a group of its own: it moves every entity with a velocity, which would change what the
/// simulation group's tests see.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Drifting {}
