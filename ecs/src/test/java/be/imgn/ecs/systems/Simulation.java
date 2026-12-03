package be.imgn.ecs.systems;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A test group.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Simulation {}
