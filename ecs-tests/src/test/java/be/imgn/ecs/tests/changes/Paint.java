package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Painter]: write-backs of `Meter` (fields) and `Position` (accessors).
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Paint {}
