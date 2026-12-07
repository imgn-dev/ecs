package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// No-entity systems taking each kind of parameter.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Chore {}
