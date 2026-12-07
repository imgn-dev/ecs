package be.imgn.ecs.tests.observers;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the observer allocation workload.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Cycle {}
