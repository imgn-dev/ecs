package be.imgn.ecs.tests.kinds;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The allocation workload: phases, no-entity and interval systems, constraints and a flush point.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Steady {}
