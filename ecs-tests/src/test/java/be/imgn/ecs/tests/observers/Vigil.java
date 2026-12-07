package be.imgn.ecs.tests.observers;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the observer tests' systems, ticked only by those tests.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Vigil {}
