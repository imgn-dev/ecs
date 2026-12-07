package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The parallel group of the zero-allocation workload with workers.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Busy {}
