package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// A system that keeps a provisional handle in a component past its flush.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Scouting {}
