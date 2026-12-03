package be.imgn.ecs.tests.components;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the simulation systems.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Simulation {}
