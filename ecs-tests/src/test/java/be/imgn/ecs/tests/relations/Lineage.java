package be.imgn.ecs.tests.relations;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The group of the scripted relationship systems, ticked only by the relationship tests.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Lineage {}
