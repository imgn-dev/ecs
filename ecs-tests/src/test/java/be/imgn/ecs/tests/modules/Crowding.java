package be.imgn.ecs.tests.modules;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of [Crowd], which only the several-engines test ticks.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Crowding {}
