package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// An interval flush point that rarely fires.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Batched {}
