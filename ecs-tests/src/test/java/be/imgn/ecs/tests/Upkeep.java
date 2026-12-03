package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The upkeep systems: one per component shape, over the components' own members.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Upkeep {}
