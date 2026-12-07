package be.imgn.ecs.tests.changes;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Survey]: a change-filtered `Query` parameter read before and after its system writes.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Surveying {}
