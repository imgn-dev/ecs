package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Mirror]: a system writing what it reads.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Reflect {}
