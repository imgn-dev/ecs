package be.imgn.ecs.tests.relations;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the relationship allocation workload, ticked only by the allocation test.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Kindred {}
