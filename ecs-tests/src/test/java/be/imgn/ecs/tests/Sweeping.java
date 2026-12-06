package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system leaving its query's pooled loop early on every call.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Sweeping {}
