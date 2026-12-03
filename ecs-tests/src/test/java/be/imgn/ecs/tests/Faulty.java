package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// Systems that record, flush, write and record again before one of them throws.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Faulty {}
