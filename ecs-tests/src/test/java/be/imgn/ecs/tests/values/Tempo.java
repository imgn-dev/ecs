package be.imgn.ecs.tests.values;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A group with an interval provider and a consumer of its value.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Tempo {}
